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

    /** Effet activable + ses cibles légales (pour pré-surligner les cibles dans l'UI). */
    record ActivatableEffect(int uid, String effectKey, int minTargets, int maxTargets,
                             List<Integer> targetCandidates) {}
}
