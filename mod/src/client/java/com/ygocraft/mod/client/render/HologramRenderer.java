package com.ygocraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.settings.Sleeves;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.mod.client.ClientConfig;
import com.ygocraft.mod.client.image.ClientImages;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Hologrammes des monstres en duel, dans le monde : illustration flottante au-dessus d'une carte au sol (en long =
 * Attaque, en travers = Défense), dos de carte seul pour un face verso ; apparition, attaque et disparition animées.
 * La scène vient du serveur (vue spectateur) : un face verso n'a pas d'identifiant ici. Thread client uniquement.
 */
public final class HologramRenderer {
    private HologramRenderer() {}

    private static final int FULL_BRIGHT = 0xF000F0;
    private static final long APPEAR_MS = 600, LUNGE_MS = 700, VANISH_MS = 800, HIT_MS = 350, STALE_MS = 2000;
    /** Cadre de l'illustration sur l'image d'une carte. */
    private static final float U0 = 0.122f, U1 = 0.878f, V0 = 0.183f, V1 = 0.705f;

    private static final class Monster {
        Message.Holo holo;
        long born, dies = Long.MAX_VALUE, lunge = -LUNGE_MS;
        Vec3 target;
        Monster(Message.Holo holo, long born) { this.holo = holo; this.born = born; }
    }

    private static final class Duel {
        final Map<Integer, Monster> monsters = new HashMap<>();
        String[] sleeves = {Sleeves.CLASSIC, Sleeves.CLASSIC};
        long seen;
    }

    private static final Map<String, Duel> duels = new HashMap<>();

    /** Monstre compagnon : derrière et à droite de son joueur, avec un léger retard. */
    private static final class Follower {
        long cardId, born, last;
        Vec3 pos;
        Follower(long cardId, long born) { this.cardId = cardId; this.born = born; this.last = born; }
    }

    private static final Map<java.util.UUID, Follower> companions = new HashMap<>();
    private static long companionsSeen;

