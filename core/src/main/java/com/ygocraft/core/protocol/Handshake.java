package com.ygocraft.core.protocol;

import java.util.Optional;

/**
 * Vérification de compatibilité client/serveur, faite pendant la phase de CONFIGURATION de la connexion
 * (avant que le joueur n'apparaisse dans le monde), sur un canal dédié {@code ygocraft:handshake}.
 *
 * <ol>
 *   <li>Serveur → client : {@link ServerHello} (protocole, version du mod, URL de téléchargement, URLs d'images).</li>
 *   <li>Client → serveur : {@link ClientHello} (protocole, version, langue).</li>
 *   <li>Le serveur appelle {@link #check} : un refus = déconnexion avec un message clair et le lien de téléchargement.
 *       Un client sans le mod ne peut pas recevoir le canal : même traitement (si le serveur exige le mod).</li>
 * </ol>
 *
 * <p><b>Format GELÉ</b> : contrairement au reste du protocole, ces deux messages doivent rester lisibles par TOUTES
 * les versions (c'est justement eux qui détectent les différences). On peut seulement AJOUTER des champs à la fin ;
 * le lecteur ignore ce qu'il ne connaît pas.</p>
 */
public final class Handshake {
    private Handshake() {}

    /** Version du format des deux messages ci-dessous (indépendante de {@code protocol_version}). */
    public static final int FORMAT = 1;

    public record ServerHello(int protocol, String modVersion, String downloadUrl, String imageUrlFull, String imageUrlSmall) {}

    public record ClientHello(int protocol, String modVersion, String language) {}

    /** Refus : clé de traduction, version requise (celle du serveur), lien de téléchargement. */
    public record Refusal(String translationKey, String requiredVersion, String downloadUrl) {}

    public static final String MISSING_MOD = "ygocraft.handshake.missing_mod";
    public static final String CLIENT_OUTDATED = "ygocraft.handshake.client_outdated";
    public static final String SERVER_OUTDATED = "ygocraft.handshake.server_outdated";

    /** @return le refus, ou vide si client et serveur parlent le même protocole. {@code client == null} = mod absent. */
    public static Optional<Refusal> check(ServerHello server, ClientHello client) {
        if (client == null) return Optional.of(new Refusal(MISSING_MOD, server.modVersion(), server.downloadUrl()));
        if (client.protocol() == server.protocol()) return Optional.empty();
        String key = client.protocol() < server.protocol() ? CLIENT_OUTDATED : SERVER_OUTDATED;
        return Optional.of(new Refusal(key, server.modVersion(), server.downloadUrl()));
    }

    /** Message de repli en anglais (client sans le mod, ou trop ancien pour connaître la clé de traduction). */
    public static String fallbackText(Refusal r, String clientVersion) {
        return switch (r.translationKey()) {
            case MISSING_MOD -> "This server requires the YGOCraft mod " + r.requiredVersion() + ". Download it: " + r.downloadUrl();
            case CLIENT_OUTDATED -> "Your YGOCraft mod (" + clientVersion + ") is too old: this server uses " + r.requiredVersion()
                    + ". Download it: " + r.downloadUrl();
            default -> "This server's YGOCraft (" + r.requiredVersion() + ") is older than yours (" + clientVersion
                    + "). Ask the server admin to update, or install the matching version: " + r.downloadUrl();
        };
    }

    // ------------------------------------------------------------------ format binaire (gelé)

    public static byte[] encode(ServerHello h) {
        return new WireWriter().varInt(FORMAT).varInt(h.protocol()).string(h.modVersion()).string(h.downloadUrl())
                .string(h.imageUrlFull()).string(h.imageUrlSmall()).toBytes();
    }

    public static byte[] encode(ClientHello h) {
        return new WireWriter().varInt(FORMAT).varInt(h.protocol()).string(h.modVersion()).string(h.language()).toBytes();
    }

    /** Lecture tolérante : les champs ajoutés par une version plus récente sont ignorés. */
    public static ServerHello decodeServer(byte[] data) {
        WireReader r = new WireReader(data);
        r.varInt();                                                            // format
        return new ServerHello(r.varInt(), r.string(), r.string(), r.string(), r.string());
    }

    public static ClientHello decodeClient(byte[] data) {
        WireReader r = new WireReader(data);
        r.varInt();
        return new ClientHello(r.varInt(), r.string(), r.string());
    }
}
