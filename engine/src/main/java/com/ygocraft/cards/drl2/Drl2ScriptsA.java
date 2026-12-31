package com.ygocraft.cards.drl2;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Dragons of Legend 2, lot A. */
final class Drl2ScriptsA {
    private Drl2ScriptsA() {}

    private static final String FANG = "The Fang of Critias";
    private static final String CLAW = "The Claw of Hermos";
    private static final java.util.regex.Pattern USING_A = java.util.regex.Pattern.compile("using an? ([A-Za-z -]+?) monster");
    private static final List<String> KNIGHTS = List.of("Legendary Knight Timaeus", "Legendary Knight Critias", "Legendary Knight Hermos");

    static void register(CardScriptRegistry r) {
        knights(r);
        critiasFusions(r);
        hermosFusions(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial() && up(ctx.source());
    }

    /** « Cannot be Normal Summoned/Set. Must be Special Summoned with "X". » */
    private static EffectDefinition[] onlyWith(String card) {
        return new EffectDefinition[]{on("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> Filters.hasName(by, card))};
    }

    private static void script(CardScriptRegistry r, long id, EffectDefinition[] base, EffectDefinition... more) {
        var all = new ArrayList<>(List.of(base));
        all.addAll(List.of(more));
        r.register(new SimpleScript(id, all));
    }

    // ------------------------------------------------------------------ Legendary Knights

    private static void knights(CardScriptRegistry r) {
        // « When this card is Special Summoned: You can target 1 face-up Spell/Trap on the field; banish that target. »
        EffectDefinition banish = on("banish", EffectType.TRIGGER).optional().allowedInDamageStep()
                .when(Drl2ScriptsA::summonedSelf)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp()
                        && (c.zone() != ZoneType.MONSTER_ZONE || c.data.isTrap())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.banish(t);
                }).build();

        // Legendary Knight Critias
        script(r, 85800949L, onlyWith("Legend of Heart"), banish,
                on("set_trap", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> targetedForAttack(ctx, e) && up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                                && c.data.isTrap() && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.setFromHand(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.ACTIVATES_THE_TURN_SET, (x, c) -> c.uid == uid && c.incarnation() == life);
                        }).build());

        // Legendary Knight Hermos
        script(r, 84565800L, onlyWith("Legend of Heart"), banish,
                on("replaceable_copy", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> targetedForAttack(ctx, e) && up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                                && c.data.isMonster() && ctx.isEffectMonster(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(ctx.source())) return;
                            // « until the End Phase of your next turn »
                            int last = ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 2 : 1);
                            ctx.replaceWithEffectsOf(ctx.source(), t, last);
                        }).build());

        // Timaeus the Knight of Destiny
        r.register(SimpleScript.of(53315891L,
                on("procedure", EffectType.CONTINUOUS).procedure(new EffectParts.SummonProcedure(Drl2ScriptsA::threeKnights,
                        false, 0, null, false, false, List.of(), false, true, false)).build(),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> false),
                rule("untouched", RestrictionKind.UNAFFECTED_BY_ALL_OTHER_CARDS_IF, (ctx, c) -> true),
                on("match", EffectType.QUICK).allowedInDamageStep()
                        .condition(ctx -> calculating(ctx) && battling(ctx) && ctx.cardCounter(ctx.source(), "match") != battle(ctx)
                                && highest(ctx) >= 0 && (ctx.effectiveAtk(ctx.source()) != highest(ctx) || ctx.effectiveDef(ctx.source()) != highest(ctx)))
                        .cost(new EffectParts.Cost() {
                            public boolean canPay(EffectContext ctx) { return true; }
                            public void pay(EffectContext ctx) { ctx.setCardCounter(ctx.source(), "match", battle(ctx)); }
                        })
                        .resolve(ctx -> {
                            int atk = highest(ctx);
                            if (atk <= 0 || !up(ctx.source())) return;
                            ctx.setFinalAtk(ctx.source(), atk);
                            ctx.setFinalDef(ctx.source(), atk);
                        }).build(),
                on("knights", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                        .condition(ctx -> freeZones(ctx) >= 3 && allKnights(ctx).size() >= 3)
                        .resolve(ctx -> {
                            var found = allKnights(ctx);
                            if (freeZones(ctx) < 3 || found.size() < 3) return;
                            var picked = ctx.select("ygocraft.select.special_summon", found, 3, 3);
                            var positions = picked.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < picked.size(); i++)
                                ctx.specialSummonIgnoringConditions(picked.get(i), ctx.controller(), positions.get(i));
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));
    }

    private static boolean targetedForAttack(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid
                || e instanceof DuelEvent.AttackRedirected x && x.targetUid() == ctx.source().uid;
    }

    private static boolean threeKnights(EffectContext ctx, List<CardInstance> mats) {
        if (mats.size() != 3) return false;
        // une carte par nom (Hermos renommé compte sous son nouveau nom)
        for (var a : mats) for (var b : mats) for (var c : mats)
            if (a != b && b != c && a != c && Filters.hasName(a, KNIGHTS.get(0)) && Filters.hasName(b, KNIGHTS.get(1)) && Filters.hasName(c, KNIGHTS.get(2)))
                return true;
        return false;
    }

    private static boolean calculating(EffectContext ctx) {
        return ctx.state().battleStep() == BattleStep.DAMAGE && ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION;
    }

    private static boolean battling(EffectContext ctx) { return ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source(); }

    private static int battle(EffectContext ctx) {
        return ctx.attacker() == null ? 0 : ctx.state().turnNumber() * 100000 + ctx.attacker().uid * 10 + ctx.attacker().attacksThisTurn();
    }

    private static int highest(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).mapToInt(ctx::effectiveAtk).max().orElse(-1);
    }

    private static int freeZones(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return (int) java.util.stream.IntStream.range(0, 5).filter(p::monsterZoneUsable).count();
    }

    private static List<CardInstance> allKnights(EffectContext ctx) {
        return own(ctx, true, c -> c.data.isMonster() && c.data.name().startsWith("Legendary Knight"));
    }

    private static List<CardInstance> own(EffectContext ctx, boolean withDeck, Predicate<CardInstance> p) {
        var me = ctx.state().player(ctx.controller());
        var all = new ArrayList<>(me.hand());
        all.addAll(me.graveyard());
        if (withDeck) all.addAll(me.deck());
        return all.stream().filter(p).toList();
    }

    // ------------------------------------------------------------------ The Fang of Critias

    private static void critiasFusions(CardScriptRegistry r) {
        // The Fang of Critias
        r.register(SimpleScript.of(11082056L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !traps(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = traps(ctx);
                    if (found.isEmpty()) return;
                    CardInstance trap = ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
                    if (trap.zone().isOnField() && !trap.isFaceUp()) ctx.reveal(trap);
                    var fusions = fangFusions(ctx, trap);
                    ctx.sendToGraveyard(trap);
                    if (trap.zone() != ZoneType.GRAVEYARD) return;
                    summonFusion(ctx, fusions);
                }).build()));

        // Doom Virus Dragon
        script(r, 22804644L, onlyWith(FANG), on("virus", EffectType.TRIGGER).threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .when(Drl2ScriptsA::summonedSelf)
                .resolve(ctx -> {
                    int foe = ctx.opponent();
                    var hand = List.copyOf(ctx.state().player(foe).hand());
                    var monsters = List.copyOf(ctx.state().player(foe).monsters());
                    hand.forEach(ctx::reveal);
                    monsters.stream().filter(c -> !c.isFaceUp()).forEach(ctx::reveal);
                    var doomed = monsters.stream().filter(c -> ctx.effectiveAtk(c) >= 1500).toList();
                    var fromHand = hand.stream().filter(Drl2ScriptsA::strong).toList();
                    ctx.destroyAll(doomed);
                    fromHand.forEach(ctx::destroyAnywhere);
                    int t = ctx.state().turnNumber();
                    int firstFoeTurn = ctx.state().turnPlayer() == foe ? t + 2 : t + 1;
                    ctx.watchDraws(foe, firstFoeTurn + 4, (c2, drawn) -> {
                        c2.reveal(drawn);
                        if (strong(drawn)) c2.destroyAnywhere(drawn);
                    });
                }).build());

        // Tyrant Burst Dragon
        script(r, 58293343L, onlyWith(FANG),
                rule("all", RestrictionKind.ATTACKS_ALL_MONSTERS, Filters.self()),
                on("equip", EffectType.IGNITION)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c != ctx.source() && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), me = ctx.source();
                            if (!up(me)) return;
                            if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller() || !ctx.equipSelfTo(t)) {
                                ctx.sendToGraveyard(me);
                                return;
                            }
                            ctx.adjustEquipBonus(me, 400, 400);
                        }).build(),
                rule("burst", RestrictionKind.THIRD_ATTACK, Drl2ScriptsA::holds));

        // Mirror Force Dragon
        script(r, 84687358L, onlyWith(FANG),
                on("reflect", EffectType.TRIGGER).optional().destroysTargets().threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                        .destroysSpellTraps(ctx -> !opposing(ctx).isEmpty())
                        .when((ctx, e) -> up(ctx.source()) && (attackOnMine(ctx, e) || targetingMine(ctx, e)))
                        .condition(ctx -> !opposing(ctx).isEmpty())
                        .resolve(ctx -> ctx.destroyAll(opposing(ctx))).build());

        // Tyrant Wing
        r.register(SimpleScript.of(57470761L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> ctx.state().battleStep() != BattleStep.DAMAGE || ctx.state().damageTiming() != null
                                && ctx.state().damageTiming().ordinal() <= DamageStepTiming.BEFORE_CALCULATION.ordinal())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && ctx.race(c) == MonsterRace.DRAGON))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || ctx.race(t) != MonsterRace.DRAGON) return;
                            ctx.equip(ctx.source(), t, 400, 400);
                        }).build(),
                rule("wing", RestrictionKind.TWO_ATTACKS_ON_MONSTERS, Drl2ScriptsA::holds),
                rule("dragon_only", RestrictionKind.SENT_TO_GRAVEYARD_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null || ctx.race(m) == MonsterRace.DRAGON;
                }),
                on("track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m == null || !(e instanceof DuelEvent.AttackDeclared a) || a.attackerUid() != m.uid) return;
                    CardInstance t = a.targetUid() < 0 ? null : ctx.state().card(a.targetUid());
                    if (t != null && t.controller() != m.controller()) ctx.setCardCounter(ctx.source(), "attacked", ctx.state().turnNumber());
                }).build(),
                on("collapse", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.equippedMonster(ctx.source()) != null
                                && ctx.cardCounter(ctx.source(), "attacked") == ctx.state().turnNumber())
                        .resolve(ctx -> ctx.destroy(ctx.source())).build()));
    }

    private static boolean strong(CardInstance c) { return c.data.isMonster() && c.data.monster().atk() >= 1500; }

    private static boolean holds(EffectContext ctx, CardInstance c) { return c == ctx.equippedMonster(ctx.source()); }

    private static List<CardInstance> opposing(EffectContext ctx) {
        var foe = ctx.state().player(ctx.opponent());
        var all = new ArrayList<>(foe.monsters());
        ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE
                && c.controller() == ctx.opponent()).forEach(all::add);
        return all;
    }

    private static boolean mine(EffectContext ctx, int uid) {
        CardInstance c = uid < 0 ? null : ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller();
    }

    private static boolean attackOnMine(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.AttackDeclared a && mine(ctx, a.targetUid())
                || e instanceof DuelEvent.AttackRedirected x && mine(ctx, x.targetUid());
    }

    private static boolean targetingMine(EffectContext ctx, DuelEvent e) {
        var link = ctx.respondingTo();
        return e instanceof DuelEvent.ChainLinkAdded a && a.player() != ctx.controller() && ctx.state().battleStep() != BattleStep.DAMAGE
                && link != null && link.number() == a.number() && link.targetUids().stream().anyMatch(u -> mine(ctx, u));
    }

    /** Pièges de la main et du Terrain qui nomment une Fusion invocable de l'Extra Deck. */
    private static List<CardInstance> traps(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        var all = new ArrayList<>(me.hand());
        ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.controller()).forEach(all::add);
        return all.stream().filter(c -> c.data.isTrap() && c != ctx.source() && ctx.canReachGraveyard(c) && !fangFusions(ctx, c).isEmpty()).toList();
    }

    private static List<CardInstance> fangFusions(EffectContext ctx, CardInstance trap) {
        String name = trap.zone().isOnField() && trap.isFaceUp() ? Filters.nameOf(trap) : trap.data.name();
        String using = "using \"" + name + "\"";
        return extra(ctx, c -> c.data.text().contains("\"" + FANG + "\"") && c.data.text().contains(using) && room(ctx, c, null));
    }

    private static List<CardInstance> extra(EffectContext ctx, Predicate<CardInstance> p) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.data.monster().frame() == MonsterFrame.FUSION && p.test(c)).toList();
    }

    /** Une Zone pour la Fusion, une fois le Matériel parti du Terrain. */
    private static boolean room(EffectContext ctx, CardInstance fusion, CardInstance leaving) {
        return !com.ygocraft.engine.summon.ExtraDeckZones.allowed(ctx.state(), ctx.controller(), fusion.data, fusion.isFaceUp(),
                leaving == null ? java.util.Set.of() : java.util.Set.of(leaving.uid)).isEmpty();
    }

    private static void summonFusion(EffectContext ctx, List<CardInstance> fusions) {
        var ok = fusions.stream().filter(c -> c.zone() == ZoneType.EXTRA_DECK && ctx.canBeSpecialSummonedProperly(c)).toList();
        if (ok.isEmpty()) return;
        CardInstance f = ctx.select("ygocraft.select.special_summon", ok, 1, 1).getFirst();
        ctx.then();
        ctx.specialSummonProperly(f, ctx.controller(), ctx.choosePosition(f));
    }

    // ------------------------------------------------------------------ The Claw of Hermos

    private static void hermosFusions(CardScriptRegistry r) {
        // The Claw of Hermos
        r.register(SimpleScript.of(46232525L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !materials(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = materials(ctx);
                    if (found.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
                    if (m.zone() == ZoneType.MONSTER_ZONE && !m.isFaceUp()) ctx.reveal(m);
                    var fusions = clawFusions(ctx, m);
                    ctx.sendToGraveyard(m);
                    if (m.zone() != ZoneType.GRAVEYARD) return;
                    summonFusion(ctx, fusions);
                }).build()));

        // Time Magic Hammer
        script(r, 10960419L, onlyWith(CLAW), equipOnSummon(),
                on("hammer", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && foeOf(ctx) != null)
                        .condition(ctx -> foeOf(ctx) != null && ctx.canBanish())
                        .resolve(ctx -> {
                            CardInstance t = foeOf(ctx);
                            if (t == null) return;
                            int n = ctx.rollDie();
                            ctx.banishUntilStandbyAfter(t, n);
                        }).build());

        // Rocket Hermos Cannon
        script(r, 46354113L, onlyWith(CLAW), equipOnSummon(),
                rule("twice", RestrictionKind.SECOND_ATTACK, Drl2ScriptsA::holds),
                rule("pierce", RestrictionKind.PIERCING, Drl2ScriptsA::holds));

        // Goddess Bow
        script(r, 83743222L, onlyWith(CLAW), equipOnSummon(),
                rule("bow", RestrictionKind.NEGATES_FIRST_OPPONENT_ACTIVATION_IN_BATTLE, Filters.self()));
    }

    /** L'adversaire qu'affronte le monstre équipé, sinon null. */
    private static CardInstance foeOf(EffectContext ctx) {
        CardInstance m = ctx.equippedMonster(ctx.source()), a = ctx.attacker(), d = ctx.attackTarget();
        if (m == null || a == null || d == null || a != m && d != m) return null;
        CardInstance other = a == m ? d : a;
        return other.zone() == ZoneType.MONSTER_ZONE && other.controller() != m.controller() ? other : null;
    }

    /** « If this card is Special Summoned: Target 1 other face-up monster on the field; equip this card to it. » (obligatoire) */
    private static EffectDefinition equipOnSummon() {
        return on("equip", EffectType.TRIGGER)
                .when(Drl2ScriptsA::summonedSelf)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c != ctx.source()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), me = ctx.source();
                    if (!up(me)) return;
                    if (!ctx.isStillValidTarget(t) || !up(t) || !ctx.equipSelfTo(t)) ctx.sendToGraveyard(me);
                }).build();
    }

    private static List<CardInstance> materials(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        var all = new ArrayList<>(me.hand());
        all.addAll(me.monsters());
        return all.stream().filter(c -> c.data.isMonster() && ctx.canReachGraveyard(c) && !clawFusions(ctx, c).isEmpty()).toList();
    }

    private static List<CardInstance> clawFusions(EffectContext ctx, CardInstance material) {
        MonsterRace race = material.zone() == ZoneType.MONSTER_ZONE && material.isFaceUp() ? ctx.race(material) : material.data.monster().race();
        return extra(ctx, c -> {
            var m = USING_A.matcher(c.data.text());
            return c.data.text().contains("\"" + CLAW + "\"") && m.find() && room(ctx, c, material)
                    && m.group(1).toUpperCase(java.util.Locale.ROOT).replace(' ', '_').replace('-', '_').equals(race.name());
        });
    }
}
