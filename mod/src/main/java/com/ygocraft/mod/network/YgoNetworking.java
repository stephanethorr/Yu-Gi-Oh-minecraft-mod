package com.ygocraft.mod.network;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.core.protocol.ProtocolException;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.duel.DuelManager;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Enregistrement du canal et routage des messages côté serveur. */
public final class YgoNetworking {
    private YgoNetworking() {}

    /** Appelé depuis l'entrypoint commun (les types de payload doivent exister des deux côtés). */
    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(YgoPayload.TYPE, YgoPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(YgoPayload.TYPE, YgoPayload.CODEC);

        // Les handlers de payload « play » sont exécutés sur le thread serveur.
        ServerPlayNetworking.registerGlobalReceiver(YgoPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            Message.C2S msg;
            try {
                msg = ProtocolCodec.decodeFromClient(payload.data());
            } catch (ProtocolException e) {
                YgoCraftMod.LOG.warn("Malformed YGOCraft message from {}: {}", player.getName().getString(), e.getMessage());
                return;
            }
            switch (msg) {
                case Message.DuelActionMsg a -> DuelManager.get().onDuelAction(player, a);
                case Message.CollectionRequest r -> com.ygocraft.mod.collection.CollectionService.onRequest(player, r);
                case Message.DeckEdit e -> com.ygocraft.mod.collection.DeckService.onEdit(player, e);
                case Message.ShopRequest s -> com.ygocraft.mod.collection.ShopService.onRequest(player);
                case Message.BuyBooster b -> com.ygocraft.mod.collection.ShopService.onBuy(player, b);
                case Message.BoosterContentsRequest q -> com.ygocraft.mod.collection.ShopService.onContents(player, q);
                case Message.ChallengeRequest c -> com.ygocraft.mod.duel.ChallengeService.onRequest(player, c);
                case Message.ChallengeAnswer a -> com.ygocraft.mod.duel.ChallengeService.onAnswer(player, a);
                case Message.SetSleeve s -> com.ygocraft.mod.duel.SleeveService.onSet(player, s);
                case Message.ConfigSave c -> com.ygocraft.mod.config.ConfigService.onSave(player, c);
                case Message.SellSurplus s -> com.ygocraft.mod.collection.SurplusService.onSell(player, s);
                case Message.TradeAction t -> com.ygocraft.mod.trade.TradeManager.get().onAction(player, t);
                case Message.LobbyAction l -> com.ygocraft.mod.duel.TableManager.onAction(player, l);
                case Message.DiskPlayersRequest d -> com.ygocraft.mod.duel.DiskLobbyManager.onKeyRequest(player);
                case Message.SpectateRequest s -> com.ygocraft.mod.duel.DiskLobbyManager.onSpectate(player, s.duelId());
                case Message.DiskInvite d -> com.ygocraft.mod.duel.DiskLobbyManager.onInvite(player, d);
                case Message.CardFilesRequest q -> com.ygocraft.mod.data.CardSyncServer.onRequest(player, q);
                case Message.ImageRequest q -> com.ygocraft.mod.images.ServerImages.onRequest(player, q);
                case Message.CareerChallenge c -> com.ygocraft.mod.career.CareerService.onChallenge(player, c);
                case Message.MillenniumAction a -> com.ygocraft.mod.millennium.MillenniumService.onAction(player, a);
            }
        });
    }

    public static void send(ServerPlayer player, Message.S2C message) {
        if (ServerPlayNetworking.canSend(player, YgoPayload.TYPE)) {
            ServerPlayNetworking.send(player, new YgoPayload(ProtocolCodec.encode(message)));
        }
    }
}
