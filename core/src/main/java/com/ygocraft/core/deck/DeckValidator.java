package com.ygocraft.core.deck;

import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.deck.DeckProblem.Code;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.core.rules.DeckRules;
import com.ygocraft.core.rules.UnlockPolicy;
import com.ygocraft.engine.card.CardData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToIntFunction;

/**
 * Valide un deck AVANT tout duel (et à l'enregistrement dans le deck builder).
 * Renvoie la liste complète des problèmes (vide = deck valide), jamais un simple booléen.
 * Des règles supplémentaires peuvent être ajoutées par l'API (événement DECK_VALIDATE).
 */
public final class DeckValidator {
    private final CardCatalog catalog;
    private final DeckRules rules;
    private final Banlist banlist;
    private final UnlockPolicy unlock;
    private final java.util.function.BiConsumer<Deck, List<DeckProblem>> extraRules;

    public DeckValidator(CardCatalog catalog, DeckRules rules, Banlist banlist, UnlockPolicy unlock) {
        this(catalog, rules, banlist, unlock, (d, p) -> {});
    }

    /** @param extraRules règles supplémentaires (formats perso, événement API {@code DECK_VALIDATE}) : ajoutent des problèmes */
    public DeckValidator(CardCatalog catalog, DeckRules rules, Banlist banlist, UnlockPolicy unlock,
                         java.util.function.BiConsumer<Deck, List<DeckProblem>> extraRules) {
        this.extraRules = extraRules;
        this.catalog = catalog;
        this.rules = rules;
        this.banlist = banlist;
        this.unlock = unlock;
    }

    private java.util.Set<com.ygocraft.engine.card.MonsterFrame> bannedTypes = java.util.Set.of();

    /** Types de monstres interdits par le serveur : leurs cartes sont refusées avec le nom du type. */
    public DeckValidator banTypes(java.util.Set<com.ygocraft.engine.card.MonsterFrame> types) {
        bannedTypes = java.util.Set.copyOf(types);
        return this;
    }

    /** @param owned nombre d'exemplaires possédés par carte (collection du joueur) */
    public List<DeckProblem> validate(Deck deck, ToIntFunction<Long> owned) {
        List<DeckProblem> problems = new ArrayList<>();
        int main = deck.main().size();
        if (main < rules.minMain()) problems.add(DeckProblem.deck(Code.MAIN_TOO_SMALL, rules.minMain(), main));
        if (main > rules.maxMain()) problems.add(DeckProblem.deck(Code.MAIN_TOO_LARGE, rules.maxMain(), main));
        if (deck.extra().size() > rules.maxExtra())
            problems.add(DeckProblem.deck(Code.EXTRA_TOO_LARGE, rules.maxExtra(), deck.extra().size()));
        if (deck.side().size() > rules.maxSide())
            problems.add(DeckProblem.deck(Code.SIDE_TOO_LARGE, rules.maxSide(), deck.side().size()));

        for (long id : deck.main().stream().distinct().toList()) {
            catalog.find(id).filter(CardData::isExtraDeck)
                    .ifPresent(c -> problems.add(DeckProblem.card(Code.EXTRA_DECK_CARD_IN_MAIN, id, 0, 1)));
        }
        for (long id : deck.extra().stream().distinct().toList()) {
            catalog.find(id).filter(c -> !c.isExtraDeck())
                    .ifPresent(c -> problems.add(DeckProblem.card(Code.MAIN_DECK_CARD_IN_EXTRA, id, 0, 1)));
        }

        // 3 exemplaires et banlist : toutes les illustrations d'une carte ensemble ; possession : version par version
        // … et les cartes de même nom (« name is always treated as "X" ») ensemble
        Map<String, Integer> byName = new java.util.LinkedHashMap<>();
        Map<String, Long> shown = new java.util.HashMap<>();                    // carte citée dans le problème : X si présente
        deck.copiesById().forEach((id, n) -> catalog.find(catalog.ruleId(id)).ifPresent(c -> {
            String name = CardCatalog.limitName(c);
            byName.merge(name, n, Integer::sum);
            if (c.name().equals(name)) shown.put(name, c.id());
            else shown.putIfAbsent(name, c.id());
        }));                                                                    // carte inconnue : signalée ci-dessous
        Map<String, Integer> nameLimits = catalog.nameLimits(banlist);
        for (Map.Entry<String, Integer> e : byName.entrySet()) {
            long id = shown.get(e.getKey());
            int copies = e.getValue();
            if (copies > rules.maxCopies())
                problems.add(DeckProblem.card(Code.TOO_MANY_COPIES, id, rules.maxCopies(), copies));
            int banMax = Math.min(nameLimits.getOrDefault(e.getKey(), rules.maxCopies()), rules.maxCopies());
            var type = com.ygocraft.core.config.ServerConfig.bannedType(catalog.find(id).get(), bannedTypes);
            if (type != null) problems.add(DeckProblem.card(Code.TYPE_BANNED, id, type.ordinal(), copies));
            else if (banMax == 0) problems.add(DeckProblem.card(Code.FORBIDDEN, id, 0, copies));
            else if (copies > banMax) problems.add(DeckProblem.card(Code.BANLIST_LIMIT_EXCEEDED, id, banMax, copies));
        }

        for (Map.Entry<Long, Integer> e : deck.copiesById().entrySet()) {
            long id = e.getKey();
            int copies = e.getValue();
            Optional<CardData> card = catalog.find(id);
            if (card.isEmpty()) { problems.add(DeckProblem.card(Code.UNKNOWN_CARD, id, 0, copies)); continue; }
            int have = owned.applyAsInt(id);
            if (copies > have) problems.add(DeckProblem.card(Code.NOT_ENOUGH_OWNED, id, have, copies));
            if (rules.requireUnlocked() && !unlock.isCardUnlocked(id, catalog))
                problems.add(DeckProblem.card(Code.NOT_UNLOCKED, id, 0, copies));
        }
        extraRules.accept(deck, problems);
        return problems;
    }
}
