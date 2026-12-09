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

import static com.ygocraft.core.MfcBatchATest.equip;
import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PgdBatchATest.faceUpSpell;
import static com.ygocraft.core.PgdBatchATest.hand;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/** DCR, lot A (24g-2) — 13 Magies, avec les vraies données ({@link RealDuel}). */
class DcrBatchATest {

    /** Joue toute la chaîne jusqu'à ce que le déclencheur de {@code card} soit proposé ; false s'il ne l'est jamais. */
    static boolean triggerOffered(RealDuel d, CardInstance card) {
        for (int i = 0; i < 200; i++) {
            switch (d.decision()) {
                case PendingDecision.PlaceTrigger t when t.trigger().uid() == card.uid -> { return true; }
                case PendingDecision.PlaceTrigger t -> d.ok(t.player(), t.optional() ? new Action.Pass()
                        : new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), t.trigger().targetCandidates().subList(0, t.trigger().minTargets())));
                case PendingDecision.RespondWindow w -> d.ok(w.player(), new Action.Pass());
                case PendingDecision.SelectCards x -> d.ok(x.player(), new Action.Select(x.candidates().subList(0, x.min())));
                default -> { return false; }
            }
        }
        return false;
    }

    // ================================================================== Magie Continue

    @Test
    void preciousCardsFromBeyondDrawsTwoForATwoTributeSummonOnly() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Celtic Guardian", 0);
        CardInstance b = d.monster("Mystical Elf", 0);
        CardInstance c = d.monster("Petit Angel", 0);
        d.advanceTo(1, Phase.MAIN1);
        faceUpSpell(d, "Precious Cards from Beyond", 0);
        CardInstance skull = d.hand("Summoned Skull", 0);
        int before = hand(d, 0);
        d.ok(0, new Action.NormalSummon(skull.uid, List.of(c.uid)));
        d.settle();
        assertEquals(before - 1, hand(d, 0), "1 seul Sacrifice : pas de pioche");

        RealDuel d2 = new RealDuel();
        a = d2.monster("Celtic Guardian", 0);
        b = d2.monster("Mystical Elf", 0);
        d2.advanceTo(1, Phase.MAIN1);
        faceUpSpell(d2, "Precious Cards from Beyond", 0);
        CardInstance blue = d2.hand("Blue-Eyes White Dragon", 0);
        before = hand(d2, 0);
        d2.ok(0, new Action.NormalSummon(blue.uid, List.of(a.uid, b.uid)));
        d2.settle();
        assertEquals(before - 1 + 2, hand(d2, 0), "2 Sacrifices : pioche 2");
    }

    // ================================================================== Magies d'Équipement

    @Test
    void butterflyDaggerReturnsToHandWhenDestroyedWhileEquipped() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance elma = equip(d, "Butterfly Dagger - Elma", 0, celtic);
        assertEquals(1700, d.e.effectiveAtk(celtic));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), elma);
        assertTrue(triggerOffered(d, elma), "détruite pendant qu'elle équipe : proposé");
        d.ok(0, new Action.Activate(elma.uid, "return", List.of()));
        d.settle();
        assertEquals(ZoneType.HAND, elma.zone());
        assertEquals(1400, d.e.effectiveAtk(celtic));
    }

    @Test
    void butterflyDaggerDestroyedBecauseItsMonsterLeftDoesNotReturn() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance elma = equip(d, "Butterfly Dagger - Elma", 0, celtic);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));
        assertFalse(triggerOffered(d, elma), "détruite par la règle (monstre parti) : rien");
        assertEquals(ZoneType.GRAVEYARD, celtic.zone());
        assertEquals(ZoneType.GRAVEYARD, elma.zone());
    }

    @Test
    void shootingStarBowLowersAtkAndAttacksDirectly() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.monster("Gemini Elf", 1);
        d.advanceTo(3, Phase.MAIN1);
        equip(d, "Shooting Star Bow - Ceal", 0, celtic);
        assertEquals(400, d.e.effectiveAtk(celtic));
        d.toBattle(3);
        attack(d, 0, celtic, null);
        assertEquals(8000 - 400, d.lp(1));
    }

    @Test
    void gravityAxeFreezesTheOpponentsPositionsButNotYours() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance elf = d.monster("Gemini Elf", 1);
        CardInstance hidden = d.monster("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, "Gravity Axe - Grarl", 0, celtic);
        assertEquals(1900, d.e.effectiveAtk(celtic));
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.ChangePosition(elf.uid)).accepted(), "changement de position refusé");
        assertFalse(d.submit(1, new Action.FlipSummon(hidden.uid)).accepted(), "Invocation Flip refusée");
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.ChangePosition(celtic.uid));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, celtic.position(), "vos monstres changent normalement");
    }

    @Test
    void wickedBreakingFlambergeSendsACardAndNegatesBattleVictims() {
        RealDuel d = new RealDuel();
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance sangan = d.monster("Sangan", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance fodder = d.hand("Celtic Guardian", 0);
        CardInstance baou = d.hand("Wicked-Breaking Flamberge - Baou", 0);
        d.activate(0, baou, skull);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fodder.zone(), "envoyée au Cimetière comme coût");
        assertTrue(d.events(DuelEvent.CardDiscarded.class).isEmpty(), "un envoi, pas une défausse");
        assertEquals(3000, d.e.effectiveAtk(skull));
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(skull.uid, sangan.uid));
        assertFalse(triggerOffered(d, sangan), "effet de Sangan annulé");
        assertEquals(ZoneType.GRAVEYARD, sangan.zone());
    }

    @Test
    void rodOfSilenceNegatesAndDestroysASpellTargetingTheEquippedMonster() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, "Rod of Silence - Kay'est", 0, celtic);
        assertEquals(1700, d.e.effectiveDef(celtic));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance moon = d.hand("Book of Moon", 1);
        d.activate(1, moon, celtic);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, celtic.position(), "Book of Moon annulée");
        assertEquals(ZoneType.GRAVEYARD, moon.zone());
        assertTrue(d.events(DuelEvent.CardDestroyed.class).stream().anyMatch(e -> e.uid() == moon.uid), "et détruite");
    }

    @Test
    void twinSwordsCostACardLowerAtkAndGiveTwoAttacks() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Gemini Elf", 0);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance fodder = d.hand("Celtic Guardian", 0);
        d.activate(0, d.hand("Twin Swords of Flashing Light - Tryce", 0), elf);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fodder.zone());
        assertEquals(1400, d.e.effectiveAtk(elf));
        d.toBattle(3);
        attack(d, 0, elf, null);
        attack(d, 0, elf, null);
        assertEquals(8000 - 2800, d.lp(1), "deux attaques directes");
    }

    @Test
    void rodOfTheMindsEyeMakesBattleDamageAThousand() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance celtic = d.monster("Celtic Guardian", 1);
        d.advanceTo(3, Phase.MAIN1);
        equip(d, "Rod of the Mind's Eye", 0, elf);
        CardInstance rod2 = d.hand("Rod of the Mind's Eye", 0);
        d.activate(0, rod2, skull);
        d.settle();
        d.toBattle(3);
        attack(d, 0, skull, celtic);
        assertEquals(8000 - 1000, d.lp(1), "1100 devient 1000");
        attack(d, 0, elf, null);
        assertEquals(8000 - 2000, d.lp(1), "800 devient 1000");
    }

    @Test
    void cestusOfDaglaOnlyEquipsFairiesAndGainsTheDamage() {
        RealDuel d = new RealDuel();
        d.monster("Celtic Guardian", 0);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance cestus = d.hand("Cestus of Dagla", 0);
        assertTrue(d.offer(0, cestus).isEmpty(), "pas d'Elfe : pas de cible");
        CardInstance angel = d.monster("Petit Angel", 0);
        d.activate(0, cestus, angel);
        d.settle();
        assertEquals(1100, d.e.effectiveAtk(angel));
        d.toBattle(3);
        attack(d, 0, angel, null);
        assertEquals(8000 - 1100, d.lp(1));
        assertEquals(8000 + 1100, d.lp(0), "gagne les dommages infligés");
    }

    // ================================================================== Magies Normales

    @Test
    void fairyOfTheSpringReturnsAnEquipThatCannotBeActivatedThisTurn() {
        RealDuel d = new RealDuel();
        d.monster("Celtic Guardian", 0);
        CardInstance sword = d.grave("Legendary Sword", 0);
        d.grave("Pot of Greed", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance fairy = d.hand("Fairy of the Spring", 0);
        assertEquals(1, d.offer(0, fairy).orElseThrow().targetCandidates().size(), "seulement une Magie d'Équipement");
        d.activate(0, fairy, sword);
        d.settle();
        assertEquals(ZoneType.HAND, sword.zone());
        assertTrue(d.offer(0, sword).isEmpty(), "pas activable ce tour-ci");
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.offer(0, sword).isPresent(), "activable au tour suivant");
    }

    @Test
    void tokenThanksgivingDestroysEveryTokenForEightHundredEach() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance thanks = d.hand("Token Thanksgiving", 0);
        assertTrue(d.offer(0, thanks).isEmpty(), "aucun Jeton");
        CardInstance t1 = d.e.state().createToken(com.ygocraft.cards.mfc.MfcScripts.WICKED_PLANT_TOKEN, 0, 0);
        CardInstance t2 = d.e.state().createToken(com.ygocraft.cards.mfc.MfcScripts.WICKED_PLANT_TOKEN, 1, 0);
        t1.setPosition(BattlePosition.FACE_UP_ATTACK);
        t2.setPosition(BattlePosition.FACE_UP_DEFENSE);
        CardInstance celtic = d.monster("Celtic Guardian", 1);
        d.activate(0, thanks);
        d.settle();
        assertTrue(d.e.state().monstersOnField().stream().noneMatch(CardInstance::isToken), "Jetons détruits");
        assertEquals(ZoneType.MONSTER_ZONE, celtic.zone(), "les autres monstres restent");
        assertEquals(8000 + 1600, d.lp(0));
    }

    @Test
    void spellReproductionSendsTwoSpellsForOneFromTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance pot = d.grave("Pot of Greed", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 0);
        CardInstance fissure = d.hand("Fissure", 0);
        d.hand("Celtic Guardian", 0);                                   // pas une Magie : jamais proposée
        d.activate(0, d.hand("Spell Reproduction", 0));
        PendingDecision.SelectCards q = LodBatchBTest.question(d);
        assertEquals(2, q.candidates().size(), "seulement les Magies de la main");
        pick(d, hole, fissure);
        pick(d, pot);                                                   // cible choisie après le coût
        d.settle();
        assertEquals(ZoneType.HAND, pot.zone());
        assertEquals(ZoneType.GRAVEYARD, hole.zone());
        assertEquals(ZoneType.GRAVEYARD, fissure.zone());
    }

    @Test
    void draggedDownIntoTheGraveDiscardsOneChosenCardFromEachHandThenBothDraw() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance mine = d.hand("Celtic Guardian", 0);
        CardInstance theirs = d.hand("Gemini Elf", 1);
        int h0 = hand(d, 0), h1 = hand(d, 1);
        d.activate(0, d.hand("Dragged Down into the Grave", 0));
        d.passAll();
        PendingDecision.SelectCards q = LodBatchBTest.question(d);
        assertEquals(0, q.player(), "vous choisissez d'abord, dans la main adverse");
        pick(d, theirs);
        assertEquals(1, LodBatchBTest.question(d).player());
        pick(d, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, mine.zone());
        assertEquals(ZoneType.GRAVEYARD, theirs.zone());
        assertEquals(2, d.events(DuelEvent.CardDiscarded.class).size(), "défaussées");
        assertEquals(h0, hand(d, 0), "−1 défaussée +1 piochée");
        assertEquals(h1, hand(d, 1));
    }
}
