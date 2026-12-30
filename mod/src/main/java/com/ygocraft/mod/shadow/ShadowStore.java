package com.ygocraft.mod.shadow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Qui est promis ou envoyé au royaume, et d'où il vient. Sauvegardé avec le monde (survit aux redémarrages). */
public final class ShadowStore {
    private ShadowStore() {}

    /**
     * @param sent    faux = duel perdu, pas encore envoyé ; vrai = dans le royaume
     * @param dim     dimension d'origine ; vide = pas encore notée (duel perdu hors ligne)
     * @param seconds temps passé en ligne dans le royaume
     */
    public record Prisoner(boolean sent, String dim, double x, double y, double z, float yaw, float pitch,
                           double arrivalX, double arrivalY, double arrivalZ, int seconds) {
        static final Codec<Prisoner> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.fieldOf("sent").forGetter(Prisoner::sent),
                Codec.STRING.fieldOf("dim").forGetter(Prisoner::dim),
                Codec.DOUBLE.fieldOf("x").forGetter(Prisoner::x),
                Codec.DOUBLE.fieldOf("y").forGetter(Prisoner::y),
                Codec.DOUBLE.fieldOf("z").forGetter(Prisoner::z),
                Codec.FLOAT.fieldOf("yaw").forGetter(Prisoner::yaw),
                Codec.FLOAT.fieldOf("pitch").forGetter(Prisoner::pitch),
                Codec.DOUBLE.fieldOf("arrival_x").forGetter(Prisoner::arrivalX),
                Codec.DOUBLE.fieldOf("arrival_y").forGetter(Prisoner::arrivalY),
                Codec.DOUBLE.fieldOf("arrival_z").forGetter(Prisoner::arrivalZ),
                Codec.INT.fieldOf("seconds").forGetter(Prisoner::seconds)).apply(i, Prisoner::new));

        Prisoner later() { return new Prisoner(sent, dim, x, y, z, yaw, pitch, arrivalX, arrivalY, arrivalZ, seconds + 1); }
    }

    private static final AttachmentType<Map<String, Prisoner>> PRISONERS = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath("ygocraft", "shadow_prisoners"),
            b -> b.persistent(Codec.unboundedMap(Codec.STRING, Prisoner.CODEC)));

    static void init() {}

    public static Prisoner get(MinecraftServer server, UUID player) {
        return server.overworld().getAttachedOrElse(PRISONERS, Map.of()).get(player.toString());
    }

    static void put(MinecraftServer server, UUID player, Prisoner prisoner) {
        Map<String, Prisoner> map = new HashMap<>(server.overworld().getAttachedOrElse(PRISONERS, Map.of()));
        if (prisoner == null) map.remove(player.toString()); else map.put(player.toString(), prisoner);
        server.overworld().setAttached(PRISONERS, map);
    }
}
