package com.ygocraft.cards.ioc;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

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
        IocScriptsD2.register(r);
        IocScriptsD2.registerMore(r);
        IocScriptsE.register(r);
        IocScriptsF.register(r);
    }

    /** Enregistre le script et le déclare « fait » (couverture). */
    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }

    static boolean faceUpOnField(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    /** Magie / Piège à une seule activation (clé « activate »). */
    static SimpleScript spell(long id, EffectParts.Condition cond, EffectParts.Targeting targeting, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .condition(cond).target(targeting).resolve(res).build());
    }

    /** Coût « Sacrifiez 1 monstre à vous qui passe le filtre ». */
    static EffectParts.Cost tributeCost(EffectParts.CardFilter f) {
        return EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> f.test(ctx, c)).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute));
    }

    /** Coût « Bannissez N monstres de votre Cimetière qui passent le filtre ». */
    static EffectParts.Cost banishFromGraveyardCost(int n, EffectParts.CardFilter f) {
        return EffectParts.Cost.choose("ygocraft.select.banish_graveyard", ctx -> ctx.banishableGraveyardMonsters(f), n,
                (ctx, chosen) -> chosen.forEach(ctx::banish));
    }

    static boolean isEnd(EffectContext ctx, com.ygocraft.engine.event.DuelEvent e, int player) {
        return e instanceof com.ygocraft.engine.event.DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.END
                && ctx.state().turnPlayer() == player;
    }
}
