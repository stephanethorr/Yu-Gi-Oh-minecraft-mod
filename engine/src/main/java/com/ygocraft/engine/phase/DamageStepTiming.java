package com.ygocraft.engine.phase;

/**
 * Les 5 sous-étapes de la Damage Step.
 * <ul>
 *   <li>{@link #START} : début de la DS (ex. effets « at the start of the Damage Step »).</li>
 *   <li>{@link #BEFORE_CALCULATION} : un monstre Verso attaqué est retourné face recto ici
 *       (ses effets FLIP s'activent après le calcul).</li>
 *   <li>{@link #CALCULATION} : calcul des dommages ; seuls les effets modifiant ATK/DEF
 *       explicitement autorisés « during damage calculation » et les Contre-Pièges.</li>
 *   <li>{@link #AFTER_CALCULATION} : déclencheurs « after damage calculation », effets FLIP.</li>
 *   <li>{@link #DESTRUCTION_PENDING} : simple événement, émis quand des détruits sont encore sur le Terrain (Merrowgeist).</li>
 *   <li>{@link #END} : les monstres détruits au combat sont envoyés au cimetière.</li>
 * </ul>
 * Pendant toute la Damage Step, seules les cartes/effets autorisés (modifiant ATK/DEF,
 * annulant une activation, ou mentionnant explicitement la Damage Step) peuvent être activés.
 */
public enum DamageStepTiming {
    START, BEFORE_CALCULATION, CALCULATION, AFTER_CALCULATION, DESTRUCTION_PENDING, END;

    public DamageStepTiming next() {
        return this == END ? null : values()[ordinal() + 1];
    }
}