    public static void init() {
        LevelRenderEvents.COLLECT_SUBMITS.register(HologramRenderer::render);
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> { duels.clear(); companions.clear(); });
    }

    private static long now() { return System.nanoTime() / 1_000_000; }

    public static void update(Message.HologramState msg) {
        long now = now();
        Duel d = duels.computeIfAbsent(msg.duelId(), k -> new Duel());
        d.seen = now;
        d.sleeves = new String[]{msg.sleeve0(), msg.sleeve1()};
        for (Message.HoloAttack a : msg.attacks()) {
            Monster m = d.monsters.get(a.uid());
            if (m == null) continue;
            m.lunge = now;
            m.target = new Vec3(a.x(), a.y(), a.z());
        }
        boolean attacking = d.monsters.values().stream().anyMatch(m -> now - m.lunge < LUNGE_MS / 2);
        Map<Integer, Message.Holo> present = new HashMap<>();
        for (Message.Holo h : msg.monsters()) present.put(h.uid(), h);
        for (var e : d.monsters.entrySet()) {
            // détruit (ou parti) : après le coup s'il y a une attaque en cours
            if (!present.containsKey(e.getKey()) && e.getValue().dies == Long.MAX_VALUE)
                e.getValue().dies = now + (attacking ? HIT_MS : 0);
        }
        for (Message.Holo h : msg.monsters()) {
            Monster m = d.monsters.get(h.uid());
            if (m == null || m.dies != Long.MAX_VALUE) d.monsters.put(h.uid(), new Monster(h, now));
            else {
                if (m.holo.cardId() != h.cardId()) m.born = now;          // retourné : réapparaît
                m.holo = h;
            }
        }
    }

    public static void update(Message.CompanionState msg) {
        long now = now();
        companionsSeen = now;
        Map<java.util.UUID, Follower> next = new HashMap<>();
        for (Message.Companion c : msg.companions()) {
            java.util.UUID id = java.util.UUID.fromString(c.playerUuid());
            Follower f = companions.get(id);
            next.put(id, f != null && f.cardId == c.cardId() ? f : new Follower(c.cardId(), now));     // nouveau : réapparaît
        }
        companions.clear();
        companions.putAll(next);
    }

    /** Carte du compagnon de ce joueur, ou 0 (test client). */
    public static long companionOf(java.util.UUID player) {
        Follower f = companions.get(player);
        return f == null ? 0 : f.cardId;
    }

    /** Nombre de monstres affichés (test client). */
    public static int shown() {
        return (int) duels.values().stream().flatMap(d -> d.monsters.values().stream()).filter(m -> m.dies == Long.MAX_VALUE).count();
    }

    private static void render(LevelRenderContext ctx) {
        if (duels.isEmpty() && companions.isEmpty()) return;
        ClientImages.get().tickRenderThread();          // aucun écran ouvert : les illustrations se chargent quand même
        long now = now();
        Vec3 camera = ctx.levelState().cameraRenderState.pos;
        if (now - companionsSeen > STALE_MS) companions.clear();
        if (ClientConfig.current().companions())
            companions.forEach((player, f) -> follow(ctx, camera, player, f, now));
        if (!ClientConfig.current().holograms()) return;
        for (Iterator<Duel> it = duels.values().iterator(); it.hasNext(); ) {
            Duel d = it.next();
            d.monsters.values().removeIf(m -> now - m.dies > VANISH_MS);
            if (now - d.seen > STALE_MS) { it.remove(); continue; }
            for (Monster m : d.monsters.values()) draw(ctx, camera, d, m, now);
        }
    }

    private static void follow(LevelRenderContext ctx, Vec3 camera, java.util.UUID id, Follower f, long now) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.level == null ? null : mc.level.getPlayerByUUID(id);
        if (player == null || player.isInvisible() || player.isSpectator()) { f.pos = null; return; }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double yaw = Math.toRadians(player.getPreciseBodyRotation(partial));
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-forward.z, 0, forward.x);
        // assez loin sur le côté : hors du champ en vue à la 1re personne, sans cacher le joueur à la 3e
        Vec3 target = player.getPosition(partial).add(right.scale(1.2)).add(forward.scale(-0.4));
        float k = (float) (1 - Math.exp(-(now - f.last) / 180.0));
        f.pos = f.pos == null || f.pos.distanceTo(target) > 6 ? target : f.pos.lerp(target, k);
        f.last = now;
        float appear = Math.min(1f, (now - f.born) / (float) APPEAR_MS);
        PoseStack pose = ctx.poseStack();
        pose.pushPose();
        pose.translate(f.pos.x - camera.x, f.pos.y - camera.y + 0.15, f.pos.z - camera.z);
        pose.scale(0.75f, 0.75f, 0.75f);
        float facing = (float) Math.atan2(camera.x - f.pos.x, camera.z - f.pos.z);
        art(ctx, pose, f.cardId, id.hashCode() & 1023, null, facing, false, 0x60D8FF, (int) (190 * appear), appear, 0, now);
        pose.popPose();
    }

    private static void draw(LevelRenderContext ctx, Vec3 camera, Duel d, Monster m, long now) {
        Message.Holo h = m.holo;
        float appear = Math.min(1f, (now - m.born) / (float) APPEAR_MS);
        float vanish = Math.max(0f, (now - m.dies) / (float) VANISH_MS);
        Vec3 pos = new Vec3(h.x(), h.y(), h.z());
        float lunge = (now - m.lunge) / (float) LUNGE_MS;
        if (lunge < 1f && m.target != null)          // aller-retour vers la cible, avec un petit saut
            pos = pos.lerp(m.target, 0.8 * Math.sin(Math.PI * lunge)).add(0, 0.3 * Math.sin(Math.PI * lunge) * h.scale(), 0);
        int alpha = (int) (230 * appear * (1f - vanish));
        if (appear < 1f && (now / 60) % 2 == 0) alpha /= 2;                  // scintillement à l'apparition
        if (alpha <= 4) return;
        boolean defense = h.position() != BattlePosition.FACE_UP_ATTACK;
        int color = vanish > 0 ? 0xFF3020 : defense ? 0x40A0FF : 0xFF9A30;

        PoseStack pose = ctx.poseStack();
        pose.pushPose();
        pose.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
        pose.rotate(Axis.YP, (float) Math.toRadians(-h.yaw()));              // +z = vers l'adversaire
        pose.scale(h.scale(), h.scale(), h.scale());
        // socle : la carte au sol
        float hw = defense ? 0.42f : 0.29f, hl = defense ? 0.29f : 0.42f;
        int base = argb(alpha / 2, color);
        solid(ctx, pose, (p, c) -> flat(p, c, -hw, -hl, hw, hl, 0.02f, base));
        if (h.cardId() == 0) back(ctx, pose, d.sleeves[h.camp() == 1 ? 1 : 0], alpha, appear, now, h.uid());
        else {
            float facing = (float) (Math.atan2(camera.x - pos.x, camera.z - pos.z) + Math.toRadians(h.yaw()));
            art(ctx, pose, h.cardId(), h.uid(), h.atk() + " / " + h.def(), facing, defense, color, alpha, appear, vanish, now);
        }
        pose.popPose();
    }

    /** Face verso : seulement le dos (pochette), couché en travers et flottant. */
    private static void back(LevelRenderContext ctx, PoseStack pose, String sleeveId, int alpha, float appear, long now, int uid) {
        Sleeves.Sleeve s = Sleeves.of(sleeveId);
        int rgb = s.style() == Sleeves.Style.CLASSIC ? 0x7A4A22 : s.rgb();
        float y = 0.3f * appear + (float) Math.sin(now / 500.0 + uid) * 0.03f;
        solid(ctx, pose, (p, c) -> {
            flat(p, c, -0.45f, -0.31f, 0.45f, 0.31f, y, argb(alpha, 0xB07A3A));
            flat(p, c, -0.42f, -0.28f, 0.42f, 0.28f, y + 0.004f, argb(alpha, rgb));
            flat(p, c, -0.22f, -0.14f, 0.22f, 0.14f, y + 0.008f, argb(alpha, 0x2A1406));
            flat(p, c, -0.13f, -0.08f, 0.13f, 0.08f, y + 0.012f, argb(alpha, 0xE8842A));
        });
    }

    private static void art(LevelRenderContext ctx, PoseStack pose, long cardId, int uid, String stats, float facing, boolean defense,
                            int color, int alpha, float appear, float vanish, long now) {
        var tex = ClientImages.small(cardId);
        float half = (defense ? 0.34f : 0.46f) * (0.3f + 0.7f * appear);
        float cy = (defense ? 0.62f : 0.82f) * appear + (float) Math.sin(now / 420.0 + uid) * 0.04f;
        int pieces = vanish > 0 ? 3 : 1;                                    // détruit : l'image vole en éclats
        pose.pushPose();
        pose.rotate(Axis.YP, facing);                                       // tournée vers celui qui regarde
            float size = 2 * half / pieces;
            for (int i = 0; i < pieces; i++) for (int j = 0; j < pieces; j++) {
                float x0 = -half + i * size + (i - 1) * vanish * 0.5f * (pieces > 1 ? 1 : 0);
                float y0 = cy - half + j * size + ((j - 1) * 0.5f - vanish * 0.6f) * vanish * (pieces > 1 ? 1 : 0);
                if (tex != null) {
                    float u0 = U0 + (U1 - U0) * i / pieces, u1 = U0 + (U1 - U0) * (i + 1) / pieces;
                    float v0 = V1 - (V1 - V0) * (j + 1) / pieces, v1 = V1 - (V1 - V0) * j / pieces;
                    int tint = argb(alpha, vanish > 0 ? 0xFF8060 : 0xE8F4FF);
                    ctx.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucentCull(tex.id()), (p, c) -> {
                        vertex(p, c, x0, y0, u0, v1, tint);
                        vertex(p, c, x0 + size, y0, u1, v1, tint);
                        vertex(p, c, x0 + size, y0 + size, u1, v0, tint);
                        vertex(p, c, x0, y0 + size, u0, v0, tint);
                    });
                } else {                                                    // image pas encore là : aplat de couleur
                    int fill = argb(alpha / 2, color);
                    solid(ctx, pose, (p, c) -> upright(p, c, x0, y0, x0 + size, y0 + size, 0, fill));
                }
            }
            if (vanish == 0) {
                int frame = argb(alpha, color);
                float t = 0.025f, l = -half, r = half, b = cy - half, top = cy + half;
                solid(ctx, pose, (p, c) -> {
                    upright(p, c, l - t, b - t, r + t, b, 0.001f, frame);
                    upright(p, c, l - t, top, r + t, top + t, 0.001f, frame);
                    upright(p, c, l - t, b, l, top, 0.001f, frame);
                    upright(p, c, r, b, r + t, top, 0.001f, frame);
                });
            if (appear >= 1f && stats != null) text(ctx, pose, stats, cy - half - 0.05f, alpha);
        }
        pose.popPose();
    }

    private static void text(LevelRenderContext ctx, PoseStack pose, String s, float y, int alpha) {
        Font font = Minecraft.getInstance().font;
        pose.pushPose();
        pose.translate(0, y, 0.002f);
        pose.scale(0.011f, -0.011f, 0.011f);
        ctx.submitNodeCollector().submitText(pose, -font.width(s) / 2f, 0, Component.literal(s).getVisualOrderText(), false,
                Font.DisplayMode.NORMAL, FULL_BRIGHT, argb(Math.max(alpha, 8), 0xFFFFFF), 0x80000000, 0);
        pose.popPose();
    }

    private interface Quads { void draw(PoseStack.Pose pose, VertexConsumer consumer); }

    private static void solid(LevelRenderContext ctx, PoseStack pose, Quads quads) {
        ctx.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.debugQuads(), quads::draw);
    }

    private static void flat(PoseStack.Pose p, VertexConsumer c, float x0, float z0, float x1, float z1, float y, int argb) {
        c.addVertex(p, x0, y, z0).setColor(argb);
        c.addVertex(p, x0, y, z1).setColor(argb);
        c.addVertex(p, x1, y, z1).setColor(argb);
        c.addVertex(p, x1, y, z0).setColor(argb);
    }

    private static void upright(PoseStack.Pose p, VertexConsumer c, float x0, float y0, float x1, float y1, float z, int argb) {
        c.addVertex(p, x0, y0, z).setColor(argb);
        c.addVertex(p, x1, y0, z).setColor(argb);
        c.addVertex(p, x1, y1, z).setColor(argb);
        c.addVertex(p, x0, y1, z).setColor(argb);
    }

    private static void vertex(PoseStack.Pose p, VertexConsumer c, float x, float y, float u, float v, int argb) {
        c.addVertex(p, x, y, 0).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT)
                .setNormal(p, 0, 1, 0);
    }

    private static int argb(int alpha, int rgb) { return Math.clamp(alpha, 0, 255) << 24 | rgb & 0xFFFFFF; }
}
