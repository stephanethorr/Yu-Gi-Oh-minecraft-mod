package com.ygocraft.engine.card;

import java.util.List;
import java.util.Set;

/**
 * Statistiques imprimées d'un monstre. {@code atk/def = -1} représente « ? ».
 *
 * <p>Champs des mécaniques de l'Extra Deck et Pendule (0 / vide quand ils ne s'appliquent pas) :</p>
 * <ul>
 *   <li>{@code rank} : Rang d'un monstre Xyz (son {@code level} vaut alors 0) ;</li>
 *   <li>{@code linkRating} + {@code linkArrows} : Note Lien et flèches d'un monstre Lien (pas de Niveau ni de DEF) ;</li>
 *   <li>{@code pendulumScale} : Échelle Pendule (même valeur à gauche et à droite depuis la Master Rule 4) ;</li>
 *   <li>{@code namedMaterials} : matériels nommés (ex. Fusion « Flame Manipulator + Masaki the Legendary Swordsman »),
 *       un ID par exemplaire requis ; vide = matériels génériques (vérifiés par le script de la carte) ;</li>
 *   <li>{@code materialCount} : nombre de matériels requis (Xyz « 2 monstres Niveau 4 » → 2 ; Lien « 2+ » → 2),
 *       0 = valeur par défaut de la mécanique.</li>
 * </ul>
 */
public record MonsterData(MonsterFrame frame, Set<MonsterAbility> abilities, Attribute attribute,
                          MonsterRace race, int level, int atk, int def,
                          int rank, int linkRating, Set<LinkArrow> linkArrows, int pendulumScale,
                          List<Long> namedMaterials, int materialCount) {
    public static final int UNKNOWN_STAT = -1;

    public MonsterData {
        abilities = Set.copyOf(abilities);
        linkArrows = Set.copyOf(linkArrows);
        namedMaterials = List.copyOf(namedMaterials);
        if (level < 0 || level > 13) throw new IllegalArgumentException("level " + level);
        if (rank < 0 || rank > 13) throw new IllegalArgumentException("rank " + rank);
        if (linkRating < 0 || linkRating > 8) throw new IllegalArgumentException("link rating " + linkRating);
        if (pendulumScale < 0 || pendulumScale > 13) throw new IllegalArgumentException("scale " + pendulumScale);
        if (frame == MonsterFrame.LINK && linkArrows.size() != linkRating)
            throw new IllegalArgumentException("a Link monster has as many arrows as its Link Rating");
    }

    /** Monstre « classique » (sans Rang / Lien / Échelle / matériels). */
    public MonsterData(MonsterFrame frame, Set<MonsterAbility> abilities, Attribute attribute,
                       MonsterRace race, int level, int atk, int def) {
        this(frame, abilities, attribute, race, level, atk, def, 0, 0, Set.of(), 0, List.of(), 0);
    }

    public boolean has(MonsterAbility ability) { return abilities.contains(ability); }

    public boolean isTuner() { return has(MonsterAbility.TUNER); }
    public boolean isXyz() { return frame == MonsterFrame.XYZ; }
    public boolean isLink() { return frame == MonsterFrame.LINK; }
    /** Monstre Pendule : cadre PENDULUM ou capacité Pendule sur un autre cadre (Fusion/Synchro/Xyz Pendule). */
    public boolean isPendulum() { return frame == MonsterFrame.PENDULUM || has(MonsterAbility.PENDULUM); }

    /** Les monstres Xyz et Lien n'ont pas de Niveau (ils ne comptent pas pour les sommes de Niveaux). */
    public boolean hasLevel() { return !isXyz() && !isLink(); }

    /** « Niveau {@code n} ou moins » : jamais un Xyz ou un Lien, qui n'ont pas de Niveau (leur {@link #level} vaut 0). */
    public boolean levelAtMost(int n) { return hasLevel() && level <= n; }

    public MonsterData withFrame(MonsterFrame f) {
        return new MonsterData(f, abilities, attribute, race, level, atk, def, rank, linkRating, linkArrows, pendulumScale, namedMaterials, materialCount);
    }

    public MonsterData withRace(MonsterRace r) {
        return new MonsterData(frame, abilities, attribute, r, level, atk, def, rank, linkRating, linkArrows, pendulumScale, namedMaterials, materialCount);
    }
}
