package com.ygocraft.mod.client.duel;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.Message.ActionRejected;
import com.ygocraft.core.protocol.Message.DuelClosed;
import com.ygocraft.core.protocol.Message.DuelOpened;
import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.protocol.Message.DuelSnapshot;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelView;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * État du duel côté client = dernier instantané reçu (jamais calculé localement).
 * Les événements sont mis en file pour les animations ; l'affichage se base toujours
 * sur {@link #view()}, donc une animation sautée ne désynchronise rien.
 * Thread : client (render/main) uniquement.
 */
public final class ClientDuelState {
    private String duelId;
    private int seat = DuelView.SPECTATOR;
    private List<String> playerNames = List.of();
    private List<String> memberNames = List.of();                // 2v2 : les 4 Duellistes
    private List<CardView> partnerHand = List.of();               // 2v2 : main du partenaire non actif (lecture seule)
    private List<String> seatTags = List.of("", "");
    private int seq = -1;
    private DuelView view;
    private DuelPrompt prompt;
    private final Map<Integer, CardView> byUid = new HashMap<>();
    private final Deque<DuelEvent> pendingAnimations = new ArrayDeque<>();
    private final Deque<DuelEvent> eventLog = new ArrayDeque<>();      // historique borné (tests, futur journal de duel)
    private final com.ygocraft.core.duel.DuelLog log = new com.ygocraft.core.duel.DuelLog();
    private String lastErrorKey;
    private DuelClosed closed;

    /** @return true si l'écran doit se redessiner. */
    public boolean apply(Message.S2C msg) {
        switch (msg) {
            case DuelOpened o -> {
                duelId = o.duelId();
                seat = o.seat();
                playerNames = o.playerNames();
                memberNames = o.memberNames();
                partnerHand = List.of();
                seatTags = o.seatTags();
                seq = -1;
                view = null;
                prompt = null;
                closed = null;
                byUid.clear();
                pendingAnimations.clear();
                log.clear();
                return true;
            }
            case DuelSnapshot s -> {
                if (!s.duelId().equals(duelId) || s.seq() < seq) return false;   // message périmé
                seq = s.seq();
                // 2v2 : la main du partenaire est montrée à part, jamais mêlée à celle du joueur actif
                List<CardView> partner = s.view().cards().stream().filter(c -> c.sequence() == CardView.PARTNER_HAND).toList();
                partnerHand = partner;
                view = partner.isEmpty() ? s.view() : withoutPartnerHand(s.view());
                byUid.clear();
                for (CardView c : view.cards()) byUid.put(c.uid(), c);
                for (CardView c : partnerHand) byUid.put(c.uid(), c);         // détail au survol quand on regarde sa main
                pendingAnimations.addAll(s.events());
                log.add(s.events(), view.cards());
                for (DuelEvent ev : s.events()) { eventLog.addLast(ev); if (eventLog.size() > 256) eventLog.removeFirst(); }
                return true;
            }
            case DuelPrompt p -> {
                if (!p.duelId().equals(duelId) || p.seq() < seq) return false;
                prompt = p;
                lastErrorKey = null;
                return true;
            }
            case ActionRejected r -> {
                if (!r.duelId().equals(duelId)) return false;
                lastErrorKey = r.errorKey();
                return true;
            }
            case Message.CollectionPage page -> { return false; }   // géré par l'écran du Classeur
            case Message.DeckState deckState -> { return false; }   // onglet Decks du Classeur
            case Message.ShopState shop -> { return false; }         // écran de la boutique
            case Message.BoosterOpened opened -> { return false; }
            case Message.BoosterContents contents -> { return false; }      // aperçu du contenu (boutique)
            case Message.DiskWearers wearers -> { return false; }           // Duel Disks portés au bras
            case Message.ChallengeOffer offer -> { return false; }          // proposition de duel / d'échange (écran)
            case Message.DuelSleeves sl -> { sleeves = new String[]{sl.sleeve0(), sl.sleeve1()}; return false; }   // dos des cartes
            case Message.WalletState ws -> { return false; }                // solde (WalletHud)
            case Message.SurplusSold s -> { return false; }                 // vente du surplus (Classeur)
            case Message.TradeState trade -> { return false; }       // écran d'échange
            case Message.LobbyState lobby -> { return false; }       // salon d'attente (LobbyScreen)
            case Message.DiskPlayers players -> { return false; }    // liste du Duel Disk (DiskScreen)
            case Message.BanlistState banlist -> { return false; }   // icônes de la liste (ClientBanlist)
            case Message.ConfigState c -> { return false; }         // /ygo config (ConfigScreen)
            case Message.CardFilesOffer o -> { return false; }       // données de cartes (CardSyncClient)
            case Message.CardFileChunk c -> { return false; }
            case Message.HologramState h -> { return false; }       // monstres dans le monde (HologramRenderer)
            case Message.ImageChunk c -> { return false; }           // image de secours (ServerImageFallback)
            case Message.MillenniumState m -> { return false; }      // objets du Millénium (ClientMillennium)
            case Message.MillenniumWearers m -> { return false; }
            case Message.CareerState c -> { return false; }           // carrière solo (CareerScreen)
            case Message.TutorialState t -> { return false; }            // bouton de l'inventaire
            case DuelClosed c -> {
                if (!c.duelId().equals(duelId)) return false;
                closed = c;
                return true;
            }
        }
    }

    public String duelId() { return duelId; }
    public int seat() { return seat; }
    public boolean isSpectator() { return seat < 0; }

    /** Revoir un duel (lecture seule) : le serveur ouvre l'écran avec la place {@code -2 - camp}. */
    public boolean isReplay() { return seat <= -2; }
    public List<String> playerNames() { return playerNames; }

    /** 2v2 : les 4 noms (camp 0 siège 0, camp 0 siège 1, camp 1 siège 0, camp 1 siège 1) ; vide en 1v1. */
    public List<String> memberNames() { return memberNames; }

    /** 2v2 : cartes de la main du partenaire non actif (votre équipe seulement). */
    public List<CardView> partnerHand() { return partnerHand; }

    /**
     * Nom affiché pour un camp : en 2v2, le Duelliste actif puis son partenaire (« B & A ») ; sinon le nom du camp.
     */
    public String campLabel(int camp) {
        if (memberNames.size() != 4 || view == null || !view.isTag()) return camp >= 0 && camp < playerNames.size() ? playerNames.get(camp) : "";
        int active = view.activeSeats().get(camp);
        return memberNames.get(camp * 2 + active) + " & " + memberNames.get(camp * 2 + 1 - active);
    }

    private static com.ygocraft.engine.state.DuelView withoutPartnerHand(com.ygocraft.engine.state.DuelView v) {
        return new com.ygocraft.engine.state.DuelView(v.viewer(), v.turnNumber(), v.turnPlayer(), v.phase(), v.lifePoints(),
                v.handSizes(), v.deckSizes(), v.extraSizes(),
                v.cards().stream().filter(c -> c.sequence() != CardView.PARTNER_HAND).toList(), v.chain(), v.markers(),
                v.activeSeats(), v.partnerHandSizes());
    }
    /** Étiquette (clé de traduction, ex. niveau du bot) de chaque place, ou chaîne vide. */
    public List<String> seatTags() { return seatTags; }

    private volatile String[] sleeves = {com.ygocraft.core.settings.Sleeves.CLASSIC, com.ygocraft.core.settings.Sleeves.CLASSIC};

    /** Pochette (dos des cartes) du joueur à cette place (0 ou 1) ; dos de base si inconnue. */
    public String sleeveOf(int seat) { return seat == 0 || seat == 1 ? sleeves[seat] : com.ygocraft.core.settings.Sleeves.CLASSIC; }
    public int seq() { return seq; }
    public DuelView view() { return view; }
    public DuelPrompt prompt() { return prompt; }
    public CardView card(int uid) { return byUid.get(uid); }
    public String lastErrorKey() { return lastErrorKey; }
    public DuelClosed closed() { return closed; }

    /** Historique affiché à côté du terrain. */
    public List<com.ygocraft.core.duel.DuelLog.Entry> history() { return log.entries(); }

    /** Derniers événements reçus (les 256 plus récents), sans les consommer. */
    public List<DuelEvent> eventLog() { return List.copyOf(eventLog); }

    /** Prochain événement à animer, ou null. */
    public DuelEvent pollAnimation() { return pendingAnimations.poll(); }

    /** Joueur affiché en bas de l'écran (soi-même, ou le joueur 0 pour un spectateur). */
    public int bottomPlayer() { return isReplay() ? -2 - seat : isSpectator() ? 0 : seat; }
}
