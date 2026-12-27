package com.ygocraft.core;

import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.LvalFTest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Legacy of the Valiant : vérification croisée (bugs trouvés). */
class LvalVTest {
    /** « While this card is in your GY » : sa propre Invocation (la carte n'y est pas encore) ne la ramène pas. */
    @Test
    void argentDoesNotReturnOnItsOwnSummon() {
        RealDuel d = fresh();
        CardInstance spell = d.hand("Rank-Up-Magic Argent Chaos Force", 0);
        CardInstance base = xyz(d, "Number 9: Dyson Sphere", 0, "7 Colored Fish"), up = extra(d, "Number C9: Chaos Dyson Sphere", 0);
        d.activate(0, spell, base);
        finish(d, up);
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
    }

    /** « Utilisable si la Battle Phase est encore possible » (EDOPro IsAbleToEnterBP). */
    @Test
    void swallowNeedsAPossibleBattlePhase() {
        RealDuel d = fresh();
        d.monster("Bujin Yamato", 0);
        for (CardInstance c : java.util.List.copyOf(d.e.state().player(0).graveyard()))
            d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        PgdBatchATest.faceUpSpell(d, "D.D. Borderline", 0);
        CardInstance s = d.hand("Bujingi Swallow", 0);
        assertFalse(d.offer(0, s).isPresent(), "Borderline : pas de Magie au Cimetière, pas de Battle Phase");
        d.grave("Raigeki", 0);
        assertTrue(d.offer(0, s).isPresent());
    }

    /** Le Rang du tueur est le Rang ACTUEL (réduit), pas celui imprimé. */
    @Test
    void avengerReadsTheCurrentRank() {
        var d = TdgsKit.turn(3);
        d.monster("Xyz Avenger", 1);
        var avenger = d.where(1, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Xyz Avenger")).getFirst();
        var killer = d.summonedMonster("Number 39: Utopia", 0);
        killer.reduceRank(1);
        var b = extra(d, "Cyber End Dragon", 0);
        attack(d, killer, avenger);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        assertEquals(0, ((PendingDecision.SelectCards) d.decision()).player(), "Rang 3 : l'adversaire choisit");
        assertNotNull(b);
    }

    /** Un Jeton ne peut pas devenir un Matériel : Chaos Dyson Sphere ne propose pas de l'avaler. */
    @Test
    void chaosDysonSphereDoesNotOfferToSwallowATokenFoe() {
        RealDuel d = fresh();
        CardInstance goats = d.setCard("Scapegoat", 1);
        CardInstance sphere = xyz(d, "Number C9: Chaos Dyson Sphere", 0, "7 Colored Fish");
        d.ok(0, new com.ygocraft.engine.action.Action.NextPhase());
        d.untilOffered(1, goats);
        d.activate(1, goats);
        d.settle();
        CardInstance token = d.where(1, ZoneType.MONSTER_ZONE, CardInstance::isToken).getFirst();
        attack(d, sphere, token);
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
        d.passAll();
        assertEquals(1, d.e.state().card(sphere.uid).overlayUnits().size());
    }
}
