package com.ygocraft.core;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.core.sync.CardFileSync;
import com.ygocraft.core.sync.CardFileSync.FileRef;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

class CardFileSyncTest {

    @Test
    void onlyUnknownFilesAreRequested() {
        byte[] lob = "{\"set\":\"LOB\"}".getBytes(StandardCharsets.UTF_8), mrd = "{\"set\":\"MRD\"}".getBytes(StandardCharsets.UTF_8);
        List<FileRef> offer = List.of(new FileRef("ygocraft:cards/lob", CardFileSync.sha256(lob), lob.length),
                new FileRef("monpack:cards/mrd", CardFileSync.sha256(mrd), mrd.length));
        assertEquals(List.of("monpack:cards/mrd"), CardFileSync.missing(offer, Set.of(CardFileSync.sha256(lob))));
        assertTrue(CardFileSync.missing(offer, Set.of(CardFileSync.sha256(lob), CardFileSync.sha256(mrd))).isEmpty());
    }

    @Test
    void bigFileTravelsInChunksAndIsVerified() {
        StringBuilder sb = new StringBuilder("{\"cards\":[");
        SplittableRandom rng = new SplittableRandom(1);
        for (int i = 0; i < 40_000; i++) sb.append("\"").append(Long.toHexString(rng.nextLong())).append("\",");
        sb.append("\"x\"]}");
        byte[] file = sb.toString().getBytes(StandardCharsets.UTF_8);
        String hash = CardFileSync.sha256(file);
        List<byte[]> chunks = CardFileSync.chunks(CardFileSync.gzip(file));
        assertTrue(chunks.size() > 1, "plusieurs morceaux");
        CardFileSync.Assembly a = new CardFileSync.Assembly(hash, chunks.size());
        byte[] done = null;
        for (int i = chunks.size() - 1; i >= 0; i--) {                     // ordre quelconque
            byte[] r = a.add(i, chunks.get(i));
            if (i > 0) assertNull(r); else done = r;
        }
        assertArrayEquals(file, done);

        CardFileSync.Assembly bad = new CardFileSync.Assembly("0".repeat(64), chunks.size());
        for (int i = 0; i < chunks.size() - 1; i++) bad.add(i, chunks.get(i));
        assertThrows(IllegalArgumentException.class, () -> bad.add(chunks.size() - 1, chunks.getLast()), "empreinte vérifiée");
        assertThrows(IllegalArgumentException.class, () -> new CardFileSync.Assembly(hash, 0));

        // les messages traversent le codec
        var offerMsg = new Message.CardFilesOffer(List.of(new FileRef("a:cards/x", hash, file.length)));
        assertEquals(offerMsg, ProtocolCodec.decode(ProtocolCodec.encode(offerMsg)));
        var req = new Message.CardFilesRequest(List.of("a:cards/x"));
        assertEquals(req, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(req)));
        var chunk = new Message.CardFileChunk("a:cards/x", hash, 0, chunks.size(), chunks.getFirst());
        var back = (Message.CardFileChunk) ProtocolCodec.decode(ProtocolCodec.encode(chunk));
        assertArrayEquals(chunks.getFirst(), back.data());
        assertEquals(chunks.size(), back.count());
    }
}
