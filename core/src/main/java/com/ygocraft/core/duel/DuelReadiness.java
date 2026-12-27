package com.ygocraft.core.duel;

import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckEditor;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.deck.DeckValidator;
import com.ygocraft.core.profile.PlayerProfile;

import java.util.List;

/**
 * Décision unique « ce joueur peut-il dueller, et avec quel deck ? », appliquée PARTOUT avant un duel
 * (commande, défi au Duel Disk, Table de duel, entraînement contre le bot), au moment du défi ET au lancement :
 * banlist, déblocages, possession des cartes, tailles (via {@link DeckValidator}, règles des autres mods comprises).
 */
public final class DuelReadiness {
    private DuelReadiness() {}

    public enum Status {
        /** deck actif valide */
        READY,
        /** pas de deck actif : deck de prêt aléatoire (si le serveur l'autorise) */
        LOANER,
        /** pas de deck actif et decks de prêt interdits : en choisir un dans le Classeur */
        NO_ACTIVE_DECK,
        /** deck actif invalide : {@code problems} dit quoi corriger */
        INVALID
    }

    public record Result(Status status, Deck deck, List<DeckProblem> problems) {
        public boolean canDuel() { return status == Status.READY || status == Status.LOANER; }
    }

    public static Result check(PlayerProfile profile, DeckValidator validator, boolean allowLoaner) {
        if (profile == null) return new Result(allowLoaner ? Status.LOANER : Status.NO_ACTIVE_DECK, null, List.of());
        DeckEditor.DuelDeckChoice choice = DeckEditor.activeDeckForDuel(profile, validator);
        if (choice.valid()) return new Result(Status.READY, choice.deck(), List.of());
        if (choice.hasActiveDeck()) return new Result(Status.INVALID, choice.deck(), choice.problems());
        return new Result(allowLoaner ? Status.LOANER : Status.NO_ACTIVE_DECK, null, List.of());
    }

    /**
     * Ce que la liste des cartes interdites / limitées reproche au deck actif (cartes interdites, exemplaires en trop
     * pour une carte limitée ou semi-limitée). Non vide → le joueur est prévenu à la connexion et quand le serveur
     * change sa liste, et ne peut pas dueller tant que le deck n'est pas corrigé ({@link Status#INVALID}).
     */
    public static List<DeckProblem> banlistProblems(Result r) {
        if (r.status() != Status.INVALID) return List.of();
        return r.problems().stream().filter(p -> p.code() == DeckProblem.Code.FORBIDDEN || p.code() == DeckProblem.Code.TYPE_BANNED
                || p.code() == DeckProblem.Code.BANLIST_LIMIT_EXCEEDED).toList();
    }
}
