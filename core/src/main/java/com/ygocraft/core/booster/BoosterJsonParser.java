package com.ygocraft.core.booster;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lecture des fichiers {@code rarities/*.json} et {@code boosters/*.json} des datapacks. */
public final class BoosterJsonParser {
    private BoosterJsonParser() {}

    public static Map<String, RarityDefinition> parseRarities(Reader reader) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        Map<String, RarityDefinition> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("rarities").entrySet()) {
            JsonObject r = e.getValue().getAsJsonObject();
            out.put(e.getKey(), new RarityDefinition(e.getKey(),
                    r.has("pull_as") ? r.get("pull_as").getAsString() : null,
                    r.has("card_weight") ? r.get("card_weight").getAsDouble() : 1.0,
                    r.has("sort") ? r.get("sort").getAsInt() : 0,
                    r.has("color") ? r.get("color").getAsString() : "#FFFFFF"));
        }
        return out;
    }

    /** @param id identifiant du booster (ex. "ygocraft:lob_classic", dérivé du chemin du fichier) */
    public static BoosterDefinition parseBooster(String id, Reader reader) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        List<String> sets = new ArrayList<>();
        root.getAsJsonArray("sets").forEach(s -> sets.add(s.getAsString()));
        List<BoosterDefinition.Slot> slots = new ArrayList<>();
        for (JsonElement el : root.getAsJsonArray("slots")) {
            JsonObject s = el.getAsJsonObject();
            Map<String, Integer> weights = new LinkedHashMap<>();
            s.getAsJsonObject("weights").entrySet().forEach(w -> weights.put(w.getKey(), w.getValue().getAsInt()));
            slots.add(new BoosterDefinition.Slot(s.get("count").getAsInt(), weights));
        }
        JsonObject name = root.getAsJsonObject("name");
        return new BoosterDefinition(id, name.get("en").getAsString(), root.get("category").getAsString(),
                root.get("price").getAsLong(), sets, slots, root.has("image_url") ? root.get("image_url").getAsString() : "");
    }
}
