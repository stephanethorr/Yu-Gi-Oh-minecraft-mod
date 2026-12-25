package com.ygocraft.cards.exvc;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Extreme Victory. Un fichier par lot. */
public final class ExvcScripts {
    private ExvcScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        ExvcScriptsA.register(r);
        ExvcScriptsB.register(r);
        ExvcScriptsC.register(r);
        ExvcScriptsD.register(r);
        ExvcScriptsE.register(r);
        ExvcScriptsF.register(r);
        ExvcScriptsG.register(r);
        ExvcScriptsH.register(r);
    }
}
