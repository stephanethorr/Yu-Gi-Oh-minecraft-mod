package com.ygocraft.engine;

import java.util.List;

/** Deck validé (la validation des règles de construction est faite AVANT, dans {@code core}). */
public record DuelDeck(List<Long> main, List<Long> extra) {
    public DuelDeck {
        main = List.copyOf(main);
        extra = List.copyOf(extra);
    }
}
