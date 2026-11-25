package com.ygocraft.core.duel;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelState;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.summon.SummonRules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Adversaire très simple pour tester en solo (pas une vraie IA) :
 * invoque son meilleur monstre, active ses Magies, attaque quand c'est rentable, passe sinon.
 * N'utilise que l'état autorisé à son siège… sauf qu'il lit l'état moteur directement : c'est
 * acceptable pour un bot de test côté serveur, jamais pour un client.
 */
public final class SimpleBot {
    private SimpleBot() {}

    public static Action choose(DuelEngine engine, int seat) {
        PendingDecision d = engine.pendingDecision();
        DuelState s = engine.state();
        return switch (d) {
            case PendingDecision.RespondWindow w -> respond(s, seat, w.activatable());
            case PendingDecision.PlaceTrigger t -> new Action.Activate(t.trigger().uid(), t.trigger().effectKey(),
                    pickTargets(s, seat, t.trigger()));
            case PendingDecision.OpenGameState o -> openState(engine, s, seat, o.activatable());
            case PendingDecision.DiscardExcess x ->                 // le bot garde ses premières cartes
                    new Action.Discard(x.handUids().subList(x.handUids().size() - x.count(), x.handUids().size()));
            case PendingDecision.SelectCards x -> new Action.Select(x.candidates().subList(0, x.min()));
            case PendingDecision.DuelOver o -> new Action.Pass();
        };
    }

    /** Répond seulement avec des effets qui ciblent l'adversaire (ex. Trap Hole). */
    private static Action respond(DuelState s, int seat, List<ActivatableEffect> options) {
        for (ActivatableEffect e : options) {
            List<Integer> targets = pickTargets(s, seat, e);
            boolean hitsOpponent = targets.stream().allMatch(t -> s.card(t).controller() != seat);
            if (targets.size() >= e.minTargets() && (e.maxTargets() == 0 || hitsOpponent))
                return new Action.Activate(e.uid(), e.effectKey(), targets);
        }
        return new Action.Pass();
    }

    private static Action openState(DuelEngine engine, DuelState s, int seat, List<ActivatableEffect> options) {
        PlayerState me = s.player(seat);
        if (s.phase() == Phase.MAIN1) {
            Optional<Action> summon = bestSummon(engine, me);
            if (summon.isPresent()) return summon.get();
            for (ActivatableEffect e : options) {
                CardInstance c = s.card(e.uid());
                if (!c.data.isSpell()) continue;
                List<Integer> targets = pickTargets(s, seat, e);
                if (targets.size() >= e.minTargets()) return new Action.Activate(e.uid(), e.effectKey(), targets);
            }
            for (CardInstance c : me.hand()) {
                if (c.data.isTrap() && me.freeSpellTrapZone() >= 0) return new Action.SetSpellTrap(c.uid);
            }
        }
        if (s.phase() == Phase.BATTLE && s.battleStep() == BattleStep.BATTLE) {
            Optional<Action> attack = bestAttack(engine, s, seat);
            if (attack.isPresent()) return attack.get();
        }
        return new Action.NextPhase();
    }

    private static Optional<Action> bestSummon(DuelEngine engine, PlayerState me) {
        if (me.normalSummonUsed()) return Optional.empty();
        List<CardInstance> fieldByAtk = new ArrayList<>(me.monsters());
        fieldByAtk.sort(Comparator.comparingInt(engine::effectiveAtk));
        return me.hand().stream()
                .filter(c -> SummonRules.canBeNormalSummoned(c.data))
                .filter(c -> {
                    int t = SummonRules.tributesRequired(c.data.monster().level());
                    return t == 0 ? me.freeMonsterZone() >= 0 : fieldByAtk.size() >= t;
                })
                .max(Comparator.comparingInt(c -> c.data.monster().atk()))
                .map(c -> {
                    int t = SummonRules.tributesRequired(c.data.monster().level());
                    List<Integer> tributes = fieldByAtk.subList(0, t).stream().map(m -> m.uid).toList();
                    return new Action.NormalSummon(c.uid, tributes);
                });
    }

    private static Optional<Action> bestAttack(DuelEngine engine, DuelState s, int seat) {
        if (s.turnNumber() <= 1) return Optional.empty();
        List<CardInstance> theirs = s.player(DuelState.opponentOf(seat)).monsters();
        for (CardInstance a : s.player(seat).monsters()) {
            if (a.position() != BattlePosition.FACE_UP_ATTACK || a.attacksThisTurn() > 0) continue;
            int atk = engine.effectiveAtk(a);
            if (theirs.isEmpty()) return Optional.of(new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT));
            Optional<CardInstance> target = theirs.stream()
                    .filter(t -> atk > (t.position().isAttack() ? engine.effectiveAtk(t)
                            : t.isFaceUp() ? engine.effectiveDef(t) : 1500))
                    .max(Comparator.comparingInt(engine::effectiveAtk));
            if (target.isPresent()) return Optional.of(new Action.DeclareAttack(a.uid, target.get().uid));
        }
        return Optional.empty();
    }

    /** Cibles : d'abord les cartes adverses, puis les siennes (ex. Équipement sur son propre monstre). */
    static List<Integer> pickTargets(DuelState s, int seat, ActivatableEffect e) {
        if (e.maxTargets() == 0) return List.of();
        List<Integer> sorted = new ArrayList<>(e.targetCandidates());
        CardInstance src = s.card(e.uid());
        boolean beneficial = src.data.isSpell() && src.data.spellType() == com.ygocraft.engine.card.SpellType.EQUIP;
        sorted.sort(Comparator.comparingInt(uid -> (s.card(uid).controller() == seat) != beneficial ? 1 : 0));
        return sorted.subList(0, Math.min(e.minTargets(), sorted.size()));
    }
}
