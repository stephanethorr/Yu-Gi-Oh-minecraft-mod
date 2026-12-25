package com.ygocraft.engine.state;

import java.util.List;

/**
 * Vue filtrée d'un duel pour un observateur. {@code viewer} = 0/1 pour un duelliste,
 * {@link #SPECTATOR} pour un spectateur (ne voit jamais les mains ni les cartes face verso).
 * {@code markers} = informations publiques affichées sur les cartes du Terrain (tours restants, compteurs…).
 */
public record DuelView(int viewer, int turnNumber, int turnPlayer, String phase,
                       List<Integer> lifePoints, List<Integer> handSizes, List<Integer> deckSizes,
                       List<Integer> extraSizes, List<CardView> cards, List<String> chain, List<Marker> markers,
                       List<Integer> activeSeats, List<Integer> partnerHandSizes) {
    public static final int SPECTATOR = -1;

    public DuelView {
        markers = markers == null ? List.of() : List.copyOf(markers);
        activeSeats = activeSeats == null ? List.of() : List.copyOf(activeSeats);
        partnerHandSizes = partnerHandSizes == null ? List.of() : List.copyOf(partnerHandSizes);
    }

    /** 1v1 : pas de sièges. */
    public DuelView(int viewer, int turnNumber, int turnPlayer, String phase, List<Integer> lifePoints, List<Integer> handSizes,
                    List<Integer> deckSizes, List<Integer> extraSizes, List<CardView> cards, List<String> chain, List<Marker> markers) {
        this(viewer, turnNumber, turnPlayer, phase, lifePoints, handSizes, deckSizes, extraSizes, cards, chain, markers, List.of(), List.of());
    }

    /** 2v2 (docs/TAG_DUEL.md) : siège actif de chaque camp ({@code activeSeats} vide en 1v1). */
    public boolean isTag() { return activeSeats.size() == 2; }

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
        /** Battle Phase : ce monstre en Défense peut attaquer MAINTENANT un monstre adverse (Total Defense Shogun). */
        public static final String ATTACKS_IN_DEFENSE = "attacks_in_defense";
        /** Main du joueur : ce monstre peut être Invoqué Normalement sans Sacrifice ce tour (Ancient Gear Factory). */
        /** Gemini Invoqué Normalement une 2e fois : ses effets sont actifs. */
        public static final String MATERIALS = "materials";
        /** Monstre Xyz : nombre de Matériels attachés (ci-dessus) ; Gemini : voir ci-dessous. */
        public static final String GEMINI_ACTIVE = "gemini_active";
        public static final String NO_TRIBUTE = "no_tribute";
        /** Carte de la main : Invocation / Pose par Sacrifice avec 1 Sacrifice de moins (Simorgh, Geartown). */
        public static final String ONE_FEWER_TRIBUTE = "one_fewer_tribute";
        /** Main du joueur : sa procédure d'Invocation Spéciale ne prend aucun matériel (Dark Armed Dragon). */
        public static final String NO_MATERIAL = "no_material";
        /**
         * Carte de la main (ou du Cimetière) qui a sa propre Invocation Spéciale : bouton à l'écran. Valeur : ce que le joueur
         * choisit avant d'envoyer la demande ({@link #PICK_NONE} : rien, le serveur vérifie et demande lui-même).
         */
        public static final String PROCEDURE = "procedure";
        public static final int PICK_NONE = 0, PICK_OWN_MONSTERS = 1, PICK_OPPONENT_MONSTERS = 2, PICK_ANY_MONSTERS = 3;
        /** Final Countdown (carte face recto, au Cimetière en général) : son joueur gagne à la fin du tour {@code value}. */
        public static final String WIN_AT_END_OF = "win_at_end_of";
        /** Soul Exchange : l'adversaire de son contrôleur doit Sacrifier ce monstre s'il Sacrifie ce tour. */
        public static final String BORROWED_TRIBUTE = "borrowed_tribute";
        /** Synchro Material : ce monstre adverse peut servir de Matériel Synchro ce tour. */
        public static final String BORROWED_MATERIAL = "borrowed_material";
    }

    /** Marqueurs d'une carte (vide si aucun). */
    public List<Marker> markersOf(int uid) {
        return markers.stream().filter(m -> m.uid() == uid).toList();
    }
}
