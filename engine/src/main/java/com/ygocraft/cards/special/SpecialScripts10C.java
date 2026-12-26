package com.ygocraft.cards.special;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

import static com.ygocraft.engine.effect.EffectType.*;

/** Produits spéciaux et booster Duel Terminal de janvier à mai 2010, lot C. */
public final class SpecialScripts10C {
    private SpecialScripts10C() {}

    // ------------------------------------------------------------------ aides du lot (aussi pour abpf/tshd)

    public static EffectDefinition.Builder on(String key, EffectType type) {
        return EffectDefinition.builder(key, type);
    }

    public static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    public static PlayerState me(EffectContext ctx) {
        return ctx.state().player(ctx.controller());
    }

    public static boolean monsterUp(CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp();
    }

    public static List<CardInstance> deck(EffectContext ctx, CardFilter f) {
        return me(ctx).deck().stream().filter(c -> f.test(ctx, c)).toList();
    }

    /** « add 1 … from your Deck to your hand » (choix, puis mélange). */
    public static void search(EffectContext ctx, CardFilter f) {
        List<CardInstance> found = deck(ctx, f);
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    /** « When this card is destroyed by battle and sent to the GY: … » (« you can » : {@code optional()} + {@code canMissTiming()}). */
    public static EffectDefinition.Builder destroyedByBattle(String key) {
        return on(key, TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid);
    }

    /** … : you can add 1 card ({@code f}) from your Deck to your hand. */
    public static EffectDefinition.Builder battleSearch(CardFilter f) {
        return destroyedByBattle("search").optional().canMissTiming()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !deck(ctx, f).isEmpty())
                .resolve(ctx -> search(ctx, f));
    }

