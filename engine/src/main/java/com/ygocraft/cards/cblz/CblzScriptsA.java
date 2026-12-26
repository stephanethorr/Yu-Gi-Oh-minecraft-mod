package com.ygocraft.cards.cblz;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Cosmo Blazer, lot A. */
final class CblzScriptsA {
    private CblzScriptsA() {}

    private static boolean mermail(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Mermail"); }

    private static boolean water(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER); }

    private static boolean myGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean mine(EffectContext ctx, CardInstance c) { return monsterUp(c) && c.controller() == ctx.controller(); }

    private static Cost discardWater(int n) {
        return Cost.choose("ygocraft.select.discard_cost",
                ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source() && water(ctx, c)).toList(), n,
                (ctx, chosen) -> chosen.forEach(ctx::discard));
    }

    private static boolean normalSummoned(EffectContext ctx, DuelEvent e) {
        return summonedSelf(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE);
    }

    private static boolean anyMermailUp(EffectContext ctx) { return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && mermail(c)); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter affected) {
        return on(key, CONTINUOUS).restriction(kind, affected);
    }

    /** « … ; Special Summon this card from your hand. » (« Summoned this way » : marqueur sur la carte). */
    private static EffectDefinition.Builder riseFromHand(Cost cost) {
        return on("rise_hand", IGNITION).fromHand().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(cost)
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.HAND || !room(ctx) || !ctx.canBeSpecialSummoned(self)) return;
                    if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.setCardCounter(self, "risen", 1);
                });
    }

    private static EffectDefinition.Builder whenRisen(String key) {
        return on(key, TRIGGER).optional().canMissTiming().when((ctx, e) -> e instanceof DuelEvent.Summoned s
                && s.uid() == ctx.source().uid && ctx.cardCounter(ctx.source(), "risen") == 1);
    }

    /** « Fish-Type, Level {@code level} » : leur Niveau change de {@code delta} (tant qu'ils restent face recto). */
    private static EffectDefinition.Builder fishLevels(int level, int delta) {
        CardFilter fish = (ctx, c) -> mine(ctx, c) && ctx.race(c) == MonsterRace.FISH && ctx.level(c) == level;
        return on("school", TRIGGER).optional().canMissTiming().allowedInDamageStep().when(CblzScriptsA::normalSummoned)
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> fish.test(ctx, c)))
                .resolve(ctx -> me(ctx).monsters().stream().filter(c -> fish.test(ctx, c)).toList().forEach(c -> ctx.setCardCounter(c,
                        EffectContext.LEVEL_COUNTER, ctx.cardCounter(c, EffectContext.LEVEL_COUNTER) + delta)));
    }

    static void register(CardScriptRegistry r) {
        // Spear Shark / Double Shark
        add(r, 70655556L, fishLevels(3, 1), rule("pierce", RestrictionKind.PIERCING, Filters.self()));
        add(r, 17643265L, fishLevels(4, -1), rule("twice", RestrictionKind.SECOND_ATTACK, Filters.self()));

        // Hyper-Ancient Shark Megalodon
        add(r, 10532969L, on("jaws", TRIGGER).optional().canMissTiming().allowedInDamageStep().destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Mermail Abyssdine — 1 seul de ses deux effets par tour, pour toutes les copies.
        add(r, 74298287L,
                on("surface", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND
                                && (e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.HAND
                                        && (m.from() == ZoneType.DECK || m.from() == ZoneType.GRAVEYARD)
                                || e instanceof DuelEvent.CardDrawn d && d.uid() == ctx.source().uid && ctx.drawnByEffect(d)))
                        .condition(ctx -> !ctx.usedOncePerDuel(dineKey(ctx)) && anyMermailUp(ctx) && room(ctx)
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.of(ctx -> !ctx.usedOncePerDuel(dineKey(ctx)), ctx -> ctx.markUsedOncePerDuel(dineKey(ctx))))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.HAND && anyMermailUp(ctx) && room(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }),
                on("echo", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || !s.type().isSpecial()) return false;
                            CardInstance by = ctx.specialSummonedByEffectOf(ctx.source());
                            return by != null && mermail(by);
                        })
                        .condition(ctx -> !ctx.usedOncePerDuel(dineKey(ctx)) && room(ctx))
                        .cost(Cost.of(ctx -> !ctx.usedOncePerDuel(dineKey(ctx)), ctx -> ctx.markUsedOncePerDuel(dineKey(ctx))))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && mermail(c) && ctx.levelAtMost(c, 3)
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Mermail Abyssnose
        CardFilter noseMermail = (ctx, c) -> mermail(c) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
        add(r, 282886L, on("sniff", TRIGGER).optional().canMissTiming().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && monsterUp(ctx.source())
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                        && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                .condition(ctx -> room(ctx) && me(ctx).deck().stream().anyMatch(c -> noseMermail.test(ctx, c)))
                .cost(discardWater(1))
                .resolve(ctx -> {
                    List<CardInstance> found = deck(ctx, noseMermail);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Mermail Abyssleed
        CardFilter abyssInGrave = (ctx, c) -> myGrave(ctx, c) && !c.data.isMonster() && Filters.isArchetype(c, "Abyss-");
        add(r, 37781520L,
                riseFromHand(discardWater(3)),
                whenRisen("lore").target(Targeting.exactly(1, abyssInGrave))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                on("raid_hand", IGNITION).hardOncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c != ctx.source() && c.position() == BattlePosition.FACE_UP_ATTACK && mermail(c)).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (!hand.isEmpty()) ctx.sendToGraveyard(hand.get(ctx.randomIndex(hand.size())));
                        }));

        // Mermail Abysstrite
        add(r, 59170782L,
                on("decoy", TRIGGER).optional()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.AttackDeclared a) || !monsterUp(ctx.source())) return false;
                            CardInstance t = ctx.state().card(a.targetUid()), atk = ctx.state().card(a.attackerUid());
                            return t != null && t != ctx.source() && mine(ctx, t) && mermail(t) && atk != null
                                    && atk.controller() == ctx.opponent() && ctx.canRetargetAttack(ctx.source());
                        })
                        .cost(Cost.detach(1))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.retargetAttack(ctx.source()); }),
                on("shield", QUICK)
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null || link.controller() != ctx.opponent() || link.source().data.isMonster()
                                    || !monsterUp(ctx.source()) || link.targetUids().size() != 1) return false;
                            CardInstance t = ctx.state().card(link.targetUids().getFirst());
                            return t != null && t != ctx.source() && mine(ctx, t) && mermail(t)
                                    && ctx.isAppropriateTarget(link, ctx.source());
                        })
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            if (ctx.respondingTo() != null && monsterUp(ctx.source())) ctx.retarget(ctx.respondingTo(), ctx.source());
                        }),
                on("legacy", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(CblzScriptsA::room)
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && mermail(c)
                                && !Filters.hasName(c, "Mermail Abysstrite") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Abyss-scale of Cetus
        r.register(new SimpleScript(19596712L, List.of(
                MrdScripts.equipActivation((ctx, c) -> monsterUp(c) && mermail(c), 800, 0),
                LobScripts.equipOnlyTo((ctx, c) -> mermail(c)),
                rule("snare", RestrictionKind.NEGATES_RESOLVING_THEN_SENT, (ctx, src) -> {
                    var link = ctx.resolvingLink();
                    if (link == null || link.source().uid != src.uid || link.controller() == ctx.controller() || !src.data.isTrap()) return false;
                    ZoneType from = ctx.activationZone(link);
                    return from == ZoneType.SPELL_TRAP_ZONE || from == ZoneType.FIELD_ZONE;
                }).build())));

        // Abyss-scorn
        add(r, 79206750L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(EffectContext::damageNotYetCalculated)
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && mermail(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStatsUntil(t, 1000, 0, EffectContext.Until.END_OF_TURN);
                        }),
                on("sting", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && m.from() == ZoneType.SPELL_TRAP_ZONE && !ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToGraveyard(ctx.target(0)); }));

        // Mermail Abyssteus
        CardFilter small = (ctx, c) -> mermail(c) && c.data.monster().hasLevel() && c.data.monster().level() <= 4;
        add(r, 22446869L,
                riseFromHand(discardWater(1)),
                whenRisen("lore").hardOncePerTurn().condition(ctx -> !deck(ctx, small).isEmpty()).resolve(ctx -> search(ctx, small)));

        // After the Storm
        add(r, 82263578L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> fieldCards(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster()
                        && (ctx.hasAttribute(c, Attribute.WATER) || ctx.hasAttribute(c, Attribute.WIND))))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Jurrac Impact
        add(r, 5479217L, on("activate", CARD_ACTIVATION).threatensMonsters().destroysSpellTraps(ctx -> true)
                .condition(ctx -> !fieldCards(ctx).isEmpty() && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp()
                        && ctx.race(c) == MonsterRace.DINOSAUR && ctx.effectiveAtk(c) >= 2500))
                .resolve(ctx -> ctx.destroyAll(fieldCards(ctx))));
    }

    private static String dineKey(EffectContext ctx) { return "abyssdine@" + ctx.state().turnNumber(); }

    /** Toutes les cartes du Terrain sauf la source. */
    private static List<CardInstance> fieldCards(EffectContext ctx) {
        return Stream.of(0, 1).flatMap(p -> Stream.concat(ctx.state().player(p).monsters().stream(), ctx.state().player(p).spellTraps().stream()))
                .filter(c -> c != ctx.source()).distinct().toList();
    }
}
