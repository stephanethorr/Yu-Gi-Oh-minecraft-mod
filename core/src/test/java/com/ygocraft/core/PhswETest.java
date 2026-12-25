package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Photon Shockwave, lot E. */
class PhswETest {
    private static final String COUNTER = com.ygocraft.cards.crv.CrvScriptsE.COUNTER;

    /** Invoque {@code name} par l'effet de Flip d'Evoltile Westlo (attaqué par le joueur 1 au tour 2). */
    private static CardInstance hatch(RealDuel d, String name) {
        CardInstance westlo = d.monster("Evoltile Westlo", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance saur = d.deck(name, 0);
        attack(d, d.monster("Beaver Warrior", 1), westlo);
        d.passAll();
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.SelectCards; i++) {
            var s = (PendingDecision.SelectCards) d.decision();
            d.ok(s.player(), new Action.Select(java.util.List.of(s.candidates().contains(saur.uid) ? saur.uid : s.candidates().get(0))));
        }
        return saur;
    }

    @Test
    void sharkStickersDropsInWhenASeaMonsterArrives() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance stickers = d.hand("Shark Stickers", 0), fish = d.hand("Great White", 0);
        normal(d, 0, fish);
        fire(d, stickers);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, stickers));
    }

    @Test
    void gephyroBringsBackASaurWhenItDiesInBattle() {
        RealDuel d = turn(2);
        CardInstance gephyro = d.monster("Evoltile Gephyro", 0), saur = d.grave("Evolsaur Diplo", 0);
        attack(d, d.monster("Beaver Warrior", 1), gephyro);
        fire(d, gephyro, saur);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, saur));
    }

    @Test
    void odontoSummonsASaurFromHandWhoIsNotEvolvedByNormalSummon() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance odonto = d.hand("Evoltile Odonto", 0), pelta = d.hand("Evolsaur Pelta", 0);
        CardInstance tile = d.deck("Evoltile Gephyro", 0);
        normal(d, 0, odonto);
        fire(d, odonto);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pelta));
        assertEquals(2500, d.e.effectiveDef(now(d, pelta)), "+500 DEF");
        assertEquals(ZoneType.DECK, zone(d, tile));
    }

    @Test
    void westloSummonsFromDeckAndCeratoGrows() {
        RealDuel d = turn(2);
        CardInstance cerato = hatch(d, "Evolsaur Cerato");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cerato));
        assertEquals(2100, d.atk(now(d, cerato)));
    }

    @Test
    void ceratoSearchesAfterKillingWhenEvolved() {
        RealDuel d = turn(2);
        CardInstance cerato = hatch(d, "Evolsaur Cerato");
        d.settle();
        CardInstance weak = d.monster("Mad Lobster", 1), tile = d.deck("Evoltile Gephyro", 0);
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        attack(d, now(d, cerato), weak);
        fire(d, now(d, cerato));
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, tile);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, tile));
    }

    @Test
    void vulcanoRevivesASaurWhichCannotAttack() {
        RealDuel d = turn(2);
        CardInstance other = d.grave("Evolsaur Diplo", 0);
        CardInstance vulcano = hatch(d, "Evolsaur Vulcano");
        fire(d, now(d, vulcano), other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(now(d, other).uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void diploStompsASpellTrap() {
        RealDuel d = turn(2);
        CardInstance set = d.setCard("Mirror Force", 1);
        CardInstance diplo = hatch(d, "Evolsaur Diplo");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, diplo));
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
    }

    @Test
    void peltaSearchesWhenDestroyedByBattleAfterEvolving() {
        RealDuel d = turn(2);
        CardInstance pelta = hatch(d, "Evolsaur Pelta");
        d.settle();
        CardInstance big = d.monster("Gaia The Fierce Knight", 1), tile = d.deck("Evoltile Gephyro", 0);
        d.advanceTo(4, com.ygocraft.engine.phase.Phase.MAIN1);
        now(d, pelta).setPosition(BattlePosition.FACE_UP_ATTACK);
        attack(d, big, now(d, pelta));
        fire(d, now(d, pelta));
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, tile);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, tile));
    }

    @Test
    void evoKarmaSilencesTheOpponentAfterAnEvoltileSummon() {
        for (boolean karma : new boolean[]{false, true}) {
            RealDuel d = turn(1);
            emptyHand(d, 0);
            if (karma) field(d, "Evo-Karma", 0);
            CardInstance dust = d.setCard("Dust Tornado", 1);
            d.setCard("Mirror Force", 0);
            CardInstance odonto = d.hand("Evoltile Odonto", 0), pelta = d.hand("Evolsaur Pelta", 0);
            normal(d, 0, odonto);
            fire(d, odonto);
            for (int i = 0; i < 10 && zone(d, pelta) != ZoneType.MONSTER_ZONE; i++) d.settleOneForTest();
            assertEquals(karma, d.offer(1, dust).isEmpty(), "Karma=" + karma);
        }
    }

    @Test
    void evoMiracleProtectsAnEvolvedMonsterOnly() {
        RealDuel d = turn(2);
        CardInstance saur = hatch(d, "Evolsaur Diplo");
        d.settle();
        CardInstance miracle = d.setCard("Evo-Miracle", 0), plain = d.monster("Beaver Warrior", 0);
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        assertFalse(d.offer(0, miracle).orElseThrow().targetCandidates().contains(plain.uid));
        d.activate(0, miracle, now(d, saur));
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, saur));
        assertEquals(ZoneType.GRAVEYARD, zone(d, plain));
    }

    @Test
    void fishRainAfterABanishedFish() {
        RealDuel d = turn(1);
        CardInstance rain = d.setCard("Fish Rain", 0), fish = d.monster("Great White", 0);
        CardInstance kicks = d.hand("Fish and Kicks", 0);
        for (int i = 0; i < 3; i++) d.banished("Mad Lobster", 0);
        CardInstance small = d.hand("Mad Lobster", 0);
        d.activate(0, kicks, fish);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, fish));
        d.activate(0, rain);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
    }

    @Test
    void evolutionaryBridgeMovesTheAttack() {
        RealDuel d = turn(2);
        CardInstance bridge = d.setCard("Evolutionary Bridge", 0), mine = d.monster("Beaver Warrior", 0);
        CardInstance westlo = d.grave("Evoltile Westlo", 0);
        attack(d, d.monster("Gaia The Fierce Knight", 1), mine);
        d.windowFor(0);
        d.activate(0, bridge, westlo);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, westlo), "attaqué à la place et détruit");
    }

    @Test
    void laggiaNegatesASummonAndACard() {
        RealDuel d = turn(1);
        CardInstance x = extra(d, "Evolzar Laggia", 0);
        procedure(d, 0, x, d.monster("Evolsaur Diplo", 0), d.monster("Evolsaur Cerato", 0));
        d.settle();
        assertEquals(2, now(d, x).overlayUnits().size());
        d.endTurn();
        CardInstance bw = d.hand("Beaver Warrior", 1);
        normal(d, 1, bw);
        d.windowFor(0);
        d.activate(0, now(d, x));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bw));
        assertEquals(0, now(d, x).overlayUnits().size());
    }

    @Test
    void dolkkaNegatesAMonsterEffect() {
        RealDuel d = turn(1);
        CardInstance x = extra(d, "Evolzar Dolkka", 0);
        procedure(d, 0, x, d.monster("Evolsaur Diplo", 0), d.monster("Evolsaur Cerato", 0));
        d.settle();
        d.endTurn();
        CardInstance kraken = d.monster("Skull Kraken", 1);
        d.activate(1, kraken);
        d.windowFor(0);
        d.activate(0, now(d, x));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, kraken));
    }

    @Test
    void rodenutCollectsNutsAndThrowsOne() {
        RealDuel d = turn(2);
        CardInstance nut = d.monster("Rodenut", 0), foe = d.monster("Beaver Warrior", 1);
        CardInstance reborn = d.hand("Monster Reborn", 1), dead = d.grave("Mad Lobster", 1);
        d.activate(1, reborn, dead);
        d.settle();
        assertEquals(1, d.e.viewFor(0).markersOf(nut.uid).stream().filter(m -> m.key().equals(COUNTER)).mapToInt(m -> m.value()).sum());
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        d.activate(0, now(d, nut), foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(0, d.e.viewFor(0).markersOf(nut.uid).stream().filter(m -> m.key().equals(COUNTER)).mapToInt(m -> m.value()).sum());
    }

    @Test
    void lumenizeGivesTheAttackToALightMonster() {
        RealDuel d = turn(2);
        CardInstance lumen = d.setCard("Lumenize", 0), light = d.monster("Shining Abyss", 0);
        CardInstance attacker = d.monster("Beaver Warrior", 1);
        int before = d.atk(light);
        attack(d, attacker, light);
        d.windowFor(0);
        d.activate(0, lumen, attacker);
        d.settle();
        assertEquals(before + 1200, d.atk(now(d, light)));
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(before + 1200, d.atk(now(d, light)), "jusqu'à votre prochaine End Phase");
    }

    @Test
    void dBoyzArriveAndHurt() {
        RealDuel d = turn(2);
        CardInstance boy = d.monster("D-Boyz", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance a = d.deck("D-Boyz", 0), b = d.deck("D-Boyz", 0);
        attack(d, d.monster("Beaver Warrior", 1), boy);
        fire(d, boy);
        d.passAll();
        pick(d, a, b);
        d.settle();
        assertEquals(6000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
    }

    @Test
    void damageDietHalvesBattleDamageThenEffectDamageFromGrave() {
        RealDuel d = turn(2);
        CardInstance diet = d.setCard("Damage Diet", 0);
        CardInstance attacker = d.monster("Beaver Warrior", 1);
        attack(d, attacker, null);
        d.windowFor(0);
        d.activate(0, diet);
        d.settle();
        assertEquals(7400, d.lp(0));
        d.advanceTo(4, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance fire = d.hand("Hinotama", 1);
        d.activate(1, fire);
        d.windowFor(0);
        d.activate(0, now(d, diet));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, diet));
        assertEquals(7400 - 250, d.lp(0));
    }

    @Test
    void murmurFlipsAndMayBounceFields() {
        RealDuel d = turn(1);
        CardInstance foe = d.monster("Beaver Warrior", 1), field = field(d, "Umiiruka", 1);
        d.activate(0, d.hand("Murmur of the Forest", 0), foe);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, foe).position());
        assertEquals(ZoneType.HAND, zone(d, field));
    }

    @Test
    void stingingSwordsmanBouncesFaceUpBackrow() {
        RealDuel d = turn(3);
        CardInstance sword = d.monster("Stinging Swordsman", 0), face = field(d, "Messenger of Peace", 1), set = d.setCard("Trap Hole", 1);
        attack(d, sword, null);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, face));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, set));
    }

    @Test
    void suitonBanishesFromTheOpponentGrave() {
        RealDuel d = turn(1);
        CardInstance suiton = field(d, "Sealing Ceremony of Suiton", 0);
        CardInstance water = d.hand("Mad Lobster", 0), target = d.grave("Pot of Greed", 1);
        d.activate(0, suiton, target);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, water);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, target));
        assertEquals(ZoneType.GRAVEYARD, zone(d, water));
    }

    @Test
    void needleSunfishWeakensWhenSent() {
        RealDuel d = turn(1);
        CardInstance fish = d.monster("Needle Sunfish", 0), foe = d.monster("Beaver Warrior", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        CardInstance other = d.monster("Gaia The Fierce Knight", 1);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fish));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void needleSunfishLowersAtkWhenDiscardedByBattle() {
        RealDuel d = turn(2);
        CardInstance fish = d.monster("Needle Sunfish", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        attack(d, foe, fish);
        d.settle();
        assertEquals(2300 - 500, d.atk(now(d, foe)));
    }

    @Test
    void darkSmogDiscardsAFiendToBanish() {
        RealDuel d = turn(1);
        CardInstance smog = field(d, "Dark Smog", 0), target = d.grave("Beaver Warrior", 1);
        assertFalse(d.canUse(0, smog));
        CardInstance fiend = d.hand("Ancient Brain", 0);
        d.activate(0, smog, target);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, target));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fiend));
    }

    @Test
    void mirrorMailCopiesTheAttackerAtk() {
        RealDuel d = turn(2);
        CardInstance mail = d.setCard("Mirror Mail", 0), mine = d.monster("Mad Lobster", 0);
        CardInstance foe = d.monster("Gaia The Fierce Knight", 1);
        attack(d, foe, mine);
        d.windowFor(0);
        d.activate(0, mail);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine), "2300 contre 2300 : les deux sont détruits");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void egoBoostLastsUntilTheEndOfTheBattlePhase() {
        RealDuel d = turn(2);
        CardInstance boost = d.setCard("Ego Boost", 0), mine = d.monster("Mad Lobster", 0);
        CardInstance foe = d.monster("Gaia The Fierce Knight", 1);
        attack(d, foe, mine);
        d.windowFor(0);
        d.activate(0, boost, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "2700 contre 2300");
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(1700, d.atk(now(d, mine)));
    }

    @Test
    void darklightWipesWhatArrivedThisTurn() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Darklight", 0), old = d.monster("Beaver Warrior", 1), dark = d.monster("Summoned Skull", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0), dead = d.grave("Mad Lobster", 1);
        assertFalse(d.canUse(0, trap));
        d.activate(0, reborn, dead);
        d.settle();
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, old));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dark), "Sacrifié");
    }

    @Test
    void laggiaNegatesASpellActivation() {
        RealDuel d = turn(1);
        CardInstance x = extra(d, "Evolzar Laggia", 0);
        procedure(d, 0, x, d.monster("Evolsaur Diplo", 0), d.monster("Evolsaur Cerato", 0));
        d.settle();
        d.endTurn();
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, now(d, x));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
    }

    @Test
    void sharkStickersIsNeverSynchroMaterial() {
        RealDuel d = turn(1);
        CardInstance tuner = d.monster("Krebons", 0), android = extra(d, "Magical Android", 0);
        d.monster("Shark Stickers", 0);
        assertTrue(d.e.synchroOptions(0).isEmpty(), "Stickers n'est jamais Matériel");
        d.monster("Mad Lobster", 0);
        assertFalse(d.e.synchroOptions(0).isEmpty(), "même Niveau, autre monstre : possible");
    }

    @Test
    void laggiaCannotNegateAFlipSummon() {
        RealDuel d = turn(1);
        CardInstance x = extra(d, "Evolzar Laggia", 0);
        procedure(d, 0, x, d.monster("Evolsaur Diplo", 0), d.monster("Evolsaur Cerato", 0));
        d.settle();
        d.endTurn();
        CardInstance set = d.monster("Mad Lobster", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(1, new Action.FlipSummon(set.uid));
        assertTrue(d.offer(0, now(d, x)).isEmpty());
    }
}
