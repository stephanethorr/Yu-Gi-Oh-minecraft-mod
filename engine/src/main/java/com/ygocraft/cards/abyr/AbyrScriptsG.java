package com.ygocraft.cards.abyr;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectContext.ICE_COUNTER;
import static com.ygocraft.engine.effect.EffectType.*;

/** Abyss Rising, lot G. */
final class AbyrScriptsG {
    private AbyrScriptsG() {}

    private static final String GY_BANISHED = "ygocraft.select.banish_cost";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }
    private static void add(CardScriptRegistry r, long id, EffectDefinition... e) { r.register(new SimpleScript(id, List.of(e))); }
    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f).build(); }
    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static boolean monsterUp(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static List<CardInstance> fieldUp(EffectContext ctx) { return ctx.state().monstersOnField().stream().filter(AbyrScriptsG::monsterUp).toList(); }
    private static boolean water(EffectContext ctx, CardInstance c) { return ctx.hasAttribute(c, Attribute.WATER); }
    private static void ice(EffectContext ctx, CardInstance c) { ctx.setCardCounter(c, ICE_COUNTER, ctx.cardCounter(c, ICE_COUNTER) + 1); }
    private static boolean sea(EffectContext ctx, CardInstance c) {
        MonsterRace race = ctx.race(c);
        return race == MonsterRace.FISH || race == MonsterRace.SEA_SERPENT || race == MonsterRace.AQUA;
    }
    private static boolean opponentHas(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(AbyrScriptsG::monsterUp);
    }

    static void register(CardScriptRegistry r) {
        laundsallyn(r);
        ice(r);
        nobleArms(r);
        others(r);
    }

    // ------------------------------------------------------------ Ignoble Knight of Black Laundsallyn

    private static void laundsallyn(CardScriptRegistry r) {
        add(r, 95772051L,
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                rise("knight_rise").fromHand().build(),
                rise("grave_knight_rise").build(),
                on("knight_arm", IGNITION).hardOncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && me(ctx).deck().stream().anyMatch(c -> Filters.isArchetype(c, "Noble Arms")))
                        .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters().stream()
                                        .filter(c -> Filters.isArchetype(c, "Noble Knight") && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, l) -> ctx.tribute(l.getFirst())))
                        .resolve(ctx -> {
                            List<CardInstance> arms = me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, "Noble Arms")).toList();
                            if (!arms.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", arms, 1, 1).getFirst());
                        }).build());
    }

    private static EffectDefinition.Builder rise(String key) {
        return on(key, IGNITION).specialSummons()
                .condition(ctx -> (ctx.source().zone() == ZoneType.HAND || ctx.source().zone() == ZoneType.GRAVEYARD)
                        && !whiteNormals(ctx).isEmpty()
                        && whiteNormals(ctx).stream().anyMatch(c -> ctx.canBeSpecialSummonedWithout(ctx.source(), c)))
                .cost(Cost.choose("ygocraft.select.send_to_grave", ctx -> whiteNormals(ctx).stream()
                        .filter(c -> ctx.canBeSpecialSummonedWithout(ctx.source(), c)).toList(), 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst())))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if ((self.zone() == ZoneType.HAND || self.zone() == ZoneType.GRAVEYARD) && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                });
    }

    private static List<CardInstance> whiteNormals(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> monsterUp(c) && c.isNormalMonster() && ctx.hasAttribute(c, Attribute.LIGHT)).toList();
    }

    // ------------------------------------------------------------ Compteurs Glace

    private static void ice(CardScriptRegistry r) {
        // Snowman Creator
        add(r, 15893860L, on("freeze", TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .destroysSpellTraps(ctx -> true)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                .condition(ctx -> fieldUp(ctx).stream().anyMatch(c -> c.controller() == ctx.controller() && water(ctx, c)) && opponentHas(ctx))
                .resolve(ctx -> {
                    int n = (int) fieldUp(ctx).stream().filter(c -> c.controller() == ctx.controller() && water(ctx, c)).count();
                    List<CardInstance> foes = ctx.state().player(ctx.opponent()).monsters().stream().filter(AbyrScriptsG::monsterUp).toList();
                    if (n == 0 || foes.isEmpty()) return;
                    List<CardInstance> picks = new ArrayList<>();
                    for (int i = 0; i < n; i++) picks.add(ctx.select("ygocraft.select.ice_counter", foes, 1, 1).getFirst());
                    picks.forEach(c -> ice(ctx, c));
                    if (picks.size() >= 3) ctx.andThen(next -> {
                        List<CardInstance> cards = next.state().allCards().stream()
                                .filter(c -> c.zone().isOnField() && c.controller() == next.opponent()).toList();
                        if (cards.isEmpty() || next.chooseOption(next.controller(), "ygocraft.select.ice_destroy",
                                List.of("ygocraft.option.no", "ygocraft.option.yes")) == 0) return;
                        CardInstance doomed = next.select("ygocraft.select.destroy", cards, 1, 1).getFirst();
                        next.then();
                        next.destroy(doomed);
                    });
                }).build());

        // Snowdust Giant
        add(r, 73659078L,
                on("frost", IGNITION).oncePerTurn()
                        .condition(ctx -> me(ctx).hand().stream().anyMatch(c -> c.data.isMonster() && water(ctx, c)) && !fieldUp(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            List<CardInstance> hand = me(ctx).hand().stream().filter(c -> c.data.isMonster() && water(ctx, c)).toList();
                            List<CardInstance> targets = fieldUp(ctx);
                            if (hand.isEmpty() || targets.isEmpty()) return;
                            List<CardInstance> shown = ctx.select("ygocraft.select.reveal_cards", hand, 1, hand.size());
                            List<CardInstance> picks = new ArrayList<>();
                            for (int i = 0; i < shown.size(); i++) picks.add(ctx.select("ygocraft.select.ice_counter", targets, 1, 1).getFirst());
                            shown.forEach(ctx::reveal);
                            picks.forEach(c -> ice(ctx, c));
                        }).build(),
                on("chill", CONTINUOUS).scalingAura((ctx, c) -> monsterUp(c) && !water(ctx, c),
                        ctx -> -200 * fieldUp(ctx).stream().mapToInt(c -> ctx.cardCounter(c, ICE_COUNTER)).sum(), ctx -> 0).build());

        // Snowdust Dragon
        CardFilter frozen = (ctx, c) -> c != ctx.source() && ctx.cardCounter(c, ICE_COUNTER) > 0;
        add(r, 67675300L,
                rule("ice_proc", RestrictionKind.PROCEDURE_REMOVES_4_ICE_COUNTERS, (ctx, c) -> false),
                on("proc", CONTINUOUS).procedure(new SummonProcedure((ctx, mats) -> !mats.isEmpty() && mats.size() <= 4
                        && mats.stream().allMatch(c -> ctx.cardCounter(c, ICE_COUNTER) > 0)
                        && mats.stream().mapToInt(c -> ctx.cardCounter(c, ICE_COUNTER)).sum() >= 4,
                        true, 0, null, true, false, List.of(), false)).build(),
                rule("no_attack", RestrictionKind.CANNOT_ATTACK, frozen),
                rule("no_position", RestrictionKind.CANNOT_CHANGE_POSITION, frozen));

        // Snow Dragon
        add(r, 3070049L, on("blizzard", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> fieldUp(ctx).forEach(c -> ice(ctx, c))).build());
    }

    // ------------------------------------------------------------ Noble Arms - Arfeudutyr

    private static boolean noOtherArfeudutyr(EffectContext ctx) {
        return me(ctx).spellTraps().stream().noneMatch(c -> c != ctx.source() && c.isFaceUp() && Filters.hasName(c, "Noble Arms - Arfeudutyr"));
    }

    private static boolean nobleKnight(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.WARRIOR && Filters.isArchetype(c, "Noble Knight");
    }

    private static void nobleArms(CardScriptRegistry r) {
        CardFilter warrior = Filters.faceUpMonster().and(Filters.race(MonsterRace.WARRIOR));
        EffectDefinition activate = MrdScripts.equipActivation(warrior, 0, 0);
        add(r, 83438826L,
                on("activate", CARD_ACTIVATION).condition(AbyrScriptsG::noOtherArfeudutyr).target(activate.targeting()).resolve(activate.resolution()).build(),
                LobScripts.equipOnlyTo(Filters.race(MonsterRace.WARRIOR)),
                on("arf_pierce", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> {
                            CardInstance holder = ctx.equippedMonster(ctx.source());
                            return holder != null && ctx.effectiveAtk(holder) >= 500;
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance holder = ctx.equippedMonster(ctx.source()), t = ctx.target(0);
                            if (!ctx.source().isFaceUp() || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || holder == null
                                    || ctx.effectiveAtk(holder) < 500) return;
                            ctx.modifyStats(holder, -500, 0);
                            if (ctx.isStillValidTarget(t) && !t.isFaceUp() && t.controller() == ctx.opponent()) ctx.destroy(t);
                        }).build(),
                on("arf_return", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0 && noOtherArfeudutyr(ctx))
                        .target(Targeting.exactly(1, AbyrScriptsG::nobleKnight))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t) && noOtherArfeudutyr(ctx))
                                ctx.equipWithoutActivating(ctx.source(), t);
                        }).build());
    }

    // ------------------------------------------------------------ Autres

    private static void others(CardScriptRegistry r) {
        // Slushy
        add(r, 84650463L,
                on("slushy_send", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> Filters.hasName(c, "Slushy")))
                        .resolve(ctx -> me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Slushy")).findFirst().ifPresent(c -> {
                            ctx.sendToGraveyard(c);
                            ctx.shuffleDeck(ctx.controller());
                        })).build(),
                on("grave_slushy", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && slushies(ctx) == 3)
                        .cost(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.SEA_SERPENT && c.data.monster().level() >= 5
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> summonTarget(ctx)).build());

        // Giant Soldier of Steel
        add(r, 57043117L,
                rule("steel", RestrictionKind.UNAFFECTED_BY_OTHER_MONSTER_EFFECTS, Filters.self()),
                on("guard", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.damageNotYetCalculated())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source())) return;
                            ctx.modifyStatsUntil(ctx.source(), 0, 1000, EffectContext.Until.END_OF_TURN);
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_EFFECT_DAMAGE, (c2, c) -> c.controller() != c2.controller());
                        }).build());

        // Bubble Bringer
        add(r, 58531587L,
                on("activate", CARD_ACTIVATION).build(),
                rule("no_direct", RestrictionKind.CANNOT_ATTACK_DIRECTLY, (ctx, c) -> c.data.isMonster() && ctx.level(c) >= 4),
                on("bubble_revive", QUICK).specialSummons()
                        .condition(ctx -> ctx.source().isFaceUp() && ctx.state().turnPlayer() == ctx.controller()
                                && me(ctx).freeMonsterZone() >= 0 && me(ctx).monsters().size() <= 3)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.sendToGraveyard(ctx.source())))
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && water(ctx, c) && ctx.levelAtMost(c, 3) && ctx.canBeSpecialSummoned(c))
                                .withSetRule((ctx, s) -> s.size() == 2 && Filters.nameOf(s.get(0)).equals(Filters.nameOf(s.get(1)))))
                        .resolve(ctx -> {
                            List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            if (back.size() > 5 - me(ctx).monsters().size()) return;
                            List<BattlePosition> positions = back.stream().map(ctx::choosePosition).toList();     // demandées avant toute modification
                            for (int i = 0; i < back.size(); i++)
                                if (ctx.specialSummon(back.get(i), ctx.controller(), positions.get(i))) ctx.negateEffects(ctx.state().card(back.get(i).uid));
                        }).build());

        // Memory of an Adversary
        add(r, 60080151L, on("activate", CARD_ACTIVATION).inflictsDamage(DamageThreat.CONTROLLER)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && MrdScripts.opponentJustAttacked(ctx))
                .resolve(ctx -> {
                    CardInstance a = ctx.attacker();
                    if (!monsterUp(a) || a.controller() != ctx.opponent()) return;
                    // position choisie avant toute modification : l'effet différé de la End Phase ne peut pas poser de question
                    BattlePosition position = ctx.choosePosition(a);
                    int before = me(ctx).lifePoints();
                    ctx.inflictDamage(ctx.controller(), ctx.effectiveAtk(a));
                    if (me(ctx).lifePoints() >= before) return;
                    int uid = a.uid, turn = ctx.state().turnNumber();
                    ctx.banish(a);
                    CardInstance gone = ctx.state().card(uid);
                    if (gone == null || gone.zone() != ZoneType.BANISHED) return;
                    int life = gone.incarnation();
                    ctx.atEndPhaseOfTurn(turn + 2, c2 -> {
                        CardInstance back = c2.state().card(uid);
                        if (back != null && back.zone() == ZoneType.BANISHED && back.incarnation() == life && c2.canBeSpecialSummoned(back)
                                && c2.state().player(c2.controller()).freeMonsterZone() >= 0)
                            c2.specialSummon(back, c2.controller(), position);
                    });
                }).build());

        // Achacha Chanbara
        add(r, 62476197L, on("slash", QUICK).fromHand().specialSummons().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> ctx.respondingTo() != null && (ctx.wouldInflictDamage(ctx.respondingTo(), 0)
                        || ctx.wouldInflictDamage(ctx.respondingTo(), 1)) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.HAND || !ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                    ctx.inflictDamage(ctx.opponent(), 400);
                }).build());

        // Mogmole
        add(r, 9861795L, on("burrow", TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .condition(ctx -> !ctx.usedOncePerDuel("mogmole") && me(ctx).freeMonsterZone() >= 0
                        && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedOncePerDuel("mogmole")))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }).build());

        // Tripod Fish
        add(r, 61254509L, on("swim", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()
                        && ctx.arrivedFrom(ctx.source()) == ZoneType.GRAVEYARD)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && ctx.level(c) >= 1 && sea(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t))
                        ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER) + 1);
                }).build());

        // Forbidden Dress
        add(r, 96864811L, on("dress", CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    ctx.modifyStatsUntil(t, -600, 0, EffectContext.Until.END_OF_TURN);
                    int life = t.incarnation();
                    CardFilter it = (c2, c) -> c == t && c.incarnation() == life;
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_TARGETED, it);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, it);
                }).build());

        // Rage of the Deep Sea
        java.util.function.ToIntFunction<EffectContext> tide = ctx -> 500 * (int) me(ctx).graveyard().stream()
                .filter(c -> c.data.isMonster() && sea(ctx, c)).count();
        add(r, 73778008L, on("tide", CONTINUOUS).scalingAura(Filters.self(), tide, tide).build());
    }

    private static long slushies(EffectContext ctx) {
        return Stream.concat(me(ctx).graveyard().stream(), me(ctx).banished().stream().filter(CardInstance::isFaceUp))
                .filter(c -> Filters.hasName(c, "Slushy")).count();
    }

    private static void summonTarget(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
            ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
    }
}
