package com.ygocraft.core.trade;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Négociation d'un échange entre deux joueurs (Java pur, testable, horloge injectée).
 * <ul>
 *   <li>chaque joueur compose son offre (cartes + monnaie) ; toute modification remet les deux joueurs à {@link Stage#EDITING}
 *       et relance le verrou anti-arnaque ;</li>
 *   <li>double confirmation : chacun passe « Prêt » ({@link Stage#READY}), puis, quand les deux sont prêts ET que le verrou
 *       de {@link #LOCK_MS} ms depuis la dernière modification / mise en « Prêt » est écoulé, chacun « Confirme » ;</li>
 *   <li>les deux confirmés → le mod appelle {@link TradeService#execute} (qui revérifie tout sous verrou).</li>
 * </ul>
 * La possession est vérifiée ici pour un retour immédiat, mais la vérité reste {@code TradeService}.
 */
public final class TradeSession {
    public static final long LOCK_MS = 3000;
    public static final int MAX_CARD_LINES = 60;

    public static final String E_NOT_OWNED = TradeService.E_NOT_OWNED;
    public static final String E_FUNDS = TradeService.E_FUNDS;
    public static final String E_LOCKED = "ygocraft.trade.error.locked";
    public static final String E_NOT_READY = "ygocraft.trade.error.not_ready";
    public static final String E_TOO_MANY = "ygocraft.trade.error.too_many";
    public static final String E_NOT_IN_TRADE = "ygocraft.trade.error.not_in_trade";

    public enum Stage { EDITING, READY, CONFIRMED }

    private final UUID[] players;
    private final Map<Long, Integer>[] cards;
    private final long[] currency = new long[2];
    private final Stage[] stages = {Stage.EDITING, Stage.EDITING};
    private long lockStart;

    @SuppressWarnings("unchecked")
    public TradeSession(UUID a, UUID b, long nowMs) {
        if (a.equals(b)) throw new IllegalArgumentException("same player");
        players = new UUID[]{a, b};
        cards = new Map[]{new LinkedHashMap<Long, Integer>(), new LinkedHashMap<Long, Integer>()};
        lockStart = nowMs;
    }

    public UUID player(int side) { return players[side]; }
    public int sideOf(UUID p) { return players[0].equals(p) ? 0 : players[1].equals(p) ? 1 : -1; }
    public UUID partnerOf(UUID p) { int s = sideOf(p); return s < 0 ? null : players[1 - s]; }
    public Stage stage(int side) { return stages[side]; }
    public long currency(int side) { return currency[side]; }
    public Map<Long, Integer> cards(int side) { return Map.copyOf(cards[side]); }
    public TradeOffer offer(int side) { return new TradeOffer(cards[side], currency[side]); }

    /** Temps restant avant de pouvoir confirmer (0 = possible si les deux sont prêts). */
    public long lockRemaining(long nowMs) { return Math.max(0, lockStart + LOCK_MS - nowMs); }

    /**
     * Fixe le nombre d'exemplaires offerts d'une carte (0 = retirer).
     * @param owned exemplaires possédés par ce joueur
     * @return clé d'erreur, ou {@code null}
     */
    public String setCard(UUID p, long cardId, int count, int owned, long nowMs) {
        int s = sideOf(p);
        if (s < 0) return E_NOT_IN_TRADE;
        if (count < 0) count = 0;
        if (count > owned) return E_NOT_OWNED;
        if (count == 0) { if (cards[s].remove(cardId) == null) return null; }
        else {
            if (!cards[s].containsKey(cardId) && cards[s].size() >= MAX_CARD_LINES) return E_TOO_MANY;
            Integer old = cards[s].put(cardId, count);
            if (old != null && old == count) return null;
        }
        changed(nowMs);
        return null;
    }

    public String setCurrency(UUID p, long amount, long wallet, long nowMs) {
        int s = sideOf(p);
        if (s < 0) return E_NOT_IN_TRADE;
        amount = Math.max(0, amount);
        if (amount > wallet) return E_FUNDS;
        if (amount == currency[s]) return null;
        currency[s] = amount;
        changed(nowMs);
        return null;
    }

    /** Prêt / plus prêt (première confirmation). */
    public String setReady(UUID p, boolean ready, long nowMs) {
        int s = sideOf(p);
        if (s < 0) return E_NOT_IN_TRADE;
        if (ready && stages[s] == Stage.EDITING) {
            stages[s] = Stage.READY;
            if (stages[1 - s] != Stage.EDITING) lockStart = Math.max(lockStart, nowMs);   // le verrou repart quand les deux sont prêts
        } else if (!ready) {
            stages[0] = Stage.EDITING;
            stages[1] = Stage.EDITING;
        }
        return null;
    }

    /** Seconde confirmation. @return clé d'erreur ou {@code null}. */
    public String confirm(UUID p, long nowMs) {
        int s = sideOf(p);
        if (s < 0) return E_NOT_IN_TRADE;
        if (stages[0] == Stage.EDITING || stages[1] == Stage.EDITING) return E_NOT_READY;
        if (lockRemaining(nowMs) > 0) return E_LOCKED;
        stages[s] = Stage.CONFIRMED;
        return null;
    }

    public boolean bothConfirmed() { return stages[0] == Stage.CONFIRMED && stages[1] == Stage.CONFIRMED; }

    /** Annule les confirmations (ex. l'exécution a échoué : un joueur n'a plus une carte). */
    public void resetStages(long nowMs) { changed(nowMs); }

    private void changed(long nowMs) {
        stages[0] = Stage.EDITING;
        stages[1] = Stage.EDITING;
        lockStart = nowMs;
    }
}
