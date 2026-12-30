package com.ygocraft.cards.wsup;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** World Superstars. Un fichier par lot. */
public final class WsupScripts {
    private WsupScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        WsupScriptsA.register(r);
        WsupScriptsB.register(r);
        WsupScriptsC.register(r);
        WsupScriptsD.register(r);
        WsupScriptsE.register(r);
        WsupScriptsF.register(r);
        WsupScriptsG.register(r);
        WsupScriptsH.register(r);
    }
}
