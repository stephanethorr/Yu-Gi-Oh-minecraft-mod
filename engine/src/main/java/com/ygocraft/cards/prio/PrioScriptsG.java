package com.ygocraft.cards.prio;

import com.ygocraft.cards.ltgy.LtgyScriptsA;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** Primal Origin, lot G (et Snow Plow Hustle Rustle, ZDC1). */
final class PrioScriptsG {
    private PrioScriptsG() {}

    static void register(CardScriptRegistry r) {
        monsters(r);
        others(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean faceUpMonster(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static int freeZones(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return (int) IntStream.range(0, 5).filter(p::monsterZoneUsable).count();
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    private static boolean normally(DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean tributeSummoned(EffectContext ctx, DuelEvent e) {
        return summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.TRIBUTE;
    }

    private static boolean holeTrap(CardInstance c) { return Filters.isHoleTrap(c.data); }

    private static boolean penguin(CardInstance c) { return Filters.isArchetype(c, "Penguin"); }

    private static List<CardInstance> fiends(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c != ctx.source() && c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND && ctx.levelAtMost(c, 4)
                        && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> fish(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FISH && ctx.level(c) >= 3 && ctx.level(c) <= 5
                        && ctx.addable(c)).toList();
    }

    private static void monsters(CardScriptRegistry r) {
        // Traptrix Dionaea
        r.register(SimpleScript.of(45803070L,
                on("immune", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_HOLE_TRAPS, Filters.self()).build(),
                on("bloom", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> summonedSelf(ctx, e) && normally(e))
                        .condition(ctx -> freeZones(ctx) > 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                                && c.data.isMonster() && Filters.isArchetype(c, "Traptrix") && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && freeZones(ctx) > 0) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                on("replant", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type().isSpecial())
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                                && holeTrap(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.setFromHand(t)) return;
                            CardInstance placed = ctx.state().card(t.uid);
                            int life = placed.incarnation();
                            int turn = ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 2 : 1);
                            ctx.atEndPhaseOfTurn(turn, later -> {
                                if (placed.incarnation() == life && placed.zone().isOnField()) later.banish(placed);
                            });
                        }).build()));

        // Mecha Phantom Beast O-Lion
        r.register(SimpleScript.of(72291078L,
                on("shield_battle", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, PrioScriptsG::hasToken).build(),
                on("shield_effect", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, PrioScriptsG::hasToken).build(),
                on("grave_launch", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !beastsNow(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                                ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> ctx.normalSummonNow(c -> Filters.isArchetype(c, "Mecha Phantom Beast"))).build(),
                on("drone", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> freeZones(ctx) > 0)
                        .resolve(ctx -> {
                            if (freeZones(ctx) > 0) ctx.specialSummonToken(LtgyScriptsA.PHANTOM_TOKEN, ctx.controller(),
                                    ctx.choosePosition(ctx.state().detached(LtgyScriptsA.PHANTOM_TOKEN, ctx.controller())));
                        }).build()));

        // Thestalos the Mega Monarch
        r.register(SimpleScript.of(69230391L,
                on("one_tribute", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> ctx.wasTributeSummoned(c)).build(),
                on("one_tribute_set", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.MAY_SET_WITH_ONE_TRIBUTE_TOO, (ctx, c) -> false).build(),
                on("scorch", EffectType.TRIGGER).makesDiscard().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .when(PrioScriptsG::tributeSummoned)
                        .resolve(ctx -> {
                            var hand = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                            if (hand.isEmpty()) return;
                            CardInstance d = ctx.selectRevealed("ygocraft.select.discard", hand, 1, 1).getFirst();
                            boolean monster = d.data.isMonster();
                            int level = monster ? d.data.monster().level() : 0;
                            boolean fire = ctx.tributesOf(ctx.source()).stream().anyMatch(c -> ctx.tributedAttribute(c) == Attribute.FIRE);
                            ctx.discard(d);
                            if (monster) ctx.inflictDamage(ctx.opponent(), level * 200);
                            if (fire) {
                                ctx.then();
                                ctx.inflictDamage(ctx.opponent(), 1000);
                            }
                        }).build()));

        // Vampire Vamp
        r.register(SimpleScript.of(82962242L,
                on("charm", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> {
                            if (!normally(e) || !faceUpMonster(ctx.source())) return false;
                            CardInstance c = ctx.state().card(((DuelEvent.Summoned) e).uid());
                            return c == ctx.source() || c != null && faceUpMonster(c) && c.controller() == ctx.controller()
                                    && Filters.isArchetype(c, "Vampire");
                        })
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> faceUpMonster(c) && c.controller() == ctx.opponent()
                                && ctx.effectiveAtk(c) > ctx.effectiveAtk(ctx.source())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), me = ctx.source();
                            if (ctx.isStillValidTarget(t) && faceUpMonster(t) && faceUpMonster(me)) ctx.equipMonster(t, me);
                        }).build(),
                on("feed", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> ctx.state().allCards().stream()
                                .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.data.isMonster() && c.isFaceUp()
                                        && Integer.valueOf(ctx.source().uid).equals(c.equippedToUid()))
                                .mapToInt(c -> Math.max(0, c.data.monster().atk())).sum(),
                        ctx -> 0).build(),
                on("rise", EffectType.TRIGGER).specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                                && m.to() == ZoneType.GRAVEYARD && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.hadMonsterEquipWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() == ZoneType.GRAVEYARD && freeZones(ctx) > 0 && ctx.canBeSpecialSummoned(me))
                                ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me));
                        }).build()));

        // Nopenguin
        r.register(SimpleScript.of(32623004L,
                on("grave_waddle", EffectType.TRIGGER).hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD || !(e instanceof DuelEvent.ChainLinkAdded l)) return false;
                            CardInstance c = ctx.state().card(l.uid());
                            return c != null && c.data.isMonster() && penguin(c);
                        })
                        .condition(ctx -> freeZones(ctx) > 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() == ZoneType.GRAVEYARD && freeZones(ctx) > 0 && ctx.canBeSpecialSummoned(me))
                                ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me));
                        }).build(),
                on("melt", EffectType.CONTINUOUS).restriction(RestrictionKind.BANISHED_INSTEAD_OF_HAND_BY, (ctx, by) -> penguin(by)).build()));

        // Umbral Horror Ghost
        r.register(SimpleScript.of(59708927L, on("haunt", EffectType.IGNITION).fromHand().hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && !ctx.state().player(ctx.controller()).normalSummonUsed()
                        && freeZones(ctx) >= 2 && ctx.canBeSpecialSummoned(ctx.source()) && !fiends(ctx).isEmpty())
                .cost(Cost.of(ctx -> !ctx.state().player(ctx.controller()).normalSummonUsed(),
                        ctx -> ctx.banNormalSummons(ctx.controller(), ctx.state().turnNumber(), ctx.state().turnNumber(), true, false)))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    var found = fiends(ctx);
                    if (me.zone() != ZoneType.HAND || found.isEmpty() || freeZones(ctx) < 2 || !ctx.canBeSpecialSummoned(me)) return;
                    CardInstance other = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    BattlePosition mine = ctx.choosePosition(me), theirs = ctx.choosePosition(other);
                    ctx.specialSummon(me, ctx.controller(), mine);
                    ctx.specialSummon(other, ctx.controller(), theirs);
                }).build()));

        // Mermaid Shark
        r.register(SimpleScript.of(87047161L, on("call", EffectType.TRIGGER).optional()
                .when((ctx, e) -> summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.NORMAL)
                .condition(ctx -> !fish(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = fish(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    ctx.reveal(c);
                    ctx.returnToHand(c);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    private static boolean hasToken(EffectContext ctx, CardInstance c) {
        return c == ctx.source() && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(CardInstance::isToken);
    }

    private static List<CardInstance> beastsNow(EffectContext ctx) {
        return ctx.normalSummonableNow().stream().filter(c -> Filters.isArchetype(c, "Mecha Phantom Beast")).toList();
    }

    private static List<CardInstance> backrow(EffectContext ctx) {
        return new ArrayList<>(ctx.state().player(ctx.controller()).spellTraps().stream()
                .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE).toList());
    }

    private static void others(CardScriptRegistry r) {
        // Snow Plow Hustle Rustle
        r.register(SimpleScript.of(24731453L,
                on("plow", EffectType.TRIGGER).optional().fromHand().specialSummons().destroysSpellTraps(ctx -> true)
                        .inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> {
                            if (ctx.source().zone() != ZoneType.HAND || !(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() > 0) return false;
                            CardInstance foe = ctx.state().card(a.attackerUid());
                            return foe != null && foe.controller() == ctx.opponent() && !backrow(ctx).isEmpty();
                        })
                        .condition(ctx -> freeZones(ctx) > 0 && ctx.canBeSpecialSummoned(ctx.source()) && !backrow(ctx).isEmpty())
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.HAND || freeZones(ctx) == 0 || !ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me))) return;
                            var cards = backrow(ctx);
                            if (cards.isEmpty()) return;
                            ctx.then();
                            ctx.destroyAll(cards);
                            int gone = (int) cards.stream().filter(c -> c.zone() != ZoneType.SPELL_TRAP_ZONE).count();
                            if (gone > 0) ctx.inflictDamage(ctx.opponent(), 200 * gone);
                        }).build(),
                on("plow_lock", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                        (ctx, c) -> c.controller() == ctx.controller() && c.data.isMonster() && ctx.race(c) != MonsterRace.MACHINE).build()));

        // Escalation of the Monarchs
        r.register(new SimpleScript(18235309L, List.of(on("activate", EffectType.CARD_ACTIVATION).build(),
                on("crown", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent()
                                && (ctx.state().phase().isMain() || ctx.state().phase() == com.ygocraft.engine.phase.Phase.BATTLE)
                                && ctx.source().isFaceUp() && !ctx.tributeSummonableNow().isEmpty())
                        .resolve(ctx -> { if (ctx.source().zone().isOnField() && ctx.source().isFaceUp()) ctx.tributeSummonNow(); }).build())));
    }
}
