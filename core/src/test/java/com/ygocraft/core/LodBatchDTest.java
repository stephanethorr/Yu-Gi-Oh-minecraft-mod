package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.LodBatchBTest.question;
import static com.ygocraft.core.LodBatchBTest.untilOptionalTrigger;
import static com.ygocraft.core.LodBatchCTest.summon;
import static org.junit.jupiter.api.Assertions.*;

/**
 * LOD, lot D (24d-5) — les 19 derniers monstres à effet, avec les vraies données ({@link RealDuel}). Un test par
 * interaction particulière.
 */
class LodBatchDTest {

    /** Main Phase 1 du tour 3 (joueur 0), puis Battle Phase. */
    static void battle(RealDuel d, int turn) { d.toBattle(turn); }

    /** Ne garde que {@code n} cartes dans la main de {@code p} (les autres vont au Cimetière, hors du duel). */
    static void handSize(RealDuel d, int p, int n) {
        while (d.e.state().player(p).hand().size() > n)
            d.e.state().moveCard(d.e.state().player(p).hand().getFirst(), ZoneType.GRAVEYARD, p, -1);
    }

    /** Passe les fenêtres jusqu'à la fenêtre « pendant le calcul des dommages » où {@code p} a la priorité. */
    static void priorityBeforeCalculation(RealDuel d, int p) {
        for (int i = 0; i < 20; i++) {
            if (d.e.state().battleStep() == BattleStep.DAMAGE && d.e.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION
                    && d.decision() instanceof PendingDecision.RespondWindow w && w.player() == p) return;
            assertInstanceOf(PendingDecision.RespondWindow.class, d.decision(), "fenêtre attendue");
            d.ok(d.decision().player(), new Action.Pass());
        }
        fail("pas de priorité pour " + p + " avant le calcul des dommages");
    }

    // ------------------------------------------------------------------ Gray Wing

