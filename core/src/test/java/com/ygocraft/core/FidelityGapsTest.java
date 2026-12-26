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

import static com.ygocraft.core.PgdBatchBTest.until;
import static org.junit.jupiter.api.Assertions.*;

/** Écarts de {@code docs/CARD_FIDELITY.md} corrigés après coup, avec les vraies données ({@link RealDuel}). */
class FidelityGapsTest {

    /** DNA Surgery (Piège Continu Posé par le joueur 0) : le Type déclaré s'applique à tous les monstres face recto. */
    private static void dnaSurgery(RealDuel d, String raceKey) {
        CardInstance dna = d.e.state().player(0).spellTraps().stream()
                .filter(c -> c.data.name().equals("DNA Surgery")).findFirst().orElseThrow();
        d.activate(0, dna);
        PendingDecision.SelectCards q = until(d, "ygocraft.select.declare_type");
        d.ok(q.player(), new Action.Select(List.of(q.optionKeys().indexOf(raceKey))));
        d.settle();
    }

    @Test
    void aTypeEquipIsDestroyedWhenTheEquippedMonsterIsNoLongerOfThatType() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);           // Guerrier
        d.setCard("DNA Surgery", 0);
        CardInstance sword = d.hand("Legendary Sword", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, sword, celtic);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, sword.zone());
        dnaSurgery(d, "ygocraft.race.warrior");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, sword.zone(), "toujours Guerrier : reste");
        RealDuel d2 = new RealDuel();
        CardInstance celtic2 = d2.monster("Celtic Guardian", 0);
        d2.setCard("DNA Surgery", 0);
        CardInstance sword2 = d2.hand("Legendary Sword", 0);
        d2.advanceTo(3, Phase.MAIN1);
        d2.activate(0, sword2, celtic2);
        d2.settle();
        dnaSurgery(d2, "ygocraft.race.dragon");
        assertEquals(ZoneType.GRAVEYARD, sword2.zone(), "plus Guerrier : Legendary Sword détruite");
        assertEquals(1400, d2.e.effectiveAtk(celtic2), "bonus perdu");
    }

    @Test
    void paralyzingPotionIsDestroyedWhenTheMonsterBecomesAMachine() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.setCard("DNA Surgery", 0);
        CardInstance potion = d.hand("Paralyzing Potion", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, potion, celtic);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, potion.zone());
        dnaSurgery(d, "ygocraft.race.machine");
        assertEquals(ZoneType.GRAVEYARD, potion.zone(), "« non Machine » seulement");
    }

    @Test
    void fatalAbacusDamagesWithoutAChain() {
        RealDuel d = new RealDuel();
        LodBatchBTest.flipUp(d, 0, "Fatal Abacus");
        CardInstance abacus = d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> c.data.name().equals("Fatal Abacus")).getFirst();
        d.monster("Beaver Warrior", 1);
        d.monster("Celtic Guardian", 1);
        int links = d.events(DuelEvent.ChainLinkAdded.class).size();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(7000, d.lp(1));
        assertEquals(links + 1, d.events(DuelEvent.ChainLinkAdded.class).size(),
                "seul Dark Hole fait un maillon : Fatal Abacus est un effet continu, sans réponse possible (référence EDOPro)");
        assertNotNull(abacus);
    }

    @Test
    void kotodamaDestroysTheNewcomerWithoutAChain() {
        RealDuel d = new RealDuel();
        CardInstance kotodama = d.monster("Kotodama", 1);
        CardInstance first = d.monster("Celtic Guardian", 0);
        CardInstance second = d.hand("Celtic Guardian", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(second.uid, List.of()));
        assertEquals(ZoneType.GRAVEYARD, second.zone(), "détruit tout de suite, sans fenêtre de réponse");
        assertEquals(ZoneType.MONSTER_ZONE, first.zone());
        assertTrue(d.events(DuelEvent.ChainLinkAdded.class).stream().noneMatch(a -> a.uid() == kotodama.uid), "sans maillon");
    }

    @Test
    void mucusYolkGrowsThroughAMandatoryTriggerAtYourStandbyPhase() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance yolk = d.monster("Mucus Yolk", 0);
        d.activate(0, d.hand("Axe of Despair", 0), yolk);                 // ATK 0 : sinon aucun dommage
        d.settle();
        d.toBattle(3);
        PgdBatchCTest.attack(d, 0, yolk, null);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(2000, d.e.effectiveAtk(yolk));
        assertTrue(d.events(DuelEvent.ChainLinkAdded.class).stream().anyMatch(a -> a.uid() == yolk.uid && a.effectKey().equals("grow")),
                "déclencheur obligatoire (chaîne), comme EDOPro");
    }

    @Test
    void tribeInfectingVirusDeclaresTheTypeAtActivationForBothPlayersToSee() {
        RealDuel d = new RealDuel();
        CardInstance virus = d.monster("Tribe-Infecting Virus", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance fodder = d.hand("Kuriboh", 0);
        d.activate(0, virus, "virus");
        MfcBatchATest.pick(d, fodder);
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals("ygocraft.select.declare_type", q.promptKey(), "déclaré à l'activation, juste après la défausse");
        d.ok(0, new Action.Select(List.of(q.optionKeys().indexOf("ygocraft.race.dragon"))));
        assertEquals(ZoneType.MONSTER_ZONE, dragon.zone(), "pas encore résolu : l'adversaire peut répondre");
        assertEquals(List.of(new DuelEvent.Declared(0, "ygocraft.race.dragon")), d.events(DuelEvent.Declared.class),
                "Type déclaré public");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, dragon.zone());
    }

    @Test
    void archfiendsOathDeclaresTheNameAtActivation() {
        RealDuel d = new RealDuel();
        LodBatchBTest.flipUp(d, 0, "Archfiend's Oath");
        CardInstance oath = d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> c.data.name().equals("Archfiend's Oath")).getFirst();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance top = d.e.state().player(0).deck().getFirst();
        d.activate(0, oath, "oath");
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals("ygocraft.select.declare_name", q.promptKey());
        d.ok(0, new Action.Select(List.of(q.optionKeys().indexOf("card:" + top.data.id()))));
        assertEquals(7500, d.lp(0), "500 LP payés à l'activation");
        assertEquals(ZoneType.DECK, top.zone(), "pas encore résolu");
        d.settle();
        assertEquals(ZoneType.HAND, top.zone(), "nom déclaré juste : en main");
    }

    @Test
    void dragonsBeadNegatesTheTrapsEffectNotItsActivation() {
        RealDuel d = new RealDuel();
        CardInstance bead = d.setCard("The Dragon's Bead", 0);
        d.activate(0, bead);
        d.settle();
        CardInstance trapHole = d.setCard("Trap Hole", 1);
        CardInstance dragon = d.hand("Blackland Fire Dragon", 0);
        CardInstance fodder = d.hand("Beaver Warrior", 0);
        d.ok(0, new Action.NormalSummon(dragon.uid, List.of()));
        d.activate(1, trapHole, dragon);
        d.activate(0, bead, "bead");
        d.ok(0, new Action.Select(List.of(fodder.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, dragon.zone(), "effet de Trap Hole annulé");
        assertEquals(ZoneType.GRAVEYARD, trapHole.zone(), "Trap Hole détruit");
        assertTrue(d.events(DuelEvent.ActivationNegated.class).isEmpty(),
                "« negate the effect » : l'activation n'est pas annulée (référence EDOPro : NegateEffect)");
    }

    @Test
    void kryuelPicksTheMonsterOnlyAfterARightCall() {
        int right = 0, wrong = 0;
        for (long seed = 1; seed <= 12; seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance kryuel = d.monster("Kryuel", 0);
            CardInstance skull = d.monster("Summoned Skull", 1);
            CardInstance elf = d.monster("Gemini Elf", 1);
            d.toBattle(2);
            d.ok(1, new Action.DeclareAttack(skull.uid, kryuel.uid));
            boolean asked = false;
            for (int i = 0; i < 200; i++) {
                PendingDecision x = d.decision();
                if (x instanceof PendingDecision.SelectCards s && s.promptKey().equals("ygocraft.select.destroy")) {
                    assertFalse(d.events(DuelEvent.CoinTossed.class).isEmpty(), "monstre choisi APRÈS le lancer (référence EDOPro)");
                    asked = true;
                    d.ok(s.player(), new Action.Select(List.of(elf.uid)));
                } else if (x instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
                else if (x instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
                else if (x instanceof PendingDecision.PlaceTrigger t) d.ok(t.player(), new Action.Activate(t.trigger().uid(),
                        t.trigger().effectKey(), t.trigger().targetCandidates().subList(0, t.trigger().minTargets())));
                else break;
            }
            assertEquals(ZoneType.GRAVEYARD, kryuel.zone());
            assertEquals(asked, elf.zone() == ZoneType.GRAVEYARD, "le monstre choisi est détruit");
            assertEquals(ZoneType.MONSTER_ZONE, skull.zone());
            if (asked) right++; else wrong++;
        }
        assertTrue(right > 0 && wrong > 0, "annonce juste : choix puis destruction ; annonce fausse : aucune question");
    }

    @Test
    void donZaloogChoosesItsEffectWhenActivated() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance don = d.monster("Don Zaloog", 0);
        d.toBattle(3);
        int hand = d.e.state().player(1).hand().size(), deck = d.e.state().player(1).deck().size();
        d.ok(0, new Action.DeclareAttack(don.uid, Action.DeclareAttack.DIRECT));
        PgdBatchDTest.fire(d, don, "zaloog");
        PendingDecision.SelectCards q = (PendingDecision.SelectCards) d.decision();
        assertEquals("ygocraft.select.zaloog", q.promptKey(), "effet choisi à l'activation (référence EDOPro : SelectEffect)");
        assertTrue(d.events(DuelEvent.ChainLinkAdded.class).stream().noneMatch(l -> l.uid() == don.uid), "avant le maillon");
        d.ok(0, new Action.Select(List.of(q.optionKeys().indexOf("ygocraft.option.zaloog_mill"))));
        assertTrue(d.events(DuelEvent.Declared.class).stream().anyMatch(e -> e.optionKey().equals("ygocraft.option.zaloog_mill")),
                "choix montré à l'adversaire avant qu'il réponde");
        d.settle();
        assertEquals(hand, d.e.state().player(1).hand().size());
        assertEquals(deck - 2, d.e.state().player(1).deck().size());

        RealDuel d2 = new RealDuel();                                  // main adverse vide : seul effet possible, sans question
        d2.advanceTo(3, Phase.MAIN1);
        CardInstance don2 = d2.monster("Don Zaloog", 0);
        d2.toBattle(3);
        PgdBatchBTest.emptyHand(d2, 1);
        int deck2 = d2.e.state().player(1).deck().size();
        d2.ok(0, new Action.DeclareAttack(don2.uid, Action.DeclareAttack.DIRECT));
        PgdBatchDTest.fire(d2, don2, "zaloog");
        assertFalse(d2.decision() instanceof PendingDecision.SelectCards s && s.promptKey().equals("ygocraft.select.zaloog"));
        d2.settle();
        assertEquals(deck2 - 2, d2.e.state().player(1).deck().size(), "2 cartes du dessus du Deck");
    }

    @Test
    void waveMotionCannonCountsStandbyPhasesEvenWhileNegated() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance cannon = PgdBatchATest.faceUpSpell(d, "Wave-Motion Cannon", 0);
        CardInstance canceller = d.monster("Spell Canceller", 1);          // effets des Magies face recto annulés
        CardInstance skull = d.monster("Summoned Skull", 0);
        d.toBattle(5);                                                      // Standby Phases des tours 3 et 5, annulée
        PgdBatchCTest.attack(d, 0, skull, canceller);
        assertEquals(ZoneType.GRAVEYARD, canceller.zone());
        d.advanceTo(5, Phase.MAIN2);
        d.activate(0, cannon, "cannon");
        d.settle();
        assertEquals(8000 - 700 - 2000, d.lp(1), "2 Standby Phases comptées malgré l'annulation (référence EDOPro : CANNOT_DISABLE)");
    }

    @Test
    void hinoKaguTsuchiEmptiesTheHandWithoutAChainEvenFromTheDeck() {
        RealDuel d = new RealDuel();
        for (int i = 0; i < 2; i++) d.monster("Celtic Guardian", 0);
        CardInstance hino = d.hand("Hino-Kagu-Tsuchi", 0);
        d.advanceTo(3, Phase.MAIN1);
        List<CardInstance> tributes = d.e.state().player(0).monsters();
        LodBatchCTest.summon(d, 0, hino, tributes.get(0), tributes.get(1));
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.DeclareAttack(hino.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        d.e.state().moveCard(hino, ZoneType.DECK, 0, -1);                 // renvoyé dans le Deck entre-temps
        int before = d.e.state().player(1).hand().size();
        assertTrue(before > 0);
        int links = d.events(DuelEvent.ChainLinkAdded.class).size();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, d.e.state().player(1).hand().size(), "main défaussée (effet enregistré sur le joueur, EDOPro), puis la pioche");
        assertEquals(links, d.events(DuelEvent.ChainLinkAdded.class).size(), "sans chaîne : personne ne peut y répondre");
    }

    @Test
    void pyroClockMovesFinalCountdownForwardAndTheTurnIsShown() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance countdown = d.hand("Final Countdown", 0);
        d.activate(0, countdown);
        d.settle();
        for (int viewer = 0; viewer < 2; viewer++)
            assertEquals(List.of(new com.ygocraft.engine.state.DuelView.Marker(countdown.uid, "win_at_end_of", 20)),
                    d.e.viewFor(viewer).markersOf(countdown.uid), "tour de la victoire montré aux deux joueurs (Cimetière)");
        CardInstance clock = d.setCard("Pyro Clock of Destiny", 0);
        d.advanceTo(19, Phase.MAIN1);
        d.activate(0, clock);
        d.settle();
        assertEquals(19, d.e.viewFor(1).markersOf(countdown.uid).getFirst().value(), "avancé d'un tour");
        assertFalse(d.e.state().isOver());
        for (int i = 0; i < 50 && !d.e.state().isOver(); i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settle();
        }
        assertEquals("final_countdown", d.e.state().endReason());
        assertEquals(0, d.e.state().winner());
        assertEquals(19, d.e.state().turnNumber(), "un tour de moins à compter (référence EDOPro : Pyro Clock avance Final Countdown)");
    }

    @Test
    void superRejuvenationActivatedDuringTheEndPhaseStillDraws() {
        RealDuel d = new RealDuel();
        CardInstance petit = d.monster("Petit Dragon", 0);
        d.advanceTo(3, Phase.MAIN1);
        PgdBatchBTest.emptyHand(d, 0);
        CardInstance big = d.hand("Summoned Skull", 0);
        CardInstance rejuvenation = d.hand("Super Rejuvenation", 0);
        d.ok(0, new Action.NormalSummon(big.uid, List.of(petit.uid)));      // 1 Dragon Sacrifié
        d.settle();
        d.advanceTo(3, Phase.END);
        assertEquals(1, d.e.state().player(0).hand().size());
        d.activate(0, rejuvenation);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, d.e.state().player(0).hand().size(),
                "activée pendant l'End Phase : pioche quand même (référence EDOPro : EVENT_PHASE + PHASE_END)");
    }

    /** {@code holeOwner} Pose Adhesion Trap Hole ; {@code summoner} Invoque Normalement Gemini Elf (1900) au tour {@code turn}, le Piège répond. */
    private static CardInstance adhesiveElf(RealDuel d, int holeOwner, int summoner, int turn) {
        CardInstance hole = d.setCard("Adhesion Trap Hole", holeOwner);
        d.advanceTo(turn, Phase.MAIN1);
        CardInstance elf = d.hand("Gemini Elf", summoner);
        d.ok(summoner, new Action.NormalSummon(elf.uid, List.of()));
        MfcBatchATerTest.windowFor(d, holeOwner);
        d.activate(holeOwner, hole);
        d.settle();
        assertEquals(950, d.e.effectiveAtk(elf));
        return elf;
    }

    @Test
    void amazonessSpellcasterSeesTheOriginalAtkHalvedByAdhesionTrapHole() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Amazoness Fighter", 0);                      // 1500
        CardInstance elf = adhesiveElf(d, 0, 1, 2);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Amazoness Spellcaster", 0), fighter, elf);
        d.settle();
        assertEquals(950, d.e.effectiveAtk(fighter), "ATK d'origine de l'Elfe = 950 (EDOPro : GetBaseAttack)");
        assertEquals(1500, d.e.effectiveAtk(elf));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1500, d.e.effectiveAtk(fighter));
        assertEquals(950, d.e.effectiveAtk(elf), "l'échange finit, Adhesion Trap Hole s'applique toujours");
    }

    @Test
    void catsEarTribeSetsTheHalvedAttackerTo200() {
        RealDuel d = new RealDuel();
        CardInstance cat = d.monster("Cat's Ear Tribe", 1);                            // 200
        CardInstance elf = adhesiveElf(d, 1, 0, 3);
        d.toBattle(3);
        PgdBatchCTest.attack(d, 0, elf, cat);
        assertEquals(ZoneType.GRAVEYARD, elf.zone(), "ATK d'origine 200 contre 200 : les deux détruits");
        assertEquals(ZoneType.GRAVEYARD, cat.zone());
        assertEquals(8000, d.lp(0));
    }

    @Test
    void differentDimensionGateReturnsTheMonstersWithoutAChain() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance gate = d.hand("Different Dimension Gate", 0);
        d.activate(0, gate, celtic, elf);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        int links = d.events(DuelEvent.ChainLinkAdded.class).size();
        d.activate(1, d.hand("Mystical Space Typhoon", 1), gate);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, celtic.zone());
        assertEquals(ZoneType.MONSTER_ZONE, elf.zone());
        assertEquals(links + 1, d.events(DuelEvent.ChainLinkAdded.class).size(),
                "seul Mystical Space Typhoon fait un maillon : le retour est immédiat (EDOPro : EVENT_TO_GRAVE continu)");
    }

    @Test
    void costDownIsLostByAMonsterTurnedFaceDownThenFaceUp() {
        RealDuel d = new RealDuel();
        CardInstance absorbing = d.setCard("The Spell Absorbing Life", 0);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance skull = d.hand("Summoned Skull", 0);
        d.activate(0, d.hand("Cost Down", 0));
        d.passAll();
        until(d, "ygocraft.select.discard_cost");
        MfcBatchATest.pick(d, d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals("Beaver Warrior")).findFirst().orElseThrow());
        d.settle();
        d.ok(0, new Action.NormalSummon(skull.uid, List.of()));
        d.settle();
        assertEquals(4, d.e.effectiveLevel(skull));
        d.activate(0, d.hand("Book of Moon", 0), skull);
        d.settle();
        assertFalse(skull.isFaceUp());
        d.activate(0, absorbing);                                                  // retourne tout face recto
        d.settle();
        assertTrue(skull.isFaceUp());
        assertEquals(6, d.e.effectiveLevel(skull), "passé face verso : la réduction est perdue (EDOPro : RESET_TURN_SET)");
    }

    @Test
    void spellReproductionCanTargetASpellSentByItsCost() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance reproduction = d.hand("Spell Reproduction", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        CardInstance fissure = d.hand("Fissure", 0);
        assertTrue(d.offer(0, reproduction).isEmpty(), "aucune Magie au Cimetière : pas d'activation (EDOPro)");
        CardInstance pot = d.grave("Pot of Greed", 0);
        d.activate(0, reproduction);
        MfcBatchATest.pick(d, hole, fissure);
        PendingDecision.SelectCards q = LodBatchBTest.question(d);
        assertEquals("ygocraft.select.target", q.promptKey());
        assertTrue(q.candidates().containsAll(List.of(pot.uid, hole.uid, fissure.uid)), "les Magies envoyées par le coût aussi");
        MfcBatchATest.pick(d, hole);
        d.settle();
        assertEquals(ZoneType.HAND, hole.zone(), "Dark Hole envoyée par le coût puis reprise (EDOPro : coût avant SelectTarget)");
        assertEquals(ZoneType.GRAVEYARD, pot.zone());
    }

    @Test
    void rivalryOfWarlordsStillAllowsAFaceDownSpecialSummonOfAnotherType() {
        RealDuel d = new RealDuel();
        d.monster("Celtic Guardian", 0);                                         // Guerrier face recto
        CardInstance rivalry = d.setCard("Rivalry of Warlords", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, rivalry);
        d.settle();
        CardInstance dragon = d.grave("Lesser Dragon", 0);
        assertTrue(d.offer(0, d.hand("Monster Reborn", 0)).isEmpty(), "face recto : toujours refusé");
        d.grave("Beaver Warrior", 1);
        d.activate(0, d.hand("The Shallow Grave", 0));
        PendingDecision.SelectCards q = until(d, "ygocraft.select.target");
        assertTrue(q.candidates().contains(dragon.uid));
        MfcBatchATest.pick(d, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, dragon.zone(), "face verso : permis (EDOPro : EFFECT_FORCE_SPSUMMON_POSITION)");
        assertFalse(dragon.isFaceUp());
    }

    /** Graverobber Posé et résolu (joueur 0) sur la Magie {@code spell} du Cimetière adverse : la renvoie, en main. */
    private static CardInstance robbed(RealDuel d, String spell) {
        CardInstance robber = d.setCard("Graverobber", 0);
        CardInstance borrowed = d.grave(spell, 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, robber, borrowed);
        d.settle();
        assertEquals(ZoneType.HAND, borrowed.zone());
        return borrowed;
    }

    @Test
    void graverobberSettingTheBorrowedSpellIsNotUsingIt() {
        RealDuel d = new RealDuel();
        CardInstance pot = robbed(d, "Pot of Greed");
        d.ok(0, new Action.SetSpellTrap(pot.uid));
        assertEquals(8000, d.lp(0), "Posée : pas encore utilisée (EDOPro : dommages à la résolution de son activation)");
        d.activate(0, pot);
        d.settle();
        assertEquals(6000, d.lp(0), "activée ensuite : 2000 dommages");
        RealDuel d2 = new RealDuel();
        CardInstance pot2 = robbed(d2, "Pot of Greed");
        d2.ok(0, new Action.SetSpellTrap(pot2.uid));
        d2.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, pot2.zone(), "Posée sans être jouée : au Cimetière à la fin du tour");
        assertEquals(1, pot2.controller());
        assertEquals(8000, d2.lp(0));
    }

    @Test
    void graverobberNoDamageWhenTheBorrowedSpellIsNegated() {
        RealDuel d = new RealDuel();
        CardInstance jammer = d.setCard("Magic Jammer", 1);
        d.hand("Beaver Warrior", 1);
        CardInstance pot = robbed(d, "Pot of Greed");
        d.activate(0, pot);
        d.activate(1, jammer);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, pot.zone());
        assertEquals(8000, d.lp(0), "activation annulée : pas utilisée (EDOPro : EVENT_CHAIN_SOLVED)");
    }

    @Test
    void interdimensionalMatterTransporterDuringTheEndPhaseReturnsThatSameEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance transporter = d.setCard("Interdimensional Matter Transporter", 0);
        d.advanceTo(3, Phase.END);
        d.activate(0, transporter, elf);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, elf.zone(), "revenu à la fin de cette End Phase (EDOPro), pas au tour suivant");
        assertEquals(BattlePosition.FACE_UP_DEFENSE, elf.position());
    }

    @Test
    void gravityBindSeesTheLevelLoweredByALegendaryOcean() {
        RealDuel d = new RealDuel();
        CardInstance fish = d.monster("7 Colored Fish", 0);                 // EAU Niv. 4 → 3
        CardInstance celtic = d.monster("Celtic Guardian", 0);              // TERRE Niv. 4
        CardInstance bind = d.setCard("Gravity Bind", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, bind);
        d.settle();
        d.activate(0, d.hand("A Legendary Ocean", 0));
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(celtic.uid, Action.DeclareAttack.DIRECT)).accepted(), "Niveau 4 : bloqué");
        assertTrue(d.submit(0, new Action.DeclareAttack(fish.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "Niveau 3 sous A Legendary Ocean : peut attaquer");
    }

    @Test
    void aRitualUsesTheLevelsLoweredByALegendaryOcean() {
        RealDuel d = new RealDuel();
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 0);         // Niv. 7
        d.advanceTo(1, Phase.MAIN1);
        List.copyOf(d.e.state().player(0).hand()).forEach(c -> d.e.state().moveCard(c, ZoneType.DECK, 0, -1));   // main vide
        CardInstance crab = d.hand("Crab Turtle", 0);                       // EAU Niv. 8 → 7 dans la main
        CardInstance oath = d.hand("Turtle Oath", 0);
        assertFalse(d.canUse(0, oath), "7 < 8 sans l'Océan");
        d.activate(0, d.hand("A Legendary Ocean", 0));
        d.settle();
        d.activate(0, oath);
        d.passAll();
        MfcBatchATest.pick(d, crab);
        MfcBatchATest.pick(d, gaia);                                        // 7 ≥ 7
        PgdBatchATest.option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, crab.zone(), "Invoquée par Rituel avec un seul Niveau 7");
        assertEquals(ZoneType.GRAVEYARD, gaia.zone());
    }

    @Test
    void archfiendsRoarSeesCardsAlwaysTreatedAsArchfiend() {
        RealDuel d = new RealDuel();
        CardInstance skull = d.grave("Summoned Skull", 0);              // « always treated as an "Archfiend" card »
        CardInstance lesser = d.grave("Lesser Fiend", 0);
        CardInstance celtic = d.grave("Celtic Guardian", 0);
        CardInstance roar = d.setCard("Archfiend's Roar", 0);
        d.advanceTo(1, Phase.MAIN1);
        List<Integer> candidates = d.offer(0, roar).orElseThrow().targetCandidates();
        assertTrue(candidates.contains(lesser.uid), "Lesser Fiend est un « Archfiend »");
        assertFalse(candidates.contains(celtic.uid), "Celtic Guardian n'en est pas un");
        d.activate(0, roar, skull);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, skull.zone(), "Summoned Skull Invoqué");
    }

    @Test
    void ojamaTrioDamagesTheTokensControllerNotItsOwner() {
        RealDuel d = new RealDuel();
        CardInstance trio = d.setCard("Ojama Trio", 0);
        CardInstance heart = d.hand("Change of Heart", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, trio);
        d.settle();
        d.activate(0, heart, d.e.state().player(1).monsters().getFirst());
        d.settle();
        assertEquals(1, d.e.state().player(0).monsters().size(), "1 Jeton pris");
        d.activate(0, hole);
        d.settle();
        assertEquals(8000 - 300, d.lp(0), "Jeton contrôlé par le joueur 0 : 300 pour lui (EDOPro : contrôleur précédent)");
        assertEquals(8000 - 600, d.lp(1), "2 Jetons restés chez l'adversaire");
    }

    @Test
    void aMonsterThatCannotBeTributedIsNotATributeCost() {
        RealDuel d = new RealDuel();
        CardInstance skull = d.grave("Summoned Skull", 0);
        CardInstance roar = d.setCard("Archfiend's Roar", 0);
        CardInstance driver = PgdBatchATest.faceUpSpell(d, "Mass Driver", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, roar, skull);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, skull.zone());
        assertTrue(d.offer(0, driver, "driver").isEmpty(), "Archfiend's Roar : ne peut pas être Sacrifié, même pour un coût");
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, driver, "driver");
        PendingDecision.SelectCards cost = until(d, "ygocraft.select.tribute");
        assertEquals(List.of(beaver.uid), cost.candidates(), "seul l'autre monstre est proposé");
    }

    @Test
    void patricianAlsoDecidesWhetherAPossibleDirectAttackHappens() {
        RealDuel d = new RealDuel();
        CardInstance patrician = d.monster("Patrician of Darkness", 1);
        CardInstance rabbit = d.monster("Inaba White Rabbit", 0);              // peut attaquer directement
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(rabbit.uid, patrician.uid));
        PendingDecision.SelectCards q = LodBatchBTest.question(d);
        assertEquals(1, q.player());
        assertEquals("ygocraft.select.patrician_direct", q.promptKey());
        d.ok(1, new Action.Select(List.of(0)));                                 // Oui : attaque directe
        d.settle();
        assertEquals(8000 - 700, d.lp(1), "le joueur de Patrician a imposé l'attaque directe");

        RealDuel d2 = new RealDuel();
        CardInstance patrician2 = d2.monster("Patrician of Darkness", 1);
        CardInstance wall = d2.monster("Blue-Eyes White Dragon", 1);
        CardInstance rabbit2 = d2.monster("Inaba White Rabbit", 0);
        d2.toBattle(3);
        d2.ok(0, new Action.DeclareAttack(rabbit2.uid, Action.DeclareAttack.DIRECT));
        d2.ok(1, new Action.Select(List.of(1)));                                // Non : un monstre
        PendingDecision.SelectCards q2 = LodBatchBTest.question(d2);
        assertEquals("ygocraft.select.patrician", q2.promptKey());
        assertTrue(q2.candidates().containsAll(List.of(patrician2.uid, wall.uid)));
        d2.ok(1, new Action.Select(List.of(wall.uid)));
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, rabbit2.zone(), "l'attaque directe a été détournée sur Blue-Eyes");
        assertEquals(8000, d2.lp(1));
    }

    @Test
    void spearCretinMakesBothPlayersTargetTheirOwnMonsterAtActivation() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance cretin = d.monster("Spear Cretin", 0, com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance mine = d.grave("Celtic Guardian", 0), theirs = d.grave("Beaver Warrior", 1);
        d.ok(0, new com.ygocraft.engine.action.Action.FlipSummon(cretin.uid));
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone());
        assertEquals(ZoneType.MONSTER_ZONE, theirs.zone());
        assertEquals(1, theirs.controller());
    }
}
