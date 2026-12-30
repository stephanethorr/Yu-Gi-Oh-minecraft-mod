package com.ygocraft.mod.shadow;

import com.ygocraft.core.shadow.ShadowRules;
import com.ygocraft.mod.entity.ShadowGuardianEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;

/** Sortie par le duel : battre le Gardien, qui attend dans les sanctuaires. */
public final class GuardianExit implements ShadowExit {
    static final TagKey<Structure> SANCTUARY =
            TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath("ygocraft", "sanctuary"));

    @Override public boolean enabled(ShadowRules.Settings s) { return s.guardianExit(); }

    @Override
    public void explain(ServerPlayer player, ShadowStore.Prisoner prisoner, ShadowRules.Settings s) {
        point(player);
    }

    /** Dit où attend le Gardien et donne la boussole qui y mène (reprise à la sortie). */
    static void point(ServerPlayer player) {
        BlockPos found = player.level().findNearestMapStructure(SANCTUARY, player.blockPosition(), 100, false);
        if (found == null) {                                   // monde sans structures : le Gardien vient à lui
            BlockPos near = player.blockPosition().relative(player.getDirection(), 4);
            ServerLevel level = player.level();
            if (level.getEntitiesOfClass(ShadowGuardianEntity.class, new AABB(near).inflate(48)).isEmpty()
                    && ShadowGuardianEntity.spawn(level, ShadowRealm.freeAbove(level, near.getX(), near.getZ()),
                            player.getYRot() + 180f) != null)
                player.sendSystemMessage(Component.translatable("ygocraft.shadow.hint.guardian_here"));
            return;
        }
        giveCompass(player, found);
        double dx = found.getX() - player.getX(), dz = found.getZ() - player.getZ();
        String[] dirs = {"e", "se", "s", "sw", "w", "nw", "n", "ne"};                 // est = +x, sud = +z
        String dir = dirs[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)];
        player.sendSystemMessage(Component.translatable("ygocraft.shadow.hint.guardian",
                Component.translatable("ygocraft.shadow.dir." + dir), (int) Math.sqrt(dx * dx + dz * dz),
                found.getX(), found.getZ()));
    }

    @Override
    public void tick(ServerPlayer player, ShadowStore.Prisoner prisoner, ShadowRules.Settings s) {
        if (prisoner.seconds() % 2 == 0) summon(player);
        if (prisoner.seconds() % 30 == 0 && !hasCompass(player)) {                    // perdue : redonnée
            BlockPos found = player.level().findNearestMapStructure(SANCTUARY, player.blockPosition(), 100, false);
            if (found != null) giveCompass(player, found);
        }
    }

    private static final String COMPASS_TAG = "ygocraft_soul_compass";

    private static boolean isCompass(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().contains(COMPASS_TAG);
    }

    private static void giveCompass(ServerPlayer player, BlockPos sanctuary) {
        removeCompass(player);                                        // une seule, à jour
        ItemStack compass = new ItemStack(Items.COMPASS);
        compass.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(
                Optional.of(GlobalPos.of(ShadowRealm.DIMENSION, sanctuary)), false));
        compass.set(DataComponents.ITEM_MODEL, net.minecraft.resources.Identifier.fromNamespaceAndPath("ygocraft", "soul_compass"));
        compass.set(DataComponents.ITEM_NAME, Component.translatable("item.ygocraft.soul_compass"));
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(COMPASS_TAG, true);
        compass.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        player.getInventory().add(compass);            // inventaire plein : pas de boussole, /ygo shadow la redonnera
    }

    private static boolean hasCompass(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (isCompass(inv.getItem(i))) return true;
        return false;
    }

    static void removeCompass(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (isCompass(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
    }

    /** Sanctuaires déjà bâtis : la colonne de barres de l'End cède la place au rayon. */
    private static void upgradeBeam(ServerLevel level, BlockPos at) {
        var rod = net.minecraft.world.level.block.Blocks.END_ROD;
        if (!level.getBlockState(at.above()).is(rod)) return;
        for (BlockPos p = at.above(); level.getBlockState(p).is(rod); p = p.above()) level.removeBlock(p, false);
        level.setBlockAndUpdate(at, com.ygocraft.mod.block.ShadowBeacon.BLOCK.defaultBlockState());
    }

    /** Le prisonnier entre dans un sanctuaire sans Gardien : il y apparaît, devant le portail. */
    public static ShadowGuardianEntity summon(ServerPlayer player) {
        ServerLevel level = player.level();
        var start = level.structureManager().getStructureWithPieceAt(player.blockPosition(), SANCTUARY);
        if (start == null || !start.isValid()) return null;
        // la boîte de la PIÈCE : celle de la structure est élargie de 12 blocs (beard_thin), le Gardien naissait sous terre
        var box = start.getPieces().getFirst().getBoundingBox();
        BlockPos pos = new BlockPos((box.minX() + box.maxX()) / 2, box.minY() + 1, (box.minZ() + box.maxZ()) / 2 - 3);
        upgradeBeam(level, new BlockPos(pos.getX(), box.minY() + 11, pos.getZ() - 3));
        var there = level.getEntitiesOfClass(ShadowGuardianEntity.class, new AABB(pos).inflate(20));
        if (!there.isEmpty()) {                                       // né sous terre avec l'ancien calcul : remonté
            there.stream().filter(g -> g.getY() < pos.getY() - 2)
                    .forEach(g -> g.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f));
            return null;
        }
        return ShadowGuardianEntity.spawn(level, pos, 0f);
    }
}
