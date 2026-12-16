package com.ygocraft.cards.ioc;

import com.ygocraft.engine.effect.CardScriptRegistry;

import java.util.LinkedHashSet;
import java.util.Set;

/** Invasion of Chaos (IOC) : une classe de scripts par lot (A, B, …). */
public final class IocScripts {
    private IocScripts() {}

    public static final Set<Long> SCRIPTED = new LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        IocScriptsA.register(r);
        IocScriptsB.register(r);
        IocScriptsC.register(r);
        IocScriptsD.register(r);
    }
}
