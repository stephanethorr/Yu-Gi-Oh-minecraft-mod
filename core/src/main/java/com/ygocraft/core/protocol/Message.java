package com.ygocraft.core.protocol;

import com.ygocraft.core.deck.DeckEditor;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.profile.CollectionQuery;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.DuelView;

import java.util.List;
import java.util.Set;

/**
 * Tous les messages du canal {@code ygocraft:main}. Ajouter un message = ajouter un record ici,
 * un cas dans {@link ProtocolCodec} et incrémenter {@code protocol_version} (gradle.properties).
 */
public sealed interface Message {

    // ======================================================== client → serveur
    sealed interface C2S extends Message {}

    /** {@code expectedSeq} = dernier seq reçu ; protège contre les doubles clics et actions périmées. */
    record DuelActionMsg(String duelId, int expectedSeq, Action action) implements C2S {}

    /** Classeur : demande une page de la collection (recherche, filtres cumulables et tri). */
    record CollectionRequest(int page, CollectionQuery.Filter filter, int pageSize) implements C2S {
        public CollectionRequest { filter = filter == null ? CollectionQuery.Filter.ALL : filter; }
        public CollectionRequest(int page, CollectionQuery.Filter filter) { this(page, filter, CollectionQuery.PAGE_SIZE); }
    }

    /** {@code IMPORT} : {@code name} porte le code de partage ({@link com.ygocraft.core.deck.DeckCode}) ou un .ydk collé. */
    enum DeckOp { OPEN, CREATE, RENAME, DUPLICATE, DELETE, SET_ACTIVE, ADD_CARD, REMOVE_CARD, SET_COVER, IMPORT }

    /**
     * Gestionnaire de decks du Classeur. {@code deckId} = deck concerné (et deck affiché ensuite) ;
     * {@code name} pour CREATE/RENAME ; {@code cardId}/{@code section} pour ADD_CARD/REMOVE_CARD.
     * Le serveur répond toujours par un {@link DeckState}.
     */
    record DeckEdit(DeckOp op, String deckId, String name, long cardId, DeckEditor.Section section) implements C2S {
        public DeckEdit {
            deckId = deckId == null ? "" : deckId;
            name = name == null ? "" : name;
            section = section == null ? DeckEditor.Section.MAIN : section;
        }
    }

    // ======================================================== serveur → client
    sealed interface S2C extends Message {}

    /** Une carte de la collection et son nombre d'exemplaires. */
    record CollectionEntry(long cardId, int count) {}

    /**
     * Page de collection pour le Classeur. {@code open} = ouvrir l'écran (clic droit sur l'item),
     * sinon simple mise à jour de l'écran déjà ouvert.
     */
    record CollectionPage(boolean open, int page, int pageCount, int matching, int totalCards, int uniqueCards,
                          long wallet, CollectionQuery.Filter filter, Set<Attribute> availableAttributes,
                          Set<MonsterRace> availableRaces, Set<Integer> availableLevels,
                          List<CollectionEntry> entries, Set<String> availableSets, Set<String> availableRarities,
                          int surplusCards) implements S2C {
        public CollectionPage {
            surplusCards = Math.max(0, surplusCards);
            entries = List.copyOf(entries);
            availableSets = availableSets == null ? Set.of() : Set.copyOf(availableSets);
            availableRarities = availableRarities == null ? Set.of() : Set.copyOf(availableRarities);
            availableAttributes = Set.copyOf(availableAttributes);
            availableRaces = Set.copyOf(availableRaces);
            availableLevels = Set.copyOf(availableLevels);
        }

        public CollectionPage(boolean open, int page, int pageCount, int matching, int totalCards, int uniqueCards,
                              long wallet, CollectionQuery.Filter filter, Set<Attribute> availableAttributes,
                              Set<MonsterRace> availableRaces, Set<Integer> availableLevels, List<CollectionEntry> entries) {
            this(open, page, pageCount, matching, totalCards, uniqueCards, wallet, filter, availableAttributes, availableRaces,
                    availableLevels, entries, Set.of(), Set.of(), 0);
        }
    }

    /** Résultat d'une vente d'exemplaires en trop ({@code errorKey} vide si réussie). */
    record SurplusSold(int sold, long credited, String errorKey) implements S2C {
        public SurplusSold { errorKey = errorKey == null ? "" : errorKey; }
    }

