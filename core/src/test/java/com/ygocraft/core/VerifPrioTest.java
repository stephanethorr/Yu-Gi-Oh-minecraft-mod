package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.OrcsATest.main;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Vérification PRIO : un test par bug trouvé. */
class VerifPrioTest {
    private static RealDuel duel() {
        RealDuel d = main();
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static java.util.List<Integer> offeredCards(RealDuel d) {
        return ((com.ygocraft.engine.decision.PendingDecision.SelectCards) d.e.pendingDecision()).candidates();
    }

    @Test
    void theEyeFusesDarkMagicianIntoAmuletDragonWhichBanishesSpells() {
        RealDuel d = duel();
        CardInstance magician = d.monster("Dark Magician", 0);
        CardInstance amulet = extra(d, "Amulet Dragon", 0);
        CardInstance eye = d.hand("The Eye of Timaeus", 0);
        d.activate(0, eye, magician);
        d.passAll();
        d.choose(amulet);
        option(d, 0);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, magician));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, amulet));
        fire(d, amulet, eye);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, eye));
        assertEquals(3000, d.e.effectiveAtk(now(d, amulet)));
    }

    @Test
    void flashFusionNeverAcceptsTwoCopiesOfOneNamedMaterial() {
        RealDuel d = duel();
        CardInstance g1 = d.monster("Gaia The Fierce Knight", 0);
        d.monster("Gaia The Fierce Knight", 0);
        CardInstance curse = d.monster("Curse of Dragon", 0);
        CardInstance champion = extra(d, "Gaia the Dragon Champion", 0);
        CardInstance flash = d.hand("Flash Fusion", 0);
        d.activate(0, flash);
        d.passAll();
        d.choose(champion);
        d.choose(g1);
        assertEquals(java.util.List.of(curse.uid), offeredCards(d));
        d.choose(curse);
        option(d, 0);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, champion));
    }

    @Test
    void aFlipSummonIsNotANormalSummon() {
        RealDuel d = duel();
        CardInstance shogi = d.monster("Shogi Knight", 0, com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance brothers = d.monster("Noble Knight Brothers", 0, com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE);
        d.hand("Noble Knight Drystan", 0);
        d.setCard("Dark Hole", 1);
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        for (CardInstance c : new CardInstance[]{shogi, brothers}) {
            d.ok(0, new com.ygocraft.engine.action.Action.FlipSummon(c.uid));
            assertFalse(d.e.pendingDecision() instanceof com.ygocraft.engine.decision.PendingDecision.PlaceTrigger, c.data.name());
            d.passAll();
        }
    }

    @Test
    void aSetMoundDestroyedByAnEffectStillSearches() {
        RealDuel d = duel();
        CardInstance mound = d.e.state().createCard(RealDuel.card("Mound of the Bound Creator"), 0, ZoneType.HAND);
        d.e.state().moveCard(mound, ZoneType.FIELD_ZONE, 0, 0);
        now(d, mound).setFaceUp(false);
        d.deck("Obelisk the Tormentor", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, mound);
        d.passAll();
        assertTrue(d.e.pendingDecision() instanceof com.ygocraft.engine.decision.PendingDecision.PlaceTrigger, "" + d.e.pendingDecision());
    }

    @Test
    void amuletDragonIsNeverRevived() {
        RealDuel d = duel();
        CardInstance amulet = d.grave("Amulet Dragon", 0);
        now(d, amulet).markProperlySummoned();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).map(a -> !a.targetCandidates().contains(amulet.uid)).orElse(true));
    }

    @Test
    void theEyeHighlightsDarkMagicianWhenOnlyAmuletDragonIsAvailable() {
        WireDuelTest.Wire w = new WireDuelTest.Wire(true);
        CardInstance eye = w.setup.hand("The Eye of Timaeus", 0);
        CardInstance magician = w.setup.monster("Dark Magician", 0);
        TdgsKit.extra(w.setup, "Amulet Dragon", 0);
        w.refresh();
        assertTrue(w.offered(0, eye.uid).targetCandidates().contains(magician.uid));
        assertFalse(w.isOffered(1, eye.uid));
    }
}
