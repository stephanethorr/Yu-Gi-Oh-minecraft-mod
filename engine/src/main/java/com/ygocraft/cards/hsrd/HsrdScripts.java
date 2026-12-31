package com.ygocraft.cards.hsrd;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** High-Speed Riders. Un fichier par lot. */
public final class HsrdScripts {
    private HsrdScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        HsrdScriptsA.register(r);
        HsrdScriptsB.register(r);
        HsrdScriptsC.register(r);
        HsrdScriptsD.register(r);
        HsrdScriptsE.register(r);
        HsrdScriptsF.register(r);
        HsrdScriptsG.register(r);
        HsrdScriptsH.register(r);
    }
}
