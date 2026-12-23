package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Produits spéciaux, lot K (Dark Beginning 1 à Shonen Jump Vol. 3) : un test par carte. */
class SpecialBatchKTest {
    private static void attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    /** Attaque refusée par le moteur. */
    private static void refused(RealDuel d, int p, CardInstance a, CardInstance t) {
        assertFalse(d.submit(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted());
    }

    @Test
    void bigShieldGardnaNegatesASpellAndTurnsToAttackAfterBeingAttacked() {
        RealDuel d = new RealDuel();
        CardInstance gardna = d.monster("Big Shield Gardna", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance beaver = d.monster("Beaver Warrior", 0), tribute = d.hand("Tribute to the Doomed", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, tribute, gardna);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, gardna.zone());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, gardna.position());
        d.toBattle(3);
        attack(d, 0, beaver, gardna);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, gardna.position());
    }

    @Test
    void makyuraAllowsExactlyOneTrapFromTheHandThisTurn() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance makyura = d.monster("Makyura the Destructor", 0);
        CardInstance first = d.hand("Jar of Greed", 0), second = d.hand("Jar of Greed", 0), hole = d.hand("Dark Hole", 0);
        assertFalse(d.canUse(0, first));
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, makyura.zone());
        assertTrue(d.canUse(0, first));
        d.activate(0, first);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, first.zone());
        assertFalse(d.canUse(0, second), "un seul Piège");
    }

    @Test
    void makyuraPermissionEndsWithTheTurn() {
        RealDuel d = SpecialBatchATest.main();
        d.monster("Makyura the Destructor", 0);
        CardInstance jar = d.hand("Jar of Greed", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(0, jar));
    }

    @Test
    void emesGrowsWithEachKill() {
        RealDuel d = new RealDuel();
        CardInstance emes = d.monster("Emes the Infinity", 0), beaver = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, 0, emes, beaver);
        d.settle();
        assertEquals(3200, d.atk(emes));
    }

    @Test
    void assailantBanishesItsKillerAndItself() {
        RealDuel d = new RealDuel();
        CardInstance assailant = d.monster("D.D. Assailant", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attack(d, 1, gaia, assailant);
        d.settle();
        assertEquals(ZoneType.BANISHED, d.e.state().card(gaia.uid).zone());
        assertEquals(ZoneType.BANISHED, d.e.state().card(assailant.uid).zone());
    }

    @Test
    void assailantBanishesAMonsterDestroyedWithIt() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("D.D. Assailant", 0), b = d.monster("D.D. Assailant", 1);
        d.toBattle(2);
        attack(d, 1, b, a);
        d.settle();
        assertEquals(ZoneType.BANISHED, d.e.state().card(a.uid).zone());
        assertEquals(ZoneType.BANISHED, d.e.state().card(b.uid).zone());
    }

    @Test
    void twinheadedBeastAttacksTwice() {
        RealDuel d = new RealDuel();
        CardInstance beast = d.monster("Twinheaded Beast", 0);
        d.toBattle(3);
        attack(d, 0, beast, null);
        d.settle();
        attack(d, 0, beast, null);
        d.settle();
        assertEquals(8000 - 2 * 1700, d.lp(1));
        refused(d, 0, beast, null);
    }

    @Test
    void luminousSoldierIsStrongerAgainstDarkOnlyDuringTheDamageStep() {
        RealDuel d = new RealDuel();
        CardInstance soldier = d.monster("Luminous Soldier", 0), kuriboh = d.monster("Kuriboh", 1), beaver = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, 0, soldier, kuriboh);
        assertEquals(2100, d.atk(soldier));
        d.settle();
        assertEquals(8000 - (2600 - 300), d.lp(1));
        assertEquals(2100, d.atk(soldier));
        d.toBattle(5);
        int before = d.lp(1);
        attack(d, 0, soldier, beaver);
        d.settle();
        assertEquals(before - 900, d.lp(1), "TERRE : pas de bonus");
    }

    @Test
    void magicalThornBurnsForEachDiscardedCard() {
        RealDuel d = SpecialBatchATest.main();
        d.setCard("Magical Thorn", 0).setFaceUp(true);
        int hand = d.handSize(1);
        d.activate(0, d.hand("Card Destruction", 0));
        d.settle();
        assertTrue(hand > 1);
        assertEquals(8000 - 500 * hand, d.lp(1));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void abyssSoldierDiscardsWaterToReturnACard() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance soldier = d.monster("Abyss Soldier", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        assertFalse(d.canUse(0, soldier), "aucun monstre EAU en main");
        CardInstance cost = d.hand("Abyss Soldier", 0);
        d.hand("Abyss Soldier", 0);
        d.activate(0, soldier, foe);
        d.ok(0, new Action.Select(java.util.List.of(cost.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, cost.zone());
        assertEquals(ZoneType.HAND, d.e.state().card(foe.uid).zone());
        assertFalse(d.canUse(0, soldier), "une fois par tour");
    }

    @Test
    void infernoHammerFlipsAnotherMonsterFaceDown() {
        RealDuel d = new RealDuel();
        CardInstance hammer = d.monster("Inferno Hammer", 0), beaver = d.monster("Beaver Warrior", 1), gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(3);
        attack(d, 0, hammer, beaver);
        d.toTrigger(hammer);
        PgdBatchDTest.fire(d, hammer, "hammer", gaia);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, gaia.position());
    }

    @Test
    void tevaStopsAttacksDuringTheNextOpponentTurnOnly() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance fodder = d.monster("Beaver Warrior", 0), teva = d.hand("Teva", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        d.ok(0, new Action.NormalSummon(teva.uid, java.util.List.of(fodder.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, teva.zone());
        d.toBattle(2);
        refused(d, 1, gaia, teva);
        d.toBattle(4);
        attack(d, 1, gaia, teva);
    }

    @Test
    void toonGeminiElfAttacksDirectlyWithToonWorldAndStealsACard() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Toon Gemini Elf", 0);
        d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        refused(d, 0, elf, null);
        CardInstance world = d.setCard("Toon World", 0);
        world.setFaceUp(true);
        int hand = d.handSize(1);
        attack(d, 0, elf, null);
        d.settle();
        assertEquals(6100, d.lp(1));
        assertEquals(hand - 1, d.handSize(1));
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), world);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(elf.uid).zone(), "détruite avec Toon World");
    }

    @Test
    void toonGeminiElfCannotAttackDirectlyPastAToonNorTheTurnItIsSummoned() {
        RealDuel d = new RealDuel();
        d.setCard("Toon World", 0).setFaceUp(true);
        CardInstance elf = d.monster("Toon Gemini Elf", 0);
        CardInstance foe = d.monster("Toon Gemini Elf", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance fresh = d.hand("Toon Gemini Elf", 0);
        d.ok(0, new Action.NormalSummon(fresh.uid, java.util.List.of()));
        d.settle();
        d.toBattle(3);
        refused(d, 0, elf, null);
        refused(d, 0, fresh, foe);
        attack(d, 0, elf, foe);
    }

    @Test
    void anOlderToonMustAttackToonGeminiElf() {
        RealDuel d = new RealDuel();
        d.setCard("Toon World", 0).setFaceUp(true);
        CardInstance mermaid = d.monster("Toon Mermaid", 0), elf = d.monster("Toon Gemini Elf", 1), beaver = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        refused(d, 0, mermaid, null);
        refused(d, 0, mermaid, beaver);
        attack(d, 0, mermaid, elf);
    }

    @Test
    void cyberSteinPays5000ForAFusion() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance stein = d.monster("Cyber-Stein", 0);
        d.e.state().createCard(RealDuel.card("Dark Paladin"), 0, ZoneType.EXTRA_DECK);
        assertFalse(d.canUse(0, stein), "Dark Paladin : seulement par Invocation Fusion");
        CardInstance dragon = d.e.state().createCard(RealDuel.card("Flame Swordsman"), 0, ZoneType.EXTRA_DECK);
        d.activate(0, stein);
        d.settle();
        assertEquals(3000, d.lp(0));
        assertEquals(BattlePosition.FACE_UP_ATTACK, d.e.state().card(dragon.uid).position());
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(dragon.uid).zone());
        d.e.state().createCard(RealDuel.card("Flame Swordsman"), 0, ZoneType.EXTRA_DECK);
        assertFalse(d.canUse(0, stein), "pas assez de LP");
    }

    @Test
    void archfiendOfGilferWeakensAMonsterFromTheGraveyard() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance gilfer = d.monster("Archfiend of Gilfer", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        d.activate(0, d.hand("Tribute to the Doomed", 0), gilfer);
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(0, new Action.Select(s.candidates().subList(0, 1)));
        d.toTrigger(gilfer);
        PgdBatchDTest.fire(d, gilfer, "possess", gaia);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, d.e.state().card(gilfer.uid).zone());
        assertEquals(1800, d.atk(gaia));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), d.e.state().card(gilfer.uid));
        d.settle();
        assertEquals(2300, d.atk(gaia));
    }

    /** Duels au hasard avec les cartes du lot et ce qui les déclenche (défausses, Pièges, Fusions). */
    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Big Shield Gardna", "Makyura the Destructor", "Emes the Infinity", "D.D. Assailant", "Twinheaded Beast", "Luminous Soldier",
                "Magical Thorn", "Abyss Soldier", "Inferno Hammer", "Teva", "Toon Gemini Elf", "Cyber-Stein", "Archfiend of Gilfer",
                "Toon World", "Card Destruction", "Trap Hole", "Jar of Greed", "Tribute to the Doomed", "Dark Hole", "Kuriboh"};
        FocusFuzzTest.run(60, 700_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of(RealDuel.card("Flame Swordsman").id()));
        });
    }
}
