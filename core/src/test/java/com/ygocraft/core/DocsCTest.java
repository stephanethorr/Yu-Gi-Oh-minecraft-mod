package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot C de DOCS (et cartes SDSE, YF08, J1510, DOCSSP) : un comportement par phrase de chaque carte. */
class DocsCTest {
    private static final String GAIA = "Gaia The Fierce Knight", BLS = "Black Luster Soldier", SUPER = "Black Luster Soldier - Super Soldier";

    private static RealDuel at(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Comme {@code passThenPick}, la question de position (Attaque / Défense) en plus. */
    private static void resolve(RealDuel d, CardInstance... picks) {
        var wanted = new java.util.ArrayList<>(java.util.Arrays.stream(picks).map(x -> x.uid).toList());
        d.passAll();
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.SelectCards q; i++) {
            List<Integer> chosen = q.promptKey().equals("ygocraft.select.position") ? List.of(0)
                    : wanted.stream().filter(q.candidates()::contains).limit(q.max()).toList();
            if (chosen.size() < q.min()) chosen = q.candidates().subList(0, q.min());
            wanted.removeAll(chosen);
            d.ok(q.player(), new Action.Select(chosen));
            d.passAll();
        }
        assertTrue(wanted.isEmpty(), () -> "jamais demandé : uid " + wanted);
    }

    private static void fireKey(RealDuel d, CardInstance c, String key) {
        for (int i = 0; i < 6; i++) {
            d.toTrigger(c);
            var t = (PendingDecision.PlaceTrigger) d.decision();
            if (t.trigger().effectKey().equals(key)) {
                d.ok(t.player(), new Action.Activate(c.uid, key, List.of()));
                return;
            }
            d.settleOneForTest();
        }
        fail("jamais proposé : " + key);
    }

    private static void act(RealDuel d, CardInstance c, String key, CardInstance... targets) {
        d.activate(d.e.state().turnPlayer(), c, key, targets);
    }

    // ---------------------------------------------------------------- Charging Gaia the Fierce Knight

    @Test
    void chargingGaiaIsNormalSummonedWithoutTributeWithOriginalAtk1900() {
        RealDuel d = at(1);
        CardInstance g = d.hand("Charging Gaia the Fierce Knight", 0);
        normal(d, 0, g);
        d.passAll();
        assertEquals(1900, d.atk(now(d, g)));
    }

    @Test
    void chargingGaiaWithTributesKeepsItsAtk() {
        RealDuel d = at(1);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance g = d.hand("Charging Gaia the Fierce Knight", 0);
        normal(d, 0, g, a, b);
        d.passAll();
        assertEquals(2300, d.atk(now(d, g)));
    }