    /** Résumé d'un deck pour la liste du Classeur ({@code valid} = utilisable en duel tel quel). */
    /** {@code coverCardId} = carte de couverture affichée (choisie, sinon une carte du deck ; 0 = deck vide). */
    record DeckSummary(String id, String name, int main, int extra, int side, boolean valid, long coverCardId) {
        public DeckSummary(String id, String name, int main, int extra, int side, boolean valid) { this(id, name, main, extra, side, valid, 0L); }
    }

    /**
     * Decks du joueur + contenu et problèmes ({@code DeckValidator}) du deck affiché. {@code selectedDeckId} vide
     * = aucun deck. {@code errorKey} = refus de la dernière opération (ou {@code null}).
     */
    record DeckState(List<DeckSummary> decks, String activeDeckId, String selectedDeckId, List<Long> main,
                     List<Long> extra, List<Long> side, List<DeckProblem> problems, String errorKey) implements S2C {
        public DeckState {
            decks = List.copyOf(decks);
            activeDeckId = activeDeckId == null ? "" : activeDeckId;
            selectedDeckId = selectedDeckId == null ? "" : selectedDeckId;
            main = List.copyOf(main);
            extra = List.copyOf(extra);
            side = List.copyOf(side);
            problems = List.copyOf(problems);
        }

        public java.util.Optional<DeckSummary> selected() {
            return decks.stream().filter(d -> d.id().equals(selectedDeckId)).findFirst();
        }
    }

    /**
     * Liste de cartes interdites / limitées appliquée par le serveur (vide si elle n'est pas appliquée) : envoyée à la
     * connexion, au rechargement de la config et à l'ouverture du Classeur, pour les icônes des cartes.
     */
    record BanlistState(com.ygocraft.core.rules.Banlist banlist) implements S2C {
        public BanlistState { if (banlist == null) banlist = com.ygocraft.core.rules.Banlist.NONE; }
    }

    // ------------------------------------------------------------------ boutique de boosters

    /** Ouvrir / rafraîchir la boutique. */
    record ShopRequest() implements C2S {}

    /**
     * Acheter et ouvrir {@code count} boosters d'un coup (le serveur vérifie catégorie, déblocage et solde pour TOUT le
     * lot). {@code count} = {@link #MAX} : autant que le solde le permet (au plus {@code BoosterShop.MAX_BULK}).
     */
    record BuyBooster(String boosterId, int count) implements C2S {
        public static final int MAX = 0;

        public BuyBooster(String boosterId) { this(boosterId, 1); }
    }

    /** Probabilité d'une rareté dans le slot « rare » du booster (en pour mille). */
    record RarityOdds(String rarity, int permille) {}

    /**
     * Un booster en vente : prix, image du paquet ({@code imageUrl}, https, vide = paquet dessiné par le client),
     * code de l'extension, carte de repli (la plus rare du pool), cartes par paquet, probabilités.
     */
    /** Booster en vente ; {@code locked} = extension pas encore débloquée (affiché grisé avec un cadenas, pas achetable) ; {@code special} = onglet « Spéciales ». */
    record ShopItem(String id, String name, long price, long coverCard, int cardsPerPack, List<RarityOdds> odds,
                    String imageUrl, String setCode, boolean locked, boolean special) {
        public ShopItem(String id, String name, long price, long coverCard, int cardsPerPack, List<RarityOdds> odds,
                        String imageUrl, String setCode) {
            this(id, name, price, coverCard, cardsPerPack, odds, imageUrl, setCode, false);
        }

        public ShopItem(String id, String name, long price, long coverCard, int cardsPerPack, List<RarityOdds> odds,
                        String imageUrl, String setCode, boolean locked) {
            this(id, name, price, coverCard, cardsPerPack, odds, imageUrl, setCode, locked, false);
        }

        public ShopItem {
            odds = List.copyOf(odds);
            imageUrl = imageUrl == null ? "" : imageUrl;
            setCode = setCode == null ? "" : setCode;
        }
    }

    /** Solde du joueur (affiché à côté de l'inventaire), envoyé à la connexion et à chaque changement. */
    record WalletState(long balance) implements S2C {}

    /** Pochette choisie par le joueur (identifiant de {@code Sleeves} ; validée par le serveur). */
    record SetSleeve(String sleeveId) implements C2S {}

    /** {@code /ygo config} : réglages modifiés ({"chemin": valeur}) ; opérateur et valeurs revérifiés par le serveur. */
    record ConfigSave(String version, String changes) implements C2S {}

    /**
     * {@code server.json} pour l'écran {@code /ygo config}. {@code sets} = "CODE|nom", {@code boosters} =
     * "id|catégorie|nom". {@code json} vide = seulement un message ({@code statusKey}).
     */
    record ConfigState(boolean open, String json, String version, java.util.List<String> sets, java.util.List<String> boosters,
                       String statusKey, String detail) implements S2C {}

