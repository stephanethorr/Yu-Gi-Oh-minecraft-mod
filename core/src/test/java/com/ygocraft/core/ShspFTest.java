package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Shadow Specters, lot F : un comportement au moins par carte. */
class ShspFTest {
    static RealDuel start() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Détruit par Dark Hole (joueur 0). */
    private static void darkHole(RealDuel d) {
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
    }

    private static PendingDecision.SelectCards question(RealDuel d, String prompt) {
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        var q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(prompt, q.promptKey());
        return q;
    }

    private static void answer(RealDuel d, CardInstance... cards) {
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(java.util.Arrays.stream(cards).map(c -> c.uid).toList()));
    }

    private static boolean negated(RealDuel d, CardInstance c) {
        try {
            var m = com.ygocraft.engine.DuelEngine.class.getDeclaredMethod("effectsNegated", CardInstance.class);
            m.setAccessible(true);
            return (boolean) m.invoke(d.e, now(d, c));
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    // ---- Secret Sect Druids

    @Test void widPoseUneMagieContinueDuCimetiereInactivableCeTour() {
        RealDuel d = start();
        CardInstance wid = d.monster("Secret Sect Druid Wid", 0);
        CardInstance sanctuary = d.grave("Return of the Monarchs", 0);
        darkHole(d);
        fire(d, wid, sanctuary);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, sanctuary));
        assertFalse(now(d, sanctuary).isFaceUp(), "Posée face verso");
        assertFalse(d.canUse(0, sanctuary), "pas activable ce tour");
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(d.canUse(0, sanctuary), "activable ensuite");
    }

    @Test void widPasProposeSansMagieContinueNiDepuisLaMain() {
        RealDuel d = start();
        d.monster("Secret Sect Druid Wid", 0);
        d.grave("Pot of Greed", 0);
        darkHole(d);
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "rien à Poser");
        CardInstance wid = d.hand("Secret Sect Druid Wid", 0);
        d.grave("Return of the Monarchs", 0);
        d.activate(0, d.hand("Card Destruction", 0));
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wid));
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "envoyée de la main : rien");
    }

    @Test void druRanimeAvecEffetsAnnules() {
        RealDuel d = start();
        CardInstance wid = d.grave("Secret Sect Druid Wid", 0);
        CardInstance other = d.grave("Secret Sect Druid Dru", 0);
        CardInstance high = d.grave("Beaver Warrior", 0);
        CardInstance dru = d.hand("Secret Sect Druid Dru", 0);
        normal(d, 0, dru);
        d.toTrigger(dru);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(wid.uid), t.trigger().targetCandidates(), "ni un autre Dru, ni un EARTH");
        fire(d, dru, wid);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wid));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, wid).position());
        assertEquals(ZoneType.GRAVEYARD, zone(d, high));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertTrue(negated(d, wid), "effets annulés");
    }

    // ---- Baby Raccoons

    @Test void ponpokoInvoqueFaceVersoEtLimiteAuxBetes() {
        RealDuel d = start();
        CardInstance tantan = d.deck("Baby Raccoon Tantan", 0);
        d.deck("Baby Raccoon Ponpoko", 0);
        CardInstance pon = d.hand("Baby Raccoon Ponpoko", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        CardInstance dead = d.grave("Beaver Warrior", 0);
        CardInstance beast = d.grave("Baby Raccoon Tantan", 0);
        normal(d, 0, pon);
        fire(d, pon);
        d.passAll();
        var q = question(d, "ygocraft.select.special_summon");
        assertEquals(List.of(tantan.uid), q.candidates());
        answer(d, tantan);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, tantan).position());
        d.activate(0, reborn, beast);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beast), "une Bête reste permise");
        assertFalse(d.offer(0, d.hand("Monster Reborn", 0)).map(a -> a.targetCandidates().contains(dead.uid)).orElse(false));
    }

    @Test void ponpokoPasProposeApresUneInvocationSpecialeNonBete() {
        RealDuel d = start();
        d.deck("Baby Raccoon Tantan", 0);
        CardInstance dead = d.grave("Beaver Warrior", 0);
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.settle();
        CardInstance pon = d.hand("Baby Raccoon Ponpoko", 0);
        normal(d, 0, pon);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test void tantanFlipInvoqueUneBete() {
        RealDuel d = start();
        CardInstance pon = d.deck("Baby Raccoon Ponpoko", 0);
        d.deck("Baby Raccoon Tantan", 0);
        CardInstance tantan = d.monster("Baby Raccoon Tantan", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(tantan.uid));
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(pon.uid), q.candidates());
        answer(d, pon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pon));
    }

    // ---- Sylvan

    @Test void snapExcaveDepuisLaMainPuisSeRedeclencheSiExcave() {
        RealDuel d = start();
        CardInstance snap = d.hand("Sylvan Snapdrassinagon", 0);
        CardInstance second = d.deck("Sylvan Snapdrassinagon", 0);
        second = d.e.state().moveCard(second, ZoneType.DECK, 0, 0);
        d.e.state().moveCard(d.deck("Beaver Warrior", 0), ZoneType.DECK, 0, 0);   // pioché par Card Destruction ; Snap juste dessous
        d.activate(0, d.hand("Card Destruction", 0));
        fire(d, snap);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, second), "Plante : envoyée au Cimetière");
        fire(d, second);
        d.passAll();
        assertEquals(ZoneType.DECK, zone(d, d.e.state().player(0).deck().getLast()));
        assertEquals("Beaver Warrior", d.e.state().player(0).deck().getLast().data.name(), "non Plante : sous le Deck");
    }

    @Test void snapMeuleSansExcavationNeFaitRien() {
        RealDuel d = start();
        CardInstance snap = d.deck("Sylvan Snapdrassinagon", 0);
        d.e.state().moveCard(snap, ZoneType.GRAVEYARD, 0, -1);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test void bladefenderExcaveEtRevientDuCimetiere() {
        RealDuel d = start();
        CardInstance blade = d.monster("Sylvan Bladefender", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1);
        CardInstance second = d.e.state().moveCard(d.deck("Sylvan Bladefender", 0), ZoneType.DECK, 0, 0);
        attack(d, blade, wall);
        fire(d, blade);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, second));
        fire(d, second);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, second));
    }

    @Test void bladefenderDefaussePasExcaveeResteAuCimetiere() {
        RealDuel d = start();
        CardInstance blade = d.hand("Sylvan Bladefender", 0);
        d.activate(0, d.hand("Card Destruction", 0));
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, blade));
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    // ---- Return of the Monarchs

    @Test void retourDesMonarquesChercheUnAutreNom() {
        RealDuel d = start();
        CardInstance ret = field(d, "Return of the Monarchs", 0);
        CardInstance fodder = d.monster("Beaver Warrior", 0);
        CardInstance zaborg = d.hand("Zaborg the Thunder Monarch", 0);
        CardInstance caius = d.deck("Caius the Shadow Monarch", 0);
        d.deck("Zaborg the Thunder Monarch", 0);
        CardInstance granmarg = d.deck("Granmarg the Mega Monarch", 0);
        normal(d, 0, zaborg, fodder);
        for (int i = 0; i < 20; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == ret.uid) break;
            d.settleOneForTest();
        }
        fire(d, ret);
        var opt = question(d, "ygocraft.select.monarch");
        assertEquals(2, opt.candidates().size(), "2400 et 2800");
        d.ok(0, new Action.Select(List.of(0)));
        d.passAll();
        var q = question(d, "ygocraft.select.add_to_hand");
        assertEquals(List.of(caius.uid), q.candidates(), "nom différent");
        answer(d, caius);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, caius));
        assertEquals(ZoneType.DECK, zone(d, granmarg));
    }

    @Test void retourDesMonarquesInterditLExtraDeck() {
        RealDuel d = start();
        CardInstance tuner = d.monster("Junk Synchron", 0);
        CardInstance body = d.monster("Beaver Warrior", 0);
        CardInstance synchro = extra(d, "Goyo Guardian", 0);
        field(d, "Return of the Monarchs", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(synchro, tuner, body)).accepted());
    }

    // ---- Sacred Serpent's Wake

    @Test void sillageChoisitUnEffetParSorte() {
        RealDuel d = start();
        d.summonedMonster("Goyo Guardian", 0);
        d.summonedMonster("Norito the Moral Leader", 0);
        CardInstance wake = d.hand("Sacred Serpent's Wake", 0);
        CardInstance mon = d.grave("Beaver Warrior", 0);
        CardInstance banished = d.banished("Zaborg the Thunder Monarch", 0);
        CardInstance trap = d.grave("Mirror Force", 0);
        CardInstance spell = d.grave("Pot of Greed", 0);
        var a = d.offer(0, wake).orElseThrow();
        assertTrue(a.targetCandidates().contains(mon.uid) && a.targetCandidates().contains(banished.uid));
        assertFalse(a.targetCandidates().contains(trap.uid), "2 sortes : pas l'effet Piège");
        assertFalse(a.targetCandidates().contains(spell.uid));
        assertFalse(d.submit(0, new Action.Activate(wake.uid, a.effectKey(), List.of(mon.uid, banished.uid))).accepted(),
                "une cible par effet");
        d.activate(0, wake, banished);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, banished));
        assertFalse(d.canUse(0, d.hand("Sacred Serpent's Wake", 0)), "une par tour");
    }

    @Test void sillageNePrendPasLesMonstresDExtraEtDemandeDeuxSortes() {
        RealDuel d = start();
        d.summonedMonster("Goyo Guardian", 0);
        CardInstance wake = d.hand("Sacred Serpent's Wake", 0);
        d.grave("Beaver Warrior", 0);
        assertFalse(d.canUse(0, wake), "une seule sorte");
        d.summonedMonster("Norito the Moral Leader", 0);
        CardInstance extraDead = d.grave("Goyo Guardian", 0);
        assertFalse(d.offer(0, wake).orElseThrow().targetCandidates().contains(extraDead.uid));
    }

    // ---- Genomix

    @Test void genomixSansSacrificeAtkDiviseeNiveau3() {
        RealDuel d = start();
        CardInstance g = d.hand("Genomix Fighter", 0);
        normal(d, 0, g);
        d.settle();
        assertEquals(1100, d.atk(g));
        assertEquals(3, d.e.effectiveLevel(now(d, g)));
    }

    @Test void genomixMontreLeTypeDeclare() {
        RealDuel d = start();
        CardInstance g = d.monster("Genomix Fighter", 0);
        d.activate(0, g);
        question(d, "ygocraft.select.declare_type");
        d.ok(0, new Action.Select(List.of(com.ygocraft.engine.card.MonsterRace.DRAGON.ordinal())));
        d.passAll();
        assertTrue(markers(d, g).stream().anyMatch(m -> m.key().equals("shown_type")), "Type affiché");
    }

    @Test void pumprincessMontreSesCompteurs() {
        RealDuel d = start();
        CardInstance p = d.monster("Pumprincess the Princess of Ghosts", 0);
        darkHole(d);
        question(d, "ygocraft.select.place_as_spell");
        answer(d, p);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(markers(d, p).stream().anyMatch(m -> m.key().equals("shown_pumpkin") && m.value() == 2));
    }

    private static List<com.ygocraft.engine.state.DuelView.Marker> markers(RealDuel d, CardInstance c) {
        return d.e.viewFor(1).markers().stream().filter(m -> m.uid() == c.uid).toList();
    }

    // ---- Grisaille (suite)

    @Test void prisonAnnuleLesEffetsDesSynchroEtExpire() {
        RealDuel d = start();
        CardInstance trap = d.setCard("Grisaille Prison", 0);
        CardInstance skull = d.hand("Summoned Skull", 0);
        CardInstance body = d.monster("Beaver Warrior", 0);
        normal(d, 0, skull, body);
        d.settle();
        CardInstance theirs = d.summonedMonster("Goyo Guardian", 1);
        CardInstance mine = d.monster("Kuriboh", 0);
        d.activate(0, trap);
        d.settle();
        assertTrue(negated(d, theirs));
        assertFalse(negated(d, mine));
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(negated(d, theirs), "jusqu'à la fin du prochain tour adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(negated(d, theirs));
    }

    // ---- cas limites

    @Test void monarquesUneFoisParTourEtMagieNieeAvantResolution() {
        RealDuel d = start();
        CardInstance ret = field(d, "Return of the Monarchs", 0);
        CardInstance fodder = d.monster("Beaver Warrior", 0);
        CardInstance zaborg = d.hand("Zaborg the Thunder Monarch", 0);
        CardInstance caius = d.deck("Caius the Shadow Monarch", 0);
        normal(d, 0, zaborg, fodder);
        for (int i = 0; i < 20; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == ret.uid) break;
            d.settleOneForTest();
        }
        fire(d, ret);
        d.ok(0, new Action.Select(List.of(0)));
        d.e.state().moveCard(d.e.state().card(ret.uid), ZoneType.GRAVEYARD, 0, -1);   // détruite avant la résolution
        d.passAll();
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, caius), "la carte doit être face recto à la résolution");
    }

    @Test void widUneSeuleFoisParTour() {
        RealDuel d = start();
        CardInstance wid = d.monster("Secret Sect Druid Wid", 0);
        CardInstance wid2 = d.monster("Secret Sect Druid Wid", 0);
        CardInstance a = d.grave("Return of the Monarchs", 0);
        d.grave("Secret Sanctuary of the Spellcasters", 0);
        darkHole(d);
        fire(d, wid, a);
        d.settle();
        long set = d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> !c.isFaceUp()).size();
        assertEquals(1, set, "un seul des deux Wid");
        assertEquals(ZoneType.GRAVEYARD, zone(d, wid2));
    }

    @Test void genomixTypeDeclarePourLaSynchroEtRestriction() {
        RealDuel d = start();
        CardInstance body = d.monster("Beaver Warrior", 0);                 // non-Syntoniseur Guerrier-Bête Niveau 4
        CardInstance g = d.hand("Genomix Fighter", 0);
        CardInstance synchro = extra(d, "Exploder Dragonwing", 0);          // « 1 Tuner + 1+ non-Tuner Dragon-Type » Niveau 7
        CardInstance reborn = d.hand("Monster Reborn", 0);
        CardInstance dead = d.grave("Beaver Warrior", 0);
        normal(d, 0, g);
        d.settle();
        assertFalse(d.submit(0, SynchroTest.summonOf(synchro, g, body)).accepted(), "ni Psychique ni Guerrier-Bête ne sont Dragon");
        d.activate(0, g);
        question(d, "ygocraft.select.declare_type");
        d.ok(0, new Action.Select(List.of(com.ygocraft.engine.card.MonsterRace.DRAGON.ordinal())));
        d.passAll();
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(dead.uid)).orElse(false), "non Dragon interdit");
        assertFalse(d.canUse(0, g), "une fois par tour");
        d.synchro(0, synchro, g, body);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, synchro));
    }

    // ---- Puralis

    @Test void puralisSInvoqueEtAffaiblitQuandElleQuitteLeTerrain() {
        RealDuel d = start();
        CardInstance tuner = d.monster("Junk Synchron", 0);
        CardInstance body = d.monster("Kuriboh", 0);
        CardInstance p = extra(d, "Puralis, the Purple Pyrotile", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(p, tuner, body)).accepted(), "Niveau 2 : ni 3+1");
        CardInstance theirs = d.monster("Beaver Warrior", 1);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        CardInstance puralis = d.monster("Puralis, the Purple Pyrotile", 0);
        CardInstance skull = d.hand("Summoned Skull", 0);
        normal(d, 0, skull, puralis);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, puralis));
        assertEquals(700, d.atk(theirs));
        assertEquals(1200, d.atk(mine));
    }

    // ---- Granmarg

    @Test void granmargLitLAttributAuMomentDuSacrifice() {
        RealDuel d = start();
        CardInstance fodder = d.monster("Kuriboh", 0);                 // TÉNÈBRES imprimé
        CardInstance fodder2 = d.monster("Kuriboh", 0);
        CardInstance dna = d.setCard("DNA Transplant", 0);
        d.activate(0, dna);
        d.passAll();
        PgdBatchATest.option(d, "ygocraft.attribute.earth");
        d.settle();
        CardInstance g = d.hand("Granmarg the Mega Monarch", 0);
        onDeck(d, "Beaver Warrior", 0);
        int hand = d.handSize(0);
        normal(d, 0, g, fodder, fodder2);
        d.toTrigger(g);
        fire(d, g);
        d.passAll();
        assertEquals(hand, d.handSize(0), "Granmarg joué, puis 1 carte piochée : Kuriboh était TERRE");
    }

    @Test void granmargParUnSacrificeInvoqueParSacrificeEtPiocheAvecTerre() {
        RealDuel d = start();
        CardInstance first = d.hand("Summoned Skull", 0);
        CardInstance fodder = d.monster("Beaver Warrior", 0);
        normal(d, 0, first, fodder);
        d.settle();
        CardInstance setA = d.setCard("Mirror Force", 1);
        CardInstance setM = d.monster("Kuriboh", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(5, Phase.MAIN1);
        CardInstance g = d.hand("Granmarg the Mega Monarch", 0);
        onDeck(d, "Beaver Warrior", 0);
        int hand = d.handSize(0);
        normal(d, 0, g, first);                                        // 1 seul Sacrifice : Zaborg (LIGHT, pas TERRE)
        d.toTrigger(g);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.trigger().targetCandidates().containsAll(List.of(setA.uid, setM.uid)));
        fire(d, g, setA, setM);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, setA));
        assertEquals(ZoneType.GRAVEYARD, zone(d, setM));
        assertEquals(hand - 1, d.handSize(0), "pas de pioche sans TERRE");
    }

    @Test void granmargTerrePioche() {
        RealDuel d = start();
        CardInstance earth = d.monster("Beaver Warrior", 0);
        CardInstance other = d.monster("Beaver Warrior", 0);
        CardInstance g = d.hand("Granmarg the Mega Monarch", 0);
        CardInstance set = d.setCard("Mirror Force", 1);
        onDeck(d, "Kuriboh", 0);
        normal(d, 0, g, earth, other);
        fire(d, g, set);
        d.passAll();
        assertEquals(1, d.handSize(0), "pioche 1");
    }

    @Test void granmargSansCartePoseeSActiveQuandMemeEtPioche() {
        RealDuel d = start();
        CardInstance earth = d.monster("Beaver Warrior", 0);
        CardInstance other = d.monster("Beaver Warrior", 0);
        CardInstance g = d.hand("Granmarg the Mega Monarch", 0);
        onDeck(d, "Kuriboh", 0);
        normal(d, 0, g, earth, other);
        d.settle();
        assertEquals(1, d.handSize(0));
    }

    // ---- Pumprincess

    @Test void pumprincessDevientMagieEtAffaiblit() {
        RealDuel d = start();
        CardInstance p = d.monster("Pumprincess the Princess of Ghosts", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        darkHole(d);
        var q = question(d, "ygocraft.select.place_as_spell");
        assertEquals(0, q.min());
        answer(d, p);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, p));
        CardInstance foe2 = d.monster("Beaver Warrior", 1);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1200 - 100, d.atk(foe2));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(1200 - 200, d.atk(foe2));
        assertNotNull(foe);
    }

    @Test void pumprincessPeutRefuser() {
        RealDuel d = start();
        CardInstance p = d.monster("Pumprincess the Princess of Ghosts", 0);
        darkHole(d);
        question(d, "ygocraft.select.place_as_spell");
        answer(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, p));
    }

    @Test void pumprincessDetruiteAuCombat() {
        RealDuel d = start();
        CardInstance p = d.monster("Pumprincess the Princess of Ghosts", 0);
        CardInstance strong = d.monster("Zaborg the Thunder Monarch", 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, strong, p);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals("ygocraft.select.place_as_spell", q.promptKey());
        answer(d, p);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, p));
    }

    // ---- Secret Sanctuary

    @Test void sanctuaireLieLeMonstreAdverseEtSeDetruitSansMagicien() {
        RealDuel d = start();
        CardInstance lone = field(d, "Secret Sanctuary of the Spellcasters", 0);
        d.settle();
        d.toBattle(3);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, lone), "aucun Magicien");
    }

    @Test void sanctuaireInterditAttaqueEtEffets() {
        RealDuel d = start();
        CardInstance dm = d.monster("Dark Magician", 0);
        field(d, "Secret Sanctuary of the Spellcasters", 0);
        field(d, "Return of the Monarchs", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance foe = d.hand("Beaver Warrior", 1);
        normal(d, 1, foe);
        d.settle();
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, dm.uid)).accepted());
    }

    @Test void sanctuaireInactifSiLAdversaireAUneMagie() {
        RealDuel d = start();
        CardInstance dm = d.monster("Dark Magician", 0);
        field(d, "Secret Sanctuary of the Spellcasters", 0);
        field(d, "Return of the Monarchs", 0);
        field(d, "Return of the Monarchs", 1);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance foe = d.hand("Beaver Warrior", 1);
        normal(d, 1, foe);
        d.settle();
        d.toBattle(4);
        assertTrue(d.submit(1, new Action.DeclareAttack(foe.uid, dm.uid)).accepted());
    }

    @Test void sanctuaireInterditAussiLEffet() {
        RealDuel d = start();
        d.monster("Dark Magician", 0);
        field(d, "Secret Sanctuary of the Spellcasters", 0);
        field(d, "Return of the Monarchs", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance foe = d.hand("Exiled Force", 1);
        normal(d, 1, foe);
        d.settle();
        assertFalse(d.canUse(1, foe), "ne peut pas activer ses effets ce tour");
    }

    // ---- Survival of the Fittest

    @Test void survieDuPlusAptePermetUneSecondeAttaque() {
        RealDuel d = start();
        CardInstance dino = d.monster("Two-Headed King Rex", 0);
        CardInstance trap = d.setCard("Survival of the Fittest", 0);
        CardInstance a = d.monster("Beaver Warrior", 1);
        CardInstance b = d.monster("Beaver Warrior", 1);
        d.activate(0, trap, dino);
        d.settle();
        assertEquals(1600 + 1000, d.atk(dino));
        attack(d, dino, a);
        fire(d, trap);
        d.passAll();
        attack(d, dino, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertFalse(d.submit(0, new Action.DeclareAttack(dino.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas d'attaque directe");
    }

    // ---- Intrigue Shield

    @Test void bouclierIntrigueUneFoisParTourSansDommages() {
        RealDuel d = start();
        CardInstance mine = d.monster("Kuriboh", 0);
        CardInstance trap = d.setCard("Intrigue Shield", 0);
        CardInstance strong = d.monster("Zaborg the Thunder Monarch", 1);
        CardInstance strong2 = d.monster("Zaborg the Thunder Monarch", 1);
        d.activate(0, trap, mine);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        int lp = d.lp(0);
        attack(d, strong, mine);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(lp, d.lp(0));
        attack(d, strong2, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine), "seulement une fois par tour");
        assertEquals(lp, d.lp(0), "toujours pas de dommages");
    }

    // ---- Grisaille Prison

    @Test void prisonBloqueSynchroXyzEtAnnuleLesEffets() {
        RealDuel d = start();
        CardInstance trap = d.setCard("Grisaille Prison", 0);
        CardInstance vic = d.monster("Beaver Warrior", 0);
        CardInstance z = d.hand("Summoned Skull", 0);
        assertFalse(d.canUse(0, trap), "aucun monstre Invoqué par Sacrifice");
        normal(d, 0, z, vic);
        d.settle();
        CardInstance theirs = d.summonedMonster("Goyo Guardian", 1);
        CardInstance tuner = d.monster("Junk Synchron", 0);
        CardInstance body = d.monster("Kuriboh", 0);
        CardInstance syn = extra(d, "Junk Warrior", 0);
        d.activate(0, trap);
        d.settle();
        assertFalse(d.submit(0, SynchroTest.summonOf(syn, tuner, body)).accepted(), "pas de Synchro");
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(theirs.uid, Action.DeclareAttack.DIRECT)).accepted(), "Synchro ne peut attaquer");
    }
}
