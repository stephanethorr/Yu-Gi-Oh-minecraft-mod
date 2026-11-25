package com.ygocraft.mod.network;

import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.protocol.Handshake;
import com.ygocraft.core.protocol.ProtocolException;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.config.ServerConfigLoader;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;

import java.util.function.Consumer;

/**
 * Handshake de version côté serveur, pendant la phase de CONFIGURATION (le joueur n'est pas encore dans le monde) :
 * le serveur envoie son {@link Handshake.ServerHello}, le client répond ; protocole différent ou mod absent →
 * déconnexion avec un message clair (traduit, avec repli anglais pour un client sans le mod) et le lien de téléchargement.
 */
public final class HandshakeServer {
    private HandshakeServer() {}

    /** Tâche de configuration : terminée quand le client a répondu avec un protocole compatible. */
    private record HelloTask(Handshake.ServerHello hello) implements ConfigurationTask {
        static final ConfigurationTask.Type TYPE = new ConfigurationTask.Type("ygocraft:handshake");

        @Override public void start(Consumer<Packet<?>> sender) {
            sender.accept(ServerConfigurationNetworking.createClientboundPacket(new HandshakePayload(Handshake.encode(hello))));
        }

        @Override public ConfigurationTask.Type type() { return TYPE; }
    }

    public static void init() {
        PayloadTypeRegistry.clientboundConfiguration().register(HandshakePayload.TYPE, HandshakePayload.CODEC);
        PayloadTypeRegistry.serverboundConfiguration().register(HandshakePayload.TYPE, HandshakePayload.CODEC);

        ServerConfigurationConnectionEvents.CONFIGURE.register((listener, server) -> {
            Handshake.ServerHello hello = serverHello();
            if (ServerConfigurationNetworking.canSend(listener, HandshakePayload.TYPE)) {
                listener.addTask(new HelloTask(hello));
            } else if (ServerConfigLoader.get().requireClientMod()) {
                refuse(listener, Handshake.check(hello, null).orElseThrow(), "?");    // client sans le mod
            }
        });

        ServerConfigurationNetworking.registerGlobalReceiver(HandshakePayload.TYPE, (payload, context) -> {
            ServerConfigurationPacketListenerImpl listener = context.packetListener();
            Handshake.ServerHello hello = serverHello();
            Handshake.ClientHello client;
            try {
                client = Handshake.decodeClient(payload.data());
            } catch (ProtocolException | RuntimeException e) {
                refuse(listener, Handshake.check(hello, null).orElseThrow(), "?");
                return;
            }
            var refusal = Handshake.check(hello, client);
            if (refusal.isPresent()) {
                YgoCraftMod.LOG.info("YGOCraft handshake refused: client protocol {} ({}), server protocol {} ({})",
                        client.protocol(), client.modVersion(), hello.protocol(), hello.modVersion());
                refuse(listener, refusal.get(), client.modVersion());
            } else {
                listener.completeTask(HelloTask.TYPE);
            }
        });
    }

    static Handshake.ServerHello serverHello() {
        ServerConfig c = ServerConfigLoader.get();
        return new Handshake.ServerHello(ModInfo.protocol(), ModInfo.version(), c.downloadUrl(), c.images().full(), c.images().small());
    }

    private static void refuse(ServerConfigurationPacketListenerImpl listener, Handshake.Refusal r, String clientVersion) {
        listener.disconnect(Component.translatableWithFallback(r.translationKey(), Handshake.fallbackText(r, clientVersion),
                r.requiredVersion(), r.downloadUrl(), clientVersion));
    }
}
