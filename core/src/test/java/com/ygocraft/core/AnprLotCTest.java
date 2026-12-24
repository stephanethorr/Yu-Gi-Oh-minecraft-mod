package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** AnPr, lot C (32 cartes) : un test de comportement au moins par carte. */
class AnprLotCTest {
    private static final String BEAVER = "Beaver Warrior";     // 1200/1500, Bête-Guerrier, Normal, Niveau 4

    private static void flip(RealDuel d, CardInstance c) { d.ok(d.e.state().turnPlayer(), new Action.FlipSummon(c.uid)); }

    private static boolean tryAttack(RealDuel d, CardInstance a, CardInstance t) {
        return d.submit(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    private static int tokens(RealDuel d, int p, String name) {
        return (int) d.e.state().player(p).monsters().stream().filter(c -> c.data.name().equals(name)).count();
    }

    // ------------------------------------------------------------------ Vers

    @Test
    void wormApocalypseFlipDestroysASpellOrTrap() {
        RealDuel d = turn(3);
        CardInstance worm = d.monster("Worm Apocalypse", 0, DOWN), trap = d.setCard("Jar of Greed", 1);
        flip(d, worm);
        fire(d, worm, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void wormBarsesPutsADefenseMonsterInAttackOnNormalSummonOnly() {
        RealDuel d = turn(3);
        CardInstance barses = d.hand("Worm Barses", 0), wall = d.monster(BEAVER, 1, DOWN), other = d.monster(BEAVER, 1, DEF);
        normal(d, 0, barses);
        fire(d, barses, wall);
        d.settle();
        assertEquals(ATK, now(d, wall).position());
        assertEquals(DEF, now(d, other).position());
    }

    @Test
    void wormCartarosSearchesOnlyLowLevelWormReptiles() {
        RealDuel d = turn(3);
        CardInstance cartaros = d.monster("Worm Cartaros", 0, DOWN);
        onDeck(d, "Worm Erokin", 0);                      // Niveau 6
        onDeck(d, "Warm Worm", 0);                        // Insecte
        onDeck(d, "Worm Barses", 0);
        flip(d, cartaros);
        d.settle();
        assertEquals(List.of("Worm Barses"), d.e.state().player(0).hand().stream().map(c -> c.data.name())
                .filter(n -> n.contains("Worm")).toList());
    }

    @Test
    void wormDimiklesGains300OnFlip() {
        RealDuel d = turn(3);
        CardInstance dimikles = d.monster("Worm Dimikles", 0, DOWN);
        flip(d, dimikles);
        d.settle();
        assertEquals(2000, d.atk(dimikles));
        assertEquals(1700, d.e.effectiveDef(now(d, dimikles)));
    }

    @Test
    void wormErokinCannotBeSpecialSummonedAndTurnsAWormFaceDownOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance erokin = d.monster("Worm Erokin", 0), dimikles = d.monster("Worm Dimikles", 0), foe = d.monster("Worm Barses", 1);
        d.activate(0, erokin, dimikles);
        d.settle();
        assertEquals(DOWN, now(d, dimikles).position());
        assertFalse(d.canUse(0, erokin), "une fois par tour");
        CardInstance dead = d.grave("Worm Erokin", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(dead.uid)).orElse(false));
        assertEquals(ATK, foe.position());
    }

    @Test
    void warmWormMillsThreeWhenDestroyedByBattleOrEffect() {
        RealDuel d = turn(3);
        d.monster("Warm Worm", 1);
        CardInstance beaver = d.monster(BEAVER, 0);
        attack(d, beaver, d.onField(1, "Warm Worm"));
        d.settle();
        assertEquals(1, d.graveSize(1), "le Ver");
        assertEquals(3, d.graveSize(0), "3 cartes du Deck de l'adversaire du Ver");
    }

    @Test
    void warmWormMillsTheOpponentOfItsControllerWhenDestroyedByAnEffect() {
        RealDuel d = turn(3);
        d.monster("Warm Worm", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(3, d.graveSize(1));
    }

    @Test
    void wormBaitMakesTwoTokensAndForbidsLevel3And4ThisTurn() {
        RealDuel d = turn(3);
        d.monster("Gokipon", 0);
        CardInstance bait = d.hand("Worm Bait", 0), beaver = d.hand(BEAVER, 0), weak = d.hand("Worm Apocalypse", 0);
        d.activate(0, bait);
        d.settle();
        assertEquals(2, tokens(d, 0, "Worm Token"));
        assertFalse(tryNormal(d, 0, beaver), "Niveau 4 interdit");
        normal(d, 0, weak);                               // Niveau 1 permis
    }

    @Test
    void wormBaitNeedsAnInsectAndNoLevel3Or4SummonedBefore() {
        RealDuel d = turn(3);
        CardInstance bait = d.hand("Worm Bait", 0);
        assertFalse(d.canUse(0, bait), "sans Insecte");
        d.monster("Gokipon", 0);
        assertTrue(d.canUse(0, bait));
        normal(d, 0, d.hand(BEAVER, 0));
        d.settle();
        assertFalse(d.canUse(0, bait), "un Niveau 4 a déjà été Invoqué ce tour");
    }

    // ------------------------------------------------------------------ Reptilia

    @Test
    void gorgonPetrifiesTheMonsterItAttacked() {
        RealDuel d = turn(3);
        CardInstance gorgon = d.monster("Reptilianne Gorgon", 0), wall = d.monster("Big Shield Gardna", 1, ATK);
        CardInstance big = d.monster("Gemini Elf", 1);
        attack(d, gorgon, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gorgon), "détruite en attaquant plus fort, l'effet s'applique quand même");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        assertEquals(0, d.atk(big));
        assertEquals(100, d.atk(wall), "seul l'attaqué");
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.ChangePosition(big.uid)).accepted());
        assertEquals(0, d.atk(big), "durable");
    }

