package com.ygocraft.core.booster;

import java.util.Locale;

/**
 * Palier de l'effet d'ouverture d'une carte (son distinct, effet visuel) : seules les raretés les plus hautes en
 * ont un — les communes, Short Prints et Rares s'ouvrent sans bruit. Raretés inconnues (datapacks) rangées d'après
 * leur nom (« …secret… », « …ultimate… », « …ghost… », « …starlight… » → SECRET ; « …ultra… » → ULTRA ; « …super… »
 * → SUPER). Pur, testable sans Minecraft.
 */
public enum RevealTier {
    /** pas d'effet */
    NONE,
    /** Super Rare : un tintement */
    SUPER,
    /** Ultra Rare : son de niveau gagné + éclair et rayons */
    ULTRA,
    /** Secret Rare (et plus) : fanfare + éclair, rayons et étincelles */
    SECRET;

    public static RevealTier of(String rarity) {
        String r = rarity == null ? "" : rarity.toLowerCase(Locale.ROOT);
        if (r.contains("short_print") || r.equals("common") || r.equals("rare")) return NONE;
        if (r.contains("secret") || r.contains("ultimate") || r.contains("ghost") || r.contains("starlight")
                || r.contains("prismatic") || r.contains("quarter_century")) return SECRET;
        if (r.contains("ultra")) return ULTRA;
        if (r.contains("super")) return SUPER;
        return NONE;
    }

    /** Effet visuel « très rare » (éclair, rayons) : Ultra Rare et au-dessus. */
    public boolean veryRare() { return this == ULTRA || this == SECRET; }
}
