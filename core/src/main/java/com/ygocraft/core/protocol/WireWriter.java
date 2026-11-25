package com.ygocraft.core.protocol;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.BiConsumer;

/** Écriture binaire compacte (varints zigzag, chaînes UTF-8 préfixées). Indépendant de Minecraft. */
public final class WireWriter {
    private final ByteArrayOutputStream out = new ByteArrayOutputStream(256);

    public WireWriter varLong(long v) {
        long z = (v << 1) ^ (v >> 63);                 // zigzag : les petits négatifs restent courts
        while ((z & ~0x7FL) != 0) {
            out.write((int) ((z & 0x7F) | 0x80));
            z >>>= 7;
        }
        out.write((int) z);
        return this;
    }

    public WireWriter varInt(int v) { return varLong(v); }

    public WireWriter bool(boolean b) { out.write(b ? 1 : 0); return this; }

    public WireWriter string(String s) {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        varInt(b.length);
        out.write(b, 0, b.length);
        return this;
    }

    public WireWriter nullableString(String s) {
        bool(s != null);
        return s == null ? this : string(s);
    }

    /** Enum nullable : ordinal, ou -1 pour null. */
    public WireWriter enumOrNull(Enum<?> e) { return varInt(e == null ? -1 : e.ordinal()); }

    public <T> WireWriter list(List<T> items, BiConsumer<WireWriter, T> each) {
        varInt(items.size());
        for (T t : items) each.accept(this, t);
        return this;
    }

    public WireWriter intList(List<Integer> items) { return list(items, WireWriter::varInt); }

    /** Octets bruts préfixés par leur longueur. */
    public WireWriter bytes(byte[] b) {
        varInt(b.length);
        out.write(b, 0, b.length);
        return this;
    }

    public byte[] toBytes() { return out.toByteArray(); }
}
