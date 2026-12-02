package com.ygocraft.engine;

import com.ygocraft.cards.lod.LodScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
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

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        com.ygocraft.cards.lob.LobScripts.registerAll(s);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(s);
        LodScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(HEART, GUNFIRE, FISSURE, DRAGON, WEAK, BIG, SPRING, REFLECTOR, MST, STRUGGLE,
                REJUVENATION, OCEAN, CONVULSION, SEADRA, TestCards.BEAVER_WARRIOR), s, DuelConfig.STANDARD, 5L);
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
}
