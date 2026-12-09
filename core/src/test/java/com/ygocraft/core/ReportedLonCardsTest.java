package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Les 7 cartes LON signalées comme « ne marchant pas » (2026-12-01) : 69832741 Spirit Elimination, 68400115 The Emperor's
 * Holiday, 22419772 Fairy Guardian, 21558682 Jam Defender, 32015116 Blind Destruction, 69954399 Ekibyo Drakmord,
 * 7165085 Bait Doll. Vraies données, vrais scripts, déroulé de jeu réel (voir {@link RealDuel}).
 */
class ReportedLonCardsTest {

    static int atkSeenBy(RealDuel d, int viewer, CardInstance c) {
        return d.e.viewFor(viewer).cards().stream().filter(v -> v.uid() == c.uid).findFirst().map(CardView::atk).orElseThrow();
    }

    // =====================================================================================================
    @Nested
    class EmperorsHoliday {
        @Test
        void negatesEquipBonusesWhileFaceUpAndTheyComeBackWhenItLeaves() {
            RealDuel d = new RealDuel();
            CardInstance beaver = d.monster("Beaver Warrior", 0);
            d.activate(0, d.hand("Axe of Despair", 0), beaver);
            d.settle();
            assertEquals(2200, d.e.effectiveAtk(beaver));
            CardInstance holiday = d.setCard("The Emperor's Holiday", 1);
            d.advanceTo(2, Phase.MAIN1);
            d.activate(1, holiday);
            d.settle();
            assertTrue(holiday.isFaceUp());
            assertEquals(ZoneType.SPELL_TRAP_ZONE, holiday.zone(), "Piège Continu : reste sur le Terrain");
            assertEquals(1200, d.e.effectiveAtk(beaver), "bonus d'Équipement annulé");
            assertEquals(1200, atkSeenBy(d, 0, beaver), "ATK affichée au propriétaire");
            assertEquals(1200, atkSeenBy(d, 1, beaver), "ATK affichée à l'adversaire");
            d.activate(1, d.hand("Mystical Space Typhoon", 1), holiday);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, holiday.zone());
            assertEquals(2200, d.e.effectiveAtk(beaver), "le bonus revient quand le Piège quitte le Terrain");
        }

        @Test
        void canBeActivatedInResponseToAnEquipSpell() {
            RealDuel d = new RealDuel();
            CardInstance beaver = d.monster("Beaver Warrior", 0);
            CardInstance holiday = d.setCard("The Emperor's Holiday", 1);
            CardInstance axe = d.hand("Axe of Despair", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, axe, beaver);
            assertTrue(d.canUse(1, holiday), "Piège Continu activable en réponse");
            d.activate(1, holiday);
            d.settle();
            assertTrue(holiday.isFaceUp());
            assertEquals(1200, d.e.effectiveAtk(beaver));
        }

        @Test
        void maskOfTheAccursedNoLongerStopsAttacksNorBurns() {
            RealDuel d = new RealDuel();
            CardInstance goblin = d.monster("Beaver Warrior", 1);
            d.advanceTo(1, Phase.MAIN1);
            d.activate(0, d.hand("Mask of the Accursed", 0), goblin);
            d.settle();
            CardInstance holiday = d.setCard("The Emperor's Holiday", 1);
            d.advanceTo(2, Phase.MAIN1);
            d.activate(1, holiday);
            d.settle();
            d.toBattle(2);
            d.ok(1, new Action.DeclareAttack(goblin.uid, Action.DeclareAttack.DIRECT));
            d.settle();
            assertEquals(8000 - 1200, d.lp(0), "le monstre équipé peut attaquer");
            d.advanceTo(3, Phase.MAIN1);
            assertEquals(8000, d.lp(1), "pas de 500 dommages en Standby Phase");
        }

