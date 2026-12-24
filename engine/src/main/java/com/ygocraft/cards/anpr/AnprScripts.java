package com.ygocraft.cards.anpr;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Ancient Prophecy. Un fichier par lot. */
public final class AnprScripts {
    private AnprScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        AnprScriptsA.register(r);
        AnprScriptsB.register(r);
        AnprScriptsC.register(r);
        AnprScriptsD.register(r);
        AnprScriptsE.register(r);
        AnprScriptsF.register(r);
        AnprScriptsG.register(r);
        AnprScriptsH.register(r);
    }
}
