package com.ygocraft.core.images;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Copie locale des images (secours si le site d'images n'est plus joignable par les clients) — Java pur, testé.
 * Le serveur garde ses copies dans {@code <dossier>/small|full|packs/…} ; les clients ne les demandent que si leur
 * propre téléchargement échoue. Les images ne sont jamais dans le .jar du mod.
 * <p>Appels bloquants (disque, réseau) : jamais depuis le thread serveur.
 */
public final class ImageMirror {

    /** SMALL = scan complet, FULL = illustration recadrée, PACK = image d'un booster. */
    public enum Kind { SMALL, FULL, PACK }

    /** Une image plus grosse est refusée (protection disque et réseau). */
    public static final int MAX_IMAGE_BYTES = 2 * 1024 * 1024;
    /** Taille d'un morceau envoyé au client (bien sous la limite de 512 Ko d'un message). */
    public static final int CHUNK_BYTES = 128 * 1024;

    /** Téléchargement d'une URL https (remplacé dans les tests). */
    public interface Fetcher {
        byte[] get(String url) throws IOException, InterruptedException;
    }

    private final Path dir;
    private final Fetcher fetcher;
    private final long minIntervalNanos;
    private final AtomicLong nextRequestAt = new AtomicLong();

    public ImageMirror(Path dir, Fetcher fetcher, int maxRequestsPerSecond) {
        this.dir = dir;
        this.fetcher = fetcher;
        this.minIntervalNanos = TimeUnit.SECONDS.toNanos(1) / Math.max(1, maxRequestsPerSecond);
    }

    /** Clé d'une carte (passcode) ou d'un booster (empreinte de son URL). */
    public static String key(Kind kind, long cardId, String packUrl) {
        return kind == Kind.PACK ? sha256(packUrl).substring(0, 32) : Long.toString(cardId);
    }

    public Path file(Kind kind, String key) {
        if (!key.matches("[0-9a-f]{1,64}")) throw new IllegalArgumentException("bad image key " + key);
        return dir.resolve(kind == Kind.PACK ? "packs" : kind.name().toLowerCase(java.util.Locale.ROOT)).resolve(key + ".img");
    }

    public boolean has(Kind kind, String key) { return Files.isRegularFile(file(kind, key)); }

    /**
     * Image locale si elle existe, sinon téléchargée depuis {@code url} (https), vérifiée puis enregistrée
     * (écriture atomique : {@code .tmp} puis déplacement).
     */
    public byte[] get(Kind kind, String key, String url) throws IOException, InterruptedException {
        Path f = file(kind, key);
        if (Files.isRegularFile(f)) return Files.readAllBytes(f);
        if (url == null || !url.startsWith("https://")) throw new IOException("no https URL for " + kind + " " + key);
        throttle();
        byte[] data = fetcher.get(url);
        check(data);
        Files.createDirectories(f.getParent());
        Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
        Files.write(tmp, data);
        Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        return data;
    }

    /** Refuse ce qui n'est pas une image JPEG, PNG, GIF ou WebP de taille raisonnable (page d'erreur, etc.). */
    public static void check(byte[] d) throws IOException {
        if (d == null || d.length < 12 || d.length > MAX_IMAGE_BYTES) throw new IOException("bad image size");
        boolean jpeg = (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF;
        boolean png = (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G';
        boolean gif = d[0] == 'G' && d[1] == 'I' && d[2] == 'F';
        boolean webp = d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F' && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P';
        if (!jpeg && !png && !gif && !webp) throw new IOException("not an image");
    }

    /** Débit maximal vers le site d'images (partagé entre demandes des joueurs et pré-téléchargement). */
    private void throttle() throws InterruptedException {
        while (true) {
            long now = System.nanoTime(), at = nextRequestAt.get();
            long start = Math.max(now, at);
            if (nextRequestAt.compareAndSet(at, start + minIntervalNanos)) {
                if (start > now) TimeUnit.NANOSECONDS.sleep(start - now);
                return;
            }
        }
    }

    public static List<byte[]> chunks(byte[] data) {
        List<byte[]> out = new ArrayList<>();
        for (int i = 0; i < data.length; i += CHUNK_BYTES)
            out.add(Arrays.copyOfRange(data, i, Math.min(data.length, i + CHUNK_BYTES)));
        return out;
    }

    /** Réassemblage d'une image reçue en morceaux (dans n'importe quel ordre), côté client. */
    public static final class Assembly {
        private final byte[][] parts;
        private int received, size;

        public Assembly(int count) {
            if (count <= 0 || count > MAX_IMAGE_BYTES / CHUNK_BYTES + 1) throw new IllegalArgumentException("bad chunk count " + count);
            parts = new byte[count][];
        }

        /** @return l'image complète au dernier morceau, sinon {@code null}. */
        public byte[] add(int index, int count, byte[] data) {
            if (count != parts.length || index < 0 || index >= count) throw new IllegalArgumentException("bad chunk " + index + "/" + count);
            if (parts[index] != null) return null;
            size += data.length;
            if (size > MAX_IMAGE_BYTES) throw new IllegalArgumentException("image too large");
            parts[index] = data;
            if (++received < count) return null;
            byte[] out = new byte[size];
            int pos = 0;
            for (byte[] p : parts) { System.arraycopy(p, 0, out, pos, p.length); pos += p.length; }
            return out;
        }
    }

    static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
