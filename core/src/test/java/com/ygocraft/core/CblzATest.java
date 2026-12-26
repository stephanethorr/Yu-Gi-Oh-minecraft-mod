package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** CBLZ lot A : un comportement par carte, plus les cas limites. */
class CblzATest {
    @Test
    void spearSharkRaisesLevelThreeFishAndPierces() {
        RealDuel d = main();
        CardInstance spear = d.hand("Spear Shark", 0), small = d.monster("Root Water", 0), big = d.monster(FISH, 0);
        normal(d, 0, spear);
        fire(d, spear);
        finish(d);
        assertEquals(4, level(d, small));
        assertEquals(4, level(d, big));
        RealDuel a = turn(3);
        CardInstance s2 = a.monster("Spear Shark", 0), wall = a.monster(ELF, 1, DEF);
        attack(a, s2, wall);
        a.settle();
        assertEquals(8000 - 700, a.lp(1));
    }

    @Test
    void doubleSharkLowersLevelFourFishAndAttacksTwice() {
        RealDuel d = main();
        CardInstance shark = d.hand("Double Shark", 0), other = d.monster(FISH, 0);
        normal(d, 0, shark);
        fire(d, shark);
        finish(d);
        assertEquals(3, level(d, other));
        assertEquals(3, level(d, shark), "il est lui-même un Poisson de Niveau 4");
        RealDuel a = turn(3);
        CardInstance s2 = a.monster("Double Shark", 0);
        attack(a, s2, null);
        a.settle();
        a.ok(0, new Action.DeclareAttack(s2.uid, Action.DeclareAttack.DIRECT));
        a.settle();
        assertEquals(8000 - 2400, a.lp(1));
    }

    @Test
    void megalodonDestroysAMonsterAfterBattleDamage() {
        RealDuel d = turn(3);
        CardInstance mega = d.monster("Hyper-Ancient Shark Megalodon", 0), weak = d.monster(ELF, 1), other = d.monster("Kuriboh", 1);
        attack(d, mega, weak);
        fire(d, mega, other);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void abyssdineComesFromTheDeckAndRevivesWhenSummonedByAMermail() {
        RealDuel d = main();
        d.monster("Mermail Abysspike", 0);
        CardInstance dine = d.deck("Mermail Abyssdine", 0);
        CardInstance teus = d.hand("Mermail Abyssteus", 0), cost = d.hand(FISH, 0);
        d.grave("Mermail Abyssgunde", 0);
        d.activate(0, teus, "rise_hand");
        pick(d, cost);
        finish(d);
        fire(d, teus);
        finish(d, dine);
        fire(d, dine);                                          // ajoutée du Deck à la main par une carte
        finish(d);
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Mermail Abyssdine")).size());
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "1 seul effet d'Abyssdine par tour");
    }

