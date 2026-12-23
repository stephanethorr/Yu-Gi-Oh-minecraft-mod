package com.ygocraft.core;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Chaque Jeton créé par un script a une fiche côté client (nom et statistiques affichés en duel). */
class TokenDisplayTest {

    @Test
    void everyScriptTokenIsKnownByTheClient() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(root.resolve("engine/src"))) root = root.getParent();
        String client = Files.readString(root.resolve("mod/src/client/java/com/ygocraft/mod/client/data/ClientCardData.java"));
        Pattern token = Pattern.compile("(\\d{6,})L, \"[^\"]* Token\"");
        try (Stream<Path> files = Files.walk(root.resolve("engine/src/main/java"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                var m = token.matcher(Files.readString(f));
                while (m.find()) assertTrue(client.contains(m.group(1)), "Jeton sans fiche client : " + m.group());
            }
        }
    }
}
