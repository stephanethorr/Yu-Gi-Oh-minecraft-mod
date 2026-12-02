package com.ygocraft.core.rules;

import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.catalog.CardSetInfo;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;

import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.LongPredicate;

/**
 * Extension « pas finie » : au moins une de ses cartes à effet n'a pas encore de script (extension en cours d'écriture,
 * version de test). Une telle extension reste verrouillée quoi que dise la date ou {@code force_unlock} : ni booster
 * (même aléatoire), ni coffre, ni cadeau, ni deck de bot — tant que TOUTES ses cartes ne sont pas jouables. Une carte
 * réimprimée dans une extension finie reste disponible par celle-ci. Calcul pur, testable sans Minecraft.
 */
public final class SetCompleteness {
    private SetCompleteness() {}

    /** Cette carte a besoin d'un script (pas un monstre Normal, pas une Fusion dont le texte ne liste que les matériels). */
    public static boolean needsScript(CardData c) {
        return !c.isNormalMonster() && !(c.isMonster() && c.monster().frame() == MonsterFrame.FUSION);
    }

    /** Extension → nombre de cartes à effet sans script, pour les extensions incomplètes seulement (triées par code). */
    public static TreeMap<String, Integer> missingScripts(CardCatalog catalog, LongPredicate hasScript) {
        TreeMap<String, Integer> out = new TreeMap<>();
        for (CardSetInfo set : catalog.sets()) {
            Set<Long> missing = new TreeSet<>();
            for (CardPrinting p : catalog.printingsInSet(set.code()))
                catalog.find(p.cardId()).filter(SetCompleteness::needsScript).filter(c -> !hasScript.test(c.id()))
                        .ifPresent(c -> missing.add(c.id()));
            if (!missing.isEmpty()) out.put(set.code(), missing.size());
        }
        return out;
    }

    /** {@code policy} avec, en plus, les extensions incomplètes verrouillées (prioritaire sur la date et force_unlock). */
    public static UnlockPolicy lockIncomplete(UnlockPolicy policy, Set<String> incompleteSets) {
        if (incompleteSets.isEmpty()) return policy;
        Set<String> lock = new java.util.HashSet<>(policy.forceLock());
        lock.addAll(incompleteSets);
        return new UnlockPolicy(policy.currentDate(), policy.forceUnlock(), lock);
    }
}
