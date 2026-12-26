package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duel Terminal 6b, lot D. */
class Dt06cDTest {
    @Test
    void obsidianTriggersAfterBeingSentFromHand() {
        RealDuel d = turn(1);
        CardInstance ob = d.hand("Gem-Knight Obsidian", 0), garnet = d.grave("Gem-Knight Garnet", 0), dragon = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance banished = d.banished("Gem-Knight Tourmaline", 0);
        CardInstance amber = d.monster("Gem-Knight Amber", 0);
        amber.unlockGemini();
        d.activate(0, amber, banished);
        d.passThenPick(ob);
        d.toTrigger(ob);
        var t = (com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.trigger().targetCandidates().contains(garnet.uid));
        assertFalse(t.trigger().targetCandidates().contains(dragon.uid), "Niveau 8");
        fire(d, ob, garnet);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, garnet));
        assertEquals(ZoneType.HAND, zone(d, banished));
    }

    @Test
    void ioliteRecoversAGemKnightAndNeverTargetsItsOwnCost() {
        RealDuel d = turn(1);
        CardInstance io = d.monster("Gem-Knight Iolite", 0);
        CardInstance only = d.grave("Gem-Knight Garnet", 0);
        assertFalse(d.canUse(0, io), "endormi (Gemini)");
        io.unlockGemini();
        assertFalse(d.canUse(0, io), "la seule Gem- est aussi la seule cible");
        CardInstance poly = d.grave("Gem-Knight Fusion", 0);
        d.activate(0, io);
        pick(d, only);                               // coût
        pick(d, poly);                               // cible, choisie après le coût
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, only));
        assertEquals(ZoneType.HAND, zone(d, poly));
        assertFalse(d.canUse(0, io), "une fois par tour");
    }

    @Test
    void amberNeedsAHandGemKnightAndABanishedMonster() {
        RealDuel d = turn(1);
        CardInstance amber = d.monster("Gem-Knight Amber", 0);
        amber.unlockGemini();
        CardInstance banished = d.banished("Gem-Knight Tourmaline", 0);
        assertFalse(d.canUse(0, amber), "aucune Gem-Knight en main");
        CardInstance g = d.hand("Gem-Knight Sapphire", 0);
        d.activate(0, amber, banished);
        d.passThenPick(g);
        assertEquals(ZoneType.HAND, zone(d, banished));
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
    }

    @Test
    void lakesideLadyFromGraveyardDestroysASetCardOnly() {
        RealDuel d = turn(1);
        CardInstance lady = d.grave("Laval Lakeside Lady", 0), a = d.grave("Laval Miller", 0);
        CardInstance set = d.setCard("Mirror Force", 1), up = d.monster("Gem-Knight Garnet", 1);
        assertFalse(d.canUse(0, lady), "2 noms Laval");
        d.grave("Laval Burner", 0);
        d.activate(0, lady, set);
        d.passThenPick(a);
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(ZoneType.BANISHED, zone(d, lady));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up));
    }

    @Test
    void coatlComesFromHandWithThreeLavalNames() {
        RealDuel d = turn(1);
        CardInstance coatl = d.hand("Laval Coatl", 0);
        d.grave("Laval Miller", 0);
        d.grave("Laval Miller", 0);
        d.grave("Laval Burner", 0);
        assertFalse(tryProcedure(d, 0, coatl));
        d.grave("Laval Warrior", 0);
        procedure(d, 0, coatl);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, coatl));
    }

    @Test
    void blasterMillsTheChosenNumberAndGainsPerLaval() {
        RealDuel d = turn(1);
        CardInstance blaster = d.hand("Laval Blaster", 0);
        d.grave("Laval Miller", 0);
        d.deck("Laval Burner", 0);
        d.deck("Laval Warrior", 0);
        var deck = d.e.state().player(0).deck();
        for (CardInstance c : deck.subList(deck.size() - 2, deck.size())) { d.e.state().moveCard(c, ZoneType.HAND, 0, -1); d.e.state().moveCard(c, ZoneType.DECK, 0, 0); }
        normal(d, 0, blaster);
        d.toTrigger(blaster);
        var t = (com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(blaster.uid, t.trigger().effectKey(), java.util.List.of()));
        option(d, 2);                                  // « 3 »
        d.settle();
        assertEquals(1200 + 400, d.atk(blaster), "2 Laval parmi les 3 cartes");
    }

    @Test
    void blasterNeedsAnotherLavalInGraveyard() {
        RealDuel d = turn(1);
        CardInstance blaster = d.hand("Laval Blaster", 0);
        d.grave("Laval Blaster", 0);
        normal(d, 0, blaster);
        d.settle();
        assertEquals(1200, d.atk(blaster));
        assertEquals(1, d.graveSize(0));
    }

    @Test
    void amethystBouncesEverySetCardWhenItLeavesTheField() {
        RealDuel d = turn(1);
        CardInstance am = d.summonedMonster("Gem-Knight Amethyst", 0);
        CardInstance mine = d.setCard("Mirror Force", 0), theirs = d.setCard("Trap Hole", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, am));
        assertEquals(ZoneType.HAND, zone(d, mine));
        assertEquals(ZoneType.HAND, zone(d, theirs));
    }

    @Test
    void amethystAndZirconiaAreFusionSummonedByGemKnightFusion() {
        for (String[] f : new String[][]{{"Gem-Knight Amethyst", "Gem-Knight Sapphire"}, {"Gem-Knight Zirconia", "Gem-Knight Obsidian"}}) {
            RealDuel d = turn(1);
            CardInstance fusion = extra(d, f[0], 0), a = d.hand("Gem-Knight Garnet", 0), b = d.hand(f[1], 0);
            CardInstance poly = d.hand("Gem-Knight Fusion", 0);
            d.activate(0, poly);
            d.passAll();
            pick(d, fusion);
            pick(d, a, b);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion), f[0]);
        }
    }

    @Test
    void dragunAddsThenSendsALaval() {
        RealDuel d = turn(1);
        CardInstance dragun = d.summonedMonster("Lavalval Dragun", 0);
        assertFalse(d.canUse(0, dragun), "aucun Laval dans le Deck");
        CardInstance burner = d.deck("Laval Burner", 0);
        d.activate(0, dragun);
        pick(d, burner);
        pick(d, burner);
        d.settle();
        assertEquals("Laval Burner", d.e.state().player(0).graveyard().getFirst().data.name());
        assertFalse(d.canUse(0, dragun), "une fois par tour");
    }

    @Test
    void dragunSynchroNeedsFireNonTuners() {
        RealDuel d = turn(1);
        CardInstance dragun = extra(d, "Lavalval Dragun", 0);
        CardInstance tuner = d.monster("Laval Forest Sprite", 0), fire = d.monster("Laval Warrior", 0);
        d.synchro(0, dragun, tuner, fire);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragun));
    }

    @Test
    void ignisDetachesOncePerBattleInTheDamageStep() {
        RealDuel d = turn(1);
        CardInstance ignis = extra(d, "Lavalval Ignis", 0), a = d.monster("Laval Miller", 0), b = d.monster("Laval Miller", 0);
        d.ok(0, new Action.ProcedureSummon(ignis.uid, java.util.List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance foe = d.monster("Gem-Knight Garnet", 1);       // 1900
        d.toBattle(3);
        assertFalse(d.canUse(0, ignis), "hors Damage Step");
        attack(d, ignis, foe);
        d.untilOffered(0, ignis);
        d.activate(0, ignis);
        pick(d, d.e.state().card(ignis.uid).overlayUnits().getFirst());
        d.passAll();
        assertFalse(d.canUse(0, ignis), "une fois par combat");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "2300 contre 1900");
        assertEquals(2300, d.atk(ignis));
    }

    @Test
    void particleFusionThenGainsAMaterialsAtkFromTheGraveyard() {
        RealDuel d = turn(1);
        CardInstance fusion = extra(d, "Gem-Knight Zirconia", 0);
        CardInstance garnet = d.monster("Gem-Knight Garnet", 0), ob = d.monster("Gem-Knight Obsidian", 0);
        CardInstance particle = d.hand("Particle Fusion", 0);
        d.activate(0, particle);
        d.passAll();
        pick(d, fusion);
        pick(d, garnet, ob);
        option(d, 0);
        d.toTrigger(particle);
        fire(d, particle, garnet);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, particle));
        assertEquals(2900 + 1900, d.atk(fusion));
        d.endTurn();
        assertEquals(2900, d.atk(fusion));
    }

    @Test
    void particleFusionUsesOnlyTheField() {
        RealDuel d = turn(1);
        extra(d, "Gem-Knight Zirconia", 0);
        d.hand("Gem-Knight Garnet", 0);
        d.monster("Gem-Knight Obsidian", 0);
        assertFalse(d.canUse(0, d.hand("Particle Fusion", 0)), "un matériel est dans la main");
    }

    @Test
    void dustflameBlastDestroysUpToTheNumberBanished() {
        RealDuel d = turn(1);
        CardInstance blast = d.setCard("Dustflame Blast", 0);
        CardInstance a = d.monster("Gem-Knight Garnet", 1), b = d.setCard("Mirror Force", 1), c = d.monster("Gem-Knight Sapphire", 1);
        assertFalse(d.canUse(0, blast), "aucun Laval");
        CardInstance l1 = d.grave("Laval Miller", 0), l2 = d.grave("Laval Burner", 0);
        d.activate(0, blast);
        d.passAll();
        pick(d, a, b);
        assertEquals(ZoneType.BANISHED, zone(d, l1));
        assertEquals(ZoneType.BANISHED, zone(d, l2));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
    }

    @Test
    void pearlIsXyzSummonedWithTwoLevelFours() {
        RealDuel d = turn(1);
        CardInstance pearl = extra(d, "Gem-Knight Pearl", 0), a = d.monster("Gem-Knight Garnet", 0), b = d.monster("Gem-Knight Sapphire", 0);
        d.ok(0, new Action.ProcedureSummon(pearl.uid, java.util.List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pearl));
        assertEquals(2600, d.atk(pearl));
    }

    @Test
    void obsidianAlsoTriggersWhenDiscardedByItsOpponentsEffect() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance ob = d.hand("Gem-Knight Obsidian", 0), garnet = d.grave("Gem-Knight Garnet", 0);
        CardInstance cards = d.hand("Card Destruction", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, cards);
        d.toTrigger(ob);
        fire(d, ob, garnet);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, garnet));
    }

    @Test
    void ignisAlsoBoostsWhenAttacked() {
        RealDuel d = turn(1);
        CardInstance ignis = extra(d, "Lavalval Ignis", 0), a = d.monster("Laval Miller", 0), b = d.monster("Laval Miller", 0);
        d.ok(0, new Action.ProcedureSummon(ignis.uid, java.util.List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance foe = d.monster("Gem-Knight Garnet", 1);
        d.toBattle(2);
        attack(d, foe, ignis);
        d.untilOffered(0, ignis);
        d.activate(0, ignis);
        pick(d, d.e.state().card(ignis.uid).overlayUnits().getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    /** Trouvé par le fuzz : Armored Axon Kicker plantait en détruisant un Piège-Monstre (plus un monstre au Cimetière). */
    @Test
    void axonKickerSurvivesDestroyingATrapMonster() {
        RealDuel d = turn(1);
        CardInstance kicker = d.monster("Armored Axon Kicker", 0), apophis = d.setCard("Embodiment of Apophis", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, apophis);
        d.settle();
        now(d, apophis).setPosition(BattlePosition.FACE_UP_ATTACK);
        d.toBattle(3);
        attack(d, kicker, now(d, apophis));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, apophis));
    }

    @Test
    void dustflameBlastInATeamDuelBanishesTheTeamsSharedGraveyard() {
        var e = new com.ygocraft.engine.DuelEngine(RealDuel.catalog(), RealDuel.scripts(), com.ygocraft.engine.DuelConfig.STANDARD, 9L);
        e.startTag(java.util.List.of(RealDuel.fillerDeck(), RealDuel.fillerDeck()),
                java.util.List.of(RealDuel.fillerDeck(), RealDuel.fillerDeck()), 0);
        RealDuel d = new RealDuel(e);
        CardInstance blast = d.setCard("Dustflame Blast", 0), mine = d.grave("Laval Miller", 0);
        CardInstance partner = e.state().createCard(RealDuel.card("Laval Burner"), 0, 1, ZoneType.GRAVEYARD);
        CardInstance a = d.monster("Gem-Knight Garnet", 1);
        d.activate(0, blast);
        d.passAll();
        pick(d, a);
        assertEquals(ZoneType.BANISHED, mine.zone());
        assertEquals(ZoneType.BANISHED, partner.zone(), "le Cimetière est celui de l'équipe");
    }

}
