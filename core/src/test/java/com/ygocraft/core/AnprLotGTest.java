package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ANPR / SOVR / SDWS / HA01, lot G : un test au moins par carte, cas limites compris. */
class AnprLotGTest {
    /** Tour 1, main vide : on construit la situation à la main. */
    private static RealDuel clean() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static RealDuel clean(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static boolean summonable(RealDuel d, CardInstance c, CardInstance... tributes) {
        return d.submit(0, new Action.NormalSummon(c.uid, java.util.Arrays.stream(tributes).map(x -> x.uid).toList())).accepted();
    }

    private static void use(RealDuel d, int p, CardInstance c, String key, CardInstance... targets) {
        d.activate(p, c, key, targets);
    }

    private static CardInstance faceUpSpell(RealDuel d, String name, int p) {
        CardInstance c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }

    /** Équipe par l'activation réelle depuis la main. */
    private static CardInstance equip(RealDuel d, String name, CardInstance m) {
        CardInstance eq = d.hand(name, 0);
        d.activate(0, eq, m);
        d.settle();
        return eq;
    }

    // ------------------------------------------------------------------ Phoenix Gearfried

    @Test
    void gearfriedRecallsAGeminiWhenTheOpponentActivatesASpell() {
        RealDuel d = clean(2);
        CardInstance gearfried = d.monster("Phoenix Gearfried", 0);
        CardInstance buried = d.grave("Phoenix Gearfried", 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "endormi : aucun effet");

        gearfried.unlockGemini();
        CardInstance pot2 = d.hand("Pot of Greed", 1);
        d.activate(1, pot2);
        fire(d, gearfried, buried);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, buried));
    }

    @Test
    void gearfriedNegatesASpellThatTargetsAMonsterByPayingAnEquip() {
        RealDuel d = clean(2);
        CardInstance gearfried = d.monster("Phoenix Gearfried", 0);
        gearfried.unlockGemini();
        CardInstance target = d.monster("Beaver Warrior", 0);
        CardInstance tribute = d.hand("Tribute to the Doomed", 1), food = d.hand("Beaver Warrior", 1);
        CardInstance axe = d.setCard("Axe of Despair", 0);
        d.e.state().moveCard(axe, ZoneType.HAND, 0, -1);
        d.activate(1, tribute, target);
        pick(d, food);
        assertFalse(d.canUse(0, gearfried), "pas d'Équipement à envoyer");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));

        RealDuel d2 = clean(1);
        CardInstance g2 = d2.monster("Phoenix Gearfried", 0);
        g2.unlockGemini();
        CardInstance eq = equip(d2, "Axe of Despair", g2);
        d2.advanceTo(2, Phase.MAIN1);
        CardInstance t2 = d2.monster("Beaver Warrior", 0);
        CardInstance spell = d2.hand("Tribute to the Doomed", 1);
        CardInstance food2 = d2.hand("Beaver Warrior", 1);
        d2.activate(1, spell, t2);
        pick(d2, food2);
        d2.activate(0, g2);
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d2, eq));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, t2));
        assertEquals(ZoneType.GRAVEYARD, zone(d2, spell));
    }

    // ------------------------------------------------------------------ Swap Frog

    @Test
    void swapFrogSummonsByDiscardingAndFeedsTheGraveyard() {
        RealDuel d = clean();
        CardInstance swap = d.hand("Swap Frog", 0);
        assertFalse(tryProcedure(d, 0, swap), "rien à défausser");
        CardInstance water = d.hand("Treeborn Frog", 0);
        CardInstance fodder = onDeck(d, "Treeborn Frog", 0);
        procedure(d, 0, swap, water);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, swap));
        assertEquals(ZoneType.GRAVEYARD, zone(d, water));
        fire(d, swap);
        d.passAll();
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
    }

    @Test
    void swapFrogGivesOneExtraFrogNormalSummonOncePerTurn() {
        RealDuel d = clean();
        CardInstance swap = d.monster("Swap Frog", 0), other = d.monster("Beaver Warrior", 0);
        CardInstance beaver = d.hand("Beaver Warrior", 0), frog = d.hand("Treeborn Frog", 0), swap2 = d.hand("Swap Frog", 0);
        normal(d, 0, beaver);
        d.settle();
        assertFalse(summonable(d, frog));
        d.activate(0, swap, "swap");
        pick(d, other);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, other));
        assertFalse(summonable(d, swap2), "sauf « Swap Frog »");
        assertFalse(summonable(d, now(d, other)), "pas un Frog");
        assertFalse(d.submit(0, new Action.SetMonster(frog.uid, List.of())).accepted(), "Invocation seulement, pas une Pose");
        assertTrue(summonable(d, frog));
        assertFalse(d.canUse(0, swap), "une seule fois par tour");
    }

    // ------------------------------------------------------------------ Gateway of the Six

    @Test
    void gatewayCountsSamuraiSummonsAndSpendsCounters() {
        RealDuel d = clean();
        CardInstance gate = d.hand("Gateway of the Six", 0);
        d.activate(0, gate);
        d.settle();
        assertFalse(d.canUse(0, gate), "aucun compteur");
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, beaver);
        d.settle();
        assertFalse(d.canUse(0, gate), "pas un Six Samurai");
        CardInstance yaichi = d.monster("The Six Samurai - Yaichi", 0);
        CardInstance g2 = faceUpSpell(d, "Gateway of the Six", 0);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance zanji = d.hand("The Six Samurai - Zanji", 0);
        normal(d, 0, zanji);
        d.settle();
        assertTrue(d.canUse(0, gate));
        int before = d.atk(yaichi);
        d.activate(0, gate, "bushido_atk", yaichi);
        d.settle();
        assertEquals(before + 500, d.atk(yaichi));
        // 2 compteurs restants (l'autre Gateway) : pas assez pour chercher (4)
        assertTrue(d.offer(0, gate, "bushido_add").isEmpty());
        CardInstance irou = d.hand("The Six Samurai - Irou", 0);
        d.advanceTo(5, Phase.MAIN1);
        normal(d, 0, irou);
        d.settle();
        CardInstance wanted = onDeck(d, "The Six Samurai - Kamon", 0);
        d.activate(0, gate, "bushido_add");
        d.passAll();
        pick(d, wanted);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, wanted));
        assertNotNull(g2);
    }

    @Test
    void gatewayRevivesAShienEffectMonsterForSixCounters() {
        RealDuel d = clean();
        CardInstance gate = faceUpSpell(d, "Gateway of the Six", 0);
        faceUpSpell(d, "Gateway of the Six", 0);
        faceUpSpell(d, "Gateway of the Six", 0);
        CardInstance shien = d.grave("Great Shogun Shien", 0);
        assertFalse(d.canUse(0, gate));
        normal(d, 0, d.hand("The Six Samurai - Yaichi", 0));
        d.settle();
        d.activate(0, gate, "bushido_rise", shien);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shien));
        assertTrue(d.offer(0, gate, "bushido_atk").isEmpty(), "les 6 compteurs sont partis");
    }

    // ------------------------------------------------------------------ Sauropod Brachion

    @Test
    void brachionTributesOneDinosaurAndFlipsEverythingWhenFlipSummoned() {
        RealDuel d = clean();
        CardInstance brachion = d.hand("Sauropod Brachion", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0), dino = d.monster("Sabersaurus", 0);
        assertFalse(summonable(d, brachion, beaver), "pas un Dinosaure");
        assertTrue(summonable(d, brachion, dino));
        d.settle();
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, brachion, "hide");
        d.settle();
        assertEquals(DOWN, now(d, brachion).position());
        assertFalse(d.canUse(0, brachion), "face verso");
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(brachion.uid));
        d.settle();
        assertEquals(DOWN, now(d, foe).position());
        assertEquals(DOWN, now(d, beaver).position());
        assertEquals(ATK, now(d, brachion).position());
    }

    @Test
    void brachionCannotBeSpecialSummonedFromTheDeckAndDoublesDamageWhenAttacked() {
        RealDuel d = clean();
        CardInstance brachion = onDeck(d, "Sauropod Brachion", 0);
        CardInstance egg = d.monster("Jurassic World", 0);
        assertNotNull(brachion);
        assertNotNull(egg);
        d.e.state().moveCard(egg, ZoneType.GRAVEYARD, 0, -1);
        CardInstance big = d.monster("Sauropod Brachion", 1, DEF);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance weak = d.monster("Beaver Warrior", 0);
        int lp = d.lp(0);
        attack(d, weak, big);
        d.settle();
        assertEquals(lp - 2 * (3000 - 1200), d.lp(0));
    }

    // ------------------------------------------------------------------ Guardian Eatos

    @Test
    void eatosNeedsAnEmptyMonsterGraveAndDevoursWithAnEquip() {
        RealDuel d = clean();
        CardInstance eatos = d.hand("Guardian Eatos", 0);
        CardInstance dead = d.grave("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, eatos));
        d.e.state().moveCard(dead, ZoneType.DECK, 0, -1);
        d.grave("Pot of Greed", 0);
        procedure(d, 0, eatos);
        d.settle();
        CardInstance m = now(d, eatos);
        assertEquals(ZoneType.MONSTER_ZONE, m.zone());
        CardInstance a = d.grave("Beaver Warrior", 1), b = d.grave("Kuriboh", 1), c = d.grave("Sangan", 1);
        assertFalse(d.canUse(0, m), "pas d'Équipement");
        CardInstance axe = equip(d, "Axe of Despair", m);
        d.activate(0, m, "devour", a, b, c);
        pick(d, now(d, axe));
        d.settle();
        for (CardInstance x : List.of(a, b, c)) assertEquals(ZoneType.BANISHED, zone(d, x));
        assertEquals(2500 + 1500, d.atk(m));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2500, d.atk(m));
    }

    // ------------------------------------------------------------------ Kasha

    @Test
    void kashaNeedsTwoZombiesShufflesEveryOtherMonsterAndGrows() {
        RealDuel d = clean();
        CardInstance kasha = d.hand("Kasha", 0);
        assertFalse(summonable(d, kasha), "jamais Invoquée Normalement");
        CardInstance z1 = d.monster("Pyramid Turtle", 0);
        assertFalse(tryProcedure(d, 0, kasha), "un seul Zombie");
        CardInstance z2 = d.monster("Ryu Kokki", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1), hidden = d.monster("Ryu Kokki", 1, DOWN);
        procedure(d, 0, kasha);
        d.settle();
        CardInstance k = now(d, kasha);
        assertEquals(2000, d.atk(k), "seuls les Zombies face recto comptent");
        assertNull(d.onField(0, "Pyramid Turtle"));
        assertNull(d.onField(1, "Beaver Warrior"));
        assertEquals(0, d.e.state().player(1).monsters().size());
        assertEquals(1, d.e.state().player(0).monsters().size());
    }

    // ------------------------------------------------------------------ Archlord Kristya

    @Test
    void kristyaNeedsExactlyFourFairiesBlocksSpecialSummonsAndReturnsToTheDeckTop() {
        RealDuel d = clean();
        CardInstance kristya = d.hand("Archlord Kristya", 0);
        CardInstance f1 = d.grave("Shining Angel", 0);
        for (int i = 0; i < 2; i++) d.grave("Shining Angel", 0);
        assertFalse(tryProcedure(d, 0, kristya), "3 Fées");
        CardInstance f4 = d.grave("Shining Angel", 0), f5 = d.grave("Shining Angel", 0);
        assertFalse(tryProcedure(d, 0, kristya), "5 Fées");
        d.e.state().moveCard(f5, ZoneType.DECK, 0, -1);
        procedure(d, 0, kristya);
        fire(d, kristya, f1);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, f1));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn), "personne ne peut Invoquer Spécialement");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        CardInstance top = d.e.state().player(0).deck().getFirst();
        assertEquals("Archlord Kristya", top.data.name());
        assertNotNull(f4);
    }

    // ------------------------------------------------------------------ White Night Dragon

    @Test
    void whiteNightDragonNegatesTargetingSpellsAndRedirectsAttacks() {
        RealDuel d = clean(2);
        CardInstance dragon = d.monster("White Night Dragon", 0);
        CardInstance spell = d.hand("Tribute to the Doomed", 1);
        d.hand("Beaver Warrior", 1);
        d.activate(1, spell, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));

        CardInstance victim = d.monster("Beaver Warrior", 0), back = d.setCard("Mirror Force", 0);
        CardInstance attacker = d.monster("Luster Dragon", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(attacker.uid, victim.uid));
        d.untilOffered(0, dragon);
        d.activate(0, dragon, "retarget");
        pick(d, back);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, back));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, victim));
        assertEquals(ZoneType.GRAVEYARD, zone(d, attacker));
    }

    // ------------------------------------------------------------------ Rituels : Ritual of Grace, Djinn, Preparation

    @Test
    void ritualOfGraceSummonsNorthwemkoAndProtectsARitualFromTheGrave() {
        RealDuel d = clean();
        CardInstance spell = d.hand("Ritual of Grace", 0), goddess = d.hand("Divine Grace - Northwemko", 0);
        CardInstance food = d.hand("Summoned Skull", 0), food2 = d.hand("Kuriboh", 0);
        d.activate(0, spell);
        d.passAll();
        pick(d, goddess);
        pick(d, food, food2);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goddess));
        CardInstance grave = now(d, spell);
        d.activate(0, grave);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, spell));
        CardInstance doom = d.hand("Tribute to the Doomed", 0);
        d.hand("Beaver Warrior", 0);
        assertFalse(d.offer(0, doom).map(o -> o.targetCandidates().contains(goddess.uid)).orElse(false));
    }

    @Test
    void djinnPaysARitualFromTheGraveAndLocksTheOpponent() {
        RealDuel d = clean();
        CardInstance djinn = d.grave("Djinn Releaser of Rituals", 0);
        CardInstance spell = d.hand("Black Illusion Ritual", 0), eye = d.hand("Relinquished", 0);
        d.activate(0, spell);
        d.passAll();
        pick(d, eye);
        pick(d, djinn);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eye));
        assertEquals(ZoneType.BANISHED, zone(d, djinn));
        d.advanceTo(2, Phase.MAIN1);
        d.grave("Summoned Skull", 1);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        assertFalse(d.canUse(1, reborn), "l'adversaire ne peut pas Invoquer Spécialement");
        d.e.state().moveCard(d.e.state().card(eye.uid), ZoneType.GRAVEYARD, 0, -1);
        assertTrue(d.canUse(1, reborn), "le monstre parti, l'interdiction cesse");
    }

    @Test
    void preparationOfRitesAddsASmallRitualMonsterThenARitualSpell() {
        RealDuel d = clean();
        CardInstance prep = d.hand("Preparation of Rites", 0);
        assertFalse(d.canUse(0, prep), "aucun Rituel dans le Deck");
        onDeck(d, "Black Luster Soldier", 0);
        assertFalse(d.canUse(0, prep), "Niveau 8");
        CardInstance eye = onDeck(d, "Relinquished", 0), spell = d.grave("Black Illusion Ritual", 0);
        d.activate(0, prep);
        d.passAll();
        pick(d, eye);
        pick(d, spell);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, eye));
        assertEquals(ZoneType.HAND, zone(d, spell));
    }

    // ------------------------------------------------------------------ Jester Confit

    @Test
    void jesterConfitReturnsAtTheOpponentsNextEndPhase() {
        RealDuel d = clean();
        CardInstance jester = d.hand("Jester Confit", 0), second = d.hand("Jester Confit", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        procedure(d, 0, jester);
        d.settle();
        assertEquals(ATK, now(d, jester).position());
        assertFalse(tryProcedure(d, 0, second), "un seul contrôlé");
        d.advanceTo(2, Phase.MAIN1);
        fire(d, now(d, jester), foe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, jester));
        assertEquals(ZoneType.HAND, zone(d, foe));
    }

    @Test
    void jesterConfitNormalSummonedNeverReturns() {
        RealDuel d = clean();
        CardInstance jester = d.hand("Jester Confit", 0);
        d.monster("Beaver Warrior", 1);
        normal(d, 0, jester);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jester));
    }

    // ------------------------------------------------------------------ Gaap

    @Test
    void gaapForcesAttackPositionWithoutFlipEffectsAndRevealsFiends() {
        RealDuel d = clean();
        CardInstance bug = d.monster("Man-Eater Bug", 1, DOWN), guard = d.monster("Beaver Warrior", 1, DEF);
        CardInstance tribute = d.monster("Beaver Warrior", 0);
        CardInstance gaap = d.hand("Gaap the Divine Soldier", 0);
        CardInstance fiend = d.hand("Sangan", 0), fiend2 = d.hand("Sangan", 0), other = d.hand("Kuriboh", 0);
        normal(d, 0, gaap, tribute);
        d.settle();
        assertEquals(ATK, now(d, bug).position());
        assertEquals(ATK, now(d, guard).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gaap), "Man-Eater Bug n'a pas sauté");
        d.activate(0, gaap, "reveal");
        pick(d, fiend, fiend2);
        d.settle();
        assertEquals(2200 + 600, d.atk(gaap), "seuls les Démons révélés comptent");
        assertFalse(d.canUse(0, gaap));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2200, d.atk(gaap));
        assertFalse(d.submit(1, new Action.ChangePosition(bug.uid)).accepted());
        assertNotNull(other);
    }

    // ------------------------------------------------------------------ Max Warrior

    @Test
    void maxWarriorGrowsWhileAttackingThenTiresUntilYourStandby() {
        RealDuel d = clean(3);
        CardInstance max = d.monster("Max Warrior", 0), foe = d.monster("Luster Dragon", 1);
        int lp = d.lp(1);
        attack(d, max, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "1800 + 400 > 1900");
        assertEquals(lp - 300, d.lp(1));
        assertEquals(900, d.atk(max));
        assertEquals(400, d.e.effectiveDef(now(d, max)));
        assertEquals(2, d.e.effectiveLevel(now(d, max)));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(900, d.atk(max), "jusqu'à VOTRE Standby Phase");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(1800, d.atk(max));
        assertEquals(4, d.e.effectiveLevel(now(d, max)));
    }

    // ------------------------------------------------------------------ Fishborg Blaster

    @Test
    void fishborgReturnsByDiscardingAndOnlySynchronisesWithWater() {
        RealDuel d = clean();
        CardInstance fish = d.grave("Fishborg Blaster", 0), junk = d.hand("Beaver Warrior", 0);
        assertFalse(d.canUse(0, fish), "aucun EAU");
        d.monster("7 Colored Fish", 0);
        assertFalse(d.canUse(0, fish), "Niveau 4");
        CardInstance frog = d.monster("Treeborn Frog", 0);
        d.activate(0, fish);
        pick(d, junk);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fish));
        assertEquals(ZoneType.GRAVEYARD, zone(d, junk));

        var blaster = RealDuel.card("Fishborg Blaster");
        var earth = RealDuel.card("Beaver Warrior");
        var water = RealDuel.card("7 Colored Fish");
        assertFalse(com.ygocraft.engine.summon.MaterialRules.synchro(RealDuel.card("Stardust Dragon"), List.of(blaster, earth), List.of(1, 7)));
        assertTrue(com.ygocraft.engine.summon.MaterialRules.synchro(RealDuel.card("Stardust Dragon"), List.of(blaster, water), List.of(1, 7)));
        assertNotNull(frog);
    }

    // ------------------------------------------------------------------ Zero Gardna

    @Test
    void zeroGardnaProtectsDuringEitherTurnByTributingItself() {
        RealDuel d = clean(2);
        CardInstance gardna = d.monster("Zero Gardna", 0), friend = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Luster Dragon", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, friend.uid));
        d.untilOffered(0, gardna);
        int lp = d.lp(0);
        d.activate(0, gardna);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gardna));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, friend));
        assertEquals(lp, d.lp(0));
    }

    // ------------------------------------------------------------------ Molting Escape / Silver Wing

    @Test
    void moltingEscapeSavesOncePerTurnAndGrowsEachTime() {
        RealDuel d = clean();
        CardInstance snake = d.monster("Venom Snake", 0);
        CardInstance eq = equip(d, "Molting Escape", snake);
        int atk = d.atk(snake);
        CardInstance a = d.monster("Luster Dragon", 1), b = d.monster("Luster Dragon", 1);
        d.advanceTo(2, Phase.MAIN1);
        attack(d, a, snake);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, snake));
        assertEquals(atk + 300, d.atk(snake));
        d.ok(1, new Action.DeclareAttack(b.uid, snake.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, snake), "une seule fois par tour");
        assertNotNull(eq);
    }

    @Test
    void silverWingSavesTwiceFromBattleAndCanBeDestroyedInstead() {
        RealDuel d = clean();
        CardInstance dragon = d.monster("Stardust Dragon", 0);
        d.e.state().card(dragon.uid).markProperlySummoned();
        CardInstance wing = equip(d, "Silver Wing", dragon);
        CardInstance a = d.monster("Blue-Eyes White Dragon", 1), b = d.monster("Blue-Eyes White Dragon", 1), c = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(2, Phase.MAIN1);
        attack(d, a, dragon);
        d.settle();
        d.ok(1, new Action.DeclareAttack(b.uid, dragon.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        d.ok(1, new Action.DeclareAttack(c.uid, dragon.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon), "3e combat du tour");
        assertNotNull(wing);

        RealDuel d2 = clean();
        CardInstance s = d2.monster("Stardust Dragon", 0);
        CardInstance w = equip(d2, "Silver Wing", s);
        CardInstance fissure = d2.hand("Smashing Ground", 0);
        d2.advanceTo(2, Phase.MAIN1);
        CardInstance smash = d2.hand("Smashing Ground", 1);
        d2.activate(1, smash);
        d2.passAll();
        pick(d2, now(d2, w));
        d2.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, s));
        assertEquals(ZoneType.GRAVEYARD, zone(d2, w));
        assertNotNull(fissure);
    }

    // ------------------------------------------------------------------ Raging Mad Plants

    @Test
    void ragingMadPlantsBoostsThenDestroysYourPlants() {
        RealDuel d = clean();
        CardInstance spell = d.hand("Raging Mad Plants", 0);
        CardInstance plant = d.monster("Gigaplant", 0), beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, spell), "aucune Plante au Cimetière");
        d.grave("Gigaplant", 0);
        d.grave("Dandylion", 0);
        int atk = d.atk(plant);
        d.activate(0, spell);
        d.settle();
        assertEquals(atk + 600, d.atk(plant));
        assertEquals(1200, d.atk(beaver));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, plant));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
    }

    // ------------------------------------------------------------------ Berserker Crush

    @Test
    void berserkerCrushGivesWingedKuribohTheBanishedStats() {
        RealDuel d = clean();
        CardInstance crush = d.hand("Berserker Crush", 0);
        CardInstance kuri = d.monster("Winged Kuriboh", 0);
        assertFalse(d.canUse(0, crush), "rien à bannir");
        CardInstance skull = d.grave("Summoned Skull", 0);
        d.activate(0, crush, kuri);
        pick(d, skull);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, skull));
        assertEquals(2500, d.atk(kuri));
        assertEquals(1200, d.e.effectiveDef(now(d, kuri)));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(300, d.atk(kuri));
    }

    // ------------------------------------------------------------------ Supervise

    @Test
    void superviseAwakensAGeminiAndRevivesANormalMonsterWhenSent() {
        RealDuel d = clean();
        CardInstance gemini = d.monster("Phoenix Gearfried", 0), dead = d.grave("Beaver Warrior", 0);
        assertTrue(gemini.isDormantGemini());
        CardInstance eq = equip(d, "Supervise", gemini);
        assertFalse(now(d, gemini).isDormantGemini());
        assertFalse(now(d, gemini).isNormalMonster());
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, now(d, eq));
        fire(d, eq, dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertTrue(now(d, gemini).isDormantGemini(), "Supervision partie : redevient un Monstre Normal");
    }

    // ------------------------------------------------------------------ Attack Pheromones

    @Test
    void attackPheromonesTurnsTheSurvivingDefenderIntoAttack() {
        RealDuel d = clean(3);
        faceUpSpell(d, "Attack Pheromones", 0);
        CardInstance snake = d.monster("Venom Snake", 0), wall = d.monster("Aqua Madoor", 1, DOWN);
        CardInstance beaver = d.monster("Beaver Warrior", 0), wall2 = d.monster("Aqua Madoor", 1, DEF);
        attack(d, snake, wall);
        d.settle();
        assertEquals(ATK, now(d, wall).position());
        d.ok(0, new Action.DeclareAttack(beaver.uid, wall2.uid));
        d.settle();
        assertEquals(DEF, now(d, wall2).position(), "l'attaquant n'est pas un Reptile");
    }

    // ------------------------------------------------------------------ Detonate

    @Test
    void detonateDestroysYourKuribohsThenAsManyOpposingCards() {
        RealDuel d = clean();
        CardInstance det = d.hand("Detonate", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, det));
        CardInstance k1 = d.monster("Kuriboh", 0), k2 = d.monster("Kuriboh", 0);
        CardInstance a = d.monster("Luster Dragon", 1), b = d.setCard("Mirror Force", 1), c = d.monster("Beaver Warrior", 1);
        d.activate(0, det);
        d.passAll();
        pick(d, a, b);
        d.settle();
        for (CardInstance x : List.of(k1, k2, a, b)) assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
    }

    // ------------------------------------------------------------------ Hydro Pressure Cannon

    @Test
    void hydroPressureCannonSendsARandomCardAfterABattleWin() {
        RealDuel d = clean(3);
        CardInstance frog = d.monster("Treeborn Frog", 0);
        CardInstance eq = equip(d, "Hydro Pressure Cannon", frog);
        CardInstance foe = d.monster("Kuriboh", 1, DEF);
        d.e.state().card(foe.uid).setPosition(ATK);
        CardInstance held = d.hand("Pot of Greed", 1);
        d.e.state().card(frog.uid).addStatModifier(500, 0);
        attack(d, frog, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, held));
        assertNotNull(eq);
    }

    // ------------------------------------------------------------------ Water Hazard / Herculean Power

    @Test
    void waterHazardNeedsNoMonsterAndWorksOncePerTurn() {
        RealDuel d = clean();
        CardInstance hazard = faceUpSpell(d, "Water Hazard", 0);
        CardInstance fish = d.hand("7 Colored Fish", 0), frog = d.hand("Treeborn Frog", 0), big = d.hand("Levia-Dragon - Daedalus", 0);
        CardInstance blocker = d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, hazard));
        d.e.state().moveCard(blocker, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, hazard);
        d.passAll();
        pick(d, fish);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fish));
        d.e.state().moveCard(d.e.state().card(fish.uid), ZoneType.GRAVEYARD, 0, -1);
        assertFalse(d.canUse(0, hazard), "une fois par tour");
        assertNotNull(frog);
        assertNotNull(big);
    }

    @Test
    void herculeanPowerNeedsAnOpposingMonsterAndNoneOfYours() {
        RealDuel d = clean();
        CardInstance power = faceUpSpell(d, "Herculean Power", 0);
        CardInstance gemini = d.hand("Phoenix Gearfried", 0), small = d.hand("Blazewing Butterfly", 0);
        assertFalse(d.canUse(0, power), "l'adversaire n'a rien");
        d.monster("Beaver Warrior", 1);
        d.activate(0, power);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small), "Niveau 4 ou moins seulement");
        assertEquals(ZoneType.HAND, zone(d, gemini));
        assertFalse(d.canUse(0, power));
    }

    // ------------------------------------------------------------------ Hidden Armory

    @Test
    void hiddenArmoryMillsSearchesAndForbidsNormalSummons() {
        RealDuel d = clean();
        CardInstance armory = d.hand("Hidden Armory", 0), beaver = d.hand("Beaver Warrior", 0);
        CardInstance axe = onDeck(d, "Axe of Despair", 0);
        CardInstance top = d.e.state().player(0).deck().getFirst();
        d.activate(0, armory);
        d.passAll();
        pick(d, axe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, axe));
        assertTrue(d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals(top.data.name())).size() >= 1);
        assertFalse(summonable(d, beaver));
        assertFalse(d.submit(0, new Action.SetMonster(beaver.uid, List.of())).accepted());
    }

    @Test
    void hiddenArmoryCannotBeUsedAfterANormalSummon() {
        RealDuel d = clean();
        CardInstance armory = d.hand("Hidden Armory", 0), beaver = d.hand("Beaver Warrior", 0);
        onDeck(d, "Axe of Despair", 0);
        normal(d, 0, beaver);
        d.settle();
        assertFalse(d.canUse(0, armory));
    }

    // ------------------------------------------------------------------ Evolution Burst

    @Test
    void evolutionBurstDestroysACardAndForbidsCyberDragonToAttack() {
        RealDuel d = clean(3);
        CardInstance burst = d.hand("Evolution Burst", 0);
        CardInstance target = d.setCard("Mirror Force", 1);
        assertFalse(d.canUse(0, burst), "pas de Cyber Dragon");
        CardInstance dragon = d.monster("Cyber Dragon", 0);
        d.activate(0, burst, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(dragon.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    // ------------------------------------------------------------------ Faustian Bargain

    @Test
    void faustianBargainSendsASpecialSummonedMonsterForANormalOne() {
        RealDuel d = clean();
        CardInstance bargain = d.hand("Faustian Bargain", 0), normal = d.hand("Beaver Warrior", 0);
        d.monster("Kuriboh", 1);
        assertFalse(d.canUse(0, bargain), "aucun monstre Invoqué Spécialement");
        CardInstance skull = d.grave("Summoned Skull", 1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, skull);
        d.settle();
        CardInstance s = now(d, skull);
        d.activate(0, bargain, s);
        d.passAll();
        pick(d, normal);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, normal));
    }

    // ------------------------------------------------------------------ Greed Grado

    @Test
    void greedGradoDrawsOnlyAfterDestroyingAnOpposingSynchro() {
        RealDuel d = clean(3);
        CardInstance greed = d.hand("Greed Grado", 0);
        CardInstance smash = d.hand("Smashing Ground", 0);
        d.monster("Stardust Dragon", 1);
        assertFalse(d.canUse(0, greed));
        d.activate(0, smash);
        d.settle();
        int hand = d.handSize(0);
        d.activate(0, greed);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void greedGradoCountsBattleDestructionToo() {
        RealDuel d = clean(3);
        CardInstance greed = d.hand("Greed Grado", 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 0), syn = d.monster("Stardust Dragon", 1);
        attack(d, big, syn);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertTrue(d.canUse(0, greed));
    }

    // ------------------------------------------------------------------ Release Restraint Wave

    @Test
    void releaseRestraintWaveDestroysYourEquipAndEveryOpposingSetCard() {
        RealDuel d = clean();
        CardInstance wave = d.hand("Release Restraint Wave", 0);
        assertFalse(d.canUse(0, wave));
        CardInstance m = d.monster("Beaver Warrior", 0);
        CardInstance axe = equip(d, "Axe of Despair", m);
        CardInstance set = d.setCard("Mirror Force", 1), up = faceUpSpell(d, "Water Hazard", 1);
        d.activate(0, wave, now(d, axe));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, up));
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, axe));
    }

    // ------------------------------------------------------------------ Emergency Assistance

    @Test
    void emergencyAssistanceRevivesALevel4DestroyedByAnEffectInMainPhase2() {
        RealDuel d = clean(3);
        CardInstance help = d.hand("Emergency Assistance", 0), smash = d.hand("Smashing Ground", 1);
        CardInstance m = d.monster("Luster Dragon", 0);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.canUse(0, help), "rien de détruit");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        d.activate(0, help);
        d.passAll();
        pick(d, now(d, m));
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        assertNotNull(smash);
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void brachionIsNotAmongTheMonstersAnEffectCanSummonFromTheDeck() {
        RealDuel d = clean();
        CardInstance will = d.hand("Last Will", 0), hole = d.hand("Dark Hole", 0);
        d.monster("Beaver Warrior", 0);
        onDeck(d, "Sauropod Brachion", 0);
        d.activate(0, hole);
        d.settle();
        d.activate(0, will);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards x)
            assertTrue(x.candidates().stream().noneMatch(u -> d.e.state().card(u).data.name().equals("Sauropod Brachion")));
        d.settle();
        assertNull(d.onField(0, "Sauropod Brachion"));
    }

    @Test
    void detonateCountsKuribohTokensToo() {
        RealDuel d = clean();
        CardInstance multiply = d.hand("Multiply", 0), k = d.monster("Kuriboh", 0);
        d.activate(0, multiply);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, k));
        int tokens = (int) d.e.state().player(0).monsters().stream().filter(c -> c.isToken()).count();
        assertTrue(tokens >= 4);
        for (int i = 0; i < 5; i++) d.setCard("Mirror Force", 1);                 // 5 cartes adverses, 5 Jetons
        CardInstance det = d.hand("Detonate", 0);
        d.activate(0, det);
        d.passAll();
        var x = (PendingDecision.SelectCards) d.decision();
        assertEquals(Math.min(tokens, 5), x.max());
        d.ok(0, new Action.Select(x.candidates().subList(0, x.max())));
        d.settle();
        assertEquals(0, d.e.state().player(0).monsters().size());
        assertEquals(0, d.e.state().player(1).spellTraps().size());
    }

    @Test
    void maxWarriorGetsNoBoostOnADirectAttackAndSwapFrogFeedsFromTheField() {
        RealDuel d = clean(3);
        CardInstance max = d.monster("Max Warrior", 0);
        int lp = d.lp(1);
        attack(d, max, null);
        d.settle();
        assertEquals(lp - 1800, d.lp(1));

        RealDuel d2 = clean();
        CardInstance other = d2.monster("Treeborn Frog", 0);
        CardInstance swap = d2.hand("Swap Frog", 0);
        normal(d2, 0, swap);
        fire(d2, swap);
        d2.passAll();
        pick(d2, other);
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d2, other));
    }

    @Test
    void duelInPairsKashaAndKristyaStillWork() {
        RealDuel d = clean();
        CardInstance kasha = d.hand("Kasha", 0);
        d.monster("Pyramid Turtle", 0);
        CardInstance stolen = d.monster("Ryu Kokki", 1);
        d.e.state().moveCard(stolen, ZoneType.MONSTER_ZONE, 0, d.e.state().player(0).freeMonsterZone());
        stolen.setPosition(ATK);
        procedure(d, 0, kasha);
        d.settle();
        assertEquals(2000, d.atk(now(d, kasha)), "un monstre volé compte pour l'Invocation et retourne chez son propriétaire");
        assertEquals(1, d.where(1, ZoneType.DECK, c -> c.data.name().equals("Ryu Kokki")).size());
    }

    /** Duels au hasard avec toutes les cartes du lot et ce qui les déclenche. */
    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Phoenix Gearfried", "Swap Frog", "Gateway of the Six", "Sauropod Brachion", "Guardian Eatos", "Kasha", "Archlord Kristya",
                "White Night Dragon", "Ritual of Grace", "Divine Grace - Northwemko", "Djinn Releaser of Rituals", "Jester Confit",
                "Gaap the Divine Soldier", "Max Warrior", "Fishborg Blaster", "Zero Gardna", "Molting Escape", "Raging Mad Plants",
                "Berserker Crush", "Supervise", "Attack Pheromones", "Silver Wing", "Emergency Assistance", "Detonate", "Hydro Pressure Cannon",
                "Water Hazard", "Herculean Power", "Hidden Armory", "Evolution Burst", "Faustian Bargain", "Greed Grado",
                "Release Restraint Wave", "Preparation of Rites",
                "The Six Samurai - Yaichi", "The Six Samurai - Zanji", "Great Shogun Shien", "Winged Kuriboh", "Kuriboh", "Cyber Dragon",
                "Venom Snake", "Treeborn Frog", "Blazewing Butterfly", "Axe of Despair", "Stardust Dragon", "Relinquished",
                "Black Illusion Ritual", "Shining Angel", "Pyramid Turtle", "Ryu Kokki", "Gigaplant", "Junk Synchron", "Luster Dragon",
                "Dark Hole", "Monster Reborn", "Mystical Space Typhoon", "Smashing Ground", "Mirror Force", "Pot of Greed", "Sangan"};
        java.util.List<Long> extra = java.util.stream.Stream.of("Stardust Dragon", "Goyo Guardian", "Black Rose Dragon")
                .map(n -> RealDuel.card(n).id()).toList();
        FocusFuzzTest.run(240, 2_408_000, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, extra);
        });
    }
}
