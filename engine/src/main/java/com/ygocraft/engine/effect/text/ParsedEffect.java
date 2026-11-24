package com.ygocraft.engine.effect.text;

import java.util.List;

/**
 * Texte d'effet découpé. {@code notes} = clarifications entre parenthèses
 * (ex. « (This card is not treated as a "Crystal" card.) »).
 */
public record ParsedEffect(String raw, List<EffectClause> clauses, List<String> notes) {}
