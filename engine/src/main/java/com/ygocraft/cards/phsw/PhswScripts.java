package com.ygocraft.cards.phsw;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Photon Shockwave. Un fichier par lot. */
public final class PhswScripts {
    private PhswScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        PhswScriptsA.register(r);
        PhswScriptsB.register(r);
        PhswScriptsC.register(r);
        PhswScriptsD.register(r);
        PhswScriptsE.register(r);
        PhswScriptsF.register(r);
        PhswScriptsG.register(r);
        PhswScriptsH.register(r);
    }
}
