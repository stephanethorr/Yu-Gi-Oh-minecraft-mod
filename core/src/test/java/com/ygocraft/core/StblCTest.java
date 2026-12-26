package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot C (STBL, STOR, DT04, Dragon Legion, DP10, promo) : Blackwing et divers. */
class StblCTest {
    static RealDuel start(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    static void clearDeck(RealDuel d, int p) {
        for (CardInstance c : List.copyOf(d.e.state().player(p).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
    }

    /** Carte monstre déjà équipée à {@code holder}. */
    static CardInstance equipped(RealDuel d, String name, CardInstance holder) {
        CardInstance c = d.setCard(name, holder.controller());
        c.setFaceUp(true);
        c.setEquippedTo(holder.uid);
        try {                       // le moteur retient les équipements dans sa propre table
            var f = d.e.getClass().getDeclaredField("equipBonus");
            f.setAccessible(true);
            @SuppressWarnings("unchecked") var map = (java.util.Map<Integer, int[]>) f.get(d.e);
            map.put(c.uid, new int[]{holder.uid, 0, 0});
        } catch (ReflectiveOperationException x) {
            throw new AssertionError(x);
        }
        return c;
    }

    static void select(RealDuel d, CardInstance... cards) { pick(d, cards); d.settle(); }

    // ------------------------------------------------------------------ Blackwing

    @Test
    void etesianBurnsWhenTheOpposingMonsterSurvives() {
        RealDuel d = start(3);
        CardInstance bora = d.monster("Blackwing - Bora the Spear", 0), wall = d.monster("Millennium Shield", 1, DEF),
                etesian = d.hand("Blackwing - Etesian of Two Swords", 0);
        attack(d, bora, wall);
        fire(d, etesian);
        d.settle();
        assertEquals(7000 - 0, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, etesian));
    }

    @Test
    void etesianNotOfferedWhenTheOpposingMonsterDiesOrTheBattlerIsNotABlackwing() {
        RealDuel d = start(3);
        CardInstance bora = d.monster("Blackwing - Bora the Spear", 0), weak = d.monster("Kuriboh", 1),
                etesian = d.hand("Blackwing - Etesian of Two Swords", 0);
        attack(d, bora, weak);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, etesian));
        CardInstance beaver = d.monster("Beaver Warrior", 0), wall = d.monster("Millennium Shield", 1, DEF);
        d.ok(0, new Action.DeclareAttack(beaver.uid, wall.uid));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, etesian));
    }

    @Test
    void etesianWorksWhenTheOpponentAttacksMyBlackwingAndItDies() {
        RealDuel d = start(4);
        CardInstance gale = d.monster("Blackwing - Gale the Whirlwind", 0), skull = d.monster("Summoned Skull", 1),
                etesian = d.hand("Blackwing - Etesian of Two Swords", 0);
        attack(d, skull, gale);
        fire(d, etesian);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gale));
        assertEquals(8000 - 1000, d.lp(1));
    }

    @Test
    void auroraIsSummonedByBanishingAndCopiesABlackwingSynchro() {
        RealDuel d = start(3);
        CardInstance aurora = d.hand("Blackwing - Aurora the Northern Lights", 0),
                gale = d.monster("Blackwing - Gale the Whirlwind", 0), beaver = d.monster("Beaver Warrior", 0),
                master = extra(d, "Blackwing Armor Master", 0);
        assertFalse(tryNormal(d, 0, aurora), "pas d'Invocation Normale");
        procedure(d, 0, aurora, gale, beaver);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, aurora));
        assertEquals(ZoneType.BANISHED, zone(d, gale));
        assertEquals(ZoneType.BANISHED, zone(d, beaver));
        d.activate(0, now(d, aurora));
        pick(d, master);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, master));
        assertEquals("Blackwing Armor Master", now(d, aurora).data.name());
        assertEquals(2500, d.atk(aurora));
        d.endTurn();
        assertEquals("Blackwing - Aurora the Northern Lights", now(d, aurora).data.name());
        assertEquals(0, d.atk(aurora));
    }

    @Test
    void auroraNeedsABlackwingTunerAndANonTuner() {
        RealDuel d = start(3);
        CardInstance aurora = d.hand("Blackwing - Aurora the Northern Lights", 0),
                bora = d.monster("Blackwing - Bora the Spear", 0), beaver = d.monster("Beaver Warrior", 0),
                revive = d.setCard("Call of the Haunted", 0);
        assertFalse(tryProcedure(d, 0, aurora, bora, beaver), "aucun Syntoniseur Blackwing");
        d.e.state().moveCard(aurora, ZoneType.GRAVEYARD, 0, -1);
        d.assertNeverOffered(0, revive);   // jamais Invocable autrement : aucune cible pour Appel de l'Être Hanté
    }

    @Test
    void abrolhosCannotBeSpecialSummonedAndBouncesInsteadOfDestroying() {
        RealDuel d = start(3);
        CardInstance abrolhos = d.monster("Blackwing - Abrolhos the Megaquake", 0), weak = d.monster("Beaver Warrior", 1);
        attack(d, abrolhos, weak);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, weak), "pas détruit : retourne en main");
        assertEquals(8000 - 1400, d.lp(1));
    }

    @Test
    void abrolhosDefenderSurvivesAndReturnsWhenAttacked() {
        RealDuel d = start(4);
        CardInstance abrolhos = d.monster("Blackwing - Abrolhos the Megaquake", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, abrolhos);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, skull));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, abrolhos));
    }

    @Test
    void abrolhosSweepsSpellsAndTrapsForExactly1000Atk() {
        RealDuel d = start(3);
        CardInstance abrolhos = d.monster("Blackwing - Abrolhos the Megaquake", 0), a = d.setCard("Mirror Force", 1),
                b = d.setCard("Dark Hole", 1), mine = d.setCard("Dark Hole", 0);
        d.activate(0, abrolhos);
        d.settle();
        assertEquals(1600, d.atk(abrolhos));
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
        d.setCard("Mirror Force", 1);
        assertFalse(d.canUse(0, abrolhos), "une fois par tour");
    }

    @Test
    void blackbackRevivesAndForbidsNormalSummons() {
        RealDuel d = start(3);
        CardInstance bora = d.grave("Blackwing - Bora the Spear", 0), big = d.grave("Blackwing - Abrolhos the Megaquake", 0),
                trap = d.setCard("Blackback", 0), beaver = d.hand("Beaver Warrior", 0);
        assertThrows(AssertionError.class, () -> d.activate(0, trap, big));
        d.activate(0, trap, bora);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bora));
        assertFalse(tryNormal(d, 0, beaver));
    }

    @Test
    void blackbackRefusedAfterANormalSummon() {
        RealDuel d = start(3);
        d.grave("Blackwing - Bora the Spear", 0);
        CardInstance trap = d.setCard("Blackback", 0), beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, beaver);
        d.settle();
        assertFalse(d.canUse(0, trap));
    }

    @Test
    void boobytrapPunishesAnOpposingDestructionWithABlackwing() {
        RealDuel d = start(2);
        d.monster("Blackwing - Bora the Spear", 0);
        CardInstance trap = d.setCard("Blackwing - Boobytrap", 0), mst = d.hand("Mystical Space Typhoon", 1);
        int hand = d.handSize(0);
        d.activate(1, mst, trap);
        d.settle();
        assertEquals(7000, d.lp(1));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void boobytrapSilentWithoutBlackwingOrFromItsOwnController() {
        RealDuel d = start(2);
        CardInstance trap = d.setCard("Blackwing - Boobytrap", 0), mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, trap);
        d.settle();
        assertEquals(8000, d.lp(1));

        RealDuel o = start(1);
        o.monster("Blackwing - Bora the Spear", 0);
        CardInstance own = o.setCard("Blackwing - Boobytrap", 0), mine = o.hand("Mystical Space Typhoon", 0);
        o.activate(0, mine, own);
        o.settle();
        assertEquals(8000, o.lp(1));
    }

    @Test
    void boreasProtectsTheAttackerAndDestroysTheOtherMonster() {
        RealDuel d = start(3);
        CardInstance boreas = d.grave("Blackwing - Boreas the Sharp", 0), bora = d.monster("Blackwing - Bora the Spear", 0),
                skull = d.monster("Summoned Skull", 1);
        d.activate(0, boreas, bora);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, boreas));
        attack(d, bora, skull);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bora));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }

    @Test
    void brisoteNeedsTwoBlackwingsDestroyedThisTurn() {
        RealDuel d = start(3);
        CardInstance brisote = d.hand("Blackwing - Brisote the Tailwind", 0);
        d.monster("Blackwing - Bora the Spear", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        assertFalse(tryProcedure(d, 0, brisote));
        d.monster("Blackwing - Gale the Whirlwind", 0);
        d.activate(0, hole);
        d.settle();
        procedure(d, 0, brisote);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, brisote));
    }

    @Test
    void brisoteGains600AsSynchroMaterial() {
        RealDuel d = start(3);
        CardInstance brisote = d.monster("Blackwing - Brisote the Tailwind", 0), gale = d.monster("Blackwing - Gale the Whirlwind", 0),
                silver = extra(d, "Stardust Dragon", 0);
        procedure(d, 0, silver, gale, brisote);
        d.settle();
        assertEquals(8600, d.lp(0));
    }

    @Test
    void calimaRevivesASynchroUntilTheEndOfTheBattlePhase() {
        RealDuel d = start(4);
        CardInstance calima = d.grave("Blackwing - Calima the Haze", 0), gaia = d.grave("Gaia Knight, the Force of Earth", 0);
        d.e.state().card(gaia.uid).markProperlySummoned();
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        d.activate(0, calima, gaia);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gaia));
        d.advanceTo(4, Phase.MAIN2);
        assertEquals(ZoneType.BANISHED, zone(d, gaia));
    }

    @Test
    void calimaNotUsableWithMonstersOrInMyTurn() {
        RealDuel d = start(3);
        CardInstance calima = d.grave("Blackwing - Calima the Haze", 0), gaia = d.grave("Gaia Knight, the Force of Earth", 0);
        d.e.state().card(gaia.uid).markProperlySummoned();
        d.toBattle(3);
        assertFalse(d.canUse(0, calima));
    }

    @Test
    void blackboostBanishesTwoBlackwingTunersToDrawTwo() {
        RealDuel d = start(1);
        CardInstance trap = d.setCard("Blackboost", 0), a = d.monster("Blackwing - Gale the Whirlwind", 0);
        assertFalse(d.canUse(0, trap), "un seul Syntoniseur");
        CardInstance b = d.monster("Blackwing - Gale the Whirlwind", 0);
        d.activate(0, trap);
        select(d, a, b);
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(2, d.handSize(0));
    }

    // ------------------------------------------------------------------ Terminal World, Vanity, Defenders

    @Test
    void terminalWorldSkipsMainPhase2ForBothPlayers() {
        RealDuel d = start(3);
        CardInstance world = d.hand("Terminal World", 0);
        d.activate(0, world);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertNotEquals(Phase.MAIN2, d.e.state().phase());
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        d.ok(1, new Action.NextPhase());
        d.passAll();
        assertNotEquals(Phase.MAIN2, d.e.state().phase());
    }

    @Test
    void terminalWorldOnlyInMainPhase1() {
        RealDuel d = start(3);
        CardInstance world = d.setCard("Terminal World", 0);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        assertFalse(d.canUse(0, world));
    }

    @Test
    void vanitysEmptinessLocksSpecialSummonsThenBreaks() {
        RealDuel d = start(3);
        CardInstance vanity = d.setCard("Vanity's Emptiness", 0), reborn = d.hand("Monster Reborn", 1),
                skull = d.grave("Summoned Skull", 0), beaver = d.monster("Beaver Warrior", 0), hole = d.hand("Dark Hole", 0);
        vanity.setFaceUp(true);
        CardInstance mine = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, mine));
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, vanity), "une carte du Terrain est allée à mon Cimetière");
        assertTrue(d.canUse(0, mine));
    }

    @Test
    void vanityIgnoresCardsSentFromTheHandOrToTheOpposingGraveyard() {
        RealDuel d = start(2);
        CardInstance vanity = d.setCard("Vanity's Emptiness", 0);
        vanity.setFaceUp(true);
        d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, vanity));
    }

    @Test
    void defendersIntersectFlipsDefendersToAttackAndNegatesThem() {
        RealDuel d = start(3);
        CardInstance trap = d.setCard("Defenders Intersect", 0), bug = d.monster("Man-Eater Bug", 1, DOWN),
                shield = d.monster("Millennium Shield", 1, DEF), mine = d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, trap), "hors Battle Phase");
        d.toBattle(3);
        d.activate(0, trap);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, bug).position());
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, shield).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "l'effet Flip est annulé");
    }

    // ------------------------------------------------------------------ STBL divers

    @Test
    void ranshinBanishesAMonsterWhenTheOpponentSendsIt() {
        RealDuel d = start(2);
        CardInstance ranshin = d.monster("Anarchist Monk Ranshin", 0), skull = d.grave("Summoned Skull", 1),
                fissure = d.hand("Fissure", 1);
        d.activate(1, fissure);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ranshin));
        assertEquals(ZoneType.BANISHED, zone(d, skull));
    }

    @Test
    void ranshinSilentWhenItsControllerDestroysIt() {
        RealDuel d = start(1);
        d.monster("Anarchist Monk Ranshin", 0);
        CardInstance skull = d.grave("Summoned Skull", 1), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }

    @Test
    void rescueWarriorTakesNoDamageAndRecoversMyMonster() {
        RealDuel d = start(3);
        CardInstance rescue = d.monster("Rescue Warrior", 0), skull = d.monster("Summoned Skull", 1),
                mine = d.monster("Beaver Warrior", 0);
        d.e.state().moveCard(mine, ZoneType.MONSTER_ZONE, 1, d.e.state().player(1).freeMonsterZone());
        mine.setPosition(ATK);
        attack(d, rescue, skull);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, rescue));
        assertEquals(0, now(d, mine).controller());
    }

    @Test
    void gaiaDrakeMaterialsAndMonsterImmunity() {
        var drake = RealDuel.card("Gaia Drake, the Universal Force");
        var gaia = RealDuel.card("Gaia Knight, the Force of Earth");
        var stardust = RealDuel.card("Stardust Dragon");
        assertTrue(MaterialRules.fusion(drake, List.of(gaia, gaia)));
        assertFalse(MaterialRules.fusion(drake, List.of(gaia, stardust)), "Synchro à Effet");
        assertFalse(MaterialRules.fusion(drake, List.of(gaia, RealDuel.card("Beaver Warrior"))));
        RealDuel d = start(2);
        CardInstance card = d.monster("Gaia Drake, the Universal Force", 0), exiled = d.monster("Exiled Force", 1),
                beaver = d.monster("Beaver Warrior", 0), hole = d.hand("Dark Hole", 1);
        d.activate(1, exiled, beaver);
        d.settle();
        CardInstance again = d.monster("Exiled Force", 1);
        assertFalse(d.canUse(1, again), "Gaia Drake seul : non ciblable par un effet de monstre");
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, card), "une Magie le détruit");
    }

    @Test
    void bigOneWarriorSendsALevel1ToSummonItself() {
        RealDuel d = start(1);
        CardInstance big = d.hand("Big One Warrior", 0), kuriboh = d.hand("Kuriboh", 0), beaver = d.hand("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, d.hand("Big One Warrior", 1), beaver));
        procedure(d, 0, big, kuriboh);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        assertEquals(ZoneType.GRAVEYARD, zone(d, kuriboh));
    }

    @Test
    void maleficWorldReplacesTheNormalDraw() {
        RealDuel d = start(1);
        CardInstance world = d.hand("Malefic World", 0);
        d.activate(0, world);
        d.settle();
        clearDeck(d, 0);
        for (String n : List.of("Malefic Cyber End Dragon", "Malefic Blue-Eyes White Dragon", "Malefic Stardust Dragon")) d.deck(n, 0);
        d.deck("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.toTrigger(world);
        fire(d, world);
        d.settle();
        assertEquals(1, d.handSize(0));
        assertTrue(d.e.state().player(0).hand().getFirst().data.name().startsWith("Malefic"));
    }

    @Test
    void brisoteStillCountsADestroyedBlackwingThatLeftTheGraveyard() {
        RealDuel d = start(3);
        CardInstance brisote = d.hand("Blackwing - Brisote the Tailwind", 0);
        CardInstance a = d.monster("Blackwing - Bora the Spear", 0);
        d.monster("Blackwing - Gale the Whirlwind", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.e.state().moveCard(a, ZoneType.BANISHED, 0, -1);
        procedure(d, 0, brisote);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, brisote));
    }

}
