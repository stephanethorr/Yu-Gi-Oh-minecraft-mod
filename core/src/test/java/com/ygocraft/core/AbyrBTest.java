package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ABYR lot B : un test de comportement au moins par carte. */
class AbyrBTest {

    /** Duel au tour 3 (joueur 0), mains vides. */
    static RealDuel start() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    // ---- Prophétie

    @Test void stoicCherche() {
        RealDuel d = start();
        CardInstance stoic = d.monster("Stoic of Prophecy", 0);
        d.deck("Hermit of Prophecy", 0);
        d.deck("Emperor of Prophecy", 0);
        d.monster("Summoned Skull", 1);
        d.toBattle(3);
        CardInstance attacker = d.onField(1, "Summoned Skull");
        d.ok(0, new Action.NextPhase());
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.ok(1, new Action.DeclareAttack(attacker.uid, stoic.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, stoic));
        assertTrue(d.where(0, ZoneType.HAND, c -> c.data.name().equals("Hermit of Prophecy")).size() == 1, "Niveau 3 « Prophecy » ajouté");
    }

    @Test void hermitEtStarHallComptentApresResolution() {
        RealDuel d = start();
        CardInstance hermit = d.monster("Hermit of Prophecy", 0);
        CardInstance hall = field(d, "Spellbook Star Hall", 0);
        CardInstance secrets = d.hand("Spellbook of Secrets", 0);
        d.deck("Spellbook of Power", 0);
        d.activate(0, secrets);
        d.settle();
        assertEquals(5, d.e.effectiveLevel(now(d, hermit)));
        assertEquals(1600, d.atk(hermit), "1200 + 300 + 100 du Compteur Magie");
        assertEquals(1, d.e.viewFor(0).markersOf(hall.uid).isEmpty() ? 0 : 1, "compteur visible");
        // une Magie qui n'est pas « Spellbook » ne compte pas
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        d.settle();
        assertEquals(5, d.e.effectiveLevel(now(d, hermit)));
    }

    @Test void hermitPerdTousEnSeRetournant() {
        RealDuel d = start();
        CardInstance hermit = d.monster("Hermit of Prophecy", 0);
        d.deck("Spellbook of Power", 0);
        d.activate(0, d.hand("Spellbook of Secrets", 0));
        d.settle();
        CardInstance book = d.setCard("Book of Moon", 0);
        d.activate(0, book, now(d, hermit));
        d.settle();
        assertFalse(now(d, hermit).isFaceUp());
        d.endTurn();
        d.endTurn();
        d.ok(0, new Action.FlipSummon(hermit.uid));
        d.settle();
        assertEquals(3, d.e.effectiveLevel(now(d, hermit)));
        assertEquals(1200, d.atk(hermit));
    }

    @Test void starHallDetruitCherche() {
        RealDuel d = start();
        CardInstance hall = field(d, "Spellbook Star Hall", 0);
        d.deck("Spellbook of Power", 0);
        d.deck("Stoic of Prophecy", 0);
        d.deck("Emperor of Prophecy", 0);
        d.activate(0, d.hand("Spellbook of Secrets", 0));
        d.settle();
        CardInstance mst = d.setCard("Mystical Space Typhoon", 0);
        d.activate(0, mst, hall);
        d.passAll();
        fire(d, hall);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Stoic of Prophecy")).size(), "Niveau ≤ 1 compteur");
        assertTrue(d.where(0, ZoneType.HAND, c -> c.data.name().equals("Emperor of Prophecy")).isEmpty());
    }

