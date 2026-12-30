package com.ygocraft.mod.shadow;

import com.ygocraft.core.shadow.ShadowRules;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Sortie par la patience : après {@code timed_exit_minutes}, {@code /ygo shadow leave} sans duel. */
public final class TimedExit implements ShadowExit {
    @Override public boolean enabled(ShadowRules.Settings s) { return s.timedExit(); }

    @Override
    public void explain(ServerPlayer player, ShadowStore.Prisoner prisoner, ShadowRules.Settings s) {
        long left = s.timedExitMinutes() * 60L - prisoner.seconds();
        if (left <= 0) offer(player);
        else player.sendSystemMessage(Component.translatable("ygocraft.shadow.hint.timed", (left + 59) / 60));
    }

    @Override
    public void tick(ServerPlayer player, ShadowStore.Prisoner prisoner, ShadowRules.Settings s) {
        if (prisoner.seconds() == s.timedExitMinutes() * 60) offer(player);
    }

    private static void offer(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("ygocraft.shadow.timed.ready")
                .append(" ").append(Component.translatable("ygocraft.shadow.timed.button")
                        .withStyle(st -> st.withColor(0xFFD54F).withUnderlined(true)
                                .withClickEvent(new ClickEvent.RunCommand("/ygo shadow leave")))));
    }

    /** @return null si le joueur est sorti, sinon la clé d'erreur */
    static String leave(ServerPlayer player, ShadowStore.Prisoner prisoner, ShadowRules.Settings s) {
        if (!s.timedExit()) return "ygocraft.shadow.error.no_timed_exit";
        if (!s.timedExitOpen(prisoner.seconds())) return "ygocraft.shadow.error.too_soon";
        ShadowRealm.bringBack(player, prisoner);
        return null;
    }
}
