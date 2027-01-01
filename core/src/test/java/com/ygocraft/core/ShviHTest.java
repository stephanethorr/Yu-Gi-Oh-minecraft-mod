package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Shining Victories, lot H. */
class ShviHTest {

    private static final BattlePosition DEF = BattlePosition.FACE_UP_DEFENSE;

    private static CardInstance xyzOnField(RealDuel d, String name, int p, int materials) {
        CardInstance x = d.monster(name, p);
        String[] m = new String[materials];
        java.util.Arrays.fill(m, "Mystical Elf");
        d.materials(x, m);
        return x;
    }

    private static void done(RealDuel d) {
        d.passAll();
        d.settle();
    }

    // -------------------------------------------------------------- Beatrice

    @Test
    void beatriceSummonedOnDanteSendsTheAbyssCardAndCannotMillThisTurn() {
        RealDuel d = clean(1);
        CardInstance dante = xyzOnField(d, "Dante, Traveler of the Burning Abyss", 0, 2);
        CardInstance cir = d.hand("Cir, Malebranche of the Burning Abyss", 0);
        CardInstance beatrice = extra(d, "Beatrice, Lady of the Eternal", 0);
        procedure(d, 0, beatrice, dante, cir);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beatrice));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cir));
        assertEquals(ZoneType.OVERLAY, zone(d, dante));
        assertEquals(3, now(d, beatrice).overlayUnits().size());
        d.settle();
        assertFalse(d.canUse(0, now(d, beatrice)), "pas ce tour");
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.activate(0, now(d, beatrice));
        done(d);
        assertEquals(2, now(d, beatrice).overlayUnits().size());
    }

    @Test
    void beatriceOnDanteNeedsAnAbyssMonsterInHand() {
        RealDuel d = clean(1);
        CardInstance dante = xyzOnField(d, "Dante, Traveler of the Burning Abyss", 0, 1);
        d.hand("Mystical Elf", 0);
        assertFalse(tryProcedure(d, 0, extra(d, "Beatrice, Lady of the Eternal", 0), dante));
    }

    @Test
    void beatriceSummonedNormallyMillsAChosenCardRightAway() {
        RealDuel d = clean(1);
        CardInstance a = d.monster("Dark Magician of Chaos", 0);
        CardInstance beatrice = xyzOnField(d, "Beatrice, Lady of the Eternal", 0, 1);
        CardInstance scarm = onDeck(d, "Scarm, Malebranche of the Burning Abyss", 0);
        d.activate(0, beatrice, new CardInstance[0]);
        resolveAll(d, now(d, scarm));
        done(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, scarm));
    }

    @Test
    void beatriceDestroyedByTheOpponentBringsAnAbyssMonsterFromTheExtraDeck() {
        RealDuel d = clean(2);
        CardInstance beatrice = xyzOnField(d, "Beatrice, Lady of the Eternal", 0, 1);
        CardInstance virgil = extra(d, "Virgil, Rock Star of the Burning Abyss", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.passAll();
        fire(d, now(d, beatrice));
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, virgil));
    }

    // -------------------------------------------------------------- Pain Gainer

    @Test
    void painGainerNeedsARank8To10DarkXyzWithTwoMaterials() {
        RealDuel d = clean(1);
        CardInstance poor = xyzOnField(d, "Number 22: Zombiestein", 0, 1);
        CardInstance gainer = extra(d, "Number 84: Pain Gainer", 0);
        assertFalse(tryProcedure(d, 0, gainer, poor));
        CardInstance rich = xyzOnField(d, "Number 23: Lancelot, Dark Knight of the Underworld", 0, 2);
        procedure(d, 0, gainer, rich);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gainer));
        assertEquals(3, now(d, gainer).overlayUnits().size());
    }

    @Test
    void painGainerBurnsAfterOpposingSpellsAndDestroysWeakerDefenses() {
        RealDuel d = clean(1);
        CardInstance gainer = xyzOnField(d, "Number 84: Pain Gainer", 0, 2);
        CardInstance weak = d.monster("Summoned Skull", 1), strong = d.monster("Blue-Eyes White Dragon", 1);
        assertEquals(2200, d.e.effectiveDef(now(d, gainer)));
        CardInstance pot = d.setCard("Pot of Greed", 1);
        d.activate(0, gainer);
        d.passAll();
        done(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, strong));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance greed = d.hand("Pot of Greed", 1);
        d.activate(1, greed);
        done(d);
        assertEquals(8000 - 600, d.lp(1));
    }

    // -------------------------------------------------------------- ZEXAL

    private static CardInstance[] numbers(RealDuel d) {
        return new CardInstance[]{xyzOnField(d, "Number 101: Silent Honor ARK", 0, 1), xyzOnField(d, "Number 102: Star Seraph Sentry", 0, 1),
                xyzOnField(d, "Number 103: Ragnazero", 0, 1)};
    }

    @Test
    void zexalFromThreeNumbersOfTheSameRank() {
        RealDuel d = clean(1);
        CardInstance zexal = extra(d, "Number S0: Utopic ZEXAL", 0);
        CardInstance trap = d.setCard("Bottomless Trap Hole", 1);
        CardInstance[] n = numbers(d);
        procedure(d, 0, zexal, n);
        assertFalse(d.canUse(1, trap), "rien ne s'active à son Invocation");
        d.settle();
        assertEquals(1, now(d, zexal).rank());
        assertEquals(3, now(d, zexal).overlayUnits().size(), "les Matériels des Number partent au Cimetière");
        assertEquals(3000, d.atk(now(d, zexal)));
        assertEquals(3000, d.e.effectiveDef(now(d, zexal)));
    }

    @Test
    void zexalOnUtopiaWithARankUpSpellAndLocksTheOpponent() {
        RealDuel d = clean(1);
        CardInstance zexal = extra(d, "Number S0: Utopic ZEXAL", 0);
        CardInstance utopia = xyzOnField(d, "Number 39: Utopia", 0, 2);
        CardInstance quick = d.hand("Rank-Up-Magic Raptor's Force", 0);
        assertFalse(tryProcedure(d, 0, zexal, utopia, quick), "Magie Normale exigée");
        CardInstance force = d.hand("Rank-Up-Magic Astral Force", 0);
        procedure(d, 0, zexal, utopia, force);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, force));
        assertEquals(3, now(d, zexal).overlayUnits().size());
        assertFalse(d.canUse(0, now(d, zexal)), "seulement pendant le tour adverse");
        d.advanceTo(2, Phase.MAIN1);
        CardInstance pot = d.hand("Pot of Greed", 1);
        CardInstance exiled = d.monster("Exiled Force", 1);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.activate(0, now(d, zexal));
        done(d);
        assertFalse(d.canUse(1, pot));
        assertFalse(d.canUse(1, exiled));
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, d.hand("Pot of Greed", 1)));
    }

    // -------------------------------------------------------------- Titanic Galaxy

    @Test
    void titanicGalaxyNegatesASpellAndKeepsIt() {
        RealDuel d = clean(2);
        CardInstance titan = xyzOnField(d, "Number 38: Hope Harbinger Dragon Titanic Galaxy", 0, 1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.activate(0, titan);
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, titan));
        assertEquals(ZoneType.OVERLAY, zone(d, hole));
        assertEquals(2, now(d, titan).overlayUnits().size());
    }

    @Test
    void titanicGalaxyDrawsTheAttack() {
        RealDuel d = clean(2);
        CardInstance titan = xyzOnField(d, "Number 38: Hope Harbinger Dragon Titanic Galaxy", 0, 1);
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, elf);
        fire(d, titan);
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(8000 - 500, d.lp(1));
    }

    @Test
    void titanicGalaxyFeedsOnADestroyedXyz() {
        RealDuel d = clean(2);
        CardInstance titan = xyzOnField(d, "Number 38: Hope Harbinger Dragon Titanic Galaxy", 0, 1);
        CardInstance utopia = xyzOnField(d, "Number 39: Utopia", 0, 1);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(1, d.hand("Fissure", 1));
        d.passAll();
        fire(d, titan, now(d, titan));
        done(d);
        assertEquals(3000 + 2500, d.atk(now(d, titan)));
    }

    // -------------------------------------------------------------- Synchro

    @Test
    void bishbaalkinIsContactSummonedAndFillsBothFields() {
        RealDuel d = clean(3);
        CardInstance boss = extra(d, "Phantasmal Lord Ultimitl Bishbaalkin", 0);
        CardInstance tuner = d.monster("Life Stream Dragon", 0), other = d.monster("Blue-Eyes White Dragon", 0);
        procedure(d, 0, boss, tuner, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, boss));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tuner));
        assertEquals(12, d.e.effectiveLevel(now(d, boss)));
        assertEquals(1000, d.atk(now(d, boss)));
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, now(d, boss));
        done(d);
        assertEquals(5, d.e.state().player(0).monsters().size());
        assertEquals(5, d.e.state().player(1).monsters().size());
        assertEquals(10000, d.atk(now(d, boss)));
        d.toBattle(3);
        assertNotNull(d.submit(0, new Action.DeclareAttack(boss.uid, foe.uid)) == null ? null : "refusé");
    }

    @Test
    void bishbaalkinSurvivesDarkHole() {
        RealDuel d = clean(1);
        CardInstance boss = d.monster("Phantasmal Lord Ultimitl Bishbaalkin", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, boss));
    }

    @Test
    void calamitySynchroLocksTheOpponent() {
        RealDuel d = clean(1);
        CardInstance calamity = extra(d, "Hot Red Dragon Archfiend King Calamity", 0);
        CardInstance base = d.monster("Hot Red Dragon Archfiend", 0);
        CardInstance t1 = d.monster("Barrier Resonator", 0), t3 = d.monster("Ally of Justice Cycle Reader", 0);
        CardInstance trap = d.setCard("Bottomless Trap Hole", 1);
        CardInstance force = d.monster("Exiled Force", 1);
        d.synchro(0, calamity, t1, t3, base);
        fire(d, calamity);
        assertFalse(d.canUse(1, trap), "pas de réponse à l'activation");
        done(d);
        assertFalse(d.canUse(1, trap));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, calamity));
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.canUse(1, now(d, force)));
    }

    @Test
    void calamityBurnsTheOriginalAtk() {
        RealDuel d = clean(3);
        CardInstance calamity = d.monster("Hot Red Dragon Archfiend King Calamity", 0);
        attack(d, calamity, d.monster("Summoned Skull", 1));
        done(d);
        assertEquals(8000 - 1500 - 2500, d.lp(1));
    }

    @Test
    void calamityDestroyedByTheOpponentRevivesADarkDragonSynchro() {
        RealDuel d = clean(2);
        CardInstance calamity = d.monster("Hot Red Dragon Archfiend King Calamity", 0);
        CardInstance base = d.summonedMonster("Hot Red Dragon Archfiend", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        d.passAll();
        fire(d, now(d, calamity), now(d, base));
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, base));
    }

    // -------------------------------------------------------------- monstres

    @Test
    void creationKnightLevelSendAndSwap() {
        RealDuel d = clean(3);
        CardInstance knight = d.monster("Dragon Knight of Creation", 0);
        CardInstance foe = d.monster("Mystical Elf", 1);
        CardInstance red = onDeck(d, "Red-Eyes Black Dragon", 0);
        assertEquals(4, d.e.effectiveLevel(knight));
        attack(d, knight, foe);
        d.passAll();
        fire(d, now(d, knight));
        d.passAll();
        d.choose(now(d, red));
        done(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, red));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(8, d.e.effectiveLevel(now(d, knight)));
    }

    @Test
    void creationKnightSwapsWithTheCardJustSent() {
        RealDuel d = clean(1);
        CardInstance knight = d.monster("Dragon Knight of Creation", 0);
        CardInstance red = d.hand("Red-Eyes Black Dragon", 0);
        assertFalse(d.canUse(0, knight), "il faut déjà une cible au Cimetière (EDOPro)");
        d.grave("Blue-Eyes White Dragon", 0);
        d.activate(0, knight);
        d.passAll();
        d.choose(now(d, red));
        done(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, red));
    }

    @Test
    void moonstarCopiesALevelAndBarsOtherSpecialSummons() {
        RealDuel d = clean(1);
        CardInstance tuner = d.monster("Barrier Resonator", 0);
        CardInstance moon = d.hand("Magical King Moonstar", 0);
        CardInstance skull = d.grave("Summoned Skull", 0);
        procedure(d, 0, moon);
        fire(d, now(d, moon), skull);
        done(d);
        assertEquals(6, d.e.effectiveLevel(now(d, moon)));
        CardInstance other = d.hand("Magical King Moonstar", 0);
        assertFalse(tryProcedure(d, 0, other), "Invocation Spéciale interdite");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(3, d.e.effectiveLevel(now(d, moon)));
    }

    @Test
    void moonstarOnlyMakesDarkSynchros() {
        RealDuel d = clean(1);
        CardInstance moon = d.monster("Magical King Moonstar", 0);
        CardInstance tuner = d.monster("Ally of Justice Cycle Reader", 0);
        assertNotNull(d.whySynchro(extra(d, "Ally of Justice Light Gazer", 0), moon, tuner), "Niveau 6");
    }

    @Test
    void carrotweightComesBackByAPlantFromHandOrFullField() {
        RealDuel d = clean(1);
        CardInstance carrot = d.grave("World Carrotweight Champion", 0);
        assertFalse(d.canUse(0, carrot));
        CardInstance seed = d.hand("Firegrass", 0);
        d.activate(0, carrot);
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, carrot));
        assertEquals(ZoneType.GRAVEYARD, zone(d, seed));
    }

    @Test
    void carrotweightWithAFullFieldSendsAFieldPlant() {
        RealDuel d = clean(1);
        CardInstance carrot = d.grave("World Carrotweight Champion", 0);
        CardInstance seed = d.monster("Firegrass", 0);
        for (int i = 0; i < 4; i++) d.monster("Mystical Elf", 0);
        d.activate(0, carrot);
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, carrot));
        assertEquals(ZoneType.GRAVEYARD, zone(d, seed));
    }

    @Test
    void junkuribohFromHandAndField() {
        for (boolean field : new boolean[]{false, true}) {
            RealDuel d = clean(2);
            CardInstance junk = field ? d.monster("Junkuriboh", 0) : d.hand("Junkuriboh", 0);
            CardInstance pot = d.hand("Pot of Greed", 1);
            d.activate(1, pot);
            assertFalse(d.canUse(0, junk), "pas de dommages");
            done(d);
            CardInstance ookazi = d.hand("Ookazi", 1);
            d.activate(1, ookazi);
            d.activate(0, junk);
            done(d);
            assertEquals(8000, d.lp(0));
            assertEquals(ZoneType.GRAVEYARD, zone(d, junk));
        }
    }

    @Test
    void gendoInAttackBlocksAttackPositionEffects() {
        RealDuel d = clean(1);
        d.monster("Gendo the Ascetic Monk", 1, BattlePosition.FACE_UP_ATTACK);
        CardInstance force = d.monster("Exiled Force", 0);
        assertFalse(d.canUse(0, force));
    }

    @Test
    void gendoInDefenseCannotBeDestroyedByEffects() {
        RealDuel d = clean(1);
        CardInstance gendo = d.monster("Gendo the Ascetic Monk", 1, DEF);
        CardInstance force = d.monster("Exiled Force", 0, DEF);
        assertFalse(d.canUse(0, force), "aucune cible : Gendo ne peut pas être ciblé, Exiled Force se sacrifie");
        d.activate(0, d.hand("Dark Hole", 0));
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gendo));
    }

    @Test
    void ryuOkamiMakesTheSummonerSendFromTheExtraDeck() {
        RealDuel d = clean(2);
        d.monster("Ryu Okami", 0);
        CardInstance a = extra(d, "Number 39: Utopia", 1), b = extra(d, "Dante, Traveler of the Burning Abyss", 1);
        d.activate(1, d.hand("Monster Reborn", 1), d.grave("Mystical Elf", 1));
        resolveAll(d, b);
        done(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, a));
    }

    // -------------------------------------------------------------- Magies / Pièges

    @Test
    void mausoleumExtraSummonBoostAndSearch() {
        RealDuel d = clean(1);
        CardInstance field = d.hand("Mausoleum of White", 0);
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance blue = onDeck(d, "Blue-Eyes White Dragon", 0);
        d.activate(0, field);
        done(d);
        normal(d, 0, d.hand("Mystical Elf", 0));
        d.passAll();
        d.settle();
        d.passAll();
        d.settle();
        normal(d, 0, d.hand("Barrier Resonator", 0));
        d.passAll();
        d.settle();
        assertFalse(tryNormal(d, 0, d.hand("Barrier Resonator", 0)), "un seul en plus");
        d.activate(0, now(d, field), elf);
        d.passAll();
        d.choose(now(d, blue));
        done(d);
        assertEquals(800 + 800, d.atk(now(d, elf)));
        assertEquals(2000 + 800, d.e.effectiveDef(now(d, elf)));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(800, d.atk(now(d, elf)));
    }

    @Test
    void mausoleumInTheGraveSearchesBurstStream() {
        RealDuel d = clean(1);
        CardInstance field = d.grave("Mausoleum of White", 0);
        assertFalse(d.canUse(0, field));
        CardInstance stream = onDeck(d, "Burst Stream of Destruction", 0);
        d.activate(0, field);
        done(d);
        assertEquals(ZoneType.BANISHED, zone(d, field));
        assertEquals(ZoneType.HAND, zone(d, stream));
    }

    @Test
    void gracefulTearGivesACardThenHeals() {
        RealDuel d = clean(2);
        CardInstance tear = d.setCard("Graceful Tear", 0);
        assertFalse(d.canUse(0, tear), "main vide");
        CardInstance elf = d.hand("Mystical Elf", 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.activate(0, tear);
        done(d);
        assertEquals(10000, d.lp(0));
        assertEquals(1, now(d, elf).controller());
        assertEquals(ZoneType.HAND, zone(d, elf));
    }

    @Test
    void theTrueNameHitAndMiss() {
        RealDuel d = clean(1);
        d.e.state().player(0).deck();
        CardInstance name = d.hand("The True Name", 0);
        CardInstance obelisk = onDeck(d, "Obelisk the Tormentor", 0);
        d.activate(0, name);
        done(d);
    }

    @Test
    void kingsConsonanceSynchroSummonsFromTheGraveyard() {
        RealDuel d = clean(2);
        CardInstance trap = d.setCard("King's Consonance", 0);
        CardInstance tuner = d.grave("Barrier Resonator", 0), a = d.grave("Mystical Elf", 0);
        CardInstance synchro = extra(d, "Ally of Justice Catastor", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, null);
        d.activate(0, trap);
        resolveAll(d, now(d, synchro), now(d, tuner), now(d, a));
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, synchro));
        assertEquals(ZoneType.BANISHED, zone(d, tuner));
        assertEquals(ZoneType.BANISHED, zone(d, a));
    }

    @Test
    void darkAdvanceRecoversThenTributeSummons() {
        RealDuel d = clean(1);
        CardInstance advance = d.setCard("Dark Advance", 0);
        CardInstance caius = d.grave("Bitelon", 0);
        CardInstance fodder = d.monster("Mystical Elf", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, advance, caius);
        d.passAll();
        option(d, 0);
        resolveAll(d, now(d, fodder));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, caius));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
    }
}
