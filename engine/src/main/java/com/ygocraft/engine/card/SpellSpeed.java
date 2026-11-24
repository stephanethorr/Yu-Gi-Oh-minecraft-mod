package com.ygocraft.engine.card;

/**
 * Vitesse de sort. Règle : pour ajouter un maillon à une chaîne dont le dernier maillon a la
 * vitesse N, il faut une vitesse >= max(2, N). La vitesse 1 ne peut jamais répondre.
 */
public enum SpellSpeed {
    ONE(1), TWO(2), THREE(3);

    public final int value;

    SpellSpeed(int value) { this.value = value; }

    /** @param chainTop vitesse du dernier maillon, ou {@code null} si la chaîne est vide. */
    public boolean canBeChainedTo(SpellSpeed chainTop) {
        if (chainTop == null) return true;
        return value >= Math.max(2, chainTop.value);
    }
}
