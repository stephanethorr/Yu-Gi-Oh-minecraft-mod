package com.ygocraft.mod;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.mod.api.CardScriptProvider;
import com.ygocraft.mod.duel.DuelManager;
import com.ygocraft.mod.network.YgoNetworking;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entrypoint commun (client + serveur dédié). Ne JAMAIS référencer de classe client ici.
 *
 * Ordre d'initialisation (chaque étape = une classe dédiée, à implémenter étape par étape) :
 * <ol>
 *   <li>{@code YgoRegistries} : items (Classeur, Duel Disk, Booster scellé), bloc Table de duel + BlockEntity,
 *       composants de données (ygocraft:owner).</li>
 *   <li>{@code YgoNetworking} : payloads (handshake, données de cartes fragmentées, collection paginée,
 *       actions/états de duel, échanges) + tâche de configuration pour le handshake de version.</li>
 *   <li>{@code CardDataReloader} : listener de ressources serveur (datapacks ygocraft/…) asynchrone,
 *       construit un {@code InMemoryCardCatalog} puis le publie atomiquement.</li>
 *   <li>{@code ServerConfigLoader} : config/ygocraft/server.json (déblocages, banlist, économie…).</li>
 *   <li>{@code ProfileManager} : chargement à la connexion, sauvegarde asynchrone atomique, flush périodique.</li>
 *   <li>{@code DuelManager} : duels actifs, timeouts, portée Duel Disk, spectateurs.</li>
 *   <li>Commandes admin : /ygo reload, /ygo give, /ygo currency, /ygo unlock.</li>
 * </ol>
 */
public final class YgoCraftMod implements ModInitializer {
    public static final String MOD_ID = "ygocraft";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

    /** Registre global des scripts, rempli une fois au démarrage (thread-safe, lecture seule ensuite). */
    public static final CardScriptRegistry SCRIPTS = new CardScriptRegistry();

    @Override
    public void onInitialize() {
        for (var container : FabricLoader.getInstance().getEntrypointContainers("ygocraft:card_scripts", CardScriptProvider.class)) {
            try {
                container.getEntrypoint().registerScripts(SCRIPTS);
            } catch (RuntimeException e) {
                LOG.error("Card scripts from mod '{}' failed to register", container.getProvider().getMetadata().getId(), e);
            }
        }
        com.ygocraft.mod.entity.YgoEntities.init();
        com.ygocraft.mod.effect.YgoEffects.init();
        com.ygocraft.mod.item.YgoItems.init();
        com.ygocraft.mod.block.YgoBlocks.init();
        com.ygocraft.mod.block.ShadowBlocks.init();
        com.ygocraft.mod.block.ShadowBeacon.init();
        com.ygocraft.mod.shadow.ShadowFluids.init();
        com.ygocraft.mod.shadow.ShadowRealm.init();
        com.ygocraft.mod.entity.BoosterVillagers.init();
        com.ygocraft.mod.places.Places.init();
        com.ygocraft.mod.collection.ShopAccess.init();               // boutique : PNJ ou Boutique portable seulement          // métier de villageois (bloc : Table d'échange)
        com.ygocraft.mod.item.YgoCreativeTab.init();
        com.ygocraft.mod.item.ChestBoosters.init();
        com.ygocraft.mod.item.DiskWearTracker.init();
        com.ygocraft.mod.profile.WalletTracker.init();
        com.ygocraft.mod.item.ChestMoneyBags.init();
        YgoNetworking.init();
        com.ygocraft.mod.network.HandshakeServer.init();
        com.ygocraft.mod.data.CardSyncServer.init();
        com.ygocraft.mod.images.ServerImages.init();
        com.ygocraft.mod.millennium.MillenniumService.init();
        DuelManager.init();
        com.ygocraft.mod.daily.DailyService.init();
        com.ygocraft.mod.duel.HologramService.init();
        com.ygocraft.mod.data.CardDataReloader.register();
        com.ygocraft.mod.biome.BiomeDuels.register();
        com.ygocraft.mod.config.ServerConfigLoader.init();
        com.ygocraft.mod.profile.ProfileManager.init();
        com.ygocraft.mod.profile.BoosterDelivery.init();
        com.ygocraft.mod.command.YgoCommands.init();
        com.ygocraft.mod.api.YgoApiImpl.init();
        com.ygocraft.mod.trade.TradeManager.init();
        com.ygocraft.mod.career.CareerService.init();
        com.ygocraft.mod.career.Champions.init();
        LOG.info("YGOCraft initialised: {} card scripts registered", SCRIPTS.size());
        // TODO(étape suivante) : YgoRegistries.init(); CardDataReloader.register(); ServerConfigLoader; ProfileManager…
    }
}
