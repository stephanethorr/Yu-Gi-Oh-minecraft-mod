package com.ygocraft.engine;

import com.ygocraft.cards.lod.LodScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.engine.LonBatchATest.effect;
import static com.ygocraft.engine.LonBatchATest.toBattleStep;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.LonBatchATest.inHand;
import static com.ygocraft.engine.LonBatchATest.play;
import static com.ygocraft.engine.MrdBatchATest.put;
import static com.ygocraft.engine.TestCards.deckOf;
import static com.ygocraft.engine.TestCards.mapRepo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Règles du moteur ajoutées pour LOD (les cartes elles-mêmes sont testées avec les vraies données dans core). */
class LodEngineRulesTest {
    static final CardData HEART = CardData.spell(64801562L, "Heart of Clear Water", SpellType.EQUIP, "");
    static final CardData GUNFIRE = CardData.spell(55991637L, "Dragon's Gunfire", SpellType.NORMAL, "");
    static final CardData FISSURE = CardData.spell(66788016L, "Fissure", SpellType.NORMAL, "");
    static final CardData DRAGON = effect(1L, "Test Dragon", Attribute.FIRE, MonsterRace.DRAGON, 4, 1600, 1200);
    static final CardData WEAK = effect(2L, "Weak", Attribute.WATER, MonsterRace.AQUA, 2, 300, 200);
    static final CardData BIG = effect(3L, "Big", Attribute.DARK, MonsterRace.FIEND, 5, 2000, 1000);
    static final CardData SPRING = CardData.spell(94425169L, "Spring of Rebirth", SpellType.CONTINUOUS, "");
    static final CardData REFLECTOR = CardData.spell(61844784L, "Magic Reflector", SpellType.NORMAL, "");
    static final CardData MST = CardData.spell(5318639L, "Mystical Space Typhoon", SpellType.QUICK_PLAY, "");
    static final CardData STRUGGLE = CardData.spell(25345186L, "After the Struggle", SpellType.NORMAL, "");
    static final CardData REJUVENATION = CardData.spell(27770341L, "Super Rejuvenation", SpellType.QUICK_PLAY, "");
    static final CardData OCEAN = CardData.spell(295517L, "A Legendary Ocean", SpellType.FIELD, "");
    static final CardData CONVULSION = CardData.spell(62966332L, "Convulsion of Nature", SpellType.CONTINUOUS, "");
    static final CardData SEADRA = effect(4L, "Water 5", Attribute.WATER, MonsterRace.SEA_SERPENT, 5, 1600, 1300);
    static final CardData WARRIOR = effect(5L, "Test Warrior", Attribute.EARTH, MonsterRace.WARRIOR, 4, 1400, 1200);
    static final CardData BLUE = effect(6L, "Big Dragon", Attribute.LIGHT, MonsterRace.DRAGON, 8, 3000, 2500);
    static final CardData SIMOCHI = CardData.trap(40633297L, "Bad Reaction to Simochi", TrapType.CONTINUOUS, "");
    static final CardData RED_MEDICINE = CardData.spell(38199696L, "Red Medicine", SpellType.NORMAL, "");
    static final CardData READY = CardData.trap(31785398L, "Ready for Intercepting", TrapType.NORMAL, "");
    static final CardData SWORD = CardData.spell(61854111L, "Legendary Sword", SpellType.EQUIP, "");
    static final CardData FEINT = CardData.trap(68170903L, "A Feint Plan", TrapType.NORMAL, "");
    static final CardData MACHINE = CardData.trap(14318794L, "Life Absorbing Machine", TrapType.CONTINUOUS, "");
    static final CardData DEMOLITION = CardData.trap(76297408L, "Soul Demolition", TrapType.CONTINUOUS, "");
    static final CardData BLAST = CardData.trap(98239899L, "Blast with Chain", TrapType.NORMAL, "");
    static final CardData BOTTOMLESS = CardData.trap(29401950L, "Bottomless Trap Hole", TrapType.NORMAL, "");
    static final CardData NUTRIENT = CardData.trap(29389368L, "Nutrient Z", TrapType.NORMAL, "");
    static final CardData LAST_TURN = CardData.trap(28566710L, "Last Turn", TrapType.NORMAL, "");
    static final CardData SUSA = effect(40473581L, "Susa Soldier", Attribute.EARTH, MonsterRace.THUNDER, 4, 2000, 1600);
    static final CardData ASURA = effect(2134346L, "Asura Priest", Attribute.LIGHT, MonsterRace.FAIRY, 4, 1700, 1200);
    static final CardData PATRICIAN = effect(19153634L, "Patrician", Attribute.DARK, MonsterRace.ZOMBIE, 5, 2000, 1400);
    static final CardData REBORN = CardData.spell(83764718L, "Monster Reborn", SpellType.NORMAL, "");
    static final CardData YATA = effect(3078576L, "Yata-Garasu", Attribute.WIND, MonsterRace.FIEND, 2, 200, 100);
    static final CardData SPEAR = effect(31553716L, "Spear Dragon", Attribute.WIND, MonsterRace.DRAGON, 4, 1900, 0);
    static final CardData LESSER = effect(16475472L, "Lesser Fiend", Attribute.DARK, MonsterRace.FIEND, 5, 2100, 1000);
    static final CardData FREED = effect(49681811L, "Freed", Attribute.EARTH, MonsterRace.WARRIOR, 5, 2300, 1700);

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        com.ygocraft.cards.lob.LobScripts.registerAll(s);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(s);
        LodScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(HEART, GUNFIRE, FISSURE, DRAGON, WEAK, BIG, SPRING, REFLECTOR, MST, STRUGGLE,
                REJUVENATION, OCEAN, CONVULSION, SEADRA, WARRIOR, BLUE, SIMOCHI, RED_MEDICINE, READY, SWORD, FEINT, MACHINE,
                DEMOLITION, BLAST, BOTTOMLESS, NUTRIENT, LAST_TURN, REBORN, YATA, SUSA, ASURA, PATRICIAN, SPEAR, LESSER, FREED, TestCards.BEAVER_WARRIOR), s, DuelConfig.STANDARD, 5L);
        e.start(deckOf(TestCards.BEAVER_WARRIOR, 40), deckOf(TestCards.BEAVER_WARRIOR, 40), 0);
        return e;
    }

    /** CANNOT_BE_DESTROYED_BY_TARGETING_EFFECT : un effet qui CIBLE ne détruit pas, un effet qui ne cible pas, si. */
    @Test
    void notDestroyedByAnEffectThatTargetsIt() {
        DuelEngine e = engine();
        CardInstance weak = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 0);
        put(e, DRAGON, 0, ZoneType.MONSTER_ZONE, 0);
        play(e, 0, inHand(e, HEART, 0), weak);                     // Équipement donné au monstre adverse
        // le joueur 0 (tour 1) cible le monstre équipé avec Dragon's Gunfire : il survit
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(0, new com.ygocraft.engine.action.Action.Activate(
                inHand(e, GUNFIRE, 0).uid, "destroy", List.of(weak.uid))));
        com.ygocraft.engine.MrdBatchBTest.drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, weak.zone());
        // Fissure ne cible pas : détruit
        play(e, 0, inHand(e, FISSURE, 0));
        assertEquals(ZoneType.GRAVEYARD, weak.zone());
    }

    /** Compteur qui remplace une destruction par EFFET (Magic Reflector) : retiré à la place, une fois. */
    @Test
    void destructionShieldIsUsedUpOnce() {
        DuelEngine e = engine();
        CardInstance spring = inHand(e, SPRING, 0);
        play(e, 0, spring);
        play(e, 0, inHand(e, REFLECTOR, 0), spring);
        play(e, 0, inHand(e, MST, 0), spring);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, spring.zone());
        play(e, 0, inHand(e, MST, 0), spring);
        assertEquals(ZoneType.GRAVEYARD, spring.zone());
    }

    /** Effet différé à la fin de la Battle Phase + monstres passés par un calcul des dommages (After the Struggle). */
    @Test
    void battlersAreDestroyedAtTheEndOfTheBattlePhase() {
        DuelEngine e = engine();
        CardInstance big = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance idle = put(e, DRAGON, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance weak = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 0);
        advanceTo(e, 3, com.ygocraft.engine.phase.Phase.MAIN1);
        play(e, 0, inHand(e, STRUGGLE, 0));
        toBattleStep(e, 3);
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(0, new com.ygocraft.engine.action.Action.DeclareAttack(big.uid, weak.uid)));
        com.ygocraft.engine.MrdBatchBTest.drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, big.zone());
        advanceTo(e, 3, com.ygocraft.engine.phase.Phase.MAIN2);
        assertEquals(ZoneType.GRAVEYARD, big.zone());
        assertEquals(ZoneType.MONSTER_ZONE, idle.zone());
    }

    /** Sacrifices du tour notés avec leur Type, effet différé à l'End Phase (Super Rejuvenation). */
    @Test
    void tributedDragonsAreCountedAtTheEndPhase() {
        DuelEngine e = engine();
        CardInstance dragon = put(e, DRAGON, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance big = inHand(e, BIG, 0);
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(0, new com.ygocraft.engine.action.Action.NormalSummon(big.uid, List.of(dragon.uid))));
        com.ygocraft.engine.MrdBatchBTest.drain(e);
        play(e, 0, inHand(e, REJUVENATION, 0));
        int hand = e.state().player(0).hand().size();
        advanceTo(e, 2, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(hand + 1, e.state().player(0).hand().size());
    }

    /** LEVEL_MINUS_ONE : le Niveau baisse en main (moins de Sacrifices) ; vue envoyée au propriétaire seulement. */
    @Test
    void levelMinusOneChangesTributeCount() {
        DuelEngine e = engine();
        CardInstance seadra = inHand(e, SEADRA, 0);
        play(e, 0, inHand(e, OCEAN, 0));
        assertEquals(4, e.effectiveLevel(seadra));
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(0, new com.ygocraft.engine.action.Action.NormalSummon(seadra.uid, List.of())));
    }

    /** DECKS_TURNED_OVER : ordre des Decks inversé et carte du dessus visible, remis à l'endroit ensuite. */
    @Test
    void decksTurnedOverWhileTheCardIsFaceUp() {
        DuelEngine e = engine();
        CardInstance bottom = e.state().player(1).deck().getLast();
        CardInstance convulsion = inHand(e, CONVULSION, 0);
        play(e, 0, convulsion);
        assertEquals(bottom, e.state().player(1).deck().getFirst());
        assertEquals(bottom.data.id(), e.viewFor(0).cards().stream().filter(v -> v.uid() == bottom.uid).findFirst().orElseThrow().cardId());
        play(e, 0, inHand(e, MST, 0), convulsion);
        assertEquals(bottom, e.state().player(1).deck().getLast());
    }

    /** Piège Posé face verso lors d'un tour précédent. */
    static CardInstance setTrap(DuelEngine e, CardData d, int p, int seq) {
        CardInstance c = put(e, d, p, ZoneType.SPELL_TRAP_ZONE, seq);
        c.setFaceUp(false);
        return c;
    }

    /** REVERSE_RECOVERY : les gains de LP de l'adversaire deviennent des dommages, pas les vôtres. */
    @Test
    void reversedRecoveryOnlyForTheOpponent() {
        DuelEngine e = engine();
        play(e, 0, setTrap(e, SIMOCHI, 0, 0));
        play(e, 0, inHand(e, RED_MEDICINE, 0));
        assertEquals(8500, e.state().player(0).lifePoints());
        advanceTo(e, 2, com.ygocraft.engine.phase.Phase.MAIN1);
        play(e, 1, inHand(e, RED_MEDICINE, 1));
        assertEquals(7500, e.state().player(1).lifePoints());
    }

    /** Retourné face verso par un effet : modificateurs perdus, Équipement détruit par la règle ; Invocation Flip permise. */
    @Test
    void turnedFaceDownLosesWhatAppliedToIt() {
        DuelEngine e = engine();
        CardInstance w = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance sword = inHand(e, SWORD, 0);
        play(e, 0, sword, w);
        assertEquals(1700, e.effectiveAtk(w));
        play(e, 0, setTrap(e, READY, 0, 1), w);
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, w.position());
        assertEquals(ZoneType.GRAVEYARD, sword.zone());
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(0, new Action.FlipSummon(w.uid)));
        com.ygocraft.engine.MrdBatchBTest.drain(e);
        assertEquals(1400, e.effectiveAtk(w));
        assertEquals(1200, e.effectiveDef(w));
    }

    /** Restriction flottante « ce tour-ci » : ni attaque sur un monstre face verso, ni attaque directe ; finie au tour suivant. */
    @Test
    void floatingAttackTargetRestrictionLastsThisTurn() {
        DuelEngine e = engine();
        CardInstance blue = put(e, BLUE, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance hidden = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 0);
        hidden.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        advanceTo(e, 3, com.ygocraft.engine.phase.Phase.MAIN1);
        play(e, 0, setTrap(e, FEINT, 0, 0));
        toBattleStep(e, 3);
        assertFalse(e.submit(0, new Action.DeclareAttack(blue.uid, hidden.uid)).accepted());
        assertFalse(e.submit(0, new Action.DeclareAttack(blue.uid, Action.DeclareAttack.DIRECT)).accepted());
        CardInstance mine = put(e, WEAK, 0, ZoneType.MONSTER_ZONE, 1);
        mine.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance attacker = put(e, BIG, 1, ZoneType.MONSTER_ZONE, 1);
        toBattleStep(e, 4);
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(1, new Action.DeclareAttack(attacker.uid, mine.uid)));
    }

    /** LP payés pendant votre dernier tour (pas pendant celui de l'adversaire) ; Life Absorbing Machine en rend la moitié. */
    @Test
    void lifePointsPaidDuringYourLastTurnAreRemembered() {
        DuelEngine e = engine();
        play(e, 0, setTrap(e, MACHINE, 0, 0));
        CardInstance demolition = setTrap(e, DEMOLITION, 0, 1);
        play(e, 0, demolition);
        put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);                          // Démon
        for (int i = 0; i < 3; i++) { put(e, WEAK, 1, ZoneType.GRAVEYARD, -1); put(e, WEAK, 0, ZoneType.GRAVEYARD, -1); }
        com.ygocraft.engine.LonBatchATest.use(e, 0, demolition, "demolish");
        com.ygocraft.engine.MrdBatchBTest.drain(e);
        com.ygocraft.engine.LonBatchATest.use(e, 0, demolition, "demolish");
        com.ygocraft.engine.MrdBatchBTest.drain(e);
        assertEquals(7000, e.state().player(0).lifePoints());
        advanceTo(e, 3, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(7500, e.state().player(0).lifePoints(), "moitié de 1000");
    }

    /** Un Piège Normal qui s'est équipé reste sur le Terrain ; « détruit puis banni ». */
    @Test
    void selfEquippedTrapStaysAndDestroyThenBanish() {
        DuelEngine e = engine();
        CardInstance w = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance blast = setTrap(e, BLAST, 0, 0);
        play(e, 0, blast, w);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, blast.zone());
        assertEquals(1900, e.effectiveAtk(w));
        CardInstance hole = setTrap(e, BOTTOMLESS, 0, 1);
        advanceTo(e, 2, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance big = inHand(e, BLUE, 1);
        CardInstance tribute1 = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 0), tribute2 = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 1);
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(1, new Action.NormalSummon(big.uid, List.of(tribute1.uid, tribute2.uid))));
        assertTrue(e.activatable(0).stream().anyMatch(a -> a.uid() == hole.uid));
        play(e, 0, hole);
        assertEquals(ZoneType.BANISHED, big.zone());
    }

    /** Dommages de combat prévus avant le calcul (Nutrient Z : 4000 LP gagnés d'abord). */
    @Test
    void expectedBattleDamageBeforeCalculation() {
        DuelEngine e = engine();
        CardInstance z = setTrap(e, NUTRIENT, 0, 0);
        CardInstance blue = put(e, BLUE, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance wall = put(e, WEAK, 0, ZoneType.MONSTER_ZONE, 0);      // 300 ATK en attaque : 2700 dommages
        toBattleStep(e, 2);
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(1, new Action.DeclareAttack(blue.uid, wall.uid)));
        for (int i = 0; i < 10 && e.activatable(0).stream().noneMatch(a -> a.uid() == z.uid); i++)
            com.ygocraft.engine.MrdBatchATest.ok(e.submit(e.pendingDecision().player(), new Action.Pass()));
        assertEquals(com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION, e.state().damageTiming());
        play(e, 0, z);
        assertEquals(8000 + 4000 - 2700, e.state().player(0).lifePoints());
    }

    /**
     * Combat immédiat hors Battle Phase sans dommages (monstre face verso retourné), effet différé à la prochaine End
     * Phase, duel décidé par un effet : le tour s'arrête là.
     */
    @Test
    void immediateBattleThenDuelDecidedAtTheEndPhase() {
        DuelEngine e = engine();
        CardInstance last = setTrap(e, LAST_TURN, 0, 0);
        CardInstance wall = put(e, WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        wall.setPosition(BattlePosition.FACE_DOWN_DEFENSE);                 // DEF 1200 contre Beaver Warrior (1200 ATK)
        e.state().setLifePoints(0, 900);
        advanceTo(e, 2, com.ygocraft.engine.phase.Phase.MAIN1);
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(1, new Action.NormalSummon(inHand(e, WEAK, 1).uid, List.of())));
        play(e, 0, last);                                                   // drain : 1ers choix (le Guerrier, 1er monstre du Deck)
        assertTrue(wall.isFaceUp(), "retourné par l'attaque");
        assertEquals(ZoneType.MONSTER_ZONE, wall.zone(), "1200 contre 1200 en défense : pas détruit");
        assertEquals(900, e.state().player(0).lifePoints());
        assertTrue(e.state().player(0).hand().isEmpty() && e.state().player(1).hand().isEmpty());
        assertEquals(1, e.state().player(1).monsters().size(), "seulement le monstre venu du Deck");
        advanceTo(e, 2, com.ygocraft.engine.phase.Phase.MAIN2);
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(1, new Action.NextPhase()));
        assertTrue(e.state().isOver());
        assertEquals(2, e.state().winner(), "un monstre de chaque côté : match nul");
        assertEquals(2, e.state().turnNumber());
    }

    /** Spirit : jamais Invoqué Spécialement ; retour en main à l'End Phase du tour de son Invocation Normale. */
    @Test
    void spiritRules() {
        DuelEngine e = engine();
        CardInstance yata = inHand(e, YATA, 0);
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(0, new Action.NormalSummon(yata.uid, List.of())));
        com.ygocraft.engine.MrdBatchBTest.drain(e);
        advanceTo(e, 2, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(ZoneType.HAND, yata.zone());
        e.state().moveCard(yata, ZoneType.GRAVEYARD, 0, -1);
        advanceTo(e, 3, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance reborn = inHand(e, REBORN, 0);
        assertFalse(e.activatable(0).stream().anyMatch(a -> a.uid() == reborn.uid), "seule cible : un Spirit");
    }

    /** DEFENSE_AFTER_ATTACKING (fin du Damage Step) et BANISH_BATTLE_VICTIMS. */
    @Test
    void defenseAfterAttackingAndBanishedVictims() {
        DuelEngine e = engine();
        CardInstance spear = put(e, SPEAR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance lesser = put(e, LESSER, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance w1 = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 0), w2 = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 1);
        toBattleStep(e, 3);
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(0, new Action.DeclareAttack(spear.uid, w1.uid)));
        com.ygocraft.engine.MrdBatchBTest.drain(e);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, spear.position());
        assertEquals(ZoneType.GRAVEYARD, w1.zone());
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(0, new Action.DeclareAttack(lesser.uid, w2.uid)));
        com.ygocraft.engine.MrdBatchBTest.drain(e);
        assertEquals(ZoneType.BANISHED, w2.zone());
        assertEquals(BattlePosition.FACE_UP_ATTACK, lesser.position());
    }

    /** Avant la pioche normale : un effet peut la remplacer (Freed) ; sans lui, pioche normale. */
    @Test
    void normalDrawCanBeReplaced() {
        DuelEngine e = engine();
        put(e, FREED, 0, ZoneType.MONSTER_ZONE, 0);
        e.state().createCard(WARRIOR, 0, ZoneType.DECK);
        advanceTo(e, 2, com.ygocraft.engine.phase.Phase.MAIN1);
        int hand = e.state().player(0).hand().size(), deck = e.state().player(0).deck().size();
        advanceTo(e, 3, com.ygocraft.engine.phase.Phase.MAIN1);              // drain : le déclencheur optionnel est accepté
        assertEquals(hand + 1, e.state().player(0).hand().size());
        assertEquals(deck - 1, e.state().player(0).deck().size());
        assertTrue(e.state().player(0).hand().stream().anyMatch(c -> c.data == WARRIOR), "Guerrier ajouté au lieu de piocher");
    }

    /** HALVE_BATTLE_DAMAGE_DEALT et ATTACKS_ALL_MONSTERS (chaque monstre une fois, pas d'attaque directe ensuite). */
    @Test
    void halvedDamageAndAttackAll() {
        DuelEngine e = engine();
        CardInstance susa = put(e, SUSA, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance asura = put(e, ASURA, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance w1 = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 0), w2 = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 1);
        toBattleStep(e, 3);
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(0, new Action.DeclareAttack(susa.uid, w1.uid)));
        com.ygocraft.engine.MrdBatchBTest.drain(e);
        assertEquals(8000 - (2000 - 300) / 2, e.state().player(1).lifePoints());
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(0, new Action.DeclareAttack(asura.uid, w2.uid)));
        com.ygocraft.engine.MrdBatchBTest.drain(e);
        assertFalse(e.submit(0, new Action.DeclareAttack(asura.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    /** CHOOSES_OPPONENTS_ATTACK_TARGETS : le défenseur choisit la cible parmi les monstres attaquables. */
    @Test
    void defenderChoosesTheAttackTarget() {
        DuelEngine e = engine();
        CardInstance attacker = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        put(e, PATRICIAN, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance weak = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 1);
        toBattleStep(e, 3);
        com.ygocraft.engine.MrdBatchATest.ok(e.submit(0, new Action.DeclareAttack(attacker.uid, weak.uid)));
        var q = (com.ygocraft.engine.decision.PendingDecision.SelectCards) e.pendingDecision();
        assertEquals(1, q.player());
        assertEquals(2, q.candidates().size());
    }
}