package com.ygocraft.mod.item;

import com.ygocraft.core.economy.MoneyBags;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.profile.EconomyService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import java.util.SplittableRandom;

/** Sac d'argent (petit, moyen, gros), trouvé dans les coffres et non fabricable : clic droit = solde crédité. */
public final class MoneyBagItem extends Item {
    private final String size;

    public MoneyBagItem(String size, Properties properties) {
        super(properties);
        this.size = size;
    }

    public String size() { return size; }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        var bag = MoneyBags.bySize(ServerConfigLoader.get().economy().moneyBags(), size);
        long amount = MoneyBags.amount(bag, new SplittableRandom());
        long added = EconomyService.reward(sp.getUUID(), amount, "ygocraft.economy.reward.money_bag");
        if (added <= 0) return InteractionResult.FAIL;                       // plafond atteint : le sac est gardé
        if (!sp.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
        return InteractionResult.SUCCESS_SERVER;
    }
}
