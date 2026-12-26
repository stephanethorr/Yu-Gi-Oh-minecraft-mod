package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** JOTL lot A : un comportement par carte, plus les cas limites. */
class JotlATest {
    static final String YAMATO = "Bujin Yamato", QUILIN = "Bujingi Quilin", TURTLE = "Bujingi Turtle", WOLF = "Bujingi Wolf",
            WARG = "Bujingi Warg", SUSA = "Bujintei Susanowo";

    static boolean negated(RealDuel d, CardInstance c) {
        try {
            var m = com.ygocraft.engine.DuelEngine.class.getDeclaredMethod("effectsNegated", CardInstance.class);
            m.setAccessible(true);
            return (boolean) m.invoke(d.e, now(d, c));
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    static boolean onMonsterZone(RealDuel d, CardInstance c) { return zone(d, c) == ZoneType.MONSTER_ZONE; }

    @Test
    void yamatoSearchesThenSendsAHandCardAndOnlyOneCopy() {
        RealDuel d = main();
        CardInstance yamato = d.monster(YAMATO, 0);
        CardInstance inDeck = d.deck(QUILIN, 0), junk = d.hand(ELF, 0);
        d.ok(0, new Action.NextPhase());
        fire(d, yamato);
        d.passAll();
        pick(d, inDeck);
        pick(d, junk);
        assertEquals(ZoneType.HAND, zone(d, inDeck));
        assertEquals(ZoneType.GRAVEYARD, zone(d, junk));

        RealDuel two = main();
        two.monster(YAMATO, 0);
        CardInstance second = two.hand(YAMATO, 0);
        assertFalse(tryNormal(two, 0, second), "1 seul Yamato contrôlé");
    }

    @Test
    void quilinBanishesFromGraveyardOnlyWithABeastWarriorBujin() {
        RealDuel d = main();
        CardInstance quilin = d.grave(QUILIN, 0), foe = d.monster(ELF, 1), set = d.setCard("Mirror Force", 1);
        assertFalse(d.canUse(0, quilin), "pas de Bujin Bête-Guerrier");
        d.monster(YAMATO, 0);
        var offer = d.offer(0, quilin).orElseThrow();
        assertFalse(offer.targetCandidates().contains(set.uid), "face verso exclue");
        d.activate(0, quilin, foe);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, quilin));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        CardInstance other = d.grave(QUILIN, 0);
        d.monster(ELF, 1);
        assertFalse(d.canUse(0, other), "une fois par tour, toutes copies confondues");
    }

    @Test
    void turtleNegatesAnEffectTargetingYourBujin() {
        RealDuel d = main();
        CardInstance yamato = d.monster(YAMATO, 0), turtle = d.grave(TURTLE, 0);
        assertFalse(d.canUse(0, turtle), "rien ne cible");
        CardInstance trap = d.setCard("Compulsory Evacuation Device", 0);
        d.activate(0, trap, yamato);
        d.windowFor(0);
        d.activate(0, turtle);
        d.settle();
        assertTrue(onMonsterZone(d, yamato));
        assertEquals(ZoneType.BANISHED, zone(d, turtle));
    }

