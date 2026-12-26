package com.ygocraft.cards.dt07;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Duel Terminal 7a. Un fichier par lot. */
public final class Dt07Scripts {
    private Dt07Scripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Dt07ScriptsA.register(r);
        Dt07ScriptsB.register(r);
        Dt07ScriptsC.register(r);
        Dt07ScriptsD.register(r);
        Dt07ScriptsE.register(r);
        Dt07ScriptsF.register(r);
        Dt07ScriptsG.register(r);
        Dt07ScriptsH.register(r);
    }
}
