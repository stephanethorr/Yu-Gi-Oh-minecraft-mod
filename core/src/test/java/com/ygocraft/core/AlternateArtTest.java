package com.ygocraft.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.deck.DeckValidator;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.core.rules.DeckRules;
import com.ygocraft.core.rules.UnlockPolicy;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Illustrations alternatives (champ {@code alias}) : une version à part, mais une seule et même carte. */
class AlternateArtTest {
    private static final long ALT = 990000001L;

    private static final CardData DARK = RealDuel.card("Dark Magician");
    private static final InMemoryCardCatalog CATALOG = InMemoryCardCatalog.builder()
            .set(new com.ygocraft.core.catalog.CardSetInfo("lob", "lob", java.time.LocalDate.of(2002, 3, 8), "classic", 1)).card(DARK).card(DARK.withArt(ALT))
            .printing(new CardPrinting(DARK.id(), "lob", "LOB-005", "ultra_rare"))
            .printing(new CardPrinting(ALT, "lob", "LOB-000", "secret_rare")).build();

    private static List<DeckProblem.Code> problems(int originals, int alternates, Banlist banlist) {
        List<Long> main = new ArrayList<>(Collections.nCopies(originals, DARK.id()));
        main.addAll(Collections.nCopies(alternates, ALT));
        return new DeckValidator(CATALOG, DeckRules.STANDARD, banlist, UnlockPolicy.everythingUnlocked())
                .validate(new Deck("d", "d", main, List.of(), List.of()), id -> 3).stream().map(DeckProblem::code)
                .filter(c -> c != DeckProblem.Code.MAIN_TOO_SMALL).toList();
    }

    @Test
    void theThreeCopyLimitCountsAllArtworksTogether() {
        assertEquals(List.of(), problems(2, 1, Banlist.NONE));
        assertTrue(problems(2, 2, Banlist.NONE).contains(DeckProblem.Code.TOO_MANY_COPIES));
        assertEquals(List.of(DeckProblem.Code.FORBIDDEN), problems(0, 1, new Banlist(Set.of(DARK.id()), Set.of(), Set.of())));
    }

    @Test
    void theAlternateVersionIsTheSameCardInTheCatalog() {
        assertEquals(DARK.id(), CATALOG.ruleId(ALT));
        assertEquals(ALT, CATALOG.find(ALT).orElseThrow().art());
        assertEquals(List.of(DARK), CATALOG.all(), "une seule fois, sous sa carte d'origine");
    }

    @Test
    void theJsonAliasFieldMakesAVersionOfTheOriginalCard() {
        CardData c = CardJsonParser.parseCard(JsonParser.parseString("""
                {"id":990000001,"alias":46986414,"name":{"en":"Dark Magician"},"text":{"en":"t"},"kind":"spell","spell_type":"normal"}""")
                .getAsJsonObject());
        assertEquals(46986414L, c.id());
        assertEquals(990000001L, c.art());
    }

    @Test
    void alternateArtworkWorksAsFusionMaterialAndKeepsItsImage() {
        RealDuel d = new RealDuel();
        CardInstance poly = d.hand("Polymerization", 0);
        CardInstance manip = d.e.state().createCard(RealDuel.card("Flame Manipulator").withArt(ALT), 0, ZoneType.HAND);
        CardInstance masaki = d.hand("Masaki the Legendary Swordsman", 0);
        d.e.state().createCard(RealDuel.card("Flame Swordsman"), 0, ZoneType.EXTRA_DECK);
        assertEquals(ALT, d.e.viewFor(0).cards().stream().filter(v -> v.uid() == manip.uid).findFirst().orElseThrow().cardId());
        d.activate(0, poly);
        d.passAll();
        d.settle();
        assertNotNull(d.onField(0, "Flame Swordsman"), "Fusion avec la version alternative");
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(manip.uid).zone());
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(masaki.uid).zone());
    }

    /** Deux numéros pour un même nom sans {@code alias} : deux cartes différentes aux yeux du mod (6 exemplaires possibles). */
    @Test
    void everyCardNameHasASingleOriginalIdInTheData() throws Exception {
        Map<String, Long> origin = new HashMap<>();
        List<String> wrong = new ArrayList<>();
        try (var files = Files.list(LobDataAndBotTest.DATA.resolve("cards"))) {
            for (Path f : files.sorted().toList())
                for (JsonElement e : JsonParser.parseString(Files.readString(f)).getAsJsonObject().getAsJsonArray("cards")) {
                    JsonObject c = e.getAsJsonObject();
                    String name = c.getAsJsonObject("name").get("en").getAsString();
                    long id = c.get(c.has("alias") ? "alias" : "id").getAsLong();
                    Long known = origin.putIfAbsent(name, id);
                    if (known != null && known != id) wrong.add(f.getFileName() + " : " + name + " " + known + " / " + id);
                }
        }
        assertEquals(List.of(), wrong);
    }
}
