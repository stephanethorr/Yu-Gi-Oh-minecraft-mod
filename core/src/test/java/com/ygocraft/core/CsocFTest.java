package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Crossroads of Chaos, lot F (monstres) et promos Rai-Oh, The Light Ruler, Gandora. */
class CsocFTest {
    private static int deckSize(RealDuel d, int p) { return d.e.state().player(p).deck().size(); }

    @Test
    void raiJinBoostsLightTollsAtEndPhaseAndIsUnique() {
        RealDuel d = turn(3);
        CardInstance jin = d.monster("Rai-Jin", 0), angel = d.monster("Shining Angel", 0);
        d.grave("Shining Angel", 0);
        d.grave("Shining Angel", 0);
        assertEquals(200, d.atk(jin));
        assertEquals(1600, d.atk(angel));
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.SelectCards); i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else if (d.decision() instanceof PendingDecision.PlaceTrigger t) d.ok(0, new Action.Activate(jin.uid, t.trigger().effectKey(), List.of()));
            else d.settleOneForTest();
        }
        pick(d, angel);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, angel));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jin));

        RealDuel e = turn(3);
        e.monster("Rai-Jin", 1);
        CardInstance second = e.hand("Rai-Jin", 0);
        assertFalse(tryNormal(e, 0, second));
    }

    @Test
    void raiMeiSearchesASmallLightWhenKilledInBattle() {
        RealDuel d = turn(3);
        CardInstance mei = d.monster("Rai-Mei", 1), big = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance kuriboh = d.deck("Winged Kuriboh", 1);
        attack(d, big, mei);
        fire(d, mei);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, kuriboh);
        assertNotNull(d.where(1, ZoneType.HAND, c -> c.data.name().equals("Winged Kuriboh")).stream().findFirst().orElse(null));
    }

    @Test
    void retiariBanishesAnOpponentCardWhenCalledByAGladiatorAndSwapsBack() {
        RealDuel d = turn(3);
        CardInstance laquari = d.monster("Gladiator Beast Laquari", 0), wall = d.monster("Blue-Eyes White Dragon", 1, DEF);
        d.deck("Gladiator Beast Retiari", 0);
        CardInstance dead = d.grave("Sangan", 1);
        attack(d, laquari, wall);
        d.passAll();
        d.ok(0, new Action.NextPhase());
        fire(d, laquari);
        d.passAll();
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
        CardInstance retiari = d.onField(0, "Gladiator Beast Retiari");
        fire(d, retiari);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dead));
    }

    @Test
    void nightsEndSorcererBanishesUpToTwoWhenSpecialSummonedOnly() {
        RealDuel d = turn(3);
        CardInstance sorcerer = d.grave("Night's End Sorcerer", 0), a = d.grave("Sangan", 1), b = d.grave("Kuriboh", 1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, sorcerer);
        d.passAll();
        d.toTrigger(sorcerer);
        fire(d, sorcerer, a, b);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));

        RealDuel e = turn(3);
        CardInstance s2 = e.hand("Night's End Sorcerer", 0);
        e.grave("Sangan", 1);
        normal(e, 0, s2);
        e.settle();
        assertEquals(1, e.graveSize(1));
    }

    @Test
    void tempestMagicianCountsFeedsAndBurns() {
        RealDuel d = turn(3);
        CardInstance tuner = d.monster("Krebons", 0), breaker = d.monster("Breaker the Magical Warrior", 0);
        CardInstance tempest = extra(d, "Tempest Magician", 0);
        procedure(d, 0, tempest, tuner, breaker);
        d.settle();
        CardInstance up = d.onField(0, "Tempest Magician");
        assertNotNull(up);
        CardInstance h1 = d.hand("Sangan", 0), h2 = d.hand("Kuriboh", 0);
        d.activate(0, up, "tempest_feed");
        pick(d, h1, h2);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, h1));
        d.activate(0, up, "tempest_burst");
        d.settle();
        assertEquals(8000 - 1500, d.lp(1));
    }

    @Test
    void puppetMasterPaysAndRevivesTwoFiendsThatCannotAttack() {
        RealDuel d = turn(3);
        CardInstance fodder = d.monster("Sangan", 0), master = d.hand("Puppet Master", 0);
        CardInstance a = d.grave("Summoned Skull", 0), b = d.grave("Gil Garth", 0);
        normal(d, 0, master, fodder);
        fire(d, master, a, b);
        d.settle();
        assertEquals(6000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(now(d, a).uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void machineLordUrAttacksEveryoneWithoutDamage() {
        RealDuel d = turn(3);
        CardInstance ur = d.monster("Machine Lord Ur", 0), x = d.monster("Sangan", 1), y = d.monster("Kuriboh", 1);
        attack(d, ur, x);
        d.settle();
        attack(d, ur, y);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
        assertEquals(8000, d.lp(1));

        RealDuel e = turn(4);                                            // attaqué par plus faible : pas de dommages non plus
        CardInstance u2 = e.monster("Machine Lord Ur", 0), weak = e.monster("Sangan", 1);
        attack(e, weak, u2);
        e.settle();
        assertEquals(8000, e.lp(1));
    }

    @Test
    void mosaicManticoreBringsBackItsTributesNegatedOnTheNextOwnStandby() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Cannon Soldier", 0), b = d.monster("Summoned Skull", 0), m = d.hand("Mosaic Manticore", 0);
        normal(d, 0, m, a, b);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        CardInstance cannon = d.onField(0, "Cannon Soldier");
        assertNotNull(cannon);
        assertFalse(d.canUse(0, cannon), "effets annulés");
        CardInstance skull = d.onField(0, "Summoned Skull");
        assertNotNull(skull);
        d.toBattle(5);
        assertFalse(d.submit(0, new Action.DeclareAttack(skull.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void gokaSummonsDestroysMakesTokensAndFeeds() {
        RealDuel d = turn(3);
        CardInstance turtle = d.monster("UFO Turtle", 0), goka = d.hand("Goka, the Pyre of Malice", 0);
        procedure(d, 0, goka);
        fire(d, now(d, goka), turtle);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, turtle));
        d.advanceTo(5, Phase.MAIN1);
        CardInstance token = d.onField(0, "Fireball Token");
        assertNotNull(token);
        d.activate(0, now(d, goka), "feed");
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, token);
        d.settle();
        assertEquals(2700, d.atk(goka));
    }

    @Test
    void redOgreSendsHandCardsToBounceAsMany() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Sangan", 0), b = d.monster("Kuriboh", 0), ogre = d.hand("Red Ogre", 0);
        CardInstance cost = d.hand("Gil Garth", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        normal(d, 0, ogre, a, b);
        d.toTrigger(ogre);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(ogre.uid, t.trigger().effectKey(), List.of()));
        pick(d, cost);
        pick(d, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertFalse(d.where(1, ZoneType.HAND, c -> c.data.name().equals("Blue-Eyes White Dragon")).isEmpty());
        assertNull(d.onField(1, "Blue-Eyes White Dragon"));
    }

    @Test
    void neosWisemanNeedsNeosAndYubelThenBurnsAndHeals() {
        RealDuel d = turn(3);
        CardInstance neos = d.monster("Elemental HERO Neos", 0), yubel = d.monster("Yubel", 0), wise = d.hand("Neos Wiseman", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(tryNormal(d, 0, wise));
        procedure(d, 0, wise, neos, yubel);
        d.settle();
        assertNotNull(d.onField(0, "Neos Wiseman"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, neos));
        CardInstance foe = d.monster("Sangan", 1);                       // 1000 / 600
        attack(d, now(d, wise), foe);
        d.settle();
        assertEquals(8000 - 2000 - 1000, d.lp(1));
        assertEquals(8600, d.lp(0));
    }

    @Test
    void divineNeosIsFusedFromFiveAndBorrowsTheBanishedEffects() {
        var divine = RealDuel.card("Elemental HERO Divine Neos");
        var neos = RealDuel.card("Elemental HERO Neos");
        var moss = RealDuel.card("Neo-Spacian Glow Moss");
        var avian = RealDuel.card("Elemental HERO Avian");
        assertTrue(MaterialRules.fusion(divine, List.of(neos, moss, avian, avian, avian)));
        assertFalse(MaterialRules.fusion(divine, List.of(neos, moss, avian, avian)));
        assertFalse(MaterialRules.fusion(divine, List.of(neos, avian, avian, avian, avian)), "pas de Néo-Spacien");

        RealDuel d = turn(3);
        extra(d, "Elemental HERO Divine Neos", 0);
        d.hand("Elemental HERO Neos", 0);
        d.hand("Neo-Spacian Glow Moss", 0);
        d.hand("Elemental HERO Avian", 0);
        d.monster("Elemental HERO Sparkman", 0);
        d.monster("Elemental HERO Clayman", 0);
        d.activate(0, d.hand("Polymerization", 0));
        d.settle();
        CardInstance up = d.onField(0, "Elemental HERO Divine Neos");
        assertNotNull(up);
        d.activate(0, up, "absorb");
        d.settle();
        assertEquals(3000, d.atk(up));

        RealDuel e = turn(3);
        CardInstance neos2 = e.monster("Elemental HERO Divine Neos", 0), wall = e.monster("Sangan", 1, DEF);    // DEF 600
        e.grave("Elemental HERO Bladedge", 0);
        e.activate(0, neos2, "absorb");
        e.settle();
        attack(e, neos2, wall);
        e.settle();
        assertEquals(8000 - (3000 - 600), e.lp(1), "perforation acquise");
    }

    @Test
    void raiOhForbidsSearchingAndNegatesAnInherentSummon() {
        RealDuel d = turn(3);
        d.monster("Thunder King Rai-Oh", 1);
        CardInstance rota = d.hand("Reinforcement of the Army", 0);
        d.deck("Gil Garth", 0);
        d.deck("Goblin Attack Force", 0);
        int hand = d.handSize(0);
        if (d.canUse(0, rota)) {
            d.activate(0, rota);
            d.settle();
            assertEquals(hand - 1, d.handSize(0));
        }

        RealDuel e = turn(3);
        CardInstance oh = e.monster("Thunder King Rai-Oh", 1);
        CardInstance turtle = e.monster("UFO Turtle", 0), goka = e.hand("Goka, the Pyre of Malice", 0);
        procedure(e, 0, goka);
        e.untilOffered(1, oh);
        e.activate(1, oh);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, goka));
        assertEquals(ZoneType.GRAVEYARD, zone(e, oh));
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, turtle));
    }

    @Test
    void lightRulerIsSentThreeAndTossesACoin() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Sangan", 0), b = d.monster("Kuriboh", 0), c = d.monster("Gil Garth", 0);
        CardInstance ruler = d.hand("Arcana Force EX - The Light Ruler", 0);
        procedure(d, 0, ruler, a, b, c);
        d.settle();
        assertNotNull(d.onField(0, "Arcana Force EX - The Light Ruler"));
        assertEquals(3, d.graveSize(0));
    }

    @Test
    void lightRulerTailsNegatesAndHeadsRecovers() {
        boolean heads = false, tails = false;
        for (long seed = 1; seed < 30 && !(heads && tails); seed++) {
            RealDuel d = new RealDuel(seed);
            d.advanceTo(3, Phase.MAIN1);
            CardInstance a = d.monster("Sangan", 0), b = d.monster("Kuriboh", 0), c = d.monster("Gil Garth", 0);
            CardInstance ruler = d.hand("Arcana Force EX - The Light Ruler", 0);
            procedure(d, 0, ruler, a, b, c);
            d.settle();
            CardInstance up = d.onField(0, "Arcana Force EX - The Light Ruler");
            CardInstance doomed = d.hand("Tribute to the Doomed", 0);
            d.hand("Summoned Skull", 0);
            d.activate(0, doomed, up);
            d.settle();
            if (d.onField(0, "Arcana Force EX - The Light Ruler") != null) {
                assertEquals(3000, d.atk(up));
                tails = true;
            } else heads = true;
        }
        assertTrue(heads && tails);
    }

    @Test
    void gandoraBanishesEverythingElseAndLeavesAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Sangan", 0), b = d.monster("Kuriboh", 0), g = d.hand("Gandora the Dragon of Destruction", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        normal(d, 0, g, a, b);
        d.settle();
        d.activate(0, g);
        d.settle();
        assertEquals(4000, d.lp(0));
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertEquals(300, d.atk(g));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Rai-Jin", "Rai-Mei", "Gladiator Beast Retiari", "Gladiator Beast Laquari", "Night's End Sorcerer", "Puppet Master",
                "Machine Lord Ur", "Mosaic Manticore", "Goka, the Pyre of Malice", "Red Ogre", "Neos Wiseman", "Elemental HERO Neos", "Yubel",
                "Thunder King Rai-Oh", "Arcana Force EX - The Light Ruler", "Gandora the Dragon of Destruction", "Breaker the Magical Warrior",
                "Krebons", "Neo-Spacian Glow Moss", "Elemental HERO Avian", "UFO Turtle", "Shining Angel", "Sangan", "Monster Reborn",
                "Polymerization", "Mystical Space Typhoon", "Trap Hole", "Dark Hole", "Reinforcement of the Army"};
        List<Long> extra = List.of(RealDuel.card("Tempest Magician").id(), RealDuel.card("Elemental HERO Divine Neos").id());
        FocusFuzzTest.run(120, 909_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new DuelDeck(ids, extra);
        });
    }
}
