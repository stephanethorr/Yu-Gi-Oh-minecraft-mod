package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Dimension of Chaos (DOCS), lot H. */
class DocsHTest {

    private static RealDuel duel() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static CardInstance scale(RealDuel d, String name, int side) {
        CardInstance c = d.hand(name, 0);
        d.ok(0, new Action.ActivatePendulumScale(c.uid, side == 0 ? PlayerState.PENDULUM_LEFT : PlayerState.PENDULUM_RIGHT));
        d.settle();
        return c;
    }

    private static CardInstance faceUpExtra(RealDuel d, String name) {
        CardInstance c = extra(d, name, 0);
        c.setFaceUp(true);
        return c;
    }

    private static void lightsworn(RealDuel d) {
        d.e.state().reorderDeckTop(0, List.of(onDeck(d, "Lumina, Lightsworn Summoner", 0), onDeck(d, "Lyla, Lightsworn Sorceress", 0),
                onDeck(d, "Beaver Warrior", 0)));
    }

    private static void resolve(RealDuel d) {
        d.passAll();
        d.settle();
    }

    private static boolean inPendulum(RealDuel d, CardInstance c) { return d.e.state().player(0).pendulumScales().contains(now(d, c)); }

    // ------------------------------------------------------------------ Performapal

    @Test
    void secondonkeySendsAPerformapalAndAddsItWithTwoScales() {
        RealDuel d = duel();
        CardInstance donkey = d.hand("Performapal Secondonkey", 0);
        CardInstance inDeck = d.deck("Performapal Friendonkey", 0);
        normal(d, 0, donkey);
        fire(d, donkey);
        resolve(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, inDeck));

