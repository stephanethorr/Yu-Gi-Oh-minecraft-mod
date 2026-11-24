package com.ygocraft.engine;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardRepository;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Cartes de test (vraies données LOB). */
final class TestCards {
    static final CardData BEAVER_WARRIOR = normal(32452818L, "Beaver Warrior", MonsterRace.BEAST_WARRIOR, 4, 1200, 1500);
    static final CardData GAIA = normal(6368038L, "Gaia The Fierce Knight", MonsterRace.WARRIOR, 7, 2300, 2100);
    static final CardData MYSTIC_HORSEMAN = normal(68516705L, "Mystic Horseman", MonsterRace.BEAST, 4, 1300, 1550);
    static final CardData MAN_EATER_BUG = new CardData(54652250L, "Man-Eater Bug", com.ygocraft.engine.card.CardKind.MONSTER,
            new MonsterData(MonsterFrame.EFFECT, Set.of(com.ygocraft.engine.card.MonsterAbility.FLIP), Attribute.EARTH,
                    MonsterRace.INSECT, 2, 450, 600), null, null, "FLIP: Target 1 monster on the field; destroy it.");
    static final CardData TRAP_HOLE = CardData.trap(4206964L, "Trap Hole", TrapType.NORMAL,
            "When your opponent Normal or Flip Summons 1 monster with 1000 or more ATK: Target that monster; destroy that target.");
    static final CardData HINOTAMA = CardData.spell(46130346L, "Hinotama", SpellType.NORMAL, "Inflict 500 damage to your opponent.");
    static final CardData SOGEN = CardData.spell(86318356L, "Sogen", SpellType.FIELD,
            "All Warrior and Beast-Warrior monsters on the field gain 200 ATK/DEF.");

    static final CardRepository REPO = mapRepo(BEAVER_WARRIOR, GAIA, MYSTIC_HORSEMAN, MAN_EATER_BUG, TRAP_HOLE, HINOTAMA, SOGEN);

    static CardData normal(long id, String name, MonsterRace race, int level, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, race, level, atk, def), "");
    }

    static CardRepository mapRepo(CardData... cards) {
        Map<Long, CardData> m = new java.util.HashMap<>();
        for (CardData c : cards) m.put(c.id(), c);
        return id -> Optional.ofNullable(m.get(id));
    }

    static DuelDeck deckOf(CardData card, int n) {
        return new DuelDeck(Collections.nCopies(n, card.id()), List.of());
    }

    private TestCards() {}
}
