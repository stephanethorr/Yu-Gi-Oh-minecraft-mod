package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.GlasHelp.*;
import static org.junit.jupiter.api.Assertions.*;

/** GLAS : HEROs, Six Samurai, Gemini, Alien, autres monstres et la Special Edition. */
class GlasMonsterTest {
    private static CardInstance extra(RealDuel d, String name, int p) {
        return d.e.state().createCard(RealDuel.card(name), p, ZoneType.EXTRA_DECK);
    }

    private static void darkFusion(RealDuel d, String fusion, CardInstance... mats) {
        CardInstance df = d.hand("Dark Fusion", 0);
        d.activate(0, df);
        d.passAll();
        int next = 0;
        for (int i = 0; i < 5 && d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards q; i++) {
            if (q.promptKey().equals("ygocraft.select.fusion_materials"))
                select(d, mats[next++]);
            else d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
        }
        d.settle();
        assertNotNull(d.onField(0, fusion), fusion + " Invoqué par Dark Fusion");
    }

    @Test
    void darkFusionSummonsTheEvilHeroes() {
        RealDuel d = new RealDuel();
        extra(d, "Evil HERO Inferno Wing", 0);
        CardInstance a = d.hand("Elemental HERO Avian", 0), b = d.hand("Elemental HERO Burstinatrix", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance poly = d.hand("Polymerization", 0);
        assertFalse(d.canUse(0, poly), "Polymerization ne peut pas Invoquer un Evil HERO");
        darkFusion(d, "Evil HERO Inferno Wing", a, b);
        CardInstance wing = d.onField(0, "Evil HERO Inferno Wing");
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        int lp = d.lp(1);
        attack(d, 0, wing, foe);
        assertEquals(lp - (2100 - 2500 > 0 ? 2100 - 2500 : 0) - 0 - 0, d.lp(1), "le perdant est le Wing : rien");
    }

    @Test
    void infernoWingBurnsAndPierces() {
        RealDuel d = new RealDuel();
        extra(d, "Evil HERO Inferno Wing", 0);
        CardInstance a = d.hand("Elemental HERO Avian", 0), b = d.hand("Elemental HERO Burstinatrix", 0);
        d.advanceTo(1, Phase.MAIN1);
        darkFusion(d, "Evil HERO Inferno Wing", a, b);
        CardInstance wing = d.onField(0, "Evil HERO Inferno Wing");
        CardInstance foe = d.monster("Chamberlain of the Six Samurai", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        int lp = d.lp(1);
        attack(d, 0, wing, foe);
        assertEquals(lp - 100 - 2000, d.lp(1), "perçant 2100-2000 + DEF");
    }

    @Test
    void lightningGolemAndDarkGaia() {
        RealDuel d = new RealDuel();
        extra(d, "Evil HERO Lightning Golem", 0);
        CardInstance a = d.hand("Elemental HERO Sparkman", 0), b = d.hand("Elemental HERO Clayman", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(1, Phase.MAIN1);
        darkFusion(d, "Evil HERO Lightning Golem", a, b);
        d.activate(0, d.onField(0, "Evil HERO Lightning Golem"), foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));

        RealDuel g = new RealDuel();
        extra(g, "Evil HERO Dark Gaia", 0);
        CardInstance fiend = g.hand("Summoned Skull", 0), rock = g.hand("Giant Soldier of Stone", 0);
        CardInstance wall = g.monster("Chamberlain of the Six Samurai", 1, BattlePosition.FACE_UP_DEFENSE);
        g.advanceTo(1, Phase.MAIN1);
        darkFusion(g, "Evil HERO Dark Gaia", fiend, rock);
        CardInstance gaia = g.onField(0, "Evil HERO Dark Gaia");
        assertEquals(2500 + 1300, g.atk(gaia));
        g.toBattle(3);
        g.ok(0, new Action.DeclareAttack(gaia.uid, wall.uid));
        g.toTrigger(gaia);
        PgdBatchDTest.fire(g, gaia, "shove");
        g.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(g, wall), "passé en Attaque puis détruit");
    }

    @Test
    void maliciousEdgeNeedsOneTributeAgainstMonsters() {
        RealDuel d = new RealDuel();
        CardInstance t = d.monster("Beaver Warrior", 0), edge = d.hand("Evil HERO Malicious Edge", 0);
        CardInstance foe = d.monster("Chamberlain of the Six Samurai", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        summon(d, 0, edge, t);
        d.settle();
        d.toBattle(3);
        int lp = d.lp(1);
        attack(d, 0, edge, foe);
        assertEquals(lp - 600, d.lp(1), "perçant");

        RealDuel alone = new RealDuel();
        CardInstance t2 = alone.monster("Beaver Warrior", 0), edge2 = alone.hand("Evil HERO Malicious Edge", 0);
        alone.advanceTo(3, Phase.MAIN1);
        assertFalse(alone.submit(0, new Action.NormalSummon(edge2.uid, List.of(t2.uid), Action.ANY_ZONE)).accepted());
    }

    @Test
    void infernalGainerGivesASecondAttackAndComesBack() {
        RealDuel d = new RealDuel();
        CardInstance gainer = d.monster("Evil HERO Infernal Gainer", 0), skull = d.monster("Summoned Skull", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, gainer, skull);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, gainer));
        d.toBattle(3);
        attack(d, 0, skull, null);
        int lp = d.lp(1);
        attack(d, 0, skull, null);
        assertEquals(lp - 2500, d.lp(1));
        d.advanceTo(7, Phase.MAIN1);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gainer));
    }

    @Test
    void plasmaViceDiscardsToDestroy() {
        RealDuel d = new RealDuel();
        CardInstance vice = d.monster("Elemental HERO Plasma Vice", 0), foe = d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        int hand = d.handSize(0);
        d.activate(0, vice, foe);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(hand - 1, d.handSize(0));
    }

    @Test
    void chaosNeosContactFusionAndRetreat() {
        RealDuel d = new RealDuel();
        CardInstance neos = d.monster("Elemental HERO Neos", 0), panther = d.monster("Neo-Spacian Dark Panther", 0), moss = d.monster("Neo-Spacian Glow Moss", 0);
        CardInstance chaos = extra(d, "Elemental HERO Chaos Neos", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.ProcedureSummon(chaos.uid, List.of(neos.uid, panther.uid, moss.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance c = d.onField(0, "Elemental HERO Chaos Neos");
        assertNotNull(c);
        assertEquals(ZoneType.DECK, d.where(0, ZoneType.DECK, x -> x.data.name().equals("Elemental HERO Neos")).getFirst().zone());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1, d.where(0, ZoneType.EXTRA_DECK, x -> x.data.name().equals("Elemental HERO Chaos Neos")).size());
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, d.e.state().card(foe.uid).position());
    }

    @Test
    void stealthUnionEquipsAndAttacksEveryMonster() {
        RealDuel d = new RealDuel();
        CardInstance u = d.monster("Super Vehicroid - Stealth Union", 0);
        CardInstance a = d.monster("Chamberlain of the Six Samurai", 1), b = d.monster("Chamberlain of the Six Samurai", 1), eq = d.monster("Gil Garth", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, u, eq);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, eq));
        d.toBattle(3);
        attack(d, 0, u, a);
        attack(d, 0, u, b);
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void raptinusIsFusedFromTwoGeminiAndWakesThem() {
        RealDuel d = new RealDuel();
        extra(d, "Superalloy Beast Raptinus", 0);
        CardInstance a = d.hand("Infinity Dark", 0), b = d.hand("Magical Reflect Slime", 0), poly = d.hand("Polymerization", 0);
        CardInstance knight = d.monster("Ancient Gear Knight", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, poly);
        d.passAll();
        for (int i = 0; i < 5 && d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards q; i++) {
            if (q.promptKey().equals("ygocraft.select.fusion_materials")) select(d, a, b);
            else d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
        }
        d.settle();
        assertNotNull(d.onField(0, "Superalloy Beast Raptinus"));
        assertFalse(d.e.canGeminiSummon(0, d.e.state().card(knight.uid)), "déjà à effets");
    }

    @Test
    void geminiGainEffectsOnASecondNormalSummon() {
        RealDuel d = new RealDuel();
        CardInstance knight = d.monster("Ancient Gear Knight", 0);
        CardInstance trap = d.setCard("No Entry!!", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(knight.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(knight.uid, Action.DeclareAttack.DIRECT));
        assertFalse(d.canUse(1, trap), "aucun Piège pendant l'attaque");

        RealDuel s = new RealDuel();
        CardInstance slime = s.monster("Magical Reflect Slime", 0), foe = s.monster("Blue-Eyes White Dragon", 1);
        s.advanceTo(3, Phase.MAIN1);
        s.ok(0, new Action.NormalSummon(slime.uid, List.of(), Action.ANY_ZONE));
        s.settle();
        s.toBattle(3);
        int lp0 = s.lp(0), lp1 = s.lp(1);
        attack(s, 0, slime, foe);
        assertEquals(lp0, s.lp(0));
        assertEquals(lp1 - 2300, s.lp(1));

        RealDuel i = new RealDuel();
        CardInstance dark = i.monster("Infinity Dark", 0), target = i.monster("Blue-Eyes White Dragon", 1);
        i.advanceTo(3, Phase.MAIN1);
        i.ok(0, new Action.NormalSummon(dark.uid, List.of(), Action.ANY_ZONE));
        i.settle();
        i.toBattle(3);
        i.ok(0, new Action.DeclareAttack(dark.uid, target.uid));
        i.toTrigger(dark);
        PgdBatchDTest.fire(i, dark, "twist", target);
        i.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, i.e.state().card(target.uid).position());
    }

    /** Met 1 Compteur A sur le monstre adverse (Alien Grey retourné au tour 3). */
    static void markWithGrey(RealDuel d, CardInstance foe) {
        CardInstance grey = d.monster("Alien Grey", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(grey.uid));
        d.settle();
        assertEquals(1, counter(d, foe, EffectContext.A_COUNTER));
    }

    @Test
    void alienHypnoStealsACounterMonsterAndErodesIt() {
        RealDuel d = new RealDuel();
        CardInstance hypno = d.monster("Alien Hypno", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        markWithGrey(d, foe);
        d.ok(0, new Action.NormalSummon(hypno.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        d.activate(0, hypno, "hypnosis", foe);
        d.settle();
        assertEquals(0, d.e.state().card(foe.uid).controller());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "plus de Compteur : détruit");
    }

    @Test
    void alienTelepathSpendsACounterAndTheIncubatorKeepsIt() {
        RealDuel d = new RealDuel();
        CardInstance tel = d.monster("Alien Telepath", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance trap = d.setCard("No Entry!!", 1), inc = d.setCard("\"A\" Cell Incubator", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, tel), "aucun Compteur A");
        markWithGrey(d, foe);
        d.activate(0, inc);
        d.settle();
        d.activate(0, tel, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(1, counter(d, inc, EffectContext.A_COUNTER));
    }

    @Test
    void enishiAndSpiritOfTheSixSamurai() {
        RealDuel d = new RealDuel();
        CardInstance enishi = d.hand("Enishi, Shien's Chancellor", 0);
        CardInstance g1 = d.grave("The Six Samurai - Zanji", 0), g2 = d.grave("The Six Samurai - Yariza", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.ProcedureSummon(enishi.uid, List.of(g1.uid, g2.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, g1));
        d.activate(0, d.onField(0, "Enishi, Shien's Chancellor"), foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));

        RealDuel s = new RealDuel();
        CardInstance spirit = s.monster("Spirit of the Six Samurai", 0), z = s.monster("The Six Samurai - Zanji", 0);
        CardInstance victim = s.monster("Chamberlain of the Six Samurai", 1);
        s.advanceTo(3, Phase.MAIN1);
        s.activate(0, spirit, z);
        s.settle();
        assertEquals(2300, s.atk(z));
        s.toBattle(3);
        int hand = s.handSize(0);
        attack(s, 0, z, victim);
        assertEquals(hand + 1, s.handSize(0));
    }

    @Test
    void truckroidLoadsItsVictim() {
        RealDuel d = new RealDuel();
        CardInstance truck = d.monster("Truckroid", 0), victim = d.monster("Chamberlain of the Six Samurai", 1);
        d.toBattle(3);
        attack(d, 0, truck, victim);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, victim));
        assertEquals(1200, d.atk(truck));
    }

    @Test
    void stealthroidAndExpressroid() {
        RealDuel d = new RealDuel();
        CardInstance s = d.monster("Stealthroid", 0);
        d.monster("Truckroid", 0);
        CardInstance set = d.setCard("No Entry!!", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(s.uid, Action.DeclareAttack.DIRECT));
        d.passAll();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));

        RealDuel x = new RealDuel();
        CardInstance e = x.hand("Expressroid", 0), a = x.grave("Truckroid", 0), b = x.grave("Stealthroid", 0);
        x.advanceTo(1, Phase.MAIN1);
        summon(x, 0, e);
        x.toTrigger(e);
        PgdBatchDTest.fire(x, e, "express", a, b);
        x.settle();
        assertEquals(ZoneType.HAND, zone(x, a));
    }

    @Test
    void witchDoctorBurnsOnDeckSummons() {
        RealDuel d = new RealDuel();
        d.monster("Witch Doctor of Sparta", 0);
        CardInstance t = d.monster("Gladiator Beast Laquari", 0), tiger = d.hand("Test Tiger", 0);
        d.deck("Gladiator Beast Hoplomus", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.ProcedureSummon(tiger.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        int lp = d.lp(1);
        d.activate(0, d.e.state().card(tiger.uid), "relay", t);
        d.passAll();
        d.settle();
        assertEquals(lp - 500, d.lp(1));
    }

    @Test
    void goblinBlackOpsAttacksDirectlyThenRests() {
        RealDuel d = new RealDuel();
        CardInstance g = d.monster("Goblin Black Ops", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(g.uid, Action.DeclareAttack.DIRECT));
        d.passAll();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(g.uid).position());
    }

    @Test
    void gamblerAppliesItsCoins() {
        for (int seed = 1; seed <= 12; seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance g = d.monster("Gambler of Legend", 0);
            d.monster("Blue-Eyes White Dragon", 1);
            d.advanceTo(1, Phase.MAIN1);
            int foeHand = d.handSize(1), hand = d.handSize(0);
            d.activate(0, g);
            d.passAll();
            d.settle();
            long heads = d.events(com.ygocraft.engine.event.DuelEvent.CoinTossed.class).stream().filter(com.ygocraft.engine.event.DuelEvent.CoinTossed::heads).count();
            if (heads == 3) assertTrue(d.e.state().player(1).monsters().isEmpty());
            else if (heads == 2) assertEquals(foeHand - 1, d.handSize(1));
            else if (heads == 1) assertEquals(ZoneType.GRAVEYARD, zone(d, g));
            else assertEquals(0, d.handSize(0), "main de " + hand);
        }
    }

    @Test
    void dragonIceAnswersASpecialSummonAndIsUnique() {
        RealDuel d = new RealDuel();
        CardInstance ice = d.grave("Dragon Ice", 0);
        CardInstance doom = d.hand("Silent Doom", 1), skull = d.grave("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, doom, skull);
        d.passAll();
        d.toTrigger(ice);
        PgdBatchDTest.fire(d, ice, "thaw");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ice));
        assertFalse(d.e.activatable(0).stream().anyMatch(x -> x.uid() == ice.uid));
        CardInstance second = d.hand("Dragon Ice", 0);
        assertFalse(d.canUse(0, second), "un seul « Dragon Ice »");
    }

    @Test
    void tongueTwisterDrawsTwoWhenItLeaves() {
        RealDuel d = new RealDuel();
        CardInstance t = d.monster("Beaver Warrior", 0), twist = d.hand("Tongue Twister", 0);
        d.advanceTo(1, Phase.MAIN1);
        summon(d, 0, twist, t);
        d.settle();
        int hand = d.handSize(0);
        CardInstance taker = d.setCard("Soul Taker", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, taker, twist);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, twist));
        assertEquals(hand + 2, d.handSize(0));
    }

    @Test
    void skreechSendsTwoWaterFromTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance s = d.monster("Skreech", 1), att = d.monster("Blue-Eyes White Dragon", 0);
        d.deck("Cloudian - Smoke Ball", 1);
        d.deck("Cloudian - Ghost Fog", 1);
        d.toBattle(3);
        attack(d, 0, att, s);
        assertEquals(3, d.graveSize(1));
    }

    @Test
    void royalFirestormGuardsRecycle() {
        RealDuel d = new RealDuel();
        CardInstance g = d.hand("Royal Firestorm Guards", 0);
        CardInstance[] pyro = new CardInstance[4];
        for (int i = 0; i < 4; i++) pyro[i] = d.grave("Royal Firestorm Guards", 0);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.handSize(0);
        summon(d, 0, g);
        d.settle();
        assertEquals(0, d.graveSize(0));
        assertEquals(hand - 1 + 2, d.handSize(0));
    }

    @Test
    void necrofaceRecyclesTheBanishedAndMills() {
        RealDuel d = new RealDuel();
        CardInstance n = d.hand("Necroface", 0);
        CardInstance gone = d.grave("Summoned Skull", 0);
        d.e.state().moveCard(gone, ZoneType.BANISHED, 0, -1);
        d.advanceTo(1, Phase.MAIN1);
        summon(d, 0, n);
        d.settle();
        assertEquals(1300, d.atk(n));
    }

    @Test
    void phantomOfChaosBorrowsAnEffectMonster() {
        RealDuel d = new RealDuel();
        CardInstance p = d.monster("Phantom of Chaos", 0), grave = d.grave("Gil Garth", 0), edge = d.grave("Evil HERO Malicious Edge", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, p, edge);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, edge));
        assertEquals(2600, d.atk(p));
        int lp = d.lp(1);
        d.toBattle(3);
        attack(d, 0, p, foe);
        assertEquals(lp, d.lp(1), "l'adversaire ne subit pas de dommages");
    }

    @Test
    void vortexTrooperCyclesAndDraws() {
        RealDuel d = new RealDuel();
        CardInstance v = d.hand("Vortex Trooper", 0);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.handSize(0);
        summon(d, 0, v);
        d.toTrigger(v);
        PgdBatchDTest.fire(d, v, "cycle");
        d.settle();
        assertEquals(hand - 1, d.handSize(0));
        CardInstance att = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        int size = d.handSize(0);
        attack(d, 1, att, d.onField(0, "Vortex Trooper"));
        assertEquals(size + 1, d.handSize(0));
    }
}
