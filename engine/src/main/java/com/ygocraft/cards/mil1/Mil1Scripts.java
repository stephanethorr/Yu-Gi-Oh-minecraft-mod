package com.ygocraft.cards.mil1;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Millennium Pack. Un fichier par lot. */
public final class Mil1Scripts {
    private Mil1Scripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Mil1ScriptsA.register(r);
        Mil1ScriptsB.register(r);
        Mil1ScriptsC.register(r);
        Mil1ScriptsD.register(r);
        Mil1ScriptsE.register(r);
        Mil1ScriptsF.register(r);
        Mil1ScriptsG.register(r);
        Mil1ScriptsH.register(r);
    }
}
