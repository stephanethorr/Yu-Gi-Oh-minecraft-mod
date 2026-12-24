package com.ygocraft.cards.tshd;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** The Shining Darkness. Un fichier par lot. */
public final class TshdScripts {
    private TshdScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        TshdScriptsA.register(r);
        TshdScriptsB.register(r);
        TshdScriptsC.register(r);
        TshdScriptsD.register(r);
        TshdScriptsE.register(r);
        TshdScriptsF.register(r);
        TshdScriptsG.register(r);
        TshdScriptsH.register(r);
    }
}
