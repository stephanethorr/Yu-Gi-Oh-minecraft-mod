package com.ygocraft.core;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Dragons of Legend 2, lot D. */
class Drl2DTest {

    private static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    // ------------------------------------------------------------------ Red-Eyes Black Dragon Sword

    /** Moteur à part : un effet de test y tient la place de The Claw of Hermos (lot A), qui Invoque l'Épée « correctement ». */
    private static RealDuel claw() {
        CardScriptRegistry r = new CardScriptRegistry();
        com.ygocraft.cards.drl2.Drl2Scripts.registerAll(r);
        r.register(SimpleScript.of(RealDuel.card("The Claw of Hermos").id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .specialSummons().resolve(ctx -> ctx.state().player(ctx.controller()).extraDeck().stream().findFirst()
                        .ifPresent(c -> ctx.specialSummonProperly(c, ctx.controller(), com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK))).build()));
        DuelEngine e = new DuelEngine(RealDuel.catalog(), r, DuelConfig.STANDARD, 7L);
        e.start(RealDuel.fillerDeck(), RealDuel.fillerDeck(), 0);
        RealDuel d = new RealDuel(e);
        d.advanceTo(3, Phase.MAIN1);
        return d;
    }

    @Test
    void swordEquipsAndScalesWithDragons() {
        RealDuel d = claw();
        CardInstance sword = extra(d, "Red-Eyes Black Dragon Sword", 0);
        CardInstance victim = d.monster("Summoned Skull", 1);              // monstre adverse : l'Épée va dans MA zone Magie/Piège
        d.grave("Red-Eyes Black Dragon", 0);
        d.grave("Red-Eyes Black Dragon", 1);
        d.monster("Red-Eyes Black Dragon", 0);                             // 3 Dragons comptés
        CardInstance claw = d.hand("The Claw of Hermos", 0);
        d.activate(0, claw);
        d.passAll();
        d.toTrigger(sword);
        var t = (PendingDecision.PlaceTrigger) d.e.pendingDecision();
        assertFalse(t.optional(), "obligatoire");
        assertFalse(t.trigger().targetCandidates().contains(sword.uid), "pas elle-même");
        d.ok(0, new Action.Activate(sword.uid, t.trigger().effectKey(), java.util.List.of(victim.uid)));
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, sword));
        assertEquals(0, now(d, sword).controller());
        assertEquals(victim.uid, now(d, sword).equippedToUid());
        assertEquals(2500 + 1000 + 3 * 500, d.e.effectiveAtk(now(d, victim)));
        assertEquals(1200 + 3 * 500, d.e.effectiveDef(now(d, victim)));
        d.grave("Red-Eyes Black Dragon", 0);
        assertEquals(2500 + 1000 + 4 * 500, d.e.effectiveAtk(now(d, victim)), "le bonus suit le Cimetière");
    }

    @Test
    void swordCannotBeNormalSummonedOrRevived() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance sword = d.hand("Red-Eyes Black Dragon Sword", 0);
        assertFalse(tryNormal(d, 0, sword));
        CardInstance dead = d.grave("Red-Eyes Black Dragon Sword", 0);
        CardInstance spirit = d.setCard("Red-Eyes Spirit", 0);
        CardInstance other = d.grave("Red-Eyes Black Dragon", 0);
        var offer = d.offer(0, spirit).orElseThrow();
        assertFalse(offer.targetCandidates().contains(dead.uid), "jamais Invoquée par la Griffe : pas ranimable");
        assertTrue(offer.targetCandidates().contains(other.uid));
    }

    // ------------------------------------------------------------------ Lord of the Red + Red-Eyes Transmigration

    @Test
    void transmigrationRitualSummonsByBanishingFromGraveyard() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance spell = d.hand("Red-Eyes Transmigration", 0);
        CardInstance lord = d.hand("Lord of the Red", 0);
        CardInstance chick = d.grave("Black Dragon's Chick", 0);
        CardInstance dragon = d.grave("Red-Eyes Black Dragon", 0);          // 7
        CardInstance wyvern = d.grave("Red-Eyes Wyvern", 0);                // 4
        CardInstance beast = d.monster("Beaver Warrior", 0);                // 4
        d.activate(0, spell);
        for (int i = 0; i < 10 && d.e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        var q = TdgsKit.untilQuestion(d);
        if (q.candidates().contains(lord.uid)) { d.ok(0, new Action.Select(java.util.List.of(lord.uid))); q = TdgsKit.untilQuestion(d); }
        assertFalse(q.candidates().contains(chick.uid), "except B. Chick");
        assertTrue(q.candidates().contains(dragon.uid) && q.candidates().contains(wyvern.uid) && q.candidates().contains(beast.uid));
        d.ok(0, new Action.Select(java.util.List.of(dragon.uid, beast.uid)));   // 11 ≥ 8
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lord));
        assertEquals(ZoneType.BANISHED, zone(d, dragon), "banni du Cimetière");
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast), "Sacrifié du Terrain");
    }

    @Test
    void transmigrationUnavailableWithoutEnoughLevels() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance spell = d.hand("Red-Eyes Transmigration", 0);
        d.hand("Lord of the Red", 0);
        d.grave("Red-Eyes Wyvern", 0);
        d.grave("Black Dragon's Chick", 0);
        assertFalse(d.canUse(0, spell));
    }

    @Test
    void lordDestroysOnceEachAndNotAgainstItself() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance lord = d.summonedMonster("Lord of the Red", 0);
        CardInstance victim = d.monster("Beaver Warrior", 1);
        CardInstance back = d.setCard("Waboku", 1);
        assertFalse(d.canUse(0, lord), "aucune carte activée : rien à proposer");
        d.activate(0, d.hand("Pot of Greed", 0));
        d.windowFor(0);
        assertTrue(d.offer(0, lord, "lord_monster").isPresent() && d.offer(0, lord, "lord_st").isPresent());
        d.activate(0, lord, "lord_monster", victim);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
        d.activate(0, d.hand("Pot of Greed", 0));
        d.windowFor(0);
        assertTrue(d.offer(0, lord, "lord_monster").isEmpty(), "une fois par tour");
        d.activate(0, lord, "lord_st", back);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, back));
    }

    // ------------------------------------------------------------------ Paladin of Dark Dragon + Dark Dragon Ritual

    @Test
    void paladinKillsDefenseMonsterAndSummonsRedEyes() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance paladin = d.summonedMonster("Paladin of Dark Dragon", 0);
        CardInstance wall = d.monster("Big Shield Gardna", 1, DEF);
        attack(d, paladin, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall), "détruit au début de la Damage Step");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, paladin));
        CardInstance hidden = d.deck("Red-Eyes Black Dragon", 0);
        CardInstance chick = d.hand("Black Dragon's Chick", 0);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, paladin, "paladin_ss");
        var q = untilQuestion(d);
        assertTrue(q.candidates().contains(hidden.uid));
        assertFalse(q.candidates().contains(chick.uid));
        d.ok(0, new Action.Select(java.util.List.of(hidden.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hidden));
        assertEquals(ZoneType.GRAVEYARD, zone(d, paladin));
    }

    @Test
    void darkRitualSummonsAndSearchesFromGraveyardNotTheTurnItWasSent() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance ritual = d.hand("Dark Dragon Ritual", 0);
        CardInstance paladin = d.hand("Paladin of Dark Dragon", 0);
        CardInstance beast = d.hand("Beaver Warrior", 0);
        CardInstance found = d.deck("Red-Eyes Burn", 0);
        d.activate(0, ritual);
        d.passAll();
        var q = untilQuestion(d);
        if (q.candidates().contains(paladin.uid)) { d.ok(0, new Action.Select(java.util.List.of(paladin.uid))); q = untilQuestion(d); }
        d.ok(0, new Action.Select(java.util.List.of(beast.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, paladin));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ritual));
        assertTrue(d.offer(0, ritual).isEmpty(), "pas le tour où elle est envoyée au Cimetière");
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, ritual, "grave_ritual");
        var s = untilQuestion(d);
        assertEquals(java.util.List.of(found.uid), s.candidates());
        d.ok(0, new Action.Select(s.candidates()));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
        assertEquals(ZoneType.BANISHED, zone(d, ritual));
    }

    // ------------------------------------------------------------------ Red-Eyes Spirit / Burn

    @Test
    void spiritRevivesAnyRedEyesIncludingChick() {
        RealDuel d = turn(3);
        CardInstance spirit = d.setCard("Red-Eyes Spirit", 0);
        CardInstance chick = d.grave("Black Dragon's Chick", 0);
        CardInstance other = d.grave("Summoned Skull", 0);
        var a = d.offer(0, spirit).orElseThrow();
        assertFalse(a.targetCandidates().contains(other.uid));
        d.activate(0, spirit, chick);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chick));
    }

    @Test
    void burnDamagesBothPlayersWithOriginalAtk() {
        RealDuel d = turn(3);
        CardInstance burn = d.setCard("Red-Eyes Burn", 0);
        CardInstance dragon = d.monster("Red-Eyes Black Dragon", 0);
        d.monster("Red-Eyes Wyvern", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        var a = d.offer(0, burn).orElseThrow();
        assertEquals(java.util.List.of(dragon.uid), a.targetCandidates(), "celui de l'adversaire n'en fait pas partie");
        d.activate(0, burn, dragon);
        d.settle();
        assertEquals(8000 - 2400, lp(d, 0));
        assertEquals(8000 - 2400, lp(d, 1));
    }

    @Test
    void burnWorksOnBattleDestructionButNotOnChick() {
        RealDuel d = turn(4);                                              // tour de l'adversaire
        CardInstance burn = d.setCard("Red-Eyes Burn", 0);
        CardInstance wyvern = d.monster("Red-Eyes Wyvern", 0);
        CardInstance beater = d.monster("Summoned Skull", 1);
        attack(d, beater, wyvern);
        d.untilOffered(0, burn);
        d.activate(0, burn, wyvern);
        d.settle();
        assertEquals(8000 - 700 - 1800, lp(d, 0));
        assertEquals(8000 - 1800, lp(d, 1));

        RealDuel d2 = turn(4);
        CardInstance burn2 = d2.setCard("Red-Eyes Burn", 0);
        CardInstance chick = d2.monster("Black Dragon's Chick", 0);
        attack(d2, d2.monster("Summoned Skull", 1), chick);
        for (int i = 0; i < 10; i++) {
            assertFalse(d2.canUse(0, burn2), "except B. Chick");
            if (d2.e.pendingDecision() instanceof PendingDecision.RespondWindow w) d2.ok(w.player(), new Action.Pass());
        }
    }
}
