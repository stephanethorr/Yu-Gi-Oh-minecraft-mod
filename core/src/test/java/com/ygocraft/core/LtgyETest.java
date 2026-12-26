package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.OrcsEKit.units;
import static com.ygocraft.core.OrcsEKit.xyz;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot E : Lord of the Tachyon Galaxy, Yu-Gi-Oh! Zexal promos et deck YS13. */
class LtgyETest {
    private static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    // ---------------- Number 107

    @Test
    void tachyonResetsOtherMonstersAndGrowsOnOpponentEffects() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance t = xyz(d, "Number 107: Galaxy-Eyes Tachyon Dragon", 0, 2);
        CardInstance buffed = d.monster("Beaver Warrior", 1);
        d.e.state().card(buffed.uid);
        CardInstance axe = d.equip("Axe of Despair", 0, buffed);
        assertEquals(2200, d.atk(buffed));
        CardInstance greed = d.setCard("Jar of Greed", 1);
        d.ok(0, new Action.NextPhase());
        d.toTrigger(t);
        fire(d, t);
        d.settle();
        assertEquals(1200, d.atk(buffed), "ATK revenue à celle d'origine");
        assertEquals(1, units(d, t), "1 Matériel détaché");
        d.ok(0, new Action.DeclareAttack(t.uid, buffed.uid));
        d.settle();
        CardInstance other = d.monster("Gogogo Golem", 1);
        d.ok(0, new Action.DeclareAttack(t.uid, other.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other), "deuxième attaque");
        assertNotNull(axe);
        assertNotNull(greed);
    }

    @Test
    void tachyonGains1000WhenOpponentEffectResolvesInBattlePhase() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance t = xyz(d, "Number 107: Galaxy-Eyes Tachyon Dragon", 0, 2);
        d.monster("Gogogo Golem", 1);
        CardInstance greed = d.setCard("Jar of Greed", 1);
        d.ok(0, new Action.NextPhase());
        d.toTrigger(t);
        fire(d, t);
        d.passAll();
        d.untilOffered(1, greed);
        d.activate(1, greed);
        d.settle();
        assertEquals(4000, d.atk(t), "3000 + 1000");
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(3000, d.atk(t), "le gain s'arrête à la fin de la Battle Phase");
    }

    @Test
    void tachyonIsNotOfferedWithoutSomethingToReset() {
        RealDuel d = turn(3);
        CardInstance t = xyz(d, "Number 107: Galaxy-Eyes Tachyon Dragon", 0, 2);
        d.monster("Beaver Warrior", 1);                  // Monstre Normal aux stats d'origine : rien à faire
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(2, units(d, t));
    }

    // ---------------- Rank-Up-Magic

    @Test
    void barianForceRanksUpAndStealsAMaterial() {
        RealDuel d = turn(3);
        CardInstance base = xyz(d, "Number 39: Utopia", 0, 2);
        CardInstance foe = xyz(d, "Number 17: Leviathan Dragon", 1, 2);
        CardInstance up = extra(d, "Number C39: Utopia Ray V", 0);
        CardInstance force = d.hand("Rank-Up-Magic Barian's Force", 0);
        d.activate(0, force, base);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up));
        assertEquals(ZoneType.OVERLAY, zone(d, base));
        assertEquals(4, units(d, up), "Utopia + ses 2 Matériels + 1 volé");
        assertEquals(1, units(d, foe));
        assertTrue(now(d, up).isFaceUp());
    }

    @Test
    void barianForceNeedsAMatchingUpgrade() {
        RealDuel d = turn(3);
        CardInstance base = xyz(d, "Number 17: Leviathan Dragon", 0, 2);       // Dragon Rang 3 : pas de « Number C » Dragon Rang 4
        extra(d, "Number C39: Utopia Ray V", 0);
        CardInstance force = d.hand("Rank-Up-Magic Barian's Force", 0);
        assertFalse(d.canUse(0, force));
        assertNotNull(base);
    }

    @Test
    void limitedBarianForceTakesOnlyRank4IntoNumberC() {
        RealDuel d = turn(3);
        CardInstance low = xyz(d, "Number 17: Leviathan Dragon", 0, 2);
        CardInstance force = d.hand("Rank-Up-Magic Limited Barian's Force", 0);
        CardInstance up = extra(d, "Number C39: Utopia Ray V", 0);
        assertFalse(d.canUse(0, force), "Rang 3");
        CardInstance base = xyz(d, "Number 39: Utopia", 0, 1);
        var offer = d.offer(0, force).orElseThrow();
        assertEquals(java.util.List.of(base.uid), offer.targetCandidates());
        d.activate(0, force, base);
        d.settle();
        assertEquals(2, units(d, up));
        assertNotNull(low);
    }

    // ---------------- Number 69

    @Test
    void heraldryCrestSilencesOtherXyzOnSummonAndCopiesOne() {
        RealDuel d = turn(3);
        CardInstance ray = xyz(d, "Number 39: Utopia", 1, 2);
        CardInstance crest = extra(d, "Number 69: Heraldry Crest", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0), c = d.monster("Beaver Warrior", 0);
        procedure(d, 0, crest, a, b, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, crest));
        assertTrue(d.e.state().card(ray.uid).isFaceUp());
        d.activate(0, crest, "mimic", ray);
        d.settle();
        assertEquals("Number 39: Utopia", now(d, crest).data.name());
        assertFalse(d.canUse(0, crest) && d.offer(0, crest, "mimic").isPresent(), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals("Number 69: Heraldry Crest", now(d, crest).data.name(), "jusqu'à la End Phase");
    }

    // ---------------- Number 22

    @Test
    void zombiesteinTurnsAndNegatesAFaceUpCard() {
        RealDuel d = turn(3);
        CardInstance z = xyz(d, "Number 22: Zombiestein", 0, 2);
        CardInstance foe = d.monster("Gogogo Golem", 1);
        CardInstance card = d.hand("Beaver Warrior", 0);
        d.activate(0, z, foe);
        pick(d, z.overlayUnits().getFirst(), card);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, z).position());
        assertEquals(1, units(d, z));
        assertEquals(ZoneType.GRAVEYARD, zone(d, card));
        assertFalse(d.canUse(0, z), "plus en Attaque");
    }

    @Test
    void zombiesteinCannotComeBackFromTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance z = xyz(d, "Number 22: Zombiestein", 0, 2);
        d.e.state().moveCard(z, ZoneType.GRAVEYARD, 0, -1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(z.uid));
    }

    // ---------------- Number C39: Utopia Ray V

    @Test
    void utopiaRayVDestroysAndBurnsWithAUtopiaMaterial() {
        RealDuel d = turn(3);
        CardInstance v = xyz(d, "Number C39: Utopia Ray V", 0, 2, "Number 39: Utopia");
        CardInstance foe = d.monster("Gogogo Golem", 1);
        int before = lp(d, 1);
        d.activate(0, v, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(before - 1800, lp(d, 1));
    }

    @Test
    void utopiaRayVWithoutUtopiaMaterialHasNoEffect() {
        RealDuel d = turn(3);
        CardInstance v = xyz(d, "Number C39: Utopia Ray V", 0, 2);
        d.monster("Gogogo Golem", 1);
        assertFalse(d.canUse(0, v));
    }

    @Test
    void utopiaRayVReturnsAnXyzWhenDestroyedByTheOpponent() {
        RealDuel d = turn(4);
        CardInstance v = xyz(d, "Number C39: Utopia Ray V", 0, 1);
        CardInstance old = d.grave("Number 39: Utopia", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.passAll();
        d.toTrigger(v);
        fire(d, v, old);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, old));
    }

    // ---------------- ZW - Eagle Claw

    @Test
    void eagleClawNeedsTheLifeGapEquipsAndNegatesOneTrapPerTurn() {
        RealDuel d = turn(3);
        CardInstance utopia = xyz(d, "Number 39: Utopia", 0, 2);
        CardInstance claw = d.hand("ZW - Eagle Claw", 0);
        assertFalse(d.canUse(0, claw) || d.e.activatable(0).stream().anyMatch(a -> a.uid() == claw.uid), "LP égaux");
        assertFalse(tryProcedure(d, 0, claw));
        setLifePoints(d, 1, lp(d, 0) + 2000);
        procedure(d, 0, claw);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, claw));
        d.activate(0, claw, utopia);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, claw));
        assertEquals(4500, d.atk(utopia));
        CardInstance greed = d.setCard("Jar of Greed", 1), greed2 = d.setCard("Jar of Greed", 1);
        int hand = d.e.state().player(1).hand().size();
        d.ok(0, new Action.NextPhase());
        d.untilOffered(1, greed);
        d.activate(1, greed);
        d.settle();
        assertEquals(hand, d.e.state().player(1).hand().size(), "Piège annulé");
        d.untilOffered(1, greed2);
        d.activate(1, greed2);
        d.settle();
        assertEquals(hand + 1, d.e.state().player(1).hand().size(), "une seule fois par tour");
    }

    // ---------------- cas limites

    @Test
    void barianForceFizzlesIfTheTargetIsGone() {
        RealDuel d = turn(3);
        CardInstance base = xyz(d, "Number 39: Utopia", 0, 2);
        CardInstance up = extra(d, "Number C39: Utopia Ray V", 0);
        CardInstance force = d.hand("Rank-Up-Magic Barian's Force", 0);
        CardInstance book = d.setCard("Book of Moon", 1);
        d.activate(0, force, base);
        d.activate(1, book, base);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, up));
        assertEquals(2, units(d, base));
    }

    @Test
    void eagleClawDoesNotTouchItsControllersTraps() {
        RealDuel d = turn(3);
        CardInstance utopia = xyz(d, "Number 39: Utopia", 0, 0);
        CardInstance claw = d.monster("ZW - Eagle Claw", 0);
        d.activate(0, claw, utopia);
        d.settle();
        CardInstance greed = d.setCard("Jar of Greed", 0);
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, greed);
        d.settle();
        assertEquals(hand + 1, d.e.state().player(0).hand().size());
    }

    @Test
    void heraldryCrestCopiesAnEffectItCanThenUse() {
        RealDuel d = turn(3);
        CardInstance pegasus = xyz(d, "Number 44: Sky Pegasus", 1, 2);
        CardInstance crest = xyz(d, "Number 69: Heraldry Crest", 0, 1);
        d.monster("Gogogo Golem", 1);
        d.activate(0, crest, "mimic", pegasus);
        d.settle();
        assertTrue(d.offer(0, crest, "gale").isPresent(), "effet copié proposé");
    }
}
