package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static org.junit.jupiter.api.Assertions.*;

/** SOI, lot A : cartes sur des primitives existantes. */
class SoiBatchATest {

    static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    static void attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    static CardInstance extra(RealDuel d, String name, int p) { return d.e.state().createCard(RealDuel.card(name), p, ZoneType.EXTRA_DECK); }

    static int dfn(RealDuel d, CardInstance c) { return d.e.effectiveDef(d.e.state().card(c.uid)); }

    @Test
    void graveyardAuras() {
        RealDuel d = new RealDuel();
        CardInstance beelze = d.monster("Beelze Frog", 0), grass = d.monster("Grass Phantom", 0), frog = d.monster("D.3.S. Frog", 0);
        for (int i = 0; i < 2; i++) { d.grave("T.A.D.P.O.L.E.", 0); d.grave("Grass Phantom", 0); d.grave("Treeborn Frog", 0); }
        d.grave("Grass Phantom", 1);
        assertEquals(1200 + 600, d.atk(beelze));
        assertEquals(1000 + 1000, d.atk(grass));
        assertEquals(2500 + 1000, d.atk(frog));
    }

    @Test
    void machineKingPrototypeCountsOtherMachinesOnBothSides() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Machine King Prototype", 0);
        d.monster("Mechanical Snail", 0);
        d.monster("Mechanical Snail", 1);
        d.monster("Mechanical Snail", 1, BattlePosition.FACE_DOWN_DEFENSE);
        assertEquals(1800, d.atk(king));
        assertEquals(1700, dfn(d, king));
    }

    @Test
    void parasiticTickyCountsTokens() {
        RealDuel d = new RealDuel();
        CardInstance ticky = d.monster("Parasitic Ticky", 0), trio = d.setCard("Ojama Trio", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(0, d.atk(ticky));
        d.activate(0, trio);
        d.settle();
        assertEquals(1500, d.atk(ticky));
        assertEquals(1500, dfn(d, ticky));
    }

    @Test
    void saberBeetlePierces() {
        RealDuel d = new RealDuel();
        CardInstance beetle = d.monster("Saber Beetle", 1), wall = d.monster("Grass Phantom", 0, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(2);
        attack(d, 1, beetle, wall);
        d.settle();
        assertEquals(8000 - 1400, d.lp(0));
    }

    @Test
    void gokiponSearchesWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance goki = d.monster("Gokipon", 0), big = d.monster("Saber Beetle", 1), ticky = d.deck("Howling Insect", 0);
        d.deck("Chainsaw Insect", 0);
        d.toBattle(2);
        attack(d, 1, big, goki);
        fire(d, goki, "gokipon");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, ticky));
    }

    @Test
    void heroKidCallsItsCopiesOnlyWhenSpecialSummoned() {
        RealDuel d = new RealDuel();
        CardInstance kid = d.hand("Hero Kid", 0), k2 = d.deck("Hero Kid", 0), k3 = d.deck("Hero Kid", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.ok(0, new Action.NormalSummon(kid.uid, List.of()));
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, k2), "Invocation Normale : rien");
        CardInstance dead = d.grave("Hero Kid", 0);
        d.activate(0, reborn, dead);
        d.toTrigger(dead);
        fire(d, dead, "kids");
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        d.ok(0, new Action.Select(List.of(k2.uid, k3.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k2));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k3));
    }

    @Test
    void treebornFrogReturnsOnlyWithoutSpellsAndTraps() {
        RealDuel d = new RealDuel();
        CardInstance frog = d.grave("Treeborn Frog", 0);
        d.toTrigger(frog);
        assertEquals(3, d.e.state().turnNumber(), "tour 1 : déjà commencé ; tour 2 : adverse");
        fire(d, frog, "treeborn");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, frog));

        RealDuel d2 = new RealDuel();
        CardInstance f2 = d2.grave("Treeborn Frog", 0);
        d2.setCard("Full Salvo", 0);
        d2.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d2, f2));
        assertTrue(d2.events(DuelEvent.ChainLinkAdded.class).stream().noneMatch(x -> x.uid() == f2.uid));
    }

    @Test
    void doomDozerBanishesTwoInsectsAndMillsOnDamage() {
        RealDuel d = new RealDuel();
        CardInstance dozer = d.hand("Doom Dozer", 1), i1 = d.grave("Gokipon", 1), i2 = d.grave("Saber Beetle", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.NormalSummon(dozer.uid, List.of())).accepted());
        d.ok(1, new Action.ProcedureSummon(dozer.uid, List.of(), -1));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, i1));
        assertEquals(ZoneType.BANISHED, zone(d, i2));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dozer));
        int grave = d.graveSize(0);
        d.toBattle(2);
        attack(d, 1, dozer, null);
        d.settle();
        assertEquals(8000 - 2800, d.lp(0));
        assertEquals(grave + 1, d.graveSize(0));
    }

    @Test
    void princessesActDuringTheirStandbyPhase() {
        RealDuel d = new RealDuel();
        d.monster("Princess Pikeru", 0);
        d.monster("Princess Curran", 0);
        d.monster("Gokipon", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(8000 + 1600, d.lp(0));
        assertEquals(8000 - 600, d.lp(1));
    }

    @Test
    void trialOfThePrincessesUpgradesAfterKillingALevelFive() {
        RealDuel d = new RealDuel();
        CardInstance pikeru = d.monster("White Magician Pikeru", 1), trial = d.hand("Trial of the Princesses", 1);
        CardInstance princess = d.deck("Princess Pikeru", 1);
        d.deck("Princess Curran", 1);
        CardInstance victim = d.monster("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, trial, pikeru);
        d.settle();
        assertEquals(1200 + 800, d.atk(pikeru));
        assertFalse(d.canUse(1, trial), "aucun Niveau 5+ détruit");
        CardInstance five = d.monster("Anteatereatingant", 0, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(2);
        attack(d, 1, pikeru, five);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, five));
        d.advanceTo(2, Phase.MAIN2);
        d.activate(1, trial);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pikeru));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trial));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, princess));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, victim));
    }

    @Test
    void memoryCrusherCountsTheExtraDeck() {
        RealDuel d = new RealDuel();
        CardInstance crusher = d.monster("Memory Crusher", 1);
        for (int i = 0; i < 3; i++) extra(d, "Flame Swordsman", 0);
        d.toBattle(2);
        attack(d, 1, crusher, null);
        d.settle();
        assertEquals(8000 - 1000 - 300, d.lp(0));
    }

    @Test
    void maliceAscendantMills() {
        RealDuel d = new RealDuel();
        d.monster("Malice Ascendant", 0);
        d.grave("Malice Ascendant", 0);
        d.grave("Malice Ascendant", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2, d.graveSize(1));
    }

    @Test
    void chainsawInsectMakesTheOpponentDrawEvenWhenItIsDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance saw = d.monster("Chainsaw Insect", 1), dozer = d.monster("Doom Dozer", 0);
        d.toBattle(2);
        int hand = d.handSize(0);
        attack(d, 1, saw, dozer);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, saw));
        assertEquals(hand + 1, d.handSize(0));

        RealDuel d2 = new RealDuel();                                    // attaqué face verso
        CardInstance hidden = d2.monster("Chainsaw Insect", 0, BattlePosition.FACE_DOWN_DEFENSE), goki = d2.monster("Gokipon", 1);
        d2.toBattle(2);
        int hand2 = d2.handSize(1);
        attack(d2, 1, goki, hidden);
        d2.settle();
        assertEquals(hand2 + 1, d2.handSize(1));
    }

    @Test
    void photonGeneratorUnitBringsCyberLaserDragon() {
        RealDuel d = new RealDuel();
        d.monster("Cyber Dragon", 0);
        CardInstance unit = d.hand("Photon Generator Unit", 0), laser = d.deck("Cyber Laser Dragon", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, unit), "2 Cyber Dragons demandés");
        CardInstance proto = d.monster("Proto-Cyber Dragon", 0);          // « Cyber Dragon » sur le Terrain
        d.activate(0, unit);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, proto));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, laser));
        CardInstance wall = d.monster("Labyrinth Wall", 1, BattlePosition.FACE_UP_DEFENSE), weak = d.monster("Gokipon", 1);
        var offer = d.offer(0, laser).orElseThrow();
        assertFalse(offer.targetCandidates().contains(weak.uid));
        d.activate(0, laser, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertFalse(d.canUse(0, laser), "une fois par tour");
    }

    @Test
    void cyberLaserDragonCannotBeRevived() {
        RealDuel d = new RealDuel();
        CardInstance laser = d.grave("Cyber Laser Dragon", 0), reborn = d.hand("Monster Reborn", 0);
        d.grave("Gokipon", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(laser.uid));
    }

    @Test
    void endOfTheWorldSummonsDemiseWhoDestroysEverythingElse() {
        RealDuel d = new RealDuel();
        CardInstance end = d.hand("End of the World", 0), demise = d.hand("Demise, King of Armageddon", 0);
        CardInstance dozer = d.hand("Doom Dozer", 0), foe = d.monster("Gokipon", 1), set = d.setCard("Full Salvo", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, end);
        for (int i = 0; i < 30 && d.onField(0, "Demise, King of Armageddon") == null; i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s && s.promptKey().equals("ygocraft.select.ritual_tributes"))
                d.ok(0, new Action.Select(List.of(dozer.uid)));
            else d.settleOneForTest();
        }
        d.settle();
        d.activate(0, demise);
        d.settle();
        assertEquals(6000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, demise));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
    }

    @Test
    void ruinAttacksASecondTimeAfterAKill() {
        RealDuel d = new RealDuel();
        CardInstance ruin = d.monster("Ruin, Queen of Oblivion", 1), a = d.monster("Gokipon", 0), b = d.monster("Grass Phantom", 0);
        d.toBattle(2);
        attack(d, 1, ruin, a);
        fire(d, ruin, "ruin");
        d.settle();
        attack(d, 1, ruin, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertFalse(d.submit(1, new Action.DeclareAttack(ruin.uid, Action.DeclareAttack.DIRECT)).accepted(), "une seule attaque de plus");
    }

    @Test
    void symbolOfHeritageRevivesOneOfThreeCopies() {
        RealDuel d = new RealDuel();
        CardInstance symbol = d.hand("Symbol of Heritage", 0), g1 = d.grave("Gokipon", 0), storm = d.hand("Mystical Space Typhoon", 0);
        d.grave("Gokipon", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, symbol));
        d.grave("Gokipon", 0);
        d.activate(0, symbol, g1);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g1));
        d.activate(0, storm, symbol);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, g1), "détruite : son monstre aussi");
    }

    @Test
    void heroHeartHalvesAtkAndGivesTwoAttacks() {
        RealDuel d = new RealDuel();
        CardInstance hero = d.monster("Elemental HERO Avian", 1), heart = d.hand("Hero Heart", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, heart, hero);
        d.settle();
        assertEquals(500, d.atk(hero));
        d.toBattle(2);
        attack(d, 1, hero, null);
        d.settle();
        attack(d, 1, hero, null);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertFalse(d.submit(1, new Action.DeclareAttack(hero.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1000, d.atk(hero));
    }

    @Test
    void magnetCircleSummonsASmallMachine() {
        RealDuel d = new RealDuel();
        CardInstance circle = d.hand("Magnet Circle LV2", 0);
        d.hand("Machine King Prototype", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, circle));
        CardInstance cannon = d.hand("Ancient Gear Cannon", 0);
        d.activate(0, circle);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cannon));
    }

    @Test
    void miracleKidsWeakensUntilTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Miracle Kids", 0), foe = d.monster("Doom Dozer", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, trap));
        d.grave("Hero Kid", 0);
        d.grave("Hero Kid", 0);
        d.activate(0, trap, foe);
        d.settle();
        assertEquals(2000, d.atk(foe));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2800, d.atk(foe));
    }

    @Test
    void damageCondenserIsLimitedByTheDamageTaken() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Damage Condenser", 0), goki = d.deck("Gokipon", 0), big = d.deck("Doom Dozer", 0);
        CardInstance foe = d.monster("Memory Crusher", 1);
        d.hand("Full Salvo", 0);
        d.toBattle(2);
        attack(d, 1, foe, null);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        for (int i = 0; i < 20; i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s && s.promptKey().equals("ygocraft.select.special_summon")) {
                assertFalse(s.candidates().contains(big.uid));
                d.ok(0, new Action.Select(List.of(goki.uid)));
                break;
            }
            d.settleOneForTest();
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goki));
    }

    @Test
    void karmaCutBanishesEveryCopy() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Karma Cut", 0), foe = d.monster("Gokipon", 1), copy = d.grave("Gokipon", 1), other = d.grave("Saber Beetle", 1);
        d.hand("Full Salvo", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, trap, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertEquals(ZoneType.BANISHED, zone(d, copy));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void nextToBeLostAndGenerationShiftUseTheNameOnTheField() {
        RealDuel d = new RealDuel();
        CardInstance lost = d.setCard("Next to be Lost", 0), shift = d.setCard("Generation Shift", 0);
        CardInstance proto = d.monster("Proto-Cyber Dragon", 0), c1 = d.deck("Cyber Dragon", 0), c2 = d.deck("Cyber Dragon", 0);
        CardInstance alone = d.monster("Gokipon", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.offer(0, lost).orElseThrow().targetCandidates().contains(alone.uid));
        d.activate(0, lost, proto);
        d.settle();
        d.activate(0, shift, proto);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, proto));
        assertEquals(List.of(ZoneType.GRAVEYARD, ZoneType.HAND), List.of(zone(d, c1), zone(d, c2)).stream().sorted(java.util.Comparator.comparing(Enum::name)).toList());
    }

    @Test
    void fullSalvoSendsTheHand() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Full Salvo", 0);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.handSize(0);
        d.activate(0, trap);
        d.settle();
        assertEquals(0, d.handSize(0));
        assertEquals(8000 - 200 * hand, d.lp(1));
    }

    @Test
    void successProbabilitySendsTwoFusions() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Success Probability 0%", 0);
        extra(d, "Flame Swordsman", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, trap));
        extra(d, "Flame Swordsman", 1);
        extra(d, "D.3.S. Frog", 1);
        d.activate(0, trap);
        d.settle();
        assertEquals(1, d.e.state().player(1).extraDeck().size());
        assertEquals(2, d.graveSize(1));
    }

    @Test
    void optionHunterGivesTheOriginalAtk() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Option Hunter", 0), goki = d.monster("Gokipon", 0, BattlePosition.FACE_UP_DEFENSE), foe = d.monster("Doom Dozer", 1);
        d.toBattle(2);
        attack(d, 1, foe, goki);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(8800, d.lp(0));
    }

    @Test
    void someFusionsRefuseSubstitutesAndNamesCountOnTheField() {
        var frog = RealDuel.card("Des Frog");
        var king = RealDuel.card("King of the Swamp");
        assertTrue(MaterialRules.fusion(RealDuel.card("D.3.S. Frog"), List.of(frog, frog, frog)));
        assertFalse(MaterialRules.fusion(RealDuel.card("D.3.S. Frog"), List.of(frog, frog, king)), "« can only be conducted with the above »");
        assertFalse(MaterialRules.fusionPossible(RealDuel.card("D.3.S. Frog"), List.of(frog, frog, king)));

        RealDuel d = new RealDuel();
        CardInstance proto = d.monster("Proto-Cyber Dragon", 0), poly = d.hand("Polymerization", 0), twin = extra(d, "Cyber Twin Dragon", 0);
        d.hand("Proto-Cyber Dragon", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, poly), "en main, Proto-Cyber Dragon garde son nom");
        d.hand("Cyber Dragon", 0);
        d.activate(0, poly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        assertEquals(ZoneType.GRAVEYARD, zone(d, proto));
    }
}