        @Test
        void negatesEquipsOnBothSidesAndScalingEquips() {
            RealDuel d = new RealDuel();
            CardInstance mine = d.monster("Beaver Warrior", 0), theirs = d.monster("Mystic Horseman", 1);
            d.monster("Beaver Warrior", 0);
            d.activate(0, d.hand("United We Stand", 0), mine);
            d.settle();
            assertEquals(1200 + 1600, d.e.effectiveAtk(mine));
            CardInstance holiday = d.setCard("The Emperor's Holiday", 0);
            d.advanceTo(2, Phase.MAIN1);
            d.activate(1, d.hand("Axe of Despair", 1), theirs);
            d.settle();
            assertEquals(2300, d.e.effectiveAtk(theirs));
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, holiday);
            d.settle();
            assertEquals(1200, d.e.effectiveAtk(mine));
            assertEquals(1300, d.e.effectiveAtk(theirs));
            assertEquals(1500, d.e.effectiveDef(mine));
        }

        @Test
        void maskOfBrutalityUpkeepIsNotAskedWhileNegated() {
            RealDuel d = new RealDuel();
            CardInstance beaver = d.monster("Beaver Warrior", 0);
            d.activate(0, d.hand("Mask of Brutality", 0), beaver);
            d.settle();
            assertEquals(2200, d.e.effectiveAtk(beaver));
            assertEquals(500, d.e.effectiveDef(beaver));
            CardInstance holiday = d.setCard("The Emperor's Holiday", 1);
            d.advanceTo(2, Phase.MAIN1);
            d.activate(1, holiday);
            d.settle();
            assertEquals(1200, d.e.effectiveAtk(beaver));
            assertEquals(1500, d.e.effectiveDef(beaver));
            d.advanceTo(3, Phase.MAIN1);
            assertEquals(8000, d.lp(0), "pas de coût de maintien à payer");
            assertEquals(ZoneType.MONSTER_ZONE, beaver.zone());
        }

        @Test
        void ekibyoDoesNotDestroyWhileNegated() {
            RealDuel d = new RealDuel();
            CardInstance horse = d.monster("Mystic Horseman", 1);
            d.activate(0, d.hand("Ekibyo Drakmord", 0), horse);
            d.settle();
            CardInstance holiday = d.setCard("The Emperor's Holiday", 1);
            d.advanceTo(2, Phase.MAIN1);
            d.activate(1, holiday);
            d.settle();
            d.advanceTo(5, Phase.MAIN1);
            assertEquals(ZoneType.MONSTER_ZONE, horse.zone());
        }
    }

    // =====================================================================================================
    @Nested
    class FairyGuardian {
        /** Tour 3 (joueur 0) : sa Magie Continue est détruite par le Typhon de l'adversaire, puis il utilise Fairy Guardian. */
        @Test
        void returnsASpellDestroyedByTheOpponentThisTurn() {
            RealDuel d = new RealDuel();
            CardInstance guardian = d.monster("Fairy Guardian", 0);
            CardInstance mst = d.setCard("Mystical Space Typhoon", 1);
            CardInstance messenger = d.hand("Messenger of Peace", 0);
            d.advanceTo(3, Phase.MAIN1);
            assertFalse(d.canUse(0, guardian), "aucune Magie envoyée par l'adversaire : rien à faire");
            d.activate(0, messenger);
            d.activate(1, mst, messenger);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, messenger.zone());
            int deck = d.e.state().player(0).deck().size();
            assertTrue(d.canUse(0, guardian), "Fairy Guardian doit être proposé");
            assertEquals(List.of(messenger.uid), d.offer(0, guardian).orElseThrow().targetCandidates(), "cible surlignée : la Magie");
            d.activate(0, guardian, messenger);
            assertEquals(ZoneType.GRAVEYARD, guardian.zone(), "Sacrifiée comme coût dès l'activation");
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, guardian.zone(), "Sacrifiée");
            List<CardInstance> deckNow = d.e.state().player(0).deck();
            assertEquals(deck + 1, deckNow.size());
            assertEquals(d.card("Messenger of Peace").id(), deckNow.getLast().data.id(), "au-dessous du Deck");
        }

        @Test
        void aNormalSpellNegatedByMagicJammerCounts() {
            RealDuel d = new RealDuel();
            CardInstance guardian = d.monster("Fairy Guardian", 0);
            CardInstance jammer = d.setCard("Magic Jammer", 1);
            d.hand("Beaver Warrior", 1);
            CardInstance pot = d.hand("Pot of Greed", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, pot);
            d.activate(1, jammer);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, pot.zone());
            assertTrue(d.canUse(0, guardian));
            d.activate(0, guardian, pot);
            d.settle();
            assertEquals(ZoneType.DECK, pot.zone());
        }

        @Test
        void aSpellDestroyedByItsOwnerDoesNotCount() {
            RealDuel d = new RealDuel();
            CardInstance guardian = d.monster("Fairy Guardian", 0);
            CardInstance messenger = d.hand("Messenger of Peace", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, messenger);
            d.settle();
            d.activate(0, d.hand("Mystical Space Typhoon", 0), messenger);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, messenger.zone());
            assertFalse(d.canUse(0, guardian));
        }

        @Test
        void onlyDuringTheTurnItWasSent() {
            RealDuel d = new RealDuel();
            CardInstance guardian = d.monster("Fairy Guardian", 0);
            CardInstance messenger = d.hand("Messenger of Peace", 0);
            d.activate(0, messenger);
            d.settle();
            d.advanceTo(2, Phase.MAIN1);
            d.activate(1, d.hand("Mystical Space Typhoon", 1), messenger);
            d.settle();
            assertFalse(d.canUse(1, guardian), "pas à l'adversaire");
            d.advanceTo(3, Phase.MAIN1);
            assertFalse(d.canUse(0, guardian), "envoyée au tour précédent");
        }

        @Test
        void faceDownOrUnderMaskOfRestrictItCannotBeUsed() {
            RealDuel d = new RealDuel();
            CardInstance guardian = d.monster("Fairy Guardian", 0, BattlePosition.FACE_DOWN_DEFENSE);
            CardInstance mst = d.setCard("Mystical Space Typhoon", 1);
            CardInstance messenger = d.hand("Messenger of Peace", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, messenger);
            d.activate(1, mst, messenger);
            d.settle();
            assertFalse(d.canUse(0, guardian), "face verso");
            d.ok(0, new Action.FlipSummon(guardian.uid));
            d.settle();
            assertTrue(d.canUse(0, guardian), "retournée : utilisable");
        }

        @Test
        void listsOnlyEligibleSpells() {
            RealDuel d = new RealDuel();
            CardInstance guardian = d.monster("Fairy Guardian", 0);
            CardInstance oldSpell = d.grave("Pot of Greed", 0);
            CardInstance trap = d.setCard("Jar of Greed", 0);
            CardInstance messenger = d.hand("Messenger of Peace", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, messenger);
            d.settle();
            d.activate(0, d.hand("Heavy Storm", 0));
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, trap.zone());
            assertFalse(d.canUse(0, guardian), "détruites par son propre effet");
            CardInstance messenger2 = d.hand("Messenger of Peace", 0);
            CardInstance mst = d.setCard("Mystical Space Typhoon", 1);
            CardInstance dust = d.setCard("Dust Tornado", 1);
            CardInstance set2 = d.hand("Mystical Space Typhoon", 0);
            d.ok(0, new Action.SetSpellTrap(set2.uid));
            d.activate(0, messenger2);
            d.activate(1, mst, messenger2);
            d.settle();
            d.passAll();
            // le joueur 1 détruit aussi une Magie Posée avec Dust Tornado (fenêtre après la chaîne)
            if (d.canUse(1, dust)) { d.activate(1, dust, set2); d.settle(); }
            List<Integer> q = d.offer(0, guardian).orElseThrow().targetCandidates();
            assertTrue(q.contains(messenger2.uid));
            assertFalse(q.contains(oldSpell.uid));
            assertFalse(q.contains(messenger.uid));
            assertFalse(q.contains(trap.uid));
        }
    }

    // =====================================================================================================
    @Nested
    class JamDefender {
        RealDuel d;
        CardInstance defender, jam, beaver, attacker;

        void setUp(boolean activateFirst) {
            d = new RealDuel();
            defender = d.setCard("Jam Defender", 0);
            jam = d.monster("Revival Jam", 0, BattlePosition.FACE_UP_DEFENSE);
            beaver = d.monster("Beaver Warrior", 0);
            attacker = d.monster("Gaia The Fierce Knight", 1);
            if (activateFirst) {
                d.advanceTo(1, Phase.MAIN1);
                d.activate(0, defender);
                d.settle();
                assertTrue(defender.isFaceUp());
            }
        }

        @Test
        void redirectsTheAttackToRevivalJam() {
            setUp(true);
            d.toBattle(2);
            d.ok(1, new Action.DeclareAttack(attacker.uid, beaver.uid));
            PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision(),
                    "Jam Defender doit être proposé quand l'adversaire attaque un autre monstre");
            assertEquals(0, t.player());
            assertTrue(t.optional());
            assertEquals(List.of(jam.uid), t.trigger().targetCandidates());
            d.ok(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of(jam.uid)));
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, beaver.zone(), "Beaver Warrior n'est pas attaqué");
            assertEquals(8000, d.lp(0));
            assertTrue(d.events(DuelEvent.CardDestroyed.class).stream().anyMatch(x -> x.uid() == jam.uid && x.byBattle()),
                    "Revival Jam détruit au combat à la place");
        }

        /**
         * Règle officielle (référence EDOPro) : un Piège Continu activé EN RÉPONSE à la déclaration d'attaque n'applique pas
         * son effet à cette attaque (le moment « quand une attaque est déclarée » est passé quand la carte est face recto).
         */
        @Test
        void activatedInResponseToTheAttackItCannotRedirectThatAttack() {
            setUp(false);
            d.toBattle(2);
            d.ok(1, new Action.DeclareAttack(attacker.uid, beaver.uid));
            assertTrue(d.canUse(0, defender), "Jam Defender Posé peut être activé quand l'adversaire attaque");
            d.activate(0, defender);
            d.settle();
            assertTrue(defender.isFaceUp());
            assertEquals(ZoneType.GRAVEYARD, beaver.zone(), "cette attaque-ci n'est pas transférée");
        }

        /** La bonne façon : l'activer au début de la Battle Phase adverse, puis transférer l'attaque. */
        @Test
        void activatedAtTheStartOfTheOpponentsBattlePhaseItWorksForTheNextAttack() {
            setUp(false);
            d.advanceTo(2, Phase.MAIN1);
            d.ok(1, new Action.NextPhase());
            boolean done = false;
            for (int i = 0; i < 10 && !done; i++) {
                if (d.decision() instanceof PendingDecision.RespondWindow w && w.player() == 0 && d.canUse(0, defender)) {
                    d.activate(0, defender);
                    done = true;
                } else if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            }
            assertTrue(done, "fenêtre du début de la Battle Phase proposée au joueur 0");
            d.settle();
            assertTrue(defender.isFaceUp());
            d.ok(1, new Action.DeclareAttack(attacker.uid, beaver.uid));
            PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
            d.ok(0, new Action.Activate(defender.uid, t.trigger().effectKey(), List.of(jam.uid)));
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, beaver.zone());
        }

        @Test
        void notOfferedForADirectAttackOrAnAttackOnRevivalJam() {
            setUp(true);
            d.toBattle(2);
            d.ok(1, new Action.DeclareAttack(attacker.uid, jam.uid));
            assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == defender.uid);
            d.settle();
        }

        @Test
        void revivalJamComesBackAndCanBeUsedAgain() {
            setUp(true);
            d.toBattle(2);
            d.ok(1, new Action.DeclareAttack(attacker.uid, beaver.uid));
            PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
            d.ok(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of(jam.uid)));
            // Revival Jam détruit : son effet (payer 1000 LP) est proposé
            for (int i = 0; i < 30; i++) {
                PendingDecision dec = d.decision();
                if (dec instanceof PendingDecision.PlaceTrigger p && p.trigger().uid() == jam.uid)
                    d.ok(0, new Action.Activate(jam.uid, p.trigger().effectKey(), List.of()));
                else if (dec instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
                else if (dec instanceof PendingDecision.OpenGameState) break;
                else fail("inattendu : " + dec);
            }
            assertEquals(7000, d.lp(0));
            d.advanceTo(3, Phase.MAIN1);
            assertEquals(ZoneType.MONSTER_ZONE, jam.zone(), "revenu à la Standby Phase");
            assertEquals(BattlePosition.FACE_UP_DEFENSE, jam.position());
        }
    }

    // =====================================================================================================
    @Nested
    class BlindDestruction {
        @Test
        void rollsEveryStandbyPhaseOfItsControllerAndDestroysTheRightLevels() {
            int checked = 0;
            boolean[] seen = new boolean[7];
            for (long seed = 1; seed <= 40 && checked < 40; seed++) {
                RealDuel d = new RealDuel(seed);
                CardInstance blind = d.setCard("Blind Destruction", 0);
                CardInstance l4 = d.monster("Beaver Warrior", 1), l7 = d.monster("Gaia The Fierce Knight", 1);
                CardInstance l3 = d.monster("Fairy Guardian", 0), l8 = d.monster("Dark Necrofear", 0);
                CardInstance down = d.monster("Mystic Horseman", 0, BattlePosition.FACE_DOWN_DEFENSE);
                d.advanceTo(1, Phase.MAIN1);
                d.activate(0, blind);
                d.settle();
                d.advanceTo(2, Phase.MAIN1);
                assertTrue(d.events(DuelEvent.DiceRolled.class).isEmpty(), "pas pendant la Standby Phase de l'adversaire");
                d.advanceTo(3, Phase.MAIN1);
                List<DuelEvent.DiceRolled> rolls = d.events(DuelEvent.DiceRolled.class);
                assertEquals(1, rolls.size(), "un lancer à votre Standby Phase (seed " + seed + ")");
                int v = rolls.getFirst().value();
                seen[v] = true;
                assertEquals(v == 4 ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, l4.zone(), "Niveau 4, dé " + v);
                assertEquals(v == 3 ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, l3.zone(), "Niveau 3, dé " + v);
                assertEquals(v == 6 ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, l7.zone(), "Niveau 7, dé " + v);
                assertEquals(v == 6 ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, l8.zone(), "Niveau 8, dé " + v);
                assertEquals(ZoneType.SPELL_TRAP_ZONE, blind.zone(), "reste sur le Terrain");
                d.advanceTo(5, Phase.MAIN1);
                assertEquals(2, d.events(DuelEvent.DiceRolled.class).size(), "chaque Standby Phase");
                checked++;
                assertNotNull(down);
            }
            for (int v = 1; v <= 6; v++) assertTrue(seen[v], "valeur " + v + " jamais tirée");
        }

        @Test
        void activatedDuringYourOwnStandbyPhaseItWaitsForTheNextOne() {
            RealDuel d = new RealDuel();
            CardInstance blind = d.setCard("Blind Destruction", 0);
            d.advanceTo(3, Phase.STANDBY);
            if (d.canUse(0, blind)) {
                d.activate(0, blind);
                d.settle();
            }
            d.advanceTo(3, Phase.MAIN1);
            d.advanceTo(5, Phase.MAIN1);
            assertTrue(d.events(DuelEvent.DiceRolled.class).size() >= 1);
        }
    }

    // =====================================================================================================
    @Nested
    class EkibyoDrakmord {
        @Test
        void onAnOpponentMonsterDestroysItAtTheEndOfItsControllersSecondTurnAndComesBack() {
            RealDuel d = new RealDuel();
            CardInstance horse = d.monster("Mystic Horseman", 1);
            CardInstance ekibyo = d.hand("Ekibyo Drakmord", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, ekibyo, horse);
            d.settle();
            assertEquals(ZoneType.SPELL_TRAP_ZONE, ekibyo.zone());
            d.toBattle(4);
            assertEquals(com.ygocraft.engine.DuelEngine.E_CANNOT_ATTACK,
                    d.submit(1, new Action.DeclareAttack(horse.uid, Action.DeclareAttack.DIRECT)).errorKey());
            d.advanceTo(5, Phase.MAIN1);
            assertEquals(ZoneType.MONSTER_ZONE, horse.zone(), "1er tour de son contrôleur (tour 4) : toujours là");
            d.advanceTo(6, Phase.MAIN1);
            assertEquals(ZoneType.MONSTER_ZONE, horse.zone());
            d.advanceTo(7, Phase.MAIN1);
            assertEquals(ZoneType.GRAVEYARD, horse.zone(), "détruit à la fin du 2e tour de son contrôleur (tour 6)");
            assertEquals(ZoneType.HAND, ekibyo.zone(), "Ekibyo revient dans la main");
            assertEquals(0, ekibyo.controller());
        }

        @Test
        void onYourOwnMonster() {
            RealDuel d = new RealDuel();
            CardInstance beaver = d.monster("Beaver Warrior", 0);
            CardInstance ekibyo = d.hand("Ekibyo Drakmord", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, ekibyo, beaver);
            d.settle();
            d.advanceTo(5, Phase.MAIN1);
            assertEquals(ZoneType.MONSTER_ZONE, beaver.zone(), "le tour 3 (activation, son tour) est le 1er");
            d.advanceTo(6, Phase.MAIN1);
            assertEquals(ZoneType.GRAVEYARD, beaver.zone(), "détruit à la fin du tour 5 (2e tour de son contrôleur)");
            assertEquals(ZoneType.HAND, ekibyo.zone());
        }

        @Test
        void ifTheMonsterLeavesEarlyEkibyoGoesToTheGraveyard() {
            RealDuel d = new RealDuel();
            CardInstance horse = d.monster("Mystic Horseman", 1);
            CardInstance ekibyo = d.hand("Ekibyo Drakmord", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, ekibyo, horse);
            d.settle();
            d.activate(0, d.hand("Fissure", 0));
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, horse.zone());
            assertEquals(ZoneType.GRAVEYARD, ekibyo.zone());
            d.advanceTo(7, Phase.MAIN1);
            assertEquals(ZoneType.GRAVEYARD, ekibyo.zone());
        }

        @Test
        void countsTheTurnsOfTheCurrentControllerAfterAControlChange() {
            RealDuel d = new RealDuel();
            CardInstance horse = d.monster("Mystic Horseman", 1);
            CardInstance ekibyo = d.hand("Ekibyo Drakmord", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, ekibyo, horse);
            d.settle();
            d.activate(0, d.hand("Snatch Steal", 0), horse);
            d.settle();
            assertEquals(0, horse.controller(), "pris par Snatch Steal");
            d.advanceTo(5, Phase.MAIN1);
            assertEquals(ZoneType.MONSTER_ZONE, horse.zone(), "tour 3 (son nouveau contrôleur) : 1er tour compté");
            d.advanceTo(6, Phase.MAIN1);
            assertEquals(ZoneType.GRAVEYARD, horse.zone(), "détruit à la fin du tour 5 (2e tour de son contrôleur actuel), pas du 7");
            assertEquals(ZoneType.HAND, ekibyo.zone());
        }

        @Test
        void turnsLeftAreShownToBothPlayers() {
            RealDuel d = new RealDuel();
            CardInstance horse = d.monster("Mystic Horseman", 1);
            CardInstance ekibyo = d.hand("Ekibyo Drakmord", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, ekibyo, horse);
            d.settle();
            for (int viewer = 0; viewer < 2; viewer++) {
                CardView v = d.e.viewFor(viewer).cards().stream().filter(c -> c.uid() == ekibyo.uid).findFirst().orElseThrow();
                assertNotNull(v);
                assertTrue(d.e.viewFor(viewer).markersOf(ekibyo.uid).stream()
                        .anyMatch(m -> m.key().equals("shown_ekibyo_left") && m.value() == 2), "2 tours restants, vus par tous");
            }
        }
    }

    // =====================================================================================================
    @Nested
    class BaitDoll {
        @Test
        void forcesATrapWithCorrectTimingAndShufflesItselfIntoTheDeck() {
            RealDuel d = new RealDuel();
            CardInstance jar = d.setCard("Jar of Greed", 1);
            int hand = d.e.state().player(1).hand().size();
            CardInstance doll = d.hand("Bait Doll", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, doll, jar);
            d.settle();
            assertEquals(hand + 1 + 1, d.e.state().player(1).hand().size(), "pioche du tour 2 + Jar of Greed");
            assertEquals(ZoneType.GRAVEYARD, jar.zone());
            assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.id() == doll.data.id()), "Bait Doll dans le Deck");
            assertTrue(d.where(0, ZoneType.GRAVEYARD, c -> c.data.id() == doll.data.id()).isEmpty());
        }

        @Test
        void destroysATrapWhoseTimingIsWrong() {
            RealDuel d = new RealDuel();
            CardInstance hole = d.setCard("Trap Hole", 1);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, d.hand("Bait Doll", 0), hole);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, hole.zone());
        }

        @Test
        void aSetSpellIsTurnedBackFaceDown() {
            RealDuel d = new RealDuel();
            CardInstance pot = d.setCard("Pot of Greed", 1);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, d.hand("Bait Doll", 0), pot);
            d.settle();
            assertEquals(ZoneType.SPELL_TRAP_ZONE, pot.zone());
            assertFalse(pot.isFaceUp());
            assertTrue(d.events(DuelEvent.CardRevealed.class).stream().anyMatch(r -> r.uid() == pot.uid), "révélée");
        }

        @Test
        void aForcedTrapThatTargetsLetsItsControllerChoose() {
            RealDuel d = new RealDuel();
            CardInstance dust = d.setCard("Dust Tornado", 1);
            CardInstance mine = d.setCard("Pot of Greed", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, d.hand("Bait Doll", 0), dust);
            d.passAll();
            PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
            assertEquals(1, q.player(), "le contrôleur du Piège choisit, pendant la résolution de Bait Doll");
            assertEquals("ygocraft.select.forced_targets", q.promptKey());
            assertTrue(q.candidates().contains(mine.uid));
            d.ok(1, new Action.Select(List.of(mine.uid)));
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, mine.zone());
            assertEquals(ZoneType.GRAVEYARD, dust.zone());
            assertTrue(d.events(DuelEvent.ChainLinkAdded.class).stream().noneMatch(a -> a.uid() == dust.uid),
                    "sans chaîne (référence EDOPro) : personne ne peut y répondre");
        }

        @Test
        void aContinuousTrapForcedStaysFaceUp() {
            RealDuel d = new RealDuel();
            CardInstance holiday = d.setCard("The Emperor's Holiday", 1);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, d.hand("Bait Doll", 0), holiday);
            d.settle();
            assertEquals(ZoneType.SPELL_TRAP_ZONE, holiday.zone());
            assertTrue(holiday.isFaceUp());
        }

        @Test
        void cannotTargetItsOwnTrapPlacedThisTurnIsFine() {
            RealDuel d = new RealDuel();
            CardInstance doll = d.hand("Bait Doll", 0);
            d.advanceTo(3, Phase.MAIN1);
            assertFalse(d.canUse(0, doll), "aucune carte Posée : pas de cible");
            CardInstance jar = d.hand("Jar of Greed", 1);
            assertNotNull(jar);
            CardInstance own = d.hand("Jar of Greed", 0);
            d.ok(0, new Action.SetSpellTrap(own.uid));
            assertTrue(d.canUse(0, doll), "peut cibler sa propre carte Posée");
            d.activate(0, doll, own);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, own.zone(), "Jar of Greed forcée (Posée ce tour-ci, mais forcée)");
        }
    }

    // =====================================================================================================
    @Nested
    class SpiritElimination {
        @Test
        void darkNecrofearBanishesFieldFiendsInstead() {
            RealDuel d = new RealDuel();
            for (int i = 0; i < 3; i++) d.grave("Dark Necrofear", 0);
            List<CardInstance> graveFiends = d.where(0, ZoneType.GRAVEYARD, c -> c.data.isMonster());
            CardInstance a = d.monster("Nuvia the Wicked", 0), b = d.monster("Darklord Marie", 0), c = d.monster("Nuvia the Wicked", 0);
            CardInstance notFiend = d.monster("Beaver Warrior", 0);
            CardInstance hiddenFiend = d.monster("Nuvia the Wicked", 0, BattlePosition.FACE_DOWN_DEFENSE);
            CardInstance necro = d.hand("Dark Necrofear", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, d.hand("Spirit Elimination", 0));
            d.settle();
            d.ok(0, new Action.ProcedureSummon(necro.uid, List.of(), Action.ANY_ZONE));
            PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
            assertEquals(java.util.Set.of(a.uid, b.uid, c.uid), new java.util.HashSet<>(q.candidates()),
                    "seulement les Démons face recto du Terrain, pas ceux du Cimetière");
            assertFalse(q.candidates().contains(notFiend.uid));
            assertFalse(q.candidates().contains(hiddenFiend.uid));
            d.ok(0, new Action.Select(List.of(a.uid, b.uid, c.uid)));
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, necro.zone());
            for (CardInstance x : List.of(a, b, c)) assertEquals(ZoneType.BANISHED, x.zone());
            for (CardInstance x : graveFiends) assertEquals(ZoneType.GRAVEYARD, x.zone(), "le Cimetière n'est pas touché");
        }

        @Test
        void withoutEnoughFieldSubstitutesTheGraveyardCannotBeUsed() {
            RealDuel d = new RealDuel();
            for (int i = 0; i < 3; i++) d.grave("Dark Necrofear", 0);
            d.monster("Nuvia the Wicked", 0);
            CardInstance necro = d.hand("Dark Necrofear", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.ok(0, new Action.ProcedureSummon(necro.uid, List.of(), Action.ANY_ZONE));   // sans Spirit Elimination : le Cimetière
            assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
            RealDuel d2 = new RealDuel();
            for (int i = 0; i < 3; i++) d2.grave("Dark Necrofear", 0);
            d2.monster("Nuvia the Wicked", 0);
            CardInstance necro2 = d2.hand("Dark Necrofear", 0);
            d2.advanceTo(3, Phase.MAIN1);
            d2.activate(0, d2.hand("Spirit Elimination", 0));
            d2.settle();
            assertFalse(d2.submit(0, new Action.ProcedureSummon(necro2.uid, List.of(), Action.ANY_ZONE)).accepted(),
                    "1 seul Démon sur le Terrain : impossible, même avec 3 au Cimetière");
        }

        @Test
        void theRockSpiritNeedsAnEarthMonsterOnTheField() {
            RealDuel d = new RealDuel();
            d.grave("Beaver Warrior", 0);
            CardInstance water = d.monster("Revival Jam", 0);
            CardInstance rock = d.hand("The Rock Spirit", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, d.hand("Spirit Elimination", 0));
            d.settle();
            assertFalse(d.submit(0, new Action.ProcedureSummon(rock.uid, List.of(), Action.ANY_ZONE)).accepted(), "pas de monstre TERRE");
            CardInstance earth = d.monster("Mystic Horseman", 0);
            d.ok(0, new Action.ProcedureSummon(rock.uid, List.of(), Action.ANY_ZONE));
            PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
            assertEquals(List.of(earth.uid), q.candidates());
            assertNotNull(water);
        }

        @Test
        void bazooBanishesOtherFieldMonsters() {
            RealDuel d = new RealDuel();
            CardInstance bazoo = d.monster("Bazoo the Soul-Eater", 0);
            CardInstance dead = d.grave("Beaver Warrior", 0);
            CardInstance other = d.monster("Mystic Horseman", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, d.hand("Spirit Elimination", 0));
            d.settle();
            d.activate(0, bazoo);
            PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
            assertEquals(List.of(other.uid), q.candidates());
            d.ok(0, new Action.Select(List.of(other.uid)));
            d.settle();
            assertEquals(ZoneType.BANISHED, other.zone());
            assertEquals(ZoneType.GRAVEYARD, dead.zone());
            assertEquals(1600 + 300, d.e.effectiveAtk(bazoo));
        }

        /** Effets qui bannissent des monstres d'un Cimetière (référence EDOPro, aux.SpElimFilter) : le Terrain à la place. */
        @Test
        void soulReleaseTargetsYourFieldMonstersInsteadOfYourGraveyardMonsters() {
            RealDuel d = new RealDuel();
            CardInstance deadMine = d.grave("Beaver Warrior", 0);
            CardInstance spellMine = d.grave("Dark Hole", 0);
            CardInstance deadTheirs = d.grave("Mystic Horseman", 1);
            CardInstance fieldMine = d.monster("Celtic Guardian", 0);
            CardInstance hiddenMine = d.monster("Mystical Elf", 0, BattlePosition.FACE_DOWN_DEFENSE);
            CardInstance fieldTheirs = d.monster("Gemini Elf", 1);
            CardInstance release = d.hand("Soul Release", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, d.hand("Spirit Elimination", 0));
            d.settle();
            var offer = d.offer(0, release).orElseThrow();
            assertFalse(offer.targetCandidates().contains(deadMine.uid), "vos monstres du Cimetière : remplacés");
            assertFalse(offer.targetCandidates().contains(fieldTheirs.uid), "Spirit Elimination ne vaut que pour vous");
            d.activate(0, release, fieldMine, hiddenMine, spellMine, deadTheirs);
            d.settle();
            for (CardInstance x : List.of(fieldMine, hiddenMine, spellMine, deadTheirs)) assertEquals(ZoneType.BANISHED, x.zone());
            assertEquals(ZoneType.GRAVEYARD, deadMine.zone());
        }

        @Test
        void dimensionJarOpponentBanishesFromYourFieldInstead() {
            RealDuel d = new RealDuel();
            CardInstance jar = d.monster("Dimension Jar", 0, BattlePosition.FACE_DOWN_DEFENSE);
            CardInstance deadMine = d.grave("Beaver Warrior", 0);
            CardInstance fieldMine = d.monster("Celtic Guardian", 0);
            CardInstance deadTheirs = d.grave("Mystic Horseman", 1);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, d.hand("Spirit Elimination", 0));
            d.settle();
            MfcBatchETest.flip(d, 0, jar);
            PendingDecision.SelectCards q0 = PgdBatchBTest.until(d, "ygocraft.select.banish_opponent_graveyard");
            assertEquals(List.of(deadTheirs.uid), q0.candidates(), "le Cimetière adverse n'est pas concerné");
            d.ok(0, new Action.Select(List.of()));
            PendingDecision.SelectCards q1 = PgdBatchBTest.until(d, "ygocraft.select.banish_opponent_graveyard");
            assertEquals(1, q1.player());
            assertTrue(q1.candidates().contains(fieldMine.uid));
            assertFalse(q1.candidates().contains(deadMine.uid));
            d.ok(1, new Action.Select(List.of(fieldMine.uid)));
            d.settle();
            assertEquals(ZoneType.BANISHED, fieldMine.zone());
            assertEquals(ZoneType.GRAVEYARD, deadMine.zone());
        }

        @Test
        void canBeActivatedAndTheEffectEndsWithTheTurn() {
            RealDuel d = new RealDuel();
            CardInstance elim = d.hand("Spirit Elimination", 0);
            d.advanceTo(1, Phase.MAIN1);
            assertTrue(d.canUse(0, elim));
            d.activate(0, elim);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, elim.zone());
            CardInstance bazoo = d.monster("Bazoo the Soul-Eater", 0);
            CardInstance dead = d.grave("Beaver Warrior", 0);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, bazoo);
            PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
            assertEquals(List.of(dead.uid), q.candidates(), "tour suivant : de nouveau le Cimetière");
        }
    }
}
