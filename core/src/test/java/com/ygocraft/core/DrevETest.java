package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duelist Revolution, lot E : Jurrac. */
class DrevETest {
    private static void end(RealDuel d, CardInstance attacker, CardInstance target) {
        attack(d, attacker, target);
        d.settle();
    }

    @Test
    void protopsGainsPerOpponentMonster() {
        RealDuel d = new RealDuel();
        CardInstance p = d.monster("Jurrac Protops", 0);
        assertEquals(1700, d.atk(p));
        d.monster("Beaver Warrior", 1);
        d.monster("Gemini Elf", 1, DOWN);
        d.monster("Beaver Warrior", 0);
        assertEquals(1900, d.atk(p));
    }

    @Test
    void veloRecruitsOnlyWhenItFoughtInAttackPosition() {
        RealDuel d = new RealDuel();
        CardInstance velo = d.monster("Jurrac Velo", 0), skull = d.monster("Summoned Skull", 1);
        CardInstance velphito = d.deck("Jurrac Tyrannus", 0), guaiba = d.deck("Jurrac Guaiba", 0);
        d.toBattle(2);
        attack(d, skull, velo);
        fire(d, velo);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, guaiba));
        assertEquals(ZoneType.DECK, zone(d, velphito), "2500 ATK : trop fort");
    }

    @Test
    void veloInDefenseDoesNotRecruit() {
        RealDuel d = new RealDuel();
        CardInstance velo = d.monster("Jurrac Velo", 0, DEF), skull = d.monster("Summoned Skull", 1);
        d.deck("Jurrac Guaiba", 0);
        d.toBattle(2);
        end(d, skull, velo);
        assertEquals(ZoneType.GRAVEYARD, zone(d, velo));
        assertNull(d.onField(0, "Jurrac Guaiba"));
    }

    @Test
    void monolophAttacksEveryMonsterOnce() {
        RealDuel d = new RealDuel();
        CardInstance m = d.monster("Jurrac Monoloph", 0);
        CardInstance a = d.monster("Baby Dragon", 1), b = d.monster("Kuriboh", 1);
        d.toBattle(3);
        end(d, m, a);
        assertFalse(d.submit(0, new Action.DeclareAttack(m.uid, a.uid)).accepted());
        end(d, m, b);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void tyrannusTributesADinosaurAndGrowsOnKill() {
        RealDuel d = turn(3);
        CardInstance t = d.monster("Jurrac Tyrannus", 0);
        d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, t), "aucun autre Dinosaure");
        CardInstance food = d.monster("Jurrac Velo", 0), foe = d.monster("Gemini Elf", 1);
        d.activate(0, t);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        assertEquals(3000, d.atk(t));
        d.toBattle(3);
        end(d, t, foe);
        assertEquals(3300, d.atk(t));
    }

    @Test
    void giganotoBoostsJurracPerJurracInGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance g = d.monster("Jurrac Giganoto", 0), velo = d.monster("Jurrac Velo", 0), other = d.monster("Beaver Warrior", 0),
                theirs = d.monster("Jurrac Velo", 1);
        d.grave("Jurrac Guaiba", 0);
        d.grave("Jurrac Guaiba", 0);
        d.grave("Jurrac Guaiba", 1);
        assertEquals(2500, d.atk(g));
        assertEquals(2100, d.atk(velo));
        assertEquals(1200, d.atk(other));
        assertEquals(1700, d.atk(theirs));
    }

    @Test
    void pteraBouncesItsAttackerAndGainsDef() {
        RealDuel d = new RealDuel();
        CardInstance p = d.monster("Jurrac Ptera", 0, DEF), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, skull, p);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, skull));
        assertEquals(ZoneType.GRAVEYARD, zone(d, p), "détruit au combat malgré le retour");
    }

    @Test
    void pteraSurvivingKeepsTheDefGain() {
        RealDuel d = new RealDuel();
        CardInstance p = d.monster("Jurrac Ptera", 0, DEF), elf = d.monster("Baby Dragon", 1);
        d.toBattle(2);
        attack(d, elf, p);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, elf));
        assertEquals(1800, d.e.viewFor(0) == null ? 0 : d.e.effectiveDef(now(d, p)));
    }

    @Test
    void iguanonReturnsASetCardAfterAKill() {
        RealDuel d = new RealDuel();
        CardInstance i = d.monster("Jurrac Iguanon", 0), foe = d.monster("Baby Dragon", 1), set = d.setCard("Trap Hole", 1);
        d.setCard("Trap Hole", 0);
        d.toBattle(3);
        attack(d, i, foe);
        fire(d, i, set);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, set));
    }

    @Test
    void brachisNeedsAnotherJurrac() {
        RealDuel d = new RealDuel();
        CardInstance b = d.monster("Jurrac Brachis", 0), velo = d.monster("Jurrac Velo", 1), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        end(d, skull, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b), "le Jurrac adverse suffit");
        d = new RealDuel();
        b = d.monster("Jurrac Brachis", 0);
        skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        end(d, skull, b);
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void spinosGivesTheOpponentAToken() {
        RealDuel d = new RealDuel();
        CardInstance s = d.monster("Jurrac Spinos", 0), foe = d.monster("Baby Dragon", 1);
        d.toBattle(3);
        end(d, s, foe);
        CardInstance token = d.onField(1, "Spinos Token");
        assertNotNull(token);
        assertEquals(300, d.atk(token));
        assertTrue(token.position().isAttack());
    }

    @Test
    void velphitoTakesTheMaterialsAtkAndBitesFaceDown() {
        RealDuel d = turn(3);
        CardInstance tuner = d.monster("Turbo Synchron", 0), velo = d.monster("Jurrac Velo", 0), v = extra(d, "Jurrac Velphito", 0);
        SynchroTest.synchro(d, v, tuner, velo);
        d.settle();
        assertEquals(1800, d.atk(v));
        assertEquals(1800, d.e.effectiveDef(now(d, v)));
    }

    @Test
    void velphitoDestroysAFaceDownDefenderWithoutFlippingIt() {
        RealDuel d = new RealDuel();
        CardInstance v = d.monster("Jurrac Velphito", 0), bug = d.monster("Man-Eater Bug", 1, DOWN);
        d.toBattle(3);
        attack(d, v, bug);
        fire(d, v);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bug));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v), "Man-Eater Bug n'a pas été retourné");
    }

    @Test
    void titanoCannotBeSpecialSummonedNorTargetedAndRages() {
        RealDuel d = turn(3);
        CardInstance t = d.monster("Jurrac Titano", 0);
        d.grave("Jurrac Titano", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn), "seul au Cimetière, non Invocable Spécialement");
        d.grave("Jurrac Tyrannus", 0);
        assertFalse(d.canUse(0, t), "rien à bannir de 1700 ATK ou moins");
        CardInstance food = d.grave("Jurrac Velo", 0);
        d.activate(0, t);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, food));
        assertEquals(4000, d.atk(t));
        assertFalse(d.canUse(0, t), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3000, d.atk(t));
    }

    @Test
    void titanoIsNotATargetForMonsterEffects() {
        RealDuel d = new RealDuel();
        d.monster("Jurrac Titano", 1);
                CardInstance bug = d.monster("Man-Eater Bug", 0, DOWN);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(bug.uid));
        d.toTrigger(bug);
        var t = (com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(d.onField(1, "Jurrac Titano").uid));
    }

    @Test
    void guaibaRecruitsAMonsterThatCannotAttack() {
        RealDuel d = new RealDuel();
        CardInstance g = d.monster("Jurrac Guaiba", 0), foe = d.monster("Baby Dragon", 1);
        CardInstance velo = d.deck("Jurrac Velo", 0);
        d.toBattle(3);
        attack(d, g, foe);
        fire(d, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, velo));
        assertFalse(d.submit(0, new Action.DeclareAttack(velo.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void staurikoLeavesTwoTokensOnlyTributableForJurrac() {
        RealDuel d = new RealDuel();
        CardInstance s = d.monster("Jurrac Stauriko", 0), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        end(d, skull, s);
        List<CardInstance> tokens = d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Jurrac Token"));
        assertEquals(2, tokens.size());
        assertFalse(tokens.getFirst().position().isAttack());
        d.advanceTo(3, Phase.MAIN1);
        CardInstance elf = d.hand("Jurrac Spinos", 0), bls = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(bls.uid, List.of(tokens.getFirst().uid))).accepted());
        normal(d, 0, elf, tokens.get(0), tokens.get(1));
    }

    @Test
    void titanoIsNotATargetForTraps() {
        RealDuel d = turn(2);
        CardInstance titano = d.monster("Jurrac Titano", 1), other = d.monster("Baby Dragon", 1);
        CardInstance trap = d.setCard("Compulsory Evacuation Device", 0);
        d.untilOffered(0, trap);
        var targets = d.offer(0, trap).orElseThrow().targetCandidates();
        assertTrue(targets.contains(other.uid));
        assertFalse(targets.contains(titano.uid));
    }

    @Test
    void botsPlayLotECardsWithoutBreaking() {
        String[] main = {"Jurrac Protops", "Jurrac Velo", "Jurrac Monoloph", "Jurrac Tyrannus", "Jurrac Ptera", "Jurrac Iguanon", "Jurrac Brachis",
                "Jurrac Spinos", "Jurrac Guaiba", "Jurrac Stauriko", "Jurrac Titano", "Scrap Chimera", "Scrap Goblin", "Scrap Beast",
                "Scrap Hunter", "Scrap Golem", "Scrapyard", "Scrapstorm", "Scrap Sheen", "Scrap Rage", "Guts of Steel", "Golem Dragon",
                "Polymerization", "Junk Synchron", "Turbo Synchron", "Dark Hole", "Monster Reborn", "Trap Hole", "Mystical Space Typhoon"};
        String[] extra = {"Jurrac Giganoto", "Jurrac Velphito", "Scrap Archfiend", "Scrap Dragon", "Dragon Knight Draco-Equiste",
                "Alligator's Sword Dragon", "Shooting Star Dragon", "Red Nova Dragon", "Stardust Dragon", "Red Dragon Archfiend"};
        FocusFuzzTest.run(60, 880_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>(), ex = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(main[rng.nextInt(main.length)]).id());
            for (String name : extra) ex.add(RealDuel.card(name).id());
            return new com.ygocraft.engine.DuelDeck(ids, ex);
        });
    }
}
