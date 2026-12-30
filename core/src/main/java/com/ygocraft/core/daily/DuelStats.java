package com.ygocraft.core.daily;

import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.DuelState;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/** Ce que chaque camp (0 et 1) a fait pendant un duel, relevé au fil des événements du moteur. */
public final class DuelStats {
    public enum Stat {
        DAMAGE, DAMAGE_TAKEN, BEST_HIT, BEST_TURN, SPECIAL, TRIBUTE, FUSION, RITUAL, SYNCHRO, XYZ, KILLS, SPELLS, TRAPS, EFFECTS
    }

    private final int[][] total = new int[2][Stat.values().length];
    private final int[] turnDamage = new int[2];

    public int get(int camp, Stat s) { return total[camp][s.ordinal()]; }

    public void accept(List<DuelEvent> events, DuelState state) {
        for (DuelEvent e : events) {
            switch (e) {
                case DuelEvent.TurnStarted t -> turnDamage[0] = turnDamage[1] = 0;
                case DuelEvent.BattleDamage d -> {
                    damage(d.player(), d.amount());
                    max(1 - d.player(), Stat.BEST_HIT, d.amount());
                }
                case DuelEvent.EffectDamage d -> damage(d.player(), d.amount());
                case DuelEvent.Summoned s -> {
                    if (s.type().isSpecial()) add(s.player(), Stat.SPECIAL, 1);
                    if (s.type() == SummonType.TRIBUTE) add(s.player(), Stat.TRIBUTE, 1);
                    if (s.type() == SummonType.FUSION) add(s.player(), Stat.FUSION, 1);
                    if (s.type() == SummonType.RITUAL) add(s.player(), Stat.RITUAL, 1);
                    if (s.type() == SummonType.SYNCHRO) add(s.player(), Stat.SYNCHRO, 1);
                    if (s.type() == SummonType.XYZ) add(s.player(), Stat.XYZ, 1);
                }
                case DuelEvent.CardDestroyed d -> {
                    var card = state.card(d.uid());
                    if (d.byBattle() && card != null) add(1 - card.owner, Stat.KILLS, 1);
                }
                case DuelEvent.ChainLinkAdded link -> {
                    var card = state.card(link.uid());
                    if (card == null) break;
                    if (card.data.isSpell()) add(link.player(), Stat.SPELLS, 1);
                    else if (card.data.isTrap()) add(link.player(), Stat.TRAPS, 1);
                    else add(link.player(), Stat.EFFECTS, 1);
                }
                default -> {}
            }
        }
    }

    private void damage(int victim, int amount) {
        add(victim, Stat.DAMAGE_TAKEN, amount);
        add(1 - victim, Stat.DAMAGE, amount);
        turnDamage[1 - victim] += amount;
        max(1 - victim, Stat.BEST_TURN, turnDamage[1 - victim]);
    }

    private void add(int camp, Stat s, int n) { total[camp][s.ordinal()] += n; }

    private void max(int camp, Stat s, int n) { total[camp][s.ordinal()] = Math.max(total[camp][s.ordinal()], n); }
}
