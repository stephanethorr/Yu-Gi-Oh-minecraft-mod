package com.ygocraft.mod.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Unique payload Fabric du mod (canal {@code ygocraft:main}), dans les deux sens.
 * Il ne transporte que des octets ; le contenu est encodé/décodé par
 * {@code com.ygocraft.core.protocol.ProtocolCodec} (Java pur, testé).
 */
public record YgoPayload(byte[] data) implements CustomPacketPayload {
    public static final int MAX_BYTES = 1 << 20;

    public static final CustomPacketPayload.Type<YgoPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("ygocraft", "main"));

    public static final StreamCodec<RegistryFriendlyByteBuf, YgoPayload> CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeByteArray(payload.data()),
            buf -> new YgoPayload(buf.readByteArray(MAX_BYTES)));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
