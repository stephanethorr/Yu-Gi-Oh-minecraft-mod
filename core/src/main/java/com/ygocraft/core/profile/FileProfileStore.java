package com.ygocraft.core.profile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Un fichier JSON par joueur ({@code <dossier>/<uuid>.json}).
 * <ul>
 *   <li>Toutes les lectures/écritures passent par UN thread dédié : jamais d'I/O sur le thread serveur,
 *       et l'ordre des sauvegardes d'un même joueur est garanti.</li>
 *   <li>Écriture atomique : fichier {@code .tmp} puis renommage (un crash ne laisse jamais un profil à moitié écrit).</li>
 *   <li>Un profil illisible est mis de côté ({@code .corrupt-<horodatage>}) au lieu d'être écrasé.</li>
 * </ul>
 */
public final class FileProfileStore implements ProfileStore, AutoCloseable {
    private final Path dir;
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ygocraft-profiles");
        t.setDaemon(true);
        return t;
    });

    public FileProfileStore(Path dir) { this.dir = dir; }

    private Path file(UUID uuid) { return dir.resolve(uuid + ".json"); }

    @Override
    public CompletableFuture<PlayerProfile> load(UUID uuid) {
        return CompletableFuture.supplyAsync(() -> {
            Path f = file(uuid);
            if (!Files.isRegularFile(f)) return new PlayerProfile(uuid);
            try {
                return ProfileCodec.decode(Files.readString(f, StandardCharsets.UTF_8));
            } catch (IOException | RuntimeException e) {
                try {
                    Files.move(f, f.resolveSibling(f.getFileName() + ".corrupt-" + System.currentTimeMillis()));
                } catch (IOException ignored) {
                    // on garde le fichier tel quel
                }
                throw new IllegalStateException("Corrupt profile " + f + ": " + e.getMessage(), e);
            }
        }, io);
    }

    /** L'instantané JSON est pris immédiatement (sous verrou) ; seule l'écriture est différée. */
    @Override
    public CompletableFuture<Void> save(PlayerProfile profile) {
        String json = ProfileCodec.encode(profile);
        profile.clearDirty();
        Path f = file(profile.uuid());
        return CompletableFuture.runAsync(() -> {
            try {
                Files.createDirectories(dir);
                Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
                Files.writeString(tmp, json, StandardCharsets.UTF_8);
                try {
                    Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, io);
    }

    /** Attend la fin des écritures en cours (arrêt du serveur). */
    @Override
    public void close() {
        io.shutdown();
        try {
            if (!io.awaitTermination(30, TimeUnit.SECONDS)) io.shutdownNow();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
