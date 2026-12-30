package com.ygocraft.core.shadow;

/** Royaume des ombres : réglages ({@code shadow_realm} de server.json) et décisions de sécurité, sans Minecraft. */
public final class ShadowRules {
    private ShadowRules() {}

    /**
     * @param duelists     des duellistes errants y apparaissent
     * @param monsters     des spectres y apparaissent
     * @param fragmentExit sortir en remettant {@code fragments} fragments d'âme au Gardien
     */
    public record Settings(boolean enabled, boolean guardianExit, boolean timedExit, int timedExitMinutes,
                           boolean duelists, boolean monsters, boolean fragmentExit, int fragments) {
        public static final Settings DEFAULTS = new Settings(true, true, true, 45, true, true, true, 5);

        /** Un duel perdu envoie dans le royaume : jamais sans au moins une sortie (on ne reste pas coincé). */
        public boolean sends() { return enabled && (guardianExit || timedExit || fragmentExit); }

        public boolean timedExitOpen(long secondsInside) { return timedExit && secondsInside >= timedExitMinutes * 60L; }
    }

    /** Ce qu'il faut faire d'un joueur connecté, vivant et hors duel. */
    public enum Step { NOTHING, SEND, RETURN, FORGET, RESCUE }

    /**
     * @param pending  duel perdu, pas encore envoyé
     * @param sent     envoyé (et pas encore revenu)
     * @param inRealm  actuellement dans la dimension
     * @param builder  créatif ou spectateur (un opérateur qui visite n'est pas renvoyé)
     */
    public static Step step(Settings s, boolean pending, boolean sent, boolean inRealm, boolean builder) {
        if (pending) return s.sends() ? Step.SEND : Step.FORGET;
        if (sent) {
            if (!inRealm) return Step.FORGET;                  // sorti autrement (téléportation d'un opérateur…)
            return s.sends() ? Step.NOTHING : Step.RETURN;     // royaume désactivé : tout le monde rentre
        }
        return inRealm && !builder ? Step.RESCUE : Step.NOTHING;   // état perdu : retour au point de réapparition
    }
}
