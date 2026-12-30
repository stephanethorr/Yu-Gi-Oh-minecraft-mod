package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** CROS, lot E. */
class CrosETest {
    private static final String PIRMAIS = "Infernoid Pirmais", SJETTE = "Infernoid Sjette", DEVYATY = "Infernoid Devyaty",
            HARMADIK = "Infernoid Harmadik", SOPHIA = "Nekroz of Sophia", MIRROR = "Nekroz Mirror", ANOYA = "El Shaddoll Anoyatyllis",
            GAIA = "Ritual Beast Ulti-Gaiapelio", CHAOFENG = "Chaofeng, Phantom of the Yang Zing", VANISH = "Void Vanishment",
            PURIF = "Void Purification", ANCHOR = "Junk Anchor", STATUE = "Statue of Anguish Pattern", MAGMA = "Magma Dragon",
            REBIRTH = "Powerful Rebirth", SUPPORT = "Cybernetic Fusion Support", GRIEF = "Fiend Griefing", FILLER = "Beaver Warrior";

    private static RealDuel fresh() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Au tour adverse : il passe à la phase suivante jusqu'à votre première fenêtre de réponse. */
    private static void yourWindow(RealDuel d) {
        for (int i = 0; i < 6; i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) { if (w.player() == 0) return; d.ok(w.player(), new Action.Pass()); }
            else d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
        }
        fail("pas de fenêtre : " + d.decision());
    }

    private static boolean offered(RealDuel d, CardInstance c, String key) { return d.offer(0, c, key).isPresent(); }

    // ------------------------------------------------------------------ Infernoid

    @Test
    void pirmais_melange_une_carte_posee_qui_ne_peut_pas_repondre() {
        RealDuel d = fresh();
        CardInstance pirmais = d.monster(PIRMAIS, 0);
        CardInstance set = d.setCard("Trap Hole", 1), faceUp = d.monster(FILLER, 1);
        var a = d.offer(0, pirmais, "inf_return").orElseThrow();
        assertTrue(a.targetCandidates().contains(set.uid));
        assertFalse(a.targetCandidates().contains(faceUp.uid), "seulement une carte Posée");
        CardInstance waking = d.setCard("Raigeki Break", 1);
        d.hand(FILLER, 1);
        d.activate(0, pirmais, "inf_return", waking);
        assertTrue(d.offer(1, waking).isEmpty(), "la carte ciblée ne peut pas répondre");
        d.passAll();
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Raigeki Break")));
        assertFalse(offered(d, pirmais, "inf_return"), "une fois par tour");
    }

    @Test
    void pirmais_bannit_seulement_au_tour_adverse() {
        RealDuel d = fresh();
        CardInstance pirmais = d.monster(PIRMAIS, 0), cost = d.monster(FILLER, 0), dead = d.grave(FILLER, 1);
        assertFalse(offered(d, pirmais, "inf_exile"), "pas à votre tour");
        d.advanceTo(2, Phase.MAIN1);
        yourWindow(d);
        d.activate(0, pirmais, "inf_exile", dead);
        pick(d, cost);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dead));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    @Test
    void sjette_fait_bannir_par_l_adversaire_une_carte_de_son_extra_deck() {
        RealDuel d = turn(3);
        CardInstance sjette = d.monster(SJETTE, 0);
        CardInstance a = extra(d, "Stardust Dragon", 1), b = extra(d, CHAOFENG, 1);
        attack(d, sjette, null);
        fire(d, sjette);
        var q = untilQuestion(d);
        assertEquals(1, q.player(), "son choix");
        d.ok(1, new Action.Select(List.of(b.uid)));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, a));
    }

    @Test
    void sjette_invocable_depuis_le_cimetiere_en_bannissant_deux_infernoid() {
        RealDuel d = fresh();
        CardInstance sjette = d.grave(SJETTE, 0);
        d.hand(HARMADIK, 0);
        d.grave(PIRMAIS, 0);
        assertTrue(tryProcedure(d, 0, sjette));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sjette));
    }

    @Test
    void devyaty_detruit_les_magies_pieges_sauf_void() {
        RealDuel d = fresh();
        CardInstance devyaty = d.hand(DEVYATY, 0);
        CardInstance m1 = d.hand(HARMADIK, 0), m2 = d.hand(HARMADIK, 0), m3 = d.hand(HARMADIK, 0);
        CardInstance voidUp = field(d, VANISH, 0), other = d.setCard("Trap Hole", 1), ownOther = field(d, "Messenger of Peace", 0);
        CardInstance voidSet = d.setCard(PURIF, 1);
        procedure(d, 0, devyaty, m1, m2, m3);
        fire(d, devyaty);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, voidUp), "« Void » face recto épargnée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ownOther));
        assertEquals(ZoneType.GRAVEYARD, zone(d, voidSet), "face verso : détruite");
    }

    @Test
    void devyaty_annule_un_effet_de_monstre_et_le_bannit() {
        RealDuel d = fresh();
        CardInstance devyaty = d.monster(DEVYATY, 0);
        CardInstance cost = d.monster(FILLER, 0);
        CardInstance anchor = d.monster(ANCHOR, 1);
        d.grave("Junk Servant", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.hand(FILLER, 1);
        extra(d, "Junk Gardna", 1);
        var a = d.offer(1, anchor, "anchor").orElseThrow();
        d.ok(1, new Action.Activate(anchor.uid, "anchor", a.targetCandidates().subList(0, 1)));
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(s.candidates().subList(0, 1)));
        d.windowFor(0);
        d.activate(0, devyaty, "inf_negate");
        pick(d, cost);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, anchor));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    // ------------------------------------------------------------------ Nekroz of Sophia

    @Test
    void sophia_exige_trois_monstres_de_types_differents() {
        RealDuel d = fresh();
        CardInstance sophia = d.hand(SOPHIA, 0), mirror = d.hand(MIRROR, 0);
        CardInstance warrior = d.monster(FILLER, 0), beast = d.monster("Gemini Elf", 0), sameType = d.monster(FILLER, 0);
        assertTrue(d.offer(0, mirror).isEmpty(), "Guerrier-Bête, Magicien, Guerrier-Bête : 2 Types");
        d.e.state().moveCard(sameType, ZoneType.DECK, 0, -1);
        CardInstance third = d.monster("Mystic Horseman", 0);
        d.activate(0, mirror);
        d.passAll();
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards s; i++)
            d.ok(s.player(), new Action.Select(s.promptKey().equals("ygocraft.select.position") ? List.of(0)
                    : s.candidates().contains(sophia.uid) ? List.of(sophia.uid) : List.of(warrior.uid, beast.uid, third.uid)));
        fire(d, sophia);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sophia), "Invoquée Rituellement");
    }

    @Test
    void sophia_effet_de_defausse_sans_limite_par_tour() {
        RealDuel d = fresh();
        CardInstance one = d.hand(SOPHIA, 0), two = d.hand(SOPHIA, 0);
        d.hand(MIRROR, 0);
        d.hand(MIRROR, 0);
        d.activate(0, one);
        d.settle();
        d.activate(0, two);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, one));
        assertEquals(ZoneType.GRAVEYARD, zone(d, two));
    }

    @Test
    void sophia_bannit_tout_le_reste_et_bloque_les_invocations() {
        RealDuel d = fresh();
        CardInstance sophia = d.hand(SOPHIA, 0), mirror = d.hand(MIRROR, 0);
        CardInstance a = d.monster(FILLER, 0), b = d.monster("Gemini Elf", 0), c = d.monster("Mystic Horseman", 0);
        CardInstance theirs = d.monster(FILLER, 1), theirGrave = d.grave("Gemini Elf", 1), theirSet = d.setCard("Trap Hole", 1);
        d.activate(0, mirror);
        d.passAll();
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards s; i++)
            d.ok(s.player(), new Action.Select(s.promptKey().equals("ygocraft.select.position") ? List.of(0)
                    : s.candidates().contains(sophia.uid) ? List.of(sophia.uid) : List.of(a.uid, b.uid, c.uid)));
        fire(d, sophia);
        d.settle();
        for (CardInstance gone : List.of(a, b, theirs, theirGrave, theirSet, mirror)) assertEquals(ZoneType.BANISHED, zone(d, gone));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sophia));
        assertFalse(tryNormal(d, 0, d.hand(FILLER, 0)), "pas d'autre Invocation Normale");
    }

    @Test
    void sophia_depuis_la_main_interdit_l_extra_deck_adverse_en_main_phase_1() {
        RealDuel d = fresh();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance sophia = d.hand(SOPHIA, 0), spell = d.hand(MIRROR, 0);
        CardInstance tuner = d.monster("Junk Synchron", 1), other = d.monster("Gemini Elf", 1);
        CardInstance synchro = extra(d, "Scrap Archfiend", 1);
        CardInstance late = d.hand(FILLER, 1);
        normal(d, 1, late);                      // une action adverse ouvre votre fenêtre
        d.windowFor(0);
        d.activate(0, sophia, "nk_sophia_lock");
        pick(d, spell);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sophia));
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
        assertFalse(d.submit(1, SynchroTest.summonOf(synchro, tuner, other)).accepted(), "Extra Deck verrouillé pendant la Main Phase 1");
        d.advanceTo(2, Phase.MAIN2);
        assertTrue(d.submit(1, SynchroTest.summonOf(synchro, tuner, other)).accepted(), "libre ensuite");
    }

    // ------------------------------------------------------------------ Anoyatyllis / Gaiapelio

    @Test
    void anoyatyllis_bloque_les_invocations_depuis_main_et_cimetiere_par_magie() {
        RealDuel d = fresh();
        d.monster(ANOYA, 1);
        CardInstance dead = d.grave(FILLER, 0), reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).isEmpty(), "Monster Reborn n'a plus de cible possible");
        d.e.state().moveCard(d.onField(1, ANOYA), ZoneType.GRAVEYARD, 1, -1);
        assertTrue(d.offer(0, reborn).isPresent());
        assertNotNull(dead);
    }

    @Test
    void anoyatyllis_envoyee_au_cimetiere_recupere_une_magie_shaddoll() {
        RealDuel d = fresh();
        CardInstance anoya = d.monster(ANOYA, 0), spell = d.grave("Shaddoll Fusion", 0);
        CardInstance fissure = d.hand("Fissure", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, fissure);
        d.passAll();
        fire(d, anoya, spell);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, spell));
    }

    @Test
    void gaiapelio_invoque_en_bannissant_les_trois_et_annule() {
        RealDuel d = fresh();
        CardInstance ulti = d.monster("Ritual Beast Ulti-Apelio", 0), tamer = d.monster("Ritual Beast Tamer Lara", 0),
                spirit = d.monster("Spiritual Beast Apelio", 0), gaia = extra(d, GAIA, 0);
        procedure(d, 0, gaia, ulti, tamer, spirit);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gaia));
        assertEquals(ZoneType.BANISHED, zone(d, spirit));
        CardInstance food = d.hand("Ritual Beast Tamer Elder", 0), pot = d.hand("Pot of Greed", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, pot);
        d.windowFor(0);
        d.activate(0, gaia);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, food));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
        assertEquals(1, d.handSize(1), "seulement la pioche du tour : Pot of Greed annulé");
    }

    @Test
    void gaiapelio_annule_aussi_pendant_le_damage_step() {
        RealDuel d = fresh();
        CardInstance ulti = d.monster("Ritual Beast Ulti-Apelio", 0), tamer = d.monster("Ritual Beast Tamer Lara", 0),
                spirit = d.monster("Spiritual Beast Apelio", 0), gaia = extra(d, GAIA, 0);
        procedure(d, 0, gaia, ulti, tamer, spirit);
        d.passAll();
        d.hand("Ritual Beast Tamer Elder", 0);
        CardInstance foe = d.monster(FILLER, 1), rush = d.setCard("Rush Recklessly", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(gaia.uid, foe.uid));
        d.untilOffered(1, rush);
        while (d.e.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE) {
            d.settleOneForTest();
            d.untilOffered(1, rush);
        }
        d.activate(1, rush, foe);
        d.windowFor(0);
        assertTrue(d.canUse(0, gaia), "Gaiapelio répond en Damage Step");
    }

    // ------------------------------------------------------------------ Chaofeng

    @Test
    void chaofeng_interdit_les_effets_de_l_attribut_des_yang_zing_utilises() {
        RealDuel d = fresh();
        CardInstance tuner = d.monster("Jiaotu, Darkness of the Yang Zing", 0), fire = d.monster("Suanni, Fire of the Yang Zing", 0),
                earth = d.monster("Bi'an, Earth of the Yang Zing", 0), chaofeng = extra(d, CHAOFENG, 0);
        d.synchro(0, chaofeng, tuner, fire, earth);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chaofeng));
        CardInstance anchor = d.monster(ANCHOR, 1);                                    // TERRE : verrouillé
        d.grave("Junk Servant", 1);
        d.hand(FILLER, 1);
        extra(d, "Junk Gardna", 1);
        CardInstance breaker = d.monster("Breaker the Magical Warrior", 1);            // TÉNÈBRES : verrouillé
        CardInstance mine = d.monster(ANCHOR, 0);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.offer(1, anchor, "anchor").isEmpty(), "TERRE verrouillé pour l'adversaire");
        assertTrue(d.offer(1, breaker).isEmpty(), "TÉNÈBRES verrouillé");
        assertNotNull(mine);
    }

    @Test
    void chaofeng_appelle_un_wyrm_du_meme_attribut_que_le_monstre_detruit() {
        RealDuel d = fresh();
        CardInstance chaofeng = d.monster(CHAOFENG, 0);
        CardInstance victim = d.monster("Charcoal Inpachi", 1);        // FEU
        CardInstance wyrm = d.deck(MAGMA, 0), water = d.deck("Bixi, Water of the Yang Zing", 0);
        CardInstance fissure = d.hand("Fissure", 0);
        d.activate(0, fissure);
        d.passAll();
        fire(d, chaofeng);
        var q = untilQuestion(d);
        assertEquals(List.of(wyrm.uid), q.candidates(), "seul le Wyrm FEU");
        d.ok(0, new Action.Select(List.of(wyrm.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wyrm));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, wyrm).position());
        assertNotNull(victim);
        assertNotNull(water);
    }

    @Test
    void chaofeng_un_jeton_detruit_compte() {
        RealDuel d = fresh();
        d.monster(CHAOFENG, 0);
        CardInstance wyrm = d.deck("Bi'an, Earth of the Yang Zing", 0), fissure = d.hand("Fissure", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance goat = d.hand("Scapegoat", 1);
        d.activate(1, goat);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, fissure);
        d.passAll();
        d.toTrigger(d.onField(0, CHAOFENG));
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(t.trigger().uid(), "cf_call", List.of()));
        pick(d, wyrm);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wyrm), "Jeton TERRE détruit → Wyrm TERRE");
    }

    @Test
    void sophia_pas_depuis_le_cimetiere_avec_nekroz_cycle() {
        RealDuel d = fresh();
        CardInstance sophia = d.grave(SOPHIA, 0), cycle = d.hand("Nekroz Cycle", 0);
        d.monster(FILLER, 0);
        d.monster("Gemini Elf", 0);
        d.monster("Mystic Horseman", 0);
        d.monster("Summoned Skull", 0);
        assertTrue(d.offer(0, cycle).isEmpty(), "seulement depuis la main");
        assertEquals(ZoneType.GRAVEYARD, zone(d, sophia));
    }

    // ------------------------------------------------------------------ Magies / Pièges

    @Test
    void void_vanishment_cherche_et_restreint_puis_bannit_au_combat() {
        RealDuel d = fresh();
        CardInstance vanish = field(d, VANISH, 0), cost = d.hand(FILLER, 0), found = d.deck(PURIF, 0);
        d.deck(VANISH, 0);
        d.activate(0, vanish, "vv_seek");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(ZoneType.HAND, zone(d, found));
        assertFalse(tryNormal(d, 0, d.hand(FILLER, 0)), "seulement des Infernoid");
        d.advanceTo(3, Phase.MAIN1);
        CardInstance mine = d.monster(HARMADIK, 0), theirs = d.monster("Gemini Elf", 1);
        attack(d, mine, theirs);
        fire(d, vanish);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, vanish));
        assertEquals(ZoneType.BANISHED, zone(d, theirs));
    }

    @Test
    void void_purification_standby_et_autodestruction() {
        RealDuel d = fresh();
        CardInstance purif = field(d, PURIF, 0), dead = d.grave(HARMADIK, 0), gone = d.banished(PIRMAIS, 0);
        toUpkeep(d);
        fire(d, purif, dead);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, dead), "Standby adverse : Cimetière → main");
        d.advanceTo(2, Phase.MAIN1);
        toUpkeep(d);
        fire(d, purif, gone);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gone), "votre Standby : banni → Cimetière");
        CardInstance intruder = d.hand(FILLER, 0);
        d.advanceTo(3, Phase.MAIN1);
        normal(d, 0, intruder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, purif));
    }

    @Test
    void statue_est_un_monstre_intouchable_avec_un_autre_piege_monstre() {
        RealDuel d = fresh();
        CardInstance first = d.setCard(STATUE, 0), second = d.setCard(STATUE, 0), target = d.monster("Gemini Elf", 1);
        d.activate(0, first);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, first));
        CardInstance heart = d.hand("Change of Heart", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.offer(1, heart).orElseThrow().targetCandidates().contains(first.uid), "seule : ciblable");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, second);
        d.passAll();
        fire(d, first, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        d.advanceTo(4, Phase.MAIN1);
        var a = d.offer(1, heart);
        assertTrue(a.isEmpty() || !a.get().targetCandidates().contains(first.uid), "intouchable avec une autre");
    }

    @Test
    void primitive_butterfly_ajoute_un_niveau_sans_compter_deux_fois_les_bonus() {
        RealDuel d = fresh();
        CardInstance rebirth = d.setCard(REBIRTH, 0), dead = d.grave("Man-Eater Bug", 0), fly = d.monster("Primitive Butterfly", 0);
        d.activate(0, rebirth, dead);
        d.settle();
        assertEquals(3, d.e.effectiveLevel(now(d, dead)));
        d.activate(0, fly, "flutter");
        d.settle();
        assertEquals(4, d.e.effectiveLevel(now(d, dead)), "2 + 1 (Rebirth) + 1 (Butterfly)");
    }

    @Test
    void marshalling_field_donne_exactement_le_niveau_declare() {
        RealDuel d = fresh();
        CardInstance rebirth = d.setCard(REBIRTH, 0), trap = d.setCard("Marshalling Field", 0), dead = d.grave("Mechanicalchaser", 0);
        d.activate(0, rebirth, dead);
        d.settle();
        assertEquals(5, d.e.effectiveLevel(now(d, dead)));
        d.activate(0, trap);
        d.settle();
        d.activate(0, trap, "muster");
        TdgsKit.option(d, 3);
        d.settle();
        assertEquals(8, d.e.effectiveLevel(now(d, dead)));
    }

    @Test
    void diceversity_donne_le_resultat_du_de_malgre_un_bonus_de_niveau() {
        for (int seed = 0; seed < 6; seed++) {
            RealDuel d = fresh();
            CardInstance rebirth = d.setCard(REBIRTH, 0), dice = d.setCard("Diceversity", 0), dead = d.grave("Beaver Warrior", 0);
            d.activate(0, rebirth, dead);
            d.settle();
            d.activate(0, dice);
            d.settle();
            d.activate(0, dice, "dice", dead);
            d.settle();
            int roll = d.events(com.ygocraft.engine.event.DuelEvent.DiceRolled.class).getLast().value();
            assertEquals(roll, d.e.effectiveLevel(now(d, dead)), "dé " + roll);
        }
    }

    @Test
    void diceversity_un_bonus_anterieur_qui_part_ne_rebaisse_pas_le_niveau() {
        RealDuel d = fresh();
        CardInstance lanius = d.hand("Raidraptor - Mimicry Lanius", 0), dice = d.setCard("Diceversity", 0);
        d.ok(0, new Action.NormalSummon(lanius.uid, List.of()));
        d.settle();
        d.activate(0, lanius, "mimic_levels");
        d.settle();
        d.activate(0, dice);
        d.settle();
        d.activate(0, dice, "dice", lanius);
        d.settle();
        int roll = d.events(com.ygocraft.engine.event.DuelEvent.DiceRolled.class).getLast().value();
        assertEquals(roll, d.e.effectiveLevel(now(d, lanius)));
        d.endTurn();                                                       // le +1 « ce tour » expire
        assertEquals(roll, d.e.effectiveLevel(now(d, lanius)), "dé " + roll);
    }

    @Test
    void powerful_rebirth_ramene_plus_fort_et_part_avec_le_monstre() {
        RealDuel d = fresh();
        CardInstance rebirth = d.setCard(REBIRTH, 0), dead = d.grave(FILLER, 0), big = d.grave("Gaia The Fierce Knight", 0);
        var a = d.offer(0, rebirth).orElseThrow();
        assertFalse(a.targetCandidates().contains(big.uid), "Niveau 4 max");
        d.activate(0, rebirth, dead);
        d.settle();
        assertEquals(1300, d.atk(dead));
        assertEquals(1600, d.e.effectiveDef(now(d, dead)));
        assertEquals(5, d.e.effectiveLevel(now(d, dead)));
        CardInstance fissure = d.hand("Fissure", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, fissure);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
        assertEquals(ZoneType.GRAVEYARD, zone(d, rebirth));
    }

    @Test
    void cybernetic_fusion_support_permet_le_cimetiere_une_fois() {
        RealDuel d = fresh();
        CardInstance support = d.hand(SUPPORT, 0), poly = d.hand("Polymerization", 0);
        CardInstance dragon1 = d.grave("Cyber Dragon", 0), dragon2 = d.grave("Cyber Dragon", 0);
        CardInstance twin = extra(d, "Cyber Twin Dragon", 0);
        assertTrue(d.offer(0, poly).isEmpty(), "sans support, rien au Cimetière");
        d.activate(0, support);
        d.settle();
        assertEquals(4000, d.lp(0));
        d.activate(0, poly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        assertEquals(ZoneType.BANISHED, zone(d, dragon1));
        assertEquals(ZoneType.BANISHED, zone(d, dragon2));
    }

    @Test
    void cybernetic_fusion_support_avec_flash_fusion() {
        RealDuel d = fresh();
        CardInstance support = d.hand(SUPPORT, 0), flash = d.hand("Flash Fusion", 0);
        CardInstance dragon1 = d.grave("Cyber Dragon", 0), dragon2 = d.hand("Cyber Dragon", 0);
        CardInstance twin = extra(d, "Cyber Twin Dragon", 0);
        assertTrue(d.offer(0, flash).isEmpty(), "rien sur le Terrain");
        d.activate(0, support);
        d.settle();
        d.activate(0, flash);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        assertEquals(ZoneType.BANISHED, zone(d, dragon1));
        assertEquals(ZoneType.BANISHED, zone(d, dragon2));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, twin), "détruit à l'End Phase comme toute Fusion Instantanée");
    }

    @Test
    void cybernetic_fusion_support_avec_super_polymerization() {
        RealDuel d = fresh();
        CardInstance support = d.hand(SUPPORT, 0), poly = d.hand("Super Polymerization", 0), cost = d.hand(FILLER, 0);
        CardInstance dragon1 = d.grave("Cyber Dragon", 0), dragon2 = d.grave("Cyber Dragon", 0), theirs = d.monster("Cyber Dragon", 1);
        CardInstance twin = extra(d, "Cyber Twin Dragon", 0);
        assertTrue(d.offer(0, poly).isEmpty(), "un seul Cyber Dragon sur les Terrains");
        d.activate(0, support);
        d.settle();
        d.activate(0, poly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        assertEquals(ZoneType.BANISHED, zone(d, dragon1));
        assertEquals(ZoneType.BANISHED, zone(d, dragon2));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs), "le support n'utilise que vos monstres");
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    @Test
    void chain_material_avec_flash_fusion_prend_dans_le_deck() {
        RealDuel d = fresh();
        CardInstance chain = d.setCard("Chain Material", 0), flash = d.hand("Flash Fusion", 0);
        CardInstance dragon1 = d.deck("Cyber Dragon", 0), dragon2 = d.grave("Cyber Dragon", 0);
        CardInstance twin = extra(d, "Cyber Twin Dragon", 0);
        assertTrue(d.offer(0, flash).isEmpty(), "rien sur le Terrain");
        d.activate(0, chain);
        d.settle();
        d.activate(0, flash);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        assertEquals(ZoneType.BANISHED, zone(d, dragon1));
        assertEquals(ZoneType.BANISHED, zone(d, dragon2));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, twin), "détruit à l'End Phase");
    }

    @Test
    void chain_material_avec_super_polymerization() {
        RealDuel d = fresh();
        CardInstance chain = d.setCard("Chain Material", 0), poly = d.hand("Super Polymerization", 0), cost = d.hand(FILLER, 0);
        CardInstance dragon1 = d.deck("Cyber Dragon", 0), dragon2 = d.deck("Cyber Dragon", 0), theirs = d.monster("Cyber Dragon", 1);
        CardInstance twin = extra(d, "Cyber Twin Dragon", 0);
        assertTrue(d.offer(0, poly).isEmpty());
        d.activate(0, chain);
        d.settle();
        d.activate(0, poly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        assertEquals(ZoneType.BANISHED, zone(d, dragon1));
        assertEquals(ZoneType.BANISHED, zone(d, dragon2));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    @Test
    void chain_material_interdit_l_attaque_des_l_activation_et_pas_apres_avoir_attaque() {
        RealDuel d = turn(3);
        CardInstance chain = d.setCard("Chain Material", 0), mine = d.monster(FILLER, 0);
        d.activate(0, chain);
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(mine.uid, Action.DeclareAttack.DIRECT)).accepted(), "sans même l'utiliser");
        RealDuel e = turn(3);
        CardInstance late = e.setCard("Chain Material", 0), attacker = e.monster(FILLER, 0);
        attack(e, attacker, null);
        e.passAll();
        assertTrue(e.offer(0, late).isEmpty(), "plus activable après une attaque");
    }

    @Test
    void chain_material_est_au_choix_avec_polymerization() {
        for (boolean use : new boolean[]{false, true}) {
            RealDuel d = fresh();
            CardInstance chain = d.setCard("Chain Material", 0), poly = d.hand("Polymerization", 0);
            CardInstance a = d.hand("Cyber Dragon", 0), b = d.hand("Cyber Dragon", 0);
            CardInstance twin = extra(d, "Cyber Twin Dragon", 0);
            d.activate(0, chain);
            d.settle();
            d.activate(0, poly);
            d.passAll();
            pick(d, twin);
            pick(d, a, b);
            option(d, 0);                       // Position
            option(d, use ? 0 : 1);             // Chain Material ?
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
            assertEquals(use ? ZoneType.BANISHED : ZoneType.GRAVEYARD, zone(d, a));
            d.advanceTo(2, Phase.MAIN1);
            assertEquals(use ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, zone(d, twin), "détruite à l'End Phase seulement s'il a servi");
        }
    }

    @Test
    void chain_material_est_au_choix_avec_power_bond() {
        RealDuel d = fresh();
        CardInstance chain = d.setCard("Chain Material", 0), bond = d.hand("Power Bond", 0);
        CardInstance a = d.hand("Cyber Dragon", 0), b = d.hand("Cyber Dragon", 0);
        CardInstance twin = extra(d, "Cyber Twin Dragon", 0);
        d.activate(0, chain);
        d.settle();
        d.activate(0, bond);
        d.passAll();
        pick(d, twin);
        pick(d, a, b);
        option(d, 0);
        option(d, 1);                           // sans Chain Material
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    @Test
    void fiend_griefing_melange_puis_envoie_un_demon() {
        RealDuel d = fresh();
        CardInstance trap = d.setCard(GRIEF, 0), theirs = d.grave(FILLER, 1), fiend = d.deck(PIRMAIS, 0);
        d.activate(0, trap, theirs);
        d.passAll();
        option(d, 0);
        pick(d, fiend);
        d.settle();
        assertEquals(0, d.graveSize(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fiend));
    }

    // ------------------------------------------------------------------ Junk Anchor / Magma Dragon

    @Test
    void junk_anchor_invoque_puis_synchronise_et_bannit_les_materiels() {
        RealDuel d = fresh();
        CardInstance anchor = d.monster(ANCHOR, 0), cost = d.hand(FILLER, 0), junk = d.grave("Junk Servant", 0);
        CardInstance warrior = extra(d, "Junk Gardna", 0);
        d.activate(0, anchor, junk);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, warrior));
        assertEquals(ZoneType.BANISHED, zone(d, anchor));
        assertEquals(ZoneType.BANISHED, zone(d, junk));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    @Test
    void magma_dragon_ramene_un_wyrm_annule_et_bloque_les_autres() {
        RealDuel d = fresh();
        CardInstance reborn = d.hand("Monster Reborn", 0), magma = d.grave(MAGMA, 0), wyrm = d.grave("Bixi, Water of the Yang Zing", 0),
                other = d.grave(MAGMA, 0);
        d.activate(0, reborn, magma);
        d.passAll();
        d.toTrigger(magma);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(other.uid), "« Magma Dragon » exclu");
        d.ok(0, new Action.Activate(magma.uid, "magma", List.of(wyrm.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wyrm));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, wyrm).position());
        CardInstance second = d.hand("Monster Reborn", 0), beaver = d.grave(FILLER, 0);
        var a = d.offer(0, second).orElseThrow();
        assertFalse(a.targetCandidates().contains(beaver.uid), "pas de non-Wyrm ce tour");
    }
}
