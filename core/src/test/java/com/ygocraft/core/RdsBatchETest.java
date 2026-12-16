package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** RDS, lot E : combat (Magie annulée sans destruction, attaque rendue directe, Invocation sans Sacrifice…). */
class RdsBatchETest {

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    /** Passe les fenêtres et place les déclencheurs (sans cible) jusqu'à une question (choix d'option ou de cartes). */
    static void toQuestion(RealDuel d) {
        for (int i = 0; i < 50; i++) {
            switch (d.decision()) {
                case PendingDecision.RespondWindow w -> d.ok(w.player(), new Action.Pass());
                case PendingDecision.PlaceTrigger t -> d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
                default -> { return; }
            }
        }
    }

    private static void attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    @Test
    void silentSwordsmanLv3NegatesOpponentSpellsThatTargetItWithoutDestroyingThem() {
        RealDuel d = new RealDuel();
        CardInstance lv3 = d.monster("Silent Swordsman LV3", 0);
        CardInstance heart = d.hand("Change of Heart", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, heart, lv3);
        d.settle();
        assertEquals(0, d.e.state().card(lv3.uid).controller(), "Change of Heart annulé");
        assertTrue(d.events(DuelEvent.CardDestroyed.class).stream().noneMatch(x -> x.uid() == heart.uid), "la Magie n'est pas détruite");
        assertTrue(d.events(DuelEvent.ActivationNegated.class).stream().anyMatch(x -> x.uid() == heart.uid));
    }

    @Test
    void silentSwordsmanLv3KeepsItsOwnersSpells() {
        RealDuel d = new RealDuel();
        CardInstance lv3 = d.monster("Silent Swordsman LV3", 0);
        CardInstance axe = d.hand("Axe of Despair", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, axe, lv3);
        d.settle();
        assertEquals(2000, d.atk(lv3));
    }

