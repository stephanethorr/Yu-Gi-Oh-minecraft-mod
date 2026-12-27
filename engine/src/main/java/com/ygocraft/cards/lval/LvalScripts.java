package com.ygocraft.cards.lval;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Legacy of the Valiant. Un fichier par lot. */
public final class LvalScripts {
    private LvalScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        LvalScriptsA.register(r);
        LvalScriptsB.register(r);
        LvalScriptsC.register(r);
        LvalScriptsD.register(r);
        LvalScriptsE.register(r);
        LvalScriptsF.register(r);
        LvalScriptsG.register(r);
        LvalScriptsH.register(r);
    }
}
