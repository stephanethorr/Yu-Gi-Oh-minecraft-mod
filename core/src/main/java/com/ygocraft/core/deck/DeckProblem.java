package com.ygocraft.core.deck;

/**
 * Un problème précis et actionnable dans un deck. {@link Code#translationKey()} + arguments
 * permettent au client d'afficher par ex. « Main Deck : 38/40 cartes — ajoutez 2 cartes ».
 *
 * @param cardId   carte concernée, 0 si le problème porte sur le deck entier
 * @param expected valeur attendue (limite, minimum…)
 * @param actual   valeur constatée
 */
public record DeckProblem(Code code, long cardId, int expected, int actual) {

    public enum Code {
        UNKNOWN_CARD, MAIN_TOO_SMALL, MAIN_TOO_LARGE, EXTRA_TOO_LARGE, SIDE_TOO_LARGE,
        EXTRA_DECK_CARD_IN_MAIN, MAIN_DECK_CARD_IN_EXTRA, TOO_MANY_COPIES, FORBIDDEN,
        BANLIST_LIMIT_EXCEEDED, NOT_ENOUGH_OWNED, NOT_UNLOCKED, TYPE_BANNED;

        public String translationKey() { return "ygocraft.deck.problem." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** {@link Code#TYPE_BANNED} : clé du nom du type interdit ({@code expected} = son {@code MonsterFrame}). */
    public String typeKey() {
        return "ygocraft.frame." + com.ygocraft.engine.card.MonsterFrame.values()[expected].name().toLowerCase(java.util.Locale.ROOT);
    }

    public static DeckProblem deck(Code code, int expected, int actual) { return new DeckProblem(code, 0, expected, actual); }
    public static DeckProblem card(Code code, long cardId, int expected, int actual) { return new DeckProblem(code, cardId, expected, actual); }
}
