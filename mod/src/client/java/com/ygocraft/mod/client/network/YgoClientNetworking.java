package com.ygocraft.mod.client.network;

import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.core.protocol.ProtocolException;
import com.ygocraft.mod.client.duel.ClientDuelState;
import com.ygocraft.mod.network.YgoPayload;
import com.ygocraft.mod.client.screen.DuelScreen;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/** Réception/envoi côté client. Les handlers « play » s'exécutent sur le thread client. */
public final class YgoClientNetworking {
    private YgoClientNetworking() {}

    /** État du duel affiché (un seul duel à la fois côté client). */
    public static final ClientDuelState DUEL = new ClientDuelState();

    public static void init() {
        // pochette choisie : envoyée au serveur à chaque connexion (il la montre à l'adversaire pendant les duels)
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            com.ygocraft.mod.client.data.ClientBanlist.set(null);   // liste du serveur précédent oubliée (le nouveau l'envoie)
            send(new Message.SetSleeve(com.ygocraft.mod.client.ClientConfig.current().sleeve()));
        });
        ClientPlayNetworking.registerGlobalReceiver(YgoPayload.TYPE, (payload, context) -> {
            Message msg;
            try {
                msg = ProtocolCodec.decode(payload.data());
            } catch (ProtocolException e) {
                return;   // serveur incompatible : le handshake de version l'aurait normalement refusé
            }
            if (msg instanceof Message.CollectionPage page) {          // Classeur : ouvrir ou mettre à jour l'écran
                Minecraft mc = context.client();
                if (mc.gui.screen() instanceof com.ygocraft.mod.client.screen.BinderScreen b) b.update(page);
                else if (page.open()) mc.gui.setScreen(new com.ygocraft.mod.client.screen.BinderScreen(page));
                return;
            }
            if (msg instanceof Message.CareerState career) {          // carrière solo
                Minecraft mc = context.client();
                if (mc.gui.screen() instanceof com.ygocraft.mod.client.career.CareerScreen c) c.update(career);
                else if (career.open()) mc.gui.setScreen(new com.ygocraft.mod.client.career.CareerScreen(career));
                return;
            }
            if (msg instanceof Message.ConfigState cfg) {             // /ygo config
                Minecraft mc = context.client();
                if (mc.gui.screen() instanceof com.ygocraft.mod.client.screen.ConfigScreen c) c.update(cfg);
                else if (cfg.open()) mc.gui.setScreen(new com.ygocraft.mod.client.screen.ConfigScreen(cfg));
                return;
            }
            if (msg instanceof Message.BanlistState banlist) {          // icônes interdite / limitée des cartes
                com.ygocraft.mod.client.data.ClientBanlist.set(banlist.banlist());
                return;
            }
            if (msg instanceof Message.CardFilesOffer offer) {         // fichiers de cartes des datapacks du serveur
                com.ygocraft.mod.client.data.CardSyncClient.onOffer(offer);
                return;
            }
            if (msg instanceof Message.TutorialState t) {              // bouton des duels guidés dans l'inventaire
                com.ygocraft.mod.client.tutorial.TutorialButton.set(t.pending());
                return;
            }
            if (msg instanceof Message.MillenniumState st) {           // objets du Millénium : progression, emplacements
                com.ygocraft.mod.client.millennium.ClientMillennium.update(st);
                return;
            }
            if (msg instanceof Message.MillenniumWearers mw) {         // objets affichés derrière les joueurs
                com.ygocraft.mod.client.millennium.ClientMillennium.update(mw);
                return;
            }
            if (msg instanceof Message.ImageChunk chunk) {             // image de secours envoyée par le serveur
                com.ygocraft.mod.client.image.ServerImageFallback.onChunk(chunk);
                return;
            }
            if (msg instanceof Message.CardFileChunk chunk) {
                com.ygocraft.mod.client.data.CardSyncClient.onChunk(chunk);
                return;
            }
            if (msg instanceof Message.TradeState trade) {             // échange : ouvrir, mettre à jour ou fermer
                Minecraft mc = context.client();
                if (mc.gui.screen() instanceof com.ygocraft.mod.client.screen.TradeScreen t) {
                    if (trade.open()) t.update(trade); else t.closedByServer();
                } else if (trade.open()) mc.gui.setScreen(new com.ygocraft.mod.client.screen.TradeScreen(trade));
                return;
            }
            if (msg instanceof Message.ShopState shop) {               // boutique : ouvrir ou mettre à jour
                Minecraft mc = context.client();
                if (mc.gui.screen() instanceof com.ygocraft.mod.client.screen.ShopScreen s) s.update(shop);
                else if (shop.open()) mc.gui.setScreen(new com.ygocraft.mod.client.screen.ShopScreen(shop));
                return;
            }
            if (msg instanceof Message.BoosterOpened opened) {         // ouverture animée du booster acheté
                if (context.client().gui.screen() instanceof com.ygocraft.mod.client.screen.ShopScreen s) s.opened(opened);
                return;
            }
            if (msg instanceof Message.ChallengeOffer offer) {          // défi / échange proposé : un écran, pas le chat
                // jamais pendant un duel (le serveur le refuse déjà) : l'écran de duel ne doit pas être remplacé
                if (com.ygocraft.mod.client.screen.DuelAwayHud.duelActive()) return;
                var mc = context.client();
                var current = mc.gui.screen();
                mc.gui.setScreen(new com.ygocraft.mod.client.challenge.ChallengeOfferScreen(offer,
                        current instanceof com.ygocraft.mod.client.challenge.ChallengeOfferScreen ? null : current));
                return;
            }
            if (msg instanceof Message.DiskPlayers players) {           // Duel Disk : joueurs à portée
                context.client().gui.setScreen(new com.ygocraft.mod.client.screen.DiskScreen(players));
                return;
            }
            if (msg instanceof Message.LobbyState lobby) {             // salon d'attente (Table de duel, Duel Disk)
                Minecraft mc = context.client();
                if (mc.gui.screen() instanceof com.ygocraft.mod.client.screen.LobbyScreen l) {
                    if (lobby.open()) l.update(lobby); else l.closedByServer();
                } else if (lobby.open()) mc.gui.setScreen(new com.ygocraft.mod.client.screen.LobbyScreen(lobby));
                return;
            }
            if (msg instanceof Message.DiskWearers wearers) {          // Duel Disks portés au bras gauche
                com.ygocraft.mod.client.render.DuelDiskArmLayer.update(wearers);
                return;
            }
            if (msg instanceof Message.BoosterContents contents) {      // aperçu du contenu d'un booster
                if (context.client().gui.screen() instanceof com.ygocraft.mod.client.screen.ShopScreen s) s.contents(contents);
                return;
            }
            if (msg instanceof Message.SurplusSold sold) {             // vente des exemplaires en trop
                if (context.client().gui.screen() instanceof com.ygocraft.mod.client.screen.BinderScreen b) b.sold(sold);
                return;
            }
            if (msg instanceof Message.WalletState wallet) {           // solde affiché à droite de l'inventaire
                com.ygocraft.mod.client.screen.WalletHud.set(wallet.balance());
                return;
            }
            if (msg instanceof Message.DeckState deckState) {         // onglet Decks du Classeur
                if (context.client().gui.screen() instanceof com.ygocraft.mod.client.screen.BinderScreen b) b.update(deckState);
                return;
            }
            if (msg instanceof Message.HologramState holo) {            // monstres des duels proches, dans le monde
                com.ygocraft.mod.client.render.HologramRenderer.update(holo);
                return;
            }
            if (msg instanceof Message.S2C s2c) {
                if (com.ygocraft.mod.client.replay.ReplayPlayback.receive(s2c)) return;   // replay envoyé par le serveur
                boolean applied = DUEL.apply(s2c);
                // Duel annulé (API) : on ferme l'écran, sans écran de résultat.
                if (s2c instanceof Message.DuelClosed c && c.reasonKey().equals("ygocraft.duel.end." + DuelSession.REASON_CANCELLED)) {
                    if (applied) {
                        com.ygocraft.mod.client.screen.DuelAwayHud.reset();
                        if (context.client().gui.screen() instanceof DuelScreen) context.client().gui.setScreen(null);
                    }
                    return;
                }
                // Ouvre l'écran au début du duel, et le rouvre si le joueur l'a fermé (Échap) mais doit agir.
                boolean mustAct = s2c instanceof Message.DuelPrompt p && p.kind() != Message.PromptKind.WAIT
                        && p.kind() != Message.PromptKind.OVER && !DUEL.isSpectator();
                // « Retour à la réalité » (touche Défier) : pas de réouverture automatique, sauf pour le résultat.
                boolean ended = s2c instanceof Message.DuelClosed c && c.duelId().equals(DUEL.duelId()) && !DUEL.isSpectator();
                if (s2c instanceof Message.DuelOpened || ended) com.ygocraft.mod.client.screen.DuelAwayHud.reset();
                if (s2c instanceof Message.DuelOpened || ended || (mustAct && com.ygocraft.mod.client.screen.DuelAwayHud.autoReopen())) {
                    Minecraft mc = context.client();
                    if (!(mc.gui.screen() instanceof DuelScreen)) mc.gui.setScreen(new DuelScreen());
                }
            }
        });
    }

    public static void send(Message.C2S message) {
        if (ClientPlayNetworking.canSend(YgoPayload.TYPE)) {
            ClientPlayNetworking.send(new YgoPayload(ProtocolCodec.encode(message)));
        }
    }
}
