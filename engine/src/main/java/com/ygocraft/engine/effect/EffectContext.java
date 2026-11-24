package com.ygocraft.engine.effect;

import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelState;

import java.util.List;

/**
 * Seule porte d'entrée des scripts de cartes vers le duel. Toutes les mutations passent par
 * ici pour que le moteur émette les bons événements, applique les remplacements et
 * garde l'état cohérent. Un script ne doit jamais modifier {@link DuelState} directement.
 */
public interface EffectContext {
    DuelState state();
    CardInstance source();
    int controller();
    default int opponent() { return 1 - controller(); }

    /** Cibles choisies à l'activation (partie avant le « ; »). */
    List<CardInstance> targets();
    default CardInstance target(int i) { return targets().get(i); }

    /** Une cible est-elle toujours valide à la résolution (encore au même endroit, face recto…) ? */
    boolean isStillValidTarget(CardInstance target);

    /** Événements qui viennent de se produire (pour les conditions des déclencheurs). */
    List<DuelEvent> recentEvents();

    /** Effet de stat statique/continu : ATK actuelle en tenant compte des effets continus. */
    int effectiveAtk(CardInstance c);
    int effectiveDef(CardInstance c);

    // ---- actions ----
    boolean destroy(CardInstance c);
    void sendToGraveyard(CardInstance c);
    void banish(CardInstance c);
    void returnToHand(CardInstance c);
    void draw(int player, int count);
    void inflictDamage(int player, int amount);
    void gainLifePoints(int player, int amount);
    boolean specialSummon(CardInstance c, int controller, BattlePosition position);
    void changePosition(CardInstance c, BattlePosition position);
    void modifyStats(CardInstance c, int atk, int def);
    void equip(CardInstance equipCard, CardInstance monster, int atkBonus, int defBonus);
}
