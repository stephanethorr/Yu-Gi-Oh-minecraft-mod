package com.ygocraft.core;

import com.ygocraft.core.career.Career;
import com.ygocraft.core.catalog.CardSetInfo;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.profile.ProfileCodec;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CareerTest {
    @Test
    void paliersDeplusEnPlusFortsBossEnFinDEpoque() {
        int index = 0;
        Career.Era previous = null;
        for (Career.Era era : Career.ERAS) {
            if (previous != null) assertEquals(previous.to().plusDays(1), era.from());
            var booster = era.booster().substring("ygocraft:".length());
            assertTrue(Files.exists(Path.of("../mod/src/main/resources/data/ygocraft/ygocraft/boosters/" + booster + ".json")), booster);
            for (int i = 0; i < era.steps().size(); i++) {
                Career.Step s = era.steps().get(i);
                assertEquals(index++, s.index());
                assertSame(s, Career.step(s.index()));
                assertNotNull(s.duelist(), s.persona());
                assertEquals(i == era.steps().size() - 1, s.boss());
                if (i > 0) assertTrue(s.level().atLeast(era.steps().get(i - 1).level()));
                assertTrue(s.money() > 0 && s.boosters() > 0);
            }
            if (previous != null) assertTrue(era.steps().getLast().level().atLeast(previous.steps().getLast().level()));
            previous = era;
        }
        assertEquals(index, Career.size());
        assertNull(Career.step(index));
        assertNull(Career.step(-1));
    }

    @Test
    void cartesVedettesDesMonstresNormauxDeLEpoque() throws Exception {
        Path data = Path.of("../mod/src/main/resources/data/ygocraft/ygocraft");
        var sets = new java.util.ArrayList<com.google.gson.JsonObject>();
        try (var files = Files.list(data.resolve("sets"))) {
            for (Path f : files.toList()) sets.add(com.google.gson.JsonParser.parseString(Files.readString(f)).getAsJsonObject());
        }
        for (Career.Era era : Career.ERAS) {
            var normals = new java.util.HashSet<Long>();
            for (var set : sets) {
                var date = LocalDate.parse(set.get("release_date").getAsString());
                if (date.isBefore(era.from()) || date.isAfter(era.to())) continue;
                var file = data.resolve("cards").resolve(set.get("cards").getAsString().replaceAll(".*/", ""));
                for (var c : com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("cards")) {
                    var o = c.getAsJsonObject();
                    if (o.has("frame") && o.get("frame").getAsString().equals("normal") && o.get("kind").getAsString().equals("monster"))
                        normals.add(o.get("id").getAsLong());
                }
            }
            for (Career.Step s : era.steps()) assertTrue(normals.contains(s.card()), era.id() + " " + s.persona() + " " + s.card());
        }
    }

    @Test
    void chaqueAreneTientUnBossToujoursLeMeme() {
        var seen = new java.util.HashSet<Integer>();
        for (long pos = 0; pos < 200; pos++) {
            Career.Step s = Career.championAt(pos * 274877906944L);      // positions espacées en x
            assertTrue(s.boss());
            assertSame(s, Career.championAt(pos * 274877906944L));
            seen.add(s.index());
        }
        assertEquals(Career.ERAS.size(), seen.size());
    }

    @Test
    void seulesLesEpoquesArriveesSontJouables() {
        var lob = new CardSetInfo("LOB", "LOB", LocalDate.parse("2002-03-08"), CardSetInfo.CLASSIC, 126);
        var tdgs = new CardSetInfo("TDGS", "TDGS", LocalDate.parse("2008-09-02"), CardSetInfo.CLASSIC, 100);
        assertEquals(4, Career.playable(List.of(lob, tdgs), s -> true));    // trou à l'époque GX : on s'arrête
        assertEquals(0, Career.playable(List.of(lob), s -> false));
    }

    @Test
    void progressionSauvegardeeEtMessages() {
        var p = new PlayerProfile(UUID.randomUUID());
        assertEquals(0, ProfileCodec.decode(ProfileCodec.encode(p)).careerCleared());
        p.setCareerCleared(5);
        assertEquals(5, ProfileCodec.decode(ProfileCodec.encode(p)).careerCleared());
        var state = new Message.CareerState(true, 5, 16);
        assertEquals(state, ProtocolCodec.decode(ProtocolCodec.encode(state)));
        var ask = new Message.CareerChallenge(5);
        assertEquals(ask, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(ask)));
    }
}
