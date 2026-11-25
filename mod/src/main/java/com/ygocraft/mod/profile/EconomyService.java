package com.ygocraft.mod.profile;

import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.economy.EconomyRules;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.config.ServerConfigLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Monnaie côté serveur : récompenses de duel et quotidienne, toujours via {@link EconomyRules} (verrou, plafond),
 * avec un message au joueur (montant, raison, nouveau solde) et une trace dans le journal.
 */
public final class EconomyService {
    private EconomyService() {}

    private static net.minecraft.server.MinecraftServer server;

    public static void setServer(net.minecraft.server.MinecraftServer s) { server = s; }

    /** Nom de la monnaie dans la langue du joueur (configuré dans server.json). */
    public static String currencyName(ServerPlayer player) {
        ServerConfig.Economy eco = ServerConfigLoader.get().economy();
        String lang = player == null ? "en" : player.clientInformation().language();
        return lang != null && lang.startsWith("fr") ? eco.currencyNameFr() : eco.currencyNameEn();
    }

    /** Crédite un joueur connecté (plafonné) et le prévient. @return montant réellement crédité. */
    public static long reward(UUID playerId, long amount, String reasonKey) {
        var profile = ProfileManager.get().online(playerId).orElse(null);
        if (profile == null) return 0;
        long added = EconomyRules.credit(profile, amount, ServerConfigLoader.get().economy().maxBalance());
        ServerPlayer player = server == null ? null : server.getPlayerList().getPlayer(playerId);
        if (player != null) {
            Component msg = added > 0
                    ? Component.translatable("ygocraft.economy.reward", added, currencyName(player),
                    Component.translatable(reasonKey), profile.wallet())
                    : Component.translatable("ygocraft.economy.cap_reached", profile.wallet(), currencyName(player));
            player.sendSystemMessage(msg.copy().withStyle(s -> s.withColor(0xFFD54F)));
        }
        YgoCraftMod.LOG.info("Economy: +{} to {} ({}), balance {}", added, playerId, reasonKey, profile.wallet());
        return added;
    }

    /** À la connexion (profil chargé) : récompense quotidienne si pas encore reçue aujourd'hui. */
    public static void dailyLogin(ServerPlayer player) {
        var profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        if (profile == null) return;
        long added = EconomyRules.daily(profile, ServerConfigLoader.get().economy(), LocalDate.now());
        if (added > 0) {
            player.sendSystemMessage(Component.translatable("ygocraft.economy.reward", added, currencyName(player),
                    Component.translatable("ygocraft.economy.reward.daily"), profile.wallet()).withStyle(s -> s.withColor(0xFFD54F)));
            YgoCraftMod.LOG.info("Economy: daily +{} to {}, balance {}", added, player.getName().getString(), profile.wallet());
        }
    }
}
