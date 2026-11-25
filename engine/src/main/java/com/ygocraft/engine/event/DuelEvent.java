package com.ygocraft.engine.event;

import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

/**
 * Ce qui s'est passé. Les événements ne contiennent que des {@code uid} : le mod les
 * convertit en paquets filtrés par observateur (un spectateur ne voit pas quelle carte est piochée).
 */
public sealed interface DuelEvent {
    record TurnStarted(int turn, int player) implements DuelEvent {}
    record PhaseChanged(Phase phase, BattleStep step, DamageStepTiming timing) implements DuelEvent {}
    record CardDrawn(int player, int uid) implements DuelEvent {}
    record CardMoved(int uid, ZoneType from, ZoneType to) implements DuelEvent {}
    record Summoned(int uid, int player, SummonType type) implements DuelEvent {}
    record MonsterSet(int uid, int player) implements DuelEvent {}
    record SpellTrapSet(int uid, int player) implements DuelEvent {}
    record PositionChanged(int uid, BattlePosition position) implements DuelEvent {}
    record ChainLinkAdded(int number, int uid, String effectKey, int player) implements DuelEvent {}
    record ChainLinkResolved(int number, int uid, boolean fizzled) implements DuelEvent {}
    record ChainResolved() implements DuelEvent {}
    record PriorityPassed(int player) implements DuelEvent {}
    record AttackDeclared(int attackerUid, int targetUid) implements DuelEvent {}
    record BattleDamage(int player, int amount) implements DuelEvent {}
    record CardDestroyed(int uid, boolean byBattle) implements DuelEvent {}
    record LifePointsChanged(int player, int oldLp, int newLp) implements DuelEvent {}
    record DuelEnded(int winner, String reason) implements DuelEvent {}
    /** L'attaque n'a pas lieu (le nombre de monstres adverses a changé) : l'attaquant peut redéclarer. */
    record AttackReplay(int attackerUid) implements DuelEvent {}
    /** Carte défaussée pour la limite de main (End Phase). */
    record CardDiscarded(int uid, int player) implements DuelEvent {}
    /** Monstre Pendule activé comme Échelle (zone Pendule 0 ou 4). */
    record PendulumScaleActivated(int uid, int player, int zone) implements DuelEvent {}
}
