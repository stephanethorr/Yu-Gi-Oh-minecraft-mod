package com.ygocraft.core.booster;

/**
 * Rareté data-driven ({@code rarities/*.json}).
 *
 * @param pullAs     rareté de slot dans laquelle cette rareté est tirée (ex. "short_print" → "common"),
 *                   {@code null} = elle-même
 * @param cardWeight poids relatif d'une carte de cette rareté dans son slot (short print = 0.5)
 * @param sortOrder  ordre d'affichage / de repli (0 = la plus commune)
 */
public record RarityDefinition(String id, String pullAs, double cardWeight, int sortOrder, String color) {
    public String slotRarity() { return pullAs == null ? id : pullAs; }
}
