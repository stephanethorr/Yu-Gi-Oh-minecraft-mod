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

/** The Secret Forces, lot D : les « Yosenju ». */
class ThsfDTest {
    private static final String DAIBAK = "Mayosenju Daibak", MISAK = "Yosenju Misak", KAMA1 = "Yosenju Kama 1", KAMA2 = "Yosenju Kama 2",
            KAMA3 = "Yosenju Kama 3", L = "Yosenju Shinchu L", R = "Yosenju Shinchu R", GROUNDS = "Yosen Training Grounds",
            MOVE = "Yosenjus' Secret Move", FILLER = "Beaver Warrior";

    private static CardInstance scale(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.activate(p, c);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, c));
        return c;
    }

    private static void pendulum(RealDuel d, CardInstance... cards) {
        d.ok(0, new Action.PendulumSummon(java.util.Arrays.stream(cards).map(c -> c.uid).toList(), List.of()));
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(0, new Action.Select(List.of()));
    }

    private static void toEnd(RealDuel d) { d.advanceTo(d.e.state().turnNumber() + 1, Phase.MAIN1); }

    // ------------------------------------------------------------------ Kama 1 / 2 / 3

    @Test
    void kama_1_enchaine_une_invocation_normale_d_un_autre_yosenju() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance k1 = d.hand(KAMA1, 0), k1bis = d.hand(KAMA1, 0), k2 = d.hand(KAMA2, 0), other = d.hand(FILLER, 0);
        normal(d, 0, k1);
        fire(d, k1);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(k2.uid), q.candidates(), "un « Yosenju » de la main, pas Kama 1");
        pick(d, k2);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k2));
        assertEquals(ZoneType.HAND, zone(d, k1bis));
        assertEquals(ZoneType.HAND, zone(d, other));
        // Kama 2 enchaîne à son tour, mais il n'y a rien d'autre : pas de déclencheur ; les deux rentrent à la End Phase
        d.settle();
        toEnd(d);
        assertEquals(ZoneType.HAND, zone(d, k1));
        assertEquals(ZoneType.HAND, zone(d, k2));
    }

    @Test
    void kama_1_renvoie_une_carte_adverse_une_fois_tant_qu_il_est_face_recto() {
        RealDuel d = turn(1);
        CardInstance k1 = d.monster(KAMA1, 0);
        CardInstance foe = d.monster(FILLER, 1), hidden = d.setCard("Trap Hole", 1);
        assertTrue(d.offer(0, k1, "yos_gust").isEmpty(), "pas d'autre « Yosenju »");
        d.monster(KAMA2, 0);
        var offer = d.offer(0, k1, "yos_gust").orElseThrow();
        assertFalse(offer.targetCandidates().contains(hidden.uid));
        d.activate(0, k1, "yos_gust", foe);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, foe));
        d.monster(FILLER, 1);
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.offer(0, k1, "yos_gust").isEmpty(), "plus jamais tant qu'il reste face recto");
    }

    @Test
    void kama_2_attaque_directement_dommages_divises_par_2() {
        RealDuel d = turn(3);
        CardInstance k2 = d.monster(KAMA2, 0);
        d.monster("Summoned Skull", 1);
        d.toBattle(3);
        int lp = d.lp(1);
        attack(d, k2, null);
        d.passAll();
        d.settle();
        assertEquals(lp - 900, d.lp(1));
    }

    @Test
    void kama_2_adversaire_sans_monstre_dommages_entiers() {
        RealDuel d = turn(3);
        CardInstance k2 = d.monster(KAMA2, 0);
        d.toBattle(3);
        int lp = d.lp(1);
        attack(d, k2, null);
        d.passAll();
        d.settle();
        assertEquals(lp - 1800, d.lp(1));
    }

    @Test
    void kama_3_cherche_quand_un_autre_yosenju_inflige_des_dommages() {
        RealDuel d = turn(3);
        CardInstance k3 = d.monster(KAMA3, 0), k1 = d.monster(KAMA1, 0);
        CardInstance wanted = onDeck(d, MOVE, 0), self = onDeck(d, KAMA3, 0);
        d.toBattle(3);
        attack(d, k1, null);
        fire(d, k3);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertTrue(q.candidates().contains(wanted.uid));
        assertFalse(q.candidates().contains(self.uid), "sauf Kama 3");
        pick(d, wanted);
        assertEquals(ZoneType.HAND, zone(d, wanted));
    }

    @Test
    void kama_3_pas_pour_ses_propres_dommages() {
        RealDuel d = turn(3);
        CardInstance k3 = d.monster(KAMA3, 0);
        onDeck(d, MOVE, 0);
        d.toBattle(3);
        attack(d, k3, null);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t) assertNotEquals(k3.uid, t.trigger().uid());
            d.settleOneForTest();
        }
    }

    // ------------------------------------------------------------------ Misak

    @Test
    void misak_detruit_au_debut_de_la_damage_step_un_non_vent() {
        RealDuel d = turn(3);
        CardInstance m = d.monster(MISAK, 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);        // 3000 LUMIÈRE
        d.toBattle(3);
        attack(d, m, big);
        fire(d, m);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
    }

    @Test
    void misak_pas_contre_un_vent_ni_un_monstre_face_verso() {
        RealDuel d = turn(3);
        CardInstance m = d.monster(MISAK, 0);
        CardInstance wind = d.monster(KAMA1, 1);
        d.toBattle(3);
        attack(d, m, wind);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t) assertNotEquals(m.uid, t.trigger().uid());
            d.settleOneForTest();
        }
    }

    @Test
    void misak_invoque_par_pendule_detruit_puis_rentre() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        scale(d, L, 0);
        scale(d, R, 0);
        CardInstance high = d.hand(MISAK, 0);
        CardInstance trap = d.setCard("Trap Hole", 1);
        d.e.state().player(0).setPendulumSummonUsed(false);
        // Échelles 3 et 5 : Niveau 4 seulement ; on monte R à 11 pour permettre le Niveau 6
        CardInstance r = d.e.state().player(0).pendulumScales().get(1);
        d.activate(0, r, "pend_yos_surge");
        d.passAll();
        assertEquals(11, d.e.pendulumScale(r.uid));
        pendulum(d, high);
        fire(d, high, trap);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        d.settle();
        toEnd(d);
        assertEquals(ZoneType.HAND, zone(d, high));
    }

    // ------------------------------------------------------------------ Daibak

    @Test
    void daibak_seulement_par_pendule_ou_normalement() {
        RealDuel d = turn(1);
        CardInstance daibak = d.hand(DAIBAK, 0);
        daibak.markProperlySummoned();
        d.e.state().moveCard(daibak, ZoneType.GRAVEYARD, 0, -1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(daibak.uid));
    }

    @Test
    void daibak_par_pendule_renvoie_deux_cartes_et_attaque_plus_300() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance l = scale(d, L, 0);
        CardInstance r = scale(d, R, 0);
        d.activate(0, r, "pend_yos_surge");
        d.passAll();
        CardInstance daibak = d.hand(DAIBAK, 0);
        CardInstance a = d.monster(FILLER, 1), b = d.setCard("Trap Hole", 1);
        pendulum(d, daibak);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, daibak));
        fire(d, daibak, a, b);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        d.settle();
        toEnd(d);
        assertEquals(ZoneType.HAND, zone(d, daibak), "Invoqué Spécialement : rentre");
    }

    @Test
    void daibak_invocation_pendule_non_annulable() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        scale(d, L, 0);
        CardInstance r = scale(d, R, 0);
        d.activate(0, r, "pend_yos_surge");
        d.passAll();
        CardInstance daibak = d.hand(DAIBAK, 0);
        CardInstance judgment = d.setCard("Solemn Judgment", 1);
        pendulum(d, daibak);
        assertTrue(d.offer(1, judgment).isEmpty(), "Jugement Solennel ne peut pas annuler l'Invocation");
    }

    @Test
    void daibak_zone_pendule_plus_300_aux_attaques_de_yosenju() {
        RealDuel d = turn(3);
        scale(d, DAIBAK, 0);
        CardInstance k = d.monster(KAMA1, 0), foe = d.monster(FILLER, 1);
        d.toBattle(3);
        CardInstance ds = d.e.state().player(0).pendulumScales().getFirst();
        attack(d, k, foe);
        fire(d, ds);
        d.passAll();
        assertEquals(1900, d.atk(k));
    }

    // ------------------------------------------------------------------ Shinchu L / R

    @Test
    void shinchu_l_passe_en_defense_et_protege_des_cibles_adverses() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance l = d.hand(L, 0), k = d.monster(KAMA1, 0);
        normal(d, 0, l);
        d.settle();
        d.passAll();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, l).position());
        d.advanceTo(2, Phase.MAIN1);
        CardInstance bury = d.hand("Fissure", 1);
        CardInstance smash = d.hand("Smashing Ground", 1);
        CardInstance crush = d.hand("Book of Moon", 1);
        var offer = d.offer(1, crush).orElseThrow();
        assertFalse(offer.targetCandidates().contains(k.uid), "Kama 1 ne peut pas être ciblé");
        assertTrue(offer.targetCandidates().contains(l.uid), "sauf Shinchu L lui-même");
        assertNotNull(bury);
        assertNotNull(smash);
    }

    @Test
    void shinchu_l_pendule_se_detruit_a_la_place_au_combat_et_par_effet() {
        RealDuel d = turn(3);
        CardInstance l = scale(d, L, 0);
        CardInstance k = d.monster(KAMA1, 0), foe = d.monster("Summoned Skull", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        attack(d, foe, k);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        pick(d, l);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k), "sauvé");
        assertEquals(ZoneType.EXTRA_DECK, zone(d, l), "Pendule détruit : Extra Deck");
    }

    @Test
    void shinchu_l_une_destruction_multiple_sauve_tout_le_monde() {
        RealDuel d = turn(1);
        CardInstance l = scale(d, L, 0);
        CardInstance a = d.monster(KAMA1, 0), b = d.monster(KAMA2, 0), filler = d.monster(FILLER, 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(l.uid), q.candidates());
        pick(d, l);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, filler), "pas un « Yosenju »");
        assertEquals(ZoneType.EXTRA_DECK, zone(d, l));
    }

    @Test
    void shinchu_l_refus_sur_destruction_multiple_pas_de_seconde_question() {
        RealDuel d = turn(1);
        CardInstance l = scale(d, L, 0);
        CardInstance a = d.monster(KAMA1, 0), b = d.monster(KAMA2, 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Dark Hole", 1));
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(List.of()));
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.SelectCards, "refusé une fois pour toute la destruction");
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, l));
    }

    @Test
    void shinchu_l_refuse_le_remplacement() {
        RealDuel d = turn(1);
        CardInstance l = scale(d, L, 0);
        CardInstance a = d.monster(KAMA1, 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(List.of()));
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, l));
    }

    @Test
    void shinchu_r_les_autres_yosenju_ne_peuvent_pas_etre_attaques() {
        RealDuel d = turn(3);
        CardInstance r = d.monster(R, 1, DEF), k = d.monster(KAMA1, 1);
        CardInstance mine = d.monster("Summoned Skull", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(mine.uid, k.uid)).accepted());
        assertFalse(d.submit(0, new Action.DeclareAttack(mine.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertTrue(d.submit(0, new Action.DeclareAttack(mine.uid, r.uid)).accepted());
    }

    @Test
    void shinchu_r_echelle_11_seulement_avec_un_yosenju_et_bloque_les_autres() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance r = scale(d, R, 0);
        assertTrue(d.offer(0, r, "pend_yos_surge").isEmpty(), "pas de « Yosenju » dans l'autre zone");
        scale(d, L, 0);
        d.activate(0, r, "pend_yos_surge");
        d.passAll();
        assertEquals(11, d.e.pendulumScale(r.uid));
        CardInstance other = d.grave(FILLER, 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(other.uid), "non « Yosenju » interdit");
        assertTrue(d.offer(0, r, "pend_yos_surge").isEmpty());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(5, d.e.pendulumScale(r.uid));
    }

    // ------------------------------------------------------------------ Training Grounds

    private static int counters(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals("shown_counter")).mapToInt(DuelView.Marker::value).sum();
    }

    @Test
    void terrain_d_entrainement_compte_et_depense_les_compteurs() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance g = d.hand(GROUNDS, 0);
        d.activate(0, g);
        d.passAll();
        assertTrue(d.offer(0, g, "grounds#blade").isEmpty(), "aucun compteur");
        CardInstance k1 = d.hand(KAMA1, 0);
        normal(d, 0, k1);
        d.settle();
        d.passAll();
        assertEquals(1, counters(d, g));
        assertTrue(d.offer(0, g, "grounds#call").isEmpty(), "il en faut 3");
        d.activate(0, g, "grounds#blade");
        d.passAll();
        assertEquals(1900, d.atk(k1));
        assertEquals(0, counters(d, g));
        assertTrue(d.offer(0, g, "grounds#call").isEmpty());
    }

    @Test
    void terrain_d_entrainement_trois_compteurs_cherche() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance g = d.hand(GROUNDS, 0);
        d.activate(0, g);
        d.passAll();
        for (int i = 0; i < 3; i++) {
            CardInstance k = d.hand(i == 0 ? KAMA1 : i == 1 ? KAMA2 : KAMA3, 0);
            normal(d, 0, k);
            d.settle();
            d.passAll();
            d.advanceTo(d.e.state().turnNumber() + 2, Phase.MAIN1);
        }
        assertEquals(3, counters(d, g));
        CardInstance inGrave = d.grave(MOVE, 0), inDeck = onDeck(d, MISAK, 0);
        d.activate(0, g, "grounds#call");
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertTrue(q.candidates().contains(inGrave.uid));
        assertTrue(q.candidates().contains(inDeck.uid));
        pick(d, inGrave);
        assertEquals(ZoneType.HAND, zone(d, inGrave));
        assertEquals(0, counters(d, g));
    }

    // ------------------------------------------------------------------ Secret Move

    @Test
    void coup_secret_annule_et_detruit_une_magie() {
        RealDuel d = turn(2);
        d.monster(KAMA1, 0);
        CardInstance move = d.setCard(MOVE, 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        int hand = d.handSize(1);
        d.activate(1, pot);
        d.windowFor(0);
        d.activate(0, move);
        d.passAll();
        assertEquals(hand - 1, d.handSize(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
    }

    @Test
    void coup_secret_pas_avec_un_autre_monstre_face_recto_ni_sans_yosenju() {
        RealDuel d = turn(2);
        d.monster(KAMA1, 0);
        d.monster(FILLER, 0);
        CardInstance move = d.setCard(MOVE, 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        d.windowFor(0);
        assertTrue(d.offer(0, move).isEmpty());
        RealDuel d2 = turn(2);
        CardInstance move2 = d2.setCard(MOVE, 0);
        CardInstance pot2 = d2.hand("Pot of Greed", 1);
        d2.activate(1, pot2);
        d2.windowFor(0);
        assertTrue(d2.offer(0, move2).isEmpty(), "aucune carte « Yosenju »");
    }

    @Test
    void coup_secret_repond_a_un_effet_de_monstre() {
        RealDuel d = turn(1);
        CardInstance antra = d.monster("Infernoid Antra", 0);
        CardInstance foe = d.monster(KAMA1, 1);
        CardInstance move = d.setCard(MOVE, 1);
        d.activate(0, antra, "inf_bounce", foe);
        d.windowFor(1);
        d.activate(1, move);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, antra));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void terrain_un_seul_compteur_pour_une_invocation_pendule_et_aucun_pour_un_flip() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance g = d.hand(GROUNDS, 0);
        d.activate(0, g);
        d.passAll();
        scale(d, L, 0);
        CardInstance r = scale(d, R, 0);
        d.activate(0, r, "pend_yos_surge");
        d.passAll();
        CardInstance a = d.hand(KAMA1, 0), b = d.hand(KAMA2, 0);
        pendulum(d, a, b);
        d.settle();
        d.passAll();
        assertEquals(1, counters(d, g), "Invoqués ensemble : 1 seul");
        CardInstance hidden = d.monster(KAMA3, 0, TdgsKit.DOWN);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(hidden.uid));
        d.settle();
        d.passAll();
        assertEquals(1, counters(d, g), "Flip : rien");
    }

    @Test
    void daibak_invoque_normalement_renvoie_et_reste_sur_le_terrain() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance daibak = d.hand(DAIBAK, 0), x = d.monster(FILLER, 0), y = d.monster(FILLER, 0);
        CardInstance foe = d.monster(FILLER, 1);
        normal(d, 0, daibak, x, y);
        fire(d, daibak, foe);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, foe));
        toEnd(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, daibak), "Invoqué Normalement : pas de retour");
    }

    @Test
    void daibak_cible_qui_part_avant_la_resolution() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance daibak = d.hand(DAIBAK, 0), x = d.monster(FILLER, 0), y = d.monster(FILLER, 0);
        CardInstance foe = d.monster(FILLER, 1), trap = d.setCard("Trap Hole", 1);
        normal(d, 0, daibak, x, y);
        fire(d, daibak, foe, trap);
        d.e.state().moveCard(foe, ZoneType.GRAVEYARD, 1, -1);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.HAND, zone(d, trap));
    }

    @Test
    void kama_chaine_avec_un_monstre_a_sacrifice() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance k1 = d.hand(KAMA1, 0), big = d.hand(MISAK, 0);
        d.monster(FILLER, 0);
        normal(d, 0, k1);
        fire(d, k1);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big), "Niveau 6 : 1 Sacrifice");
    }

    @Test
    void kama_refuse_le_declencheur() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance k1 = d.hand(KAMA1, 0), k2 = d.hand(KAMA2, 0);
        normal(d, 0, k1);
        d.settle();
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, k2));
    }

    @Test
    void terrain_et_retour_a_la_end_phase_ne_se_declenche_pas_apres_flip_face_verso() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance k = d.hand(KAMA2, 0);
        normal(d, 0, k);
        d.settle();
        d.passAll();
        d.e.state().card(k.uid).setPosition(TdgsKit.DOWN);
        toEnd(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k), "face verso à la End Phase : rien ne le renvoie");
    }
}
