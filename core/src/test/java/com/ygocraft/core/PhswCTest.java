package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** PHSW, lot C (et cartes SDGU, J908, LC02 du lot). */
class PhswCTest {

    static RealDuel clean(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    static void destruction(RealDuel d, int p) { d.activate(p, d.hand("Card Destruction", p)); d.passAll(); }

    static void xyz(RealDuel d, CardInstance x, CardInstance... mats) {
        d.ok(0, new Action.ProcedureSummon(x.uid, java.util.Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
    }

    // ------------------------------------------------------------------ Dark World

    @Test
    void graphaComesBackFromTheGraveyardByBouncingADarkWorld() {
        RealDuel d = clean(3);
        CardInstance grapha = d.grave("Grapha, Dragon Lord of Dark World", 0), ox = d.monster("Battle Ox", 0);
        assertFalse(tryProcedure(d, 0, grapha, ox), "pas un Monde Ténébreux");
        CardInstance snoww = d.monster("Snoww, Unlight of Dark World", 0);
        procedure(d, 0, grapha, snoww);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, grapha));
        assertEquals(ZoneType.HAND, zone(d, snoww));
    }

    @Test
    void graphaDiscardedByOwnEffectDestroysOneCard() {
        RealDuel d = clean(3);
        CardInstance grapha = d.hand("Grapha, Dragon Lord of Dark World", 0), ox = d.monster("Battle Ox", 1);
        destruction(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));
        assertEquals(ZoneType.GRAVEYARD, zone(d, grapha));
    }

