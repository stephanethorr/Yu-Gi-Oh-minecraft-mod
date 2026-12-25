package com.ygocraft.cards.orcs;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Order of Chaos. Un fichier par lot. */
public final class OrcsScripts {
    private OrcsScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        OrcsScriptsA.register(r);
        OrcsScriptsB.register(r);
        OrcsScriptsC.register(r);
        OrcsScriptsD.register(r);
        OrcsScriptsE.register(r);
        OrcsScriptsF.register(r);
        OrcsScriptsG.register(r);
        OrcsScriptsH.register(r);
    }
}
