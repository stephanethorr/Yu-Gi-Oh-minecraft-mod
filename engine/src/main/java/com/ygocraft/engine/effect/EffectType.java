package com.ygocraft.engine.effect;

/**
 * Nature d'un effet.
 * <ul>
 *   <li>{@link #CARD_ACTIVATION} : activation d'une Magie/Piège elle-même (la carte va sur le terrain).</li>
 *   <li>{@link #IGNITION} : effet de monstre activé manuellement en Main Phase, chaîne vide (vitesse 1).</li>
 *   <li>{@link #TRIGGER} : se déclenche suite à un événement (« When… : » / « If… : »).</li>
 *   <li>{@link #FLIP} : déclencheur spécial quand le monstre est retourné face recto.</li>
 *   <li>{@link #QUICK} : effet rapide de monstre (vitesse 2).</li>
 *   <li>{@link #CONTINUOUS} : effet continu non activé (ne démarre jamais de chaîne).</li>
 * </ul>
 */
public enum EffectType {
    CARD_ACTIVATION, IGNITION, TRIGGER, FLIP, QUICK, CONTINUOUS;

    public boolean isActivated() { return this != CONTINUOUS; }
    public boolean isTriggerLike() { return this == TRIGGER || this == FLIP; }
}
