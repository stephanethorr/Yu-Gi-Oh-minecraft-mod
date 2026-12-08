package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.LodBatchBTest.flipUp;
import static com.ygocraft.core.LodBatchBTest.priorityInDamageStep;
import static com.ygocraft.core.LodBatchBTest.question;
import static com.ygocraft.core.LodBatchBTest.untilOptionalTrigger;
import static org.junit.jupiter.api.Assertions.*;

/**
 * LOD, lot C (24d-4) — monstres Spirit, monstres FLIP et premiers monstres à effet, avec les vraies données
 * ({@link RealDuel}). Un test par interaction particulière.
 */
class LodBatchCTest {

    static void summon(RealDuel d, int p, CardInstance c, CardInstance... tributes) {
        d.ok(p, new Action.NormalSummon(c.uid, java.util.Arrays.stream(tributes).map(t -> t.uid).toList()));
    }

    /** Passe tout jusqu'au tour {@code turn} (déclencheurs obligatoires placés, optionnels refusés). */
    static void untilTurn(RealDuel d, int turn) { d.advanceTo(turn, Phase.MAIN1); }

    // ------------------------------------------------------------------ Spirit : Yata-Garasu

    @Test
    void spiritReturnsAtTheEndOfTheTurnItWasNormalSummoned() {
        RealDuel d = new RealDuel();
        CardInstance yata = d.hand("Yata-Garasu", 0);
        summon(d, 0, yata);
        d.settle();
        untilTurn(d, 2);
        assertEquals(ZoneType.HAND, yata.zone());
    }

    @Test
    void aSetSpiritStaysUntilItIsFlippedFaceUp() {
        RealDuel d = new RealDuel();
        CardInstance yata = d.hand("Yata-Garasu", 0);
        d.ok(0, new Action.SetMonster(yata.uid, List.of()));
        untilTurn(d, 3);
        assertEquals(ZoneType.MONSTER_ZONE, yata.zone(), "Posé : pas Invoqué Normalement");
        d.ok(0, new Action.FlipSummon(yata.uid));
        d.settle();
        untilTurn(d, 4);
        assertEquals(ZoneType.HAND, yata.zone(), "retourné face recto ce tour-là");
    }

    @Test
    void aSpiritCannotBeSpecialSummoned() {
        RealDuel d = new RealDuel();
        d.grave("Yata-Garasu", 0);
        CardInstance other = d.grave("Celtic Guardian", 0);
        assertEquals(List.of(other.uid), d.offer(0, d.hand("Monster Reborn", 0)).orElseThrow().targetCandidates());
    }

    @Test
    void yataGarasuMakesTheOpponentSkipTheirNextDraw() {
        RealDuel d = new RealDuel();
        CardInstance yata = d.hand("Yata-Garasu", 0);
        d.advanceTo(3, Phase.MAIN1);
        summon(d, 0, yata);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.DeclareAttack(yata.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 200, d.lp(1));
        int hand = d.e.state().player(1).hand().size();
        untilTurn(d, 4);
        assertEquals(hand, d.e.state().player(1).hand().size(), "pas de pioche");
        assertEquals(ZoneType.HAND, yata.zone());
    }

    // ------------------------------------------------------------------ Spiritual Energy Settle Machine / Spirit's Invitation

