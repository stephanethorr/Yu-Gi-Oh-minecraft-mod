package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PgdBatchBTest.until;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/** MFC, lot E (24f-6) : monstres à effet et FLIP, avec les vraies données ({@link RealDuel}). */
class MfcBatchETest {

    /** Invocation Flip de {@code m} (Posé face verso), puis tout est réglé (déclencheurs obligatoires : 1res cibles). */
    static void flip(RealDuel d, int p, CardInstance m) {
        d.ok(p, new Action.FlipSummon(m.uid));
    }

    /** Place le déclencheur de {@code c} avec ces cibles (en passant les fenêtres avant). */
    static void placeTrigger(RealDuel d, CardInstance c, String key, CardInstance... targets) {
        for (int i = 0; i < 30; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == c.uid && t.trigger().effectKey().equals(key)) {
                d.ok(t.player(), new Action.Activate(c.uid, key, java.util.Arrays.stream(targets).map(x -> x.uid).toList()));
                return;
            }
            d.ok(d.decision().player(), new Action.Pass());
        }
        fail("déclencheur " + key + " jamais proposé : " + d.decision());
    }

    @Test
    void darkMagicianGirlCountsDarkMagiciansInBothGraveyards() {
        RealDuel d = new RealDuel();
        CardInstance girl = d.monster("Dark Magician Girl", 0);
        d.grave("Dark Magician", 0);
        d.grave("Dark Magician", 1);
        d.grave("Celtic Guardian", 1);
        assertEquals(2000 + 600, d.e.effectiveAtk(girl));
    }

    @Test
    void decayedCommanderCallsZombieTigerAndDiscardsOnADirectHit() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance cmd = d.hand("Decayed Commander", 0);
        CardInstance tiger = d.hand("Zombie Tiger", 0);
        d.hand("Celtic Guardian", 1);
        d.ok(0, new Action.NormalSummon(cmd.uid, List.of()));
        placeTrigger(d, cmd, "commander");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, tiger.zone());
        int hand = d.e.state().player(1).hand().size();
        d.toBattle(3);
        attack(d, 0, cmd, null);
        assertEquals(hand - 1, d.e.state().player(1).hand().size(), "attaque directe : 1 carte au hasard défaussée");
    }

    @Test
    void giantOrcRestsInDefenseAfterAttacking() {
        RealDuel d = new RealDuel();
        CardInstance orc = d.monster("Giant Orc", 0);
        d.toBattle(3);
        attack(d, 0, orc, null);
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, orc.position());
        assertFalse(d.submit(0, new Action.ChangePosition(orc.uid)).accepted(), "position bloquée");
    }

    @Test
    void ddCrazyBeastBanishesWhatItDestroysByBattle() {
        RealDuel d = new RealDuel();
        CardInstance beast = d.monster("D.D. Crazy Beast", 0);
        CardInstance foe = d.monster("Kuriboh", 1);
        d.toBattle(3);
        attack(d, 0, beast, foe);
        assertEquals(ZoneType.BANISHED, foe.zone());
    }

    @Test
    void spellCancellerStopsSpellActivationsAndNegatesFaceUpSpells() {
        RealDuel d = new RealDuel();
        CardInstance wall = d.monster("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance axe = d.hand("Axe of Despair", 0);
        d.activate(0, axe, wall);
        d.settle();
        assertEquals(1400 + 1000, d.e.effectiveAtk(wall));
        d.monster("Spell Canceller", 1);
        assertEquals(1400, d.e.effectiveAtk(wall), "effet de la Magie face recto annulé");
        assertFalse(d.canUse(0, d.hand("Dark Hole", 0)), "Magies non activables");
    }

    @Test
    void oldVindictiveMagicianDestroysAnOpponentsMonster() {
        RealDuel d = new RealDuel();
        CardInstance ovm = d.monster("Old Vindictive Magician", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(3, Phase.MAIN1);
        flip(d, 0, ovm);
        placeTrigger(d, ovm, "flip", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
    }

    @Test
    void desKoalaBurns400PerCardInTheOpponentsHand() {
        RealDuel d = new RealDuel();
        CardInstance koala = d.monster("Des Koala", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        int before = d.lp(1);
        int hand = d.e.state().player(1).hand().size();
        flip(d, 0, koala);
        d.settle();
        assertEquals(before - 400 * hand, d.lp(1));
    }

    @Test
    void darkCatReturnsTwoOpponentMonstersAndOneOfYours() {
        RealDuel d = new RealDuel();
        CardInstance cat = d.monster("Dark Cat with White Tail", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance a = d.monster("Kuriboh", 1);
        CardInstance b = d.monster("Celtic Guardian", 1);
        d.advanceTo(3, Phase.MAIN1);
        flip(d, 0, cat);
        placeTrigger(d, cat, "flip", a, b, cat);
        d.settle();
        assertEquals(ZoneType.HAND, a.zone());
        assertEquals(ZoneType.HAND, b.zone());
        assertEquals(ZoneType.HAND, cat.zone());
    }

    @Test
    void amazonessTigerAndPaladinGrowAndTheTigerShieldsTheOthers() {
        RealDuel d = new RealDuel();
        CardInstance tiger = d.monster("Amazoness Tiger", 0);
        CardInstance paladin = d.monster("Amazoness Paladin", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        assertEquals(1100 + 800, d.e.effectiveAtk(tiger), "2 Amazoness");
        assertEquals(1700 + 200, d.e.effectiveAtk(paladin));
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, paladin.uid)).accepted(), "seule Amazoness Tiger peut être attaquée");
        assertTrue(d.submit(1, new Action.DeclareAttack(foe.uid, tiger.uid)).accepted());
    }

    @Test
    void amazonessBlowpiperWeakensAMonsterEachStandby() {
        RealDuel d = new RealDuel();
        CardInstance pipe = d.monster("Amazoness Blowpiper", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(2, Phase.MAIN1);
        for (int i = 0; i < 40 && !(d.e.state().turnNumber() == 3 && d.decision() instanceof PendingDecision.PlaceTrigger); i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.ok(d.decision().player(), new Action.Pass());
        }
        placeTrigger(d, pipe, "blowpiper", foe);
        d.settle();
        assertEquals(3000 - 500, d.e.effectiveAtk(foe));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3000, d.e.effectiveAtk(foe), "jusqu'à la fin du tour");
    }

    @Test
    void ultimateObedientFiendAttacksOnlyAlone() {
        RealDuel d = new RealDuel();
        CardInstance fiend = d.monster("Ultimate Obedient Fiend", 0);
        CardInstance other = d.monster("Kuriboh", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(fiend.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas seul sur le Terrain");
        assertNotNull(other);
    }

    @Test
    void tribeInfectingVirusDestroysTheDeclaredType() {
        RealDuel d = new RealDuel();
        CardInstance virus = d.monster("Tribe-Infecting Virus", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance warrior = d.monster("Celtic Guardian", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance fodder = d.hand("Kuriboh", 0);
        d.activate(0, virus, "virus");
        pick(d, fodder);
        PendingDecision.SelectCards q = until(d, "ygocraft.select.declare_type");
        d.ok(0, new Action.Select(List.of(com.ygocraft.engine.card.MonsterRace.DRAGON.ordinal())));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fodder.zone(), "coût : défausse");
        assertEquals(ZoneType.GRAVEYARD, dragon.zone());
        assertEquals(ZoneType.MONSTER_ZONE, warrior.zone());
        assertNotNull(q);
    }

    @Test
    void magicalMerchantDigsToTheFirstSpellOrTrap() {
        RealDuel d = new RealDuel();
        CardInstance merchant = d.monster("Magical Merchant", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance m1 = d.deck("Kuriboh", 0), m2 = d.deck("Celtic Guardian", 0), spell = d.deck("Dark Hole", 0);
        d.e.state().reorderDeckTop(0, List.of(m1, m2, spell));        // dessus : Kuriboh, Celtic Guardian, Dark Hole
        flip(d, 0, merchant);
        d.settle();
        assertEquals(ZoneType.HAND, spell.zone());
        assertEquals(ZoneType.GRAVEYARD, m1.zone());
        assertEquals(ZoneType.GRAVEYARD, m2.zone());
    }

    @Test
    void magicalMerchantWithoutSpellOrTrapShowsTheWholeDeck() {
        RealDuel d = new RealDuel();                                   // Deck de remplissage : que des monstres
        CardInstance merchant = d.monster("Magical Merchant", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        int size = d.e.state().player(0).deck().size(), grave = d.e.state().player(0).graveyard().size();
        d.log.clear();
        flip(d, 0, merchant);
        d.settle();
        assertEquals(size, d.e.state().player(0).deck().size(), "rien ne quitte le Deck");
        assertEquals(grave, d.e.state().player(0).graveyard().size());
        assertEquals(size, d.log.stream().filter(ev -> ev instanceof DuelEvent.CardRevealed).count(),
                "tout le Deck montré (EDOPro : ConfirmCards puis ShuffleDeck)");
    }

    @Test
    void dimensionJarLetsBothPlayersBanishFromTheOtherGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance jar = d.monster("Dimension Jar", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance theirs = d.grave("Blue-Eyes White Dragon", 1);
        CardInstance mine = d.grave("Dark Magician", 0);
        d.advanceTo(3, Phase.MAIN1);
        flip(d, 0, jar);
        PendingDecision.SelectCards q0 = until(d, "ygocraft.select.banish_opponent_graveyard");
        assertEquals(0, q0.player());
        pick(d, theirs);
        PendingDecision.SelectCards q1 = until(d, "ygocraft.select.banish_opponent_graveyard");
        assertEquals(1, q1.player());
        pick(d, mine);
        d.settle();
        assertEquals(ZoneType.BANISHED, theirs.zone());
        assertEquals(ZoneType.BANISHED, mine.zone());
    }

    @Test
    void greatPhantomThiefDiscardsEveryCopyOfTheDeclaredName() {
        RealDuel d = new RealDuel();
        CardInstance thief = d.monster("Great Phantom Thief", 0);
        CardInstance h1 = d.hand("Dark Hole", 1), h2 = d.hand("Dark Hole", 1), keep = d.hand("Kuriboh", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(thief.uid, Action.DeclareAttack.DIRECT));
        PendingDecision.SelectCards name = until(d, "ygocraft.select.declare_name");
        int idx = name.optionKeys().indexOf("card:" + h1.data.id());
        assertTrue(idx >= 0);
        d.ok(0, new Action.Select(List.of(idx)));
        PendingDecision.SelectCards look = until(d, "ygocraft.select.look_hand");
        assertTrue(look.candidates().containsAll(List.of(h1.uid, h2.uid, keep.uid)), "toute la main est montrée");
        d.ok(0, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, h1.zone());
        assertEquals(ZoneType.GRAVEYARD, h2.zone());
        assertEquals(ZoneType.HAND, keep.zone());
    }

    @Test
    void pixieKnightLetsTheOpponentPutASpellOnTopOfTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance pixie = d.monster("Pixie Knight", 0);
        CardInstance spell = d.grave("Dark Hole", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, 0, pixie, foe);
        assertFalse(d.e.state().player(0).graveyard().contains(spell));
        assertEquals(spell.data.id(), d.e.state().player(0).deck().getFirst().data.id(), "sur le dessus du Deck");
    }

    @Test
    void cliffActivatesOnlyOneOfItsTwoEffects() {
        RealDuel d = new RealDuel();
        CardInstance cliff = d.monster("Dark Scorpion - Cliff the Trap Remover", 0);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(cliff.uid, Action.DeclareAttack.DIRECT));
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.ok(d.decision().player(), new Action.Pass());
        d.ok(0, new Action.Activate(cliff.uid, "cliff_destroy", List.of(trap.uid)));
        for (int i = 0; i < 30; i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.PlaceTrigger t) assertNotEquals("cliff_mill", t.trigger().effectKey(), "l'autre effet n'est pas proposé");
            if (x instanceof PendingDecision.OpenGameState) break;
            d.ok(x.player(), new Action.Pass());
        }
        assertEquals(ZoneType.GRAVEYARD, trap.zone());
        assertTrue(d.events(DuelEvent.CardDestroyed.class).stream().anyMatch(x -> x.uid() == trap.uid));
    }
}
