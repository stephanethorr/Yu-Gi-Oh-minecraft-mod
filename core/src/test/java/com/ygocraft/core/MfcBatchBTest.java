package com.ygocraft.core;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.LodBatchBTest.question;
import static com.ygocraft.core.MfcBatchATerTest.windowFor;
import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PgdBatchATest.hand;
import static com.ygocraft.core.PgdBatchATest.option;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/** MFC, lot B (24f-3) — 13 Pièges, avec les vraies données ({@link RealDuel}). */
class MfcBatchBTest {

    // ================================================================== Spell Shield Type-8

    @Test
    void spellShieldNegatesASpellThatTargetsExactlyOneMonster() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Gemini Elf", 1);
        CardInstance shield = d.setCard("Spell Shield Type-8", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance heart = d.hand("Change of Heart", 0);
        d.activate(0, heart, elf);
        windowFor(d, 1);
        assertTrue(d.offer(1, shield, "shield_send").isEmpty(), "pas de Magie en main pour le 2e effet");
        d.activate(1, shield, "shield_target");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, heart.zone(), "Change of Heart annulée et détruite");
        assertEquals(1, elf.controller());
    }

    @Test
    void spellShieldSendsASpellFromTheHandToNegateAnySpell() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Gemini Elf", 1);
        CardInstance shield = d.setCard("Spell Shield Type-8", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        windowFor(d, 1);
        assertTrue(d.offer(1, shield, "shield_target").isEmpty(), "Dark Hole ne cible pas");
        assertTrue(d.offer(1, shield, "shield_send").isEmpty(), "sans Magie en main");
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.activate(1, shield, "shield_send");
        pick(d, pot);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, pot.zone(), "Magie envoyée au Cimetière (coût)");
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.CardDiscarded.class).isEmpty(), "envoyée, pas défaussée");
        assertEquals(ZoneType.GRAVEYARD, hole.zone());
        assertEquals(ZoneType.MONSTER_ZONE, elf.zone(), "Dark Hole annulée");
    }

    // ================================================================== Huge Revolution

    @Test
    void hugeRevolutionEmptiesTheOpponentsHandAndField() {
        RealDuel d = new RealDuel();
        d.monster("People Running About", 0);
        d.monster("Oppressed People", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance trap = d.setCard("Trap Hole", 1);
        CardInstance revolution = d.setCard("Huge Revolution", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, revolution).isEmpty(), "il manque United Resistance");
        d.monster("United Resistance", 0);
        assertTrue(hand(d, 1) > 0);
        d.activate(0, revolution);
        d.settle();
        assertEquals(0, hand(d, 1), "main adverse envoyée au Cimetière");
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.CardDiscarded.class).isEmpty(), "envoyées, pas défaussées");
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(ZoneType.GRAVEYARD, trap.zone());
        assertEquals(3, d.e.state().player(0).monsters().size(), "vos cartes restent");
    }

    @Test
    void hugeRevolutionOnlyDuringYourMainPhase() {
        RealDuel d = new RealDuel();
        d.monster("People Running About", 0);
        d.monster("Oppressed People", 0);
        d.monster("United Resistance", 0);
        CardInstance revolution = d.setCard("Huge Revolution", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(d.hand("Celtic Guardian", 1).uid, List.of()));
        windowFor(d, 0);
        assertTrue(d.offer(0, revolution).isEmpty(), "pas pendant le tour adverse");
    }

    // ================================================================== Thunder of Ruler

    @Test
    void thunderOfRulerRemovesTheOpponentsBattlePhase() {
        RealDuel d = new RealDuel();
        d.monster("Gemini Elf", 0);
        CardInstance thunder = d.setCard("Thunder of Ruler", 1);
        d.advanceTo(3, Phase.STANDBY);
        windowFor(d, 1);
        d.activate(1, thunder);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "pas de Battle Phase ce tour-ci");
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.NextPhase());
        assertEquals(Phase.BATTLE, d.e.state().phase(), "seulement ce tour-là");
    }

    @Test
    void thunderOfRulerOnlyDuringTheOpponentsStandbyPhase() {
        RealDuel d = new RealDuel();
        CardInstance thunder = d.setCard("Thunder of Ruler", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Pot of Greed", 0));
        windowFor(d, 1);
        assertTrue(d.offer(1, thunder).isEmpty(), "pas pendant la Main Phase");
    }

    // ================================================================== Meteorain

    @Test
    void meteorainGivesPiercingDamageToYourMonstersThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance guardian = d.monster("Celtic Guardian", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance rain = d.setCard("Meteorain", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, rain);
        d.settle();
        d.toBattle(3);
        attack(d, 0, elf, guardian);
        assertEquals(8000 - (1900 - 1200), d.lp(1), "dommages perçants");
    }

    // ================================================================== Pineapple Blast

    @Test
    void pineappleBlastLeavesTheOpponentAsManyMonstersAsYouTheyChoose() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Gemini Elf", 1);
        CardInstance b = d.monster("Celtic Guardian", 1);
        CardInstance c = d.monster("Beaver Warrior", 1);
        CardInstance blast = d.setCard("Pineapple Blast", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(d.hand("Mystical Elf", 0).uid, List.of()));
        d.passAll();                                                        // réponse de l'adversaire à l'Invocation
        d.activate(0, blast);                                               // puis la vôtre, juste après
        d.passAll();
        PendingDecision.SelectCards q = question(d);
        assertEquals(1, q.player(), "l'adversaire choisit");
        assertEquals(2, q.min());
        pick(d, a, c);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, a.zone());
        assertEquals(ZoneType.GRAVEYARD, c.zone());
        assertEquals(ZoneType.MONSTER_ZONE, b.zone());
    }

    @Test
    void pineappleBlastNeedsANormalSummonAndMoreOpposingMonsters() {
        RealDuel d = new RealDuel();
        d.monster("Gemini Elf", 1);
        d.monster("Celtic Guardian", 1);
        d.monster("Beaver Warrior", 1);
        CardInstance hidden = d.monster("Mystical Elf", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance blast = d.setCard("Pineapple Blast", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(hidden.uid));
        d.settle();
        assertTrue(d.offer(0, blast).isEmpty(), "une Invocation Flip n'est pas une Invocation Normale");
        d.ok(0, new Action.SetMonster(d.hand("Celtic Guardian", 0).uid, List.of()));
        assertTrue(d.offer(0, blast).isEmpty(), "une Pose non plus");
    }

    @Test
    void pineappleBlastNeedsMoreOpposingMonsters() {
        RealDuel d = new RealDuel();
        d.monster("Gemini Elf", 1);
        CardInstance blast = d.setCard("Pineapple Blast", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(d.hand("Mystical Elf", 0).uid, List.of()));
        assertTrue(d.offer(0, blast).isEmpty(), "1 monstre chacun");
    }

    // ================================================================== Secret Barrel

    @Test
    void secretBarrelCountsTheOpponentsHandAndField() {
        RealDuel d = new RealDuel();
        d.monster("Gemini Elf", 1);
        d.setCard("Trap Hole", 1);
        CardInstance barrel = d.setCard("Secret Barrel", 0);
        d.advanceTo(1, Phase.MAIN1);
        int expected = 200 * (hand(d, 1) + 2);
        d.activate(0, barrel);
        d.settle();
        assertEquals(8000 - expected, d.lp(1));
    }

    // ================================================================== Physical Double

    @Test
    void physicalDoubleCopiesTheTargetIntoATokenThatDiesAtTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Gemini Elf", 1);
        CardInstance pd = d.setCard("Physical Double", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(d.hand("Celtic Guardian", 1).uid, List.of()));
        windowFor(d, 0);
        d.activate(0, pd, elf);
        d.passAll();
        option(d, "ygocraft.option.attack");
        d.settle();
        CardInstance token = d.e.state().player(0).monsters().stream().filter(CardInstance::isToken).findFirst().orElseThrow();
        assertEquals(MfcScripts.MIRAGE_TOKEN, token.data.id());
        assertEquals(1900, d.e.effectiveAtk(token));
        assertEquals(900, d.e.effectiveDef(token));
        assertEquals(4, token.data.monster().level());
        assertEquals(MonsterRace.SPELLCASTER, token.data.monster().race());
        assertEquals(Attribute.EARTH, token.data.monster().attribute());
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.e.state().player(0).monsters().stream().noneMatch(CardInstance::isToken), "détruit à l'End Phase");
    }

    @Test
    void physicalDoubleOnlyDuringTheOpponentsTurn() {
        RealDuel d = new RealDuel();
        d.monster("Gemini Elf", 1);
        CardInstance pd = d.setCard("Physical Double", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, pd).isEmpty());
    }

    // ================================================================== Adhesion Trap Hole

    @Test
    void adhesionTrapHoleHalvesTheSummonedMonstersOriginalAtk() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.setCard("Adhesion Trap Hole", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance elf = d.hand("Gemini Elf", 1);
        d.ok(1, new Action.NormalSummon(elf.uid, List.of()));
        windowFor(d, 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(950, d.e.effectiveAtk(elf));
        assertEquals(900, d.e.effectiveDef(elf), "DEF inchangée");
    }

    @Test
    void adhesionTrapHoleIgnoresYourOwnSummons() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.setCard("Adhesion Trap Hole", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(d.hand("Gemini Elf", 0).uid, List.of()));
        assertTrue(d.offer(0, hole).isEmpty());
    }

    // ================================================================== Amazoness Archers

    @Test
    void amazonessArchersFlipsWeakensAndForcesTheOpponentsMonstersToAttack() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Amazoness Fighter", 0);                       // 1500
        CardInstance archers = d.setCard("Amazoness Archers", 0);
        CardInstance elf = d.monster("Gemini Elf", 1);                                  // 1900
        CardInstance guardian = d.monster("Celtic Guardian", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance bug = d.monster("Man-Eater Bug", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(elf.uid, fighter.uid));
        windowFor(d, 0);
        d.activate(0, archers);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, elf.zone(), "1400 contre 1500");
        assertEquals(BattlePosition.FACE_UP_ATTACK, guardian.position());
        assertEquals(BattlePosition.FACE_UP_ATTACK, bug.position());
        assertEquals(1400 - 500, d.e.effectiveAtk(guardian));
        assertEquals(ZoneType.MONSTER_ZONE, fighter.zone(), "l'effet FLIP de Man-Eater Bug ne s'active pas");
        d.ok(1, new Action.NextPhase());
        PendingDecision.SelectCards q = question(d);
        assertEquals("ygocraft.select.must_attack", q.promptKey(), "ils doivent attaquer ce tour-ci");
        assertEquals(List.of(fighter.uid), q.candidates());
    }

    @Test
    void amazonessArchersNeedsAFaceUpAmazoness() {
        RealDuel d = new RealDuel();
        d.monster("Celtic Guardian", 0);
        CardInstance archers = d.setCard("Amazoness Archers", 0);
        CardInstance elf = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(elf.uid, d.e.state().player(0).monsters().getFirst().uid));
        windowFor(d, 0);
        assertTrue(d.offer(0, archers).isEmpty());
    }

    // ================================================================== Dramatic Rescue

    @Test
    void dramaticRescueSavesTheTargetedAmazonessAndSummonsAnotherMonster() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Amazoness Fighter", 0);
        CardInstance rescue = d.setCard("Dramatic Rescue", 0);
        CardInstance guardian = d.hand("Celtic Guardian", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance heart = d.hand("Change of Heart", 1);
        d.activate(1, heart, fighter);
        windowFor(d, 0);
        d.activate(0, rescue);
        d.passAll();
        pick(d, guardian);
        option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.HAND, fighter.zone(), "renvoyée dans la main");
        assertEquals(ZoneType.MONSTER_ZONE, guardian.zone());
        assertEquals(0, guardian.controller());
        assertEquals(ZoneType.GRAVEYARD, heart.zone(), "Change of Heart sans cible");
    }

    @Test
    void dramaticRescueOnlyForAnAmazoness() {
        RealDuel d = new RealDuel();
        CardInstance guardian = d.monster("Celtic Guardian", 0);
        CardInstance rescue = d.setCard("Dramatic Rescue", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Change of Heart", 1), guardian);
        windowFor(d, 0);
        assertTrue(d.offer(0, rescue).isEmpty());
    }

    // ================================================================== Hidden Spellbook

    @Test
    void hiddenSpellbookShufflesTwoSpellsIntoTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.grave("Dark Hole", 0);
        CardInstance pot = d.grave("Pot of Greed", 0);
        CardInstance book = d.setCard("Hidden Spellbook", 0);
        int deck = d.e.state().player(0).deck().size();
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, book, hole, pot);
        d.settle();
        assertTrue(d.e.state().player(0).graveyard().stream().noneMatch(c -> c.data.isSpell() && c != book && c.data.id() != book.data.id()));
        assertEquals(deck + 2, d.e.state().player(0).deck().size());
    }

    @Test
    void hiddenSpellbookOnlyDuringYourTurn() {
        RealDuel d = new RealDuel();
        d.grave("Dark Hole", 0);
        d.grave("Pot of Greed", 0);
        CardInstance book = d.setCard("Hidden Spellbook", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(d.hand("Celtic Guardian", 1).uid, List.of()));
        windowFor(d, 0);
        assertTrue(d.offer(0, book).isEmpty());
    }

    // ================================================================== Disarmament

    @Test
    void disarmamentDestroysEveryEquipCard() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Gemini Elf", 0);
        CardInstance theirs = d.monster("Celtic Guardian", 1);
        CardInstance disarm = d.setCard("Disarmament", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, disarm).isEmpty(), "aucune Carte d'Équipement");
        CardInstance axe = MfcBatchATest.equip(d, "Axe of Despair", 0, mine);
        CardInstance pendant = MfcBatchATest.equip(d, "Black Pendant", 0, theirs);
        d.activate(0, disarm);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, axe.zone());
        assertEquals(ZoneType.GRAVEYARD, pendant.zone());
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone());
        assertEquals(ZoneType.MONSTER_ZONE, theirs.zone());
    }

    // ================================================================== The Spell Absorbing Life

    @Test
    void spellAbsorbingLifeFlipsFaceDownMonstersAndCountsEffectMonsters() {
        RealDuel d = new RealDuel();
        CardInstance bug = d.monster("Man-Eater Bug", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance guardian = d.monster("Celtic Guardian", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.monster("Sangan", 1);
        d.monster("Gemini Elf", 1);
        CardInstance life = d.setCard("The Spell Absorbing Life", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, life);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, bug.position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, guardian.position());
        assertEquals(ZoneType.MONSTER_ZONE, guardian.zone(), "l'effet FLIP de Man-Eater Bug ne s'active pas");
        assertEquals(8000 + 2 * 400, d.lp(0), "Man-Eater Bug et Sangan");
    }
}
