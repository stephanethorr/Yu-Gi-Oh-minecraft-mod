package com.ygocraft.engine.decision;

import java.util.List;

/**
 * Ce que le moteur attend maintenant. Le mod le traduit en écran/invite côté client
 * (ex. « Voulez-vous répondre ? [Choisir une carte] / [Passer] » + surbrillance de
 * {@link RespondWindow#activatable()}).
 */
public sealed interface PendingDecision {
    int player();

    /** État de jeu ouvert : le joueur du tour peut invoquer, activer, poser, changer de phase… */
    record OpenGameState(int player, List<ActivatableEffect> activatable) implements PendingDecision {}

    /**
     * Fenêtre de réponse : le joueur peut ajouter un maillon (vitesse suffisante) ou passer.
     * {@code trigger} décrit à quoi il répond (pour l'invite UI).
     */
    record RespondWindow(int player, String trigger, List<ActivatableEffect> activatable) implements PendingDecision {}

    /** Un effet déclencheur obligatoire/optionnel attend d'être placé sur la chaîne (ex. FLIP). */
    record PlaceTrigger(int player, ActivatableEffect trigger, boolean optional) implements PendingDecision {}

    record DuelOver(int player, int winner, String reason) implements PendingDecision {}

    /** End Phase : le joueur du tour a plus de 6 cartes en main et doit en défausser {@code count}. */
    record DiscardExcess(int player, int count, List<Integer> handUids) implements PendingDecision {
        public DiscardExcess { handUids = List.copyOf(handUids); }
    }

    /**
     * Un effet en cours de résolution demande au joueur de choisir entre {@code min} et {@code max} cartes parmi
     * {@code candidates} (uids). {@code shownIds[i]} = ID de la carte {@code candidates[i]} telle que le joueur la voit
     * (0 = carte cachée, montrée de dos). {@code promptKey} = clé de traduction de la question.
     */
    record SelectCards(int player, String promptKey, List<Integer> candidates, List<Long> shownIds, int min, int max,
                       List<String> optionKeys) implements PendingDecision {
        public SelectCards {
            candidates = List.copyOf(candidates);
            shownIds = List.copyOf(shownIds);
            optionKeys = optionKeys == null ? List.of() : List.copyOf(optionKeys);
        }

        public SelectCards(int player, String promptKey, List<Integer> candidates, List<Long> shownIds, int min, int max) {
            this(player, promptKey, candidates, shownIds, min, max, List.of());
        }

        /**
         * Choix d'OPTION (pas de cartes) : {@code candidates} = indices 0..n-1, {@code optionKeys[i]} = clé de
         * traduction du bouton i ; on répond par {@code Select(List.of(i))}.
         */
        public static SelectCards option(int player, String promptKey, List<String> optionKeys) {
            List<Integer> idx = new java.util.ArrayList<>();
            List<Long> none = new java.util.ArrayList<>();
            for (int i = 0; i < optionKeys.size(); i++) { idx.add(i); none.add(0L); }
            return new SelectCards(player, promptKey, idx, none, 1, 1, optionKeys);
        }

        public boolean isOption() { return !optionKeys.isEmpty(); }
    }

    /** Effet activable + ses cibles légales (pour pré-surligner les cibles dans l'UI). */
    record ActivatableEffect(int uid, String effectKey, int minTargets, int maxTargets,
                             List<Integer> targetCandidates) {}
}
