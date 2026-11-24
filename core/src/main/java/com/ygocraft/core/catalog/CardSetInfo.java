package com.ygocraft.core.catalog;

import java.time.LocalDate;

/**
 * Métadonnées d'une extension.
 *
 * @param category "classic" (achetable en boutique standard), "special", "event"…
 */
public record CardSetInfo(String code, String name, LocalDate releaseDate, String category, int cardCount) {
    public static final String CLASSIC = "classic";

    public boolean isClassic() { return CLASSIC.equals(category); }
}
