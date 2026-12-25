package com.ygocraft.cards.orcs;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** Order of Chaos et produits spéciaux, lot G. */
final class OrcsScriptsG {
    private OrcsScriptsG() {}

    private static final String COUNTER = "shown_counter";

    static void register(CardScriptRegistry r) {
        orderOfChaos(r);
        products(r);
    }

    private static void orderOfChaos(CardScriptRegistry r) {
        // Shocktopus : s'équipe au monstre qui l'a détruit (retenu à la déclaration d'attaque)
        r.register(SimpleScript.of(2584136L,
                on("track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    int foe = a.attackerUid() == ctx.source().uid ? a.targetUid() : a.targetUid() == ctx.source().uid ? a.attackerUid() : 0;
                    ctx.setCardCounter(ctx.source(), "shock_foe", Math.max(foe, 0));
                }).build(),
                on("ink", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> shockTarget(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = shockTarget(ctx);
                            if (foe != null && ctx.source().zone() == ZoneType.GRAVEYARD) ctx.equipSelfTo(foe);
                        }).build(),
                rule("atk_zero", RestrictionKind.ATK_BECOMES_ZERO, (ctx, c) -> equippedBy(ctx, c)),
                rule("stuck", RestrictionKind.CANNOT_CHANGE_POSITION, (ctx, c) -> equippedBy(ctx, c))));