    /**
     * Vendre des exemplaires en trop (au-delà de 3) contre 1 point chacun : {@code all} = tout le surplus de la
     * collection, sinon 1 exemplaire de {@code cardId} ({@code wholeCard} = tout le surplus de cette carte).
     */
    record SellSurplus(long cardId, boolean wholeCard, boolean all) implements C2S {}

    /** Pochettes des deux joueurs d'un duel (place 0, place 1), pour dessiner le dos de leurs cartes. */
    record DuelSleeves(String duelId, String sleeve0, String sleeve1) implements S2C {}

    /**
     * Hologrammes d'un duel pour les joueurs proches (voir {@code HologramScene}) : {@code monsters} = tous les monstres
     * du Terrain (vue spectateur : face verso = {@code cardId} 0), liste vide = duel fini. Renvoyé 2x/s.
     */
    record HologramState(String duelId, String sleeve0, String sleeve1, List<Holo> monsters, List<HoloAttack> attacks) implements S2C {}
    record Holo(int uid, long cardId, int camp, com.ygocraft.engine.state.BattlePosition position, double x, double y, double z,
                float yaw, float scale, int atk, int def) {}
    /** Le monstre {@code uid} attaque vers ce point. */
    record HoloAttack(int uid, double x, double y, double z) {}

    /** Défi au Duel Disk (touche « Défier ») : duel ou échange. */
    /** {@code TAG_DUEL} : invitation dans le salon d'un duel 2v2 au Duel Disk (docs/TAG_DUEL.md). */
    enum ChallengeKind { DUEL, TRADE, TAG_DUEL }

    /** Le joueur visé ({@code targetUuid}) est défié ; le serveur vérifie Duel Disks, portée et disponibilité. */
    record ChallengeRequest(String targetUuid, ChallengeKind kind) implements C2S {}

    /** Proposition reçue : ouvre un écran (pas un message de chat) avec [Accepter] / [Refuser]. */
    record ChallengeOffer(String fromName, ChallengeKind kind, int seconds) implements S2C {}

    /** Réponse à la proposition reçue du type {@code kind}. */
    record ChallengeAnswer(ChallengeKind kind, boolean accept) implements C2S {}

    /** Un joueur qui porte un Duel Disk (dans son inventaire) : UUID et couleur RGB du disque. */
    record DiskWearer(String playerUuid, int rgb) {}

    /** Liste complète des porteurs de Duel Disk (affichage au bras gauche), envoyée à chaque changement. */
    /** Duel Disk : un joueur à portée qui porte aussi un Duel Disk (liste proposée à celui qui lance le duel). */
    record DiskPlayer(String playerUuid, String name) {}

    /** Duel Disk utilisé dans le vide : la liste des joueurs à portée ({@code range} blocs) qui ont un Duel Disk. */
    record DiskPlayers(int range, List<DiskPlayer> players, List<DiskDuel> duels) implements S2C {
        public DiskPlayers { players = List.copyOf(players); duels = List.copyOf(duels); }
        public DiskPlayers(int range, List<DiskPlayer> players) { this(range, players, List.of()); }
    }

    /** Touche « Défier » sans viser personne : comme le Duel Disk utilisé dans le vide (réponse : {@link DiskPlayers}). */
    record DiskPlayersRequest() implements C2S {}

    /** Duel Disk : un duel en cours (1v1 ou 2v2) assez proche pour être regardé ; {@code names} = les deux camps. */
    record DiskDuel(String duelId, List<String> names, boolean tag, int turn) {
        public DiskDuel { names = List.copyOf(names); }
    }

    /** Duel Disk : regarder ce duel en spectateur (le serveur revérifie la portée et la disponibilité). */
    record SpectateRequest(String duelId) implements C2S {}

    /** Invitation au Duel Disk : 1 joueur en 1v1 (défi habituel), 3 joueurs en 2v2 (salon avec équipes et « Prêt »). */
    record DiskInvite(boolean tag, List<String> playerUuids) implements C2S {
        public DiskInvite { playerUuids = List.copyOf(playerUuids); }
    }

    /** Salon d'attente (Table de duel, Duel Disk) : action du joueur sur le salon où il se trouve. */
    enum LobbyOp { MODE, TEAM, READY, LEAVE }

    /** {@code MODE} : value 0 = 1v1, 1 = 2v2 ; {@code TEAM} : 0 ou 1 ; {@code READY} : 0 ou 1 ; {@code LEAVE} : ignorée. */
    record LobbyAction(LobbyOp op, int value) implements C2S {}