    @Test void justiceEnEndPhase() {
        RealDuel d = start();
        CardInstance justice = d.monster("Justice of Prophecy", 0);
        d.deck("Emperor of Prophecy", 0);
        d.deck("Spellbook of Power", 0);
        d.deck("Spellbook of Secrets", 0);
        d.activate(0, d.hand("Spellbook of Secrets", 0));
        d.settle();
        fire(d, justice);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, justice));
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Emperor of Prophecy")).size());
    }

    @Test void justiceSansMagieNonProposee() {
        RealDuel d = start();
        CardInstance justice = d.monster("Justice of Prophecy", 0);
        d.deck("Emperor of Prophecy", 0);
        d.deck("Spellbook of Power", 0);
        d.endTurn();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, justice));
    }

    @Test void justiceActivationAnnuleeNeComptePas() {
        RealDuel d = start();
        CardInstance justice = d.monster("Justice of Prophecy", 0);
        d.deck("Emperor of Prophecy", 0);
        d.deck("Spellbook of Power", 0);
        CardInstance secrets = d.hand("Spellbook of Secrets", 0);
        CardInstance jammer = d.setCard("Magic Jammer", 1);
        d.hand("Beaver Warrior", 1);
        d.activate(0, secrets);
        d.windowFor(1);
        d.activate(1, jammer);
        d.settle();
        d.endTurn();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, justice));
        assertEquals(4, d.e.state().turnNumber());
    }

    @Test void empereurPrendLeControle() {
        RealDuel d = start();
        CardInstance emp = d.monster("Emperor of Prophecy", 0);
        CardInstance fodder = d.monster("Stoic of Prophecy", 0);
        CardInstance book = d.grave("Spellbook of Power", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, emp, foe);
        d.passThenPick(fodder, book);
        d.settle();
        assertEquals(0, now(d, foe).controller());
        assertEquals(ZoneType.BANISHED, zone(d, fodder));
        d.toBattle(3);
        assertFalse(d.e.canAttack(0, emp.uid, Action.DeclareAttack.DIRECT), "ne peut pas attaquer");
        d.endTurn();
        assertEquals(1, now(d, foe).controller());
    }

    @Test void empereurApresAttaqueNonPropose() {
        RealDuel d = start();
        CardInstance emp = d.monster("Emperor of Prophecy", 0);
        d.monster("Stoic of Prophecy", 0);
        d.grave("Spellbook of Power", 0);
        d.monster("Beaver Warrior", 1);
        CardInstance foe = d.onField(1, "Beaver Warrior");
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(emp.uid, foe.uid));
        d.settle();
        d.monster("Summoned Skull", 1);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.canUse(0, emp));
    }

    @Test void foolEnvoiePuisEvolue() {
        RealDuel d = start();
        CardInstance fool = d.monster("Fool of Prophecy", 0);
        for (String n : List.of("Spellbook of Power", "Spellbook of Life", "Spellbook of Wisdom", "Spellbook of Eternity")) d.grave(n, 0);
        CardInstance fifth = d.deck("Spellbook of Secrets", 0);
        d.deck("Dark Magician", 0);
        d.activate(0, fool);
        d.passThenPick(fifth);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fifth));
        fire(d, fool);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Dark Magician")).getFirst());
        d.settle();
        assertNotNull(d.onField(0, "Dark Magician"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fool));
    }

    @Test void foolSans5NomsNeProposePas() {
        RealDuel d = start();
        CardInstance fool = d.monster("Fool of Prophecy", 0);
        d.deck("Spellbook of Secrets", 0);
        d.deck("Dark Magician", 0);
        d.activate(0, fool);
        d.settle();
        d.endTurn();
        assertNull(d.onField(0, "Dark Magician"));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fool));
    }

    @Test void faucheur5() {
        RealDuel d = start();
        for (String n : List.of("Spellbook of Power", "Spellbook of Life", "Spellbook of Wisdom", "Spellbook of Eternity", "Spellbook of Secrets")) d.grave(n, 0);
        d.deck("Spellbook of Fate", 0);
        d.deck("Dark Magician", 0);
        d.monster("Beaver Warrior", 0);
        CardInstance reaper = d.hand("Reaper of Prophecy", 0);
        normal(d, 0, reaper, d.onField(0, "Beaver Warrior"));
        fire(d, reaper);
        d.settle();
        assertEquals(2600, d.atk(reaper));
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Spellbook of Fate")).size());
        assertNotNull(d.onField(0, "Dark Magician"));
    }

    @Test void faucheur3SeulementAtk() {
        RealDuel d = start();
        for (String n : List.of("Spellbook of Power", "Spellbook of Life", "Spellbook of Wisdom", "Spellbook of Wisdom")) d.grave(n, 0);
        d.deck("Spellbook of Fate", 0);
        d.monster("Beaver Warrior", 0);
        CardInstance reaper = d.hand("Reaper of Prophecy", 0);
        normal(d, 0, reaper, d.onField(0, "Beaver Warrior"));
        fire(d, reaper);
        d.settle();
        assertEquals(2600, d.atk(reaper));
        assertTrue(d.where(0, ZoneType.HAND, c -> c.data.name().equals("Spellbook of Fate")).isEmpty());
    }

    @Test void imperatriceExcaveEtDetruit() {
        RealDuel d = start();
        CardInstance empress = extra(d, "Empress of Prophecy", 0);
        CardInstance a = d.monster("Emperor of Prophecy", 0), b = d.monster("Emperor of Prophecy", 0);
        d.ok(0, new Action.ProcedureSummon(empress.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(2600, d.atk(empress), "2000 + 2 Matériels");
        CardInstance foe = d.monster("Summoned Skull", 1);
        // le Deck ne contient que des « Spellbook » : les 5 du dessus en sont
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        for (int i = 0; i < 6; i++) d.deck("Spellbook of Power", 0);
        d.activate(0, empress);
        d.choose(a);
        d.passAll();
        var q = untilQuestion(d);
        assertEquals("ygocraft.select.destroy", q.promptKey());
        d.ok(0, new Action.Select(List.of(foe.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(6, d.e.state().player(0).deck().size(), "cartes replacées");
    }

    // ---- « Spellbook »

    @Test void eternite() {
        RealDuel d = start();
        CardInstance card = d.hand("Spellbook of Eternity", 0);
        assertFalse(d.canUse(0, card));
        d.banished("Spellbook of Eternity", 0);
        assertFalse(d.canUse(0, card), "elle-même exclue");
        CardInstance power = d.banished("Spellbook of Power", 0);
        d.activate(0, card, power);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, power));
        CardInstance two = d.hand("Spellbook of Eternity", 0);
        d.banished("Spellbook of Secrets", 0);
        assertFalse(d.canUse(0, two), "1 par tour");
    }

    @Test void destinUneSeuleParTour() {
        RealDuel d = start();
        d.monster("Stoic of Prophecy", 0);
        CardInstance set = d.setCard("Mystical Space Typhoon", 1);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance fate = d.hand("Spellbook of Fate", 0);
        d.grave("Spellbook of Power", 0);
        assertTrue(d.offer(0, fate, "fate#bounce").isPresent());
        assertFalse(d.offer(0, fate, "fate#flip").isPresent(), "2 Magies requises");
        d.grave("Spellbook of Secrets", 0);
        d.grave("Spellbook of Wisdom", 0);
        assertTrue(d.offer(0, fate, "fate#banish").isPresent());
        d.activate(0, fate, "fate#bounce");
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards q; i++) d.ok(0, new Action.Select(q.candidates().subList(0, q.min())));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, set));
        CardInstance second = d.hand("Spellbook of Fate", 0);
        assertFalse(d.canUse(0, second), "1 « Destin » par tour, quel que soit l'effet");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    @Test void destinChangePositionEtBannit() {
        RealDuel d = start();
        d.monster("Stoic of Prophecy", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.grave("Spellbook of Power", 0);
        d.grave("Spellbook of Secrets", 0);
        CardInstance fate = d.hand("Spellbook of Fate", 0);
        d.activate(0, fate, "fate#flip");
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(q.candidates().contains(foe.uid) ? List.of(foe.uid) : q.candidates().subList(0, q.min())));
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(0, new Action.Select(List.of(foe.uid)));
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, foe).position());
    }

    @Test void heliosphereEtInterdiction() {
        RealDuel d = start();
        for (int i = 0; i < 5; i++) d.grave("Spellbook of Power", 0);
        CardInstance helio = d.hand("Spellbook Library of the Heliosphere", 0);
        CardInstance pot = d.hand("Pot of Greed", 0);
        int before = d.handSize(0);
        d.activate(0, helio);
        d.settle();
        assertEquals(before - 1, d.handSize(0), "les 2 dévoilées (Beaver) retournent dans le Deck");
        assertFalse(d.canUse(0, pot), "plus de Magie hors « Spellbook »");
    }

    @Test void heliosphereApresAutreMagie() {
        RealDuel d = start();
        for (int i = 0; i < 5; i++) d.grave("Spellbook of Power", 0);
        CardInstance helio = d.hand("Spellbook Library of the Heliosphere", 0);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertFalse(d.canUse(0, helio));
    }

    @Test void tourEnStandbyPuisChute() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        CardInstance tower = field(d, "The Grand Spellbook Tower", 0);
        d.monster("Stoic of Prophecy", 0);
        CardInstance power = d.grave("Spellbook of Power", 0);
        toUpkeep(d);
        fire(d, tower);
        d.passThenPick(power);
        assertEquals(2, d.where(0, ZoneType.HAND, c -> true).size(), "pioche normale + 1 carte de la Tour");
        assertEquals("Spellbook of Power", d.e.state().player(0).deck().getLast().data.name());
        d.grave("Spellbook of Secrets", 0);
        d.deck("Stoic of Prophecy", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance typhoon = d.setCard("Mystical Space Typhoon", 1);
        d.ok(1, new Action.NextPhase());
        d.windowFor(1);
        d.activate(1, typhoon, now(d, tower));
        d.passAll();
        fire(d, tower);
        d.settle();
        assertTrue(d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Stoic of Prophecy")).size() >= 2);
    }

    @Test void maitreCopie() {
        RealDuel d = start();
        d.monster("Stoic of Prophecy", 0);
        CardInstance master = d.hand("Spellbook of the Master", 0);
        assertFalse(d.canUse(0, master));
        d.hand("Spellbook of Wisdom", 0);
        CardInstance eternity = d.grave("Spellbook of Eternity", 0);
        assertFalse(d.canUse(0, master), "rien à cibler pour Éternité");
        CardInstance banished = d.banished("Spellbook of Power", 0);
        d.activate(0, master);
        d.choose(d.where(0, ZoneType.HAND, c -> c.data.name().equals("Spellbook of Wisdom")).getFirst(), eternity);
        d.choose(banished);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, banished));
        assertEquals(ZoneType.GRAVEYARD, zone(d, eternity));
    }

    // ---- Madolche

    @Test void cruffssantRappelle() {
        RealDuel d = start();
        CardInstance cr = d.monster("Madolche Cruffssant", 0);
        CardInstance other = d.monster("Madolche Mewfeuille", 0);
        d.activate(0, cr, other);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, other));
        assertEquals(1800, d.atk(cr));
        assertEquals(4, d.e.effectiveLevel(now(d, cr)));
    }

    @Test void marmabonneFuitEtRecupere() {
        RealDuel d = start();
        CardInstance m = d.monster("Madolche Marmalmaide", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance ticket = d.grave("Madolche Ticket", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.endTurn();
        d.ok(1, new Action.NextPhase());
        d.ok(1, new Action.DeclareAttack(foe.uid, m.uid));
        for (int i = 0; i < 30 && d.e.state().turnNumber() == 4; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().effectKey().equals("flip"))
                d.ok(0, new Action.Activate(m.uid, "flip", List.of(ticket.uid)));
            else if (d.decision() instanceof PendingDecision.OpenGameState) break;
            else d.settleOneForTest();
        }
        assertEquals(ZoneType.HAND, zone(d, ticket));
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Madolche Marmalmaide")).size(), "mélangée dans le Deck");
    }

    @Test void messaglaceAvecBete() {
        RealDuel d = start();
        d.monster("Madolche Mewfeuille", 0);
        CardInstance m = d.hand("Madolche Messengelato", 0);
        d.deck("Madolche Ticket", 0);
        CardInstance pal = d.setCard("Madolchepalooza", 0);
        d.activate(0, pal);
        d.passAll();
        d.choose(m);
        for (int i = 0; i < 6 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        fire(d, m);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Madolche Ticket")).size());
    }

    @Test void messaglaceSansBete() {
        RealDuel d = start();
        CardInstance m = d.hand("Madolche Messengelato", 0);
        d.deck("Madolche Ticket", 0);
        d.activate(0, d.setCard("Madolchepalooza", 0));
        d.settle();
        assertTrue(d.where(0, ZoneType.HAND, c -> c.data.name().equals("Madolche Ticket")).isEmpty());
        d.endTurn();
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Madolche Messengelato")).size(), "mélangée en End Phase");
    }

    @Test void ticketAjouteOuInvoque() {
        RealDuel d = start();
        field(d, "Madolche Ticket", 0);
        CardInstance fairy = d.monster("Madolche Puddingcess", 0);
        CardInstance cr = d.monster("Madolche Cruffssant", 0);
        CardInstance mew = d.monster("Madolche Mewfeuille", 0);
        CardInstance wanted = d.deck("Madolche Baaple", 0);
        d.activate(0, cr, mew);
        d.passAll();
        d.choose(wanted);
        if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(0, new Action.Select(List.of(1)));
        d.settle();
        assertNotNull(d.onField(0, "Madolche Baaple"), "Invoquée grâce à la Fée");
        assertNotNull(fairy);
    }

    @Test void tiaramisu() {
        RealDuel d = start();
        CardInstance queen = extra(d, "Madolche Queen Tiaramisu", 0);
        CardInstance a = d.monster("Madolche Butlerusk", 0), b = d.monster("Madolche Magileine", 0);
        d.ok(0, new Action.ProcedureSummon(queen.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance g1 = d.grave("Madolche Baaple", 0), g2 = d.grave("Madolche Ticket", 0);
        CardInstance foe1 = d.monster("Summoned Skull", 1), foe2 = d.setCard("Mirror Force", 1);
        d.activate(0, queen, g1, g2);
        d.choose(a);
        d.passAll();
        var q = untilQuestion(d);
        d.ok(q.player(), new Action.Select(List.of(foe1.uid, foe2.uid)));
        d.settle();
        assertEquals(0, d.where(1, ZoneType.MONSTER_ZONE, c -> true).size() + d.where(1, ZoneType.SPELL_TRAP_ZONE, c -> true).size());
        assertEquals(List.of("Madolche Butlerusk"), d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().startsWith("Madolche")).stream().map(c -> c.data.name()).toList(), "il ne reste que le Matériel détaché");
    }

    // ---- divers

    @Test void lotteAgile() {
        RealDuel d = start();
        CardInstance angler = d.hand("Nimble Angler", 0);
        d.deck("Nimble Momonga", 0);
        d.deck("Nimble Manta", 0);
        d.deck("Nimble Angler", 0);
        d.monster("Beaver Warrior", 0);
        d.activate(0, d.hand("Card Destruction", 0));
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        fire(d, angler);
        d.passAll();
        var q = untilQuestion(d);
        assertEquals(2, q.candidates().size(), "Lotte exclue");
        d.ok(0, new Action.Select(q.candidates().subList(0, 2)));
        d.settle();
        assertNotNull(d.onField(0, "Nimble Momonga"));
        assertNotNull(d.onField(0, "Nimble Manta"));
    }

    @Test void porteTannhauser() {
        RealDuel d = start();
        CardInstance a = d.monster("Stoic of Prophecy", 0), b = d.monster("Mystical Elf", 0), c = d.monster("Beaver Warrior", 0);
        CardInstance gate = d.hand("Tannhauser Gate", 0);
        assertFalse(d.offer(0, gate).orElseThrow().targetCandidates().contains(c.uid), "ATK > 1000");
        d.activate(0, gate, a, b);
        d.settle();
        assertEquals(5, d.e.effectiveLevel(now(d, a)));
        assertEquals(5, d.e.effectiveLevel(now(d, b)));
    }

    @Test void porteTannhauserPasseDevantUnNiveauDevientNAnterieur() {
        RealDuel d = start();
        CardInstance a = d.monster("Stoic of Prophecy", 0), b = d.monster("Mystical Elf", 0);
        CardInstance lab = d.setCard("Level Conversion Lab", 0), dice = d.hand("Summoned Skull", 0);
        d.activate(0, lab);
        d.choose(dice);
        d.settle();
        CardInstance gate = d.hand("Tannhauser Gate", 0);
        int sum = d.e.effectiveLevel(now(d, a)) + d.e.effectiveLevel(now(d, b));
        d.activate(0, gate, a, b);
        d.settle();
        assertEquals(sum, d.e.effectiveLevel(now(d, a)));
    }

    @Test void espritPolluant() {
        RealDuel d = start();
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance card = d.hand("Mind Pollutant", 0);
        CardInstance wrong = d.hand("Beaver Warrior", 0);
        assertFalse(d.canUse(0, card));
        CardInstance cost = d.hand("Summoned Skull", 0);
        d.activate(0, card);
        d.choose(cost);
        d.choose(foe);
        d.settle();
        assertEquals(0, now(d, foe).controller());
        assertEquals(ZoneType.HAND, zone(d, wrong));
        d.endTurn();
        assertEquals(1, now(d, foe).controller());
    }

    @Test void unification() {
        RealDuel d = turn(2);
        field(d, "Unification", 0);
        CardInstance a = d.monster("Stoic of Prophecy", 0), b = d.monster("Summoned Skull", 0), c = d.monster("Mystical Elf", 0);
        toUpkeep(d);
        d.advanceTo(3, Phase.STANDBY);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a), "premier choisi : son Niveau est déclaré");
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
    }

    @Test void archerChachaka() {
        RealDuel d = start();
        CardInstance archer = d.monster("Chachaka Archer", 0);
        CardInstance set = d.setCard("Mirror Force", 1);
        d.activate(0, archer, set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertFalse(d.canUse(0, archer));
    }

    // ---- primitives

    @Test void activationAnnuleeRendLUnParTour() {
        RealDuel d = start();
        CardInstance power = d.banished("Spellbook of Power", 0);
        CardInstance one = d.hand("Spellbook of Eternity", 0), two = d.hand("Spellbook of Eternity", 0);
        CardInstance jammer = d.setCard("Magic Jammer", 1);
        d.hand("Beaver Warrior", 1);
        d.activate(0, one, power);
        d.windowFor(1);
        d.activate(1, jammer);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, power));
        d.activate(0, two, power);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, power));
    }

    @Test void chateauOffreLaMainAvecTiaramisu() {
        RealDuel d = start();
        field(d, "Madolche Chateau", 0);
        CardInstance queen = extra(d, "Madolche Queen Tiaramisu", 0);
        CardInstance a = d.monster("Madolche Butlerusk", 0), b = d.monster("Madolche Magileine", 0);
        d.ok(0, new Action.ProcedureSummon(queen.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance baaple = d.grave("Madolche Baaple", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, queen, baaple);
        d.choose(a);
        d.passAll();
        var q = untilQuestion(d);
        assertEquals("ygocraft.select.madolche_return", q.promptKey());
        d.ok(0, new Action.Select(List.of(1)));
        d.passAll();
        d.choose(foe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, baaple));
        assertEquals(1, d.where(1, ZoneType.DECK, c -> c.data.name().equals("Summoned Skull")).size());
    }

    @Test void ticketApresFuiteDeMadolche() {
        RealDuel d = start();
        field(d, "Madolche Ticket", 0);
        CardInstance mew = d.monster("Madolche Mewfeuille", 0);
        CardInstance wanted = d.deck("Madolche Baaple", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(mew.uid, foe.uid));
        d.settle();
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().startsWith("Madolche")).size(), "cherchée après le mélange");
    }

    @Test void ticketPasPourUnCout() {
        RealDuel d = start();
        field(d, "Madolche Ticket", 0);
        d.deck("Madolche Baaple", 0);
        d.monster("Madolche Mewfeuille", 0);
        d.endTurn();
        assertTrue(d.where(0, ZoneType.HAND, c -> c.data.name().startsWith("Madolche")).isEmpty());
    }

    @Test void palooza_retourneEtRevient_plusMelange() {
        RealDuel d = start();
        CardInstance mew = d.hand("Madolche Mewfeuille", 0);
        CardInstance cr = d.monster("Madolche Cruffssant", 0);
        d.activate(0, d.setCard("Madolchepalooza", 0));
        d.passAll();
        d.choose(mew);
        d.settle();
        d.activate(0, cr, now(d, mew));
        d.settle();
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, mew), "revenue en main : n'est plus mélangée");
    }
}