    @Test
    void rareMetalmorphPowersUpAndNegatesTheFirstSpellOnly() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Perfect Machine King", 0);
        CardInstance morph = d.setCard("Rare Metalmorph", 0);
        CardInstance h1 = d.hand("Change of Heart", 1), h2 = d.hand("Change of Heart", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, morph, king);
        d.settle();
        assertEquals(2700 + 500, d.atk(king));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, h1, king);
        d.settle();
        assertEquals(0, d.e.state().card(king.uid).controller(), "1re Magie annulée");
        d.activate(1, h2, king);
        d.settle();
        assertEquals(1, d.e.state().card(king.uid).controller(), "« Once » : la 2e passe");
    }

    @Test
    void rareMetalmorphIsDestroyedWhenItsMonsterLeaves() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Perfect Machine King", 0);
        CardInstance morph = d.setCard("Rare Metalmorph", 0);
        CardInstance hole = d.hand("Fissure", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, morph, king);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, king));
        assertEquals(ZoneType.GRAVEYARD, zone(d, morph));
    }

    @Test
    void mysticSwordsmanLv6CanPutTheFaceDownMonsterOnTopOfTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance lv6 = d.monster("Mystic Swordsman LV6", 0);
        d.monster("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance elf = d.onField(1, "Mystical Elf");
        d.toBattle(3);
        attack(d, 0, lv6, elf);
        toQuestion(d);
        PgdBatchATest.option(d, "ygocraft.option.deck_top");
        d.settle();
        assertEquals("Mystical Elf", d.e.state().player(1).deck().getFirst().data.name());
        assertNull(d.onField(1, "Mystical Elf"));
    }

    @Test
    void mysticSwordsmanLv6CannotBeNormalSummoned() {
        RealDuel d = new RealDuel();
        CardInstance lv6 = d.hand("Mystic Swordsman LV6", 0);
        CardInstance elf = d.monster("Mystical Elf", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(lv6.uid, List.of(elf.uid))).accepted());
    }

    @Test
    void sasukeSamurai4DestroysItsOpponentOnACorrectCall() {
        RealDuel d = new RealDuel();
        CardInstance sasuke = d.monster("Sasuke Samurai #4", 0);
        CardInstance elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        attack(d, 0, sasuke, elf);
        toQuestion(d);
        PgdBatchATest.option(d, "ygocraft.option.heads");
        d.settle();
        boolean heads = d.events(DuelEvent.CoinTossed.class).getLast().heads();
        assertEquals(heads ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, zone(d, elf));
    }

    @Test
    void harpieLady3StopsItsBattleOpponentForTwoOpponentTurns() {
        RealDuel d = new RealDuel();
        CardInstance hl3 = d.monster("Harpie Lady 3", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.toBattle(2);
        attack(d, 1, elf, hl3);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hl3));
        for (int turn : new int[]{4, 6}) {
            d.toBattle(turn);
            assertFalse(d.submit(1, new Action.DeclareAttack(elf.uid, hl3.uid)).accepted(), "tour " + turn);
        }
        d.toBattle(8);
        assertTrue(d.submit(1, new Action.DeclareAttack(elf.uid, hl3.uid)).accepted());
    }

    @Test
    void bigCoreSurvivesBattlesWhileItHasCounters() {
        RealDuel d = new RealDuel();
        CardInstance core = d.hand("B.E.S. Big Core", 0);
        CardInstance fodder = d.monster("Mystical Elf", 0);
        CardInstance foe = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(core.uid, List.of(fodder.uid)));
        d.settle();
        d.toBattle(3);
        attack(d, 0, core, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, core), "1 compteur retiré");
    }

    @Test
    void bigCoreWithoutCountersIsDestroyedAfterBattling() {
        RealDuel d = new RealDuel();
        CardInstance core = d.monster("B.E.S. Big Core", 0);          // pas Invoqué Normalement : aucun compteur
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, 0, core, skull);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, core));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull), "2300 contre 2500, mais pas détruite au combat");
    }

    @Test
    void foxFireComesBackAtTheEndPhaseAndCannotBeTributed() {
        RealDuel d = new RealDuel();
        CardInstance fox = d.monster("Fox Fire", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.toBattle(2);
        attack(d, 1, elf, fox);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance back = d.onField(0, "Fox Fire");
        assertNotNull(back, "Invoqué de nouveau pendant l'End Phase");
        CardInstance dm = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(dm.uid, List.of(back.uid))).accepted());
    }

    @Test
    void gaiaSoulTributesPyrosForAttackAndDestroysItselfAtTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance gaia = d.monster("Gaia Soul the Combustible Collective", 0);
        CardInstance a = d.monster("Fox Fire", 0), b = d.monster("Raging Flame Sprite", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, gaia);
        d.ok(0, new Action.Select(List.of(a.uid, b.uid)));
        d.settle();
        assertEquals(4000, d.atk(gaia));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, gaia));
    }

    @Test
    void ragingFlameSpriteGrowsAfterADirectAttack() {
        RealDuel d = new RealDuel();
        CardInstance sprite = d.monster("Raging Flame Sprite", 0);
        d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, 0, sprite, null);
        d.settle();
        assertEquals(1100, d.atk(sprite));
    }

    @Test
    void coveringFireLendsAnotherMonstersAttack() {
        RealDuel d = new RealDuel();
        CardInstance fire = d.setCard("Covering Fire", 0);
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance dm = d.monster("Dark Magician", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, skull, elf);
        LodBatchBTest.priorityInDamageStep(d, 0);
        d.activate(0, fire, dm);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
    }

    @Test
    void astralBarrierTurnsTheAttackIntoADirectAttack() {
        RealDuel d = new RealDuel();
        CardInstance barrier = d.setCard("Astral Barrier", 0);
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, barrier);
        d.settle();
        d.toBattle(2);
        attack(d, 1, skull, elf);
        PgdBatchDTest.fire(d, barrier, "barrier");
        d.settle();
        assertEquals(8000 - 2500, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
    }

    @Test
    void tragedyDestroysEveryDefenderWhenAnAttackerSwitchesToDefense() {
        RealDuel d = new RealDuel();
        CardInstance tragedy = d.setCard("Tragedy", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        CardInstance elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.ChangePosition(skull.uid));
        for (int i = 0; i < 5 && d.offer(0, tragedy).isEmpty() && d.decision() instanceof PendingDecision.RespondWindow w; i++)
            d.ok(w.player(), new Action.Pass());
        d.activate(0, tragedy);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
    }

    @Test
    void flintWeakensLocksAndMovesToAnotherMonster() {
        RealDuel d = new RealDuel();
        CardInstance flint = d.hand("Flint", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, flint, skull);
        d.settle();
        assertEquals(2200, d.atk(skull));
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(skull.uid, Action.DeclareAttack.DIRECT)).accepted());
        CardInstance shot = d.hand("Hammer Shot", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, shot);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(800 - 300, d.atk(elf), "Flint équipée au seul autre monstre");
    }

    @Test
    void fusilierDragonCanBeNormalSummonedWithoutTributesAtHalfStrength() {
        RealDuel d = new RealDuel();
        CardInstance fus = d.hand("Fusilier Dragon, the Dual-Mode Beast", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(fus.uid, List.of()));
        d.settle();
        assertEquals(1400, d.atk(fus));
    }

    @Test
    void fusilierDragonTributeSummonedKeepsFullStrength() {
        RealDuel d = new RealDuel();
        CardInstance fus = d.hand("Fusilier Dragon, the Dual-Mode Beast", 0);
        CardInstance a = d.monster("Mystical Elf", 0), b = d.monster("Mystical Elf", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(fus.uid, List.of(a.uid, b.uid)));
        d.settle();
        assertEquals(2800, d.atk(fus));
    }
}
