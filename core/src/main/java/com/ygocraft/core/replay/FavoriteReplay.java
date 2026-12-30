package com.ygocraft.core.replay;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.core.protocol.ProtocolException;
import com.ygocraft.core.protocol.WireReader;
import com.ygocraft.core.protocol.WireWriter;

import java.util.List;

/**
 * Une relecture côté CLIENT : les images déjà filtrées pour ce joueur (jamais le deck adverse ni la graine). C'est ce
 * qu'un favori enregistre sur son PC ; aucun moteur n'est nécessaire pour la revoir.
 */
public record FavoriteReplay(long savedAt, Message.DuelOpened opened, List<Message.DuelSnapshot> frames) {
    private static final int FORMAT = 1, MAX_FRAMES = 100_000;

    public FavoriteReplay { frames = List.copyOf(frames); }

    public int turns() { return frames.isEmpty() ? 0 : frames.getLast().view().turnNumber(); }

    public byte[] encode() {
        WireWriter w = new WireWriter().varInt(FORMAT).varLong(savedAt).bytes(ProtocolCodec.encode(opened));
        w.list(frames, (ww, f) -> ww.bytes(ProtocolCodec.encode(f)));
        return w.toBytes();
    }

    /** @throws ProtocolException fichier abîmé ou d'un format que cette version ne lit plus */
    public static FavoriteReplay decode(byte[] data) {
        WireReader r = new WireReader(data);
        if (r.varInt() != FORMAT) throw new ProtocolException("unknown replay format");
        long savedAt = r.varLong();
        if (!(ProtocolCodec.decode(r.bytes()) instanceof Message.DuelOpened opened)) throw new ProtocolException("bad replay");
        List<Message.DuelSnapshot> frames = r.list(rr -> {
            if (!(ProtocolCodec.decode(rr.bytes()) instanceof Message.DuelSnapshot s)) throw new ProtocolException("bad replay");
            return s;
        }, MAX_FRAMES);
        r.expectEnd();
        if (frames.isEmpty()) throw new ProtocolException("empty replay");
        return new FavoriteReplay(savedAt, opened, frames);
    }
}
