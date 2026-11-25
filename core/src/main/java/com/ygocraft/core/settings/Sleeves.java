package com.ygocraft.core.settings;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pochettes (dos des cartes) prédéfinies, identiques chez tous les joueurs : le dos de base, le dos de base décliné en
 * couleurs, et des dos unis de couleur. Seul l'identifiant circule sur le réseau ; une valeur inconnue devient
 * {@link #CLASSIC}.
 */
public final class Sleeves {
    private Sleeves() {}

    public enum Style { CLASSIC, CLASSIC_TINTED, PLAIN }

    /** @param rgb couleur de la teinte / du fond (sans alpha) ; 0 pour le dos de base */
    public record Sleeve(String id, Style style, int rgb) {}

    public static final String CLASSIC = "classic";

    /** Couleurs proposées (nom → RGB). */
    public static final Map<String, Integer> COLORS = new LinkedHashMap<>();
    static {
        COLORS.put("red", 0xC0392B);
        COLORS.put("blue", 0x2E5BBA);
        COLORS.put("green", 0x2E8B57);
        COLORS.put("purple", 0x7B3FB5);
        COLORS.put("gold", 0xD4A72C);
        COLORS.put("pink", 0xE0679A);
        COLORS.put("black", 0x2A2A2E);
        COLORS.put("white", 0xE8E8EC);
    }

    public static final List<Sleeve> ALL;
    static {
        List<Sleeve> all = new ArrayList<>();
        all.add(new Sleeve(CLASSIC, Style.CLASSIC, 0));
        COLORS.forEach((name, rgb) -> all.add(new Sleeve("classic_" + name, Style.CLASSIC_TINTED, rgb)));
        COLORS.forEach((name, rgb) -> all.add(new Sleeve("plain_" + name, Style.PLAIN, rgb)));
        ALL = List.copyOf(all);
    }

    public static boolean isValid(String id) { return ALL.stream().anyMatch(s -> s.id().equals(id)); }

    /** La pochette de cet identifiant (le dos de base si inconnu). */
    public static Sleeve of(String id) {
        for (Sleeve s : ALL) if (s.id().equals(id)) return s;
        return ALL.getFirst();
    }

    /** Identifiant valide (le dos de base si inconnu ou vide). */
    public static String clean(String id) { return isValid(id) ? id : CLASSIC; }
}
