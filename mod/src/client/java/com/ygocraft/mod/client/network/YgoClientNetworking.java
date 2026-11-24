package com.ygocraft.mod.client.network;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.core.protocol.ProtocolException;
import com.ygocraft.mod.client.duel.ClientDuelState;
import com.ygocraft.mod.network.YgoPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Réception/envoi côté client. Les handlers « play » s'exécutent sur le thread client. */
public final class YgoClientNetworking {
    private YgoClientNetworking() {}

    /** État du duel affiché (un seul duel à la fois côté client). */
    public static final ClientDuelState DUEL = new ClientDuelState();

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(YgoPayload.TYPE, (payload, context) -> {
            Message msg;
            try {
                msg = ProtocolCodec.decode(payload.data());
            } catch (ProtocolException e) {
                return;   // serveur incompatible : le handshake de version l'aurait normalement refusé
            }
            if (msg instanceof Message.S2C s2c) {
                DUEL.apply(s2c);
                // TODO(étape suivante) : ouvrir DuelScreen sur DuelOpened, le fermer sur DuelClosed
            }
        });
    }

    public static void send(Message.C2S message) {
        if (ClientPlayNetworking.canSend(YgoPayload.TYPE)) {
            ClientPlayNetworking.send(new YgoPayload(ProtocolCodec.encode(message)));
        }
    }
}
