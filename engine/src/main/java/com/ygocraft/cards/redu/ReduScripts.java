package com.ygocraft.cards.redu;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Return of the Duelist. Un fichier par lot. */
public final class ReduScripts {
    private ReduScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        ReduScriptsA.register(r);
        ReduScriptsB.register(r);
        ReduScriptsC.register(r);
        ReduScriptsD.register(r);
        ReduScriptsE.register(r);
        ReduScriptsF.register(r);
        ReduScriptsG.register(r);
        ReduScriptsH.register(r);
    }
}
