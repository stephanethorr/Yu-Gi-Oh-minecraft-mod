package com.ygocraft.cards.ha04;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Hidden Arsenal 4: Trishula's Triumph. Un fichier par lot. */
public final class Ha04Scripts {
    private Ha04Scripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Ha04ScriptsA.register(r);
        Ha04ScriptsB.register(r);
        Ha04ScriptsC.register(r);
        Ha04ScriptsD.register(r);
        Ha04ScriptsE.register(r);
        Ha04ScriptsF.register(r);
        Ha04ScriptsG.register(r);
        Ha04ScriptsH.register(r);
    }
}
