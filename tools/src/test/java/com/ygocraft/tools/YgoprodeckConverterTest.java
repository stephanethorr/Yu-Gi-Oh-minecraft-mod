package com.ygocraft.tools;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.LinkArrow;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Importeur : conversion hors ligne d'une réponse YGOPRODeck (fixture) vers le format du mod, relue par le vrai parseur. */
class YgoprodeckConverterTest {

    static JsonArray sample() throws Exception {
        try (var in = YgoprodeckConverterTest.class.getResourceAsStream("/ygoprodeck_sample.json")) {
            assertNotNull(in);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("data");
        }
    }

    static YgoprodeckConverter.Result convert() throws Exception {
        JsonArray fr = new JsonArray();
        JsonObject tri = new JsonObject();
        tri.addProperty("id", 39111158L);
        tri.addProperty("name", "Dragon à Trois Cornes");
        tri.addProperty("desc", "Dragon indigne possédant trois cornes pointues sur la tête.");
        fr.add(tri);
        return YgoprodeckConverter.convert("LOB", "Legend of Blue Eyes White Dragon", "2002-03-08", sample(),
                Map.of("fr", fr), "test");
    }

    static Map<Long, CardData> parsed(YgoprodeckConverter.Result r) {
        Map<Long, CardData> m = new HashMap<>();
        for (JsonElement e : r.cardsFile().getAsJsonArray("cards")) {
            CardData c = CardJsonParser.parseCard(e.getAsJsonObject());      // le vrai parseur du mod relit tout
            m.put(c.id(), c);
        }
        return m;
    }

    @Test
    void everyCardIsReadableByTheModAndTokensAreSkipped() throws Exception {
        YgoprodeckConverter.Result r = convert();
        Map<Long, CardData> cards = parsed(r);
        assertEquals(9, cards.size(), "le Jeton est ignoré");
        assertTrue(r.warnings().stream().anyMatch(w -> w.contains("Sample Token")));
        assertEquals(6, SetImporter.validate(r.cardsFile()), "3 Monstres Normaux, 6 cartes à scripter");

        JsonObject tri = r.cardsFile().getAsJsonArray("cards").asList().stream().map(JsonElement::getAsJsonObject)
                .filter(c -> c.get("id").getAsLong() == 39111158L).findFirst().orElseThrow();
        assertEquals("LOB-000", tri.get("set_number").getAsString());
        assertEquals("secret_rare", tri.get("rarity").getAsString());
        assertEquals("Dragon à Trois Cornes", tri.getAsJsonObject("name").get("fr").getAsString());
        assertEquals("dragon", tri.get("race").getAsString());
        assertEquals("rare", r.cardsFile().getAsJsonArray("cards").asList().stream().map(JsonElement::getAsJsonObject)
                .filter(c -> c.get("id").getAsLong() == 44287299L).findFirst().orElseThrow().get("rarity").getAsString(),
                "deux impressions dans le set : la plus rare est gardée");
    }

    @Test
    void luxuryPrintsLoseToTheRegularPrintOfTheSameSet() {        // SOD : chaque carte rare a aussi une version Ultimate Rare
        assertTrue(YgoprodeckConverter.rank("super_rare") > YgoprodeckConverter.rank("ultimate_rare"));
        assertTrue(YgoprodeckConverter.rank("common") > YgoprodeckConverter.rank("ghost_rare"));
    }

    @Test
    void extraDeckPendulumSpellAndTrapFieldsAreMapped() throws Exception {
        Map<Long, CardData> cards = parsed(convert());
        CardData fusion = cards.get(45231177L);
        assertEquals(MonsterFrame.FUSION, fusion.monster().frame());
        assertEquals(List.of(34460851L, 44287299L), fusion.monster().namedMaterials(), "matériels nommés reconnus");
        assertEquals(TrapType.NORMAL, cards.get(4206964L).trapType());
        assertEquals(SpellType.FIELD, cards.get(22702055L).spellType());

        CardData xyz = cards.get(1000001L);
        assertEquals(4, xyz.monster().rank());
        assertEquals(0, xyz.monster().level());
        CardData link = cards.get(1000002L);
        assertEquals(2, link.monster().linkRating());
        assertEquals(Set.of(LinkArrow.BOTTOM_LEFT, LinkArrow.BOTTOM_RIGHT), link.monster().linkArrows());
        CardData pend = cards.get(1000003L);
        assertEquals(MonsterFrame.PENDULUM, pend.monster().frame());
        assertEquals(2, pend.monster().pendulumScale());
        assertTrue(pend.monster().has(MonsterAbility.TUNER));
    }

    @Test
    void setAndBoosterFilesDescribeTheExpansion() throws Exception {
        YgoprodeckConverter.Result r = convert();
        JsonObject set = r.setFile();
        assertEquals("LOB", set.get("code").getAsString());
        assertEquals(9, set.get("card_count").getAsInt());
        assertEquals("ygocraft:cards/lob.json", set.get("cards").getAsString());
        assertEquals(39111158L, set.get("cover_card").getAsLong(), "couverture = la carte la plus rare");
        JsonObject rareSlot = r.boosterFile().getAsJsonArray("slots").get(1).getAsJsonObject().getAsJsonObject("weights");
        assertEquals(Set.of("rare", "super_rare", "ultra_rare", "secret_rare"), rareSlot.keySet(), "raretés présentes seulement");
    }

    @Test
    void specialProductHasItsOwnCodeCategoryAndContents() throws Exception {
        YgoprodeckConverter.Result fixed = YgoprodeckConverter.special(convert(), "SDX", 0, 300, "");
        assertEquals("SDX", fixed.cardsFile().get("set").getAsString());
        assertEquals("special", fixed.setFile().get("category").getAsString());
        assertEquals("ygocraft:sdx_special", fixed.setFile().getAsJsonArray("boosters").get(0).getAsString());
        assertTrue(fixed.boosterFile().getAsJsonArray("slots").isEmpty(), "contenu fixe");
        assertFalse(fixed.boosterFile().has("image_url"));
        var slots = YgoprodeckConverter.special(convert(), "TPX", 3, 50, "").boosterFile().getAsJsonArray("slots");
        assertEquals(3, slots.asList().stream().mapToInt(e -> e.getAsJsonObject().get("count").getAsInt()).sum());
        assertEquals("secret_rare", YgoprodeckConverter.known("prismatic_secret_rare"));
        assertEquals("ultra_rare", YgoprodeckConverter.known("ultimate_rare"));
        assertEquals("short_print", YgoprodeckConverter.known("short_print"));
    }
}
