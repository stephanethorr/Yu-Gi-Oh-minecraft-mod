package com.ygocraft.mod.client;

/**
 * Réglages propres à chaque joueur (config/ygocraft/client.json). Purement visuels :
 * ils ne changent JAMAIS les règles appliquées par le serveur.
 *
 * @param responsePrompts   afficher l'invite « Voulez-vous répondre ? [Choisir une carte] / [Passer] »
 * @param highlightPlayable faire briller les cartes activables / cibles légales
 * @param autoPassWhenNone  passer automatiquement si rien n'est activable (après un délai aléatoire,
 *                          pour ne pas révéler à l'adversaire qu'on n'a rien)
 * @param cardLanguage      langue des noms/textes ("en", "fr"…), repli sur "en"
 * @param imageCacheMb      quota disque du cache d'illustrations
 */
public record ClientSettings(boolean responsePrompts, boolean highlightPlayable, boolean autoPassWhenNone,
                             String cardLanguage, int imageCacheMb) {
    public static final ClientSettings DEFAULT = new ClientSettings(true, true, false, "fr", 1024);
}
