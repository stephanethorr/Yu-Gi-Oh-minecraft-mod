package com.ygocraft.cards.shvi;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Shining Victories. Un fichier par lot. */
public final class ShviScripts {
    private ShviScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        ShviScriptsA.register(r);
        ShviScriptsB.register(r);
        ShviScriptsC.register(r);
        ShviScriptsD.register(r);
        ShviScriptsE.register(r);
        ShviScriptsF.register(r);
        ShviScriptsG.register(r);
        ShviScriptsH.register(r);
    }
}
