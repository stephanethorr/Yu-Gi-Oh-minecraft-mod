package com.ygocraft.core.booster;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Boosters scellés (trouvés dans les coffres) : quels boosters peuvent apparaître, et le « Booster aléatoire » qui
 * mélange toutes les extensions débloquées. Calcul pur (testable sans Minecraft) ; seul ce qui est débloqué sur le
 * serveur au moment du tirage peut sortir — jamais une extension future.
 */
public final class SealedBoosters {
    private SealedBoosters() {}

    /** Identifiant du Booster aléatoire (pool = toutes les extensions débloquées). */
    public static final String RANDOM_ID = "ygocraft:random";

    /** Boosters qui peuvent sortir d'un coffre : non désactivés et avec au moins une carte débloquée, triés par id. */
    public static List<BoosterDefinition> available(Collection<BoosterDefinition> boosters, BoosterOpener opener, Set<String> disabled) {
        List<BoosterDefinition> out = new ArrayList<>();
        for (BoosterDefinition def : boosters)
            if (!disabled.contains(def.id()) && !opener.pool(def).isEmpty()) out.add(def);
        out.sort(Comparator.comparing(BoosterDefinition::id));
        return out;
    }

    /**
     * Booster aléatoire : même composition (slots, taux) que le premier booster classique disponible, mais son pool
     * réunit les extensions de tous les boosters disponibles. Vide si aucun booster n'est disponible.
     */
    public static Optional<BoosterDefinition> randomBooster(List<BoosterDefinition> available) {
        if (available.isEmpty()) return Optional.empty();
        BoosterDefinition model = available.stream().filter(BoosterDefinition::isClassic).findFirst().orElse(available.getFirst());
        Set<String> sets = new LinkedHashSet<>();
        for (BoosterDefinition def : available) sets.addAll(def.sets());
        return Optional.of(new BoosterDefinition(RANDOM_ID, "Random Booster", "random", model.price(),
                List.copyOf(sets), model.slots(), ""));
    }

    /** Le booster désigné par un id d'objet scellé : un booster disponible, ou le Booster aléatoire. */
    public static Optional<BoosterDefinition> resolve(String id, List<BoosterDefinition> available) {
        if (RANDOM_ID.equals(id)) return randomBooster(available);
        return available.stream().filter(d -> d.id().equals(id)).findFirst();
    }

    /**
     * Tirage pour un coffre : avec la probabilité {@code chance}, un booster choisi uniformément parmi les boosters
     * disponibles et le Booster aléatoire ; sinon (ou si rien n'est disponible) aucun.
     */
    public static Optional<String> pickForChest(List<BoosterDefinition> available, double chance, RandomGenerator rng) {
        if (available.isEmpty() || rng.nextDouble() >= chance) return Optional.empty();
        int i = rng.nextInt(available.size() + 1);
        return Optional.of(i == available.size() ? RANDOM_ID : available.get(i).id());
    }
}
