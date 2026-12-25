package com.ygocraft.core.millennium;

import com.ygocraft.core.profile.PlayerProfile;

import java.util.ArrayList;
import java.util.List;

/**
 * Les 7 objets du Millénium : chacun se débloque par un exploit de duelliste (dans n'importe quel ordre), se réclame
 * dans la case « quêtes » de l'inventaire, puis s'équipe dans son emplacement. Un objet arrive déchargé : il faut
 * l'activer une fois avec 1 Orichalque ; équipé et activé, il donne un effet permanent.
 * Les 7 équipés et activés : un peu plus de chance dans les boosters ({@link #BOOSTER_LUCK}).
 * Java pur : le mod applique les effets et l'affichage.
 */
public final class Millennium {
    private Millennium() {}

    /** Compteurs de duel (comptés seulement pour un duel valable, voir {@link #countsForProgress}). */
    public enum Stat { DAMAGE_DEALT, DAMAGE_TAKEN, WINS, TRIBUTE_SUMMONS, TRAPS_USED, SPELLS_USED, DUELS }

    /** Effet donné tant que l'objet est équipé (appliqué par le mod). */
    public enum Effect { NO_FALL_DAMAGE, SATURATION, FIRE_RESISTANCE, HASTE_II, SPEED_II, DOLPHINS_GRACE, WATER_BREATHING }

    /** Ordre = ordre des emplacements. */
    public enum Item {
        PUZZLE("millennium_puzzle", Stat.WINS, 100, Effect.FIRE_RESISTANCE),
        EYE("millennium_eye", Stat.SPELLS_USED, 1_000, Effect.DOLPHINS_GRACE),
        RING("millennium_ring", Stat.DUELS, 500, Effect.WATER_BREATHING),
        ROD("millennium_rod", Stat.DAMAGE_DEALT, 1_000_000, Effect.NO_FALL_DAMAGE),
        KEY("millennium_key", Stat.TRIBUTE_SUMMONS, 100, Effect.HASTE_II),
        NECKLACE("millennium_necklace", Stat.TRAPS_USED, 1_000, Effect.SPEED_II),
        SCALE("millennium_scale", Stat.DAMAGE_TAKEN, 1_000_000, Effect.SATURATION);

        public final String id;
        public final Stat stat;
        public final long goal;
        public final Effect effect;

        Item(String id, Stat stat, long goal, Effect effect) {
            this.id = id; this.stat = stat; this.goal = goal; this.effect = effect;
        }

        public int bit() { return 1 << ordinal(); }

        public static Item of(int index) {
            Item[] all = values();
            return index >= 0 && index < all.length ? all[index] : null;
        }
    }

    public static final int COUNT = Item.values().length;
    public static final int ALL = (1 << COUNT) - 1;

    // Disposition des 7 emplacements, libre : 3 bits par emplacement = l'objet qui s'y range (toujours une permutation).
    public static final int DEFAULT_ORDER = identityOrder();

    private static int identityOrder() {
        int order = 0;
        for (int s = 0; s < Item.values().length; s++) order |= s << 3 * s;
        return order;
    }

    public static Item itemAt(int order, int slot) { return Item.of(order >> 3 * slot & 7); }

    public static int slotOf(int order, Item item) {
        for (int s = 0; s < COUNT; s++) if (itemAt(order, s) == item) return s;
        return item.ordinal();
    }

    /** Range {@code item} à l'emplacement {@code slot} ; celui qui y était prend son ancienne place. */
    public static int move(int order, Item item, int slot) {
        int from = slotOf(order, item), other = itemAt(order, slot).ordinal();
        order &= ~(7 << 3 * slot | 7 << 3 * from);
        return order | item.ordinal() << 3 * slot | other << 3 * from;
    }

    /** Disposition lue d'un fichier : remise à l'ordre d'origine si ce n'est pas une permutation. */
    public static int checkedOrder(int order) {
        int seen = 0;
        for (int s = 0; s < COUNT; s++) if (itemAt(order, s) != null) seen |= itemAt(order, s).bit();
        return seen == ALL && order >>> 3 * COUNT == 0 ? order : DEFAULT_ORDER;
    }

    /**
     * Bonus de chance avec les 7 objets équipés : dans chaque emplacement à plusieurs raretés, le poids de toutes
     * les raretés au-dessus de la plus commune est multiplié par 1,10 (+10 % relatifs).
     */
    public static final double BOOSTER_LUCK = 0.10;

    /** Duel valable pour la progression : au moins 3 tours, et pas contre le bot d'entraînement (défis de la Table). */
    public static final int MIN_TURNS = 3;

    public static boolean countsForProgress(int turns, boolean trainingBot) {
        return turns >= MIN_TURNS && !trainingBot;
    }

    public static boolean unlocked(PlayerProfile p, Item item) { return p.millenniumStat(item.stat) >= item.goal; }

    public static boolean claimable(PlayerProfile p, Item item) {
        return unlocked(p, item) && (p.millenniumClaimed() & item.bit()) == 0;
    }

    /** Objets débloqués mais pas encore réclamés (case « quêtes »). Sous le verrou du profil. */
    public static List<Item> claimable(PlayerProfile p) {
        List<Item> out = new ArrayList<>();
        for (Item i : Item.values()) if (claimable(p, i)) out.add(i);
        return out;
    }

    /** Objets nouvellement débloqués par un ajout de statistiques : à annoncer au joueur. */
    public static List<Item> newlyUnlocked(long[] before, long[] after) {
        List<Item> out = new ArrayList<>();
        for (Item i : Item.values())
            if (before[i.stat.ordinal()] < i.goal && after[i.stat.ordinal()] >= i.goal) out.add(i);
        return out;
    }

    /** Équipé et activé : son effet s'applique. */
    public static boolean active(PlayerProfile p, Item item) {
        return (p.millenniumEquipped() & p.millenniumCharged() & item.bit()) != 0;
    }

    public static double boosterLuck(PlayerProfile p) {
        return (p.millenniumEquipped() & p.millenniumCharged() & ALL) == ALL ? BOOSTER_LUCK : 0;
    }
}
