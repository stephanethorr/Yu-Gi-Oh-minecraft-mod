package com.ygocraft.mod.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Payload du handshake de version (canal {@code ygocraft:handshake}, phase de CONFIGURATION, dans les deux sens).
 * Contenu encodé par {@link com.ygocraft.core.protocol.Handshake} — format gelé, lisible par toutes les versions.
 */
public record HandshakePayload(byte[] data) implements CustomPacketPayload {
    public static final int MAX_BYTES = 4096;

    public static final CustomPacketPayload.Type<HandshakePayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("ygocraft", "handshake"));

    public static final StreamCodec<FriendlyByteBuf, HandshakePayload> CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeByteArray(payload.data()),
            buf -> new HandshakePayload(buf.readByteArray(MAX_BYTES)));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
