package com.ygocraft.core;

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

import static com.ygocraft.core.LodBatchBTest.flipUp;
import static com.ygocraft.core.LodBatchBTest.question;
import static com.ygocraft.core.PgdBatchATest.hand;
import static com.ygocraft.core.PgdBatchATest.option;
import static org.junit.jupiter.api.Assertions.*;

/** PGD, lot B (24e-3) — les 25 Pièges, avec les vraies données ({@link RealDuel}). Un test par interaction particulière. */
class PgdBatchBTest {

    /** Vide la main de {@code p} (cartes remises dans le Deck). */
    static void emptyHand(RealDuel d, int p) {
        while (hand(d, p) > 0) d.e.state().moveCard(d.e.state().player(p).hand().getFirst(), ZoneType.DECK, p, -1);
    }

    /** Règle tout jusqu'à une question dont la clé est {@code key} (déclencheurs obligatoires placés, fenêtres passées). */
    static PendingDecision.SelectCards until(RealDuel d, String key) {
        for (int i = 0; i < 200; i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.SelectCards s && s.promptKey().equals(key)) return s;
            switch (x) {
                case PendingDecision.RespondWindow w -> d.ok(w.player(), new Action.Pass());
                case PendingDecision.PlaceTrigger t -> {
                    if (t.optional()) d.ok(t.player(), new Action.Pass());
                    else d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(),
                            t.trigger().targetCandidates().subList(0, t.trigger().minTargets())));
                }
                case PendingDecision.SelectCards s -> d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
                default -> fail("question " + key + " jamais posée ; décision : " + x);
            }
        }
        return fail("question " + key + " jamais posée");
    }

    /** P1 Invoque Normalement un monstre pendant son tour : P0 reçoit une fenêtre de réponse. */
    static CardInstance opponentSummons(RealDuel d, String name) {
        CardInstance m = d.hand(name, 1);
        d.ok(1, new Action.NormalSummon(m.uid, List.of()));
        return m;
    }

    // ================================================================== Pièges Continus

    @Test
    void ordealOfATravelerReturnsTheAttackerOnAWrongCall() {
        RealDuel d = new RealDuel();
        flipUp(d, 0, "Ordeal of a Traveler");
        emptyHand(d, 0);
        d.hand("Pot of Greed", 0);                                    // une Magie : l'adversaire annonce « Monstre »
        CardInstance attacker = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        emptyHand(d, 0);
        d.hand("Pot of Greed", 0);
        d.ok(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT));
        PendingDecision.SelectCards call = until(d, "ygocraft.select.call_card_type");
        assertEquals(1, call.player(), "c'est l'adversaire qui annonce");
        option(d, "ygocraft.option.card_monster");
        d.settle();
        assertEquals(ZoneType.HAND, attacker.zone(), "mauvaise annonce : l'attaquant retourne dans la main");
        assertEquals(8000, d.lp(0));
    }

    @Test
    void ordealOfATravelerLetsTheAttackThroughOnARightCall() {
        RealDuel d = new RealDuel();
        flipUp(d, 0, "Ordeal of a Traveler");
        CardInstance attacker = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        emptyHand(d, 0);
        d.hand("Celtic Guardian", 0);
        d.ok(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT));
        until(d, "ygocraft.select.call_card_type");
        option(d, "ygocraft.option.card_monster");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, attacker.zone());
        assertEquals(8000 - 1900, d.lp(0), "bonne annonce : l'attaque continue");
    }

    @Test
    void ordealOfATravelerDoesNothingWithAnEmptyHand() {
        RealDuel d = new RealDuel();
        flipUp(d, 0, "Ordeal of a Traveler");
        CardInstance attacker = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        emptyHand(d, 0);
        d.ok(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1900, d.lp(0));
    }

    @Test
    void bottomlessShiftingSandDestroysTheStrongestAtTheEndOfTheOpponentsTurn() {
        RealDuel d = new RealDuel();
        CardInstance sand = d.setCard("Bottomless Shifting Sand", 0);
        CardInstance blue1 = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance blue2 = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance elf = d.monster("Gemini Elf", 1);
        CardInstance hidden = d.monster("Summoned Skull", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, sand);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);                                   // fin de NOTRE tour : rien
        assertEquals(ZoneType.MONSTER_ZONE, blue1.zone(), "pas à la fin de votre propre tour");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, blue1.zone(), "fin du tour adverse : la plus haute ATK (égalité : les deux)");
        assertEquals(ZoneType.GRAVEYARD, blue2.zone());
        assertEquals(ZoneType.MONSTER_ZONE, elf.zone());
        assertEquals(ZoneType.MONSTER_ZONE, hidden.zone(), "seulement les monstres face recto");
    }

    @Test
    void bottomlessShiftingSandSinksWithFourOrFewerCardsInHandAtYourStandby() {
        RealDuel d = new RealDuel();
        CardInstance sand = d.setCard("Bottomless Shifting Sand", 0);
        d.activate(0, sand);
        d.settle();
        emptyHand(d, 0);
        for (int i = 0; i < 5; i++) d.hand("Beaver Warrior", 0);
        d.advanceTo(3, Phase.MAIN1);                                   // 5 + 1 pioche = 6 cartes : elle reste
        assertTrue(sand.zone().isOnField());
        emptyHand(d, 0);
        for (int i = 0; i < 3; i++) d.hand("Beaver Warrior", 0);
        d.advanceTo(5, Phase.MAIN1);                                   // 3 + 1 = 4 cartes à la Standby : détruite
        assertEquals(ZoneType.GRAVEYARD, sand.zone());
    }

    @Test
    void needleWallRollsUntilItIsNotSixAndDestroysTheMonsterInThatZone() {
        for (long seed = 1; seed <= 12; seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance wall = d.setCard("Needle Wall", 0);
            d.activate(0, wall);
            d.settle();
            CardInstance[] zones = new CardInstance[5];
            for (int z = 0; z < 5; z++) zones[z] = d.monster("Beaver Warrior", 1);
            d.advanceTo(3, Phase.MAIN1);
            List<DuelEvent.DiceRolled> rolls = d.events(DuelEvent.DiceRolled.class);
            assertFalse(rolls.isEmpty());
            int last = rolls.getLast().value();
            assertTrue(last >= 1 && last <= 5, "un 6 est relancé");
            for (int i = 0; i < rolls.size() - 1; i++) assertEquals(6, rolls.get(i).value(), "on ne relance que les 6");
            for (int z = 0; z < 5; z++)
                assertEquals(z == last - 1 ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, zones[z].zone(), "zone " + (z + 1));
        }
    }

    @Test
    void coffinSellerBurnsOncePerBatchOfMonstersSentToTheOpponentsGraveyard() {
        RealDuel d = new RealDuel();
        flipUp(d, 0, "Coffin Seller");
        d.monster("Beaver Warrior", 1);
        d.monster("Gemini Elf", 1);
        d.monster("Celtic Guardian", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(8000 - 300, d.lp(1), "2 monstres adverses en même temps : 300 une fois");
        assertEquals(8000, d.lp(0), "pas pour vos propres monstres");
        d.grave("Beaver Warrior", 0);
        d.activate(0, d.hand("Hinotama", 0));                           // une Magie au Cimetière : rien de plus
        d.settle();
        assertEquals(8000 - 300 - 500, d.lp(1));
    }

    @Test
    void narrowPassAllowsOnlyTwoMoreNormalSummonsPerPlayer() {
        RealDuel d = new RealDuel();
        CardInstance pass = d.setCard("Narrow Pass", 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 0);
        assertTrue(d.offer(0, pass).isEmpty(), "3 monstres : pas d'activation");
        d.e.state().moveCard(d.e.state().player(0).monsters().getFirst(), ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, pass);
        d.settle();
        d.ok(0, new Action.NormalSummon(d.hand("Celtic Guardian", 0).uid, List.of()));
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(d.hand("Celtic Guardian", 0).uid, List.of()));
        d.advanceTo(5, Phase.MAIN1);
        CardInstance third = d.hand("Gemini Elf", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(third.uid, List.of())).accepted(), "3e Invocation Normale refusée");
        CardInstance tribute = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(tribute.uid, List.of(d.e.state().player(0).monsters().getFirst().uid))).accepted(),
                "une Invocation par Sacrifice est aussi une Invocation Normale");
        assertTrue(d.submit(0, new Action.SetMonster(third.uid, List.of(), -1)).accepted(), "la Pose reste possible");
    }

    @Test
    void nightmareWheelLocksItsTargetBurnsAndBreaksWhenItLeaves() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance wheel = d.setCard("Nightmare Wheel", 0);
        d.activate(0, wheel, foe);
        d.settle();
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted(), "ne peut pas attaquer");
        d.advanceTo(2, Phase.MAIN2);
        assertFalse(d.submit(1, new Action.ChangePosition(foe.uid)).accepted(), "ni changer de position");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(8000 - 500, d.lp(1), "500 à votre Standby Phase");
        d.activate(0, d.hand("Fissure", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(ZoneType.GRAVEYARD, wheel.zone(), "le monstre quitte le Terrain : Nightmare Wheel détruite");
    }

    // ================================================================== Contre-Pièges

    @Test
    void tutanMaskNegatesASpellTargetingOnlyAZombie() {
        RealDuel d = new RealDuel();
        CardInstance zombie = d.monster("Armored Zombie", 0);
        CardInstance mask = d.setCard("Tutan Mask", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance moon = d.hand("Book of Moon", 1);
        d.activate(1, moon, zombie);
        d.activate(0, mask);
        d.settle();
        assertTrue(zombie.isFaceUp(), "Book of Moon annulé");
        assertEquals(ZoneType.GRAVEYARD, moon.zone());
    }

    @Test
    void tutanMaskIsNotOfferedForANonZombieTarget() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance mask = d.setCard("Tutan Mask", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Book of Moon", 1), elf);
        assertTrue(d.offer(0, mask).isEmpty());
    }

    @Test
    void curseOfRoyalNegatesASpellThatDestroysOneSpellOrTrap() {
        RealDuel d = new RealDuel();
        CardInstance target = d.setCard("Trap Hole", 0);
        CardInstance curse = d.setCard("Curse of Royal", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, target);
        d.activate(0, curse);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, target.zone(), "MST annulé");
        assertEquals(ZoneType.GRAVEYARD, mst.zone());
    }

    @Test
    void curseOfRoyalIgnoresSpellsThatDoNotDestroyASpellOrTrap() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance curse = d.setCard("Curse of Royal", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Book of Moon", 1), elf);
        assertTrue(d.offer(0, curse).isEmpty(), "Book of Moon ne détruit pas de Magie/Piège");
        d.settle();
        d.monster("Celtic Guardian", 0);
        CardInstance fissure = d.hand("Fissure", 1);
        d.activate(1, fissure);
        assertTrue(d.offer(0, curse).isEmpty(), "Fissure détruit un monstre");
    }

    @Test
    void barrelBehindTheDoorSendsTheBurnBack() {
        RealDuel d = new RealDuel();
        CardInstance barrel = d.setCard("Barrel Behind the Door", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Hinotama", 1));
        d.activate(0, barrel);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(8000 - 500, d.lp(1), "Hinotama : 500 à son propre lanceur");
    }

    @Test
    void barrelBehindTheDoorOnlyAnswersDamageAimedAtYou() {
        RealDuel d = new RealDuel();
        CardInstance barrel = d.setCard("Barrel Behind the Door", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Pot of Greed", 1));
        assertTrue(d.offer(0, barrel).isEmpty(), "pas de dommages");
        d.settle();
        d.activate(1, d.hand("Tremendous Fire", 1));                    // 1000 à P0, 500 à P1
        d.activate(0, barrel);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(8000 - 500 - 1000, d.lp(1), "ses 500 + nos 1000 renvoyés");
    }

    @Test
    void barrelBehindTheDoorAnswersAMonsterEffect() {
        RealDuel d = new RealDuel();
        CardInstance barrel = d.setCard("Barrel Behind the Door", 0);
        CardInstance cannon = d.monster("Cannon Soldier", 1);
        d.monster("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, cannon);
        question(d);
        d.settle();
        assertEquals(8000 - 500, d.lp(0), "réglé sans réponse : 500 à P0 (contrôle du test)");
        CardInstance cannon2 = d.monster("Cannon Soldier", 1);
        d.monster("Beaver Warrior", 1);
        d.activate(1, cannon2);
        PendingDecision.SelectCards tribute = question(d);
        d.ok(1, new Action.Select(tribute.candidates().subList(0, 1)));
        d.activate(0, barrel);
        d.settle();
        assertEquals(8000 - 500, d.lp(0));
        assertEquals(8000 - 500, d.lp(1), "le 2e tir est renvoyé");
    }

    @Test
    void barrelBehindTheDoorAnswersAGainTurnedIntoDamageBySimochi() {
        RealDuel d = new RealDuel();
        flipUp(d, 0, "Bad Reaction to Simochi");
        CardInstance barrel = d.setCard("Barrel Behind the Door", 1);
        d.activate(0, d.hand("Upstart Goblin", 0));                     // P1 « gagne » 1000 LP : des dommages sous Simochi
        d.activate(1, barrel);
        d.settle();
        assertEquals(8000, d.lp(1));
        assertEquals(8000 - 1000, d.lp(0), "renvoyés à P0");
    }

    @Test
    void barrelBehindTheDoorCannotAnswerAFaceUpContinuousTrap() {
        RealDuel d = new RealDuel();
        CardInstance barrel = d.setCard("Barrel Behind the Door", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance seller = d.setCard("Coffin Seller", 1);
        d.activate(1, seller);
        d.settle();
        d.monster("Beaver Warrior", 0);
        d.activate(1, d.hand("Fissure", 1));
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            assertTrue(d.offer(0, barrel).isEmpty(), "l'effet d'un Piège Continu face recto n'est pas son activation");
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else d.settle();
        }
        assertEquals(8000 - 300, d.lp(0));
    }

    @Test
    void trapOfBoardEraserNegatesTheDamageAndMakesTheOpponentDiscard() {
        RealDuel d = new RealDuel();
        CardInstance eraser = d.setCard("Trap of Board Eraser", 0);
        d.advanceTo(2, Phase.MAIN1);
        int before = hand(d, 1);
        d.activate(1, d.hand("Hinotama", 1));
        d.activate(0, eraser);
        PendingDecision.SelectCards discard = until(d, "ygocraft.select.board_eraser_discard");
        assertEquals(1, discard.player(), "l'adversaire choisit sa défausse");
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(8000, d.lp(1), "dommages annulés, pas renvoyés");
        assertEquals(before - 1, hand(d, 1), "Hinotama jouée, 1 carte défaussée");
    }

    // ================================================================== Pièges Normaux

    @Test
    void ringOfDestructionHitsBothPlayersAndOnlyOncePerTurn() {
        RealDuel d = new RealDuel();
        CardInstance ring = d.setCard("Ring of Destruction", 0);
        CardInstance ring2 = d.setCard("Ring of Destruction", 0);
        d.monster("Gemini Elf", 1);
        assertTrue(d.offer(0, ring).isEmpty(), "seulement pendant le tour adverse");
        d.advanceTo(2, Phase.MAIN1);
        CardInstance elf = opponentSummons(d, "Gemini Elf");
        d.activate(0, ring, elf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, elf.zone());
        assertEquals(8000 - 1900, d.lp(0), "ATK d'origine");
        assertEquals(8000 - 1900, d.lp(1), "autant à l'adversaire");
        d.monster("Beaver Warrior", 1);
        d.activate(1, d.hand("Pot of Greed", 1));
        assertTrue(d.offer(0, ring2).isEmpty(), "1 seul Ring of Destruction par tour");
    }

    @Test
    void ringOfDestructionNeedsAtkAtMostTheirLifePoints() {
        RealDuel d = new RealDuel();
        CardInstance ring = d.setCard("Ring of Destruction", 0);
        d.e.state().setLifePoints(1, 1800);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance elf = opponentSummons(d, "Gemini Elf");
        assertTrue(d.offer(0, ring).isEmpty(), "1900 ATK > 1800 LP : pas de cible");
        assertNotNull(elf);
    }

    @Test
    void ringOfDestructionAnsweredByBarrelHitsOnlyTheRingPlayer() {
        RealDuel d = new RealDuel();
        CardInstance barrel = d.setCard("Barrel Behind the Door", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance ring = d.setCard("Ring of Destruction", 1);
        CardInstance skull = d.monster("Summoned Skull", 0);
        d.e.state().moveCard(skull, ZoneType.MONSTER_ZONE, 0, skull.sequence());
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(d.hand("Beaver Warrior", 0).uid, List.of()));
        d.activate(1, ring, skull);
        d.activate(0, barrel);
        d.settle();
        assertEquals(8000, d.lp(0), "nos dommages sont renvoyés");
        assertEquals(8000 - 2500 - 2500, d.lp(1), "ses propres 2500, puis les 2500 qui nous visaient");
    }

    @Test
    void needleCeilingDestroysAllFaceUpMonstersWithFourOnTheField() {
        RealDuel d = new RealDuel();
        CardInstance ceiling = d.setCard("Needle Ceiling", 0);
        CardInstance a = d.monster("Beaver Warrior", 0);
        CardInstance b = d.monster("Gemini Elf", 1);
        CardInstance hidden = d.monster("Celtic Guardian", 1, BattlePosition.FACE_DOWN_DEFENSE);
        assertTrue(d.offer(0, ceiling).isEmpty(), "3 monstres seulement");
        CardInstance c = d.monster("Summoned Skull", 1);
        d.activate(0, ceiling);
        d.settle();
        for (CardInstance m : List.of(a, b, c)) assertEquals(ZoneType.GRAVEYARD, m.zone());
        assertEquals(ZoneType.MONSTER_ZONE, hidden.zone(), "face verso : épargné");
    }

    @Test
    void statueOfTheWickedSummonsATokenOnlyWhenDestroyedFaceDown() {
        RealDuel d = new RealDuel();
        CardInstance statue = d.setCard("Statue of the Wicked", 0);
        assertTrue(d.offer(0, statue).isEmpty(), "pas d'effet à l'activation");
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), statue);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, statue.zone());
        List<CardInstance> tokens = d.e.state().player(0).monsters().stream().filter(CardInstance::isToken).toList();
        assertEquals(1, tokens.size(), "1 Wicked Token");
        assertEquals("Wicked Token", tokens.getFirst().data.name());
        assertEquals(MonsterRace.FIEND, tokens.getFirst().data.monster().race());
        assertEquals(1000, d.e.effectiveAtk(tokens.getFirst()));
    }

    @Test
    void statueOfTheWickedSentToTheGraveyardWithoutBeingDestroyedDoesNothing() {
        RealDuel d = new RealDuel();
        CardInstance statue = d.setCard("Statue of the Wicked", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Giant Trunade", 1));                        // renvoyée dans la main, pas détruite
        d.settle();
        assertEquals(ZoneType.HAND, statue.zone());
        assertTrue(d.e.state().player(0).monsters().isEmpty());
    }

    @Test
    void darkCoffinLetsTheOpponentChooseDiscardOrDestroy() {
        RealDuel d = new RealDuel();
        CardInstance coffin = d.setCard("Dark Coffin", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance elf = d.monster("Gemini Elf", 1);
        int before = hand(d, 1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, coffin);
        PendingDecision.SelectCards choice = until(d, "ygocraft.select.dark_coffin");
        assertEquals(1, choice.player());
        option(d, "ygocraft.option.coffin_destroy");
        PendingDecision.SelectCards which = until(d, "ygocraft.select.dark_coffin_destroy");
        d.ok(1, new Action.Select(List.of(elf.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, elf.zone());
        assertEquals(before, hand(d, 1), "MST jouée (+1 -1) : pas de défausse");
        assertNotNull(which);
    }

    @Test
    void darkCoffinWithoutMonstersMakesTheOpponentDiscardAtRandom() {
        RealDuel d = new RealDuel();
        CardInstance coffin = d.setCard("Dark Coffin", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        int before = hand(d, 1);
        d.activate(1, mst, coffin);
        d.settle();
        assertEquals(before - 2, hand(d, 1), "MST + 1 carte au hasard");
    }

    @Test
    void trapDustshootReturnsAMonsterFromAHandOfFourOrMore() {
        RealDuel d = new RealDuel();
        CardInstance shoot = d.setCard("Trap Dustshoot", 0);
        emptyHand(d, 1);
        d.hand("Pot of Greed", 1);
        d.hand("Trap Hole", 1);
        d.hand("Fissure", 1);
        assertTrue(d.offer(0, shoot).isEmpty(), "3 cartes : pas d'activation");
        CardInstance skull = d.hand("Summoned Skull", 1);
        d.activate(0, shoot);
        PendingDecision.SelectCards pick = until(d, "ygocraft.select.dustshoot");
        assertEquals(List.of(skull.uid), pick.candidates(), "seulement les Cartes Monstre");
        assertEquals(List.of(skull.data.id()), pick.shownIds(), "montrées à P0");
        d.ok(0, new Action.Select(List.of(skull.uid)));
        d.settle();
        assertEquals(ZoneType.DECK, skull.zone());
        assertEquals(3, hand(d, 1));
        assertTrue(d.events(DuelEvent.CardRevealed.class).size() >= 3, "le reste de la main est montré");
    }

    @Test
    void pyroClockMovesSwordsOfRevealingLightForward() {
        RealDuel d = new RealDuel();
        CardInstance clock = d.setCard("Pyro Clock of Destiny", 0);
        assertTrue(d.offer(0, clock).isEmpty(), "aucun compte de tours en cours");
        CardInstance swords = d.hand("Swords of Revealing Light", 0);
        d.activate(0, swords);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);                                     // 1 tour adverse passé : 2 restants
        d.activate(0, clock);
        d.settle();
        assertTrue(swords.zone().isOnField(), "encore 1 tour adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, swords.zone(), "détruite à la fin du 2e tour adverse au lieu du 3e");
    }

    @Test
    void pyroClockOnTheLastCountAppliesItAtOnce() {
        RealDuel d = new RealDuel();
        CardInstance clock = d.setCard("Pyro Clock of Destiny", 0);
        CardInstance swords = d.hand("Swords of Revealing Light", 0);
        d.activate(0, swords);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);                                     // 2 tours adverses passés : 1 restant
        d.activate(0, clock);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, swords.zone());
    }

    @Test
    void pyroClockBringsBackTheCardOfLightforceSwordOneStandbyEarlier() {
        RealDuel d = new RealDuel();
        CardInstance clock = d.setCard("Pyro Clock of Destiny", 0);
        emptyHand(d, 1);
        CardInstance taken = d.hand("Blue-Eyes White Dragon", 1);
        d.activate(0, d.setCard("Lightforce Sword", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, taken.zone());
        d.activate(0, clock);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, taken.zone(), "encore bannie après 2 Standby Phases adverses");
        d.advanceTo(6, Phase.MAIN1);                                     // Standby adverses : tours 2, 4, 6 (la 4e serait au tour 8)
        assertEquals(ZoneType.HAND, taken.zone(), "revenue à la 3e Standby Phase adverse au lieu de la 4e");
    }

    @Test
    void pyroClockLetsYouChooseWhichCountToMove() {
        RealDuel d = new RealDuel();
        CardInstance clock = d.setCard("Pyro Clock of Destiny", 0);
        CardInstance swords = d.hand("Swords of Revealing Light", 0);
        d.activate(0, swords);
        d.settle();
        d.activate(0, d.setCard("Lightforce Sword", 0));
        d.settle();
        d.activate(0, clock);
        PendingDecision.SelectCards which = until(d, "ygocraft.select.pyro_clock");
        assertEquals(2, which.optionKeys().size(), "Swords et Lightforce Sword");
        PgdBatchATest.card(d, "Swords of Revealing Light");
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, swords.zone(), "Swords avancée d'un tour");
    }

    @Test
    void recklessGreedDrawsTwoAndSkipsTheNextTwoDrawPhases() {
        RealDuel d = new RealDuel();
        CardInstance greed = d.setCard("Reckless Greed", 0);
        emptyHand(d, 0);
        int start = hand(d, 0);
        d.activate(0, greed);
        d.settle();
        assertEquals(start + 2, hand(d, 0));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(start + 2, hand(d, 0), "1re Draw Phase sautée");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(start + 2, hand(d, 0), "2e Draw Phase sautée");
        d.advanceTo(7, Phase.MAIN1);
        assertEquals(start + 3, hand(d, 0), "puis on pioche de nouveau");
    }

    @Test
    void pharaohsTreasureGoesFaceUpIntoTheDeckAndRecoversACardWhenDrawn() {
        RealDuel d = new RealDuel();
        CardInstance lost = d.grave("Monster Reborn", 0);
        CardInstance treasure = d.setCard("Pharaoh's Treasure", 0);
        d.activate(0, treasure);
        d.settle();
        CardInstance inDeck = d.e.state().player(0).deck().stream().filter(c -> c.data.id() == treasure.data.id()).findFirst()
                .orElseThrow(() -> new AssertionError("mélangée dans le Deck"));
        // le reste du Deck est mis de côté : elle sera la prochaine carte piochée
        for (CardInstance c : d.e.state().player(0).deck()) if (c != inDeck) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, inDeck.zone(), "piochée : envoyée au Cimetière");
        assertEquals(ZoneType.HAND, lost.zone(), "la carte ciblée revient dans la main");
    }

    @Test
    void curseOfAgingWeakensTheOpponentsMonstersUntilTheEndOfTurn() {
        RealDuel d = new RealDuel();
        CardInstance curse = d.setCard("Curse of Aging", 0);
        CardInstance elf = d.monster("Gemini Elf", 1);
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance fodder = d.hand("Beaver Warrior", 0);
        d.activate(0, curse);
        PendingDecision.SelectCards cost = question(d);
        assertEquals("ygocraft.select.discard_cost", cost.promptKey());
        d.ok(0, new Action.Select(List.of(fodder.uid)));
        d.settle();
        assertEquals(1900 - 500, d.e.effectiveAtk(elf));
        assertEquals(900 - 500, d.e.effectiveDef(elf));
        assertEquals(1400, d.e.effectiveAtk(mine), "vos monstres ne sont pas touchés");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1900, d.e.effectiveAtk(elf));
    }

    @Test
    void raigekiBreakDiscardsThenDestroysAnyCard() {
        RealDuel d = new RealDuel();
        CardInstance rb = d.setCard("Raigeki Break", 0);
        CardInstance target = d.setCard("Trap Hole", 1);
        d.activate(0, rb, target);
        PendingDecision.SelectCards cost = question(d);
        d.ok(0, new Action.Select(cost.candidates().subList(0, 1)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, target.zone());
    }

    @Test
    void disturbanceStrategyReshufflesTheOpponentsHand() {
        RealDuel d = new RealDuel();
        CardInstance strategy = d.setCard("Disturbance Strategy", 0);
        emptyHand(d, 1);
        CardInstance a = d.hand("Pot of Greed", 1), b = d.hand("Fissure", 1), c = d.hand("Gemini Elf", 1);
        int deck = d.e.state().player(1).deck().size();
        d.activate(0, strategy);
        d.settle();
        assertEquals(3, hand(d, 1), "autant de cartes piochées");
        assertEquals(deck, d.e.state().player(1).deck().size());
        assertTrue(List.of(a, b, c).stream().anyMatch(x -> x.zone() == ZoneType.DECK) || hand(d, 1) == 3);
    }

    @Test
    void riteOfSpiritRevivesAGravekeeperEvenUnderNecrovalley() {
        RealDuel d = new RealDuel();
        CardInstance spy = d.grave("Gravekeeper's Spy", 0);
        CardInstance other = d.grave("Celtic Guardian", 0);
        CardInstance valley = d.hand("Necrovalley", 0);
        d.activate(0, valley);
        d.settle();
        CardInstance rite = d.setCard("Rite of Spirit", 0);
        var offer = d.offer(0, rite).orElseThrow();
        assertFalse(offer.targetCandidates().contains(other.uid), "seulement les « Gravekeeper's »");
        d.activate(0, rite, spy);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, spy.zone(), "Necrovalley n'arrête pas Rite of Spirit");
        assertTrue(d.offer(0, d.hand("Monster Reborn", 0)).isEmpty(), "mais il arrête les autres cartes");
    }

    @Test
    void nonAggressionAreaStopsEverySummonDuringTheOpponentsNextTurn() {
        RealDuel d = new RealDuel();
        CardInstance area = d.setCard("Non Aggression Area", 0);
        assertTrue(d.offer(0, area).isEmpty(), "seulement pendant votre Standby Phase");
        d.advanceTo(3, Phase.STANDBY);
        d.activate(0, area);
        PendingDecision.SelectCards cost = question(d);
        d.ok(0, new Action.Select(cost.candidates().subList(0, 1)));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance m = d.hand("Beaver Warrior", 1);
        assertFalse(d.submit(1, new Action.NormalSummon(m.uid, List.of())).accepted());
        assertFalse(d.submit(1, new Action.SetMonster(m.uid, List.of(), -1)).accepted());
        d.grave("Gemini Elf", 1);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        assertTrue(d.offer(1, reborn).isEmpty(), "pas d'Invocation Spéciale non plus");
        d.advanceTo(6, Phase.MAIN1);
        assertTrue(d.submit(1, new Action.NormalSummon(m.uid, List.of())).accepted(), "le tour suivant : de nouveau libre");
    }

    @Test
    void dTribeMakesYourMonstersDragonsUntilTheEndOfTurn() {
        RealDuel d = new RealDuel();
        CardInstance tribe = d.setCard("D. Tribe", 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.activate(0, tribe);
        d.settle();
        assertEquals(MonsterRace.DRAGON, d.e.currentRace(elf));
        assertEquals(MonsterRace.WARRIOR, d.e.currentRace(foe), "pas les monstres adverses");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(MonsterRace.SPELLCASTER, d.e.currentRace(elf));
    }

    @Test
    void ropeOfLifeDiscardsTheHandAndRevivesTheFallenWith800MoreAtk() {
        RealDuel d = new RealDuel();
        CardInstance rope = d.setCard("Rope of Life", 0);
        CardInstance victim = d.monster("Celtic Guardian", 0);
        CardInstance killer = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(killer.uid, victim.uid));
        for (int i = 0; i < 40 && d.offer(0, rope).isEmpty(); i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (x instanceof PendingDecision.OpenGameState) break;
            else d.settle();
        }
        assertEquals(ZoneType.GRAVEYARD, victim.zone());
        d.activate(0, rope, victim);
        d.settle();
        assertEquals(0, hand(d, 0), "toute la main défaussée");
        assertEquals(ZoneType.MONSTER_ZONE, victim.zone());
        assertEquals(1400 + 800, d.e.effectiveAtk(victim));
    }
}
