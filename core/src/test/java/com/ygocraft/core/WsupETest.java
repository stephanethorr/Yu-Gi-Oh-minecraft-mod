package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** WSUP, lot E (et Juragedo, DPBC). */
class WsupETest {
    private static final String KNIGHT = "Heavy Knight of the Flame", GAIA = "Naturia Gaiastrio", KITE = "Guerilla Kite",
            ROAR = "Dragoroar", JURA = "Juragedo", FILLER = "Beaver Warrior";

    private static RealDuel fresh() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Au tour 2, l'adversaire Invoque Spécialement un Beaver Warrior (Monster Reborn). */
    private static CardInstance specialFoe(RealDuel d) {
        CardInstance dead = d.grave(FILLER, 1), reborn = d.hand("Monster Reborn", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, reborn, dead);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        return dead;
    }

    @Test
    void heavy_knight_gemini_bannit_un_monstre_invoque_specialement() {
        RealDuel d = fresh();
        CardInstance knight = d.monster(KNIGHT, 0);
        CardInstance theirs = specialFoe(d);
        d.ok(0, new Action.NormalSummon(knight.uid, List.of()));
        d.settle();
        attack(d, knight, theirs);
        fire(d, knight);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, theirs));
    }

    @Test
    void heavy_knight_sans_deuxieme_invocation_ne_bannit_rien() {
        RealDuel d = fresh();
        CardInstance knight = d.monster(KNIGHT, 0);
        CardInstance theirs = specialFoe(d);
        attack(d, knight, theirs);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs), "détruit normalement");
    }

    @Test
    void gaiastrio_fusion_de_deux_synchros_terre_seulement() {
        var gaia = RealDuel.card(GAIA);
        var earth = RealDuel.card("Naturia Beast");
        var wind = RealDuel.card("Stardust Dragon");
        assertTrue(com.ygocraft.engine.summon.MaterialRules.fusion(gaia, List.of(earth, earth)));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusion(gaia, List.of(earth, wind)));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusion(gaia, List.of(earth, RealDuel.card(FILLER))));
    }

    @Test
    void gaiastrio_annule_ce_qui_cible_une_seule_carte() {
        RealDuel d = fresh();
        CardInstance gaia = d.monster(GAIA, 0), victim = d.monster(FILLER, 0), cost = d.hand(FILLER, 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1), set = d.setCard("Trap Hole", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, mst, set);
        d.windowFor(0);
        d.activate(0, gaia);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, set));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mst));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertNotNull(victim);
    }

    @Test
    void gaiastrio_ignore_ce_qui_cible_deux_cartes_ou_le_cimetiere() {
        RealDuel d = fresh();
        CardInstance gaia = d.monster(GAIA, 0), dead = d.grave(FILLER, 1);
        d.hand(FILLER, 0);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, reborn, dead);
        d.windowFor(0);
        assertTrue(d.offer(0, gaia).isEmpty(), "cible au Cimetière : pas sur le Terrain");
    }

    @Test
    void kite_inflige_500_en_quittant_le_terrain() {
        RealDuel d = fresh();
        CardInstance kite = d.monster(KITE, 0);
        CardInstance fissure = d.hand("Fissure", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, fissure);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, kite));
        assertEquals(7500, d.lp(1));
    }

    @Test
    void dragoroar_exige_les_quatre_attributs_et_melange_sans_cibler() {
        RealDuel d = fresh();
        CardInstance roar = d.hand(ROAR, 0), theirs = d.setCard("Trap Hole", 1);
        d.grave(FILLER, 0);                     // TERRE
        d.grave("Penguin Soldier", 0);          // EAU
        d.grave("Charcoal Inpachi", 0);         // FEU
        assertTrue(d.offer(0, roar).isEmpty(), "pas de VENT");
        d.grave("Mist Valley Falcon", 0);       // VENT
        assertEquals(0, d.offer(0, roar).orElseThrow().maxTargets(), "ne cible pas");
        d.activate(0, roar);
        d.passAll();
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards s; i++)
            d.ok(s.player(), new Action.Select(s.candidates().contains(theirs.uid) ? List.of(theirs.uid) : s.candidates().subList(0, s.min())));
        d.settle();
        assertEquals(0, d.where(1, ZoneType.SPELL_TRAP_ZONE, c -> true).size());
    }

    @Test
    void juragedo_arrive_en_battle_step_et_renforce() {
        RealDuel d = fresh();
        CardInstance jura = d.hand(JURA, 0);
        assertTrue(d.offer(0, jura).isEmpty(), "pas en Main Phase");
        CardInstance mine = d.monster(FILLER, 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance theirs = d.monster("Gemini Elf", 1);
        attack(d, theirs, mine);
        d.windowFor(0);
        d.activate(0, jura, "jura_drop");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jura));
        assertEquals(9000, d.lp(0));
        d.advanceTo(3, Phase.MAIN1);
        CardInstance friend = d.monster(FILLER, 0);
        d.activate(0, jura, "jura_boost", friend);
        d.settle();
        assertEquals(2200, d.atk(friend));
        assertEquals(ZoneType.GRAVEYARD, zone(d, jura));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2200, d.atk(friend), "jusqu'à la fin du prochain tour");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(1200, d.atk(friend));
    }
}
