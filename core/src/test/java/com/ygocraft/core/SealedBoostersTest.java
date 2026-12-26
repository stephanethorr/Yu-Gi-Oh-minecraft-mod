package com.ygocraft.core;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterOpener;
import com.ygocraft.core.booster.SealedBoosters;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.rules.UnlockPolicy;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

/** Boosters scellés des coffres : seulement les extensions débloquées, Booster aléatoire, probabilité. */
class SealedBoostersTest {
    static BoosterDefinition future() throws Exception {
        BoosterDefinition lob = ShopTest.lob();
        return new BoosterDefinition("ygocraft:future_classic", "Future", "classic", 100, List.of("FUT"), lob.slots(), "");
    }

    @Test
    void onlyUnlockedBoostersCanBeFoundAndTheRandomBoosterMixesThem() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadLob();
        BoosterOpener opener = new BoosterOpener(catalog, UnlockPolicy.everythingUnlocked(), ShopTest.rarities());
        BoosterDefinition lob = ShopTest.lob();
        List<BoosterDefinition> available = SealedBoosters.available(List.of(future(), lob), opener, Set.of());
        assertEquals(List.of(lob), available, "une extension sans carte débloquée (future) ne sort jamais d'un coffre");
        assertTrue(SealedBoosters.available(List.of(lob), opener, Set.of(lob.id())).isEmpty(), "booster désactivé");

        BoosterOpener beforeRelease = new BoosterOpener(catalog, new UnlockPolicy(LocalDate.of(2001, 1, 1), Set.of(), Set.of()), ShopTest.rarities());
        assertTrue(SealedBoosters.available(List.of(lob), beforeRelease, Set.of()).isEmpty());
        assertTrue(SealedBoosters.pickForChest(List.of(), 1.0, new SplittableRandom(1)).isEmpty(), "rien de débloqué : pas de booster");

        BoosterDefinition random = SealedBoosters.randomBooster(available).orElseThrow();
        assertEquals(SealedBoosters.RANDOM_ID, random.id());
        assertEquals(lob.slots(), random.slots(), "mêmes taux que les autres boosters");
        assertEquals(Set.of("LOB"), new HashSet<>(random.sets()));
        assertEquals(9, opener.open(random, new SplittableRandom(3)).size());
        assertEquals(random, SealedBoosters.resolve(SealedBoosters.RANDOM_ID, available).orElseThrow());
        assertEquals(lob, SealedBoosters.resolve(lob.id(), available).orElseThrow());
        assertTrue(SealedBoosters.resolve("ygocraft:future_classic", available).isEmpty(), "objet d'une extension non débloquée");
    }

    @Test
    void aboutHalfOfTheChestsContainABooster() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadLob();
        BoosterOpener opener = new BoosterOpener(catalog, UnlockPolicy.everythingUnlocked(), ShopTest.rarities());
        List<BoosterDefinition> available = SealedBoosters.available(List.of(ShopTest.lob()), opener, Set.of());
        SplittableRandom rng = new SplittableRandom(42);
        int found = 0, random = 0;
        for (int i = 0; i < 10_000; i++) {
            var pick = SealedBoosters.pickForChest(available, 0.5, rng);
            if (pick.isPresent()) found++;
            if (pick.filter(SealedBoosters.RANDOM_ID::equals).isPresent()) random++;
        }
        assertTrue(found > 4700 && found < 5300, "≈ 1 coffre sur 2 : " + found);
        assertTrue(random > 2200 && random < 2800, "Booster aléatoire ≈ la moitié des boosters trouvés (2 choix) : " + random);
        assertTrue(SealedBoosters.pickForChest(available, 0.0, rng).isEmpty());
    }

    @Test
    void duelTerminalDuelistPacksAndHiddenArsenalStayOutOfChests() {
        var found = SealedBoosters.BUNDLED.stream()
                .map(b -> new com.ygocraft.core.booster.BoosterDefinition(b.id(), b.setName(), "classic", 100, java.util.List.of("X"), java.util.List.of()))
                .filter(d -> !SealedBoosters.inChests(d)).map(d -> d.id()).toList();
        assertTrue(found.containsAll(java.util.List.of("ygocraft:ha07_classic", "ygocraft:dp10_classic", "ygocraft:dt07_classic")), found.toString());
        assertTrue(found.stream().allMatch(id -> id.matches("ygocraft:(dt|dp|ha).*")), "les extensions principales restent : " + found);
    }
}
