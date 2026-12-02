package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.PgdBatchATest.hand;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static com.ygocraft.core.PgdBatchCTest.flipSummon;
import static org.junit.jupiter.api.Assertions.*;

/** PGD, lot D (24e-5) — 15 monstres à effet, avec les vraies données ({@link RealDuel}). */
class PgdBatchDTest {

    /**
     * Règle tout ce qui est automatique jusqu'au déclencheur {@code key} de {@code c}, puis l'active avec ces cibles ;
     * échoue si le déclencheur n'est jamais proposé.
     */
    static void fire(RealDuel d, CardInstance c, String key, CardInstance... targets) {
        for (int i = 0; i < 200; i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == c.uid && t.trigger().effectKey().equals(key)) {
                d.ok(t.player(), new Action.Activate(c.uid, key, Arrays.stream(targets).map(m -> m.uid).toList()));
                return;
            }
            switch (x) {
                case PendingDecision.RespondWindow w -> d.ok(w.player(), new Action.Pass());
                case PendingDecision.PlaceTrigger t -> {
                    if (t.optional()) d.ok(t.player(), new Action.Pass());
                    else d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(),
                            t.trigger().targetCandidates().subList(0, t.trigger().minTargets())));
                }
                default -> fail("déclencheur " + key + " de " + c + " jamais proposé ; décision : " + x);
            }
        }
        fail("déclencheur " + key + " introuvable");
    }

    /** Ce déclencheur n'est jamais proposé pendant que tout se règle. */
    static void neverOffered(RealDuel d, CardInstance c, String key) {
        for (int i = 0; i < 200; i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.PlaceTrigger t) {
                assertFalse(t.trigger().uid() == c.uid && t.trigger().effectKey().equals(key), key + " ne doit pas être proposé");
                if (t.optional()) d.ok(t.player(), new Action.Pass());
                else d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(),
                        t.trigger().targetCandidates().subList(0, t.trigger().minTargets())));
            } else if (x instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else return;
        }
    }

    static int discards(RealDuel d, int p) {
        return (int) d.events(DuelEvent.CardDiscarded.class).stream().filter(e -> e.player() == p).count();
    }

    // ================================================================== Don Zaloog

    @Test
    void donZaloogDiscardsARandomCardOrMillsTwo() {
        for (String choice : List.of("ygocraft.option.zaloog_discard", "ygocraft.option.zaloog_mill")) {
            RealDuel d = new RealDuel();
            d.advanceTo(3, Phase.MAIN1);
            CardInstance don = d.monster("Don Zaloog", 0);
            d.toBattle(3);
            int hand = hand(d, 1), deck = d.e.state().player(1).deck().size(), grave = d.e.state().player(1).graveyard().size();
            d.ok(0, new Action.DeclareAttack(don.uid, Action.DeclareAttack.DIRECT));
            fire(d, don, "zaloog");
            PendingDecision.SelectCards q = PgdBatchBTest.until(d, "ygocraft.select.zaloog");
            d.ok(0, new Action.Select(List.of(q.optionKeys().indexOf(choice))));
            d.settle();
            assertEquals(8000 - 1400, d.lp(1));
            if (choice.endsWith("discard")) {
                assertEquals(hand - 1, hand(d, 1), "1 carte au hasard défaussée");
                assertEquals(deck, d.e.state().player(1).deck().size());
            } else {
                assertEquals(hand, hand(d, 1));
                assertEquals(deck - 2, d.e.state().player(1).deck().size(), "2 cartes du dessus du Deck");
            }
            assertEquals(grave + 1 + (choice.endsWith("mill") ? 1 : 0), d.e.state().player(1).graveyard().size());
        }
    }

    // ================================================================== Des Lacooda, Dark Jeroid, Gravekeeper's Curse

    @Test
    void desLacoodaDrawsWhenFlipSummoned() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        int before = hand(d, 0);
        CardInstance des = flipSummon(d, 0, "Des Lacooda");
        d.settle();
        assertEquals(before + 1, hand(d, 0));
        assertTrue(des.isFaceUp());
    }

    @Test
    void darkJeroidTakes800AtkFromATargetWhenSummoned() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance jeroid = d.hand("Dark Jeroid", 0);
        d.ok(0, new Action.NormalSummon(jeroid.uid, List.of()));
        fire(d, jeroid, "jeroid", foe);
        d.settle();
        assertEquals(1900 - 800, d.e.effectiveAtk(foe));
    }

    @Test
    void gravekeepersCurseBurnsWhenSummoned() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance curse = d.hand("Gravekeeper's Curse", 0);
        d.ok(0, new Action.NormalSummon(curse.uid, List.of()));
        d.settle();
        assertEquals(8000 - 500, d.lp(1));
        RealDuel s = new RealDuel();
        s.advanceTo(3, Phase.MAIN1);
        CardInstance set = s.hand("Gravekeeper's Curse", 0);
        s.ok(0, new Action.SetMonster(set.uid, List.of()));
        s.settle();
        assertEquals(8000, s.lp(1), "une Pose n'est pas une Invocation");
    }

    // ================================================================== détruits au combat

    @Test
    void newdoriaDestroysATargetWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance newdoria = d.monster("Newdoria", 1);
        CardInstance other = d.monster("Celtic Guardian", 0);
        CardInstance attacker = d.monster("Gemini Elf", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(attacker.uid, newdoria.uid));
        fire(d, newdoria, "newdoria", other);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, newdoria.zone());
        assertEquals(ZoneType.GRAVEYARD, other.zone(), "la cible est détruite");
        assertEquals(ZoneType.MONSTER_ZONE, attacker.zone());
    }

    @Test
    void yomiShipTakesItsKillerWithIt() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance yomi = d.monster("Yomi Ship", 1);
        CardInstance attacker = d.monster("Gemini Elf", 0);
        d.toBattle(3);
        attack(d, 0, attacker, yomi);
        assertEquals(ZoneType.GRAVEYARD, yomi.zone());
        assertEquals(ZoneType.GRAVEYARD, attacker.zone(), "le monstre qui l'a détruit est détruit");
    }

    @Test
    void helpoemerMakesTheOpponentDiscardAtTheEndOfEachOfTheirBattlePhases() {
        RealDuel d = new RealDuel();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance help = d.monster("Helpoemer", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(4);
        attack(d, 1, dragon, help);
        assertEquals(ZoneType.GRAVEYARD, help.zone());
        int n0 = discards(d, 1);
        d.advanceTo(4, Phase.MAIN2);
        assertEquals(n0 + 1, discards(d, 1), "fin de la Battle Phase adverse : 1 carte au hasard");
        d.advanceTo(5, Phase.MAIN2);
        int n1 = discards(d, 1);
        assertEquals(n0 + 1, n1, "rien pendant votre propre tour");
        d.advanceTo(6, Phase.MAIN2);
        assertEquals(n1 + 1, discards(d, 1), "et à chaque Battle Phase adverse tant qu'il reste au Cimetière");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.advanceTo(7, Phase.MAIN1);
        assertTrue(d.offer(0, reborn).map(a -> !a.targetCandidates().contains(help.uid)).orElse(true),
                "pas d'Invocation Spéciale depuis le Cimetière");
    }

    @Test
    void helpoemerSentToTheGraveyardOtherwiseDoesNothing() {
        RealDuel d = new RealDuel();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance help = d.grave("Helpoemer", 0);
        int n0 = discards(d, 1);
        d.advanceTo(4, Phase.MAIN2);
        assertEquals(n0, discards(d, 1));
        assertEquals(ZoneType.GRAVEYARD, help.zone());
    }

    // ================================================================== Gravekeeper's

    @Test
    void gravekeepersSpearSoldierPierces() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance spear = d.monster("Gravekeeper's Spear Soldier", 0);
        CardInstance wall = d.monster("Celtic Guardian", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        attack(d, 0, spear, wall);
        assertEquals(8000 - 300, d.lp(1), "1500 contre 1200 DEF : 300 de dommages perçants");
    }

    @Test
    void gravekeepersCannonholderTributesAnotherGravekeeperFor700() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance cannon = d.monster("Gravekeeper's Cannonholder", 0);
        d.monster("Gravekeeper's Cannonholder", 0);
        assertFalse(d.canUse(0, cannon), "un autre Cannonholder ne compte pas");
        CardInstance spy = d.monster("Gravekeeper's Spy", 0);
        d.monster("Celtic Guardian", 0);
        d.activate(0, cannon);
        PendingDecision.SelectCards cost = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(List.of(spy.uid), cost.candidates(), "seulement les « Gravekeeper's » autres que Cannonholder");
        d.ok(0, new Action.Select(List.of(spy.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, spy.zone());
        assertEquals(8000 - 700, d.lp(1));
    }

    @Test
    void gravekeepersAssailantChangesAPositionOnlyUnderNecrovalley() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Necrovalley", 0));
        d.settle();
        CardInstance assailant = d.monster("Gravekeeper's Assailant", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance other = d.monster("Celtic Guardian", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(assailant.uid, other.uid));
        fire(d, assailant, "assail", foe);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, foe.position());

        RealDuel w = new RealDuel();
        w.advanceTo(3, Phase.MAIN1);
        CardInstance a2 = w.monster("Gravekeeper's Assailant", 0);
        CardInstance f2 = w.monster("Gemini Elf", 1);
        w.toBattle(3);
        w.ok(0, new Action.DeclareAttack(a2.uid, f2.uid));
        neverOffered(w, a2, "assail");
    }

    @Test
    void charmOfShabtiProtectsGravekeepersFromBattleThisTurn() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance spy = d.monster("Gravekeeper's Spy", 0);
        CardInstance elf = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance charm = d.hand("Charm of Shabti", 0);
        d.activate(0, charm);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, charm.zone(), "défaussée");
        d.toBattle(3);
        attack(d, 0, spy, foe);
        assertEquals(ZoneType.MONSTER_ZONE, spy.zone(), "Gravekeeper's : pas détruit au combat");
        assertEquals(8000 - 700, d.lp(0), "les dommages de combat restent");
        attack(d, 0, elf, foe);
        assertEquals(ZoneType.GRAVEYARD, elf.zone(), "un autre monstre n'est pas protégé");
    }

    // ================================================================== retour sur le Deck

    @Test
    void mysticalKnightOfJackalPutsItsVictimOnTopOfTheDeck() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance jackal = d.monster("Mystical Knight of Jackal", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(jackal.uid, foe.uid));
        fire(d, jackal, "jackal");
        d.settle();
        assertTrue(d.e.state().player(1).graveyard().isEmpty(), "plus au Cimetière");
        assertEquals(foe.data.id(), d.e.state().player(1).deck().getFirst().data.id(), "sur le dessus du Deck");
    }

    @Test
    void wingedSageFalcosOnlyReturnsAFaceUpAttackPositionVictim() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance falcos = d.monster("Winged Sage Falcos", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(falcos.uid, foe.uid));
        fire(d, falcos, "falcos");
        d.settle();
        assertEquals(foe.data.id(), d.e.state().player(1).deck().getFirst().data.id(), "sur le dessus du Deck");

        RealDuel w = new RealDuel();
        w.advanceTo(3, Phase.MAIN1);
        CardInstance f2 = w.monster("Winged Sage Falcos", 0);
        CardInstance def = w.monster("Celtic Guardian", 1, BattlePosition.FACE_UP_DEFENSE);
        w.toBattle(3);
        w.ok(0, new Action.DeclareAttack(f2.uid, def.uid));
        neverOffered(w, f2, "falcos");
        assertEquals(ZoneType.GRAVEYARD, def.zone(), "monstre en Défense : il reste au Cimetière");
    }

    // ================================================================== Nightmare Horse, Byser Shock

    @Test
    void nightmareHorseAttacksDirectly() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance horse = d.monster("Nightmare Horse", 0);
        d.monster("Gemini Elf", 1);
        d.toBattle(3);
        attack(d, 0, horse, null);
        assertEquals(8000 - 500, d.lp(1));
    }

    @Test
    void byserShockReturnsEverySetCardToTheHand() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance tribute = d.monster("Celtic Guardian", 0);
        CardInstance mySet = d.monster("Gemini Elf", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance theirSet = d.monster("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance theirTrap = d.setCard("Mirror Force", 1);
        CardInstance myTrap = d.setCard("Trap Hole", 0);
        CardInstance faceUp = d.monster("Beaver Warrior", 1);
        CardInstance byser = d.hand("Byser Shock", 0);
        d.ok(0, new Action.NormalSummon(byser.uid, List.of(tribute.uid)));
        d.settle();
        for (CardInstance c : List.of(mySet, theirSet, theirTrap, myTrap)) assertEquals(ZoneType.HAND, c.zone(), c + " en main");
        assertEquals(ZoneType.MONSTER_ZONE, faceUp.zone(), "les cartes face recto restent");
        assertEquals(1, theirSet.owner);
    }
}
