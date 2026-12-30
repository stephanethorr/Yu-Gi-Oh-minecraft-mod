package com.ygocraft.core.profile;

import com.ygocraft.core.deck.Deck;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Données persistantes d'un joueur côté serveur : collection virtuelle (ID → exemplaires),
 * decks, porte-monnaie. Aucune carte n'existe en tant qu'item Minecraft.
 *
 * <p>Concurrence : toute modification se fait sous {@link #lock()}. Pour deux profils
 * (échange), verrouiller dans l'ordre des UUID (voir {@code TradeService}).</p>
 */
public final class PlayerProfile {
    public static final int MAX_DECKS = 100;

    private final UUID uuid;
    private final Map<Long, Integer> collection = new HashMap<>();
    private final Map<String, Deck> decks = new LinkedHashMap<>();
    private long wallet;
    private long lastDailyRewardDay = Long.MIN_VALUE;   // jour (epoch day) de la dernière récompense quotidienne
    private long botRewardDay = Long.MIN_VALUE;         // jour (epoch day) des victoires récompensées contre des duellistes
    private int botRewardsToday;
    private long revision;
    private long dailyDay = Long.MIN_VALUE;             // défis quotidiens : jour et progression par défi
    private final Map<String, Integer> dailyProgress = new HashMap<>();
    private boolean starterGranted;
    private String activeDeckId;
    // objets du Millénium : compteurs de duel (Millennium.Stat), objets réclamés / équipés / masqués (un bit par objet)
    private final long[] millenniumStats = new long[com.ygocraft.core.millennium.Millennium.Stat.values().length];
    private int millenniumClaimed, millenniumEquipped, millenniumHidden;
    private int millenniumOrder = com.ygocraft.core.millennium.Millennium.DEFAULT_ORDER;   // disposition des emplacements
    private int millenniumCharged;                       // activés avec 1 Orichalque (une fois par objet)
    // dons à numéro unique (API grantOnce) : numéros déjà appliqués, et total des boosters scellés dus depuis toujours
    // shortcut: les numéros ne sont jamais purgés (au moins 90 jours demandés), purger par date si un profil devient gros
    private final java.util.Set<String> grants = new java.util.LinkedHashSet<>();
    private final Map<String, Integer> boostersOwed = new LinkedHashMap<>();
    private int careerCleared;                           // carrière solo : paliers gagnés (Career)
    private volatile boolean dirty;
    private final ReentrantLock lock = new ReentrantLock();

    public PlayerProfile(UUID uuid) { this.uuid = uuid; }

    public UUID uuid() { return uuid; }
    public ReentrantLock lock() { return lock; }
    public long wallet() { return wallet; }
    public long lastDailyRewardDay() { return lastDailyRewardDay; }
    /** À appeler sous {@link #lock()}. */
    public void setLastDailyRewardDay(long epochDay) { lastDailyRewardDay = epochDay; touch(); }
    public long botRewardDay() { return botRewardDay; }
    public int botRewardsToday() { return botRewardsToday; }
    /** À appeler sous {@link #lock()}. */
    public void setBotRewards(long epochDay, int count) { botRewardDay = epochDay; botRewardsToday = count; touch(); }
    public long dailyDay() { return dailyDay; }
    public Map<String, Integer> dailyProgress() { return Collections.unmodifiableMap(dailyProgress); }
    /** À appeler sous {@link #lock()}. Un nouveau jour efface la progression de l'ancien. */
    public void setDailyProgress(long epochDay, String questId, int n) {
        if (dailyDay != epochDay) dailyProgress.clear();
        dailyDay = epochDay;
        dailyProgress.put(questId, n);
        touch();
    }
    public long revision() { return revision; }
    public int careerCleared() { return careerCleared; }
    /** À appeler sous {@link #lock()}. */
    public void setCareerCleared(int steps) { careerCleared = Math.max(0, steps); touch(); }
    public boolean isDirty() { return dirty; }
    public void clearDirty() { dirty = false; }

    public boolean starterGranted() { return starterGranted; }
    public void markStarterGranted() { starterGranted = true; touch(); }
    public String activeDeckId() { return activeDeckId; }
    public void setActiveDeck(String deckId) { activeDeckId = deckId; touch(); }

    /** Nombre total de cartes possédées (tous exemplaires). */
    public int totalCards() { return collection.values().stream().mapToInt(Integer::intValue).sum(); }

    public java.util.Set<String> grants() { return Collections.unmodifiableSet(grants); }
    public Map<String, Integer> boostersOwed() { return Collections.unmodifiableMap(boostersOwed); }
    /** À appeler sous {@link #lock()}. */
    public void addGrant(String grantId) { if (grants.add(grantId)) touch(); }
    /** À appeler sous {@link #lock()}. */
    public void addBoostersOwed(String boosterId, int n) {
        if (n <= 0) throw new IllegalArgumentException("n=" + n);
        boostersOwed.merge(boosterId, n, Math::addExact);
        touch();
    }

    public int count(long cardId) { return collection.getOrDefault(cardId, 0); }
    public Map<Long, Integer> collectionView() { return Collections.unmodifiableMap(collection); }
    public Map<String, Deck> decks() { return Collections.unmodifiableMap(decks); }

    // ---- mutations : appeler sous lock() ----
    public void addCards(long cardId, int n) {
        if (n <= 0) throw new IllegalArgumentException("n=" + n);
        collection.merge(cardId, n, Integer::sum);
        touch();
    }

    /** @throws IllegalStateException si le joueur n'a pas assez d'exemplaires (aucune modification). */
    public void removeCards(long cardId, int n) {
        int have = count(cardId);
        if (n <= 0 || have < n) throw new IllegalStateException("Not enough copies of " + cardId + ": " + have + " < " + n);
        if (have == n) collection.remove(cardId); else collection.put(cardId, have - n);
        touch();
    }

    public void setWallet(long amount) {
        if (amount < 0) throw new IllegalArgumentException("negative wallet");
        wallet = amount;
        touch();
    }

    public void putDeck(Deck deck) {
        if (!decks.containsKey(deck.id()) && decks.size() >= MAX_DECKS) throw new IllegalStateException("Too many decks");
        decks.put(deck.id(), deck);
        touch();
    }

    public void removeDeck(String deckId) {
        if (decks.remove(deckId) != null) touch();
    }

    // ------------------------------------------------------------------ objets du Millénium (sous lock())
    public long millenniumStat(com.ygocraft.core.millennium.Millennium.Stat stat) { return millenniumStats[stat.ordinal()]; }
    public long[] millenniumStats() { return millenniumStats.clone(); }
    public int millenniumClaimed() { return millenniumClaimed; }
    public int millenniumEquipped() { return millenniumEquipped; }
    public int millenniumHidden() { return millenniumHidden; }
    public int millenniumCharged() { return millenniumCharged; }
    public int millenniumOrder() { return millenniumOrder; }

    public void setMillenniumOrder(int order) {
        millenniumOrder = com.ygocraft.core.millennium.Millennium.checkedOrder(order);
        touch();
    }

    public void setMillenniumCharged(int charged) {
        millenniumCharged = charged & com.ygocraft.core.millennium.Millennium.ALL;
        touch();
    }

    /** Ajoute aux compteurs (valeurs négatives ignorées ; plafonné à Long.MAX_VALUE). */
    public void addMillenniumStats(long[] delta) {
        boolean changed = false;
        for (int i = 0; i < millenniumStats.length && i < delta.length; i++) {
            if (delta[i] <= 0) continue;
            long room = Long.MAX_VALUE - millenniumStats[i];
            millenniumStats[i] = delta[i] > room ? Long.MAX_VALUE : millenniumStats[i] + delta[i];
            changed = true;
        }
        if (changed) touch();
    }

    public void setMillenniumMasks(int claimed, int equipped, int hidden) {
        int all = com.ygocraft.core.millennium.Millennium.ALL;
        millenniumClaimed = claimed & all;
        millenniumEquipped = equipped & all;
        millenniumHidden = hidden & all;
        touch();
    }

    private void touch() {
        revision++;
        dirty = true;
    }
}
