package com.ygocraft.core.rules;

import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.catalog.CardSetInfo;

import java.time.LocalDate;
import java.util.Set;

/**
 * Règle de déblocage (serveur uniquement).
 * <ol>
 *   <li>{@code forceLock} gagne toujours ;</li>
 *   <li>puis {@code forceUnlock} ;</li>
 *   <li>sinon une extension est débloquée si {@code releaseDate <= currentDate}.</li>
 * </ol>
 * Les entrées force_* sont soit un code d'extension (« LOB »), soit un ID de carte (« 89631139 »).
 * Une carte est débloquée si elle est forcée, ou si au moins une de ses extensions l'est.
 */
public record UnlockPolicy(LocalDate currentDate, Set<String> forceUnlock, Set<String> forceLock) {

    public UnlockPolicy {
        forceUnlock = Set.copyOf(forceUnlock);
        forceLock = Set.copyOf(forceLock);
    }

    public static UnlockPolicy everythingUnlocked() {
        return new UnlockPolicy(LocalDate.MAX, Set.of(), Set.of());
    }

    public boolean isSetUnlocked(CardSetInfo set) {
        if (forceLock.contains(set.code())) return false;
        if (forceUnlock.contains(set.code())) return true;
        return !set.releaseDate().isAfter(currentDate);
    }

    public boolean isCardUnlocked(long cardId, CardCatalog catalog) {
        String id = Long.toString(cardId);
        if (forceLock.contains(id)) return false;
        if (forceUnlock.contains(id)) return true;
        for (CardPrinting p : catalog.printings(cardId)) {
            if (catalog.set(p.setCode()).map(this::isSetUnlocked).orElse(false)) return true;
        }
        return false;
    }
}