    /** Un participant du salon : {@code team} = 0, 1 ou -1 (pas encore choisie). */
    record LobbyMember(String name, int team, boolean ready) {}

    /**
     * État du salon, envoyé à chaque participant à chaque changement. {@code open = false} : le salon se ferme pour lui
     * ({@code reasonKey} = pourquoi, ou "" si le duel commence). {@code you} = son indice dans {@code members}.
     */
    record LobbyState(boolean open, boolean tag, List<LobbyMember> members, int you, String reasonKey) implements S2C {
        public LobbyState { members = List.copyOf(members); }
    }

    record DiskWearers(List<DiskWearer> wearers) implements S2C {
        public DiskWearers { wearers = List.copyOf(wearers); }
    }

    /** Demande l'aperçu du contenu d'un booster de la boutique. */
    record BoosterContentsRequest(String boosterId) implements C2S {}

    /** Une carte possible d'un booster : sa rareté dans ce paquet et le nombre d'exemplaires déjà possédés. */
    record ContentCard(long cardId, String rarity, int owned) {}

    /** Aperçu du contenu d'un booster (cartes débloquées du pool, de la plus rare à la plus commune). */
    record BoosterContents(String boosterId, List<ContentCard> cards) implements S2C {
        public BoosterContents { cards = List.copyOf(cards); }
    }

    /** État de la boutique ; {@code errorKey} non nul = achat refusé (solde insuffisant…). */
    record ShopState(boolean open, long wallet, List<ShopItem> items, String errorKey) implements S2C {
        public ShopState { items = List.copyOf(items); errorKey = errorKey == null ? "" : errorKey; }
    }

    record OpenedCard(long cardId, String rarity) {}

    /** Résultat d'un achat : les cartes tirées (déjà ajoutées à la collection), le nouveau solde et le nombre de paquets. */
    record BoosterOpened(String boosterId, long wallet, List<OpenedCard> cards, int packs) implements S2C {
        public BoosterOpened { cards = List.copyOf(cards); packs = Math.max(1, packs); }

        public BoosterOpened(String boosterId, long wallet, List<OpenedCard> cards) { this(boosterId, wallet, cards, 1); }
    }

    // ===================================================================== fichiers de cartes (datapacks)

    /** À la connexion : fichiers de cartes du serveur (identifiant + empreinte). Voir {@code core/sync/CardFileSync}. */
    record CardFilesOffer(List<com.ygocraft.core.sync.CardFileSync.FileRef> files) implements S2C {
        public CardFilesOffer { files = List.copyOf(files); }
    }

    /** Le client demande les fichiers qu'il n'a pas encore (ni dans le .jar ni dans son cache). */
    record CardFilesRequest(List<String> fileIds) implements C2S {
        public CardFilesRequest { fileIds = List.copyOf(fileIds); }
    }

    /** Morceau {@code index}/{@code count} d'un fichier de cartes compressé (gzip). */
    record CardFileChunk(String fileId, String sha256, int index, int count, byte[] data) implements S2C {}

    // ===================================================================== objets du Millénium
    enum MillenniumOp { REQUEST, CLAIM, SLOT_CLICK, TOGGLE_VISIBLE }

    /**
     * Inventaire : demande d'état (REQUEST), réclamer l'objet {@code index} débloqué (CLAIM), clic sur son emplacement
     * (SLOT_CLICK : équiper l'objet tenu au curseur, l'activer avec 1 Orichalque tenu, ou le reprendre),
     * afficher / masquer derrière le joueur.
     */
    record MillenniumAction(MillenniumOp op, int index) implements C2S {}

    /** Reste-t-il un duel guidé à réussir ? (bouton de l'inventaire). */
    record TutorialState(boolean pending) implements S2C {}

    /** Progression et emplacements du joueur (compteurs dans l'ordre de {@code Millennium.Stat}). */
    record MillenniumState(List<Long> stats, int claimed, int equipped, int hidden, int charged, int order) implements S2C {
        public MillenniumState { stats = List.copyOf(stats); }
    }

    /** Un joueur et les objets affichés derrière lui (un bit par objet). */
    record MillenniumWearer(String playerUuid, int shown) {}

    /** Objets du Millénium visibles derrière chaque joueur (pour le rendu). */
    record MillenniumWearers(List<MillenniumWearer> wearers) implements S2C {
        public MillenniumWearers { wearers = List.copyOf(wearers); }
    }

