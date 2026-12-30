package com.example.ygoaddon;

import com.ygocraft.mod.api.YgoApi;
import com.ygocraft.mod.api.YgoEvents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Exemple d'add-on : écoute des événements et, au démarrage, vérifie que tout ce qu'il apporte est en place. */
public final class ExampleAddon implements ModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("ygocraft_addon_example");

    @Override
    public void onInitialize() {
        YgoEvents.DUEL_ENDED.register((duelId, winner, reason) -> LOG.info("Duel {} fini : {} ({})", duelId, winner, reason));
        YgoEvents.CURRENCY_CHANGED.register((player, before, after) -> LOG.info("Solde de {} : {} -> {}",
                player.getName().getString(), before, after));
        YgoEvents.DAILY_QUEST_COMPLETED.register((player, quest, reward) -> LOG.info("Défi {} terminé", quest));
        YgoEvents.CAREER_STEP_WON.register((player, step) -> LOG.info("Palier de carrière {}", step));
        YgoEvents.TUTORIAL_COMPLETED.register((player, lesson) -> LOG.info("Leçon {} réussie", lesson));
        ServerLifecycleEvents.SERVER_STARTED.register(ExampleAddon::selfCheck);
    }

    /** La CI cherche « ADDON-EXEMPLE OK » dans le journal du serveur. */
    private static void selfCheck(MinecraftServer server) {
        var api = YgoApi.get();
        check("carte du datapack", api.cards().find(990000001L).isPresent());
        check("script de la carte", api.scripts().has(990000001L));
        check("booster disponible", api.giveableBoosters().stream()
                .anyMatch(b -> b.id().equals("ygocraft_addon_example:addon")));
        check("fonction avec les commandes /ygo", server.getFunctions()
                .get(Identifier.fromNamespaceAndPath("ygocraft_addon_example", "reward")).isPresent());
        check("liste du datapack", com.ygocraft.mod.config.ServerConfigLoader.get().banlist().semiLimited().contains(990000001L));
        LOG.info("ADDON-EXEMPLE OK");
    }

    private static void check(String what, boolean ok) {
        if (!ok) throw new IllegalStateException("ADDON-EXEMPLE ÉCHEC : " + what);
    }
}
