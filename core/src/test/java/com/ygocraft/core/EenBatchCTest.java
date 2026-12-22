package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.EenBatchATest.*;
import static com.ygocraft.core.LodBatchBTest.flipUp;
import static com.ygocraft.core.LodBatchBTest.question;
import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.RdsBatchETest.toQuestion;
import static org.junit.jupiter.api.Assertions.*;

/** EEN, lot C : règles propres (Wildheart, Familiar-Possessed, Dark Deal…) et monstres d'Extra Deck. */
class EenBatchCTest {

    private static void pick(RealDuel d, CardInstance... cards) {
        toQuestion(d);
        d.ok(question(d).player(), new Action.Select(Arrays.stream(cards).map(c -> c.uid).toList()));
    }

    private static CardInstance extra(RealDuel d, String name) { return d.e.state().createCard(RealDuel.card(name), 0, ZoneType.EXTRA_DECK); }

    /** Monstre d'Extra Deck déjà Invoqué correctement, posé sur le Terrain du joueur 0. */
    private static CardInstance fusion(RealDuel d, String name) { return d.monster(name, 0); }

    @Test
    void wildheartIgnoresTraps() {
        RealDuel d = new RealDuel();
        CardInstance wild = d.monster("Elemental HERO Wildheart", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance mirror = d.setCard("Mirror Force", 1);
        d.toBattle(3);
        attack(d, 0, wild, null);
        d.untilOffered(1, mirror);
        d.activate(1, mirror);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wild));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
        assertEquals(8000 - 1500, d.lp(1), "l'attaque continue");

