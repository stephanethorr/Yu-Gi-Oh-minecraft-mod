package com.ygocraft.cards.abyr;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Abyss Rising. Un fichier par lot. */
public final class AbyrScripts {
    private AbyrScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        AbyrScriptsA.register(r);
        AbyrScriptsB.register(r);
        AbyrScriptsC.register(r);
        AbyrScriptsD.register(r);
        AbyrScriptsE.register(r);
        AbyrScriptsF.register(r);
        AbyrScriptsG.register(r);
        AbyrScriptsH.register(r);
    }
}
