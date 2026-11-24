package com.ygocraft.engine.state;

/**
 * Ce qu'un observateur est autorisé à savoir d'une carte. {@code cardId == 0} = carte cachée.
 * C'est ce type (et jamais {@link CardInstance}) qui doit être sérialisé vers un client.
 */
public record CardView(int uid, long cardId, int controller, ZoneType zone, int sequence,
                       BattlePosition position, boolean faceUp, int atk, int def) {
    public static final long HIDDEN = 0L;

    public boolean hidden() { return cardId == HIDDEN; }
}
