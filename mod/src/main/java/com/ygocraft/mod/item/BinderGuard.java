package com.ygocraft.mod.item;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Le Classeur ne peut pas être perdu : jeté (touche Q) ou lâché à la mort, l'objet au sol disparaît
 * aussitôt et revient à son propriétaire (tout de suite s'il est en vie, sinon à la réapparition / reconnexion).
 */
public final class BinderGuard {
    private BinderGuard() {}

    private static final Set<UUID> pending = ConcurrentHashMap.newKeySet();

    public static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!(entity instanceof ItemEntity item) || item.getItem().getItem() != YgoItems.BINDER) return;
            String owner = item.getItem().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
                    .getStringOr(BinderItem.OWNER_KEY, "");
            item.discard();
            if (owner.isEmpty()) return;                      // classeur vierge : simplement supprimé
            UUID id = UUID.fromString(owner);
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null && p.isAlive()) giveBack(p);
            else pending.add(id);                              // mort ou déconnecté : rendu plus tard
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (pending.remove(newPlayer.getUUID())) giveBack(newPlayer);
        });
        ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> {
            ServerPlayer p = listener.getPlayer();
            if (pending.remove(p.getUUID())) giveBack(p);
        });
    }

    private static void giveBack(ServerPlayer p) {
        boolean has = p.getInventory().contains((java.util.function.Predicate<ItemStack>) s -> s.getItem() == YgoItems.BINDER);
        if (has) return;
        ItemStack binder = new ItemStack(YgoItems.BINDER);
        BinderItem.bind(binder, p);
        p.getInventory().add(binder);
    }
}
