package com.ygocraft.core;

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
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Audit 7 : chaque monstre de la liste qui a une procédure d'Invocation depuis la main est reconnu par le vrai
 * {@code ClientCardData} (compilé avec de faux Fabric) : sans quoi l'écran n'affiche pas le bouton. Les effets activés depuis
 * la main ou le Cimetière passent par la liste du serveur (aucune lecture de texte).
 */
class Audit7ClientTest {

    @Test
    void handProceduresHaveTheirButton(@TempDir Path tmp) throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(root.resolve("engine/src"))) root = root.getParent();
        Path cards = root.resolve("mod/src/main/resources/data/ygocraft/ygocraft/cards");
        stub(tmp, "net/fabricmc/loader/api/ModContainer", "package net.fabricmc.loader.api; public class ModContainer { "
                + "public java.util.Optional<java.nio.file.Path> findPath(String p) { return java.util.Optional.of(java.nio.file.Path.of("
                + "\"" + cards.toString().replace('\\', '/') + "\")); } }");
        stub(tmp, "net/fabricmc/loader/api/FabricLoader", "package net.fabricmc.loader.api; public class FabricLoader { "
                + "public static FabricLoader getInstance() { return new FabricLoader(); } "
                + "public java.util.Optional<ModContainer> getModContainer(String id) { return java.util.Optional.of(new ModContainer()); } }");
        stub(tmp, "com/ygocraft/mod/YgoCraftMod", "package com.ygocraft.mod; public class YgoCraftMod { public static final Log LOG = new Log(); "
                + "public static class Log { public void error(String m, Object... a) { throw new AssertionError(m); } } }");
        List<String> args = new ArrayList<>(List.of("-nowarn", "-encoding", "UTF-8", "-d", tmp.toString(),
                "-cp", System.getProperty("java.class.path"),
                root.resolve("mod/src/client/java/com/ygocraft/mod/client/data/ClientCardData.java").toString()));
        try (var files = Files.walk(tmp)) { files.filter(f -> f.toString().endsWith(".java")).forEach(f -> args.add(f.toString())); }
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, args.toArray(String[]::new)));
        try (var loader = new URLClassLoader(new URL[]{tmp.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> client = loader.loadClass("com.ygocraft.mod.client.data.ClientCardData");
            var ids = Pattern.compile("(?m)^- (\\d+) \\[").matcher(Files.readString(root.resolve("docs/worklists/audit-7.md")));
            List<String> missing = new ArrayList<>();
            List<String> normal = new ArrayList<>();
            int checked = 0;
            while (ids.find()) {
                long id = Long.parseLong(ids.group(1));
                var data = RealDuel.catalog().find(id).orElseThrow();
                var script = RealDuel.scripts().get(id);
                if (script == null || !data.isMonster() || data.isExtraDeck()
                        || script.effects().stream().noneMatch(d -> d.summonProcedure() != null
                        && d.summonProcedure() != com.ygocraft.engine.effect.EffectParts.SummonProcedure.NONE)) continue;
                checked++;
                boolean scriptForbids = script.effects().stream().anyMatch(d -> d.summonProcedure() != null
                        && !d.summonProcedure().alsoNormalSummonable());
                if (scriptForbids != is(client, "cannotNormalSummon", id)) normal.add(data.name());
                boolean button = is(client, "selfSpecialFromHand", id) || is(client, "cannotNormalSummon", id) && is(client, "tributeProcedure", id);
                if (!button) missing.add(data.name());
            }
            assertTrue(checked >= 10, "procédures vues : " + checked);
            for (String arma : List.of("Dragunity Arma Leyvaten", "Dragunity Arma Mystletainn"))   // le joueur choisit le monstre
                assertTrue(is(client, "picksTributes", RealDuel.card(arma).id()), arma);
            assertEquals(List.of(), missing, "pas de bouton d'Invocation à l'écran");
            assertEquals(List.of(), normal, "Invocation Normale : le script et le texte se contredisent");
        }
    }

    private static boolean is(Class<?> client, String method, long id) throws Exception {
        return (boolean) client.getMethod(method, long.class).invoke(null, id);
    }

    private static void stub(Path dir, String name, String source) throws Exception {
        Path f = dir.resolve(name + ".java");
        Files.createDirectories(f.getParent());
        Files.writeString(f, source);
    }
}
