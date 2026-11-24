package com.ygocraft.core.rules;

/** Règles de construction (configurables côté serveur). */
public record DeckRules(int minMain, int maxMain, int maxExtra, int maxSide, int maxCopies,
                        boolean requireUnlocked) {
    public static final DeckRules STANDARD = new DeckRules(40, 60, 15, 15, 3, true);
}
