package com.ygocraft.cards.glas;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.SimpleScript;

/** Scripts de GLAS (Gladiator's Assault). */
public final class GlasScripts {
    private GlasScripts() {}

    /** IDs des cartes à effet de GLAS déjà scriptées (suivi, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        GlasScriptsA.register(r);
        GlasScriptsB.register(r);
        GlasScriptsC.register(r);
        GlasScriptsD.register(r);
    }

    static boolean samurai(com.ygocraft.engine.state.CardInstance c) {
        return c.data.isMonster() && com.ygocraft.engine.effect.Filters.isArchetype(c, "Six Samurai");
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
