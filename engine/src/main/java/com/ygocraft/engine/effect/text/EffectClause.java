package com.ygocraft.engine.effect.text;

import java.util.List;

/**
 * Une phrase d'effet.
 *
 * @param activationCondition texte avant « : » (condition, déclencheur, timing) ou {@code null}
 * @param costOrTarget        texte avant le dernier « ; » (coût et/ou cible) ou {@code null}
 * @param resolution          ce qui se passe à la résolution, découpé selon les liens
 * @param optional            contient « you can »
 * @param canMissTiming       « When … : you can … » → peut manquer le timing
 * @param oncePerTurn         « Once per turn »
 * @param hardOncePerTurn     « You can only use this effect of … once per turn »
 */
public record EffectClause(String raw, String activationCondition, String costOrTarget,
                           List<ResolutionPart> resolution, boolean optional, boolean canMissTiming,
                           boolean oncePerTurn, boolean hardOncePerTurn) {

    public boolean isActivated() { return activationCondition != null || costOrTarget != null; }
}