    @Test
    void grayWingDiscardsInMainPhase1ToAttackTwice() {
        RealDuel d = new RealDuel();
        CardInstance wing = d.monster("Gray Wing", 0);
        assertFalse(d.canUse(0, wing), "pas au 1er tour (pas de Battle Phase)");
        d.advanceTo(3, Phase.MAIN1);
        CardInstance fodder = d.e.state().player(0).hand().getFirst();
        d.activate(0, wing);
        PendingDecision.SelectCards cost = question(d);
        assertEquals("ygocraft.select.discard_cost", cost.promptKey());
        d.ok(0, new Action.Select(List.of(fodder.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fodder.zone());
        assertFalse(d.canUse(0, wing), "déjà appliqué ce tour-ci");
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.DeclareAttack(wing.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.ok(0, new Action.DeclareAttack(wing.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 2600, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(wing.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas de 3e attaque");
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.DeclareAttack(wing.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(wing.uid, Action.DeclareAttack.DIRECT)).accepted(), "seulement ce tour-là");
    }

    @Test
    void grayWingOnlyInMainPhase1() {
        RealDuel d = new RealDuel();
        CardInstance wing = d.monster("Gray Wing", 0);
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(d.canUse(0, wing));
    }

    // ------------------------------------------------------------------ Troop Dragon

    @Test
    void troopDragonCallsAnotherFromTheDeckWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance troop = d.monster("Troop Dragon", 0);
        CardInstance second = d.deck("Troop Dragon", 0);
        CardInstance elf = d.monster("Gemini Elf", 1);
        battle(d, 2);
        d.ok(1, new Action.DeclareAttack(elf.uid, troop.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, troop.zone());
        assertEquals(ZoneType.MONSTER_ZONE, second.zone(), "obligatoire");
        assertEquals(8000 - 1200, d.lp(0));
    }

    @Test
    void troopDragonDestroyedByAnEffectCallsNothing() {
        RealDuel d = new RealDuel();
        CardInstance troop = d.monster("Troop Dragon", 0);
        CardInstance second = d.deck("Troop Dragon", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, troop.zone());
        assertEquals(ZoneType.DECK, second.zone());
    }

    // ------------------------------------------------------------------ Serpentine Princess

    @Test
    void serpentinePrincessReturnedToTheDeckSummonsALevel3OrLower() {
        RealDuel d = new RealDuel();
        CardInstance princess = d.monster("Serpentine Princess", 0);
        CardInstance petit = d.deck("Petit Dragon", 0);
        CardInstance big = d.deck("Celtic Guardian", 0);
        d.activate(0, d.hand("Monster Recovery", 0), princess);
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.SelectCards s
                && s.promptKey().equals("ygocraft.select.special_summon")); i++) {
            switch (d.decision()) {
                case PendingDecision.RespondWindow w -> d.ok(w.player(), new Action.Pass());
                case PendingDecision.PlaceTrigger t -> d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
                case PendingDecision.SelectCards s -> d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
                default -> fail("inattendu : " + d.decision());
            }
        }
        PendingDecision.SelectCards pick = question(d);
        assertTrue(pick.candidates().contains(petit.uid));
        assertFalse(pick.candidates().contains(big.uid), "Niveau 4");
        assertFalse(pick.candidates().contains(princess.uid), "elle-même (Niveau 4)");
        d.ok(0, new Action.Select(List.of(petit.uid)));
        d.settle();
        assertEquals(ZoneType.DECK, princess.zone());
        assertEquals(ZoneType.MONSTER_ZONE, petit.zone());
    }

    @Test
    void serpentinePrincessReturnedFaceDownDoesNothing() {
        RealDuel d = new RealDuel();
        CardInstance princess = d.monster("Serpentine Princess", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance petit = d.deck("Petit Dragon", 0);
        d.activate(0, d.hand("Monster Recovery", 0), princess);
        d.settle();
        assertEquals(ZoneType.DECK, princess.zone());
        assertEquals(ZoneType.DECK, petit.zone(), "« this face-up card »");
    }

    // ------------------------------------------------------------------ Patrician of Darkness

    @Test
    void patricianChoosesWhichMonsterTheOpponentAttacks() {
        RealDuel d = new RealDuel();
        CardInstance patrician = d.monster("Patrician of Darkness", 0);
        CardInstance elf = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        battle(d, 2);
        d.ok(1, new Action.DeclareAttack(dragon.uid, patrician.uid));
        PendingDecision.SelectCards choice = question(d);
        assertEquals(0, choice.player(), "le contrôleur de Patrician choisit");
        assertEquals("ygocraft.select.attack_target", choice.promptKey());
        assertEquals(java.util.Set.of(patrician.uid, elf.uid), java.util.Set.copyOf(choice.candidates()));
        assertFalse(d.submit(1, new Action.Pass()).accepted(), "l'attaquant attend le choix");
        d.ok(0, new Action.Select(List.of(elf.uid)));
        assertEquals(elf.uid, d.events(DuelEvent.AttackDeclared.class).getLast().targetUid());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, elf.zone());
        assertEquals(ZoneType.MONSTER_ZONE, patrician.zone());
        assertEquals(8000, d.lp(0));
    }

    @Test
    void patricianDoesNotChooseForItsOwnControllerNorForDirectAttacks() {
        RealDuel d = new RealDuel();
        CardInstance patrician = d.monster("Patrician of Darkness", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        battle(d, 3);
        d.ok(0, new Action.DeclareAttack(patrician.uid, foe.uid));
        assertInstanceOf(PendingDecision.RespondWindow.class, d.decision(), "vous attaquez : pas de choix adverse");
        d.settle();
        RealDuel d2 = new RealDuel();
        d2.monster("Patrician of Darkness", 0);
        CardInstance rabbit = d2.monster("Inaba White Rabbit", 1);
        battle(d2, 2);
        d2.ok(1, new Action.DeclareAttack(rabbit.uid, Action.DeclareAttack.DIRECT));
        assertInstanceOf(PendingDecision.RespondWindow.class, d2.decision(), "attaque directe : rien à choisir");
    }

    // ------------------------------------------------------------------ Thunder Nyan Nyan

    @Test
    void thunderNyanNyanIsDestroyedByAFaceUpNonLightMonster() {
        RealDuel d = new RealDuel();
        CardInstance nyan = d.monster("Thunder Nyan Nyan", 0);
        CardInstance celtic = d.monster("Celtic Guardian", 0, BattlePosition.FACE_DOWN_DEFENSE);
        summon(d, 0, d.hand("Mystical Elf", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, nyan.zone(), "LIGHT, et un monstre face verso : elle reste");
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(celtic.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, nyan.zone(), "EARTH face recto : détruite");
    }

    // ------------------------------------------------------------------ Gradius' Option

    @Test
    void gradiusOptionCopiesTheSelectedGradiusAndLeavesWithIt() {
        RealDuel d = new RealDuel();
        CardInstance option = d.hand("Gradius' Option", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(option.uid, List.of(), -1)).accepted(), "pas de Gradius");
        assertFalse(d.submit(0, new Action.NormalSummon(option.uid, List.of())).accepted(), "ni Invocation Normale");
        CardInstance gradius = d.monster("Gradius", 0);
        d.ok(0, new Action.ProcedureSummon(option.uid, List.of(), -1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, option.zone());
        assertEquals(1200, d.e.effectiveAtk(option));
        assertEquals(800, d.e.effectiveDef(option));
        d.activate(0, d.hand("Axe of Despair", 0), gradius);
        d.settle();
        assertEquals(2200, d.e.effectiveAtk(option), "suit l'ATK actuelle du Gradius");
        CardInstance exiled = d.monster("Exiled Force", 0);
        d.activate(0, exiled, gradius);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, gradius.zone());
        assertEquals(ZoneType.GRAVEYARD, option.zone(), "le Gradius quitte le Terrain : détruite");
    }

    @Test
    void gradiusOptionCannotBeRevivedWithoutAProperSummonFirst() {
        RealDuel d = new RealDuel();
        CardInstance option = d.grave("Gradius' Option", 0);
        d.monster("Gradius", 0);
        CardInstance other = d.grave("Celtic Guardian", 0);
        assertEquals(List.of(other.uid), d.offer(0, d.hand("Monster Reborn", 0)).orElseThrow().targetCandidates());
        assertEquals(ZoneType.GRAVEYARD, option.zone());
    }

    // ------------------------------------------------------------------ Woodland Sprite

    @Test
    void woodlandSpriteSendsItsEquipCardFor500Damage() {
        RealDuel d = new RealDuel();
        CardInstance sprite = d.monster("Woodland Sprite", 0);
        assertFalse(d.canUse(0, sprite), "rien d'équipé");
        CardInstance axe = d.hand("Axe of Despair", 0);
        d.activate(0, axe, sprite);
        d.settle();
        d.activate(0, sprite);
        PendingDecision.SelectCards cost = question(d);
        assertEquals(List.of(axe.uid), cost.candidates());
        d.ok(0, new Action.Select(List.of(axe.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, axe.zone());
        assertEquals(8000 - 500, d.lp(1));
        assertEquals(900, d.e.effectiveAtk(sprite));
    }

    // ------------------------------------------------------------------ Airknight Parshath

    @Test
    void airknightParshathPiercesAndDraws() {
        RealDuel d = new RealDuel();
        CardInstance knight = d.monster("Airknight Parshath", 0);
        CardInstance wall = d.monster("Celtic Guardian", 1, BattlePosition.FACE_UP_DEFENSE);
        battle(d, 3);
        int hand = d.e.state().player(0).hand().size();
        d.ok(0, new Action.DeclareAttack(knight.uid, wall.uid));
        d.settle();
        assertEquals(8000 - 700, d.lp(1));
        assertEquals(hand + 1, d.e.state().player(0).hand().size());
    }

    // ------------------------------------------------------------------ Twin-Headed Behemoth

    @Test
    void twinHeadedBehemothComesBackOncePerDuelWith1000() {
        RealDuel d = new RealDuel();
        CardInstance behemoth = d.monster("Twin-Headed Behemoth", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        battle(d, 2);
        d.ok(1, new Action.DeclareAttack(dragon.uid, behemoth.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, behemoth.zone());
        PendingDecision.PlaceTrigger t = untilOptionalTrigger(d, behemoth, "behemoth", 2);
        assertNotNull(t, "proposé à l'End Phase");
        d.ok(0, new Action.Activate(behemoth.uid, "behemoth", List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, behemoth.zone());
        assertEquals(1000, d.e.effectiveAtk(behemoth));
        assertEquals(1000, d.e.effectiveDef(behemoth));
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(dragon.uid, behemoth.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, behemoth.zone());
        assertNull(untilOptionalTrigger(d, behemoth, "behemoth", 4), "une fois par Duel");
    }

    @Test
    void twinHeadedBehemothSentWithoutBeingDestroyedStaysInTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance behemoth = d.monster("Twin-Headed Behemoth", 0);
        CardInstance exiled = d.monster("Exiled Force", 0);
        d.activate(0, exiled, d.monster("Celtic Guardian", 1));          // Exiled Force : Sacrifiée, pas détruite
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, behemoth.zone());
        assertNotNull(untilOptionalTrigger(d, behemoth, "behemoth", 1), "détruit sur le Terrain par Dark Hole");
        assertNull(untilOptionalTrigger(d, exiled, "behemoth", 1));
    }

    // ------------------------------------------------------------------ Injection Fairy Lily

    @Test
    void injectionFairyLilyPays2000ForPlus3000DuringThatCalculationOnly() {
        RealDuel d = new RealDuel();
        CardInstance lily = d.monster("Injection Fairy Lily", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        battle(d, 2);
        d.ok(1, new Action.DeclareAttack(dragon.uid, lily.uid));
        priorityBeforeCalculation(d, 0);
        d.activate(0, lily, "injection");
        assertFalse(d.canUse(0, lily), "une fois par combat");
        d.settle();
        assertEquals(8000 - 2000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, dragon.zone(), "3400 contre 3000");
        assertEquals(8000 - 400, d.lp(1));
        assertEquals(400, d.e.effectiveAtk(lily), "seulement pendant ce calcul des dommages");
    }

    @Test
    void injectionFairyLilyNotOutsideItsOwnBattle() {
        RealDuel d = new RealDuel();
        CardInstance lily = d.monster("Injection Fairy Lily", 0);
        d.monster("Celtic Guardian", 0);
        assertFalse(d.canUse(0, lily));
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance celtic = d.e.state().player(0).monsters().stream().filter(m -> m != lily).findFirst().orElseThrow();
        battle(d, 2);
        d.ok(1, new Action.DeclareAttack(foe.uid, celtic.uid));
        while (d.decision() instanceof PendingDecision.RespondWindow w) {
            assertFalse(d.canUse(0, lily), "Lily ne combat pas");
            d.ok(w.player(), new Action.Pass());
        }
        assertEquals(ZoneType.GRAVEYARD, celtic.zone());
    }

    // ------------------------------------------------------------------ Spirits

    @Test
    void maharaghiLooksAtTheTopCardBeforeTheNextDraw() {
        RealDuel d = new RealDuel();
        CardInstance maharaghi = d.hand("Maharaghi", 0);
        summon(d, 0, maharaghi);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, maharaghi.zone(), "Spirit : retour en main");
        CardInstance marked = d.e.state().moveCard(d.hand("Blue-Eyes White Dragon", 0), ZoneType.DECK, 0, 0);   // dessus du Deck
        for (int i = 0; i < 60 && !(d.decision() instanceof PendingDecision.SelectCards s && s.promptKey().equals("ygocraft.select.maharaghi")); i++) {
            if (d.e.state().turnNumber() > 3) fail("Maharaghi n'a rien proposé");
            switch (d.decision()) {
                case PendingDecision.OpenGameState o -> d.ok(o.player(), new Action.NextPhase());
                case PendingDecision.RespondWindow w -> d.ok(w.player(), new Action.Pass());
                case PendingDecision.PlaceTrigger t -> d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
                case PendingDecision.SelectCards s -> d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
                case PendingDecision.DiscardExcess x -> d.ok(x.player(), new Action.Discard(x.handUids().subList(0, x.count())));
                default -> fail("inattendu : " + d.decision());
            }
        }
        assertEquals(3, d.e.state().turnNumber());
        assertEquals(Phase.DRAW, d.e.state().phase(), "avant la pioche");
        PendingDecision.SelectCards look = question(d);
        List<CardInstance> deck = d.e.state().player(0).deck();
        CardInstance next = deck.get(1);
        assertEquals(List.of(marked.uid), look.candidates());
        assertEquals(marked.data.id(), look.shownIds().getFirst(), "le joueur voit la carte");
        d.ok(0, new Action.Select(List.of(marked.uid)));
        d.settle();
        assertEquals("Blue-Eyes White Dragon", d.e.state().player(0).deck().getLast().data.name(), "en dessous du Deck");
        assertEquals(ZoneType.HAND, next.zone(), "pioche la suivante");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals("Blue-Eyes White Dragon", d.e.state().player(0).deck().getLast().data.name(), "une seule fois");
    }

    @Test
    void inabaWhiteRabbitOnlyAttacksDirectly() {
        RealDuel d = new RealDuel();
        CardInstance rabbit = d.monster("Inaba White Rabbit", 0);
        CardInstance foe = d.monster("Kagemusha of the Blue Flame", 1);
        battle(d, 3);
        assertFalse(d.submit(0, new Action.DeclareAttack(rabbit.uid, foe.uid)).accepted(), "pas un monstre");
        d.ok(0, new Action.DeclareAttack(rabbit.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 700, d.lp(1));
    }

    @Test
    void susaSoldierHalvesTheDamageItInflicts() {
        RealDuel d = new RealDuel();
        CardInstance susa = d.monster("Susa Soldier", 0);
        CardInstance foe = d.monster("Kagemusha of the Blue Flame", 1);
        battle(d, 3);
        d.ok(0, new Action.DeclareAttack(susa.uid, foe.uid));
        d.settle();
        assertEquals(8000 - 600, d.lp(1), "(2000 - 800) / 2");
        RealDuel d2 = new RealDuel();
        CardInstance susa2 = d2.monster("Susa Soldier", 0);
        CardInstance dragon = d2.monster("Blue-Eyes White Dragon", 1);
        battle(d2, 2);
        d2.ok(1, new Action.DeclareAttack(dragon.uid, susa2.uid));
        d2.settle();
        assertEquals(8000 - 1000, d2.lp(0), "dommages subis : non divisés");
    }

    @Test
    void yamataDragonDrawsUntilFiveCards() {
        RealDuel d = new RealDuel();
        CardInstance yamata = d.monster("Yamata Dragon", 0);
        battle(d, 3);
        handSize(d, 0, 2);
        d.ok(0, new Action.DeclareAttack(yamata.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(5, d.e.state().player(0).hand().size());
    }

    @Test
    void otohimeChangesAnOpponentsBattlePosition() {
        RealDuel d = new RealDuel();
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance otohime = d.hand("Otohime", 0);
        summon(d, 0, otohime);
        PendingDecision.PlaceTrigger t = untilOptionalTrigger(d, otohime, "tide", 1);
        assertNotNull(t);
        assertEquals(List.of(dragon.uid), t.trigger().targetCandidates());
        d.ok(0, new Action.Activate(otohime.uid, "tide", List.of(dragon.uid)));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, dragon.position());
    }

    @Test
    void hinoKaguTsuchiEmptiesTheOpponentsHandBeforeTheirNextDraw() {
        RealDuel d = new RealDuel();
        CardInstance hino = d.monster("Hino-Kagu-Tsuchi", 0);
        battle(d, 3);
        d.ok(0, new Action.DeclareAttack(hino.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 2800, d.lp(1));
        List<CardInstance> hand = List.copyOf(d.e.state().player(1).hand());
        assertFalse(hand.isEmpty());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, d.e.state().player(1).hand().size(), "toute la main défaussée, puis la pioche");
        for (CardInstance c : hand) assertEquals(ZoneType.GRAVEYARD, c.zone());
    }

    @Test
    void asuraPriestAttacksEachOpponentMonsterOnce() {
        RealDuel d = new RealDuel();
        CardInstance asura = d.monster("Asura Priest", 0);
        CardInstance wall = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance small = d.monster("Kagemusha of the Blue Flame", 1);
        battle(d, 3);
        d.ok(0, new Action.DeclareAttack(asura.uid, wall.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, wall.zone(), "1700 contre 2000 DEF");
        assertFalse(d.submit(0, new Action.DeclareAttack(asura.uid, wall.uid)).accepted(), "une fois chacun");
        d.ok(0, new Action.DeclareAttack(asura.uid, small.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, small.zone());
        assertFalse(d.submit(0, new Action.DeclareAttack(asura.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas d'attaque directe ensuite");
        assertEquals(8000 - 900, d.lp(1));
        assertEquals(8000 - 300, d.lp(0));
    }

    @Test
    void asuraPriestAttacksDirectlyOnlyAsItsOnlyAttack() {
        RealDuel d = new RealDuel();
        CardInstance asura = d.monster("Asura Priest", 0);
        battle(d, 3);
        d.ok(0, new Action.DeclareAttack(asura.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(asura.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertEquals(8000 - 1700, d.lp(1));
    }

    @Test
    void fushiNoToriGainsTheBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance fushi = d.monster("Fushi No Tori", 0);
        battle(d, 3);
        d.ok(0, new Action.DeclareAttack(fushi.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
        assertEquals(8000 + 1200, d.lp(0));
    }

    @Test
    void greatLongNoseMakesTheOpponentSkipTheirNextBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance nose = d.monster("Great Long Nose", 0);
        battle(d, 3);
        d.ok(0, new Action.DeclareAttack(nose.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1900, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "Battle Phase sautée");
        assertNotEquals(Phase.MAIN2, d.e.state().phase(), "donc pas de Main Phase 2");
        d.toBattle(6);                                                  // seulement la prochaine
    }

    @Test
    void lodSpiritsReturnAndCannotBeSpecialSummoned() {
        for (String name : List.of("Maharaghi", "Inaba White Rabbit", "Susa Soldier", "Otohime", "Asura Priest", "Fushi No Tori")) {
            RealDuel d = new RealDuel();
            CardInstance spirit = d.hand(name, 0);
            summon(d, 0, spirit);
            d.settle();
            d.advanceTo(2, Phase.MAIN1);
            assertEquals(ZoneType.HAND, spirit.zone(), name);
            RealDuel d2 = new RealDuel();
            d2.grave(name, 0);
            CardInstance other = d2.grave("Celtic Guardian", 0);
            assertEquals(List.of(other.uid), d2.offer(0, d2.hand("Monster Reborn", 0)).orElseThrow().targetCandidates(), name);
        }
    }

    @Test
    void allLodBatchDCardsAreScripted() {
        for (long id : new long[]{29618570L, 55013285L, 71829750L, 19153634L, 70797118L, 14291024L, 6979239L, 18036057L, 43586926L,
                40695128L, 77084837L, 40473581L, 76862289L, 39751093L, 75745607L, 2134346L, 38538445L, 79575620L, 2356994L})
            assertTrue(com.ygocraft.cards.lod.LodScripts.SCRIPTED.contains(id), "non scriptée : " + id);
    }
}
