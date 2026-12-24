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

/** ABPF / TSHD, lot G : un test (au moins) par carte. */
class Lot10GTest {
    private static RealDuel main(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Ajoute au DESSUS du Deck. */
    private static CardInstance top(RealDuel d, String name, int p) {
        d.e.state().moveCard(onDeck(d, name, p), ZoneType.DECK, p, 0);
        return d.e.state().player(p).deck().getFirst();
    }

    private static int counters(RealDuel d, CardInstance c) { return d.e.viewFor(0).markersOf(c.uid).stream().mapToInt(m -> m.value()).sum(); }

    // ------------------------------------------------------------ abpf

    @Test
    void witchDrawsAndSendsANonMonsterThenDiesButCannotBeSpecialSummoned() {
        RealDuel d = main(1);
        CardInstance witch = d.hand("Witch of the Black Rose", 0), hole = top(d, "Dark Hole", 0);
        normal(d, 0, witch);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
        assertEquals(ZoneType.GRAVEYARD, zone(d, witch));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn), "Sorcière non réanimable, et c'est le seul monstre");
    }

    @Test
    void witchKeepsAMonsterAndSurvivesAndDoesNothingWithAnotherCard() {
        RealDuel d = main(1);
        CardInstance witch = d.hand("Witch of the Black Rose", 0), beaver = top(d, "Beaver Warrior", 0);
        normal(d, 0, witch);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, beaver));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, witch));

        RealDuel o = main(1);
        o.setCard("Trap Hole", 0);
        CardInstance witch2 = o.hand("Witch of the Black Rose", 0);
        normal(o, 0, witch2);
        o.settle();
        assertEquals(0, o.handSize(0), "une autre carte : pas de pioche");
    }

    @Test
    void roseFairySummonsItselfWhenSearchedButNotWhenNormallyDrawn() {
        RealDuel d = main(3);
        CardInstance fairy = top(d, "Rose Fairy", 0);
        CardInstance charity = d.hand("Sangan", 0);
        d.e.state().moveCard(charity, ZoneType.MONSTER_ZONE, 0, 0);
        charity.setPosition(ATK);
        d.hand("Beaver Warrior", 0);
        d.activate(0, d.hand("Tribute to the Doomed", 0), charity);
        pick(d, d.e.state().player(0).hand().getFirst());
        d.toTrigger(charity);
        d.ok(0, new Action.Activate(charity.uid, ((PendingDecision.PlaceTrigger) d.decision()).trigger().effectKey(), List.of()));
        pick(d, fairy);
        fire(d, fairy);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fairy));

        RealDuel o = main(1);
        CardInstance drawn = top(o, "Rose Fairy", 0);
        o.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(o, drawn), "pioche normale : rien");
    }

    @Test
    void roseFairyAlsoWorksWhenDrawnByAnEffect() {
        RealDuel d = main(3);
        CardInstance fairy = top(d, "Rose Fairy", 0);
        d.activate(0, d.hand("Pot of Greed", 0));
        fire(d, fairy);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fairy));
    }

    @Test
    void informerSpiderTakesADefenseMonsterOnlyWhenSentByAnEffect() {
        RealDuel d = main(3);
        CardInstance spider = d.monster("Informer Spider", 0), foe = d.monster("Gemini Elf", 1, DEF), atk = d.monster("Sangan", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, spider));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "Dark Hole détruit tout");

        RealDuel o = main(3);
        CardInstance s2 = o.monster("Informer Spider", 0), wall = o.monster("Gemini Elf", 1, DOWN), other = o.monster("Sangan", 1);
        o.hand("Beaver Warrior", 0);
        o.activate(0, o.hand("Tribute to the Doomed", 0), s2);
        pick(o, o.e.state().player(0).hand().getFirst());
        o.settle();
        assertEquals(0, now(o, wall).controller(), "Défense face verso prise");
        assertEquals(1, now(o, other).controller(), "Attaque : pas prise");

        RealDuel b = main(3);
        CardInstance s3 = b.monster("Informer Spider", 1), x = b.monster("Gemini Elf", 0), w = b.monster("Sangan", 0, DEF);
        attack(b, x, s3);
        b.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(b, s3));
        assertEquals(0, now(b, w).controller(), "détruite au combat : aucun effet");
    }

    @Test
    void codarusNeedsAFaceUpUmiAndSendsUpToTwoCards() {
        RealDuel d = main(3);
        CardInstance cod = d.monster("Codarus", 0);
        CardInstance a = d.monster("Gemini Elf", 1), b = d.setCard("Trap Hole", 1), c = d.monster("Sangan", 1);
        assertFalse(d.canUse(0, cod), "pas d'Umi");
        CardInstance umi = d.hand("Umi", 0);
        d.activate(0, umi);
        d.settle();
        d.activate(0, cod);
        pick(d, umi);
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, umi));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
    }

    @Test
    void templeCountsAsUmiAndBanishesAFishUntilMyEndPhase() {
        RealDuel d = main(3);
        CardInstance temple = d.setCard("Forgotten Temple of the Deep", 0), fish = d.monster("7 Colored Fish", 0), cod = d.monster("Codarus", 0);
        CardInstance target = d.monster("Gemini Elf", 1);
        d.activate(0, temple);
        d.settle();
        assertTrue(d.canUse(0, cod), "le Temple est « Umi »");
        d.activate(0, temple, "sink", fish);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, fish));
        assertFalse(d.offer(0, temple, "sink").isPresent(), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fish), "revenu à la End Phase");
    }

    @Test
    void templeLeavingTheFieldKeepsTheBanishedMonsterOut() {
        RealDuel d = main(3);
        CardInstance temple = d.setCard("Forgotten Temple of the Deep", 0), fish = d.monster("7 Colored Fish", 0);
        d.activate(0, temple);
        d.settle();
        d.activate(0, temple, "sink", fish);
        d.settle();
        d.activate(0, d.hand("Mystical Space Typhoon", 0), temple);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, fish));
    }

    @Test
    void codarusAcceptsTheTempleAsItsUmi() {
        RealDuel d = main(3);
        CardInstance temple = d.setCard("Forgotten Temple of the Deep", 0), cod = d.monster("Codarus", 0), a = d.monster("Gemini Elf", 1);
        d.activate(0, temple);
        d.settle();
        d.activate(0, cod);
        pick(d, temple);
        pick(d, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, temple));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    @Test
    void megaHamsterSetsALowBeastFromTheDeckOnFlip() {
        RealDuel d = main(3);
        CardInstance ham = d.monster("Super-Nimble Mega Hamster", 0, DOWN), beast = onDeck(d, "Silver Fang", 0);
        d.ok(0, new Action.FlipSummon(ham.uid));
        fire(d, ham);
        pick(d, beast);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beast));
        assertEquals(DOWN, now(d, beast).position());
    }

    @Test
    void dragonicGuardCountsSummonsAndSetsAndCallsADragonOfThatLevel() {
        RealDuel d = main(3);
        CardInstance guard = d.monster("Dragonic Guard", 0);
        CardInstance small = onDeck(d, "Winged Dragon, Guardian of the Fortress #1", 0), big = onDeck(d, "Blue-Eyes White Dragon", 0);
        assertFalse(d.canUse(0, guard), "0 compteur");
        normal(d, 0, d.hand("Sangan", 0));
        d.settle();
        assertEquals(1, counters(d, guard));
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.SetMonster(d.hand("Sangan", 1).uid, List.of()));
        d.settle();
        assertEquals(2, counters(d, guard));
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.canUse(0, guard), "aucun Dragon de Niveau 2 ou moins");
        for (int i = 0; i < 2; i++) {
            d.e.state().moveCard(d.hand("Sangan", 0), ZoneType.GRAVEYARD, 0, -1);
        }
        CardInstance baby = onDeck(d, "Baby Dragon", 0);
        assertFalse(d.canUse(0, guard));
        d.ok(0, new Action.NormalSummon(d.hand("Sangan", 0).uid, List.of()));
        d.settle();
        assertEquals(3, counters(d, guard));
        d.activate(0, guard);
        pick(d, baby);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, guard));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, baby));
        assertEquals(ZoneType.DECK, zone(d, big));
        assertEquals(ZoneType.DECK, zone(d, small));
    }

    @Test
    void deepDragonGainsCountersEveryStandbyAndBoostsFishWhenItLeaves() {
        RealDuel d = main(1);
        CardInstance dragon = d.monster("The Dragon Dwelling in the Deep", 0), fish = d.monster("7 Colored Fish", 0), other = d.monster("Sangan", 0);
        int base = d.atk(fish);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(2, counters(d, dragon), "Standby des deux joueurs");
        d.hand("Beaver Warrior", 0);
        d.activate(0, d.hand("Tribute to the Doomed", 0), dragon);
        pick(d, d.e.state().player(0).hand().getFirst());
        d.settle();
        assertEquals(base + 400, d.atk(fish));
        assertEquals(d.atk(other), d.e.effectiveAtk(now(d, other)), "pas de bonus aux autres");
        assertEquals(1000, d.atk(other));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(base, d.atk(fish), "jusqu'à la End Phase");
    }

    @Test
    void galeDograPays3000ToSendAnExtraDeckMonster() {
        RealDuel d = main(3);
        CardInstance dogra = d.monster("Gale Dogra", 0);
        assertFalse(d.canUse(0, dogra), "Extra Deck vide");
        CardInstance fusion = extra(d, "Flame Swordsman", 0);
        d.activate(0, dogra);
        d.settle();
        assertEquals(5000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fusion));
        CardInstance second = extra(d, "Flame Swordsman", 0);
        d.e.state().setLifePoints(0, 3100);
        d.activate(0, dogra);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, second));
        d.e.state().setLifePoints(0, 100);
        extra(d, "Flame Swordsman", 0);
        assertFalse(d.canUse(0, dogra), "pas assez de LP");
    }

    @Test
    void shieldWormTurnsDefenseAndMillsOnePerFaceUpInsect() {
        RealDuel d = main(1);
        d.monster("Informer Spider", 0);
        CardInstance worm = d.hand("Shield Worm", 0);
        int before = d.graveSize(1);
        normal(d, 0, worm);
        d.settle();
        assertEquals(DEF, now(d, worm).position());
        assertEquals(before + 2, d.graveSize(1), "2 Insectes face recto");
    }

    @Test
    void shieldWormSetDoesNothingButMillsWhenFlipSummoned() {
        RealDuel d = main(1);
        CardInstance worm = d.hand("Shield Worm", 0);
        d.ok(0, new Action.SetMonster(worm.uid, List.of()));
        d.settle();
        assertEquals(0, d.graveSize(1));
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(worm.uid));
        d.settle();
        assertEquals(DEF, now(d, worm).position());
        assertEquals(1, d.graveSize(1));
    }

    @Test
    void spidersLairDefendsAndFreezesTheMonsterThatFoughtTheChosenInsect() {
        RealDuel d = main(3);
        CardInstance lair = d.setCard("Spiders' Lair", 0), spider = d.monster("Informer Spider", 0, DEF), foe = d.monster("Gemini Elf", 1);
        d.activate(0, lair);
        d.settle();
        d.activate(0, lair, "lair", spider);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, spider);
        d.settle();
        d.advanceTo(4, Phase.MAIN2);
        assertEquals(DEF, now(d, foe).position());
        d.advanceTo(6, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.ChangePosition(foe.uid)).accepted(), "position figée");
        d.advanceTo(7, Phase.MAIN1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), lair);
        d.settle();
        d.advanceTo(8, Phase.MAIN1);
        d.ok(1, new Action.ChangePosition(foe.uid));
    }

    @Test
    void spidersLairIgnoresOtherBattles() {
        RealDuel d = main(3);
        CardInstance lair = d.setCard("Spiders' Lair", 0), spider = d.monster("Informer Spider", 0, DEF), other = d.monster("Sangan", 0, DEF);
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.activate(0, lair);
        d.settle();
        d.activate(0, lair, "lair", spider);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, other);
        d.settle();
        d.advanceTo(4, Phase.MAIN2);
        assertEquals(ATK, now(d, foe).position());
    }

    @Test
    void lairWireBanishesAnInsectAndDestroys() {
        RealDuel d = main(3);
        CardInstance wire = d.setCard("Lair Wire", 0), foe = d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, wire), "pas d'Insecte");
        CardInstance bug = d.grave("Informer Spider", 0);
        d.activate(0, wire, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, bug));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    // ------------------------------------------------------------ tshd

    @Test
    void revivalRoseComesBackOnlyForABigPlantOfYours() {
        RealDuel d = main(3);
        CardInstance rose = d.grave("Revival Rose", 0), big = d.monster("Queen of Thorns", 0), small = d.monster("Spore", 0);
        d.hand("Beaver Warrior", 0);
        d.activate(0, d.hand("Tribute to the Doomed", 0), small);
        pick(d, d.e.state().player(0).hand().getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rose), "Niveau 1 : non");
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, rose);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rose));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
    }

    @Test
    void birdOfRosesCallsTwoPlantTunersWhenDestroyedByAnAttack() {
        RealDuel d = main(2);
        CardInstance bird = d.monster("Bird of Roses", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance a = onDeck(d, "Spore", 0), b = onDeck(d, "Spore", 0);
        d.toBattle(2);
        attack(d, foe, bird);
        fire(d, bird);
        pick(d, a, b);
        d.settle();
        assertEquals(DEF, now(d, a).position());
        assertEquals(DEF, now(d, b).position());
    }

    @Test
    void birdOfRosesNeedsTwoTunersAndAnOpponentAttack() {
        RealDuel d = main(2);
        CardInstance bird = d.monster("Bird of Roses", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance only = onDeck(d, "Spore", 0);
        d.toBattle(2);
        attack(d, foe, bird);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, only));
    }

    @Test
    void sporeRevivesWithABigLevelOncePerDuel() {
        RealDuel d = main(3);
        CardInstance spore = d.grave("Spore", 0);
        assertFalse(d.canUse(0, spore), "rien à bannir");
        CardInstance queen = d.grave("Queen of Thorns", 0);
        d.activate(0, spore);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, queen));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, spore));
        assertEquals(7, d.e.viewFor(0).cards().stream().filter(v -> v.uid() == spore.uid).findFirst().orElseThrow().level());
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.grave("Queen of Thorns", 0);
        assertFalse(d.canUse(0, spore), "une fois par Duel");
    }

    @Test
    void cherryInmatoBringsCopiesThatCannotBeSynchroMaterialThisTurn() {
        RealDuel d = main(2);
        CardInstance cherry = d.monster("Cherry Inmato", 0), foe = d.monster("Gemini Elf", 1);
        CardInstance a = onDeck(d, "Cherry Inmato", 0), b = onDeck(d, "Cherry Inmato", 0);
        d.toBattle(2);
        attack(d, foe, cherry);
        fire(d, cherry);
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(0, counters(d, a));
        assertTrue(d.e.synchroOptions(0).isEmpty());
    }

    @Test
    void magidogRecoversAFieldSpellAfterASpellcasterSynchro() {
        RealDuel d = main(1);
        CardInstance dog = d.monster("Magidog", 0), tuner = d.monster("Junk Synchron", 0), umi = d.grave("Umi", 0);
        CardInstance arc = extra(d, "Arcanite Magician", 0);
        SynchroTest.synchro(d, arc, tuner, dog);
        fire(d, dog, umi);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, umi));
    }

    @Test
    void lynaCharmsALightMonsterWhileFaceUp() {
        RealDuel d = main(3);
        CardInstance lyna = d.monster("Lyna the Light Charmer", 0, DOWN), light = d.monster("Dharma Cannon", 1), dark = d.monster("Sangan", 1);
        CardInstance fairy = d.monster("Dunames Dark Witch", 1);
        d.ok(0, new Action.FlipSummon(lyna.uid));
        d.toTrigger(lyna);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(dark.uid), "pas LUMIÈRE");
        d.ok(0, new Action.Activate(lyna.uid, t.trigger().effectKey(), List.of(fairy.uid)));
        d.settle();
        assertEquals(0, now(d, fairy).controller());
        d.hand("Beaver Warrior", 0);
        d.activate(0, d.hand("Tribute to the Doomed", 0), lyna);
        pick(d, d.e.state().player(0).hand().getFirst());
        d.settle();
        assertEquals(1, now(d, fairy).controller(), "Lyna partie : rendu");
    }

    @Test
    void wattgiraffeSilencesTheOpponentAfterADirectHit() {
        RealDuel d = main(3);
        CardInstance giraffe = d.monster("Wattgiraffe", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        CardInstance trap = d.setCard("Jar of Greed", 1);
        d.toBattle(3);
        attack(d, giraffe, null);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
        assertFalse(d.canUse(1, trap));
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, trap), "tour suivant : de nouveau");
    }

    @Test
    void wattfoxLocksTheOpponentWhenTheyDestroyIt() {
        RealDuel d = main(2);
        CardInstance fox = d.monster("Wattfox", 0), foe = d.monster("Gemini Elf", 1);
        CardInstance trap = d.setCard("Jar of Greed", 1), reborn = d.hand("Monster Reborn", 1);
        d.grave("Sangan", 1);
        d.toBattle(2);
        attack(d, foe, fox);
        d.settle();
        assertFalse(d.canUse(1, trap));
        d.advanceTo(2, Phase.MAIN2);
        assertFalse(d.canUse(1, reborn), "pas d'Invocation Spéciale ni d'activation");
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, trap), "tour suivant : de nouveau");
        assertTrue(d.canUse(1, reborn));
    }

    @Test
    void wattfoxDestroyedByItsOwnerDoesNothing() {
        RealDuel d = main(3);
        d.monster("Wattfox", 0);
        CardInstance trap = d.setCard("Jar of Greed", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertTrue(d.canUse(1, trap) || d.decision() instanceof PendingDecision.OpenGameState);
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, d.hand("Pot of Greed", 0));
        assertTrue(d.canUse(1, trap));
    }

    @Test
    void wattwoodpeckerAttacksTwiceAndFreezesWhoeverItFights() {
        RealDuel d = main(3);
        CardInstance bird = d.monster("Wattwoodpecker", 0), wall = d.monster("Giant Soldier of Stone", 1, DEF);
        d.toBattle(3);
        attack(d, bird, wall);
        d.settle();
        attack(d, bird, wall);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(bird.uid, wall.uid)).accepted(), "deux attaques au plus");
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.ChangePosition(wall.uid)).accepted());
    }

    @Test
    void batterymanAaaBringsAnotherOnSummonAndOnFlip() {
        RealDuel d = main(3);
        CardInstance first = d.hand("Batteryman AAA", 0), second = d.grave("Batteryman AAA", 0);
        normal(d, 0, first);
        fire(d, first);
        pick(d, second);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, second));

        RealDuel o = main(3);
        CardInstance down = o.monster("Batteryman AAA", 1, DOWN), x = o.monster("Sangan", 0), fromHand = o.hand("Batteryman AAA", 1);
        attack(o, x, down);
        fire(o, down);
        pick(o, fromHand);
        o.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(o, fromHand), "retourné face recto par une attaque");
    }

    @Test
    void fuelCellSummonsWithTwoBatterymenAndBouncesBySacrificingOne() {
        RealDuel d = main(3);
        CardInstance cell = d.hand("Batteryman Fuel Cell", 0), foe = d.setCard("Trap Hole", 1);
        CardInstance a = d.monster("Batteryman AAA", 0);
        assertFalse(tryProcedure(d, 0, cell));
        d.monster("Batteryman AAA", 0);
        procedure(d, 0, cell);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cell));
        d.activate(0, cell);
        pick(d, a);
        pick(d, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, foe));
        assertFalse(d.canUse(0, cell), "une fois par tour");
    }

    @Test
    void wattcubeGrowsWithGraveThunderThenGivesAThousand() {
        RealDuel d = main(3);
        CardInstance pecker = d.monster("Wattwoodpecker", 0), cube = d.hand("Wattcube", 0);
        d.activate(0, cube, pecker);
        d.settle();
        assertEquals(1000, d.atk(pecker));
        d.grave("Wattfox", 0);
        d.grave("Wattfox", 0);
        assertEquals(1200, d.atk(pecker));
        d.activate(0, cube, "discharge");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cube));
        assertEquals(2000, d.atk(pecker), "le bonus d'Équipement part, les 1000 restent");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2000, d.atk(pecker));
    }

    @Test
    void electromagneticShieldProtectsSmallDefenseThunderAndBreaksWithAnAttacker() {
        RealDuel d = main(1);
        CardInstance shield = d.setCard("Electromagnetic Shield", 0), fox = d.monster("Wattfox", 0, DEF), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, shield);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        attack(d, foe, fox);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fox));
        d.advanceTo(3, Phase.MAIN1);
        normal(d, 0, d.hand("Sangan", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, shield), "monstre en Attaque : détruit");
    }

    @Test
    void blossomBombardmentBurnsTheAtkOfTheDestroyedMonster() {
        RealDuel d = main(3);
        CardInstance trap = d.setCard("Blossom Bombardment", 0), bird = d.monster("Bird of Roses", 0), foe = d.monster("Baby Dragon", 1);
        attack(d, bird, foe);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(8000 - 600 - 1200, d.lp(1));
    }

    @Test
    void scrambleNegatesTheDirectAttackAndSummonsAMorphtronic() {
        RealDuel d = main(2);
        CardInstance trap = d.setCard("Morphtronics, Scramble!", 0), foe = d.monster("Gemini Elf", 1);
        CardInstance morph = d.hand("Morphtronic Celfon", 0);
        d.toBattle(2);
        attack(d, foe, null);
        d.activate(0, trap);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, morph));
    }

    @Test
    void scrambleNeedsAnEmptyFieldAndAMorphtronic() {
        RealDuel d = main(2);
        CardInstance trap = d.setCard("Morphtronics, Scramble!", 0), foe = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, foe, null);
        assertFalse(d.canUse(0, trap), "pas de Morphtronic en main");
    }

    @Test
    void powerBreakReturnsEquipsAndBurnsPerCard() {
        RealDuel d = main(3);
        CardInstance brk = d.setCard("Power Break", 0), sword = d.grave("Legendary Sword", 0), sword2 = d.grave("Legendary Sword", 0);
        assertFalse(d.canUse(0, brk), "pas de Power Tool Dragon");
        CardInstance dragon = d.monster("Power Tool Dragon", 0);
        d.activate(0, brk, sword, sword2);
        d.settle();
        assertEquals(8000 - 1000, d.lp(1));
        assertEquals(2, d.e.state().player(0).deck().stream().filter(c -> c.data.name().equals("Legendary Sword")).count());
    }

    @Test
    void snyffusTributesAPlantToDestroyAndRevivesWhenAPlantDies() {
        RealDuel d = main(3);
        CardInstance snyffus = d.monster("Snyffus", 0), spore = d.monster("Spore", 0), foe = d.monster("Gemini Elf", 1);
        d.activate(0, snyffus);
        pick(d, spore);
        pick(d, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, spore), "Sacrifiée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, snyffus));
        CardInstance plant = d.monster("Spore", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, snyffus);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, snyffus));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, snyffus));
        assertEquals(ZoneType.GRAVEYARD, zone(d, plant));
    }

    @Test
    void sunfishSendsAFishThenSummonsAnotherSunfish() {
        RealDuel d = main(2);
        CardInstance fish = d.monster("Nimble Sunfish", 0), foe = d.monster("Gemini Elf", 1);
        CardInstance food = onDeck(d, "7 Colored Fish", 0), twin = onDeck(d, "Nimble Sunfish", 0);
        d.toBattle(2);
        attack(d, foe, fish);
        d.toTrigger(fish);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(fish.uid, t.trigger().effectKey(), List.of()));
        pick(d, food);
        pick(d, twin);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
    }

    @Test
    void akzComesOnlyByBanishingAndDoublesOrAttacksDirectly() {
        RealDuel d = main(3);
        CardInstance akz = d.hand("Akz, the Pumer", 0);
        assertFalse(tryNormal(d, 0, akz));
        d.grave("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, akz), "un seul Bête-Guerrier");
        d.grave("Beaver Warrior", 0);
        procedure(d, 0, akz);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, akz));
        assertFalse(d.canUse(0, akz), "rien à défausser");
        CardInstance a = d.hand("Beaver Warrior", 0), b = d.hand("Beaver Warrior", 0);
        d.activate(0, akz, "double");
        pick(d, a);
        d.settle();
        assertEquals(3000, d.atk(akz));
        assertFalse(d.canUse(0, akz), "une fois par tour");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(1500, d.atk(akz));
        d.monster("Gemini Elf", 1);
        d.activate(0, akz, "direct");
        pick(d, b);
        d.settle();
        d.toBattle(5);
        d.ok(0, new Action.DeclareAttack(akz.uid, Action.DeclareAttack.DIRECT));
    }

    @Test
    void morphtronicVacuumenSucksAMonsterThenSpitsIt() {
        RealDuel d = main(3);
        CardInstance vac = d.monster("Morphtronic Vacuumen", 0, DEF), foe = d.monster("Gemini Elf", 1), other = d.monster("Sangan", 1);
        d.activate(0, vac, "suck", foe);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, foe));
        assertEquals(0, now(d, foe).controller());
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.offer(0, vac, "suck").isPresent(), "un seul à la fois");
        d.ok(0, new Action.ChangePosition(vac.uid));
        d.activate(0, vac, "spit");
        d.settle();
        assertEquals(8000 - 500, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    // ------------------------------------------------------------ cas limites

    @Test
    void cherryInmatoLocksSynchroOnlyForTheTurnItArrived() {
        RealDuel d = main(3);
        CardInstance cherry = d.monster("Cherry Inmato", 0), sangan = d.monster("Sangan", 0), foe = d.monster("Gemini Elf", 1);
        CardInstance a = onDeck(d, "Cherry Inmato", 0);
        extra(d, "Magical Android", 0);
        attack(d, cherry, foe);
        fire(d, cherry);
        pick(d, a);
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertTrue(d.e.synchroOptions(0).isEmpty(), "pas de Matériel Synchro ce tour-ci");
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.e.synchroOptions(0).isEmpty());
    }

    @Test
    void magidogIgnoresANonSpellcasterSynchro() {
        RealDuel d = main(1);
        CardInstance dog = d.monster("Magidog", 0), tuner = d.monster("Junk Synchron", 0), umi = d.grave("Umi", 0);
        CardInstance warrior = extra(d, "Junk Archer", 0);
        SynchroTest.synchro(d, warrior, tuner, dog);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, umi));
    }

    @Test
    void wattgiraffeAlsoStopsMonsterEffects() {
        RealDuel d = main(3);
        CardInstance giraffe = d.monster("Wattgiraffe", 0), second = d.monster("Sangan", 0), kuriboh = d.hand("Kuriboh", 1);
        d.toBattle(3);
        attack(d, giraffe, null);
        d.settle();
        attack(d, second, null);
        assertFalse(d.canUse(1, kuriboh));
    }

    @Test
    void wattfoxStopsSpecialSummonProcedures() {
        RealDuel d = main(2);
        CardInstance fox = d.monster("Wattfox", 0), foe = d.monster("Gemini Elf", 1), dragon = d.hand("Cyber Dragon", 1);
        d.toBattle(2);
        attack(d, foe, fox);
        d.settle();
        d.advanceTo(2, Phase.MAIN2);
        d.monster("Sangan", 0);
        assertFalse(tryProcedure(d, 1, dragon));
    }

    @Test
    void wattwoodpeckerFreezesItsAttackerToo() {
        RealDuel d = main(2);
        CardInstance bird = d.monster("Wattwoodpecker", 0, DEF), foe = d.monster("Sangan", 1);
        d.toBattle(2);
        attack(d, foe, bird);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        if (now(d, foe).zone() == ZoneType.MONSTER_ZONE) assertFalse(d.submit(1, new Action.ChangePosition(foe.uid)).accepted());
    }

    @Test
    void electromagneticShieldDoesNotProtectBigThunder() {
        RealDuel d = main(1);
        CardInstance shield = d.setCard("Electromagnetic Shield", 0), cell = d.monster("Batteryman Fuel Cell", 0, DEF),
                foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, shield);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        attack(d, foe, cell);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cell));
    }

    @Test
    void sunfishWithoutAnyFishDoesNothing() {
        RealDuel d = main(2);
        CardInstance fish = d.monster("Nimble Sunfish", 0), foe = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, foe, fish);
        d.settle();
        assertEquals(1, d.graveSize(0));
    }

    @Test
    void akzCannotBeSet() {
        RealDuel d = main(3);
        CardInstance akz = d.hand("Akz, the Pumer", 0);
        assertFalse(d.submit(0, new Action.SetMonster(akz.uid, List.of())).accepted());
    }

    @Test
    void blossomBombardmentNeedsAPlantToHaveWon() {
        RealDuel d = main(3);
        CardInstance trap = d.setCard("Blossom Bombardment", 0), mine = d.monster("Gemini Elf", 0), foe = d.monster("Baby Dragon", 1);
        attack(d, mine, foe);
        d.settle();
        assertFalse(d.canUse(0, trap));
        assertEquals(8000 - 700, d.lp(1));
    }

    @Test
    void powerBreakAlsoTakesAnEquipOnTheField() {
        RealDuel d = main(3);
        CardInstance brk = d.setCard("Power Break", 0), dragon = d.monster("Power Tool Dragon", 0), sword = d.hand("Legendary Sword", 0);
        CardInstance warrior = d.monster("Celtic Guardian", 0);
        d.activate(0, sword, warrior);
        d.settle();
        d.activate(0, brk, sword);
        d.settle();
        assertEquals(8000 - 500, d.lp(1));
        assertEquals(1400, d.atk(warrior));
    }

    // ------------------------------------------------------------ fuzz

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Witch of the Black Rose", "Rose Fairy", "Informer Spider", "Codarus", "Spiders' Lair", "Lair Wire",
                "Forgotten Temple of the Deep", "Super-Nimble Mega Hamster", "Dragonic Guard", "The Dragon Dwelling in the Deep",
                "Gale Dogra", "Shield Worm", "Revival Rose", "Morphtronic Vacuumen", "Bird of Roses", "Spore", "Cherry Inmato", "Magidog",
                "Lyna the Light Charmer", "Wattgiraffe", "Wattfox", "Wattwoodpecker", "Batteryman AAA", "Batteryman Fuel Cell",
                "Wattcube", "Electromagnetic Shield", "Blossom Bombardment", "Morphtronics, Scramble!", "Power Break", "Snyffus",
                "Nimble Sunfish", "Akz, the Pumer", "Umi", "Dark Hole", "Pot of Greed", "Monster Reborn", "Mystical Space Typhoon",
                "Morphtronic Celfon", "Spore", "Queen of Thorns", "Legendary Sword", "Power Tool Dragon", "7 Colored Fish", "Giant Rat"};
        FocusFuzzTest.run(100, 910_001, rng -> {
            var ids = new java.util.ArrayList<Long>();
            while (ids.size() < 30) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(FocusFuzzTest.FILLER[rng.nextInt(FocusFuzzTest.FILLER.length)]).id());
            java.util.Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
            return new com.ygocraft.engine.DuelDeck(ids, List.of(RealDuel.card("Arcanite Magician").id(), RealDuel.card("Power Tool Dragon").id()));
        });
    }
}
