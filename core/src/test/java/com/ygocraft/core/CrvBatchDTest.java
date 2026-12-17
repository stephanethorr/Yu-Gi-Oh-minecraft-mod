package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** CRV, lot D : combat / Damage Step. */
class CrvBatchDTest {

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    @Test
    void steamroidGainsWhenAttackingAndLosesWhenAttacked() {
        RealDuel d = new RealDuel();
        CardInstance steam = d.monster("Steamroid", 0);
        d.monster("Beaver Warrior", 1);
        CardInstance beaver = d.monster("Beaver Warrior", 1);
        assertEquals(1800, d.atk(steam), "hors Damage Step");
        d.toBattle(2);
        attack(d, 1, beaver, steam);                 // 1200 contre 1800 - 500
        d.settle();
        assertEquals(8000 - 100, d.lp(1));
        d.toBattle(3);
        attack(d, 0, steam, d.onField(1, "Beaver Warrior"));   // 1800 + 500 contre 1200
        d.settle();
        assertEquals(8000 - 100 - 1100, d.lp(1));
    }

    @Test
    void skyscraperBoostsAHeroAttackingAStrongerMonsterOnly() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Skyscraper", 0));
        d.settle();
        CardInstance avian = d.monster("Elemental HERO Avian", 0);       // 1000
        CardInstance spark = d.monster("Elemental HERO Sparkman", 0);    // 1600
        d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, 0, avian, d.onField(1, "Beaver Warrior"));             // 2000 contre 1200
        d.settle();
        assertEquals(8000 - 800, d.lp(1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, avian));
        attack(d, 0, spark, d.onField(1, "Beaver Warrior"));             // 1600 contre 1200 : pas de bonus
        d.settle();
        assertEquals(8000 - 800 - 400, d.lp(1));
    }

    @Test
    void drillroidDestroysADefenderBeforeDamageCalculation() {
        RealDuel d = new RealDuel();
        CardInstance drill = d.monster("Drillroid", 0);
        CardInstance elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);   // DEF 2000
        d.toBattle(3);
        attack(d, 0, drill, elf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(8000, d.lp(0), "pas de dommages de rebond");
        assertTrue(d.events(DuelEvent.CardDestroyed.class).stream().anyMatch(x -> x.uid() == elf.uid && !x.byBattle()));
    }

    @Test
    void gyroidSurvivesOnlyTheFirstBattleOfTheTurn() {
        RealDuel d = new RealDuel();
        CardInstance gyro = d.monster("Gyroid", 0);
        CardInstance g1 = d.monster("Gaia The Fierce Knight", 1), g2 = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attack(d, 1, g1, gyro);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gyro));
        assertEquals(8000 - 1300, d.lp(0), "les dommages restent");
        attack(d, 1, g2, gyro);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gyro));
    }

    @Test
    void goblinEliteAndLeiLeiRestInDefenseAfterAttacking() {
        RealDuel d = new RealDuel();
        CardInstance goblin = d.monster("Goblin Elite Attack Force", 0);
        CardInstance lei = d.monster("Indomitable Fighter Lei Lei", 0);
        d.toBattle(3);
        attack(d, 0, goblin, null);
        d.settle();
        attack(d, 0, lei, null);
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(goblin.uid).position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(lei.uid).position());
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.ChangePosition(lei.uid)).accepted(), "figée jusqu'à la fin du prochain tour");
    }

    @Test
    void jetroidLetsItsControllerActivateTrapsFromTheHandWhenAttacked() {
        RealDuel d = new RealDuel();
        CardInstance jet = d.monster("Jetroid", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        CardInstance force = d.hand("Mirror Force", 0);
        d.toBattle(2);
        assertFalse(d.canUse(0, force));
        attack(d, 1, gaia, jet);
        d.untilOffered(0, force);
        d.activate(0, force);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gaia));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
    }

    @Test
    void jetroidDoesNothingWhenAnotherMonsterIsAttacked() {
        RealDuel d = new RealDuel();
        d.monster("Jetroid", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        CardInstance force = d.hand("Mirror Force", 0);
        d.toBattle(2);
        attack(d, 1, gaia, beaver);
        for (int i = 0; i < 6 && d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, force));
            d.ok(w.player(), new Action.Pass());
        }
    }

    @Test
    void dimensionWallSendsTheBattleDamageToTheAttacker() {
        RealDuel d = new RealDuel();
        CardInstance wall = d.setCard("Dimension Wall", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attack(d, 1, gaia, null);
        d.untilOffered(0, wall);
        d.activate(0, wall);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(8000 - 2300, d.lp(1));
    }

    @Test
    void prepareToStrikeBackTossesACoinWhenADefenderIsAttacked() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Prepare to Strike Back", 0);
        CardInstance elf = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_DEFENSE);   // 800/2000
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);                       // 2300
        d.toBattle(2);
        attack(d, 1, gaia, elf);
        d.untilOffered(0, trap);                     // activée en réponse : s'applique à cette attaque
        d.activate(0, trap);
        RdsBatchETest.toQuestion(d);
        PgdBatchATest.option(d, "ygocraft.option.heads");
        d.settle();
        boolean heads = d.events(DuelEvent.CoinTossed.class).getLast().heads();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(heads ? 8000 - 1500 : 8000 - 300, d.lp(0), "bon appel : Attaque, sinon 2300 - 2000 de dommages");
    }

    @Test
    void prepareToStrikeBackTriggersOnEachAttackOnceFaceUp() {
        RealDuel d = new RealDuel();
        d.setCard("Prepare to Strike Back", 0).setFaceUp(true);
        CardInstance elf = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attack(d, 1, gaia, elf);
        RdsBatchETest.toQuestion(d);
        PgdBatchATest.option(d, "ygocraft.option.heads");
        d.settle();
        boolean heads = d.events(DuelEvent.CoinTossed.class).getLast().heads();
        assertEquals(heads ? 8000 - 1500 : 8000 - 300, d.lp(0));
    }

    @Test
    void ddTrapHoleBanishesTheSetMonsterAndOneOfYours() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.setCard("D.D. Trap Hole", 0);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        CardInstance set = d.hand("Mystical Elf", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.SetMonster(set.uid, List.of()));
        d.untilOffered(0, hole);
        CardInstance placed = d.e.state().card(set.uid);
        d.activate(0, hole, placed, mine);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, placed));
        assertEquals(ZoneType.BANISHED, zone(d, mine));
    }
}
