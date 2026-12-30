package com.ygocraft.mod.shadow;

import com.ygocraft.core.shadow.ShadowRules;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.duel.DuelManager;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

/**
 * Royaume des ombres : un duel perdu contre un duelliste errant y envoie. Rien ne touche à l'inventaire ; le retour se
 * fait à l'endroit exact du départ ; on ne peut pas y mourir ; l'état est sauvegardé ({@link ShadowStore}), donc une
 * déconnexion ou un redémarrage ne bloque personne. Les décisions sont dans {@link ShadowRules} (testées).
 */
public final class ShadowRealm {
    private ShadowRealm() {}

    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, id("shadow_realm"));

    /** Les moyens de sortie ; en ajouter un = une classe de plus ici. */
    static final List<ShadowExit> EXITS = List.of(new GuardianExit(), new FragmentExit(), new TimedExit());

    static final StructureType<ShadowRuin> RUIN_TYPE = () -> ShadowRuin.CODEC;
    static final StructurePieceType RUIN_PIECE = (ctx, tag) -> new ShadowRuin.Piece(tag);

    /** Délai entre la défaite et l'envoi : le temps de voir le résultat du duel. */
    private static final int SEND_DELAY_TICKS = 100;
    private static final Map<UUID, Integer> sendAt = new HashMap<>();
    private static final SplittableRandom RNG = new SplittableRandom();

    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, name); }

    public static void init() {
        Registry.register(BuiltInRegistries.FEATURE_TYPE, id("shadow"), ShadowFeature.CODEC);
        Registry.register(BuiltInRegistries.STRUCTURE_TYPE, id("shadow_ruin"), RUIN_TYPE);
        Registry.register(BuiltInRegistries.STRUCTURE_PIECE, id("shadow_ruin"), RUIN_PIECE);
        ShadowStore.init();
        ServerTickEvents.END_SERVER_TICK.register(ShadowRealm::tick);
        // on ne meurt pas au royaume : l'inventaire reste entier, et on ne s'en échappe pas par la réapparition
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayer p) || !inRealm(p)) return true;
            var prisoner = ShadowStore.get(p.level().getServer(), p.getUUID());
            if (prisoner == null || !prisoner.sent()) return true;
            p.setHealth(p.getMaxHealth());
            p.clearFire();
            p.getFoodData().setFoodLevel(20);
            teleport(p, p.level(), new Vec3(prisoner.arrivalX(), prisoner.arrivalY(), prisoner.arrivalZ()), p.getYRot(), 0);
            p.sendSystemMessage(Component.translatable("ygocraft.shadow.no_death"));
            return false;
        });
    }

    /** Un duel perdu contre un duelliste errant envoie 1 fois sur {@code duelLossOdds} (le test client met 1). */
    public static int duelLossOdds = 4;

    public static boolean inRealm(ServerPlayer p) { return p.level().dimension().equals(DIMENSION); }

    private static ShadowRules.Settings settings() { return ServerConfigLoader.get().shadow(); }

    // ------------------------------------------------------------------ entrée

    /**
     * L'UNIQUE porte d'entrée (hors commande d'opérateur), réutilisable par d'autres causes ou un add-on. Le joueur
     * peut être déconnecté : il sera envoyé à son retour. Sans effet si l'envoi est coupé ou déjà prévu.
     */
    public static void sendToShadowRealm(MinecraftServer server, UUID player, String reason) {
        if (!settings().sends() || ShadowStore.get(server, player) != null) return;
        ServerPlayer p = server.getPlayerList().getPlayer(player);
        if (p != null && inRealm(p)) return;
        ShadowStore.Prisoner prisoner = new ShadowStore.Prisoner(false, "", 0, 0, 0, 0, 0, 0, 0, 0, 0);
        if (p != null) {
            if (p.isAlive()) prisoner = withOrigin(p, prisoner);
            p.sendSystemMessage(Component.translatable("ygocraft.shadow.doomed").withStyle(st -> st.withColor(0xB39DDB)));
        }
        ShadowStore.put(server, player, prisoner);
        sendAt.put(player, server.getTickCount() + SEND_DELAY_TICKS);
        com.ygocraft.mod.api.YgoEvents.SHADOW_SENT.invoker().onSent(player, reason);
    }

    /** Point de départ : sa position exacte (ramenée au sol s'il est en l'air, pour ne pas revenir en chute). */
    private static ShadowStore.Prisoner withOrigin(ServerPlayer p, ShadowStore.Prisoner s) {
        double y = p.getY();
        if (!p.onGround() && !p.isInWater()) {
            BlockPos below = p.blockPosition();
            while (below.getY() > p.level().getMinY() && p.level().getBlockState(below).getCollisionShape(p.level(), below).isEmpty()
                    && p.level().getFluidState(below).isEmpty()) below = below.below();
            if (below.getY() > p.level().getMinY() && below.getY() < p.blockPosition().getY()) y = below.getY() + 1;
        }
        return new ShadowStore.Prisoner(s.sent(), p.level().dimension().identifier().toString(), p.getX(), y, p.getZ(),
                p.getYRot(), p.getXRot(), s.arrivalX(), s.arrivalY(), s.arrivalZ(), s.seconds());
    }

    /** Envoi immédiat (aussi pour les opérateurs). @return faux si la dimension n'existe pas */
    public static boolean send(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        ServerLevel realm = server.getLevel(DIMENSION);
        ShadowStore.Prisoner s = ShadowStore.get(server, p.getUUID());
        if (realm == null) {
            YgoCraftMod.LOG.error("Shadow realm dimension is missing");
            ShadowStore.put(server, p.getUUID(), null);
            return false;
        }
        if (inRealm(p)) return false;
        if (s == null) s = new ShadowStore.Prisoner(false, "", 0, 0, 0, 0, 0, 0, 0, 0, 0);
        if (s.dim().isEmpty()) s = withOrigin(p, s);
        Vec3 arrival = safeArrival(realm);
        s = new ShadowStore.Prisoner(true, s.dim(), s.x(), s.y(), s.z(), s.yaw(), s.pitch(), arrival.x, arrival.y, arrival.z, 0);
        ShadowStore.put(server, p.getUUID(), s);
        FragmentExit.takeAll(p);
        teleport(p, realm, arrival, p.getYRot(), 0);
        p.sendSystemMessage(Component.translatable("ygocraft.shadow.arrived").withStyle(st -> st.withColor(0xB39DDB)));
        explain(p);
        return true;
    }

    /** Un sol plein et deux cases libres, au hasard ; à défaut, une petite plateforme. */
    static Vec3 safeArrival(ServerLevel realm) {
        for (int attempt = 0; attempt < 24; attempt++) {
            int x = RNG.nextInt(-3000, 3000), z = RNG.nextInt(-3000, 3000);
            realm.getChunk(x >> 4, z >> 4);
            BlockPos pos = freeAbove(realm, x, z);
            if (safe(realm, pos)) return Vec3.atBottomCenterOf(pos);
        }
        BlockPos pos = new BlockPos(0, 100, 0);
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) {
                realm.setBlockAndUpdate(pos.offset(x, -1, z), com.ygocraft.mod.block.ShadowBlocks.GLOOM_STONE.defaultBlockState());
                for (int y = 0; y < 3; y++) realm.setBlockAndUpdate(pos.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        return Vec3.atBottomCenterOf(pos);
    }

    /** Première case sans collision au-dessus du sol (tronçon chargé). */
    public static BlockPos freeAbove(ServerLevel level, int x, int z) {
        BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        while (p.getY() < level.getMaxY() && !level.getBlockState(p).getCollisionShape(level, p).isEmpty()) p = p.above();
        return p;
    }

    private static boolean safe(ServerLevel level, BlockPos pos) {
        BlockPos floor = pos.below();
        return pos.getY() > level.getMinY() + 1 && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
    }

    // ------------------------------------------------------------------ sortie

    /** Retour à l'endroit exact du départ ; à défaut (dimension disparue), au point de réapparition. */
    public static void bringBack(ServerPlayer p, ShadowStore.Prisoner s) {
        MinecraftServer server = p.level().getServer();
        ShadowStore.put(server, p.getUUID(), null);
        GuardianExit.removeCompass(p);
        FragmentExit.takeAll(p);
        Identifier dim = Identifier.tryParse(s.dim());
        ServerLevel level = s.dim().isEmpty() || dim == null ? null
                : server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
        if (level == null) toRespawn(p);
        else {
            Vec3 pos = new Vec3(s.x(), s.y(), s.z());
            level.getChunk(BlockPos.containing(pos));
            // des blocs posés depuis à cet endroit : on remonte jusqu'à la place libre
            for (int i = 0; i < 40 && !level.noCollision(p.getDimensions(p.getPose()).makeBoundingBox(pos)); i++) pos = pos.add(0, 1, 0);
            teleport(p, level, pos, s.yaw(), s.pitch());
        }
        p.sendSystemMessage(Component.translatable("ygocraft.shadow.returned"));
    }

    private static void toRespawn(ServerPlayer p) {
        p.stopRiding();
        p.resetFallDistance();
        p.teleport(p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
    }

    private static void teleport(ServerPlayer p, ServerLevel level, Vec3 pos, float yaw, float pitch) {
        p.stopRiding();
        p.setDeltaMovement(Vec3.ZERO);
        p.teleportTo(level, pos.x, pos.y, pos.z, Set.of(), yaw, pitch, true);
        p.resetFallDistance();
    }

    // ------------------------------------------------------------------ commandes

    /** {@code /ygo shadow} : rappelle comment sortir. @return null, ou la clé d'erreur */
    public static String explain(ServerPlayer p) {
        ShadowStore.Prisoner s = ShadowStore.get(p.level().getServer(), p.getUUID());
        if (s == null || !s.sent() || !inRealm(p)) return "ygocraft.shadow.error.not_inside";
        for (ShadowExit exit : EXITS) if (exit.enabled(settings())) exit.explain(p, s, settings());
        return null;
    }

    /** {@code /ygo shadow leave}. @return null si sorti, sinon la clé d'erreur */
    public static String leave(ServerPlayer p) {
        ShadowStore.Prisoner s = ShadowStore.get(p.level().getServer(), p.getUUID());
        if (s == null || !s.sent() || !inRealm(p)) return "ygocraft.shadow.error.not_inside";
        if (DuelManager.get().isBusy(p.getUUID())) return "ygocraft.command.error.busy";
        return TimedExit.leave(p, s, settings());
    }

    /** {@code /ygo admin shadow return} : ramène un joueur (ou annule son envoi). */
    public static String adminReturn(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        ShadowStore.Prisoner s = ShadowStore.get(server, p.getUUID());
        if (s != null && s.sent() && inRealm(p)) bringBack(p, s);
        else if (s != null) ShadowStore.put(server, p.getUUID(), null);
        else if (inRealm(p)) toRespawn(p);
        else return "ygocraft.shadow.error.not_inside";
        return "ygocraft.shadow.admin.returned";
    }

    /** Le Gardien est battu : on rentre. */
    public static void guardianBeaten(MinecraftServer server, UUID player) {
        ServerPlayer p = server.getPlayerList().getPlayer(player);
        ShadowStore.Prisoner s = ShadowStore.get(server, player);
        if (p == null || s == null || !s.sent() || !inRealm(p) || !settings().guardianExit()) return;
        p.sendSystemMessage(Component.translatable("ygocraft.shadow.guardian.beaten").withStyle(st -> st.withColor(0xFFD54F)));
        sendAt.put(player, server.getTickCount() + SEND_DELAY_TICKS);
        pendingReturn.put(player, s);
    }

    private static final Map<UUID, ShadowStore.Prisoner> pendingReturn = new HashMap<>();

    // ------------------------------------------------------------------ suivi

    private static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        if (now % 20 != 0) return;
        ShadowRules.Settings cfg = settings();
        if (now % 400 == 0 && cfg.monsters()) ShadowMonsters.spawn(server);
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            UUID u = p.getUUID();
            if (!p.isAlive() || DuelManager.get().isBusy(u)) continue;
            ShadowStore.Prisoner s = ShadowStore.get(server, u);
            boolean due = now >= sendAt.getOrDefault(u, 0);
            if (pendingReturn.containsKey(u)) {
                if (due) {
                    pendingReturn.remove(u);
                    if (s != null && s.sent() && inRealm(p)) bringBack(p, s);
                }
                continue;
            }
            var step = ShadowRules.step(cfg, s != null && !s.sent(), s != null && s.sent(), inRealm(p),
                    p.isCreative() || p.isSpectator());
            switch (step) {
                case SEND -> { if (due) { sendAt.remove(u); send(p); } }
                case RETURN -> bringBack(p, s);
                case FORGET -> ShadowStore.put(server, u, null);
                case RESCUE -> toRespawn(p);
                case NOTHING -> {
                    if (s == null || !s.sent()) continue;
                    s = s.later();
                    ShadowStore.put(server, u, s);
                    for (ShadowExit exit : EXITS) if (exit.enabled(cfg)) exit.tick(p, s, cfg);
                }
            }
        }
    }
}
