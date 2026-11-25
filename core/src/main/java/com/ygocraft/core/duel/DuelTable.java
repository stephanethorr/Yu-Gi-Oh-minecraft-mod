package com.ygocraft.core.duel;

import java.util.UUID;
import java.util.function.Predicate;

/**
 * État d'une Table de duel (Java pur, testable) : deux places, puis un duel en cours.
 * <ul>
 *   <li>clic d'un joueur sur une table libre → il s'assied (place 1 puis 2) ; re-clic → il se lève ;</li>
 *   <li>deux joueurs assis → le duel démarre ;</li>
 *   <li>duel en cours → les autres joueurs qui cliquent deviennent spectateurs ;</li>
 *   <li>Maj + clic d'un joueur seul → duel d'entraînement contre le bot.</li>
 * </ul>
 */
public final class DuelTable {

    /** Ce que le mod doit faire après un clic. */
    public enum Outcome { SAT_DOWN, STOOD_UP, START_DUEL, START_BOT_DUEL, SPECTATE, TABLE_BUSY }

    private final UUID[] seats = new UUID[2];
    private String duelId;

    /**
     * @param duelStillRunning indique si le duel mémorisé tourne encore (sinon la table se libère)
     * @param stillHere        indique si un joueur assis est toujours connecté et près de la table
     */
    public Outcome click(UUID player, boolean sneaking, Predicate<String> duelStillRunning, Predicate<UUID> stillHere) {
        if (duelId != null && !duelStillRunning.test(duelId)) reset();
        for (int i = 0; i < 2; i++) if (seats[i] != null && !seats[i].equals(player) && !stillHere.test(seats[i])) seats[i] = null;

        if (duelId != null) return isSeated(player) ? Outcome.TABLE_BUSY : Outcome.SPECTATE;
        if (isSeated(player)) {
            if (sneaking && otherSeat(player) == null) return Outcome.START_BOT_DUEL;
            stand(player);
            return Outcome.STOOD_UP;
        }
        if (sneaking && seats[0] == null && seats[1] == null) { seats[0] = player; return Outcome.START_BOT_DUEL; }
        int free = seats[0] == null ? 0 : seats[1] == null ? 1 : -1;
        if (free < 0) return Outcome.TABLE_BUSY;
        seats[free] = player;
        return seats[0] != null && seats[1] != null ? Outcome.START_DUEL : Outcome.SAT_DOWN;
    }

    /** Le duel a démarré : on mémorise son identifiant (pour les spectateurs). */
    public void duelStarted(String id) { this.duelId = id; }

    /** Le lancement a échoué (deck invalide…) : les joueurs restent assis mais la table n'est plus « en duel ». */
    public void startFailed(UUID player) { stand(player); }

    public void reset() { seats[0] = null; seats[1] = null; duelId = null; }

    public UUID seat(int i) { return seats[i]; }
    public String duelId() { return duelId; }
    public boolean isSeated(UUID p) { return p.equals(seats[0]) || p.equals(seats[1]); }

    public UUID otherSeat(UUID p) {
        if (p.equals(seats[0])) return seats[1];
        if (p.equals(seats[1])) return seats[0];
        return null;
    }

    private void stand(UUID p) {
        for (int i = 0; i < 2; i++) if (p.equals(seats[i])) seats[i] = null;
    }
}
