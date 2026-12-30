package com.ygocraft.cards.thsf;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** The Secret Forces. Un fichier par lot. */
public final class ThsfScripts {
    private ThsfScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        ThsfScriptsA.register(r);
        ThsfScriptsB.register(r);
        ThsfScriptsC.register(r);
        ThsfScriptsD.register(r);
        ThsfScriptsE.register(r);
        ThsfScriptsF.register(r);
        ThsfScriptsG.register(r);
        ThsfScriptsH.register(r);
    }
}
