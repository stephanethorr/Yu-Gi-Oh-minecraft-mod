package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.TdgsKit.pick;
import static com.ygocraft.core.PhswCTest.clean;
import static com.ygocraft.core.PhswCTest.xyz;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** GAOV, lot C : Hiératiques et cartes diverses. */
class GaovCTest {

    private static final String NORMAL = "Alexandrite Dragon", BIG = "Blue-Eyes White Dragon";

    /** Passe les fenêtres et répond : position = Attaque, sinon les cartes voulues. */
    static void answer(RealDuel d, CardInstance... picks) {
        var wanted = new java.util.ArrayList<>(java.util.Arrays.stream(picks).map(c -> c.uid).toList());
        for (int i = 0; i < 40; i++) {
            d.passAll();
            if (!(d.decision() instanceof PendingDecision.SelectCards q)) break;
            List<Integer> chosen = q.optionKeys().isEmpty() ? wanted.stream().filter(q.candidates()::contains).limit(q.max()).toList() : List.of(0);
            assertTrue(chosen.size() >= q.min(), () -> "choix non prévu : " + q);
            wanted.removeAll(chosen);
            d.ok(q.player(), new Action.Select(chosen));
        }
        assertTrue(wanted.isEmpty(), () -> "jamais demandé : " + wanted);
    }

    /** ATK/DEF 0 et Monstre Dragon Normal. */
    private static void assertZeroed(RealDuel d, CardInstance c) {
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertEquals(0, d.atk(c));
        assertEquals(0, d.e.effectiveDef(now(d, c)));
    }

    @Test
    void nuitSummonsADragonNormalWhenTargetedOnceATurn() {
        RealDuel d = clean(3);
        CardInstance nuit = d.monster("Hieratic Dragon of Nuit", 0), a = d.deck(NORMAL, 0), b = d.deck(BIG, 0);
        CardInstance mst = d.setCard("Compulsory Evacuation Device", 1);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.windowFor(1);
        d.activate(1, mst, nuit);
        fire(d, nuit, "call");
        answer(d, a);
        d.settle();
        assertZeroed(d, a);
        assertEquals(ZoneType.HAND, zone(d, nuit), "le Piège se résout quand même");
    }

