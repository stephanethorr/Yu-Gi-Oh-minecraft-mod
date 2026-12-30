package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** SECE, lot D : Infernoid, Yosenju (Magat, Tsujik), Pendulum Shift, Double Trap Hole. */
class SeceDTest {
    private static final String ANTRA = "Infernoid Antra", HARMADIK = "Infernoid Harmadik", PATRULEA = "Infernoid Patrulea",
            PIATY = "Infernoid Piaty", SEITSEMAS = "Infernoid Seitsemas", ATTONDEL = "Infernoid Attondel", ONUNCU = "Infernoid Onuncu",
            MAGAT = "Yosenju Magat", TSUJIK = "Yosenju Tsujik", KAMA3 = "Yosenju Kama 3", FILLER = "Beaver Warrior";

    private static boolean marked(RealDuel d, int p, CardInstance c, String key) {
        return d.e.viewFor(p).markersOf(c.uid).stream().anyMatch(m -> m.key().equals(key));
    }

    private static boolean blocked(RealDuel d, CardInstance c) { return marked(d, 0, c, DuelView.Marker.PROCEDURE_BLOCKED); }

    private static boolean canSummon(RealDuel d, CardInstance c) {
        return marked(d, 0, c, DuelView.Marker.PROCEDURE) && !blocked(d, c);
    }

    /** Invocation par procédure : les cartes bannies sont choisies à la question. */
    private static void bring(RealDuel d, CardInstance c, CardInstance... mats) {
        procedure(d, 0, c, mats);
        d.passAll();
    }

    // ------------------------------------------------------------------ procédure commune des Infernoid

