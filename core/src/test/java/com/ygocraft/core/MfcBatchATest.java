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
import static com.ygocraft.core.PgdBatchATest.faceUpSpell;
import static com.ygocraft.core.PgdBatchATest.hand;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/** MFC, lot A (24f-2) — 19 Magies, White Dragon Ritual et Paladin of White Dragon, avec les vraies données ({@link RealDuel}). */
class MfcBatchATest {

    /** Répond à un choix de cartes par ces cartes (dans cet ordre). */
    static void pick(RealDuel d, CardInstance... cards) {
        PendingDecision.SelectCards q = question(d);
        for (CardInstance c : cards) assertTrue(q.candidates().contains(c.uid), "proposée : " + c);
        d.ok(q.player(), new Action.Select(java.util.Arrays.stream(cards).map(c -> c.uid).toList()));
    }

    /** Équipe une Magie d'Équipement de la main de {@code p} au monstre {@code m}. */
    static CardInstance equip(RealDuel d, String name, int p, CardInstance m) {
        CardInstance eq = d.hand(name, p);
        d.activate(p, eq, m);
        d.settle();
        assertTrue(eq.zone().isOnField() && eq.isFaceUp(), name + " équipée");
        return eq;
    }

    /** Avance (en passant tout) jusqu'à ce que le déclencheur de {@code card} soit proposé à son joueur. */
    static void untilTrigger(RealDuel d, CardInstance card) {
        for (int i = 0; i < 300; i++) {
            PendingDecision dec = d.decision();
            switch (dec) {
                case PendingDecision.PlaceTrigger t when t.trigger().uid() == card.uid -> { return; }
                case PendingDecision.PlaceTrigger t -> d.ok(t.player(), new Action.Pass());
                case PendingDecision.RespondWindow w -> d.ok(w.player(), new Action.Pass());
                case PendingDecision.OpenGameState o -> d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
                default -> fail("décision inattendue : " + dec);
            }
        }
        fail("déclencheur jamais proposé : " + card);
    }

    // ================================================================== Magies Continues

