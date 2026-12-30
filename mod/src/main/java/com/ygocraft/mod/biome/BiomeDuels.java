package com.ygocraft.mod.biome;

import com.ygocraft.core.biome.BiomeRules;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.data.CardDataReloader;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.reloader.SimpleReloadListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;

/** Charge la table des datapacks ({@link BiomeRules}), lit le lieu d'un duel et remet la carte de la région. */
public final class BiomeDuels extends SimpleReloadListener<List<BiomeRules.Rule>> {
    private static volatile List<BiomeRules.Rule> rules = List.of();

    public static void register() {
        ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(
                Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "biomes"), new BiomeDuels());
    }

    @Override
    protected List<BiomeRules.Rule> prepare(PreparableReloadListener.SharedState state) {
        List<BiomeRules.Rule> out = new ArrayList<>();
        state.resourceManager().listResources("ygocraft/biomes", id -> id.getPath().endsWith(".json")).forEach((id, res) -> {
            try (Reader r = res.openAsReader()) {
                out.addAll(BiomeRules.parse(r));
            } catch (Exception ex) {
                YgoCraftMod.LOG.error("Invalid biome file {}: {}", id, ex.getMessage());
            }
        });
        return List.copyOf(out);
    }

    @Override
    protected void apply(List<BiomeRules.Rule> prepared, PreparableReloadListener.SharedState state) { rules = prepared; }

    /** Règle et thème du lieu, annoncés au joueur ; null si aucune règle ne convient. */
    public static BiomeRules.Pick at(ServerLevel level, BlockPos pos, ServerPlayer challenger) {
        var biome = level.getBiome(pos);
        var place = new BiomeRules.Place(
                biome.unwrapKey().map(k -> k.identifier().toString()).orElse(""),
                biome.tags().map(t -> t.location().toString()).collect(Collectors.toSet()),
                level.dimension().identifier().toString(),
                level.isDarkOutside());
        var pick = BiomeRules.pick(rules, place, new SplittableRandom());
        if (pick != null) challenger.sendSystemMessage(Component.translatable("ygocraft.biome.challenge", name(pick)));
        return pick;
    }

    private static Component name(BiomeRules.Pick pick) {
        return Component.translatableWithFallback("ygocraft.biome." + pick.rule().id(), pick.rule().id());
    }

    /** Carte de la région pour une victoire (le plafond quotidien est vérifié par l'appelant). */
    public static void reward(ServerPlayer player, BiomeRules.Pick pick, RandomGenerator rng) {
        var profile = com.ygocraft.mod.profile.ProfileManager.get().online(player.getUUID()).orElse(null);
        if (profile == null) return;
        var catalog = CardDataReloader.catalog();
        Long card = BiomeRules.reward(pick, catalog, YgoCraftMod.SCRIPTS, ServerConfigLoader.unlockPolicy(),
                ServerConfigLoader.get().effectiveBanlist(catalog), rng);
        if (card == null) return;
        profile.lock().lock();
        try { profile.addCards(card, 1); } finally { profile.lock().unlock(); }
        com.ygocraft.mod.api.YgoEvents.CARD_GRANTED.invoker().onGrant(player.getUUID(), card, 1, "biome:" + pick.rule().id());
        player.sendSystemMessage(Component.translatable("ygocraft.biome.reward", catalog.find(card).map(c -> c.name()).orElse("?"),
                name(pick)).withStyle(st -> st.withColor(0xFFD54F)));
    }
}
