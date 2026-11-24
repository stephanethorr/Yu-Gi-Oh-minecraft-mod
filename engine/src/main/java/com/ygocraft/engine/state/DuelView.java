package com.ygocraft.engine.state;

import java.util.List;

/**
 * Vue filtrée d'un duel pour un observateur. {@code viewer} = 0/1 pour un duelliste,
 * {@link #SPECTATOR} pour un spectateur (ne voit jamais les mains ni les cartes face verso).
 */
public record DuelView(int viewer, int turnNumber, int turnPlayer, String phase,
                       List<Integer> lifePoints, List<Integer> handSizes, List<Integer> deckSizes,
                       List<Integer> extraSizes, List<CardView> cards, List<String> chain) {
    public static final int SPECTATOR = -1;
}
