package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Lot E (CROS / WSUP / DPBC) joué comme au client : ce qui est proposé, ce qui brille, ce que les questions affichent. */
class CrosEWireTest {
    private static final String FILLER = "Beaver Warrior";

    /** Active le déclencheur proposé à {@code seat} avec ces cibles (libellé = clé de l'effet). */
    private static void trigger(Bp01WireKit k, int seat, CardInstance c, String key, CardInstance... targets) {
        k.pass();
        assertEquals(PromptKind.TRIGGER, k.w.prompt[seat].kind(), () -> "pas de déclencheur : " + k.w.prompt[seat]);
        k.act(seat, c, key, targets);
    }

    private static boolean shows(Bp01WireKit k, int seat, CardInstance c, String marker) {
        return k.w.view[seat].markersOf(c.uid).stream().anyMatch(m -> m.key().equals(marker));
    }

    @Test
    void pirmais_cible_la_carte_posee_sans_la_reveler() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance pirmais = k.mon("Infernoid Pirmais", 0), set = k.set("Trap Hole", 1);
        k.sync();
        assertEquals(List.of(set.uid), k.highlighted(0, pirmais));
        assertTrue(k.w.seen(0, set.uid).hidden(), "cible face verso non révélée");
        k.act(0, pirmais, "inf_return", set);
        k.pass();
        assertTrue(k.w.engine.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Trap Hole")));
    }

