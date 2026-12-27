package com.ygocraft.mod.collection;

import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckEditor;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.deck.DeckValidator;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.network.YgoNetworking;
import com.ygocraft.mod.profile.ProfileManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Onglet « Decks » du Classeur : applique les {@link Message.DeckEdit} du client via {@link DeckEditor}
 * (sous le verrou du profil) et renvoie l'état complet des decks avec les problèmes du {@link DeckValidator}.
 * Thread serveur ; aucune I/O (le profil est marqué « sale » et sauvegardé par {@link ProfileManager}).
 */
public final class DeckService {
    private DeckService() {}

    /** Decks de {@code /decktest give} livrés avec cette version du mod. */
    public static final List<com.ygocraft.core.deck.ManualTestDecks.Entry> TEST_DECKS = readTestDecks();

    private static List<com.ygocraft.core.deck.ManualTestDecks.Entry> readTestDecks() {
        try (var in = new java.io.InputStreamReader(java.util.Objects.requireNonNull(
                DeckService.class.getResourceAsStream("/ygocraft/test_decks.json")), java.nio.charset.StandardCharsets.UTF_8)) {
            return com.ygocraft.core.deck.ManualTestDecks.parse(in);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Validateur construit avec la config serveur du moment (banlist, déblocages, règles de deck). */
    public static DeckValidator validator() { return validator(null); }

    /** Validateur pour ce joueur : les règles ajoutées par d'autres mods (événement DECK_VALIDATE) s'appliquent. */
    public static DeckValidator validator(java.util.UUID player) { return validator(player, false); }

    /** @param ignoreBanlist duel organisé qui remplace la liste du serveur (API) */
    public static DeckValidator validator(java.util.UUID player, boolean ignoreBanlist) {
        ServerConfig cfg = ServerConfigLoader.get();
        Banlist banlist = ignoreBanlist ? Banlist.NONE : cfg.effectiveBanlist(CardDataReloader.catalog());
        var types = ignoreBanlist ? java.util.Set.<com.ygocraft.engine.card.MonsterFrame>of() : cfg.effectiveBannedTypes();
        return new DeckValidator(CardDataReloader.catalog(), cfg.deckRules(), banlist, com.ygocraft.mod.config.ServerConfigLoader.unlockPolicy(),
                (deck, problems) -> {
                    com.ygocraft.core.deck.ManualTestDecks.relax(deck, problems, CardDataReloader.catalog(), TEST_DECKS);
                    com.ygocraft.mod.api.YgoEvents.DECK_VALIDATE.invoker().validate(player, deck, problems);
                }).banTypes(types);
    }

    public static void onEdit(ServerPlayer player, Message.DeckEdit edit) {
        PlayerProfile profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        if (profile == null) {
            player.sendSystemMessage(Component.translatable("ygocraft.command.error.profile_loading"));
            return;
        }
        DeckEditor editor = new DeckEditor(CardDataReloader.catalog(), ServerConfigLoader.get().deckRules());
        String selected = edit.deckId();
        String error = null;
        switch (edit.op()) {
            case OPEN -> { }
            case CREATE, DUPLICATE -> {
                DeckEditor.Result r = edit.op() == Message.DeckOp.CREATE
                        ? editor.create(profile, edit.name()) : editor.duplicate(profile, edit.deckId());
                if (r.ok()) selected = r.deckId(); else error = r.errorKey();
            }
            case RENAME -> error = editor.rename(profile, edit.deckId(), edit.name());
            case SET_COVER -> error = editor.setCover(profile, edit.deckId(), edit.cardId());
            case DELETE -> {
                error = editor.delete(profile, edit.deckId());
                if (error == null) selected = "";
            }
            case SET_ACTIVE -> error = editor.setActive(profile, edit.deckId());
            case ADD_CARD -> error = editor.addCard(profile, edit.deckId(), edit.cardId(), edit.section());
            case REMOVE_CARD -> error = editor.removeCard(profile, edit.deckId(), edit.cardId(), edit.section());
            case IMPORT -> {                                     // code collé depuis le presse-papiers
                error = DeckShareService.importCode(player, edit.name());
                if (error == null) selected = DeckShareService.lastImported.getOrDefault(player.getUUID(), selected);
            }
        }
        YgoNetworking.send(player, state(profile, selected, error));
    }

    /** Deck actif choisi hors du Classeur (API) : sous verrou dans {@link DeckEditor}, puis client resynchronisé. */
    public static String setActive(ServerPlayer player, PlayerProfile profile, String deckId) {
        String error = new DeckEditor(CardDataReloader.catalog(), ServerConfigLoader.get().deckRules()).setActive(profile, deckId);
        if (error == null) YgoNetworking.send(player, state(profile, "", null));
        return error;
    }

    /** État envoyé au client ; si {@code selected} est vide ou inconnu : deck actif, sinon le premier deck. */
    static Message.DeckState state(PlayerProfile p, String selected, String error) {
        DeckValidator validator = validator(p.uuid());
        List<Deck> decks;
        String active;
        Map<Long, Integer> owned = new HashMap<>();
        p.lock().lock();
        try {
            decks = List.copyOf(p.decks().values());
            active = p.activeDeckId();
            for (Deck d : decks) for (long id : d.copiesById().keySet()) owned.put(id, p.count(id));
        } finally {
            p.lock().unlock();
        }
        String wanted = selected;
        if (wanted == null || decks.stream().noneMatch(d -> d.id().equals(wanted)))
            selected = decks.stream().anyMatch(d -> d.id().equals(active)) ? active : decks.isEmpty() ? "" : decks.getFirst().id();
        List<Message.DeckSummary> summaries = new ArrayList<>();
        Deck shown = null;
        List<DeckProblem> problems = List.of();
        for (Deck d : decks) {
            List<DeckProblem> pr = validator.validate(d, id -> owned.getOrDefault(id, 0));
            summaries.add(new Message.DeckSummary(d.id(), d.name(), d.main().size(), d.extra().size(), d.side().size(), pr.isEmpty(),
                    d.displayedCover()));
            if (d.id().equals(selected)) { shown = d; problems = pr; }
        }
        return new Message.DeckState(summaries, active, selected,
                shown == null ? List.of() : shown.main(), shown == null ? List.of() : shown.extra(),
                shown == null ? List.of() : shown.side(), problems, error);
    }

    /** Lignes de chat traduisibles décrivant les problèmes d'un deck (refus de duel). */
    public static List<Component> describe(Deck deck, List<DeckProblem> problems) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("ygocraft.deck.invalid", deck.name()));
        for (DeckProblem pr : problems) {
            Component line = pr.cardId() == 0
                    ? Component.translatable(pr.code().translationKey(), pr.expected(), pr.actual())
                    : Component.translatable(pr.code().translationKey(), CardDataReloader.catalog().find(pr.cardId())
                            .map(c -> c.name()).orElse(Long.toString(pr.cardId())),
                            pr.code() == DeckProblem.Code.TYPE_BANNED ? Component.translatable(pr.typeKey()) : pr.expected(), pr.actual());
            lines.add(Component.literal(" • ").append(line));
        }
        return lines;
    }
}
