package com.ygocraft.mod.client;

import net.fabricmc.api.ClientModInitializer;

/**
 * Entrypoint client uniquement.
 * <ol>
 *   <li>{@code ClientSettings} : config/ygocraft/client.json (aides visuelles, langue des cartes, quota cache).</li>
 *   <li>{@code CardImageCache} : cache d'illustrations (disque + LRU mémoire) ; {@code tickRenderThread()} appelé à chaque frame.</li>
 *   <li>{@code ClientCardData} : index des extensions reçu au handshake + cache disque des JSON par hash.</li>
 *   <li>Écrans : {@code BinderScreen} (collection + decks), {@code DuelScreen}, {@code TradeScreen}, {@code ShopScreen}.</li>
 *   <li>Récepteurs réseau client (handshake, pages de collection, états/événements de duel, invites de réponse).</li>
 * </ol>
 */
public final class YgoCraftClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        com.ygocraft.mod.client.network.YgoClientNetworking.init();
        com.ygocraft.mod.client.network.HandshakeClient.init();
        com.ygocraft.mod.client.image.ServerImageFallback.init();   // images de secours demandées au serveur
        com.ygocraft.mod.client.render.DuelDiskArmLayer.init();
        com.ygocraft.mod.client.render.MillenniumOrbitLayer.init();   // objets du Millénium derrière le joueur
        com.ygocraft.mod.client.millennium.ClientMillennium.init();
        com.ygocraft.mod.client.tutorial.TutorialButton.init();
        com.ygocraft.mod.client.screen.MillenniumInventory.init();    // bulles et quêtes dans l'inventaire
        com.ygocraft.mod.client.render.MerchantRenderer.init();
        com.ygocraft.mod.client.render.DuelistRenderer.init();
        com.ygocraft.mod.client.render.ShadowBeaconRenderer.init();
        com.ygocraft.mod.client.render.HologramRenderer.init();   // monstres des duels dans le monde
        com.ygocraft.mod.client.render.GuardianRenderer.init();
        com.ygocraft.mod.client.render.WraithRenderer.init();
        com.ygocraft.mod.client.render.ShadowFluidModels.init();
        com.ygocraft.mod.client.challenge.ChallengeKeys.init();
        com.ygocraft.mod.client.screen.WalletHud.init();
        com.ygocraft.mod.client.career.CareerButton.init();
        com.ygocraft.mod.client.screen.DuelAwayHud.init();        // bandeau « duel en cours » hors de l'écran de duel
        com.ygocraft.mod.client.ClientConfig.load();                 // config/ygocraft/client.json
    }
}
