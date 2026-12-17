package com.ygocraft.engine.state;

/**
 * Ce qu'un observateur est autorisé à savoir d'une carte. {@code cardId == 0} = carte cachée.
 * C'est ce type (et jamais {@link CardInstance}) qui doit être sérialisé vers un client.
 */
public record CardView(int uid, long cardId, int controller, ZoneType zone, int sequence,
                       BattlePosition position, boolean faceUp, int atk, int def, int level,
                       com.ygocraft.engine.card.Attribute attribute, com.ygocraft.engine.card.MonsterRace race) {
    public static final long HIDDEN = 0L;
    /** 2v2 : {@code sequence} d'une carte de la main du PARTENAIRE non actif (vue de son équipe seulement). */
    public static final int PARTNER_HAND = -2;

    /** Sans Niveau effectif connu (0 : le client prend le Niveau imprimé). */
    public CardView(int uid, long cardId, int controller, ZoneType zone, int sequence, BattlePosition position, boolean faceUp,
                    int atk, int def) {
        this(uid, cardId, controller, zone, sequence, position, faceUp, atk, def, 0);
    }

    /** Sans Attribut ni Type effectifs (null : le client prend ceux imprimés). */
    public CardView(int uid, long cardId, int controller, ZoneType zone, int sequence, BattlePosition position, boolean faceUp,
                    int atk, int def, int level) {
        this(uid, cardId, controller, zone, sequence, position, faceUp, atk, def, level, null, null);
    }

    public boolean hidden() { return cardId == HIDDEN; }
}
