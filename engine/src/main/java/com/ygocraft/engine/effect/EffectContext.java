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


    // ---- choix pendant la résolution ----

    /**
     * Demande à {@code player} de choisir entre {@code min} et {@code max} cartes parmi {@code candidates}.
     * La résolution est suspendue puis REJOUÉE depuis le début une fois la réponse connue : appeler select()
     * AVANT toute modification du duel (sinon IllegalStateException). Sans candidat : liste vide, sans question.
     * @param promptKey clé de traduction de la question (ex. {@code ygocraft.select.fusion_monster})
     */
    List<CardInstance> select(int player, String promptKey, List<CardInstance> candidates, int min, int max);

    /** Choix fait par le contrôleur de l'effet. */
    default List<CardInstance> select(String promptKey, List<CardInstance> candidates, int min, int max) {
        return select(controller(), promptKey, candidates, min, max);
    }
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

    /** Nombre d'unités de matériel attachées à un monstre Xyz. */
    int overlayCount(CardInstance xyz);

    /** Détache {@code count} unités de matériel (vers le Cimetière), typiquement comme coût. @return false si impossible. */
    boolean detachMaterials(CardInstance xyz, int count);

    /**
     * Cette carte reste sur le Terrain après sa résolution (Magie Normale « reste pendant N tours », ex. Swords of
     * Revealing Light) et est envoyée au Cimetière à la fin du {@code opponentTurns}-ième tour adverse.
     */
    void keepOnFieldForOpponentTurns(CardInstance card, int opponentTurns);

    // ---- actions ajoutées pour Metal Raiders (lot B) ----

    /** Le joueur défausse {@code count} carte(s) au hasard de sa main. */
    void discardRandom(int player, int count);

    /** Mélange le deck du joueur. */
    void shuffleDeck(int player);

    /** Place une carte en dessous du deck de son propriétaire. */
    void sendToDeckBottom(CardInstance c);

    /** Met fin à la Battle Phase en cours (le joueur du tour passe en Main Phase 2). */
    void endBattlePhase();

    /** « Vous ne pouvez plus activer de cartes ni d'effets de ce nom pour le reste du tour. » */
    void lockCardName(int player, String cardName);
}
