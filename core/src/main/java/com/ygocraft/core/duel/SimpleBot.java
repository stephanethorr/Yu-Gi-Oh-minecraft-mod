package com.ygocraft.core.duel;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;

/**
 * Bot historique (niveau {@link BotDifficulty#CONFIRMED}) : invoque son meilleur monstre, active ses Magies, attaque
 * quand c'est rentable, passe sinon. Conservé pour les tests de duels entre bots ; voir {@link DuelBot} pour les niveaux.
 */
public final class SimpleBot {
    private SimpleBot() {}

    private static final DuelBot CONFIRMED = new DuelBot(BotDifficulty.CONFIRMED, 0);

    public static Action choose(DuelEngine engine, int seat) {
        return CONFIRMED.choose(engine, seat);
    }
}