    @Test
    void settleMachineKeepsSpiritsThenSendsThemBackWhenItLeaves() {
        RealDuel d = new RealDuel();
        CardInstance machine = d.hand("Spiritual Energy Settle Machine", 0);
        d.activate(0, machine);
        d.settle();
        CardInstance yata = d.hand("Yata-Garasu", 0);
        summon(d, 0, yata);
        d.settle();
        int hand = d.e.state().player(0).hand().size();
        d.ok(0, new Action.NextPhase());                                   // Battle Phase
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.SelectCards); i++) {
            switch (d.decision()) {
                case PendingDecision.OpenGameState o -> d.ok(o.player(), new Action.NextPhase());
                case PendingDecision.PlaceTrigger t -> d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
                case PendingDecision x -> d.ok(x.player(), new Action.Pass());
            }
        }
        PendingDecision.SelectCards upkeep = question(d);
        assertEquals(List.of("ygocraft.option.discard_one", "ygocraft.option.destroy_card"), upkeep.optionKeys());
        d.ok(0, new Action.Select(List.of(0)));
        d.ok(0, new Action.Select(List.of(question(d).candidates().getFirst())));
        d.settle();
        untilTurn(d, 2);
        assertEquals(ZoneType.MONSTER_ZONE, yata.zone(), "reste sur le Terrain");
        assertEquals(hand - 1, d.e.state().player(0).hand().size());
        d.activate(1, d.hand("Mystical Space Typhoon", 1), machine);
        d.settle();
        assertEquals(ZoneType.HAND, yata.zone(), "la Machine quitte le Terrain : les Spirits retournent en main");
    }

    @Test
    void spiritsInvitationBouncesAnOpponentsMonsterWhenYourSpiritReturns() {
        RealDuel d = new RealDuel();
        flipUp(d, 0, "Spirit's Invitation");
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        summon(d, 0, d.hand("Yata-Garasu", 0));
        d.settle();
        untilTurn(d, 2);
        assertEquals(ZoneType.HAND, foe.zone());
        untilTurn(d, 3);
        assertEquals(8000 - 500, d.lp(0), "500 LP à votre Standby Phase");
    }

    // ------------------------------------------------------------------ FLIP

    /** Invocation Flip de ce monstre Posé, puis renvoie le déclencheur FLIP. */
    static PendingDecision.PlaceTrigger flip(RealDuel d, CardInstance c) {
        d.ok(0, new Action.FlipSummon(c.uid));
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.ok(d.decision().player(), new Action.Pass());
        return assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
    }

    @Test
    void mysteriousGuardSecondTargetOnlyWithAWarrior() {
        RealDuel d = new RealDuel();
        CardInstance guard = d.monster("Mysterious Guard", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1), celtic = d.monster("Celtic Guardian", 1);
        PendingDecision.PlaceTrigger t = flip(d, guard);
        assertFalse(d.submit(0, new Action.Activate(guard.uid, "flip", List.of(blue.uid, celtic.uid))).accepted(),
                "pas de Guerrier face recto : 1 seule cible");
        d.ok(0, new Action.Activate(guard.uid, t.trigger().effectKey(), List.of(blue.uid)));
        d.settle();
        assertEquals(blue.data.id(), d.e.state().player(1).deck().getFirst().data.id(), "sur le dessus du Deck");
    }

    @Test
    void mysteriousGuardWithAWarriorDecksOneAndBouncesTheOther() {
        RealDuel d = new RealDuel();
        d.monster("Celtic Guardian", 0);
        CardInstance guard = d.monster("Mysterious Guard", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1), elf = d.monster("Gemini Elf", 1);
        flip(d, guard);
        d.ok(0, new Action.Activate(guard.uid, "flip", List.of(blue.uid, elf.uid)));
        d.settle();
        assertEquals(blue.data.id(), d.e.state().player(1).deck().getFirst().data.id());
        assertEquals(ZoneType.HAND, elf.zone());
    }

    @Test
    void dragonManipulatorTakesADragonUntilTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance manip = d.monster("Dragon Manipulator", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);
        d.monster("Celtic Guardian", 1);
        PendingDecision.PlaceTrigger t = flip(d, manip);
        assertEquals(List.of(blue.uid), t.trigger().targetCandidates(), "seulement un Dragon adverse");
        d.ok(0, new Action.Activate(manip.uid, "flip", List.of(blue.uid)));
        d.settle();
        assertEquals(0, blue.controller());
        untilTurn(d, 2);
        assertEquals(1, blue.controller());
    }

    @Test
    void shadowTamerTakesOnlyAFiend() {
        RealDuel d = new RealDuel();
        CardInstance tamer = d.monster("Shadow Tamer", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.monster("Blue-Eyes White Dragon", 1);
        PendingDecision.PlaceTrigger t = flip(d, tamer);
        assertEquals(List.of(skull.uid), t.trigger().targetCandidates());
    }

    @Test
    void fiberJarResetsBothPlayers() {
        RealDuel d = new RealDuel();
        CardInstance jar = d.monster("Fiber Jar", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.monster("Blue-Eyes White Dragon", 1);
        d.grave("Celtic Guardian", 0);
        d.grave("Pot of Greed", 1);
        d.setCard("Trap Hole", 1);
        int total0 = (int) d.e.state().allCards().stream().filter(c -> c.owner == 0).count();
        int total1 = (int) d.e.state().allCards().stream().filter(c -> c.owner == 1).count();
        flip(d, jar);
        d.settle();
        for (int p = 0; p < 2; p++) {
            assertEquals(5, d.e.state().player(p).hand().size());
            assertTrue(d.e.state().player(p).graveyard().isEmpty());
            assertTrue(d.e.state().player(p).monsters().isEmpty());
        }
        assertEquals(total0 - 5, d.e.state().player(0).deck().size(), "Fiber Jar comprise");
        assertEquals(total1 - 5, d.e.state().player(1).deck().size());
    }

    // ------------------------------------------------------------------ Dark Ruler Ha Des / Lesser Fiend / Twin-Headed Wolf

    @Test
    void haDesNegatesTheEffectsOfMonstersItsFiendsDestroy() {
        RealDuel d = new RealDuel();
        CardInstance hades = d.monster("Dark Ruler Ha Des", 0);
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance sangan = d.monster("Sangan", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(skull.uid, sangan.uid));
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == sangan.uid, "Sangan annulé");
        assertEquals(ZoneType.GRAVEYARD, sangan.zone());
        assertNotNull(hades);
    }

    @Test
    void withoutHaDesSanganTriggers() {
        RealDuel d = new RealDuel();
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance sangan = d.monster("Sangan", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(skull.uid, sangan.uid));
        boolean seen = false;
        for (int i = 0; i < 10 && !seen; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == sangan.uid) seen = true;
            else d.ok(d.decision().player(), new Action.Pass());
        }
        assertTrue(seen);
    }

    @Test
    void haDesCannotBeRevived() {
        RealDuel d = new RealDuel();
        d.grave("Dark Ruler Ha Des", 0);
        assertTrue(d.offer(0, d.hand("Monster Reborn", 0)).isEmpty());
    }

    @Test
    void lesserFiendBanishesWhatItDestroysInBattle() {
        RealDuel d = new RealDuel();
        CardInstance fiend = d.monster("Lesser Fiend", 0);
        CardInstance celtic = d.monster("Celtic Guardian", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(fiend.uid, celtic.uid));
        d.settle();
        assertEquals(ZoneType.BANISHED, celtic.zone());
    }

    @Test
    void twinHeadedWolfNegatesFlipEffectsOnlyWithAnotherFiend() {
        for (boolean partner : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            CardInstance wolf = d.monster("Twin-Headed Wolf", 0);
            if (partner) d.monster("Summoned Skull", 0);
            CardInstance bug = d.monster("Man-Eater Bug", 1, BattlePosition.FACE_DOWN_DEFENSE);
            d.toBattle(3);
            d.ok(0, new Action.DeclareAttack(wolf.uid, bug.uid));
            boolean flipped = false;
            for (int i = 0; i < 10 && !flipped && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
                if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == bug.uid) flipped = true;
                else d.ok(d.decision().player(), new Action.Pass());
            }
            assertEquals(!partner, flipped, partner ? "FLIP annulé" : "seul Démon : FLIP normal");
        }
    }

    @Test
    void flipInBattleActivatesAfterDamageCalculationEvenIfDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 0);
        CardInstance bug = d.monster("Man-Eater Bug", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(gaia.uid, bug.uid));
        boolean asked = false;
        for (int i = 0; i < 20 && !asked; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == bug.uid) {
                asked = true;
                assertEquals(java.util.List.of(gaia.uid), t.trigger().targetCandidates(), "vise l'attaquant encore sur le Terrain");
            } else if (d.decision() instanceof PendingDecision.OpenGameState) break;
            else d.ok(d.decision().player(), new Action.Pass());
        }
        d.settle();
        assertTrue(asked, "l'effet FLIP se déclenche même si le monstre est détruit au combat");
        assertEquals(ZoneType.GRAVEYARD, bug.zone(), "détruit au combat (2300 > 600 DEF)");
        assertEquals(ZoneType.GRAVEYARD, gaia.zone(), "puis son effet FLIP détruit l'attaquant");
    }

    // ------------------------------------------------------------------ Possessed Dark Soul / Winged Minion / Exiled Force

    @Test
    void possessedDarkSoulTakesFaceUpLevel3OrLower() {
        RealDuel d = new RealDuel();
        CardInstance soul = d.monster("Possessed Dark Soul", 0);
        CardInstance small = d.monster("Kagemusha of the Blue Flame", 1);   // Niveau 2
        CardInstance four = d.monster("Celtic Guardian", 1);
        CardInstance hidden = d.monster("Hane-Hane", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, soul, "possess");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, soul.zone());
        assertEquals(0, small.controller());
        assertEquals(1, four.controller());
        assertEquals(1, hidden.controller());
        untilTurn(d, 3);
        assertEquals(0, small.controller(), "pour de bon");
    }

    @Test
    void wingedMinionBoostsAFiendWhileFaceUp() {
        RealDuel d = new RealDuel();
        CardInstance minion = d.monster("Winged Minion", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.activate(0, minion, "minion");
        d.settle();
        assertEquals(3200, d.e.effectiveAtk(skull), "n'importe quel Démon du Terrain");
        assertEquals(1900, d.e.effectiveDef(skull));
    }

    @Test
    void exiledForceTributesItselfToDestroyAMonster() {
        RealDuel d = new RealDuel();
        CardInstance force = d.monster("Exiled Force", 0);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, force, "exile", blue);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, force.zone());
        assertEquals(ZoneType.GRAVEYARD, blue.zone());
    }

    // ------------------------------------------------------------------ Skull Knight #2 / Ryu-Kishin Clown

    @Test
    void skullKnightCallsAnotherWhenTributedForAFiend() {
        RealDuel d = new RealDuel();
        CardInstance knight = d.monster("Skull Knight #2", 0);
        CardInstance next = d.deck("Skull Knight #2", 0);
        summon(d, 0, d.hand("Summoned Skull", 0), knight);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, next.zone());
    }

    @Test
    void skullKnightDoesNothingForANonFiend() {
        RealDuel d = new RealDuel();
        CardInstance knight = d.monster("Skull Knight #2", 0);
        CardInstance next = d.deck("Skull Knight #2", 0);
        summon(d, 0, d.hand("Luster Dragon #2", 0), knight);
        d.settle();
        assertEquals(ZoneType.DECK, next.zone());
    }

    @Test
    void ryuKishinClownChangesAPositionWhenSummoned() {
        RealDuel d = new RealDuel();
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);
        summon(d, 0, d.hand("Ryu-Kishin Clown", 0));
        d.passAll();
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
        d.ok(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
        d.passAll();
        d.ok(0, new Action.Select(List.of(blue.uid)));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, blue.position());
    }

    // ------------------------------------------------------------------ Freed / Frontier Wiseman / Tyrant Dragon

    @Test
    void freedDestroysASpellThatTargetsIt() {
        RealDuel d = new RealDuel();
        CardInstance freed = d.monster("Freed the Matchless General", 1);
        CardInstance heart = d.hand("Change of Heart", 0);
        d.activate(0, heart, freed);
        d.settle();
        assertEquals(1, freed.controller(), "Change of Heart annulée");
        assertEquals(ZoneType.GRAVEYARD, heart.zone());
    }

    @Test
    void freedSearchesInsteadOfDrawing() {
        RealDuel d = new RealDuel();
        CardInstance freed = d.monster("Freed the Matchless General", 0);
        CardInstance target = d.deck("Celtic Guardian", 0);
        PendingDecision.PlaceTrigger t = untilOptionalTrigger(d, freed, "recruit", 3);
        assertNotNull(t);
        assertEquals(Phase.DRAW, d.e.state().phase());
        int hand = d.e.state().player(0).hand().size();
        int deck = d.e.state().player(0).deck().size();
        d.ok(0, new Action.Activate(freed.uid, "recruit", List.of()));
        d.passAll();
        d.ok(0, new Action.Select(List.of(target.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, target.zone());
        assertEquals(hand + 1, d.e.state().player(0).hand().size(), "pas de pioche en plus");
        assertEquals(deck - 1, d.e.state().player(0).deck().size());
    }

    @Test
    void freedDeclinedMeansANormalDraw() {
        RealDuel d = new RealDuel();
        CardInstance freed = d.monster("Freed the Matchless General", 0);
        d.deck("Celtic Guardian", 0);
        assertNotNull(untilOptionalTrigger(d, freed, "recruit", 3));
        int hand = d.e.state().player(0).hand().size();
        d.ok(0, new Action.Pass());
        d.settle();
        assertEquals(hand + 1, d.e.state().player(0).hand().size());
    }

    @Test
    void frontierWisemanProtectsYourWarriorsFromSpells() {
        RealDuel d = new RealDuel();
        d.monster("Frontier Wiseman", 1);
        CardInstance celtic = d.monster("Celtic Guardian", 1);
        CardInstance heart = d.hand("Change of Heart", 0);
        d.activate(0, heart, celtic);
        d.settle();
        assertEquals(1, celtic.controller());
        CardInstance elf = d.monster("Gemini Elf", 1);                       // Magicien : pas protégé
        d.activate(0, d.hand("Change of Heart", 0), elf);
        d.settle();
        assertEquals(0, elf.controller());
    }

    @Test
    void tyrantDragonDestroysATrapThatTargetsItAndAttacksTwice() {
        RealDuel d = new RealDuel();
        CardInstance tyrant = d.monster("Tyrant Dragon", 1);
        CardInstance hole = d.setCard("Ready for Intercepting", 0);
        CardInstance ready = d.setCard("Burst Breath", 0);
        assertNotNull(ready);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.offer(0, hole).isEmpty(), "Ready for Intercepting ne cible pas un Dragon");
        CardInstance w1 = d.monster("Celtic Guardian", 0), w2 = d.monster("Beaver Warrior", 0);
        d.ok(1, new Action.NextPhase());
        d.settle();
        d.ok(1, new Action.DeclareAttack(tyrant.uid, w1.uid));
        d.settle();
        d.ok(1, new Action.DeclareAttack(tyrant.uid, w2.uid));             // l'adversaire contrôle encore un monstre
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, w2.zone());
        assertFalse(d.submit(1, new Action.DeclareAttack(tyrant.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas de 3e attaque");
    }

    @Test
    void tyrantDragonNegatesTargetingTraps() {
        RealDuel d = new RealDuel();
        CardInstance tyrant = d.monster("Tyrant Dragon", 1);
        CardInstance mask = d.setCard("Blast with Chain", 1);
        assertNotNull(mask);
        CardInstance trap = d.setCard("Bark of Dark Ruler", 0);
        assertNotNull(trap);
        CardInstance skull = d.monster("Summoned Skull", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(tyrant.uid, skull.uid));
        priorityInDamageStep(d, 0);
        d.activate(0, trap, tyrant);
        d.passAll();
        assertTrue(d.decision() instanceof PendingDecision.RespondWindow || d.decision() instanceof PendingDecision.OpenGameState,
                "Bark annulé avant de demander un montant : " + d.decision());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, trap.zone());
        assertEquals(8000 - 400, d.lp(0), "rien payé pour Bark, seulement les dommages de combat");
        assertEquals(ZoneType.GRAVEYARD, skull.zone(), "2900 contre 2500");
    }

    @Test
    void tyrantDragonRevivalTributesADragon() {
        RealDuel d = new RealDuel();
        CardInstance tyrant = d.grave("Tyrant Dragon", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).isEmpty(), "pas de Dragon à Sacrifier");
        d.grave("Celtic Guardian", 0);
        CardInstance petit = d.monster("Petit Dragon", 0);
        d.activate(0, reborn, tyrant);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, tyrant.zone());
        assertEquals(ZoneType.GRAVEYARD, petit.zone(), "Dragon Sacrifié");
    }

    // ------------------------------------------------------------------ Throwstone Unit / Marauding Captain / Hunter

    @Test
    void throwstoneUnitTributesAnotherWarriorToDestroyALowDefMonster() {
        RealDuel d = new RealDuel();
        CardInstance unit = d.monster("Throwstone Unit", 0);
        CardInstance fodder = d.monster("Celtic Guardian", 0);
        CardInstance low = d.monster("Kagemusha of the Blue Flame", 1);      // DEF 400
        d.monster("Blue-Eyes White Dragon", 1);                               // DEF 2500 > 900
        assertEquals(List.of(low.uid), d.offer(0, unit).orElseThrow().targetCandidates());
        d.activate(0, unit, "throw", low);
        PendingDecision.SelectCards cost = question(d);
        assertEquals(List.of(fodder.uid), cost.candidates(), "un autre Guerrier");
        d.ok(0, new Action.Select(List.of(fodder.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, low.zone());
    }

    @Test
    void maraudingCaptainProtectsOtherWarriorsAndCallsALevel4() {
        RealDuel d = new RealDuel();
        CardInstance captain = d.hand("Marauding Captain", 0);
        CardInstance friend = d.hand("Celtic Guardian", 0);
        summon(d, 0, captain);
        d.passAll();
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
        assertTrue(t.optional());
        d.ok(0, new Action.Activate(captain.uid, "call", List.of()));
        d.passAll();
        d.ok(0, new Action.Select(List.of(friend.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, friend.zone());
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(attacker.uid, friend.uid)).accepted());
        d.ok(1, new Action.DeclareAttack(attacker.uid, captain.uid));
    }

    @Test
    void hunterWithSevenWeaponsGains1000AgainstTheDeclaredType() {
        RealDuel d = new RealDuel();
        CardInstance hunter = d.hand("The Hunter with 7 Weapons", 0);
        CardInstance dragon = d.monster("Blackland Fire Dragon", 1);         // 1500
        CardInstance celtic = d.monster("Celtic Guardian", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        summon(d, 0, hunter);
        d.passAll();
        d.ok(0, new Action.Activate(hunter.uid, "declare", List.of()));
        d.passAll();
        PendingDecision.SelectCards q = question(d);
        d.ok(0, new Action.Select(List.of(q.optionKeys().indexOf("ygocraft.race.dragon"))));
        d.settle();
        assertEquals(1000, d.e.effectiveAtk(hunter), "seulement pendant le calcul des dommages");
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.DeclareAttack(hunter.uid, dragon.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, dragon.zone(), "2000 contre 1500");
        assertNotNull(celtic);
    }

    // ------------------------------------------------------------------ Spear Dragon / Spirit Ryu / Cave Dragon

    @Test
    void spearDragonPiercesThenGoesToDefense() {
        RealDuel d = new RealDuel();
        CardInstance spear = d.monster("Spear Dragon", 0);
        CardInstance wall = d.monster("Kagemusha of the Blue Flame", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(spear.uid, wall.uid));
        d.settle();
        assertEquals(8000 - 1500, d.lp(1));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, spear.position());
    }

    @Test
    void spiritRyuDiscardsADragonForPlus1000() {
        RealDuel d = new RealDuel();
        CardInstance ryu = d.monster("Spirit Ryu", 0);
        CardInstance fodder = d.hand("Petit Dragon", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(ryu.uid, foe.uid));
        priorityInDamageStep(d, 0);
        d.activate(0, ryu, "ryu");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fodder.zone());
        assertEquals(ZoneType.GRAVEYARD, foe.zone(), "2000 contre 1900");
        assertEquals(2000, d.e.effectiveAtk(ryu));
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(1000, d.e.effectiveAtk(ryu), "jusqu'à la fin de la Battle Phase");
    }

    @Test
    void caveDragonSummonAndAttackConditions() {
        RealDuel d = new RealDuel();
        CardInstance cave = d.hand("Cave Dragon", 0);
        d.monster("Celtic Guardian", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(cave.uid, List.of())).accepted(), "vous contrôlez un monstre");
        RealDuel d2 = new RealDuel();
        CardInstance cave2 = d2.hand("Cave Dragon", 0);
        d2.ok(0, new Action.NormalSummon(cave2.uid, List.of()));
        d2.settle();
        d2.toBattle(3);
        assertFalse(d2.submit(0, new Action.DeclareAttack(cave2.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas d'autre Dragon");
        d2.monster("Petit Dragon", 0);
        d2.ok(0, new Action.DeclareAttack(cave2.uid, Action.DeclareAttack.DIRECT));
    }
}
