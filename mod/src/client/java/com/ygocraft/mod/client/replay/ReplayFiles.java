package com.ygocraft.mod.client.replay;

import com.ygocraft.core.protocol.ProtocolException;
import com.ygocraft.core.replay.FavoriteReplay;
import com.ygocraft.mod.YgoCraftMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Les duels gardés en favori : {@code ygocraft-replays/<date>.replay} dans le dossier du jeu. Disque hors rendu. */
public final class ReplayFiles {
    private ReplayFiles() {}

    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ygocraft-favorites");
        t.setDaemon(true);
        return t;
    });

    private static Path dir() { return FabricLoader.getInstance().getGameDir().resolve("ygocraft-replays"); }

    private static Path file(long savedAt) { return dir().resolve(savedAt + ".replay"); }

    static void exists(long savedAt, Consumer<Boolean> then) {
        IO.execute(() -> reply(then, Files.exists(file(savedAt))));
    }

    static void save(FavoriteReplay replay, Consumer<Boolean> then) {
        IO.execute(() -> {
            try {
                Files.createDirectories(dir());
                Path tmp = dir().resolve(replay.savedAt() + ".tmp");
                Files.write(tmp, replay.encode());
                Files.move(tmp, file(replay.savedAt()), StandardCopyOption.ATOMIC_MOVE);
                reply(then, true);
            } catch (IOException e) {
                YgoCraftMod.LOG.warn("Could not save favorite replay", e);
                reply(then, false);
            }
        });
    }

    static void delete(long savedAt, Consumer<Boolean> then) {
        IO.execute(() -> {
            try {
                Files.deleteIfExists(file(savedAt));
                reply(then, true);
            } catch (IOException e) {
                YgoCraftMod.LOG.warn("Could not delete favorite replay", e);
                reply(then, false);
            }
        });
    }

    /** Du plus récent au plus ancien ; les fichiers illisibles sont ignorés (et laissés en place). */
    static void list(Consumer<List<FavoriteReplay>> then) {
        IO.execute(() -> {
            List<FavoriteReplay> out = new ArrayList<>();
            if (Files.isDirectory(dir())) try (Stream<Path> files = Files.list(dir())) {
                for (Path p : files.filter(f -> f.toString().endsWith(".replay")).toList()) {
                    try { out.add(FavoriteReplay.decode(Files.readAllBytes(p))); }
                    catch (IOException | ProtocolException e) { YgoCraftMod.LOG.warn("Unreadable replay {}", p, e); }
                }
            } catch (IOException e) {
                YgoCraftMod.LOG.warn("Could not list favorite replays", e);
            }
            out.sort(Comparator.comparingLong(FavoriteReplay::savedAt).reversed());
            reply(then, out);
        });
    }

    private static <T> void reply(Consumer<T> then, T value) { Minecraft.getInstance().execute(() -> then.accept(value)); }
}