    // ===================================================================== images de secours
    /**
     * Le client n'a pas pu télécharger une image lui-même : il la demande au serveur (copie locale du serveur).
     * {@code packUrl} sert seulement pour une image de booster ; le serveur n'accepte que les URL de ses boosters.
     */
    record ImageRequest(int requestId, com.ygocraft.core.images.ImageMirror.Kind kind, long cardId, String packUrl) implements C2S {
        public ImageRequest { packUrl = packUrl == null ? "" : packUrl; }
    }

    /** Morceau {@code index}/{@code count} de l'image demandée ; {@code count == 0} : image indisponible. */
    record ImageChunk(int requestId, int index, int count, byte[] data) implements S2C {}

    // ===================================================================== échanges
    enum TradeOp { SET_CARD, SET_CURRENCY, READY, UNREADY, CONFIRM, CANCEL }

    /** Intention d'échange : fixer le nombre d'exemplaires offerts d'une carte / la monnaie offerte, prêt, confirmer, annuler. */
    record TradeAction(TradeOp op, long cardId, long amount) implements C2S {}

    /**
     * État d'un échange pour un joueur. {@code open=false} = l'échange est terminé ({@code messageKey} dit pourquoi).
     * {@code myStage}/{@code theirStage} : 0 = en édition, 1 = prêt, 2 = confirmé. {@code lockMs} = attente avant confirmation.
     */
    record TradeState(boolean open, String partnerName, long wallet, List<CollectionEntry> myCollection,
                      List<CollectionEntry> myOffer, long myCurrency, List<CollectionEntry> theirOffer, long theirCurrency,
                      int myStage, int theirStage, int lockMs, String messageKey) implements S2C {
        public TradeState {
            myCollection = List.copyOf(myCollection); myOffer = List.copyOf(myOffer); theirOffer = List.copyOf(theirOffer);
            messageKey = messageKey == null ? "" : messageKey;
        }
    }

    /** Ouvre l'écran de duel. {@code seat} = 0/1, ou -1 pour un spectateur. */
    /**
     * @param seatTags par place, clé de traduction affichée à côté du nom (niveau d'un bot : {@code ygocraft.bot.difficulty.…})
     *                 ou chaîne vide
     */
    /**
     * {@code memberNames} : en 2v2, les 4 Duellistes (camp 0 siège 0, camp 0 siège 1, camp 1 siège 0, camp 1 siège 1) ;
     * vide en 1v1. {@code playerNames} = un nom par camp (« A & B » en 2v2).
     */
    record DuelOpened(String duelId, int seat, List<String> playerNames, List<String> seatTags, List<String> memberNames) implements S2C {
        public DuelOpened {
            playerNames = List.copyOf(playerNames);
            seatTags = seatTags == null || seatTags.isEmpty() ? List.of("", "") : List.copyOf(seatTags);
            memberNames = memberNames == null ? List.of() : List.copyOf(memberNames);
        }

        public DuelOpened(String duelId, int seat, List<String> playerNames, List<String> seatTags) {
            this(duelId, seat, playerNames, seatTags, List.of());
        }

        public DuelOpened(String duelId, int seat, List<String> playerNames) { this(duelId, seat, playerNames, List.of()); }
    }

    /** Instantané filtré pour le destinataire + événements à animer depuis le précédent. */
    record DuelSnapshot(String duelId, int seq, DuelView view, List<DuelEvent> events) implements S2C {
        public DuelSnapshot { events = List.copyOf(events); }
    }

    enum PromptKind { OPEN, RESPOND, TRIGGER, WAIT, OVER, DISCARD, SELECT }

    /**
     * Ce que le destinataire doit faire. Pour {@link PromptKind#WAIT}, {@code activatable} est
     * toujours vide (on ne révèle pas les options de l'autre joueur).
     */
    record DuelPrompt(String duelId, int seq, PromptKind kind, int actingPlayer, String trigger,
                      boolean optional, List<ActivatableEffect> activatable, int deadlineSeconds) implements S2C {
        public DuelPrompt { activatable = List.copyOf(activatable); }
    }

    record ActionRejected(String duelId, int seq, String errorKey) implements S2C {}

    /** {@code winner} = 0/1, 2 = égalité, -1 = annulé. */
    record DuelClosed(String duelId, int winner, String reasonKey) implements S2C {}

    // ======================================================== carrière solo

    record CareerChallenge(int step) implements C2S {}

    /** {@code cleared} = paliers gagnés ; {@code playable} = paliers dont l'époque est arrivée sur ce serveur. */
    record CareerState(boolean open, int cleared, int playable) implements S2C {}
}
