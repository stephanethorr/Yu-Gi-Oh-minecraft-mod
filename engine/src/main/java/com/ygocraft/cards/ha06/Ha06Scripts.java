package com.ygocraft.cards.ha06;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Hidden Arsenal 6: Omega Xyz. Un fichier par lot. */
public final class Ha06Scripts {
    private Ha06Scripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Ha06ScriptsA.register(r);
        Ha06ScriptsB.register(r);
        Ha06ScriptsC.register(r);
        Ha06ScriptsD.register(r);
        Ha06ScriptsE.register(r);
        Ha06ScriptsF.register(r);
        Ha06ScriptsG.register(r);
        Ha06ScriptsH.register(r);
    }
}
