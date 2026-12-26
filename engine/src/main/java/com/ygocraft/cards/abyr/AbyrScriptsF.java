package com.ygocraft.cards.abyr;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** Abyss Rising, lot F. */
final class AbyrScriptsF {
    private AbyrScriptsF() {}

    static void register(CardScriptRegistry r) {
        monsters(r);
        xyz(r);
        spellsAndTraps(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Gagaga Caesar — n'attaque qu'avec un autre « Gagaga » ; bannissez un monstre avec Niveau : les « Gagaga » le prennent.
        r.register(SimpleScript.of(9583383L,
                on("shy", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source()
                        && ctx.state().player(c.controller()).monsters().stream().noneMatch(m -> m != c && m.isFaceUp() && gagaga(m))).build(),
                on("level", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost", AbyrScriptsF::caesarCosts, 1, (ctx, l) -> {
                            ctx.setCostValue(ctx.level(l.getFirst()));
                            ctx.banish(l.getFirst());
                        }))
                        .resolve(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> c.isFaceUp() && gagaga(c) && ctx.level(c) > 0).toList()
                                .forEach(c -> ctx.setCardCounter(c, DuelEngine.LEVEL_FIXED_KEY, ctx.costValue()))).build()));

        // Deep Sweeper — Sacrifiez-la : détruisez 1 Magie / Piège du Terrain.
        r.register(SimpleScript.of(8649148L, on("sweep", EffectType.IGNITION).destroysSpellTraps(ctx -> true)
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.tributeSelf())
                .target(Targeting.exactly(1, (ctx, c) -> Filters.spellTrapOnField().test(ctx, c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Heroic Challenger - Extra Sword — le Xyz fait avec elle gagne 1000 ATK à son Invocation Xyz.
        r.register(SimpleScript.of(34143852L, on("sword", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == com.ygocraft.engine.summon.SummonType.XYZ
                        && ctx.source().zone() == ZoneType.OVERLAY && holds(ctx, s.uid()))
                // le Xyz est noté à l'activation : la carte peut être détachée avant la résolution, il a déjà l'effet
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(x -> x.overlayUnits().contains(ctx.source())).mapToInt(x -> x.uid).findFirst().orElse(-1))))
                .resolve(ctx -> {
                    CardInstance x = ctx.costValue() < 0 ? null : ctx.state().card(ctx.costValue());
                    if (x != null && up(x) && !ctx.effectsNegated(x)) ctx.modifyStats(x, 1000, 0);
                }).build()));

        // Heroic Challenger - Night Watchman — avant le calcul des dommages : détruit le monstre en Défense qu'il attaque.
        r.register(SimpleScript.of(61132951L, on("watch", EffectType.TRIGGER).optional().allowedInDamageStep()
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION
                        && ctx.attacker() == ctx.source() && defending(ctx))
                .resolve(ctx -> { if (ctx.attacker() == ctx.source() && defending(ctx)) ctx.destroy(ctx.attackTarget()); }).build()));

        // Mecha Sea Dragon Plesion — sans Sacrifice avec un Serpent de Mer ; Sacrifiez 1 EAU : détruisez 1 carte adverse face recto.
        r.register(SimpleScript.of(40160226L,
                on("free", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                        (ctx, c) -> ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.SEA_SERPENT)).build(),
                on("torpedo", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> ctx.hasAttribute(c, Attribute.WATER) && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, l) -> ctx.tribute(l.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                        }).build()));

        // Missing Force — seule sur le Terrain : Sacrifiez-la, prenez le contrôle d'un monstre adverse jusqu'à la End Phase.
        r.register(SimpleScript.of(12836042L, on("take", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()) && ctx.controlCanChange()
                        && ctx.state().player(ctx.controller()).monsters().size() == 1
                        && !ctx.specialSummonedThisTurn(ctx.controller()) && !ctx.battlePhaseThisTurn())
                .cost(Cost.tributing(Cost.of(ctx -> ctx.canBeTributed(ctx.source()), ctx -> {
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (c2, c) -> false);
                    ctx.noBattlePhaseThisTurn();
                    ctx.tribute(ctx.source());
                })))
                .target(Targeting.exactly(1, (ctx, c) -> up2(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.takeControl(t, EffectContext.Until.END_OF_TURN);
                }).build()));
    }

    private static void xyz(CardScriptRegistry r) {
        // One-Eyed Skill Gainer — prend le nom et l'effet d'origine d'un Xyz adverse (une fois tant qu'il est face recto).
        r.register(SimpleScript.of(75620895L, on("skill_gain", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()) && !ctx.usedWhileFaceUp("gain"))
                .cost(Cost.detachAnd(1, ctx -> !ctx.usedWhileFaceUp("gain"), ctx -> ctx.markUsedWhileFaceUp("gain")))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.data.monster().isXyz()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!up(ctx.source()) || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    ctx.rename(ctx.source(), t.data.name());
                    ctx.gainEffectsWhileOnField(ctx.source(), t.data.id());
                }).build()));

        // Gagaga Cowboy — Attaque : +1000 / -500 pendant ses attaques sur un monstre ce tour ; Défense : 800 dommages.
        r.register(SimpleScript.of(12014404L, on("cowboy", EffectType.IGNITION).oncePerTurn()
                .inflictsDamage((ctx, p) -> p == ctx.opponent() && !ctx.source().position().isAttack())
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    if (!ctx.source().position().isAttack()) {
                        ctx.inflictDamage(ctx.opponent(), 800);
                        return;
                    }
                    int life = ctx.source().incarnation();
                    ctx.watchEvents(ctx.state().turnNumber(), (c2, e) -> {
                        CardInstance me = c2.source();
                        if (me.incarnation() != life || !up(me)) return true;
                        CardInstance t = c2.attackTarget();
                        if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION
                                && c2.attacker() == me && t != null && t.controller() != me.controller()) {
                            c2.modifyStatsUntil(me, 1000, 0, EffectContext.Until.END_OF_DAMAGE_STEP);
                            c2.modifyStatsUntil(t, -500, 0, EffectContext.Until.END_OF_DAMAGE_STEP);
                        }
                        return false;
                    });
                }).build()));

        // Heroic Champion - Gandiva — détachez 1 : détruit les monstres de Niveau 4 ou moins Invoqués Spécialement en face.
        r.register(SimpleScript.of(48009503L, on("arrow", EffectType.TRIGGER).optional().canMissTiming().oncePerTurn()
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type().isSpecial() && small(ctx, s.uid()))
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .resolve(ctx -> ctx.destroyAll(ctx.triggerEvents().stream()
                        .filter(e -> e instanceof DuelEvent.Summoned s && s.type().isSpecial() && small(ctx, s.uid()))
                        .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid())).distinct().toList())).build()));

        // Heroic Champion - Kusanagi — détachez 1 : annule l'activation d'un Piège, le détruit, +500 ATK.
        r.register(SimpleScript.of(74593218L, on("slash", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null
                        && ctx.respondingTo().effect().type() == EffectType.CARD_ACTIVATION && ctx.respondingTo().source().data.isTrap())
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null || !ctx.negateActivationOnly(link)) return;
                    if (link.source().zone().isOnField() && ctx.destroy(link.source()) && up(ctx.source())) ctx.modifyStats(ctx.source(), 500, 0);
                }).build()));
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Different Dimension Deepsea Trench — bannit 1 monstre EAU ; détruite face recto, elle le ramène.
        r.register(SimpleScript.of(62437430L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> !abyss(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = abyss(ctx);
                            if (found.isEmpty() || !ctx.source().zone().isOnField()) return;
                            CardInstance c = ctx.select("ygocraft.select.banish", found, 1, 1).getFirst();
                            ctx.banish(c);
                            if (c.zone() != ZoneType.BANISHED) return;
                            ctx.setCardCounter(ctx.source(), "trench", c.uid + 1);
                            ctx.setCardCounter(ctx.source(), "trench_life", c.incarnation());
                        }).build(),
                on("surface", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()) && sunk(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance c = sunk(ctx);
                            if (c != null && room(ctx) && ctx.canBeSpecialSummoned(c)) ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build()));

        // Heroic Gift — l'adversaire à 2000 ou moins : ses LP passent à 8000 et vous piochez 2.
        r.register(SimpleScript.of(95920682L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> ctx.state().player(ctx.opponent()).lifePoints() <= 2000 && ctx.state().player(ctx.controller()).deck().size() >= 2)
                .resolve(ctx -> {
                    if (ctx.state().player(ctx.opponent()).lifePoints() == 8000) return;
                    ctx.setLifePoints(ctx.opponent(), 8000);
                    ctx.draw(ctx.controller(), 2);
                }).build()));

        // Heroic Advance — un autre « Heroic » de Niveau 4 ou moins double son ATK et prend l'attaque ; personne n'est détruit.
        r.register(SimpleScript.of(21924381L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.attacker() != null && ctx.attackTarget() != null && heroicMine(ctx, ctx.attackTarget())
                        && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.attackTarget().uid))
                .target(Targeting.exactly(1, (ctx, c) -> heroicMine(ctx, c) && ctx.levelAtMost(c, 4) && c != ctx.attackTarget()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), a = ctx.attacker();
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || a == null || !up(a) || !a.position().isAttack()) return;
                    if (!ctx.retargetAttack(t)) return;
                    ctx.proceedToDamageCalculation();
                    ctx.modifyStatsUntil(t, ctx.effectiveAtk(t), 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                    ctx.surviveThisBattle(t);
                    ctx.surviveThisBattle(a);
                }).build()));

        // That Wacky Alchemy! — une Magie face recto adverse envoyée au Cimetière : détruisez 1 monstre face recto.
        r.register(SimpleScript.of(22869904L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardMoved m
                        && m.from() == ZoneType.SPELL_TRAP_ZONE && m.to() == ZoneType.GRAVEYARD && wasTheirSpell(ctx, m.uid())))
                .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                }).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean up2(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE; }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean gagaga(CardInstance c) { return Filters.isArchetype(c, "Gagaga"); }

    private static List<CardInstance> caesarCosts(EffectContext ctx) {
        List<CardInstance> mine = ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && gagaga(c) && ctx.level(c) > 0).toList();
        return ctx.banishableGraveyardMonsters((c2, c) -> c.data.monster().hasLevel()
                && mine.stream().anyMatch(m -> c2.level(m) != c2.level(c)));
    }

    private static boolean holds(EffectContext ctx, int xyzUid) {
        CardInstance x = ctx.state().card(xyzUid);
        return x != null && x.overlayUnits().contains(ctx.source());
    }

    private static boolean defending(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return t != null && t.zone() == ZoneType.MONSTER_ZONE && t.controller() != ctx.controller() && t.position().isDefense();
    }

    private static boolean small(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && up(c) && c.controller() == ctx.opponent() && ctx.levelAtMost(c, 4);
    }

    private static List<CardInstance> abyss(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>(me.hand().stream()
                .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER)).toList());
        me.monsters().stream().filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.WATER)).forEach(out::add);
        ctx.banishableGraveyardMonsters((c2, c) -> c2.hasAttribute(c, Attribute.WATER)).stream()
                .filter(c -> !out.contains(c)).forEach(out::add);
        return out;
    }

    private static CardInstance sunk(EffectContext ctx) {
        int uid = ctx.previousCardCounter(ctx.source(), "trench") - 1;
        CardInstance c = uid < 0 ? null : ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.BANISHED && c.incarnation() == ctx.previousCardCounter(ctx.source(), "trench_life") ? c : null;
    }

    private static boolean heroicMine(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, "Heroic");
    }

    private static boolean wasTheirSpell(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.data.isSpell() && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.opponent();
    }
}
