package com.ygocraft.cards.abpf;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Absolute Powerforce. Un fichier par lot. */
public final class AbpfScripts {
    private AbpfScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        AbpfScriptsA.register(r);
        AbpfScriptsB.register(r);
        AbpfScriptsC.register(r);
        AbpfScriptsD.register(r);
        AbpfScriptsE.register(r);
        AbpfScriptsF.register(r);
        AbpfScriptsG.register(r);
        AbpfScriptsH.register(r);
    }
}
