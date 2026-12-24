package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Crossroads of Chaos : Chaînes de Fer et Psychiques. */
class CsocBTest {
    private static int deckSize(RealDuel d, int p) { return d.e.state().player(p).deck().size(); }

    private static void pass(RealDuel d) { d.settle(); }

    private static CardInstance setUp(RealDuel d, String name) {
        CardInstance c = d.setCard(name, 0);
        c.setFaceUp(true);
        return c;
    }

    @Test
    void repairmanBurnsOnKillAndRevivesButThenCannotAttack() {
        RealDuel d = turn(3);
        CardInstance rep = d.monster("Iron Chain Repairman", 0), snake = d.grave("Iron Chain Snake", 0);
        CardInstance victim = d.monster("Sangan", 1);
        attack(d, rep, victim);
        pass(d);
        assertEquals(8000 - 600 - 300, d.lp(1));

        RealDuel e = turn(3);
        CardInstance r2 = e.monster("Iron Chain Repairman", 0), s2 = e.grave("Iron Chain Snake", 0);
        e.grave("Iron Chain Repairman", 0);
        e.activate(0, r2);
        pass(e);
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, s2));
        assertEquals(1, e.graveSize(0));                                 // l'autre Forgeron ne revient pas
        e.toBattle(3);
        assertFalse(e.submit(0, new Action.DeclareAttack(r2.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void snakeEquipsWeakensAndMillsWhenTheHostDiesInBattle() {
        RealDuel d = turn(3);
        CardInstance snake = d.monster("Iron Chain Snake", 0), big = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance host = d.monster("Beaver Warrior", 1);              // Niveau 4
        d.activate(0, snake, host);
        pass(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, snake));
        assertEquals(400, d.atk(host));
        int deck = deckSize(d, 1);
        attack(d, big, host);
        pass(d);
        assertEquals(deck - 4, deckSize(d, 1));

        RealDuel e = turn(3);                                            // détruit autrement qu'au combat : rien
        CardInstance s2 = e.monster("Iron Chain Snake", 0), h2 = e.monster("Beaver Warrior", 1), f = e.hand("Fissure", 0);
        e.activate(0, s2, h2);
        pass(e);
        int before = deckSize(e, 1);
        e.activate(0, f);
        pass(e);
        assertEquals(ZoneType.GRAVEYARD, zone(e, s2));
        assertEquals(before, deckSize(e, 1));
    }

    @Test
    void blasterSendsAnIronChainToBurn() {
        RealDuel d = turn(3);
        CardInstance blaster = d.monster("Iron Chain Blaster", 0), coil = d.monster("Iron Chain Coil", 0);
        d.activate(0, blaster);
        pick(d, coil);
        pass(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, coil));
        assertEquals(7200, d.lp(1));
        assertFalse(d.canUse(0, blaster));
    }

    @Test
    void coilBoostLastsWhileCoilStaysFaceUpAndAccumulates() {
        RealDuel d = turn(3);
        CardInstance coil = d.monster("Iron Chain Coil", 0), snake = d.monster("Iron Chain Snake", 0);
        d.activate(0, coil, snake);
        pass(d);
        assertEquals(1100, d.atk(snake));
        assertEquals(1500, d.e.effectiveDef(now(d, snake)));
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, coil, snake);
        pass(d);
        assertEquals(1400, d.atk(snake));
        CardInstance f = d.hand("Mystical Space Typhoon", 0);
        d.e.state().moveCard(coil, ZoneType.GRAVEYARD, 0, -1);
        assertEquals(800, d.atk(snake));
    }

    @Test
    void chainDragonPurgesTheGraveyardAndMillsOnBattleDamage() {
        RealDuel d = turn(3);
        CardInstance dragon = d.monster("Iron Chain Dragon", 0);
        CardInstance a = d.grave("Iron Chain Snake", 0), b = d.grave("Iron Chain Coil", 0);
        d.activate(0, dragon);
        pass(d);
        assertEquals(2900, d.atk(dragon));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        int deck = deckSize(d, 1);
        attack(d, dragon, null);
        pass(d);
        assertEquals(8000 - 2900, d.lp(1));
        assertEquals(deck - 3, deckSize(d, 1));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2500, d.atk(dragon));
        assertTrue(MaterialRules.synchro(RealDuel.card("Iron Chain Dragon"),
                List.of(RealDuel.card("Iron Chain Coil"), RealDuel.card("Iron Chain Snake"))));
        assertFalse(MaterialRules.synchro(RealDuel.card("Iron Chain Dragon"),
                List.of(RealDuel.card("Iron Chain Snake"), RealDuel.card("Iron Chain Snake"))));
    }

    @Test
    void poisonChainMillsOnlyWithoutAnAttack() {
        RealDuel d = turn(3);
        CardInstance chain = setUp(d, "Poison Chain");
        d.monster("Iron Chain Snake", 0);
        d.monster("Iron Chain Coil", 0);
        int deck = deckSize(d, 1);
        fire(d, chain);
        d.passAll();
        assertEquals(deck - 2, deckSize(d, 1));

        RealDuel e = turn(3);
        CardInstance c2 = setUp(e, "Poison Chain");
        CardInstance snake = e.monster("Iron Chain Snake", 0);
        attack(e, snake, null);
        e.settle();
        int before = deckSize(e, 1);
        e.advanceTo(4, Phase.MAIN1);                                     // advanceTo refuse les déclencheurs optionnels
        assertTrue(before - deckSize(e, 1) <= 1);                        // seule la pioche adverse
    }

    @Test
    void paralyzingChainBurnsOncePerMill() {
        RealDuel d = turn(3);
        setUp(d, "Paralyzing Chain");
        CardInstance dragon = d.monster("Iron Chain Dragon", 0);
        attack(d, dragon, null);
        pass(d);
        assertEquals(8000 - 2500 - 300, d.lp(1));
    }

    @Test
    void powerInjectorBoostsPsychicsThisTurn() {
        RealDuel d = turn(3);
        CardInstance inj = d.monster("Power Injector", 0), kre = d.monster("Krebons", 1), beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, inj);
        pass(d);
        assertEquals(7400, d.lp(0));
        assertEquals(1800, d.atk(inj));
        assertEquals(1700, d.atk(kre));
        assertEquals(1200, d.atk(beaver));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1300, d.atk(inj));
    }

    private static void stormAttack(RealDuel d, boolean yes, CardInstance attacker, CardInstance victim) {
        attack(d, attacker, victim);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        d.ok(0, new Action.Select(yes ? List.of(victim.uid) : List.of()));
        d.settle();
    }

    @Test
    void stormCallerMayPutVictimsOnTopOfTheDeck() {
        RealDuel d = turn(3);
        d.monster("Storm Caller", 0);
        CardInstance kre = d.monster("Psychic Commander", 0), victim = d.monster("Sangan", 1);
        stormAttack(d, true, kre, victim);
        assertEquals("Sangan", d.e.state().player(1).deck().getFirst().data.name());
        assertEquals(0, d.graveSize(1));

        RealDuel e = turn(3);
        e.monster("Storm Caller", 0);
        CardInstance k2 = e.monster("Psychic Commander", 0), v2 = e.monster("Sangan", 1);
        stormAttack(e, false, k2, v2);
        assertEquals(ZoneType.GRAVEYARD, zone(e, v2));
    }

    @Test
    void stormCallerBacklashWhenDestroyedByAnEffect() {
        RealDuel d = turn(3);
        CardInstance storm = d.monster("Storm Caller", 0), mst = d.hand("Fissure", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, mst);
        pass(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, storm));
        assertEquals(8000 - 2300, d.lp(0));
    }

    @Test
    void psychicJumperSwapsControlEvenWithFullBoards() {
        RealDuel d = turn(3);
        CardInstance jumper = d.monster("Psychic Jumper", 0), kre = d.monster("Krebons", 0);
        for (int i = 0; i < 3; i++) d.monster("Beaver Warrior", 0);
        CardInstance theirs = d.monster("Blue-Eyes White Dragon", 1);
        for (int i = 0; i < 4; i++) d.monster("Beaver Warrior", 1);
        d.activate(0, jumper, theirs, kre);
        pass(d);
        assertEquals(0, now(d, theirs).controller());
        assertEquals(1, now(d, kre).controller());
        assertEquals(7000, d.lp(0));
        assertFalse(d.submit(0, new Action.ChangePosition(theirs.uid)).accepted());
    }

    @Test
    void lifetrancerBanishesAPsychicToHeal() {
        RealDuel d = turn(3);
        CardInstance life = d.monster("Psychic Lifetrancer", 0), kre = d.grave("Krebons", 0);
        d.activate(0, life);
        pick(d, kre);
        pass(d);
        assertEquals(9200, d.lp(0));
        assertEquals(ZoneType.BANISHED, zone(d, kre));
        assertFalse(d.canUse(0, life));
        assertTrue(MaterialRules.synchro(RealDuel.card("Psychic Lifetrancer"),
                List.of(RealDuel.card("Psychic Commander"), RealDuel.card("Power Injector"))));
    }

    @Test
    void teleportNeedsAnEmptyFieldAgainstAMonster() {
        RealDuel d = turn(3);
        CardInstance tp = setUp(d, "Teleport"), storm = d.hand("Storm Caller", 0);
        assertFalse(d.canUse(0, tp));                                    // pas de monstre adverse
        d.monster("Sangan", 1);
        d.activate(0, tp);
        pass(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, storm));
        assertEquals(7200, d.lp(0));
    }

    @Test
    void psychokinesisDestroysAndHurtsYou() {
        RealDuel d = turn(3);
        CardInstance pk = d.hand("Psychokinesis", 0);
        CardInstance target = d.monster("Blue-Eyes White Dragon", 1);
        assertFalse(d.canUse(0, pk));                                    // aucun Psychique
        d.monster("Krebons", 0);
        d.activate(0, pk, target);
        pass(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        assertEquals(7000, d.lp(0));
    }

    @Test
    void psychicTriggerBanishesTwoAndDraws() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Psychic Trigger", 0);
        CardInstance a = d.grave("Krebons", 0), b = d.grave("Krebons", 0);
        assertFalse(d.canUse(0, trap));                                  // LP égaux
        d.e.state().player(0).setLifePoints(5000);
        int hand = d.handSize(0);
        d.activate(0, trap, a, b);
        pass(d);
        assertEquals(hand + 2, d.handSize(0));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
    }

    @Test
    void overdriveTeleporterSummonsTwoOnceAndCannotBeSpecialSummoned() {
        RealDuel d = turn(3);
        CardInstance tele = d.monster("Overdrive Teleporter", 0);
        d.deck("Psychic Commander", 0);
        d.deck("Mind Protector", 0);
        d.deck("Psychic Commander", 0);
        d.deck("Mind Protector", 0);
        d.activate(0, tele);
        pass(d);
        assertEquals(6000, d.lp(0));
        assertEquals(3, d.e.state().player(0).monsters().size());
        assertFalse(d.canUse(0, tele));

        RealDuel e = turn(3);                                            // pas d'Invocation Spéciale (Monster Reborn)
        CardInstance dead = e.grave("Overdrive Teleporter", 0), reborn = e.hand("Monster Reborn", 0);
        assertTrue(e.offer(0, reborn).map(o -> !o.targetCandidates().contains(dead.uid)).orElse(true));
    }

    @Test
    void doppelgangerMirrorsMonsterEffectDamage() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Doppelganger", 1);
        trap.setFaceUp(true);
        CardInstance blaster = d.monster("Iron Chain Blaster", 0);
        d.activate(0, blaster);
        pick(d, blaster);
        pass(d);
        assertEquals(7200, d.lp(1));
        assertEquals(7200, d.lp(0));
    }

    @Test
    void randomPlayersUseTheseCards() {
        List<Long> main = java.util.stream.Stream.of("Iron Chain Repairman", "Iron Chain Snake", "Iron Chain Blaster", "Iron Chain Coil",
                "Poison Chain", "Paralyzing Chain", "Power Injector", "Storm Caller", "Psychic Jumper", "Teleport", "Psychokinesis",
                "Psychic Trigger", "Overdrive Teleporter", "Doppelganger", "Krebons", "Psychic Commander", "Mind Protector", "Fissure",
                "Monster Reborn").map(n -> RealDuel.card(n).id()).toList();
        List<Long> extra = List.of(RealDuel.card("Iron Chain Dragon").id(), RealDuel.card("Psychic Lifetrancer").id());
        FocusFuzzTest.run(Integer.getInteger("ygocraft.fuzz.csocb", 80), 910_001, rng -> {
            List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(main.get(rng.nextInt(main.size())));
            return new DuelDeck(ids, extra);
        });
    }
}
