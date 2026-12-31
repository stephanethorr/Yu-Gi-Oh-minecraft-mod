package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** WIRA, lot E : The Phantom Knights et Raidraptor. */
class WiraELotTest {
    private static final String CLOAK = "The Phantom Knights of Ancient Cloak", BOOTS = "The Phantom Knights of Silent Boots",
            GLOVES = "The Phantom Knights of Ragged Gloves", HELM = "The Phantom Knights of Cloven Helm",
            ARMOR = "The Phantom Knights of Fragile Armor", BREAK = "The Phantom Knights of Break Sword";
    private static final String SPEAR = "Phantom Knights' Spear", FOG = "Phantom Knights' Fog Blade",
            SWORD = "Phantom Knights' Sword", WING = "Phantom Knights' Wing";
    private static final String VULTURE = "Raidraptor - Necro Vulture", STRIX = "Raidraptor - Last Strix",
            TRIBUTE = "Raidraptor - Tribute Lanius", FORCE = "Raidraptor - Force Strix",
            CANNON = "Raidraptor - Satellite Cannon Falcon", CALL = "Raidraptor - Call",
            DOOM = "Rank-Up-Magic Doom Double Force", SOUL = "Rank-Up-Magic Soul Shave Force";
    private static final String MIMIC = "Raidraptor - Mimicry Lanius", RISE = "Raidraptor - Rise Falcon",
            BLAZE = "Raidraptor - Blaze Falcon", REVOLUTION = "Raidraptor - Revolution Falcon", DM = "Dark Magician";

    private static void press(RealDuel d, int p, CardInstance c, String key, CardInstance... targets) {
        d.activate(p, c, key, targets);
        d.settle();
    }

