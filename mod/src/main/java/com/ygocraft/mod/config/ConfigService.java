package com.ygocraft.mod.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.config.ConfigEditor;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.network.YgoNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/** Côté serveur de {@code /ygo config} : droit opérateur vérifié à chaque fois, fichier lu et écrit hors du thread serveur. */
public final class ConfigService {
    private ConfigService() {}

    private static boolean allowed(ServerPlayer player) {
        return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(player.createCommandSourceStack());
    }

    private static Message.ConfigState note(String statusKey, String detail) {
        return new Message.ConfigState(false, "", "", List.of(), List.of(), statusKey, detail);
    }

    public static void open(ServerPlayer player) { send(player, true, "", ""); }

    private static void send(ServerPlayer player, boolean open, String statusKey, String detail) {
        if (!allowed(player)) {
            YgoNetworking.send(player, note("ygocraft.config.error.forbidden", ""));
            return;
        }
        MinecraftServer server = player.level().getServer();
        var catalog = CardDataReloader.catalog();
        List<String> sets = catalog.sets().stream().map(s -> s.code() + "|" + s.name()).sorted().toList();
        List<String> boosters = CardDataReloader.data().boosters().values().stream()
                .map(b -> b.id() + "|" + b.category() + "|" + b.name()).sorted().toList();
        CompletableFuture.supplyAsync(() -> {
            try {
                String json = Files.readString(ServerConfigLoader.path(), StandardCharsets.UTF_8);
                JsonParser.parseString(json).getAsJsonObject();
                return new Message.ConfigState(open, json, ConfigEditor.version(json), sets, boosters, statusKey, detail);
            } catch (Exception e) {
                com.ygocraft.mod.YgoCraftMod.LOG.error("Could not read {}: {}", ServerConfigLoader.path(), e.getMessage());
                return note("ygocraft.config.error.reload", "");
            }
        }).thenAccept(msg -> server.execute(() -> {
            if (msg.json().isEmpty()) player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(msg.statusKey()));
            YgoNetworking.send(player, msg);
        }));
    }

    /** {@code /ygo config ban|unban <type>} (commande réservée aux opérateurs, console comprise). */
    public static int banType(net.minecraft.commands.CommandSourceStack src, MonsterFrame type, boolean ban) {
        MinecraftServer server = src.getServer();
        String name = type.name().toLowerCase(Locale.ROOT);
        CompletableFuture.supplyAsync(() -> {
            try {
                String json = Files.readString(ServerConfigLoader.path(), StandardCharsets.UTF_8);
                JsonElement now = ConfigEditor.get(JsonParser.parseString(json).getAsJsonObject(), PATH);
                JsonArray list = new JsonArray();
                if (now != null && now.isJsonArray()) for (JsonElement e : now.getAsJsonArray())
                    if (!e.getAsString().equalsIgnoreCase(name)) list.add(e);
                if (ban) list.add(name);
                JsonObject changes = new JsonObject();
                changes.add(PATH, list);
                return ConfigEditor.save(ServerConfigLoader.path(), ConfigEditor.version(json), changes, ServerConfigLoader.defaultJson());
            } catch (Exception e) {
                return new ConfigEditor.Result(ConfigEditor.Status.IO_ERROR, String.valueOf(e.getMessage()));
            }
        }).thenAccept(result -> server.execute(() -> {
            if (result.status() != ConfigEditor.Status.SAVED) {
                com.ygocraft.mod.YgoCraftMod.LOG.error("Could not save server.json: {} {}", result.status(), result.detail());
                src.sendFailure(Component.translatable("ygocraft.config.error.write"));
                return;
            }
            ServerConfigLoader.reloadAsync(server, key -> {
                if (key.contains(".error.")) { src.sendFailure(Component.translatable(key)); return; }
                src.sendSuccess(() -> Component.translatable(ban ? "ygocraft.config.type.banned" : "ygocraft.config.type.allowed",
                        Component.translatable("ygocraft.frame." + name)), true);
                if (!ServerConfigLoader.get().enforceBanlistInDuels())
                    src.sendSuccess(() -> Component.translatable("ygocraft.config.type.not_enforced"), false);
            });
        }));
        return 1;
    }

    private static final String PATH = "banlist.banned_types";

    public static void onSave(ServerPlayer player, Message.ConfigSave msg) {
        if (!allowed(player)) {
            YgoNetworking.send(player, note("ygocraft.config.error.forbidden", ""));
            return;
        }
        JsonObject changes;
        try {
            changes = JsonParser.parseString(msg.changes()).getAsJsonObject();
        } catch (RuntimeException e) {
            YgoNetworking.send(player, note("ygocraft.config.error.invalid", ""));
            return;
        }
        MinecraftServer server = player.level().getServer();
        CompletableFuture.supplyAsync(() -> ConfigEditor.save(ServerConfigLoader.path(), msg.version(), changes, ServerConfigLoader.defaultJson()))
                .thenAccept(result -> server.execute(() -> {
                    switch (result.status()) {
                        case SAVED -> {
                            com.ygocraft.mod.YgoCraftMod.LOG.info("server.json modified by {}: {}", player.getName().getString(), changes.keySet());
                            ServerConfigLoader.reloadAsync(server, key -> send(player, false,
                                    key.contains(".error.") ? key : "ygocraft.config.saved", ""));
                        }
                        case CONFLICT -> send(player, false, "ygocraft.config.error.conflict", "");
                        case INVALID -> YgoNetworking.send(player, note("ygocraft.config.error.invalid", result.detail()));
                        case IO_ERROR -> {
                            com.ygocraft.mod.YgoCraftMod.LOG.error("Could not save server.json: {}", result.detail());
                            YgoNetworking.send(player, note("ygocraft.config.error.write", ""));
                        }
                    }
                }));
    }
}