        // The Huge Revolution is Over (Contre-Piège)
        r.register(SimpleScript.of(99188141L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> {
                    ChainLink link = ctx.respondingTo();
                    return link != null && (link.effect().type() == EffectType.CARD_ACTIVATION && !link.source().data.isMonster()
                            || link.source().data.isMonster()) && com.ygocraft.cards.special.SpecialScripts10D.wouldDestroy(ctx, link, -1) >= 2;
                })
                .resolve(ctx -> {
                    ChainLink link = ctx.respondingTo();
                    if (link == null || !ctx.negateActivationOnly(link)) return;
                    ctx.banish(link.source());
                }).build()));

        // Degen-Force
        r.register(SimpleScript.of(37421075L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .cost(Cost.tributing(Cost.choose("ygocraft.select.tribute", ctx -> dinosaurs(ctx), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute))))
                .condition(ctx -> !dinosaurs(ctx).isEmpty() && reptiles(ctx).size() >= 2)
                .resolve(ctx -> {
                    List<CardInstance> options = reptiles(ctx);
                    if (options.size() < 2 || ctx.freeMonsterZoneCodes().size() < 2) return;
                    List<CardInstance> picked = ctx.select("ygocraft.select.special_summon", options, 2, 2);
                    List<BattlePosition> positions = picked.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < picked.size(); i++) ctx.specialSummon(picked.get(i), ctx.controller(), positions.get(i));
                }).build()));

        // Xyz Reborn
        r.register(SimpleScript.of(26708437L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().isXyz() && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    BattlePosition pos = ctx.choosePosition(t);
                    if (!ctx.specialSummon(t, ctx.controller(), pos)) return;
                    CardInstance xyz = ctx.state().card(t.uid);
                    if (xyz != null) ctx.attachMaterial(ctx.source(), xyz);
                }).build()));

        // Dark Mambele
        r.register(SimpleScript.of(41722932L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.DARK)).count() >= 3)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c != ctx.source()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.banish(t);
                }).build()));

        // Royal Prison
        r.register(SimpleScript.of(26586849L, on("activate", EffectType.CARD_ACTIVATION).build(),
                rule("prison", RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                        (ctx, c) -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && c.zone() == ZoneType.GRAVEYARD)));
    }

    private static void products(CardScriptRegistry r) {
        // Chaos Zone
        r.register(SimpleScript.of(94243005L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("count", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardMoved m) || m.to() != ZoneType.BANISHED || !faceUpField(ctx.source())) return;
                    CardInstance c = ctx.state().card(m.uid());
                    if (c != null && c.data.isMonster())
                        ctx.setCardCounter(ctx.source(), COUNTER, ctx.cardCounter(ctx.source(), COUNTER) + 1);
                }).build(),
                on("release", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> faceUpField(ctx.source()) && me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.data.isMonster()
                                && c.data.monster().hasLevel() && c.data.monster().level() >= 4
                                && c.data.monster().level() <= chaosCounters(ctx) && ctx.canBeSpecialSummoned(c)))
                        .cost(Cost.of(ctx -> chaosCounters(ctx) >= 4, ctx -> removeCounters(ctx, ctx.target(0).data.monster().level())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build(),
                on("legacy", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid && s.byPlayer() == ctx.opponent()
                                && s.from().isOnField() && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !chaosSearch(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> options = chaosSearch(ctx);
                            if (options.isEmpty()) return;
                            ctx.selectRevealed("ygocraft.select.add_to_hand", options, 1, 1).forEach(ctx::returnToHand);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Endless Decay
        r.register(SimpleScript.of(7845138L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> me(ctx).lifePoints() <= 2000).build(),
                on("decay", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != com.ygocraft.engine.summon.SummonType.FLIP && up(ctx.source()))
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.setFinalAtk(ctx.source(), ctx.state().player(ctx.opponent()).lifePoints() / 2);
                        }).build()));

        // Barbaroid, the Ultimate Battle Machine
        r.register(SimpleScript.of(54702678L,
                rule("second", RestrictionKind.SECOND_ATTACK, Filters.self()),
                rule("no_direct", RestrictionKind.CANNOT_ATTACK_DIRECTLY, Filters.self()),
                on("track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), "barbaroid_foe", Math.max(a.targetUid(), 0));
                }).build(),
                on("negate", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && up(ctx.source()) && barbaroidFoe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = barbaroidFoe(ctx);
                            ctx.setCardCounter(ctx.source(), "barbaroid_foe", 0);
                            if (foe != null) ctx.negateEffectsAnywhere(foe);
                        }).build(),
                on("burn", EffectType.TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> destroysOpponentByBattle(ctx, e))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build(),
                rule("negate_victims", RestrictionKind.NEGATE_BATTLE_VICTIMS,
                        (ctx, c) -> c == ctx.source() && ctx.attacker() == ctx.source())));

        // Masked HERO Acid
        r.register(SimpleScript.of(29095552L, onlyProperly(),
                on("acid", EffectType.TRIGGER)
                        .destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .resolve(ctx -> {
                            List<CardInstance> backrow = List.copyOf(ctx.state().player(ctx.opponent()).spellTraps());
                            int destroyed = 0;
                            for (CardInstance c : backrow) if (ctx.destroy(c)) destroyed++;
                            if (destroyed == 0) return;
                            for (CardInstance m : List.copyOf(ctx.state().player(ctx.opponent()).monsters()))
                                if (m.isFaceUp()) ctx.modifyStats(m, -300, 0);
                        }).build()));

        // Masked HERO Dian
        r.register(SimpleScript.of(62624486L, onlyProperly(),
                on("dian", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> destroysOpponentByBattle(ctx, e)
                                && ctx.state().card(((DuelEvent.CardDestroyed) e).uid()) != null
                                && ctx.state().card(((DuelEvent.CardDestroyed) e).uid()).zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !deckHeroes(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> options = deckHeroes(ctx);
                            if (options.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Ma'at
        CardFilter lightDragon = (ctx, c) -> mine(ctx, c) && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.race(c) == MonsterRace.DRAGON;
        CardFilter lightFairy = (ctx, c) -> mine(ctx, c) && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.race(c) == MonsterRace.FAIRY;
        r.register(SimpleScript.of(18631392L, onlyProperly(),
                on("procedure", EffectType.CONTINUOUS).sendingEachProcedure(lightDragon, lightFairy).build(),
                on("weigh", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && me(ctx).deck().size() >= 3 && !ctx.allCardNames().isEmpty())
                        .resolve(ctx -> {
                            var names = ctx.allCardNames();
                            List<String> options = names.stream().map(c -> "card:" + c.id()).toList();
                            List<Long> declared = new java.util.ArrayList<>();
                            for (int i = 0; i < 3; i++)
                                declared.add(names.get(ctx.chooseOption(ctx.controller(), "ygocraft.select.declare_name", options)).id());
                            List<CardInstance> top = ctx.excavate(ctx.controller(), 3);
                            int added = 0;
                            for (CardInstance c : top) {
                                if (declared.stream().anyMatch(id -> names.stream().anyMatch(n -> n.id() == id && Filters.hasName(c, n.name())))) {
                                    ctx.returnToHand(c);
                                    added++;
                                } else ctx.sendToGraveyard(c);
                            }
                            if (!up(ctx.source())) return;
                            ctx.setFinalAtk(ctx.source(), added * 1000);
                            ctx.setFinalDef(ctx.source(), added * 1000);
                        }).build()));

        // Void Ogre Dragon
        r.register(SimpleScript.of(81020646L, on("void", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                .destroysSpellTraps(ctx -> true)
                .condition(ctx -> {
                    ChainLink link = ctx.respondingTo();
                    return up(ctx.source()) && link != null && link.controller() == ctx.opponent() && me(ctx).hand().isEmpty()
                            && link.effect().type() == EffectType.CARD_ACTIVATION
                            && (link.source().data.isSpell() || link.source().data.isTrap());
                })
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }).build()));

        // Fallen Angel of Roses
        r.register(SimpleScript.of(49674183L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1 && mine(ctx, mats.getFirst())
                        && mats.getFirst().isFaceUp() && ctx.race(mats.getFirst()) == MonsterRace.PLANT
                        && !Filters.hasName(mats.getFirst(), "Fallen Angel of Roses")).build(),
                rule("returns", RestrictionKind.PROCEDURE_RETURNS_TO_HAND, Filters.self()),
                on("fleeting", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == com.ygocraft.engine.summon.SummonType.SPECIAL
                            && ctx.summonedByOwnProcedure(ctx.source())) ctx.banishWhenItLeaves(ctx.source());
                }).build()));

        // Beastly Mirror Ritual → Fiend's Mirror
        r.register(com.ygocraft.cards.mrl.MrlScripts.ritualSpell(81933259L, 31890399L));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter affected) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, affected).build();
    }

    private static EffectDefinition onlyProperly() { return rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean faceUpField(CardInstance c) { return c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller(); }

    private static boolean equippedBy(EffectContext ctx, CardInstance c) {
        return ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && ctx.equippedMonster(ctx.source()) == c;
    }

    private static CardInstance shockTarget(EffectContext ctx) {
        int uid = ctx.previousCardCounter(ctx.source(), "shock_foe");
        CardInstance foe = uid > 0 ? ctx.state().card(uid) : null;
        return foe != null && up(foe) && foe.controller() == ctx.opponent() ? foe : null;
    }

    private static CardInstance barbaroidFoe(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "barbaroid_foe");
        CardInstance foe = uid > 0 ? ctx.state().card(uid) : null;
        return foe != null && (foe.zone() == ZoneType.MONSTER_ZONE || foe.zone() == ZoneType.GRAVEYARD) ? foe : null;
    }

    private static boolean destroysOpponentByBattle(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source()) && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                .anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent());
    }

    private static List<CardInstance> dinosaurs(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> ctx.race(c) == MonsterRace.DINOSAUR && ctx.level(c) >= 4 && ctx.canBeTributed(c)).toList();
    }

    private static List<CardInstance> reptiles(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                .filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.REPTILE && ctx.levelAtMost(c, 3)
                        && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static int chaosCounters(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.controller() == ctx.controller() && faceUpField(c))
                .mapToInt(c -> ctx.cardCounter(c, COUNTER)).sum();
    }

    private static void removeCounters(EffectContext ctx, int n) {
        for (CardInstance c : ctx.state().allCards().stream().filter(c -> c.controller() == ctx.controller() && faceUpField(c)).toList()) {
            int taken = Math.min(n, ctx.cardCounter(c, COUNTER));
            ctx.setCardCounter(c, COUNTER, ctx.cardCounter(c, COUNTER) - taken);
            n -= taken;
        }
    }

    private static List<CardInstance> chaosSearch(EffectContext ctx) {
        int counters = ctx.previousCardCounter(ctx.source(), COUNTER);
        return me(ctx).deck().stream().filter(c -> c.data.isMonster()
                && (ctx.hasAttribute(c, Attribute.LIGHT) || ctx.hasAttribute(c, Attribute.DARK)) && ctx.levelAtMost(c, counters)).toList();
    }

    private static List<CardInstance> deckHeroes(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "HERO") && ctx.levelAtMost(c, 4)
                && ctx.canBeSpecialSummoned(c)).toList();
    }
}
