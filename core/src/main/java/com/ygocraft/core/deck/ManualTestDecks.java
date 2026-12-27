package com.ygocraft.core.deck;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.engine.card.CardData;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Decks de {@code /decktest give} : les cartes qui restent à essayer à la main ({@code test_decks.json}). */
public final class ManualTestDecks {
    private ManualTestDecks() {}

    /** Les decks d'un joueur sont numérotés « d1 », « d2 »… : ce préfixe ne peut venir que de la commande. */
    static final String ID_PREFIX = "test-";

    /** @param tries ce qu'il faut essayer ; @param cards nom anglais → exemplaires */
    public record Entry(String name, List<String> tries, Map<String, Integer> cards) {}

    public static List<Entry> parse(Reader json) {
        List<Entry> out = new ArrayList<>();
        for (JsonElement e : JsonParser.parseReader(json).getAsJsonObject().getAsJsonArray("decks")) {
            JsonObject o = e.getAsJsonObject();
            Map<String, Integer> cards = new LinkedHashMap<>();
            o.getAsJsonObject("cards").entrySet().forEach(c -> cards.put(c.getKey(), c.getValue().getAsInt()));
            out.add(new Entry(o.get("name").getAsString(),
                    o.getAsJsonArray("try").asList().stream().map(JsonElement::getAsString).toList(), cards));
        }
        return List.copyOf(out);
    }

    /** @throws IllegalArgumentException si une carte citée n'existe pas dans le catalogue */
    public static List<Deck> build(CardCatalog catalog, List<Entry> entries) {
        Map<String, CardData> byName = new HashMap<>();
        catalog.sets().forEach(s -> catalog.printingsInSet(s.code()).forEach(p -> catalog.find(p.cardId())
                .ifPresent(c -> byName.putIfAbsent(c.name(), c))));
        List<Deck> out = new ArrayList<>();
        for (Entry e : entries) {
            List<Long> main = new ArrayList<>(), extra = new ArrayList<>();
            e.cards().forEach((name, n) -> {
                CardData c = byName.get(name);
                if (c == null) throw new IllegalArgumentException("Unknown card in test_decks.json: " + name);
                for (int i = 0; i < n; i++) (c.isExtraDeck() ? extra : main).add(c.id());
            });
            out.add(new Deck(ID_PREFIX + (out.size() + 1), e.name(), main, extra, List.of()));
        }
        return out;
    }

    /**
     * Remplace les anciens decks de test du joueur par {@code decks} et complète sa collection avec leurs cartes.
     * @return {@code null}, ou une clé d'erreur (rien n'est alors changé)
     */
    public static String give(PlayerProfile p, List<Deck> decks) {
        p.lock().lock();
        try {
            List<String> old = p.decks().keySet().stream().filter(id -> id.startsWith(ID_PREFIX)).toList();
            if (p.decks().size() - old.size() + decks.size() > PlayerProfile.MAX_DECKS) return "ygocraft.deck.error.too_many";
            old.forEach(p::removeDeck);
            for (Deck d : decks) {
                d.copiesById().forEach((id, n) -> { if (p.count(id) < n) p.addCards(id, n - p.count(id)); });
                p.putDeck(d);
            }
            if (p.activeDeckId() != null && !p.decks().containsKey(p.activeDeckId()))
                p.setActiveDeck(p.decks().keySet().stream().findFirst().orElse(null));
            return null;
        } finally {
            p.lock().unlock();
        }
    }

    /**
     * Un deck de test non modifié ignore la banlist et les dates de déblocage : il sert justement à essayer des cartes
     * pas encore débloquées. Modifié (ou périmé après une mise à jour), il redevient un deck comme les autres.
     */
    public static void relax(Deck deck, List<DeckProblem> problems, CardCatalog catalog, List<Entry> entries) {
        if (problems.isEmpty() || !deck.id().startsWith(ID_PREFIX) || !deck.side().isEmpty()) return;
        if (build(catalog, entries).stream().noneMatch(d -> d.copiesById().equals(deck.copiesById()))) return;
        problems.removeIf(p -> switch (p.code()) {
            case NOT_UNLOCKED, FORBIDDEN, BANLIST_LIMIT_EXCEEDED, TYPE_BANNED -> true;
            default -> false;
        });
    }
}
