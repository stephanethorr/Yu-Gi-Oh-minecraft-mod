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

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        com.ygocraft.cards.lob.LobScripts.registerAll(s);
        LodScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(HEART, GUNFIRE, FISSURE, DRAGON, WEAK, TestCards.BEAVER_WARRIOR), s, DuelConfig.STANDARD, 5L);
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
}
