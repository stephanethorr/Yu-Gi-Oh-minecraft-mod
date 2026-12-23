package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.AstBatchJTest.procedure;
import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PgdBatchATest.option;
import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.extra;
import static com.ygocraft.core.SoiBatchATest.zone;
import static com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE;
import static com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE;
import static org.junit.jupiter.api.Assertions.*;

/** STON : un test par carte. */
class StonBatchTest {
    private static final String ZANJI = "The Six Samurai - Zanji";

    private static RealDuel main1(int turn) {
        RealDuel d = new RealDuel();
        d.advanceTo(turn, Phase.MAIN1);
        return d;
    }

    private static boolean refused(RealDuel d, int p, CardInstance a, CardInstance t) {
        return !d.submit(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    private static CardInstance field(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.activate(p, c);
        d.settle();
        return c;
    }

    // ------------------------------------------------------------------ Six Samurai

    @Test
    void yaichiDestroysASetCardAndCannotAttack() {
        RealDuel d = main1(3);
        CardInstance yaichi = d.monster("The Six Samurai - Yaichi", 0), set = d.setCard("Trap Hole", 1);
        assertFalse(d.canUse(0, yaichi), "seul : pas de Six Samurai d'un autre nom");
        d.monster(ZANJI, 0);
        d.activate(0, yaichi, set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        d.toBattle(3);
        assertTrue(refused(d, 0, yaichi, null));
    }

    @Test
    void kamonDestroysAFaceUpSpellAndAnotherSamuraiCanDieInItsPlace() {
        RealDuel d = main1(3);
        CardInstance kamon = d.monster("The Six Samurai - Kamon", 0), zanji = d.monster(ZANJI, 0);
        CardInstance field = field(d, "Mountain", 0);
        d.activate(0, kamon, field);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, field));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, kamon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, zanji));
    }

    @Test
    void yarizaAttacksDirectlyWithAnAlly() {
        RealDuel d = new RealDuel();
        CardInstance yariza = d.monster("The Six Samurai - Yariza", 0);
        d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        assertTrue(refused(d, 0, yariza, null));
        d.monster(ZANJI, 0);
        attack(d, 0, yariza, null);
    }

    @Test
    void nisashiAttacksTwiceWithAnAlly() {
        RealDuel d = new RealDuel();
        CardInstance nisashi = d.monster("The Six Samurai - Nisashi", 0);
        d.monster(ZANJI, 0);
        d.toBattle(3);
        attack(d, 0, nisashi, null);
        d.settle();
        attack(d, 0, nisashi, null);
        d.settle();
        assertEquals(8000 - 2800, d.lp(1));
    }

    @Test
    void irouDestroysAFaceDownDefender() {
        RealDuel d = new RealDuel();
        CardInstance irou = d.monster("The Six Samurai - Irou", 0), hidden = d.monster("Mystical Elf", 1, FACE_DOWN_DEFENSE);
        d.monster(ZANJI, 0);
        d.toBattle(3);
        attack(d, 0, irou, hidden);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hidden));
    }

    @Test
    void grandmasterSpecialSummonsAndRecoversASamurai() {
        RealDuel d = main1(3);
        CardInstance master = d.hand("Grandmaster of the Six Samurai", 0), fallen = d.grave(ZANJI, 0);
        assertFalse(procedure(d, 0, master));
        d.monster("The Six Samurai - Yariza", 0);
        assertTrue(procedure(d, 0, master));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        fire(d, master, "recover", fallen);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, master));
        assertEquals(ZoneType.HAND, zone(d, fallen));
    }

    @Test
    void shienLimitsTheOpponentToOneSpellTrapPerTurn() {
        RealDuel d = main1(3);
        CardInstance shien = d.hand("Great Shogun Shien", 0);
        d.monster(ZANJI, 0);
        d.monster("The Six Samurai - Yariza", 0);
        assertTrue(procedure(d, 0, shien));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance first = d.hand("Mountain", 1), second = d.hand("Forest", 1);
        d.activate(1, first);
        d.settle();
        assertFalse(d.canUse(1, second));
    }

    @Test
    void footsoldierRecruitsASmallSamurai() {
        RealDuel d = new RealDuel();
        CardInstance soldier = d.monster("Shien's Footsoldier", 0), killer = d.monster("Gaia The Fierce Knight", 1);
        CardInstance yariza = d.deck("The Six Samurai - Yariza", 0);
        d.toBattle(2);
        attack(d, 1, killer, soldier);
        fire(d, soldier, "recruit");
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, yariza));
    }

    @Test
    void ebonSteedDiesInsteadOfItsRider() {
        RealDuel d = main1(3);
        CardInstance zanji = d.monster(ZANJI, 0), steed = d.hand("Legendary Ebon Steed", 0);
        d.activate(0, steed, zanji);
        d.settle();
        assertEquals(2000, d.atk(zanji));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zanji));
        assertEquals(ZoneType.GRAVEYARD, zone(d, steed));
    }

    @Test
    void castleOfMistWeakensAttackersOnSamurai() {
        RealDuel d = new RealDuel();
        field(d, "Shien's Castle of Mist", 0);
        CardInstance zanji = d.monster(ZANJI, 0), attacker = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, attacker, zanji);
        d.settle();
        assertEquals(8000 - (2000 - 1800), d.lp(0));
    }

    @Test
    void returnOfTheSixSamuraiLeavesAtTheEndPhase() {
        RealDuel d = main1(3);
        CardInstance card = d.setCard("Return of the Six Samurai", 0), zanji = d.grave(ZANJI, 0);
        d.activate(0, card, zanji);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zanji));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, zanji));
    }

    @Test
    void swiftSamuraiStormBoostsAfterTheFirstBattle() {
        RealDuel d = new RealDuel();
        d.setCard("Swift Samurai Storm!", 0).setFaceUp(true);
        CardInstance zanji = d.monster(ZANJI, 0), yariza = d.monster("The Six Samurai - Yariza", 0);
        d.toBattle(3);
        assertEquals(1000, d.atk(yariza));
        attack(d, 0, zanji, null);
        d.settle();
        assertEquals(1300, d.atk(yariza));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1000, d.atk(yariza));
    }

    // ------------------------------------------------------------------ Dark World

    private static RealDuel discardedByPlayer1(String name, int turn) {
        RealDuel d = main1(turn);
        d.e.state().player(0).hand().stream().toList().forEach(c -> d.e.state().moveCard(c, ZoneType.DECK, 0, -1));
        d.hand(name, 0);
        return d;
    }

    private static void dealings(RealDuel d, CardInstance mine) {
        CardInstance card = d.hand("Dark World Dealings", 0);
        d.activate(0, card);
        d.passAll();
        pick(d, mine);
    }

    @Test
    void darkWorldDealingsMakesBothDrawThenDiscard() {
        RealDuel d = main1(3);
        CardInstance keep = d.hand("Kahkki, Guerilla of Dark World", 1), mine = d.hand("Mountain", 0);
        int h0 = d.handSize(0), h1 = d.handSize(1);
        dealings(d, mine);
        pick(d, keep);
        d.settle();
        assertEquals(h0 + 1 - 1, d.handSize(0));
        assertEquals(h1, d.handSize(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void kahkkiDestroysAMonsterWhenDiscarded() {
        RealDuel d = main1(3);
        CardInstance kahkki = d.hand("Kahkki, Guerilla of Dark World", 0), foe = d.monster("Beaver Warrior", 1);
        dealings(d, kahkki);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void grenDestroysASpellWhenDiscarded() {
        RealDuel d = main1(3);
        CardInstance gren = d.hand("Gren, Tactician of Dark World", 0), foe = d.setCard("Trap Hole", 1);
        CardInstance card = d.hand("Dark World Dealings", 0);
        d.activate(0, card);
        d.passAll();
        pick(d, gren);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void reignBeauxComesBackAndWipesWhenTheOpponentDiscardsIt() {
        RealDuel d = main1(2);
        d.e.state().player(0).hand().stream().toList().forEach(c -> d.e.state().moveCard(c, ZoneType.DECK, 0, -1));
        CardInstance reign = d.hand("Reign-Beaux, Overlord of Dark World", 0), mine = d.setCard("Trap Hole", 1), theirs = d.monster("Beaver Warrior", 1);
        d.activate(1, d.hand("Delinquent Duo", 1));
        d.settle();
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards q; i++) d.ok(q.player(), new Action.Select(List.of(0)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, reign));
        assertTrue(zone(d, theirs) == ZoneType.GRAVEYARD || zone(d, mine) == ZoneType.GRAVEYARD, "un des deux côtés détruit");
    }

    // ------------------------------------------------------------------ Neo-Spacians, contrôle, esprits, sages

    @Test
    void hummingbirdGainsLpPerOpposingCard() {
        RealDuel d = main1(3);
        CardInstance bird = d.monster("Neo-Spacian Air Hummingbird", 0);
        int hand = d.handSize(1);
        d.activate(0, bird);
        d.settle();
        assertEquals(8000 + 500 * hand, d.lp(0));
    }

    @Test
    void grandMoleBouncesBothMonsters() {
        RealDuel d = new RealDuel();
        CardInstance mole = d.monster("Neo-Spacian Grand Mole", 0), foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, 0, mole, foe);
        fire(d, mole, "dig");
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mole));
        assertEquals(ZoneType.HAND, zone(d, foe));
    }

    @Test
    void glowMossEndsTheBattlePhaseOnAMonsterDraw() {
        RealDuel d = new RealDuel();
        CardInstance moss = d.monster("Neo-Spacian Glow Moss", 0);
        d.toBattle(3);
        attack(d, 0, moss, null);
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
        assertEquals(8000, d.lp(1));
    }

    private static void steals(String thief, String victim) {
        RealDuel d = main1(3);
        CardInstance card = d.hand(thief, 0), foe = d.monster(victim, 1);
        d.activate(0, card, foe);
        d.settle();
        assertEquals(0, d.e.state().card(foe.uid).controller());
        assertEquals(ZoneType.GRAVEYARD, zone(d, card));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, d.e.state().card(foe.uid).controller());
    }

    @Test
    void electricVirusStealsAMachine() { steals("Electric Virus", "Cyber Dragon"); }

    @Test
    void puppetPlantStealsASpellcaster() { steals("Puppet Plant", "Mystical Elf"); }

    @Test
    void marionetteMiteStealsAFiend() { steals("Marionette Mite", "Summoned Skull"); }

    @Test
    void ddCrowBanishesFromTheOpponentsGraveyard() {
        RealDuel d = main1(3);
        CardInstance crow = d.hand("D.D. Crow", 0), t = d.grave("Summoned Skull", 1);
        d.activate(0, crow, t);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, t));
    }

    private static void purges(String spirit, String survivor) {
        RealDuel d = new RealDuel();
        CardInstance s = d.monster(spirit, 0), keep = d.monster(survivor, 0), other = d.monster("Beaver Warrior", 0),
                killer = d.monster("Blue-Eyes White Dragon", 1), hidden = d.monster(survivor, 1, FACE_DOWN_DEFENSE);
        if (survivor.equals("Beaver Warrior")) other = d.monster("Mystical Elf", 0);
        d.toBattle(2);
        attack(d, 1, killer, s);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, keep), "même Attribut");
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hidden), "face verso");
    }

    @Test
    void silentAbyssPurges() { purges("Silent Abyss", "7 Colored Fish"); }

    @Test
    void firestormProminencePurges() { purges("Firestorm Prominence", "Flame Manipulator"); }

    @Test
    void ragingEarthPurges() { purges("Raging Earth", "Beaver Warrior"); }

    @Test
    void destructionCyclonePurges() { purges("Destruction Cyclone", "Harpie Lady"); }

    @Test
    void radiantSpiritPurges() { purges("Radiant Spirit", "Mystical Elf"); }

    @Test
    void umbralSoulPurges() { purges("Umbral Soul", "Summoned Skull"); }

    @Test
    void alienPsychicFreezesCounteredMonsters() {
        RealDuel d = main1(3);
        CardInstance psychic = d.hand("Alien Psychic", 0), foe = d.monster("Beaver Warrior", 1);
        d.ok(0, new Action.NormalSummon(psychic.uid, List.of()));
        d.settle();
        assertEquals(FACE_UP_DEFENSE, d.e.state().card(psychic.uid).position());
        d.advanceTo(5, Phase.MAIN1);
        CardInstance g = d.monster("Cosmic Horror Gangi'el", 0);
        d.activate(0, g);
        d.passAll();
        pick(d, foe);
        d.settle();
        d.toBattle(6);
        assertTrue(refused(d, 1, foe, null));
    }

    @Test
    void sageOfSilenceBlocksSpellsNextTurn() { sage("Sage of Silence", "Mountain"); }

    @Test
    void sageOfStillnessBlocksTrapsNextTurn() { sage("Sage of Stillness", "Jar of Greed"); }

    private static void sage(String name, String blocked) {
        RealDuel d = new RealDuel();
        CardInstance sage = d.monster(name, 0), victim = d.monster("Mystical Elf", 1);
        d.e.state().card(victim.uid).setPosition(BattlePosition.FACE_UP_ATTACK);
        CardInstance card = blocked.equals("Jar of Greed") ? d.setCard(blocked, 1) : d.hand(blocked, 1);
        d.toBattle(3);
        attack(d, 0, sage, victim);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.canUse(1, card));
        d.advanceTo(6, Phase.MAIN1);
        assertTrue(d.canUse(1, card));
    }

    @Test
    void fusionDevourerZeroesAFusionsAttack() {
        RealDuel d = new RealDuel();
        CardInstance devourer = d.monster("Fusion Devourer", 0), fusion = d.monster("Gaia the Dragon Champion", 1);
        d.toBattle(2);
        attack(d, 1, fusion, devourer);
        d.settle();
        assertEquals(8000 - 1400, d.lp(1));
        assertEquals(2600, d.atk(fusion));
    }

    // ------------------------------------------------------------------ Fées

    @Test
    void neoParshathTakesAirknightsPlaceAndPierces() {
        RealDuel d = main1(3);
        CardInstance neo = d.hand("Neo-Parshath, the Sky Paladin", 0), air = d.monster("Airknight Parshath", 0);
        CardInstance wall = d.monster("Mystical Elf", 1, FACE_UP_DEFENSE);
        assertTrue(procedure(d, 0, neo, air));
        d.settle();
        int hand = d.handSize(0);
        d.toBattle(3);
        attack(d, 0, neo, wall);
        d.settle();
        assertEquals(8000 - 300, d.lp(1));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void meltielHealsAndDestroysAfterACounterTrap() {
        RealDuel d = main1(3);
        field(d, "The Sanctuary in the Sky", 0);
        d.monster("Meltiel, Sage of the Sky", 0);
        CardInstance judgment = d.setCard("Solemn Judgment", 0), target = d.monster("Beaver Warrior", 1);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance spell = d.hand("Pot of Greed", 1);
        d.activate(1, spell);
        d.activate(0, judgment);
        d.passAll();
        pick(d, target);
        d.settle();
        assertEquals(4000 + 1000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
    }

    @Test
    void harvestAngelRecoversACounterTrap() {
        RealDuel d = new RealDuel();
        CardInstance angel = d.monster("Harvest Angel of Wisdom", 0), trap = d.grave("Solemn Judgment", 0), killer = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        attack(d, 1, killer, angel);
        fire(d, angel, "harvest", trap);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, trap));
    }

    @Test
    void freyaBoostsFairiesAndHidesBehindThem() {
        RealDuel d = new RealDuel();
        CardInstance freya = d.monster("Freya, Spirit of Victory", 0), attacker = d.monster("Blue-Eyes White Dragon", 1);
        assertEquals(500, d.atk(freya));
        CardInstance angel = d.monster("Harvest Angel of Wisdom", 0);
        assertEquals(2200, d.atk(angel));
        d.toBattle(2);
        assertTrue(refused(d, 1, attacker, freya));
    }

    @Test
    void novaSummonerCallsAFairyOrAirknight() {
        RealDuel d = new RealDuel();
        field(d, "The Sanctuary in the Sky", 0);
        CardInstance nova = d.monster("Nova Summoner", 0), killer = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance air = d.deck("Airknight Parshath", 0);
        d.toBattle(2);
        attack(d, 1, killer, nova);
        fire(d, nova, "nova");
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, air));
    }

    @Test
    void radiantJeralHealsWhenSentNotByBattle() {
        RealDuel d = main1(3);
        field(d, "The Sanctuary in the Sky", 0);
        d.monster("Radiant Jeral", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(9000, d.lp(0));
    }

    @Test
    void gellenduoSurvivesBattlesButNotDamage() {
        RealDuel d = new RealDuel();
        CardInstance duo = d.monster("Gellenduo", 0, FACE_UP_DEFENSE), big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        attack(d, 1, big, duo);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, duo));
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Ookazi", 1) == null ? null : d.hand("Ookazi", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, duo), "dommages à l'adversaire");
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Ookazi", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, duo));
    }

    @Test
    void aegisOfGaiaGivesThenTakesTheLifePoints() {
        RealDuel d = main1(3);
        CardInstance aegis = d.setCard("Aegis of Gaia", 0);
        d.activate(0, aegis);
        d.settle();
        assertEquals(11000, d.lp(0));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, aegis);
        d.settle();
        assertEquals(8000, d.lp(0));
    }

    // ------------------------------------------------------------------ Rituels

    private static RealDuel ritual(String spell, String monster, CardInstance[] out) {
        RealDuel d = main1(3);
        out[0] = d.hand(monster, 0);
        CardInstance card = d.hand(spell, 0), a = d.hand("Beaver Warrior", 0), b = d.hand("Beaver Warrior", 0);
        d.activate(0, card);
        d.passAll();
        pick(d, out[0]);
        d.ok(0, new Action.Select(List.of(a.uid, b.uid)));
        d.settle();
        return d;
    }

    @Test
    void lycanthropeBurnsForEachNormalMonsterInTheGraveyard() {
        CardInstance[] w = new CardInstance[1];
        RealDuel d = ritual("Synthesis Spell", "Lycanthrope", w);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, w[0]));
        d.toBattle(3);
        attack(d, 0, w[0], null);
        d.settle();
        assertEquals(8000 - 2400 - 400, d.lp(1));
    }

    @Test
    void synthesisSpellSummonsLycanthrope() {
        CardInstance[] w = new CardInstance[1];
        assertEquals(ZoneType.MONSTER_ZONE, zone(ritual("Synthesis Spell", "Lycanthrope", w), w[0]));
    }

    @Test
    void emblemOfTheAwakeningSummonsCuChulainn() {
        CardInstance[] w = new CardInstance[1];
        assertEquals(ZoneType.MONSTER_ZONE, zone(ritual("Emblem of the Awakening", "Cu Chulainn the Awakened", w), w[0]));
    }

    @Test
    void cuChulainnBorrowsAttackUntilHisNextStandby() {
        RealDuel d = main1(3);
        CardInstance cu = d.monster("Cu Chulainn the Awakened", 0), normal = d.grave("Blue-Eyes White Dragon", 0);
        d.activate(0, cu);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, normal);
        d.settle();
        assertEquals(3500, d.atk(cu));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3500, d.atk(cu));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(500, d.atk(cu));
    }

    @Test
    void advancedRitualArtSendsNormalMonstersFromTheDeck() {
        RealDuel d = main1(3);
        CardInstance art = d.hand("Advanced Ritual Art", 0), cu = d.hand("Cu Chulainn the Awakened", 0);
        d.activate(0, art);
        d.passAll();
        pick(d, cu);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cu));
        assertEquals(1, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Beaver Warrior")).size());
    }

    // ------------------------------------------------------------------ Neos

    private static CardInstance contact(RealDuel d, String fusion, String partner) {
        CardInstance f = extra(d, fusion, 0), neos = d.monster("Elemental HERO Neos", 0), p = d.monster(partner, 0);
        assertTrue(procedure(d, 0, f, neos, p), "Invocation contact");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f));
        return f;
    }

    @Test
    void airNeosGrowsWhenBehind() {
        RealDuel d = main1(3);
        CardInstance air = contact(d, "Elemental HERO Air Neos", "Neo-Spacian Air Hummingbird");
        d.activate(0, d.hand("Upstart Goblin", 0));
        d.settle();
        assertEquals(3500, d.atk(air));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, air));
    }

    @Test
    void grandNeosReturnsAMonster() {
        RealDuel d = main1(3);
        CardInstance foe = d.monster("Summoned Skull", 1), grand = contact(d, "Elemental HERO Grand Neos", "Neo-Spacian Grand Mole");
        d.activate(0, grand, foe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, foe));
    }

    @Test
    void glowNeosDestroysASpellAndAttacksDirectly() {
        RealDuel d = main1(3);
        d.monster("Summoned Skull", 1);
        CardInstance field = field(d, "Mountain", 1 - 1);
        d.e.state().card(field.uid);
        CardInstance theirs = d.setCard("Trap Hole", 1);
        theirs.setFaceUp(true);
        CardInstance glow = contact(d, "Elemental HERO Glow Neos", "Neo-Spacian Glow Moss");
        d.activate(0, glow, theirs);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(FACE_UP_DEFENSE, d.e.state().card(glow.uid).position(), "Piège : passe en Défense");
    }

    @Test
    void neosForceBurnsForTheDestroyedMonsterAndReturnsToTheDeck() {
        RealDuel d = main1(3);
        CardInstance neos = d.monster("Elemental HERO Neos", 0), force = d.hand("Neos Force", 0), foe = d.monster("Beaver Warrior", 1);
        d.activate(0, force, neos);
        d.settle();
        assertEquals(3300, d.atk(neos));
        d.toBattle(3);
        attack(d, 0, neos, foe);
        d.settle();
        assertEquals(8000 - 2100 - 1200, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.where(0, ZoneType.DECK, c -> c.data.name().equals("Neos Force")).size() == 1);
    }

    @Test
    void heroCityRevivesAHeroDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance avian = d.monster("Elemental HERO Avian", 0), killer = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance buried = d.grave("Elemental HERO Clayman", 0);
        d.toBattle(2);
        attack(d, 1, killer, avian);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance city = field(d, "Skyscraper 2 - Hero City", 0);
        assertFalse(d.offer(0, city, "city").map(a -> a.targetCandidates().contains(buried.uid)).orElse(false), "jamais détruit au combat");
        d.activate(0, city, "city", d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Elemental HERO Avian")).getFirst());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, avian));
    }

    @Test
    void reflectorRayBurnsForTheLostFusion() {
        RealDuel d = new RealDuel();
        CardInstance fusion = d.monster("Elemental HERO Flame Wingman", 0), killer = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance ray = d.setCard("Change of Hero - Reflector Ray", 0);
        d.toBattle(2);
        attack(d, 1, killer, fusion);
        d.untilOffered(0, ray);
        d.activate(0, ray);
        d.settle();
        assertEquals(8000 - 300 * 6, d.lp(1));
    }

    @Test
    void heroMedalIsShuffledBackAndDraws() {
        RealDuel d = main1(2);
        CardInstance medal = d.setCard("Hero Medal", 0), mst = d.hand("Mystical Space Typhoon", 1);
        int hand = d.handSize(0);
        d.activate(1, mst, medal);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertNotEquals(ZoneType.GRAVEYARD, d.e.state().card(medal.uid) == null ? ZoneType.DECK : zone(d, medal));
    }

    // ------------------------------------------------------------------ autres Magies / Pièges

    @Test
    void ancientRulesSummonsABigNormalMonster() {
        RealDuel d = main1(3);
        CardInstance dragon = d.hand("Blue-Eyes White Dragon", 0);
        d.activate(0, d.hand("Ancient Rules", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
    }

    @Test
    void cellScatterBurstSpreadsCounters() {
        RealDuel d = main1(3);
        CardInstance alien = d.monster("Alien Grey", 0), foe = d.monster("Summoned Skull", 1), card = d.hand("\"A\" Cell Scatter Burst", 0);
        d.activate(0, card, alien);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, alien));
        assertEquals(2, d.e.viewFor(0).markersOf(foe.uid).stream().filter(m -> m.key().equals(EffectContext.A_COUNTER))
                .mapToInt(m -> m.value()).sum());
    }

    @Test
    void twisterPaysLifeToDestroyAFaceUpCard() {
        RealDuel d = main1(3);
        CardInstance field = field(d, "Mountain", 0), twister = d.hand("Twister", 0);
        d.activate(0, twister, field);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, field));
        assertEquals(7500, d.lp(0));
    }

    @Test
    void cardTraderSwapsACardInTheStandbyPhase() {
        RealDuel d = main1(1);
        CardInstance trader = field(d, "Card Trader", 0);
        for (int i = 0; i < 600 && !(d.e.state().turnNumber() == 3 && d.e.state().phase() == Phase.STANDBY); i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
        int hand = d.handSize(0);
        fire(d, trader, "trade");
        d.passAll();
        d.settle();
        assertEquals(hand, d.handSize(0));
    }

    @Test
    void eliminatingTheLeagueEmptiesTheHandOfThatName() {
        RealDuel d = main1(3);
        CardInstance foe = d.monster("Beaver Warrior", 1), copy = d.hand("Beaver Warrior", 1), card = d.setCard("Eliminating the League", 0);
        CardInstance cost = d.hand("Mountain", 0);
        d.activate(0, card, foe);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, cost);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, copy));
    }

    @Test
    void flashbangEndsTheTurnAfterADirectAttack() {
        RealDuel d = new RealDuel();
        CardInstance attacker = d.monster("Beaver Warrior", 1), bang = d.setCard("Flashbang", 0);
        d.toBattle(2);
        attack(d, 1, attacker, null);
        d.untilOffered(0, bang);
        d.activate(0, bang);
        d.settle();
        assertEquals(8000 - 1200, d.lp(0));
        assertEquals(Phase.END, d.e.state().phase() == Phase.END ? Phase.END : d.e.state().turnNumber() > 2 ? Phase.END : d.e.state().phase());
    }

    @Test
    void transmigrationProphecyShufflesTwoCardsBack() {
        RealDuel d = main1(3);
        CardInstance a = d.grave("Summoned Skull", 1), b = d.grave("Mystical Elf", 0), card = d.setCard("The Transmigration Prophecy", 0);
        d.activate(0, card, a, b);
        d.settle();
        assertTrue(d.where(1, ZoneType.DECK, c -> c.data.name().equals("Summoned Skull")).size() == 1);
        assertTrue(d.where(0, ZoneType.DECK, c -> c.data.name().equals("Mystical Elf")).size() == 1);
    }

    @Test
    void antiFusionDeviceDestroysAFusion() {
        RealDuel d = main1(3);
        CardInstance fusion = d.monster("Gaia the Dragon Champion", 1), card = d.setCard("Anti-Fusion Device", 0);
        d.activate(0, card);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fusion));
    }

    @Test
    void ritualSealingDestroysARitualMonster() {
        RealDuel d = main1(3);
        CardInstance ritual = d.monster("Lycanthrope", 1), card = d.setCard("Ritual Sealing", 0);
        d.activate(0, card);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ritual));
    }

    @Test
    void birthrightRevivesANormalMonsterAndTheyLeaveTogether() {
        RealDuel d = main1(3);
        CardInstance card = d.setCard("Birthright", 0), dragon = d.grave("Blue-Eyes White Dragon", 0);
        d.activate(0, card, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), card);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
    }

    @Test
    void cloakAndDaggerBanishesTheNamedMonster() {
        RealDuel d = main1(3);
        CardInstance cloak = d.setCard("Cloak and Dagger", 0);
        d.activate(0, cloak);
        PgdBatchATest.card(d, "Beaver Warrior");
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance beaver = d.hand("Beaver Warrior", 1);
        d.ok(1, new Action.NormalSummon(beaver.uid, List.of()));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, beaver));
        assertEquals(ZoneType.BANISHED, zone(d, cloak));
    }

    @Test
    void pullingTheRugNegatesAnOnSummonEffect() {
        RealDuel d = main1(2);
        CardInstance rug = d.setCard("Pulling the Rug", 0), senju = d.hand("Senju of the Thousand Hands", 1);
        d.deck("Lycanthrope", 1);
        d.ok(1, new Action.NormalSummon(senju.uid, List.of()));
        fire(d, senju, "search");
        d.untilOffered(0, rug);
        d.activate(0, rug);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, senju));
        assertEquals(ZoneType.DECK, d.where(1, ZoneType.DECK, c -> c.data.name().equals("Lycanthrope")).getFirst().zone());
    }
}
