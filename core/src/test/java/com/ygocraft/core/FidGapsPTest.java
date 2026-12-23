package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.List;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot P : fin des pistes de la comparaison avec EDOPro. */
class FidGapsPTest {

    // ================================================================== Serial Spell

    private static CardInstance serialAfter(RealDuel d, CardInstance spell, CardInstance... targets) {
        CardInstance serial = d.hand("Serial Spell", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, spell, targets);
        d.untilOffered(0, serial);
        d.activate(0, serial);
        return serial;
    }

    @Test
    void serialSpellChoosesItsOwnTarget() {
        RealDuel d = new RealDuel();
        CardInstance a = d.grave("Summoned Skull", 0), b = d.grave("Mystical Elf", 0);
        CardInstance serial = serialAfter(d, d.hand("Monster Reborn", 0), a);
        PendingDecision.SelectCards s = assertInstanceOf(PendingDecision.SelectCards.class, d.decision(), "cible choisie après le coût");
        assertTrue(s.candidates().containsAll(List.of(a.uid, b.uid)));
        assertEquals(1, s.min());
        assertEquals(1, s.max());
        d.ok(0, new Action.Select(List.of(b.uid)));
        assertEquals(List.of(b.uid), d.e.state().chain().links().getLast().targetUids());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, serial));
    }

    @Test
    void serialSpellAsksNothingForASpellWithoutTarget() {
        RealDuel d = new RealDuel();
        serialAfter(d, d.hand("Pot of Greed", 0));
        assertInstanceOf(PendingDecision.RespondWindow.class, d.decision());
        d.settle();
        assertEquals(4, d.handSize(0));
    }

    // ================================================================== Cyber Raider

    @Test
    void cyberRaiderMustUseOneOfItsEffects() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 0), axe = d.hand("Axe of Despair", 0), raider = d.hand("Cyber Raider", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, axe, elf);
        d.settle();
        d.ok(0, new Action.NormalSummon(raider.uid, List.of()));
        d.toTrigger(raider);
        assertTrue(assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision()).optional(), "l'autre option reste");
        d.ok(0, new Action.Pass());
        assertFalse(assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision()).optional(), "la dernière est obligatoire");
        assertFalse(d.submit(0, new Action.Pass()).accepted());
        d.settle();
        assertEquals(raider.uid, axe.equippedToUid());
    }

    @Test
    void darkScorpionChickCanStillDeclineBothEffects() {
        RealDuel d = new RealDuel();
        CardInstance chick = d.monster("Dark Scorpion - Chick the Yellow", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(chick.uid, Action.DeclareAttack.DIRECT));
        d.toTrigger(chick);
        d.ok(0, new Action.Pass());
        assertTrue(assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision()).optional());
    }

    // ================================================================== Desrook, Fiend's Hand Mirror

    @Test
    void desrookTargetsTheDestroyedTerrorkingOnly() {
        RealDuel d = new RealDuel();
        CardInstance old = d.grave("Terrorking Archfiend", 0), king = d.monster("Terrorking Archfiend", 0), desrook = d.hand("Desrook Archfiend", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, king.uid));
        d.toTrigger(desrook);
        List<Integer> candidates = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision()).trigger().targetCandidates();
        assertEquals(List.of(king.uid), candidates);
        assertFalse(candidates.contains(old.uid));
    }

    @Test
    void fiendsHandMirrorTargetsWhenActivated() {
        RealDuel d = new RealDuel();
        CardInstance a = d.setCard("Trap Hole", 0), b = d.setCard("Trap Hole", 0), mirror = d.setCard("Fiend's Hand Mirror", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), a);
        List<Integer> candidates = d.offer(0, mirror).orElseThrow().targetCandidates();
        assertTrue(candidates.contains(b.uid));
        assertFalse(candidates.contains(a.uid), "pas la cible actuelle");
    }

    // ================================================================== Great Dezard, Fushioh Richie

    /** Book of Moon sur {@code target} : le maillon obligatoire de {@code key} s'ajoute et l'activation est annulée. */
    private static void negatedByAChainLink(RealDuel d, CardInstance target, String key) {
        CardInstance moon = d.hand("Book of Moon", 0);
        d.activate(0, moon, target);
        assertFalse(assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision()).optional());
        d.settleOneForTest();
        assertEquals(key, d.e.state().chain().links().getLast().effect().key());
        d.settle();
        assertTrue(target.isFaceUp());
        assertEquals(ZoneType.GRAVEYARD, zone(d, moon));
    }

    @Test
    void greatDezardNegatesInAChainLink() {
        RealDuel d = new RealDuel();
        negatedByAChainLink(d, PgdBatchCBisTest.dezardWith(d, 1), "one");
    }

    @Test
    void fushiohRichieNegatesInAChainLink() {
        RealDuel d = new RealDuel();
        CardInstance richie = d.monster("Fushioh Richie", 0);
        d.advanceTo(3, Phase.MAIN1);
        negatedByAChainLink(d, richie, "richie");
    }
}
