package com.ygocraft.cards.stbl;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Starstrike Blast. Un fichier par lot. */
public final class StblScripts {
    private StblScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        StblScriptsA.register(r);
        StblScriptsB.register(r);
        StblScriptsC.register(r);
        StblScriptsD.register(r);
        StblScriptsE.register(r);
        StblScriptsF.register(r);
        StblScriptsG.register(r);
        StblScriptsH.register(r);
    }
}
