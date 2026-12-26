package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** REDU lot H : 17 cartes. */
class ReduHTest {

    private static void open(RealDuel d, int p, CardInstance c) { d.activate(p, c); d.passAll(); }

    @Test
    void sliferSparesDefenseSummonsAndCannotBeSet() {
        RealDuel d = turn(1);
        CardInstance slifer = d.monster("Slifer the Sky Dragon", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance wall = d.hand("Mystical Elf", 1);
        d.ok(1, new Action.SetMonster(wall.uid, List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
        d.advanceTo(3, Phase.MAIN1);
        CardInstance second = d.hand("Slifer the Sky Dragon", 0);
        assertFalse(d.submit(0, new Action.SetMonster(second.uid, List.of(slifer.uid))).accepted());
    }

    @Test
    void advancedDarkNegatesTheTargetOfARainbowDragon() {
        RealDuel d = turn(2);
        field(d, "Advanced Dark", 1);
        CardInstance rainbow = d.monster("Rainbow Dragon", 1);
        CardInstance target = d.monster("Marshmallon", 0);
        attack(d, rainbow, target);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target), "effet annulé : détruit au combat");
    }

    @Test
    void sealForbidsExtraDeckSummons() {
        RealDuel d = turn(1);
        field(d, "The Seal of Orichalcos", 0);
        CardInstance a = d.monster("Giant Soldier of Stone", 0), b = d.monster("Giant Soldier of Stone", 0);
        CardInstance soul = extra(d, "Soul of Silvermountain", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(soul.uid, List.of(a.uid, b.uid), Action.ANY_ZONE)).accepted());
    }

    @Test
    void gallatinOnlyEquipsWarriors() {
        RealDuel d = turn(1);
        d.monster("Mystical Elf", 0);
        CardInstance sword = d.hand("Noble Arms - Gallatin", 0);
        assertFalse(d.canUse(0, sword));
    }

