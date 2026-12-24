package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ANPR / SOVR / HA01 / SDWS, lot F : un test (au moins) par carte, et les matériels des Synchros d'ANPR et SOVR. */
class AnprLotFTest {
    private static RealDuel main3() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static void use(RealDuel d, CardInstance c, String key, CardInstance... targets) {
        d.ok(c.controller(), new Action.Activate(c.uid, key, Arrays.stream(targets).map(x -> x.uid).toList()));
    }

    private static boolean tryUse(RealDuel d, int p, CardInstance c, String key, CardInstance... targets) {
        return d.submit(p, new Action.Activate(c.uid, key, Arrays.stream(targets).map(x -> x.uid).toList())).accepted();
    }

    private static boolean offered(RealDuel d, int p, CardInstance c, String key) { return d.offer(p, c, key).isPresent(); }

    private static int counters(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals("shown_guard")).mapToInt(m -> m.value()).sum();
    }

    // ------------------------------------------------------------------ matériels Synchro (tous les Synchros d'ANPR et SOVR)

    private static boolean fits(String synchro, String... mats) {
        return MaterialRules.synchro(RealDuel.card(synchro), Arrays.stream(mats).map(RealDuel::card).toList());
    }

    private static boolean fitsAt(String synchro, List<Integer> levels, String... mats) {
        List<CardData> m = Arrays.stream(mats).map(RealDuel::card).toList();
        return MaterialRules.synchro(RealDuel.card(synchro), m, levels);
    }

    @Test
    void synchroMaterialsOfAnprAndSovrAreRead() {
        // Archfiend Zombie-Skull : Plaguespreader Zombie + 2+ non-Syntoniseurs Zombie
        assertTrue(fitsAt("Archfiend Zombie-Skull", List.of(2, 2, 2), "Plaguespreader Zombie", "Pyramid Turtle", "Zombie Master"));
        assertFalse(fitsAt("Archfiend Zombie-Skull", List.of(2, 4), "Plaguespreader Zombie", "Zombie Master"));
        assertFalse(fitsAt("Archfiend Zombie-Skull", List.of(2, 2, 2), "Plaguespreader Zombie", "Zombie Master", "Beaver Warrior"));
        assertFalse(fitsAt("Archfiend Zombie-Skull", List.of(2, 2, 2), "Junk Synchron", "Zombie Master", "Pyramid Turtle"));
        // Ancient Sacred Wyvern : Syntoniseur LUMIÈRE
        assertTrue(fitsAt("Ancient Sacred Wyvern", List.of(3, 4), "Sunny Pixie", "Beaver Warrior"));
        assertFalse(fitsAt("Ancient Sacred Wyvern", List.of(3, 4), "Majestic Dragon", "Beaver Warrior"), "réservé aux monstres « Majestic »");
        assertFalse(fitsAt("Ancient Sacred Wyvern", List.of(3, 4), "Junk Synchron", "Beaver Warrior"));
        // Mist Wurm, Silverwind : « 2 or more non-Tuner »
        assertTrue(fitsAt("Mist Wurm", List.of(3, 2, 4), "Junk Synchron", "Beaver Warrior", "Zombie Master"));
        assertFalse(fitsAt("Mist Wurm", List.of(3, 6), "Junk Synchron", "Beaver Warrior"));
        assertTrue(fitsAt("Blackwing - Silverwind the Ascendant", List.of(3, 3, 2), "Blackwing - Gale the Whirlwind", "Beaver Warrior", "Zombie Master"));
        assertFalse(fitsAt("Blackwing - Silverwind the Ascendant", List.of(2, 6), "Blackwing - Gale the Whirlwind", "Beaver Warrior"));
        assertFalse(fitsAt("Blackwing - Silverwind the Ascendant", List.of(3, 3, 2), "Junk Synchron", "Beaver Warrior", "Zombie Master"));
        // Majestic Star Dragon : les deux noms + exactement 1 non-Syntoniseur
        assertTrue(fitsAt("Majestic Star Dragon", List.of(1, 8, 1), "Majestic Dragon", "Stardust Dragon", "Beaver Warrior"));
        assertFalse(fitsAt("Majestic Star Dragon", List.of(1, 8, 1), "Junk Synchron", "Stardust Dragon", "Beaver Warrior"));
        assertFalse(fitsAt("Majestic Star Dragon", List.of(1, 8, 1), "Majestic Dragon", "Red Dragon Archfiend", "Beaver Warrior"));
        assertFalse(fitsAt("Majestic Star Dragon", List.of(2, 8), "Majestic Dragon", "Stardust Dragon"));
        // Reptilianne Hydra, Black Brutdrago, Explosive Magician
        assertTrue(fitsAt("Reptilianne Hydra", List.of(2, 4), "Reptilianne Viper", "Beaver Warrior"));
        assertFalse(fitsAt("Reptilianne Hydra", List.of(3, 3), "Junk Synchron", "Beaver Warrior"));
        assertTrue(fitsAt("Black Brutdrago", List.of(3, 5), "Junk Synchron", "Gemini Lancer"));
        assertFalse(fitsAt("Black Brutdrago", List.of(3, 5), "Junk Synchron", "Beaver Warrior"));
        assertTrue(fitsAt("Explosive Magician", List.of(2, 4), "Plaguespreader Zombie", "Tuned Magician"));
        assertFalse(fitsAt("Explosive Magician", List.of(2, 4), "Plaguespreader Zombie", "Beaver Warrior"));
        // Ancient Fairy Dragon, Turbo Cannon, XX-Saber Gottoms (les non-Syntoniseurs sont TERRE)
        assertTrue(fitsAt("Ancient Fairy Dragon", List.of(3, 4), "Junk Synchron", "Beaver Warrior"));
        assertTrue(fitsAt("Turbo Cannon", List.of(2, 1), "Turbo Rocket", "Beaver Warrior"));
        assertFalse(fitsAt("Turbo Cannon", List.of(3, 3), "Junk Synchron", "Beaver Warrior"));
        assertTrue(fitsAt("XX-Saber Gottoms", List.of(3, 6), "Junk Synchron", "Beaver Warrior"));
        assertFalse(fitsAt("XX-Saber Gottoms", List.of(3, 6), "Beaver Warrior", "Junk Synchron", "Summoned Skull"));
        assertFalse(fitsAt("XX-Saber Gottoms", List.of(3, 6), "Junk Synchron", "Summoned Skull"));
    }

    @Test
    void quickdrawReplacesASynchronTunerOnly() {
        assertTrue(fits("Junk Warrior", "Quickdraw Synchron") == false, "il faut aussi un non-Syntoniseur");
        assertTrue(fitsAt("Junk Warrior", List.of(3, 2), "Quickdraw Synchron", "Beaver Warrior"));
        assertTrue(fitsAt("Turbo Warrior", List.of(5, 1), "Quickdraw Synchron", "Beaver Warrior"));
        assertFalse(fitsAt("Stardust Dragon", List.of(5, 3), "Quickdraw Synchron", "Beaver Warrior"), "pas de « Synchron » nommé");
        assertFalse(fitsAt("Turbo Cannon", List.of(5, 1), "Quickdraw Synchron", "Beaver Warrior"));
    }

    // ------------------------------------------------------------------ Synchros du lot

    @Test
    void mistWurmReturnsUpToThreeOpposingCards() {
        RealDuel d = main3();
        CardInstance wurm = extra(d, "Mist Wurm", 0);
        CardInstance t = d.monster("Junk Synchron", 0), a = d.monster("Beaver Warrior", 0), b = d.monster("Man-Eater Bug", 0);
        CardInstance x = d.monster("Beaver Warrior", 1), y = d.setCard("Dark Hole", 1), z = d.monster("Summoned Skull", 1);
        CardInstance own = d.setCard("Dark Hole", 0);
        d.ok(0, SynchroTest.summonOf(wurm, t, a, b));
        d.ok(0, new Action.Select(List.of(0)));
        d.toTrigger(wurm);
        assertFalse(tryUse(d, 0, wurm, "mist", own), "seulement les cartes adverses");
        use(d, wurm, "mist", x, y, z);
        d.settle();
        for (CardInstance c : List.of(x, y, z)) assertEquals(ZoneType.HAND, zone(d, c));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, own));
    }

    @Test
    void zombieSkullProtectsOwnZombiesFromEffectsOnly() {
        RealDuel d = main3();
        CardInstance skull = d.monster("Archfiend Zombie-Skull", 0), master = d.monster("Zombie Master", 0, DOWN);
        CardInstance beaver = d.monster("Beaver Warrior", 0), theirs = d.monster("Zombie Master", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, master));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        d.toBattle(3);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, skull, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull), "détruit au combat normalement");
    }

    @Test
    void sacredWyvernFollowsTheLifePointGapAndCanPayToReturn() {
        RealDuel d = main3();
        CardInstance wyvern = d.monster("Ancient Sacred Wyvern", 0);
        d.e.state().setLifePoints(1, 7000);
        assertEquals(2100 + 1000, d.atk(wyvern));
        d.e.state().setLifePoints(1, 9500);
        assertEquals(2100 - 1500, d.atk(wyvern));
        d.e.state().setLifePoints(1, 8000);
        wyvern.markProperlySummoned();
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, wyvern, big);
        PgdBatchDTest.fire(d, wyvern, "revive");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wyvern));
        assertEquals(8000 - 900 - 1000, d.lp(0));
    }

    @Test
    void sacredWyvernDestroyedByAnEffectStaysInTheGraveyard() {
        RealDuel d = main3();
        CardInstance wyvern = d.monster("Ancient Sacred Wyvern", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wyvern));
    }

    @Test
    void brutdragoDiscardsAGeminiToBreakABackrowOnce() {
        RealDuel d = main3();
        CardInstance drago = d.monster("Black Brutdrago", 0), a = d.hand("Gemini Lancer", 0), b = d.hand("Gemini Lancer", 0);
        d.hand("Beaver Warrior", 0);
        CardInstance set = d.setCard("Dark Hole", 1), second = d.setCard("Dark Hole", 1), own = d.setCard("Dark Hole", 0);
        assertFalse(tryUse(d, 0, drago, "brut_break", own));
        use(d, drago, "brut_break", set);
        pick(d, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertFalse(offered(d, 0, drago, "brut_break"), "une fois par tour");
        assertEquals(ZoneType.HAND, zone(d, b));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, second));
    }

    @Test
    void brutdragoDestroyedCallsBackAGeminiAsEffectMonster() {
        RealDuel d = main3();
        CardInstance drago = d.monster("Black Brutdrago", 0), gem = d.grave("Gemini Lancer", 0), other = d.grave("Beaver Warrior", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.toTrigger(drago);
        assertFalse(tryUse(d, 0, drago, "brut_heir", other));
        use(d, drago, "brut_heir", gem);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gem));
        assertTrue(now(d, gem).geminiUnlocked());
        assertFalse(now(d, gem).isNormalMonster());
    }

    @Test
    void explosiveMagicianPaysTwoSpellCounters() {
        RealDuel d = main3();
        CardInstance mage = d.monster("Explosive Magician", 0), library = d.monster("Royal Magical Library", 0);
        CardInstance set = d.setCard("Dark Hole", 1);
        assertFalse(offered(d, 0, mage, "explode"));
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertFalse(offered(d, 0, mage, "explode"), "1 seul compteur");
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        use(d, mage, "explode", set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertTrue(d.e.viewFor(0).markersOf(library.uid).stream().noneMatch(m -> m.value() > 0));
    }

    // ------------------------------------------------------------------ monstres

    @Test
    void magnenBarTakesTheAtkOfItsTwoPartnersWhoCannotAttack() {
        RealDuel d = main3();
        CardInstance bar = d.monster("Morphtronic Magnen Bar", 0), a = d.monster("Beaver Warrior", 0);
        assertFalse(offered(d, 0, bar, "bar_power"), "il faut exactement 2 autres");
        CardInstance b = d.monster("Summoned Skull", 0);
        use(d, bar, "bar_power");
        d.settle();
        assertEquals(100 + 1200 + 2500, d.atk(bar));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertFalse(d.submit(0, new Action.DeclareAttack(b.uid, Action.DeclareAttack.DIRECT)).accepted());
        attack(d, bar, null);
        d.settle();
        assertEquals(8000 - 3800, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(100, d.atk(bar));
    }

    @Test
    void magnenBarCannotBeUsedWithAFourthMonsterOrAfterAPartnerAttacked() {
        RealDuel d = main3();
        CardInstance bar = d.monster("Morphtronic Magnen Bar", 0), a = d.monster("Beaver Warrior", 0);
        d.monster("Summoned Skull", 0);
        CardInstance fourth = d.monster("Beaver Warrior", 0, DEF);
        assertFalse(offered(d, 0, bar, "bar_power"));
        d.e.state().moveCard(fourth, ZoneType.GRAVEYARD, 0, -1);
        d.toBattle(3);
        attack(d, a, null);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(offered(d, 0, bar, "bar_power"));
    }

    @Test
    void magnenBarInDefenseStopsAllYourAttacks() {
        RealDuel d = main3();
        d.monster("Morphtronic Magnen Bar", 0, DEF);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(beaver.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void cardGuardGainsAtkAndItsCounterSavesAnotherCard() {
        RealDuel d = main3();
        CardInstance guard = d.hand("Card Guard", 0), beaver = d.monster("Beaver Warrior", 0), set = d.setCard("Jar of Greed", 0);
        normal(d, 0, guard);
        d.settle();
        assertEquals(1600 + 300, d.atk(guard));
        assertFalse(tryUse(d, 0, guard, "guard_give", set), "carte face recto seulement");
        assertFalse(tryUse(d, 0, guard, "guard_give", guard));
        use(d, guard, "guard_give", beaver);
        d.settle();
        assertEquals(1600, d.atk(guard));
        assertEquals(1, counters(d, beaver));
        assertFalse(offered(d, 0, guard, "guard_give"));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver), "le compteur part à sa place");
        assertEquals(0, counters(d, beaver));
        assertEquals(ZoneType.GRAVEYARD, zone(d, guard), "son propre compteur ne le protège pas");
    }

    @Test
    void cardGuardCounterAlsoSavesFromBattleOnce() {
        RealDuel d = main3();
        CardInstance guard = d.hand("Card Guard", 0), beaver = d.monster("Beaver Warrior", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        normal(d, 0, guard);
        d.settle();
        use(d, guard, "guard_give", beaver);
        d.settle();
        d.toBattle(3);
        attack(d, beaver, big);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
        assertEquals(0, counters(d, beaver));
    }

    @Test
    void chevalierIsAWallUntilNormalSummonedAgain() {
        RealDuel d = main3();
        CardInstance knight = d.monster("Evocator Chevalier", 0), equip = d.hand("Legendary Sword", 0);
        CardInstance target = d.setCard("Dark Hole", 1);
        d.activate(0, equip, knight);
        d.settle();
        assertFalse(offered(d, 0, knight, "evoke"), "Gemini endormi");
        knight.unlockGemini();
        use(d, knight, "evoke", target);
        pick(d, equip);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, equip));
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        assertFalse(offered(d, 0, knight, "evoke"), "plus d'équipement");
    }

    @Test
    void tunedMagicianIsATunerOnlyOnceAwake() {
        RealDuel d = main3();
        CardInstance tuned = d.monster("Tuned Magician", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance synchro = extra(d, "Stardust Dragon", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(synchro, tuned, beaver)).accepted());
        tuned.unlockGemini();
        d.ok(0, SynchroTest.summonOf(synchro, tuned, beaver));
    }

    @Test
    void axonKickerNeedsAPsychicToSkipTheTribute() {
        RealDuel d = main3();
        CardInstance kicker = d.hand("Armored Axon Kicker", 0);
        assertFalse(tryNormal(d, 0, kicker));
        d.monster("Krebons", 0);
        normal(d, 0, kicker);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kicker));
    }

    @Test
    void axonKickerHurtsItsControllerThenRevives() {
        RealDuel d = main3();
        CardInstance kicker = d.monster("Armored Axon Kicker", 0);
        CardInstance prey = d.monster("Beaver Warrior", 1), cheap = d.grave("Beaver Warrior", 0), dear = d.grave("Summoned Skull", 0);
        d.toBattle(3);
        attack(d, kicker, prey);
        PgdBatchDTest.fire(d, kicker, "backlash");
        d.passAll();
        assertEquals(8000 - 600, d.lp(0), "moitié des 1200 ATK");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cheap), "1200 ATK > 600 : rien à Invoquer");
        assertEquals(ZoneType.GRAVEYARD, zone(d, dear));
    }

    @Test
    void axonKickerRevivesAMonsterWithAtkUpToTheDamage() {
        RealDuel d = main3();
        CardInstance kicker = d.monster("Armored Axon Kicker", 0), prey = d.monster("Summoned Skull", 1, DEF);
        CardInstance back = d.grave("Beaver Warrior", 0);
        d.e.state().setLifePoints(1, 8000);
        CardInstance boost = d.hand("Legendary Sword", 0);
        d.toBattle(3);
        attack(d, kicker, prey);
        PgdBatchDTest.fire(d, kicker, "backlash");
        d.passAll();
        assertEquals(8000 - 1250, d.lp(0));
        pick(d, back);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, back));
        assertNotNull(boost);
    }

    @Test
    void quickdrawComesByDiscardingAMonster() {
        RealDuel d = main3();
        CardInstance quick = d.hand("Quickdraw Synchron", 0), spell = d.hand("Dark Hole", 0);
        assertFalse(tryProcedure(d, 0, quick));
        CardInstance food = d.hand("Beaver Warrior", 0);
        d.ok(0, new Action.ProcedureSummon(quick.uid, List.of(), Action.ANY_ZONE));
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(food.uid), s.candidates());
        d.ok(0, new Action.Select(List.of(food.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, quick));
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        assertEquals(ZoneType.HAND, zone(d, spell));
    }

    @Test
    void gaiaTakesHalfTheAtkWhenFusionSummoned() {
        RealDuel d = main3();
        CardInstance gaia = extra(d, "Elemental HERO Gaia", 0);
        CardInstance sparkman = d.monster("Elemental HERO Sparkman", 0), turtle = d.monster("Pyramid Turtle", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        CardInstance poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        d.toTrigger(gaia);
        use(d, gaia, "gaia_drain", skull);
        d.settle();
        assertEquals(1250, d.atk(skull));
        assertEquals(2200 + 1250, d.atk(gaia));
        assertEquals(ZoneType.GRAVEYARD, zone(d, sparkman));
        assertEquals(ZoneType.GRAVEYARD, zone(d, turtle));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2500, d.atk(skull));
        assertEquals(2200, d.atk(gaia));
    }

    @Test
    void gaiaCannotBeRevived() {
        RealDuel d = main3();
        CardInstance gaia = d.grave("Elemental HERO Gaia", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn) && tryUse(d, 0, reborn, "activate", gaia));
    }

    @Test
    void falchionBetaSendsOrRevivesALightMachine() {
        RealDuel d = main3();
        CardInstance falchion = d.monster("Falchion Beta", 0), prey = d.monster("Beaver Warrior", 1, DEF);
        CardInstance dead = d.grave("Victory Viper XX03", 0);
        prey.setFaceUp(true);
        d.toBattle(3);
        attack(d, falchion, d.monster("Kuriboh", 1));
        PgdBatchDTest.fire(d, falchion, "beta#revive", dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
    }

    @Test
    void falchionBetaSendsFromTheDeck() {
        RealDuel d = main3();
        CardInstance falchion = d.monster("Falchion Beta", 0), prey = d.monster("Kuriboh", 1);
        CardInstance inDeck = onDeck(d, "Victory Viper XX03", 0);
        d.toBattle(3);
        attack(d, falchion, prey);
        PgdBatchDTest.fire(d, falchion, "beta#send");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, inDeck));
    }

    @Test
    void lordBritishAttacksAgain() {
        RealDuel d = main3();
        CardInstance british = d.monster("Lord British Space Fighter", 0), a = d.monster("Kuriboh", 1), b = d.monster("Kuriboh", 1);
        d.toBattle(3);
        attack(d, british, a);
        PgdBatchDTest.fire(d, british, "british#again");
        d.settle();
        attack(d, british, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void lordBritishDestroysASetCardOrMakesAMultiToken() {
        RealDuel d = main3();
        CardInstance british = d.monster("Lord British Space Fighter", 0), a = d.monster("Kuriboh", 1);
        CardInstance set = d.setCard("Dark Hole", 1);
        d.toBattle(3);
        attack(d, british, a);
        PgdBatchDTest.fire(d, british, "british#break");
        pick(d, set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));

        RealDuel e = main3();
        CardInstance again = e.monster("Lord British Space Fighter", 0), prey = e.monster("Kuriboh", 1);
        e.toBattle(3);
        attack(e, again, prey);
        PgdBatchDTest.fire(e, again, "british#token");
        e.settle();
        CardInstance token = e.onField(0, "Multi Token");
        assertNotNull(token);
        assertEquals(1200, e.atk(token));
    }

    @Test
    void woodlandArcherNeedsTwoNormalMonstersInTheGraveyard() {
        RealDuel d = main3();
        CardInstance archer = d.hand("Woodland Archer", 0);
        d.grave("Beaver Warrior", 0);
        assertFalse(tryNormal(d, 0, archer));
        assertFalse(tryProcedure(d, 0, archer));
        d.grave("Beaver Warrior", 0);
        assertFalse(tryNormal(d, 0, archer));
        procedure(d, 0, archer);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, archer));
        CardInstance gem = onDeck(d, "Gemini Lancer", 0);
        use(d, archer, "scout");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, archer));
        assertEquals(ZoneType.HAND, zone(d, gem));
    }

    @Test
    void woodlandArcherCannotBeRebornWithoutTwoNormals() {
        RealDuel d = main3();
        CardInstance archer = d.grave("Woodland Archer", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(tryUse(d, 0, reborn, "activate", archer));
    }

    @Test
    void yellowBaboonAnswersABeastLostInBattle() {
        RealDuel d = main3();
        CardInstance baboon = d.hand("Yellow Baboon, Archer of the Forest", 0), beast = d.monster("Mad Dog of Darkness", 0);
        CardInstance old = d.grave("Mad Dog of Darkness", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, beast, big);
        PgdBatchDTest.fire(d, baboon, "baboon");
        pick(d, old, beast);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, baboon));
        assertEquals(ZoneType.BANISHED, zone(d, old));
        assertEquals(ZoneType.BANISHED, zone(d, beast));
    }

    @Test
    void whitePotanSurvivesBattleWithATunerAndBurnsWhenOneDies() {
        RealDuel d = main3();
        CardInstance potan = d.monster("White Potan", 0), tuner = d.monster("Junk Synchron", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, potan, big);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, potan));
        attack(d, tuner, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, tuner));
        assertEquals(7500, d.lp(1));
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        attack(d, potan, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, potan), "plus de Syntoniseur");
    }

    @Test
    void groundSpiderTurnsNewMonstersToDefenseFromDefenseOnly() {
        RealDuel d = main3();
        CardInstance spider = d.monster("Ground Spider", 1, DEF);
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, beaver);
        PgdBatchDTest.fire(d, spider, "web");
        d.settle();
        assertEquals(DEF, now(d, beaver).position());

        RealDuel e = main3();
        e.monster("Ground Spider", 1);
        CardInstance other = e.hand("Beaver Warrior", 0);
        normal(e, 0, other);
        e.settle();
        assertEquals(ATK, now(e, other).position());
    }

    @Test
    void cyborgDoctorRevivesSameAttributeAndLevel() {
        RealDuel d = main3();
        CardInstance doctor = d.monster("Cyborg Doctor", 0), tuner = d.monster("Junk Synchron", 0);
        CardInstance same = d.grave("Zombie Master", 0), wrong = d.grave("Beaver Warrior", 0);
        CardInstance match = d.grave("Junk Synchron", 0);
        use(d, doctor, "cyborg");
        pick(d, tuner);
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertTrue(s.candidates().contains(match.uid));
        assertTrue(s.candidates().contains(tuner.uid), "le Sacrifié peut revenir");
        assertFalse(s.candidates().contains(wrong.uid));
        assertFalse(s.candidates().contains(same.uid));
        d.ok(0, new Action.Select(List.of(match.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, match));
        assertFalse(offered(d, 0, doctor, "cyborg"));
    }

    @Test
    void relinquishedSpiderNeedsFourInsects() {
        RealDuel d = main3();
        CardInstance spider = d.monster("Relinquished Spider", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, DEF), attacker = d.monster("Beaver Warrior", 1), hidden = d.monster("Beaver Warrior", 1, DOWN);
        for (int i = 0; i < 3; i++) d.grave("Man-Eater Bug", 0);
        assertFalse(offered(d, 0, spider, "swarm"));
        d.grave("Man-Eater Bug", 0);
        use(d, spider, "swarm");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, spider));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, attacker));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hidden));
    }

    @Test
    void sharkCruiserCallsTwoSharksOnlyWhenTheOpponentDestroysIt() {
        RealDuel d = turn(4);
        emptyHand(d, 1);
        CardInstance cruiser = d.monster("Shark Cruiser", 0);
        CardInstance a = onDeck(d, "7 Colored Fish", 0), b = onDeck(d, "7 Colored Fish", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        PgdBatchDTest.fire(d, cruiser, "shark_call");
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));

        RealDuel e = main3();
        CardInstance own = e.monster("Shark Cruiser", 0), fish = onDeck(e, "7 Colored Fish", 0);
        e.activate(0, e.hand("Dark Hole", 0));
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, own));
        assertEquals(ZoneType.DECK, zone(e, fish));
    }

    @Test
    void geminiScorpionBringsASmallGemini() {
        RealDuel d = main3();
        CardInstance scorpion = d.hand("Gemini Scorpion", 0), gem = d.hand("Tuned Magician", 0);
        normal(d, 0, scorpion);
        PgdBatchDTest.fire(d, scorpion, "sting");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gem));
    }

    // ------------------------------------------------------------------ Magies / Pièges

    @Test
    void aMajorUpsetBouncesBigSpecialSummonedMonsters() {
        RealDuel d = main3();
        CardInstance upset = d.setCard("A Major Upset", 0), small = d.monster("Kuriboh", 0);
        CardInstance big = d.grave("Blue-Eyes White Dragon", 1);
        big.markProperlySummoned();
        CardInstance normal = d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, upset), "aucun Niveau 7+ Invoqué Spécialement");
        d.advanceTo(4, Phase.MAIN1);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, big);
        d.passAll();
        d.untilOffered(0, upset);
        d.activate(0, upset);
        pick(d, small);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));
        assertEquals(ZoneType.HAND, zone(d, big));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, normal));
    }

    @Test
    void ironCoreLusterNegatesAndDestroys() {
        RealDuel d = main3();
        CardInstance luster = d.setCard("Iron Core Luster", 1), core = d.hand("Iron Core of Koa'ki Meiru", 1);
        CardInstance greed = d.hand("Pot of Greed", 0);
        d.activate(0, greed);
        d.untilOffered(1, luster);
        d.activate(1, luster);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, greed));
        assertEquals(0, d.handSize(0));
        assertEquals(ZoneType.HAND, zone(d, core), "montrée, pas perdue");
    }

    @Test
    void ironCoreLusterNeedsTheCoreInHand() {
        RealDuel d = main3();
        CardInstance luster = d.setCard("Iron Core Luster", 1);
        d.activate(0, d.hand("Pot of Greed", 0));
        assertFalse(d.canUse(1, luster));
    }

    @Test
    void insectNeglectStopsAttacksByBanishingInsects() {
        RealDuel d = main3();
        CardInstance neglect = d.setCard("Insect Neglect", 1);
        neglect.setFaceUp(true);
        CardInstance bug = d.grave("Man-Eater Bug", 1), attacker = d.monster("Beaver Warrior", 0);
        d.toBattle(3);
        attack(d, attacker, null);
        PgdBatchDTest.fire(d, neglect, "neglect");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, bug));
        assertEquals(8000, d.lp(1));
    }

    @Test
    void discordForbidsSynchroSummonsAndLeavesAfterThreeEndPhases() {
        RealDuel d = main3();
        CardInstance discord = d.setCard("Discord", 0);
        CardInstance tuner = d.monster("Junk Synchron", 0), beaver = d.monster("Beaver Warrior", 0), warrior = extra(d, "Junk Warrior", 0);
        d.activate(0, discord);
        d.settle();
        assertFalse(d.submit(0, SynchroTest.summonOf(warrior, tuner, beaver)).accepted());
        assertTrue(d.e.synchroOptions(0).isEmpty());
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, discord), "2 End Phases à moi (tours 3 et 5)");
        d.advanceTo(8, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, discord));
    }

    @Test
    void fossilDigFetchesASmallDinosaur() {
        RealDuel d = main3();
        CardInstance dig = d.hand("Fossil Dig", 0);
        assertFalse(d.canUse(0, dig));
        CardInstance dino = onDeck(d, "Sabersaurus", 0);
        d.activate(0, dig);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, dino));
    }

    @Test
    void cardGuardSpecialSummonedShieldsAFaceUpSpell() {
        RealDuel d = main3();
        CardInstance guard = d.grave("Card Guard", 0), reborn = d.hand("Monster Reborn", 0);
        CardInstance swords = d.hand("Swords of Revealing Light", 0);
        d.activate(0, swords);
        d.settle();
        d.activate(0, reborn, guard);
        d.settle();
        assertEquals(1900, d.atk(guard));
        use(d, guard, "guard_give", swords);
        d.settle();
        d.activate(0, d.hand("Mystical Space Typhoon", 0), swords);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, swords));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), swords);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, swords), "un seul compteur");
    }

    // ------------------------------------------------------------------ fuzz

    private static final String[] CARDS = {"Archfiend Zombie-Skull", "Ancient Sacred Wyvern", "Mist Wurm", "Black Brutdrago", "Explosive Magician",
            "Morphtronic Magnen Bar", "Card Guard", "Evocator Chevalier", "Armored Axon Kicker", "Quickdraw Synchron", "Elemental HERO Gaia",
            "Falchion Beta", "Lord British Space Fighter", "Tuned Magician", "Woodland Archer", "Yellow Baboon, Archer of the Forest",
            "White Potan", "Ground Spider", "Cyborg Doctor", "Relinquished Spider", "Shark Cruiser", "Gemini Scorpion", "A Major Upset",
            "Iron Core Luster", "Insect Neglect", "Discord", "Fossil Dig"};
    private static final String[] SUPPORT = {"Iron Core of Koa'ki Meiru", "Junk Synchron", "Krebons", "Plaguespreader Zombie", "Zombie Master",
            "Gemini Lancer", "Victory Viper XX03", "Man-Eater Bug", "Sabersaurus", "7 Colored Fish", "Mad Dog of Darkness", "Beaver Warrior",
            "Legendary Sword", "Royal Magical Library", "Pot of Greed", "Dark Hole", "Monster Reborn", "Polymerization",
            "Elemental HERO Sparkman", "Pyramid Turtle"};

    @Test
    void lotCardsNeverBreakTheEngine() {
        List<Long> extra = java.util.stream.Stream.of("Archfiend Zombie-Skull", "Ancient Sacred Wyvern", "Mist Wurm", "Black Brutdrago",
                "Explosive Magician", "Elemental HERO Gaia", "Junk Warrior", "Stardust Dragon").map(n -> RealDuel.card(n).id()).toList();
        List<String> main = new java.util.ArrayList<>(Arrays.asList(CARDS));
        main.removeIf(n -> RealDuel.card(n).isExtraDeck());
        main.addAll(Arrays.asList(SUPPORT));
        FocusFuzzTest.run(Integer.getInteger("ygocraft.lotf.duels", 40), 910_001, rng -> {
            List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(main.get(rng.nextInt(main.size()))).id());
            return new com.ygocraft.engine.DuelDeck(ids, extra);
        });
    }
}
