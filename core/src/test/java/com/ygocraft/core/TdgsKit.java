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

    /** Tour {@code t}, Main Phase 1, les deux mains vides : le départ de presque tous les tests de lot. */
    static RealDuel clean(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Monstre au Cimetière « Invoqué correctement » : un Xyz / Synchro / Fusion posé ainsi peut revenir (Rank-Up-Magic, Monster Reborn). */
    static CardInstance revivable(RealDuel d, String name, int p) {
        CardInstance c = d.grave(name, p);
        c.markProperlySummoned();
        return c;
    }

    static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    static CardInstance extra(RealDuel d, String name, int p) { return d.e.state().createCard(RealDuel.card(name), p, ZoneType.EXTRA_DECK); }

    /** Active un monstre Pendule de la main comme Échelle ({@code side} = PlayerState.PENDULUM_LEFT / RIGHT). */
    static CardInstance asScale(RealDuel d, int p, String name, int side) {
        CardInstance c = d.hand(name, p);
        d.ok(p, new Action.ActivatePendulumScale(c.uid, side));
        d.passAll();
        return c;
    }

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

    /** Carte face recto sur le Terrain, posée un tour précédent : Monstre en Attaque, Magie de Terrain, ou Magie / Piège. */
    static CardInstance field(RealDuel d, String name, int p) {
        var data = RealDuel.card(name);
        if (data.isMonster()) return d.monster(name, p);
        CardInstance c = data.isSpell() && data.spellType() == com.ygocraft.engine.card.SpellType.FIELD ? d.hand(name, p) : null;
        if (c != null) d.e.state().moveCard(c, ZoneType.FIELD_ZONE, p, 0);
        else c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }

    /** Avance jusqu'à la première décision de la prochaine Standby Phase (déclencheurs non réglés). */
    static void toUpkeep(RealDuel d) {
        int now = d.e.state().turnNumber();
        for (int i = 0; i < 100 && !(d.e.state().turnNumber() > now && d.e.state().phase() == Phase.STANDBY); i++)
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
    }

    /** Passe les fenêtres (déclencheurs obligatoires placés) jusqu'à la prochaine question « choisissez des cartes ». */
    static PendingDecision.SelectCards untilQuestion(RealDuel d) {
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        return (PendingDecision.SelectCards) d.decision();
    }

    /** Invocation Rituelle en cours : répond à la question des Sacrifices avec ces cartes. */
    static void ritualWith(RealDuel d, CardInstance... sacrifices) {
        var q = untilQuestion(d);
        d.ok(q.player(), new Action.Select(Arrays.stream(sacrifices).map(x -> x.uid).toList()));
    }

    /**
     * Résout tout : fenêtres passées, déclencheurs obligatoires placés (facultatifs refusés), choix = les cartes voulues parmi
     * les candidats, sinon les premières (boutons : le 1er).
     */
    static void resolveAll(RealDuel d, CardInstance... wanted) {
        for (int i = 0; i < 60; i++) {
            d.passAll();
            if (d.decision() instanceof PendingDecision.PlaceTrigger) d.settleOneForTest();
            else if (d.decision() instanceof PendingDecision.SelectCards q) {
                java.util.List<Integer> chosen = q.optionKeys().isEmpty() ? Arrays.stream(wanted).map(w -> w.uid)
                        .filter(q.candidates()::contains).limit(q.max()).toList() : java.util.List.of(0);
                if (chosen.size() < q.min()) chosen = q.candidates().subList(0, q.min());
                d.ok(q.player(), new Action.Select(chosen));
            } else return;
        }
    }

    static void setLifePoints(RealDuel d, int p, int value) { d.e.state().setLifePoints(p, value); }

    /** Ouvre une fenêtre de réponse à l'adversaire du joueur 0 (Main Phase ouverte : on passe à la phase suivante). */
    static void opponentWindow(RealDuel d) {
        if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
        d.windowFor(1 - d.e.state().turnPlayer());
    }

    /** Passe les fenêtres et répond à toutes les questions : les cartes prévues si proposées, sinon (ou boutons) le 1er choix. */
    static void answer(RealDuel d, CardInstance... picks) {
        java.util.List<Integer> wanted = new java.util.ArrayList<>(Arrays.stream(picks).map(x -> x.uid).toList());
        for (int i = 0; i < 20; i++) {
            d.passAll();
            if (!(d.decision() instanceof PendingDecision.SelectCards q)) return;
            var chosen = q.optionKeys().isEmpty() ? wanted.stream().filter(q.candidates()::contains).limit(q.max()).toList()
                    : java.util.List.of(0);
            if (chosen.size() < q.min()) chosen = q.candidates().subList(0, q.min());
            wanted.removeAll(chosen);
            d.ok(q.player(), new Action.Select(chosen));
        }
    }
}
