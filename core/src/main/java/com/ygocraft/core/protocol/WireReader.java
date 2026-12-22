package com.ygocraft.core.protocol;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Lecture binaire défensive : toute donnée malformée lève {@link ProtocolException}
 * (le message est alors ignoré et le joueur éventuellement déconnecté), jamais une
 * exception non contrôlée sur le thread serveur.
 */
public final class WireReader {
    public static final int MAX_LIST = 4096;
    public static final int MAX_STRING_BYTES = 32 * 1024;
    public static final int MAX_BYTES = 512 * 1024;

    private final byte[] data;
    private int pos;

    public WireReader(byte[] data) { this.data = data; }

    private int readByte() {
        if (pos >= data.length) throw new ProtocolException("unexpected end of message");
        return data[pos++] & 0xFF;
    }

    public long varLong() {
        long z = 0;
        for (int shift = 0; shift < 70; shift += 7) {
            int b = readByte();
            z |= (long) (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return (z >>> 1) ^ -(z & 1);
        }
        throw new ProtocolException("varint too long");
    }

    public int varInt() {
        long v = varLong();
        if (v < Integer.MIN_VALUE || v > Integer.MAX_VALUE) throw new ProtocolException("int out of range");
        return (int) v;
    }

    public boolean bool() { return readByte() != 0; }

    public String string() {
        int len = varInt();
        if (len < 0 || len > MAX_STRING_BYTES || pos + len > data.length) throw new ProtocolException("bad string length " + len);
        String s = new String(data, pos, len, StandardCharsets.UTF_8);
        pos += len;
        return s;
    }

    public String nullableString() { return bool() ? string() : null; }

    /** Octets bruts (au plus {@link #MAX_BYTES}). */
    public byte[] bytes() {
        int len = varInt();
        if (len < 0 || len > MAX_BYTES || pos + len > data.length) throw new ProtocolException("bad byte array length " + len);
        byte[] b = java.util.Arrays.copyOfRange(data, pos, pos + len);
        pos += len;
        return b;
    }

    public <E extends Enum<E>> E enumOrNull(Class<E> type) {
        int o = varInt();
        if (o == -1) return null;
        E[] values = type.getEnumConstants();
        if (o < 0 || o >= values.length) throw new ProtocolException("bad " + type.getSimpleName() + " ordinal " + o);
        return values[o];
    }

    public <E extends Enum<E>> E enumValue(Class<E> type) {
        E e = enumOrNull(type);
        if (e == null) throw new ProtocolException("null " + type.getSimpleName());
        return e;
    }

    public <T> List<T> list(Function<WireReader, T> each) { return list(each, MAX_LIST); }

    /** Liste dont la taille normale peut dépasser {@link #MAX_LIST} ({@code max} reste borné par {@link #MAX_BYTES}). */
    public <T> List<T> list(Function<WireReader, T> each, int max) {
        int n = varInt();
        if (n < 0 || n > max) throw new ProtocolException("bad list size " + n);
        List<T> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(each.apply(this));
        return List.copyOf(out);
    }

    public List<Integer> intList() { return list(WireReader::varInt); }

    public void expectEnd() {
        if (pos != data.length) throw new ProtocolException((data.length - pos) + " trailing bytes");
    }
}
