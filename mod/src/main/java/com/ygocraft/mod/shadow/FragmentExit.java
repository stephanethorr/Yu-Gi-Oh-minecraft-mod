package com.ygocraft.mod.shadow;

import com.ygocraft.core.shadow.ShadowRules;
import com.ygocraft.mod.YgoCraftMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Sortie par la quête : réunir des fragments d'âme (coffres des ruines, spectres) et les remettre au Gardien, un
 * fragment en main.
 */
public final class FragmentExit implements ShadowExit {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "soul_fragment");

    public static final Item SOUL_FRAGMENT = Registry.register(BuiltInRegistries.ITEM, ID,
            new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, ID))));

    @Override public boolean enabled(ShadowRules.Settings s) { return s.fragmentExit(); }

    @Override
    public void explain(ServerPlayer player, ShadowStore.Prisoner prisoner, ShadowRules.Settings s) {
        player.sendSystemMessage(Component.translatable("ygocraft.shadow.hint.fragments", s.fragments(), count(player)));
        if (!s.guardianExit()) GuardianExit.point(player);        // sinon déjà indiqué par la sortie du Gardien
    }

    @Override
    public void tick(ServerPlayer player, ShadowStore.Prisoner prisoner, ShadowRules.Settings s) {
        if (!s.guardianExit() && prisoner.seconds() % 2 == 0) GuardianExit.summon(player);
    }

    static int count(ServerPlayer player) {
        Inventory inv = player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).is(SOUL_FRAGMENT)) n += inv.getItem(i).getCount();
        return n;
    }

    /**
     * Aucune réserve : les fragments sont repris à l'arrivée (on ne sort pas avec ceux d'une visite d'avant) et au
     * départ (le surplus), dans l'inventaire et le coffre de l'End.
     */
    static void takeAll(ServerPlayer player) {
        for (net.minecraft.world.Container c : new net.minecraft.world.Container[]{player.getInventory(), player.getEnderChestInventory()})
            for (int i = 0; i < c.getContainerSize(); i++)
                if (c.getItem(i).is(SOUL_FRAGMENT)) c.setItem(i, ItemStack.EMPTY);
    }

    /**
     * Le joueur tend un fragment au Gardien. @return vrai si ce geste le concernait (libéré, ou pas encore assez de
     * fragments) ; faux s'il faut plutôt lancer le duel
     */
    public static boolean offer(ServerPlayer player, ShadowRules.Settings s) {
        ShadowStore.Prisoner prisoner = ShadowStore.get(player.level().getServer(), player.getUUID());
        if (!s.fragmentExit() || !player.getMainHandItem().is(SOUL_FRAGMENT) || prisoner == null || !prisoner.sent()) return false;
        int have = count(player);
        if (have < s.fragments()) {
            player.sendSystemMessage(Component.translatable("ygocraft.shadow.fragments.missing", have, s.fragments()));
            return true;
        }
        Inventory inv = player.getInventory();
        for (int i = 0, left = s.fragments(); left > 0 && i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.is(SOUL_FRAGMENT)) continue;
            int taken = Math.min(left, stack.getCount());
            stack.shrink(taken);
            left -= taken;
        }
        player.sendSystemMessage(Component.translatable("ygocraft.shadow.fragments.given").withStyle(st -> st.withColor(0xB388FF)));
        ShadowRealm.bringBack(player, prisoner);
        return true;
    }
}
