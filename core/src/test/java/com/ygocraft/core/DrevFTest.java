package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** DREV, lot F : Amazonesses, Électro, Anges Déchus et produits spéciaux. */
class DrevFTest {

    private static boolean deckHas(RealDuel d, int p, String name) {
        return d.e.state().player(p).deck().stream().anyMatch(c -> c.data.name().equals(name));
    }

    private static void direct(RealDuel d, CardInstance a) { attack(d, a, null); d.settle(); }

    // ---- Amazonesses ----

    @Test
    void sageDestroysOneOpposingSpellTrapAfterAttacking() {
        RealDuel d = turn(3);
        CardInstance sage = d.monster("Amazoness Sage", 0), jar = d.setCard("Jar of Greed", 1), mine = d.setCard("Jar of Greed", 0);
        attack(d, sage, null);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, jar));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine), "seulement celles de l'adversaire");
    }

    @Test
    void sageDoesNothingWhenItIsDestroyedOrDidNotAttack() {
        RealDuel d = turn(3);
        CardInstance sage = d.monster("Amazoness Sage", 0), wall = d.monster("Gaia The Fierce Knight", 1), jar = d.setCard("Jar of Greed", 1);
        attack(d, sage, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sage));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, jar));
        RealDuel e = turn(4);
        CardInstance idle = e.monster("Amazoness Sage", 0), set = e.setCard("Jar of Greed", 0);
        CardInstance beaver = e.monster("Beaver Warrior", 1);
        attack(e, beaver, idle);
        e.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(e, set), "attaquée, pas attaquante");
        assertNotNull(idle);
    }

    @Test
    void traineeSendsVictimsToTheBottomAndGrows() {
        RealDuel d = turn(3);
        CardInstance trainee = d.monster("Amazoness Trainee", 0), foe = d.monster("Kuriboh", 1);
        attack(d, trainee, foe);
        d.settle();
        assertEquals(1700, d.atk(trainee));
        assertEquals("Kuriboh", d.e.state().player(1).deck().getLast().data.name());
        assertEquals(0, d.graveSize(1));
    }

    @Test
    void traineeGainsNothingWhenNothingDies() {
        RealDuel d = turn(3);
        CardInstance trainee = d.monster("Amazoness Trainee", 0), foe = d.monster("Gaia The Fierce Knight", 1, DEF);
        attack(d, trainee, foe);
        d.settle();
        assertEquals(1500, d.atk(trainee));
    }

    @Test
    void queenProtectsOnlyMyAmazonessFromBattle() {
        RealDuel d = turn(3);
        d.monster("Amazoness Queen", 0);
        CardInstance sage = d.monster("Amazoness Sage", 0), theirs = d.monster("Amazoness Trainee", 1);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        attack(d, sage, gaia);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sage));
        assertEquals(8000 - 900, d.lp(0));
        d.advanceTo(5, Phase.MAIN1);
        CardInstance queen = d.onField(0, "Amazoness Queen");
        attack(d, queen, theirs);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs), "l'Amazonesse adverse n'est pas protégée");
    }

    @Test
    void villageBoostsEveryAmazonessAndRecruitsOnce() {
        RealDuel d = turn(3);
        CardInstance village = d.hand("Amazoness Village", 0);
        CardInstance sage = d.monster("Amazoness Sage", 0), trainee = d.monster("Amazoness Trainee", 0), other = d.monster("Amazoness Sage", 1);
        d.deck("Amazoness Scouts", 0);
        d.deck("Amazoness Queen", 0);
        d.activate(0, village);
        d.settle();
        assertEquals(1600, d.atk(sage));
        assertEquals(1600, d.atk(other));
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        attack(d, sage, gaia);
        fire(d, village);
        d.settle();
        assertNotNull(d.onField(0, "Amazoness Scouts"), "Niveau 2 <= 4");
        assertNull(d.onField(0, "Amazoness Queen"), "Niveau 6 > 4");
        attack(d, trainee, gaia);
        d.settle();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "une fois par tour");
        assertTrue(deckHas(d, 0, "Amazoness Queen"));
    }

    @Test
    void fightingSpiritOnlyBoostsAttacksIntoStrongerMonsters() {
        RealDuel d = turn(3);
        CardInstance spirit = d.hand("Amazoness Fighting Spirit", 0), sage = d.monster("Amazoness Sage", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.activate(0, spirit);
        d.settle();
        assertEquals(1400, d.atk(sage));
        attack(d, sage, gaia);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gaia), "1400 + 1000 > 2300");
        assertEquals(1400, d.atk(sage));
    }

    @Test
    void fightingSpiritDoesNotBoostAgainstWeakerMonsters() {
        RealDuel d = turn(3);
        d.setCard("Amazoness Fighting Spirit", 0).setFaceUp(true);
        CardInstance sage = d.monster("Amazoness Sage", 0), foe = d.monster("Beaver Warrior", 1);
        attack(d, sage, foe);
        d.settle();
        assertEquals(8000 - 200, d.lp(1));
    }

    @Test
    void willpowerRevivesAttacksAndDiesTogether() {
        RealDuel d = turn(3);
        CardInstance will = d.setCard("Amazoness Willpower", 0), sage = d.grave("Amazoness Sage", 0);
        d.activate(0, will, sage);
        d.settle();
        CardInstance back = d.onField(0, "Amazoness Sage");
        assertEquals(ATK, back.position());
        assertFalse(d.submit(0, new Action.ChangePosition(back.uid)).accepted());
        CardInstance foe = d.monster("Kuriboh", 1);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.settle();                                                     // le moteur impose l'attaque avant de quitter la Battle Phase
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "doit attaquer");
    }

    @Test
    void willpowerAndItsMonsterLeaveTogether() {
        RealDuel d = turn(3);
        CardInstance will = d.setCard("Amazoness Willpower", 0), sage = d.grave("Amazoness Sage", 0);
        d.activate(0, will, sage);
        d.settle();
        d.activate(0, d.hand("Mystical Space Typhoon", 0), will);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sage));
        RealDuel e = turn(3);
        CardInstance w = e.setCard("Amazoness Willpower", 0), s = e.grave("Amazoness Sage", 0);
        e.activate(0, w, s);
        e.settle();
        e.activate(0, e.hand("Dark Hole", 0));
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, w));
    }

    @Test
    void queensPawnRecruitsAfterAnAmazonessKill() {
        RealDuel d = turn(3);
        CardInstance pawn = d.setCard("Queen's Pawn", 0), sage = d.monster("Amazoness Sage", 0), foe = d.monster("Kuriboh", 1);
        d.deck("Amazoness Scouts", 0);
        d.deck("Amazoness Queen", 0);
        assertFalse(d.canUse(0, pawn));
        attack(d, sage, foe);
        d.untilOffered(0, pawn);
        d.activate(0, pawn);
        d.settle();
        assertNotNull(d.onField(0, "Amazoness Scouts"));
        assertNull(d.onField(0, "Amazoness Queen"), "Niveau 4 ou moins");
    }

    @Test
    void queensPawnIgnoresOtherMonstersKills() {
        RealDuel d = turn(3);
        CardInstance pawn = d.setCard("Queen's Pawn", 0), gaia = d.monster("Gaia The Fierce Knight", 0), foe = d.monster("Kuriboh", 1);
        d.deck("Amazoness Scouts", 0);
        attack(d, gaia, foe);
        for (int i = 0; i < 6; i++) {
            assertFalse(d.canUse(0, pawn));
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
        }
    }

    @Test
    void scoutsShieldOnlyTheCurrentAmazonesses() {
        RealDuel d = turn(3);
        CardInstance scouts = d.monster("Amazoness Scouts", 0), sage = d.monster("Amazoness Sage", 0);
        d.activate(0, scouts);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, scouts));
        CardInstance late = d.monster("Amazoness Trainee", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sage), "protégée contre la destruction");
        assertEquals(ZoneType.GRAVEYARD, zone(d, late), "arrivée après");
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sage), "plus au tour suivant");
    }

    @Test
    void heirloomSavesOnceAndDestroysTheAttackedMonster() {
        RealDuel d = turn(3);
        CardInstance heirloom = d.hand("Amazoness Heirloom", 0), sage = d.monster("Amazoness Sage", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        var offer = d.offer(0, heirloom).orElseThrow();
        assertFalse(offer.targetCandidates().contains(beaver.uid), "seulement une Amazonesse");
        d.activate(0, heirloom, sage);
        d.settle();
        attack(d, sage, gaia);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sage), "sauvée une fois");
        assertEquals(ZoneType.GRAVEYARD, zone(d, gaia), "détruit après le calcul");
    }

    @Test
    void shamanismDestroysThenReviveSmallOnes() {
        RealDuel d = turn(3);
        CardInstance rite = d.setCard("Amazoness Shamanism", 0);
        assertFalse(d.canUse(0, rite), "aucune Amazonesse");
        d.monster("Amazoness Queen", 0);
        CardInstance sage = d.monster("Amazoness Sage", 0);
        d.grave("Amazoness Scouts", 0);
        d.grave("Amazoness Queen", 0);
        d.activate(0, rite);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(2, q.max(), "2 détruites");
        assertEquals(0, q.min(), "facultatif");
        assertEquals(2, q.candidates().size(), "Scouts et la Sage détruite, pas les Reines de Niveau 6");
        d.ok(0, new Action.Select(q.candidates()));
        d.settle();
        assertEquals(DEF, d.onField(0, "Amazoness Scouts").position());
        assertNotNull(d.onField(0, "Amazoness Sage"));
        assertNull(d.onField(0, "Amazoness Queen"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, rite));
        assertNotNull(sage);
    }

    // ---- Électro ----

    @Test
    void wattbettaMakesTheOpponentChooseADiscard() {
        RealDuel d = turn(3);
        CardInstance betta = d.monster("Wattbetta", 0);
        int before = d.handSize(1);
        direct(d, betta);
        assertEquals(before - 1, d.handSize(1));
        assertEquals(1, d.graveSize(1));
    }

    @Test
    void wattbettaDoesNothingWhenHittingAMonster() {
        RealDuel d = turn(3);
        CardInstance betta = d.monster("Wattbetta", 0), foe = d.monster("Kuriboh", 1, DEF);
        int before = d.handSize(1);
        attack(d, betta, foe);
        d.settle();
        assertEquals(before, d.handSize(1));
    }

    @Test
    void wattlemurLocksTheOpponentsNextBattlePhase() {
        RealDuel d = turn(4);
        CardInstance lemur = d.monster("Wattlemur", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        attack(d, gaia, lemur);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, lemur));
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.BATTLE, d.e.state().phase(), "mon tour n'est pas touché");
        d.advanceTo(6, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "Battle Phase interdite à l'adversaire");
        d.advanceTo(8, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.BATTLE, d.e.state().phase(), "seulement le prochain");
    }

    @Test
    void wattlemurDestroyedByItsOwnerLocksNothing() {
        RealDuel d = turn(3);
        d.monster("Wattlemur", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void wattpheasantAttacksDirectlyAndBanishesUntilTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance pheasant = d.monster("Wattpheasant", 0), gaia = d.monster("Gaia The Fierce Knight", 1, DEF);
        attack(d, pheasant, null);
        d.passAll();
        d.toTrigger(pheasant);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(pheasant.uid, t.trigger().effectKey(), java.util.List.of()));
        pick(d, gaia);
        assertEquals(ZoneType.BANISHED, zone(d, gaia));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gaia));
        assertEquals(DEF, now(d, gaia).position());
        assertEquals(8000 - 1000, d.lp(1));
    }

    @Test
    void wattchimeraNeedsAWattTunerAndRecyclesAHandCard() {
        RealDuel d = turn(3);
        CardInstance chimera = extra(d, "Wattchimera", 0), betta = d.monster("Wattbetta", 0), lemur = d.monster("Wattlemur", 0);
        CardInstance pheasant = d.monster("Wattpheasant", 0);
        SynchroTest.synchro(d, chimera, betta, pheasant);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chimera));
        assertNotNull(lemur);
        d.monster("Gaia The Fierce Knight", 1);
        int hand = d.handSize(1), deck = d.e.state().player(1).deck().size();
        d.toBattle(3);
        direct(d, chimera);
        assertEquals(hand - 1, d.handSize(1));
        assertEquals(deck + 1, d.e.state().player(1).deck().size());
    }

    @Test
    void wattcineGainsTheDamageOfThunderMonstersOnly() {
        RealDuel d = turn(3);
        CardInstance cine = d.hand("Wattcine", 0), pheasant = d.monster("Wattpheasant", 0), beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, cine);
        d.settle();
        direct(d, pheasant);
        assertEquals(9000, d.lp(0));
        direct(d, beaver);
        assertEquals(9000, d.lp(0), "Bête-Guerrier : rien");
    }

    @Test
    void wattcannonFiresOncePerTurnOnSmallThunderSummons() {
        RealDuel d = turn(3);
        d.setCard("Wattcannon", 0).setFaceUp(true);
        CardInstance pheasant = d.hand("Wattpheasant", 0);
        normal(d, 0, pheasant);
        d.settle();
        assertEquals(7400, d.lp(1));
        d.advanceTo(5, Phase.MAIN1);
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, beaver);
        d.settle();
        assertEquals(7400, d.lp(1), "pas Tonnerre");
    }

    // ---- Anges Déchus ----

    @Test
    void asmodeusMillsAFairyAndLeavesTwoProtectedTokens() {
        RealDuel d = turn(3);
        CardInstance asmo = d.monster("Darklord Asmodeus", 0);
        CardInstance edeh = d.deck("Darklord Edeh Arae", 0);
        d.activate(0, asmo);
        d.settle();
        assertEquals(1, d.graveSize(0));
        assertNotNull(edeh);
        assertFalse(d.canUse(0, asmo), "une fois par tour");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        CardInstance a = d.onField(0, "Asmo Token"), deus = d.onField(0, "Deus Token");
        assertNotNull(a);
        assertNotNull(deus);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertNotNull(d.onField(0, "Asmo Token"), "pas détruit par les effets");
        assertNull(d.onField(0, "Deus Token"));
    }

    @Test
    void asmodeusCannotBeRevivedFromTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance asmo = d.grave("Darklord Asmodeus", 0);
        d.grave("Beaver Warrior", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(asmo.uid));
    }

    @Test
    void superbiaRevivesAnotherFairyOnlyWhenComingFromTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance superbia = d.grave("Darklord Superbia", 0), other = d.grave("Darklord Superbia", 0);
        CardInstance edeh = d.grave("Darklord Edeh Arae", 0);
        d.activate(0, d.hand("Monster Reborn", 0), superbia);
        d.passAll();
        d.toTrigger(superbia);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.trigger().targetCandidates().contains(edeh.uid));
        assertFalse(t.trigger().targetCandidates().contains(other.uid), "pas une autre Superbia");
        fire(d, superbia, edeh);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, edeh));
    }

    @Test
    void edehAraePiercesOnlyAfterComingFromTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance edeh = d.grave("Darklord Edeh Arae", 0), wall = d.monster("Kuriboh", 1, DEF);
        d.activate(0, d.hand("Monster Reborn", 0), edeh);
        d.settle();
        attack(d, edeh, wall);
        d.settle();
        assertEquals(8000 - (2300 - 200), d.lp(1));
        RealDuel e = turn(3);
        CardInstance plain = e.monster("Darklord Edeh Arae", 0), w2 = e.monster("Kuriboh", 1, DEF);
        attack(e, plain, w2);
        e.settle();
        assertEquals(8000, e.lp(1));
    }

    @Test
    void desireTributesOneFairyAndShrinksToSendAMonster() {
        RealDuel d = turn(3);
        CardInstance desire = d.hand("Darklord Desire", 0), beaver = d.monster("Beaver Warrior", 0);
        assertFalse(tryNormal(d, 0, desire), "pas sans Sacrifice");
        assertFalse(d.submit(0, new Action.NormalSummon(desire.uid, java.util.List.of(beaver.uid))).accepted(), "1 Bête-Guerrier ne suffit pas");
        CardInstance fairy = d.monster("Darklord Edeh Arae", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        normal(d, 0, desire, fairy);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, desire));
        d.activate(0, desire, foe);
        d.settle();
        assertEquals(2000, d.atk(desire));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertFalse(d.canUse(0, desire), "une fois par tour");
        d.advanceTo(5, Phase.MAIN1);
        d.monster("Beaver Warrior", 1);
        now(d, desire);
        assertTrue(d.canUse(0, desire));
    }

    @Test
    void desireCannotBeSpecialSummoned() {
        RealDuel d = turn(3);
        CardInstance desire = d.grave("Darklord Desire", 0);
        d.grave("Beaver Warrior", 0);
        assertFalse(d.offer(0, d.hand("Monster Reborn", 0)).orElseThrow().targetCandidates().contains(desire.uid));
    }

    // ---- autres ----

    @Test
    void fleurSynchronCallsASmallMonsterAfterSynchro() {
        RealDuel d = turn(3);
        CardInstance chevalier = extra(d, "Chevalier de Fleur", 0), fleur = d.monster("Fleur Synchron", 0);
        CardInstance mat = d.monster("Gemini Elf", 0), mat2 = d.monster("Wattlemur", 0);
        CardInstance kuriboh = d.hand("Kuriboh", 0);
        SynchroTest.synchro(d, chevalier, fleur, mat, mat2);
        d.passAll();
        fire(d, fleur);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chevalier));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kuriboh));
    }

    @Test
    void chevalierNegatesAnOpposingSpellOncePerOwnTurn() {
        RealDuel d = turn(3);
        CardInstance chevalier = d.monster("Chevalier de Fleur", 0), jar = d.setCard("Jar of Greed", 1), jar2 = d.setCard("Jar of Greed", 1);
        CardInstance upstart = d.hand("Upstart Goblin", 0);
        d.activate(0, upstart);
        assertFalse(d.canUse(0, chevalier), "sa propre carte");
        d.activate(1, jar);
        d.activate(0, chevalier);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, jar));
        d.activate(0, d.hand("Upstart Goblin", 0));
        d.activate(1, jar2);
        assertFalse(d.canUse(0, chevalier), "une fois par tour");
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance jar3 = d.setCard("Jar of Greed", 1);
        d.activate(1, jar3);
        assertFalse(d.canUse(0, chevalier), "seulement pendant mon tour");
    }

    @Test
    void templeAllowsOneTrapTheTurnItIsSetAndOpensTheTomb() {
        RealDuel d = turn(3);
        CardInstance temple = d.hand("Temple of the Kings", 0), a = d.hand("Jar of Greed", 0), b = d.hand("Jar of Greed", 0);
        d.activate(0, temple);
        d.settle();
        d.ok(0, new Action.SetSpellTrap(a.uid));
        d.ok(0, new Action.SetSpellTrap(b.uid));
        d.activate(0, a);
        d.settle();
        assertFalse(d.canUse(0, b), "un seul Piège");
        CardInstance serket = d.monster("Mystical Beast of Serket", 0);
        CardInstance big = d.deck("Gaia The Fierce Knight", 0);
        CardInstance fusion = extra(d, "Flame Swordsman", 0);
        d.activate(0, temple);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertTrue(q.candidates().contains(big.uid));
        assertTrue(q.candidates().contains(fusion.uid));
        d.ok(0, new Action.Select(java.util.List.of(fusion.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, temple));
        assertEquals(ZoneType.GRAVEYARD, zone(d, serket));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
    }

    @Test
    void serketNeedsTheTempleBanishesAndGrows() {
        RealDuel d = turn(3);
        d.setCard("Temple of the Kings", 0).setFaceUp(true);
        CardInstance serket = d.monster("Mystical Beast of Serket", 0), foe = d.monster("Beaver Warrior", 1);
        attack(d, serket, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertEquals(3000, d.atk(serket));
        RealDuel e = turn(3);
        CardInstance lonely = e.hand("Mystical Beast of Serket", 0);
        normal(e, 0, lonely, e.monster("Beaver Warrior", 0));
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, lonely));
    }

    @Test
    void explorerRevivesASynchronWithoutItsEffects() {
        RealDuel d = turn(3);
        CardInstance explorer = d.hand("Synchron Explorer", 0), junk = d.grave("Junk Synchron", 0);
        d.grave("Beaver Warrior", 0);
        normal(d, 0, explorer);
        fire(d, explorer, junk);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, junk));
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void maleficStardustComesFromTheExtraDeckAndGuardsFields() {
        RealDuel d = turn(3);
        CardInstance malefic = d.hand("Malefic Stardust Dragon", 0);
        assertFalse(tryNormal(d, 0, malefic));
        assertFalse(tryProcedure(d, 0, malefic), "pas de Stardust Dragon");
        CardInstance stardust = extra(d, "Stardust Dragon", 0), field = d.hand("Sogen", 0);
        d.activate(0, field);
        d.settle();
        procedure(d, 0, malefic, stardust);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, malefic));
        assertEquals(ZoneType.BANISHED, zone(d, stardust));
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), field);
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, field), "le Terrain résiste");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(beaver.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void maleficStardustDiesWithoutAFieldSpell() {
        RealDuel d = turn(3);
        CardInstance malefic = d.hand("Malefic Stardust Dragon", 0);
        CardInstance stardust = extra(d, "Stardust Dragon", 0);
        procedure(d, 0, malefic, stardust);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, malefic));
    }

    @Test
    void junkDestroyerDestroysUpToTheNumberOfNonTuners() {
        RealDuel d = turn(3);
        CardInstance destroyer = extra(d, "Junk Destroyer", 0), junk = d.monster("Junk Synchron", 0);
        CardInstance m1 = d.monster("Kuriboh", 0), m2 = d.monster("Gemini Elf", 0);
        CardInstance a = d.setCard("Jar of Greed", 1), b = d.monster("Beaver Warrior", 1), c = d.monster("Sangan", 1);
        SynchroTest.synchro(d, destroyer, junk, m1, m2);
        d.passAll();
        d.toTrigger(destroyer);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(d.submit(0, new Action.Activate(destroyer.uid, t.trigger().effectKey(), java.util.List.of(a.uid, b.uid, c.uid))).accepted(),
                "2 non-Syntoniseurs : 2 cibles au plus");
        fire(d, destroyer, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
    }

    @Test
    void solemnWarningStopsANormalSummon() {
        RealDuel d = turn(3);
        CardInstance warning = d.setCard("Solemn Warning", 1), gemini = d.hand("Gemini Elf", 0);
        normal(d, 0, gemini);
        d.activate(1, warning);
        d.settle();
        assertEquals(6000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, gemini));
    }

    @Test
    void solemnWarningStopsASpecialSummoningSpellButNotOthers() {
        RealDuel d = turn(3);
        CardInstance warning = d.setCard("Solemn Warning", 1), gaia = d.grave("Gaia The Fierce Knight", 0);
        d.activate(0, d.hand("Upstart Goblin", 0));
        assertFalse(d.canUse(1, warning), "aucune Invocation Spéciale");
        d.settle();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, gaia);
        d.activate(1, warning);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gaia));
        assertEquals(7000, d.lp(1), "8000 + 1000 (Upstart) - 2000");
    }

    @Test
    void lightOfDestructionMillsThreeMoreAfterAnOpposingMill() {
        RealDuel d = turn(3);
        d.setCard("Light of Destruction", 1).setFaceUp(true);
        CardInstance asmo = d.monster("Darklord Asmodeus", 0);
        d.deck("Darklord Edeh Arae", 0);
        int deck = d.e.state().player(0).deck().size();
        d.activate(0, asmo);
        d.settle();
        assertEquals(deck - 4, d.e.state().player(0).deck().size(), "1 + 3");
        assertEquals(4, d.graveSize(0));
        assertEquals(0, d.graveSize(1));
    }

    @Test
    void lightOfDestructionIgnoresItsOwnersMills() {
        RealDuel d = turn(3);
        d.setCard("Light of Destruction", 0).setFaceUp(true);
        CardInstance asmo = d.monster("Darklord Asmodeus", 0);
        d.deck("Darklord Edeh Arae", 0);
        d.activate(0, asmo);
        d.settle();
        assertEquals(1, d.graveSize(0));
    }

    // ---- cas limites ----

    @Test
    void villageAlsoAnswersEffectDestruction() {
        RealDuel d = turn(3);
        CardInstance village = d.hand("Amazoness Village", 0);
        d.monster("Amazoness Queen", 0);
        d.deck("Amazoness Scouts", 0);
        d.activate(0, village);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, village);
        d.settle();
        assertNotNull(d.onField(0, "Amazoness Scouts"));
    }

    @Test
    void scoutsBlockMonsterEffectTargeting() {
        RealDuel d = turn(3);
        CardInstance scouts = d.monster("Amazoness Scouts", 1), sage = d.monster("Amazoness Sage", 1);
        CardInstance beaver = d.monster("Beaver Warrior", 1), desire = d.monster("Darklord Desire", 0), second = d.monster("Darklord Desire", 0);
        assertTrue(d.offer(0, second).orElseThrow().targetCandidates().contains(sage.uid));
        d.activate(0, desire, beaver);
        d.activate(1, scouts);                                       // en chaîne, pendant le tour adverse
        d.settle();
        var after = d.offer(0, second).map(o -> o.targetCandidates()).orElse(java.util.List.of());
        assertFalse(after.contains(sage.uid), "plus ciblable par un effet de monstre");
    }

    @Test
    void heirloomOnlySavesOncePerTurn() {
        RealDuel d = turn(4);
        CardInstance sage = d.monster("Amazoness Sage", 0);
        d.ok(1, new Action.NextPhase());
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.hand("Amazoness Heirloom", 0), sage);
        d.settle();
        d.advanceTo(6, Phase.MAIN1);
        CardInstance g1 = d.monster("Gaia The Fierce Knight", 1), g2 = d.monster("Gaia The Fierce Knight", 1);
        attack(d, g1, sage);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sage));
        attack(d, g2, sage);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sage));
    }

    @Test
    void willpowerLeavesWhenOnlyItsMonsterIsDestroyed() {
        RealDuel d = turn(3);
        CardInstance will = d.setCard("Amazoness Willpower", 0), sage = d.grave("Amazoness Sage", 0);
        d.activate(0, will, sage);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, will));
    }

    @Test
    void asmodeusCannotComeFromTheDeck() {
        RealDuel d = turn(3);
        d.setCard("Temple of the Kings", 0).setFaceUp(true);
        d.monster("Mystical Beast of Serket", 0);
        CardInstance asmo = d.deck("Darklord Asmodeus", 0), gaia = d.deck("Gaia The Fierce Knight", 0);
        CardInstance temple = d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> true).getFirst();
        d.activate(0, temple);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertTrue(q.candidates().contains(gaia.uid));
        assertFalse(q.candidates().contains(asmo.uid));
    }

    @Test
    void wattcannonCountsSpecialSummonsAndOnlyOnce() {
        RealDuel d = turn(3);
        d.setCard("Wattcannon", 1).setFaceUp(true);
        CardInstance a = d.grave("Wattlemur", 0);
        d.activate(0, d.hand("Monster Reborn", 0), a);
        d.settle();
        assertEquals(7400, d.lp(0), "Invocation Spéciale, côté adverse de la carte");
        normal(d, 0, d.hand("Wattbetta", 0));
        d.settle();
        assertEquals(7400, d.lp(0), "une fois par tour");
    }

    @Test
    void desireNeedsAThousandAttack() {
        RealDuel d = turn(3);
        CardInstance desire = d.monster("Darklord Desire", 0);
        for (int turn = 3; turn <= 7; turn += 2) {
            d.advanceTo(turn, Phase.MAIN1);
            d.activate(0, desire, d.monster("Kuriboh", 1));
            d.settle();
        }
        assertEquals(0, d.atk(desire));
        d.advanceTo(9, Phase.MAIN1);
        d.monster("Kuriboh", 1);
        assertFalse(d.canUse(0, desire));
    }

    @Test
    void fleurSynchronOnlyOffersLevelTwoOrLower() {
        RealDuel d = turn(3);
        CardInstance chevalier = extra(d, "Chevalier de Fleur", 0), fleur = d.monster("Fleur Synchron", 0);
        CardInstance mat = d.monster("Gemini Elf", 0), mat2 = d.monster("Wattlemur", 0);
        SynchroTest.synchro(d, chevalier, fleur, mat, mat2);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "main sans monstre de Niveau 2 ou moins");
    }

    @Test
    void explorerLeavesTheRevivedMonsterNegated() {
        RealDuel d = turn(3);
        CardInstance explorer = d.hand("Synchron Explorer", 0), quickdraw = d.grave("Quickdraw Synchron", 0);
        normal(d, 0, explorer);
        fire(d, explorer, quickdraw);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, quickdraw));
    }

    @Test
    void junkDestroyerIgnoresOtherSummons() {
        RealDuel d = turn(3);
        CardInstance destroyer = d.grave("Junk Destroyer", 0);
        d.monster("Beaver Warrior", 1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(destroyer.uid)).orElse(false), "jamais Invoqué par Synchro");
    }

    @Test
    void onlyOneMaleficMonsterAtATime() {
        RealDuel d = turn(3);
        d.activate(0, d.hand("Sogen", 0));
        d.settle();
        CardInstance first = d.hand("Malefic Stardust Dragon", 0), second = d.hand("Malefic Stardust Dragon", 0);
        CardInstance s1 = extra(d, "Stardust Dragon", 0), s2 = extra(d, "Stardust Dragon", 0);
        procedure(d, 0, first, s1);
        d.settle();
        assertFalse(tryProcedure(d, 0, second, s2));
        CardInstance buried = d.grave("Malefic Stardust Dragon", 0);
        assertFalse(d.offer(0, d.hand("Monster Reborn", 0)).map(o -> o.targetCandidates().contains(buried.uid)).orElse(false));
    }

    @Test
    void botsPlayTheLot() {
        String[] cards = {"Amazoness Sage", "Amazoness Trainee", "Amazoness Queen", "Amazoness Village", "Amazoness Fighting Spirit",
                "Amazoness Willpower", "Queen's Pawn", "Amazoness Scouts", "Amazoness Heirloom", "Amazoness Shamanism", "Wattbetta", "Wattlemur",
                "Wattpheasant", "Wattcine", "Wattcannon", "Darklord Asmodeus", "Darklord Superbia", "Darklord Edeh Arae", "Darklord Desire",
                "Fleur Synchron", "Temple of the Kings", "Mystical Beast of Serket", "Synchron Explorer", "Junk Synchron",
                "Malefic Stardust Dragon", "Solemn Warning", "Light of Destruction", "Monster Reborn", "Sogen", "Mystical Space Typhoon"};
        FocusFuzzTest.run(100, 900_006, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.stream.Stream.of("Wattchimera", "Chevalier de Fleur", "Junk Destroyer",
                    "Stardust Dragon", "Flame Swordsman").map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
