package com.ygocraft.mod.api;

import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.trade.TradeOffer;
import com.ygocraft.engine.event.DuelEvent;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/**
 * Événements publics (API stable). Les listeners sont appelés sur le thread serveur.
 * Exemple : {@code YgoEvents.BOOSTER_OPENED.register((player, booster, cards) -> ...);}
 */
public final class YgoEvents {
    private YgoEvents() {}

    @FunctionalInterface public interface DuelStarted { void onStart(String duelId, UUID player0, UUID player1); }
    @FunctionalInterface public interface DuelEnded { void onEnd(String duelId, UUID winner, String reason); }
    @FunctionalInterface public interface DuelAction { void onEvents(String duelId, List<DuelEvent> events); }
    @FunctionalInterface public interface BoosterOpened { void onOpen(UUID player, String boosterId, List<CardPrinting> cards); }
    @FunctionalInterface public interface CardGranted { void onGrant(UUID player, long cardId, int count, String source); }
    /** Retourner une clé d'erreur non nulle annule l'échange. */
    @FunctionalInterface public interface TradePre { String check(UUID a, TradeOffer fromA, UUID b, TradeOffer fromB); }
    @FunctionalInterface public interface TradePost { void onTrade(UUID a, TradeOffer fromA, UUID b, TradeOffer fromB); }
    /** Ajoute des problèmes de deck (formats personnalisés, règles d'événement…). */
    @FunctionalInterface public interface DeckValidate { void validate(UUID player, Deck deck, List<DeckProblem> problems); }

    /** À chaque connexion, quand le profil du joueur est chargé. */
    @FunctionalInterface public interface ProfileReady { void onReady(ServerPlayer player); }

    public static final Event<ProfileReady> PROFILE_READY = EventFactory.createArrayBacked(ProfileReady.class,
            ls -> player -> { for (ProfileReady l : ls) l.onReady(player); });
    public static final Event<DuelStarted> DUEL_STARTED = EventFactory.createArrayBacked(DuelStarted.class,
            ls -> (id, a, b) -> { for (DuelStarted l : ls) l.onStart(id, a, b); });
    public static final Event<DuelEnded> DUEL_ENDED = EventFactory.createArrayBacked(DuelEnded.class,
            ls -> (id, w, r) -> { for (DuelEnded l : ls) l.onEnd(id, w, r); });
    public static final Event<DuelAction> DUEL_ACTION = EventFactory.createArrayBacked(DuelAction.class,
            ls -> (id, ev) -> { for (DuelAction l : ls) l.onEvents(id, ev); });
    public static final Event<BoosterOpened> BOOSTER_OPENED = EventFactory.createArrayBacked(BoosterOpened.class,
            ls -> (p, b, c) -> { for (BoosterOpened l : ls) l.onOpen(p, b, c); });
    public static final Event<CardGranted> CARD_GRANTED = EventFactory.createArrayBacked(CardGranted.class,
            ls -> (p, id, n, s) -> { for (CardGranted l : ls) l.onGrant(p, id, n, s); });
    public static final Event<TradePre> TRADE_PRE = EventFactory.createArrayBacked(TradePre.class,
            ls -> (a, fa, b, fb) -> {
                for (TradePre l : ls) { String err = l.check(a, fa, b, fb); if (err != null) return err; }
                return null;
            });
    public static final Event<TradePost> TRADE_POST = EventFactory.createArrayBacked(TradePost.class,
            ls -> (a, fa, b, fb) -> { for (TradePost l : ls) l.onTrade(a, fa, b, fb); });
    public static final Event<DeckValidate> DECK_VALIDATE = EventFactory.createArrayBacked(DeckValidate.class,
            ls -> (p, d, pr) -> { for (DeckValidate l : ls) l.validate(p, d, pr); });

    /** Un joueur vient d'être promis au Royaume des ombres ({@code reason} : « duel_lost »…). Thread serveur. */
    public static final net.fabricmc.fabric.api.event.Event<ShadowSent> SHADOW_SENT =
            net.fabricmc.fabric.api.event.EventFactory.createArrayBacked(ShadowSent.class,
                    listeners -> (player, reason) -> { for (ShadowSent l : listeners) l.onSent(player, reason); });

    @FunctionalInterface
    public interface ShadowSent { void onSent(java.util.UUID player, String reason); }

    @FunctionalInterface public interface CurrencyChanged { void onChange(ServerPlayer player, long before, long after); }
    @FunctionalInterface public interface DailyQuestCompleted { void onComplete(UUID player, String questId, long reward); }
    @FunctionalInterface public interface CareerStepWon { void onWin(UUID player, int step); }
    @FunctionalInterface public interface TutorialCompleted { void onComplete(UUID player, String lessonId); }

    /**
     * Le solde d'un joueur connecté a changé, quelle qu'en soit la cause. Vérifié deux fois par seconde : plusieurs
     * changements rapprochés n'en font qu'un.
     */
    public static final Event<CurrencyChanged> CURRENCY_CHANGED = EventFactory.createArrayBacked(CurrencyChanged.class,
            ls -> (p, a, b) -> { for (CurrencyChanged l : ls) l.onChange(p, a, b); });
    /** Un défi quotidien vient d'être terminé ({@code reward} déjà versée). */
    public static final Event<DailyQuestCompleted> DAILY_QUEST_COMPLETED = EventFactory.createArrayBacked(
            DailyQuestCompleted.class, ls -> (p, q, r) -> { for (DailyQuestCompleted l : ls) l.onComplete(p, q, r); });
    /** Un palier de carrière vient d'être franchi pour la première fois ({@code step} : 0 = le premier). */
    public static final Event<CareerStepWon> CAREER_STEP_WON = EventFactory.createArrayBacked(CareerStepWon.class,
            ls -> (p, s) -> { for (CareerStepWon l : ls) l.onWin(p, s); });
    /** Une leçon du tutoriel vient d'être réussie (aussi quand on la rejoue). */
    public static final Event<TutorialCompleted> TUTORIAL_COMPLETED = EventFactory.createArrayBacked(TutorialCompleted.class,
            ls -> (p, id) -> { for (TutorialCompleted l : ls) l.onComplete(p, id); });
}
