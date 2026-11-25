package com.ygocraft.core;

import com.ygocraft.core.protocol.Handshake;
import com.ygocraft.core.protocol.Handshake.ClientHello;
import com.ygocraft.core.protocol.Handshake.ServerHello;
import com.ygocraft.core.protocol.WireWriter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HandshakeTest {
    static final ServerHello SERVER = new ServerHello(10, "0.1.0-alpha.19", "https://example.org/releases",
            "https://img/{id}.jpg", "https://img/small/{id}.jpg");

    @Test
    void sameProtocolIsAcceptedOtherwiseAClearRefusal() {
        assertTrue(Handshake.check(SERVER, new ClientHello(10, "0.1.0-alpha.19", "fr_fr")).isEmpty());
        assertEquals(Handshake.MISSING_MOD, Handshake.check(SERVER, null).orElseThrow().translationKey());
        var old = Handshake.check(SERVER, new ClientHello(9, "0.1.0-alpha.17", "fr_fr")).orElseThrow();
        assertEquals(Handshake.CLIENT_OUTDATED, old.translationKey());
        assertEquals("0.1.0-alpha.19", old.requiredVersion());
        assertEquals("https://example.org/releases", old.downloadUrl());
        assertEquals(Handshake.SERVER_OUTDATED, Handshake.check(SERVER, new ClientHello(11, "0.2.0", "en_us")).orElseThrow().translationKey());
        assertTrue(Handshake.fallbackText(old, "0.1.0-alpha.17").contains("https://example.org/releases"));
    }

    @Test
    void frozenFormatRoundTripsAndToleratesNewerFields() {
        assertEquals(SERVER, Handshake.decodeServer(Handshake.encode(SERVER)));
        ClientHello c = new ClientHello(10, "0.1.0-alpha.19", "fr_fr");
        assertEquals(c, Handshake.decodeClient(Handshake.encode(c)));
        // une version future ajoute un champ à la fin : l'ancien lecteur l'ignore
        byte[] future = new WireWriter().varInt(2).varInt(12).string("0.3.0").string("fr_fr").varInt(42).toBytes();
        assertEquals(new ClientHello(12, "0.3.0", "fr_fr"), Handshake.decodeClient(future));
    }
}
