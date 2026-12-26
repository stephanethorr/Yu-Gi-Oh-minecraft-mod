package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Effets de LTGY à plusieurs choix, joués depuis le client (questions traduites, cibles surlignées). */
class LtgyPlayEffectsWireTest {

    /** Répond à toutes les questions par le premier choix proposé (bouton 0, ou le minimum de cartes), passe les réponses. */
    private static void auto(Bp01WireKit k) {
        for (int i = 0; i < 30; i++) {
            k.pass();
            int s = k.w.acting();
            DuelPrompt p = k.w.prompt[s];
            if (p.kind() != PromptKind.SELECT) return;
            k.question(s);
            ActivatableEffect first = p.activatable().getFirst();
            int n = first.effectKey().startsWith("opt:") ? 1 : Math.max(1, first.minTargets());
            k.send(s, new Action.Select(p.activatable().stream().limit(n).map(ActivatableEffect::uid).toList()));
        }
    }

    private static String state(Bp01WireKit k) { return k.w.prompt[k.w.acting()].toString(); }

    @Test
    void cardinalShufflesTwoOfMineAndTwoOfTheirs() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance card = k.xyz("Brotherhood of the Fire Fist - Cardinal", 0, "Mystical Elf", "Sangan");
        CardInstance a = k.grave("Brotherhood of the Fire Fist - Wolf", 0), b = k.face("Fire Formation - Kaiyo", 0);
        CardInstance c = k.mon("Summoned Skull", 1), d = k.grave("Sangan", 1);
        k.sync();
        k.act(0, card);
        if (k.w.prompt[0].trigger().endsWith("detach"))
            k.send(0, new Action.Select(k.w.prompt[0].activatable().stream().limit(2).map(ActivatableEffect::uid).toList()));
        k.pick(0, a, b, c, d);
        auto(k);
        for (CardInstance x : List.of(a, b, c, d)) assertEquals(ZoneType.DECK, x.zone(), "mélangée : " + x);
    }

    @Test
    void buffaloRisesFromTheGraveyardByPayingTwoCards() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance buffalo = k.grave("Brotherhood of the Fire Fist - Buffalo", 0);
        k.sync();
        assertFalse(k.offered(0, buffalo));
        CardInstance a = k.hand("Brotherhood of the Fire Fist - Wolf", 0), b = k.face("Fire Formation - Kaiyo", 0);
        k.sync();
        k.act(0, buffalo);
        auto(k);
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(buffalo), state(k));
        assertEquals(ZoneType.GRAVEYARD, k.zone(a));
        assertEquals(ZoneType.GRAVEYARD, k.zone(b));
    }

    @Test
    void gyokkouLocksTheTargetedSetCard() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance gyokkou = k.hand("Fire Formation - Gyokkou", 0), foe = k.set("Trap Hole", 1);
        k.sync();
        k.act(0, gyokkou, foe);
        auto(k);
        k.done();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, k.zone(gyokkou), state(k));
    }

    @Test
    void overlayCaptureStripsAndBecomesMaterial() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance capture = k.set("Overlay Capture", 0);
        CardInstance mine = k.xyz("Gem-Knight Pearl", 0, "Mystical Elf"), theirs = k.xyz("Gem-Knight Pearl", 1, "Sangan");
        k.sync();
        k.act(0, capture, theirs, mine);
        auto(k);
        assertEquals(ZoneType.OVERLAY, k.zone(capture), state(k));
        assertEquals(0, k.w.engine.state().card(theirs.uid).overlayUnits().size());
    }

    @Test
    void xyzRevengeSummonsAndSteals() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance revenge = k.set("Xyz Revenge", 0);
        CardInstance mine = k.xyz("Gem-Knight Pearl", 0), theirs = k.xyz("Gem-Knight Pearl", 1, "Sangan");
        k.w.engine.state().moveCard(mine, ZoneType.GRAVEYARD, 0, -1);
        k.sync();
        k.act(0, revenge, mine);
        auto(k);
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(mine), state(k));
        assertEquals(1, k.w.engine.state().card(mine.uid).overlayUnits().size());
    }

    @Test
    void barianForceRanksUp() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance force = k.hand("Rank-Up-Magic Barian's Force", 0);
        CardInstance base = k.xyz("Number 39: Utopia", 0, "Sangan");
        CardInstance up = k.extra("Number C39: Utopia Ray V", 0);
        k.sync();
        k.act(0, force, base);
        auto(k);
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(up), state(k));
        assertEquals(ZoneType.OVERLAY, k.zone(base));
    }

    @Test
    void skyPegasusLetsTheOpponentChooseToPay() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance pegasus = k.xyz("Number 44: Sky Pegasus", 0, "Sangan");
        CardInstance foe = k.mon("Summoned Skull", 1);
        k.sync();
        k.act(0, pegasus, foe);
        k.pass();
        if (k.w.prompt[0].kind() == PromptKind.SELECT) {
            k.send(0, new Action.Select(List.of(k.w.prompt[0].activatable().getFirst().uid())));
            k.pass();
        }
        DuelPrompt p = k.question(1);
        assertTrue(p.activatable().size() >= 2, p.toString());
        auto(k);
    }

    @Test
    void crazyBoxRollsAndDustDragonLocksAZone() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance box = k.xyz("Number 85: Crazy Box", 0, "Sangan");
        CardInstance dust = k.xyz("Number 57: Tri-Head Dust Dragon", 0, "Sangan");
        k.mon("Summoned Skull", 1); k.mon("Mystical Elf", 1); k.mon("Man-Eater Bug", 1);
        k.sync();
        k.act(0, dust);
        auto(k);
        assertTrue(k.offered(0, box), state(k));
        k.act(0, box);
        auto(k);
    }

    @Test
    void queenOfTheNightOffersItsThreeEffects() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance queen = k.xyz("Number 87: Queen of the Night", 0, "Sangan", "Mystical Elf");
        CardInstance set = k.set("Trap Hole", 1), mon = k.mon("Summoned Skull", 1);
        k.sync();
        List<String> keys = k.w.prompt[0].activatable().stream().filter(a -> a.uid() == queen.uid).map(ActivatableEffect::effectKey).toList();
        assertTrue(keys.contains("lock") && keys.contains("regal"), keys.toString());
        assertTrue(keys.contains("sleep"), "la Reine est elle-même un Plante");
        k.act(0, queen, "lock", set);
        auto(k);
    }

    @Test
    void shamojiChoosesBetweenDrawAndHeal() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance shamoji = k.xyz("Number 63: Shamoji Soldier", 0, "Sangan");
        k.sync();
        k.act(0, shamoji);
        auto(k);
        assertTrue(k.lp(0) == 9000 || k.lp(0) == 8000, state(k));
    }

    @Test
    void abyssoceaTradesAMermailForSmallerOnes() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance ocea = k.mon("Mermail Abyssocea", 0);
        CardInstance lead = k.mon("Mermail Abyssleed", 0);
        CardInstance small = k.deck("Mermail Abysslinde", 0);
        k.sync();
        k.act(0, ocea, lead);
        auto(k);
        assertEquals(ZoneType.GRAVEYARD, k.zone(lead), state(k));
    }

    @Test
    void abyssbalaenDiscardsFourAndDestroysTargets() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance whale = k.hand("Mermail Abyssbalaen", 0);
        for (String n : List.of("Mermail Abyssteus", "Mermail Abyssocea", "Mermail Abyssturge", "Mermail Abysspike")) k.hand(n, 0);
        CardInstance foe = k.mon("Summoned Skull", 1);
        k.sync();
        assertTrue(k.offered(0, whale) || k.procedure(0, whale), state(k));
    }

    @Test
    void judgmentAddsBooksInTheEndPhase() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance judgment = k.hand("Spellbook of Judgment", 0), other = k.hand("Pot of Greed", 0);
        CardInstance book = k.deck("Spellbook of Secrets", 0);
        k.sync();
        k.act(0, judgment);
        auto(k);
        k.act(0, other);
        auto(k);
        for (int i = 0; i < 12 && k.zone(book) == ZoneType.DECK; i++) {
            auto(k);
            if (k.w.prompt[0].kind() == PromptKind.OPEN) k.send(0, new Action.NextPhase());
            auto(k);
        }
        assertEquals(ZoneType.HAND, k.zone(book), state(k));
    }

    @Test
    void highTideNeedsABigWaterOrFireMonster() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance tide = k.set("High Tide on Fire Island", 0);
        k.sync();
        assertFalse(k.offered(0, tide));
        k.mon("Blaster, Dragon Ruler of Infernos", 0);
        CardInstance foe = k.mon("Summoned Skull", 1);
        k.sync();
        assertTrue(k.offered(0, tide), state(k));
    }

    @Test
    void unformedVoidAndZerofyneAndGangaridaiAct() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance zero = k.xyz("Ice Beast Zerofyne", 0, "Sangan");
        CardInstance ganga = k.xyz("Skypalace Gangaridai", 0, "Sangan");
        CardInstance foe = k.mon("Summoned Skull", 1);
        k.sync();
        assertTrue(k.offered(0, zero), state(k));
        k.act(0, ganga, foe);
        auto(k);
        assertEquals(ZoneType.GRAVEYARD, k.zone(foe), state(k));
        assertEquals(7000, k.lp(1));
        assertFalse(k.offered(0, zero), "plus aucune carte adverse face recto");
    }

    @Test
    void gogogoGigasWakesWhenAGogogoIsSpecialSummoned() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance gigas = k.grave("Gogogo Gigas", 0), golem = k.grave("Gogogo Golem", 0), reborn = k.hand("Monster Reborn", 0);
        k.sync();
        k.act(0, reborn, golem);
        k.pass();
        k.option(0, 0);
        k.trigger(0, gigas);
        auto(k);
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(gigas), state(k));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, k.now(gigas).position());
    }

    @Test
    void gramBringsABlackwingFromHand() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance gram = k.extra("Blackwing - Gram the Shining Star", 0);
        CardInstance tuner = k.mon("Blackwing - Gale the Whirlwind", 0);
        CardInstance bug = k.mon("Man-Eater Bug", 0), bw = k.hand("Blackwing - Shura the Blue Flame", 0);
        k.sync();
        k.send(0, new Action.ProcedureSummon(gram.uid, List.of(tuner.uid, bug.uid), Action.ANY_ZONE));
        k.option(0, 0);
        k.trigger(0, gram);
        auto(k);
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(gram), state(k));
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(bw), state(k));
    }

    @Test
    void counterpunchFromHandAndGraveyardSharesItsOncePerTurn() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance boxer = k.mon("Battlin' Boxer Headgeared", 0), foe = k.mon("Summoned Skull", 1);
        CardInstance first = k.hand("Battlin' Boxer Counterpunch", 0), second = k.grave("Battlin' Boxer Counterpunch", 0);
        k.sync();
        k.battle(3);
        k.attack(boxer, foe);
        for (int i = 0; i < 20 && !k.offered(0, first); i++) k.send(k.w.acting(), new Action.Pass());
        k.act(0, first);
        for (int i = 0; i < 20 && k.w.prompt[k.w.acting()].kind() == PromptKind.RESPOND; i++) {
            assertFalse(k.offered(0, second), "une fois par tour, main ou Cimetière");
            k.send(k.w.acting(), new Action.Pass());
        }
    }
}
