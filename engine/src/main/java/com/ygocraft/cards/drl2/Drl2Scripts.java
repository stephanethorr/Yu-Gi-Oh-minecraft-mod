package com.ygocraft.cards.drl2;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Dragons of Legend 2. Un fichier par lot. */
public final class Drl2Scripts {
    private Drl2Scripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Drl2ScriptsA.register(r);
        Drl2ScriptsB.register(r);
        Drl2ScriptsC.register(r);
        Drl2ScriptsD.register(r);
        Drl2ScriptsE.register(r);
        Drl2ScriptsF.register(r);
        Drl2ScriptsG.register(r);
        Drl2ScriptsH.register(r);
    }
}
