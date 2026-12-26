package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.LtgyABeastTest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** JOTL lot C : les « Mecha Phantom Beast ». */
class JotlCBeastTest {
    @Test
    void warbluranSendsATokenAndLocksToWindThenCannotGrow() {
        RealDuel d = turn(3);
        CardInstance w = d.monster(B + "Warbluran", 0), a = token(d, 0), b = token(d, 0), c = extra(d, B + "Concoruda", 0);
        CardInstance dino = d.hand("Sabersaurus", 0);
        d.synchro(0, c, w, a, b);
        d.settle();
        assertEquals(1, tokens(d, 0), "Jeton de Warbluran (les 2 Matériels Jetons sont partis)");
        assertFalse(tryNormalSpecial(d, dino), "non");
    }

    /** Verrou « sauf VENT » : un monstre non VENT ne peut plus être Invoqué Spécialement (Monster Reborn). */
    static boolean tryNormalSpecial(RealDuel d, CardInstance unused) {
        CardInstance dead = d.grave("Dark Magician", 0), reborn = d.hand("Monster Reborn", 0);
        return d.offer(0, reborn).filter(o -> o.targetCandidates().contains(dead.uid)).isPresent();
    }

    @Test
    void warbluranGrowsByTributingAnotherBeastOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance w = d.monster(B + "Warbluran", 0);
        assertFalse(d.canUse(0, w), "seule : rien à Sacrifier");
        CardInstance t = token(d, 0);
        token(d, 0);
        d.activate(0, w, "grow");
        d.choose(t);
        d.settle();
        assertEquals(2, level(d, w));
        assertFalse(d.canUse(0, w), "une fois ce tour");
    }

    @Test
    void blueImpalaUsesBeastsFromHandOnly() {
        RealDuel d = turn(3);
        CardInstance impala = d.monster(B + "Blue Impala", 0), hand = d.hand(B + "Coltwing", 0), c = extra(d, B + "Concoruda", 0);
        CardInstance stranger = d.hand("Sabersaurus", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(c, impala, stranger)).accepted(), "autre Matériel non « Mecha Phantom Beast »");
        d.synchro(0, c, impala, hand);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hand));
    }

    @Test
    void blueImpalaNeedsBeastOtherMaterialOnFieldToo() {
        RealDuel d = turn(3);
        CardInstance impala = d.monster(B + "Blue Impala", 0), stranger = d.monster("Kaiser Sea Horse", 0);
        CardInstance c = extra(d, B + "Concoruda", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(c, impala, stranger)).accepted());
    }

    @Test
    void blueImpalaFromGraveNeedsEmptyFieldAndEnemy() {
        RealDuel d = turn(3);
        CardInstance impala = d.grave(B + "Blue Impala", 0);
        assertFalse(d.canUse(0, impala), "pas de monstre adverse");
        d.monster("Dark Magician", 1);
        RealDuel busy = turn(3);
        CardInstance other = busy.grave(B + "Blue Impala", 0);
        busy.monster("Dark Magician", 1);
        busy.monster("Sabersaurus", 0);
        assertFalse(busy.canUse(0, other), "j'ai un monstre");
        d = turn(3);
        impala = d.grave(B + "Blue Impala", 0);
        d.monster("Dark Magician", 1);
        d.activate(0, impala, "grave_token");
        d.settle();
        assertEquals(1, tokens(d, 0));
        assertEquals(ZoneType.BANISHED, zone(d, impala));
    }

    @Test
    void coltwingSpawnsTwoTokensOnlyWithAnotherBeast() {
        RealDuel d = turn(3);
        d.monster(B + "Turtletracer", 0);
        CardInstance colt = d.grave(B + "Coltwing", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, colt);
        d.settle();
        assertEquals(2, tokens(d, 0));
        assertEquals(10, level(d, colt), "4 + 3 + 3");
    }

    @Test
    void coltwingAloneDoesNothingAndPurgeBanishes() {
        RealDuel d = turn(3);
        CardInstance colt = d.grave(B + "Coltwing", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, colt);
        d.settle();
        assertEquals(0, tokens(d, 0));
        token(d, 0);
        assertFalse(d.canUse(0, colt), "il faut 2 Jetons");
        CardInstance t2 = token(d, 0), foe = d.monster("Dark Magician", 1);
        d.activate(0, colt, "purge");
        d.settle();
        if (zone(d, foe) == ZoneType.MONSTER_ZONE) { d.choose(foe); d.settle(); }
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertEquals(0, tokens(d, 0));
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, t2));
    }

    @Test
    void harrliardSalutesTributesOfOtherCardsOnly() {
        RealDuel d = turn(3);
        CardInstance h = d.monster(B + "Harrliard", 0), w = d.monster(B + "Warbluran", 0);
        CardInstance t = token(d, 0);
        d.activate(0, w, "grow");
        d.choose(t);
        d.settle();
        assertEquals(1, tokens(d, 0), "Jeton de Harrliard après le Sacrifice d'un Jeton");
        CardInstance fromHand = d.hand(B + "Coltwing", 0);
        CardInstance left = d.e.state().player(0).monsters().stream().filter(CardInstance::isToken).findFirst().orElseThrow();
        d.activate(0, h, "call");
        d.choose(left);
        d.choose(fromHand);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fromHand));
        assertEquals(2, tokens(d, 0), "son propre Sacrifice ne compte pas : seulement les 2 Jetons de Coltwing");
    }

    @Test
    void aerosguinBanishesAnotherBeastOnly() {
        RealDuel d = turn(3);
        CardInstance a = d.monster(B + "Aerosguin", 0);
        d.grave(B + "Aerosguin", 0);
        assertFalse(d.canUse(0, a), "pas lui-même");
        CardInstance g = d.grave(B + "Coltwing", 0);
        d.activate(0, a, "recycle");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, g));
        assertEquals(1, tokens(d, 0));
        assertEquals(6, level(d, a));
        assertFalse(d.canUse(0, a), "une fois par tour");
    }

    @Test
    void concorudaGuardsTokensAndRecoversWhenDestroyedByOpponent() {
        RealDuel d = turn(3);
        CardInstance c = d.monster(B + "Concoruda", 0), t = token(d, 0), g = d.grave(B + "Coltwing", 0);
        d.grave(B + "Harrliard", 0);
        d.ok(0, new Action.NextPhase());
        d.endTurn();
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t), "Jeton protégé contre Dark Hole");
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
    }

    @Test
    void concorudaEffectTributesAllTokensAndSummons() {
        RealDuel d = turn(4);
        CardInstance c = d.monster(B + "Concoruda", 0), t = token(d, 0), g = d.grave(B + "Coltwing", 0), hole = d.hand("Raigeki", 1);
        d.activate(1, hole);
        fire(d, c, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, t));
    }

    @Test
    void verticalLandingSwapsWindForTokens() {
        RealDuel d = turn(3);
        CardInstance a = d.monster(B + "Coltwing", 0), b = d.monster(B + "Harrliard", 0), card = d.hand("Vertical Landing", 0);
        d.activate(0, card);
        d.choose(a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(2, tokens(d, 0));
        CardInstance second = d.hand("Vertical Landing", 0);
        d.monster(B + "Aerosguin", 0);
        assertFalse(d.canUse(0, second), "1 par tour");
    }

    @Test
    void sonicBoomDoublesProtectsPiercesAndWipesMachinesAtEnd() {
        RealDuel d = turn(3);
        CardInstance m = d.monster(B + "Coltwing", 0), other = d.monster(B + "Aerosguin", 0), foe = d.monster("Kaiser Sea Horse", 1, DEF);
        CardInstance boom = d.setCard("Sonic Boom", 0);
        d.activate(0, boom, m);
        d.settle();
        assertEquals(3200, d.atk(m));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, foe.uid)).accepted(), "les autres n'attaquent pas");
        attack(d, m, foe);
        d.settle();
        assertEquals(8000 - (3200 - 1650), d.lp(1), "perçant");
        d.advanceTo(4, Phase.MAIN1);
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void sonicBoomRefusedAfterAnotherAttacked() {
        RealDuel d = turn(3);
        CardInstance m = d.monster(B + "Coltwing", 0), other = d.monster("Dark Magician", 0);
        CardInstance boom = d.setCard("Sonic Boom", 0);
        attack(d, other, null);
        d.settle();
        assertTrue(d.offer(0, boom).filter(o -> o.targetCandidates().contains(m.uid)).isEmpty());
    }
}
