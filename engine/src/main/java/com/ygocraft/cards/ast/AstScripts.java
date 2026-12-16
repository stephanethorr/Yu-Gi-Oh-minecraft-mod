package com.ygocraft.cards.ast;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Ancient Sanctuary (AST) : une classe de scripts par lot (A, B, …). */
public final class AstScripts {
    private AstScripts() {}

    public static final Set<Long> SCRIPTED = new LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        AstScriptsA.register(r);
        AstScriptsB.register(r);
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

    /** Magie / Piège Continu : l'activation (sans effet) + une règle permanente. */
    static SimpleScript continuous(long id, EffectParts.RestrictionKind kind, EffectParts.CardFilter affected) {
        return new SimpleScript(id, List.of(EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).build(),
                EffectDefinition.builder("rule", EffectType.CONTINUOUS).restriction(kind, affected).build()));
    }

    /** « When an opponent's monster declares an attack » : l'adversaire vient de déclarer une attaque. */
    static boolean opponentJustAttacked(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.AttackDeclared a) {
                CardInstance attacker = ctx.state().card(a.attackerUid());
                if (attacker != null && attacker.controller() == ctx.opponent() && attacker.zone() == ZoneType.MONSTER_ZONE) return true;
            }
        return false;
    }
}
