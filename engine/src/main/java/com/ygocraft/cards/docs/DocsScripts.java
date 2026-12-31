package com.ygocraft.cards.docs;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Dimension of Chaos. Un fichier par lot. */
public final class DocsScripts {
    private DocsScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        DocsScriptsA.register(r);
        DocsScriptsB.register(r);
        DocsScriptsC.register(r);
        DocsScriptsD.register(r);
        DocsScriptsE.register(r);
        DocsScriptsF.register(r);
        DocsScriptsG.register(r);
        DocsScriptsH.register(r);
    }
}
