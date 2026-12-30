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

/** The Secret Forces / Secrets of Eternity, lot H (SECE, PGL2, YZ06, YF07). */
class SeceHTest {

    private static final BattlePosition ATK = BattlePosition.FACE_UP_ATTACK, DEF = BattlePosition.FACE_UP_DEFENSE;

    private static RealDuel clean(int turn) {
        RealDuel d = turn(turn);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static CardInstance xyzWith(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.summonedMonster(name, p);
        for (String u : units) d.e.state().moveCard(d.hand(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    private static int lp(RealDuel d, int p) { return d.lp(p); }

    // ------------------------------------------------------------------ Number 52

    @Test
    void crabKingSwapsStatsUntilEndOfTurn() {
        RealDuel d = clean(1);
        CardInstance crab = xyzWith(d, "Number 52: Diamond Crab King", 0, "Mystical Elf", "Mystical Elf");
        crab.setPosition(DEF);
        d.activate(0, crab);
        d.passAll();
        d.settle();
        assertEquals(3000, d.atk(crab), "zone " + zone(d, crab) + " pos " + now(d, crab).position() + " def " + d.e.effectiveDef(now(d, crab)));
        assertEquals(0, d.e.effectiveDef(now(d, crab)));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(0, d.atk(crab));
        assertEquals(3000, d.e.effectiveDef(now(d, crab)));
    }

    @Test
    void crabKingWithoutMaterialCannotActivate() {
        RealDuel d = clean(1);
        CardInstance crab = xyzWith(d, "Number 52: Diamond Crab King", 0);
        assertFalse(d.canUse(0, crab));
    }

    @Test
    void crabKingGoesToDefenseAtEndOfBattlePhaseAfterAttacking() {
        RealDuel d = clean(3);
        CardInstance crab = xyzWith(d, "Number 52: Diamond Crab King", 0, "Mystical Elf");
        attack(d, crab, null);
        d.passAll();
        assertEquals(ATK, now(d, crab).position());
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(DEF, now(d, crab).position());
    }

    @Test
    void crabKingWithoutMaterialTurnsAttackPositionAfterBeingAttacked() {
        RealDuel d = clean(4);
        CardInstance crab = xyzWith(d, "Number 52: Diamond Crab King", 0);
        crab.setPosition(DEF);
        CardInstance foe = d.monster("Mystical Elf", 1);
        attack(d, foe, crab);
        d.passAll();
        d.settle();
        assertEquals(ATK, now(d, crab).position());
    }

    @Test
    void crabKingWithMaterialStaysInDefenseWhenAttacked() {
        RealDuel d = clean(4);
        CardInstance crab = xyzWith(d, "Number 52: Diamond Crab King", 0, "Mystical Elf");
        crab.setPosition(DEF);
        CardInstance foe = d.monster("Mystical Elf", 1);
        attack(d, foe, crab);
        d.passAll();
        d.settle();
        assertEquals(DEF, now(d, crab).position());
    }

    // ------------------------------------------------------------------ Black Rose Moonlight Dragon

    @Test
    void moonlightBouncesAfterItsOwnSpecialSummon() {
        RealDuel d = clean(2);
        CardInstance foe = d.grave("Summoned Skull", 1), reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, foe);
        d.passAll();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance moon = extra(d, "Black Rose Moonlight Dragon", 0);
        CardInstance t = d.monster("Krebons", 0), n = d.monster("Blackwing - Sirocco the Dawn", 0);
        d.synchro(0, moon, t, n);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, foe));
    }

    @Test
    void moonlightAnswersALevel5OnTheOpponentSideOnlyOncePerTurn() {
        RealDuel d = clean(2);
        CardInstance moon = d.summonedMonster("Black Rose Moonlight Dragon", 0);
        CardInstance normal = d.monster("Mystical Elf", 1);
        normal.setTurnPlaced(0);
        CardInstance r1 = d.grave("Summoned Skull", 1), r2 = d.grave("Summoned Skull", 1);
        CardInstance reborn = d.hand("Monster Reborn", 1), reborn2 = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, r1);
        d.passAll();
        d.toTrigger(moon);
        var offer = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(offer.player() == 0);
        fire(d, moon, r1);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, r1));
        d.activate(1, reborn2, r2);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "une fois par tour");
    }

    @Test
    void moonlightIgnoresNormalSummonedTargetsAndLowLevels() {
        RealDuel d = clean(2);
        CardInstance moon = d.summonedMonster("Black Rose Moonlight Dragon", 0);
        d.monster("Mystical Elf", 1);
        CardInstance low = d.grave("Mystical Elf", 1), reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, low);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "Niveau 4 : pas de déclenchement");
        assertNotNull(moon);
    }

    // ------------------------------------------------------------------ Rose Lover / Paladin

    @Test
    void roseLoverSummonsAPlantFromHandAndBanishesItself() {
        RealDuel d = clean(1);
        CardInstance lover = d.grave("Rose Lover", 0), plant = d.hand("Trent", 0);
        d.activate(0, lover);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plant));
        assertEquals(ZoneType.BANISHED, zone(d, lover));
    }

    @Test
    void roseLoverNeedsAPlantInHand() {
        RealDuel d = clean(1);
        CardInstance lover = d.grave("Rose Lover", 0);
        d.hand("Summoned Skull", 0);
        assertFalse(d.canUse(0, lover));
    }

    @Test
    void paladinSearchesABigPlant() {
        RealDuel d = clean(1);
        CardInstance pal = d.hand("Rose Paladin", 0), big = d.deck("Tytannial, Princess of Camellias", 0);
        d.deck("Trent", 0);
        d.activate(0, pal);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pal));
        assertEquals(ZoneType.HAND, zone(d, big));
    }

    @Test
    void paladinTributesItselfAfterABattleKill() {
        RealDuel d = clean(3);
        CardInstance pal = d.monster("Rose Paladin", 0), victim = d.monster("Mystical Elf", 1);
        CardInstance trent = d.hand("Trent", 0);
        attack(d, pal, victim);
        d.passAll();
        fire(d, pal);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pal));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, trent));
        assertEquals(DEF, now(d, trent).position());
    }

    // ------------------------------------------------------------------ Ghost Charon

    @Test
    void charonBanishesBothAndSummonsADragonSynchroOfTheSumLevel() {
        RealDuel d = clean(1);
        CardInstance charon = d.monster("Ghost Charon, the Underworld Boatman", 0);
        d.monster("Mystical Elf", 1);
        CardInstance fusion = d.grave("Elemental HERO Mudballman", 0);
        CardInstance syn = extra(d, "Black Rose Moonlight Dragon", 0);    // Niveau 7 ≠ 2 + 6
        CardInstance eight = extra(d, "Stardust Dragon", 0);
        d.activate(0, charon, fusion);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, charon));
        assertEquals(ZoneType.BANISHED, zone(d, fusion));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eight));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, syn));
    }

    @Test
    void charonForbidsNonDragonSpecialSummonsBeforeAndAfter() {
        RealDuel d = clean(1);
        CardInstance charon = d.monster("Ghost Charon, the Underworld Boatman", 0);
        d.monster("Mystical Elf", 1);
        d.grave("Elemental HERO Mudballman", 0);
        extra(d, "Stardust Dragon", 0);
        CardInstance skull = d.grave("Summoned Skull", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, skull);
        d.passAll();
        d.settle();
        d.e.state().moveCard(now(d, skull), ZoneType.GRAVEYARD, 0, -1);
        assertFalse(d.canUse(0, charon), "un non-Dragon a déjà été Invoqué Spécialement");

        RealDuel d2 = clean(1);
        CardInstance c2 = d2.monster("Ghost Charon, the Underworld Boatman", 0);
        d2.monster("Mystical Elf", 1);
        CardInstance fusion = d2.grave("Elemental HERO Mudballman", 0);
        extra(d2, "Stardust Dragon", 0);
        d2.activate(0, c2, fusion);
        d2.passAll();
        d2.settle();
        CardInstance s2 = d2.grave("Summoned Skull", 0), r2 = d2.hand("Monster Reborn", 0);
        assertFalse(d2.offer(0, r2).map(a -> a.targetCandidates().contains(s2.uid)).orElse(false));
    }

    @Test
    void charonNeedsOpponentMonsterAndNoOtherOfYours() {
        RealDuel d = clean(1);
        CardInstance charon = d.monster("Ghost Charon, the Underworld Boatman", 0);
        d.grave("Elemental HERO Mudballman", 0);
        extra(d, "Stardust Dragon", 0);
        assertFalse(d.canUse(0, charon), "l'adversaire n'a pas de monstre");
        d.monster("Mystical Elf", 1);
        assertTrue(d.canUse(0, charon));
        d.monster("Mystical Elf", 0);
        assertFalse(d.canUse(0, charon), "vous contrôlez un autre monstre");
    }

    // ------------------------------------------------------------------ Blackwings

    @Test
    void krisSummonsItselfOnceAndSurvivesOneSpellDestruction() {
        RealDuel d = clean(1);
        d.monster("Blackwing - Gale the Whirlwind", 0);
        CardInstance kris = d.hand("Blackwing - Kris the Crack of Dawn", 0), kris2 = d.hand("Blackwing - Kris the Crack of Dawn", 0);
        procedure(d, 0, kris);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kris));
        assertFalse(tryProcedure(d, 0, kris2), "une fois par tour de cette façon");
    }

    @Test
    void krisDoesNotCountItselfAsTheOtherBlackwing() {
        RealDuel d = clean(1);
        d.monster("Blackwing - Kris the Crack of Dawn", 0);
        CardInstance kris = d.hand("Blackwing - Kris the Crack of Dawn", 0);
        assertFalse(tryProcedure(d, 0, kris));
    }

    @Test
    void krisSurvivesOneSpellDestructionPerTurn() {
        RealDuel d = clean(1);
        CardInstance kris = d.monster("Blackwing - Kris the Crack of Dawn", 0), other = d.monster("Mystical Elf", 0);
        CardInstance hole = d.hand("Dark Hole", 0), hole2 = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kris));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        d.activate(0, hole2);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, kris));
    }

    @Test
    void pinakiSearchesAtTheEndPhaseAfterLeavingTheFieldForTheGrave() {
        RealDuel d = clean(2);
        CardInstance pin = d.monster("Blackwing - Pinaki the Waxing Moon", 0);
        CardInstance found = d.deck("Blackwing - Gale the Whirlwind", 0);
        CardInstance fissure = d.hand("Fissure", 1);
        d.activate(1, fissure);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pin));
        d.toTrigger(pin);
        assertEquals(Phase.END, d.e.state().phase());
        fire(d, pin);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void pinakiDiscardedFromHandDoesNotSearch() {
        RealDuel d = clean(1);
        CardInstance pin = d.hand("Blackwing - Pinaki the Waxing Moon", 0);
        d.deck("Blackwing - Gale the Whirlwind", 0);
        d.e.state().moveCard(pin, ZoneType.GRAVEYARD, 0, -1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(0, d.e.state().player(0).hand().stream().filter(c -> c.data.name().startsWith("Blackwing")).count());
    }

    @Test
    void pinakiOnlySynchroMaterialForBlackwings() {
        var rules = RealDuel.card("Blackwing - Pinaki the Waxing Moon");
        assertFalse(com.ygocraft.engine.summon.MaterialRules.synchro(RealDuel.card("Stardust Dragon"),
                List.of(rules, RealDuel.card("Summoned Skull"))));
    }

    // ------------------------------------------------------------------ Zombies

    @Test
    void tristanRecallsAZeroDefenseZombieAndGains300() {
        RealDuel d = clean(1);
        CardInstance servant = d.grave("Armored Zombie", 0), tris = d.hand("Tristan, Knight of the Underworld", 0);
        normal(d, 0, tris);
        d.passAll();
        fire(d, tris, servant);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, servant));
        assertEquals(1800, d.atk(tris));
        d.monster("Master Kyonshee", 0);
        assertEquals(2100, d.atk(tris));
    }

    @Test
    void isoldeComesFromHandWithTristanAndRaisesLevels() {
        RealDuel d = clean(1);
        d.monster("Tristan, Knight of the Underworld", 0);
        CardInstance iso = d.hand("Isolde, Belle of the Underworld", 0), z = d.monster("Armored Zombie", 0);
        procedure(d, 0, iso);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, iso));
        d.activate(0, iso, iso, z);
        var q = (PendingDecision.SelectCards) d.decision();
        option(d, 1);
        d.passAll();
        assertEquals(6, d.e.effectiveLevel(iso));
        assertEquals(6, d.e.effectiveLevel(z));
        assertNotNull(q);
        CardInstance elf = d.hand("Mystical Elf", 0);
        assertFalse(tryProcedure(d, 0, d.hand("Blackwing - Kris the Crack of Dawn", 0)), "Invocation Spéciale interdite sauf Zombie");
        assertNotNull(elf);
    }

    @Test
    void isoldeCannotComeWithoutTristanOrFromTheGrave() {
        RealDuel d = clean(1);
        CardInstance iso = d.hand("Isolde, Belle of the Underworld", 0);
        assertFalse(tryProcedure(d, 0, iso));
        d.e.state().moveCard(iso, ZoneType.GRAVEYARD, 0, -1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(iso.uid)).orElse(false));
    }

    // ------------------------------------------------------------------ Obsidian Hawk Joe / Nothung

    @Test
    void hawkJoeRevivesABigWingedBeast() {
        RealDuel d = clean(1);
        CardInstance joe = d.summonedMonster("Blackwing Tamer - Obsidian Hawk Joe", 0);
        CardInstance sirocco = d.grave("Blackwing - Sirocco the Dawn", 0);
        CardInstance gale = d.grave("Blackwing - Gale the Whirlwind", 0);
        var a = d.offer(0, joe).orElseThrow();
        assertFalse(a.targetCandidates().contains(gale.uid), "Niveau 3");
        d.activate(0, joe, sirocco);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sirocco));
    }

    @Test
    void hawkJoeRedirectsASingleTargetEffectToAnotherBlackwing() {
        RealDuel d = clean(1);
        CardInstance joe = d.summonedMonster("Blackwing Tamer - Obsidian Hawk Joe", 0);
        CardInstance gale = d.monster("Blackwing - Gale the Whirlwind", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance smash = d.hand("Fissure", 1);
        CardInstance exchange = d.hand("Soul Taker", 1);
        d.activate(1, exchange, joe);
        d.activate(0, joe, gale);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, joe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, gale));
        assertNotNull(smash);
    }

    @Test
    void hawkJoeRedirectsAnAttackToAnotherBlackwing() {
        RealDuel d = clean(4);
        CardInstance joe = d.summonedMonster("Blackwing Tamer - Obsidian Hawk Joe", 0);
        CardInstance gale = d.monster("Blackwing - Gale the Whirlwind", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, joe);
        fire(d, joe, gale);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, joe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, gale));
    }

    @Test
    void nothungBurnsThenWeakensAndGrantsAnExtraBlackwingSummon() {
        RealDuel d = clean(1);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance noth = extra(d, "Blackwing - Nothung the Starlight", 0);
        CardInstance t = d.monster("Blackwing - Gale the Whirlwind", 0), n = d.monster("Giant Soldier of Stone", 0);
        d.synchro(0, noth, t, n);
        d.passAll();
        d.settle();
        assertEquals(7200, lp(d, 1));
        assertEquals(1700, d.atk(foe));
        CardInstance a = d.hand("Blackwing - Gladius the Midnight Sun", 0), b = d.hand("Blackwing - Kalut the Moon Shadow", 0);
        normal(d, 0, a);
        d.passAll();
        d.settle();
        normal(d, 0, b);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    // ------------------------------------------------------------------ Xyz

    @Test
    void darkMatterOverlaysAGalaxyEyesXyzAndNotAnotherDarkMatter() {
        assertTrue(com.ygocraft.engine.summon.MaterialRules.xyzOver(RealDuel.card("Number 95: Galaxy-Eyes Dark Matter Dragon"),
                RealDuel.card("Number 62: Galaxy-Eyes Prime Photon Dragon")));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.xyzOver(RealDuel.card("Number 95: Galaxy-Eyes Dark Matter Dragon"),
                RealDuel.card("Number 95: Galaxy-Eyes Dark Matter Dragon")));
    }

    @Test
    void darkMatterXyzSummonSendsThreeDragonsAndOpponentBanishesThree() {
        RealDuel d = clean(1);
        CardInstance base = d.summonedMonster("Number 62: Galaxy-Eyes Prime Photon Dragon", 0);
        d.deck("Blue-Eyes White Dragon", 0);
        d.deck("Red-Eyes Black Dragon", 0);
        d.deck("Sky Dragon", 0);
        CardInstance dm = extra(d, "Number 95: Galaxy-Eyes Dark Matter Dragon", 0);
        d.ok(0, new Action.ProcedureSummon(dm.uid, List.of(base.uid), Action.ANY_ZONE));
        option(d, 0);
        fire(d, dm);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dm));
        assertEquals(1, now(d, dm).overlayUnits().size());
        assertEquals(3, d.e.state().player(0).graveyard().stream().filter(c -> c.data.isMonster()).count());
        assertEquals(3, d.e.state().player(1).banished().size());
    }

    @Test
    void darkMatterNeedsThreeDifferentNames() {
        RealDuel d = clean(1);
        CardInstance base = d.summonedMonster("Number 62: Galaxy-Eyes Prime Photon Dragon", 0);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        d.deck("Blue-Eyes White Dragon", 0);
        d.deck("Blue-Eyes White Dragon", 0);
        d.deck("Sky Dragon", 0);
        CardInstance dm = extra(d, "Number 95: Galaxy-Eyes Dark Matter Dragon", 0);
        d.ok(0, new Action.ProcedureSummon(dm.uid, List.of(base.uid), Action.ANY_ZONE));
        option(d, 0);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
        assertTrue(d.e.state().player(1).banished().isEmpty());
    }

    @Test
    void sarameyaDoesNotReflectYourOwnDamage() {
        RealDuel d = clean(1);
        xyzWith(d, "Number 14: Greedy Sarameya", 0, "Mystical Elf");
        CardInstance sparks = d.hand("Sparks", 0);
        d.activate(0, sparks);
        d.passAll();
        assertTrue(lp(d, 1) < 8000);
        assertEquals(8000, lp(d, 0));
    }

    @Test
    void crabKingOnlyOnePerPlayer() {
        RealDuel d = clean(1);
        xyzWith(d, "Number 52: Diamond Crab King", 0, "Mystical Elf");
        d.monster("Mystical Elf", 0);
        d.monster("Mystical Elf", 0);
        CardInstance second = extra(d, "Number 52: Diamond Crab King", 0);
        var mine = d.e.state().player(0).monsters().stream().filter(c -> c.data.name().equals("Mystical Elf")).toList();
        assertFalse(tryProcedure(d, 0, second, mine.get(0), mine.get(1)));
    }

    @Test
    void garzettCountsTributedTokens() {
        RealDuel d = clean(1);
        CardInstance goats = d.hand("Scapegoat", 0);
        d.activate(0, goats);
        d.passAll();
        CardInstance skull = d.monster("Summoned Skull", 0);
        d.e.state().player(0).monsters().stream().filter(CardInstance::isToken).skip(3).findAny()
                .ifPresent(t -> d.e.state().moveCard(t, ZoneType.GRAVEYARD, 0, -1));
        CardInstance gar = d.hand("Legendary Maju Garzett", 0);
        d.advanceTo(3, Phase.MAIN1);
        procedure(d, 0, gar, d.e.state().player(0).monsters().toArray(CardInstance[]::new));
        assertEquals(2500, d.atk(gar));
    }

    @Test
    void darkMatterGivesTwoMonsterAttacks() {
        RealDuel d = clean(3);
        CardInstance dm = xyzWith(d, "Number 95: Galaxy-Eyes Dark Matter Dragon", 0, "Mystical Elf");
        CardInstance x = d.monster("Mystical Elf", 1), y = d.monster("Mystical Elf", 1);
        d.activate(0, dm);
        d.passAll();
        d.settle();
        attack(d, dm, x);
        d.passAll();
        d.settle();
        d.ok(0, new Action.DeclareAttack(dm.uid, y.uid));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
    }

    @Test
    void sarameyaReflectsOpponentEffectDamage() {
        RealDuel d = clean(1);
        xyzWith(d, "Number 14: Greedy Sarameya", 0, "Mystical Elf");
        d.advanceTo(2, Phase.MAIN1);
        CardInstance hinotama = d.hand("Sparks", 1);
        d.activate(1, hinotama);
        d.passAll();
        assertEquals(8000, lp(d, 0));
        assertTrue(lp(d, 1) < 8000);
    }

    @Test
    void sarameyaDestroysMonstersWeakerThanTheDeadOne() {
        RealDuel d = clean(3);
        CardInstance s = xyzWith(d, "Number 14: Greedy Sarameya", 0, "Mystical Elf");
        CardInstance victim = d.monster("Sky Dragon", 1), weak = d.monster("Mystical Elf", 1);
        CardInstance strong = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, s, victim);
        d.passAll();
        fire(d, s);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, strong));
    }

    @Test
    void frozenJusticeOverlaysARank5ByDetachingOne() {
        RealDuel d = clean(1);
        CardInstance base = xyzWith(d, "Number 14: Greedy Sarameya", 0, "Mystical Elf", "Mystical Elf");
        CardInstance j = extra(d, "Number 21: Frozen Lady Justice", 0);
        d.ok(0, new Action.ProcedureSummon(j.uid, List.of(base.uid), Action.ANY_ZONE));
        pick(d, base.overlayUnits().getFirst());
        d.settle();
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, j));
        assertEquals(2, now(d, j).overlayUnits().size(), "l'ancien Xyz + 1 Matériel restant");
        assertEquals(2500, d.atk(j));
    }

    @Test
    void frozenJusticeCannotOverlayARank5WithoutMaterial() {
        RealDuel d = clean(1);
        CardInstance base = xyzWith(d, "Number 14: Greedy Sarameya", 0);
        CardInstance j = extra(d, "Number 21: Frozen Lady Justice", 0);
        assertFalse(tryProcedure(d, 0, j, base));
    }

    @Test
    void frozenJusticeDestroysDefenders() {
        RealDuel d = clean(1);
        CardInstance j = xyzWith(d, "Number 21: Frozen Lady Justice", 0, "Mystical Elf");
        CardInstance def = d.monster("Mystical Elf", 1, DEF), atk = d.monster("Mystical Elf", 1);
        d.activate(0, j);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, def));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, atk));
    }

    // ------------------------------------------------------------------ SECE

    @Test
    void lapisSendsAGemKnightAndDealsDamagePerSpecialMonster() {
        RealDuel d = clean(1);
        CardInstance lapis = d.summonedMonster("Gem-Knight Lady Lapis Lazuli", 0);
        d.e.state().moveCard(lapis, ZoneType.GRAVEYARD, 0, -1);
        CardInstance back = d.hand("Monster Reborn", 0);
        d.activate(0, back, lapis);
        d.passAll();
        d.settle();
        lapis = now(d, lapis);
        d.monster("Mystical Elf", 1);      // non Invoqué Spécialement : ne compte pas
        CardInstance gem = d.deck("Gem-Knight Amber", 0);
        d.activate(0, lapis);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gem));
        assertEquals(8000 - 500, lp(d, 1), "seule Lapis a été Invoquée Spécialement");
    }

    @Test
    void onlyOneLapisSpecialSummonPerTurn() {
        RealDuel d = clean(1);
        CardInstance one = d.summonedMonster("Gem-Knight Lady Lapis Lazuli", 0), two = d.summonedMonster("Gem-Knight Lady Lapis Lazuli", 0);
        d.e.state().moveCard(one, ZoneType.GRAVEYARD, 0, -1);
        d.e.state().moveCard(two, ZoneType.GRAVEYARD, 0, -1);
        CardInstance r1 = d.hand("Monster Reborn", 0), r2 = d.hand("Monster Reborn", 0);
        d.activate(0, r1, one);
        d.passAll();
        d.settle();
        assertFalse(d.offer(0, r2).map(a -> a.targetCandidates().contains(two.uid)).orElse(false));
    }

    @Test
    void frozenJusticeIsOfferedOnTheRank5() {
        RealDuel d = clean(1);
        CardInstance base = xyzWith(d, "Number 14: Greedy Sarameya", 0, "Mystical Elf");
        CardInstance j = extra(d, "Number 21: Frozen Lady Justice", 0);
        assertTrue(d.e.xyzOptions(0).stream().anyMatch(o -> o.extraUid() == j.uid && o.materialUids().contains(base.uid)));
        d.ok(0, new Action.ProcedureSummon(j.uid, List.of(base.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(1, now(d, j).overlayUnits().size(), "le seul Matériel est détaché, seul l'ancien Xyz reste");
    }

    @Test
    void lapisNeedsFusionFirstAndFusionMaterials() {
        assertTrue(com.ygocraft.engine.summon.MaterialRules.fusionFirst(RealDuel.card("Gem-Knight Lady Lapis Lazuli")));
        assertTrue(com.ygocraft.engine.summon.MaterialRules.fusion(RealDuel.card("Gem-Knight Lady Lapis Lazuli"),
                List.of(RealDuel.card("Gem-Knight Lapis"), RealDuel.card("Gem-Knight Amber"))));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusion(RealDuel.card("Gem-Knight Lady Lapis Lazuli"),
                List.of(RealDuel.card("Gem-Knight Amber"), RealDuel.card("Gem-Knight Amber"))));
    }

    @Test
    void dowserSummonsAnEarthPendulumAndDestroysItAtEndPhase() {
        RealDuel d = clean(3);
        CardInstance dow = d.monster("Dragon Dowser", 0), pend = d.deck("Performapal Trampolynx", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, dow);
        d.passAll();
        fire(d, dow);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pend));
        assertEquals(DEF, now(d, pend).position());
        d.advanceTo(5, Phase.MAIN1);
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, pend));
    }

    @Test
    void dowserAnswersAnOpponentEffectButNotYourOwn() {
        RealDuel d = clean(2);
        CardInstance dow = d.monster("Dragon Dowser", 0);
        d.deck("Performapal Trampolynx", 0);
        CardInstance fissure = d.hand("Fissure", 1);
        d.activate(1, fissure);
        d.passAll();
        fire(d, dow);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dow));

        RealDuel d2 = clean(1);
        CardInstance mine = d2.monster("Dragon Dowser", 0);
        d2.deck("Performapal Trampolynx", 0);
        CardInstance smash = d2.hand("Dark Hole", 0);
        d2.activate(0, smash);
        d2.passAll();
        assertFalse(d2.decision() instanceof PendingDecision.PlaceTrigger);
        assertEquals(ZoneType.GRAVEYARD, zone(d2, mine));
    }

    @Test
    void divineLanceBoostsProtectsAndEquipsATunerFromDeck() {
        RealDuel d = clean(1);
        CardInstance knight = d.monster("Dragunity Primus Pilus", 0);
        CardInstance tuner = d.deck("Dragunity Brandistock", 0);
        CardInstance lance = d.hand("Dragunity Divine Lance", 0);
        d.activate(0, lance, knight);
        d.passAll();
        var data = RealDuel.card("Dragunity Primus Pilus").monster();
        assertEquals(data.atk() + 100 * data.level(), d.atk(knight));
        d.activate(0, d.e.state().card(lance.uid));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, tuner));
    }

    @Test
    void divineLanceOnlyEquipsDragunity() {
        RealDuel d = clean(1);
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance lance = d.hand("Dragunity Divine Lance", 0);
        assertFalse(d.canUse(0, lance));
        assertNotNull(elf);
    }

    @Test
    void garzettTributesEverythingAndTakesTheirAttack() {
        RealDuel d = clean(3);
        CardInstance a = d.monster("Mystical Elf", 0), b = d.monster("Summoned Skull", 0);
        CardInstance gar = d.hand("Legendary Maju Garzett", 0);
        assertFalse(tryProcedure(d, 0, gar, a), "tous les monstres");
        procedure(d, 0, gar, a, b);
        d.passAll();
        assertEquals(800 + 2500, d.atk(gar));
        CardInstance wall = d.monster("Mystical Elf", 1, DEF);
        attack(d, gar, wall);
        d.passAll();
        d.settle();
        assertEquals(8000 - (3300 - 2000), lp(d, 1), "dommages perçants");
    }

    @Test
    void garzettCannotBeNormalSummonedOrRevived() {
        RealDuel d = clean(1);
        CardInstance gar = d.hand("Legendary Maju Garzett", 0);
        d.monster("Mystical Elf", 0);
        assertFalse(tryNormal(d, 0, gar));
        d.e.state().moveCard(gar, ZoneType.GRAVEYARD, 0, -1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(x -> x.targetCandidates().contains(gar.uid)).orElse(false));
    }

    @Test
    void soulTransitionDrawsTwoAndForbidsSpecialSummons() {
        RealDuel d = clean(1);
        CardInstance elf = d.hand("Mystical Elf", 0);
        CardInstance st = d.setCard("Soul Transition", 0);
        normal(d, 0, elf);
        d.passAll();
        d.activate(0, st);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(2, d.handSize(0));
        d.monster("Blackwing - Gale the Whirlwind", 0);
        assertFalse(tryProcedure(d, 0, d.hand("Blackwing - Kris the Crack of Dawn", 0)));
    }

    @Test
    void soulTransitionNeedsNoSpecialSummonedMonsterAndALevel4() {
        RealDuel d = clean(1);
        CardInstance st = d.setCard("Soul Transition", 0);
        CardInstance elf = d.hand("Mystical Elf", 0);
        normal(d, 0, elf);
        d.passAll();
        CardInstance skull = d.grave("Summoned Skull", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, skull);
        d.passAll();
        d.settle();
        assertFalse(d.canUse(0, st));
    }

    @Test
    void wallOfDisruptionWeakensAttackers() {
        RealDuel d = clean(4);
        CardInstance wall = d.setCard("Wall of Disruption", 0);
        CardInstance a = d.monster("Summoned Skull", 1), b = d.monster("Mystical Elf", 1), c = d.monster("Mystical Elf", 1, DEF);
        attack(d, a, null);
        d.activate(0, wall);
        d.passAll();
        assertEquals(2500 - 2400, d.atk(a));
        assertEquals(0, d.atk(b));
        assertEquals(800, d.atk(c));
    }
}
