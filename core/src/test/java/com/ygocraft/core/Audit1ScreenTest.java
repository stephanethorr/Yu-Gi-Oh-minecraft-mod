package com.ygocraft.core;

import com.ygocraft.core.catalog.TributeText;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Ce que l'écran propose : Invocations depuis la main (marqueur du serveur) et Sacrifices réduits (texte). */
class Audit1ScreenTest {
    private static Integer procedure(RealDuel d, int uid) {
        return d.e.viewFor(0).markersOf(uid).stream().filter(m -> m.key().equals(DuelView.Marker.PROCEDURE))
                .map(DuelView.Marker::value).findFirst().orElse(null);
    }

    @Test
    void everyHandProcedureIsMarked() {
        RealDuel d = new RealDuel();
        for (String name : new String[]{"Judgment Dragon", "Jinzo - Lord", "Batteryman Industrial Strength", "Cloudian - Storm Dragon",
                "Arcana Force EX - The Dark Ruler", "Arcana Force EX - The Light Ruler", "Turbo Booster", "Izanagi", "The Tricky",
                "Montage Dragon", "Evil Dragon Ananta", "Yamato-no-Kami",
                "XX-Saber Gardestrike", "Boost Warrior", "Big One Warrior", "Dark Armed Dragon"})
            assertEquals(DuelView.Marker.PICK_NONE, procedure(d, d.hand(name, 0).uid), name);
        for (String name : new String[]{"Helios Trice Megistus", "Ice Master"})
            assertEquals(DuelView.Marker.PICK_OWN_MONSTERS, procedure(d, d.hand(name, 0).uid), name);
        assertEquals(DuelView.Marker.PICK_OPPONENT_MONSTERS, procedure(d, d.hand("Volcanic Queen", 0).uid));
        for (String name : new String[]{"Elemental HERO Poison Rose", "Wulf, Lightsworn Beast", "Honest"})       // jamais par le joueur
            assertEquals(null, procedure(d, d.hand(name, 0).uid), name);
    }

    /** Toute carte (toutes extensions) qui accepte moins de Sacrifices par son propre texte doit le proposer à l'écran. */
    @Test
    void everyReducedTributeIsOffered() {
        List<String> missing = new ArrayList<>();
        for (var set : new java.io.File("../mod/src/main/resources/data/ygocraft/ygocraft/cards").list((d, n) -> n.endsWith(".json")))
            for (var id : ids(set)) {
                CardData c = RealDuel.catalog().get(id);
                var script = RealDuel.scripts().get(id);
                if (script == null) continue;
                for (var d : script.effects()) {
                    if (d.restriction() == null) continue;
                    var kind = d.restriction().kind();
                    if (kind == RestrictionKind.MAY_TRIBUTE_ONE_IF && !TributeText.mayTributeOne(c.text())
                            || kind == RestrictionKind.MAY_SUMMON_WITHOUT_TRIBUTES && !TributeText.maySummonWithoutTributes(c.text())
                            && !c.text().contains("You can Normal Summon this card without Tributing")) missing.add(c.name() + " " + kind);
                }
            }
        assertEquals(List.of(), missing);
    }

    private static List<Long> ids(String file) {
        try (var r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/" + file))) {
            return com.ygocraft.core.catalog.CardJsonParser.parseCards(r, file.replace(".json", "")).cards().stream().map(CardData::id).toList();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Simorgh : le monstre VENT de la main est marqué « 1 Sacrifice de moins ». */
    @Test
    void simorghMarksWindMonsters() {
        RealDuel d = new RealDuel();
        d.monster("Simorgh, Bird of Ancestry", 0);
        var wind = d.hand("Simorgh, Bird of Ancestry", 0);
        var other = d.hand("Jinzo - Lord", 0);
        var markers = d.e.viewFor(0).markers();
        assertEquals(true, markers.stream().anyMatch(m -> m.uid() == wind.uid && m.key().equals(DuelView.Marker.ONE_FEWER_TRIBUTE)));
        assertEquals(false, markers.stream().anyMatch(m -> m.uid() == other.uid && m.key().equals(DuelView.Marker.ONE_FEWER_TRIBUTE)));
    }
}
