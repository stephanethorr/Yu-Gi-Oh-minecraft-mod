package com.ygocraft.cards.dt06;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Duel Terminal 6a. Un fichier par lot. */
public final class Dt06Scripts {
    private Dt06Scripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Dt06ScriptsA.register(r);
        Dt06ScriptsB.register(r);
        Dt06ScriptsC.register(r);
        Dt06ScriptsD.register(r);
        Dt06ScriptsE.register(r);
        Dt06ScriptsF.register(r);
        Dt06ScriptsG.register(r);
        Dt06ScriptsH.register(r);
    }
}
