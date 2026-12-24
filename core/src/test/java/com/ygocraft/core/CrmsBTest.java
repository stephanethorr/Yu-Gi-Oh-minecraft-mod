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

/** Crimson Crisis, lot B. */
class CrmsBTest {
    private static final String GALE = "Blackwing - Gale the Whirlwind", BORA = "Blackwing - Bora the Spear",
            SIROCCO = "Blackwing - Sirocco the Dawn", ARMOR = "Blackwing Armor Master", WING = "Beaver Warrior";

    private static long tokens(RealDuel d, int p) {
        return d.e.state().player(p).monsters().stream().filter(c -> c.data.name().equals("Kuriboh Token")).count();
    }

    @Test
    void idoForbidsAllSummonsAndOnlyOneCanBeControlled() {
        RealDuel d = turn(3);
        CardInstance ido = d.monster("Ido the Supreme Magical Force", 0);
        CardInstance beaver = d.hand(WING, 0);
        assertFalse(tryNormal(d, 0, beaver));
        CardInstance gale = d.hand(BORA, 0);
        d.monster(GALE, 0);
        assertFalse(tryProcedure(d, 0, gale));
        d.ok(0, new Action.SetSpellTrap(d.hand("Jar of Greed", 0).uid));
        CardInstance second = d.monster("Ido the Supreme Magical Force", 0);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertNotEquals(zone(d, ido), zone(d, second), "un seul face recto");
    }

