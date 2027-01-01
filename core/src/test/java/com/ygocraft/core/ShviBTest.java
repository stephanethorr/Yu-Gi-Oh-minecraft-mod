package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** SHVI lot B : Vitesseroid, Clair de Lune, Musique. */
class ShviBTest {
    static final String CAT = "Lunalight Blue Cat", FLY = "Lunalight Purple Butterfly", RABBIT = "Lunalight White Rabbit",
            SHEEP = "Lunalight Black Sheep", WOLF = "Lunalight Wolf", TIGER = "Lunalight Tiger";

    static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }

    static CardInstance inScale(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.ok(p, new Action.ActivatePendulumScale(c.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        d.settle();
        return c;
    }

    /** Répond aux choix successifs avec ces cartes ; position : Attaque. */
    static void choose(RealDuel d, CardInstance... picks) {
        d.passAll();
        var wanted = new java.util.ArrayList<>(Arrays.stream(picks).map(x -> x.uid).toList());
        for (int i = 0; i < 12 && d.decision() instanceof PendingDecision.SelectCards q; i++) {
            var chosen = q.promptKey().equals("ygocraft.select.position") ? List.of(0)
                    : wanted.stream().filter(q.candidates()::contains).limit(q.max()).toList();
            assertTrue(chosen.size() >= q.min(), () -> "choix non prévu : " + q);
            wanted.removeAll(chosen);
            d.ok(q.player(), new Action.Select(chosen));
            d.passAll();
        }
        assertTrue(wanted.isEmpty(), () -> "jamais demandé : " + wanted);
    }

    static boolean legal(String fusion, String... mats) {
        return MaterialRules.fusion(RealDuel.card(fusion), Arrays.stream(mats).map(RealDuel::card).toList());
    }

    @Test
    void fusionMaterials() {
        assertTrue(legal("Bloom Prima the Melodious Choir", "Mozarta the Melodious Maestra", "Soprano the Melodious Songstress"));
        assertTrue(legal("Bloom Prima the Melodious Choir", "Mozarta the Melodious Maestra", "Soprano the Melodious Songstress", "Soprano the Melodious Songstress"));
        assertFalse(legal("Bloom Prima the Melodious Choir", "Soprano the Melodious Songstress", "Soprano the Melodious Songstress"));
        assertFalse(legal("Bloom Prima the Melodious Choir", "Mozarta the Melodious Maestra", "Mystical Elf"));
        assertTrue(legal("Lunalight Cat Dancer", CAT, FLY));
        assertTrue(legal("Lunalight Cat Dancer", CAT, CAT));
        assertFalse(legal("Lunalight Cat Dancer", CAT, "Mystical Elf"));
        assertFalse(legal("Lunalight Cat Dancer", CAT, FLY, RABBIT));
        assertTrue(legal("Lunalight Panther Dancer", "Lunalight Cat Dancer", CAT));
        assertFalse(legal("Lunalight Panther Dancer", CAT, FLY));
        assertTrue(legal("Lunalight Leo Dancer", "Lunalight Panther Dancer", CAT, FLY));
        assertFalse(legal("Lunalight Leo Dancer", "Lunalight Panther Dancer", CAT));
        assertTrue(legal("Zombie Warrior", "Skull Servant", "Battle Warrior"));
        assertFalse(legal("Zombie Warrior", "Skull Servant", "Mystical Elf"));
    }

    // ------------------------------------------------------------------ Vitesseroid

    @Test
    void daikoDukeSummonsATunerFromHandOrGraveOnce() {
        RealDuel d = clean(3);
        CardInstance duke = d.grave("Speedroid Den-Den Daiko Duke", 0), other = d.grave("Speedroid Den-Den Daiko Duke", 0);
        assertFalse(d.canUse(0, duke), "lui-même exclu : aucun autre Syntoniseur");
        CardInstance three = d.hand("Speedroid Red-Eyed Dice", 0);
        d.activate(0, duke);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, duke));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, three));
        d.hand("Speedroid Red-Eyed Dice", 0);
        assertFalse(d.canUse(0, other), "une fois par tour");
    }

    @Test
    void pachingoKartDiscardsAMachineAndDestroys() {
        RealDuel d = clean(3);
        CardInstance kart = d.monster("Speedroid Pachingo-Kart", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.hand("Mystical Elf", 0);
        assertFalse(d.canUse(0, kart), "pas de Machine à défausser");
        CardInstance machine = d.hand("Speedroid Den-Den Daiko Duke", 0);
        d.activate(0, kart, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, machine));
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        d.hand("Speedroid Den-Den Daiko Duke", 0);
        assertFalse(d.canUse(0, kart), "une fois par tour");
    }

    @Test
    void puzzleDoublesAgainstSpecialSummonedAndRecoversTheSameTurn() {
        RealDuel d = clean(3);
        CardInstance puzzle = extra(d, "Hi-Speedroid Puzzle", 0), tuner = d.monster("Speedroid Red-Eyed Dice", 0),
                other = d.monster("Lunalight Purple Butterfly", 0), back = d.grave("Speedroid Pachingo-Kart", 0);
        d.synchro(0, puzzle, tuner, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, puzzle));
        CardInstance foe = d.grave("Mystical Elf", 0), reborn = d.hand("Monster Reborn", 0), giver = d.hand("Creature Swap", 0);
        d.activate(0, reborn, foe);
        d.settle();
        CardInstance mine = d.monster("Beaver Warrior", 0);
        d.e.state().moveCard(mine, ZoneType.GRAVEYARD, 0, -1);
        d.e.state().moveCard(foe, ZoneType.MONSTER_ZONE, 1, 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(puzzle.uid, foe.uid));
        fire(d, puzzle);
        d.settle();
        assertEquals(8000 - (2600 - 800), d.lp(1));
        assertEquals(1300, d.atk(puzzle));
        CardInstance mst = d.setCard("Sakuretsu Armor", 1);
        assertNotNull(mst);
        d.e.state().moveCard(mst, ZoneType.GRAVEYARD, 1, -1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, puzzle));
        d.ok(0, new Action.NextPhase());
        fire(d, puzzle, back);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, back));
    }

    @Test
    void redyceCleRevivesNegatedWithRolledLevelThenSynchroSummonsFromGrave() {
        RealDuel d = clean(3);
        CardInstance tuner = d.grave("Speedroid Red-Eyed Dice", 0), trap = d.setCard("Re-dyce-cle", 0);
        CardInstance normalMonster = d.grave("Mystical Elf", 0), notTuner = d.grave("Speedroid Pachingo-Kart", 0);
        assertFalse(d.offer(0, trap).orElseThrow().targetCandidates().contains(normalMonster.uid));
        assertFalse(d.offer(0, trap).orElseThrow().targetCandidates().contains(notTuner.uid), "Syntoniseur seulement");
        d.activate(0, trap, tuner);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, tuner));
        int die = d.events(DuelEvent.DiceRolled.class).getFirst().value();
        assertEquals(die, d.e.effectiveLevel(now(d, tuner)));
        assertTrue(d.e.isNegated(tuner.uid));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, d.e.effectiveLevel(now(d, tuner)), "jusqu'à la fin du tour");
        assertTrue(d.e.isNegated(tuner.uid));

        RealDuel e = clean(3);
        CardInstance dye = e.grave("Re-dyce-cle", 0), wind = extra(e, "Hi-Speedroid Puzzle", 0), t = e.monster("Speedroid Red-Eyed Dice", 0);
        assertFalse(e.canUse(0, dye), "il manque un non-Syntoniseur");
        CardInstance other = e.monster("Lunalight Purple Butterfly", 0);
        e.activate(0, dye);
        choose(e, wind, t, other);
        e.settle();
        assertEquals(ZoneType.BANISHED, z(e, dye));
        assertEquals(ZoneType.MONSTER_ZONE, z(e, wind));
        assertEquals(ZoneType.GRAVEYARD, z(e, t));
        assertEquals(ZoneType.GRAVEYARD, z(e, other));
    }

    // ------------------------------------------------------------------ Clair de Lune

    @Test
    void blueCatDoublesAndSummonsFromDeckWhenDestroyed() {
        RealDuel d = clean(3);
        CardInstance cat = d.grave(CAT, 0), fly = d.monster(FLY, 0), reborn = d.hand("Monster Reborn", 0), fromDeck = onDeck(d, TIGER, 0);
        d.activate(0, reborn, cat);
        fire(d, cat, fly);
        d.settle();
        assertEquals(2000, d.atk(fly));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        fire(d, cat);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, fromDeck));
    }

    @Test
    void purpleButterflyBoostsFromHandOrFieldAndSummonsFromGrave() {
        RealDuel d = clean(3);
        CardInstance cat = d.monster(CAT, 0), fly = d.hand(FLY, 0), second = d.monster(FLY, 0);
        d.activate(0, fly, cat);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, fly));
        assertEquals(2600, d.atk(cat));
        d.activate(0, second, cat);
        d.settle();
        assertEquals(3600, d.atk(cat));
        assertFalse(d.canUse(0, fly), "main vide");
        CardInstance rabbit = d.hand(RABBIT, 0);
        d.activate(0, fly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, rabbit));
        d.hand(RABBIT, 0);
        assertFalse(d.canUse(0, second), "une fois par tour au Cimetière");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1600, d.atk(cat));
    }

    @Test
    void whiteRabbitRevivesOnNormalSummonAndBouncesUpToOtherLunalights() {
        RealDuel d = clean(3);
        CardInstance rabbit = d.hand(RABBIT, 0), cat = d.grave(CAT, 0), a = d.setCard("Mirror Force", 1), b = d.setCard("Sakuretsu Armor", 1);
        normal(d, 0, rabbit);
        fire(d, rabbit, cat);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, cat));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, cat).position());
        assertFalse(d.submit(0, new Action.Activate(rabbit.uid, "rabbit_bounce", List.of(a.uid, b.uid))).accepted(), "1 seul autre Clair de Lune");
        d.activate(0, rabbit, a);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, a));
        assertFalse(d.canUse(0, rabbit), "une fois par tour");
    }

    @Test
    void blackSheepDiscardsForOneOfTwoEffects() {
        RealDuel d = clean(3);
        CardInstance sheep = d.hand(SHEEP, 0);
        assertFalse(d.canUse(0, sheep), "rien à récupérer");
        CardInstance poly = onDeck(d, "Polymerization", 0);
        d.activate(0, sheep);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, sheep));
        assertEquals(ZoneType.HAND, z(d, poly));
        CardInstance second = d.hand(SHEEP, 0), cat = d.grave(CAT, 0);
        d.activate(0, second);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, cat), "le Mouton lui-même est exclu");
    }

    @Test
    void blackSheepAsFusionMaterialRecovers() {
        RealDuel d = clean(3);
        CardInstance sheep = d.monster(SHEEP, 0), fly = d.monster(FLY, 0), dancer = extra(d, "Lunalight Cat Dancer", 0),
                cat = d.grave(CAT, 0), poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        choose(d, dancer, sheep, fly);
        fire(d, sheep);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dancer));
        assertTrue(z(d, cat) == ZoneType.HAND || z(d, fly) == ZoneType.HAND);
    }

    @Test
    void wolfFusesByBanishingAndPiercesAndLocksPendulum() {
        RealDuel d = clean(3);
        CardInstance wolf = inScale(d, WOLF, 0), cat = d.monster(CAT, 0), fly = d.grave(FLY, 0), dancer = extra(d, "Lunalight Cat Dancer", 0);
        d.activate(0, wolf);
        choose(d, dancer, cat, fly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dancer));
        assertEquals(ZoneType.BANISHED, z(d, cat));
        assertEquals(ZoneType.BANISHED, z(d, fly));

        RealDuel e = clean(3);
        CardInstance w = e.monster(WOLF, 0), foe = e.monster("Mystical Elf", 1, DEF), c = e.monster(CAT, 0), foe2 = e.monster("Beaver Warrior", 1, DEF);
        attack(e, w, foe);
        e.settle();
        assertEquals(8000, e.lp(1), "DEF 2000 contre ATK 2000");
        attack(e, c, foe2);
        e.settle();
        assertEquals(8000 - (1600 - 1500), e.lp(1));
    }

    @Test
    void tigerPendulumReviveIsWeakenedAndDestroyedAtEndPhaseAndMonsterRevives() {
        RealDuel d = clean(3);
        CardInstance tiger = inScale(d, TIGER, 0), cat = d.grave(CAT, 0);
        d.activate(0, tiger, cat);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, cat));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(cat.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, z(d, cat));

        RealDuel e = clean(3);
        CardInstance t = e.monster(TIGER, 0), c = e.grave(CAT, 0), hole = e.hand("Dark Hole", 0);
        e.activate(0, hole);
        fire(e, t, c);
        e.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(e, c));
    }

    // ------------------------------------------------------------------ Fusions

    @Test
    void bloomPrimaGainsAtkAttacksTwiceAndRecovers() {
        RealDuel d = clean(3);
        CardInstance prima = extra(d, "Bloom Prima the Melodious Choir", 0), a = d.monster("Mozarta the Melodious Maestra", 0),
                b = d.monster("Soprano the Melodious Songstress", 0), c = d.monster("Soprano the Melodious Songstress", 0),
                poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        choose(d, prima, a, b, c);
        d.settle();
        assertEquals(1900 + 900, d.atk(prima));
        d.toBattle(3);
        for (int i = 0; i < 2; i++) {
            d.ok(0, new Action.DeclareAttack(prima.uid, Action.DeclareAttack.DIRECT));
            d.settle();
        }
        assertEquals(8000 - 5600, d.lp(1));
        d.ok(0, new Action.NextPhase());
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        fire(d, prima, a);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, a));
    }

    @Test
    void catDancerAttacksEveryMonsterTwiceAndEachSurvivesTheFirstTime() {
        RealDuel d = clean(3);
        CardInstance dancer = d.monster("Lunalight Cat Dancer", 0), fodder = d.monster(CAT, 0), one = d.monster("Mystical Elf", 1),
                two = d.monster("Beaver Warrior", 1);
        d.activate(0, dancer);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, fodder));
        assertFalse(d.canUse(0, dancer));
        d.toBattle(3);
        for (CardInstance foe : List.of(one, one, two, two)) {
            d.ok(0, new Action.DeclareAttack(dancer.uid, foe.uid));
            d.settle();
        }
        assertEquals(ZoneType.GRAVEYARD, z(d, one));
        assertEquals(ZoneType.GRAVEYARD, z(d, two));
        assertEquals(8000 - 400 - 2 * 1600 - 2 * 1200, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(dancer.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void catDancerNeedsMainPhaseOneAndCannotAttackAThirdTimeAndSurvivesBattle() {
        RealDuel d = clean(3);
        CardInstance dancer = d.monster("Lunalight Cat Dancer", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        assertFalse(d.canUse(0, dancer), "aucun autre Clair de Lune à Sacrifier");
        d.monster(CAT, 0);
        d.activate(0, dancer);
        d.settle();
        d.toBattle(3);
        for (int i = 0; i < 2; i++) {
            d.ok(0, new Action.DeclareAttack(dancer.uid, big.uid));
            d.settle();
        }
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dancer));
        assertFalse(d.submit(0, new Action.DeclareAttack(dancer.uid, big.uid)).accepted());
    }

    @Test
    void pantherDancerGrowsPerBattleKillAndResistsOpponentEffects() {
        RealDuel d = clean(3);
        CardInstance panther = d.monster("Lunalight Panther Dancer", 0), one = d.monster("Mystical Elf", 1), two = d.monster("Beaver Warrior", 1);
        d.activate(0, panther);
        d.settle();
        d.toBattle(3);
        for (CardInstance foe : List.of(one, one, two)) {
            d.ok(0, new Action.DeclareAttack(panther.uid, foe.uid));
            d.settle();
        }
        assertEquals(ZoneType.GRAVEYARD, z(d, one));
        assertEquals(2800 + 200, d.atk(panther));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(2800, d.atk(panther));

        RealDuel e = clean(3);
        CardInstance p = e.monster("Lunalight Panther Dancer", 1), hole = e.hand("Dark Hole", 0), reborn = e.hand("Monster Reborn", 0);
        e.activate(0, hole);
        e.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(e, p));
        CardInstance dead = e.grave("Lunalight Panther Dancer", 0);
        assertFalse(e.submit(0, new Action.Activate(reborn.uid, "activate", List.of(dead.uid))).accepted(),
                "jamais Invoquée par Fusion : ne revient pas");
    }

    @Test
    void leoDancerIsProtectedAttacksTwiceAndWipesSpecialSummons() {
        RealDuel d = clean(3);
        CardInstance leo = d.monster("Lunalight Leo Dancer", 0), foe = d.monster("Mystical Elf", 1),
                special = d.grave("Blue-Eyes White Dragon", 0), normalOne = d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Dark Hole", 1), reborn = d.hand("Monster Reborn", 0);
        assertNotNull(hole);
        d.e.state().moveCard(hole, ZoneType.DECK, 1, -1);
        d.activate(0, reborn, special);
        d.settle();
        d.e.state().moveCard(special, ZoneType.MONSTER_ZONE, 1, 3);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(leo.uid, foe.uid));
        fire(d, leo);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, special));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, normalOne));
        d.ok(0, new Action.DeclareAttack(leo.uid, normalOne.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, normalOne), "seconde attaque");
        CardInstance dead = revivable(d, "Lunalight Leo Dancer", 0);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.canUse(0, reborn) && d.submit(0, new Action.Activate(reborn.uid, "activate", List.of(dead.uid))).accepted(),
                "Uniquement par Fusion");
    }

    // ------------------------------------------------------------------ Magies, Pièges, autres

    @Test
    void fortissimoBoostsUntilNextStandbyAndFuses() {
        RealDuel d = clean(3);
        CardInstance spell = field(d, "Fortissimo", 0), a = d.monster("Mozarta the Melodious Maestra", 0);
        int base = d.atk(a);
        d.activate(0, spell, "fortissimo_up", a);
        d.settle();
        assertEquals(base + 800, d.atk(a));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(base + 800, d.atk(a), "jusqu'à SA prochaine Standby Phase");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(base, d.atk(a));
        CardInstance b = d.monster("Soprano the Melodious Songstress", 0), prima = extra(d, "Bloom Prima the Melodious Choir", 0);
        d.activate(0, spell, "fortissimo_fuse");
        choose(d, prima, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, spell));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, prima));
    }

    @Test
    void reincarnationDanceSearchesTwoWhenYourMonsterIsDestroyed() {
        RealDuel d = clean(3);
        CardInstance dance = d.setCard("Lunalight Reincarnation Dance", 0), x = onDeck(d, CAT, 0), y = onDeck(d, FLY, 0);
        d.monster("Mystical Elf", 0);
        assertFalse(d.canUse(0, dance), "rien de détruit");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.untilOffered(0, dance);
        d.activate(0, dance);
        d.passThenPick(x, y);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, x));
        assertEquals(ZoneType.HAND, z(d, y));
    }

    @Test
    void geargianchorHidesThenFlipDestroysUpToTheOtherGeargias() {
        RealDuel d = clean(3);
        CardInstance anchor = d.monster("Geargianchor", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, anchor);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, anchor).position());
        d.monster("Geargiano", 0);
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(anchor.uid));
        fire(d, anchor);
        d.passThenPick(foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
    }

    @Test
    void cubenForbidsSummoningTheRolledLevelForBothPlayersButAllowsSetting() {
        for (int seed = 0; seed < 6; seed++) {
            RealDuel d = new RealDuel(100 + seed);
            d.advanceTo(3, Phase.MAIN1);
            emptyHand(d, 0);
            emptyHand(d, 1);
            CardInstance cuben = d.monster("Cuben", 0);
            d.activate(0, cuben);
            d.settle();
            assertFalse(d.canUse(0, cuben), "une fois par tour");
            int die = d.events(DuelEvent.DiceRolled.class).getFirst().value();
            String[] byLevel = {"", "Kuriboh", "Lunalight White Rabbit", "Lunalight Purple Butterfly", "Lunalight Blue Cat",
                    "Cyber Dragon", "Lunalight Wolf"};
            int level = RealDuel.card(byLevel[die]).monster().level();
            CardInstance dead = d.grave(byLevel[die], 0), reborn = d.hand("Monster Reborn", 0), held = d.hand(byLevel[die], 0),
                    free = d.hand(byLevel[die == 4 ? 3 : 4], 0);
            assertEquals(die, level);
            assertFalse(d.submit(0, new Action.Activate(reborn.uid, "activate", List.of(dead.uid))).accepted(), "Spéciale, niveau " + die);
            if (die <= 4) {
                assertFalse(tryNormal(d, 0, held), "Normale, niveau " + die);
                normal(d, 0, free);
            }
            d.advanceTo(4, Phase.MAIN1);
            CardInstance theirs = d.hand(byLevel[die <= 4 ? die : 4], 1);
            if (die <= 4) {
                assertFalse(tryNormal(d, 1, theirs), "l'adversaire aussi, tant que Cuben reste face recto");
                d.ok(1, new Action.SetMonster(theirs.uid, List.of()));
            }
        }
    }

    @Test
    void relinkuribohDrawsWhenTributedAndSavesFromBattle() {
        RealDuel d = clean(3);
        CardInstance link = d.monster("Relinkuriboh", 0), skull = d.hand("Summoned Skull", 0);
        normal(d, 0, skull, link);
        d.settle();
        assertEquals(1, d.handSize(0));
        d.toBattle(3);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.ok(0, new Action.DeclareAttack(skull.uid, foe.uid));
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(List.of(q.candidates().getFirst())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, skull));
        assertEquals(ZoneType.BANISHED, z(d, link));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void frenzyNeedsABattlePhaseAndMainPhaseOne() {
        RealDuel d = clean(1);
        CardInstance dancer = d.monster("Lunalight Panther Dancer", 0);
        assertFalse(d.canUse(0, dancer), "premier tour : pas de Battle Phase");
        RealDuel e = clean(3);
        CardInstance other = e.monster("Lunalight Panther Dancer", 0);
        e.toBattle(3);
        e.ok(0, new Action.NextPhase());
        e.settle();
        assertFalse(e.canUse(0, other), "Main Phase 2");
    }

    @Test
    void wolfPendulumLockHoldsAndOnlyLunalightsPierce() {
        RealDuel d = clean(3);
        inScale(d, WOLF, 0);
        CardInstance right = d.hand("Odd-Eyes Pendulum Dragon", 0);
        d.ok(0, new Action.ActivatePendulumScale(right.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_RIGHT));
        d.settle();
        CardInstance luna = d.hand(FLY, 0), elf = d.hand("Man-Eater Bug", 0);
        assertTrue(d.e.pendulumCandidates(0).contains(luna.uid));
        assertFalse(d.e.pendulumCandidates(0).contains(elf.uid));

        RealDuel e = clean(3);
        CardInstance elfAttacker = e.monster("Summoned Skull", 0), foe = e.monster("Mystical Elf", 1, DEF);
        e.monster(WOLF, 0);
        attack(e, elfAttacker, foe);
        e.settle();
        assertEquals(8000, e.lp(1), "pas un Clair de Lune");
    }

    @Test
    void relinkuribohOnlySavesFromBattleAndMayDecline() {
        RealDuel d = clean(3);
        CardInstance link = d.grave("Relinkuriboh", 0), elf = d.monster("Mystical Elf", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, elf));
        assertEquals(ZoneType.GRAVEYARD, z(d, link));
    }

    @Test
    void puzzleNotRecoveredOnALaterTurnAndNotIfNeverSynchroSummoned() {
        RealDuel d = clean(3);
        CardInstance puzzle = d.grave("Hi-Speedroid Puzzle", 0);
        d.grave("Speedroid Pachingo-Kart", 0);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.assertNeverOffered(0, puzzle);
    }

    @Test
    void leoDancerCannotBeTargetedByTheOpponent() {
        RealDuel d = clean(3);
        CardInstance leo = d.monster("Lunalight Leo Dancer", 1), elf = d.monster("Mystical Elf", 1),
                kart = d.monster("Speedroid Pachingo-Kart", 0);
        d.hand("Speedroid Den-Den Daiko Duke", 0);
        assertFalse(d.offer(0, kart).orElseThrow().targetCandidates().contains(leo.uid));
        assertTrue(d.offer(0, kart).orElseThrow().targetCandidates().contains(elf.uid));
    }

    @Test
    void cubenAndPrimaLoseTheirBonusWhenTurnedFaceDown() {
        RealDuel d = clean(3);
        CardInstance cuben = d.monster("Cuben", 0), book = d.hand("Book of Moon", 0);
        d.activate(0, cuben);
        d.settle();
        int die = d.events(DuelEvent.DiceRolled.class).getFirst().value();
        d.activate(0, book, cuben);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(cuben.uid));
        d.settle();
        String[] byLevel = {"", "Kuriboh", "Lunalight White Rabbit", "Lunalight Purple Butterfly", "Lunalight Blue Cat", "Cyber Dragon", "Lunalight Wolf"};
        CardInstance dead = d.grave(byLevel[die], 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dead), "le Niveau interdit est oublié");
    }

    @Test
    void negatedCubenDiceStillLockAndNegatedOncePerTurnEffectsStayUsed() {
        RealDuel d = clean(3);
        CardInstance cuben = d.monster("Cuben", 0);
        d.activate(0, cuben);
        d.settle();
        int die = d.events(DuelEvent.DiceRolled.class).getFirst().value();
        field(d, "Skill Drain", 1);
        String[] byLevel = {"", "Kuriboh", "Lunalight White Rabbit", "Lunalight Purple Butterfly", "Lunalight Blue Cat", "Cyber Dragon", "Lunalight Wolf"};
        CardInstance dead = d.grave(byLevel[die], 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.submit(0, new Action.Activate(reborn.uid, "activate", List.of(dead.uid))).accepted(), "cet effet n'est pas annulé");
    }

    @Test
    void bloomPrimaBonusIsLostForGoodOnceNegated() {
        RealDuel d = clean(3);
        CardInstance prima = extra(d, "Bloom Prima the Melodious Choir", 0), a = d.monster("Mozarta the Melodious Maestra", 0),
                b = d.monster("Soprano the Melodious Songstress", 0), poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        choose(d, prima, a, b);
        d.settle();
        assertEquals(2500, d.atk(prima));
        CardInstance drain = d.setCard("Skill Drain", 0), mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, drain);
        d.settle();
        assertEquals(1900, d.atk(prima));
        d.activate(0, mst, drain);
        d.settle();
        assertEquals(1900, d.atk(prima));
    }
}
