package com.ygocraft.mod.collection;

import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckCode;
import com.ygocraft.core.deck.DeckEditor;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.profile.ProfileManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Partage de decks entre joueurs. {@code /ygo deck share <joueur>} envoie le deck actif : le destinataire reçoit
 * dans le chat [Importer] (crée une copie du deck chez lui, s'il possède toutes les cartes en assez d'exemplaires)
 * et [Copier le code] (code {@link DeckCode} à coller dans le Classeur ou à donner à un autre joueur). Le Classeur
 * a aussi ses boutons Exporter / Importer (presse-papiers). Tout import est revérifié par le serveur.
 */
public final class DeckShareService {
    private DeckShareService() {}

    /** Un partage reste valable 10 minutes. */
    static final long TTL_MS = 10 * 60_000L;

    private record Offer(UUID to, String code, long expiresAt) {}

    private static final Map<String, Offer> OFFERS = new ConcurrentHashMap<>();

    public static String share(ServerPlayer from, ServerPlayer to) {
        PlayerProfile p = ProfileManager.get().online(from.getUUID()).orElse(null);
        if (p == null) return "ygocraft.command.error.profile_loading";
        if (from == to) return "ygocraft.deck.error.share_self";
        Deck deck;
        p.lock().lock();
        try {
            deck = p.activeDeckId() == null ? null : p.decks().get(p.activeDeckId());
        } finally {
            p.lock().unlock();
        }
        if (deck == null) return "ygocraft.deck.error.no_active_deck";
        long now = System.currentTimeMillis();
        OFFERS.values().removeIf(o -> o.expiresAt() < now);
        String token = Long.toString(Math.abs(new java.util.SplittableRandom().nextLong()) % 2_176_782_336L, 36);   // 6 caractères
        String code = DeckCode.encode(deck);
        OFFERS.put(token, new Offer(to.getUUID(), code, now + TTL_MS));
        MutableComponent importButton = Component.translatable("ygocraft.deck.share.import_button").withStyle(s -> s
                .withColor(ChatFormatting.GREEN).withBold(true)
                .withClickEvent(new ClickEvent.RunCommand("/ygo deck accept " + token))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("ygocraft.deck.share.import_hover"))));
        MutableComponent copyButton = Component.translatable("ygocraft.deck.share.copy_button").withStyle(s -> s
                .withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent.CopyToClipboard(code))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("ygocraft.deck.share.copy_hover"))));
        to.sendSystemMessage(Component.translatable("ygocraft.deck.share.received", from.getDisplayName(), deck.name(),
                deck.main().size(), deck.extra().size(), deck.side().size()).withStyle(ChatFormatting.GOLD));
        to.sendSystemMessage(Component.literal(" ").append(importButton).append(Component.literal("  ")).append(copyButton));
        from.sendSystemMessage(Component.translatable("ygocraft.deck.share.sent", deck.name(), to.getDisplayName()));
        return null;
    }

    /** [Importer] cliqué : la copie du deck partagé, si le partage est pour ce joueur et encore valable. */
    public static String accept(ServerPlayer player, String token) {
        Offer o = OFFERS.get(token);
        if (o == null || !o.to().equals(player.getUUID()) || o.expiresAt() < System.currentTimeMillis())
            return "ygocraft.deck.error.share_expired";
        String err = importCode(player, o.code());
        if (err == null) OFFERS.remove(token);
        return err;
    }

    /**
     * Importe un code (ou un .ydk) pour ce joueur, avec le détail des cartes manquantes dans le chat.
     * @return null si importé, sinon la clé de l'erreur
     */
    public static String importCode(ServerPlayer player, String text) {
        PlayerProfile p = ProfileManager.get().online(player.getUUID()).orElse(null);
        if (p == null) return "ygocraft.command.error.profile_loading";
        var parsed = DeckCode.decode(text);
        if (parsed.isEmpty()) return "ygocraft.deck.error.invalid_code";
        DeckEditor.ImportResult r = new DeckEditor(CardDataReloader.catalog(), ServerConfigLoader.get().deckRules())
                .importDeck(p, parsed.get());
        if (!r.ok()) {
            for (DeckEditor.Missing m : r.missing())
                player.sendSystemMessage(Component.literal(" • ").append(Component.translatable("ygocraft.deck.import.missing_card",
                        CardDataReloader.catalog().find(m.cardId()).map(c -> c.name()).orElse(Long.toString(m.cardId())),
                        m.needed(), m.owned())).withStyle(ChatFormatting.RED));
            return r.errorKey();
        }
        String name;
        p.lock().lock();
        try { name = p.decks().get(r.deckId()).name(); } finally { p.lock().unlock(); }
        player.sendSystemMessage(Component.translatable("ygocraft.deck.import.done", name).withStyle(ChatFormatting.GREEN));
        lastImported.put(player.getUUID(), r.deckId());
        return null;
    }

    /** Dernier deck importé par joueur (le Classeur l'affiche après un import). */
    static final Map<UUID, String> lastImported = new ConcurrentHashMap<>();
}