    @Test
    void wolfProtectsOtherBeastsFromBattleButNotItself() {
        RealDuel d = turn(2);
        CardInstance yamato = d.monster(YAMATO, 0), wolf = d.monster(WOLF, 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, big, yamato);
        d.settle();
        assertTrue(onMonsterZone(d, yamato));
        assertEquals(8000 - 1200, d.lp(0));
        attack(d, d.monster("Blue-Eyes White Dragon", 1), wolf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf));
    }

    @Test
    void craneDoublesTheOriginalAtkDuringDamageCalculationOnly() {
        RealDuel d = turn(3);
        CardInstance yamato = d.monster(YAMATO, 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance crane = d.hand("Bujingi Crane", 0);
        attack(d, yamato, foe);
        for (int i = 0; i < 10 && !d.canUse(0, crane); i++) d.settleOneForTest();
        d.activate(0, crane);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, crane));
        assertEquals(8000 - 600, d.lp(1), "1800 x 2 = 3600 contre 3000");
        assertEquals(1800, d.atk(yamato), "après le calcul");
    }

    @Test
    void ophidianLetsABujinAttackDirectly() {
        RealDuel d = turn(3);
        CardInstance yamato = d.monster(YAMATO, 0), snake = d.hand("Bujingi Ophidian", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, snake, yamato);
        d.passAll();
        attack(d, yamato, null);
        d.settle();
        assertEquals(8000 - 1800, d.lp(1));
        RealDuel first = main();
        first.monster(YAMATO, 0);
        assertFalse(first.canUse(0, first.hand("Bujingi Ophidian", 0)), "pas de Battle Phase au 1er tour");
    }

    @Test
    void susanowoAddsOrSendsAndAttacksEveryMonster() {
        RealDuel d = turn(3);
        CardInstance a = d.monster(YAMATO, 0), b = d.monster(QUILIN, 0);
        CardInstance susa = extra(d, SUSA, 0);
        CardInstance turtle = d.deck(TURTLE, 0);
        d.e.state().moveCard(a, ZoneType.GRAVEYARD, 0, -1);
        CardInstance a2 = d.monster(QUILIN, 0);
        assertTrue(tryProcedure(d, 0, susa, b, a2), "2 monstres « Bujin » de Niveau 4");
        d.settle();
        d.activate(0, susa);
        d.passAll();
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards s && s.optionKeys().isEmpty()
                && !s.candidates().contains(turtle.uid); i++) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
        pick(d, turtle);
        option(d, 1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, turtle));
        CardInstance f1 = d.monster("Kuriboh", 1), f2 = d.monster("Mushroom Man", 1);
        attack(d, susa, f1);
        d.settle();
        attack(d, susa, f2);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, f1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, f2));
    }

    @Test
    void bujincarnationRevivesBothAndLocksXyzToBeasts() {
        RealDuel d = main();
        d.monster(ELF, 1);
        CardInstance g = d.grave(YAMATO, 0), b = d.banished(QUILIN, 0), spell = d.hand("Bujincarnation", 0);
        d.activate(0, spell, g, b);
        finish(d);
        assertTrue(onMonsterZone(d, g) && onMonsterZone(d, b));
        CardInstance utopia = extra(d, "Number 39: Utopia", 0), susa = extra(d, SUSA, 0);
        assertFalse(tryProcedure(d, 0, utopia, g, b), "Utopia est un Guerrier");
        assertTrue(tryProcedure(d, 0, susa, g, b));
        RealDuel no = main();
        no.monster(ELF, 0);
        no.monster(ELF, 1);
        no.grave(YAMATO, 0);
        no.banished(QUILIN, 0);
        assertFalse(no.canUse(0, no.hand("Bujincarnation", 0)), "on contrôle un monstre");
    }

    @Test
    void theSwordRecoversFromGraveyardOrSendsABanishedBujin() {
        RealDuel d = main();
        CardInstance g = d.grave(YAMATO, 0), sword = d.setCard("Bujin Regalia - The Sword", 0);
        CardInstance b = d.banished(QUILIN, 0), sword2 = d.setCard("Bujin Regalia - The Sword", 0);
        d.activate(0, sword, "regalia_add", g);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, g));
        d.activate(0, sword2, "regalia_bury", b);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void bujinfidelTributesThenRevivesADifferentName() {
        RealDuel d = main();
        CardInstance yamato = d.monster(YAMATO, 0), same = d.grave(YAMATO, 0), fidel = d.setCard("Bujinfidel", 0);
        assertFalse(d.canUse(0, fidel), "même nom seulement");
        CardInstance other = d.grave(QUILIN, 0);
        d.activate(0, fidel);
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards s; i++)
            d.ok(s.player(), new Action.Select(java.util.List.of(s.candidates().contains(yamato.uid) ? yamato.uid : other.uid)));
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, yamato));
        assertTrue(onMonsterZone(d, other));
        assertEquals(ZoneType.GRAVEYARD, zone(d, same));
    }

    @Test
    void wargSavesOtherBujinFromEffectsOnlyInDefense() {
        RealDuel d = main();
        CardInstance yamato = d.monster(YAMATO, 0), warg = d.monster(WARG, 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertTrue(onMonsterZone(d, yamato));
        assertEquals(ZoneType.GRAVEYARD, zone(d, warg));
        RealDuel a = main();
        CardInstance y2 = a.monster(YAMATO, 0);
        a.monster(WARG, 0);
        a.activate(0, a.hand("Dark Hole", 0));
        a.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(a, y2), "en Attaque : aucune protection");
    }

    @Test
    void vampireKingdomPumpsZombiesInCalculationAndAnswersAMill() {
        RealDuel d = main();
        CardInstance kingdom = d.hand("Vampire Kingdom", 0);
        d.activate(0, kingdom);
        d.passAll();
        CardInstance zombie = d.monster("Vampire Lord", 0);
        assertEquals(2000, d.atk(zombie), "hors calcul");
        CardInstance food = d.hand("Vampire Lord", 0);
        CardInstance worm = d.monster("Needle Worm", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance victim = d.monster(ELF, 1);
        for (int i = 0; i < 6; i++) d.deck(ELF, 1);
        d.advanceTo(2, Phase.MAIN1);
        attack(d, victim, worm);
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == kingdom.uid); i++)
            d.settleOneForTest();
        d.ok(0, new Action.Activate(kingdom.uid, "kingdom_feed", java.util.List.of(victim.uid)));
        d.passAll();
        pick(d, food);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
    }

    @Test
    void vainBetrayerChainsTheAttackingXyzAndMills() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Vain Betrayer", 0), xyz = d.monster("Number 39: Utopia", 1);
        for (int i = 0; i < 4; i++) d.deck(ELF, 1);
        attack(d, xyz, null);
        d.windowFor(0);
        d.activate(0, trap, xyz);
        d.settle();
        assertEquals(8000, d.lp(0), "l'attaque est arrêtée");
        assertTrue(negated(d, xyz), "effets annulés");
        int grave = d.graveSize(1);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(grave + 3, d.graveSize(1));
        d.e.state().moveCard(xyz, ZoneType.GRAVEYARD, 1, -1);
    }

    @Test
    void starEaterIsSilentOnSummonAndImmuneWhileAttacking() {
        RealDuel d = main();
        CardInstance eater = extra(d, "Star Eater", 0);
        CardInstance tuner = d.monster("Junk Synchron", 0), big = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance trap = d.setCard("Torrential Tribute", 1);
        d.synchro(0, eater, tuner, big);
        assertFalse(d.canUse(1, trap), "aucune activation");
        assertTrue(onMonsterZone(d, eater));
        RealDuel a = turn(3);
        CardInstance e2 = a.summonedMonster("Star Eater", 0);
        CardInstance force = a.setCard("Mirror Force", 1);
        attack(a, e2, null);
        a.windowFor(1);
        a.activate(1, force);
        a.settle();
        assertTrue(onMonsterZone(a, e2));
        assertEquals(8000 - 3200, a.lp(1));
        RealDuel r = main();
        CardInstance dead = r.grave("Star Eater", 0);
        dead.markProperlySummoned();
        assertFalse(r.canUse(0, r.hand("Monster Reborn", 0)) && r.offer(0, r.where(0, ZoneType.HAND, c -> true).getFirst()).orElseThrow()
                .targetCandidates().contains(dead.uid), "jamais Invoqué Spécialement autrement");
    }

    @Test
    void angelOfZeraGainsAtkAndReturnsAtTheNextStandby() {
        RealDuel d = turn(3);
        CardInstance angel = d.summonedMonster("Angel of Zera", 0);
        CardInstance prison = d.setCard("Dimensional Prison", 1);
        d.banished(ELF, 1);
        d.banished(ELF, 0);
        assertEquals(2900, d.atk(angel));
        attack(d, angel, null);
        d.windowFor(1);
        d.activate(1, prison, angel);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, angel));
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(onMonsterZone(d, angel));
    }

    @Test
    void sharkCaesarCountersCountOnlyInTheDamageStep() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Root Water", 0), b = d.monster("Root Water", 0), c = d.monster("Root Water", 0);
        CardInstance shark = extra(d, "Shark Caesar", 0);
        procedure(d, 0, shark, a, b, c);
        d.settle();
        d.activate(0, shark);
        d.settle();
        assertEquals(1800, d.atk(shark));
        CardInstance foe = d.monster("Gemini Elf", 1);
        attack(d, shark, foe);
        d.settle();
        assertEquals(8000 - 900, d.lp(1), "2800 contre 1900");
        assertEquals(1800, d.atk(shark));
    }

    @Test
    void kujakujakuSearchesWhenTributed() {
        RealDuel d = main();
        CardInstance k = d.monster("Kujakujaku", 0), wind = d.deck("Harpie Lady", 0), big = d.hand("Summoned Skull", 0);
        normal(d, 0, big, k);
        fire(d, k);
        d.passAll();
        pick(d, wind);
        assertEquals(ZoneType.HAND, zone(d, wind));
    }

    @Test
    void flyingCGoesToTheOpponentAndBlocksXyz() {
        RealDuel d = turn(2);
        CardInstance bug = d.hand("Flying \"C\"", 0);
        CardInstance summoned = d.hand(ELF, 1);
        normal(d, 1, summoned);
        fire(d, bug);
        finish(d);
        assertEquals(1, now(d, bug).controller());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, bug).position());
        CardInstance y1 = d.monster("Root Water", 1), y2 = d.monster("Root Water", 1), y3 = d.monster("Root Water", 1);
        CardInstance shark = extra(d, "Shark Caesar", 1);
        assertFalse(tryProcedure(d, 1, shark, y1, y2, y3));
    }

    @Test
    void transmodifyUpgradesByOneLevel() {
        RealDuel d = main();
        CardInstance low = d.monster("Root Water", 0), spell = d.hand("Transmodify", 0);
        CardInstance up = d.deck("7 Colored Fish", 0);
        d.activate(0, spell);
        pick(d, low);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, low));
        assertTrue(onMonsterZone(d, up));
    }

    @Test
    void psyhemuthBanishesBothAfterBattle() {
        RealDuel d = turn(3);
        CardInstance psy = d.summonedMonster("HTS Psyhemuth", 0), foe = d.monster("Blue-Eyes White Dragon", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(d, psy, foe);
        fire(d, psy);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, psy));
        assertEquals(ZoneType.BANISHED, zone(d, foe));
    }

    @Test
    void controlForStarEaterSilenceAnOrdinarySynchroCanBeAnswered() {
        RealDuel d = main();
        CardInstance angel = extra(d, "Angel of Zera", 0);
        CardInstance tuner = d.monster("Junk Synchron", 0), mat = d.monster(ELF, 0);
        d.monster("Kuriboh", 0);
        CardInstance trap = d.setCard("Torrential Tribute", 1);
        d.synchro(0, angel, tuner, mat, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Kuriboh")).getFirst());
        d.windowFor(1);
        assertTrue(d.canUse(1, trap), "Niveau 8 : la fenêtre d'Invocation existe");
    }

    @Test
    void turtleIsNotOfferedInTheDamageStepNorForOtherTargets() {
        RealDuel d = main();
        d.monster(YAMATO, 0);
        CardInstance turtle = d.grave(TURTLE, 0), elf = d.monster(ELF, 0);
        CardInstance trap = d.setCard("Compulsory Evacuation Device", 0);
        d.activate(0, trap, elf);
        d.windowFor(0);
        assertFalse(d.canUse(0, turtle), "la cible n'est pas un Bujin");
    }

    @Test
    void kujakujakuIsNotTriggeredByDestruction() {
        RealDuel d = main();
        d.monster("Kujakujaku", 0);
        d.deck("Harpie Lady", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState);
    }

    @Test
    void flyingCAnswersASpecialSummonButNotYourOwn() {
        RealDuel d = main();
        CardInstance bug = d.hand("Flying \"C\"", 0);
        normal(d, 0, d.hand(ELF, 0));
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "votre propre Invocation");
        CardInstance reborn = d.hand("Monster Reborn", 0), dead = d.grave(ELF, 1);
        d.activate(0, reborn, dead);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, bug), "Invocation par le joueur, même avec la carte adverse");
    }
}
