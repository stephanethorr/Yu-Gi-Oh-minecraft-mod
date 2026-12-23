package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.lon.LonScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.PsvBatchATest.monster;
import static com.ygocraft.engine.PsvBatchCTest.activateWhenPossible;
import static com.ygocraft.engine.PsvBatchCTest.faceUp;
import static com.ygocraft.engine.PsvBatchCTest.setTrap;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Labyrinth of Nightmare (LON), lot A. */
class LonBatchATest {
    static CardData flip(long id, String name, Attribute a, MonsterRace r, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(MonsterAbility.FLIP), a, r, 4, atk, def), "");
    }
    static CardData effect(long id, String name, Attribute a, MonsterRace r, int level, int atk, int def) {
        return monster(id, name, MonsterFrame.EFFECT, a, r, level, atk, def);
    }

    static final CardData NUVIA = effect(12953226L, "Nuvia the Wicked", Attribute.DARK, MonsterRace.FIEND, 4, 2000, 800);
    static final CardData WEAKNESS = CardData.trap(57882509L, "Mask of Weakness", TrapType.NORMAL, "");
    static final CardData ACCURSED = CardData.spell(56948373L, "Mask of the Accursed", SpellType.EQUIP, "");
    static final CardData BRUTALITY = CardData.spell(82432018L, "Mask of Brutality", SpellType.EQUIP, "");
    static final CardData BLADE = CardData.spell(55226821L, "Lightning Blade", SpellType.EQUIP, "");
    static final CardData UNITED = CardData.spell(56747793L, "United We Stand", SpellType.EQUIP, "");
    static final CardData MAGE_POWER = CardData.spell(83746708L, "Mage Power", SpellType.EQUIP, "");
    static final CardData TORRENTIAL = CardData.trap(53582587L, "Torrential Tribute", TrapType.NORMAL, "");
    static final CardData CYLINDER = CardData.trap(62279055L, "Magic Cylinder", TrapType.NORMAL, "");
    static final CardData INFINITE = CardData.spell(94163677L, "Infinite Cards", SpellType.CONTINUOUS, "");
    static final CardData DARK_DOOR = CardData.spell(30606547L, "The Dark Door", SpellType.CONTINUOUS, "");
    static final CardData BOG = CardData.spell(95220856L, "Vengeful Bog Spirit", SpellType.CONTINUOUS, "");
    static final CardData ROYAL = CardData.trap(33950246L, "Royal Command", TrapType.CONTINUOUS, "");
    static final CardData HOLIDAY = CardData.trap(68400115L, "The Emperor's Holiday", TrapType.CONTINUOUS, "");
    static final CardData RESTRICT = CardData.trap(29549364L, "Mask of Restrict", TrapType.CONTINUOUS, "");
    static final CardData AMAZON = effect(65475294L, "The Unfriendly Amazon", Attribute.EARTH, MonsterRace.WARRIOR, 4, 2000, 1000);
    static final CardData ARCHER = effect(91869203L, "Amazoness Archer", Attribute.EARTH, MonsterRace.WARRIOR, 4, 1400, 1000);
    static final CardData HYSTERIC = effect(21297224L, "Hysteric Fairy", Attribute.LIGHT, MonsterRace.FAIRY, 4, 1800, 500);
    static final CardData PRINCESS_FIRE = effect(64752646L, "Fire Princess", Attribute.FIRE, MonsterRace.PYRO, 4, 1300, 1500);
    static final CardData ASSAILANT = flip(90147755L, "Lady Assailant of Flames", Attribute.FIRE, MonsterRace.PYRO, 1500, 1000);
    static final CardData SORCERER = flip(27132350L, "Fire Sorcerer", Attribute.FIRE, MonsterRace.SPELLCASTER, 1000, 1500);
    static final CardData TORNADO = flip(71283180L, "Tornado Bird", Attribute.WIND, MonsterRace.WINGED_BEAST, 1100, 1000);
    static final CardData BREEZE = effect(53530069L, "Spirit of the Breeze", Attribute.WIND, MonsterRace.FAIRY, 3, 0, 1800);
    static final CardData DANCING = effect(90925163L, "Dancing Fairy", Attribute.WIND, MonsterRace.FAIRY, 4, 1700, 1000);
    static final CardData MERMAID = effect(85802526L, "Cure Mermaid", Attribute.WATER, MonsterRace.FISH, 4, 1500, 800);
    static final CardData MARIE = effect(57579381L, "Darklord Marie", Attribute.DARK, MonsterRace.FIEND, 5, 1700, 1200);
    static final CardData JAR = CardData.trap(83968380L, "Jar of Greed", TrapType.NORMAL, "");
    static final CardData OFFERINGS = CardData.spell(19230407L, "Offerings to the Doomed", SpellType.QUICK_PLAY, "");
    static final CardData RETRIBUTION = CardData.trap(33737664L, "Graverobber's Retribution", TrapType.CONTINUOUS, "");
    static final CardData DIG = CardData.spell(6343408L, "Miracle Dig", SpellType.NORMAL, "");
    static final CardData CURSE = CardData.spell(94377247L, "Curse of the Masked Beast", SpellType.RITUAL, "");
    static final CardData BEAST = monster(49064413L, "The Masked Beast", MonsterFrame.RITUAL, Attribute.DARK, MonsterRace.FIEND, 8, 3200, 1800);
    static final CardData REBORN = CardData.spell(83764718L, "Monster Reborn", SpellType.NORMAL, "");
    static final CardData WARRIOR = monster(1001L, "Warrior", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1500, 1200);
    static final CardData WATER = monster(1002L, "Water", MonsterFrame.NORMAL, Attribute.WATER, MonsterRace.AQUA, 4, 1600, 1200);
    static final CardData BIG5 = monster(1003L, "Big", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 5, 2100, 1200);

    static final List<CardData> CARDS = List.of(NUVIA, WEAKNESS, ACCURSED, BRUTALITY, BLADE, UNITED, MAGE_POWER, TORRENTIAL, CYLINDER,
            INFINITE, DARK_DOOR, BOG, ROYAL, HOLIDAY, RESTRICT, AMAZON, ARCHER, HYSTERIC, PRINCESS_FIRE, ASSAILANT, SORCERER, TORNADO,
            BREEZE, DANCING, MERMAID, MARIE, JAR, OFFERINGS, RETRIBUTION, DIG, CURSE, BEAST, REBORN, WARRIOR, WATER, BIG5, BEAVER_WARRIOR);

    /** Duel avec toutes les extensions jusqu'à LON ; {@code cards} = les cartes connues du test. */
    static DuelEngine engine(List<CardData> cards) { return engine(cards, 43L); }

    static DuelEngine engine(List<CardData> cards, long seed) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        PsvScripts.registerAll(s);
        LonScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(cards.toArray(CardData[]::new)), s, DuelConfig.STANDARD, seed);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static DuelEngine engine() { return engine(CARDS); }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    static void play(DuelEngine e, int p, CardInstance c, CardInstance... targets) {
        ok(e.submit(p, new Action.Activate(c.uid, "activate", java.util.Arrays.stream(targets).map(t -> t.uid).toList())));
        drain(e);
    }

    static void use(DuelEngine e, int p, CardInstance c, String key, CardInstance... targets) {
        ok(e.submit(p, new Action.Activate(c.uid, key, java.util.Arrays.stream(targets).map(t -> t.uid).toList())));
    }

    static void toBattleStep(DuelEngine e, int turn) {
        advanceTo(e, turn, Phase.BATTLE);
        for (int i = 0; i < 6 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) ok(e.submit(w.player(), new Action.Pass()));
    }

    static int lp(DuelEngine e, int p) { return e.state().player(p).lifePoints(); }

    static boolean canActivate(DuelEngine e, int p, CardInstance c) { return e.activatable(p).stream().anyMatch(a -> a.uid() == c.uid); }

    static CardInstance faceDown(DuelEngine e, CardData d, int p, int seq) {
        CardInstance c = put(e, d, p, ZoneType.MONSTER_ZONE, seq);
        c.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        return c;
    }

    @Test
    void nuviaDiesOnlyWhenNormalSummonedAndWeakensWithOpposingMonsters() {
        DuelEngine e = engine();
        put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 1);
        CardInstance dead = put(e, NUVIA, 0, ZoneType.GRAVEYARD, 0);
        play(e, 0, inHand(e, REBORN, 0), dead);
        assertEquals(ZoneType.MONSTER_ZONE, dead.zone(), "Invocation Spéciale : pas détruite");
        assertEquals(1600, e.effectiveAtk(dead));
        CardInstance second = inHand(e, NUVIA, 0);
        ok(e.submit(0, new Action.NormalSummon(second.uid, List.of(), 3)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, second.zone());
    }

    @Test
    void equipMasksAndTheirUpkeep() {
        DuelEngine e = engine();
        CardInstance theirs = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance mine = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance accursed = inHand(e, ACCURSED, 0), brutality = inHand(e, BRUTALITY, 0);
        play(e, 0, accursed, theirs);
        play(e, 0, brutality, mine);
        assertEquals(2500, e.effectiveAtk(mine));
        assertEquals(200, e.effectiveDef(mine));
        toBattleStep(e, 2);
        assertFalse(e.submit(1, new Action.DeclareAttack(theirs.uid, mine.uid)).accepted(), "ne peut pas attaquer");
        advanceTo(e, 3, Phase.MAIN1);                                    // option 0 = payer
        assertEquals(7500, lp(e, 1), "le contrôleur du monstre équipé subit 500");
        assertEquals(7000, lp(e, 0), "1000 LP payés pour Mask of Brutality");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, brutality.zone());
    }

    @Test
    void lightningBladeUnitedWeStandAndMagePower() {
        DuelEngine e = engine();
        CardInstance mine = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance water = put(e, WATER, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance blade = inHand(e, BLADE, 0);
        assertFalse(e.submit(0, new Action.Activate(blade.uid, "activate", List.of(water.uid))).accepted(), "Guerrier seulement");
        play(e, 0, blade, mine);
        assertEquals(2300, e.effectiveAtk(mine));
        assertEquals(1100, e.effectiveAtk(water), "tous les monstres EAU perdent 500");
        play(e, 0, inHand(e, UNITED, 0), mine);
        assertEquals(2300 + 800, e.effectiveAtk(mine));
        put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 1);
        faceDown(e, WARRIOR, 0, 2);
        assertEquals(2300 + 1600, e.effectiveAtk(mine), "les monstres face verso ne comptent pas");
        play(e, 0, inHand(e, MAGE_POWER, 0), mine);
        assertEquals(2300 + 1600 + 1500, e.effectiveAtk(mine), "3 Magies contrôlées, Mage Power comprise");
        assertEquals(1200 + 1600 + 1500, e.effectiveDef(mine));
    }

    @Test
    void emperorsHolidayNegatesEquipEffects() {
        DuelEngine e = engine();
        CardInstance mine = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance water = put(e, WATER, 1, ZoneType.MONSTER_ZONE, 0);
        play(e, 0, inHand(e, BLADE, 0), mine);
        play(e, 0, inHand(e, UNITED, 0), mine);
        CardInstance holiday = faceUp(e, HOLIDAY, 1, 0);
        assertEquals(1500, e.effectiveAtk(mine));
        assertEquals(1600, e.effectiveAtk(water));
        holiday.setFaceUp(false);
        assertEquals(1500 + 800 + 800, e.effectiveAtk(mine), "les Équipements restent attachés");
    }

    @Test
    void torrentialTributeAlsoAnswersASpecialSummonByAnEffect() {
        DuelEngine e = engine();
        CardInstance trap = setTrap(e, TORRENTIAL, 1, 0);
        CardInstance other = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance dead = put(e, WARRIOR, 0, ZoneType.GRAVEYARD, 0);
        assertFalse(canActivate(e, 1, trap));
        use(e, 0, inHand(e, REBORN, 0), "activate", dead);
        for (int i = 0; i < 6 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) ok(e.submit(w.player(), new Action.Pass()));
        ok(e.submit(0, new Action.Select(List.of(0))));                   // position d'Attaque
        activateWhenPossible(e, 1, trap, List.of());                      // après la résolution de Monster Reborn
        assertEquals(ZoneType.MONSTER_ZONE, dead.zone());
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, dead.zone());
        assertEquals(ZoneType.GRAVEYARD, other.zone(), "tous les monstres, des deux côtés");
    }

    @Test
    void magicCylinderNegatesTheAttackAndReturnsItsAtk() {
        DuelEngine e = engine();
        CardInstance trap = setTrap(e, CYLINDER, 0, 0);
        CardInstance attacker = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)));
        activateWhenPossible(e, 0, trap, List.of(attacker.uid));
        drain(e);
        assertEquals(8000, lp(e, 0));
        assertEquals(6500, lp(e, 1));
        assertFalse(e.submit(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)).accepted(), "son attaque est utilisée");
        assertEquals(Phase.BATTLE, e.state().phase());
        advanceTo(e, 3, Phase.MAIN1);
    }

    @Test
    void maskOfWeaknessTargetsOnlyTheAttacker() {
        DuelEngine e = engine();
        CardInstance trap = setTrap(e, WEAKNESS, 0, 0);
        CardInstance attacker = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        assertFalse(canActivate(e, 0, trap));
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)));
        activateWhenPossible(e, 0, trap, List.of(attacker.uid));
        drain(e);
        assertEquals(8000 - 800, lp(e, 0));
        assertEquals(800, e.effectiveAtk(attacker), "jusqu'à la fin du tour");
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(1500, e.effectiveAtk(attacker));
    }

    @Test
    void darkDoorAllowsOneAttackerAndBogSpiritStopsNewMonsters() {
        DuelEngine e = engine();
        CardInstance door = faceUp(e, DARK_DOOR, 0, 0);
        CardInstance a = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance b = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 1);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT)));
        drain(e);
        assertFalse(e.submit(1, new Action.DeclareAttack(b.uid, Action.DeclareAttack.DIRECT)).accepted());
        advanceTo(e, 4, Phase.MAIN1);
        door.setFaceUp(false);
        faceUp(e, BOG, 0, 1);
        CardInstance fresh = inHand(e, WARRIOR, 1);
        ok(e.submit(1, new Action.NormalSummon(fresh.uid, List.of(), 3)));
        drain(e);
        toBattleStep(e, 4);
        assertFalse(e.submit(1, new Action.DeclareAttack(fresh.uid, Action.DeclareAttack.DIRECT)).accepted(), "Invoqué ce tour-ci");
        ok(e.submit(1, new Action.DeclareAttack(b.uid, Action.DeclareAttack.DIRECT)));
    }

    @Test
    void infiniteCardsRemovesTheHandLimit() {
        DuelEngine e = engine();
        faceUp(e, INFINITE, 1, 0);
        for (int i = 0; i < 5; i++) inHand(e, WARRIOR, 0);
        int hand = e.state().player(0).hand().size();
        advanceTo(e, 2, Phase.MAIN1);
        assertEquals(hand, e.state().player(0).hand().size());
    }

    @Test
    void royalCommandStopsFlipEffects() {
        DuelEngine e = engine();
        faceUp(e, ROYAL, 1, 0);
        CardInstance lady = faceDown(e, ASSAILANT, 0, 0);
        ok(e.submit(0, new Action.FlipSummon(lady.uid)));
        drain(e);
        assertEquals(8000, lp(e, 1));
        assertTrue(e.state().player(0).banished().isEmpty());
    }

    @Test
    void flipEffectsOfTheFireMonstersAndTornadoBird() {
        DuelEngine e = engine();
        CardInstance lady = faceDown(e, ASSAILANT, 0, 0);
        CardInstance sorcerer = faceDown(e, SORCERER, 0, 1);
        CardInstance bird = faceDown(e, TORNADO, 0, 2);
        int deck = e.state().player(0).deck().size(), hand = e.state().player(0).hand().size();
        ok(e.submit(0, new Action.FlipSummon(lady.uid)));
        drain(e);
        assertEquals(deck - 3, e.state().player(0).deck().size());
        assertEquals(7200, lp(e, 1));
        ok(e.submit(0, new Action.FlipSummon(sorcerer.uid)));
        drain(e);
        assertEquals(hand - 2, e.state().player(0).hand().size());
        assertEquals(6400, lp(e, 1));
        CardInstance one = setTrap(e, JAR, 1, 0);
        ok(e.submit(0, new Action.FlipSummon(bird.uid)));
        drain(e);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, one.zone(), "il faut 2 cartes");
        CardInstance bird2 = faceDown(e, TORNADO, 0, 3);
        CardInstance two = setTrap(e, JAR, 0, 0);
        ok(e.submit(0, new Action.FlipSummon(bird2.uid)));
        drain(e);
        assertEquals(ZoneType.HAND, one.zone());
        assertEquals(ZoneType.HAND, two.zone());
    }

    @Test
    void maskOfRestrictForbidsEveryTribute() {
        DuelEngine e = engine();
        CardInstance archer = put(e, ARCHER, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance fodder = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance big = inHand(e, BIG5, 0);
        CardInstance curse = inHand(e, CURSE, 0);
        inHand(e, BEAST, 0);
        assertTrue(canActivate(e, 0, archer));
        assertTrue(canActivate(e, 0, curse));
        CardInstance mask = faceUp(e, RESTRICT, 1, 0);
        assertFalse(canActivate(e, 0, archer), "coût de Sacrifice impayable");
        assertFalse(canActivate(e, 0, curse), "pas d'Invocation Rituelle");
        assertFalse(e.submit(0, new Action.NormalSummon(big.uid, List.of(fodder.uid), 2)).accepted());
        mask.setFaceUp(false);
        ok(e.submit(0, new Action.NormalSummon(big.uid, List.of(fodder.uid), 2)));
    }

    @Test
    void tributeEffectsAndFirePrincess() {
        DuelEngine e = engine();
        put(e, PRINCESS_FIRE, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance fairy = put(e, HYSTERIC, 0, ZoneType.MONSTER_ZONE, 1);
        put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 2);
        use(e, 0, fairy, "prayer");
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(2, q.min());
        ok(e.submit(0, new Action.Select(q.candidates().subList(1, 3))));
        drain(e);
        assertEquals(9000, lp(e, 0));
        assertEquals(7500, lp(e, 1), "Fire Princess : 500 à chaque gain de LP");
        CardInstance archer = put(e, ARCHER, 0, ZoneType.MONSTER_ZONE, 3);
        use(e, 0, archer, "arrows");
        drain(e);
        assertEquals(6300, lp(e, 1));
    }

    @Test
    void standbyLifeGainsDependOnPositionAndMarieNeedsTheGraveyard() {
        DuelEngine e = engine();
        put(e, BREEZE, 0, ZoneType.MONSTER_ZONE, 0).setPosition(BattlePosition.FACE_UP_DEFENSE);   // mauvaise position
        put(e, DANCING, 0, ZoneType.MONSTER_ZONE, 1).setPosition(BattlePosition.FACE_UP_DEFENSE);
        put(e, MERMAID, 0, ZoneType.MONSTER_ZONE, 2);
        faceDown(e, MERMAID, 0, 3);
        put(e, MARIE, 0, ZoneType.GRAVEYARD, 0);
        advanceTo(e, 2, Phase.MAIN1);
        assertEquals(8000, lp(e, 0), "pas pendant la Standby Phase adverse");
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(8000 + 1000 + 800 + 200, lp(e, 0));
    }

    @Test
    void unfriendlyAmazonCannotTributeItself() {
        DuelEngine e = engine();
        CardInstance amazon = put(e, AMAZON, 0, ZoneType.MONSTER_ZONE, 0);
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, amazon.zone(), "aucun autre monstre : détruite");
    }

    @Test
    void offeringsSkipsTheNextDrawPhaseAndJarDraws() {
        DuelEngine e = engine();
        CardInstance victim = put(e, WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance jar = setTrap(e, JAR, 0, 0);
        jar.setTurnPlaced(0);
        int hand = e.state().player(0).hand().size();
        if (canActivate(e, 0, jar)) play(e, 0, jar);
        assertEquals(hand + 1, e.state().player(0).hand().size());
        play(e, 0, inHand(e, OFFERINGS, 0), victim);
        assertEquals(ZoneType.GRAVEYARD, victim.zone());
        hand = e.state().player(0).hand().size();
        assertTrue(hand <= 6 || hand == 7);
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(Math.min(hand, 6), e.state().player(0).hand().size(), "pas de pioche");
    }

    @Test
    void banishedMonstersCountForRetributionAndMiracleDig() {
        DuelEngine e = engine();
        faceUp(e, RETRIBUTION, 0, 0);
        List<CardInstance> mine = new ArrayList<>();
        for (int i = 0; i < 4; i++) mine.add(e.state().createCard(WARRIOR, 0, ZoneType.BANISHED));
        for (CardInstance c : mine) c.setFaceUp(true);
        e.state().createCard(WARRIOR, 1, ZoneType.BANISHED).setFaceUp(true);
        e.state().createCard(WARRIOR, 1, ZoneType.BANISHED).setFaceUp(true);
        e.state().createCard(JAR, 1, ZoneType.BANISHED).setFaceUp(true);
        CardInstance dig = inHand(e, DIG, 0);
        assertFalse(canActivate(e, 0, dig), "4 monstres bannis seulement");
        e.state().createCard(WARRIOR, 0, ZoneType.BANISHED).setFaceUp(true);
        play(e, 0, dig, mine.get(0), mine.get(1), mine.get(2));
        assertEquals(2, e.state().player(0).banished().size());
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(8000 - 200, lp(e, 1), "2 monstres bannis de l'adversaire (le Piège ne compte pas)");
    }

    @Test
    void curseOfTheMaskedBeastRitualSummons() {
        DuelEngine e = engine();
        CardInstance beast = inHand(e, BEAST, 0);
        CardInstance a = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0), b = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 1);
        use(e, 0, inHand(e, CURSE, 0), "activate");
        for (int i = 0; i < 12; i++) {
            if (e.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (e.pendingDecision() instanceof PendingDecision.SelectCards q)
                ok(e.submit(0, new Action.Select(q.candidates().contains(a.uid) ? List.of(a.uid, b.uid) : q.candidates().subList(0, 1))));
            else break;
        }
        assertEquals(ZoneType.MONSTER_ZONE, beast.zone());
        assertEquals(ZoneType.GRAVEYARD, a.zone());
    }
}