        d = duel();
        donkey = d.hand("Performapal Secondonkey", 0);
        inDeck = d.deck("Performapal Friendonkey", 0);
        scale(d, "Performapal Splashmammoth", 0);
        scale(d, "Deskbot 005", 1);
        normal(d, 0, donkey);
        fire(d, donkey);
        d.passAll();
        d.choose(inDeck);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, inDeck));
    }

    @Test
    void splashmammothSummonsAnOddEyesWhenAFusionArrivesAndFusesOncePerDuel() {
        RealDuel d = duel();
        CardInstance mammoth = scale(d, "Performapal Splashmammoth", 0);
        CardInstance odd = faceUpExtra(d, "Odd-Eyes Pendulum Dragon");
        CardInstance fusion = extra(d, "Gaia the Dragon Champion", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        CardInstance gaia = d.hand("Gaia The Fierce Knight", 0), curse = d.hand("Curse of Dragon", 0);
        d.activate(0, poly);
        d.choose(fusion);
        d.choose(gaia, curse);
        option(d, 0);
        d.toTrigger(mammoth);
        fire(d, mammoth);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, odd));

        d = duel();
        CardInstance body = d.monster("Performapal Splashmammoth", 0);
        CardInstance champion = extra(d, "Gaia the Dragon Champion", 0);
        CardInstance g = d.monster("Gaia The Fierce Knight", 0), k = d.monster("Curse of Dragon", 0);
        d.activate(0, body, "mammoth_fuse");
        d.passAll();
        d.choose(champion);
        d.choose(g, k);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, champion));
        d.monster("Gaia The Fierce Knight", 0);
        d.monster("Curse of Dragon", 0);
        extra(d, "Gaia the Dragon Champion", 0);
        assertFalse(d.canUse(0, body), "une seule fois par Duel");
    }

    @Test
    void helpprincessComesOutWhenAnotherPerformapalIsSummoned() {
        RealDuel d = duel();
        CardInstance princess = d.hand("Performapal Helpprincess", 0);
        CardInstance pal = d.hand("Performapal Friendonkey", 0);
        normal(d, 0, pal);
        d.toTrigger(princess);
        fire(d, princess);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, princess));

        d = duel();
        princess = d.hand("Performapal Helpprincess", 0);
        CardInstance other = d.hand("Beaver Warrior", 0);
        normal(d, 0, other);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, princess), "pas un Potartiste : rien");
    }

    @Test
    void plushfireLeavesItsScaleAndTakesDamageThenItsMonsterEffectCallsAPerformage() {
        RealDuel d = duel();
        CardInstance plush = scale(d, "Performage Plushfire", 0);
        CardInstance mage = d.monster("Performage Damage Juggler", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        resolveUntil(d, plush);
        fire(d, plush);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plush));
        assertEquals(7500, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mage));

        CardInstance next = d.deck("Performage Damage Juggler", 0);
        CardInstance hole2 = d.hand("Dark Hole", 0);
        d.activate(0, hole2);
        resolveUntil(d, plush);
        fire(d, plush);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
    }

    private static void resolveUntil(RealDuel d, CardInstance c) {
        d.passAll();
        d.toTrigger(c);
    }

    // ------------------------------------------------------------------ Frightfur / Fluffal

    @Test
    void wingsBanishesAFluffalDrawsAndMayPayTheVendorForASecondDraw() {
        RealDuel d = duel();
        CardInstance wings = d.grave("Fluffal Wings", 0);
        CardInstance bear = d.grave("Fluffal Bear", 0);
        assertFalse(d.canUse(0, wings), "sans Toy Vendor : rien");
        CardInstance toy = d.setCard("Toy Vendor", 0);
        toy.setFaceUp(true);
        int hand = d.handSize(0);
        d.activate(0, wings, bear);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, wings));
        assertEquals(ZoneType.BANISHED, zone(d, bear));
        assertEquals(ZoneType.GRAVEYARD, zone(d, toy));
        assertEquals(hand + 2, d.handSize(0));
    }

    @Test
    void sabreToothMaterialsBoostReviveAndIndestructibility() {
        var sabre = RealDuel.card("Frightfur Sabre-Tooth");
        var tiger = RealDuel.card("Frightfur Tiger");
        var bear = RealDuel.card("Fluffal Bear");
        var saw = RealDuel.card("Edge Imp Sabres");
        assertTrue(MaterialRules.fusion(sabre, List.of(tiger, bear)));
        assertTrue(MaterialRules.fusion(sabre, List.of(tiger, bear, saw)));
        assertFalse(MaterialRules.fusion(sabre, List.of(bear, saw)));
        assertFalse(MaterialRules.fusion(sabre, List.of(tiger)));

        RealDuel d = duel();
        CardInstance wolf = d.grave("Frightfur Tiger", 0);
        wolf.markProperlySummoned();
        CardInstance inExtra = extra(d, "Frightfur Sabre-Tooth", 0);
        CardInstance fus = d.monster("Frightfur Tiger", 0);
        CardInstance b = d.hand("Fluffal Bear", 0), s = d.hand("Edge Imp Sabres", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        d.choose(inExtra);
        d.choose(fus, b);
        option(d, 0);
        d.choose(s);
        d.toTrigger(inExtra);
        fire(d, inExtra, wolf);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wolf));
        assertEquals(2400 + 400 + 600, d.atk(inExtra), "+400 (Dent-Lame) et +300 × 2 (le Tiger ranimé compte)");
        d.activate(0, d.hand("Dark Hole", 0));
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, inExtra), "3 Matériels : indestructible");
    }

    @Test
    void frightfurMarchNegatesThenSwapsForABigFusionBanishedAtEndPhase() {
        RealDuel d = duel();
        CardInstance wolf = d.monster("Frightfur Wolf", 0);
        CardInstance sabre = extra(d, "Frightfur Sabre-Tooth", 0);
        CardInstance march = d.setCard("Frightfur March", 0);
        CardInstance mine = d.hand("Monster Reincarnation", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance lance = d.hand("Lightning Vortex", 1);
        CardInstance smash = d.hand("Smashing Ground", 1);
        CardInstance stumble = d.hand("Book of Moon", 1);
        d.activate(1, stumble, wolf);
        d.activate(0, march);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, stumble));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sabre));
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, sabre), "banni à ma prochaine End Phase");
    }

    // ------------------------------------------------------------------ Odd-Eyes

    @Test
    void vortexBouncesOnSummonAndNegatesWithAPendulum() {
        var vortex = RealDuel.card("Odd-Eyes Vortex Dragon");
        assertTrue(MaterialRules.fusion(vortex, List.of(RealDuel.card("Odd-Eyes Pendulum Dragon"), RealDuel.card("Deskbot 005"))));
        assertFalse(MaterialRules.fusion(vortex, List.of(RealDuel.card("Deskbot 005"), RealDuel.card("Deskbot 001"))));
        RealDuel d = duel();
        CardInstance inExtra = extra(d, "Odd-Eyes Vortex Dragon", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance odd = d.hand("Odd-Eyes Pendulum Dragon", 0), bot = d.hand("Deskbot 005", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        d.choose(inExtra);
        d.choose(odd, bot);
        option(d, 0);
        d.toTrigger(inExtra);
        fire(d, inExtra, foe);
        resolve(d);
        assertEquals(ZoneType.HAND, zone(d, foe));

        CardInstance p = faceUpExtra(d, "Deskbot 006");
        CardInstance trap = d.setCard("Trap Hole", 1);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.activate(0, inExtra);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, inExtra));
        assertTrue(d.where(0, ZoneType.EXTRA_DECK, c -> c.data.name().equals("Deskbot 006")).isEmpty());
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
    }

    @Test
    void oddEyesFusionUsesExtraDeckOddEyesOnlyWhenOutnumbered() {
        RealDuel d = duel();
        CardInstance fusion = extra(d, "Odd-Eyes Vortex Dragon", 0);
        CardInstance a = extra(d, "Odd-Eyes Pendulum Dragon", 0);
        CardInstance bot = d.hand("Deskbot 005", 0);
        CardInstance spell = d.hand("Odd-Eyes Fusion", 0);
        d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, spell), "1 seul monstre adverse : pas d'Extra Deck");
        d.monster("Dark Magician", 1);
        d.activate(0, spell);
        d.passAll();
        d.choose(fusion);
        d.choose(a);
        d.choose(bot);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bot));
    }

    @Test
    void oddEyesFusionWithChainMaterialBanishesDeckAndExtraDeckMaterials() {
        RealDuel d = duel();
        CardInstance fusion = extra(d, "Odd-Eyes Vortex Dragon", 0);
        CardInstance odd = extra(d, "Odd-Eyes Pendulum Dragon", 0);
        CardInstance bot = d.deck("Deskbot 005", 0);
        d.monster("Summoned Skull", 1);
        d.monster("Dark Magician", 1);
        CardInstance chain = d.setCard("Chain Material", 0), spell = d.hand("Odd-Eyes Fusion", 0);
        d.activate(0, chain);
        d.settle();
        d.activate(0, spell);
        d.passAll();
        d.choose(fusion);
        d.choose(odd);
        d.choose(bot);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        assertEquals(ZoneType.BANISHED, zone(d, odd));
        assertEquals(ZoneType.BANISHED, zone(d, bot));
    }

    // ------------------------------------------------------------------ autres

    @Test
    void deskbot006TurnsAMonsterAndItsScaleReturnsABot() {
        RealDuel d = duel();
        CardInstance bot6 = d.hand("Deskbot 006", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.e.state().moveCard(bot6, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, d.hand("Monster Reborn", 0), bot6);
        d.passAll();
        d.toTrigger(bot6);
        fire(d, bot6, foe);
        resolve(d);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, foe).position());

        d = duel();
        CardInstance scale = scale(d, "Deskbot 006", 0);
        CardInstance dead = d.grave("Deskbot 001", 0);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), scale);
        d.passAll();
        d.toTrigger(scale);
        fire(d, scale, dead);
        resolve(d);
        assertEquals(ZoneType.HAND, zone(d, dead));
    }

    @Test
    void igknightCavalierBreaksBothScalesAndSearches() {
        RealDuel d = duel();
        CardInstance cav = scale(d, "Igknight Cavalier", 0);
        CardInstance other = scale(d, "Igknight Margrave", 1);
        CardInstance found = d.deck("Igknight Templar", 0);
        d.activate(0, cav);
        d.passAll();
        d.choose(found);
        resolve(d);
        assertFalse(inPendulum(d, cav));
        assertFalse(inPendulum(d, other));
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void vectorPendulumNegatesTheOpposingScales() {
        RealDuel d = duel();
        scale(d, "Vector Pendulum, the Dracoverlord", 0);
        CardInstance bot = scale(d, "Deskbot 005", 1);
        assertTrue(inPendulum(d, bot));
        d.advanceTo(4, Phase.MAIN1);
        CardInstance igk = d.hand("Igknight Cavalier", 1), other = d.hand("Igknight Margrave", 1);
        d.ok(1, new Action.ActivatePendulumScale(igk.uid, PlayerState.PENDULUM_LEFT));
        d.settle();
        d.ok(1, new Action.ActivatePendulumScale(other.uid, PlayerState.PENDULUM_RIGHT));
        d.settle();
        d.deck("Igknight Templar", 1);
        assertFalse(d.canUse(1, igk), "effet annulé dans la Zone Pendule adverse");
    }

    @Test
    void frankenderpPaysThenBottomsOrAddsAndSkipsTheDraw() {
        RealDuel d = duel();
        CardInstance derp = d.hand("Dr. Frankenderp", 0);
        CardInstance top = onDeck(d, "Dark Magician", 0);
        normal(d, 0, derp);
        fire(d, derp);
        d.passAll();
        CardInstance first = d.e.state().player(0).deck().getFirst();
        d.choose(first);
        option(d, 1);
        d.settle();
        assertEquals(7500, d.lp(0));
        assertEquals(ZoneType.HAND, zone(d, first));
        int hand = d.handSize(0);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(hand, d.handSize(0), "Draw Phase sautée");
    }

    @Test
    void grandHornNegatesTheSummonTheyDrawAndTheMainPhaseEnds() {
        RealDuel d = duel();
        CardInstance horn = d.setCard("Grand Horn of Heaven", 0);
        d.monster("Beaver Warrior", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance vy = d.hand("Cyber Dragon", 1);
        int before = d.handSize(1);
        procedure(d, 1, vy);
        d.activate(0, horn);
        resolve(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, vy));
        assertEquals(before, d.handSize(1), "Cyber Dragon part, 1 carte piochée");
        assertNotEquals(Phase.MAIN1, d.e.state().phase());
    }

    // ------------------------------------------------------------------ Extra Deck

    @Test
    void minervaMillsDrawsAndDestroysOnItsFall() {
        RealDuel d = duel();
        CardInstance minerva = d.summonedMonster("Minerva, the Exalted Lightsworn", 0);
        CardInstance mat = d.monster("Beaver Warrior", 0);
        d.e.state().moveCard(mat, ZoneType.OVERLAY, 0, minerva.uid);
        lightsworn(d);
        int hand = d.handSize(0);
        d.activate(0, minerva);
        resolve(d);
        assertEquals(hand + 2, d.handSize(0));

        CardInstance foe = d.setCard("Trap Hole", 1);
        lightsworn(d);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Smashing Ground", 1));
        resolveUntil(d, minerva);
        fire(d, minerva);
        d.passAll();
        option(d, 0);
        d.choose(foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void lancelotAttacksDirectlyDestroysAndMustNegate() {
        RealDuel d = duel();
        CardInstance lance = d.summonedMonster("Number 23: Lancelot, Dark Knight of the Underworld", 0);
        CardInstance mat = d.monster("Beaver Warrior", 0);
        d.e.state().moveCard(mat, ZoneType.OVERLAY, 0, lance.uid);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(lance.uid, Action.DeclareAttack.DIRECT));
        d.passAll();
        d.toTrigger(lance);
        fire(d, lance, foe);
        resolve(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertTrue(d.lp(1) < 8000);

        d.advanceTo(4, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lance), "annulation obligatoire");
        assertEquals(ZoneType.GRAVEYARD, zone(d, mat));
    }

    @Test
    void majesterNeedsPendulumsSearchesAtEndAndSummonsADracoslayerThatIsNoXyzMaterial() {
        var majester = RealDuel.card("Majester Paladin, the Ascending Dracoslayer");
        assertTrue(MaterialRules.xyz(majester, List.of(RealDuel.card("Performage Plushfire"), RealDuel.card("Performage Plushfire"))));
        assertFalse(MaterialRules.xyz(majester, List.of(RealDuel.card("Performapal Secondonkey"), RealDuel.card("Performage Plushfire"))));
        RealDuel d = duel();
        CardInstance m = d.summonedMonster("Majester Paladin, the Ascending Dracoslayer", 0);
        d.e.state().moveCard(d.monster("Beaver Warrior", 0), ZoneType.OVERLAY, 0, m.uid);
        CardInstance slayer = faceUpExtra(d, "Luster Pendulum, the Dracoslayer");
        d.activate(0, m);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, slayer));
    }

    @Test
    void nordenMaterialsReviveAndBanishOnLeave() {
        var norden = RealDuel.card("Elder Entity Norden");
        var warrior = RealDuel.card("Junk Warrior");
        var utopia = RealDuel.card("Number 39: Utopia");
        assertTrue(MaterialRules.fusion(norden, List.of(warrior, utopia)));
        assertFalse(MaterialRules.fusion(norden, List.of(warrior, RealDuel.card("Beaver Warrior"))));
        RealDuel d = duel();
        CardInstance inExtra = extra(d, "Elder Entity Norden", 0);
        CardInstance a = d.monster("Junk Warrior", 0), b = d.monster("Number 39: Utopia", 0);
        CardInstance dead = d.grave("Beaver Warrior", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        d.choose(inExtra);
        d.choose(a, b);
        option(d, 0);
        d.toTrigger(inExtra);
        fire(d, inExtra, dead);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Smashing Ground", 1));
        resolve(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, inExtra));
        assertEquals(ZoneType.BANISHED, zone(d, dead));
    }
}
