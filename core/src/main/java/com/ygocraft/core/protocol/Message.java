package com.ygocraft.core.protocol;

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
    record CollectionRequest(int page, CollectionQuery.Filter filter) implements C2S {
        public CollectionRequest { filter = filter == null ? CollectionQuery.Filter.ALL : filter; }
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
                          List<CollectionEntry> entries) implements S2C {
        public CollectionPage {
            entries = List.copyOf(entries);
            availableAttributes = Set.copyOf(availableAttributes);
            availableRaces = Set.copyOf(availableRaces);
            availableLevels = Set.copyOf(availableLevels);
        }
    }

    /** Ouvre l'écran de duel. {@code seat} = 0/1, ou -1 pour un spectateur. */
    record DuelOpened(String duelId, int seat, List<String> playerNames) implements S2C {
        public DuelOpened { playerNames = List.copyOf(playerNames); }
    }

    /** Instantané filtré pour le destinataire + événements à animer depuis le précédent. */
    record DuelSnapshot(String duelId, int seq, DuelView view, List<DuelEvent> events) implements S2C {
        public DuelSnapshot { events = List.copyOf(events); }
    }

    enum PromptKind { OPEN, RESPOND, TRIGGER, WAIT, OVER }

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
}