        RealDuel drain = main1();
        CardInstance w2 = drain.monster("Elemental HERO Wildheart", 0);
        flipUp(drain, 0, "Skill Drain");
        CardInstance force = drain.setCard("Reckless Greed", 0);
        assertTrue(drain.canUse(0, force));
        CardInstance hole = drain.setCard("Raigeki Break", 0);
        drain.activate(0, hole, w2);
        toQuestion(drain);
        if (drain.decision() instanceof PendingDecision.SelectCards q) drain.ok(q.player(), new Action.Select(q.candidates().subList(0, 1)));
        drain.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(drain, w2), "Skill Drain (un Piège) ne l'annule pas");
    }

    @Test
    void infernalIncineratorBurnsTheHandAndAStrongMonster() {
        RealDuel d = main1();
        CardInstance inc = d.hand("Infernal Incinerator", 0), weak = d.monster("Beaver Warrior", 0), gaia = d.monster("Gaia The Fierce Knight", 0);
        d.monster("Beaver Warrior", 1);
        assertFalse(d.submit(0, new Action.NormalSummon(inc.uid, List.of(weak.uid))).accepted(), "moins de 2000 ATK");
        d.ok(0, new Action.NormalSummon(inc.uid, List.of(gaia.uid)));
        d.settle();
        assertEquals(0, d.handSize(0));
        assertEquals(2800 + 200 - 500, d.atk(inc));

        RealDuel empty = main1();
        emptyHand(empty, 0);
        CardInstance i2 = empty.hand("Infernal Incinerator", 0), g2 = empty.monster("Gaia The Fierce Knight", 0);
        assertFalse(empty.submit(0, new Action.NormalSummon(i2.uid, List.of(g2.uid))).accepted(), "rien à défausser");
    }

    @Test
    void familiarsComeFromTheHandOrTheDeckAndPierce() {
        for (String[] f : new String[][]{{"Aussa", "Aussa the Earth Charmer", "Beaver Warrior"}, {"Eria", "Eria the Water Charmer", "Hydrogeddon"},
                {"Hiita", "Hiita the Fire Charmer", "Flame Manipulator"}, {"Wynn", "Wynn the Wind Charmer", "Elemental HERO Avian"}})
            for (boolean fromDeck : new boolean[]{true, false}) {
                RealDuel d = new RealDuel();
                CardInstance charmer = d.monster(f[1], 0), other = d.monster(f[2].equals("Hydrogeddon") ? "Water Dragon" : f[2], 0);
                String name = "Familiar-Possessed - " + f[0];
                CardInstance card = fromDeck ? d.deck(name, 0) : d.hand(name, 0);
                CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);          // 1500
                d.advanceTo(3, Phase.MAIN1);
                d.ok(0, new Action.ProcedureSummon(fromDeck ? Action.ProcedureSummon.FROM_DECK : card.uid, List.of(), Action.ANY_ZONE));
                if (fromDeck) pick(d, card);
                assertFalse(d.submit(0, new Action.Select(List.of(charmer.uid))).accepted(), "il faut 2 monstres");
                pick(d, charmer, other);
                d.settle();
                CardInstance poss = d.onField(0, name);
                assertEquals(ZoneType.GRAVEYARD, zone(d, charmer));
                assertEquals(ZoneType.GRAVEYARD, zone(d, other));
                if (poss.position() != BattlePosition.FACE_UP_ATTACK) poss.setPosition(BattlePosition.FACE_UP_ATTACK);
                d.toBattle(3);
                battle(d, 0, poss, wall);
                assertEquals(8000 - 350, d.lp(1), name + " : 1850 perçant contre 1500");
            }
    }

    @Test
    void familiarNormalSummonedDoesNotPierceAndTheChoiceCanBeDropped() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance aussa = d.hand("Familiar-Possessed - Aussa", 0), charmer = d.monster("Aussa the Earth Charmer", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(aussa.uid, List.of(), Action.ANY_ZONE)).accepted(), "un seul monstre");
        CardInstance beaver = d.monster("Beaver Warrior", 0), wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.ok(0, new Action.ProcedureSummon(aussa.uid, List.of(), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of()));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, charmer));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
        d.ok(0, new Action.NormalSummon(aussa.uid, List.of()));
        d.settle();
        d.toBattle(3);
        battle(d, 0, aussa, wall);
        assertEquals(8000, d.lp(1));
    }

    @Test
    void featherShotGivesAvianOneAttackPerMonster() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance avian = d.monster("Elemental HERO Avian", 0), ally = d.monster("Beaver Warrior", 0);
        CardInstance a = d.monster("Queen's Knight", 1, BattlePosition.FACE_UP_DEFENSE), b = d.monster("Queen's Knight", 1, BattlePosition.FACE_UP_DEFENSE);
        d.activate(0, d.hand("Feather Shot", 0), avian);
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(ally.uid, a.uid)).accepted());
        battle(d, 0, avian, a);
        battle(d, 0, avian, b);
        assertFalse(d.submit(0, new Action.DeclareAttack(avian.uid, a.uid)).accepted(), "2 monstres = 2 attaques");
    }

    @Test
    void darkDealTurnsTheSpellIntoARandomDiscard() {
        RealDuel d = main1();
        CardInstance deal = d.setCard("Dark Deal", 1), pot = d.hand("Pot of Greed", 0);
        int mine = d.handSize(0), theirs = d.handSize(1);
        d.activate(0, pot);
        d.untilOffered(1, deal);
        d.activate(1, deal);
        d.settle();
        assertEquals(7000, d.lp(1));
        assertEquals(mine - 1, d.handSize(0), "aucune pioche");
        assertEquals(theirs - 1, d.handSize(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
    }

    @Test
    void nonFusionAreaStopsPolymerizationButNotContactFusion() {
        RealDuel d = main1();
        extra(d, "Elemental HERO Flame Wingman");
        CardInstance vw = extra(d, "VW-Tiger Catapult");
        d.hand("Elemental HERO Avian", 0);
        d.hand("Elemental HERO Burstinatrix", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        assertTrue(d.canUse(0, poly));
        flipUp(d, 1 - 1, "Non-Fusion Area");
        assertFalse(d.canUse(0, poly));
        CardInstance v = d.monster("V-Tiger Jet", 0), w = d.monster("W-Wing Catapult", 0);
        d.ok(0, new Action.ProcedureSummon(vw.uid, List.of(v.uid, w.uid), Action.ANY_ZONE));
    }

    @Test
    void vwTigerAcceptsAnEquippedWingAndTurnsAMonster() {
        RealDuel d = main1();
        CardInstance vw = extra(d, "VW-Tiger Catapult"), v = d.monster("V-Tiger Jet", 0), w = d.monster("W-Wing Catapult", 0);
        d.activate(0, w, "union_equip", v);
        d.settle();
        d.ok(0, new Action.ProcedureSummon(vw.uid, List.of(v.uid, w.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance tiger = d.onField(0, "VW-Tiger Catapult");
        assertEquals(ZoneType.BANISHED, zone(d, v));
        assertEquals(ZoneType.BANISHED, zone(d, w));
        CardInstance set = d.monster("Man-Eater Bug", 1, BattlePosition.FACE_DOWN_DEFENSE);
        int hand = d.handSize(0);
        d.activate(0, tiger, "vw_position", set);
        d.settle();
        assertEquals(hand - 1, d.handSize(0));
        assertEquals(BattlePosition.FACE_UP_ATTACK, set.position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tiger), "effet FLIP non activé");
    }

    @Test
    void vwxyzBanishesAndTurnsItsAttackTarget() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance big = extra(d, "VWXYZ-Dragon Catapult Cannon"), vw = fusion(d, "VW-Tiger Catapult"), xyz = fusion(d, "XYZ-Dragon Cannon");
        d.ok(0, new Action.ProcedureSummon(big.uid, List.of(vw.uid, xyz.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance cannon = d.onField(0, "VWXYZ-Dragon Catapult Cannon");
        CardInstance set = d.setCard("Trap Hole", 1), wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.activate(0, cannon, "vwxyz_banish", set);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, set));
        assertFalse(d.canUse(0, cannon), "une fois par tour");
        cannon.setPosition(BattlePosition.FACE_UP_ATTACK);
        d.toBattle(3);
        attack(d, 0, cannon, wall);
        fire(d, cannon, "vwxyz_turn", wall);
        d.settle();
        assertEquals(8000 - 1800, d.lp(1), "3000 contre 1200 en Attaque");
    }

    @Test
    void cyberBladerDependsOnTheNumberOfOpposingMonsters() {
        RealDuel d = new RealDuel();
        CardInstance blader = fusion(d, "Cyber Blader"), gaia = d.monster("Gaia The Fierce Knight", 1);       // 2100 contre 2300
        d.toBattle(2);
        battle(d, 1, gaia, blader);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, blader));
        assertEquals(2100, d.atk(blader));
        d.monster("Beaver Warrior", 1);
        assertEquals(4200, d.atk(blader));
        d.monster("Beaver Warrior", 1);
        assertEquals(2100, d.atk(blader));
        d.advanceTo(4, Phase.MAIN1);
        CardInstance pot = d.hand("Pot of Greed", 1);
        int hand = d.handSize(1);
        d.activate(1, pot);
        d.settle();
        assertEquals(hand - 1, d.handSize(1), "effet annulé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
    }

    @Test
    void cyberBladerRefusesFusionSubstitutes() {
        RealDuel d = main1();
        extra(d, "Cyber Blader");
        d.hand("Etoile Cyber", 0);
        CardInstance king = d.hand("King of the Swamp", 0), poly = d.hand("Polymerization", 0);
        assertFalse(d.canUse(0, poly));
        d.hand("Blade Skater", 0);
        assertTrue(d.canUse(0, poly));
        assertNotNull(king);
    }

    @Test
    void rampartBlasterShootsFromDefenseAtHalfPower() {
        RealDuel d = new RealDuel();
        CardInstance r = d.monster("Elemental HERO Rampart Blaster", 0, BattlePosition.FACE_UP_DEFENSE);      // 2000
        d.toBattle(3);
        battle(d, 0, r, null);
        assertEquals(7000, d.lp(1));
        assertEquals(2000, d.atk(r));

        RealDuel guarded = new RealDuel();
        CardInstance r2 = guarded.monster("Elemental HERO Rampart Blaster", 0, BattlePosition.FACE_UP_DEFENSE), m = guarded.monster("Beaver Warrior", 1);
        guarded.toBattle(3);
        assertFalse(guarded.submit(0, new Action.DeclareAttack(r2.uid, m.uid)).accepted());
    }

    @Test
    void tempestProtectsAMonsterWhileItStays() {
        RealDuel d = main1();
        CardInstance tempest = fusion(d, "Elemental HERO Tempest"), beaver = d.monster("Beaver Warrior", 0), set = d.setCard("Trap Hole", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.ok(0, new Action.Activate(tempest.uid, "tempest", List.of()));
        pick(d, set);
        pick(d, beaver);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        d.toBattle(2);
        battle(d, 1, gaia, beaver);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
        assertEquals(8000 - 1100, d.lp(0));
        d.e.state().moveCard(tempest, ZoneType.GRAVEYARD, 0, -1);
        d.toBattle(4);
        battle(d, 1, gaia, beaver);
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
    }

    @Test
    void wildedgeAttacksEveryone() {
        RealDuel d = new RealDuel();
        CardInstance w = fusion(d, "Elemental HERO Wildedge"), a = d.monster("Beaver Warrior", 1), b = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        battle(d, 0, w, a);
        battle(d, 0, w, b);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void shiningFlareWingmanGrowsAndBurns() {
        RealDuel d = new RealDuel();
        CardInstance s = fusion(d, "Elemental HERO Shining Flare Wingman"), foe = d.monster("Beaver Warrior", 1);
        d.grave("Elemental HERO Avian", 0);
        d.grave("Elemental HERO Sparkman", 0);
        assertEquals(2500 + 600, d.atk(s));
        d.toBattle(3);
        battle(d, 0, s, foe);
        assertEquals(8000 - (3100 - 1200) - 1200, d.lp(1));
    }

    @Test
    void heroFusionsCannotBeRevived() {
        RealDuel d = main1();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        for (String n : List.of("Elemental HERO Rampart Blaster", "Elemental HERO Tempest", "Elemental HERO Wildedge", "Elemental HERO Shining Flare Wingman")) {
            CardInstance f = extra(d, n);
            d.e.state().moveCard(f, ZoneType.GRAVEYARD, 0, -1);
            assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(f.uid)).orElse(false), n);
        }
    }
}
