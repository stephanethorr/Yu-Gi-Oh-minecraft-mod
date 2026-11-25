package com.ygocraft.core.sync;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Transfert des fichiers de cartes du serveur vers les clients (extensions ajoutées par datapack) — Java pur, testé.
 * <ol>
 *   <li>à la connexion, le serveur annonce ses fichiers : identifiant + empreinte SHA-256 du contenu ;</li>
 *   <li>le client demande ceux qu'il n'a pas (ni dans le .jar, ni dans son cache disque, comparés par empreinte) ;</li>
 *   <li>le serveur les envoie compressés (gzip) en morceaux de {@link #CHUNK_BYTES} ; le client les réassemble,
 *       VÉRIFIE l'empreinte, puis les met en cache : ils ne seront plus retéléchargés.</li>
 * </ol>
 */
public final class CardFileSync {
    private CardFileSync() {}

    public static final int CHUNK_BYTES = 256 * 1024;
    /** Taille maximale d'un fichier décompressé accepté (protection contre une « bombe » gzip). */
    public static final int MAX_FILE_BYTES = 64 * 1024 * 1024;

    public record FileRef(String fileId, String sha256, int size) {}

    public static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Fichiers à demander : ceux dont l'empreinte n'est pas déjà connue du client. */
    public static List<String> missing(List<FileRef> offered, Set<String> knownHashes) {
        List<String> out = new ArrayList<>();
        for (FileRef f : offered) if (!knownHashes.contains(f.sha256())) out.add(f.fileId());
        return out;
    }

    public static byte[] gzip(byte[] data) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(Math.max(64, data.length / 4));
        try (GZIPOutputStream gz = new GZIPOutputStream(bos)) {
            gz.write(data);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bos.toByteArray();
    }

    public static byte[] gunzip(byte[] data) {
        try (GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(data))) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = gz.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > MAX_FILE_BYTES) throw new IllegalArgumentException("card file too large");
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalArgumentException("bad gzip data", e);
        }
    }

    /** Découpe des données (déjà compressées) en morceaux. */
    public static List<byte[]> chunks(byte[] data) {
        List<byte[]> out = new ArrayList<>();
        for (int i = 0; i < data.length; i += CHUNK_BYTES)
            out.add(Arrays.copyOfRange(data, i, Math.min(data.length, i + CHUNK_BYTES)));
        if (out.isEmpty()) out.add(new byte[0]);
        return out;
    }

    /** Réassemblage côté client d'un fichier reçu en morceaux (dans n'importe quel ordre). */
    public static final class Assembly {
        private final String sha256;
        private final byte[][] parts;
        private int received;

        public Assembly(String sha256, int count) {
            if (count <= 0 || count > MAX_FILE_BYTES / CHUNK_BYTES + 1) throw new IllegalArgumentException("bad chunk count " + count);
            this.sha256 = sha256;
            this.parts = new byte[count][];
        }

        /** @return le fichier décompressé et vérifié quand le dernier morceau arrive, sinon {@code null}. */
        public byte[] add(int index, byte[] part) {
            if (index < 0 || index >= parts.length) throw new IllegalArgumentException("bad chunk index " + index);
            if (parts[index] == null) received++;
            parts[index] = part;
            if (received < parts.length) return null;
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            for (byte[] p : parts) all.writeBytes(p);
            byte[] file = gunzip(all.toByteArray());
            if (!sha256(file).equals(sha256)) throw new IllegalArgumentException("card file hash mismatch");
            return file;
        }
    }
}
