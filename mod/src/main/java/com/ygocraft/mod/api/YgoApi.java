package com.ygocraft.mod.api;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterShop;
import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.engine.effect.CardScriptRegistry;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Point d'accès Java pour les autres mods (côté serveur). Implémenté par le mod au démarrage
 * du serveur ; {@link #get()} lève une exception avant le démarrage du serveur
 * (utilisable à partir de {@code SERVER_STARTED}).
 *
 * Règle : les autres mods ne modifient JAMAIS un {@link PlayerProfile} sans passer par
 * {@link #grantCards}/{@link #addCurrency} (qui gèrent verrou, événements et sauvegarde).
 */
public interface YgoApi {
    /** Version de l'API (incrémentée à chaque changement incompatible). */
    int API_VERSION = 2;

    static YgoApi get() { return Holder.instance(); }

    CardCatalog cards();

    CardScriptRegistry scripts();

    Optional<PlayerProfile> onlineProfile(UUID player);

    void grantCards(UUID player, long cardId, int count, String source);

    boolean addCurrency(UUID player, long delta, String reason);

    BoosterShop shop();

    // ------------------------------------------------------------------ version 2 (thread serveur)

    /** startingLp 0 = valeur de server.json ; firstPlayer 0, 1, ou -1 = tirage au sort ; tag = texte libre de l'add-on. */
    record DuelRequest(UUID player0, UUID player1, Deck deck0, Deck deck1, int startingLp, int firstPlayer,
                       boolean normalRewards, String tag) {}

    /** Réussi : duelId non null. Refusé : errorKey = clé de traduction, problems0 / problems1 = problèmes des decks. */
    record DuelStart(String duelId, String errorKey, List<DeckProblem> problems0, List<DeckProblem> problems1) {}

    /** 2v2 : 2 joueurs par équipe dans l'ordre de jeu, decks0.get(i) = deck de team0.get(i) ; reste comme {@link DuelRequest}. */
    record TagDuelRequest(List<UUID> team0, List<UUID> team1, List<Deck> decks0, List<Deck> decks1, int startingLp,
                          int firstTeam, boolean normalRewards, String tag) {}

    /** Réussi : duelId non null. Refusé : errorKey = clé de traduction, problems = joueurs dont le deck est invalide. */
    record TagDuelStart(String duelId, String errorKey, Map<UUID, List<DeckProblem>> problems) {}

    enum GrantResult { APPLIED, ALREADY_APPLIED, NOT_READY, REFUSED }

    /** Duel organisé entre deux joueurs connectés, avec ces decks (revérifiés), sans contrainte de distance. */
    DuelStart startDuel(DuelRequest request);

    /**
     * Comme {@link #startDuel(DuelRequest)} ; ignoreBanlist = true : la banlist du serveur (interdites, limitées,
     * semi-limitées et ban_rules) ne s'applique pas à ce duel. Tout le reste est revérifié.
     */
    DuelStart startDuel(DuelRequest request, boolean ignoreBanlist);

    /**
     * Comme {@link #startDuel(DuelRequest, boolean)}, en 2 contre 2 (LP par équipe). Le {@code winner} de
     * {@code DUEL_ENDED} est alors le premier joueur de l'équipe gagnante ({@code null} : nul ou annulé).
     */
    TagDuelStart startTagDuel(TagDuelRequest request, boolean ignoreBanlist);

    /**
     * {@code viewer} observe le duel (1v1 ou 2v2) que joue {@code duelist}, sans limite de distance ni de dimension,
     * mains cachées, jusqu'à la fin du duel ou la fermeture de l'écran (Échap). S'il observait déjà un duel à distance,
     * il change de duel ; un duel qu'il doit jouer interrompt l'observation.
     * @return {@code null} si l'observation commence, sinon clé de traduction
     */
    String spectate(ServerPlayer viewer, UUID duelist);

    /** Arrête le duel sans vainqueur ni récompense. false si ce duel n'existe pas ou est fini. */
    boolean cancelDuel(String duelId, String reason);

    /** true si le joueur joue (pas seulement spectateur), délai de reconnexion compris. */
    boolean isDueling(UUID player);

    /** Identifiant du duel qu'il joue. */
    Optional<String> duelOf(UUID player);

    /** Boosters que l'on peut donner maintenant (extension débloquée, non désactivé), Booster aléatoire compris. */
    List<BoosterDefinition> giveableBoosters();

    /** Met count boosters scellés dans l'inventaire (au sol à ses pieds si plein). false si hors ligne ou booster indisponible. */
    boolean giveSealedBooster(ServerPlayer player, String boosterId, int count);

    /**
     * Applique tout le don, ou rien, une seule fois par grantId. currency peut être négatif (le solde s'arrête à 0).
     * Les boosters sont remis en objets scellés dès que la sauvegarde est faite et que l'inventaire a de la place.
     */
    GrantResult grantOnce(UUID player, String grantId, long currency, Map<Long, Integer> cards,
                          Map<String, Integer> boosters, String source);

    /** Problèmes de ce deck pour ce joueur connecté (vide = valide). IllegalStateException s'il n'est pas connecté. */
    List<DeckProblem> validateDeck(UUID player, Deck deck);

    /** Comme {@link #validateDeck(UUID, Deck)}, avec le même choix que {@link #startDuel(DuelRequest, boolean)}. */
    List<DeckProblem> validateDeck(UUID player, Deck deck, boolean ignoreBanlist);

    /** Deck actif du joueur connecté ; vide s'il n'en a pas (jamais de deck de prêt). */
    Optional<Deck> activeDeck(UUID player);

    /**
     * Choisit le deck actif du joueur connecté (vide ou {@code null} : aucun deck actif, comme dans le Classeur).
     * Sauvegardé, et les écrans de decks du joueur sont mis à jour.
     * @return {@code null} si c'est fait, sinon clé de traduction ({@code ygocraft.api.error.player_offline},
     *         {@code ygocraft.api.error.deck_in_duel}, {@code ygocraft.deck.error.unknown})
     */
    String setActiveDeck(UUID player, String deckId);

    final class Holder {
        private static volatile YgoApi instance;
        private Holder() {}

        static YgoApi instance() {
            YgoApi i = instance;
            if (i == null) throw new IllegalStateException("YGOCraft API not ready (server not started)");
            return i;
        }

        /** Réservé à YGOCraft. */
        public static void set(YgoApi api) { instance = api; }
    }
}