    public static List<CardInstance> summonable(EffectContext ctx, List<CardInstance> from, CardFilter f) {
        return from.stream().filter(c -> c.data.isMonster() && f.test(ctx, c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    public static void summonOne(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    /** « Special Summon 1 … from your Deck » (mélange ensuite). */
    public static void summonFromDeck(EffectContext ctx, CardFilter f) {
        summonOne(ctx, summonable(ctx, me(ctx).deck(), f));
        ctx.shuffleDeck(ctx.controller());
    }

    public static boolean canSummonFromDeck(EffectContext ctx, CardFilter f) {
        return me(ctx).freeMonsterZone() >= 0 && !summonable(ctx, me(ctx).deck(), f).isEmpty();
    }

    public static boolean summonedSelf(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && Arrays.asList(types).contains(s.type());
    }

    public static boolean normalSummonedSelf(EffectContext ctx, DuelEvent e) {
        return summonedSelf(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE);
    }

    /** Ce monstre face recto vient de détruire au combat un monstre adverse, envoyé au Cimetière. */
    public static boolean killed(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && monsterUp(ctx.source())
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent() && c.zone() == ZoneType.GRAVEYARD);
    }

    private static int lastVictimAtk(EffectContext ctx) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> ctx.controllerWhenItLeftTheField(c) == ctx.opponent())
                .reduce((x, y) -> y).map(c -> Math.max(0, ctx.originalAtk(c))).orElse(0);
    }

    /** Le monstre que la source affronte maintenant, sinon null. */
    public static CardInstance battling(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        CardInstance foe = a == ctx.source() ? t : t == ctx.source() ? a : null;
        return foe != null && monsterUp(foe) && monsterUp(ctx.source()) ? foe : null;
    }

    private static boolean lightFoe(EffectContext ctx) {
        CardInstance foe = battling(ctx);
        return foe != null && ctx.hasAttribute(foe, Attribute.LIGHT);
    }

    private static boolean at(DuelEvent e, DamageStepTiming t) {
        return e instanceof DuelEvent.PhaseChanged p && p.timing() == t;
    }

    private static boolean archetype(CardInstance c, String name) {
        return c.data.isMonster() && Filters.isArchetype(c, name);
    }

    // ------------------------------------------------------------------ cartes

    static void register(CardScriptRegistry r) {
        genex(r);
        flamvells(r);
        sabers(r);
        allies(r);
        others(r);
    }

    private static void genex(CardScriptRegistry r) {
        CardFilter genex = (ctx, c) -> archetype(c, "Genex");
        CardFilter controller = (ctx, c) -> Filters.hasName(c, "Genex Controller");
        CardFilter water = (ctx, c) -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER);

        // Genex Undine
        add(r, 4904812L, on("search", TRIGGER).optional().canMissTiming()
                .when(SpecialScripts10C::normalSummonedSelf)
                .condition(ctx -> !deck(ctx, water).isEmpty() && !deck(ctx, controller).isEmpty())
                .cost(Cost.choose("ygocraft.select.send_cost", ctx -> deck(ctx, water), 1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .resolve(ctx -> search(ctx, controller)));

        // Genex Power Planner
        CardFilter level3 = (ctx, c) -> genex.test(ctx, c) && c.data.monster().level() == 3 && !c.isNormalMonster();
        add(r, 30399511L, on("search", TRIGGER).optional()
                .when(SpecialScripts10C::normalSummonedSelf)
                .condition(ctx -> !deck(ctx, level3).isEmpty())
                .resolve(ctx -> search(ctx, level3)));

        // Genex Searcher
        r.register(com.ygocraft.cards.mrl.MrlScripts.recruiter(67483216L, genex));

        // Genex Worker
        add(r, 93882364L, on("worker", IGNITION).specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && !summonable(ctx, me(ctx).hand(), genex).isEmpty())
                .cost(Cost.tributeSelf())
                .resolve(ctx -> summonOne(ctx, summonable(ctx, me(ctx).hand(), genex))));

        // Hydro Genex
        add(r, 47421985L, on("heal", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> killed(ctx, e))
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(lastVictimAtk(ctx))))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), ctx.costValue())));
    }

    private static void flamvells(CardScriptRegistry r) {
        // Flamvell Poun
        add(r, 28332833L, battleSearch((ctx, c) -> c.data.isMonster() && c.data.monster().def() == 200));

        // Flamvell Archer
        add(r, 54326448L, on("boost", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.PYRO).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && archetype(c, "Flamvell"))
                        .forEach(c -> ctx.modifyStatsUntil(c, 800, 0, EffectContext.Until.END_OF_TURN))));

        // Flamvell Fiend
        add(r, 91711547L, on("burn", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid
                        && b.player() == ctx.opponent() && b.amount() > 0)
                .resolve(ctx -> {
                    int pyro = (int) me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PYRO).count();
                    if (pyro > 0) ctx.inflictDamage(ctx.opponent(), 200 * pyro);
                }));
    }

    private static void sabers(CardScriptRegistry r) {
        CardFilter lowSaber = (ctx, c) -> archetype(c, "X-Saber") && c.data.monster().levelAtMost(4);

        // X-Saber Palomuro
        add(r, 96099959L, on("revive", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == ctx.source().uid) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return ctx.source().zone() == ZoneType.GRAVEYARD && c != null && c.zone() == ZoneType.GRAVEYARD
                            && archetype(c, "Saber") && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                })
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.payLp(500))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }));

        // X-Saber Pashuul
        add(r, 23093604L,
                on("shield", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                on("pain", TRIGGER).inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.opponent() && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE)
                        .condition(ctx -> ctx.source().position() == BattlePosition.FACE_UP_DEFENSE)
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE)
                                ctx.inflictDamage(ctx.controller(), 1000);
                        }));

        // X-Saber Wayne
        CardFilter warrior = (ctx, c) -> ctx.race(c) == MonsterRace.WARRIOR && c.data.monster().hasLevel() && c.data.monster().levelAtMost(4);
        add(r, 83810690L, on("call", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !summonable(ctx, me(ctx).hand(), warrior).isEmpty())
                .resolve(ctx -> summonOne(ctx, summonable(ctx, me(ctx).hand(), warrior))));

        // XX-Saber Boggart Knight — « seulement pour une Synchro X-Saber » : MaterialRules (d'après le texte)
        add(r, 5998840L, on("call", TRIGGER).optional().canMissTiming().specialSummons()
                .when(SpecialScripts10C::normalSummonedSelf)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !summonable(ctx, me(ctx).hand(), lowSaber).isEmpty())
                .resolve(ctx -> summonOne(ctx, summonable(ctx, me(ctx).hand(), lowSaber))));
    }

    private static void allies(CardScriptRegistry r) {
        // Ally Salvo — la nature LUMIÈRE de l'adversaire est retenue avant le calcul (les compteurs passent dans l'ancienne vie)
        add(r, 59482302L,
                on("watch", CONTINUOUS).onEvent((ctx, e) -> {
                    if (at(e, DamageStepTiming.BEFORE_CALCULATION) && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source()))
                        ctx.setCardCounter(ctx.source(), "light_foe", lightFoe(ctx) ? 1 : 0);
                }),
                destroyedByBattle("salvo").threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.previousCardCounter(ctx.source(), "light_foe") == 1)
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Ally of Justice Thousand Arms
        add(r, 85876417L,
                on("sweep", CONTINUOUS).restriction(RestrictionKind.ATTACKS_ALL_LIGHT_MONSTERS, Filters.self()),
                on("wreck", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> at(e, DamageStepTiming.BEFORE_CALCULATION) && battling(ctx) != null && !lightFoe(ctx))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.destroy(ctx.source()); }));

        // Ally of Justice Unknown Crusher — l'adversaire LUMIÈRE est retenu avant le calcul, banni même s'il est déjà au Cimetière
        add(r, 22371016L,
                on("watch", CONTINUOUS).onEvent((ctx, e) -> {
                    if (at(e, DamageStepTiming.BEFORE_CALCULATION) && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source()))
                        ctx.setCardCounter(ctx.source(), "crush", lightFoe(ctx) ? battling(ctx).uid + 1 : 0);
                }),
                on("crush", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> at(e, DamageStepTiming.AFTER_CALCULATION) && crushed(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = crushed(ctx);
                            ctx.setCardCounter(ctx.source(), "crush", 0);
                            if (foe != null) ctx.banish(foe);
                        }));

        // Ally of Justice Light Gazer
        add(r, 19204398L, on("gaze", CONTINUOUS).scalingAura(Filters.self(), ctx -> 200 * (int) ctx.state().player(ctx.opponent()).graveyard()
                .stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)).count(), ctx -> 0));
    }

    private static CardInstance crushed(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "crush");
        if (uid == 0 && ctx.source().zone() == ZoneType.GRAVEYARD) uid = ctx.previousCardCounter(ctx.source(), "crush");
        CardInstance foe = uid == 0 ? null : ctx.state().card(uid - 1);
        return foe != null && (foe.zone() == ZoneType.MONSTER_ZONE || foe.zone() == ZoneType.GRAVEYARD) ? foe : null;
    }

    private static void others(CardScriptRegistry r) {
        // Samurai Sword Baron
        add(r, 14344682L, on("goad", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                        && c.position().isDefense()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.position().isDefense()) ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                }));

        // Stygian Security — « Special Summon », sans « you can » : obligatoire
        CardFilter imp = (ctx, c) -> ctx.race(c) == MonsterRace.FIEND && c.data.monster().level() == 1;
        add(r, 50732780L, destroyedByBattle("guard").specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && canSummonFromDeck(ctx, imp))
                .resolve(ctx -> summonFromDeck(ctx, imp)));

        // Stygian Sergeants
        add(r, 86137485L, on("rage", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> killed(ctx, e))
                .resolve(ctx -> {
                    if (!monsterUp(ctx.source())) return;
                    ctx.modifyStatsUntil(ctx.source(), 800, 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                    ctx.allowAttackAgain(ctx.source());
                }));
    }
}