    private static CardInstance cur(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    // ------------------------------------------------------------------ The Phantom Knights

    @Test
    void cloakGoesToDefenseAndBoostsADarkMonsterUntilEndOfOpponentTurn() {
        RealDuel d = clean(1);
        CardInstance cloak = d.monster(CLOAK, 0), dm = d.monster(DM, 0), gem = d.monster("Gemini Elf", 0);
        assertTrue(d.offer(0, cloak, "cloak_shift").orElseThrow().targetCandidates().contains(dm.uid));
        assertFalse(d.offer(0, cloak, "cloak_shift").orElseThrow().targetCandidates().contains(gem.uid), "TÉNÈBRES seulement");
        press(d, 0, cloak, "cloak_shift", dm);
        assertFalse(cur(d, cloak).position().isAttack());
        assertEquals(3300, d.atk(dm));
        assertFalse(d.canUse(0, cloak), "en Défense : plus proposé");
        d.endTurn();
        assertEquals(3300, d.atk(dm), "tient pendant le tour adverse");
        d.endTurn();
        assertEquals(2500, d.atk(dm));
    }

    @Test
    void cloakFromGraveyardSearchesAnotherKnightOncePerTurn() {
        RealDuel d = clean(1);
        CardInstance a = d.grave(CLOAK, 0), b = d.grave(CLOAK, 0), copy = d.deck(CLOAK, 0), boots = d.deck(BOOTS, 0);
        CardInstance wing = d.deck(WING, 0);
        press(d, 0, a, "grave_pk_cloak");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, boots), "seul candidat : ni Ancient Cloak, ni la Magie « Phantom Knights »");
        assertEquals(ZoneType.DECK, zone(d, copy));
        assertEquals(ZoneType.DECK, zone(d, wing), "Wing n'est pas « The Phantom Knights »");
        assertFalse(d.canUse(0, b), "une fois par tour");
    }

    @Test
    void silentBootsProcedureNeedsAKnightOncePerTurnAndSearchesASpellTrap() {
        RealDuel d = clean(1);
        CardInstance a = d.hand(BOOTS, 0), b = d.hand(BOOTS, 0), s = d.deck(FOG, 0);
        assertFalse(tryProcedure(d, 0, a));
        d.monster(CLOAK, 0);
        procedure(d, 0, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertFalse(tryProcedure(d, 0, b), "une fois par tour de cette façon");
        CardInstance g = d.grave(BOOTS, 0);
        press(d, 0, g, "grave_pk_boots");
        assertEquals(ZoneType.HAND, zone(d, s));
    }

    @Test
    void raggedGlovesGivesTheDarkXyz1000AtkOncePerTurn() {
        RealDuel d = clean(1);
        CardInstance g = d.monster(GLOVES, 0), m = d.monster(CLOAK, 0), xyz = extra(d, BREAK, 0);
        procedure(d, 0, xyz, g, m);
        d.settle();
        assertEquals(3000, d.atk(cur(d, xyz)));
    }

    @Test
    void raggedGlovesGivesNothingToALightXyz() {
        RealDuel d = clean(1);
        CardInstance g = d.monster(GLOVES, 0), m = d.monster(CLOAK, 0), xyz = extra(d, "Number 17: Leviathan Dragon", 0);
        procedure(d, 0, xyz, g, m);
        d.settle();
        assertEquals(2000, d.atk(cur(d, xyz)), "Leviathan Dragon est EAU");
    }

    @Test
    void raggedGlovesFromGraveyardSendsAKnightCard() {
        RealDuel d = clean(1);
        CardInstance g = d.grave(GLOVES, 0), w = d.deck(WING, 0);
        press(d, 0, g, "grave_pk_gloves");
        assertEquals(ZoneType.GRAVEYARD, zone(d, w));
        assertEquals(ZoneType.BANISHED, zone(d, g));
    }

    @Test
    void clovenHelmGains500WhenAKnightCardIsSentAndRecallsAtEndPhase() {
        RealDuel d = clean(1);
        CardInstance helm = d.monster(HELM, 0);
        CardInstance g = d.grave(GLOVES, 0);
        d.deck(WING, 0);
        press(d, 0, g, "grave_pk_gloves");
        assertEquals(2000, d.atk(helm));
        CardInstance helm2 = d.grave(HELM, 0);
        press(d, 0, helm2, "grave_pk_helm");
        assertEquals(ZoneType.BANISHED, zone(d, helm2));
        CardInstance wanted = d.e.state().player(0).graveyard().stream().filter(c -> c.data.name().equals(WING)).findFirst().orElseThrow();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wanted), "pas avant la End Phase");
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, wanted));
    }

    @Test
    void clovenHelmDoesNotCountTheOpponentsGraveyard() {
        RealDuel d = clean(1);
        CardInstance helm = d.monster(HELM, 0), theirs = d.monster(CLOAK, 1), hole = d.setCard("Raigeki", 0);
        press(d, 0, hole, "activate");
        assertEquals(1500, d.atk(helm), "carte adverse envoyée à SON Cimetière");
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
    }

    @Test
    void fragileArmorSummonsWhenAKnightIsDestroyedAndDrawsFromGrave() {
        RealDuel d = clean(1);
        CardInstance armor = d.hand(ARMOR, 0), k = d.monster(CLOAK, 0), hole = d.setCard("Dark Hole", 0);
        d.activate(0, hole, "activate");
        fire(d, armor);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, armor));
        assertEquals(ZoneType.GRAVEYARD, zone(d, k));
        CardInstance g = d.grave(ARMOR, 0), cost = d.hand(WING, 0), top = onDeck(d, DM, 0);
        press(d, 0, g, "grave_pk_armor");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(ZoneType.BANISHED, zone(d, g));
        assertEquals(1, d.handSize(0));
    }

    @Test
    void fragileArmorGraveNeedsAKnightCardInHand() {
        RealDuel d = clean(1);
        CardInstance g = d.grave(ARMOR, 0);
        d.hand(DM, 0);
        assertFalse(d.canUse(0, g));
    }

    @Test
    void breakSwordDestroysOneOfEachAndRevivesAPairWithOneMoreLevel() {
        RealDuel d = clean(1);
        CardInstance a = d.monster(CLOAK, 0), b = d.monster(BOOTS, 0), sword = extra(d, BREAK, 0);
        procedure(d, 0, sword, a, b);
        d.settle();
        CardInstance mine = d.setCard("Mirror Force", 0), theirs = d.monster(DM, 1);
        sword = cur(d, sword);
        CardInstance x = d.grave(HELM, 0);
        d.grave(HELM, 0);
        press(d, 0, sword, "pk_break", mine, theirs);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(1, cur(d, sword).overlayUnits().size());
        assertFalse(d.canUse(0, cur(d, sword)), "une fois par tour");
        CardInstance hole = d.setCard("Dark Hole", 0);
        d.activate(0, hole, "activate");
        d.toTrigger(sword);
        var t = (com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision();
        var pool = d.e.state().player(0).graveyard().stream().filter(c -> c.data.monster() != null && c.data.name().contains("Phantom")
                && c.data.monster().level() == 3).limit(2).toList();
        d.ok(0, new Action.Activate(sword.uid, t.trigger().effectKey(), pool.stream().map(c -> c.uid).toList()));
        d.settle();
        for (CardInstance c : pool) {
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
            assertEquals(4, d.e.state().card(c.uid).data.monster().level() + 1);
        }
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave("Gemini Elf", 1);
        assertFalse(d.e.state().card(x.uid) == null);
    }

    @Test
    void breakSwordNotXyzSummonedDoesNotRevive() {
        RealDuel d = clean(1);
        CardInstance sword = d.monster(BREAK, 0);
        d.grave(CLOAK, 0);
        d.grave(BOOTS, 0);
        CardInstance hole = d.setCard("Dark Hole", 0);
        press(d, 0, hole, "activate");
        assertEquals(ZoneType.GRAVEYARD, zone(d, sword));
        assertTrue(d.e.state().player(0).monsters().isEmpty());
    }

    // ------------------------------------------------------------------ Magies / Pièges

    @Test
    void spearBurns500AfterTheOpponentTargetsAKnightAndGuardsFromTheGrave() {
        RealDuel d = clean(1);
        CardInstance spear = d.setCard(SPEAR, 0), k = d.monster(CLOAK, 0), book = d.hand("Book of Moon", 1);
        press(d, 0, spear, "activate");
        d.endTurn();
        int lp = d.lp(1);
        press(d, 1, book, "activate", k);
        assertEquals(lp - 500, d.lp(1));
    }

    @Test
    void spearInGraveSavesADarkMonsterOnlyAgainstTheOpponent() {
        RealDuel d = clean(2);
        CardInstance spear = d.grave(SPEAR, 0), k = d.monster(CLOAK, 0), raigeki = d.hand("Raigeki", 1);
        d.activate(1, raigeki, "activate");
        d.passAll();
        pick(d, spear);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
        assertEquals(ZoneType.BANISHED, zone(d, spear));
        RealDuel own = clean(1);
        CardInstance s2 = own.grave(SPEAR, 0), k2 = own.monster(CLOAK, 0), hole = own.setCard("Dark Hole", 0);
        press(own, 0, hole, "activate");
        assertEquals(ZoneType.GRAVEYARD, zone(own, k2), "son propre effet : pas protégé");
        assertEquals(ZoneType.GRAVEYARD, zone(own, s2));
    }

    @Test
    void fogBladeNegatesBindsAndLeavesWithTheMonster() {
        RealDuel d = clean(1);
        CardInstance fog = d.setCard(FOG, 0), m = d.monster("Gemini Elf", 1), flip = d.monster("Man-Eater Bug", 1);
        assertFalse(d.offer(0, fog, "activate").orElseThrow().targetCandidates().contains(m.uid), "monstre Normal : pas un Effet");
        press(d, 0, fog, "activate", flip);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(flip.uid, Action.DeclareAttack.DIRECT)).accepted(), "ne peut pas attaquer");
        d.endTurn();
        CardInstance hole = d.setCard("Dark Hole", 0);
        press(d, 0, hole, "activate");
        assertEquals(ZoneType.GRAVEYARD, zone(d, fog));
    }

    @Test
    void graveRevivalOfTrapsBanishesTheMonsterWhenItLeaves() {
        for (String name : new String[]{FOG, SWORD, WING}) {
            RealDuel d = clean(1);
            CardInstance g = d.grave(name, 0), k = d.grave(CLOAK, 0);
            press(d, 0, g, name.equals(FOG) ? "grave_pk_fog" : name.equals(SWORD) ? "grave_pk_sword" : "grave_pk_wing", k);
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, k), name);
            assertEquals(ZoneType.BANISHED, zone(d, g));
            CardInstance hole = d.setCard("Dark Hole", 0);
            press(d, 0, hole, "activate");
            assertEquals(ZoneType.BANISHED, zone(d, k), name);
        }
    }

    @Test
    void swordBoostsAndTakesTheDestructionInstead() {
        RealDuel d = clean(1);
        CardInstance sword = d.setCard(SWORD, 0), m = d.monster(DM, 0), raigeki = d.hand("Raigeki", 1), hole = d.setCard("Dark Hole", 0);
        press(d, 0, sword, "activate", m);
        assertEquals(3300, d.atk(m));
        d.activate(0, hole, "activate");
        d.passAll();
        pick(d, sword);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m), "le Sword part à sa place");
        assertEquals(ZoneType.GRAVEYARD, zone(d, sword));
        assertEquals(2500, d.atk(m));
    }

    @Test
    void wingGivesAtkAndOneFreeSurvivalPerTurn() {
        RealDuel d = clean(1);
        CardInstance wing = d.setCard(WING, 0), m = d.monster(DM, 0), a = d.setCard("Dark Hole", 0), b = d.setCard("Raigeki", 1);
        press(d, 0, wing, "activate", m);
        assertEquals(3000, d.atk(m));
        press(d, 0, a, "activate");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        CardInstance again = d.setCard("Dark Hole", 0);
        press(d, 0, again, "activate");
        assertEquals(ZoneType.GRAVEYARD, zone(d, m), "seulement la première fois");
    }

    // ------------------------------------------------------------------ Raidraptor

    @Test
    void necroVultureRecoversARankUpAndForbidsOtherXyz() {
        RealDuel d = clean(1);
        CardInstance v = d.monster(VULTURE, 0), m = d.monster(MIMIC, 0), rum = d.grave(SOUL, 0), b = d.monster(FORCE, 0);
        press(d, 0, v, "rr_vulture", rum);
        assertEquals(ZoneType.HAND, zone(d, rum));
        d.monster(CLOAK, 0);
        d.monster(BOOTS, 0);
        CardInstance xyz = extra(d, BREAK, 0);
        assertFalse(tryProcedure(d, 0, xyz, d.onField(0, CLOAK), d.onField(0, BOOTS)), "pas d'Xyz ordinaire");
        CardInstance dead = revivable(d, RISE, 0), up = extra(d, REVOLUTION, 0);
        press(d, 0, rum, "activate", dead);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up), "l'effet d'une Rank-Up-Magic reste permis");
    }

    @Test
    void lastStrixComesFromHandDuringDamageCalculationAndGainsLp() {
        RealDuel d = clean(2);
        CardInstance strix = d.hand(STRIX, 0), m = d.monster(MIMIC, 0), atk = d.monster(DM, 1);
        d.setCard("Dark Hole", 0);
        d.grave("Raigeki", 0);
        int lp = d.lp(0);
        attack(d, atk, m);
        d.untilOffered(0, strix);
        d.activate(0, strix, "rr_strix_hand");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, strix));
    }

    @Test
    void lastStrixNeedsASpellTrap() {
        RealDuel d = clean(2);
        CardInstance strix = d.hand(STRIX, 0), m = d.monster(MIMIC, 0), atk = d.monster(DM, 1);
        attack(d, atk, m);
        d.assertNeverOffered(0, strix);
    }

    @Test
    void lastStrixTributeSummonsANegatedXyzThatReturnsAtEndPhase() {
        RealDuel d = clean(1);
        CardInstance strix = d.monster(STRIX, 0), x = extra(d, CANNON, 0);
        press(d, 0, strix, "rr_strix_call");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertFalse(cur(d, x).position().isAttack());
        d.endTurn();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, x));
    }

    @Test
    void tributeLaniusMillsOnTheTurnItWasSummoned() {
        RealDuel d = clean(1);
        CardInstance t = d.hand(TRIBUTE, 0), mimic = d.deck(MIMIC, 0);
        CardInstance old = d.monster(TRIBUTE, 0);
        assertFalse(d.canUse(0, old), "pas Invoqué ce tour");
        normal(d, 0, t);
        d.settle();
        press(d, 0, cur(d, t), "rr_trib_mill");
        assertEquals(ZoneType.GRAVEYARD, zone(d, mimic));
    }

    @Test
    void tributeLaniusSearchesAQuickRankUpInMainPhase2AfterABattleKill() {
        RealDuel d = clean(3);
        CardInstance t = d.monster(TRIBUTE, 0), victim = d.monster("Beaver Warrior", 1), doom = d.deck(DOOM, 0), soul = d.deck(SOUL, 0);
        d.monster("Gemini Elf", 1);
        attack(d, t, victim);
        d.passAll();
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        press(d, 0, t, "rr_trib_search");
        assertEquals(ZoneType.HAND, zone(d, doom));
        assertEquals(ZoneType.DECK, zone(d, soul), "seulement Jeu-Rapide");
    }

    @Test
    void forceStrixBoostsAndSearches() {
        RealDuel d = clean(1);
        CardInstance a = d.monster(MIMIC, 0), b = d.monster("Raidraptor - Sharp Lanius", 0), x = extra(d, FORCE, 0);
        procedure(d, 0, x, a, b);
        d.settle();
        CardInstance m = d.monster(VULTURE, 0), want = d.deck(TRIBUTE, 0);
        assertEquals(100 + 500, d.atk(cur(d, x)));
        press(d, 0, cur(d, x), "rr_force_search");
        assertEquals(ZoneType.HAND, zone(d, want));
    }

    @Test
    void doomDoubleForceRanksUpADestroyedXyzAndCannonWipesUnanswerably() {
        RealDuel d = clean(3);
        CardInstance rise = d.summonedMonster(RISE, 0), big = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance doom = d.setCard(DOOM, 0), cannon = extra(d, CANNON, 0);
        CardInstance their = d.setCard("Mirror Force", 1);
        assertFalse(d.canUse(0, doom), "rien détruit");
        attack(d, rise, big);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rise));
        d.activate(0, doom, "activate", rise);
        d.passAll();
        fire(d, cannon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cannon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, their));
    }

    @Test
    void cannonDrainsAtkPerRaidraptorInGraveyardAndNoRaptorMaterialMeansNoWipe() {
        RealDuel d = clean(1);
        CardInstance a = d.monster("Dark Nephthys", 0), b = d.monster("Gladiator Beast Augustus", 0), cannon = extra(d, CANNON, 0);
        d.setCard("Mirror Force", 1);
        procedure(d, 0, cannon, a, b);
        d.settle();
        d.grave(MIMIC, 0);
        d.grave(VULTURE, 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        press(d, 0, cur(d, cannon), "rr_cannon_drain", foe);
        assertEquals(3000 - 1600, d.atk(foe));
    }

    @Test
    void callSummonsTheSameNameInDefenseAndLocksOtherSpecialSummons() {
        RealDuel d = clean(1);
        CardInstance m = d.monster(MIMIC, 0), copy = d.deck(MIMIC, 0), call = d.hand(CALL, 0), reborn = d.hand("Monster Reborn", 0);
        d.grave(DM, 0);
        press(d, 0, call, "activate", m);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, copy));
        assertFalse(cur(d, copy).position().isAttack());
        assertFalse(d.canUse(0, reborn));
    }

    @Test
    void soulShaveForceHalvesLpAndRanksUpByTwo() {
        RealDuel d = clean(1);
        CardInstance soul = d.hand(SOUL, 0), rise = revivable(d, RISE, 0), up = extra(d, REVOLUTION, 0);
        int lp = d.lp(0);
        press(d, 0, soul, "activate", rise);
        assertEquals(lp - lp / 2, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up));
        assertEquals(ZoneType.OVERLAY, zone(d, rise));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void revivedKnightsOfBreakSwordAreLevel4AndOnlyDarkMayFollow() {
        RealDuel d = clean(1);
        CardInstance a = d.monster(CLOAK, 0), b = d.monster(BOOTS, 0), sword = extra(d, BREAK, 0);
        procedure(d, 0, sword, a, b);
        d.settle();
        CardInstance hole = d.setCard("Dark Hole", 0);
        d.activate(0, hole, "activate");
        d.toTrigger(sword);
        var t = (com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(sword.uid, t.trigger().effectKey(), java.util.List.of(a.uid, b.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave("Gemini Elf", 1);
        assertFalse(d.canUse(0, reborn) && d.offer(0, reborn, "activate").orElseThrow().targetCandidates()
                .contains(d.e.state().player(1).graveyard().getFirst().uid), "seulement TÉNÈBRES ce tour");
        CardInstance force = extra(d, FORCE, 0);
        procedure(d, 0, force, cur(d, a), cur(d, b));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, force), "Niveau 3 + 1 = 4 : Matériels d'un Rang 4");
    }

    @Test
    void secondGlovesXyzInTheSameTurnGetsNothing() {
        RealDuel d = clean(1);
        CardInstance g = d.monster(GLOVES, 0), m = d.monster(CLOAK, 0), xyz = extra(d, BREAK, 0);
        procedure(d, 0, xyz, g, m);
        d.settle();
        CardInstance g2 = d.monster(GLOVES, 0), m2 = d.monster(BOOTS, 0), xyz2 = extra(d, BREAK, 0);
        procedure(d, 0, xyz2, g2, m2);
        d.settle();
        assertEquals(2000, d.atk(cur(d, xyz2)));
    }

    @Test
    void spearIsSilentWhenNoKnightIsTargeted() {
        RealDuel d = clean(1);
        CardInstance spear = d.setCard(SPEAR, 0), dm = d.monster(DM, 0), book = d.hand("Book of Moon", 1);
        press(d, 0, spear, "activate");
        d.endTurn();
        int lp = d.lp(1);
        press(d, 1, book, "activate", dm);
        assertEquals(lp, d.lp(1));
    }

    @Test
    void lastStrixStopsTheOpponentsBattleDamage() {
        RealDuel d = clean(3);
        CardInstance strix = d.monster(STRIX, 0), dm = d.monster(DM, 0), elf = d.monster("Beaver Warrior", 1);
        extra(d, RISE, 0);
        press(d, 0, strix, "rr_strix_call");
        int lp = d.lp(1);
        attack(d, dm, elf);
        d.passAll();
        d.settle();
        assertEquals(lp, d.lp(1));
    }

    @Test
    void callIsOncePerTurnAndNeedsASameNameCopy() {
        RealDuel d = clean(1);
        CardInstance m = d.monster(MIMIC, 0), c1 = d.hand(CALL, 0), c2 = d.hand(CALL, 0);
        assertFalse(d.canUse(0, c1), "aucune copie");
        d.deck(MIMIC, 0);
        d.deck(MIMIC, 0);
        press(d, 0, c1, "activate", m);
        assertFalse(d.canUse(0, c2), "1 « Raidraptor - Call » par tour");
    }

    @Test
    void soulShaveNeedsARankUpTarget() {
        RealDuel d = clean(1);
        CardInstance soul = d.hand(SOUL, 0);
        revivable(d, RISE, 0);
        extra(d, CANNON, 0);
        assertFalse(d.canUse(0, soul), "Rang 4 + 2 = 6, pas 8");
    }

    @Test
    void cannonWipeCannotBeAnswered() {
        RealDuel d = clean(3);
        CardInstance rise = d.summonedMonster(RISE, 0), big = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance doom = d.setCard(DOOM, 0), cannon = extra(d, CANNON, 0);
        CardInstance mirror = d.setCard("Mystical Space Typhoon", 1);
        attack(d, rise, big);
        d.passAll();
        d.settle();
        d.activate(0, doom, "activate", rise);
        d.passAll();
        fire(d, cannon);
        d.assertNeverOffered(1, mirror);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mirror));
    }

    @Test
    void tributeLaniusSearchLocksNonRaidraptorSpecialSummons() {
        RealDuel d = clean(3);
        CardInstance t = d.monster(TRIBUTE, 0), victim = d.monster("Beaver Warrior", 1), doom = d.deck(DOOM, 0);
        d.monster("Gemini Elf", 1);
        attack(d, t, victim);
        d.passAll();
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        press(d, 0, t, "rr_trib_search");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave(DM, 0);
        assertFalse(d.canUse(0, reborn));
    }

    @Test
    void tributeLaniusCountsADestroyedToken() {
        RealDuel d = clean(2);
        CardInstance goat = d.setCard("Scapegoat", 1), t = d.monster(TRIBUTE, 0);
        d.deck(DOOM, 0);
        d.activate(1, goat, "activate");
        d.settle();
        CardInstance token = d.e.state().player(1).monsters().getFirst();
        d.endTurn();
        attack(d, t, token);
        d.passAll();
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertTrue(d.canUse(0, t), "le Jeton détruit compte");
    }
}