    @Test
    void gorgonSurvivingAlsoPetrifiesADefender() {
        RealDuel d = turn(3);
        CardInstance gorgon = d.monster("Reptilianne Gorgon", 0), wall = d.monster("Big Shield Gardna", 1, DEF);
        attack(d, gorgon, wall);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gorgon));
        assertEquals(0, d.atk(wall));
    }

    @Test
    void gorgonDoesNothingWhenItIsAttacked() {
        RealDuel d = turn(2);
        CardInstance gorgon = d.monster("Reptilianne Gorgon", 0, DEF), beaver = d.monster(BEAVER, 1);
        attack(d, beaver, gorgon);
        d.settle();
        assertEquals(1200, d.atk(beaver));
    }

    @Test
    void medusaSendsACardAndPetrifiesAndTheZeroIsLostWhenFlippedFaceDown() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance medusa = d.monster("Reptilianne Medusa", 0), big = d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, medusa), "rien à envoyer");
        CardInstance cost = d.hand(BEAVER, 0);
        d.activate(0, medusa, big);
        pick(d, cost);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(0, d.atk(big));
        CardInstance axe = d.hand("Axe of Despair", 0);
        d.activate(0, axe, big);
        d.settle();
        assertEquals(1000, d.atk(big), "les bonus suivants s'ajoutent à 0");
    }

    @Test
    void scyllaRevivesTheZeroAtkMonsterItDestroysWithEffectsNegated() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance scylla = d.monster("Reptilianne Scylla", 0), medusa = d.monster("Reptilianne Medusa", 0);
        CardInstance prey = d.monster("Sunlight Unicorn", 1), cost = d.hand(BEAVER, 0);
        d.activate(0, medusa, prey);
        pick(d, cost);
        d.settle();
        attack(d, scylla, prey);
        fire(d, scylla);
        d.settle();
        CardInstance mine = now(d, prey);
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone());
        assertEquals(0, mine.controller());
        assertEquals(DEF, mine.position());
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.canUse(0, mine), "effets annulés");
    }

    @Test
    void scyllaDoesNothingAgainstAMonsterWithAtk() {
        RealDuel d = turn(3);
        CardInstance scylla = d.monster("Reptilianne Scylla", 0), beaver = d.monster(BEAVER, 1);
        attack(d, scylla, beaver);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
    }

    @Test
    void viperTakesAZeroAtkMonsterOnNormalSummon() {
        RealDuel d = turn(3);
        CardInstance viper = d.hand("Reptilianne Viper", 0), prey = d.monster("Reptilianne Viper", 1), beaver = d.monster(BEAVER, 1);
        normal(d, 0, viper);
        fire(d, viper, prey);
        d.settle();
        assertEquals(0, now(d, prey).controller());
        assertEquals(1, now(d, beaver).controller());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(0, now(d, prey).controller(), "contrôle durable");
    }

    @Test
    void hydraDestroysZeroAtkMonstersAndDraws() {
        RealDuel d = turn(3);
        CardInstance tuner = d.monster("Reptilianne Viper", 0), other = d.monster(BEAVER, 0);
        CardInstance a = d.monster("Reptilianne Viper", 1), b = d.monster("Reptilianne Viper", 1), safe = d.monster(BEAVER, 1);
        CardInstance hidden = d.monster("Reptilianne Viper", 1, DOWN);
        CardInstance hydra = extra(d, "Reptilianne Hydra", 0);
        int hand = d.handSize(0);
        SynchroTest.synchro(d, hydra, tuner, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hydra));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, safe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hidden), "face verso épargnée");
        assertEquals(hand + 2, d.handSize(0));
    }

    @Test
    void reptilianneSpawnBanishesAReptilianneForTwoTokens() {
        RealDuel d = turn(3);
        CardInstance spawn = d.hand("Reptilianne Spawn", 0);
        assertFalse(d.canUse(0, spawn), "rien à bannir");
        CardInstance dead = d.grave("Reptilianne Medusa", 0);
        d.activate(0, spawn);
        pick(d, dead);
        option(d, 1);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dead));
        assertEquals(2, tokens(d, 0, "Reptilianne Token"));
    }

    @Test
    void reptiliannePoisonTurnsADefenderToAttackWithZeroAtk() {
        RealDuel d = turn(3);
        CardInstance poison = d.hand("Reptilianne Poison", 0), wall = d.monster("Big Shield Gardna", 1, DEF);
        assertFalse(d.canUse(0, poison), "sans Reptilianne");
        d.monster("Reptilianne Gorgon", 0);
        d.activate(0, poison, wall);
        d.settle();
        assertEquals(ATK, now(d, wall).position());
        assertEquals(0, d.atk(wall));
    }

    // ------------------------------------------------------------------ autres monstres

    private static void lightBonus(String name, int printed, int bonus) {
        RealDuel d = turn(3);
        CardInstance ally = d.monster(name, 0), light = d.monster("Blue-Eyes White Dragon", 1, ATK);
        assertEquals(printed, d.atk(ally), "hors Damage Step");
        int lp = d.lp(0);
        attack(d, ally, light);
        d.settle();
        assertEquals(lp - (3000 - printed - bonus), d.lp(0));
    }

    @Test
    void garadholgGains200AgainstLight() { lightBonus("Ally of Justice Garadholg", 1600, 200); }

    @Test
    void rudraGains700AgainstLight() { lightBonus("Ally of Justice Rudra", 1900, 700); }

    @Test
    void redLotusNeedsExactlyThreeNormalMonstersAndRevivesALowOne() {
        RealDuel d = turn(3);
        CardInstance knight = d.hand("Knight of the Red Lotus", 0);
        CardInstance a = d.grave(BEAVER, 0), b = d.grave(BEAVER, 0);
        assertFalse(tryProcedure(d, 0, knight), "deux seulement");
        CardInstance c = d.grave("Gemini Elf", 0);
        CardInstance four = d.grave(BEAVER, 0);
        assertFalse(tryProcedure(d, 0, knight), "quatre");
        d.e.state().moveCard(four, ZoneType.BANISHED, 0, -1);
        procedure(d, 0, knight, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        d.activate(0, knight, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertFalse(d.canUse(0, knight), "une fois par tour");
    }

    @Test
    void iceQueenCannotBeRevivedAndRecoversASpellWithThreeSpellcasters() {
        RealDuel d = turn(3);
        CardInstance queen = d.monster("Ice Queen", 0), spell = d.grave("Axe of Despair", 0);
        d.grave("Gemini Elf", 0);
        d.grave("Gemini Elf", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, queen, spell);                            // la Reine compte comme 3e Magicien
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, spell));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(x -> x.targetCandidates().contains(queen.uid)).orElse(false));
    }

    @Test
    void iceQueenDoesNothingWithTwoSpellcasters() {
        RealDuel d = turn(3);
        d.monster("Ice Queen", 0);
        CardInstance spell = d.grave("Axe of Despair", 0);
        d.grave("Gemini Elf", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
    }

    @Test
    void barbarosUrBanishesAMachineAndABeastWarriorFromAnywhereAndDealsNoBattleDamage() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance ur = d.hand("Beast Machine King Barbaros Ür", 0), machine = d.grave("Ancient Gear", 0);
        assertFalse(tryProcedure(d, 0, ur), "pas de Bête-Guerrier");
        CardInstance warrior = d.monster(BEAVER, 0);
        procedure(d, 0, ur, machine, warrior);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ur));
        assertEquals(ZoneType.BANISHED, zone(d, machine));
        assertEquals(ZoneType.BANISHED, zone(d, warrior));
        CardInstance foe = d.monster(BEAVER, 1);
        int lp = d.lp(1);
        attack(d, ur, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(lp, d.lp(1));
    }

    @Test
    void barbarosUrBanishesFromTheHandAndDealsNoDamageWhenAttacked() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        CardInstance ur = d.monster("Beast Machine King Barbaros Ür", 0, ATK), foe = d.monster(BEAVER, 1);
        int lp = d.lp(1);
        attack(d, foe, ur);
        d.settle();
        assertEquals(lp, d.lp(1));
    }

    @Test
    void kuribonCancelsDamageHealsTheOpponentAndReturns() {
        RealDuel d = turn(3);
        CardInstance beaver = d.monster(BEAVER, 0), kuribon = d.monster("Kuribon", 1);
        int mine = d.lp(1), theirs = d.lp(0);
        attack(d, beaver, kuribon);
        d.untilOffered(1, kuribon);
        d.activate(1, kuribon);
        d.settle();
        assertEquals(mine, d.lp(1));
        assertEquals(theirs + 1200, d.lp(0));
        assertEquals(ZoneType.HAND, zone(d, kuribon));
    }

    @Test
    void victoriaRevivesAnOpposingDragonAndShieldsOtherFairies() {
        RealDuel d = turn(2);
        CardInstance victoria = d.monster("Victoria", 1), fairy = d.monster("Silpheed", 1), attacker = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance dragon = d.grave("Blue-Eyes White Dragon", 0);
        d.toBattle(3);
        assertFalse(tryAttack(d, attacker, fairy));
        assertFalse(tryAttack(d, attacker, null));
        assertTrue(tryAttack(d, attacker, victoria));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance again = d.monster("Victoria", 1);
        d.activate(1, again, dragon);
        d.settle();
        assertEquals(1, now(d, dragon).controller());
        assertFalse(d.canUse(1, again), "une fois par tour");
    }

    @Test
    void motherSpiderSendsTwoFaceUpDefendersWithOnlyInsectsInTheGraveyard() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance mother = d.hand("Mother Spider", 0);
        CardInstance a = d.monster(BEAVER, 1, DEF), b = d.monster(BEAVER, 1, DEF), down = d.monster(BEAVER, 1, DOWN);
        assertFalse(tryProcedure(d, 0, mother), "Cimetière vide");
        d.grave("Gokipon", 0);
        CardInstance intruder = d.grave(BEAVER, 0);
        assertFalse(tryProcedure(d, 0, mother), "un non-Insecte");
        d.e.state().moveCard(intruder, ZoneType.BANISHED, 0, -1);
        procedure(d, 0, mother, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mother));
        assertEquals(0, now(d, mother).controller());
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, down));
    }

    @Test
    void catoblepasDestroysSpecialSummonedMonstersByBanishingAQuestionMarkMonster() {
        RealDuel d = turn(2);
        d.monster("Catoblepas and the Witch of Fate", 0);
        CardInstance cato = d.onField(0, "Catoblepas and the Witch of Fate");
        CardInstance fodder = d.grave("Megarock Dragon", 0), back = d.grave(BEAVER, 1);
        d.activate(1, d.hand("Monster Reborn", 1), back);
        fire(d, cato);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, fodder));
        assertEquals(ZoneType.GRAVEYARD, zone(d, back));
    }

    @Test
    void catoblepasIgnoresYourOwnSpecialSummons() {
        RealDuel d = turn(3);
        d.monster("Catoblepas and the Witch of Fate", 0);
        d.grave("Megarock Dragon", 0);
        CardInstance back = d.grave(BEAVER, 0);
        d.activate(0, d.hand("Monster Reborn", 0), back);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, back));
    }

    @Test
    void medusaFizzlesWhenItsTargetLeavesBeforeResolution() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance medusa = d.monster("Reptilianne Medusa", 0), prey = d.monster(BEAVER, 1), cost = d.hand(BEAVER, 0);
        CardInstance typhoon = d.setCard("Compulsory Evacuation Device", 1);
        d.activate(0, medusa, prey);
        pick(d, cost);
        d.activate(1, typhoon, prey);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, prey));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost), "le coût reste payé");
    }

    @Test
    void spyderSpiderRevivesAnInsectAfterDestroyingADefender() {
        RealDuel d = turn(3);
        CardInstance spyder = d.monster("Spyder Spider", 0), wall = d.monster("Worm Apocalypse", 1, DEF);
        CardInstance bug = d.grave("Gokipon", 0);
        attack(d, spyder, wall);
        fire(d, spyder, bug);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bug));
    }

    @Test
    void spyderSpiderIgnoresAnAttackPositionVictim() {
        RealDuel d = turn(3);
        CardInstance spyder = d.monster("Spyder Spider", 0), prey = d.monster("Worm Apocalypse", 1);
        CardInstance bug = d.grave("Gokipon", 0);
        attack(d, spyder, prey);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bug));
    }

    @Test
    void sunlightUnicornAddsAnEquipOrBottomsTheCard() {
        RealDuel d = turn(3);
        CardInstance unicorn = d.monster("Sunlight Unicorn", 0);
        var deck = d.e.state().player(0).deck();
        var topName = deck.getFirst().data.name();
        d.activate(0, unicorn);
        d.settle();
        assertEquals(topName, d.e.state().player(0).deck().getLast().data.name());
        assertFalse(d.canUse(0, unicorn), "une fois par tour");
    }

    @Test
    void sunlightUnicornAddsTheEquipOnTop() {
        RealDuel d = turn(3);
        CardInstance unicorn = d.monster("Sunlight Unicorn", 0);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        CardInstance axe = onDeck(d, "Axe of Despair", 0);
        d.activate(0, unicorn);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, axe));
    }

    @Test
    void viceDragonIsHalvedOnlyWhenSpecialSummonedByItself() {
        RealDuel d = turn(3);
        CardInstance vice = d.hand("Vice Dragon", 0);
        assertFalse(tryProcedure(d, 0, vice), "l'adversaire n'a rien");
        d.monster(BEAVER, 1);
        CardInstance mine = d.monster(BEAVER, 0);
        assertFalse(tryProcedure(d, 0, vice), "vous contrôlez un monstre");
        d.e.state().moveCard(mine, ZoneType.GRAVEYARD, 0, -1);
        procedure(d, 0, vice);
        d.settle();
        assertEquals(1000, d.atk(vice));
        assertEquals(1200, d.e.effectiveDef(now(d, vice)));
    }

    @Test
    void viceDragonNormalSummonKeepsItsStats() {
        RealDuel d = turn(3);
        CardInstance vice = d.hand("Vice Dragon", 0), tribute = d.monster(BEAVER, 0);
        normal(d, 0, vice, tribute);
        d.settle();
        assertEquals(2000, d.atk(vice));
    }

    @Test
    void psychicEmperorHealsPerPsychicInTheGraveyard() {
        RealDuel d = turn(3);
        d.grave("Krebons", 0);
        d.grave("Mind Master", 0);
        d.grave(BEAVER, 0);
        CardInstance emperor = d.hand("Psychic Emperor", 0), tribute = d.monster(BEAVER, 0);
        int lp = d.lp(0);
        normal(d, 0, emperor, tribute);
        d.settle();
        assertEquals(lp + 1000, d.lp(0));
        CardInstance second = d.grave("Psychic Emperor", 0);
        d.activate(0, d.hand("Monster Reborn", 0), second);
        d.settle();
        assertEquals(lp + 2000, d.lp(0), "Invocation Spéciale aussi");
    }

    // ------------------------------------------------------------------ Magies et Pièges

    @Test
    void pixieRingProtectsTheWeakestWithTwoAttackers() {
        RealDuel d = turn(2);
        CardInstance ring = d.setCard("Pixie Ring", 0);
        ring.setFaceUp(true);
        CardInstance weak = d.monster("Worm Apocalypse", 0), strong = d.monster(BEAVER, 0), foe = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        assertFalse(tryAttack(d, foe, weak));
        assertTrue(tryAttack(d, foe, strong));
    }

    @Test
    void pixieRingNeedsTwoAttackPositionMonsters() {
        RealDuel d = turn(2);
        d.setCard("Pixie Ring", 0).setFaceUp(true);
        CardInstance weak = d.monster("Worm Apocalypse", 0), strong = d.monster(BEAVER, 0, DEF), foe = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        assertTrue(tryAttack(d, foe, weak));
    }

    @Test
    void coreCompressionRevealsTheCoreDiscardsAKoakiAndDrawsTwo() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance compression = d.hand("Core Compression", 0), beetle = d.hand("Koa'ki Meiru Beetle", 0);
        assertFalse(d.canUse(0, compression), "sans Noyau");
        CardInstance core = d.hand("Iron Core of Koa'ki Meiru", 0);
        d.activate(0, compression);
        pick(d, beetle);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beetle));
        assertEquals(ZoneType.HAND, zone(d, core), "seulement révélé");
        assertEquals(3, d.handSize(0));
    }

    @Test
    void solidarityBoostsTheOnlyTypeInTheGraveyard() {
        RealDuel d = turn(3);
        d.setCard("Solidarity", 0).setFaceUp(true);
        CardInstance warrior = d.monster(BEAVER, 0), elf = d.monster("Gemini Elf", 0), foe = d.monster(BEAVER, 1);
        assertEquals(1200, d.atk(warrior), "Cimetière vide");
        d.grave(BEAVER, 0);
        assertEquals(2000, d.atk(warrior));
        assertEquals(1900, d.atk(elf));
        assertEquals(1200, d.atk(foe));
        d.grave("Gemini Elf", 0);
        assertEquals(1200, d.atk(warrior), "deux Types");
    }

    @Test
    void synchroBarrierStopsAllDamageUntilTheNextEndPhase() {
        RealDuel d = turn(3);
        CardInstance barrier = d.setCard("Synchro Barrier", 0);
        assertFalse(d.canUse(0, barrier), "pas de Synchro");
        CardInstance dragon = d.monster("Stardust Dragon", 0);
        d.activate(0, barrier);
        pick(d, dragon);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        int lp = d.lp(0);
        CardInstance foe = d.monster(BEAVER, 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, null);
        d.settle();
        assertEquals(lp, d.lp(0), "tour suivant compris");
        d.advanceTo(6, Phase.MAIN1);
        attack(d, foe, null);
        d.settle();
        assertEquals(lp - 1200, d.lp(0), "fini");
    }

    @Test
    void morayOfGreedShufflesTwoWaterAndDrawsThree() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance moray = d.hand("Moray of Greed", 0);
        d.hand("Neo Aqua Madoor", 0);
        assertFalse(d.canUse(0, moray), "un seul monstre EAU");
        d.hand("Amazon of the Seas", 0);
        d.activate(0, moray);
        d.settle();
        assertEquals(3, d.handSize(0));
    }

    // ------------------------------------------------------------------ fuzz

    @Test
    void botsPlayTheLot() {
        String[] cards = {"Worm Apocalypse", "Worm Barses", "Worm Cartaros", "Worm Dimikles", "Worm Erokin", "Warm Worm", "Worm Bait",
                "Reptilianne Gorgon", "Reptilianne Medusa", "Reptilianne Scylla", "Reptilianne Viper", "Reptilianne Spawn",
                "Reptilianne Poison", "Ally of Justice Garadholg", "Ally of Justice Rudra", "Knight of the Red Lotus", "Ice Queen",
                "Beast Machine King Barbaros Ür", "Kuribon", "Victoria", "Mother Spider", "Catoblepas and the Witch of Fate",
                "Spyder Spider", "Sunlight Unicorn", "Vice Dragon", "Psychic Emperor", "Pixie Ring", "Core Compression", "Solidarity",
                "Synchro Barrier", "Moray of Greed"};
        String[] fillers = {BEAVER, "Gemini Elf", "Gokipon", "Monster Reborn", "Dark Hole", "Iron Core of Koa'ki Meiru",
                "Koa'ki Meiru Beetle", "Ancient Gear", "Axe of Despair", "Neo Aqua Madoor", "Megarock Dragon", "Stardust Dragon",
                "Blue-Eyes White Dragon", "Silpheed", "Krebons"};
        List<Long> extra = List.of(RealDuel.card("Reptilianne Hydra").id(), RealDuel.card("Reptilianne Hydra").id(),
                RealDuel.card("Stardust Dragon").id());
        FocusFuzzTest.run(220, 3_200_001, (SplittableRandom rng) -> {
            java.util.List<Long> deck = new java.util.ArrayList<>();
            for (int i = 0; i < 40; i++) {
                String name = i < 28 ? cards[rng.nextInt(cards.length)] : fillers[rng.nextInt(fillers.length)];
                if (name.equals("Stardust Dragon")) name = BEAVER;
                deck.add(RealDuel.card(name).id());
            }
            return new com.ygocraft.engine.DuelDeck(deck, extra);
        });
    }
}
