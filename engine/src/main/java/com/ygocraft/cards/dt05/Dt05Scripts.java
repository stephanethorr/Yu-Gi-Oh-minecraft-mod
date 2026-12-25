package com.ygocraft.cards.dt05;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Duel Terminal 5a. Un fichier par lot. */
public final class Dt05Scripts {
    private Dt05Scripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Dt05ScriptsA.register(r);
        Dt05ScriptsB.register(r);
        Dt05ScriptsC.register(r);
        Dt05ScriptsD.register(r);
        Dt05ScriptsE.register(r);
        Dt05ScriptsF.register(r);
        Dt05ScriptsG.register(r);
        Dt05ScriptsH.register(r);
    }
}
