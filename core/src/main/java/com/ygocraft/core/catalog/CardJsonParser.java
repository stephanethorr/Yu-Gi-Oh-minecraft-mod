package com.ygocraft.core.catalog;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;

import java.io.Reader;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lecture des fichiers JSON de datapack ({@code cards/*.json}, {@code sets/*.json}).
 * Gson est fourni par Minecraft à l'exécution. Les noms/textes moteur sont en anglais
 * (langue de référence) ; les traductions sont affichées côté client.
 * Toute erreur lève {@link IllegalArgumentException} avec le contexte (fichier + carte).
 */
public final class CardJsonParser {
    private CardJsonParser() {}

    public static final int SUPPORTED_FORMAT = 1;

    /** @param names noms de chaque carte dans toutes les langues du fichier (en, fr…), pour la recherche */
    public record ParsedCards(String setCode, List<CardData> cards, List<CardPrinting> printings,
                              java.util.Map<Long, List<String>> names, java.util.Map<Long, List<String>> texts) {
        public ParsedCards(String setCode, List<CardData> cards, List<CardPrinting> printings) {
            this(setCode, cards, printings, java.util.Map.of(), java.util.Map.of());
        }
    }

    public static ParsedCards parseCards(Reader reader, String source) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        checkFormat(root, source);
        String set = root.get("set").getAsString();
        List<CardData> cards = new ArrayList<>();
        List<CardPrinting> printings = new ArrayList<>();
        java.util.Map<Long, List<String>> names = new java.util.HashMap<>();
        java.util.Map<Long, List<String>> texts = new java.util.HashMap<>();
        for (JsonElement el : root.getAsJsonArray("cards")) {
            JsonObject c = el.getAsJsonObject();
            long id = c.get("id").getAsLong();
            try {
                cards.add(parseCard(c));
                printings.add(new CardPrinting(id, set, c.get("set_number").getAsString(), c.get("rarity").getAsString()));
                List<String> all = new ArrayList<>();
                for (var n : c.getAsJsonObject("name").entrySet()) if (n.getValue().isJsonPrimitive()) all.add(n.getValue().getAsString());
                names.put(id, List.copyOf(all));
                texts.put(id, c.getAsJsonObject("text").entrySet().stream().filter(t -> t.getValue().isJsonPrimitive())
                        .map(t -> t.getValue().getAsString()).toList());
            } catch (RuntimeException e) {
                throw new IllegalArgumentException(source + ": card " + id + ": " + e.getMessage(), e);
            }
        }
        return new ParsedCards(set, cards, printings, java.util.Map.copyOf(names), java.util.Map.copyOf(texts));
    }


    private static int intOr(JsonObject o, String key, int fallback) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsInt() : fallback;
    }

    public static CardData parseCard(JsonObject c) {
        long version = c.get("id").getAsLong();
        if (!c.has("alias")) return parse(c, version);
        return parse(c, c.get("alias").getAsLong()).withArt(version);
    }

    private static CardData parse(JsonObject c, long id) {
        String name = c.getAsJsonObject("name").get("en").getAsString();
        String text = c.getAsJsonObject("text").get("en").getAsString();
        return switch (c.get("kind").getAsString()) {
            case "monster" -> {
                Set<MonsterAbility> abilities = EnumSet.noneOf(MonsterAbility.class);
                JsonArray abs = c.has("abilities") ? c.getAsJsonArray("abilities") : new JsonArray();
                for (JsonElement a : abs) abilities.add(MonsterAbility.valueOf(upper(a.getAsString())));
                Set<com.ygocraft.engine.card.LinkArrow> arrows = EnumSet.noneOf(com.ygocraft.engine.card.LinkArrow.class);
                if (c.has("link_arrows"))
                    for (JsonElement a : c.getAsJsonArray("link_arrows")) arrows.add(com.ygocraft.engine.card.LinkArrow.valueOf(upper(a.getAsString())));
                java.util.List<Long> materials = new java.util.ArrayList<>();
                if (c.has("materials")) for (JsonElement a : c.getAsJsonArray("materials")) materials.add(a.getAsLong());
                MonsterData m = new MonsterData(MonsterFrame.valueOf(upper(c.get("frame").getAsString())), abilities,
                        Attribute.valueOf(upper(c.get("attribute").getAsString())), MonsterRace.parse(c.get("race").getAsString()),
                        intOr(c, "level", 0), c.get("atk").getAsInt(), intOr(c, "def", 0),
                        intOr(c, "rank", 0), intOr(c, "link_rating", 0), arrows, intOr(c, "scale", 0),
                        materials, intOr(c, "material_count", 0));
                yield CardData.monster(id, name, m, text);
            }
            case "spell" -> CardData.spell(id, name, SpellType.valueOf(upper(c.get("spell_type").getAsString())), text);
            case "trap" -> CardData.trap(id, name, TrapType.valueOf(upper(c.get("trap_type").getAsString())), text);
            default -> throw new IllegalArgumentException("unknown kind " + c.get("kind"));
        };
    }

    public static CardSetInfo parseSet(Reader reader, String source) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        checkFormat(root, source);
        return new CardSetInfo(root.get("code").getAsString(), root.getAsJsonObject("name").get("en").getAsString(),
                LocalDate.parse(root.get("release_date").getAsString()),
                root.has("category") ? root.get("category").getAsString() : CardSetInfo.CLASSIC,
                root.has("card_count") ? root.get("card_count").getAsInt() : 0);
    }

    private static void checkFormat(JsonObject root, String source) {
        int format = root.has("format") ? root.get("format").getAsInt() : 0;
        if (format != SUPPORTED_FORMAT)
            throw new IllegalArgumentException(source + ": unsupported format " + format + " (expected " + SUPPORTED_FORMAT + ")");
    }

    private static String upper(String s) { return s.trim().toUpperCase(Locale.ROOT).replace('-', '_'); }
}
