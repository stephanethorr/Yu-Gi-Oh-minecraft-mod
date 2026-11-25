package com.ygocraft.mod.item;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.SealedBoosters;
import com.ygocraft.mod.collection.ShopService;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.data.CardDataReloader;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;

import java.util.List;
import java.util.SplittableRandom;

/**
 * Boosters scellés dans les coffres : à chaque génération du contenu d'un coffre (toute table {@code chests/…} :
 * vanilla, autres mods, datapacks), probabilité {@code boosters.chest_booster_chance} d'y ajouter un booster choisi
 * parmi ceux dont l'extension est débloquée À CET INSTANT sur le serveur (ou le Booster aléatoire).
 */
public final class ChestBoosters {
    private ChestBoosters() {}

    public static void init() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (!table.is(key -> key.identifier().getPath().startsWith("chests/"))) return;
            var data = CardDataReloader.data();
            if (data == null) return;
            var cfg = ServerConfigLoader.get().boosters();
            List<BoosterDefinition> available = SealedBoosters.available(data.boosters().values(), ShopService.opener(), cfg.disabled());
            SplittableRandom rng = new SplittableRandom(context.getRandom().nextLong());
            SealedBoosters.pickForChest(available, cfg.chestBoosterChance(), rng)
                    .flatMap(id -> SealedBoosters.resolve(id, available))
                    .ifPresent(def -> drops.add(SealedBoosterItem.create(def)));
        });
    }
}