    @Test
    void kishidoSpiritKeepsYourMonsterInAnEqualAtkBattle() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance theirs = d.monster("Winged Dragon, Guardian of the Fortress #1", 1);     // 1400 aussi
        d.advanceTo(3, Phase.MAIN1);
        faceUpSpell(d, "Kishido Spirit", 0);
        d.toBattle(3);
        attack(d, 0, mine, theirs);
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone(), "ATK égales : votre monstre reste");
        assertEquals(ZoneType.GRAVEYARD, theirs.zone(), "celui de l'adversaire est détruit");
    }

    @Test
    void kishidoSpiritDoesNotSaveALosingMonster() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance theirs = d.monster("Gemini Elf", 1);
        d.advanceTo(3, Phase.MAIN1);
        faceUpSpell(d, "Kishido Spirit", 0);
        d.toBattle(3);
        attack(d, 0, mine, theirs);
        assertEquals(ZoneType.GRAVEYARD, mine.zone());
    }

    @Test
    void waveMotionCannonDealsAThousandPerStandbyPhaseOfYours() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance cannon = faceUpSpell(d, "Wave-Motion Cannon", 0);
        assertTrue(d.offer(0, cannon, "cannon").isEmpty(), "aucune Standby Phase encore passée");
        d.advanceTo(5, Phase.MAIN1);                                   // Standby Phases des tours 3 et 5
        d.activate(0, cannon, "cannon");
        assertEquals(ZoneType.GRAVEYARD, cannon.zone(), "envoyée au Cimetière comme coût");
        d.settle();
        assertEquals(8000 - 2000, d.lp(1));
    }

    @Test
    void continuousDestructionPunchDestroysAWeakerAttacker() {
        RealDuel d = new RealDuel();
        CardInstance wall = d.monster("Giant Soldier of Stone", 0, BattlePosition.FACE_UP_DEFENSE);   // DEF 2000
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.advanceTo(1, Phase.MAIN1);
        faceUpSpell(d, "Continuous Destruction Punch", 0);
        d.toBattle(2);
        attack(d, 1, foe, wall);
        assertEquals(ZoneType.GRAVEYARD, foe.zone(), "1400 < 2000 : l'attaquant est détruit");
        assertEquals(8000 - 600, d.lp(1), "calcul des dommages normal");
        assertEquals(ZoneType.MONSTER_ZONE, wall.zone());
        // une 2e attaque le tour suivant : la carte reste et agit encore
        CardInstance foe2 = d.monster("Gemini Elf", 1);
        d.toBattle(4);
        attack(d, 1, foe2, wall);
        assertEquals(ZoneType.GRAVEYARD, foe2.zone(), "Magie Continue : à chaque attaque");
    }

    @Test
    void massDriverTributesOneMonsterForEachFourHundred() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Celtic Guardian", 0);
        CardInstance b = d.monster("Mystical Elf", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance driver = faceUpSpell(d, "Mass Driver", 0);
        d.activate(0, driver, "driver");
        pick(d, a);
        d.settle();
        d.activate(0, driver, "driver");
        pick(d, b);
        d.settle();
        assertEquals(8000 - 800, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, a.zone());
        assertEquals(ZoneType.GRAVEYARD, b.zone());
        assertTrue(d.offer(0, driver, "driver").isEmpty(), "plus de monstre à Sacrifier");
    }

    @Test
    void senriEyeShowsTheOpponentsTopCardForAHundred() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance eye = faceUpSpell(d, "Senri Eye", 0);
        untilTrigger(d, eye);
        assertEquals(3, d.e.state().turnNumber(), "pendant VOTRE Standby Phase");
        assertEquals(Phase.STANDBY, d.e.state().phase());
        d.ok(0, new Action.Activate(eye.uid, "eye", List.of()));
        d.passAll();
        PendingDecision.SelectCards q = question(d);
        CardInstance top = d.e.state().player(1).deck().getFirst();
        assertEquals(List.of(top.uid), q.candidates());
        assertEquals(List.of(top.data.id()), q.shownIds(), "carte montrée à vous seul");
        d.ok(0, new Action.Select(List.of(top.uid)));
        d.settle();
        assertEquals(8000 - 100, d.lp(0));
        assertSame(top, d.e.state().player(1).deck().getFirst(), "remise à sa place");
    }

    // ================================================================== Magies d'Équipement

    @Test
    void demotionLowersTheLevelByTwoButNotBelowOne() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician", 0);
        CardInstance kuriboh = d.monster("Kuriboh", 1);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, "Demotion", 0, dm);
        assertEquals(5, d.e.effectiveLevel(dm));
        equip(d, "Demotion", 0, kuriboh);
        assertEquals(1, d.e.effectiveLevel(kuriboh), "Niveau 1 au minimum");
    }

    @Test
    void autonomousActionUnitRevivesAnOpponentsMonsterUntilItLeaves() {
        RealDuel d = new RealDuel();
        CardInstance dead = d.grave("Summoned Skull", 1);
        CardInstance mineDead = d.grave("Dark Magician", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance unit = d.hand("Autonomous Action Unit", 0);
        var offer = d.offer(0, unit).orElseThrow();
        assertFalse(offer.targetCandidates().contains(mineDead.uid), "seulement le Cimetière adverse");
        d.activate(0, unit, dead);
        d.settle();
        assertEquals(8000 - 1500, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, dead.zone());
        assertEquals(0, dead.controller());
        assertEquals(BattlePosition.FACE_UP_ATTACK, dead.position());
        assertTrue(unit.zone().isOnField() && unit.isFaceUp(), "reste sur le Terrain, équipée");
        d.activate(0, d.hand("Mystical Space Typhoon", 0), unit);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, unit.zone());
        assertEquals(ZoneType.GRAVEYARD, dead.zone(), "le monstre équipé est détruit");
    }

    @Test
    void raregoldArmorForcesAttacksOntoTheEquippedMonster() {
        RealDuel d = new RealDuel();
        CardInstance tank = d.monster("Giant Soldier of Stone", 0);
        CardInstance other = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, "Raregold Armor", 0, tank);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, other.uid)).accepted(), "pas l'autre monstre");
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted(), "ni directement");
        attack(d, 1, foe, tank);
        assertEquals(ZoneType.GRAVEYARD, tank.zone());
    }

    @Test
    void metalsilverArmorStopsTheOpponentFromTargetingAnyOtherMonster() {
        RealDuel d = new RealDuel();
        CardInstance knight = d.monster("Celtic Guardian", 0);
        CardInstance other = d.monster("Mystical Elf", 0);
        CardInstance theirs = d.monster("Gemini Elf", 1);
        CardInstance inGrave = d.grave("Dark Magician", 1);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, "Metalsilver Armor", 0, knight);
        d.advanceTo(2, Phase.MAIN1);
        var moon = d.offer(1, d.hand("Book of Moon", 1)).orElseThrow();
        assertEquals(List.of(knight.uid), moon.targetCandidates(), "seul le monstre équipé (même pas les leurs)");
        assertTrue(d.offer(1, d.hand("Monster Reborn", 1)).isEmpty(), "ni un monstre du Cimetière");
        assertNotNull(other);
        assertNotNull(theirs);
        assertNotNull(inGrave);
        d.advanceTo(3, Phase.MAIN1);
        var mine = d.offer(0, d.hand("Book of Moon", 0)).orElseThrow();
        assertTrue(mine.targetCandidates().contains(theirs.uid) && mine.targetCandidates().contains(other.uid),
                "le contrôleur de l'Armure n'est pas gêné");
    }

    @Test
    void bigBangShotPiercesAndBanishesTheMonsterWhenItLeaves() {
        RealDuel d = new RealDuel();
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance wall = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance shot = equip(d, "Big Bang Shot", 0, skull);
        assertEquals(2900, d.e.effectiveAtk(skull));
        d.toBattle(3);
        attack(d, 0, skull, wall);
        assertEquals(8000 - 900, d.lp(1), "dommages perçants : 2900 - 2000");
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), shot);
        d.settle();
        assertEquals(ZoneType.BANISHED, skull.zone(), "banni quand la Magie quitte le Terrain");
    }

    // ================================================================== Magies Normales

    @Test
    void anteSendsTheLowerLevelCardAndDealsAThousand() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance dm = d.hand("Dark Magician", 0);
        CardInstance elf = d.hand("Celtic Guardian", 1);
        d.activate(0, d.hand("Ante", 0));
        d.passAll();
        pick(d, dm);
        assertEquals(1, question(d).player(), "puis l'adversaire choisit");
        pick(d, elf);
        d.settle();
        assertEquals(8000 - 1000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, elf.zone());
        assertEquals(ZoneType.HAND, dm.zone());
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.CardRevealed.class).stream().anyMatch(r -> r.uid() == dm.uid));
    }

    @Test
    void anteTreatsSpellsAsLevelZero() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance kuriboh = d.hand("Kuriboh", 0);
        CardInstance spell = d.hand("Pot of Greed", 1);
        d.activate(0, d.hand("Ante", 0));
        d.passAll();
        pick(d, kuriboh);
        pick(d, spell);
        d.settle();
        assertEquals(8000 - 1000, d.lp(1), "Niveau 1 contre 0");
        assertEquals(ZoneType.GRAVEYARD, spell.zone());
    }

    @Test
    void darkCoreDiscardsThenBanishesAFaceUpMonster() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance hidden = d.monster("Celtic Guardian", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance core = d.hand("Dark Core", 0);
        var offer = d.offer(0, core).orElseThrow();
        assertFalse(offer.targetCandidates().contains(hidden.uid), "face recto seulement");
        int handBefore = hand(d, 0);
        d.activate(0, core, foe);
        PendingDecision.SelectCards cost = question(d);
        assertEquals("ygocraft.select.discard_cost", cost.promptKey());
        d.ok(0, new Action.Select(List.of(cost.candidates().getFirst())));
        d.settle();
        assertEquals(ZoneType.BANISHED, foe.zone());
        assertEquals(handBefore - 2, hand(d, 0), "Dark Core + 1 carte défaussée");
    }

    @Test
    void tributeDollSummonsALevelSevenThatCannotAttackThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance fodder = d.monster("Celtic Guardian", 0);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance doll = d.hand("Tribute Doll", 0);
        assertTrue(d.offer(0, doll).isEmpty(), "aucun monstre de Niveau 7 en main");
        CardInstance dm = d.hand("Dark Magician", 0);
        d.activate(0, doll);
        pick(d, fodder);
        d.passAll();
        pick(d, dm);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fodder.zone());
        assertEquals(ZoneType.MONSTER_ZONE, dm.zone());
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(dm.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas d'attaque ce tour");
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        assertTrue(d.submit(0, new Action.DeclareAttack(dm.uid, Action.DeclareAttack.DIRECT)).accepted(), "au tour suivant, oui");
    }

    @Test
    void amazonessSpellcasterSwitchesOriginalAtkUntilTheEndOfTurn() {
        RealDuel d = new RealDuel();
        CardInstance amazoness = d.monster("Amazoness Swords Woman", 0);
        CardInstance notAmazoness = d.monster("Celtic Guardian", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance spell = d.hand("Amazoness Spellcaster", 0);
        var offer = d.offer(0, spell).orElseThrow();
        assertFalse(offer.targetCandidates().contains(notAmazoness.uid), "un « Amazoness » de votre côté");
        d.activate(0, spell, amazoness, dragon);
        d.settle();
        assertEquals(3000, d.e.effectiveAtk(amazoness));
        assertEquals(1500, d.e.effectiveAtk(dragon));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1500, d.e.effectiveAtk(amazoness));
        assertEquals(3000, d.e.effectiveAtk(dragon));
    }

    @Test
    void gatherYourMindSearchesACopyOncePerTurn() {
        RealDuel d = new RealDuel();
        CardInstance copy = d.deck("Gather Your Mind", 0);
        d.deck("Gather Your Mind", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance first = d.hand("Gather Your Mind", 0);
        d.activate(0, first);
        d.passAll();
        PendingDecision.SelectCards q = question(d);
        d.ok(0, new Action.Select(List.of(q.candidates().getFirst())));
        d.settle();
        long inHand = d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals("Gather Your Mind")).count();
        assertEquals(1, inHand, "une copie ajoutée");
        CardInstance drawn = d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals("Gather Your Mind")).findFirst().orElseThrow();
        assertTrue(d.offer(0, drawn).isEmpty(), "1 seule « Gather Your Mind » par tour");
        assertNotNull(copy);
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.offer(0, drawn).isPresent(), "au tour suivant, de nouveau");
    }

    @Test
    void emblemOfDragonDestroyerFindsBusterBladerInTheGraveyardUnlessNecrovalley() {
        RealDuel d = new RealDuel();
        CardInstance blader = d.grave("Buster Blader", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance emblem = d.hand("Emblem of Dragon Destroyer", 0);
        d.activate(0, emblem);
        d.passAll();
        pick(d, blader);
        d.settle();
        assertEquals(ZoneType.HAND, blader.zone());

        RealDuel v = new RealDuel();
        v.grave("Buster Blader", 0);
        v.advanceTo(1, Phase.MAIN1);
        faceUpSpell(v, "Necrovalley", 0);
        assertTrue(v.offer(0, v.hand("Emblem of Dragon Destroyer", 0)).isEmpty(), "Necrovalley : pas depuis le Cimetière");
        CardInstance inDeck = v.deck("Buster Blader", 0);
        CardInstance emblem2 = v.hand("Emblem of Dragon Destroyer", 0);
        v.activate(0, emblem2);
        v.passAll();
        assertEquals(List.of(inDeck.uid), question(v).candidates(), "seulement celui du Deck");
    }

    // ================================================================== Magies Jeu-Rapide

    @Test
    void poisonOfTheOldManOffersBothEffectsAtActivation() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance heal = d.hand("Poison of the Old Man", 0);
        assertTrue(d.offer(0, heal, "heal").isPresent() && d.offer(0, heal, "burn").isPresent(), "deux boutons");
        d.activate(0, heal, "heal");
        d.settle();
        assertEquals(8000 + 1200, d.lp(0));
        d.activate(0, d.hand("Poison of the Old Man", 0), "burn");
        d.settle();
        assertEquals(8000 - 800, d.lp(1));
    }

    @Test
    void jarRobberNegatesPotOfGreedAndDraws() {
        RealDuel d = new RealDuel();
        CardInstance jar = d.setCard("Jar Robber", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(1, jar).isEmpty(), "seulement en réponse à Pot of Greed");
        CardInstance pot = d.hand("Pot of Greed", 0);
        int mine = hand(d, 0), theirs = hand(d, 1);
        d.activate(0, pot);
        d.activate(1, jar);
        d.settle();
        assertEquals(mine - 1, hand(d, 0), "Pot of Greed n'a rien fait");
        assertEquals(theirs + 1, hand(d, 1), "Jar Robber pioche 1 carte");
        assertEquals(ZoneType.GRAVEYARD, pot.zone(), "Pot of Greed va au Cimetière (activation non annulée)");
    }

    @Test
    void spellbookOrganizationRearrangesTheTopThree() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        List<CardInstance> deck = d.e.state().player(0).deck();
        CardInstance a = deck.get(0), b = deck.get(1), c = deck.get(2), fourth = deck.get(3);
        d.activate(0, d.hand("Spellbook Organization", 0));
        d.passAll();
        PendingDecision.SelectCards q = question(d);
        assertEquals(List.of(a.uid, b.uid, c.uid), q.candidates());
        assertEquals(3, q.min());
        d.ok(0, new Action.Select(List.of(c.uid, a.uid, b.uid)));
        d.settle();
        List<CardInstance> now = d.e.state().player(0).deck();
        assertEquals(List.of(c, a, b, fourth), now.subList(0, 4));
    }

    // ================================================================== Rituel

    @Test
    void whiteDragonRitualSummonsThePaladinWhichCutsFaceDownMonsters() {
        RealDuel d = new RealDuel();
        CardInstance hidden = d.monster("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance paladin = d.hand("Paladin of White Dragon", 0);
        CardInstance tribute = d.hand("Celtic Guardian", 0);
        d.activate(0, d.hand("White Dragon Ritual", 0));
        d.passAll();
        pick(d, paladin);
        pick(d, tribute);
        PgdBatchATest.option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, paladin.zone());
        assertEquals(ZoneType.GRAVEYARD, tribute.zone());
        d.toBattle(3);
        attack(d, 0, paladin, hidden);
        assertEquals(ZoneType.GRAVEYARD, hidden.zone(), "détruit au début du Damage Step");
        assertEquals(8000, d.lp(1));
    }

    @Test
    void paladinTributesItselfForABlueEyesThatCannotAttackThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance paladin = d.monster("Paladin of White Dragon", 0);
        CardInstance blue = d.deck("Blue-Eyes White Dragon", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, paladin, "white_dragon");
        d.passAll();
        pick(d, blue);
        PgdBatchATest.option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, paladin.zone());
        CardInstance summoned = d.e.state().player(0).monsters().getFirst();
        assertEquals("Blue-Eyes White Dragon", summoned.data.name());
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(summoned.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "les Blue-Eyes ne peuvent pas attaquer ce tour");
    }
}