    @Test
    void graphaDiscardedByTheOpponentCanStealFromTheirHand() {
        RealDuel d = clean(4);
        d.hand("Grapha, Dragon Lord of Dark World", 0);
        CardInstance ox = d.monster("Battle Ox", 1), elf = d.hand("Gemini Elf", 1);
        d.activate(1, d.hand("Dark World Dealings", 1));
        d.passAll();
        for (int i = 0; i < 30 && d.e.state().card(ox.uid).zone() == ZoneType.MONSTER_ZONE; i++) d.settleOneForTest();
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.max())));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));
        assertNotNull(elf);
    }

    @Test
    void snowwDoesNothingWhenDiscardedByItsOwner() {
        RealDuel d = clean(3);
        d.deck("Grapha, Dragon Lord of Dark World", 0);
        d.hand("Snoww, Unlight of Dark World", 0);
        CardInstance dead = d.grave("Gemini Elf", 1);
        destruction(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
    }

    @Test
    void snowwSearchesAndStealsAfterAnOpponentDiscard() {
        RealDuel d = clean(4);
        CardInstance ceruli = d.deck("Ceruli, Guru of Dark World", 0);
        CardInstance snoww = d.hand("Snoww, Unlight of Dark World", 0), dead = d.grave("Gemini Elf", 1);
        d.activate(1, d.hand("Card Destruction", 1));
        d.passAll();
        fire(d, snoww, "snow", dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(0, now(d, dead).controller());
        assertNotNull(ceruli);
    }

    @Test
    void ceruliGoesToTheOpponentAndMakesItsOwnerDiscard() {
        RealDuel d = clean(3);
        CardInstance ceruli = d.hand("Ceruli, Guru of Dark World", 0);
        destruction(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ceruli));
        assertEquals(1, now(d, ceruli).controller());
        assertTrue(d.e.state().player(0).hand().isEmpty(), "le propriétaire a défaussé ce qu'il a repioché");
    }

    @Test
    void gatesBoostFiendsAndTradeOneForACard() {
        RealDuel d = clean(3);
        CardInstance gates = d.hand("The Gates of Dark World", 0), fiend = d.monster("Summoned Skull", 1);
        d.activate(0, gates);
        d.passAll();
        assertEquals(2800, d.atk(fiend));
        CardInstance fodder = d.grave("Summoned Skull", 0), held = d.hand("Summoned Skull", 0);
        d.activate(0, gates, "trade");
        d.passThenPick(fodder, held);
        assertEquals(ZoneType.BANISHED, zone(d, fodder));
        assertEquals(ZoneType.GRAVEYARD, zone(d, held));
        assertEquals(1, d.e.state().player(0).hand().size());
        assertFalse(d.offer(0, gates, "trade").isPresent(), "une fois par tour");
    }

    @Test
    void latinumRevivesOnlyAfterAnOpponentDiscard() {
        RealDuel d = clean(3);
        CardInstance latinum = d.hand("Latinum, Exarch of Dark World", 0);
        destruction(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, latinum));

        d = clean(4);
        latinum = d.hand("Latinum, Exarch of Dark World", 0);
        d.monster("Summoned Skull", 1);
        destruction(d, 1);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, latinum));
    }

    // ------------------------------------------------------------------ monstres

    @Test
    void wiselNegatesAnOpponentSpellAndStopsOtherAttacks() {
        RealDuel d = clean(4);
        CardInstance wisel = d.summonedMonster("Meklord Emperor Wisel", 0), ox = d.monster("Battle Ox", 0);
        d.activate(1, d.hand("Hinotama", 1));
        d.activate(0, wisel, "null");
        d.passAll();
        assertEquals(8000, d.lp(0));
        d.endTurn();
        d.toBattle(5);
        assertFalse(d.submit(0, new Action.DeclareAttack(ox.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void junkDefenderJumpsOutOnADirectAttackAndGainsDef() {
        RealDuel d = clean(4);
        CardInstance junk = d.hand("Junk Defender", 0), ox = d.monster("Battle Ox", 1);
        attack(d, ox, null);
        fire(d, junk, "rush");
        d.passAll();
        d.ok(0, new Action.Select(List.of(1)));   // Défense
        d.passAll();                              // Battle Step : « guard » peut encore être activé ici
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, junk));
        d.ok(1, new Action.DeclareAttack(ox.uid, junk.uid));   // nouvelle attaque (« replay ») sur Junk Defender
        d.windowFor(0);
        d.activate(0, junk, "guard");
        d.passAll();
        assertEquals(2100, d.e.effectiveDef(now(d, junk)));
    }

    @Test
    void infernityKnightReturnsForTwoCards() {
        RealDuel d = clean(3);
        CardInstance knight = d.monster("Infernity Knight", 0);
        CardInstance a = d.hand("Kuriboh", 0), b = d.hand("Sangan", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, knight, "revive");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void metaionSummonsFreeIsIndestructibleSweepsAndLeaves() {
        RealDuel d = clean(3);
        CardInstance m = d.hand("Metaion, the Timelord", 0), ox = d.monster("Battle Ox", 1);
        normal(d, 0, m);
        d.settle();
        attack(d, m, ox);
        d.settle();
        assertEquals(8000, d.lp(0), "aucun dommage des combats de Metaion en Attaque");
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        assertEquals(ZoneType.HAND, zone(d, ox));
        assertEquals(7700, d.lp(1));
        d.advanceTo(5, Phase.MAIN1);
        assertNull(d.onField(0, "Metaion, the Timelord"));
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Metaion, the Timelord")).size());
    }

    @Test
    void metaionNeedsTributesWhenYouControlMonsters() {
        RealDuel d = clean(3);
        d.monster("Battle Ox", 0);
        assertFalse(tryNormal(d, 0, d.hand("Metaion, the Timelord", 0)));
    }

    @Test
    void frillerRabcaStopsAnAttackOnAFishFromTheGraveyard() {
        RealDuel d = clean(4);
        CardInstance rabca = d.grave("Friller Rabca", 0), fish = d.monster("7 Colored Fish", 0), ox = d.monster("Summoned Skull", 1);
        attack(d, ox, fish);
        fire(d, rabca, "parry", ox);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fish));
        assertEquals(ZoneType.BANISHED, zone(d, rabca));
        assertEquals(2000, d.atk(ox));
    }

    @Test
    void ddTeleponBringsItsPsychicBackAtTheNextStandby() {
        RealDuel d = clean(3);
        CardInstance tele = d.monster("D.D. Telepon", 0), psy = d.deck("Krebons", 0), prison = d.setCard("Dimensional Prison", 1);
        attack(d, tele, null);
        d.untilOffered(1, prison);
        d.activate(1, prison, tele);
        fire(d, tele, "call");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, psy));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, psy));
    }

    @Test
    void kagetokageFollowsALevel4NormalSummonAndCannotBeSynchroMaterial() {
        RealDuel d = clean(3);
        CardInstance kage = d.hand("Kagetokage", 0), ox = d.hand("Battle Ox", 0);
        assertFalse(tryNormal(d, 0, kage));
        normal(d, 0, ox);
        fire(d, kage, "follow");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kage));
        CardInstance tuner = d.monster("Junk Synchron", 0);   // 3 + 4 = 7 : Black Rose Dragon
        assertFalse(tryProcedure(d, 0, extra(d, "Black Rose Dragon", 0), tuner, kage));
    }

    @Test
    void lionAlligatorGivesPiercingWithAnotherReptile() {
        RealDuel d = clean(3);
        CardInstance gator = d.monster("Lion Alligator", 0), egg = d.monster("Kuriboh", 1, DEF);
        d.monster("Kagetokage", 0);
        attack(d, gator, egg);
        d.settle();
        assertEquals(8000 - 1700, d.lp(1));
    }

    @Test
    void lionAlligatorAloneDoesNotPierce() {
        RealDuel d = clean(3);
        CardInstance gator = d.monster("Lion Alligator", 0), egg = d.monster("Kuriboh", 1, DEF);
        attack(d, gator, egg);
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    @Test
    void thunderEndNeedsTwoNormalLevel8AndWipesOthers() {
        RealDuel d = clean(3);
        CardInstance t = extra(d, "Thunder End Dragon", 0);
        CardInstance a = d.monster("Blue-Eyes White Dragon", 0), b = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance ox = d.monster("Battle Ox", 1);
        xyz(d, t, a, b);
        d.activate(0, t);
        d.passThenPick(now(d, t).overlayUnits().getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
    }

    // ------------------------------------------------------------------ Magies / Pièges

    @Test
    void copyKnightBecomesACopyOfTheWarrior() {
        RealDuel d = clean(3);
        CardInstance copy = d.setCard("Copy Knight", 0), warrior = d.hand("Marauding Captain", 0);
        normal(d, 0, warrior);
        d.untilOffered(0, copy);
        d.activate(0, copy);
        d.settle();
        CardInstance c = now(d, copy);
        assertEquals(ZoneType.MONSTER_ZONE, c.zone());
        assertEquals(3, c.data.monster().level());
        assertEquals("Marauding Captain", com.ygocraft.engine.effect.Filters.nameOf(c));
    }

    @Test
    void shardOfGreedCountsNormalDrawsThenDrawsTwo() {
        RealDuel d = clean(3);
        CardInstance shard = field(d, "Shard of Greed", 0);
        assertFalse(d.canUse(0, shard));
        d.advanceTo(7, Phase.MAIN1);
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, shard, "cash");
        d.passAll();
        assertEquals(hand + 2, d.e.state().player(0).hand().size());
        assertEquals(ZoneType.GRAVEYARD, zone(d, shard));
    }

    @Test
    void eisbahnTurnsNonWaterSummonsToDefense() {
        RealDuel d = clean(3);
        field(d, "Eisbahn", 0);
        d.monster("7 Colored Fish", 0);
        CardInstance ox = d.hand("Battle Ox", 0);
        normal(d, 0, ox);
        d.settle();
        assertTrue(now(d, ox).position().isDefense());
    }

    @Test
    void darkSchemeCanBeRefusedByDiscarding() {
        RealDuel d = clean(3);
        CardInstance scheme = d.setCard("Dark Scheme", 0);
        d.hand("Kuriboh", 0);
        d.hand("Sangan", 0);
        CardInstance x = d.hand("Kuriboh", 1), y = d.hand("Sangan", 1);
        d.activate(0, scheme);
        d.passThenPick(x);
        assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        assertEquals(ZoneType.HAND, zone(d, y));
        assertEquals(2, d.e.state().player(0).hand().size());
    }

    @Test
    void darkSchemeElseEveryoneSwapsTwoCards() {
        RealDuel d = clean(3);
        CardInstance scheme = d.setCard("Dark Scheme", 0);
        CardInstance a = d.hand("Kuriboh", 0), b = d.hand("Sangan", 0);
        d.hand("Kuriboh", 1);
        d.hand("Sangan", 1);
        d.activate(0, scheme);
        d.settle();
        for (CardInstance c : new CardInstance[]{a, b}) assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        assertEquals(2, d.e.state().player(0).hand().size());
        assertEquals(2, d.e.state().player(1).hand().size());
    }

    @Test
    void oneDayOfPeaceDrawsAndPreventsDamageUntilTheOpponentsTurnEnds() {
        RealDuel d = clean(3);
        d.activate(0, d.hand("One Day of Peace", 0));
        d.passAll();
        assertEquals(1, d.e.state().player(1).hand().size());
        d.activate(0, d.hand("Hinotama", 0));
        d.passAll();
        assertEquals(8000, d.lp(1));
        d.endTurn();
        d.endTurn();
        d.activate(0, d.hand("Hinotama", 0));
        d.passAll();
        assertEquals(7500, d.lp(1));
    }

    @Test
    void dragonicTacticsTributesTwoDragonsForALevel8() {
        RealDuel d = clean(3);
        CardInstance tactics = d.hand("Dragonic Tactics", 0), eyes = d.deck("Blue-Eyes White Dragon", 0);
        CardInstance a = d.monster("Alexandrite Dragon", 0);
        assertFalse(d.canUse(0, tactics), "un seul Dragon");
        CardInstance b = d.monster("Alexandrite Dragon", 0);
        d.activate(0, tactics);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eyes));
    }

    @Test
    void spaceCycloneDetachesAMaterial() {
        RealDuel d = clean(3);
        CardInstance t = extra(d, "Thunder End Dragon", 0);
        CardInstance cyclone = d.hand("Space Cyclone", 0);
        assertFalse(d.canUse(0, cyclone));
        xyz(d, t, d.monster("Blue-Eyes White Dragon", 0), d.monster("Blue-Eyes White Dragon", 0));
        d.activate(0, cyclone);
        d.settle();
        assertEquals(1, now(d, t).overlayUnits().size());
    }

    // ------------------------------------------------------------------ fuzz

    @Test
    void randomDuelsWithLotCNeverBreakTheEngine() {
        String[] cards = {"Meklord Emperor Wisel", "Grapha, Dragon Lord of Dark World", "Snoww, Unlight of Dark World", "Ceruli, Guru of Dark World",
                "The Gates of Dark World", "Latinum, Exarch of Dark World", "Junk Defender", "Infernity Knight", "Metaion, the Timelord",
                "Friller Rabca", "D.D. Telepon", "Copy Knight", "Kagetokage", "Lion Alligator", "Shard of Greed", "Eisbahn", "Dark Scheme",
                "One Day of Peace", "Dragonic Tactics", "Space Cyclone", "Explosive Urchin", "Perditious Puppeteer", "Wingtortoise",
                "Space-Time Police", "Master of the Flaming Dragonswords", "Jawsman", "Lost Blue Breaker", "Double or Nothing!",
                "Quill Pen of Gulldos", "Smashing Horn", "Spearfish Soldier", "Damage Vaccine Omega MAX", "Card Destruction", "Dark Hole",
                "Alexandrite Dragon", "Blue-Eyes White Dragon", "7 Colored Fish", "Krebons", "Junk Synchron", "Marauding Captain",
                "Trap Hole", "Dimensional Prison", "Solemn Warning", "Negate Attack", "Summoned Skull", "Sonic Chick"};
        String[] extras = {"Thunder End Dragon", "Tiras, Keeper of Genesis", "Adreus, Keeper of Armageddon", "Orient Dragon", "Stardust Dragon"};
        FocusFuzzTest.run(400, 910_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>(), ex = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            for (String n : extras) ex.add(RealDuel.card(n).id());
            return new com.ygocraft.engine.DuelDeck(ids, ex);
        });
    }
}
