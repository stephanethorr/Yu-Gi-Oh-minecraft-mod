package com.ygocraft.core.replay;

import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.core.protocol.ProtocolException;
import com.ygocraft.core.protocol.WireReader;
import com.ygocraft.core.protocol.WireWriter;
import com.ygocraft.engine.DuelDeck;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Les derniers duels de chaque joueur : {@code <dir>/<uuid>/<n>.replay}, au plus {@link #MAX}, écrits atomiquement.
 * Appels bloquants : jamais sur le thread serveur.
 */
public final class ReplayStore {
    public static final int MAX = 10;
    private static final int FORMAT = 1, MAX_STEPS = 100_000;
    private static final String EXT = ".replay";

    private final Path dir;

    public ReplayStore(Path dir) { this.dir = dir; }

    public record Entry(long id, Replay replay) {}

    public void save(UUID player, Replay replay) throws IOException {
        Path folder = Files.createDirectories(dir.resolve(player.toString()));
        long id = replay.savedAt();
        while (Files.exists(file(player, id))) id++;
        Path tmp = folder.resolve(id + ".tmp");
        Files.write(tmp, encode(replay));
        Files.move(tmp, file(player, id), StandardCopyOption.ATOMIC_MOVE);
        List<Long> ids = ids(player);
        for (long old : ids.subList(Math.min(MAX, ids.size()), ids.size())) Files.deleteIfExists(file(player, old));
    }

    /** Du plus récent au plus ancien ; les fichiers illisibles sont ignorés. */
    public List<Entry> list(UUID player) throws IOException {
        List<Entry> out = new ArrayList<>();
        for (long id : ids(player)) load(player, id).ifPresent(r -> out.add(new Entry(id, r)));
        return out;
    }

    public Optional<Replay> load(UUID player, long id) {
        try {
            return Optional.of(decode(Files.readAllBytes(file(player, id))));
        } catch (IOException | ProtocolException e) {
            return Optional.empty();
        }
    }

    private Path file(UUID player, long id) { return dir.resolve(player.toString()).resolve(id + EXT); }

    private List<Long> ids(UUID player) throws IOException {
        Path folder = dir.resolve(player.toString());
        if (!Files.isDirectory(folder)) return List.of();
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(p -> p.getFileName().toString()).filter(n -> n.matches("\\d{1,18}\\" + EXT))
                    .map(n -> Long.parseLong(n.substring(0, n.length() - EXT.length())))
                    .sorted(Comparator.reverseOrder()).toList();
        }
    }

    static byte[] encode(Replay r) {
        WireWriter w = new WireWriter().varInt(FORMAT).string(r.modVersion()).varLong(r.savedAt()).varInt(r.viewer())
                .varLong(r.seed()).varInt(r.startingLp()).varInt(r.startingHand()).varInt(r.firstPlayer())
                .list(r.names(), WireWriter::string).list(r.memberNames(), WireWriter::string)
                .list(r.decks(), (ww, d) -> ww.list(d.main(), WireWriter::varLong).list(d.extra(), WireWriter::varLong))
                .varInt(r.winner()).varInt(r.turns());
        w.list(r.steps(), (ww, s) -> {
            ww.varInt(s.player()).varInt(s.check());
            ProtocolCodec.writeAction(ww, s.action());
        });
        return w.toBytes();
    }

    static Replay decode(byte[] data) {
        WireReader r = new WireReader(data);
        if (r.varInt() != FORMAT) throw new ProtocolException("unknown replay format");
        String version = r.string();
        long savedAt = r.varLong();
        int viewer = r.varInt();
        long seed = r.varLong();
        int lp = r.varInt(), hand = r.varInt(), first = r.varInt();
        List<String> names = r.list(WireReader::string), members = r.list(WireReader::string);
        List<DuelDeck> decks = r.list(rr -> new DuelDeck(rr.list(WireReader::varLong), rr.list(WireReader::varLong)));
        int winner = r.varInt(), turns = r.varInt();
        List<Replay.Step> steps = r.list(rr -> {
            int player = rr.varInt(), check = rr.varInt();
            return new Replay.Step(player, ProtocolCodec.readAction(rr), check);
        }, MAX_STEPS);
        r.expectEnd();
        return new Replay(version, savedAt, viewer, seed, lp, hand, first, names, members, decks, steps, winner, turns);
    }
}
