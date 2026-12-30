package com.ygocraft.mod.profile;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterOpener;
import com.ygocraft.core.profile.FileProfileStore;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.profile.StarterKit;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.data.CardDataReloader;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Profils des joueurs connectés (collection, decks, monnaie).
 * <ul>
 *   <li>Connexion : chargement asynchrone ({@code <monde>/ygocraft/players/<uuid>.json}), puis cadeau de bienvenue
 *       la première fois (solde + boosters ouverts automatiquement).</li>
 *   <li>Sauvegarde : toutes les 30 s pour les profils modifiés, à la déconnexion, et à l'arrêt du serveur.</li>
 * </ul>
 * Aucune I/O sur le thread serveur (voir {@link FileProfileStore}).
 */
public final class ProfileManager {
    private static final ProfileManager INSTANCE = new ProfileManager();
    private static final int AUTOSAVE_TICKS = 30 * 20;

    public static ProfileManager get() { return INSTANCE; }

    private final Map<UUID, PlayerProfile> online = new ConcurrentHashMap<>();
    private FileProfileStore store;
    private MinecraftServer server;

    private ProfileManager() {}

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(INSTANCE::onStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(INSTANCE::onStopping);
        ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> INSTANCE.onJoin(listener.getPlayer()));
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> INSTANCE.onLeave(listener.getPlayer()));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % AUTOSAVE_TICKS == 0) INSTANCE.saveDirty();
        });
    }

    /** Profil d'un joueur connecté (vide pendant le chargement, quelques millisecondes après la connexion). */
    public Optional<PlayerProfile> online(UUID player) { return Optional.ofNullable(online.get(player)); }

    /** Sauvegarde immédiate (hors thread serveur) ; le résultat se termine quand le fichier est écrit. */
    public java.util.concurrent.CompletableFuture<Void> save(PlayerProfile profile) {
        return store == null ? java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("server stopped"))
                : store.save(profile);
    }

    private void onStarted(MinecraftServer server) {
        this.server = server;
        store = new FileProfileStore(server.getWorldPath(LevelResource.ROOT).resolve("ygocraft").resolve("players"));
        EconomyService.setServer(server);
    }

    private void onJoin(ServerPlayer player) {
        if (store == null) return;
        UUID id = player.getUUID();
        store.load(id).whenComplete((profile, error) -> server.execute(() -> {
            PlayerProfile p = profile;
            if (error != null) {
                // le fichier illisible a été mis de côté par le store : on repart d'un profil vide, sans cadeau
                YgoCraftMod.LOG.error("Could not load YGOCraft profile of {}: {}", id, error.getMessage());
                p = new PlayerProfile(id);
                p.markStarterGranted();
            }
            online.put(id, p);
            boolean newcomer = !p.starterGranted();
            grantStarter(player, p);
            if (newcomer && p.starterGranted()) {
                // premier jour : le cadeau de bienvenue tient lieu de récompense quotidienne
                p.lock().lock();
                try { p.setLastDailyRewardDay(java.time.LocalDate.now().toEpochDay()); } finally { p.lock().unlock(); }
            } else {
                EconomyService.dailyLogin(player);
            }
            com.ygocraft.mod.collection.BanlistSync.send(player);      // icônes interdite / limitée du Classeur
            com.ygocraft.mod.collection.BanlistNotice.check(player);   // la liste a pu changer depuis la dernière visite
            if (!player.hasDisconnected()) {
                BoosterDelivery.deliver(player);                       // boosters d'un don pas encore remis
                com.ygocraft.mod.api.YgoEvents.PROFILE_READY.invoker().onReady(player);
            }
        }));
    }

    private void grantStarter(ServerPlayer player, PlayerProfile p) {
        if (p.starterGranted()) return;
        var data = CardDataReloader.data();
        var config = com.ygocraft.mod.config.ServerConfigLoader.get();
        BoosterOpener opener = new BoosterOpener(data.catalog(), com.ygocraft.mod.config.ServerConfigLoader.unlockPolicy(), data.rarities());
        // booster de bienvenue : le premier booster classique dont l'extension est DÉBLOQUÉE (pool non vide),
        // la plus ancienne en premier (les extensions futures, encore verrouillées, sont ignorées) ; ceux de YGOCraft passent
        // avant ceux des datapacks, pour qu'un add-on daté tôt ne devienne pas le cadeau de bienvenue
        BoosterDefinition welcome = data.boosters().values().stream().filter(BoosterDefinition::isClassic)
                .filter(def -> !opener.pool(def).isEmpty())
                .min(java.util.Comparator.<BoosterDefinition, Boolean>comparing(def -> !def.id().startsWith(YgoCraftMod.MOD_ID + ":"))
                        .thenComparing(def -> data.catalog().set(def.sets().getFirst())
                                .map(s -> s.releaseDate()).orElse(java.time.LocalDate.MAX)))
                .orElse(null);
        if (welcome == null || data.rarities().isEmpty()) {
            YgoCraftMod.LOG.warn("No unlocked classic booster: welcome gift postponed for {}", player.getName().getString());
            return;
        }
        var cards = StarterKit.grantIfNeeded(p, config.economy().starter(), opener, welcome, new SplittableRandom());
        store.save(p);
        player.sendSystemMessage(Component.translatable("ygocraft.profile.welcome", cards.size(), p.wallet()));
        var binder = new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.BINDER);   // Classeur offert
        player.getInventory().add(binder);
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.DUEL_DISK));   // Duel Disk offert
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.ygocraft.mod.block.YgoBlocks.DUEL_TABLE_ITEM));   // Table de duel offerte
        YgoCraftMod.LOG.info("Welcome gift for {}: {} cards, {} currency", player.getName().getString(), cards.size(), p.wallet());
        for (var c : cards) com.ygocraft.mod.api.YgoEvents.CARD_GRANTED.invoker().onGrant(player.getUUID(), c.cardId(), 1, "starter");
    }

    private void onLeave(ServerPlayer player) {
        PlayerProfile p = online.remove(player.getUUID());
        if (p != null && store != null) store.save(p);
    }

    private void saveDirty() {
        if (store == null) return;
        for (PlayerProfile p : online.values()) if (p.isDirty()) store.save(p);
    }

    private void onStopping(MinecraftServer server) {
        if (store == null) return;
        for (PlayerProfile p : online.values()) store.save(p);
        store.close();          // attend la fin des écritures
        store = null;
        online.clear();
    }
}