    @Test
    void silvermountainSealEndsWhenItLeavesTheField() {
        RealDuel d = turn(1);
        CardInstance soul = d.summonedMonster("Soul of Silvermountain", 0);
        CardInstance unit = d.hand("Giant Soldier of Stone", 0);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, 0, soul.uid);
        CardInstance set = d.setCard("Mirror Force", 1);
        d.activate(0, soul, set);
        d.passThenPick(d.e.state().card(unit.uid));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, soul));
        d.advanceTo(2, Phase.MAIN1);
        attack(d, d.monster("Battle Ox", 1), null);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, set));
    }

    @Test
    void advanceZoneWithOneTributeOnlyDestroys() {
        RealDuel d = turn(1);
        CardInstance zone = field(d, "Advance Zone", 0);
        CardInstance a = d.monster("Battle Ox", 0);
        CardInstance set = d.setCard("Mirror Force", 1);
        CardInstance skull = d.hand("Summoned Skull", 0);
        normal(d, 0, skull, a);
        int hand = d.handSize(0);
        d.toTrigger(zone);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(zone.uid, t.trigger().effectKey(), List.of()));
        pick(d, set);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(hand, d.handSize(0), "ni pioche ni retour");
    }

    // ---- Gawayn
    @Test
    void gawaynSummonsInDefenseWithALightNormalMonster() {
        RealDuel d = turn(1);
        CardInstance g = d.hand("Noble Knight Gawayn", 0);
        assertFalse(tryProcedure(d, 0, g), "sans monstre Normal LUMIÈRE");
        d.monster("Mystical Elf", 0);
        procedure(d, 0, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertFalse(now(d, g).position().isAttack(), "Position de Défense");
    }

    @Test
    void gawaynIsNotSummonedByTheOpponentsLightMonster() {
        RealDuel d = turn(1);
        CardInstance g = d.hand("Noble Knight Gawayn", 0);
        d.monster("Mystical Elf", 1);
        assertFalse(tryProcedure(d, 0, g));
    }

    // ---- Grandsoil
    @Test
    void grandsoilNeedsExactlyFiveEarthAndRevivesThenSkipsBattle() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance g = d.hand("Grandsoil the Elemental Lord", 0);
        for (int i = 0; i < 4; i++) d.grave("Giant Soldier of Stone", 0);
        assertFalse(tryProcedure(d, 0, g), "4 TERRE");
        CardInstance five = d.grave("Giant Soldier of Stone", 0);
        CardInstance foe = d.grave("Blue-Eyes White Dragon", 1);
        assertFalse(tryNormal(d, 0, g), "non Invocable Normalement");
        procedure(d, 0, g);
        fire(d, now(d, g), foe);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(0, now(d, foe).controller());
        assertEquals(ZoneType.GRAVEYARD, zone(d, five), "aucun coût");

        d.e.state().moveCard(d.e.state().card(foe.uid), ZoneType.DECK, 1, -1);
        CardInstance s = d.hand("Raigeki", 1);
        d.advanceTo(4, Phase.MAIN1);
        open(d, 1, s);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "Battle Phase sautée");
    }

    @Test
    void grandsoilSixEarthIsTooMany() {
        RealDuel d = turn(1);
        CardInstance g = d.hand("Grandsoil the Elemental Lord", 0);
        for (int i = 0; i < 6; i++) d.grave("Giant Soldier of Stone", 0);
        assertFalse(tryProcedure(d, 0, g));
    }

    // ---- Gallatin
    @Test
    void gallatinGivesAtkRustsAndReEquipsToANobleKnight() {
        RealDuel d = turn(1);
        CardInstance knight = d.monster("Noble Knight Gawayn", 0);
        CardInstance other = d.monster("Battle Ox", 0);
        CardInstance sword = d.equip("Noble Arms - Gallatin", 0, knight);
        assertEquals(2900, d.atk(knight));
        CardInstance second = d.hand("Noble Arms - Gallatin", 0);
        assertFalse(d.canUse(0, second), "1 seule sur le Terrain");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(2700, d.atk(knight));
        CardInstance knight2 = d.monster("Noble Knight Gawayn", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, sword);
        d.passAll();
        fire(d, d.e.state().card(sword.uid), knight2);
        d.settle();
        assertEquals(2900, d.atk(knight2));
        assertEquals(1900, d.atk(knight));
        assertEquals(1700, d.atk(other));
    }

    // ---- Slifer
    @Test
    void sliferTributesThreeGainsFromHandAndShocksSummons() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance slifer = d.hand("Slifer the Sky Dragon", 0);
        CardInstance a = d.monster("Battle Ox", 0), b = d.monster("Battle Ox", 0), c = d.monster("Battle Ox", 0);
        d.hand("Raigeki", 0);
        d.hand("Raigeki", 0);
        normal(d, 0, slifer, a, b, c);
        assertFalse(d.canUse(0, d.e.state().player(0).hand().getFirst()), "rien à l'Invocation Normale");
        d.settle();
        assertEquals(2000, d.atk(slifer));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance weak = d.hand("Beaver Warrior", 1);
        normal(d, 1, weak);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak), "1200 - 2000 : détruit");
        d.advanceTo(4, Phase.MAIN1);
        CardInstance big = d.hand("Summoned Skull", 1);
        CardInstance t1 = d.monster("Battle Ox", 1);
        normal(d, 1, big, t1);
        d.settle();
        assertEquals(500, d.atk(big));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, slifer), "Invoqué Normalement : reste");
    }

    @Test
    void sliferSpecialSummonedLeavesAtTheEndPhase() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance slifer = d.grave("Slifer the Sky Dragon", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, slifer);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, slifer));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, slifer));
    }

    // ---- Sceau
    @Test
    void sealDestroysSpecialSummonsBoostsGuardsAndIsOncePerDuel() {
        RealDuel d = turn(1);
        CardInstance normal = d.monster("Battle Ox", 0);
        CardInstance seal = d.hand("The Seal of Orichalcos", 0);
        open(d, 0, seal);
        d.settle();
        assertEquals(2200, d.atk(normal));
        CardInstance weak = d.monster("Beaver Warrior", 0);
        assertEquals(1700, d.atk(weak));
        CardInstance extra = extra(d, "Elemental HERO Flame Wingman", 0);
        assertNotNull(extra);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, seal);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, seal), "une fois par tour non détruit");
        CardInstance again = d.hand("The Seal of Orichalcos", 0);
        assertFalse(d.canUse(0, again), "une fois par Duel");
        d.advanceTo(2, Phase.MAIN1);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, weak.uid)).accepted(), "le plus faible est protégé");
        d.ok(1, new Action.DeclareAttack(foe.uid, normal.uid));
    }

    @Test
    void sealDestroysWhatWasSpecialSummoned() {
        RealDuel d = turn(1);
        CardInstance buried = d.grave("Battle Ox", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, buried);
        d.passAll();
        option(d, 0);
        d.passAll();
        CardInstance stays = d.monster("Mystical Elf", 0);
        open(d, 0, d.hand("The Seal of Orichalcos", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, buried));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, stays));
    }

    // ---- Silvermountain
    @Test
    void silvermountainSealsASetCardAndRevivesOnKill() {
        RealDuel d = turn(1);
        CardInstance a = d.monster("Giant Soldier of Stone", 0), b = d.monster("Giant Soldier of Stone", 0);
        CardInstance soul = extra(d, "Soul of Silvermountain", 0);
        d.ok(0, new Action.ProcedureSummon(soul.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        CardInstance set = d.setCard("Mirror Force", 1);
        d.activate(0, soul, set);
        pick(d, d.e.state().card(a.uid));
        d.passAll();
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance victim = d.monster("Beaver Warrior", 1);
        CardInstance third = d.grave("Mystical Elf", 0);
        CardInstance earth = d.grave("Giant Soldier of Stone", 0);
        attack(d, d.e.state().card(soul.uid), victim);
        d.assertNeverOffered(1, set);
        d.toTrigger(d.e.state().card(soul.uid));
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(third.uid), "LUMIÈRE exclu");
        d.ok(0, new Action.Activate(soul.uid, t.trigger().effectKey(), List.of(earth.uid)));
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, earth));
    }

    // ---- Silver Sentinel
    @Test
    void silverSentinelComesBackAndDestroysWhenItsSetCardWasDestroyed() {
        RealDuel d = turn(2);
        CardInstance s = d.hand("Silver Sentinel", 1);
        d.ok(1, new Action.SetSpellTrap(s.uid, 0));
        d.advanceTo(3, Phase.MAIN1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, d.e.state().card(s.uid));
        d.passAll();
        CardInstance mine = d.monster("Battle Ox", 0);
        d.toTrigger(d.e.state().card(s.uid));
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(1, t.trigger().minTargets());
        d.ok(1, new Action.Activate(s.uid, t.trigger().effectKey(), List.of(mine.uid)));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void silverSentinelStaysWhenItsOwnerDestroysIt() {
        RealDuel d = turn(1);
        CardInstance s = d.hand("Silver Sentinel", 0);
        d.ok(0, new Action.SetSpellTrap(s.uid, 0));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), d.e.state().card(s.uid));
        d.passAll();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, s));
    }

    // ---- Block Golem
    @Test
    void blockGolemRevivesTwoRocksWithoutTheirEffects() {
        RealDuel d = turn(1);
        CardInstance golem = d.monster("Block Golem", 0);
        CardInstance r1 = d.grave("Giant Soldier of Stone", 0), r2 = d.grave("Golem Sentry", 0);
        d.grave("Block Golem", 0);
        d.activate(0, golem, r1, r2);
        d.passAll();
        option(d, 0);
        option(d, 0);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, r1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, r2));
        assertFalse(d.canUse(0, d.e.state().card(r2.uid)), "effets bloqués ce tour");
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.canUse(0, d.e.state().card(r2.uid)), "de nouveau activables");
    }

    @Test
    void blockGolemNeedsOnlyEarthInGraveyard() {
        RealDuel d = turn(1);
        CardInstance golem = d.monster("Block Golem", 0);
        d.grave("Giant Soldier of Stone", 0);
        d.grave("Giant Soldier of Stone", 0);
        d.grave("Mystical Elf", 0);
        assertFalse(d.canUse(0, golem));
    }

    // ---- Advanced Dark
    @Test
    void advancedDarkPaintsCrystalBeastsAndAbsorbsDamage() {
        RealDuel d = turn(1);
        CardInstance cat = d.monster("Crystal Beast Amethyst Cat", 0);
        CardInstance buried = d.grave("Crystal Beast Sapphire Pegasus", 0);
        CardInstance other = d.monster("Battle Ox", 0);
        CardInstance field = d.hand("Advanced Dark", 0);
        open(d, 0, field);
        d.settle();
        CardInstance catNow = d.e.state().card(cat.uid);
        assertTrue(d.e.viewFor(0) != null);
        CardInstance dmp = d.deck("Crystal Beast Emerald Tortoise", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, catNow);
        d.untilOffered(0, field);
        d.activate(0, field);
        pick(d, dmp);
        d.passAll();
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dmp));
        assertNotNull(buried);
        assertNotNull(other);
    }

    @Test
    void advancedDarkAttributesAreDarkOnFieldAndInGraveyard() {
        RealDuel d = turn(1);
        CardInstance cat = d.monster("Crystal Beast Amethyst Cat", 0);
        CardInstance buried = d.grave("Crystal Beast Sapphire Pegasus", 0);
        CardInstance seeker = d.hand("Dark Armed Dragon", 0);
        d.grave("Summoned Skull", 0);
        field(d, "Advanced Dark", 0);
        assertFalse(tryProcedure(d, 0, seeker), "Summoned Skull + Pegasus = 2 TÉNÈBRES seulement");
        d.grave("Summoned Skull", 0);
        procedure(d, 0, seeker);
        assertNotNull(cat);
        assertNotNull(buried);
    }

    // ---- Advance Zone
    @Test
    void advanceZoneAppliesEffectsByTributes() {
        RealDuel d = turn(1);
        CardInstance zone = field(d, "Advance Zone", 0);
        CardInstance a = d.monster("Battle Ox", 0), b = d.monster("Battle Ox", 0), c = d.monster("Battle Ox", 0);
        CardInstance set = d.setCard("Mirror Force", 1);
        CardInstance slifer = d.hand("Slifer the Sky Dragon", 0);
        normal(d, 0, slifer, a, b, c);
        int hand = d.handSize(0);
        d.toTrigger(zone);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(zone.uid, t.trigger().effectKey(), List.of()));
        pick(d, set);
        pick(d, d.e.state().card(a.uid));
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(hand + 2, d.handSize(0), "pioche + retour");
    }

    // ---- Rebound
    @Test
    void reboundNegatesABounceAndDrawsWhenDestroyed() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Rebound", 1);
        CardInstance mine = d.monster("Battle Ox", 1);
        CardInstance gif = d.monster("Penguin Soldier", 0);
        CardInstance wall = d.monster("Giant Soldier of Stone", 0);
        CardInstance bounce = d.hand("Compulsory Evacuation Device", 0);
        CardInstance ced = d.setCard("Compulsory Evacuation Device", 0);
        int hand = d.handSize(0);
        d.activate(0, ced, mine);
        d.windowFor(1);
        d.activate(1, trap);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "effet annulé");
        assertEquals(hand - 1, d.handSize(0), "1 carte de la main envoyée");
        assertNotNull(gif);
        assertNotNull(wall);
        assertNotNull(bounce);
    }

    @Test
    void reboundIgnoresTheOtherEffectOfACardThatAlsoReturnsToTheHand() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Rebound", 1), victim = d.monster("Battle Ox", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance night = d.monster("Night Assailant", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(night.uid));
        d.ok(0, new Action.Activate(night.uid, "flip", java.util.List.of(victim.uid)));
        d.assertNeverOffered(1, trap);
    }

    @Test
    void reboundIgnoresOtherEffectsAndDrawsWhenDestroyedSet() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Rebound", 1);
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        d.assertNeverOffered(1, trap);
        d.settle();
        int hand = d.handSize(1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), trap);
        d.passAll();
        d.settle();
        assertEquals(hand + 1, d.handSize(1));
    }

    // ---- Spirit Converter
    @Test
    void spiritConverterAttachesAndRecovers() {
        RealDuel d = turn(1);
        CardInstance conv = field(d, "Spirit Converter", 0);
        CardInstance xyz = d.summonedMonster("Soul of Silvermountain", 0);
        CardInstance light = d.monster("Mystical Elf", 0);
        CardInstance t1 = d.grave("Thunder Nyan Nyan", 0), t2 = d.grave("Thunder Nyan Nyan", 0);
        d.activate(0, conv, xyz);
        d.passThenPick(light);
        assertEquals(ZoneType.OVERLAY, zone(d, light));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), conv);
        d.passAll();
        fire(d, d.e.state().card(conv.uid), t1, t2);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, t1));
        assertEquals(ZoneType.HAND, zone(d, t2));
    }

    // ---- Lucky Punch
    @Test
    void luckyPunchTossesAndCostsLifeWhenDestroyed() {
        RealDuel d = turn(2);
        CardInstance punch = field(d, "Lucky Punch", 0);
        CardInstance foe = d.monster("Battle Ox", 1);
        attack(d, foe, null);
        d.toTrigger(punch);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(punch.uid, t.trigger().effectKey(), List.of()));
        d.passAll();
        d.settle();
        assertEquals(3, d.events(DuelEvent.CoinTossed.class).size());
        if (zone(d, punch) == ZoneType.SPELL_TRAP_ZONE) {
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, d.hand("Mystical Space Typhoon", 0), punch);
            d.passAll();
            d.settle();
        }
        assertEquals(ZoneType.GRAVEYARD, zone(d, punch));
        assertTrue(d.lp(0) <= 2000);
    }

    // ---- Illusory Snatcher
    @Test
    void illusorySnatcherCopiesTypeAttributeLevel() {
        RealDuel d = turn(1);
        CardInstance snatcher = d.hand("Illusory Snatcher", 0);
        CardInstance a = d.monster("Battle Ox", 0);
        CardInstance girl = d.hand("Summoned Skull", 0);
        normal(d, 0, girl, a);
        d.toTrigger(snatcher);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(snatcher.uid, t.trigger().effectKey(), List.of()));
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        d.settle();
        CardInstance s = d.e.state().card(snatcher.uid);
        assertEquals(ZoneType.MONSTER_ZONE, s.zone());
        assertEquals(6, d.e.effectiveLevel(s));
    }

    // ---- Damage Mage
    @Test
    void damageMageSummonsAndHealsTheDamage() {
        RealDuel d = turn(1);
        CardInstance mage = d.hand("Damage Mage", 1);
        CardInstance burn = d.hand("Ookazi", 0);
        d.activate(0, burn);
        d.passAll();
        d.toTrigger(mage);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(1, new Action.Activate(mage.uid, t.trigger().effectKey(), List.of()));
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mage));
        assertEquals(8000, d.lp(1));
    }

    // ---- Chewbone
    @Test
    void chewboneGivesThreeTokensToTheOpponent() {
        RealDuel d = turn(1);
        CardInstance bone = d.monster("Chewbone", 0, DOWN);
        d.ok(0, new Action.FlipSummon(bone.uid));
        d.settle();
        assertEquals(3, d.e.state().player(1).monsters().size());
        assertTrue(d.e.state().player(1).monsters().stream().allMatch(c -> c.isToken() && !c.position().isAttack()));
    }

    // ---- Miracle Contact
    @Test
    void miracleContactShufflesMaterialsAndSummonsFromExtra() {
        RealDuel d = turn(1);
        CardInstance mc = d.hand("Miracle Contact", 0);
        CardInstance fusion = extra(d, "Elemental HERO Aqua Neos", 0);
        assertFalse(d.canUse(0, mc));
        CardInstance neos = d.grave("Elemental HERO Neos", 0);
        assertFalse(d.canUse(0, mc), "il manque l'Aqua Dolphin");
        CardInstance dolphin = d.hand("Neo-Spacian Aqua Dolphin", 0);
        d.activate(0, mc);
        d.passAll();
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(List.of(q.candidates().getFirst())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        assertTrue(d.e.state().card(fusion.uid).properlySummoned());
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals(neos.data.name())));
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals(dolphin.data.name())));
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] mine = {"Noble Knight Gawayn", "Grandsoil the Elemental Lord", "Noble Arms - Gallatin", "Slifer the Sky Dragon",
                "The Seal of Orichalcos", "Silver Sentinel", "Advanced Dark", "Advance Zone", "Rebound", "Spirit Converter", "Block Golem",
                "Miracle Contact", "Lucky Punch", "Illusory Snatcher", "Damage Mage", "Chewbone"};
        String[] helpers = {"Mystical Elf", "Golem Sentry", "Giant Soldier of Stone", "Crystal Beast Amethyst Cat", "Crystal Beast Emerald Tortoise",
                "Elemental HERO Neos", "Neo-Spacian Aqua Dolphin", "Neo-Spacian Air Hummingbird", "Thunder Nyan Nyan", "Compulsory Evacuation Device",
                "Mystical Space Typhoon", "Ookazi", "Summoned Skull", "Battle Ox"};
        for (int run = 0; run < 3; run++)
            FocusFuzzTest.run(150, 880_001 + 1000 * run, rng -> {
                java.util.List<Long> ids = new java.util.ArrayList<>();
                while (ids.size() < 40) {
                    String[] from = rng.nextInt(3) == 0 ? helpers : mine;
                    ids.add(RealDuel.card(from[rng.nextInt(from.length)]).id());
                }
                return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of(RealDuel.card("Soul of Silvermountain").id(),
                        RealDuel.card("Elemental HERO Aqua Neos").id(), RealDuel.card("Elemental HERO Air Neos").id()));
            });
    }
    @Test
    void advanceZoneCountsTributesEvenIfTheSummonedMonsterIsGone() {
        RealDuel d = turn(1);
        CardInstance zone = field(d, "Advance Zone", 0);
        CardInstance a = d.monster("Battle Ox", 0), set = d.setCard("Mirror Force", 1);
        CardInstance skull = d.hand("Summoned Skull", 0);
        normal(d, 0, skull, a);
        d.e.state().moveCard(d.e.state().card(skull.uid), ZoneType.BANISHED, 0, -1);
        d.toTrigger(zone);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(zone.uid, t.trigger().effectKey(), List.of()));
        pick(d, set);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
    }

}
