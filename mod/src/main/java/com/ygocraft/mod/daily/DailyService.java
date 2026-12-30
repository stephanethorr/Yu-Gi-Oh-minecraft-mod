package com.ygocraft.mod.daily;

import com.ygocraft.core.daily.DailyQuests;
import com.ygocraft.core.daily.DuelStats;
import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.mod.api.YgoEvents;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.duel.DuelManager;
import com.ygocraft.mod.profile.EconomyService;
import com.ygocraft.mod.profile.ProfileManager;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Défis quotidiens côté serveur : vérification à la fin des duels et liste {@code /ygo daily}. */
public final class DailyService {
    private DailyService() {}

    private static final Map<String, DuelStats> STATS = new HashMap<>();   // thread serveur seulement

    public static void init() {
        YgoEvents.DUEL_ACTION.register((duelId, events) -> DuelManager.get().session(duelId).ifPresent(
                s -> STATS.computeIfAbsent(duelId, k -> new DuelStats()).accept(events, s.engine().state())));
        YgoEvents.DUEL_ENDED.register((duelId, winner, reason) -> {
            onDuelEnd(duelId, reason);
            STATS.remove(duelId);
        });
        YgoEvents.PROFILE_READY.register(player -> {
            if (ServerConfigLoader.get().daily().enabled())
                player.sendSystemMessage(Component.translatable("ygocraft.daily.hint"));
        });
        // « ygo » est fusionné par Brigadier avec la commande principale
        CommandRegistrationCallback.EVENT.register((dispatcher, ctx, selection) -> dispatcher.register(Commands.literal("ygo")
                .then(Commands.literal("daily").executes(c -> list(c.getSource(), c.getSource().getPlayerOrException())))));
    }

    private static void onDuelEnd(String duelId, String reason) {
        var cfg = ServerConfigLoader.get().daily();
        var ended = DuelManager.get().countedDuel(duelId).orElse(null);          // null : annulé, entraînement, sans récompense
        if (!cfg.enabled() || ended == null) return;
        DuelSession s = ended.session();
        var state = s.engine().state();
        for (UUID member : s.duelists()) {
            var profile = ProfileManager.get().online(member).orElse(null);       // le bot n'a pas de profil
            if (profile == null) continue;
            int seat = s.seatOf(member);
            // 2v2 : les decks des deux coéquipiers comptent ensemble
            List<CardData> deck = state.allCards().stream().filter(c -> c.owner == seat && !c.isToken()).map(c -> c.data).toList();
            var summary = new DailyQuests.DuelSummary(state.winner() == seat, "surrender".equals(reason),
                    ended.vsDuelist(), state.turnNumber(), deck, STATS.getOrDefault(duelId, new DuelStats()), seat,
                    state.player(seat).lifePoints());
            for (var quest : DailyQuests.record(profile, cfg, LocalDate.now(), formatDate(), summary)) {
                if (quest.reward(cfg.reward()) > 0) EconomyService.reward(member, quest.reward(cfg.reward()), "ygocraft.economy.reward.daily_quest");
                YgoEvents.DAILY_QUEST_COMPLETED.invoker().onComplete(member, quest.id(), quest.reward(cfg.reward()));
            }
        }
    }

    private static LocalDate formatDate() { return ServerConfigLoader.get().unlock().formatDate(LocalDate.now()); }

    private static int list(CommandSourceStack src, ServerPlayer player) {
        var cfg = ServerConfigLoader.get().daily();
        if (!cfg.enabled()) {
            src.sendFailure(Component.translatable("ygocraft.daily.disabled"));
            return 0;
        }
        var profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        if (profile == null) {
            src.sendFailure(Component.translatable("ygocraft.command.error.profile_loading"));
            return 0;
        }
        LocalDate today = LocalDate.now();
        src.sendSuccess(() -> Component.translatable("ygocraft.daily.title", cfg.minTurns()), false);
        var quests = DailyQuests.of(today, formatDate(), cfg.count());
        for (var q : quests) {
            int done = DailyQuests.progress(profile, today, q.id());
            boolean complete = done >= q.target();
            Component what = Component.translatable("ygocraft.daily.quest." + q.label(),
                    q.arg() == null ? q.target() : Component.translatable(q.arg()));
            Component line = Component.translatable(complete ? "ygocraft.daily.done" : "ygocraft.daily.todo",
                    what, done, q.target(), q.reward(cfg.reward()), EconomyService.currencyName(player))
                    .withStyle(st -> st.withColor(complete ? 0x7FE08A : 0xF3E3BD));
            src.sendSuccess(() -> line, false);
        }
        return quests.size();
    }
}
