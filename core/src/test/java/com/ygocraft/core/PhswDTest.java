package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot D : PHSW et les produits spéciaux (LC02, LCGX, YG09, YCSW11). */
class PhswDTest {
    private static RealDuel turn(int t) {
        RealDuel d = TdgsKit.turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static boolean materials(String fusion, String... names) {
        return MaterialRules.fusion(RealDuel.card(fusion), java.util.Arrays.stream(names).map(RealDuel::card).toList());
    }

    @Test
    void escuridaoGainsAttackPerElementalHeroInTheGraveyard() {
        assertTrue(materials("Elemental HERO Escuridao", "Elemental HERO Avian", "Summoned Skull"));
        assertFalse(materials("Elemental HERO Escuridao", "Elemental HERO Avian", "Elemental HERO Sparkman"));
        RealDuel d = turn(1);
        CardInstance e = d.monster("Elemental HERO Escuridao", 0);
        d.grave("Elemental HERO Avian", 0);
        d.grave("Elemental HERO Sparkman", 0);
        d.grave("Vision HERO Trinity", 0);
        assertEquals(2700, d.atk(e));
        CardInstance g = d.grave("Elemental HERO Great Tornado", 0);
        d.e.state().card(g.uid).markProperlySummoned();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(g.uid), "pas d'autre Invocation Spéciale");
    }

    @Test
    void greatTornadoHalvesTheOpponentsFaceUpMonstersWhenFusionSummoned() {
        assertTrue(materials("Elemental HERO Great Tornado", "Elemental HERO Sparkman", "Harpie Lady"));
        RealDuel d = turn(1);
        CardInstance t = extra(d, "Elemental HERO Great Tornado", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        CardInstance a = d.monster("Elemental HERO Avian", 0), b = d.monster("Harpie Lady", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        CardInstance down = d.monster("Gene-Warped Warwolf", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, poly);
        d.passAll();
        pick(d, t);
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        assertEquals(1000, d.atk(foe));
        assertEquals(50, d.e.effectiveDef(now(d, foe)));
        assertEquals(2000, d.atk(down));
    }

    @Test
    void cyberLarvaStopsBattleDamageAndCallsAnotherLarva() {
        RealDuel d = turn(2);
        CardInstance larva = d.monster("Cyber Larva", 0);
        CardInstance next = d.deck("Cyber Larva", 0);
        CardInstance other = d.monster("Gene-Warped Warwolf", 1), second = d.monster("Gene-Warped Warwolf", 1);
        attack(d, other, larva);
        d.toTrigger(larva);
        fire(d, larva);                 // bouclier (obligatoire)
        d.toTrigger(larva);
        fire(d, larva);                 // appel (facultatif)
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
        assertEquals(8000, d.lp(0));
        d.ok(1, new Action.DeclareAttack(second.uid, next.uid));
        d.settle();
        assertEquals(8000, d.lp(0), "aucun dommage de combat pour le reste du tour");
    }

    @Test
    void lanistaSummonedByAGladiatorBeastCopiesTheNameThenSwapsAfterBattle() {
        RealDuel d = turn(3);
        CardInstance murmillo = d.monster("Gladiator Beast Laquari", 0);
        CardInstance lanista = d.deck("Gladiator Beast Lanista", 0);
        CardInstance grave = d.grave("Gladiator Beast Andal", 0);
        attack(d, murmillo, null);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.toTrigger(murmillo);
        fire(d, murmillo);
        d.passAll();
        pick(d, lanista);
        d.toTrigger(lanista);
        fire(d, lanista, grave);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, grave));
        assertEquals("Gladiator Beast Andal", com.ygocraft.engine.effect.Filters.nameOf(now(d, lanista)));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals("Gladiator Beast Lanista", com.ygocraft.engine.effect.Filters.nameOf(now(d, lanista)));
    }

