package com.ygocraft.engine.state;

/**
 * Ce qu'un observateur est autorisé à savoir d'une carte. {@code cardId == 0} = carte cachée.
 * C'est ce type (et jamais {@link CardInstance}) qui doit être sérialisé vers un client.
 */
public record CardView(int uid, long cardId, int controller, ZoneType zone, int sequence,
                       BattlePosition position, boolean faceUp, int atk, int def, int level) {
    public static final long HIDDEN = 0L;

    /** Sans Niveau effectif connu (0 : le client prend le Niveau imprimé). */
    public CardView(int uid, long cardId, int controller, ZoneType zone, int sequence, BattlePosition position, boolean faceUp,
                    int atk, int def) {
        this(uid, cardId, controller, zone, sequence, position, faceUp, atk, def, 0);
    }

    public boolean hidden() { return cardId == HIDDEN; }
}
