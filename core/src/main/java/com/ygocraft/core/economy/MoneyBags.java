package com.ygocraft.core.economy;

import com.ygocraft.core.config.ServerConfig;

import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/** Sacs d'argent des coffres : au plus un sac par coffre (le plus gros qui « sort »), montant tiré dans sa fourchette. */
public final class MoneyBags {
    private MoneyBags() {}

    /** Tirage pour un coffre : du plus gros au plus petit, chacun avec sa probabilité ; le premier qui sort l'emporte. */
    public static Optional<ServerConfig.MoneyBag> pickForChest(List<ServerConfig.MoneyBag> bags, RandomGenerator rng) {
        for (int i = bags.size() - 1; i >= 0; i--) {
            ServerConfig.MoneyBag b = bags.get(i);
            if (rng.nextDouble() < b.chance()) return Optional.of(b);
        }
        return Optional.empty();
    }

    /** Montant d'un sac ouvert (bornes incluses). */
    public static long amount(ServerConfig.MoneyBag bag, RandomGenerator rng) {
        return bag.max() <= bag.min() ? bag.min() : bag.min() + rng.nextLong(bag.max() - bag.min() + 1);
    }

    /** Le sac de cette taille dans la configuration (sinon la valeur par défaut). */
    public static ServerConfig.MoneyBag bySize(List<ServerConfig.MoneyBag> bags, String size) {
        for (ServerConfig.MoneyBag b : bags) if (b.size().equals(size)) return b;
        return ServerConfig.MoneyBag.DEFAULTS.stream().filter(b -> b.size().equals(size)).findFirst()
                .orElse(ServerConfig.MoneyBag.DEFAULTS.getFirst());
    }
}
