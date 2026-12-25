package com.ygocraft.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Audit 3 (cartes depuis LODT) : l'écran reconnaît les procédures et les Sacrifices réduits ; bugs corrigés. */
class AuditTroisTest {

    private static Path root() {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(root.resolve("engine/src"))) root = root.getParent();
        return root;
    }

    /** Compile le VRAI ClientCardData (Fabric et le mod remplacés par des bouchons) et y charge les données des cartes. */
    private static Class<?> client(Path tmp) throws Exception {
        Map<String, String> stubs = Map.of(
                "net/fabricmc/loader/api/FabricLoader.java", "package net.fabricmc.loader.api; public interface FabricLoader {"
                        + " static FabricLoader getInstance() { return null; } java.util.Optional<ModContainer> getModContainer(String id); }",
                "net/fabricmc/loader/api/ModContainer.java", "package net.fabricmc.loader.api; public interface ModContainer {"
                        + " java.util.Optional<java.nio.file.Path> findPath(String p); }",
                "com/ygocraft/mod/YgoCraftMod.java", "package com.ygocraft.mod; public class YgoCraftMod { public static final Log LOG = null;"
                        + " public interface Log { void error(String s, Object... o); } }");
        List<String> args = new ArrayList<>(List.of("-d", tmp.toString(), "-encoding", "UTF-8", "-nowarn", "-cp", System.getProperty("java.class.path")));
        for (var s : stubs.entrySet()) {
            Path f = tmp.resolve("src").resolve(s.getKey());
            Files.createDirectories(f.getParent());
            Files.writeString(f, s.getValue());
            args.add(f.toString());
        }
        args.add(root().resolve("mod/src/client/java/com/ygocraft/mod/client/data/ClientCardData.java").toString());
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, args.toArray(String[]::new)));
        Class<?> c = new URLClassLoader(new URL[]{tmp.toUri().toURL()}, AuditTroisTest.class.getClassLoader())
                .loadClass("com.ygocraft.mod.client.data.ClientCardData");
        Map<Long, JsonObject> raw = new HashMap<>();
        try (Stream<Path> files = Files.list(root().resolve("mod/src/main/resources/data/ygocraft/ygocraft/cards"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList())
                for (var e : JsonParser.parseString(Files.readString(f)).getAsJsonObject().getAsJsonArray("cards"))
                    raw.put(e.getAsJsonObject().get("id").getAsLong(), e.getAsJsonObject());
        }
        var field = c.getDeclaredField("raw");
        field.setAccessible(true);
        field.set(null, raw);
        return c;
    }

    private static boolean is(Class<?> client, String method, long id) {
        try {
            Method m = client.getMethod(method, long.class);
            return (boolean) m.invoke(null, id);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void theScreenKnowsEveryHandProcedureAndReducedTributeOfTheList(@TempDir Path tmp) throws Exception {
        Class<?> client = client(tmp);
        Method fewer = client.getMethod("fewerTributesToSummon", long.class, int.class);
        List<String> missing = new ArrayList<>();
        var ids = Pattern.compile("(?m)^- (\\d+) \\[").matcher(Files.readString(root().resolve("docs/worklists/audit-3.md")));
        while (ids.find()) {
            CardData card = RealDuel.catalog().get(Long.parseLong(ids.group(1)));
            for (EffectDefinition e : RealDuel.scripts().get(card.id()).effects()) {
                var p = e.summonProcedure();
                if (p != null && p.materials() != null && !card.isExtraDeck()) {
                    boolean free = p.materials() instanceof EffectParts.NoMaterials;     // marqueur NO_MATERIAL du serveur
                    boolean button = free || is(client, "selfSpecialFromHand", card.id())
                            || is(client, "cannotNormalSummon", card.id()) && is(client, "tributeProcedure", card.id());
                    if (!button) missing.add("pas de bouton : " + card.name());
                    if ((p.banishCount() > 0 || !p.banishEach().isEmpty()) && !is(client, "banishingProcedure", card.id())
                            && !is(client, "selfSpecialFromHand", card.id()))
                        missing.add("l'écran demande des monstres : " + card.name());
                }
                if (e.restriction() != null && (e.restriction().kind() == RestrictionKind.MAY_TRIBUTE_ONE
                        || e.restriction().kind() == RestrictionKind.MAY_TRIBUTE_ONE_IF)
                        && !is(client, "mayTributeOne", card.id()) && !(boolean) fewer.invoke(null, card.id(), 1))
                    missing.add("l'écran exige 2 Sacrifices : " + card.name());
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void faultrollAndKashaAskNoMaterial() {
        RealDuel d = new RealDuel();
        CardInstance faultroll = d.hand("XX-Saber Faultroll", 0), kasha = d.hand("Kasha", 0);
        d.advanceTo(1, Phase.MAIN1);
        for (CardInstance c : List.of(faultroll, kasha))
            assertTrue(d.e.viewFor(0).markersOf(c.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.NO_MATERIAL)), c.data.name());
        d.monster("X-Saber Galahad", 0);
        d.monster("X-Saber Airbellum", 0);
        d.ok(0, new Action.ProcedureSummon(faultroll.uid, List.of(), Action.ANY_ZONE));
        assertNotNull(d.onField(0, "XX-Saber Faultroll"));
    }

    @Test
    void jesterLordDoesNotCountTheFieldSpell() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance jester = d.monster("Jester Lord", 0);
        d.setCard("Mirror Force", 0);
        CardInstance field = d.hand("Ancient Forest", 0);
        d.activate(0, field);
        d.passAll();
        assertEquals(1000, d.atk(jester));
    }

    /** Bone Temple Block : l'adversaire n'a plus rien à choisir ; la question de position ne doit pas être prise pour une carte. */
    @Test
    void boneTempleBlockWithOnlyOneSideToRevive() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance trap = d.setCard("Bone Temple Block", 0);
        CardInstance kuriboh = d.hand("Summoned Skull", 0);
        d.grave("Gemini Elf", 1);
        CardInstance mine = d.grave("Mystic Horseman", 0);
        d.activate(0, trap);
        d.choose(kuriboh);
        d.e.state().moveCard(mine, com.ygocraft.engine.state.ZoneType.BANISHED, 0, -1);   // mon Cimetière vidé en réponse
        d.settle();
        assertNotNull(d.onField(1, "Gemini Elf"), "le monstre du Cimetière adverse revient chez moi");
    }
}
