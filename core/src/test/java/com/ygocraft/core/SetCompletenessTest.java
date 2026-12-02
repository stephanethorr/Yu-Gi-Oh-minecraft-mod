package com.ygocraft.core;

import com.ygocraft.core.booster.BoosterOpener;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.rules.SetCompleteness;
import com.ygocraft.core.rules.UnlockPolicy;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Une extension pas finie (carte à effet sans script) reste verrouillée, même à la bonne date ou forcée. */
class SetCompletenessTest {
    @Test
    void anUnfinishedSetStaysLockedWhateverTheDate() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadSets("lob", "lod", "pgd");
        var scripts = RealDuel.scripts();
        var missing = SetCompleteness.missingScripts(catalog, scripts::has);
        assertFalse(missing.containsKey("LOB"), "LOB est finie");
        assertFalse(missing.containsKey("LOD"), "LOD est finie");
        boolean pgdDone = !missing.containsKey("PGD");
        UnlockPolicy late = new UnlockPolicy(LocalDate.of(2030, 1, 1), Set.of("PGD"), Set.of());
        UnlockPolicy policy = SetCompleteness.lockIncomplete(late, missing.keySet());
        assertTrue(policy.isSetUnlocked(catalog.set("LOB").orElseThrow()));
        assertTrue(policy.isSetUnlocked(catalog.set("LOD").orElseThrow()));
        assertEquals(pgdDone, policy.isSetUnlocked(catalog.set("PGD").orElseThrow()),
                "PGD n'est débloquée que si toutes ses cartes ont un script, même forcée et à la bonne date");
        if (!pgdDone) {
            // aucune carte propre à PGD ne sort d'un booster, même aléatoire
            BoosterOpener opener = new BoosterOpener(catalog, policy, ShopTest.rarities());
            var pgd = RandomBoosterShopTest.boosters("pgd").getFirst();
            assertTrue(opener.pool(pgd).isEmpty(), "booster PGD verrouillé");
            var random = com.ygocraft.core.booster.ShopListing.randomBooster(RandomBoosterShopTest.boosters("lob", "lod", "pgd"), opener,
                    Set.of("classic"), Set.of()).orElseThrow();
            assertTrue(RandomBoosterShopTest.setsDrawn(random, opener, catalog, 200).stream().noneMatch("PGD"::equals));
        }
        // sans extension incomplète : la règle est inchangée
        assertSame(late, SetCompleteness.lockIncomplete(late, Set.of()));
    }

    @Test
    void normalMonstersAndPlainFusionsNeedNoScript() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadSets("lob");
        assertTrue(catalog.all().stream().filter(c -> c.isNormalMonster()).noneMatch(SetCompleteness::needsScript));
        assertTrue(catalog.all().stream().anyMatch(SetCompleteness::needsScript));
        assertEquals(Set.of("LOB"), SetCompleteness.missingScripts(catalog, id -> false).keySet(), "rien de scripté : incomplète");
    }
}
