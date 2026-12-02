package com.ygocraft.core.deck;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongFunction;

/**
 * Ordre d'affichage de la liste d'un deck (constructeur de deck) : Monstres, puis Magies, puis Pièges, chaque groupe
 * avec son nombre de cartes ; les Monstres par Niveau décroissant puis par nom, les Magies et Pièges par nom. Les
 * exemplaires d'une même carte forment une seule ligne. Pur Java (testé sans Minecraft).
 */
public final class DeckListGroups {
    private DeckListGroups() {}

    public enum Group { MONSTERS, SPELLS, TRAPS }

    /** Ce que l'écran sait d'une carte ({@code null} = inconnue : rangée avec les monstres, à la fin). */
    public record Card(Group group, int level, String name) {}

    public record Row(long cardId, int copies) {}

    public record Section(Group group, int count, List<Row> rows) {}

    public static List<Section> group(List<Long> ids, LongFunction<Card> info) {
        Map<Long, Integer> copies = new LinkedHashMap<>();
        for (long id : ids) copies.merge(id, 1, Integer::sum);
        Map<Group, List<Long>> byGroup = new EnumMap<>(Group.class);
        Map<Long, Card> known = new LinkedHashMap<>();
        for (long id : copies.keySet()) {
            Card c = info.apply(id);
            if (c == null) c = new Card(Group.MONSTERS, -1, "￿" + id);   // inconnue : en fin de groupe
            known.put(id, c);
            byGroup.computeIfAbsent(c.group(), g -> new ArrayList<>()).add(id);
        }
        Comparator<Long> byName = Comparator.comparing((Long id) -> known.get(id).name(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(id -> id);
        List<Section> out = new ArrayList<>();
        for (Group g : Group.values()) {
            List<Long> list = byGroup.get(g);
            if (list == null) continue;
            list.sort(g == Group.MONSTERS
                    ? Comparator.comparing((Long id) -> -known.get(id).level()).thenComparing(byName) : byName);
            int count = 0;
            List<Row> rows = new ArrayList<>();
            for (long id : list) { rows.add(new Row(id, copies.get(id))); count += copies.get(id); }
            out.add(new Section(g, count, List.copyOf(rows)));
        }
        return List.copyOf(out);
    }

    /** Groupe d'une carte d'après son type ({@code "monster"}, {@code "spell"}, {@code "trap"}). */
    public static Group groupOf(String kind) {
        return switch (kind == null ? "" : kind) {
            case "spell" -> Group.SPELLS;
            case "trap" -> Group.TRAPS;
            default -> Group.MONSTERS;
        };
    }
}
