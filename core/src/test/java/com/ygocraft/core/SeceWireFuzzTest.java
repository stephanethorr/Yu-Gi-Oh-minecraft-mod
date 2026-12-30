package com.ygocraft.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.protocol.Message.PromptKind;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Fuzz « joueur » (protocole réseau, {@link Bp01JWireFuzzTest}) sur les cartes mêlées des lots de SECE. */
class SeceWireFuzzTest {
    @Test
    void playersDecidingFromViewAndPromptNeverGetStuckOrSeeHiddenCards() throws Exception {
        var problems = Bp01JWireFuzzTest.problems;
        problems.clear();
        Bp01JWireFuzzTest.lang = new JsonObject[2];
        int i = 0;
        for (String l : new String[] {"en_us", "fr_fr"})
            Bp01JWireFuzzTest.lang[i++] = JsonParser.parseString(Files.readString(Path.of("../mod/src/main/resources/assets/ygocraft/lang/" + l + ".json"))).getAsJsonObject();
        var pools = SeceMergeFuzzTest.pools();
        for (long seed = 1; seed <= Integer.getInteger("sece.wire", 250) && problems.size() < 40; seed++) {
            SplittableRandom rng = new SplittableRandom(seed * 7919);
            int step = 0;
            try {
                var g = new Bp01JWireFuzzTest.Game(seed, SeceMergeFuzzTest.deck(pools, rng), SeceMergeFuzzTest.deck(pools, rng));
                for (; step < 1500; step++) {
                    int s = g.prompt[0].kind() != PromptKind.WAIT ? 0 : 1;
                    if (g.prompt[s].kind() == PromptKind.OVER || g.prompt[s].kind() == PromptKind.WAIT) break;
                    Bp01JWireFuzzTest.check(g, s);
                    Bp01JWireFuzzTest.move(g, s, rng, seed);
                }
            } catch (RuntimeException ex) {
                problems.add("seed " + seed + " pas " + step + " : " + ex + " @ " + Arrays.stream(ex.getStackTrace()).limit(12).toList());
            }
        }
        assertTrue(problems.isEmpty(), "problèmes :\n" + String.join("\n", problems));
    }
}
