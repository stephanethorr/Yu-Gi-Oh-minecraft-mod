package com.ygocraft.core.catalog;

/**
 * Ce que l'écran de duel devine du texte anglais sur le nombre de Sacrifices (le serveur revérifie).
 * Ici, et pas dans le client, pour être testé sans Minecraft.
 */
public final class TributeText {
    private TributeText() {}

    /** « You can Tribute / Normal Summon this card … by Tributing 1 X / with 1 Tribute » (Vers, Fabled, Steelswarm, Gardiens…). */
    private static final java.util.regex.Pattern ONE_TRIBUTE = java.util.regex.Pattern.compile(
            "(?:[Yy]ou can (?:Tribute|Normal) Summon this (?:card|monster)|[Tt]his card can be (?:Tribute|Normal) Summoned(?: or Set)?)"
                    + "[^.]*?(?:by Tributing 1 |with 1 Tribute)");

    /** Peut être Invoqué / Posé Normalement avec 1 seul Sacrifice (au lieu de 2). */
    public static boolean mayTributeOne(String en) {
        return ONE_TRIBUTE.matcher(en).find()
                || en.contains("Normal Summoned or Set with 1 Tribute") || en.contains("can be Normal Summoned with 1 Tribute")
                || en.contains("Tribute Summon this card by Tributing 1 ") || en.contains("in face-up Attack Position by Tributing 1 ")
                || en.contains("You can Tribute 3 monsters or 1 ")                                   // Gravekeeper's Oracle
                || en.contains("You can Tribute 1 monster, or no monsters, to Normal Summon");       // Fog King
    }

    public static boolean maySummonWithoutTributes(String en) {
        return en.contains("Normal Summon/Set this card without Tributing")
                || en.contains("or no monsters, to Normal Summon");                                  // Fog King
    }
}
