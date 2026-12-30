package com.ygocraft.core.deck;

import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.rules.DeckRules;
import com.ygocraft.engine.card.CardData;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Gestionnaire de decks du Classeur (serveur) : créer, renommer, dupliquer, supprimer, choisir le deck actif,
 * ajouter / retirer des cartes. Toutes les mutations se font sous {@link PlayerProfile#lock()}.
 *
 * <p>L'éditeur refuse d'emblée ce qui est impossible à corriger plus tard (plus d'exemplaires que possédés ou que
 * la limite de copies, section pleine, carte inconnue). Ce qui dépend de la config serveur et peut changer
 * (banlist, déblocages, taille minimale) est laissé au {@link DeckValidator}, dont les problèmes sont affichés.</p>
 *
 * <p>Chaque opération renvoie {@code null} si elle a réussi, sinon une clé de traduction {@code ygocraft.deck.error.…}.</p>
 */
public final class DeckEditor {
    public static final int MAX_NAME = 32;

    /** Section ciblée par un ajout / retrait. Un ajout en MAIN d'une carte d'Extra Deck va dans l'EXTRA. */
    public enum Section { MAIN, EXTRA, SIDE }

    private final CardCatalog catalog;
    private final DeckRules rules;

    public DeckEditor(CardCatalog catalog, DeckRules rules) {
        this.catalog = catalog;
        this.rules = rules;
    }

    /** Nom nettoyé (espaces, caractères de contrôle, longueur) ; {@code null} si vide. */
    public static String cleanName(String raw) {
        if (raw == null) return null;
        StringBuilder sb = new StringBuilder();
        raw.codePoints().filter(c -> !Character.isISOControl(c)).forEach(sb::appendCodePoint);
        String s = sb.toString().strip().replaceAll("\\s+", " ");
        if (s.codePointCount(0, s.length()) > MAX_NAME) s = s.substring(0, s.offsetByCodePoints(0, MAX_NAME)).strip();
        return s.isEmpty() ? null : s;
    }

    /** Crée un deck vide (il ne devient pas actif : voir {@link #setActive}). */
    public Result create(PlayerProfile p, String name) {
        p.lock().lock();
        try {
            if (p.decks().size() >= PlayerProfile.MAX_DECKS) return Result.error("ygocraft.deck.error.too_many");
            String clean = cleanName(name);
            if (clean == null) clean = defaultName(p);
            String id = newId(p);
            p.putDeck(Deck.empty(id, uniqueName(p, clean, null)));
            return Result.ok(id);
        } finally {
            p.lock().unlock();
        }
    }

    public Result duplicate(PlayerProfile p, String deckId) {
        p.lock().lock();
        try {
            Deck d = p.decks().get(deckId);
            if (d == null) return Result.error("ygocraft.deck.error.unknown");
            if (p.decks().size() >= PlayerProfile.MAX_DECKS) return Result.error("ygocraft.deck.error.too_many");
            String id = newId(p);
            p.putDeck(new Deck(id, uniqueName(p, d.name(), null), d.main(), d.extra(), d.side(), d.coverCardId()));
            return Result.ok(id);
        } finally {
            p.lock().unlock();
        }
    }

    /** Carte qu'il manque pour importer un deck : il en faut {@code needed}, le joueur en a {@code owned}. */
    public record Missing(long cardId, int needed, int owned) {}

    /** Résultat d'un import : le nouveau deck, ou une erreur (avec les cartes manquantes s'il en manque). */
    public record ImportResult(String deckId, String errorKey, List<Missing> missing) {
        public ImportResult {
            missing = List.copyOf(missing);
        }

        public boolean ok() { return errorKey == null; }

        static ImportResult error(String key) { return new ImportResult(null, key, List.of()); }
    }

    /**
     * Importe un deck partagé ({@link DeckCode}) comme NOUVEAU deck (jamais actif d'office). Refusé en bloc si une
     * carte est inconnue, s'il y a plus d'exemplaires d'une carte que la règle ne le permet, si une section déborde,
     * ou si le joueur ne possède pas chaque carte en assez d'exemplaires (liste des manquantes renvoyée). Les cartes
     * d'Extra Deck rangées en Main (et inversement) sont remises dans la bonne section. La banlist et les déblocages
     * sont ensuite signalés comme pour tout deck ({@link DeckValidator}).
     */
    public ImportResult importDeck(PlayerProfile p, DeckCode.Parsed code) {
        if (code.size() == 0) return ImportResult.error("ygocraft.deck.error.import_empty");
        List<Long> main = new ArrayList<>(), extra = new ArrayList<>(), side = new ArrayList<>(code.side());
        for (long id : concat(code.main(), code.extra())) {
            Optional<CardData> card = catalog.find(id);
            if (card.isEmpty()) return ImportResult.error("ygocraft.deck.error.import_unknown_card");
            (card.get().isExtraDeck() ? extra : main).add(id);
        }
        for (long id : side) if (catalog.find(id).isEmpty()) return ImportResult.error("ygocraft.deck.error.import_unknown_card");
        if (main.size() > rules.maxMain() || extra.size() > rules.maxExtra() || side.size() > rules.maxSide())
            return ImportResult.error("ygocraft.deck.error.section_full");
        java.util.Map<Long, Integer> copies = new java.util.TreeMap<>();
        for (long id : concat(main, extra, side)) copies.merge(id, 1, Integer::sum);
        java.util.Map<String, Integer> byCard = new java.util.HashMap<>();
        copies.forEach((id, n) -> byCard.merge(limitName(id), n, Integer::sum));
        if (byCard.values().stream().anyMatch(c -> c > rules.maxCopies())) return ImportResult.error("ygocraft.deck.error.max_copies");
        p.lock().lock();
        try {
            List<Missing> missing = new ArrayList<>();
            copies.forEach((id, n) -> { if (p.count(id) < n) missing.add(new Missing(id, n, p.count(id))); });
            if (!missing.isEmpty()) return new ImportResult(null, "ygocraft.deck.error.import_missing", missing);
            if (p.decks().size() >= PlayerProfile.MAX_DECKS) return ImportResult.error("ygocraft.deck.error.too_many");
            String clean = cleanName(code.name());
            String id = newId(p);
            p.putDeck(new Deck(id, uniqueName(p, clean == null ? "Imported deck" : clean, null), main, extra, side));
            return new ImportResult(id, null, List.of());
        } finally {
            p.lock().unlock();
        }
    }

    @SafeVarargs
    private static List<Long> concat(List<Long>... lists) {
        List<Long> all = new ArrayList<>();
        for (List<Long> l : lists) all.addAll(l);
        return all;
    }

    /** Carte de couverture : une carte du deck (0 = revenir à la couverture automatique). */
    public String setCover(PlayerProfile p, String deckId, long cardId) {
        p.lock().lock();
        try {
            Deck d = p.decks().get(deckId);
            if (d == null) return "ygocraft.deck.error.unknown";
            if (cardId != 0 && !d.copiesById().containsKey(cardId)) return "ygocraft.deck.error.cover_not_in_deck";
            p.putDeck(d.withCover(cardId));
            return null;
        } finally {
            p.lock().unlock();
        }
    }

    public String rename(PlayerProfile p, String deckId, String name) {
        p.lock().lock();
        try {
            Deck d = p.decks().get(deckId);
            if (d == null) return "ygocraft.deck.error.unknown";
            String clean = cleanName(name);
            if (clean == null) return "ygocraft.deck.error.name_empty";
            p.putDeck(d.withName(uniqueName(p, clean, deckId)));
            return null;
        } finally {
            p.lock().unlock();
        }
    }

    /** Supprime le deck ; si c'était le deck actif, le premier deck restant devient actif. */
    public String delete(PlayerProfile p, String deckId) {
        p.lock().lock();
        try {
            if (!p.decks().containsKey(deckId)) return "ygocraft.deck.error.unknown";
            p.removeDeck(deckId);
            if (deckId.equals(p.activeDeckId()))
                p.setActiveDeck(p.decks().keySet().stream().findFirst().orElse(null));
            return null;
        } finally {
            p.lock().unlock();
        }
    }

    /** Choisit le deck utilisé en duel ; {@code deckId} vide = aucun (deck de prêt aléatoire). */
    public String setActive(PlayerProfile p, String deckId) {
        p.lock().lock();
        try {
            if (deckId == null || deckId.isEmpty()) {
                p.setActiveDeck(null);
                return null;
            }
            if (!p.decks().containsKey(deckId)) return "ygocraft.deck.error.unknown";
            p.setActiveDeck(deckId);
            return null;
        } finally {
            p.lock().unlock();
        }
    }

    /** Ajoute un exemplaire. Une carte d'Extra Deck demandée en MAIN va dans l'EXTRA (et inversement). */
    public String addCard(PlayerProfile p, String deckId, long cardId, Section section) {
        Optional<CardData> card = catalog.find(cardId);
        if (card.isEmpty()) return "ygocraft.deck.error.unknown_card";
        Section target = section == Section.SIDE ? Section.SIDE : card.get().isExtraDeck() ? Section.EXTRA : Section.MAIN;
        p.lock().lock();
        try {
            Deck d = p.decks().get(deckId);
            if (d == null) return "ygocraft.deck.error.unknown";
            int copies = d.copiesById().getOrDefault(cardId, 0);
            if (copies >= p.count(cardId)) return "ygocraft.deck.error.not_owned";
            if (d.copiesById().entrySet().stream().filter(e -> limitName(e.getKey()).equals(limitName(cardId)))
                    .mapToInt(java.util.Map.Entry::getValue).sum() >= rules.maxCopies()) return "ygocraft.deck.error.max_copies";
            List<Long> main = new ArrayList<>(d.main()), extra = new ArrayList<>(d.extra()), side = new ArrayList<>(d.side());
            List<Long> list = switch (target) { case MAIN -> main; case EXTRA -> extra; case SIDE -> side; };
            int max = switch (target) { case MAIN -> rules.maxMain(); case EXTRA -> rules.maxExtra(); case SIDE -> rules.maxSide(); };
            if (list.size() >= max) return "ygocraft.deck.error.section_full";
            list.add(cardId);
            p.putDeck(d.withSections(main, extra, side));
            return null;
        } finally {
            p.lock().unlock();
        }
    }

    /** Retire un exemplaire de la section donnée. */
    public String removeCard(PlayerProfile p, String deckId, long cardId, Section section) {
        p.lock().lock();
        try {
            Deck d = p.decks().get(deckId);
            if (d == null) return "ygocraft.deck.error.unknown";
            List<Long> main = new ArrayList<>(d.main()), extra = new ArrayList<>(d.extra()), side = new ArrayList<>(d.side());
            List<Long> list = switch (section) { case MAIN -> main; case EXTRA -> extra; case SIDE -> side; };
            if (!list.remove(Long.valueOf(cardId))) return "ygocraft.deck.error.not_in_deck";
            p.putDeck(d.withSections(main, extra, side));
            return null;
        } finally {
            p.lock().unlock();
        }
    }

    /** Résultat d'une opération qui crée un deck. */
    public record Result(String deckId, String errorKey) {
        static Result ok(String id) { return new Result(id, null); }
        static Result error(String key) { return new Result(null, key); }
        public boolean ok() { return errorKey == null; }
    }

    // ------------------------------------------------------------------ deck pour un duel

    /** Deck à utiliser en duel : {@code deck} valide, ou {@code problems} non vide, ou aucun deck actif ({@code deck == null}). */
    public record DuelDeckChoice(Deck deck, List<DeckProblem> problems) {
        public boolean hasActiveDeck() { return deck != null; }
        public boolean valid() { return deck != null && problems.isEmpty(); }
    }

    /** Valide le deck actif du joueur (instantané pris sous le verrou, validation hors verrou). */
    public static DuelDeckChoice activeDeckForDuel(PlayerProfile p, DeckValidator validator) {
        Deck deck;
        java.util.Map<Long, Integer> owned;
        p.lock().lock();
        try {
            deck = p.activeDeckId() == null ? null : p.decks().get(p.activeDeckId());
            if (deck == null) return new DuelDeckChoice(null, List.of());
            owned = new java.util.HashMap<>();
            for (long id : deck.copiesById().keySet()) owned.put(id, p.count(id));
        } finally {
            p.lock().unlock();
        }
        return new DuelDeckChoice(deck, validator.validate(deck, id -> owned.getOrDefault(id, 0)));
    }

    // ------------------------------------------------------------------ utilitaires

    private static String newId(PlayerProfile p) {
        for (int i = 1; ; i++) {
            String id = "d" + i;
            if (!p.decks().containsKey(id)) return id;
        }
    }

    private static String defaultName(PlayerProfile p) {
        return "Deck " + (p.decks().size() + 1);
    }

    /** Ajoute « (2) », « (3) »… si un autre deck porte déjà ce nom. */
    private static String uniqueName(PlayerProfile p, String name, String exceptId) {
        String candidate = name;
        for (int n = 2; nameTaken(p, candidate, exceptId); n++) {
            String suffix = " (" + n + ")";
            String base = name.length() + suffix.length() > MAX_NAME ? name.substring(0, MAX_NAME - suffix.length()).strip() : name;
            candidate = base + suffix;
        }
        return candidate;
    }

    private static boolean nameTaken(PlayerProfile p, String name, String exceptId) {
        return p.decks().values().stream().anyMatch(d -> !d.id().equals(exceptId) && d.name().equalsIgnoreCase(name));
    }

    private String limitName(long cardId) {
        return catalog.find(catalog.ruleId(cardId)).map(CardCatalog::limitName).orElse("#" + cardId);
    }

}
