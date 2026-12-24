package com.ygocraft.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Cartes importées pas encore scriptées ({@code resources/pending-scripts.txt}, une par ligne : « id nom ») : tolérées
 * par les tests de couverture pendant qu'on travaille à plusieurs. Le fichier est vide une fois les lots fusionnés.
 */
final class Pending {
    private Pending() {}

    static final java.util.Set<Long> IDS = load();

    private static java.util.Set<Long> load() {
        try {
            Path p = Path.of("src/test/resources/pending-scripts.txt");
            if (!Files.exists(p)) p = Path.of("core").resolve(p);
            List<String> lines = Files.exists(p) ? Files.readAllLines(p) : List.of();
            return lines.stream().filter(l -> !l.isBlank() && !l.startsWith("#")).map(l -> Long.parseLong(l.split(" ")[0])).collect(Collectors.toSet());
        } catch (IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }
}
