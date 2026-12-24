package com.ygocraft.cards.rgbt;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Raging Battle. Un fichier par lot. */
public final class RgbtScripts {
    private RgbtScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        RgbtScriptsA.register(r);
        RgbtScriptsB.register(r);
        RgbtScriptsC.register(r);
        RgbtScriptsD.register(r);
        RgbtScriptsE.register(r);
        RgbtScriptsF.register(r);
        RgbtScriptsG.register(r);
        RgbtScriptsH.register(r);
    }
}
