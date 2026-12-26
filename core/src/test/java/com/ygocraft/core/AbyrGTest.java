package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.TdgsKit.*;
import static com.ygocraft.engine.effect.EffectContext.ICE_COUNTER;
import static org.junit.jupiter.api.Assertions.*;

/** Abyss Rising, lot G : un test de comportement par carte (et cas limites). */
class AbyrGTest {
    private static int ice(RealDuel d, CardInstance c) { return d.e.viewFor(0).markersOf(c.uid).stream()
            .filter(m -> m.key().equals(ICE_COUNTER)).mapToInt(m -> m.value()).sum(); }

    // ---------------------------------------------------------------- Laundsallyn

    @Test
    void laundsallynRisesFromHandOrGraveyardBySendingALightNormal() {
        RealDuel d = turn(1);
        CardInstance fromHand = d.hand("Ignoble Knight of Black Laundsallyn", 0);
        assertFalse(d.canUse(0, fromHand), "aucun Monstre Normal LUMIÈRE");
        CardInstance elf = d.monster("Mystical Elf", 0);
        d.activate(0, fromHand, "knight_rise");
        pick(d, elf);
        option(d, 0);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fromHand));
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        CardInstance inGrave = d.grave("Ignoble Knight of Black Laundsallyn", 0);
        d.monster("Mystical Elf", 0);
        assertFalse(d.canUse(0, inGrave), "1 seul Laundsallyn contrôlé");
    }

    @Test
    void laundsallynFromGraveyardAndArmsSearchOncePerTurn() {
        RealDuel d = turn(1);
        CardInstance knight = d.grave("Ignoble Knight of Black Laundsallyn", 0);
        CardInstance elf = d.monster("Mystical Elf", 0);
        d.activate(0, knight, "grave_knight_rise");
        pick(d, elf);
        option(d, 0);
        CardInstance sword = onDeck(d, "Noble Arms - Caliburn", 0);
        CardInstance gawayn = d.monster("Noble Knight Gawayn", 0);
        d.activate(0, d.e.state().card(knight.uid), "knight_arm");
        d.passThenPick(gawayn, sword);
        assertEquals(ZoneType.GRAVEYARD, zone(d, gawayn));
        assertEquals(ZoneType.HAND, zone(d, sword));
        onDeck(d, "Noble Arms - Gallatin", 0);
        assertFalse(d.canUse(0, d.e.state().card(knight.uid)), "une fois par tour");
    }

    // ---------------------------------------------------------------- Compteurs Glace

    @Test
    void snowmanCreatorPlacesCountersAndDestroys() {
        RealDuel d = turn(1);
        d.monster("Aqua Madoor", 0);
        d.monster("Tongyo", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1), other = d.monster("Giant Soldier of Stone", 1);
        CardInstance snow = d.hand("Snowman Creator", 0);
        normal(d, 0, snow);
        d.toTrigger(snow);
        fire(d, snow, "freeze");
        d.passAll();
        pick(d, foe);
        pick(d, foe);
        pick(d, other);
        option(d, 1);
        pick(d, other);
        d.settle();
        assertEquals(2, ice(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void snowmanCreatorTwoWaterNoDestroyQuestion() {
        RealDuel d = turn(1);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.monster("Aqua Madoor", 0);
        CardInstance snow = d.hand("Snowman Creator", 0);
        normal(d, 0, snow);
        fire(d, snow, "freeze");
        d.passAll();
        pick(d, foe);
        pick(d, foe);
        d.settle();
        assertEquals(2, ice(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    @Test
    void snowdustGiantRevealsAndChillsNonWater() {
        RealDuel d = turn(1);
        CardInstance giant = d.monster("Snowdust Giant", 0);
        d.e.state().createCard(RealDuel.card("Aqua Madoor"), 0, ZoneType.HAND);
        CardInstance foe = d.monster("Celtic Guardian", 1), ally = d.monster("Aqua Madoor", 0);
        CardInstance unit = d.hand("Tongyo", 0);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, 0, giant.uid);
        CardInstance w1 = d.hand("Gishki Reliever", 0), w2 = d.hand("7 Colored Fish", 0);
        d.activate(0, giant, "frost");
        pick(d, unit);
        d.passAll();
        pick(d, w1, w2);
        pick(d, foe);
        pick(d, ally);
        d.settle();
        assertEquals(1, ice(d, foe));
        assertEquals(1400 - 400, d.atk(foe), "non-EAU : -200 par Compteur Glace du Terrain");
        assertEquals(1200, d.atk(ally), "EAU : rien");
        assertEquals(ZoneType.HAND, zone(d, w1), "seulement montrée");
    }

    @Test
    void snowdustDragonIsSummonedByRemovingFourCountersAndPinsFrozen() {
        RealDuel d = turn(1);
        CardInstance dragon = d.hand("Snowdust Dragon", 0);
        CardInstance a = d.monster("Celtic Guardian", 1), b = d.monster("Aqua Madoor", 0);
        assertFalse(tryProcedure(d, 0, dragon, a, b), "aucun compteur");
        for (int i = 0; i < 3; i++) snowfall(d);
        assertEquals(3, ice(d, a));
        procedure(d, 0, dragon, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(2, ice(d, a) + ice(d, b), "6 compteurs - 4");
        assertEquals(2, ice(d, b));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(b.uid, a.uid)).accepted(), "gelé : n'attaque pas");
        assertFalse(d.submit(0, new Action.ChangePosition(b.uid)).accepted(), "gelé : ne change pas de position");
        d.ok(0, new Action.DeclareAttack(dragon.uid, a.uid));
    }

    /** 1 Compteur Glace sur chaque monstre face recto : Snow Dragon détruit par Tribute to the Doomed. */
    private static void snowfall(RealDuel d) {
        CardInstance snow = d.monster("Snow Dragon", 0), doom = d.hand("Tribute to the Doomed", 0), cost = d.hand("Beaver Warrior", 0);
        d.activate(0, doom, snow);
        d.passThenPick(cost);
        d.settle();
    }

    @Test
    void snowDragonFreezesEveryFaceUpMonsterWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance dragon = d.monster("Snow Dragon", 0), foe = d.monster("Judge Man", 1), mine = d.monster("Aqua Madoor", 0);
        attack(d, dragon, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        assertEquals(1, ice(d, foe));
        assertEquals(1, ice(d, mine));
    }

    // ---------------------------------------------------------------- Arfeudutyr

    @Test
    void arfeudutyrDestroysSetCardAndReequips() {
        RealDuel d = turn(1);
        CardInstance knight = d.monster("Noble Knight Gawayn", 0), artorigus = d.monster("Noble Knight Artorigus", 0);
        CardInstance sword = d.equip("Noble Arms - Arfeudutyr", 0, knight);
        CardInstance trap = d.setCard("Trap Hole", 1);
        d.activate(0, sword, "arf_pierce", trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(1900 - 500, d.atk(knight));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, sword);
        d.passAll();
        fire(d, d.e.state().card(sword.uid), "arf_return", artorigus);
        d.settle();
        assertEquals(artorigus.uid, d.e.state().card(sword.uid).equippedToUid());
        assertEquals(1400, d.atk(knight), "la perte d'ATK reste après le départ de la carte");
    }

    // ---------------------------------------------------------------- Slushy

    @Test
    void slushySendsACopyThenRevivesALevelFiveSeaSerpent() {
        RealDuel d = turn(1);
        CardInstance copy = onDeck(d, "Slushy", 0);
        CardInstance slushy = d.hand("Slushy", 0);
        normal(d, 0, slushy);
        fire(d, slushy, "slushy_send");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, copy));
        CardInstance big = d.grave("Levia-Dragon - Daedalus", 0);
        d.grave("Slushy", 0);
        assertFalse(d.canUse(0, copy), "2 Slushy seulement");
        d.banished("Slushy", 0);
        d.activate(0, copy, "grave_slushy", big);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, copy));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
    }

    // ---------------------------------------------------------------- Giant Soldier of Steel

    @Test
    void giantSoldierOfSteelIgnoresMonsterEffectsAndGainsDef() {
        RealDuel d = turn(2);
        CardInstance steel = d.monster("Giant Soldier of Steel", 0, DEF);
        CardInstance unit = d.hand("Tongyo", 0);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, 0, steel.uid);
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        d.activate(0, steel, "guard");
        d.settle();
        assertEquals(3000, d.e.effectiveDef(d.e.state().card(steel.uid)));
        d.ok(1, new Action.NextPhase());
        d.settle();
        CardInstance ooka = d.hand("Ookazi", 1);
        d.activate(1, ooka);
        d.settle();
        assertEquals(8000, d.lp(0), "dommages d'effet adverses annulés ce tour");
        CardInstance exiled = d.hand("Exiled Force", 1);
        normal(d, 1, exiled);
        d.settle();
        var offer = d.offer(1, exiled);
        if (offer.isPresent() && offer.get().targetCandidates().contains(steel.uid)) {
            d.activate(1, exiled, steel);
            d.settle();
        }
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, steel), "insensible aux effets des autres monstres");
    }

    // ---------------------------------------------------------------- Bubble Bringer

    @Test
    void bubbleBringerStopsHighLevelDirectAttacksAndRevivesTwins() {
        RealDuel d = turn(3);
        CardInstance bring = d.setCard("Bubble Bringer", 0);
        d.activate(0, bring);
        d.settle();
        CardInstance big = d.monster("Judge Man", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(big.uid, Action.DeclareAttack.DIRECT)).accepted());
        CardInstance r1 = d.grave("Gishki Reliever", 0), r2 = d.grave("Gishki Reliever", 0);
        d.activate(0, bring, "bubble_revive", r1, r2);
        d.passAll();
        option(d, 0);
        option(d, 1);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, r1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, r2));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bring));
    }

    @Test
    void bubbleBringerNeedsTwoSameNames() {
        RealDuel d = turn(1);
        CardInstance bring = d.setCard("Bubble Bringer", 0);
        d.activate(0, bring);
        d.settle();
        d.grave("Gishki Reliever", 0);
        d.grave("Gishki Vanity", 0);
        assertTrue(d.offer(0, bring, "bubble_revive").isEmpty());
    }

    // ---------------------------------------------------------------- Memory of an Adversary

    @Test
    void memoryBanishesTheAttackerAndReturnsItToMySideTwoTurnsLater() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Memory of an Adversary", 0), foe = d.monster("Judge Man", 1);
        attack(d, foe, null);
        d.windowFor(0);
        d.activate(0, trap);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(8000 - 2200, d.lp(0));
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        d.advanceTo(5, Phase.MAIN1);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(0, d.e.state().card(foe.uid).controller(), "revient chez moi");
    }

    // ---------------------------------------------------------------- Achacha Chanbara

    @Test
    void chanbaraAnswersDamageEffects() {
        RealDuel d = turn(1);
        CardInstance chan = d.hand("Achacha Chanbara", 1), ooka = d.hand("Ookazi", 0);
        d.activate(0, ooka);
        d.windowFor(1);
        d.activate(1, chan);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chan));
        assertEquals(8000 - 400, d.lp(0));
        assertEquals(8000 - 800, d.lp(1));
    }

    @Test
    void chanbaraNotOfferedForHarmlessCards() {
        RealDuel d = turn(1);
        CardInstance chan = d.hand("Achacha Chanbara", 1), hole = d.hand("Dark Hole", 0);
        d.monster("Celtic Guardian", 1);
        d.activate(0, hole);
        d.assertNeverOffered(1, chan);
    }

    // ---------------------------------------------------------------- Mogmole

    @Test
    void mogmoleReturnsOncePerDuel() {
        RealDuel d = turn(1);
        CardInstance mole = d.monster("Mogmole", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, mole, "burrow");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mole));
        assertFalse(d.e.state().card(mole.uid).position().isAttack());
        CardInstance again = d.hand("Dark Hole", 0);
        d.activate(0, again);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mole), "une seule fois par Duel");
    }

    // ---------------------------------------------------------------- Tripod Fish

    @Test
    void tripodFishRaisesALevelWhenRevived() {
        RealDuel d = turn(1);
        CardInstance fish = d.grave("Tripod Fish", 0), ally = d.monster("7 Colored Fish", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, fish);
        d.passAll();
        option(d, 0);
        fire(d, fish, "swim", ally);
        d.settle();
        assertEquals(5, d.e.effectiveLevel(d.e.state().card(ally.uid)));
    }

    // ---------------------------------------------------------------- Forbidden Dress

    @Test
    void forbiddenDressProtectsAndWeakens() {
        RealDuel d = turn(1);
        CardInstance mine = d.monster("Judge Man", 0), dress = d.setCard("Forbidden Dress", 0);
        CardInstance hole = d.hand("Raigeki", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, dress, mine);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "ne peut pas être détruit");
        assertEquals(1600, d.atk(mine));
        CardInstance mst = d.hand("Exiled Force", 1);
        normal(d, 1, mst);
        d.settle();
        assertTrue(d.offer(1, mst).isEmpty() || !d.offer(1, mst).get().targetCandidates().contains(mine.uid), "non ciblable");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(2200, d.atk(mine));
    }

    // ---------------------------------------------------------------- Rage of the Deep Sea

    @Test
    void rageOfTheDeepSeaGrowsWithSeaMonstersInTheGraveyard() {
        RealDuel d = turn(1);
        CardInstance rage = d.monster("Rage of the Deep Sea", 0);
        assertEquals(0, d.atk(rage));
        d.grave("7 Colored Fish", 0);
        d.grave("Levia-Dragon - Daedalus", 0);
        d.grave("Gishki Reliever", 0);
        d.grave("Celtic Guardian", 0);
        d.grave("7 Colored Fish", 1);
        assertEquals(1500, d.atk(rage));
        assertEquals(1500, d.e.effectiveDef(d.e.state().card(rage.uid)));
    }
}
