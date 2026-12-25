package com.ygocraft.cards.tshd;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** The Shining Darkness, lot C. */
final class TshdScriptsC {
    private TshdScriptsC() {}

    private static boolean saber(CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "X-Saber");
    }

    private static boolean endPhase(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END;
    }

    private static CardFilter lowRace(MonsterRace race) {
        return (ctx, c) -> c.data.isMonster() && ctx.race(c) == race && c.data.monster().hasLevel() && c.data.monster().levelAtMost(3);
    }

    static void register(CardScriptRegistry r) {
        add(r, 51925772L, battleSearch(lowRace(MonsterRace.DRAGON)));   // Dread Dragon
        add(r, 135598L, battleSearch(lowRace(MonsterRace.BEAST)));      // Key Mouse

        // Ally of Justice Core Destroyer
        add(r, 36629203L, on("core", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && lightFoeOf(ctx) != null)
                .resolve(ctx -> {
                    CardInstance foe = lightFoeOf(ctx);
                    if (foe != null) ctx.destroy(foe);
                }));

        // XX-Saber Darksoul
        CardFilter xSaber = (ctx, c) -> saber(c);
        add(r, 31383545L, on("echo", TRIGGER).optional()
                .when((ctx, e) -> endPhase(e) && ctx.source().zone() == ZoneType.GRAVEYARD
                        && ctx.monstersSentToGraveyardThisTurn(ctx.source().owner).contains(ctx.source()))
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !deck(ctx, xSaber).isEmpty())
                .resolve(ctx -> search(ctx, xSaber)));

        // Saber Vault — un palier d'aura par Niveau (1 à 12)
        List<EffectDefinition> vault = new ArrayList<>();
        vault.add(on("activate", CARD_ACTIVATION).build());
        for (int i = 1; i <= 12; i++) {
            int level = i;
            vault.add(on("vault" + level, CONTINUOUS).aura(new StatAura(
                    (ctx, c) -> monsterUp(c) && saber(c) && ctx.level(c) == level, 100 * level, -100 * level)).build());
        }
        r.register(new SimpleScript(73787254L, vault));

        // Genex Neutron — « Invoqué Normalement ce tour » : retenu à l'Invocation
        CardFilter tuner = (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.MACHINE && c.data.monster().isTuner();
        add(r, 19182751L,
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (normalSummonedSelf(ctx, e)) ctx.setCardCounter(ctx.source(), "summoned", ctx.state().turnNumber());
                }),
                on("search", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> endPhase(e) && monsterUp(ctx.source())
                                && ctx.cardCounter(ctx.source(), "summoned") == ctx.state().turnNumber())
                        .condition(ctx -> !deck(ctx, tuner).isEmpty())
                        .resolve(ctx -> search(ctx, tuner)));
    }

    private static CardInstance lightFoeOf(com.ygocraft.engine.effect.EffectContext ctx) {
        CardInstance foe = battling(ctx);
        return foe != null && ctx.hasAttribute(foe, Attribute.LIGHT) ? foe : null;
    }
}
