package com.ygocraft.mod.entity;

import com.ygocraft.core.duelist.DuelistPersona;
import com.ygocraft.core.duelist.DuelistRoster;
import com.ygocraft.core.duelist.DuelistSpawnRules;
import com.ygocraft.mod.duel.DuelManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * Duelliste errant : PNJ humanoïde qui se promène (villages et partout ailleurs, toutes dimensions). Son personnage
 * (nom, archétype, tenue) est tiré de son UUID ({@link DuelistRoster}). Clic droit = duel contre le bot ; pendant le
 * duel il s'arrête et regarde son adversaire, et refuse les autres défis. Un joueur ne peut pas le blesser (les
 * autres dangers — lave, vide… — oui). Il repart quand plus aucun joueur n'est proche ({@code duelists.despawn_distance}).
 */
public class DuelistEntity extends PathfinderMob {
    /** Village d'attache (null = errant) : il y revient s'il s'en éloigne trop. Non sauvegardé (recalculé). */
    private BlockPos home;
    private UUID opponent;

    public DuelistEntity(EntityType<? extends DuelistEntity> type, Level level) {
        super(type, level);
    }

    public DuelistPersona persona() { return DuelistRoster.forUuid(getUUID()); }

    private static final String CHAMPION_PREFIX = "ygocraft.champion.";

    /** Palier de carrière que ce champion d'arène fait jouer (-1 : duelliste ordinaire). Gardé en étiquette d'entité. */
    public int championStep() {
        for (String tag : entityTags())
            if (tag.startsWith(CHAMPION_PREFIX)) return Integer.parseInt(tag.substring(CHAMPION_PREFIX.length()));
        return -1;
    }

    /** Champion d'arène : immobile sur son estrade, intouchable, ne repart jamais. */
    public void becomeChampion(int step) {
        addTag(CHAMPION_PREFIX + step);
        addTag(com.ygocraft.mod.places.Places.RESIDENT_TAG);
        setNoAi(true);
        applyName();
    }

    /** Nom affiché : « Kael Ravel, Dompteur de dragons » (nom propre + archétype traduit) ; « …, champion : époque ». */
    public void applyName() {
        DuelistPersona p = persona();
        var era = com.ygocraft.core.career.Career.eraOf(championStep());
        setCustomName(era != null
                ? Component.translatable("entity.ygocraft.duelist.champion", p.name(), Component.translatable(era.nameKey()))
                : Component.translatable("entity.ygocraft.duelist.named", p.name(), Component.translatable(p.archetypeKey())));
        setCustomNameVisible(true);
    }

    /** Niveau de jeu (tiré de l'UUID, inconnu avant le duel : annoncé au début). */
    public com.ygocraft.core.duel.BotDifficulty difficulty() { return DuelistRoster.difficultyFor(getUUID()); }

    public void setHome(BlockPos home) { this.home = home; }
    public BlockPos home() { return home; }
    public boolean isInDuel() { return opponent != null; }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND) challenge(sp);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Clic droit d'un joueur (côté serveur) : duel contre le bot. @return null si le duel a commencé, sinon la clé d'erreur */
    public String challenge(ServerPlayer sp) {
        String err;
        int step = championStep();
        if (isInDuel() && !sp.getUUID().equals(opponent)) err = "ygocraft.duelist.error.busy";
        else if (step >= 0) err = com.ygocraft.mod.career.CareerService.challenge(sp, step);   // il envoie son propre message
        else if (DuelManager.get().isBusy(sp.getUUID())) err = "ygocraft.command.error.busy";   // avant d'annoncer la région
        else err = DuelManager.get().startBotDuel(sp, persona().name(), difficulty(), true,
                com.ygocraft.mod.biome.BiomeDuels.at((ServerLevel) level(), blockPosition(), sp));
        if (err != null) {
            if (step < 0 || "ygocraft.duelist.error.busy".equals(err)) sp.sendSystemMessage(Component.translatable(err));
            return err;
        }
        engage(sp);
        sp.sendSystemMessage(Component.translatable("ygocraft.duelist.accepted", persona().name()));
        return null;
    }

    /** Le duel a commencé : immobile, tourné vers son adversaire jusqu'à la fin. */
    protected void engage(ServerPlayer sp) {
        opponent = sp.getUUID();
        getNavigation().stop();
    }

    /** Un errant repart quand plus personne n'est proche ; le Gardien reste. */
    protected boolean leavesWhenAlone() { return true; }

    // ------------------------------------------------------------------ comportement

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (opponent != null) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(opponent);
            if (p == null || !DuelManager.get().isBusy(opponent)) {
                opponent = null;                                             // duel terminé
            } else {
                getNavigation().stop();                                      // immobile pendant le duel
                getLookControl().setLookAt(p, 30f, 30f);
            }
        }
        boolean resident = entityTags().contains(com.ygocraft.mod.places.Places.RESIDENT_TAG);
        if (resident && home == null) {                                      // posé par une structure (lieux)
            home = blockPosition();
            applyName();
        }
        if (leavesWhenAlone() && tickCount % 100 == 0) {
            var s = com.ygocraft.mod.config.ServerConfigLoader.get().duelists();
            Player near = level.getNearestPlayer(this, s.despawnDistance());
            if (!resident && near == null && DuelistSpawnRules.shouldDespawn(Double.MAX_VALUE, isInDuel(), s)) { discard(); return; }
            if (home != null && opponent == null && distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > (resident ? 4 * 4 : 40 * 40))
                getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.6);   // rentre au village (ou au lieu)
        }
    }

    /** Les joueurs ne peuvent pas le blesser (un duelliste ne se bat qu'aux cartes). */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Player || championStep() >= 0) return false;
        return super.hurtServer(level, source, amount);
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }   // géré dans aiStep (réglable)
}
