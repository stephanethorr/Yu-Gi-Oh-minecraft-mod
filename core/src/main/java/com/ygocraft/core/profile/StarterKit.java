package com.ygocraft.core.profile;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterOpener;
import com.ygocraft.core.catalog.CardPrinting;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Cadeau de bienvenue, donné UNE seule fois par joueur (drapeau persistant {@code starter_granted}) :
 * un solde de départ + quelques boosters classiques ouverts automatiquement.
 */
public final class StarterKit {
    private StarterKit() {}

    public record Settings(long startingBalance, int welcomeBoosters) {
        public static final Settings DEFAULT = new Settings(500, 3);
    }

    /** @return les cartes reçues (vide si le cadeau a déjà été donné). */
    public static List<CardPrinting> grantIfNeeded(PlayerProfile profile, Settings settings, BoosterOpener opener,
                                                   BoosterDefinition welcomeBooster, RandomGenerator rng) {
        profile.lock().lock();
        try {
            if (profile.starterGranted()) return List.of();
            List<CardPrinting> cards = new ArrayList<>();
            if (welcomeBooster != null) {
                for (int i = 0; i < settings.welcomeBoosters(); i++) cards.addAll(opener.open(welcomeBooster, rng));
            }
            for (CardPrinting p : cards) profile.addCards(p.cardId(), 1);
            profile.setWallet(profile.wallet() + settings.startingBalance());
            profile.markStarterGranted();
            return cards;
        } finally {
            profile.lock().unlock();
        }
    }
}
