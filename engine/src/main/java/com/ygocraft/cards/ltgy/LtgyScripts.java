package com.ygocraft.cards.ltgy;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Lord of the Tachyon Galaxy. Un fichier par lot. */
public final class LtgyScripts {
    private LtgyScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        LtgyScriptsA.register(r);
        LtgyScriptsB.register(r);
        LtgyScriptsC.register(r);
        LtgyScriptsD.register(r);
        LtgyScriptsE.register(r);
        LtgyScriptsF.register(r);
        LtgyScriptsG.register(r);
        LtgyScriptsH.register(r);
    }
}