    @Test
    void chargingGaiaSpecialSummonedKeepsItsAtkAndSearchesWhenTributedForATributeSummon() {
        RealDuel d = at(1);
        CardInstance g = d.grave("Charging Gaia the Fierce Knight", 0), found = d.deck(BLS, 0);
        CardInstance reborn = d.hand("Monster Reborn", 0), skull = d.hand("Summoned Skull", 0);
        d.activate(0, reborn, g);
        d.passAll();
        d.settle();
        assertEquals(2300, d.atk(now(d, g)));
        normal(d, 0, skull, g);
        fire(d, g);
        resolve(d, found);
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void chargingGaiaTributedForACostSearchesAndBeingSentIsNotATribute() {
        RealDuel d = at(1);
        CardInstance g = d.monster("Charging Gaia the Fierce Knight", 0), found = d.deck(BLS, 0);
        CardInstance catapult = d.monster("Catapult Turtle", 0);
        d.activate(0, catapult);
        pick(d, g);
        fire(d, g);
        resolve(d, found);
        assertEquals(ZoneType.HAND, zone(d, found));

        RealDuel e = at(1);
        CardInstance g2 = e.monster("Charging Gaia the Fierce Knight", 0);
        e.deck(BLS, 0);
        CardInstance hole = e.hand("Dark Hole", 0);
        e.activate(0, hole);
        e.passAll();
        assertFalse(e.decision() instanceof PendingDecision.PlaceTrigger, "détruit, pas Sacrifié");
    }

    // ---------------------------------------------------------------- Super Soldier Soul

    @Test
    void superSoldierSoulBecomesBlackLusterSoldierUntilOpponentsEndPhase() {
        RealDuel d = at(1);
        CardInstance soul = d.monster("Super Soldier Soul", 0);
        assertFalse(d.canUse(0, soul), "rien à envoyer");
        CardInstance fodder = d.hand(BLS, 0);
        act(d, soul, "soul_become");
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(3000, d.atk(now(d, soul)));
        assertEquals(BLS, now(d, soul).nameOverride());
        d.endTurn();
        assertEquals(3000, d.atk(now(d, soul)), "tour adverse compris");
        assertEquals(BLS, now(d, soul).nameOverride());
        d.endTurn();
        assertEquals(0, d.atk(now(d, soul)));
        assertNull(now(d, soul).nameOverride());
    }

    @Test
    void superSoldierSoulInTheGraveyardSearchesAKnight() {
        RealDuel d = at(1);
        CardInstance soul = d.grave("Super Soldier Soul", 0), knight = d.deck("Evening Twilight Knight", 0);
        act(d, soul, "grave_soul");
        resolve(d, knight);
        assertEquals(ZoneType.BANISHED, zone(d, soul));
        assertEquals(ZoneType.HAND, zone(d, knight));
    }

    // ---------------------------------------------------------------- Beginning Knight / Evening Twilight Knight

    /** Répond d'abord « quel Monstre Rituel » s'il y en a plusieurs, puis les Sacrifices. */
    private static void ritualOf(RealDuel d, CardInstance monster, CardInstance... sacrifices) {
        var q = untilQuestion(d);
        if (q.promptKey().equals("ygocraft.select.ritual_monster")) d.ok(q.player(), new Action.Select(List.of(monster.uid)));
        ritualWith(d, sacrifices);
    }

    private static CardInstance ritualWithKnights(RealDuel d, CardInstance... knights) {
        CardInstance bls = d.hand(SUPER, 0), spell = d.hand("Super Soldier Ritual", 0);
        d.activate(0, spell);
        ritualOf(d, bls, knights);
        d.passAll();
        d.settle();
        return now(d, bls);
    }

    @Test
    void ritualSummonedWithBothKnightsGainsBothSetsOfEffects() {
        RealDuel d = at(1);
        CardInstance a = d.hand("Beginning Knight", 0), b = d.hand("Evening Twilight Knight", 0);
        CardInstance foe = d.monster("Gemini Elf", 1), foe2 = d.monster("Beaver Warrior", 1), inHand = d.hand("Sangan", 1);
        CardInstance bls = ritualWithKnights(d, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, bls.zone());
        act(d, bls, "gift_banish_beginning", foe);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertTrue(d.offer(0, bls, "gift_banish_beginning").isEmpty(), "une fois par tour");
        act(d, bls, "gift_banish_evening", foe2);
        d.passAll();
        act(d, bls, "gift_hand");
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, inHand));
        assertFalse(now(d, inHand).isFaceUp(), "face verso");
        d.endTurn();
        assertEquals(ZoneType.BANISHED, zone(d, inHand), "jusqu'à SA prochaine End Phase");
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, inHand));
    }

    @Test
    void beginningKnightGiftAttacksASecondTimeOnlyOnce() {
        RealDuel d = at(3);
        CardInstance a = d.hand("Beginning Knight", 0), filler = d.hand("Beaver Warrior", 0);
        CardInstance f1 = d.monster("Beaver Warrior", 1), f2 = d.monster("Beaver Warrior", 1), f3 = d.monster("Beaver Warrior", 1);
        CardInstance bls = ritualWithKnights(d, a, filler);
        attack(d, bls, f1);
        fireKey(d, bls, "gift_twice");
        d.passAll();
        attack(d, bls, f2);
        d.passAll();
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().effectKey().equals("gift_twice"), "pas de 3e attaque");
            d.settleOneForTest();
        }
        assertFalse(d.submit(0, new Action.DeclareAttack(bls.uid, f3.uid)).accepted());
    }

    @Test
    void knightsBanishedFromTheGraveyardSearchTheirCards() {
        RealDuel d = at(1);
        CardInstance a = d.grave("Beginning Knight", 0), b = d.grave("Evening Twilight Knight", 0);
        CardInstance spell = d.deck("Black Luster Ritual", 0), monster = d.deck(SUPER, 0);
        CardInstance revival = d.grave("Super Soldier Ritual", 0);
        d.hand(SUPER, 0);
        act(d, revival, "grave_ritual");
        pick(d, a, b);
        fire(d, a);
        fire(d, b);
        resolve(d, spell, monster);
        assertEquals(ZoneType.HAND, zone(d, spell));
        assertEquals(ZoneType.HAND, zone(d, monster));
    }

    // ---------------------------------------------------------------- Black Luster Soldier - Super Soldier

    @Test
    void superSoldierBurnsByOriginalAtkAndSummonsAGaiaWhenDestroyedByBattle() {
        RealDuel d = at(3);
        CardInstance bls = d.monster(SUPER, 0), foe = d.monster("Gemini Elf", 1);
        int lp = d.lp(1);
        attack(d, bls, foe);
        d.settle();
        assertEquals(lp - (3000 - 1900) - 1900, d.lp(1));

        RealDuel e = at(3);
        CardInstance mine = e.monster(SUPER, 0), big = e.monster("Blue-Eyes Ultimate Dragon", 1), gaia = e.deck(GAIA, 0);
        attack(e, mine, big);
        fire(e, mine);
        resolve(e, gaia);
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, gaia));
    }

    @Test
    void superSoldierDestroyedByTheOpponentsEffectSummonsAGaiaButNotByItsOwner() {
        RealDuel d = at(2);
        CardInstance bls = d.monster(SUPER, 0), gaia = d.grave(GAIA, 0), hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.passAll();
        fire(d, bls);
        resolve(d, gaia);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gaia));

        RealDuel e = at(1);
        e.monster(SUPER, 0);
        e.grave(GAIA, 0);
        CardInstance own = e.hand("Dark Hole", 0);
        e.activate(0, own);
        e.passAll();
        assertFalse(e.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void onlyOneSuperSoldierIsSpecialSummonedPerTurn() {
        RealDuel d = at(1);
        CardInstance a = d.grave(SUPER, 0), b = d.grave(SUPER, 0);
        a.markProperlySummoned();
        b.markProperlySummoned();
        CardInstance r1 = d.hand("Monster Reborn", 0), r2 = d.hand("Call of the Haunted", 0);
        d.activate(0, r1, a);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertFalse(d.canUse(0, r2));
    }

    // ---------------------------------------------------------------- Super Soldier Ritual

    @Test
    void superSoldierRitualNeedsExactlyEightLevels() {
        RealDuel d = at(1);
        d.hand(SUPER, 0);
        CardInstance spell = d.hand("Super Soldier Ritual", 0);
        d.hand("Summoned Skull", 0);
        d.hand("Gemini Elf", 0);
        assertFalse(d.canUse(0, spell), "6 + 4 ne fait pas 8");
        d.hand("Sangan", 0);
        d.hand("Sangan", 0);
        assertFalse(d.canUse(0, spell), "3+3 et 4+3 non plus");
        d.hand("Beaver Warrior", 0);
        assertTrue(d.canUse(0, spell), "4 + 4");
    }

    @Test
    void superSoldierRitualFromTheGraveyard() {
        RealDuel d = at(1);
        CardInstance spell = d.grave("Super Soldier Ritual", 0), light = d.grave("Shining Angel", 0), dark = d.grave("Sangan", 0);
        CardInstance bls = d.hand(SUPER, 0);
        act(d, spell, "grave_ritual");
        pick(d, light, dark);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bls));
        assertEquals(ZoneType.BANISHED, zone(d, spell));
        assertEquals(ZoneType.BANISHED, zone(d, light));
        assertEquals(ZoneType.BANISHED, zone(d, dark));
    }

    @Test
    void superSoldierRitualCannotBeUsedTheTurnItWasSent() {
        RealDuel d = at(1);
        d.hand(SUPER, 0);
        d.grave("Shining Angel", 0);
        d.grave("Sangan", 0);
        CardInstance spell = d.hand("Super Soldier Ritual", 0), a = d.hand("Beaver Warrior", 0), b = d.hand("Beaver Warrior", 0);
        d.hand(SUPER, 0);
        d.activate(0, spell);
        ritualOf(d, d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals(SUPER)).findFirst().orElseThrow(), a, b);
        d.passAll();
        d.settle();
        assertTrue(d.offer(0, now(d, spell), "grave_ritual").isEmpty());
        d.endTurn();
        d.endTurn();
        assertTrue(d.offer(0, now(d, spell), "grave_ritual").isPresent());
    }

    // ---------------------------------------------------------------- Gateway to Chaos

    @Test
    void gatewayToChaosSearchesCountsMonstersAndTradesThreeCounters() {
        RealDuel d = at(1);
        CardInstance gaia = d.deck(GAIA, 0), ritual = d.deck("Black Luster Ritual", 0);
        CardInstance gate = d.hand("Gateway to Chaos", 0), second = d.hand("Gateway to Chaos", 0);
        d.activate(0, gate);
        resolve(d, gaia);
        assertEquals(ZoneType.HAND, zone(d, gaia));
        assertFalse(d.canUse(0, second), "1 activation par tour");
        d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        assertTrue(d.offer(0, gate, "gate_search").isEmpty(), "pas assez de compteurs");
        d.activate(0, hole);
        d.passAll();
        assertTrue(d.offer(0, gate, "gate_search").isEmpty(), "2 compteurs seulement");
        CardInstance t = d.monster("Beaver Warrior", 0), hole2 = d.hand("Dark Hole", 0);
        d.activate(0, hole2);
        d.passAll();
        act(d, gate, "gate_search");
        resolve(d, ritual);
        assertEquals(ZoneType.HAND, zone(d, ritual));
        assertEquals(ZoneType.GRAVEYARD, zone(d, t));
    }

    // ---------------------------------------------------------------- Super Soldier Rebirth

    @Test
    void rebirthSwapsForADifferentNameFromTheHand() {
        RealDuel d = at(1);
        CardInstance mine = d.monster(BLS, 0), trap = d.setCard("Super Soldier Rebirth", 0), same = d.hand(BLS, 0);
        assertFalse(d.canUse(0, trap), "même nom");
        CardInstance next = d.hand(SUPER, 0);
        d.activate(0, trap, mine);
        resolve(d, next);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
        assertEquals(ZoneType.HAND, zone(d, same));
    }

    @Test
    void rebirthInTheGraveyardRecoversAMonsterAfterTheTurnItWasSent() {
        RealDuel d = at(1);
        CardInstance trap = d.grave("Super Soldier Rebirth", 0), dead = d.grave(BLS, 0);
        d.endTurn();
        assertTrue(d.offer(0, trap, "grave_rebirth").isEmpty(), "pas pendant le tour adverse");
        d.endTurn();
        emptyHand(d, 0);
        act(d, trap, "grave_rebirth", dead);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, trap));
        assertEquals(ZoneType.HAND, zone(d, dead));
    }

    // ---------------------------------------------------------------- Super Soldier Shield

    @Test
    void shieldNegatesAndDestroysACardTargetingAMonsterOnTheField() {
        RealDuel d = at(2);
        CardInstance bls = d.monster(BLS, 0), shield = d.setCard("Super Soldier Shield", 0), book = d.hand("Book of Moon", 1);
        d.activate(1, book, bls);
        d.activate(0, shield);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, book));
        assertTrue(now(d, bls).isFaceUp());
    }

    @Test
    void shieldNeedsATargetAndABlackLusterSoldier() {
        RealDuel d = at(2);
        CardInstance other = d.monster("Gemini Elf", 0), shield = d.setCard("Super Soldier Shield", 0), book = d.hand("Book of Moon", 1);
        d.activate(1, book, other);
        d.assertNeverOffered(0, shield);
        RealDuel e = at(2);
        e.monster(BLS, 0);
        CardInstance s2 = e.setCard("Super Soldier Shield", 0), hole = e.hand("Dark Hole", 1);
        e.activate(1, hole);
        e.assertNeverOffered(0, s2);
    }

    @Test
    void shieldSetsItselfFromTheGraveyardAndIsBanishedWhenItLeaves() {
        RealDuel d = at(1);
        CardInstance shield = d.grave("Super Soldier Shield", 0);
        assertTrue(d.offer(0, shield, "grave_shield").isEmpty(), "aucun compteur");
        CardInstance library = d.monster("Royal Magical Library", 0), pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        d.passAll();
        act(d, shield, "grave_shield");
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, shield));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, now(d, shield));
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, shield));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, library));
    }

    // ---------------------------------------------------------------- Igknight Veteran

    @Test
    void igknightVeteranDestroysBothScalesAndAddsAFireWarrior() {
        RealDuel d = at(1);
        CardInstance vet = d.hand("Igknight Veteran", 0), squire = d.hand("Igknight Squire", 0), found = d.deck("Igknight Squire", 0);
        d.activate(0, vet);
        d.passAll();
        assertTrue(d.offer(0, now(d, vet), "pend_igknight").isEmpty(), "une seule échelle");
        d.activate(0, squire);
        d.passAll();
        act(d, now(d, vet), "pend_igknight");
        resolve(d, found);
        assertEquals(ZoneType.HAND, zone(d, found));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, vet));
    }

    // ---------------------------------------------------------------- Beast-Eyes Pendulum Dragon

    @Test
    void beastEyesMaterials() {
        var be = RealDuel.card("Beast-Eyes Pendulum Dragon");
        var dragon = RealDuel.card("Red-Eyes Black Dragon");
        var beast = RealDuel.card("Silver Fang");
        assertEquals(2, MaterialRules.fusionCount(be));
        assertTrue(MaterialRules.fusion(be, List.of(dragon, beast)));
        assertTrue(MaterialRules.fusion(be, List.of(beast, dragon)));
        assertFalse(MaterialRules.fusion(be, List.of(RealDuel.card("Blue-Eyes White Dragon"), beast)), "LUMIÈRE");
        assertFalse(MaterialRules.fusion(be, List.of(dragon, RealDuel.card("Beaver Warrior"))), "Bête-Guerrier");
    }

    @Test
    void beastEyesByTributeBurnsTheBeastsOriginalAtkAndCannotBeRevived() {
        RealDuel d = at(3);
        CardInstance dragon = d.monster("Red-Eyes Black Dragon", 0), fang = d.monster("Silver Fang", 0);
        CardInstance be = extra(d, "Beast-Eyes Pendulum Dragon", 0), foe = d.monster("Beaver Warrior", 1);
        procedure(d, 0, be, dragon, fang);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, be));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon), "Sacrifiés");
        int lp = d.lp(1);
        attack(d, now(d, be), foe);
        d.settle();
        assertEquals(lp - (3000 - 1200) - 1200, d.lp(1));
        CardInstance hole = d.hand("Dark Hole", 0), reborn = d.hand("Monster Reborn", 0);
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, hole);
        d.passAll();
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(be.uid)).orElse(false));
    }

    @Test
    void beastEyesCanBeFusionSummonedWithPolymerization() {
        RealDuel d = at(1);
        d.hand("Red-Eyes Black Dragon", 0);
        d.hand("Silver Fang", 0);
        CardInstance be = extra(d, "Beast-Eyes Pendulum Dragon", 0), poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, be));
    }

    // ---------------------------------------------------------------- Skilled Red Magician

    @Test
    void skilledRedCountsSpellsAndSummonsAnArchfiend() {
        RealDuel d = at(1);
        CardInstance red = d.monster("Skilled Red Magician", 0), found = d.deck("Terrorking Archfiend", 0);
        for (int i = 0; i < 3; i++) {
            assertTrue(d.offer(0, red, "skilled_red").isEmpty(), "moins de 3 compteurs");
            CardInstance pot = d.hand("Pot of Greed", 0);
            d.activate(0, pot);
            d.passAll();
        }
        act(d, red, "skilled_red");
        resolve(d, found);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, found));
        assertEquals(ZoneType.GRAVEYARD, zone(d, red));
    }

    @Test
    void skilledRedInTheGraveyardGivesACounter() {
        RealDuel d = at(1);
        CardInstance red = d.grave("Skilled Red Magician", 0), lib = d.monster("Royal Magical Library", 0);
        act(d, red, "grave_charge", lib);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, red));
    }

    // ---------------------------------------------------------------- Beelzeus

    @Test
    void beelzeusStandsAloneAndDrains() {
        RealDuel d = at(3);
        CardInstance beel = d.monster("Beelzeus of the Diabolic Dragons", 0), ally = d.monster("Gemini Elf", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        int lp = d.lp(0), theirs = d.lp(1);
        act(d, beel, "beelzeus_drain", foe);
        d.passAll();
        assertEquals(0, d.atk(now(d, foe)));
        assertEquals(lp + 2500, d.lp(0));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(ally.uid, foe.uid)).accepted(), "les autres n'attaquent pas");
        attack(d, beel, foe);
        d.settle();
        assertEquals(theirs - 2000, d.lp(1), "dommages de combat réduits de moitié");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beel));
    }

    @Test
    void beelzeusNeedsADarkTunerAndTwoNonTuners() {
        RealDuel d = at(1);
        CardInstance tuner = d.monster("Dark Resonator", 0), a = d.monster("Sangan", 0), b = d.monster("Gemini Elf", 0);
        CardInstance beel = extra(d, "Beelzeus of the Diabolic Dragons", 0), light = d.monster("Tune Warrior", 0);
        assertNotNull(d.whySynchro(beel, light, a, b), "Syntoniseur non TÉNÈBRES");
        d.synchro(0, beel, tuner, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beel));
    }

    // ---------------------------------------------------------------- Pot of The Forbidden

    private static RealDuel flipPot(CardInstance[] pot) {
        RealDuel d = at(1);
        pot[0] = d.monster("Pot of The Forbidden", 0, BattlePosition.FACE_DOWN_DEFENSE);
        return d;
    }

    private static void flip(RealDuel d, CardInstance pot, String option) {
        d.ok(0, new Action.FlipSummon(pot.uid));
        fire(d, pot);
        var q = untilQuestion(d);
        int i = q.optionKeys().indexOf("ygocraft.option." + option);
        assertTrue(i >= 0, () -> "option absente : " + q);
        d.ok(q.player(), new Action.Select(List.of(i)));
        d.passAll();
    }

    @Test
    void potDoesNotOfferToDrawWhileDrawsAreLocked() {
        CardInstance[] pot = new CardInstance[1];
        RealDuel d = flipPot(pot);
        CardInstance reload = d.hand("Igknight Reload", 0), m = d.hand("Majespecter Cat - Nekomata", 0);
        for (int i = 0; i < 4; i++) d.deck("Beaver Warrior", 0);
        d.activate(0, reload);
        ThsfATest.run(d, m);
        d.monster("Beaver Warrior", 1);
        d.ok(0, new Action.FlipSummon(pot[0].uid));
        fire(d, pot[0]);
        var q = untilQuestion(d);
        assertFalse(q.optionKeys().contains("ygocraft.option.pot_draw"), () -> "pioche proposée : " + q);
    }

    @Test
    void potDrawsTwo() {
        CardInstance[] pot = new CardInstance[1];
        RealDuel d = flipPot(pot);
        flip(d, pot[0], "pot_draw");
        assertEquals(2, d.handSize(0));
    }

    @Test
    void potReturnsAllSpellsAndTraps() {
        CardInstance[] pot = new CardInstance[1];
        RealDuel d = flipPot(pot);
        CardInstance a = d.setCard("Mirror Force", 0), b = d.setCard("Mirror Force", 1);
        flip(d, pot[0], "pot_return");
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    @Test
    void potDestroysOpposingMonsters() {
        CardInstance[] pot = new CardInstance[1];
        RealDuel d = flipPot(pot);
        CardInstance foe = d.monster("Gemini Elf", 1), mine = d.monster("Sangan", 0);
        flip(d, pot[0], "pot_destroy");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void potShufflesACardFromTheOpponentsHand() {
        CardInstance[] pot = new CardInstance[1];
        RealDuel d = flipPot(pot);
        CardInstance a = d.hand("Sangan", 1), b = d.hand("Gemini Elf", 1);
        flip(d, pot[0], "pot_shuffle");
        resolve(d, a);
        assertEquals(1, d.handSize(1));
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    // ---------------------------------------------------------------- Limit Overdrive

    @Test
    void limitOverdriveReturnsTwoSynchrosAndSummonsTheSum() {
        RealDuel d = at(1);
        CardInstance tuner = d.monster("Formula Synchron", 0), other = d.monster("Ally of Justice Catastor", 0);
        CardInstance big = extra(d, "X-Saber Urbellum", 0), spell = d.hand("Limit Overdrive", 0);
        d.activate(0, spell);
        pick(d, tuner, other);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, tuner));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, other));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
    }

    @Test
    void limitOverdriveNeedsATunerAndAMatchingLevel() {
        RealDuel d = at(1);
        d.monster("Ally of Justice Catastor", 0);
        d.monster("X-Saber Wayne", 0);
        extra(d, "X-Saber Urbellum", 0);
        CardInstance spell = d.hand("Limit Overdrive", 0);
        assertFalse(d.canUse(0, spell), "aucun Syntoniseur");
        d.monster("Formula Synchron", 0);
        assertTrue(d.canUse(0, spell));
    }

    // ---------------------------------------------------------------- Sphere Kuriboh

    @Test
    void sphereKuribohTurnsTheAttackerToDefense() {
        RealDuel d = at(2);
        CardInstance sphere = d.hand("Sphere Kuriboh", 0), foe = d.monster("Gemini Elf", 1);
        int lp = d.lp(0);
        attack(d, foe, null);
        fire(d, sphere);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sphere));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, foe).position());
        d.settle();
        assertEquals(lp, d.lp(0));
    }

    @Test
    void sphereKuribohIsBanishedFromTheGraveyardAsARitualMonster() {
        RealDuel d = at(1);
        CardInstance sphere = d.grave("Sphere Kuriboh", 0), bls = d.hand(SUPER, 0), spell = d.hand("Super Soldier Ritual", 0);
        CardInstance skull = d.hand("Summoned Skull", 0), mush = d.hand("Kuriboh", 0);
        d.activate(0, spell);
        ritualOf(d, bls, sphere, skull, mush);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bls));
        assertEquals(ZoneType.BANISHED, zone(d, sphere));
    }

    // ---------------------------------------------------------------- Samurai Cavalry of Reptier

    @Test
    void samuraiCavalryDestroysAFaceUpNonPendulumAttackTarget() {
        RealDuel d = at(3);
        CardInstance rider = d.monster("Samurai Cavalry of Reptier", 0), foe = d.monster("Summoned Skull", 1);
        attack(d, rider, foe);
        fire(d, rider);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rider));
    }

    @Test
    void samuraiCavalryIgnoresPendulumAndFaceDownMonsters() {
        for (String name : new String[]{"Igknight Squire", "Sangan"}) {
            RealDuel d = at(3);
            CardInstance rider = d.monster("Samurai Cavalry of Reptier", 0);
            CardInstance foe = d.monster(name, 1, name.equals("Sangan") ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_ATTACK);
            attack(d, rider, foe);
            for (int i = 0; i < 30 && d.decision() instanceof PendingDecision.RespondWindow; i++) d.settleOneForTest();
            assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == rider.uid, name);
        }
    }

    // ---------------------------------------------------------------- Giant Pairfish

    @Test
    void giantPairfishDiscardsAMonsterForASmallWyrm() {
        RealDuel d = at(1);
        CardInstance fish = d.monster("Giant Pairfish", 0), wyrm = d.deck("Magma Dragon", 0), big = d.deck("Giant Pairfish", 0);
        assertFalse(d.canUse(0, fish), "rien à défausser");
        CardInstance fodder = d.hand("Sangan", 0);
        d.activate(0, fish);
        resolve(d, wyrm);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wyrm));
        assertEquals(ZoneType.DECK, zone(d, big));
        d.hand("Sangan", 0);
        d.deck("Magma Dragon", 0);
        d.settle();
        assertTrue(d.offer(0, fish, "pairfish").isEmpty(), "une fois par tour");
    }

    // ---------------------------------------------------------------- Pendulum Area

    @Test
    void pendulumAreaDestroysBothScalesAndForbidsNonPendulumSpecialSummons() {
        RealDuel d = at(1);
        CardInstance a = d.hand("Igknight Squire", 0), b = d.hand("Igknight Veteran", 0), trap = d.setCard("Pendulum Area", 0);
        d.activate(0, a);
        d.passAll();
        d.activate(0, b);
        d.passAll();
        d.monster("Sangan", 0);
        assertFalse(d.canUse(0, trap), "un monstre non Pendule");
        d.e.state().moveCard(d.onField(0, "Sangan"), ZoneType.GRAVEYARD, 0, -1);
        d.monster("Samurai Cavalry of Reptier", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.canUse(0, reborn));
        d.activate(0, trap, now(d, a), now(d, b));
        d.passAll();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, a));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, b));
        assertFalse(d.canUse(0, reborn));
        d.endTurn();
        d.endTurn();
        assertTrue(d.canUse(0, reborn));
    }
}
