package com.ygocraft.core;

import com.ygocraft.core.images.ImageMirror;
import com.ygocraft.core.images.ImageMirror.Kind;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Images de secours du serveur : copie locale, vérification, découpage et protocole. */
class ImageMirrorTest {

    static byte[] jpeg(int size) {
        byte[] b = new byte[size];
        b[0] = (byte) 0xFF; b[1] = (byte) 0xD8; b[2] = (byte) 0xFF;
        for (int i = 3; i < size; i++) b[i] = (byte) i;
        return b;
    }

    @Test
    void downloadsOnceThenServesTheLocalCopy(@TempDir Path dir) throws Exception {
        List<String> calls = new ArrayList<>();
        byte[] img = jpeg(5000);
        ImageMirror m = new ImageMirror(dir, url -> { calls.add(url); return img; }, 1000);
        String key = ImageMirror.key(Kind.SMALL, 89631139L, "");
        assertFalse(m.has(Kind.SMALL, key));
        assertArrayEquals(img, m.get(Kind.SMALL, key, "https://example.org/89631139.jpg"));
        assertTrue(m.has(Kind.SMALL, key));
        // site injoignable ensuite : la copie locale suffit, sans nouvel appel
        ImageMirror offline = new ImageMirror(dir, url -> { throw new IOException("down"); }, 1000);
        assertArrayEquals(img, offline.get(Kind.SMALL, key, "https://example.org/89631139.jpg"));
        assertEquals(1, calls.size());
        assertFalse(Files.exists(m.file(Kind.SMALL, key).resolveSibling(key + ".img.tmp")));
    }

    @Test
    void refusesWhatIsNotAnImageAndNonHttps(@TempDir Path dir) {
        ImageMirror html = new ImageMirror(dir, url -> "<html>error</html>".getBytes(), 1000);
        assertThrows(IOException.class, () -> html.get(Kind.FULL, "1", "https://example.org/1.jpg"));
        assertFalse(html.has(Kind.FULL, "1"));
        ImageMirror ok = new ImageMirror(dir, url -> jpeg(100), 1000);
        assertThrows(IOException.class, () -> ok.get(Kind.FULL, "2", "http://example.org/2.jpg"));
        assertThrows(IOException.class, () -> ImageMirror.check(jpeg(ImageMirror.MAX_IMAGE_BYTES + 1)));
        assertThrows(IllegalArgumentException.class, () -> ok.file(Kind.FULL, "../secret"));
    }

    @Test
    void packKeysAreStableAndDistinct() {
        String a = ImageMirror.key(Kind.PACK, 0, "https://example.org/lob.png");
        assertEquals(a, ImageMirror.key(Kind.PACK, 0, "https://example.org/lob.png"));
        assertNotEquals(a, ImageMirror.key(Kind.PACK, 0, "https://example.org/mrd.png"));
        assertTrue(a.matches("[0-9a-f]{32}"));
    }

    @Test
    void chunksReassembleInAnyOrder() {
        byte[] img = jpeg(ImageMirror.CHUNK_BYTES * 2 + 77);
        List<byte[]> parts = ImageMirror.chunks(img);
        assertEquals(3, parts.size());
        ImageMirror.Assembly a = new ImageMirror.Assembly(3);
        assertNull(a.add(2, 3, parts.get(2)));
        assertNull(a.add(0, 3, parts.get(0)));
        assertNull(a.add(0, 3, parts.get(0)));                    // doublon ignoré
        assertArrayEquals(img, a.add(1, 3, parts.get(1)));
        assertThrows(IllegalArgumentException.class, () -> new ImageMirror.Assembly(1000));
        assertThrows(IllegalArgumentException.class, () -> new ImageMirror.Assembly(2).add(5, 2, new byte[1]));
    }

    @Test
    void protocolRoundTrip() {
        var req = new Message.ImageRequest(7, Kind.PACK, 0, "https://example.org/lob.png");
        assertEquals(req, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(req)));
        var chunk = new Message.ImageChunk(7, 1, 2, new byte[]{1, 2, 3});
        var back = (Message.ImageChunk) ProtocolCodec.decode(ProtocolCodec.encode(chunk));
        assertEquals(Map.of(7, 1, 1, 2), Map.of(back.requestId(), back.index(), back.index(), back.count()));
        assertTrue(Arrays.equals(new byte[]{1, 2, 3}, back.data()));
    }
}
