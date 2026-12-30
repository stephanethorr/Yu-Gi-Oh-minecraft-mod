package com.ygocraft.cards.dpbc;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Duelist Pack: Battle City. Un fichier par lot. */
public final class DpbcScripts {
    private DpbcScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        DpbcScriptsA.register(r);
        DpbcScriptsB.register(r);
        DpbcScriptsC.register(r);
        DpbcScriptsD.register(r);
        DpbcScriptsE.register(r);
        DpbcScriptsF.register(r);
        DpbcScriptsG.register(r);
        DpbcScriptsH.register(r);
    }
}
