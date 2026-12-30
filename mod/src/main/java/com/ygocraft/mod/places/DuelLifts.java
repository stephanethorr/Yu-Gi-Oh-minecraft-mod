package com.ygocraft.mod.places;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Trajets des élévateurs de duel (thread serveur, en mémoire). Pendant le trajet le bloc est remplacé par un affichage
 * ({@code block_display}) qui glisse, et la vitesse des passagers est imposée à chaque tick : un travelling, pas une
 * téléportation. Déclenché au moment où un joueur POSE le pied dessus (il doit redescendre du bloc pour recommencer).
 */
public final class DuelLifts {
    private DuelLifts() {}

    static final double SPEED = 0.2;                                        // blocs par tick (4 blocs par seconde)

    private static final class Ride {
        final ServerLevel level;
        final BlockPos from;
        final BlockState state;
        final Entity display;
        final List<UUID> riders = new ArrayList<>();
        double done;
        Ride(ServerLevel level, BlockPos from, BlockState state, Entity display) {
            this.level = level; this.from = from; this.state = state; this.display = display;
        }
        int direction() { return state.getValue(DuelLiftBlock.UP) ? -1 : 1; }
        BlockPos to() { return from.above(direction() * state.getValue(DuelLiftBlock.HEIGHT)); }
    }

    private static final List<Ride> rides = new ArrayList<>();
    private static final Map<UUID, BlockPos> standingOn = new HashMap<>();  // élévateur dont le joueur n'est pas redescendu

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(DuelLifts::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {            // jamais de bloc perdu en route
            rides.forEach(DuelLifts::arrive);
            rides.clear();
            standingOn.clear();
        });
    }

    /** Lance le trajet de l'élévateur en {@code pos}. @return false si le trajet est bouché */
    static boolean start(ServerLevel level, BlockPos pos, BlockState state) {
        boolean up = state.getValue(DuelLiftBlock.UP);
        int height = state.getValue(DuelLiftBlock.HEIGHT);
        if (!up) {                                              // posé près du plafond du monde : trajet raccourci
            height = Math.min(height, level.getMaxY() - pos.getY());
            if (height < 1) return false;
            state = state.setValue(DuelLiftBlock.HEIGHT, height);
        }
        // tout le trajet doit être libre ; en montée, aussi les 2 blocs au-dessus de l'arrivée (la tête du passager)
        for (int dy = 1; dy <= (up ? height : height + 2); dy++) {
            BlockPos on = pos.above(up ? -dy : dy);
            if (!level.getBlockState(on).getCollisionShape(level, on).isEmpty()) return false;
        }
        CompoundTag tag = new CompoundTag();
        tag.put("block_state", NbtUtils.writeBlockState(state));
        tag.putInt("teleport_duration", 2);                                 // interpolation côté client
        Entity display = net.minecraft.world.entity.EntityType.loadEntityRecursive(EntityTypes.BLOCK_DISPLAY, tag, level,
                EntitySpawnReason.TRIGGERED, e -> { e.snapTo(pos.getX(), pos.getY(), pos.getZ(), 0f, 0f); return e; });
        if (display == null) return false;
        level.addFreshEntity(display);
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6f, 0.8f);
        rides.add(new Ride(level, pos, state, display));
        return true;
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            BlockPos on = standingOn.get(p.getUUID());
            if (on != null) {
                // encore au-dessus (un saut ou un léger dépassement à l'arrivée ne compte pas comme « descendu »)
                if (Math.abs(p.getX() - on.getX() - 0.5) < 0.8 && Math.abs(p.getZ() - on.getZ() - 0.5) < 0.8
                        && Math.abs(p.getY() - on.getY() - 1) < 1.5) continue;
                standingOn.remove(p.getUUID());
            }
            if (p.isSpectator() || !p.onGround()) continue;
            ServerLevel level = p.level();
            BlockPos under = BlockPos.containing(p.getX(), p.getY() - 0.1, p.getZ());
            BlockState state = level.getBlockState(under);
            if (!(state.getBlock() instanceof DuelLiftBlock)) continue;
            standingOn.put(p.getUUID(), under);
            if (start(level, under, state)) rides.getLast().riders.add(p.getUUID());
        }
        for (var it = rides.iterator(); it.hasNext(); ) {
            Ride ride = it.next();
            int height = ride.state.getValue(DuelLiftBlock.HEIGHT);
            ride.done = Math.min(height, ride.done + SPEED);
            double y = ride.from.getY() + ride.direction() * ride.done;
            ride.display.setPos(ride.from.getX(), y, ride.from.getZ());
            if (ride.done >= height) { arrive(ride); it.remove(); continue; }
            for (UUID id : ride.riders) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p == null || p.level() != ride.level) continue;
                Vec3 toCenter = new Vec3(ride.from.getX() + 0.5 - p.getX(), 0, ride.from.getZ() + 0.5 - p.getZ());
                push(p, new Vec3(toCenter.x * 0.2, ride.direction() * SPEED + (y + 1 - p.getY()) * 0.2, toCenter.z * 0.2));
            }
        }
    }

    private static void arrive(Ride ride) {
        BlockPos to = ride.to();
        ride.display.discard();
        ride.level.setBlockAndUpdate(to, ride.state.setValue(DuelLiftBlock.UP, ride.direction() > 0));
        if (ride.direction() > 0) ride.level.scheduleTick(to, ride.state.getBlock(), 200);
        ride.level.playSound(null, to, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.6f, 1.1f);
        for (UUID id : ride.riders) {
            ServerPlayer p = ride.level.getServer().getPlayerList().getPlayer(id);
            if (p == null || p.level() != ride.level) continue;
            if (Math.abs(p.getY() - to.getY() - 1) > 0.05) p.teleportTo(p.getX(), to.getY() + 1.01, p.getZ());   // recalage final
            push(p, Vec3.ZERO);
            standingOn.put(id, to);
        }
    }

    private static void push(ServerPlayer p, Vec3 velocity) {
        p.setDeltaMovement(velocity);
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));   // le client bouge
        p.fallDistance = 0;
    }
}
