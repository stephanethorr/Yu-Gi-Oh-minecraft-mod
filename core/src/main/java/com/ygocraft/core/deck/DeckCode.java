package com.ygocraft.core.deck;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Code de partage d'un deck (copier / coller entre joueurs) : {@code YGOC1:<nom>:<cartes>}, nom et cartes en base64
 * « URL » sans remplissage. Les cartes sont rangées par section (Main, Extra, Side), chaque carte une fois avec son
 * nombre d'exemplaires, en écarts croissants (code court : ~150 caractères pour un deck de 40). L'import accepte
 * aussi un fichier {@code .ydk} collé tel quel ({@code #main} / {@code #extra} / {@code !side}, un numéro par ligne).
 * Le code ne transporte QUE des numéros de cartes : le serveur revérifie tout à l'import (cartes possédées,
 * exemplaires, tailles), voir {@link DeckEditor#importDeck}.
 */
public final class DeckCode {
    private DeckCode() {}

    public static final String PREFIX = "YGOC1:";
    /** Au-delà, le texte collé est refusé sans être analysé (protège le serveur). */
    public static final int MAX_TEXT = 8_192;
    /** Au plus autant de cartes dans un deck importé (toutes sections). */
    public static final int MAX_CARDS = 200;

    /** Deck lu depuis un code ; {@code name} vide si le texte n'en donne pas (fichier .ydk). */
    public record Parsed(String name, List<Long> main, List<Long> extra, List<Long> side) {
        public Parsed {
            name = name == null ? "" : name;
            main = List.copyOf(main);
            extra = List.copyOf(extra);
            side = List.copyOf(side);
        }

        public int size() { return main.size() + extra.size() + side.size(); }
    }

    public static String encode(String name, List<Long> main, List<Long> extra, List<Long> side) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (List<Long> section : List.of(main, extra, side)) {
            TreeMap<Long, Integer> counts = new TreeMap<>();
            for (long id : section) counts.merge(id, 1, Integer::sum);
            varLong(out, counts.size());
            long prev = 0;
            for (var e : counts.entrySet()) {
                varLong(out, e.getKey() - prev);
                varLong(out, e.getValue());
                prev = e.getKey();
            }
        }
        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        return PREFIX + b64.encodeToString((name == null ? "" : name).getBytes(StandardCharsets.UTF_8)) + ":"
                + b64.encodeToString(out.toByteArray());
    }

    public static String encode(Deck deck) { return encode(deck.name(), deck.main(), deck.extra(), deck.side()); }

    /** Lit un code {@code YGOC1:} ou un fichier .ydk collé. Vide si le texte n'est ni l'un ni l'autre, ou trop gros. */
    public static Optional<Parsed> decode(String text) {
        if (text == null || text.length() > MAX_TEXT) return Optional.empty();
        String t = text.strip();
        try {
            if (t.startsWith(PREFIX)) return decodeCode(t.substring(PREFIX.length()));
            if (t.toLowerCase(Locale.ROOT).contains("#main")) return decodeYdk(t);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private static Optional<Parsed> decodeCode(String body) {
        String[] parts = body.split(":", -1);
        if (parts.length != 2) return Optional.empty();
        Base64.Decoder b64 = Base64.getUrlDecoder();
        String name = new String(b64.decode(parts[0]), StandardCharsets.UTF_8);
        byte[] data = b64.decode(parts[1]);
        int[] pos = {0};
        List<List<Long>> sections = new ArrayList<>();
        int total = 0;
        for (int s = 0; s < 3; s++) {
            long distinct = readVarLong(data, pos);
            if (distinct < 0 || distinct > MAX_CARDS) return Optional.empty();
            List<Long> cards = new ArrayList<>();
            long id = 0;
            for (int i = 0; i < distinct; i++) {
                long delta = readVarLong(data, pos), count = readVarLong(data, pos);
                if (delta <= 0 || count < 1 || count > MAX_CARDS) return Optional.empty();   // écarts > 0 : ids croissants, jamais 0
                id += delta;
                total += (int) count;
                if (total > MAX_CARDS) return Optional.empty();
                for (int c = 0; c < count; c++) cards.add(id);
            }
            sections.add(cards);
        }
        if (pos[0] != data.length) return Optional.empty();
        return Optional.of(new Parsed(name, sections.get(0), sections.get(1), sections.get(2)));
    }

    private static Optional<Parsed> decodeYdk(String text) {
        List<Long> main = new ArrayList<>(), extra = new ArrayList<>(), side = new ArrayList<>();
        List<Long> current = null;
        for (String raw : text.split("\\R")) {
            String line = raw.strip().toLowerCase(Locale.ROOT);
            if (line.isEmpty()) continue;
            if (line.startsWith("#main")) current = main;
            else if (line.startsWith("#extra")) current = extra;
            else if (line.startsWith("!side")) current = side;
            else if (line.startsWith("#") || line.startsWith("!")) continue;     // commentaires (« #created by … »)
            else if (current != null) {
                long id = Long.parseLong(line);
                if (id <= 0) return Optional.empty();
                current.add(id);
                if (main.size() + extra.size() + side.size() > MAX_CARDS) return Optional.empty();
            }
        }
        if (main.isEmpty() && extra.isEmpty() && side.isEmpty()) return Optional.empty();
        return Optional.of(new Parsed("", main, extra, side));
    }

    private static void varLong(ByteArrayOutputStream out, long v) {
        while ((v & ~0x7FL) != 0) {
            out.write((int) ((v & 0x7F) | 0x80));
            v >>>= 7;
        }
        out.write((int) v);
    }

    private static long readVarLong(byte[] data, int[] pos) {
        long v = 0;
        for (int shift = 0; shift < 64; shift += 7) {
            if (pos[0] >= data.length) throw new IllegalArgumentException("truncated");
            byte b = data[pos[0]++];
            v |= (long) (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return v;
        }
        throw new IllegalArgumentException("varlong too long");
    }
}
