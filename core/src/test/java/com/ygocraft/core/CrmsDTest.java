package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** CRMS, lot D : un test par carte. */
class CrmsDTest {
    private static int counters(RealDuel d, CardInstance c) { return marks(d, c); }

    static int marks(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals(com.ygocraft.engine.effect.EffectContext.A_COUNTER))
                .mapToInt(m -> m.value()).sum();
    }

    /** 1 Compteur A sur chaque monstre face recto du joueur 1, posé par un Alien Overlord du joueur 0 (qui s'en va ensuite). */
    private static CardInstance overlordMarks(RealDuel d) {
        CardInstance lord = d.monster("Alien Overlord", 0);
        d.activate(0, lord);
        d.settle();
        return lord;
    }

    private static void endTurn(RealDuel d) { d.advanceTo(d.e.state().turnNumber() + 1, Phase.MAIN1); }

    @Test
    void harmonizerNegatesADamageEffectFromHandOnly() {
        RealDuel d = turn(2);
        CardInstance harmonizer = d.hand("Lifeforce Harmonizer", 0), burn = d.hand("Sparks", 1);
        d.activate(1, burn);
        d.activate(0, harmonizer);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, harmonizer));
        assertEquals(ZoneType.GRAVEYARD, zone(d, burn));

        d = turn(2);
        harmonizer = d.hand("Lifeforce Harmonizer", 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        assertFalse(d.canUse(0, harmonizer), "pas de dommages");

        d = turn(1);
        harmonizer = d.hand("Lifeforce Harmonizer", 0);
        d.activate(0, d.hand("Sparks", 0));
        assertFalse(d.canUse(0, harmonizer), "seulement les effets adverses");
    }

    @Test
    void overlordMarksEveryMonsterAndIsUnique() {
        RealDuel d = turn(1);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Sangan", 1);
        CardInstance lord = overlordMarks(d);
        assertEquals(1, counters(d, a));
        assertEquals(1, counters(d, b));
        assertFalse(d.canUse(0, lord), "une fois par tour");
        CardInstance second = d.hand("Alien Overlord", 0), x = d.monster("Beaver Warrior", 0), y = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(second.uid, List.of(x.uid))).accepted(), "1 seul Overlord");
        assertFalse(tryProcedure(d, 0, second, a, b), "1 seul Overlord");
        assertNotNull(y);
    }

    @Test
    void overlordIsSpecialSummonedByRemovingTwoCounters() {
        RealDuel d = turn(1);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Sangan", 1), lord = overlordMarks(d);
        d.e.state().moveCard(lord, ZoneType.GRAVEYARD, 0, -1);
        CardInstance second = d.hand("Alien Overlord", 0);
        assertFalse(tryProcedure(d, 0, second, a), "1 seul compteur sur ce monstre");
        procedure(d, 0, second, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, second));
        assertEquals(0, counters(d, a));
        assertEquals(0, counters(d, b));
    }

    @Test
    void ammoniteRevivesAnAlienUntilTheEndPhase() {
        RealDuel d = turn(1);
        CardInstance ammonite = d.hand("Alien Ammonite", 0), trooper = d.grave("Alien Shocktrooper", 0), big = d.grave("Alien Mother", 0);
        normal(d, 0, ammonite);
        d.toTrigger(ammonite);
        assertFalse(((PendingDecision.PlaceTrigger) d.decision()).trigger().targetCandidates().contains(big.uid), "Niveau 6");
        fire(d, ammonite, trooper);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, trooper));
        endTurn(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, trooper));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ammonite));
    }

    @Test
    void alienKidMarksOpponentSpecialSummonsOnly() {
        RealDuel d = turn(2);
        d.monster("Alien Kid", 0);
        CardInstance dead = d.grave("Summoned Skull", 1), normal = d.hand("Beaver Warrior", 1);
        normal(d, 1, normal);
        d.settle();
        assertEquals(0, counters(d, normal));
        d.activate(1, d.hand("Monster Reborn", 1), dead);
        d.settle();
        assertEquals(1, counters(d, dead));
    }

    @Test
    void zetaGivesATokenWhenAnOpponentMonsterIsBanishedAndReturnsByTributingIt() {
        RealDuel d = turn(1);
        CardInstance zeta = d.grave("Zeta Reticulant", 0), foe = d.monster("Man-Eater Bug", 1, DOWN), mine = d.monster("Man-Eater Bug", 0, DOWN);
        d.activate(0, d.hand("Nobleman of Crossout", 0), foe);
        d.settle();
        CardInstance token = d.onField(0, "Eva Token");
        assertNotNull(token);
        assertEquals(500, d.atk(token));
        d.activate(0, d.hand("Nobleman of Crossout", 0), mine);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Eva Token")).size(), "votre monstre banni : rien");

        CardInstance inHand = d.hand("Zeta Reticulant", 0);
        assertNotNull(zeta);
        procedure(d, 0, inHand, token);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, inHand));
        assertNull(d.onField(0, "Eva Token"));
    }

    @Test
    void planetPollutantVirusDestroysUnmarkedAndMarksSummonsForThreeTurns() {
        RealDuel d = turn(1);
        CardInstance marked = d.monster("Beaver Warrior", 1);
        overlordMarks(d);
        CardInstance unmarked = d.monster("Sangan", 1), down = d.monster("Man-Eater Bug", 1, DOWN);
        CardInstance alien = d.monster("Alien Shocktrooper", 0), virus = d.setCard("Planet Pollutant Virus", 0);
        d.activate(0, virus);
        pick(d, alien);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, unmarked));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, marked));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, down), "face verso");
        for (int t : new int[]{2, 4, 6, 8}) {
            d.advanceTo(t, Phase.MAIN1);
            CardInstance c = d.hand("Beaver Warrior", 1);
            normal(d, 1, c);
            d.settle();
            assertEquals(t <= 6 ? 1 : 0, counters(d, c), "tour " + t);
            d.e.state().moveCard(now(d, c), ZoneType.GRAVEYARD, 1, -1);
        }
    }

    @Test
    void psychicSwordGivesTheLifePointDifferenceUpTo2000() {
        RealDuel d = turn(1);
        CardInstance psy = d.monster("Psychic Commander", 0), other = d.monster("Beaver Warrior", 0), sword = d.hand("Psychic Sword", 0);
        assertFalse(d.offer(0, sword).orElseThrow().targetCandidates().contains(other.uid));
        d.activate(0, sword, psy);
        d.settle();
        assertEquals(1400, d.atk(psy));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Dian Keto the Cure Master", 1));
        d.settle();
        assertEquals(1400 + 1000, d.atk(psy), "9000 contre 8000");
        for (int i = 0; i < 2; i++) {
            d.activate(1, d.hand("Dian Keto the Cure Master", 1));
            d.settle();
        }
        assertEquals(1400 + 2000, d.atk(psy), "écart 3000, plafonné");
        d.advanceTo(3, Phase.MAIN1);
        for (int i = 0; i < 4; i++) {
            d.activate(0, d.hand("Dian Keto the Cure Master", 0));
            d.settle();
        }
        assertEquals(1400, d.atk(psy), "pas de malus quand vous êtes devant");
    }

    @Test
    void powerWellRevivesSmallPsychicsAndBurnsForTheirLevels() {
        RealDuel d = turn(1);
        CardInstance well = d.hand("Telekinetic Power Well", 0), a = d.grave("Krebons", 0), b = d.grave("Mind Master", 0), big = d.grave("Psychic Snail", 0);
        d.activate(0, well);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertFalse(q.candidates().contains(big.uid));
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(8000 - 900, d.lp(0));
    }

    @Test
    void psychicTuningMakesATunerIsLinkedAndBurnsWhenSentToTheGraveyard() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Psychic Tuning", 0), snail = d.grave("Psychic Snail", 0);
        d.activate(0, trap, snail);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, snail));
        CardInstance other = d.monster("Beaver Warrior", 0), synchro = extra(d, "Stardust Dragon", 0);
        assertTrue(d.e.synchroOptions(0).stream().anyMatch(o -> o.extraUid() == synchro.uid), "traité comme Syntoniseur (4 + 4)");
        assertNotNull(other);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), now(d, trap));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, snail), "la carte part : le monstre est détruit");
        assertEquals(8000 - 1600, d.lp(0));

        d = turn(1);
        trap = d.setCard("Psychic Tuning", 0);
        snail = d.grave("Krebons", 0);
        d.activate(0, trap, snail);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap), "le monstre part : la carte est détruite");
        assertEquals(8000 - 800, d.lp(0));
    }

    @Test
    void supernaturalRegenerationCountsPsychicsSentThisTurnInTheEndPhase() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Supernatural Regeneration", 0);
        d.monster("Krebons", 0);
        d.monster("Psychic Snail", 1);
        d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, trap), "seulement en End Phase");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        for (int i = 0; i < 5 && d.e.state().phase() != Phase.END; i++) d.ok(0, new Action.NextPhase());
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(10000, d.lp(0));
    }

    @Test
    void puppetKingAnswersASearchButNotADrawAndDiesAtYourNextEndPhase() {
        RealDuel d = turn(2);
        CardInstance king = d.hand("Puppet King", 0), warrior = d.deck("Celtic Guardian", 1);
        d.activate(1, d.hand("Reinforcement of the Army", 1));
        fire(d, king);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, warrior));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, king));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, king));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, king), "End Phase de votre tour 3");

        d = turn(1);
        d.hand("Puppet King", 0);
        d.advanceTo(2, Phase.MAIN1);                                       // pioche adverse : rien n'est proposé
        assertEquals(0, d.where(0, ZoneType.MONSTER_ZONE, c -> true).size());
    }

    @Test
    void boneCrusherRevivedByAZombieDestroysASpellTrapThenCrumbles() {
        RealDuel d = turn(1);
        CardInstance master = d.monster("Zombie Master", 0), bone = d.grave("Bone Crusher", 0), trap = d.setCard("Trap Hole", 1);
        CardInstance fodder = d.hand("Sangan", 0);
        d.activate(0, master, bone);
        pick(d, fodder);
        fire(d, bone, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        endTurn(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, bone));

        d = turn(1);
        bone = d.grave("Bone Crusher", 0);
        trap = d.setCard("Trap Hole", 1);
        d.activate(0, d.hand("Monster Reborn", 0), bone);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap), "pas par un Zombie");
        endTurn(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, bone));
    }

    @Test
    void totemDragonIsTwoTributesAndReturnsAtStandbyThenBanishes() {
        RealDuel d = turn(1);
        CardInstance totem = d.monster("Totem Dragon", 0), dragon = d.hand("Blue-Eyes White Dragon", 0);
        normal(d, 0, dragon, totem);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.toTrigger(totem);
        fire(d, totem);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, totem));
        assertTrue(now(d, totem).position().isAttack());
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, totem));
    }

    @Test
    void totemDragonStaysWithANonDragonInTheGraveyard() {
        RealDuel d = turn(1);
        CardInstance totem = d.grave("Totem Dragon", 0);
        d.grave("Sangan", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, totem));
        assertFalse(d.submit(0, new Action.NormalSummon(totem.uid, List.of())).accepted());
    }

    @Test
    void royalSwampEelOnlySynchrosWithFish() {
        RealDuel d = turn(1);
        CardInstance eel = d.monster("Royal Swamp Eel", 0), beaver = d.monster("Beaver Warrior", 0), synchro = extra(d, "Stardust Dragon", 0);
        assertFalse(d.e.synchroOptions(0).stream().anyMatch(o -> o.extraUid() == synchro.uid));
        d.e.state().moveCard(beaver, ZoneType.GRAVEYARD, 0, -1);
        d.monster("7 Colored Fish", 0);
        assertTrue(d.e.synchroOptions(0).stream().anyMatch(o -> o.extraUid() == synchro.uid));
        assertNotNull(eel);
    }

    /** Duels au hasard avec les 28 cartes du lot. */
    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Iron Core of Koa'ki Meiru", "Koa'ki Meiru Guardian", "Koa'ki Meiru Valafar", "Koa'ki Meiru Powerhand",
                "Koa'ki Meiru Drago", "Koa'ki Meiru Ice", "Koa'ki Meiru Doom", "Iron Core Immediate Disposal", "Koa'ki Meiru War Arms",
                "Alien Overlord", "Alien Ammonite", "Alien Kid", "Zeta Reticulant", "Alien Dog", "Planet Pollutant Virus",
                "Lifeforce Harmonizer", "Reinforced Human Psychic Borg", "Psychic Sword", "Telekinetic Power Well", "Psychic Tuning",
                "Supernatural Regeneration", "Psychic Path", "Master Gig", "Moja", "Puppet King", "Bone Crusher", "Totem Dragon",
                "Royal Swamp Eel", "Zombie Master", "Sparks", "Nobleman of Crossout", "Monster Reborn", "Dark Hole", "Krebons",
                "Alien Shocktrooper", "Axe Raider", "Sangan", "Kagemusha of the Blue Flame", "Marshmallon", "Reinforcement of the Army"};
        for (int seed = 0; seed < 4; seed++) {
            int s = seed;
            FocusFuzzTest.run(60, 910_000 + s * 1000, rng -> {
                java.util.List<Long> ids = new java.util.ArrayList<>();
                while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
                return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of(RealDuel.card("Stardust Dragon").id(),
                        RealDuel.card("Thought Ruler Archfiend").id()));
            });
        }
    }
}
