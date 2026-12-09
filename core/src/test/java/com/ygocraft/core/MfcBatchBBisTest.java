package com.ygocraft.core;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.BooleanSupplier;

import java.util.Set;

import static com.ygocraft.core.LodBatchBTest.question;
import static com.ygocraft.core.MfcBatchATerTest.windowFor;
import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/** MFC, lot B' (24f-3-bis) — Rivalry of Warlords et Remove Brainwashing, avec les vraies données ({@link RealDuel}). */
class MfcBatchBBisTest {

    private static CardInstance race(RealDuel d, String name, int p, MonsterRace race) {
        CardInstance m = d.monster(name, p);
        assertEquals(race, m.data.monster().race(), name);
        return m;
    }

    /** Passe les fenêtres jusqu'à ce que {@code done} soit vrai et que {@code p} ait une fenêtre de réponse. */
    private static void windowAfter(RealDuel d, BooleanSupplier done, int p) {
        for (int i = 0; i < 30; i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) {
                if (done.getAsBoolean() && w.player() == p) return;
                d.ok(w.player(), new Action.Pass());
            } else fail("pas de fenêtre de réponse : " + d.decision());
        }
        fail("fenêtre jamais donnée au joueur " + p);
    }

    // ================================================================== Rivalry of Warlords

    @Test
    void rivalryMakesEachPlayerKeepOneTypeOfTheirChoice() {
        RealDuel d = new RealDuel();
        CardInstance guardian = race(d, "Celtic Guardian", 0, MonsterRace.WARRIOR);
        CardInstance swordsman = race(d, "Swordsman of Landstar", 0, MonsterRace.WARRIOR);
        CardInstance dragon = race(d, "Lesser Dragon", 0, MonsterRace.DRAGON);
        CardInstance elf = race(d, "Gemini Elf", 1, MonsterRace.SPELLCASTER);
        CardInstance fiend = race(d, "King Fog", 1, MonsterRace.FIEND);
        CardInstance hidden = d.monster("Mystic Horseman", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance rivalry = d.setCard("Rivalry of Warlords", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, rivalry);
        d.passAll();
        PendingDecision.SelectCards q = question(d);
        assertEquals(0, q.player(), "le joueur du tour choisit d'abord");
        assertEquals("ygocraft.select.rivalry_type", q.promptKey());
        assertEquals(3, q.candidates().size(), "ses monstres face recto");
        pick(d, dragon);
        assertEquals(ZoneType.GRAVEYARD, guardian.zone(), "autre Type envoyé au Cimetière");
        assertEquals(ZoneType.GRAVEYARD, swordsman.zone());
        assertEquals(ZoneType.MONSTER_ZONE, dragon.zone());
        assertEquals(1, question(d).player(), "puis l'adversaire");
        pick(d, elf);
        assertEquals(ZoneType.GRAVEYARD, fiend.zone());
        assertEquals(ZoneType.MONSTER_ZONE, elf.zone());
        assertEquals(ZoneType.MONSTER_ZONE, hidden.zone(), "un monstre face verso n'a pas de Type connu : il reste");
        assertTrue(d.events(DuelEvent.CardDestroyed.class).isEmpty(), "envoyés, pas détruits");
        assertTrue(rivalry.zone().isOnField() && rivalry.isFaceUp(), "Piège Continu");
    }

    @Test
    void rivalryRefusesFaceUpSummonsOfAnotherTypeButAllowsSets() {
        RealDuel d = new RealDuel();
        race(d, "Celtic Guardian", 0, MonsterRace.WARRIOR);
        CardInstance rivalry = d.setCard("Rivalry of Warlords", 0);
        CardInstance setElf = d.monster("Gemini Elf", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.grave("Lesser Dragon", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, rivalry);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, setElf.zone(), "une seule Type face recto : rien à envoyer");
        CardInstance mage = d.hand("Gemini Elf", 0);
        assertEquals(DuelEngine.E_SUMMON_FORBIDDEN, d.submit(0, new Action.NormalSummon(mage.uid, List.of())).errorKey(),
                "Invocation Normale d'un autre Type refusée");
        assertEquals(DuelEngine.E_SUMMON_FORBIDDEN, d.submit(0, new Action.FlipSummon(setElf.uid)).errorKey(),
                "Invocation Flip d'un autre Type refusée");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).isEmpty(), "Invocation Spéciale d'un autre Type refusée (seule cible : un Dragon)");
        d.ok(0, new Action.SetMonster(mage.uid, List.of()));
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, mage.position(), "la Pose reste permise");
    }

    @Test
    void rivalryAllowsTheSameTypeAndAnyTypeWithoutFaceUpMonsters() {
        RealDuel d = new RealDuel();
        CardInstance rivalry = d.setCard("Rivalry of Warlords", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, rivalry);
        d.settle();
        CardInstance mage = d.hand("Gemini Elf", 0);
        d.ok(0, new Action.NormalSummon(mage.uid, List.of()));
        d.settle();
        assertTrue(mage.isFaceUp(), "aucun monstre face recto : n'importe quel Type");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        CardInstance dm = d.grave("Dark Magician", 0);
        d.grave("Lesser Dragon", 0);
        var offer = d.offer(0, reborn).orElseThrow();
        assertTrue(offer.targetCandidates().contains(dm.uid), "même Type : permis");
        assertEquals(1, offer.targetCandidates().size(), "le Dragon n'est pas proposé");
    }

    @Test
    void rivalrySendsAMonsterFlippedByAnAttackAfterDamageCalculation() {
        RealDuel d = new RealDuel();
        race(d, "Celtic Guardian", 1, MonsterRace.WARRIOR);
        CardInstance wall = d.monster("Mystic Horseman", 1, BattlePosition.FACE_DOWN_DEFENSE);
        assertEquals(MonsterRace.BEAST, wall.data.monster().race());
        CardInstance rivalry = d.setCard("Rivalry of Warlords", 0);
        CardInstance attacker = d.monster("King Fog", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, rivalry);
        d.settle();
        int lp = d.lp(0);
        d.toBattle(3);                                   // pas de Battle Phase au 1er tour
        attack(d, 0, attacker, wall);
        assertEquals(ZoneType.GRAVEYARD, wall.zone(), "retourné face recto (Bête) : envoyé au Cimetière, sans choix");
        assertTrue(d.lp(0) < lp, "le combat a eu lieu avant (1000 ATK contre 1550 DEF)");
        assertEquals(ZoneType.MONSTER_ZONE, attacker.zone());
    }

    @Test
    void rivalryStopsApplyingWhenItLeavesTheField() {
        RealDuel d = new RealDuel();
        race(d, "Celtic Guardian", 0, MonsterRace.WARRIOR);
        CardInstance rivalry = d.setCard("Rivalry of Warlords", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, rivalry);
        d.settle();
        CardInstance mage = d.hand("Gemini Elf", 0);
        assertEquals(DuelEngine.E_SUMMON_FORBIDDEN, d.submit(0, new Action.NormalSummon(mage.uid, List.of())).errorKey());
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, rivalry);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, rivalry.zone());
        d.ok(0, new Action.NormalSummon(mage.uid, List.of()));
        d.settle();
        assertTrue(mage.isFaceUp() && mage.zone() == ZoneType.MONSTER_ZONE);
    }

    // ================================================================== Remove Brainwashing

    @Test
    void removeBrainwashingInResponseStopsChangeOfHeart() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Gemini Elf", 1);
        CardInstance rb = d.setCard("Remove Brainwashing", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance heart = d.hand("Change of Heart", 0);
        d.activate(0, heart, elf);
        windowFor(d, 1);
        d.activate(1, rb);
        d.settle();
        assertEquals(1, elf.controller(), "le contrôle ne peut plus changer");
        assertEquals(ZoneType.GRAVEYARD, heart.zone());
        CardInstance steal = d.hand("Snatch Steal", 0);
        CardInstance heart2 = d.hand("Change of Heart", 0);
        assertTrue(d.offer(0, steal).isEmpty(), "Snatch Steal ne peut pas être activée");
        assertTrue(d.offer(0, heart2).isEmpty(), "Change of Heart non plus");
    }

    @Test
    void removeBrainwashingReturnsControlUntilItLeavesTheField() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Gemini Elf", 1);
        CardInstance rb = d.setCard("Remove Brainwashing", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance heart = d.hand("Change of Heart", 0);
        d.activate(0, heart, elf);
        windowAfter(d, () -> heart.zone() == ZoneType.GRAVEYARD, 1);
        assertEquals(0, elf.controller(), "Change of Heart résolue");
        d.activate(1, rb);
        d.settle();
        assertEquals(1, elf.controller(), "rendu à son propriétaire");
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, rb);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, rb.zone());
        assertEquals(0, elf.controller(), "Change of Heart s'applique encore ce tour-ci");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1, elf.controller(), "puis revient à la fin du tour");
    }

    @Test
    void removeBrainwashingForgetsAControlEffectThatEndedMeanwhile() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Gemini Elf", 1);
        CardInstance rb = d.setCard("Remove Brainwashing", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance steal = d.hand("Snatch Steal", 0);
        d.activate(0, steal, elf);
        windowAfter(d, () -> steal.isFaceUp() && d.e.state().chain().isEmpty(), 1);
        assertEquals(0, elf.controller());
        d.activate(1, rb);
        d.settle();
        assertEquals(1, elf.controller());
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, steal);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, steal.zone(), "Snatch Steal partie : son effet de contrôle est fini");
        CardInstance mst2 = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst2, rb);
        d.settle();
        assertEquals(1, elf.controller(), "reste à son propriétaire");
    }

    @Test
    void removeBrainwashingRestoresAPermanentSwapAfterwards() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance theirs = d.monster("Gemini Elf", 1);
        CardInstance rb = d.setCard("Remove Brainwashing", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance swap = d.hand("Creature Swap", 0);
        d.activate(0, swap);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        pick(d, mine);
        pick(d, theirs);
        windowAfter(d, () -> swap.zone() == ZoneType.GRAVEYARD, 1);
        assertEquals(1, mine.controller());
        assertEquals(0, theirs.controller());
        d.activate(1, rb);
        d.settle();
        assertEquals(0, mine.controller(), "chacun récupère le sien");
        assertEquals(1, theirs.controller());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(0, mine.controller(), "toujours, au tour suivant");
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, rb);
        d.settle();
        assertEquals(1, mine.controller(), "Remove Brainwashing partie : l'échange s'applique de nouveau");
        assertEquals(0, theirs.controller());
    }

    @Test
    void removeBrainwashingLetsTheOwnerChooseWhatGoesToTheGraveyardWithoutRoom() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Gemini Elf", 1);
        CardInstance guardian = d.monster("Celtic Guardian", 1);
        CardInstance rb = d.setCard("Remove Brainwashing", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance heart = d.hand("Change of Heart", 0);
        d.activate(0, heart, elf);
        d.settle();
        CardInstance steal = d.hand("Snatch Steal", 0);
        d.activate(0, steal, guardian);
        windowAfter(d, () -> steal.isFaceUp() && d.e.state().chain().isEmpty(), 1);
        for (int i = 0; i < 4; i++) d.monster("Lesser Dragon", 1);           // 1 seule zone libre pour 2 monstres rendus
        d.activate(1, rb);
        d.passAll();
        PendingDecision.SelectCards q = question(d);
        assertEquals("ygocraft.select.brainwash_grave", q.promptKey());
        assertEquals(1, q.player(), "le propriétaire choisit (EDOPro)");
        assertEquals(Set.of(elf.uid, guardian.uid), Set.copyOf(q.candidates()));
        pick(d, elf);
        assertEquals(ZoneType.GRAVEYARD, elf.zone());
        assertEquals(1, guardian.controller(), "l'autre revient");
    }

    @Test
    void removeBrainwashingSwapsBackWhenBothFieldsAreFull() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance theirs = d.monster("Gemini Elf", 1);
        CardInstance rb = d.setCard("Remove Brainwashing", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance swap = d.hand("Creature Swap", 0);
        d.activate(0, swap);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        pick(d, mine);
        pick(d, theirs);
        windowAfter(d, () -> swap.zone() == ZoneType.GRAVEYARD, 1);
        for (int i = 0; i < 4; i++) { d.monster("Lesser Dragon", 0); d.monster("Lesser Dragon", 1); }
        d.activate(1, rb);
        d.settle();
        assertEquals(0, mine.controller(), "Terrains pleins : les deux reviennent ensemble");
        assertEquals(1, theirs.controller());
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone());
        assertEquals(ZoneType.MONSTER_ZONE, theirs.zone());
    }
}
