package com.ygocraft.cards.rgbt;

import com.ygocraft.cards.crms.CrmsScriptsA;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Raging Battle (et promos), lot A : Stardust Dragon/Assault Mode, Synchros Dragons, Chaos. */
final class RgbtScriptsA {
    private RgbtScriptsA() {}

    static void register(CardScriptRegistry r) {
        stardust(r);
        synchros(r);
        chaos(r);
    }

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean summoned(EffectContext ctx, DuelEvent e, SummonType type) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == type && faceUp(ctx.source());
    }

    private static String usedKey(EffectContext ctx) { return "stardust_am:" + ctx.source().uid + ":" + ctx.state().turnNumber(); }

    private static void stardust(CardScriptRegistry r) {
        // Stardust Dragon/Assault Mode — Sacrifiez-le : annulez toute activation ; revient à la End Phase ; détruit : « Stardust Dragon ».
        List<EffectDefinition> all = new ArrayList<>(CrmsScriptsA.assaultOnly());
        all.add(EffectDefinition.builder("negate", QUICK).allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> ctx.respondingTo() != null && ctx.source().zone() == ZoneType.MONSTER_ZONE)
                .cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    if (ctx.negateActivationOnly(ctx.respondingTo())) {
                        ctx.destroyAnywhere(ctx.respondingTo().source());
                        ctx.markUsedOncePerDuel(usedKey(ctx));
                    }
                }).build());
        all.add(EffectDefinition.builder("grave_return", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null && p.timing() == null
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.usedOncePerDuel(usedKey(ctx)))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        ctx.specialSummonProperly(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }).build());
        all.add(EffectDefinition.builder("revive", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when(CrmsScriptsA::destroyedOnField)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && Filters.hasName(c, "Stardust Dragon") && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build());
        r.register(new SimpleScript(61257789L, all));
    }

    private static void synchros(CardScriptRegistry r) {
        // Trident Dragion — Synchro seulement ; détruit jusqu'à 2 de vos cartes, 1 attaque de plus par carte détruite.
        r.register(new SimpleScript(39402797L, List.of(
                EffectDefinition.builder("only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("devour", TRIGGER).optional().canMissTiming().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> summoned(ctx, e, SummonType.SYNCHRO))
                        .target(Targeting.upTo(2, (ctx, c) -> c != ctx.source() && c.zone().isOnField() && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            List<CardInstance> list = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            ctx.destroyAll(list);
                            int gone = (int) list.stream().filter(c -> !c.zone().isOnField()).count();
                            if (gone > 0 && faceUp(ctx.source())) ctx.allowAttacks(ctx.source(), 1 + gone);
                        }).build())));

        // Sea Dragon Lord Gishilnodon — un monstre face recto de Niveau 3 ou moins va au Cimetière : ATK 3000 ce tour.
        r.register(SimpleScript.of(76891401L, EffectDefinition.builder("swell", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.MONSTER_ZONE || m.to() != ZoneType.GRAVEYARD
                            || !faceUp(ctx.source())) return false;
                    CardInstance c = ctx.state().card(m.uid());
                    return c != null && c != ctx.source() && c.data.isMonster() && c.data.monster().hasLevel()
                            && ctx.levelAtMost(c, 3) && ctx.wasFaceUpWhenItLeftTheField(c);
                })
                .resolve(ctx -> { if (faceUp(ctx.source())) ctx.setFinalAtkThisTurn(ctx.source(), 3000); }).build()));

        // Exploder Dragonwing — début du Damage Step : détruit le monstre combattu et inflige son ATK.
        r.register(SimpleScript.of(40529384L, EffectDefinition.builder("blow", TRIGGER).optional().allowedInDamageStep()
                .inflictsDamage(DamageThreat.OPPONENT).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && exploding(ctx) != null)
                .resolve(ctx -> {
                    CardInstance foe = exploding(ctx);
                    if (foe == null) return;
                    int atk = ctx.effectiveAtk(foe);
                    if (ctx.destroy(foe)) ctx.inflictDamage(ctx.opponent(), atk);
                }).build()));

        // Light End Dragon — à la déclaration d'attaque : -500/-500 (permanent), le monstre combattu -1500/-1500 ce tour.
        r.register(SimpleScript.of(25132288L, EffectDefinition.builder("end", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() > 0
                        && (a.attackerUid() == ctx.source().uid || a.targetUid() == ctx.source().uid) && strong(ctx))
                .resolve(ctx -> {
                    CardInstance foe = opponentInBattle(ctx);
                    if (!strong(ctx)) return;
                    ctx.modifyStats(ctx.source(), -500, -500);
                    if (foe != null && faceUp(foe)) ctx.modifyStatsUntil(foe, -1500, -1500, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Dark End Dragon — 1/tour : -500/-500, envoie 1 monstre adverse au Cimetière.
        r.register(SimpleScript.of(88643579L, EffectDefinition.builder("devour", IGNITION).oncePerTurn().condition(RgbtScriptsA::strong)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!strong(ctx) || !ctx.isStillValidTarget(t)) return;
                    ctx.modifyStats(ctx.source(), -500, -500);
                    ctx.sendToGraveyard(t);
                }).build()));
    }

    /** Face recto avec au moins 500 ATK et DEF (on ne peut pas en perdre 500 sinon). */
    private static boolean strong(EffectContext ctx) {
        return faceUp(ctx.source()) && ctx.effectiveAtk(ctx.source()) >= 500 && ctx.effectiveDef(ctx.source()) >= 500;
    }

    private static CardInstance opponentInBattle(EffectContext ctx) {
        return ctx.source() == ctx.attacker() ? ctx.attackTarget() : ctx.source() == ctx.attackTarget() ? ctx.attacker() : null;
    }

    private static CardInstance exploding(EffectContext ctx) {
        CardInstance foe = opponentInBattle(ctx);
        return faceUp(ctx.source()) && foe != null && faceUp(foe) && ctx.effectiveAtk(ctx.source()) >= ctx.effectiveAtk(foe) ? foe : null;
    }

    private static void chaos(CardScriptRegistry r) {
        // Chaos-End Master — détruit un monstre adverse au combat : Niveau 5+ de 1600 ATK ou moins depuis le Deck.
        r.register(SimpleScript.of(46609443L, EffectDefinition.builder("call", TRIGGER).optional().canMissTiming().specialSummons()
                .allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && faceUp(ctx.source())
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent())
                        && !heirs(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> list = heirs(ctx);
                    if (list.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Sphere of Chaos — aussi LUMIÈRE ; 1/tour non détruite au combat ; Invoquée par Sacrifice : 1 Niveau 3 en main.
        r.register(new SimpleScript(82693042L, List.of(
                EffectDefinition.builder("also_light", CONTINUOUS).restriction(RestrictionKind.ALSO_LIGHT, Filters.self()).build(),
                EffectDefinition.builder("sturdy", CONTINUOUS).restriction(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self()).build(),
                EffectDefinition.builder("seek", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> summoned(ctx, e, SummonType.TRIBUTE) && !levelThree(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> list = levelThree(ctx);
                            if (list.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", list, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build())));
    }

    private static List<CardInstance> heirs(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().hasLevel()
                && ctx.level(c) >= 5 && c.data.monster().atk() <= 1600 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> levelThree(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().hasLevel() && ctx.level(c) == 3).toList();
    }
}