    @Test
    void abyssdineRevivesAMermailWhenSummonedByAMermailEffect() {
        RealDuel d = main();
        CardInstance dine = d.hand("Mermail Abyssdine", 0), hilde = d.monster("Mermail Abysshilde", 0);
        CardInstance gunde = d.grave("Mermail Abyssgunde", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, hilde);
        finish(d, dine);
        d.toTrigger(dine);
        fire(d, dine, gunde);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gunde));
    }

    @Test
    void abyssnoseSummonsInDefenseAfterABattleKill() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance nose = d.monster("Mermail Abyssnose", 0), foe = d.monster("Kuriboh", 1), cost = d.hand("Root Water", 0);
        CardInstance gunde = d.deck("Mermail Abyssgunde", 0);
        attack(d, nose, foe);
        fire(d, nose);
        pick(d, cost);
        finish(d, gunde);
        assertEquals(DEF, d.onField(0, "Mermail Abyssgunde").position());
    }

    @Test
    void abyssleedDiscardsThreeSalvagesAndRaidsTheHand() {
        RealDuel d = main();
        CardInstance leed = d.hand("Mermail Abyssleed", 0), a = d.hand(FISH, 0), b = d.hand("Root Water", 0), c = d.hand(FISH, 0);
        CardInstance squall = d.grave("Abyss-squall", 0);
        d.activate(0, leed, "rise_hand");
        pick(d, a, b, c);
        finish(d);
        fire(d, leed, squall);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, squall));
        CardInstance food = d.monster("Mermail Abysspike", 0), theirs = d.hand(ELF, 1);
        d.activate(0, leed, "raid_hand");
        pick(d, food);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertFalse(d.canUse(0, leed), "1 fois par tour");
    }

    @Test
    void abysstriteRedirectsAnAttackAndRevivesWhenDestroyed() {
        RealDuel d = turn(2);
        CardInstance trite = xyz(d, "Mermail Abysstrite", 0, "Root Water", "Root Water", "Root Water");
        CardInstance pike = d.monster("Mermail Abysspike", 0), elf = d.monster(ELF, 1), gunde = d.grave("Mermail Abyssgunde", 0);
        attack(d, elf, pike);
        fire(d, trite);
        pick(d, now(d, trite).overlayUnits().getFirst());
        fire(d, trite, gunde);                                  // l'attaque a touché Abysstrite (1600 contre 1900) : détruite
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pike));
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gunde));
    }

    @Test
    void abysstriteTakesASpellTarget() {
        RealDuel d = turn(2);
        CardInstance trite = xyz(d, "Mermail Abysstrite", 0, "Root Water");
        CardInstance pike = d.monster("Mermail Abysspike", 0);
        CardInstance mst = d.hand("Snatch Steal", 1);
        d.activate(1, mst, pike);
        d.windowFor(0);
        d.activate(0, trite, "shield");
        pick(d, now(d, trite).overlayUnits().getFirst());
        finish(d);
        assertEquals(1, now(d, trite).controller());
        assertEquals(0, now(d, pike).controller());
    }

    @Test
    void cetusNegatesAnOpposingTrapThenLeaves() {
        RealDuel d = main();
        CardInstance pike = d.monster("Mermail Abysspike", 0), scale = d.hand("Abyss-scale of Cetus", 0);
        d.activate(0, scale, pike);
        d.passAll();
        assertEquals(2400, d.atk(pike));
        CardInstance ring = d.setCard("Ring of Destruction", 1);
        d.ok(0, new Action.NextPhase());
        d.windowFor(1);
        d.activate(1, ring, pike);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pike));
        assertEquals(ZoneType.GRAVEYARD, zone(d, scale));
    }

    @Test
    void scornBoostsOrSendsAnOpposingMonsterWhenSetAndSent() {
        RealDuel d = main();
        CardInstance scorn = d.setCard("Abyss-scorn", 0), pike = d.monster("Mermail Abysspike", 0);
        d.activate(0, scorn, pike);
        finish(d);
        assertEquals(2600, d.atk(pike));
        d.endTurn();
        assertEquals(1600, d.atk(pike));
        RealDuel s = main();
        CardInstance set = s.setCard("Abyss-scorn", 0), foe = s.monster(ELF, 1), mst = s.hand("Mystical Space Typhoon", 0);
        s.activate(0, mst, set);
        s.passAll();
        fire(s, set, foe);
        finish(s);
        assertEquals(ZoneType.GRAVEYARD, zone(s, foe));
        // activé face recto puis envoyé : pas d'effet du Cimetière
        assertEquals(ZoneType.GRAVEYARD, zone(d, scorn));
    }

    @Test
    void abyssteusSearchesALowMermail() {
        RealDuel d = main();
        CardInstance teus = d.hand("Mermail Abyssteus", 0), cost = d.hand(FISH, 0), pike = d.deck("Mermail Abysspike", 0);
        d.deck("Mermail Abyssleed", 0);
        d.activate(0, teus, "rise_hand");
        pick(d, cost);
        finish(d);
        fire(d, teus);
        finish(d, pike);
        assertTrue(!inDeck(d, 0, "Mermail Abysspike"));
        assertTrue(inDeck(d, 0, "Mermail Abyssleed"));
    }

    @Test
    void afterTheStormOnlyOnAnEmptyField() {
        RealDuel d = main();
        CardInstance storm = d.hand("After the Storm", 0), fish = d.grave(FISH, 0);
        d.activate(0, storm, fish);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, fish));
        RealDuel n = main();
        CardInstance s2 = n.hand("After the Storm", 0);
        n.grave(FISH, 0);
        n.setCard("Trap Hole", 1);
        assertFalse(n.canUse(0, s2));
    }

    @Test
    void jurracImpactNeedsABigDinosaur() {
        RealDuel d = main();
        CardInstance impact = d.setCard("Jurrac Impact", 0), foe = d.monster(ELF, 1), mine = d.monster(ELF, 0);
        assertFalse(d.canUse(0, impact));
        CardInstance rex = d.monster("Black Tyranno", 0);
        d.activate(0, impact);
        finish(d);
        for (CardInstance c : List.of(foe, mine, rex)) assertEquals(ZoneType.GRAVEYARD, zone(d, c));
    }
}
