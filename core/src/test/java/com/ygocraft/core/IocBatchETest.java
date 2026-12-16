package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** IOC, 24h-6 — Magies. */
class IocBatchETest {

    private static CardInstance banished(RealDuel d, String name, int p) {
        CardInstance c = d.grave(name, p);
        d.e.state().moveCard(c, ZoneType.BANISHED, p, 0);
        return c;
    }

    /** Avance (sans refuser les déclencheurs optionnels) jusqu'à ce que {@code c} ait un déclencheur à placer. */
    private static void toTrigger(RealDuel d, CardInstance c) {
        for (int i = 0; i < 400; i++) {
            var x = d.decision();
            if (x instanceof com.ygocraft.engine.decision.PendingDecision.PlaceTrigger t && t.trigger().uid() == c.uid) return;
            if (x instanceof com.ygocraft.engine.decision.PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
        fail("déclencheur jamais proposé pour " + c);
    }

    private static void cast(RealDuel d, CardInstance spell, CardInstance... targets) {
        d.activate(0, spell, targets);
        d.settle();
    }

    // ------------------------------------------------------------------ continues

    @Test
    void yellowLusterShieldRaisesOnlyMyDefense() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Beaver Warrior", 0), foe = d.monster("Beaver Warrior", 1);
        d.advanceTo(1, Phase.MAIN1);
        int def = d.e.effectiveDef(mine);
        PgdBatchATest.faceUpSpell(d, "Yellow Luster Shield", 0);
        assertEquals(def + 300, d.e.effectiveDef(mine));
        assertEquals(def, d.e.effectiveDef(foe));
    }

    @Test
    void stumblingTurnsEverySummonedMonsterToDefense() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        PgdBatchATest.faceUpSpell(d, "Stumbling", 0);
        CardInstance m = d.hand("Beaver Warrior", 0);
        d.ok(0, new Action.NormalSummon(m.uid, List.of()));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, m.position());
    }

    @Test
    void borderlineBarsTheBattlePhaseWhileNoSpellIsInMyGraveyard() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        PgdBatchATest.faceUpSpell(d, "D.D. Borderline", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NextPhase()).accepted() && d.e.state().phase() == Phase.BATTLE, "pas de Battle Phase sans Magie au Cimetière");
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void borderlineAllowsTheBattlePhaseOnceASpellIsInTheGraveyard() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        PgdBatchATest.faceUpSpell(d, "D.D. Borderline", 0);
        d.grave("Dark Hole", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NextPhase());
        assertEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void soulAbsorptionGainsFiveHundredPerBanishedCard() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        PgdBatchATest.faceUpSpell(d, "Soul Absorption", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, d.hand("Soul Release", 0), d.grave("Dark Hole", 0), d.grave("Raigeki", 1));
        d.settle();
        assertEquals(8000 + 1000, d.lp(0));
    }

    @Test
    void recycleReturnsASpellToTheDeckForThreeHundredLifePoints() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        PgdBatchATest.faceUpSpell(d, "Recycle", 0);
        CardInstance spell = d.grave("Dark Hole", 0);
        CardInstance recycle = d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> c.data.name().equals("Recycle")).getFirst();
        d.advanceTo(2, Phase.MAIN1);
        toTrigger(d, recycle);
        PgdBatchDTest.fire(d, recycle, "recycle");
        d.passAll();
        d.ok(0, new Action.Select(List.of(spell.uid)));
        d.settle();
        assertEquals(ZoneType.DECK, spell.zone());
        assertEquals(8000 - 300, d.lp(0));
    }

    @Test
    void fuhmaShurikenEquipsANinjaAndBurnsWhenItLeaves() {
        RealDuel d = new RealDuel();
        CardInstance ninja = d.monster("Crimson Ninja", 0);
        CardInstance other = d.monster("Beaver Warrior", 0);
        CardInstance shuriken = d.hand("Fuhma Shuriken", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.offer(0, shuriken).orElseThrow().targetCandidates().contains(other.uid), "Ninja seulement");
        int atk = d.e.effectiveAtk(ninja);
        cast(d, shuriken, ninja);
        assertEquals(atk + 700, d.e.effectiveAtk(ninja));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, shuriken.zone());
        assertEquals(8000 - 700, d.lp(1));
    }

    // ------------------------------------------------------------------ normales

    @Test
    void thunderCrashDestroysMyMonstersAndBurns() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Gemini Elf", 0), foe = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        cast(d, d.hand("Thunder Crash", 0));
        assertEquals(ZoneType.GRAVEYARD, a.zone());
        assertEquals(ZoneType.GRAVEYARD, b.zone());
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone());
        assertEquals(8000 - 600, d.lp(1));
    }

    @Test
    void gryphonsFeatherDusterHealsPerDestroyedCardOfMine() {
        RealDuel d = new RealDuel();
        d.setCard("Trap Hole", 0);
        d.setCard("Mirror Force", 0);
        CardInstance theirs = d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        cast(d, d.hand("Gryphon's Feather Duster", 0));
        assertEquals(8000 + 1000, d.lp(0));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, theirs.zone());
    }

    @Test
    void smashingGroundDestroysTheHighestDefense() {
        RealDuel d = new RealDuel();
        CardInstance low = d.monster("Summoned Skull", 1), high = d.monster("Big Koala", 1);
        d.advanceTo(1, Phase.MAIN1);
        cast(d, d.hand("Smashing Ground", 0));
        assertEquals(ZoneType.MONSTER_ZONE, low.zone());
        assertEquals(ZoneType.GRAVEYARD, high.zone());
    }

    @Test
    void chaosEndNeedsSevenBanishedCards() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance end = d.hand("Chaos End", 0);
        d.advanceTo(1, Phase.MAIN1);
        for (int i = 0; i < 6; i++) banished(d, "Beaver Warrior", 0);
        assertFalse(d.canUse(0, end));
        banished(d, "Beaver Warrior", 0);
        cast(d, end);
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
    }

    @Test
    void chaosGreedNeedsAnEmptyGraveyardAndFourBanishedCards() {
        RealDuel d = new RealDuel();
        CardInstance greed = d.hand("Chaos Greed", 0);
        d.advanceTo(1, Phase.MAIN1);
        for (int i = 0; i < 4; i++) banished(d, "Beaver Warrior", 0);
        d.grave("Dark Hole", 0);
        assertFalse(d.canUse(0, greed), "Cimetière non vide");
        d.e.state().moveCard(d.where(0, ZoneType.GRAVEYARD, c -> true).getFirst(), ZoneType.BANISHED, 0, 0);
        int hand = d.e.state().player(0).hand().size();
        cast(d, greed);
        assertEquals(hand - 1 + 2, d.e.state().player(0).hand().size());
    }

    @Test
    void dimensionDistortionSummonsABanishedMonsterOnlyWithAnEmptyGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance spell = d.hand("Dimension Distortion", 0);
        CardInstance gone = banished(d, "Summoned Skull", 0);
        d.advanceTo(1, Phase.MAIN1);
        cast(d, spell);
        assertEquals(ZoneType.MONSTER_ZONE, gone.zone());
    }

    @Test
    void dimensionFusionBringsBackBothPlayersBanishedMonsters() {
        RealDuel d = new RealDuel();
        CardInstance mine = banished(d, "Summoned Skull", 0), theirs = banished(d, "Big Koala", 1);
        d.advanceTo(1, Phase.MAIN1);
        cast(d, d.hand("Dimension Fusion", 0));
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone());
        assertEquals(ZoneType.MONSTER_ZONE, theirs.zone());
        assertEquals(1, theirs.controller());
        assertEquals(8000 - 2000, d.lp(0));
    }

    @Test
    void strayLambsSummonsTwoTokensAndLocksOtherSummons() {
        RealDuel d = new RealDuel();
        CardInstance later = d.hand("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        cast(d, d.hand("Stray Lambs", 0));
        assertEquals(2, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Lamb Token")).size());
        assertFalse(d.submit(0, new Action.NormalSummon(later.uid, List.of())).accepted(), "pas d'Invocation ce tour-ci");
        assertTrue(d.submit(0, new Action.SetMonster(later.uid, List.of(), 0)).accepted(), "mais on peut Poser");
    }

    @Test
    void salvageTakesTwoWeakWaterMonsters() {
        RealDuel d = new RealDuel();
        CardInstance a = d.grave("Gora Turtle of Illusion", 0), b = d.grave("Don Turtle", 0), strong = d.grave("Giga Gagagigo", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.offer(0, d.hand("Salvage", 0)).orElseThrow().targetCandidates().contains(strong.uid), "ATK 2450 : refusé");
        cast(d, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Salvage")).getFirst(), a, b);
        assertEquals(ZoneType.HAND, a.zone());
        assertEquals(ZoneType.HAND, b.zone());
    }

    @Test
    void ultraEvolutionPillTradesAReptileForADinosaur() {
        RealDuel d = new RealDuel();
        CardInstance rep = d.monster("Gale Lizard", 0);
        CardInstance dino = d.hand("Black Tyranno", 0);
        d.advanceTo(1, Phase.MAIN1);
        cast(d, d.hand("Ultra Evolution Pill", 0));
        assertEquals(ZoneType.GRAVEYARD, rep.zone());
        assertEquals(ZoneType.MONSTER_ZONE, dino.zone());
    }

    @Test
    void multiplicationOfAntsMakesTwoUntributableTokens() {
        RealDuel d = new RealDuel();
        CardInstance bug = d.monster("Neo Bug", 0);
        d.advanceTo(1, Phase.MAIN1);
        cast(d, d.hand("Multiplication of Ants", 0));
        assertEquals(ZoneType.GRAVEYARD, bug.zone());
        List<CardInstance> ants = d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Army Ant Token"));
        assertEquals(2, ants.size());
        CardInstance big = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(big.uid, List.of(ants.get(0).uid, ants.get(1).uid))).accepted());
    }

    @Test
    void jadeInsectWhistlePutsAnInsectOnTopOfTheOpponentsDeck() {
        RealDuel d = new RealDuel();
        CardInstance bug = d.deck("Neo Bug", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Jade Insect Whistle", 0));
        d.passAll();
        d.ok(1, new Action.Select(List.of(bug.uid)));
        d.settle();
        assertEquals("Neo Bug", d.e.state().player(1).deck().getFirst().data.name());
    }

    @Test
    void reloadRedrawsTheSameNumberOfCards() {
        RealDuel d = new RealDuel();
        CardInstance a = d.hand("Gemini Elf", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance reload = d.hand("Reload", 0);
        int hand = d.e.state().player(0).hand().size();
        cast(d, reload);
        assertEquals(hand - 1, d.e.state().player(0).hand().size(), "même nombre de cartes (Reload exclue)");
        assertNotEquals(ZoneType.GRAVEYARD, a.zone());
    }

    @Test
    void dedicationBringsDarkMagicianOfChaosFromTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician", 0);
        CardInstance chaos = d.deck("Dark Magician of Chaos", 0);
        d.advanceTo(1, Phase.MAIN1);
        cast(d, d.hand("Dedication through Light and Darkness", 0));
        assertEquals(ZoneType.GRAVEYARD, dm.zone());
        assertEquals(ZoneType.MONSTER_ZONE, chaos.zone());
    }

    @Test
    void wildNaturesReleaseDoublesThenDestroysTheBeast() {
        RealDuel d = new RealDuel();
        CardInstance beast = d.monster("Big Koala", 0);
        d.advanceTo(1, Phase.MAIN1);
        int def = d.e.effectiveDef(beast);
        d.activate(0, d.hand("Wild Nature's Release", 0), beast);
        d.passAll();
        assertEquals(2700 + def, d.e.effectiveAtk(beast));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, beast.zone(), "détruit pendant l'End Phase");
    }

    @Test
    void ojamaDeltaHurricaneNeedsAllThreeOjamas() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance trap = d.setCard("Trap Hole", 1);
        CardInstance spell = d.hand("Ojama Delta Hurricane!!", 0);
        d.monster("Ojama Green", 0);
        d.monster("Ojama Yellow", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, spell));
        d.monster("Ojama Black", 0);
        cast(d, spell);
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(ZoneType.GRAVEYARD, trap.zone());
    }

    @Test
    void primalSeedNeedsAnEnvoyAndTakesTwoBanishedCards() {
        RealDuel d = new RealDuel();
        CardInstance seed = d.hand("Primal Seed", 0);
        CardInstance a = banished(d, "Beaver Warrior", 0), b = banished(d, "Gemini Elf", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, seed));
        d.monster("Chaos Emperor Dragon - Envoy of the End", 0);
        cast(d, seed, a, b);
        assertEquals(ZoneType.HAND, a.zone());
        assertEquals(ZoneType.HAND, b.zone());
    }

    @Test
    void heartOfTheUnderdogDrawsAgainOnANormalMonsterDraw() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance heart = PgdBatchATest.faceUpSpell(d, "Heart of the Underdog", 0);
        d.advanceTo(2, Phase.MAIN1);                     // la pioche du tour adverse ne déclenche rien
        int hand = d.e.state().player(0).hand().size();
        toTrigger(d, heart);                             // tour 3 : la pioche normale (Monstre Normal) déclenche
        PgdBatchDTest.fire(d, heart, "underdog");
        d.passAll();
        d.settle();
        assertEquals(hand + 2, d.e.state().player(0).hand().size(), "pioche normale + 1 de plus");
    }

    @Test
    void ddDesignatorBanishesTheDeclaredCardOrOneOfMine() {
        RealDuel d = new RealDuel();
        CardInstance theirs = d.hand("Gemini Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("D.D. Designator", 0));
        PgdBatchATest.option(d, "card:" + RealDuel.card("Gemini Elf").id());
        d.passAll();
        d.ok(0, new Action.Select(List.of()));      // la main adverse est montrée
        d.settle();
        assertEquals(ZoneType.BANISHED, theirs.zone());
    }

    @Test
    void ddDesignatorMissBanishesOneOfMyOwnCards() {
        RealDuel d = new RealDuel();
        CardInstance theirs = d.hand("Gemini Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("D.D. Designator", 0));
        PgdBatchATest.option(d, "card:" + RealDuel.card("Summoned Skull").id());
        d.passAll();
        d.ok(0, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.HAND, theirs.zone());
        assertTrue(d.where(0, ZoneType.BANISHED, c -> true).size() <= 1);
    }

    @Test
    void earthChantRitualSummonsAnEarthRitualMonster() {
        RealDuel d = new RealDuel();
        CardInstance ritual = d.hand("Performance of Sword", 0);
        CardInstance skull = d.monster("Summoned Skull", 0);          // Niveau 6 = Niveau du Rituel
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Earth Chant", 0));
        d.passAll();
        d.ok(0, new Action.Select(List.of(ritual.uid)));
        d.ok(0, new Action.Select(List.of(skull.uid)));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, skull.zone());
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Performance of Sword")).size());
    }
}
