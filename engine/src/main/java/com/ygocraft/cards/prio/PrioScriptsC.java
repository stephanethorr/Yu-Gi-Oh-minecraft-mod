package com.ygocraft.cards.prio;

import com.ygocraft.cards.glas.GlasScriptsB;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Primal Origin, lot C. */
final class PrioScriptsC {
    private PrioScriptsC() {}

    private static EffectDefinition.Builder on(String key, com.ygocraft.engine.effect.EffectType type) {
        return EffectDefinition.builder(key, type);
    }

    private static EffectDefinition rule(String key, RestrictionKind kind, com.ygocraft.engine.effect.EffectParts.CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f).build();
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) {
        r.register(new SimpleScript(id, List.of(effects)));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean monsterNamed(CardInstance c, String part) { return c.data.isMonster() && c.data.name().contains(part); }

    /** « Noble Knight » : les « Ignoble Knight » en font partie (nom japonais). */
    private static boolean noble(CardInstance c) {
        return c.data.name().contains("Noble Knight") || c.data.name().contains("Ignoble Knight");
    }

    private static boolean nobleArms(CardInstance c) { return Filters.isArchetype(c, "Noble Arms"); }

    private static boolean bujin(CardInstance c) { return Filters.isArchetype(c, "Bujin"); }

    private static boolean endOfBattlePhaseFought(EffectContext ctx, DuelEvent e) {
        return GlasScriptsB.endOfBattleAfterFighting(ctx, e);
    }

    static void register(CardScriptRegistry r) {
        bujins(r);
        gladiators(r);
        knights(r);
        others(r);
    }

    private static void bujins(CardScriptRegistry r) {
        // Bujin Hirume
        add(r, 9418365L,
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("procedure", CONTINUOUS).cannotNormalSummon().banishingProcedure(1,
                        (ctx, c) -> c.data.isMonster() && bujin(c) && !Filters.hasName(c, "Bujin Hirume")).build(),
                rule("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("own", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.setCardCounter(ctx.source(), "hirume_own", 1);
                }).build(),
                on("revenge", TRIGGER).optional().makesDiscard().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance me = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && d.uid() == me.uid && me.zone() == ZoneType.GRAVEYARD
                                    && me.owner == ctx.controller() && ctx.controllerWhenItLeftTheField(me) == me.owner
                                    && ctx.destroyedOnFieldByOpponentThisTurn(me) && ctx.previousCardCounter(me, "hirume_own") == 1;
                        })
                        .condition(ctx -> !me(ctx).hand().isEmpty() && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> {
                            if (me(ctx).hand().isEmpty()) return;
                            ctx.discard(ctx.select("ygocraft.select.discard_one", me(ctx).hand(), 1, 1).getFirst());
                            List<CardInstance> theirs = ctx.state().player(ctx.opponent()).hand();
                            if (theirs.isEmpty()) return;
                            ctx.then();
                            ctx.discard(ctx.select(ctx.opponent(), "ygocraft.select.discard_one", theirs, 1, 1).getFirst());
                        }).build());

        // Bujinki Amaterasu — Matériels : « 3 Level 4 monsters ».
        add(r, 68618157L,
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("sun_summon", QUICK).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() == ctx.controller() && room(ctx))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> banishedLow(ctx, c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build(),
                on("sun_hand", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() != ctx.controller())
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, PrioScriptsC::banishedLow))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) { ctx.returnToHand(t); ctx.reveal(t); }
                        }).build());

        // Bujincident — le retour est un effet différé qui fait une chaîne et cible (« return_none » : aucun « Bujin » à cibler,
        // le monstre revient quand même, comme dans EDOPro). Le Xyz banni porte le tour du retour.
        add(r, 11221418L, on("activate", CARD_ACTIVATION).threatensMonsters()
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                        && c.data.monster().isXyz() && bujin(c) && ctx.state().monstersOnField().size() > 1))
                .resolve(ctx -> {
                    CardInstance xyz = ctx.target(0);
                    if (!ctx.isStillValidTarget(xyz)) return;
                    ctx.banish(xyz);
                    if (xyz.zone() != ZoneType.BANISHED) return;
                    int me = ctx.controller();
                    for (CardInstance m : ctx.state().monstersOnField()) ctx.returnToHand(m);
                    int last = ctx.state().turnNumber() + (ctx.state().turnPlayer() == me ? 2 : 3);
                    ctx.setCardCounter(xyz, returnKey(ctx), last);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.NO_SUMMONS, (x, c) -> false, last);
                    ctx.preventAllDamageTo(0, last);
                    ctx.preventAllDamageTo(1, last);
                    ctx.atEndPhaseTrigger(last, "return", "return_none");
                }).build(),
                on("return", TRIGGER).when((ctx, e) -> false).specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && bujin(c)))
                        .resolve(ctx -> bringBack(ctx, ctx.target(0))).build(),
                on("return_none", TRIGGER).when((ctx, e) -> false).specialSummons()
                        .resolve(ctx -> bringBack(ctx, null)).build());

        // Bujingi Sinyou
        add(r, 56574543L, on("grave_sinyou", QUICK).hardOncePerTurn().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().battleStep() == BattleStep.DAMAGE
                        && ctx.damageNotYetCalculated() && sinyouPair(ctx) != null)
                .cost(Cost.banishing(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    CardInstance[] pair = sinyouPair(ctx);
                    if (pair == null) return;
                    ctx.modifyStatsUntil(pair[0], ctx.effectiveAtk(pair[1]), 0, EffectContext.Until.END_OF_DAMAGE_STEP);
                    ctx.halveBattleDamage(ctx.opponent());
                }).build());
    }

    private static String returnKey(EffectContext ctx) { return "bujincident_" + ctx.source().uid; }

    private static void bringBack(EffectContext ctx, CardInstance material) {
        var found = me(ctx).banished().stream().filter(c -> ctx.cardCounter(c, returnKey(ctx)) == ctx.state().turnNumber()).toList();
        if (found.isEmpty() || !room(ctx)) return;
        CardInstance xyz = found.getFirst();
        if (!ctx.specialSummon(xyz, ctx.controller(), ctx.choosePosition(xyz))) return;
        if (material != null && ctx.isStillValidTarget(material) && material.zone() == ZoneType.GRAVEYARD) ctx.attachMaterial(material, xyz);
    }

    private static boolean banishedLow(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp() && c.data.isMonster() && ctx.levelAtMost(c, 4);
    }

    /** {mon Bujin Bête-Guerrier, monstre adverse} qui se combattent, ou null. */
    private static CardInstance[] sinyouPair(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        if (a == null || d == null) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : d, foe = mine == a ? d : a;
        if (mine.controller() != ctx.controller() || foe.controller() == ctx.controller() || !up(mine) || !up(foe)
                || !bujin(mine) || ctx.race(mine) != MonsterRace.BEAST_WARRIOR) return null;
        return new CardInstance[]{mine, foe};
    }

    private static void gladiators(CardScriptRegistry r) {
        // Gladiator Beast Augustus
        add(r, 7573135L, GlasScriptsB.battledNote(),
                GlasScriptsB.onGladSummon("call").optional().specialSummons()
                        .condition(ctx -> room(ctx) && !handGladiators(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = handGladiators(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (!ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                            ctx.setCardCounter(c, "by_gladiator", 1);
                            int body = c.incarnation();
                            ctx.atEndPhase(end -> {
                                if (c.zone() == ZoneType.MONSTER_ZONE && c.incarnation() == body) end.shuffleIntoDeckOf(c, c.owner);
                            });
                        }).build(),
                GlasScriptsB.swap("Gladiator Beast Augustus"));

        // Gladiator Beast Nerokius — Fusion contact : mêmes marqueurs qu'Essedarii.
        add(r, 29357956L,
                on("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 3
                        && mats.stream().allMatch(c -> monsterNamed(c, "Gladiator Beast"))).build(),
                rule("to_deck", RestrictionKind.CONTACT_MATERIALS_TO_DECK, (ctx, c) -> false),
                rule("only_extra", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                rule("unbroken", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source()),
                rule("silence", RestrictionKind.CANNOT_BE_ACTIVATED, (ctx, c) -> c.controller() == ctx.opponent()
                        && ctx.state().phase() == Phase.BATTLE && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source())),
                GlasScriptsB.battledNote(),
                on("swap", TRIGGER).optional().specialSummons()
                        .when(PrioScriptsC::endOfBattlePhaseFought)
                        .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream()
                                .filter(c -> monsterNamed(c, "Gladiator Beast") && ctx.canBeSpecialSummoned(c)).count() >= 2
                                && ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count()
                                + (ctx.source().sequence() < 5 ? 1 : 0) >= 2)      // Zone Monstre Extra : ne libère pas de zone
                        .cost(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner)))
                        .resolve(ctx -> {
                            if (ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() >= 2)
                                GlasScriptsB.callFromDeck(ctx, "Gladiator Beast Nerokius", 2);
                        }).build());
    }

    private static List<CardInstance> handGladiators(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> monsterNamed(c, "Gladiator Beast") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void knights(CardScriptRegistry r) {
        // Noble Knight Brothers
        add(r, 57690191L,
                rule("three_only", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source() && !threeKnights(ctx)),
                on("muster", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().usesNormalSummon())
                        .condition(ctx -> room(ctx) && !knightsInHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = knightsInHand(ctx);
                            int free = (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
                            int max = Math.min(2, Math.min(free, found.size()));
                            if (max > 0) {
                                var chosen = ctx.select("ygocraft.select.special_summon", found, 1, max);
                                var positions = chosen.stream().map(ctx::choosePosition).toList();
                                for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                            }
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (x, c) -> !noble(c));
                        }).build(),
                on("polish", IGNITION).oncePerTurn().drawsCards()
                        .condition(ctx -> up(ctx.source()) && !me(ctx).deck().isEmpty())
                        .target(Targeting.exactly(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && (noble(c) || nobleArms(c))))
                        .resolve(ctx -> {
                            var targets = List.of(ctx.target(0), ctx.target(1), ctx.target(2));
                            if (!targets.stream().allMatch(ctx::isStillValidTarget)) return;
                            targets.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                            if (targets.stream().allMatch(c -> c.zone() == ZoneType.DECK || c.zone() == ZoneType.EXTRA_DECK)) {
                                ctx.shuffleDeck(ctx.controller());
                                ctx.then();
                                ctx.draw(ctx.controller(), 1);
                            }
                        }).build());

        // Noble Knight Eachtar — clés « grave_ » : bouton depuis le Cimetière ; « # » partage la limite « une fois par tour ».
        add(r, 93085839L,
                eachtar("grave_eachtar#hand", ZoneType.HAND).fromHand().build(),
                eachtar("grave_eachtar#grave", ZoneType.GRAVEYARD).build(),
                rule("banner", RestrictionKind.MATERIAL_PROTECTS_SUMMON, (ctx, c) -> noble(c)
                        && (c.data.monster().isXyz() || c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO)));

        // Noble Knights of the Round Table — chaque effet : 1 fois par tour, à votre End Phase.
        add(r, 55742055L,
                on("activate", CARD_ACTIVATION).build(),
                table("t_send", 3, ctx -> !ctx.state().player(ctx.controller()).deck().stream().filter(PrioScriptsC::noble).toList().isEmpty())
                        .resolve(ctx -> {
                            var found = me(ctx).deck().stream().filter(PrioScriptsC::noble).toList();
                            if (!found.isEmpty()) ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                table("t_call", 6, ctx -> room(ctx) && !knightsInHand(ctx).isEmpty()).specialSummons()
                        .resolve(ctx -> {
                            var found = knightsInHand(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (!ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m)) || me(ctx).freeSpellTrapZone() < 0) return;
                            var arms = me(ctx).hand().stream().filter(c -> c.data.isSpell() && c.data.spellType() == SpellType.EQUIP
                                    && nobleArms(c) && ctx.canEquipTo(c, m)).toList();
                            if (arms.isEmpty()) return;
                            var chosen = ctx.select("ygocraft.select.equip_noble_arms", arms, 0, 1);
                            if (chosen.isEmpty()) return;
                            ctx.then();
                            ctx.equipWithoutActivating(chosen.getFirst(), m);
                        }).build(),
                table("t_recover", 9, ctx -> true)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && noble(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }).build(),
                table("t_draw", 12, ctx -> !me(ctx).deck().isEmpty()).drawsCards()
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build());

        // Avalon
        add(r, 82140600L, on("activate", CARD_ACTIVATION).threatensMonsters().destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.state().allCards().stream().anyMatch(c -> c != ctx.source() && c.zone().isOnField()))
                .target(Targeting.exactly(5, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && noble(c))
                        .withSetRule((ctx, chosen) -> chosen.stream().anyMatch(c -> c.data.name().contains("Artorigus"))
                                && chosen.stream().anyMatch(c -> c.data.name().contains("Laundsallyn"))))
                .resolve(ctx -> {
                    boolean gone = false;
                    for (int i = 0; i < 5; i++) {
                        CardInstance t = ctx.target(i);
                        if (ctx.isStillValidTarget(t)) { ctx.banish(t); gone |= t.zone() == ZoneType.BANISHED; }
                    }
                    if (!gone) return;
                    ctx.then();
                    ctx.destroyAll(ctx.state().allCards().stream().filter(c -> c != ctx.source() && c.zone().isOnField()).toList());
                }).build());
    }

    private static boolean threeKnights(EffectContext ctx) {
        var mine = me(ctx).monsters();
        return mine.size() == 3 && mine.stream().allMatch(c -> c.isFaceUp() && noble(c));
    }

    private static List<CardInstance> knightsInHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && noble(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static EffectDefinition.Builder eachtar(String key, ZoneType from) {
        return on(key, IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == from && room(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                        && ctx.canBanishFromGraveyard() && knightsInGrave(ctx).size() >= 2)
                .cost(Cost.choose("ygocraft.select.banish", PrioScriptsC::knightsInGrave, 2,
                        (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() == from && room(ctx)) ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me));
                });
    }

    private static List<CardInstance> knightsInGrave(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c != ctx.source() && c.data.isMonster() && noble(c)).toList();
    }

    /** Noms différents de « Noble Knight » : votre Cimetière et/ou vos cartes face recto. */
    private static int names(EffectContext ctx) {
        PlayerState p = me(ctx);
        return (int) Stream.of(p.graveyard().stream(), p.monsters().stream().filter(CardInstance::isFaceUp),
                        p.spellTraps().stream().filter(CardInstance::isFaceUp), Stream.ofNullable(p.fieldZone()).filter(CardInstance::isFaceUp))
                .flatMap(s -> s).filter(PrioScriptsC::noble).map(c -> c.data.name()).distinct().count();
    }

    private static EffectDefinition.Builder table(String key, int needed, java.util.function.Predicate<EffectContext> possible) {
        return on(key, IGNITION).oncePerTurn().ignitionDuring(Phase.END)
                .condition(ctx -> up(ctx.source()) && names(ctx) >= needed && possible.test(ctx));
    }

    private static void others(CardScriptRegistry r) {
        // Shogi Knight
        add(r, 41493640L,
                on("peek", TRIGGER).optional().destroysTargets()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().usesNormalSummon())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.controller() == ctx.opponent()
                                && !c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || t.isFaceUp()) return;
                            ctx.reveal(t);
                            if (t.data.isTrap() && ctx.destroy(t) && up(ctx.source())) ctx.setCardCounter(ctx.source(), "shogi_kill", 1);
                        }).build(),
                on("reinforce", TRIGGER).optional().specialSummons().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.ChainResolved && ctx.cardCounter(ctx.source(), "shogi_kill") == 1)
                        .condition(ctx -> room(ctx) && !earthThree(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = earthThree(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                on("forget", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded) ctx.setCardCounter(ctx.source(), "shogi_kill", 0);
                }).build());

        // Heliosphere Dragon
        add(r, 51043053L,
                rule("glare", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.controller() == ctx.opponent()
                        && me(ctx).monsters().size() == 1 && ctx.state().player(ctx.opponent()).hand().size() <= 4),
                on("rise", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !(ctx.levelAtMost(ctx.source(), 8) && !ctx.levelAtMost(ctx.source(), 7))
                                && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.DRAGON
                                && ctx.levelAtMost(c, 8) && !ctx.levelAtMost(c, 7)))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.setLevelThisTurn(ctx.source(), 8); }).build());

        // Beautunaful Princess
        add(r, 6625096L, on("bloom", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && up(ctx.source()))
                .condition(ctx -> !fish(ctx).isEmpty())
                .cost(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.banish(ctx.source())))
                .resolve(ctx -> {
                    var found = fish(ctx);
                    if (!found.isEmpty() && room(ctx)) {
                        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    }
                    ctx.shuffleDeck(ctx.controller());
                }).build());

        // Forbidden Scripture — activée dans la Damage Step, avant le calcul des dommages.
        add(r, 54773234L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().battleStep() == BattleStep.DAMAGE && ctx.damageNotYetCalculated()
                        && ctx.attacker() != null && ctx.attackTarget() != null)
                .resolve(ctx -> ctx.negateFieldAndUseOriginalStatsThisBattle()).build());

        // Hundred-Footed Horror
        add(r, 36029076L,
                rule("lone", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> me(ctx).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()),
                com.ygocraft.cards.rds.RdsScriptsE.originalStatsSetBySummon("weakened",
                        ctx -> ctx.cardCounter(ctx.source(), com.ygocraft.engine.DuelEngine.NO_TRIBUTE_KEY) > 0, ctx -> 1300, null));
    }

    private static List<CardInstance> earthThree(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && c.data.monster().level() == 3
                && c.data.monster().attribute() == com.ygocraft.engine.card.Attribute.EARTH && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> fish(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.FISH
                && ctx.levelAtMost(c, 4) && !Filters.hasName(c, "Beautunaful Princess") && ctx.canBeSpecialSummoned(c)).toList();
    }
}
