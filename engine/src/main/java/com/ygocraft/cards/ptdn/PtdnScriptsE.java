package com.ygocraft.cards.ptdn;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.ptdn.PtdnScripts.*;
import static com.ygocraft.engine.effect.EffectType.IGNITION;

/** PTDN, lot E : Gemini (tant qu'il n'est pas Invoqué une 2e fois, le moteur ignore ses effets). */
final class PtdnScriptsE {
    private PtdnScriptsE() {}

    static void register(CardScriptRegistry r) {
        // Gemini Lancer : perce-défense.
        add(r, SimpleScript.of(26254876L, self("pierce", RestrictionKind.PIERCING)));

        // Gigaplant : 1 Insecte ou Plante de la main ou du Cimetière.
        add(r, SimpleScript.of(53257892L, EffectDefinition.builder("gigaplant", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && !bugsAndPlants(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = bugsAndPlants(ctx);
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }).build()));

        // Future Samurai : bannir 1 monstre du Cimetière pour détruire 1 monstre face recto.
        add(r, SimpleScript.of(90642597L, EffectDefinition.builder("samurai", IGNITION).oncePerTurn().destroysTargets().threatensMonsters()
                .condition(ctx -> up(ctx.source()) && ctx.canBanishFromGraveyard())
                .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> grave(ctx, c -> c.data.isMonster()), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Unleash Your Power! : vos Gemini deviennent des Monstres à Effet ; posés à l'End Phase.
        add(r, SimpleScript.of(73567374L, act().speed(com.ygocraft.engine.card.SpellSpeed.TWO)
                .condition(ctx -> !geminis(ctx).isEmpty())
                .resolve(ctx -> {
                    List<Integer> affected = geminis(ctx).stream().map(c -> c.uid).toList();
                    geminis(ctx).forEach(ctx::unlockGemini);
                    ctx.atEndPhase(c2 -> {
                        for (int uid : affected) {
                            CardInstance m = c2.state().card(uid);
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp())
                                c2.changePosition(m, BattlePosition.FACE_DOWN_DEFENSE);
                        }
                    });
                }).build()));

        // Gemini Trap Hole : un Gemini traité comme Monstre à Effet est détruit au combat.
        add(r, SimpleScript.of(67045174L, act().allowedInDamageStep().threatensMonsters()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                        && ctx.state().card(d.uid()) != null && ctx.cardCounter(ctx.state().card(d.uid()), "was_gemini") == 1)
                        && !foe(ctx).monsters().isEmpty())
                .resolve(ctx -> ctx.destroyAll(foe(ctx).monsters())).build()));
    }

    private static List<CardInstance> geminis(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && c.isGemini()).toList();
    }

    private static List<CardInstance> bugsAndPlants(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                .filter(c -> (race(ctx, c, MonsterRace.INSECT) || race(ctx, c, MonsterRace.PLANT)) && ctx.canBeSpecialSummoned(c)).toList();
    }
}
