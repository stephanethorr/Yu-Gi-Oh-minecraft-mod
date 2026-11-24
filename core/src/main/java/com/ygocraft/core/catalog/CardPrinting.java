package com.ygocraft.core.catalog;

/**
 * Une carte telle qu'imprimée dans une extension (« LOB-001 », rareté « ultra_rare »).
 * La rareté est un identifiant data-driven (défini dans {@code rarities/*.json}).
 */
public record CardPrinting(long cardId, String setCode, String setNumber, String rarity) {}
