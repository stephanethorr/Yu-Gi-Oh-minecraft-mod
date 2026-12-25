package com.ygocraft.cards.anpr;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.sovr.SovrScriptsD.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Ancient Prophecy, lot D : Lumina et Furie, Turbo, Mer Sombre… */
final class AnprScriptsD {
    private AnprScriptsD() {}

    static void register(CardScriptRegistry r) {
        ladies(r);
        turbo(r);
        others(r);
    }

    private static void ladies(CardScriptRegistry r) {
        // Fortune Lady Light — quitte le Terrain par un effet : Invoquez une Demoiselle du Deck.
        r.register(SimpleScript.of(34471458L, ladyStats(200), ladyLevelUp(),
                on("legacy", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                        .when(TriggerWhen.by((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                        && m.from() == ZoneType.MONSTER_ZONE && ctx.leftFieldByEffect(ctx.source())
                                        && ctx.wasFaceUpWhenItLeftTheField(ctx.source()),
                                (ctx, e) -> ctx.controllerWhenItLeftTheField(ctx.source())))
                        .condition(ctx -> !deckLadies(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deckLadies(ctx);
                            if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance t = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Fortune Lady Fire — Invoquée en Attaque par une carte « Fortune Lady » : détruit 1 monstre adverse, inflige son ATK.
        r.register(SimpleScript.of(71870152L, ladyStats(200), ladyLevelUp(),
                on("blaze", TRIGGER).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || !s.type().isSpecial()
                                    || !monsterUp(ctx.source()) || !ctx.source().position().isAttack()) return false;
                            CardInstance by = ctx.specialSummonedByEffectOf(ctx.source());
                            return by != null && by.data.name().contains("Fortune Lady");
                        })
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int atk = ctx.effectiveAtk(t);
                            if (ctx.destroy(t)) ctx.inflictDamage(ctx.opponent(), atk);
                        }).build()));
    }

    private static List<CardInstance> deckLadies(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> isLady(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void turbo(CardScriptRegistry r) {
        // Turbo Rocket — indestructible quand elle attaque ; inflige la moitié de l'ATK de la cible après le calcul.
        r.register(SimpleScript.of(6142213L,
                rule("boost", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source() && ctx.attacker() == c),
                on("track", CONTINUOUS).onEvent((ctx, e) -> {
                    // l'ATK de la cible est retenue : détruite au combat, elle n'est plus sur le Terrain après le calcul
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid) {
                        CardInstance t = a.targetUid() > 0 ? ctx.state().card(a.targetUid()) : null;
                        ctx.setCardCounter(ctx.source(), "rocket_atk", t == null ? 0 : ctx.effectiveAtk(t) + 1);
                    } else if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION
                            && ctx.attacker() == ctx.source() && ctx.attackTarget() != null) {
                        ctx.setCardCounter(ctx.source(), "rocket_atk", ctx.effectiveAtk(ctx.attackTarget()) + 1);
                    }
                }).build(),
                on("impact", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && ctx.cardCounter(ctx.source(), "rocket_atk") > 0 && monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            int atk = ctx.cardCounter(ctx.source(), "rocket_atk") - 1;
                            ctx.setCardCounter(ctx.source(), "rocket_atk", 0);
                            ctx.inflictDamage(ctx.opponent(), atk / 2);
                        }).build()));

        // Turbo Cannon — détruit 1 monstre face recto et inflige la moitié de son ATK à son contrôleur.
        r.register(SimpleScript.of(13574687L, on("fire", IGNITION).oncePerTurn().destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).inflictsDamage(DamageThreat.BOTH)
                .condition(ctx -> monsterUp(ctx.source()))
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int atk = ctx.effectiveAtk(t), owner = t.controller();
                    if (ctx.destroy(t)) ctx.inflictDamage(owner, atk / 2);
                }).build()));
    }

    private static void others(CardScriptRegistry r) {
        // Slip of Fortune — annule l'attaque et bannit le monstre attaqué jusqu'à la prochaine Standby Phase.
        r.register(SimpleScript.of(72885174L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> MrdScripts.opponentJustAttacked(ctx) && ctx.attackTarget() != null)
                .resolve(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    ctx.negateAttack();
                    if (t != null && t.zone() == ZoneType.MONSTER_ZONE) ctx.banishUntilNextStandby(t, t.controller());
                }).build()));

        // Darksea Rescue — Matériel d'une Invocation Synchro et au Cimetière : son propriétaire pioche 1.
        r.register(SimpleScript.of(34659866L, on("rescue", TRIGGER).drawsCards()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO
                            || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source());
                })
                .resolve(ctx -> ctx.draw(ctx.source().owner, 1)).build()));

        // Darksea Float — détruite par un effet depuis le Terrain et au Cimetière : son propriétaire pioche 1.
        r.register(SimpleScript.of(70054514L, on("float", TRIGGER).drawsCards().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && !d.byBattle()
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .resolve(ctx -> ctx.draw(ctx.source().owner, 1)).build()));

        // Spirit Burner — Équipement : passe le monstre en Défense ; s'il revient en main, 600 dommages ; se reprend à la pioche.
        r.register(SimpleScript.of(50418970L,
                on("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                on("track", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m != null) ctx.setCardCounter(ctx.source(), "burner", m.uid + 1);
                }).build(),
                on("cool", IGNITION).oncePerTurn()
                        .condition(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && m.position() == BattlePosition.FACE_UP_ATTACK;
                        })
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m != null && monsterUp(m)) ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                on("burn", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardMoved m) || m.uid() != ctx.source().uid || m.to() != ZoneType.GRAVEYARD
                                    || m.from() != ZoneType.SPELL_TRAP_ZONE) return false;
                            int host = ctx.previousCardCounter(ctx.source(), "burner") - 1;
                            return ctx.triggerEvents().stream().anyMatch(x -> x instanceof DuelEvent.CardMoved h && h.uid() == host
                                    && h.from() == ZoneType.MONSTER_ZONE && h.to() == ZoneType.HAND);
                        })
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 600)).build(),
                on("grave_recover", TRIGGER).optional()
                        .when((ctx, e) -> phase(ctx, e, Phase.DRAW) && ctx.state().turnPlayer() == ctx.controller()
                                && ctx.normalDrawPending() && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.of(EffectContext::normalDrawPending, EffectContext::skipNormalDraw))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build()));

        // Jester Lord — seul monstre sur le Terrain : +1000 ATK par carte des Zones Magie & Piège.
        r.register(SimpleScript.of(72992744L, on("jest", CONTINUOUS).scalingAura(Filters.self(), ctx -> {
            if (ctx.state().monstersOnField().size() != 1) return 0;
            return 1000 * (int) ctx.state().allCards().stream()                       // la zone Terrain n'est pas une Zone Magie/Piège
                    .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE).count();
        }, ctx -> 0).build()));

        // Ancient Crimson Ape — un de vos monstres détruit va au Cimetière : +1000 LP.
        r.register(SimpleScript.of(50781944L, on("feast", TRIGGER).allowedInDamageStep().recoversLp(DamageThreat.CONTROLLER)
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !monsterUp(ctx.source())) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && c.data.isMonster() && c.zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(c)
                            && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                })
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 1000)).build()));

        // Scary Moth — chaque joueur n'Invoque Spécialement qu'une fois par tour.
        r.register(SimpleScript.of(68087897L, rule("swarm", RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN, (ctx, c) -> true)));
    }
}
