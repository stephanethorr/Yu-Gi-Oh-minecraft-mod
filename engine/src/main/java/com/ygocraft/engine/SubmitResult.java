package com.ygocraft.engine;

import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;

import java.util.List;

/**
 * Résultat d'une action soumise. {@code errorKey} est une clé de traduction
 * (ex. "ygocraft.duel.error.not_your_priority") pour afficher un message clair au joueur.
 */
public record SubmitResult(boolean accepted, String errorKey, List<DuelEvent> events, PendingDecision next) {
    public static SubmitResult rejected(String errorKey, PendingDecision current) {
        return new SubmitResult(false, errorKey, List.of(), current);
    }
}
