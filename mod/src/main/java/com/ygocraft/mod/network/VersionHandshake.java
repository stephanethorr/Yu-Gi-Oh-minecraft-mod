package com.ygocraft.mod.network;

import java.util.Optional;

/**
 * Vérification de compatibilité client/serveur, faite pendant la phase de CONFIGURATION de
 * la connexion (avant que le joueur n'apparaisse dans le monde).
 *
 * <ol>
 *   <li>Serveur → client : {@link ServerHello} (protocole, version, hash des données, URL de téléchargement).</li>
 *   <li>Client → serveur : {@link ClientHello}.</li>
 *   <li>Le serveur appelle {@link #check} ; si un message est renvoyé, il déconnecte le joueur avec
 *       ce message (traduit). Pas de réponse en N secondes = mod absent → même traitement.</li>
 * </ol>
 * Partie Fabric (enregistrement des payloads, ServerConfigurationConnectionEvents) :
 * voir {@code YgoNetworking}.
 */
public final class VersionHandshake {
    private VersionHandshake() {}

    public record ServerHello(int protocol, String modVersion, long dataHash, String downloadUrl,
                              String imageUrlFull, String imageUrlSmall) {}

    public record ClientHello(int protocol, String modVersion, String language) {}

    /** @return clé de traduction + arguments du message de refus, ou vide si compatible. */
    public static Optional<Refusal> check(ServerHello server, ClientHello client) {
        if (client == null) {
            return Optional.of(new Refusal("ygocraft.handshake.missing_mod", server.modVersion(), server.downloadUrl()));
        }
        if (client.protocol() != server.protocol()) {
            String key = client.protocol() < server.protocol()
                    ? "ygocraft.handshake.client_outdated" : "ygocraft.handshake.server_outdated";
            return Optional.of(new Refusal(key, server.modVersion(), server.downloadUrl()));
        }
        return Optional.empty();
    }

    /** Ex. « Ce serveur requiert YGOCraft 0.1.0 — télécharge-le ici : https://… ». */
    public record Refusal(String translationKey, String requiredVersion, String downloadUrl) {}
}