    @Test
    void infernoid_un_materiel_depuis_la_main_ou_le_cimetiere() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance antra = d.hand(ANTRA, 0);
        assertFalse(canSummon(d, antra), "aucun Infernoid à bannir");
        assertFalse(tryNormal(d, 0, antra), "Invocation Normale interdite");
        CardInstance inHand = d.hand(HARMADIK, 0);
        assertTrue(canSummon(d, antra));
        CardInstance inGrave = d.grave(PATRULEA, 0);
        d.ok(0, new Action.ProcedureSummon(antra.uid, List.of(), Action.ANY_ZONE));
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(java.util.Set.of(inHand.uid, inGrave.uid), new java.util.HashSet<>(q.candidates()), "main + Cimetière");
        d.ok(0, new Action.Select(List.of(inHand.uid)));
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, antra));
        assertEquals(ZoneType.BANISHED, zone(d, inHand));
        assertEquals(ZoneType.GRAVEYARD, zone(d, inGrave));
    }

    @Test
    void infernoid_bloque_au_dessus_de_8_niveaux_de_monstres_a_effet() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance antra = d.hand(ANTRA, 0);
        d.grave(HARMADIK, 0);
        d.monster(PIATY, 0);                       // Niveau 5
        d.monster(HARMADIK, 0);                    // Niveau 3 : total 8, permis
        assertTrue(canSummon(d, antra));
        d.monster(ANTRA, 0);                       // total 10
        assertFalse(canSummon(d, antra));
        // Les monstres sans effet ne comptent pas
        RealDuel d2 = turn(1);
        emptyHand(d2, 0);
        CardInstance a2 = d2.hand(ANTRA, 0);
        d2.grave(HARMADIK, 0);
        d2.monster(FILLER, 0);
        d2.monster(FILLER, 0);
        d2.monster(FILLER, 0);
        assertTrue(canSummon(d2, a2));
    }

    @Test
    void infernoid_deux_materiels_et_invocation_depuis_le_cimetiere() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance piaty = d.grave(PIATY, 0);
        CardInstance one = d.grave(HARMADIK, 0);
        assertFalse(canSummon(d, piaty), "il faut 2 matériels ; la carte elle-même ne compte pas");
        CardInstance two = d.hand(ANTRA, 0);
        assertTrue(canSummon(d, piaty));
        bring(d, piaty, one, two);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, piaty));
        assertEquals(ZoneType.BANISHED, zone(d, one));
        assertEquals(ZoneType.BANISHED, zone(d, two));
    }

    @Test
    void infernoid_niveau_1_a_4_pas_depuis_le_cimetiere_et_jamais_ressuscites() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance antra = d.grave(ANTRA, 0);
        d.grave(HARMADIK, 0);
        assertFalse(marked(d, 0, antra, DuelView.Marker.PROCEDURE) && !blocked(d, antra), "Antra : main seulement");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        CardInstance attondel = d.grave(ATTONDEL, 0);
        attondel.markProperlySummoned();
        var offer = d.offer(0, reborn);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(attondel.uid), "« cannot be Special Summoned by other ways »");
    }

    @Test
    void onuncu_trois_materiels() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance onuncu = d.hand(ONUNCU, 0);
        CardInstance a = d.grave(ANTRA, 0), b = d.grave(HARMADIK, 0);
        assertFalse(canSummon(d, onuncu));
        CardInstance c = d.grave(PATRULEA, 0);
        bring(d, onuncu, a, b, c);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, onuncu));
    }

    // ------------------------------------------------------------------ Antra, Harmadik, Patrulea

    @Test
    void antra_renvoie_une_carte_adverse_face_recto_une_fois() {
        RealDuel d = turn(1);
        CardInstance antra = d.monster(ANTRA, 0);
        CardInstance foe = d.monster(FILLER, 1), hidden = d.setCard("Trap Hole", 1), mine = d.monster(FILLER, 0);
        var offer = d.offer(0, antra, "inf_bounce").orElseThrow();
        assertTrue(offer.targetCandidates().contains(foe.uid));
        assertFalse(offer.targetCandidates().contains(hidden.uid), "face verso");
        assertFalse(offer.targetCandidates().contains(mine.uid), "adversaire seulement");
        d.activate(0, antra, "inf_bounce", foe);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, foe));
        d.monster(FILLER, 1);
        assertTrue(d.offer(0, antra, "inf_bounce").isEmpty(), "une fois par tour");
    }

    @Test
    void antra_bannit_au_cimetiere_adverse_seulement_au_tour_adverse() {
        RealDuel d = turn(1);
        CardInstance antra = d.monster(ANTRA, 0), fodder = d.monster(FILLER, 0);
        CardInstance theirs = d.grave(FILLER, 1), mine = d.grave(FILLER, 0);
        assertTrue(d.offer(0, antra, "inf_exile").isEmpty(), "pas à votre tour (Antra)");
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        var offer = d.offer(0, antra, "inf_exile").orElseThrow();
        assertTrue(offer.targetCandidates().contains(theirs.uid));
        assertFalse(offer.targetCandidates().contains(mine.uid));
        d.activate(0, antra, "inf_exile", theirs);
        pick(d, fodder);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
    }

    @Test
    void antra_peut_se_sacrifier_lui_meme_et_la_cible_partie_ne_fait_rien() {
        RealDuel d = turn(2);
        CardInstance antra = d.monster(ANTRA, 0);
        CardInstance theirs = d.grave(FILLER, 1);
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        d.activate(0, antra, "inf_exile", theirs);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, antra);
        d.e.state().moveCard(theirs, ZoneType.HAND, 1, -1);          // partie avant la résolution
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, antra));
    }

    @Test
    void harmadik_detruit_un_monstre_et_ne_peut_plus_attaquer() {
        RealDuel d = turn(3);
        CardInstance h = d.monster(HARMADIK, 0);
        CardInstance mine = d.monster(FILLER, 0), foe = d.monster(FILLER, 1, BattlePosition.FACE_DOWN_DEFENSE);
        var offer = d.offer(0, h, "inf_smite").orElseThrow();
        assertTrue(offer.targetCandidates().contains(mine.uid), "n'importe quel monstre du Terrain");
        assertTrue(offer.targetCandidates().contains(foe.uid));
        d.activate(0, h, "inf_smite", foe);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        d.monster(FILLER, 1);
        assertTrue(d.offer(0, h, "inf_smite").isEmpty(), "une fois par tour");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(h.uid, d.e.state().player(1).monsters().getFirst().uid)).accepted(),
                "ne peut pas attaquer ce tour");
    }

    @Test
    void harmadik_ayant_attaque_ne_peut_plus_activer() {
        RealDuel d = turn(3);
        CardInstance h = d.monster(HARMADIK, 0);
        d.monster(FILLER, 1);
        d.monster(FILLER, 1);
        d.toBattle(3);
        attack(d, h, d.e.state().player(1).monsters().getFirst());
        d.passAll();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertTrue(d.offer(0, h, "inf_smite").isEmpty());
    }

    @Test
    void patrulea_detruit_une_magie_piege() {
        RealDuel d = turn(1);
        CardInstance p = d.monster(PATRULEA, 0);
        assertTrue(d.offer(0, p, "inf_shatter").isEmpty(), "aucune Magie/Piège");
        CardInstance trap = d.setCard("Trap Hole", 1);
        CardInstance foe = d.monster(FILLER, 1);
        var offer = d.offer(0, p, "inf_shatter").orElseThrow();
        assertFalse(offer.targetCandidates().contains(foe.uid));
        d.activate(0, p, "inf_shatter", trap);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    // ------------------------------------------------------------------ Piaty, Seitsemas, Attondel, Onuncu

    @Test
    void piaty_dommages_en_attaquant_un_monstre_envoie_une_carte_au_hasard() {
        RealDuel d = turn(3);
        CardInstance piaty = d.monster(PIATY, 0);
        CardInstance foe = d.monster(FILLER, 1);
        emptyHand(d, 1);
        CardInstance card = d.hand(FILLER, 1);
        d.toBattle(3);
        attack(d, piaty, foe);
        fire(d, piaty);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, card));
    }

    @Test
    void piaty_attaque_directe_ne_declenche_pas() {
        RealDuel d = turn(3);
        CardInstance piaty = d.monster(PIATY, 0);
        int before = d.handSize(1);
        d.toBattle(3);
        attack(d, piaty, null);
        d.settle();
        d.passAll();
        assertEquals(before, d.handSize(1));
    }

    @Test
    void seitsemas_bannit_une_carte_a_la_fin_de_la_battle_phase() {
        RealDuel d = turn(3);
        CardInstance s = d.monster(SEITSEMAS, 0);
        CardInstance foe = d.monster(FILLER, 1), trap = d.setCard("Trap Hole", 1);
        d.toBattle(3);
        attack(d, s, foe);
        d.passAll();
        d.ok(0, new Action.NextPhase());
        fire(d, s);
        pick(d, trap);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, trap));
    }

    @Test
    void seitsemas_sans_avoir_attaque_de_monstre_rien() {
        RealDuel d = turn(3);
        CardInstance s = d.monster(SEITSEMAS, 0);
        d.setCard("Trap Hole", 1);
        d.toBattle(3);
        attack(d, s, null);
        d.settle();
        for (int i = 0; i < 40 && d.e.state().turnNumber() == 3 && d.e.state().phase() != Phase.END; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t) assertNotEquals(s.uid, t.trigger().uid(), "pas de déclencheur");
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase()); else d.settleOneForTest();
        }
    }

    @Test
    void attondel_seconde_attaque_une_seule_fois() {
        RealDuel d = turn(3);
        CardInstance a = d.monster(ATTONDEL, 0);
        CardInstance x = d.monster(FILLER, 1), y = d.monster(FILLER, 1), z = d.monster(FILLER, 1);
        d.toBattle(3);
        attack(d, a, x);
        fire(d, a);
        d.passAll();
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) d.settleOneForTest();
        attack(d, a, y);
        d.passAll();
        d.settle();
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) d.settleOneForTest();
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
        assertFalse(d.submit(0, new Action.DeclareAttack(a.uid, z.uid)).accepted(), "pas de troisième attaque");
    }

    @Test
    void attondel_refuse_le_declencheur_pas_de_seconde_attaque() {
        RealDuel d = turn(3);
        CardInstance a = d.monster(ATTONDEL, 0);
        CardInstance x = d.monster(FILLER, 1), y = d.monster(FILLER, 1);
        d.toBattle(3);
        attack(d, a, x);
        d.passAll();
        d.settle();
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) d.settleOneForTest();
        assertFalse(d.submit(0, new Action.DeclareAttack(a.uid, y.uid)).accepted());
    }

    @Test
    void onuncu_detruit_tous_les_autres_monstres_quand_invoque() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance onuncu = d.hand(ONUNCU, 0);
        CardInstance a = d.grave(ANTRA, 0), b = d.grave(HARMADIK, 0), c = d.grave(PATRULEA, 0);
        CardInstance mine = d.monster(FILLER, 0), foe = d.monster(FILLER, 1);
        procedure(d, 0, onuncu, a, b, c);
        fire(d, onuncu);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, onuncu));
    }

    @Test
    void onuncu_annule_une_magie_et_la_bannit() {
        RealDuel d = turn(2);
        CardInstance onuncu = d.monster(ONUNCU, 0), fodder = d.monster(FILLER, 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        int hand = d.handSize(1);
        d.activate(1, pot);
        d.windowFor(0);
        d.activate(0, onuncu, "inf_negate");
        pick(d, fodder);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, pot));
        assertEquals(hand - 1, d.handSize(1), "pas de pioche");
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
    }

    @Test
    void onuncu_ne_repond_pas_a_un_effet_de_monstre() {
        RealDuel d = turn(1);
        CardInstance onuncu = d.monster(ONUNCU, 1);
        CardInstance antra = d.monster(ANTRA, 0);
        CardInstance foe = d.monster(FILLER, 1);
        d.activate(0, antra, "inf_bounce", foe);
        d.windowFor(1);
        assertTrue(d.offer(1, onuncu, "inf_negate").isEmpty());
    }

    // ------------------------------------------------------------------ Yosenju Magat / Tsujik

    @Test
    void magat_invoque_un_yosenju_du_deck() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance m = d.hand(MAGAT, 0), fodder1 = d.monster(FILLER, 0);
        CardInstance kama = onDeck(d, KAMA3, 0), other = onDeck(d, MAGAT, 0);
        normal(d, 0, m, fodder1);
        fire(d, m);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards s) {
            assertFalse(s.candidates().contains(other.uid), "« except Yosenju Magat »");
            pick(d, kama);
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kama));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m), "Invoqué Normalement : reste");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kama), "Kama 3 ne rentre que s'il a été Invoqué Normalement");
    }

    @Test
    void magat_invoque_specialement_rentre_a_la_end_phase() {
        RealDuel d = turn(1);
        CardInstance magat = d.hand(MAGAT, 0);
        d.e.state().moveCard(magat, ZoneType.GRAVEYARD, 0, -1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, magat);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, magat));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, magat));
    }

    @Test
    void tsujik_normal_rentre_a_la_end_phase_et_boost_cible() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance t = d.hand(TSUJIK, 0);
        CardInstance other = d.monster(FILLER, 0), foeYosen = d.monster(MAGAT, 1);
        normal(d, 0, t);
        d.passAll();
        var offer = d.offer(0, t, "yos_blade_field").orElseThrow();
        assertTrue(offer.targetCandidates().contains(foeYosen.uid), "n'importe quel « Yosenju » du Terrain");
        assertFalse(offer.targetCandidates().contains(other.uid));
        d.activate(0, t, "yos_blade_field", t);
        d.passAll();
        assertEquals(2000, d.atk(t));
        assertTrue(d.offer(0, t, "yos_blade_field").isEmpty(), "une fois par tour");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, t));
    }

    @Test
    void tsujik_defausse_pendant_la_damage_step() {
        RealDuel d = turn(3);
        CardInstance t = d.hand(TSUJIK, 0);
        CardInstance mine = d.monster(MAGAT, 0), foe = d.monster("Summoned Skull", 1);       // 2000 contre 2500
        assertTrue(d.offer(0, t, "yos_blade_hand").isEmpty(), "pas hors combat");
        d.toBattle(3);
        attack(d, mine, foe);
        boolean used = false;
        for (int i = 0; i < 30 && !used; i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w && w.player() == 0 && d.offer(0, t, "yos_blade_hand").isPresent()
                    && d.e.state().damageTiming() != null) {
                d.activate(0, t, "yos_blade_hand");
                used = true;
            } else d.settleOneForTest();
        }
        assertTrue(used, "proposé en Damage Step");
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, t));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "3000 bat 2500");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void tsujik_main_pas_sans_combat_contre_un_monstre() {
        RealDuel d = turn(3);
        CardInstance t = d.hand(TSUJIK, 0);
        CardInstance mine = d.monster(MAGAT, 0);
        d.toBattle(3);
        attack(d, mine, null);
        for (int i = 0; i < 15 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            assertTrue(d.offer(0, t, "yos_blade_hand").isEmpty());
            d.settleOneForTest();
        }
    }

    // ------------------------------------------------------------------ Pendulum Shift

    private static CardInstance scale(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.activate(p, c);
        d.passAll();
        return c;
    }

    @Test
    void pendulum_shift_change_l_echelle_pour_ce_tour() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance shift = d.hand("Pendulum Shift", 0);
        assertTrue(d.offer(0, shift).isEmpty(), "aucune carte en zone Pendule");
        CardInstance r = scale(d, "Yosenju Shinchu R", 0);
        int printed = d.e.pendulumScale(r.uid);
        var offer = d.offer(0, shift).orElseThrow();
        assertTrue(offer.targetCandidates().contains(r.uid));
        d.activate(0, shift, r);
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(9, q.candidates().size(), "10 Échelles moins l'actuelle");
        option(d, 0);
        d.passAll();
        assertEquals(printed == 1 ? 2 : 1, d.e.pendulumScale(r.uid));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(printed, d.e.pendulumScale(r.uid), "fin du tour");
    }

    // ------------------------------------------------------------------ Double Trap Hole

    @Test
    void double_trappe_bannit_les_monstres_invoques_specialement_en_defense() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Double Trap Hole", 1);
        CardInstance dead = d.grave(FILLER, 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, dead);
        d.passAll();
        option(d, 1);
        d.windowFor(1);
        d.activate(1, trap);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, dead));
    }

    @Test
    void double_trappe_pas_pour_une_attaque_ni_une_invocation_normale() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Double Trap Hole", 1);
        CardInstance dead = d.grave(FILLER, 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, dead);
        d.passAll();
        option(d, 0);
        d.assertNeverOffered(1, trap);
        emptyHand(d, 0);
        CardInstance w = d.hand(FILLER, 0);
        d.ok(0, new Action.SetMonster(w.uid, List.of()));
        d.assertNeverOffered(1, trap);
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void pendulum_shift_sur_l_echelle_adverse_et_cible_partie() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance theirs = d.hand("Yosenju Shinchu L", 1);
        d.e.state().moveCard(theirs, ZoneType.SPELL_TRAP_ZONE, 1, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT);
        theirs.setFaceUp(true);
        CardInstance shift = d.hand("Pendulum Shift", 0);
        int printed = d.e.pendulumScale(theirs.uid);
        d.activate(0, shift, theirs);
        option(d, 8);                                              // 10
        d.passAll();
        assertEquals(10, d.e.pendulumScale(theirs.uid));
        CardInstance shift2 = d.hand("Pendulum Shift", 0);
        d.activate(0, shift2, theirs);
        option(d, 0);
        d.e.state().moveCard(theirs, ZoneType.HAND, 1, -1);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, theirs));
        assertNotNull(Integer.valueOf(printed));
    }

    @Test
    void double_trappe_monstre_invoque_face_verso() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Double Trap Hole", 1);
        CardInstance dead = d.grave(FILLER, 0);
        CardInstance theirDead = d.grave(FILLER, 1);
        CardInstance grave = d.hand("The Shallow Grave", 0);
        var offer = d.offer(0, grave).orElseThrow();
        d.activate(0, grave, java.util.stream.Stream.of(dead, theirDead).filter(c -> offer.targetCandidates().contains(c.uid)).toArray(CardInstance[]::new));
        for (int i = 0; i < 8 && d.offer(1, trap).isEmpty(); i++) d.settleOneForTest();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, dead).position());
        d.activate(1, trap);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, dead));
    }

    @Test
    void double_trappe_monstre_repassse_en_attaque_avant_la_resolution() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Double Trap Hole", 1);
        CardInstance dead = d.grave(FILLER, 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, dead);
        d.passAll();
        option(d, 1);
        d.windowFor(1);
        d.activate(1, trap);
        d.e.state().card(dead.uid).setPosition(BattlePosition.FACE_UP_ATTACK);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead), "« currently in Defense Position »");
    }

    @Test
    void magat_sans_cible_dans_le_deck_ou_sans_place_rien() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance m = d.hand(MAGAT, 0);
        d.monster(FILLER, 0);
        normal(d, 0, m, d.e.state().player(0).monsters().getFirst());
        d.settle();
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
    }

    @Test
    void infernoid_annule_par_skill_drain() {
        RealDuel d = turn(1);
        CardInstance antra = d.monster(ANTRA, 0), foe = d.monster(FILLER, 1);
        CardInstance drain = d.setCard("Skill Drain", 1);
        d.activate(0, antra, "inf_bounce", foe);
        d.windowFor(1);
        d.activate(1, drain);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "effet annulé à la résolution");
    }
}
