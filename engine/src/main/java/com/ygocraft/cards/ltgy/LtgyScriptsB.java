package com.ygocraft.cards.ltgy;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;

/** Lord of the Tachyon Galaxy, lot B. */
final class LtgyScriptsB {
    private LtgyScriptsB() {}

    static void register(CardScriptRegistry r) {
        boxers(r);
        xyz(r);

        // Sacred Sword of Seven Stars
        add(r, 45725480L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 2)
                .cost(Cost.choose("ygocraft.select.banish_cost", LtgyScriptsB::sevenStars, 1, (ctx, l) -> ctx.banish(l.getFirst())))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // Xyz Block
        add(r, 44487250L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.controller() == ctx.opponent() && link.source().data.isMonster()
                            && link.effect().type() != EffectType.CARD_ACTIVATION;
                })
                .cost(Cost.choose("ygocraft.select.detach", ctx -> mine(ctx).stream().flatMap(m -> m.overlayUnits().stream()).toList(), 1,
                        (ctx, l) -> ctx.detachMaterial(l.getFirst())))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null) return;
                    CardInstance m = link.source();
                    ctx.negateActivation(link);
                    if (m.zone() == ZoneType.HAND) ctx.destroyAnywhere(m);
                }));

        // Little Fairy
        add(r, 45939611L, on("grow", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("fairy2"))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> ctx.state().player(ctx.controller()).hand(), 1, (ctx, l) -> {
                    ctx.markUsedThisTurn(ctx.usedThisTurn("fairy1") ? "fairy2" : "fairy1");
                    ctx.sendToGraveyard(l.getFirst());
                })))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (up(me)) ctx.setCardCounter(me, EffectContext.LEVEL_COUNTER, ctx.cardCounter(me, EffectContext.LEVEL_COUNTER) + 1);
                }));
    }

    private static void boxers(CardScriptRegistry r) {
        // Battlin' Boxer Headgeared
        add(r, 79867938L,
                on("send", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> normalSummoned(ctx, e))
                        .condition(ctx -> !deckBoxers(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = deckBoxers(ctx);
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("sturdy", EffectType.CONTINUOUS).restriction(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE,
                        (ctx, c) -> c == ctx.source() && up(c) && c.position().isAttack()));

        // Battlin' Boxer Glassjaw
        add(r, 5361647L,
                on("glass", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && up(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }),
                on("recover", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> sentByCardEffect(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && boxer(c) && !Filters.hasName(c, "Battlin' Boxer Glassjaw")))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Battlin' Boxer Sparrer
        add(r, 32750341L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> mine(ctx).stream().anyMatch(c -> up(c) && boxer(c))),
                on("tired", EffectType.CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.noBattlePhaseThisTurn();
                })));

        // Battlin' Boxer Switchitter
        add(r, 68144350L, on("call", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> normalSummoned(ctx, e))
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                        && ctx.specialSummonsThisTurn(ctx.controller()).stream().allMatch(d -> d.name().contains("Battlin' Boxer")))
                .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                        (x, c) -> !boxer(c))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && boxer(c) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Battlin' Boxer Counterpunch : « une fois par tour » par nom, main et Cimetière confondus (clé commune avant le '#')
        add(r, 4549095L, punch("grave_punch#hand").fromHand(), punch("grave_punch#grave"));
    }

    private static EffectDefinition.Builder punch(String key) {
        return on(key, EffectType.QUICK).allowedInDamageStep().hardOncePerTurn()
                .condition(ctx -> (ctx.source().zone() == ZoneType.HAND || ctx.source().zone() == ZoneType.GRAVEYARD)
                        && ctx.state().battleStep() == BattleStep.DAMAGE && ctx.damageNotYetCalculated()
                        && boxerInBattle(ctx) != null && ctx.canBanish())
                .cost(Cost.of(ctx -> true, ctx -> {
                    ctx.setCostValue(boxerInBattle(ctx).uid);
                    ctx.banish(ctx.source());
                }))
                .resolve(ctx -> {
                    CardInstance m = ctx.state().card(ctx.costValue());
                    if (m != null && up(m)) ctx.modifyStatsUntil(m, 1000, 0, EffectContext.Until.END_OF_TURN);
                });
    }

    private static CardInstance boxerInBattle(EffectContext ctx) {
        for (CardInstance c : Arrays.asList(ctx.attacker(), ctx.attackTarget()))
            if (c != null && up(c) && c.controller() == ctx.controller() && boxer(c)) return c;
        return null;
    }

    private static void xyz(CardScriptRegistry r) {
        // Battlin' Boxer Lead Yoke
        add(r, 23232295L,
                on("yoke", EffectType.CONTINUOUS).restriction(RestrictionKind.GUARDS_BY_DETACHING,
                        (ctx, c) -> c.controller() == ctx.controller() && up(c) && boxer(c)),
                on("pump", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.MaterialDetached d && d.xyzUid() == ctx.source().uid && up(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 800, 0); }));

        // Number 105: Battlin' Boxer Star Cestus
        add(r, 59627393L, on("jab", EffectType.QUICK)
                .condition(ctx -> up(ctx.source()) && ctx.state().battleStep() == BattleStep.BATTLE && fight(ctx) != null)
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    CardInstance[] f = fight(ctx);
                    if (f == null) return;
                    CardInstance own = f[0], foe = f[1];
                    int life = foe.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, c) -> c == foe && c.incarnation() == life);
                    ctx.surviveThisBattle(own);
                    ctx.reflectBattleDamageThisBattle(ctx.controller());
                }));

        // Number C105: Battlin' Boxer Comet Cestus
        add(r, 85121942L,
                on("meteor", EffectType.TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                                && ctx.controllerWhenItLeftTheField(c) == ctx.opponent() && inGrave(ctx, c.uid)))
                        .resolve(ctx -> ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .filter(c -> ctx.controllerWhenItLeftTheField(c) == ctx.opponent() && inGrave(ctx, c.uid))
                                .reduce((a, b) -> b)
                                .ifPresent(c -> {
                                    int half = ctx.originalAtk(ctx.state().card(c.uid)) / 2;
                                    if (half > 0) ctx.inflictDamage(ctx.opponent(), half);
                                })),
                on("comet", EffectType.IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysTargets()
                        .condition(ctx -> up(ctx.source()) && ctx.source().overlayUnits().stream()
                                .anyMatch(u -> Filters.hasName(u, "Number 105: Battlin' Boxer Star Cestus")))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.MONSTER_ZONE) return;
                            int atk = t.isFaceUp() ? ctx.effectiveAtk(t) : Math.max(0, ctx.originalAtk(t));
                            if (ctx.destroy(t) && atk > 0) ctx.inflictDamage(ctx.opponent(), atk);
                        }));
    }

    /** {notre Boxeur, le monstre adverse} du combat en cours, sinon null. */
    private static CardInstance[] fight(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null || a.zone() != ZoneType.MONSTER_ZONE || t.zone() != ZoneType.MONSTER_ZONE || a.controller() == t.controller())
            return null;
        CardInstance own = a.controller() == ctx.controller() ? a : t, foe = own == a ? t : a;
        return up(own) && boxer(own) ? new CardInstance[]{own, foe} : null;
    }

    private static boolean inGrave(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.GRAVEYARD;
    }

    private static boolean sentByCardEffect(EffectContext ctx, DuelEvent e) {
        CardInstance self = ctx.source();
        return self.zone() == ZoneType.GRAVEYARD && (e instanceof DuelEvent.SentByEffect s && s.uid() == self.uid
                || e instanceof DuelEvent.CardMoved m && m.uid() == self.uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD
                && ctx.sentFromFieldByEffect(self) >= 0);
    }

    private static List<CardInstance> sevenStars(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.hand().stream().filter(c -> c.data.isMonster() && c.data.monster().level() == 7),
                p.monsters().stream().filter(c -> c.isFaceUp() && !c.data.monster().isXyz() && ctx.level(c) == 7)).toList();
    }

    private static boolean normalSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static List<CardInstance> mine(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static List<CardInstance> deckBoxers(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && boxer(c)).toList();
    }

    private static boolean boxer(CardInstance c) { return Filters.isArchetype(c, "Battlin' Boxer"); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