    @Test
    void rescueRabbitSummonsTwoNormalMonstersOfTheSameNameAndDestroysThemAtTheEndPhase() {
        RealDuel d = turn(1);
        CardInstance rabbit = d.monster("Rescue Rabbit", 0);
        CardInstance a = d.deck("Gene-Warped Warwolf", 0), b = d.deck("Gene-Warped Warwolf", 0);
        d.activate(0, rabbit);
        assertEquals(ZoneType.BANISHED, zone(d, rabbit));
        d.passAll();
        pick(d, a);
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(java.util.List.of(0)));
        d.settle();
        assertNotNull(d.onField(0, "Gene-Warped Warwolf"));
        d.advanceTo(2, Phase.MAIN1);
        assertNull(d.onField(0, "Gene-Warped Warwolf"));
    }

    @Test
    void rescueRabbitCannotComeFromTheDeckAndNeedsAPair() {
        RealDuel d = turn(1);
        CardInstance rabbit = d.monster("Rescue Rabbit", 0);
        d.deck("Summoned Skull", 0);
        assertTrue(d.canUse(0, rabbit), "les Beaver Warrior du Deck font la paire");
        for (CardInstance c : java.util.List.copyOf(d.e.state().player(0).deck()))
            d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        assertFalse(d.canUse(0, rabbit));
    }

    @Test
    void bloodMefistBurnsAtTheOpponentsStandbyAndOnEverySetCard() {
        RealDuel d = turn(2);
        d.monster("Blood Mefist", 0);
        d.monster("Beaver Warrior", 1);
        CardInstance set = d.hand("Pot of Greed", 1);
        d.ok(1, new Action.SetSpellTrap(set.uid, Action.ANY_ZONE));
        d.settle();
        assertEquals(7700, d.lp(1));
    }

    @Test
    void bloodMefistStandbyDamageCountsEveryCard() {
        RealDuel d = turn(1);
        CardInstance m = d.monster("Blood Mefist", 0);
        d.monster("Beaver Warrior", 1);
        d.setCard("Pot of Greed", 1);
        toUpkeep(d);
        d.toTrigger(m);
        fire(d, m);
        d.settle();
        assertEquals(7400, d.lp(1));
    }

    @Test
    void fieryFervorDoublesTheOriginalAttackOnlyDuringTheDamageStep() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Beaver Warrior", 0);
        CardInstance trap = d.setCard("Fiery Fervor", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        d.activate(0, trap, m);
        d.settle();
        assertEquals(1200, d.atk(m));
        attack(d, m, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "2400 contre 2000");
        assertEquals(7600, d.lp(1));
        assertEquals(1200, d.atk(m));
    }

    @Test
    void icyCrevasseAnswersTheDestructionOfExactlyOneMonster() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Icy Crevasse", 0);
        d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        CardInstance fissure = d.hand("Fissure", 1);
        d.activate(1, fissure);
        d.untilOffered(0, trap);
        d.activate(0, trap, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000 - 2000, d.lp(1));
    }

    @Test
    void icyCrevasseStaysSilentWhenTwoMonstersAreDestroyed() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Icy Crevasse", 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Gene-Warped Warwolf", 1);
        d.activate(1, d.hand("Dark Hole", 1));
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, trap));
            d.ok(w.player(), new Action.Pass());
        }
    }

    @Test
    void parallelWorldFusionShufflesBanishedMaterialsAndLocksOtherSpecialSummons() {
        RealDuel d = turn(1);
        CardInstance spell = d.hand("Parallel World Fusion", 0);
        CardInstance t = extra(d, "Elemental HERO Great Tornado", 0);
        assertFalse(d.canUse(0, spell));
        CardInstance a = d.banished("Elemental HERO Avian", 0), b = d.banished("Harpie Lady", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave("Summoned Skull", 1);
        d.activate(0, spell);
        d.passAll();
        pick(d, t);
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        assertEquals(1, d.e.state().player(0).monsters().size());
        assertFalse(d.canUse(0, reborn), "plus d'Invocation Spéciale ce tour");
    }

    @Test
    void babyTiragonLetsALevelOneMonsterAttackDirectly() {
        RealDuel d = turn(3);
        CardInstance baby = extra(d, "Baby Tiragon", 0);
        CardInstance a = d.monster("Cyber Larva", 0), b = d.monster("Cyber Larva", 0), c = d.monster("Cyber Larva", 0), x = d.monster("Cyber Larva", 0);
        d.monster("Gene-Warped Warwolf", 1);
        procedure(d, 0, baby, a, b, c);
        d.settle();
        d.activate(0, baby, x);
        d.passThenPick(d.e.state().card(baby.uid).overlayUnits().getFirst());
        attack(d, x, null);
        d.settle();
        assertEquals(7600, d.lp(1));
    }

    @Test
    void plasmaBallAttacksDirectlyAndThenDestroysItself() {
        RealDuel d = turn(3);
        CardInstance ball = d.monster("Plasma Ball", 0);
        d.monster("Gene-Warped Warwolf", 1);
        attack(d, ball, null);
        d.settle();
        assertEquals(8000 - 900, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ball));
    }

    @Test
    void crossAttackGivesADirectAttackToOneAndStopsTheOther() {
        RealDuel d = turn(3);
        CardInstance spell = d.hand("Cross Attack", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        d.monster("Gene-Warped Warwolf", 1);
        d.activate(0, spell, a, b);
        d.passAll();
        pick(d, a);
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(b.uid, d.e.state().player(1).monsters().getFirst().uid)).accepted());
        d.ok(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(6800, d.lp(1));
    }

    /** Acorno (lot A) remplacé au besoin par un factice : « envoyez 1 Pinecono de la main au Cimetière, Invoquez cette carte ». */
    @Test
    void pineconoComesBackWhenSentByAcornoOnly() {
        var registry = new com.ygocraft.engine.effect.CardScriptRegistry();
        com.ygocraft.cards.phsw.PhswScripts.registerAll(registry);
        long acorno = RealDuel.card("Acorno").id();
        if (registry.effectsOf(acorno).isEmpty()) registry.register(com.ygocraft.engine.effect.SimpleScript.of(acorno,
                com.ygocraft.engine.effect.EffectDefinition.builder("grow", com.ygocraft.engine.effect.EffectType.IGNITION).fromHand()
                        .resolve(ctx -> {
                            var pine = ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.name().equals("Pinecono")).findFirst().orElseThrow();
                            ctx.sendToGraveyard(pine);
                            ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }).build()));
        var engine = new com.ygocraft.engine.DuelEngine(RealDuel.catalog(), registry, com.ygocraft.engine.DuelConfig.STANDARD, 7L);
        engine.start(RealDuel.fillerDeck(), RealDuel.fillerDeck(), 0);
        RealDuel d = new RealDuel(engine);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance seed = d.hand("Acorno", 0);
        CardInstance pine = d.hand("Pinecono", 0);
        d.activate(0, seed);
        d.toTrigger(pine);
        fire(d, pine);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pine));
    }

    @Test
    void pineconoStaysInTheGraveyardWhenSentByAnotherCard() {
        RealDuel d = turn(1);
        CardInstance pine = d.monster("Pinecono", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pine));
    }

    @Test
    void daybreakerCallsAnotherFromTheHandWhenSpecialSummoned() {
        RealDuel d = turn(1);
        CardInstance first = d.grave("Daybreaker", 0);
        CardInstance second = d.hand("Daybreaker", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, first);
        d.toTrigger(first);
        fire(d, first);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, second));
    }
}
