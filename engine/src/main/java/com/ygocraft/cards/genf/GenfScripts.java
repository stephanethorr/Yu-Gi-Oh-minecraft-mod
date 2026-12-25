package com.ygocraft.cards.genf;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Generation Force. Un fichier par lot. */
public final class GenfScripts {
    private GenfScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        GenfScriptsA.register(r);
        GenfScriptsB.register(r);
        GenfScriptsC.register(r);
        GenfScriptsD.register(r);
        GenfScriptsE.register(r);
        GenfScriptsF.register(r);
        GenfScriptsG.register(r);
        GenfScriptsH.register(r);
    }
}
