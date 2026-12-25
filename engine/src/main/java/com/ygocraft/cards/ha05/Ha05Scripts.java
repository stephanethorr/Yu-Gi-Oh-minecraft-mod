package com.ygocraft.cards.ha05;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Hidden Arsenal 5: Steelswarm Invasion. Un fichier par lot. */
public final class Ha05Scripts {
    private Ha05Scripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Ha05ScriptsA.register(r);
        Ha05ScriptsB.register(r);
        Ha05ScriptsC.register(r);
        Ha05ScriptsD.register(r);
        Ha05ScriptsE.register(r);
        Ha05ScriptsF.register(r);
        Ha05ScriptsG.register(r);
        Ha05ScriptsH.register(r);
    }
}
