package com.ygocraft.core;

import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * L'écran devine d'après le texte s'il montre le bouton d'Invocation Spéciale (main ou Cimetière) : chaque carte à procédure
 * de la liste d'audit doit être reconnue par le vrai {@code ClientCardData}, compilé ici avec de faux Fabric.
 */
class Audit4ClientTest {
    @Test
    void theScreenOffersEveryProcedureOfTheAuditList(@TempDir Path tmp) throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(root.resolve("engine/src"))) root = root.getParent();
        String data = root.resolve("mod/src/main/resources/data/ygocraft/ygocraft/cards").toString().replace('\\', '/');
        List<String> sources = new ArrayList<>(List.of(root.resolve("mod/src/client/java/com/ygocraft/mod/client/data/ClientCardData.java").toString()));
        sources.add(stub(tmp, "net/fabricmc/loader/api/FabricLoader", "package net.fabricmc.loader.api; public class FabricLoader {"
                + " public static FabricLoader getInstance() { return new FabricLoader(); }"
                + " public java.util.Optional<Mod> getModContainer(String id) { return java.util.Optional.of(new Mod()); }"
                + " public static class Mod { public java.util.Optional<java.nio.file.Path> findPath(String p) {"
                + " return java.util.Optional.of(java.nio.file.Path.of(\"" + data + "\")); } } }"));
        sources.add(stub(tmp, "com/ygocraft/mod/YgoCraftMod", "package com.ygocraft.mod; public class YgoCraftMod {"
                + " public static final Log LOG = new Log(); public static class Log { public void error(String m, Object... a) {"
                + " throw new AssertionError(m); } } }"));
        List<String> args = new ArrayList<>(List.of("-d", tmp.toString(), "-encoding", "UTF-8", "-nowarn", "-proc:none",
                "-cp", System.getProperty("java.class.path")));
        args.addAll(sources);
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, args.toArray(String[]::new)));

        List<String> unknown = new ArrayList<>();
        int checked = 0;
        try (var loader = new URLClassLoader(new URL[]{tmp.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> client = loader.loadClass("com.ygocraft.mod.client.data.ClientCardData");
            for (String line : Files.readAllLines(root.resolve("docs/worklists/audit-4.md"))) {
                if (!line.startsWith("- ")) continue;
                long id = Long.parseLong(line.split(" ")[1]);
                var card = RealDuel.catalog().find(id).orElseThrow();
                var effects = RealDuel.scripts().effectsOf(id);
                var scripts = RealDuel.scripts();
                if ((scripts.declares(id, RestrictionKind.MAY_TRIBUTE_ONE) || scripts.declares(id, RestrictionKind.MAY_TRIBUTE_ONE_IF))
                        && !is(client, "mayTributeOne", id)) unknown.add(card.name() + " (1 Sacrifice)");
                if (scripts.declares(id, RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF) && !is(client, "maySummonWithoutTributes", id)
                        && !(boolean) client.getMethod("fewerTributesToSummon", long.class, int.class).invoke(null, id, 0))
                    unknown.add(card.name() + " (sans Sacrifice)");
                if (card.isExtraDeck() || effects.stream().noneMatch(e -> e.summonProcedure() != null
                        && e.summonProcedure() != EffectParts.SummonProcedure.NONE)) continue;
                checked++;
                boolean hand = is(client, "selfSpecialFromHand", id) || is(client, "cannotNormalSummon", id) && is(client, "tributeProcedure", id);
                if (!hand) unknown.add(card.name() + " (main)");
                if (RealDuel.scripts().declares(id, RestrictionKind.PROCEDURE_ALSO_FROM_GRAVEYARD) && !is(client, "graveProcedure", id))
                    unknown.add(card.name() + " (Cimetière)");
            }
        }
        assertTrue(checked >= 10, "cartes à procédure vues : " + checked);
        assertEquals(List.of(), unknown);
    }

    private static boolean is(Class<?> client, String method, long id) throws Exception {
        return (boolean) client.getMethod(method, long.class).invoke(null, id);
    }

    private static String stub(Path tmp, String name, String source) throws Exception {
        Path file = tmp.resolve("stubs/" + name + ".java");
        Files.createDirectories(file.getParent());
        Files.writeString(file, source);
        return file.toString();
    }
}
