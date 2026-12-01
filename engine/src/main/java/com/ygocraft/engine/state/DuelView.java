package com.ygocraft.engine.state;

import java.util.List;

/**
 * Vue filtrée d'un duel pour un observateur. {@code viewer} = 0/1 pour un duelliste,
 * {@link #SPECTATOR} pour un spectateur (ne voit jamais les mains ni les cartes face verso).
 * {@code markers} = informations publiques affichées sur les cartes du Terrain (tours restants, compteurs…).
 */
public record DuelView(int viewer, int turnNumber, int turnPlayer, String phase,
                       List<Integer> lifePoints, List<Integer> handSizes, List<Integer> deckSizes,
                       List<Integer> extraSizes, List<CardView> cards, List<String> chain, List<Marker> markers) {
    public static final int SPECTATOR = -1;

    public DuelView {
        markers = markers == null ? List.of() : List.copyOf(markers);
    }

    public DuelView(int viewer, int turnNumber, int turnPlayer, String phase, List<Integer> lifePoints, List<Integer> handSizes,
                    List<Integer> deckSizes, List<Integer> extraSizes, List<CardView> cards, List<String> chain) {
        this(viewer, turnNumber, turnPlayer, phase, lifePoints, handSizes, deckSizes, extraSizes, cards, chain, List.of());
    }

    /**
     * Information publique attachée à une carte : {@code key} = type (clé de traduction {@code ygocraft.ui.marker.<key>}),
     * {@code value} = nombre affiché (tours restants, n° de tour, compteur).
     */
    /** Zones Monstre bloquées par une carte : bits 0-4 = joueur 0, bits 5-9 = joueur 1 (valeur du marqueur). */
    public static final String BLOCKED_ZONES = "blocked_zones";

    public record Marker(int uid, String key, int value) {
        /** Swords of Revealing Light… : tours adverses restants avant le Cimetière. */
        public static final String TURNS_LEFT = "turns_left";
        /** Electric Lizard… : ne peut pas attaquer jusqu'au tour {@code value} inclus. */
        public static final String NO_ATTACK_UNTIL = "no_attack_until";
        /** Steel Scorpion… : détruit à la fin du tour {@code value}. */
        public static final String DESTROYED_ON = "destroyed_on";
        /** Battle Phase : ce monstre peut attaquer directement MAINTENANT alors que l'adversaire contrôle des monstres. */
        public static final String DIRECT_ATTACK = "direct_attack";
    }

    /** Marqueurs d'une carte (vide si aucun). */
    public List<Marker> markersOf(int uid) {
        return markers.stream().filter(m -> m.uid() == uid).toList();
    }
}
