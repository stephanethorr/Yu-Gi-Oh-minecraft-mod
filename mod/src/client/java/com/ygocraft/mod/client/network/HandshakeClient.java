package com.ygocraft.mod.client.network;

import com.ygocraft.core.protocol.Handshake;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.network.HandshakePayload;
import com.ygocraft.mod.network.ModInfo;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.minecraft.client.Minecraft;

/**
 * Handshake de version côté client : à la réception du {@link Handshake.ServerHello} (phase de configuration),
 * répond avec notre protocole et notre version. C'est le serveur qui décide (et déconnecte avec un message clair
 * en cas d'incompatibilité) ; on journalise seulement l'écart côté client.
 */
public final class HandshakeClient {
    private HandshakeClient() {}

    private static volatile Handshake.ServerHello lastServerHello;

    /** Dernier ServerHello reçu (pour les tests / le diagnostic). */
    public static Handshake.ServerHello lastServerHello() { return lastServerHello; }

    public static void init() {
        ClientConfigurationNetworking.registerGlobalReceiver(HandshakePayload.TYPE, (payload, context) -> {
            Handshake.ServerHello server = Handshake.decodeServer(payload.data());
            lastServerHello = server;
            com.ygocraft.mod.client.image.ClientImages.useServerTemplates(server.imageUrlFull(), server.imageUrlSmall());
            String language = Minecraft.getInstance().getLanguageManager().getSelected();
            Handshake.ClientHello mine = new Handshake.ClientHello(ModInfo.protocol(), ModInfo.version(), language);
            if (mine.protocol() != server.protocol())
                YgoCraftMod.LOG.warn("YGOCraft: server protocol {} ({}) differs from ours {} ({})",
                        server.protocol(), server.modVersion(), mine.protocol(), mine.modVersion());
            context.responseSender().sendPacket(new HandshakePayload(Handshake.encode(mine)));
        });
    }
}