    @Test
    void nuitIgnoresTargetsOfOtherCards() {
        RealDuel d = clean(3);
        CardInstance nuit = d.monster("Hieratic Dragon of Nuit", 0), ox = d.monster("Battle Ox", 0);
        d.deck(NORMAL, 0);
        CardInstance evac = d.setCard("Compulsory Evacuation Device", 1);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.windowFor(1);
        d.activate(1, evac, ox);
        d.settle();
        assertNull(d.onField(0, NORMAL));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, nuit));
    }

    @Test
    void gebebSummonsOnKillAndOnTribute() {
        RealDuel d = clean(3);
        CardInstance gebeb = d.monster("Hieratic Dragon of Gebeb", 0), a = d.deck(NORMAL, 0), ox = d.monster("Battle Ox", 1);
        attack(d, gebeb, ox);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));
        assertZeroed(d, a);
    }

    @Test
    void gebebTributedBringsAHieraticNormalFromTheGraveyard() {
        RealDuel d = clean(3);
        CardInstance gebeb = d.monster("Hieratic Dragon of Gebeb", 0), seal = d.grave("Hieratic Seal of the Dragon King", 0);
        CardInstance convoc = d.deck("Hieratic Dragon of Su", 0);
        CardInstance banish = d.setCard("Hieratic Seal of Banishment", 0), ox = d.monster("Battle Ox", 1);
        d.activate(0, banish, ox);
        answer(d, gebeb);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, ox));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, seal));
        assertEquals(ZoneType.DECK, zone(d, convoc), "pas un Hiératique Normal");
    }

    @Test
    void destructionDoesNotCountAsTribute() {
        RealDuel d = clean(3);
        d.monster("Hieratic Dragon of Gebeb", 0);
        CardInstance seal = d.grave("Hieratic Seal of the Dragon King", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, seal));
    }

    @Test
    void esetNormalSummonsWithoutTributeAndCopiesLevels() {
        RealDuel d = clean(3);
        CardInstance eset = d.hand("Hieratic Dragon of Eset", 0), dragon = d.monster(BIG, 0);
        normal(d, 0, eset);
        d.settle();
        assertEquals(1000, d.atk(eset));
        CardInstance gebeb = d.monster("Hieratic Dragon of Gebeb", 0);
        d.activate(0, eset, dragon);
        d.passAll();
        assertEquals(8, d.e.effectiveLevel(now(d, eset)));
        assertEquals(8, d.e.effectiveLevel(now(d, gebeb)));
        assertFalse(d.canUse(0, eset), "une fois par tour");
        d.endTurn();
        assertEquals(4, d.e.effectiveLevel(now(d, gebeb)));
        assertEquals(1000, d.atk(eset));
    }

    @Test
    void esetTributeSummonedKeepsItsAtk() {
        RealDuel d = clean(3);
        CardInstance eset = d.hand("Hieratic Dragon of Eset", 0), ox = d.monster("Battle Ox", 0);
        normal(d, 0, eset, ox);
        d.settle();
        assertEquals(1900, d.atk(eset));
    }

    @Test
    void nebthetIsSummonedByTributingAndDestroysAMonsterFromHandCost() {
        RealDuel d = clean(3);
        CardInstance neb = d.hand("Hieratic Dragon of Nebthet", 0), gebeb = d.monster("Hieratic Dragon of Gebeb", 0);
        CardInstance su = d.hand("Hieratic Dragon of Su", 0), ox = d.monster("Battle Ox", 1);
        CardInstance a = d.deck(NORMAL, 0);
        assertFalse(tryProcedure(d, 0, neb), "il faut un Sacrifice");
        procedure(d, 0, neb, gebeb);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, neb));
        assertEquals(ZoneType.GRAVEYARD, zone(d, gebeb));
        d.activate(0, neb, ox);
        answer(d, su);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));
        assertEquals(ZoneType.GRAVEYARD, zone(d, su));
        assertZeroed(d, a);
    }

    @Test
    void suDestroysABackrowAndNeedsAnotherHieratic() {
        RealDuel d = clean(3);
        CardInstance su = d.monster("Hieratic Dragon of Su", 0), trap = d.setCard("Trap Hole", 1);
        assertFalse(d.canUse(0, su), "elle-même ne compte pas");
        CardInstance nuit = d.hand("Hieratic Dragon of Nuit", 0);
        d.activate(0, su, trap);
        answer(d, nuit);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.GRAVEYARD, zone(d, nuit));
    }

    @Test
    void tefnuitSpecialSummonsIntoAnEmptyFieldAndCannotAttack() {
        RealDuel d = clean(3);
        CardInstance tef = d.hand("Hieratic Dragon of Tefnuit", 0);
        assertFalse(tryProcedure(d, 0, tef), "l'adversaire n'a pas de monstre");
        d.monster("Battle Ox", 1);
        procedure(d, 0, tef);
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(tef.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void asarBanishesTwoAndTributesInsteadOfBeingDestroyed() {
        RealDuel d = clean(3);
        CardInstance asar = d.hand("Hieratic Dragon of Asar", 0), light = d.grave("Hieratic Dragon of Nuit", 0);
        assertFalse(tryProcedure(d, 0, asar), "il manque un Dragon Normal");
        CardInstance norm = d.grave("Luster Dragon", 0);
        procedure(d, 0, asar, light, norm);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, light));
        assertEquals(ZoneType.BANISHED, zone(d, norm));
    }

    @Test
    void asarTributesAHieraticWhenItWouldBeDestroyed() {
        RealDuel d = clean(3);
        CardInstance asar = d.monster("Hieratic Dragon of Asar", 0), gebeb = d.monster("Hieratic Dragon of Gebeb", 0);
        CardInstance hole = d.setCard("Sakuretsu Armor", 1);
        attack(d, asar, null);
        d.untilOffered(1, hole);
        d.activate(1, hole, asar);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(List.of(gebeb.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, asar));
        assertEquals(ZoneType.GRAVEYARD, zone(d, gebeb));
    }

    @Test
    void asarTributesInBattleToo() {
        RealDuel d = clean(3);
        CardInstance asar = d.monster("Hieratic Dragon of Asar", 0), gebeb = d.monster("Hieratic Dragon of Gebeb", 0);
        CardInstance big = d.monster(BIG, 1);
        attack(d, asar, big);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        d.ok(0, new Action.Select(List.of(gebeb.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, asar));
        assertEquals(ZoneType.GRAVEYARD, zone(d, gebeb));
        assertEquals(7600, d.lp(0));
    }

    @Test
    void sutekhOnlyByBanishingThreeNormalDragonsThenBanishesADragonToDestroy() {
        RealDuel d = clean(3);
        CardInstance sutekh = d.hand("Hieratic Dragon of Sutekh", 0);
        CardInstance a = d.grave(NORMAL, 0), b = d.grave(BIG, 0);
        assertFalse(tryNormal(d, 0, sutekh));
        assertFalse(tryProcedure(d, 0, sutekh), "il en faut 3");
        CardInstance c = d.grave("Luster Dragon", 0);
        d.activate(0, d.hand("Monster Reborn", 0), a);
        d.passAll();
        d.settle();
        CardInstance e = d.grave("Baby Dragon", 0);
        procedure(d, 0, sutekh, b, c, e);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sutekh));
        CardInstance fodder = d.grave("Hieratic Dragon of Nuit", 0), trap = d.setCard("Trap Hole", 1);
        d.activate(0, sutekh, trap);
        answer(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.BANISHED, zone(d, fodder));
    }

    @Test
    void sutekhCannotBeRebornUnlessProperlySummoned() {
        RealDuel d = clean(3);
        CardInstance sutekh = d.grave("Hieratic Dragon of Sutekh", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn), "" + sutekh);
    }

    @Test
    void atumSummonsAZeroedDragonAndCannotAttack() {
        RealDuel d = clean(3);
        CardInstance atum = extra(d, "Hieratic Dragon King of Atum", 0), big = d.deck(BIG, 0);
        xyz(d, atum, d.monster("Hieratic Dragon of Su", 0), d.monster("Hieratic Dragon of Tefnuit", 0));
        assertEquals(2, now(d, atum).overlayUnits().size());
        d.activate(0, atum);
        answer(d, now(d, atum).overlayUnits().getFirst(), big);
        d.settle();
        assertZeroed(d, big);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(atum.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        assertTrue(d.submit(0, new Action.DeclareAttack(atum.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void heliopolisTributesAndDestroysAsMany() {
        RealDuel d = clean(3);
        CardInstance helio = extra(d, "Hieratic Sun Dragon Overlord of Heliopolis", 0);
        xyz(d, helio, d.monster(BIG, 0), d.monster(BIG, 0));
        CardInstance h1 = d.hand("Hieratic Dragon of Gebeb", 0), h2 = d.hand("Hieratic Dragon of Nuit", 0);
        CardInstance t = d.setCard("Trap Hole", 1), ox = d.monster("Battle Ox", 1);
        d.activate(0, helio);
        d.ok(0, new Action.Select(List.of(now(d, helio).overlayUnits().getFirst().uid)));
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(List.of(h1.uid, h2.uid)));
        q = (PendingDecision.SelectCards) d.decision();
        assertFalse(q.candidates().contains(h1.uid));
        d.ok(0, new Action.Select(List.of(t.uid, ox.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, t));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));
        assertEquals(ZoneType.GRAVEYARD, zone(d, h1));
        assertEquals(1, now(d, helio).overlayUnits().size());
        assertFalse(d.canUse(0, helio), "une fois par tour");
    }

    @Test
    void heliopolisMayTributeItself() {
        RealDuel d = clean(3);
        CardInstance helio = extra(d, "Hieratic Sun Dragon Overlord of Heliopolis", 0);
        xyz(d, helio, d.monster(BIG, 0), d.monster(BIG, 0));
        CardInstance ox = d.monster("Battle Ox", 1);
        d.activate(0, helio);
        d.ok(0, new Action.Select(List.of(now(d, helio).overlayUnits().getFirst().uid)));
        d.passAll();
        d.ok(0, new Action.Select(List.of(helio.uid)));
        d.ok(0, new Action.Select(List.of(ox.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, helio));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));
    }

    @Test
    void convocationSearchesOnlyHieraticMonsters() {
        RealDuel d = clean(3);
        CardInstance c = d.hand("Hieratic Seal of Convocation", 0);
        assertFalse(d.canUse(0, c));
        CardInstance su = d.deck("Hieratic Dragon of Su", 0);
        d.deck("Hieratic Seal of Supremacy", 0);
        d.activate(0, c);
        answer(d, su);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, su));
    }

    @Test
    void supremacySummonsAHieraticFromHand() {
        RealDuel d = clean(3);
        CardInstance seal = d.hand("Hieratic Seal of Supremacy", 0);
        assertFalse(d.canUse(0, seal));
        CardInstance su = d.hand("Hieratic Dragon of Su", 0);
        d.activate(0, seal);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, su));
    }

    @Test
    void banishmentNeedsAHieraticOnTheField() {
        RealDuel d = clean(3);
        CardInstance ban = d.setCard("Hieratic Seal of Banishment", 0), ox = d.monster("Battle Ox", 1);
        d.hand("Hieratic Dragon of Su", 0);
        assertFalse(d.canUse(0, ban), "la main ne suffit pas");
        CardInstance nuit = d.monster("Hieratic Dragon of Nuit", 0);
        d.deck(NORMAL, 0);
        d.activate(0, ban, ox);
        answer(d, nuit);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, ox));
    }

    @Test
    void reflectionNegatesASpellAndAMonsterEffect() {
        RealDuel d = clean(3);
        CardInstance ref = d.setCard("Hieratic Seal of Reflection", 1), nuit = d.monster("Hieratic Dragon of Nuit", 1);
        CardInstance ox = d.monster("Battle Ox", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.windowFor(1);
        d.activate(1, ref);
        answer(d, nuit);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ox));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
        assertEquals(ZoneType.GRAVEYARD, zone(d, nuit));
    }

    @Test
    void sealOfTheDragonKingIsNormalUntilGeminiSummoned() {
        RealDuel d = clean(3);
        CardInstance seal = d.monster("Hieratic Seal of the Dragon King", 0), gebeb = d.deck("Hieratic Dragon of Gebeb", 0);
        d.deck("Hieratic Seal of the Dragon King", 0);
        assertFalse(d.canUse(0, seal), "Monstre Normal");
        normal(d, 0, seal);
        d.settle();
        d.activate(0, seal);
        answer(d, gebeb);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, seal));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, gebeb).position());
    }

    @Test
    void fromTheAshesMillsReturnsAndRevives() {
        RealDuel d = clean(3);
        CardInstance ashes = field(d, "Hieratic Seal From the Ashes", 0), su = d.deck("Hieratic Dragon of Su", 0);
        CardInstance old = d.banished("Hieratic Dragon of Nuit", 0);
        d.activate(0, ashes, "ashes_back", old);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, old));
        assertFalse(d.offer(0, ashes, "ashes_back").isPresent(), "une fois par tour");
        assertFalse(d.offer(0, ashes, "ashes_mill").isPresent(), "seulement au tour adverse");
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.untilOffered(0, ashes);
        d.activate(0, ashes, "ashes_mill");
        answer(d, su);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, su));
    }

    @Test
    void fromTheAshesRevivesWhenSentToTheGraveyard() {
        RealDuel d = clean(3);
        CardInstance ashes = field(d, "Hieratic Seal From the Ashes", 0), su = d.grave("Hieratic Dragon of Su", 0);
        d.activate(0, d.hand("Heavy Storm", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ashes));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, su));
    }

    @Test
    void beetronSendsAFaceUpSpellToReviveAnInsectInDefense() {
        RealDuel d = clean(3);
        CardInstance bee = d.monster("Beetron", 0), bug = d.grave("Basic Insect", 0);
        assertFalse(d.canUse(0, bee), "aucune Magie face recto");
        CardInstance spell = field(d, "Messenger of Peace", 0);
        d.activate(0, bee, bug);
        answer(d, spell);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, bug).position());
    }

    @Test
    void nomadicForceTributesItselfToKillASetMonster() {
        RealDuel d = clean(3);
        CardInstance nomad = d.monster("Nomadic Force", 0), weak = d.monster("Kuriboh", 1), set = d.monster("Battle Ox", 1, DOWN);
        attack(d, nomad, weak);
        fire(d, nomad, "ambush", set);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, nomad));
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
    }

    @Test
    void absorbingJarDestroysSetCardsDrawsAndForbidsSetting() {
        RealDuel d = clean(3);
        CardInstance jar = d.monster("Absorbing Jar", 0, DOWN), mine = d.setCard("Trap Hole", 0);
        CardInstance a = d.setCard("Trap Hole", 1), b = d.setCard("Waboku", 1), up = field(d, "Messenger of Peace", 1);
        d.ok(0, new Action.FlipSummon(jar.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, up));
        assertEquals(1, d.handSize(0));
        assertEquals(2, d.handSize(1));
        CardInstance later = d.hand("Waboku", 0);
        assertFalse(d.submit(0, new Action.SetSpellTrap(later.uid)).accepted());
        d.endTurn();
        d.endTurn();
        assertTrue(d.submit(0, new Action.SetSpellTrap(later.uid)).accepted());
    }

    @Test
    void morphoButterspyWeakensTheMonsterThatChangedPosition() {
        RealDuel d = clean(4);
        d.monster("Morpho Butterspy", 0);
        CardInstance fly = d.onField(0, "Morpho Butterspy"), ox = d.monster("Battle Ox", 1);
        d.ok(1, new Action.ChangePosition(ox.uid));
        fire(d, fly, "sap", ox);
        d.passAll();
        assertEquals(700, d.atk(ox));
        assertEquals(0, d.e.effectiveDef(now(d, ox)));
    }

    @Test
    void hijiriRevivesABanishedMonsterUnlessATrapIsRevealed() {
        RealDuel d = clean(3);
        CardInstance art = d.setCard("Spiritual Light Art - Hijiri", 0), su = d.monster("Hieratic Dragon of Nuit", 0);
        CardInstance gone = d.banished(BIG, 1), trap = d.hand("Waboku", 1);
        d.deck(NORMAL, 0);
        d.activate(0, art, gone);
        pick(d, su);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(1, q.player());
        d.ok(1, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gone));
        assertEquals(0, now(d, gone).controller());
        assertEquals(ZoneType.HAND, zone(d, trap));
    }

    @Test
    void hijiriIsNegatedByARevealedTrap() {
        RealDuel d = clean(3);
        CardInstance art = d.setCard("Spiritual Light Art - Hijiri", 0), fodder = d.monster("Gemini Elf", 0);
        CardInstance light = d.monster("Hieratic Dragon of Nuit", 0), gone = d.banished(BIG, 0), trap = d.hand("Waboku", 1);
        d.deck(NORMAL, 0);
        d.activate(0, art, gone);
        pick(d, light);
        d.passAll();
        d.ok(1, new Action.Select(List.of(trap.uid)));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, gone));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fodder));
    }

    @Test
    void nightBeamDestroysAndTheTargetCannotRespond() {
        RealDuel d = clean(3);
        CardInstance beam = d.hand("Night Beam", 0), target = d.setCard("Jar of Greed", 1), other = d.setCard("Jar of Greed", 1);
        d.activate(0, beam, target);
        d.windowFor(1);
        assertFalse(d.canUse(1, target));
        assertTrue(d.canUse(1, other));
        d.ok(1, new Action.Pass());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
    }

    @Test
    void influenceDragonTurnsAMonsterIntoADragonUntilTheEndPhase() {
        RealDuel d = clean(3);
        CardInstance inf = d.monster("Influence Dragon", 0), ox = d.monster("Battle Ox", 0), foe = d.monster("Gemini Elf", 1);
        assertFalse(d.offer(0, inf).orElseThrow().targetCandidates().contains(foe.uid));
        d.activate(0, inf, ox);
        d.passAll();
        assertEquals(com.ygocraft.engine.card.MonsterRace.DRAGON, d.e.currentRace(now(d, ox)));
        assertFalse(d.canUse(0, inf), "une fois par tour");
        d.endTurn();
        assertEquals(com.ygocraft.engine.card.MonsterRace.BEAST_WARRIOR, d.e.currentRace(now(d, ox)));
    }

    @Test
    void returnShufflesARecoveredCardBack() {
        RealDuel d = clean(4);
        CardInstance ret = d.setCard("Return", 0), gone = d.grave("Battle Ox", 1);
        CardInstance rec = d.hand("Dark Factory of Mass Production", 1);
        assertFalse(d.canUse(0, ret));
        d.activate(1, rec, gone, d.grave("Beaver Warrior", 1));
        d.untilOffered(0, ret);
        d.activate(0, ret);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(1, q.player(), "l'adversaire choisit");
        d.ok(1, new Action.Select(List.of(gone.uid)));
        d.settle();
        assertEquals(1, d.where(1, ZoneType.DECK, c -> c.data.name().equals("Battle Ox")).size());
    }

    @Test
    void tributeSummoningWithAHieraticTriggersIt() {
        RealDuel d = clean(3);
        CardInstance gebeb = d.monster("Hieratic Dragon of Su", 0), a = d.deck(NORMAL, 0), skull = d.hand("Summoned Skull", 0);
        normal(d, 0, skull, gebeb);
        answer(d);
        d.settle();
        assertZeroed(d, a);
    }

    @Test
    void sentAsXyzMaterialOrDestroyedLaterIsNotTributed() {
        RealDuel d = clean(3);
        CardInstance su = d.monster("Hieratic Dragon of Su", 0), ox = d.monster("Battle Ox", 0), skull = d.hand("Summoned Skull", 0);
        d.deck(NORMAL, 0);
        normal(d, 0, skull, ox);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, su));
        assertNull(d.onField(0, NORMAL));
    }

    @Test
    void asarMayRefuseTheTribute() {
        RealDuel d = clean(3);
        CardInstance asar = d.monster("Hieratic Dragon of Asar", 0), gebeb = d.monster("Hieratic Dragon of Gebeb", 0);
        CardInstance big = d.monster(BIG, 1);
        attack(d, asar, big);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        d.ok(0, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, asar));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gebeb));
    }

    @Test
    void atumUnderSkillDrainPaysButSummonsNothing() {
        RealDuel d = clean(3);
        CardInstance atum = extra(d, "Hieratic Dragon King of Atum", 0), big = d.deck(BIG, 0);
        xyz(d, atum, d.monster("Hieratic Dragon of Su", 0), d.monster("Hieratic Dragon of Tefnuit", 0));
        field(d, "Skill Drain", 1);
        d.activate(0, atum);
        answer(d, now(d, atum).overlayUnits().getFirst());
        d.settle();
        assertEquals(1, now(d, atum).overlayUnits().size());
        assertEquals(ZoneType.DECK, zone(d, big));
    }

    @Test
    void heliopolisWithNothingElseOnTheFieldCannotBeUsed() {
        RealDuel d = clean(3);
        CardInstance helio = extra(d, "Hieratic Sun Dragon Overlord of Heliopolis", 0);
        xyz(d, helio, d.monster(BIG, 0), d.monster(BIG, 0));
        assertFalse(d.canUse(0, helio), "il faudrait détruire une carte après le Sacrifice");
    }

    @Test
    void nightBeamCannotTargetFaceUpCards() {
        RealDuel d = clean(3);
        CardInstance beam = d.hand("Night Beam", 0);
        field(d, "Messenger of Peace", 1);
        assertFalse(d.canUse(0, beam));
    }

    @Test
    void morphoIgnoresYourOwnMonsters() {
        RealDuel d = clean(3);
        CardInstance fly = d.monster("Morpho Butterspy", 0), ox = d.monster("Battle Ox", 0);
        d.monster("Gemini Elf", 1);
        d.ok(0, new Action.ChangePosition(ox.uid));
        com.ygocraft.core.PgdBatchDTest.neverOffered(d, fly, "sap");
    }
}
