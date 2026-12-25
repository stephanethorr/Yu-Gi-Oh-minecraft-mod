package com.ygocraft.mod.millennium;

import com.ygocraft.core.millennium.Millennium;
import com.ygocraft.core.millennium.Millennium.Item;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.item.YgoItems;
import com.ygocraft.mod.network.YgoNetworking;
import com.ygocraft.mod.profile.ProfileManager;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Objets du Millénium côté serveur : progression ajoutée à la fin des duels valables, case « quêtes » (réclamer),
 * emplacements (équiper / reprendre l'objet tenu au curseur), effets permanents, liste des objets affichés derrière
 * chaque joueur. Thread serveur ; toute mutation du profil sous son verrou.
 */
public final class MillenniumService {
    private MillenniumService() {}

    private static Map<String, Integer> lastShown = Map.of();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 0) return;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) applyEffects(p);
            broadcastWearersIfChanged(server);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> {
            YgoNetworking.send(handler.getPlayer(), wearers(server));
            sendState(handler.getPlayer());
        }));
        // Sceptre : plus de dégâts de chute
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof ServerPlayer p && source.is(DamageTypeTags.IS_FALL) && equipped(p, Item.ROD)));
    }

    public static ItemStack stack(Item item) { return new ItemStack(YgoItems.MILLENNIUM[item.ordinal()]); }

    private static PlayerProfile profile(ServerPlayer p) { return ProfileManager.get().online(p.getUUID()).orElse(null); }

    /** Équipé et activé (Orichalque) : l'effet s'applique. */
    static boolean equipped(ServerPlayer p, Item item) {
        PlayerProfile profile = profile(p);
        return profile != null && Millennium.active(profile, item);
    }

    /** Bonus de chance aux boosters (les 7 objets équipés), 0 sinon. */
    public static double boosterLuck(ServerPlayer p) {
        PlayerProfile profile = profile(p);
        return profile == null ? 0 : Millennium.boosterLuck(profile);
    }

    // ------------------------------------------------------------------ fin de duel

    /** Ajoute les compteurs d'un duel valable et annonce les objets nouvellement débloqués. */
    public static void recordDuel(MinecraftServer server, UUID player, long[] totals) {
        PlayerProfile profile = ProfileManager.get().online(player).orElse(null);
        if (profile == null) return;                                // hors ligne : duel non compté
        long[] before, after;
        profile.lock().lock();
        try {
            before = profile.millenniumStats();
            profile.addMillenniumStats(totals);
            after = profile.millenniumStats();
        } finally {
            profile.lock().unlock();
        }
        ServerPlayer p = server.getPlayerList().getPlayer(player);
        if (p == null) return;
        for (Item item : Millennium.newlyUnlocked(before, after)) {
            p.sendSystemMessage(Component.translatable("ygocraft.millennium.unlocked",
                    Component.translatable("item.ygocraft." + item.id)).withStyle(st -> st.withColor(0xFFD54F)));
            YgoCraftMod.LOG.info("{} unlocked {}", p.getName().getString(), item.id);
        }
        sendState(p);
    }

    // ------------------------------------------------------------------ actions de l'inventaire

    public static void onAction(ServerPlayer player, Message.MillenniumAction action) {
        PlayerProfile profile = profile(player);
        if (profile == null) return;
        // SLOT_CLICK : index = emplacement ; sinon index = objet
        int slot = action.index();
        Item item = Item.of(action.index());
        if (action.op() != Message.MillenniumOp.REQUEST && item == null) return;   // 7 objets, 7 emplacements
        switch (action.op()) {
            case REQUEST -> {}
            case CLAIM -> claim(player, profile, item);
            case SLOT_CLICK -> slotClick(player, profile, slot);
            case TOGGLE_VISIBLE -> {
                profile.lock().lock();
                try {
                    profile.setMillenniumMasks(profile.millenniumClaimed(), profile.millenniumEquipped(),
                            profile.millenniumHidden() ^ item.bit());
                } finally {
                    profile.lock().unlock();
                }
            }
        }
        sendState(player);
        broadcastWearersIfChanged(player.level().getServer());
    }

    /** Objet débloqué → dans l'inventaire ; inventaire plein → directement dans son emplacement (jamais par terre). */
    private static void claim(ServerPlayer player, PlayerProfile profile, Item item) {
        boolean toSlot;
        profile.lock().lock();
        try {
            if (!Millennium.claimable(profile, item)) return;
            ItemStack stack = stack(item);
            toSlot = !player.getInventory().add(stack);
            int equipped = profile.millenniumEquipped() | (toSlot ? item.bit() : 0);
            profile.setMillenniumMasks(profile.millenniumClaimed() | item.bit(), equipped, profile.millenniumHidden());
        } finally {
            profile.lock().unlock();
        }
        player.sendSystemMessage(Component.translatable(toSlot ? "ygocraft.millennium.claimed_equipped" : "ygocraft.millennium.claimed",
                Component.translatable("item.ygocraft." + item.id)).withStyle(st -> st.withColor(0xFFD54F)));
        YgoCraftMod.LOG.info("{} claimed {}", player.getName().getString(), item.id);
        player.containerMenu.broadcastChanges();
    }

    /**
     * N'importe quel objet du Millénium au curseur → rangé et équipé dans l'emplacement cliqué (celui qui l'occupait
     * revient au curseur) ; objet déchargé + Orichalque au curseur → activé (1 Orichalque, une seule fois) ;
     * emplacement plein + curseur vide → l'objet revient au curseur.
     */
    private static void slotClick(ServerPlayer player, PlayerProfile profile, int slot) {
        var menu = player.containerMenu;
        ItemStack carried = menu.getCarried();
        boolean changed = false;
        profile.lock().lock();
        try {
            int eq = profile.millenniumEquipped();
            Item item = Millennium.itemAt(profile.millenniumOrder(), slot);    // celui rangé à cet emplacement
            boolean in = (eq & item.bit()) != 0;
            Item held = null;
            for (Item i : Item.values()) if (carried.getItem() == YgoItems.MILLENNIUM[i.ordinal()]) held = i;
            if (held != null) {
                if ((eq & held.bit()) != 0 || (in && carried.getCount() > 1)) return;   // déjà équipé / pas de place au curseur
                profile.setMillenniumOrder(Millennium.move(profile.millenniumOrder(), held, slot));
                carried.shrink(1);
                menu.setCarried(in ? stack(item) : carried.isEmpty() ? ItemStack.EMPTY : carried);
                profile.setMillenniumMasks(profile.millenniumClaimed(), (eq & ~item.bit()) | held.bit(), profile.millenniumHidden());
                changed = true;
            } else if (in && (profile.millenniumCharged() & item.bit()) == 0 && carried.getItem() == YgoItems.ORICHALCUM) {
                carried.shrink(1);
                menu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
                profile.setMillenniumCharged(profile.millenniumCharged() | item.bit());
                changed = true;
                player.sendSystemMessage(Component.translatable("ygocraft.millennium.charged",
                        Component.translatable("item.ygocraft." + item.id)).withStyle(st -> st.withColor(0xFFD54F)));
            } else if (in && carried.isEmpty()) {
                menu.setCarried(stack(item));
                profile.setMillenniumMasks(profile.millenniumClaimed(), eq & ~item.bit(), profile.millenniumHidden());
                changed = true;
            }
        } finally {
            profile.lock().unlock();
        }
        if (!changed) return;
        menu.broadcastChanges();
        applyEffects(player);
    }

    // ------------------------------------------------------------------ effets

    private record EffectSpec(Holder<MobEffect> effect, int amplifier) {}

    private static EffectSpec spec(Millennium.Effect e) {
        return switch (e) {
            case NO_FALL_DAMAGE -> new EffectSpec(com.ygocraft.mod.effect.YgoEffects.NO_FALL_DAMAGE, 0);   // icône ; ALLOW_DAMAGE annule la chute
            case SATURATION -> new EffectSpec(MobEffects.SATURATION, 0);
            case FIRE_RESISTANCE -> new EffectSpec(MobEffects.FIRE_RESISTANCE, 0);
            case HASTE_II -> new EffectSpec(MobEffects.HASTE, 1);
            case SPEED_II -> new EffectSpec(MobEffects.SPEED, 1);
            case DOLPHINS_GRACE -> new EffectSpec(MobEffects.DOLPHINS_GRACE, 0);
            case WATER_BREATHING -> new EffectSpec(MobEffects.WATER_BREATHING, 0);
        };
    }

    /** Effets infinis des objets équipés ; ceux d'un objet retiré disparaissent (seulement les nôtres : infinis et discrets). */
    public static void applyEffects(ServerPlayer p) {
        PlayerProfile profile = profile(p);
        if (profile == null) return;
        int eq = profile.millenniumEquipped() & profile.millenniumCharged();     // déchargé : pas d'effet
        for (Item item : Item.values()) {
            EffectSpec s = spec(item.effect);
            MobEffectInstance cur = p.getEffect(s.effect());
            if ((eq & item.bit()) != 0) {
                boolean ours = cur != null && cur.isInfiniteDuration() && cur.isAmbient();
                if (ours && cur.getAmplifier() == s.amplifier()) continue;
                if (cur != null && !ours && cur.getAmplifier() > s.amplifier()) continue;   // potion plus forte : on la laisse
                p.addEffect(new MobEffectInstance(s.effect(), MobEffectInstance.INFINITE_DURATION, s.amplifier(), true, false, true));
            } else if (cur != null && cur.isInfiniteDuration() && cur.isAmbient()) {
                p.removeEffect(s.effect());
            }
        }
    }

    // ------------------------------------------------------------------ état et affichage

    public static void sendState(ServerPlayer p) {
        PlayerProfile profile = profile(p);
        if (profile == null) return;
        List<Long> stats = new ArrayList<>();
        int claimed, equipped, hidden, charged, order;
        profile.lock().lock();
        try {
            for (long v : profile.millenniumStats()) stats.add(v);
            claimed = profile.millenniumClaimed();
            equipped = profile.millenniumEquipped();
            hidden = profile.millenniumHidden();
            charged = profile.millenniumCharged();
            order = profile.millenniumOrder();
        } finally {
            profile.lock().unlock();
        }
        YgoNetworking.send(p, new Message.MillenniumState(stats, claimed, equipped, hidden, charged, order));
    }

    private static Map<String, Integer> shown(MinecraftServer server) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerProfile profile = profile(p);
            if (profile == null || p.isSpectator()) continue;
            int mask = profile.millenniumEquipped() & ~profile.millenniumHidden();
            if (mask != 0) out.put(p.getUUID().toString(), mask);
        }
        return out;
    }

    private static Message.MillenniumWearers wearers(MinecraftServer server) {
        List<Message.MillenniumWearer> list = new ArrayList<>();
        shown(server).forEach((u, m) -> list.add(new Message.MillenniumWearer(u, m)));
        return new Message.MillenniumWearers(list);
    }

    public static void broadcastWearersIfChanged(MinecraftServer server) {
        Map<String, Integer> now = shown(server);
        if (now.equals(lastShown)) return;
        lastShown = now;
        Message.MillenniumWearers msg = wearers(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) YgoNetworking.send(p, msg);
    }
}
