package com.ygocraft.mod.career;

import com.ygocraft.core.career.Career;
import com.ygocraft.core.catalog.CardSetInfo;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.api.YgoApi;
import com.ygocraft.mod.api.YgoEvents;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.duel.DuelManager;
import com.ygocraft.mod.network.YgoNetworking;
import com.ygocraft.mod.profile.ProfileManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** Carrière solo côté serveur : écran ({@code /ygo career}), duels contre les paliers et récompenses. */
public final class CareerService {
    private CareerService() {}

    private record Running(UUID player, int step) {}

    /** Duels de carrière en cours ; thread serveur seulement. */
    private static final Map<String, Running> DUELS = new HashMap<>();
    private static MinecraftServer server;

    public static void init() {
        YgoEvents.DUEL_ENDED.register((duelId, winner, reason) -> {
            Running r = DUELS.remove(duelId);
            if (r != null && r.player().equals(winner)) win(r);
        });
    }

    public static void open(ServerPlayer player) { send(player, true); }

    private static void send(ServerPlayer player, boolean open) {
        PlayerProfile p = ProfileManager.get().online(player.getUUID()).orElse(null);
        if (p == null) {
            player.sendSystemMessage(Component.translatable("ygocraft.command.error.profile_loading"));
            return;
        }
        YgoNetworking.send(player, new Message.CareerState(open, p.careerCleared(), playable()));
    }

    private static int playable() {
        return Career.playable(CardDataReloader.catalog().sets().stream().toList(), ServerConfigLoader.unlockPolicy()::isSetUnlocked);
    }

    /** Le client ne demande qu'un palier : tout est revérifié dans {@link #challenge}. */
    public static void onChallenge(ServerPlayer player, Message.CareerChallenge msg) { challenge(player, msg.step()); }

    /** Défi d'un palier, depuis l'écran ou auprès du champion d'une arène. @return null si le duel a commencé, sinon la clé d'erreur (déjà envoyée) */
    public static String challenge(ServerPlayer player, int index) {
        PlayerProfile p = ProfileManager.get().online(player.getUUID()).orElse(null);
        if (p == null) return refuse(player, "ygocraft.command.error.profile_loading");
        Career.Step step = Career.step(index);
        if (step == null) return refuse(player, "ygocraft.career.closed");
        if (step.index() >= playable()) return refuse(player, "ygocraft.career.not_yet");
        int cleared = p.careerCleared();
        if (step.index() > cleared) {
            Career.Step next = Career.step(cleared);
            return refuse(player, "ygocraft.career.error.locked", next.duelist().name(),
                    Component.translatable(Career.eraOf(cleared).nameKey()));
        }
        var unlock = ServerConfigLoader.unlockPolicy();
        Career.Era era = Career.eraOf(step.index());
        Predicate<CardSetInfo> sets = s -> era.covers(s) && unlock.isSetUnlocked(s);
        server = player.level().getServer();
        var start = DuelManager.get().startCareerDuel(player, step.duelist().name(), step.level(), sets, step.card());
        if (start.errorKey() != null) return refuse(player, start.errorKey());
        if (start.duelId() != null) DUELS.put(start.duelId(), new Running(player.getUUID(), step.index()));
        if (step.index() < cleared) player.sendSystemMessage(Component.translatable("ygocraft.career.rematch"));
        return null;
    }

    private static String refuse(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable(key, args));
        return key;
    }

    private static void win(Running r) {
        PlayerProfile p = ProfileManager.get().online(r.player()).orElse(null);
        ServerPlayer player = server == null ? null : server.getPlayerList().getPlayer(r.player());
        if (p == null) return;
        Career.Step step = Career.step(r.step());
        p.lock().lock();
        try {
            if (p.careerCleared() != r.step()) return;          // palier rejoué : ni progression ni récompense
            p.setCareerCleared(r.step() + 1);                   // même sauvegarde que le don ci-dessous
        } finally {
            p.lock().unlock();
        }
        YgoEvents.CAREER_STEP_WON.invoker().onWin(r.player(), r.step());
        var given = YgoApi.get().grantOnce(r.player(), step.grantId(), step.money(), Map.of(),
                Map.of(Career.eraOf(r.step()).booster(), step.boosters()), "career");
        if (player != null) {
            if (given == YgoApi.GrantResult.APPLIED) player.sendSystemMessage(
                    Component.translatable("ygocraft.career.reward", step.money(), step.boosters()).withStyle(s -> s.withColor(0xFFD54F)));
            send(player, false);
        }
    }
}
