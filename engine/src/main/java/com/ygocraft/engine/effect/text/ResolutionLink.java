package com.ygocraft.engine.effect.text;

import java.util.Locale;

/**
 * Liens entre actions d'une résolution (PSCT) :
 * <ul>
 *   <li>{@link #DEPENDENT} « and if you do » : B seulement si A a réussi ; simultanés.</li>
 *   <li>{@link #SEQUENTIAL} « then » : B après A, seulement si A a réussi ; pas simultanés
 *       (peut faire manquer le timing).</li>
 *   <li>{@link #INDEPENDENT} « also » : B a lieu même si A échoue ; simultanés.</li>
 *   <li>{@link #INDEPENDENT_AFTER} « also, after that » : B après A, même si A échoue.</li>
 * </ul>
 */
public enum ResolutionLink {
    FIRST, DEPENDENT, SEQUENTIAL, INDEPENDENT, INDEPENDENT_AFTER;

    public boolean requiresPreviousSuccess() { return this == DEPENDENT || this == SEQUENTIAL; }
    public boolean simultaneousWithPrevious() { return this == DEPENDENT || this == INDEPENDENT; }

    static ResolutionLink fromKeyword(String kw) {
        String k = kw.toLowerCase(Locale.ROOT).replace(",", "").strip();
        if (k.startsWith("and if you do")) return DEPENDENT;
        if (k.startsWith("also after that")) return INDEPENDENT_AFTER;
        if (k.startsWith("also")) return INDEPENDENT;
        if (k.startsWith("then")) return SEQUENTIAL;
        throw new IllegalArgumentException(kw);
    }
}
