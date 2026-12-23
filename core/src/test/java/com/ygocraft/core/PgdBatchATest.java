package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.LodBatchBTest.question;
import static org.junit.jupiter.api.Assertions.*;

/** PGD, lot A (24e-2) — les 23 Magies, avec les vraies données ({@link RealDuel}). */
class PgdBatchATest {

    /** Répond à un choix d'option par la clé voulue. */
    static void option(RealDuel d, String key) {
        PendingDecision.SelectCards q = question(d);
        int i = q.optionKeys().indexOf(key);
        assertTrue(i >= 0, "option " + key + " absente de " + q.optionKeys());
        d.ok(q.player(), new Action.Select(List.of(i)));
    }

    static void card(RealDuel d, String name) { option(d, "card:" + RealDuel.card(name).id()); }

    static CardInstance faceUpSpell(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.activate(p, c);
        d.settle();
        assertTrue(c.zone().isOnField() && c.isFaceUp(), name + " face recto");
        return c;
    }

    static int hand(RealDuel d, int p) { return d.e.state().player(p).hand().size(); }

    // ------------------------------------------------------------------ Necrovalley

    @Test
    void necrovalleyBoostsGravekeepersAndLocksTheGraveyard() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance spy = d.monster("Gravekeeper's Spy", 0);
        CardInstance foe = d.monster("Gravekeeper's Guard", 1);
        CardInstance dead = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance zombie = d.grave("Armored Zombie", 0);
        CardInstance theirs = d.grave("Dark Magician", 1);
        faceUpSpell(d, "Necrovalley", 0);
        assertEquals(1200 + 500, d.e.effectiveAtk(spy));
        assertEquals(2000 + 500, d.e.effectiveDef(spy));
        assertEquals(1000 + 500, d.e.effectiveAtk(foe), "les « Gravekeeper's » des deux joueurs");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).isEmpty(), "Monster Reborn ne peut pas cibler un monstre du Cimetière");
        assertTrue(d.offer(0, d.hand("Book of Life", 0)).isEmpty(), "Book of Life non plus");
        assertEquals(ZoneType.GRAVEYARD, dead.zone());
        assertNotNull(zombie);
        assertNotNull(theirs);
    }

    @Test
    void necrovalleyLeftTheFieldFreesTheGraveyard() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance dead = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance valley = faceUpSpell(d, "Necrovalley", 0);
        assertTrue(d.offer(0, d.hand("Monster Reborn", 0)).isEmpty());
        d.activate(0, d.hand("Mystical Space Typhoon", 0), valley);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, valley.zone());
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, dead.zone());
    }

    // ------------------------------------------------------------------ Book of Life / Book of Taiyou / Book of Moon

    @Test
    void bookOfLifeRevivesAZombieAndBanishesAnOpponentsMonster() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance zombie = d.grave("Armored Zombie", 0);
        CardInstance notZombie = d.grave("Celtic Guardian", 0);
        CardInstance theirs = d.grave("Dark Magician", 1);
        CardInstance book = d.hand("Book of Life", 0);
        var offer = d.offer(0, book).orElseThrow();
        assertFalse(offer.targetCandidates().contains(notZombie.uid), "seulement un Zombie de votre Cimetière");
        d.activate(0, book, zombie, theirs);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zombie.zone());
        assertEquals(ZoneType.BANISHED, theirs.zone());
    }

    @Test
    void bookOfTaiyouFlipsAndBookOfMoonSetsBackFaceDown() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance hidden = d.monster("Celtic Guardian", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, d.hand("Book of Taiyou", 0), hidden);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, hidden.position());
        d.activate(0, d.hand("Book of Moon", 0), hidden);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, hidden.position());
    }

    // ------------------------------------------------------------------ Mirage of Nightmare

    @Test
    void mirageDrawsUpToFourThenDiscardsAsManyAtRandom() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance mirage = faceUpSpell(d, "Mirage of Nightmare", 0);
        // on vide la main de P0 à 1 carte
        while (hand(d, 0) > 1) d.e.state().moveCard(d.e.state().player(0).hand().getFirst(), ZoneType.DECK, 0, -1);
        d.advanceTo(2, Phase.MAIN1);                                  // Standby Phase adverse : pioche jusqu'à 4
        assertEquals(4, hand(d, 0));
        d.advanceTo(3, Phase.MAIN1);                                  // notre Standby : 3 cartes défaussées au hasard
        assertEquals(4 + 1 - 3, hand(d, 0), "pioche normale (+1), puis 3 défaussées");
        assertTrue(mirage.zone().isOnField());
    }

    @Test
    void destroyingMirageBeforeYourStandbyAvoidsTheDiscard() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance mirage = faceUpSpell(d, "Mirage of Nightmare", 0);
        while (hand(d, 0) > 1) d.e.state().moveCard(d.e.state().player(0).hand().getFirst(), ZoneType.DECK, 0, -1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(4, hand(d, 0));
        d.e.state().moveCard(mirage, ZoneType.GRAVEYARD, 0, -1);      // détruite pendant le tour adverse
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(5, hand(d, 0), "pas de défausse");
    }

    // ------------------------------------------------------------------ Dark Snake Syndrome / Dark Room of Nightmare

    @Test
    void darkSnakeDoublesAndDarkRoomAddsThreeHundredToTheOpponent() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        faceUpSpell(d, "Dark Snake Syndrome", 0);
        faceUpSpell(d, "Dark Room of Nightmare", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(8000 - 200, d.lp(0), "Dark Room ne touche que l'adversaire");
        assertEquals(8000 - 200 - 300, d.lp(1));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(8000 - 200 - 400, d.lp(0), "200 puis 400");
        assertEquals(8000 - 500 - 400 - 300, d.lp(1));
    }

    // ------------------------------------------------------------------ Call of the Mummy / Card Shuffle

    @Test
    void callOfTheMummySummonsAZombieOnlyWithAnEmptyField() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance call = faceUpSpell(d, "Call of the Mummy", 0);
        CardInstance zombie = d.hand("Armored Zombie", 0);
        d.activate(0, call, "mummy");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zombie.zone());
        assertTrue(d.offer(0, call, "mummy").isEmpty(), "une fois par tour, et plus avec un monstre");
        d.advanceTo(3, Phase.MAIN1);
        d.hand("Armored Zombie", 0);
        assertTrue(d.offer(0, call, "mummy").isEmpty(), "vous contrôlez un monstre");
    }

    @Test
    void cardShufflePaysThreeHundredOncePerTurn() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance shuffle = faceUpSpell(d, "Card Shuffle", 0);
        d.activate(0, shuffle, "shuffle");
        d.passAll();
        option(d, "ygocraft.option.opponent_deck");
        d.settle();
        assertEquals(8000 - 300, d.lp(0));
        assertTrue(d.offer(0, shuffle, "shuffle").isEmpty(), "une fois par tour");
    }

    // ------------------------------------------------------------------ Banner of Courage / Buster Rancher / Secret Pass

    @Test
    void bannerOfCourageOnlyDuringYourBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.advanceTo(3, Phase.MAIN1);
        faceUpSpell(d, "Banner of Courage", 0);
        assertEquals(1400, d.e.effectiveAtk(celtic));
        d.toBattle(3);
        assertEquals(1600, d.e.effectiveAtk(celtic));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1400, d.e.effectiveAtk(celtic));
    }

    @Test
    void busterRancherWinsAgainstABigMonsterAndOnlyGoesOnSmallOnes() {
        RealDuel d = new RealDuel();
        CardInstance small = d.monster("Kagemusha of the Blue Flame", 0);
        CardInstance big = d.monster("Celtic Guardian", 0);
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance rancher = d.hand("Buster Rancher", 0);
        var offer = d.offer(0, rancher).orElseThrow();
        assertFalse(offer.targetCandidates().contains(big.uid), "1400 d'ATK : trop fort");
        d.activate(0, rancher, small);
        d.settle();
        assertEquals(800, d.e.effectiveAtk(small), "pas de bonus hors du calcul des dommages");
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(small.uid, blue.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, blue.zone(), "800 + 2500 > 3000");
        assertEquals(8000 - 300, d.lp(1));
        assertEquals(ZoneType.MONSTER_ZONE, small.zone());
    }

    @Test
    void twoBusterRanchersFacingEachOtherDoNotRecurseForever() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Kagemusha of the Blue Flame", 0);
        CardInstance theirs = d.monster("Kagemusha of the Blue Flame", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Buster Rancher", 1), theirs);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Buster Rancher", 0), mine);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(mine.uid, theirs.uid));
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    @Test
    void busterRancherIsDestroyedIfItsMonsterGrowsOverOneThousand() {
        RealDuel d = new RealDuel();
        CardInstance small = d.monster("Kagemusha of the Blue Flame", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance rancher = d.hand("Buster Rancher", 0);
        d.activate(0, rancher, small);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, rancher.zone());
        d.activate(0, d.hand("Legendary Sword", 0), small);            // Guerrier +300 : 1100
        d.settle();
        assertEquals(1100, d.e.effectiveAtk(small));
        assertEquals(ZoneType.GRAVEYARD, rancher.zone(), "limite d'équipement : 1000 ATK au plus");
    }

    @Test
    void secretPassLetsASmallMonsterAttackDirectly() {
        RealDuel d = new RealDuel();
        CardInstance small = d.monster("Kagemusha of the Blue Flame", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Secret Pass to the Treasures", 0), small);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(small.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 800, d.lp(1));
    }

    // ------------------------------------------------------------------ Timidity

    @Test
    void timidityProtectsSetSpellsAndTrapsUntilTheOpponentsEndPhase() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance set = d.setCard("Mirror Force", 0);
        d.activate(0, d.hand("Timidity", 0));
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), set);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, set.zone(), "protégée pendant le tour adverse");
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, set.zone(), "plus protégée après la End Phase adverse");
    }

    // ------------------------------------------------------------------ Dark Designator / Terraforming / Lithograph

    @Test
    void darkDesignatorAddsTheDeclaredMonsterToTheOpponentsHand() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance wanted = d.deck("Blue-Eyes White Dragon", 1);
        int before = hand(d, 1);
        d.activate(0, d.hand("Dark Designator", 0));
        d.passAll();
        card(d, "Blue-Eyes White Dragon");
        d.settle();
        assertEquals(ZoneType.HAND, wanted.zone());
        assertEquals(1, wanted.controller());
        assertEquals(before + 1, hand(d, 1));
    }

    @Test
    void terraformingFindsAFieldSpell() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance valley = d.deck("Necrovalley", 0);
        d.activate(0, d.hand("Terraforming", 0));
        d.settle();
        assertEquals(ZoneType.HAND, valley.zone());
    }

    @Test
    void hieroglyphLithographRaisesTheHandLimitToSevenForTheDuel() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Hieroglyph Lithograph", 0));
        d.settle();
        assertEquals(8000 - 1000, d.lp(0));
        while (hand(d, 0) < 7) d.hand("Beaver Warrior", 0);
        for (int i = 0; i < 30 && d.e.state().turnNumber() == 1; i++) {
            assertFalse(d.decision() instanceof PendingDecision.DiscardExcess, "7 cartes : pas de défausse");
            if (d.decision() instanceof PendingDecision.OpenGameState o) d.ok(o.player(), new Action.NextPhase());
            else d.ok(d.decision().player(), new Action.Pass());
        }
        assertEquals(2, d.e.state().turnNumber());
        assertEquals(7, hand(d, 0));
    }

    // ------------------------------------------------------------------ Reasoning / Metamorphosis / Capsule

    @Test
    void reasoningSummonsTheExcavatedMonsterWhenTheLevelIsWrong() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance blue = d.e.state().moveCard(d.hand("Blue-Eyes White Dragon", 0), ZoneType.DECK, 0, 0);
        CardInstance pot = d.e.state().moveCard(d.hand("Pot of Greed", 0), ZoneType.DECK, 0, 0);   // Pot, puis Blue-Eyes
        d.activate(0, d.hand("Reasoning", 0));
        d.passAll();
        option(d, "number:4");                                       // l'adversaire annonce 4 : faux
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, blue.zone());
        assertEquals(ZoneType.GRAVEYARD, pot.zone(), "les autres cartes excavées vont au Cimetière");
    }

    @Test
    void reasoningSendsEverythingWhenTheLevelIsRight() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance blue = d.e.state().moveCard(d.hand("Blue-Eyes White Dragon", 0), ZoneType.DECK, 0, 0);
        d.activate(0, d.hand("Reasoning", 0));
        d.passAll();
        option(d, "number:8");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, blue.zone());
    }

    @Test
    void metamorphosisTributesForAFusionOfTheSameLevel() {
        var fusionData = RealDuel.card("Flame Swordsman");
        int level = fusionData.monster().level();
        var sameLevel = RealDuel.catalog().all().stream()
                .filter(c -> c.isNormalMonster() && c.monster().level() == level).findFirst().orElseThrow();
        RealDuel d = new RealDuel(new com.ygocraft.engine.DuelEngine(RealDuel.catalog(), RealDuel.scripts(),
                com.ygocraft.engine.DuelConfig.STANDARD, 7L));
        d.e.start(new com.ygocraft.engine.DuelDeck(java.util.Collections.nCopies(40, RealDuel.card("Beaver Warrior").id()),
                List.of(fusionData.id())), RealDuel.fillerDeck(), 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance other = d.monster("Kagemusha of the Blue Flame", 0);
        CardInstance tribute = d.monster(sameLevel.name(), 0);
        d.activate(0, d.hand("Metamorphosis", 0));
        PendingDecision.SelectCards q = question(d);
        assertFalse(q.candidates().contains(other.uid), "pas de Fusion de ce Niveau dans l'Extra Deck");
        d.ok(0, new Action.Select(List.of(tribute.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, tribute.zone());
        assertTrue(d.e.state().player(0).monsters().stream().anyMatch(m -> m.data.id() == fusionData.id()), "Fusion Invoquée Spécialement");
    }

    @Test
    void differentDimensionCapsuleReturnsTheCardOnTheSecondStandby() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance kept = d.deck("Pot of Greed", 0);
        CardInstance capsule = d.hand("Different Dimension Capsule", 0);
        d.activate(0, capsule);
        d.passAll();
        PendingDecision.SelectCards q = question(d);
        d.ok(0, new Action.Select(List.of(kept.uid)));
        d.settle();
        assertEquals(ZoneType.BANISHED, kept.zone());
        assertFalse(kept.isFaceUp());
        assertTrue(capsule.zone().isOnField(), "la Capsule reste sur le Terrain");
        assertNotNull(q);
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(capsule.zone().isOnField(), "1re Standby : rien");
        assertEquals(java.util.List.of(1), d.e.viewFor(0).markers().stream()
                .filter(m -> m.uid() == capsule.uid && m.key().equals(com.ygocraft.engine.state.DuelView.Marker.TURNS_LEFT))
                .map(com.ygocraft.engine.state.DuelView.Marker::value).toList(), "affiche 1 Standby restante, pas 1000");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, capsule.zone(), "2e Standby : détruite");
        assertEquals(ZoneType.HAND, kept.zone());
    }

    // ------------------------------------------------------------------ Royal Tribute / Reversal Quiz / Question / Pyramid

    @Test
    void royalTributeNeedsNecrovalleyAndEmptiesMonstersFromBothHands() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance tribute = d.hand("Royal Tribute", 0);
        assertTrue(d.offer(0, tribute).isEmpty(), "sans Necrovalley");
        faceUpSpell(d, "Necrovalley", 0);
        CardInstance mine = d.hand("Celtic Guardian", 0), theirs = d.hand("Dark Magician", 1), spell = d.hand("Pot of Greed", 1);
        d.activate(0, tribute);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, mine.zone());
        assertEquals(ZoneType.GRAVEYARD, theirs.zone());
        assertEquals(ZoneType.HAND, spell.zone());
        assertTrue(d.e.state().player(0).hand().stream().noneMatch(c -> c.data.isMonster()));
        assertTrue(d.e.state().player(1).hand().stream().noneMatch(c -> c.data.isMonster()));
    }

    @Test
    void reversalQuizSwapsLifePointsOnARightCall() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.e.state().setLifePoints(0, 1000);
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.e.state().moveCard(pot, ZoneType.DECK, 0, 0);              // dessus du Deck : une Magie
        CardInstance field = d.monster("Celtic Guardian", 0);
        d.activate(0, d.hand("Reversal Quiz", 0));
        d.passAll();
        option(d, "ygocraft.option.card_spell");
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(1000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, field.zone());
        assertTrue(d.e.state().player(0).hand().isEmpty());
    }

    @Test
    void reversalQuizWrongCallKeepsTheLifePoints() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.e.state().setLifePoints(0, 1000);
        d.e.state().moveCard(d.hand("Pot of Greed", 0), ZoneType.DECK, 0, 0);
        d.activate(0, d.hand("Reversal Quiz", 0));
        d.passAll();
        option(d, "ygocraft.option.card_trap");
        d.settle();
        assertEquals(1000, d.lp(0));
        assertEquals(8000, d.lp(1));
    }

    @Test
    void questionBanishesOnARightAnswerAndRevivesOnAWrongOne() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance bottom = d.grave("Blue-Eyes White Dragon", 0);
        d.grave("Dark Magician", 0);
        d.activate(0, d.hand("Question", 0));
        d.passAll();
        PendingDecision.SelectCards q = question(d);
        assertEquals(1, q.player(), "c'est l'adversaire qui répond");
        card(d, "Dark Magician");                                    // faux : c'est Blue-Eyes, tout en bas
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, bottom.zone());
        assertEquals(0, bottom.controller());

        RealDuel d2 = new RealDuel();
        d2.advanceTo(1, Phase.MAIN1);
        CardInstance b2 = d2.grave("Blue-Eyes White Dragon", 0);
        d2.activate(0, d2.hand("Question", 0));
        d2.passAll();
        card(d2, "Blue-Eyes White Dragon");
        d2.settle();
        assertEquals(ZoneType.BANISHED, b2.zone());
    }

    @Test
    void pyramidEnergyGivesAtkOrDefUntilTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Pyramid Energy", 0));
        d.passAll();
        option(d, "ygocraft.option.pyramid_def");
        d.settle();
        assertEquals(1200 + 500, d.e.effectiveDef(celtic));
        assertEquals(1400, d.e.effectiveAtk(celtic));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1200, d.e.effectiveDef(celtic));
    }

    @Test
    void lotAIsFullyScripted() {
        List<String> spells = List.of("Mirage of Nightmare", "Call of the Mummy", "Card Shuffle", "Dark Room of Nightmare",
                "Dark Snake Syndrome", "Banner of Courage", "Buster Rancher", "Necrovalley", "Book of Life", "Book of Taiyou",
                "Secret Pass to the Treasures", "Timidity", "Dark Designator", "Reasoning", "Different Dimension Capsule",
                "Hieroglyph Lithograph", "Terraforming", "Metamorphosis", "Royal Tribute", "Reversal Quiz", "Question",
                "Book of Moon", "Pyramid Energy");
        for (String s : spells) assertTrue(RealDuel.scripts().has(RealDuel.card(s).id()), s);
        assertEquals(23, spells.size());
    }
}
