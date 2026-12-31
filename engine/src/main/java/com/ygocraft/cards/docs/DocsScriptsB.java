package com.ygocraft.cards.docs;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** Dimension of Chaos, lot B. */
final class DocsScriptsB {
    private DocsScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Scarlight Red Dragon Archfiend (son nom « Red Dragon Archfiend » est lu dans son texte par Filters.nameOf)
        r.register(SimpleScript.of(80666118L, EffectDefinition.builder("scarlight", EffectType.IGNITION).oncePerTurn()
                .threatensMonsters(MonsterThreat.ANY_MONSTER).inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> up(ctx.source()) && !burned(ctx).isEmpty())
                .resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    List<CardInstance> found = burned(ctx);
                    List<int[]> lives = found.stream().map(c -> new int[]{c.uid, c.incarnation()}).toList();
                    ctx.destroyAll(found);
                    int destroyed = 0;
                    for (int[] l : lives) {
                        CardInstance c = ctx.state().card(l[0]);
                        if (c == null || c.zone() != ZoneType.MONSTER_ZONE || c.incarnation() != l[1]) destroyed++;
                    }
                    if (destroyed > 0) {
                        ctx.then();
                        ctx.inflictDamage(ctx.opponent(), 500 * destroyed);
                    }
                }).build()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    /** Monstres à Effet Invoqués Spécialement, d'ATK ≤ celle de cette carte (elle exclue). */
    private static List<CardInstance> burned(EffectContext ctx) {
        int atk = ctx.effectiveAtk(ctx.source());
        return ctx.state().monstersOnField().stream().filter(c -> c != ctx.source() && c.isFaceUp() && ctx.wasSpecialSummoned(c)
                && ctx.isEffectMonster(c) && ctx.effectiveAtk(c) <= atk).toList();
    }
}
