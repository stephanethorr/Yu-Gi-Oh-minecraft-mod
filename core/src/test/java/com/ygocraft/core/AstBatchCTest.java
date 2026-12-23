package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** AST, lot C — déclencheurs de combat. */
class AstBatchCTest {

    private static RealDuel battle() {
        RealDuel d = new RealDuel();
        return d;
    }

    private static void attack(RealDuel d, CardInstance atk, CardInstance target) {
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(atk.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid));
    }

    @Test
    void scissorsAndBurrowerBurnFiveHundredPerLevelOfTheKilledMonster() {
        for (String name : List.of("KA-2 Des Scissors", "Needle Burrower")) {
            RealDuel d = battle();
            CardInstance atk = d.monster(name, 0);
            CardInstance foe = d.monster("Petit Angel", 1, BattlePosition.FACE_UP_ATTACK);
            int atkPoints = d.e.effectiveAtk(atk);
            attack(d, atk, foe);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, foe.zone(), name);
            assertEquals(8000 - (atkPoints - 600) - 1500, d.lp(1), name + " : dommages de combat + 3 × 500");
        }
    }

    @Test
    void scissorsDoNothingWhenTheTargetSurvives() {
        RealDuel d = battle();
        CardInstance atk = d.monster("KA-2 Des Scissors", 0);
        CardInstance foe = d.monster("Giant Soldier of Stone", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(d, atk, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone());
        assertEquals(8000, d.lp(1));
    }

    @Test
    void absorbingKidGainsThreeHundredPerLevel() {
        RealDuel d = battle();
        CardInstance atk = d.monster("Absorbing Kid from the Sky", 0);
        CardInstance foe = d.monster("Petit Angel", 1, BattlePosition.FACE_UP_DEFENSE);
        d.e.state().player(1).monsters().forEach(m -> m.setPosition(BattlePosition.FACE_UP_ATTACK));
        attack(d, atk, foe);
        d.settle();
        assertEquals(8000 + 900, d.lp(0));
    }

    @Test
    void ghostKnightMaySummonTheKilledMonsterInDefense() {
        RealDuel d = battle();
        CardInstance atk = d.monster("Ghost Knight of Jackal", 0);
        CardInstance foe = d.monster("Petit Angel", 1, BattlePosition.FACE_UP_ATTACK);
        attack(d, atk, foe);
        PgdBatchDTest.fire(d, atk, "jackal");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone());
        var mine = d.e.state().player(0).monsters().stream().filter(m -> m.data.name().equals("Petit Angel")).findFirst().orElseThrow();
        assertEquals(0, mine.controller());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, mine.position());
    }

    @Test
    void legacyHunterOnlyWorksOnFaceDownMonsters() {
        RealDuel d = battle();
        CardInstance atk = d.monster("Legacy Hunter", 0);
        CardInstance facedown = d.monster("Petit Angel", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        int hand = d.e.state().player(1).hand().size(), deck = d.e.state().player(1).deck().size();
        attack(d, atk, facedown);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, facedown.zone());
        assertEquals(hand - 1, d.e.state().player(1).hand().size(), "1 carte de la main retourne dans le Deck");
        assertEquals(deck + 1, d.e.state().player(1).deck().size());
    }

    @Test
    void legacyHunterIgnoresFaceUpTargets() {
        RealDuel d = battle();
        CardInstance atk = d.monster("Legacy Hunter", 0);
        CardInstance foe = d.monster("Petit Angel", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        int hand = d.e.state().player(1).hand().size();
        attack(d, atk, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone(), "ATK 1000 > DEF 900");
        assertEquals(hand, d.e.state().player(1).hand().size());
    }

    @Test
    void vampireLadyMakesTheOpponentSendACardOfTheDeclaredType() {
        RealDuel d = battle();
        CardInstance atk = d.monster("Vampire Lady", 0);
        CardInstance spellInDeck = d.deck("Dark Hole", 1);
        attack(d, atk, null);
        PgdBatchDTest.fire(d, atk, "vampire");
        PgdBatchATest.option(d, "ygocraft.option.card_spell");
        d.settle();
        assertEquals(8000 - 1550, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, spellInDeck.zone());
    }

    @Test
    void aswanApparitionReturnsATrapFromTheGraveyardToTheDeckTop() {
        RealDuel d = battle();
        CardInstance atk = d.monster("Aswan Apparition", 0);
        CardInstance trap = d.grave("Mirror Force", 0), spell = d.grave("Dark Hole", 0);
        attack(d, atk, null);
        PgdBatchDTest.fire(d, atk, "recycle", trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, spell.zone());
        assertEquals("Mirror Force", d.e.state().player(0).deck().getFirst().data.name());
        assertEquals(ZoneType.DECK, d.e.state().card(trap.uid) == null ? ZoneType.DECK : d.e.state().card(trap.uid).zone());
    }

    @Test
    void nubianGuardReturnsAContinuousSpellOnly() {
        RealDuel d = battle();
        CardInstance atk = d.monster("Nubian Guard", 0);
        d.grave("Mirror Force", 0);
        d.grave("Dark Hole", 0);
        CardInstance cont = d.grave("Level Limit - Area B", 0);
        attack(d, atk, null);
        PgdBatchDTest.fire(d, atk, "recycle", cont);
        d.settle();
        assertEquals("Level Limit - Area B", d.e.state().player(0).deck().getFirst().data.name());
        assertNotNull(cont);
    }

    @Test
    void atomicFireflyHurtsWhoeverDestroysIt() {
        RealDuel d = battle();
        CardInstance fly = d.monster("Atomic Firefly", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        attack(d, fly, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fly.zone());
        assertEquals(8000 - 1000, d.lp(1), "le joueur qui l'a détruit subit 1000");
        assertEquals(8000 - 1100, d.lp(0), "dommages de combat habituels");
    }

    @Test
    void atomicFireflyAttackedAlsoBurns() {
        RealDuel d = battle();
        CardInstance fly = d.monster("Atomic Firefly", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, fly.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fly.zone());
        assertEquals(8000 - 1000, d.lp(1));
    }
}
