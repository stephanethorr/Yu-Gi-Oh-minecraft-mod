package com.ygocraft.mod.collection;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Qui a le droit d'acheter : la boutique ne s'ouvre que par un PNJ (Marchand des opérateurs, villageois Marchand de
 * boosters) ou par la Boutique portable. Le serveur retient d'où vient l'ouverture et revérifie à CHAQUE requête
 * (achat, aperçu, rafraîchissement) que le PNJ est encore là et à portée, ou que la Boutique portable est encore
 * dans l'inventaire : un client trafiqué ne peut pas ouvrir la boutique de n'importe où.
 */
public final class ShopAccess {
    private ShopAccess() {}

    /** Distance maximale au PNJ (blocs). */
    public static final double MAX_DISTANCE = 8.0;

    private record Grant(int entityId, boolean portable) {}

    private static final Map<UUID, Grant> GRANTS = new ConcurrentHashMap<>();

    static void grantEntity(ServerPlayer player, Entity merchant) { GRANTS.put(player.getUUID(), new Grant(merchant.getId(), false)); }

    static void grantPortable(ServerPlayer player) { GRANTS.put(player.getUUID(), new Grant(-1, true)); }

    public static void forget(UUID player) { GRANTS.remove(player); }

    /** Oublie l'accès d'un joueur qui se déconnecte. */
    public static void init() {
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((listener, server) ->
                forget(listener.getPlayer().getUUID()));
    }

    /** La boutique est-elle (encore) accessible à ce joueur ? */
    public static boolean allowed(ServerPlayer player) {
        Grant g = GRANTS.get(player.getUUID());
        if (g == null) return false;
        if (g.portable()) return hasPortableShop(player);
        Entity e = player.level().getEntity(g.entityId());
        return e != null && e.isAlive() && player.distanceToSqr(e) <= MAX_DISTANCE * MAX_DISTANCE;
    }

    public static boolean hasPortableShop(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).is(com.ygocraft.mod.item.YgoItems.PORTABLE_SHOP)) return true;
        return false;
    }
}