    @Test
    void idoReturnsAtTheNextTurnsStandbyAndDestroysYourOtherMonsters() {
        RealDuel d = turn(3);
        CardInstance ido = d.monster("Ido the Supreme Magical Force", 0), beaver = d.monster(WING, 0), foe = d.monster(WING, 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ido));
        CardInstance later = d.monster(WING, 0), theirs = d.monster(WING, 1);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ido));
        assertEquals(ZoneType.GRAVEYARD, zone(d, later));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs), "seulement les vôtres");
    }

    @Test
    void idoDestroyedByBattleStaysInTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance ido = d.monster("Ido the Supreme Magical Force", 1), skull = d.monster("Summoned Skull", 0);
        attack(d, skull, ido);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, ido));
    }

    @Test
    void makiuDestroysWeakDefendersAndForbidsTheBattlePhase() {
        RealDuel d = turn(3);
        CardInstance skull = d.monster("Summoned Skull", 0), weak = d.monster(WING, 1, DOWN), strong = d.monster("Big Shield Gardna", 1, DEF);
        CardInstance makiu = d.hand("Makiu, the Magical Mist", 0);
        d.activate(0, makiu, skull);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, strong), "DEF 2600 > 2500");
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void makiuNeedsASummonedSkullOrThunderAndNoEarlierBattlePhase() {
        RealDuel d = turn(3);
        d.monster(WING, 0);
        d.monster(WING, 1);
        CardInstance makiu = d.hand("Makiu, the Magical Mist", 0);
        assertFalse(d.canUse(0, makiu));
        d.monster("Summoned Skull", 0);
        assertTrue(d.canUse(0, makiu));
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        assertFalse(d.canUse(0, makiu));
    }

    @Test
    void arcaneBarrierCountsAndDraws() {
        RealDuel d = turn(3);
        CardInstance barrier = d.setCard("Arcane Barrier", 0);
        barrier.setFaceUp(true);
        CardInstance a = d.monster("Breaker the Magical Warrior", 0), b = d.monster("Breaker the Magical Warrior", 1),
                keeper = d.monster("Breaker the Magical Warrior", 0);
        assertFalse(d.canUse(0, barrier), "aucun compteur");
        d.activate(0, d.hand("Fissure", 0));
        d.settle();
        assertEquals(1, d.e.viewFor(0).markersOf(barrier.uid).stream().mapToInt(m -> m.value()).sum(), "un Magicien détruit");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(2, d.e.viewFor(0).markersOf(barrier.uid).stream().mapToInt(m -> m.value()).sum(), "destruction simultanée = 1");
        CardInstance caster = d.monster("Breaker the Magical Warrior", 0);
        int hand = d.handSize(0);
        d.activate(0, barrier);
        d.settle();
        assertEquals(hand + 2, d.handSize(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, barrier));
        assertEquals(ZoneType.GRAVEYARD, zone(d, caster));
    }

    @Test
    void arcaneApprenticeSearchesAssaultModeWhenUsedForASynchro() {
        RealDuel d = turn(3);
        CardInstance app = d.monster("Arcane Apprentice", 0), other = d.monster("Disenchanter", 0);
        CardInstance mode = onDeck(d, "Assault Mode Activate", 0);
        CardInstance synchro = extra(d, "Arcanite Magician", 0);
        procedure(d, 0, synchro, app, other);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
        fire(d, app);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mode));
    }

    @Test
    void nightWingSorceressLetsAssaultModeBeActivatedTheTurnItIsSet() {
        RealDuel d = turn(3);
        d.monster("Stardust Dragon", 0);
        onDeck(d, "Stardust Dragon/Assault Mode", 0);
        CardInstance mode = d.hand("Assault Mode Activate", 0);
        d.ok(0, new Action.SetSpellTrap(mode.uid));
        assertFalse(d.canUse(0, mode));
        d.monster("Night Wing Sorceress", 1);
        assertFalse(d.canUse(0, mode), "seulement pour son contrôleur");
        d.monster("Night Wing Sorceress", 0);
        var rules = d.e.activatable(0).stream().anyMatch(a -> a.uid() == mode.uid);
        assertEquals(RealDuel.scripts().effectsOf(RealDuel.card("Assault Mode Activate").id()).isEmpty(), !rules,
                "proposé dès que la carte a son script (lot A)");
    }

    @Test
    void violetWitchSearchesAPlantWhenKilledInBattle() {
        RealDuel d = turn(3);
        CardInstance witch = d.monster("Violet Witch", 1), skull = d.monster("Summoned Skull", 0);
        CardInstance plant = onDeck(d, "Lord Poison", 1), heavy = onDeck(d, "Tytannial, Princess of Camellias", 1);
        attack(d, skull, witch);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, plant));
        assertEquals(ZoneType.DECK, zone(d, heavy));
    }

    @Test
    void galeIsSpecialSummonedWithAnotherBlackwingAndHalves() {
        RealDuel d = turn(3);
        CardInstance gale = d.hand(GALE, 0), foe = d.monster("Summoned Skull", 1);
        assertFalse(tryProcedure(d, 0, gale));
        d.monster(GALE, 0);
        assertFalse(tryProcedure(d, 0, gale), "un autre Mistral ne suffit pas");
        d.monster(BORA, 0);
        procedure(d, 0, gale);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gale));
        d.activate(0, gale, foe);
        d.settle();
        assertEquals(1250, d.atk(foe));
        assertEquals(600, d.e.effectiveDef(now(d, foe)));
        assertFalse(d.canUse(0, gale), "une fois par tour");
    }

    @Test
    void boraPiercesAndComesWithAnotherBlackwing() {
        RealDuel d = turn(3);
        CardInstance bora = d.hand(BORA, 0);
        assertFalse(tryProcedure(d, 0, bora));
        d.monster(GALE, 0);
        procedure(d, 0, bora);
        d.settle();
        CardInstance wall = d.monster(WING, 1, DEF);
        attack(d, bora, wall);
        d.settle();
        assertEquals(8000 - 200, d.lp(1));
    }

    @Test
    void siroccoIsSummonedOrSetWithoutTributeAndGathersAtk() {
        RealDuel d = turn(3);
        CardInstance sirocco = d.hand(SIROCCO, 0);
        assertFalse(tryNormal(d, 0, sirocco));
        d.monster(WING, 1);
        assertTrue(d.submit(0, new Action.SetMonster(sirocco.uid, List.of())).accepted());

        d = turn(3);
        d.monster(WING, 1);
        sirocco = d.hand(SIROCCO, 0);
        normal(d, 0, sirocco);
        d.settle();
        CardInstance bora = d.monster(BORA, 0), gale = d.monster(GALE, 0), foeWing = d.monster(BORA, 1);
        d.activate(0, sirocco, bora);
        d.settle();
        assertEquals(1700 + 2000 + 1300 + 1700, d.atk(bora));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(gale.uid, foeWing.uid)).accepted());
        attack(d, bora, foeWing);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1700, d.atk(bora));
    }

    @Test
    void armorMasterNeedsABlackwingTunerAndShieldsItsController() {
        RealDuel d = turn(3);
        CardInstance armor = extra(d, ARMOR, 0);
        CardInstance tuner = d.monster("Junk Synchron", 0), bora = d.monster(BORA, 0);
        assertFalse(d.e.synchroOptions(0).stream().anyMatch(a -> a.extraUid() == armor.uid));
        CardInstance gale = d.monster(GALE, 0);
        procedure(d, 0, armor, gale, bora);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, armor));
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, armor, big);
        fire(d, armor);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, armor));
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.activate(0, armor);
        d.settle();
        assertEquals(0, d.atk(big));
        assertEquals(0, d.e.effectiveDef(now(d, big)));
        assertFalse(d.canUse(0, armor), "plus de compteur");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3000, d.atk(big));
    }

    @Test
    void raptorWingStrikeSwapsABlackwing() {
        RealDuel d = turn(3);
        CardInstance strike = d.hand("Raptor Wing Strike", 0);
        onDeck(d, BORA, 0);
        assertFalse(d.canUse(0, strike), "aucun Aile Noire contrôlé");
        CardInstance gale = d.monster(GALE, 0);
        int hand = d.handSize(0);
        d.activate(0, strike);
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(0, new Action.Select(s.candidates().subList(0, 1)));
        d.settle();
        assertNull(d.onField(0, GALE));
        assertEquals(hand, d.handSize(0), "Attaque jouée, 1 monstre ajouté");
        assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().startsWith("Blackwing")));
    }

    @Test
    void multiplyFillsTheBoardWithTokensThatCannotBeTributed() {
        RealDuel d = turn(3);
        CardInstance multiply = d.hand("Multiply", 0);
        assertFalse(d.canUse(0, multiply));
        CardInstance kuriboh = d.monster("Kuriboh", 0);
        d.monster(WING, 0);
        d.activate(0, multiply);
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(0, new Action.Select(s.candidates().subList(0, 1)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, kuriboh));
        assertEquals(4, tokens(d, 0));
        CardInstance token = d.e.state().player(0).monsters().stream().filter(c -> c.data.name().equals("Kuriboh Token")).findFirst().orElseThrow();
        assertEquals(DEF, token.position());
        assertFalse(d.submit(0, new Action.NormalSummon(d.hand(SIROCCO, 0).uid, List.of(token.uid))).accepted());
    }

    @Test
    void tethysDrawsAgainWhenAFairyIsDrawn() {
        RealDuel d = turn(2);
        d.monster("Tethys, Goddess of Light", 0);
        onDeck(d, WING, 0);
        CardInstance fairy = d.e.state().moveCard(onDeck(d, "Shining Angel", 0), ZoneType.DECK, 0, 0);
        CardInstance tethys = d.onField(0, "Tethys, Goddess of Light");
        int hand = d.handSize(0);
        fire(d, tethys);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, fairy));
        assertEquals(hand + 2, d.handSize(0), "pioche + 1");
    }

    @Test
    void botsPlayTheLot() {
        String[] cards = {"Blackwing - Gale the Whirlwind", "Blackwing - Bora the Spear", "Blackwing - Sirocco the Dawn", "Blackwing - Shura the Blue Flame", "Raptor Wing Strike", "Ido the Supreme Magical Force", "Makiu, the Magical Mist", "Summoned Skull", "Arcane Barrier", "Arcane Apprentice", "Night Wing Sorceress", "Violet Witch", "Multiply", "Kuriboh", "Tethys, Goddess of Light", "Shining Angel", "Disenchanter", "Dark Hole", "Mirror Force", "Fissure"};
        FocusFuzzTest.run(120, 810001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of(RealDuel.card("Blackwing Armor Master").id(),
                    RealDuel.card("Blackwing Armed Wing").id(), RealDuel.card("Arcanite Magician").id()));
        });
    }

    @Test
    void arcaneBarrierStopsAtFourCounters() {
        RealDuel d = turn(3);
        CardInstance barrier = d.setCard("Arcane Barrier", 0);
        barrier.setFaceUp(true);
        for (int i = 0; i < 5; i++) {
            d.monster("Breaker the Magical Warrior", 1);
            d.activate(0, d.hand("Fissure", 0));
            d.settle();
        }
        assertEquals(4, d.e.viewFor(0).markersOf(barrier.uid).stream().mapToInt(m -> m.value()).sum());
    }

    @Test
    void siroccoGathersOnlyInMainPhase1() {
        RealDuel d = turn(3);
        CardInstance sirocco = d.monster(SIROCCO, 0);
        d.monster(BORA, 0);
        assertTrue(d.canUse(0, sirocco));
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        assertFalse(d.canUse(0, sirocco));
    }

    @Test
    void tethysMustStillBeFaceUpWhenItResolves() {
        RealDuel d = turn(2);
        CardInstance tethys = d.monster("Tethys, Goddess of Light", 0);
        onDeck(d, WING, 0);
        d.e.state().moveCard(onDeck(d, "Shining Angel", 0), ZoneType.DECK, 0, 0);
        int hand = d.handSize(0);
        fire(d, tethys);
        d.e.state().moveCard(tethys, ZoneType.GRAVEYARD, 0, -1);
        d.settle();
        assertEquals(hand + 1, d.handSize(0), "seulement la pioche normale");
    }
}
