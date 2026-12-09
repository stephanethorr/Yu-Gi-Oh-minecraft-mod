package com.ygocraft.core.millennium;

import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.summon.SummonType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Compteurs d'un duel en cours, par duelliste (en 2v2 : le joueur actif de son équipe au moment de l'action).
 * Rien n'est ajouté aux profils avant la fin du duel, et seulement s'il est valable
 * ({@link Millennium#countsForProgress}). Thread serveur.
 */
public final class MillenniumTally {
    private final Map<UUID, long[]> perPlayer = new HashMap<>();

    public void accept(DuelSession s, List<DuelEvent> events) {
        var state = s.engine().state();
        for (DuelEvent e : events) {
            switch (e) {
                case DuelEvent.BattleDamage d -> damage(s, d.player(), d.amount());
                case DuelEvent.EffectDamage d -> damage(s, d.player(), d.amount());
                case DuelEvent.Summoned sm when sm.type() == SummonType.TRIBUTE -> add(s.activeMember(sm.player()), Millennium.Stat.TRIBUTE_SUMMONS, 1);
                case DuelEvent.ChainLinkAdded link -> {
                    var card = state.card(link.uid());
                    if (card == null) break;
                    if (card.data.isTrap()) add(s.activeMember(link.player()), Millennium.Stat.TRAPS_USED, 1);
                    else if (card.data.isSpell()) add(s.activeMember(link.player()), Millennium.Stat.SPELLS_USED, 1);
                }
                default -> {}
            }
        }
    }

    private void damage(DuelSession s, int victim, int amount) {
        if (amount <= 0 || victim < 0 || victim > 1) return;
        add(s.activeMember(1 - victim), Millennium.Stat.DAMAGE_DEALT, amount);
        add(s.activeMember(victim), Millennium.Stat.DAMAGE_TAKEN, amount);
    }

    private void add(UUID player, Millennium.Stat stat, long n) {
        if (player == null) return;
        perPlayer.computeIfAbsent(player, u -> new long[Millennium.Stat.values().length])[stat.ordinal()] += n;
    }

    /**
     * Totaux à ajouter au profil de {@code player} à la fin du duel : compteurs du duel + 1 duel joué
     * (+ 1 victoire si {@code won}).
     */
    public long[] totalsFor(UUID player, boolean won) {
        long[] t = perPlayer.getOrDefault(player, new long[Millennium.Stat.values().length]).clone();
        t[Millennium.Stat.DUELS.ordinal()]++;
        if (won) t[Millennium.Stat.WINS.ordinal()]++;
        return t;
    }
}
