package com.ygocraft.core;

import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.economy.EconomyRules;
import com.ygocraft.core.profile.AdminGrants;
import com.ygocraft.core.profile.PlayerProfile;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Commandes d'administration : toutes les cartes en 3 exemplaires, points pour les boosters. */
class AdminGrantsTest {
    @Test
    void everyCardEndsWithAtLeastThreeCopiesAndNothingIsTakenAway() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadLob();
        Set<Long> all = AdminGrants.cards(catalog, null);
        assertEquals(catalog.all().size(), all.size(), "chaque carte du catalogue une seule fois");
        assertTrue(all.size() > 100);

        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        long first = all.iterator().next(), second = all.stream().skip(1).findFirst().orElseThrow();
        p.lock().lock();
        try {
            p.addCards(first, 5);                                   // déjà plus que 3 : on n'y touche pas
            p.addCards(second, 1);                                  // 1 → complété à 3
        } finally {
            p.lock().unlock();
        }
        int added = AdminGrants.topUp(p, all, AdminGrants.COPIES);
        assertEquals(3 * all.size() - 3 - 1, added, "seuls les exemplaires manquants");
        for (long id : all) assertTrue(p.count(id) >= 3, "carte " + id);
        assertEquals(5, p.count(first), "rien n'est retiré");
        assertEquals(3, p.count(second));
        assertTrue(p.isDirty(), "le profil sera sauvegardé");
        assertEquals(0, AdminGrants.topUp(p, all, AdminGrants.COPIES), "relancer la commande n'ajoute rien");
        assertFalse(p.lock().isHeldByCurrentThread(), "verrou relâché");
    }

    @Test
    void unfinishedSetsGiveNothing() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadLob();
        assertEquals(AdminGrants.cards(catalog, null), AdminGrants.cards(catalog, null, Set.of()), "tout est fini : tout");
        assertTrue(AdminGrants.cards(catalog, null, Set.of("LOB")).isEmpty(), "LOB pas finie : aucune de ses cartes");
        assertTrue(AdminGrants.cards(catalog, "lob", Set.of("LOB")).isEmpty());
        assertEquals(AdminGrants.cards(catalog, "lob"), AdminGrants.cards(catalog, "lob", Set.of("XYZ")), "une autre extension pas finie ne change rien");
    }

    @Test
    void aSingleSetCanBeTargetedAndCodesAreSuggested() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadLob();
        assertEquals(List.of("LOB"), AdminGrants.setCodes(catalog));
        assertEquals(AdminGrants.cards(catalog, null), AdminGrants.cards(catalog, "lob"), "insensible à la casse");
        assertTrue(AdminGrants.cards(catalog, "XYZ").isEmpty(), "extension inconnue → rien");
        assertEquals(AdminGrants.cards(catalog, null), AdminGrants.cards(catalog, "  "), "vide = tout");
    }

    @Test
    void pointsAreCreditedUpToTheConfiguredCap() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        assertEquals(500, EconomyRules.credit(p, 500, 1_000));
        assertEquals(500, EconomyRules.credit(p, AdminGrants.MAX_POINTS, 1_000), "plafond du solde respecté");
        assertEquals(1_000, p.wallet());
        assertEquals(0, EconomyRules.credit(p, 10, 1_000));
    }
}
