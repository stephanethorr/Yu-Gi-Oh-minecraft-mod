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

    // ---- invocations « procédurales » (règles générales : summon.MaterialRules ; restrictions de la carte : le script) ----

    /**
     * Invocation Fusion de {@code fusion} (dans l'Extra Deck du contrôleur) avec {@code materials} (main ou terrain
     * du contrôleur), qui sont envoyés au Cimetière. Rien n'est modifié si c'est illégal.
     * @return true si le monstre a été Invoqué
     */
    boolean fusionSummon(CardInstance fusion, List<CardInstance> materials);

    /**
     * Invocation Rituelle de {@code ritual} (dans la main du contrôleur) en sacrifiant {@code tributes} (main ou terrain),
     * dont le total des Niveaux doit être au moins (ou exactement, si {@code exactLevels}) son Niveau.
     */
    boolean ritualSummon(CardInstance ritual, List<CardInstance> tributes, boolean exactLevels);
}
