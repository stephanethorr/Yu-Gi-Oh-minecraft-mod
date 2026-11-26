package com.ygocraft.core.duelist;

/**
 * Personnage ORIGINAL de duelliste errant (aucune copie de personnage existant) : un nom, un archétype de jeu
 * (clé de traduction {@code ygocraft.duelist.archetype.<archetype>}) et la palette de sa tenue, utilisée par
 * {@code tools/EntityArt} pour générer {@code textures/entity/duelist_<id>.png}.
 *
 * @param id        identifiant stable (nom de la texture)
 * @param name      nom propre affiché au-dessus de la tête (non traduit)
 * @param archetype archétype de duelliste (dragon, spellcaster, warrior…)
 * @param skin couleur de peau ; @param hair cheveux ; @param coat vêtement principal ; @param accent liserés / motifs ;
 * @param pants pantalon ; @param boots bottes
 */
public record DuelistPersona(String id, String name, String archetype, int skin, int hair, int coat, int accent,
                             int pants, int boots) {
    public DuelistPersona {
        if (id == null || !id.matches("[a-z0-9_]+")) throw new IllegalArgumentException("id de persona invalide : " + id);
    }

    /** Clé de traduction de l'archétype (« Dompteuse de dragons »…). */
    public String archetypeKey() { return "ygocraft.duelist.archetype." + archetype; }

    /** Chemin de la texture dans {@code assets/ygocraft/}. */
    public String texturePath() { return "textures/entity/duelist_" + id + ".png"; }
}
