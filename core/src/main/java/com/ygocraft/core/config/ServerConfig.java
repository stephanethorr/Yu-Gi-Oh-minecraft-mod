package com.ygocraft.core.config;

import com.ygocraft.core.profile.StarterKit;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.core.rules.DeckRules;
import com.ygocraft.core.rules.UnlockPolicy;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

/**
 * Configuration serveur ({@code config/ygocraft/server.json}), immuable. Rechargée à chaud par
 * {@code /ygo reloadconfig} : les nouveaux objets remplacent les anciens d'un bloc.
 */
public record ServerConfig(Unlock unlock, Banlist banlist, boolean enforceBanlistInDuels,
                           java.util.List<com.ygocraft.core.rules.BanRule> banRules, DeckRules deckRules,
                           Economy economy, Boosters boosters, Duel duel, Images images, String downloadUrl,
                           boolean requireClientMod, com.ygocraft.core.duelist.DuelistSpawnRules.Settings duelists,
                           Set<MonsterFrame> bannedTypes, com.ygocraft.core.daily.DailyQuests.Settings daily,
                           com.ygocraft.core.shadow.ShadowRules.Settings shadow) {

    /** Types de monstres interdisables d'un bloc ({@code banlist.banned_types}, {@code /ygo config ban}). */
    public static final List<MonsterFrame> BANNABLE_TYPES = List.of(MonsterFrame.RITUAL, MonsterFrame.FUSION,
            MonsterFrame.SYNCHRO, MonsterFrame.XYZ, MonsterFrame.PENDULUM, MonsterFrame.LINK);

    public ServerConfig {
        bannedTypes = Set.copyOf(bannedTypes);
        if (duelists == null) duelists = com.ygocraft.core.duelist.DuelistSpawnRules.Settings.DEFAULTS;
        if (shadow == null) shadow = com.ygocraft.core.shadow.ShadowRules.Settings.DEFAULTS;
    }

    /** Liste réellement appliquée aux decks (vide si {@code enforce_in_duels} est désactivé) : c'est aussi celle montrée aux joueurs. */
    public Banlist effectiveBanlist() { return enforceBanlistInDuels ? banlist : Banlist.NONE; }

    /** Types interdits réellement appliqués (aucun si {@code enforce_in_duels} est désactivé). */
    public Set<MonsterFrame> effectiveBannedTypes() { return enforceBanlistInDuels ? bannedTypes : Set.of(); }

    /** Le type interdit auquel appartient cette carte, ou {@code null}. Un Pendule compte aussi avec un autre cadre. */
    public static MonsterFrame bannedType(CardData c, Set<MonsterFrame> types) {
        if (types.isEmpty() || !c.isMonster()) return null;
        if (types.contains(c.monster().frame())) return c.monster().frame();
        return types.contains(MonsterFrame.PENDULUM) && c.monster().isPendulum() ? MonsterFrame.PENDULUM : null;
    }

    /** {@link #effectiveBanlist()} plus les cartes du catalogue interdites par leur type ou par une règle de {@code ban_rules}. */
    public Banlist effectiveBanlist(com.ygocraft.core.catalog.CardCatalog catalog) {
        if (!enforceBanlistInDuels || banRules.isEmpty() && bannedTypes.isEmpty()) return effectiveBanlist();
        Set<Long> banned = catalog.all().stream()
                .filter(c -> bannedType(c, bannedTypes) != null || banRules.stream().anyMatch(r -> r.matches(c)))
                .map(CardData::id).collect(java.util.stream.Collectors.toSet());
        return banlist.merge(new Banlist(banned, Set.of(), Set.of()));
    }

    /** Même config avec une autre liste de cartes interdites / limitées. */
    public ServerConfig withBanlist(Banlist newBanlist, boolean enforce) {
        return new ServerConfig(unlock, newBanlist, enforce, banRules, deckRules, economy, boosters, duel, images, downloadUrl,
                requireClientMod, duelists, bannedTypes, daily, shadow);
    }

    /** Règle de déblocage. {@code mode} = "fixed" ou "progressive". */
    public record Unlock(String mode, LocalDate currentDate, LocalDate startRealDate,
                         int daysPerStep, int stepMonths, Set<String> forceUnlock, Set<String> forceLock) {

        /** Date « du format » effective aujourd'hui (fixe, ou avancée par paliers en mode progressif). */
        public LocalDate formatDate(LocalDate today) {
            if (!"progressive".equals(mode)) return currentDate;
            long days = Math.max(0, ChronoUnit.DAYS.between(startRealDate, today));
            long steps = days / Math.max(1, daysPerStep);
            return currentDate.plusMonths(steps * stepMonths);
        }

        public UnlockPolicy policy(LocalDate today) {
            return new UnlockPolicy(formatDate(today), forceUnlock, forceLock);
        }
    }

    public record Economy(String currencyNameFr, String currencyNameEn, long startingBalance, int welcomeBoosters,
                          long winReward, long lossReward, long dailyLoginReward, long maxBalance, java.util.List<MoneyBag> moneyBags) {
        public Economy {
            moneyBags = moneyBags == null ? MoneyBag.DEFAULTS : java.util.List.copyOf(moneyBags);
        }

        public Economy(String currencyNameFr, String currencyNameEn, long startingBalance, int welcomeBoosters,
                       long winReward, long lossReward, long dailyLoginReward, long maxBalance) {
            this(currencyNameFr, currencyNameEn, startingBalance, welcomeBoosters, winReward, lossReward, dailyLoginReward, maxBalance,
                    MoneyBag.DEFAULTS);
        }

        public StarterKit.Settings starter() { return new StarterKit.Settings(startingBalance, welcomeBoosters); }
    }

    /**
     * Sac d'argent trouvé dans les coffres (non fabricable) : {@code chance} par coffre généré (0 à 1), montant tiré
     * entre {@code min} et {@code max}. Plus il rapporte, plus il est rare.
     */
    public record MoneyBag(String size, double chance, long min, long max) {
        public static final java.util.List<MoneyBag> DEFAULTS = java.util.List.of(
                new MoneyBag("small", 0.20, 25, 50), new MoneyBag("medium", 0.07, 100, 200), new MoneyBag("large", 0.02, 400, 800));

        public MoneyBag {
            chance = Double.isNaN(chance) ? 0 : Math.max(0, Math.min(1, chance));
            min = Math.max(0, min);
            max = Math.max(min, max);
        }
    }

    /** @param chestBoosterChance probabilité (0 à 1) de trouver un booster scellé dans un coffre généré */
    public record Boosters(boolean shopEnabled, List<String> allowedCategories, Set<String> disabled, double chestBoosterChance) {
        public Boosters(boolean shopEnabled, List<String> allowedCategories, Set<String> disabled) {
            this(shopEnabled, allowedCategories, disabled, 0.5);
        }
    }

    public record Duel(int startingLp, int startingHand, int turnTimeoutSeconds, int responseTimeoutSeconds,
                       int duelDiskMaxRange, int leaveGraceSeconds, int spectatorRange, boolean autoPassNoResponse,
                       boolean allowLoanerDecks, int reconnectGraceSeconds) {}

    /** @param serverFallback le serveur garde une copie des images et les sert aux clients dont le téléchargement échoue */
    public record Images(String full, String small, int maxRequestsPerSecond, boolean serverFallback) {}
}
