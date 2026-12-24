package com.ygocraft.cards.sovr;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Stardust Overdrive. Un fichier par lot. */
public final class SovrScripts {
    private SovrScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        SovrScriptsA.register(r);
        SovrScriptsB.register(r);
        SovrScriptsC.register(r);
        SovrScriptsD.register(r);
        SovrScriptsE.register(r);
        SovrScriptsF.register(r);
        SovrScriptsG.register(r);
        SovrScriptsH.register(r);
    }
}
