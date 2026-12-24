package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.Arrays;
import java.util.List;

/** Raccourcis des tests de cartes de TDGS. */
final class TdgsKit {
    private TdgsKit() {}

    static final BattlePosition ATK = BattlePosition.FACE_UP_ATTACK, DEF = BattlePosition.FACE_UP_DEFENSE, DOWN = BattlePosition.FACE_DOWN_DEFENSE;

    static RealDuel turn(int t) {
        RealDuel d = new RealDuel();
        d.advanceTo(t, Phase.MAIN1);
        return d;
    }

    static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    static CardInstance extra(RealDuel d, String name, int p) { return d.e.state().createCard(RealDuel.card(name), p, ZoneType.EXTRA_DECK); }

    static CardInstance onDeck(RealDuel d, String name, int p) { return d.e.state().createCard(RealDuel.card(name), p, ZoneType.DECK); }

    static void normal(RealDuel d, int p, CardInstance c, CardInstance... tributes) {
        d.ok(p, new Action.NormalSummon(c.uid, Arrays.stream(tributes).map(x -> x.uid).toList()));
    }

    static boolean tryNormal(RealDuel d, int p, CardInstance c) {
        return d.submit(p, new Action.NormalSummon(c.uid, List.of())).accepted();
    }

    static void procedure(RealDuel d, int p, CardInstance c, CardInstance... mats) {
        d.ok(p, new Action.ProcedureSummon(c.uid, Arrays.stream(mats).map(x -> x.uid).toList(), Action.ANY_ZONE));
        java.util.List<Integer> wanted = new java.util.ArrayList<>(Arrays.stream(mats).map(x -> x.uid).toList());
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards s; i++) {
            var chosen = wanted.stream().filter(s.candidates()::contains).limit(s.max()).toList();
            if (chosen.size() < s.min()) chosen = s.candidates().subList(0, s.min());
            wanted.removeAll(chosen);
            d.ok(s.player(), new Action.Select(chosen));
        }
    }

    static boolean tryProcedure(RealDuel d, int p, CardInstance c, CardInstance... mats) {
        return d.submit(p, new Action.ProcedureSummon(c.uid, Arrays.stream(mats).map(x -> x.uid).toList(), Action.ANY_ZONE)).accepted();
    }

    /** Va en Battle Phase (du tour courant) et déclare l'attaque ; {@code target} null = directe. Fenêtres encore ouvertes. */
    static void attack(RealDuel d, CardInstance attacker, CardInstance target) {
        if (d.e.state().phase() != Phase.BATTLE) d.toBattle(d.e.state().turnNumber());
        d.ok(d.e.state().turnPlayer(), new Action.DeclareAttack(attacker.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid));
    }

    /** Attend le déclencheur de {@code c} et l'active avec ces cibles. */
    static void fire(RealDuel d, CardInstance c, CardInstance... targets) {
        d.toTrigger(c);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(t.player(), new Action.Activate(c.uid, t.trigger().effectKey(), Arrays.stream(targets).map(x -> x.uid).toList()));
    }

    /** Choisit ces cartes au choix en cours (après avoir passé les fenêtres). */
    static void pick(RealDuel d, CardInstance... cards) {
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        var s = (PendingDecision.SelectCards) d.decision();
        d.ok(s.player(), new Action.Select(Arrays.stream(cards).map(x -> x.uid).toList()));
    }

    /** Répond à la question à boutons en cours par son n° (après avoir passé les fenêtres). */
    static void option(RealDuel d, int index) {
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        var s = (PendingDecision.SelectCards) d.decision();
        d.ok(s.player(), new Action.Select(java.util.List.of(index)));
    }

    /** Vide la main (elle est pleine de Beaver Warrior, qui fausse les conditions « depuis la main » et la limite de main). */
    static void emptyHand(RealDuel d, int p) {
        for (CardInstance c : java.util.List.copyOf(d.e.state().player(p).hand())) d.e.state().moveCard(c, ZoneType.DECK, p, -1);
    }
}
