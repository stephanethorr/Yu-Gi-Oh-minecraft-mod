package com.ygocraft.cards.jotl;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Judgment of the Light. Un fichier par lot. */
public final class JotlScripts {
    private JotlScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        JotlScriptsA.register(r);
        JotlScriptsB.register(r);
        JotlScriptsC.register(r);
        JotlScriptsD.register(r);
        JotlScriptsE.register(r);
        JotlScriptsF.register(r);
        JotlScriptsG.register(r);
        JotlScriptsH.register(r);
    }
}
