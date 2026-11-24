package com.ygocraft.core.profile;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Persistance des profils. Implémentation par défaut (mod) : un fichier JSON par joueur,
 * écriture asynchrone et atomique (.tmp + ATOMIC_MOVE). Une implémentation SQL peut être
 * fournie via l'API pour les gros serveurs.
 */
public interface ProfileStore {
    CompletableFuture<PlayerProfile> load(UUID uuid);

    /** Sauvegarde hors thread serveur ; l'instantané est pris sous le verrou du profil. */
    CompletableFuture<Void> save(PlayerProfile profile);
}
