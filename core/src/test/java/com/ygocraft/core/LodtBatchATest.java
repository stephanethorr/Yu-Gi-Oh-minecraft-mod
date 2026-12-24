package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.LodtKit.*;
import static com.ygocraft.core.PgdBatchDTest.fire;
import static org.junit.jupiter.api.Assertions.*;

/** LODT, lot A : Arcana Force. Light Barrier permet de choisir Face ou Pile (le lancer réel est testé à part). */
class LodtBatchATest {

    private static final String HEADS = "ygocraft.option.heads", TAILS = "ygocraft.option.tails";

    /** Invoque normalement avec Light Barrier et choisit le résultat. */
    private static CardInstance arcana(RealDuel d, String name, String face, CardInstance... tributes) {
        field(d, "Light Barrier", 0);
        CardInstance c = d.hand(name, 0);
        summon(d, c, tributes);
        option(d, face);
        d.settle();
        return c;
    }

    @Test
    void theCoinIsTossedWithoutLightBarrier() {
        RealDuel d = new RealDuel();
        CardInstance c = d.hand("Arcana Force 0 - The Fool", 0);
        summon(d, c);
        d.settle();
        assertEquals(1, d.events(com.ygocraft.engine.event.DuelEvent.CoinTossed.class).size());
    }

    @Test
    void foolHeadsNegatesYourOwnTargetingAndCannotBeDestroyedInBattle() {
        RealDuel d = new RealDuel();
        CardInstance fool = arcana(d, "Arcana Force 0 - The Fool", HEADS);
        CardInstance axe = d.hand("Axe of Despair", 0);
        d.activate(0, axe, fool);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, axe));
        assertEquals(0, d.atk(fool));
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        attack(d, 1, foe, fool);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fool));
    }

    @Test
    void foolTailsNegatesOpponentTargeting() {
        RealDuel d = new RealDuel();
        CardInstance fool = arcana(d, "Arcana Force 0 - The Fool", TAILS);
        CardInstance axe = d.hand("Axe of Despair", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, axe, fool);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, axe));
    }

    @Test
    void magicianHeadsDoublesItsOriginalAtkOnASpell() {
        RealDuel d = new RealDuel();
        CardInstance m = arcana(d, "Arcana Force I - The Magician", HEADS);
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        d.settle();
        assertEquals(2200, d.atk(m));
    }

    @Test
    void magicianTailsGivesTheOpponent500() {
        RealDuel d = new RealDuel();
        arcana(d, "Arcana Force I - The Magician", TAILS);
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        d.settle();
        assertEquals(8500, d.lp(1));
    }

    @Test
    void empressHeadsSummonsAnArcanaWhenTheOpponentSummons() {
        RealDuel d = new RealDuel();
        arcana(d, "Arcana Force III - The Empress", HEADS);
        CardInstance other = d.hand("Arcana Force IV - The Emperor", 0), foe = d.hand("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(trySummon(d, 1, foe));
        fire(d, d.e.state().player(0).monsters().getFirst(), "empress_h");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void empressTailsMakesYouSendACard() {
        RealDuel d = new RealDuel();
        arcana(d, "Arcana Force III - The Empress", TAILS);
        CardInstance foe = d.hand("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        int hand = d.handSize(0);
        assertTrue(trySummon(d, 1, foe));
        d.settle();
        assertEquals(hand - 1, d.handSize(0));
    }

    @Test
    void emperorBoostsOrWeakensArcanaForce() {
        RealDuel d = new RealDuel();
        CardInstance e = arcana(d, "Arcana Force IV - The Emperor", HEADS);
        CardInstance other = d.monster("Arcana Force 0 - The Fool", 0);
        assertEquals(1900, d.atk(e));
        assertEquals(500, d.atk(other));
    }

    @Test
    void emperorTails() {
        RealDuel d = new RealDuel();
        CardInstance e = arcana(d, "Arcana Force IV - The Emperor", TAILS);
        assertEquals(900, d.atk(e));
    }

    @Test
    void loversHeadsCountsAsTwoTributesForArcanaForce() {
        RealDuel d = new RealDuel();
        CardInstance lovers = arcana(d, "Arcana Force VI - The Lovers", HEADS);
        CardInstance moon = d.hand("Arcana Force XVIII - The Moon", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(trySummon(d, 0, moon, lovers));
    }

    @Test
    void loversTailsForbidsTributeSummoningArcanaForce() {
        RealDuel d = new RealDuel();
        CardInstance lovers = arcana(d, "Arcana Force VI - The Lovers", TAILS);
        CardInstance t = d.hand("Arcana Force XIV - Temperance", 0), normal = d.hand("Summoned Skull", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(trySummon(d, 0, t, lovers));
        assertTrue(trySummon(d, 0, normal, lovers));
    }

    @Test
    void chariotHeadsRevivesItsVictimOnYourSide() {
        RealDuel d = new RealDuel();
        CardInstance chariot = arcana(d, "Arcana Force VII - The Chariot", HEADS), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, 0, chariot, foe);
        fire(d, chariot, "chariot_h");
        d.settle();
        assertEquals(0, at(d, foe).controller());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    @Test
    void chariotTailsGoesToTheOpponent() {
        RealDuel d = new RealDuel();
        CardInstance chariot = arcana(d, "Arcana Force VII - The Chariot", TAILS);
        assertEquals(1, at(d, chariot).controller());
    }

    @Test
    void temperanceHeadsHalvesYourBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance t = arcana(d, "Arcana Force XIV - Temperance", HEADS, d.monster("Beaver Warrior", 0));
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, skull, t);
        d.settle();
        assertEquals(8000 - 50, d.lp(0));
    }

    @Test
    void temperanceTailsHalvesTheOpponentsDamage() {
        RealDuel d = new RealDuel();
        CardInstance t = arcana(d, "Arcana Force XIV - Temperance", TAILS, d.monster("Beaver Warrior", 0));
        d.toBattle(3);
        attack(d, 0, t, null);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
    }

    @Test
    void temperanceInHandPreventsBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance t = d.hand("Arcana Force XIV - Temperance", 0), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, skull, null);
        d.untilOffered(0, t);
        d.activate(0, t);
        d.settle();
        assertEquals(8000, d.lp(0));
    }

    @Test
    void moonHeadsMakesATokenAtStandby() {
        RealDuel d = new RealDuel();
        CardInstance moon = arcana(d, "Arcana Force XVIII - The Moon", HEADS, d.monster("Beaver Warrior", 0), d.monster("Beaver Warrior", 0));
        d.toTrigger(moon);
        fire(d, moon, "moon_h");
        d.settle();
        assertNotNull(d.onField(0, "Moon Token") != null ? d.onField(0, "Moon Token") : d.e.state().player(0).monsters().stream()
                .filter(c -> c.data.name().equals("Moon Token")).findFirst().orElse(null));
    }

    @Test
    void moonTailsGivesAMonsterAwayAtYourEndPhase() {
        RealDuel d = new RealDuel();
        arcana(d, "Arcana Force XVIII - The Moon", TAILS, d.monster("Beaver Warrior", 0), d.monster("Beaver Warrior", 0));
        toEnd(d, 1);
        assertEquals(0, d.e.state().player(0).monsters().size());
        assertEquals(1, d.e.state().player(1).monsters().size());
    }

    @Test
    void worldHeadsSkipsTheOpponentsTurn() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0), x = d.monster("Beaver Warrior", 0),
                y = d.monster("Beaver Warrior", 0), z = d.monster("Beaver Warrior", 0);
        CardInstance world = arcana(d, "Arcana Force XXI - The World", HEADS, a, b);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new com.ygocraft.engine.action.Action.NextPhase());
        d.toTrigger(world);
        fire(d, world, "world_h");
        pick(d, x, y);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(0, d.e.state().turnPlayer(), "le tour adverse est sauté");
    }

    @Test
    void worldTailsReturnsTheTopCardOfTheirGraveyard() {
        RealDuel d = new RealDuel();
        arcana(d, "Arcana Force XXI - The World", TAILS, d.monster("Beaver Warrior", 0), d.monster("Beaver Warrior", 0));
        CardInstance last = d.grave("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, last));
    }

    @Test
    void darkRulerAttacksTwiceThenRestsInDefense() {
        RealDuel d = new RealDuel();
        CardInstance ruler = d.hand("Arcana Force EX - The Dark Ruler", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0), c = d.monster("Beaver Warrior", 0);
        CardInstance x = d.monster("Beaver Warrior", 1), y = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        field(d, "Light Barrier", 0);
        procedure(d, ruler);
        pick(d, a, b, c);
        option(d, "ygocraft.option.attack");
        option(d, HEADS);
        d.settle();
        d.ok(0, new com.ygocraft.engine.action.Action.NextPhase());
        d.settle();
        attack(d, 0, ruler, x);
        d.settle();
        attack(d, 0, ruler, y);
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, position(d, ruler), "après la 2e attaque");
    }

    @Test
    void darkRulerTailsDestroysEverythingWhenDestroyed() {
        RealDuel d = new RealDuel();
        field(d, "Light Barrier", 0);
        CardInstance ruler = d.hand("Arcana Force EX - The Dark Ruler", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0), c = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1), hole = d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        procedure(d, ruler);
        pick(d, a, b, c);
        option(d, "ygocraft.option.attack");
        option(d, TAILS);
        d.settle();
        CardInstance raigeki = d.hand("Fissure", 1);
        foe.setPosition(BattlePosition.FACE_UP_ATTACK);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, raigeki);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ruler));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
    }

    /** Trouvé par le fuzz : 5 monstres sous Kaiser Colosseum (limite 2), en envoyer 3 n'en laisse pas la place d'un nouveau. */
    @Test
    void darkRulerProcedureRespectsKaiserColosseum() {
        RealDuel d = new RealDuel();
        CardInstance ruler = d.hand("Arcana Force EX - The Dark Ruler", 0);
        for (int i = 0; i < 5; i++) d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        field(d, "Kaiser Colosseum", 1);
        assertTrue(d.offer(0, ruler).isEmpty(), "3 envoyés, 2 restants : la limite de 2 est atteinte");
    }

    @Test
    void lightBarrierGainsLpFromArcanaVictims() {
        RealDuel d = new RealDuel();
        CardInstance e = d.monster("Arcana Force IV - The Emperor", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        field(d, "Light Barrier", 0);
        attack(d, 0, e, foe);
        d.settle();
        assertEquals(8000 + 1200, d.lp(0));
    }

    @Test
    void reversalOfFateFlipsTheCoin() {
        RealDuel d = new RealDuel();
        CardInstance e = arcana(d, "Arcana Force IV - The Emperor", TAILS), r = d.setCard("Reversal of Fate", 0);
        d.activate(0, r, e);
        d.settle();
        assertEquals(1900, d.atk(e));
    }

    @Test
    void arcanaCallBorrowsTheEffectUntilTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance fool = arcana(d, "Arcana Force I - The Magician", HEADS), grave = d.grave("Arcana Force IV - The Emperor", 0);
        CardInstance call = d.setCard("Arcana Call", 0);
        d.activate(0, call, fool, grave);
        d.settle();
        assertEquals(1600, d.atk(fool));
        assertEquals(ZoneType.BANISHED, zone(d, grave));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1100, d.atk(fool));
    }
}