    @Test
    void infernoid_marqueur_de_procedure_depuis_le_cimetiere_et_pas_pour_l_adversaire() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance devyaty = k.grave("Infernoid Devyaty", 0);
        for (int i = 0; i < 3; i++) k.grave("Infernoid Harmadik", 0);
        k.sync();
        assertTrue(k.procedure(0, devyaty), "bouton depuis le Cimetière");
        assertFalse(shows(k, 0, devyaty, DuelView.Marker.PROCEDURE_BLOCKED));
        assertFalse(k.procedure(1, devyaty), "jamais à l'adversaire");
    }

    @Test
    void sophia_dans_la_main_bouton_propose_puis_question_pour_la_magie() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance sophia = k.hand("Nekroz of Sophia", 0), mirror = k.hand("Nekroz Mirror", 0), cycle = k.hand("Nekroz Cycle", 0);
        k.sync();
        assertTrue(k.offered(0, sophia, "nk_sophia_lock"));
        assertFalse(k.offered(1, sophia));
        k.act(0, sophia, "nk_sophia_lock");
        k.pick(0, mirror);
        k.pass();
        assertEquals(ZoneType.GRAVEYARD, k.zone(sophia));
        assertEquals(ZoneType.GRAVEYARD, k.zone(mirror));
        assertEquals(ZoneType.HAND, k.zone(cycle));
    }

    @Test
    void dragoroar_questions_de_bannissement_puis_de_melange() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance roar = k.hand("Dragoroar", 0), earth = k.grave(FILLER, 0), water = k.grave("Penguin Soldier", 0),
                fire = k.grave("Charcoal Inpachi", 0), wind = k.grave("Mist Valley Falcon", 0), set = k.set("Trap Hole", 1);
        k.sync();
        assertTrue(k.offered(0, roar));
        assertEquals(0, k.highlighted(0, roar).size(), "ne cible pas : rien ne brille");
        k.act(0, roar);
        k.pick(0, earth, water, fire, wind);
        if (k.w.prompt[0].kind() == PromptKind.SELECT || k.pass().kind() == PromptKind.SELECT) k.pick(0, set);
        k.pass();
        assertEquals(ZoneType.BANISHED, k.zone(wind));
        assertTrue(k.w.engine.state().player(1).spellTraps().isEmpty());
        assertTrue(k.w.engine.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Trap Hole")));
    }

    @Test
    void gaiastrio_propose_seulement_quand_une_seule_carte_du_terrain_est_ciblee() {
        Bp01WireKit k = Bp01WireKit.turn(4);                       // tour du joueur 1
        CardInstance gaia = k.mon("Naturia Gaiastrio", 0), cost = k.hand(FILLER, 0), set = k.set("Trap Hole", 0),
                mst = k.hand("Mystical Space Typhoon", 1);
        k.sync();
        assertFalse(k.offered(0, gaia));
        k.act(1, mst, set);
        assertTrue(k.offered(0, gaia), "bouton à la réponse");
        k.act(0, gaia);
        k.pick(0, cost);
        k.pass();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, k.zone(set));
        assertEquals(ZoneType.GRAVEYARD, k.zone(mst));
    }

    @Test
    void magma_dragon_declencheur_apres_monster_reborn() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance reborn = k.hand("Monster Reborn", 0), magma = k.grave("Magma Dragon", 0), wyrm = k.grave("Bixi, Water of the Yang Zing", 0);
        k.sync();
        k.act(0, reborn, magma);
        k.pass();
        k.option(0, 0);
        trigger(k, 0, magma, "magma", wyrm);
        k.pass();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(wyrm));
    }

    @Test
    void juragedo_bouton_en_battle_step_depuis_la_main() {
        Bp01WireKit k = Bp01WireKit.turn(4);
        CardInstance jura = k.hand("Juragedo", 0), mine = k.mon(FILLER, 0), theirs = k.mon("Gemini Elf", 1);
        k.sync();
        k.w.advanceTo(4, "BATTLE");
        k.send(1, new Action.DeclareAttack(theirs.uid, mine.uid));
        assertTrue(k.offered(0, jura, "jura_drop"));
        k.act(0, jura, "jura_drop");
        if (k.pass().kind() == PromptKind.SELECT) k.option(0, 0);
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(jura));
        assertEquals(9000, k.lp(0));
    }

    @Test
    void fiend_griefing_cible_le_cimetiere_adverse_puis_question_oui_non() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance trap = k.set("Fiend Griefing", 0), theirs = k.grave(FILLER, 1), mine = k.grave(FILLER, 0),
                fiend = k.deck("Infernoid Pirmais", 0);
        k.sync();
        assertEquals(List.of(theirs.uid), k.highlighted(0, trap), "seulement le Cimetière adverse");
        k.act(0, trap, theirs);
        k.option(0, 0);
        k.pick(0, fiend);
        k.pass();
        assertEquals(ZoneType.GRAVEYARD, k.zone(fiend));
        assertNotEquals(mine.uid, theirs.uid);
    }

    @Test
    void cybernetic_fusion_support_puis_flash_fusion_avec_cartes_du_cimetiere() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance support = k.hand("Cybernetic Fusion Support", 0), flash = k.hand("Flash Fusion", 0),
                a = k.grave("Cyber Dragon", 0), b = k.grave("Cyber Dragon", 0), twin = k.extra("Cyber Twin Dragon", 0);
        k.sync();
        assertFalse(k.offered(0, flash));
        k.act(0, support);
        k.pass();
        assertEquals(4000, k.lp(0));
        assertTrue(k.offered(0, flash));
        k.act(0, flash);
        for (int i = 0; i < 4 && k.pass().kind() == PromptKind.SELECT; i++) {
            var q = k.question(0);
            var ids = q.activatable().stream().map(x -> x.uid()).toList();
            k.send(0, new Action.Select(ids.contains(twin.uid) ? List.of(twin.uid) : ids.contains(a.uid) ? List.of(a.uid, b.uid) : List.of(ids.getFirst())));
        }
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(twin));
        assertEquals(ZoneType.BANISHED, k.zone(a));
    }

    @Test
    void junk_anchor_choix_de_cible_puis_synchro() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance anchor = k.mon("Junk Anchor", 0), cost = k.hand(FILLER, 0), junk = k.grave("Junk Servant", 0),
                synchro = k.extra("Junk Gardna", 0);
        k.sync();
        assertEquals(List.of(junk.uid), k.highlighted(0, anchor));
        k.act(0, anchor, junk);
        for (int i = 0; i < 5 && k.pass().kind() == PromptKind.SELECT; i++) {
            var q = k.question(0);
            var ids = q.activatable().stream().map(x -> x.uid()).toList();
            k.send(0, new Action.Select(ids.contains(cost.uid) ? List.of(cost.uid) : ids.contains(synchro.uid) ? List.of(synchro.uid) : List.of(ids.getFirst())));
        }
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(synchro));
    }

    @Test
    void rebirth_surligne_les_niveaux_4_ou_moins_de_votre_cimetiere() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance trap = k.set("Powerful Rebirth", 0), ok = k.grave(FILLER, 0), big = k.grave("Gaia The Fierce Knight", 0);
        k.grave(FILLER, 1);
        k.sync();
        assertEquals(List.of(ok.uid), k.highlighted(0, trap));
        k.act(0, trap, ok);
        k.pass();
        if (k.w.prompt[0].kind() == PromptKind.SELECT) k.option(0, 0);
        k.pass();
        assertEquals(1300, k.atk(ok));
        assertEquals(ZoneType.GRAVEYARD, k.zone(big));
    }

    @Test
    void vanishment_bouton_face_recto_et_recherche() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance vanish = k.face("Void Vanishment", 0), cost = k.hand(FILLER, 0), found = k.deck("Void Purification", 0);
        k.sync();
        assertTrue(k.offered(0, vanish, "vv_seek"));
        assertFalse(k.offered(1, vanish));
        k.act(0, vanish, "vv_seek");
        for (int i = 0; i < 4 && k.pass().kind() == PromptKind.SELECT; i++) {
            var q = k.question(0);
            var ids = q.activatable().stream().map(x -> x.uid()).toList();
            k.send(0, new Action.Select(ids.contains(cost.uid) ? List.of(cost.uid) : List.of(found.uid)));
        }
        assertEquals(ZoneType.HAND, k.zone(found));
    }

    @Test
    void kite_est_obligatoire_sans_bouton() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance kite = k.mon("Guerilla Kite", 0), fissure = k.hand("Fissure", 1);
        k.sync();
        assertFalse(k.offered(0, kite), "aucun bouton pour Kite sur le Terrain");
        k.w.advanceTo(4, "MAIN1");
        k.act(1, fissure);
        k.pass();
        assertEquals(ZoneType.GRAVEYARD, k.zone(kite));
        assertEquals(7500, k.lp(1));
    }

    @Test
    void heavy_knight_declencheur_au_debut_de_la_damage_step() {
        Bp01WireKit k = Bp01WireKit.turn(4);                       // tour du joueur 1
        CardInstance knight = k.mon("Heavy Knight of the Flame", 0), reborn = k.hand("Monster Reborn", 1), dead = k.grave(FILLER, 1);
        k.sync();
        k.act(1, reborn, dead);
        k.pass();
        if (k.w.prompt[1].kind() == PromptKind.SELECT) k.option(1, 0);
        k.w.advanceTo(5, "MAIN1");
        k.send(0, new Action.NormalSummon(knight.uid, List.of()));       // 2e Invocation Normale (Gemini)
        k.pass();
        k.w.advanceTo(5, "BATTLE");
        k.send(0, new Action.DeclareAttack(knight.uid, dead.uid));
        trigger(k, 0, knight, "flame");
        k.pass();
        assertEquals(ZoneType.BANISHED, k.zone(dead));
    }
}
