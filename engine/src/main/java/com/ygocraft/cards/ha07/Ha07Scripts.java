package com.ygocraft.cards.ha07;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Hidden Arsenal 7: Knight of Stars. Un fichier par lot. */
public final class Ha07Scripts {
    private Ha07Scripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Ha07ScriptsA.register(r);
        Ha07ScriptsB.register(r);
        Ha07ScriptsC.register(r);
        Ha07ScriptsD.register(r);
        Ha07ScriptsE.register(r);
        Ha07ScriptsF.register(r);
        Ha07ScriptsG.register(r);
        Ha07ScriptsH.register(r);
    }
}
