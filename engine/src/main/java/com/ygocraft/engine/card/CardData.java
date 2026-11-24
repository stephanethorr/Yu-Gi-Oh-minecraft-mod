package com.ygocraft.engine.card;

import java.util.Objects;

/**
 * Données immuables d'une carte (ce qui est imprimé). Partagées par toutes les instances.
 * {@code id} = passcode officiel à 8 chiffres (clé globale unique, aussi utilisée pour l'illustration).
 */
public record CardData(long id, String name, CardKind kind, MonsterData monster,
                       SpellType spellType, TrapType trapType, String text) {

    public CardData {
        Objects.requireNonNull(name);
        Objects.requireNonNull(kind);
        switch (kind) {
            case MONSTER -> Objects.requireNonNull(monster, "monster data");
            case SPELL -> Objects.requireNonNull(spellType, "spell type");
            case TRAP -> Objects.requireNonNull(trapType, "trap type");
        }
        text = text == null ? "" : text;
    }

    public static CardData monster(long id, String name, MonsterData m, String text) {
        return new CardData(id, name, CardKind.MONSTER, m, null, null, text);
    }

    public static CardData spell(long id, String name, SpellType type, String text) {
        return new CardData(id, name, CardKind.SPELL, null, type, null, text);
    }

    public static CardData trap(long id, String name, TrapType type, String text) {
        return new CardData(id, name, CardKind.TRAP, null, null, type, text);
    }

    public boolean isMonster() { return kind == CardKind.MONSTER; }
    public boolean isSpell() { return kind == CardKind.SPELL; }
    public boolean isTrap() { return kind == CardKind.TRAP; }
    public boolean isExtraDeck() { return isMonster() && monster.frame().isExtraDeck(); }
    public boolean isNormalMonster() { return isMonster() && monster.frame() == MonsterFrame.NORMAL; }

    /** Vitesse d'activation « de la carte elle-même » (Magie/Piège). */
    public SpellSpeed activationSpeed() {
        if (isTrap()) return trapType == TrapType.COUNTER ? SpellSpeed.THREE : SpellSpeed.TWO;
        if (isSpell()) return spellType == SpellType.QUICK_PLAY ? SpellSpeed.TWO : SpellSpeed.ONE;
        return SpellSpeed.ONE;
    }
}
