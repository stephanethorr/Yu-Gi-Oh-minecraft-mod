package com.ygocraft.cards.drev;

import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.card.MonsterRace;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Duelist Revolution, lot A : les « Naturia » et les « Mist Valley ». */
final class DrevScriptsA {
    private DrevScriptsA() {}

    private static final String NATURIA = "Naturia", MIST = "Mist Valley";

    static void register(CardScriptRegistry r) {
        monsters(r);
        negators(r);
        mistValley(r);
        spellsAndTraps(r);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean naturia(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, NATURIA); }

    private static boolean ownNaturia(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && c.controller() == ctx.controller() && naturia(c);
    }

    private static List<CardInstance> ownNaturias(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> ownNaturia(ctx, c)).toList();
    }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static List<CardInstance> spellTraps(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE).toList();
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) { return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid; }

    private static boolean opponentNormalSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean opponentSpecialSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type().isSpecial();
    }

    private static List<CardInstance> deckNaturias(EffectContext ctx, int maxLevel) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> naturia(c) && ctx.level(c) <= maxLevel && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void summonFromDeck(EffectContext ctx, int maxLevel, boolean attackOnly) {
        List<CardInstance> found = deckNaturias(ctx, maxLevel);
        if (!room(ctx) || found.isEmpty()) return;
        CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        ctx.specialSummon(pick, ctx.controller(), attackOnly ? BattlePosition.FACE_UP_ATTACK : ctx.choosePosition(pick));
        ctx.shuffleDeck(ctx.controller());
    }

    /** « Special Summon this card from your hand » (depuis une chaîne). */
    private static void summonSelf(EffectContext ctx) {
        CardInstance self = ctx.source();
        if (self.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(self))
            ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
    }

    private static boolean canSummonSelf(EffectContext ctx) {
        return ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source());
    }

    private static void monsters(CardScriptRegistry r) {
        // Naturia Mosquito
        add(r, 17285476L,
                rule("mosquito_hide", RestrictionKind.CANNOT_BE_ATTACKED,
                        (ctx, c) -> c == ctx.source() && ownNaturias(ctx).stream().anyMatch(o -> o != c)),
                rule("mosquito_bite", RestrictionKind.REFLECT_BATTLE_DAMAGE, (ctx, c) -> c != ctx.source() && ownNaturia(ctx, c)));

        // Naturia Beans
        add(r, 44789585L,
                rule("bean_tough", RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, (ctx, c) -> c == ctx.source()),
                on("bean_shot", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && ctx.source().isFaceUp())
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)));

        // Naturia Bamboo Shoot
        add(r, 20174189L,
                rule("bamboo_lock", RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> c.controller() == ctx.opponent()
                        && (c.data.isSpell() || c.data.isTrap()) && ctx.wasTributeSummoned(ctx.source())
                        && ctx.tributesOf(ctx.source()).stream().anyMatch(DrevScriptsA::naturia)));

        // Naturia Pineapple
        add(r, 7304544L,
                rule("pineapple_plant", RestrictionKind.TREATED_AS_PLANT, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()),
                on("pineapple_return", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(DrevScriptsA::pineappleReady)
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && pineappleReady(ctx))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Naturia Beetle — l'échange se fait à chaque activation de carte Magie, sans chaîne.
        add(r, 27762803L,
                on("beetle_swap", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.ChainLinkAdded a) || !ctx.isSpellCardActivation(a) || !monsterUp(ctx.source())) return;
                    int atk = ctx.originalAtk(ctx.source()), def = ctx.originalDef(ctx.source());
                    ctx.setOriginalAtk(ctx.source(), def, null);
                    ctx.setOriginalDef(ctx.source(), atk);
                }));

        // Naturia Rock
        add(r, 54161401L,
                on("rock_rise", QUICK).fromHand().specialSummons()
                        .condition(ctx -> canSummonSelf(ctx) && !ctx.state().player(ctx.controller()).deck().isEmpty()
                                && trapCardActivation(ctx.respondingTo()))
                        .cost(Cost.of(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty(),
                                ctx -> ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1)))
                        .resolve(DrevScriptsA::summonSelf));

        // Naturia Guardian
        add(r, 80555116L,
                on("guard_boost", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> opponentNormalSummoned(ctx, e) && monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 300, 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Naturia Antjaw
        add(r, 99150062L,
                on("antjaw_call", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> opponentSpecialSummoned(ctx, e) && monsterUp(ctx.source()))
                        .condition(ctx -> room(ctx) && !deckNaturias(ctx, 3).isEmpty())
                        .resolve(ctx -> summonFromDeck(ctx, 3, false)));

        // Naturia Spiderfang
        add(r, 25654671L,
                rule("spider_wait", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source()
                        && ctx.activationsThisTurn().stream().noneMatch(a -> a.player() == ctx.opponent())));

        // Naturia Rosewhip
        add(r, 61049315L,
                rule("whip_limit", RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> c.controller() == ctx.opponent()
                        && (c.data.isSpell() || c.data.isTrap())
                        && ctx.activationsThisTurn().stream().anyMatch(a -> a.card() && a.player() == ctx.opponent())));

        // Naturia Cosmobeet
        add(r, 98437424L,
                on("cosmo_rise", TRIGGER).optional().fromHand().specialSummons()
                        .when((ctx, e) -> opponentNormalSummoned(ctx, e) || e instanceof DuelEvent.MonsterSet m && m.player() == ctx.opponent())
                        .condition(DrevScriptsA::canSummonSelf)
                        .resolve(DrevScriptsA::summonSelf));

        // Naturia Dragonfly
        add(r, 70083723L,
                rule("fly_wall", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                    if (c != ctx.source()) return false;
                    CardInstance other = ctx.attacker() == c ? ctx.attackTarget() : ctx.attackTarget() == c ? ctx.attacker() : null;
                    return other != null && ctx.effectiveAtk(other) >= 2000;
                }),
                on("fly_boost", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 200 * (int) ctx.state().player(ctx.controller()).graveyard().stream().filter(DrevScriptsA::naturia).count(),
                        ctx -> 0));

        // Naturia Cliff
        add(r, 33866130L,
                on("cliff_call", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> room(ctx) && !deckNaturias(ctx, 4).isEmpty())
                        .resolve(ctx -> summonFromDeck(ctx, 4, true)));

        // Naturia Tulip
        add(r, 70261145L,
                on("tulip_cheer", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.ChainLinkAdded a) || a.player() != ctx.opponent() || !monsterUp(ctx.source())
                            || !ctx.isSpellCardActivation(a) && !ctx.isTrapCardActivation(a)) return;
                    ownNaturias(ctx).forEach(c -> ctx.modifyStatsUntil(c, 500, 0, EffectContext.Until.END_OF_TURN));
                }));

        // Naturia Horneedle
        add(r, 84905691L,
                on("needle", TRIGGER).optional().allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> opponentSpecialSummoned(ctx, e) && monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute",
                                ctx -> ownNaturias(ctx).stream().filter(c -> c != ctx.source() && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .resolve(ctx -> {
                            List<CardInstance> summoned = ctx.triggerEvents().stream()
                                    .filter(e -> opponentSpecialSummoned(ctx, e))
                                    .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                                    .filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE).toList();
                            if (summoned.isEmpty()) return;
                            ctx.destroy(summoned.size() == 1 ? summoned.getFirst()
                                    : ctx.select("ygocraft.select.destroy", summoned, 1, 1).getFirst());
                        }));

        // Naturia Fruitfly
        add(r, 11390349L,
                on("fruit_wilt", CONTINUOUS).scalingAura((ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent(),
                        ctx -> -300 * ownNaturias(ctx).size(), ctx -> -300 * ownNaturias(ctx).size()),
                on("fruit_steal", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()
                                && ctx.effectiveDef(c) == 0 && ctx.controlCanChange()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.effectiveDef(t) == 0)
                                ctx.takeControl(t, EffectContext.Until.END_OF_TURN);
                        }));

        // Naturia Hydrangea — procédure d'Invocation depuis la main, sans chaîne.
        add(r, 47795344L,
                on("hydrangea_bloom", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && ctx.activationsThisTurn().stream().anyMatch(a -> {
                            CardInstance c = ctx.state().card(a.uid());
                            return !a.card() && a.player() == ctx.controller() && c != null && naturia(c);
                        })));

        // Mist Valley Baby Roc
        add(r, 14983497L,
                on("roc_return", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.HAND
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }));
    }

    private static boolean pineappleReady(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return room(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                && spellTraps(ctx).stream().noneMatch(c -> c.controller() == ctx.controller())
                && me.monsters().stream().noneMatch(c -> c.isFaceUp() && Filters.hasName(c, "Naturia Pineapple"))
                && me.graveyard().stream().filter(c -> c.data.isMonster())
                        .allMatch(c -> ctx.race(c) == MonsterRace.PLANT || ctx.race(c) == MonsterRace.BEAST);
    }

    private static boolean trapCardActivation(ChainLink l) {
        return l != null && l.effect().type() == CARD_ACTIVATION && l.source().data.isTrap();
    }

    private static boolean spellCardActivation(ChainLink l) {
        return l != null && l.effect().type() == CARD_ACTIVATION && l.source().data.isSpell();
    }

    /** « Negate the activation, and if you do, destroy it » par un monstre face recto, à la résolution aussi. */
    private static EffectDefinition.Builder negate(String key, java.util.function.Predicate<EffectContext> when) {
        return on(key, QUICK).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null && when.test(ctx));
    }

    private static List<CardInstance> otherNaturiaTributes(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c != ctx.source() && naturia(c) && ctx.canBeTributed(c)).toList();
    }

    private static Cost tributeSelfAndNaturia() {
        return Cost.choose("ygocraft.select.tribute",
                ctx -> ctx.canBeTributed(ctx.source()) ? otherNaturiaTributes(ctx) : List.of(), 1, (ctx, chosen) -> {
                    ctx.tribute(ctx.source());
                    chosen.forEach(ctx::tribute);
                });
    }

    private static void negators(CardScriptRegistry r) {
        // Naturia Vein
        add(r, 16940215L,
                negate("vein_block", ctx -> ctx.respondingTo().controller() == ctx.opponent()
                        && (spellCardActivation(ctx.respondingTo()) || trapCardActivation(ctx.respondingTo())))
                        .cost(tributeSelfAndNaturia())
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));

        // Naturia Sunflower
        // shortcut: le monstre doit encore être sur le Terrain (pas un monstre Sacrifié par son propre coût : le lieu d'activation n'est pas retenu).
        add(r, 7478431L,
                negate("sunflower_block", ctx -> {
                    ChainLink l = ctx.respondingTo();
                    return l.controller() == ctx.opponent() && l.effect().type() != CARD_ACTIVATION && l.source().data.isMonster()
                            && l.source().zone() == ZoneType.MONSTER_ZONE && ctx.isEffectMonster(l.source());
                }).threatensMonsters()
                        .cost(tributeSelfAndNaturia())
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));

        // Naturia Beast
        add(r, 33198837L,
                negate("beast_block", ctx -> spellCardActivation(ctx.respondingTo()))
                        .cost(Cost.of(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 2,
                                ctx -> ctx.sendTopOfDeckToGraveyard(ctx.controller(), 2)))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.negateActivation(ctx.respondingTo()); }));

        // Naturia Barkion
        add(r, 2956282L,
                negate("barkion_block", ctx -> trapCardActivation(ctx.respondingTo()))
                        .cost(Cost.choose("ygocraft.select.banish",
                                ctx -> ctx.canBanishFromGraveyard() ? ctx.state().player(ctx.controller()).graveyard() : List.of(), 2,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.negateActivation(ctx.respondingTo()); }));
    }

    private static boolean mist(CardInstance c) { return Filters.isArchetype(c, MIST); }

    private static void mistValley(CardScriptRegistry r) {
        // Mist Valley Executor
        add(r, 41978142L,
                on("executor_sweep", TRIGGER)
                        .when((ctx, e) -> summonedSelf(ctx, e) && e instanceof DuelEvent.Summoned s
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .resolve(ctx -> spellTraps(ctx).stream().filter(CardInstance::isFaceUp).toList().forEach(ctx::returnToHand)));

        // Mist Valley Falcon
        add(r, 82199284L,
                on("falcon_toll", CONTINUOUS).attackCost(
                        ctx -> ctx.state().allCards().stream()
                                .filter(c -> c.zone().isOnField() && c.controller() == ctx.controller() && c != ctx.source()).toList(),
                        ctx -> ctx.returnToHand(ctx.target(0)), "ygocraft.select.return_card_cost"));

        // Mist Valley Apex Avian
        // shortcut: la cible doit être face recto (un filtre de cible ne lit pas l'identité d'une carte face verso).
        add(r, 29587993L,
                on("apex", QUICK).allowedInDamageStep().destroysSpellTraps(ctx -> true).threatensMonsters()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null
                                && ctx.state().chain().links().stream().noneMatch(l -> l.source() == ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.controller() && mist(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            ChainLink link = ctx.respondingTo();
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.returnToHand(t);
                            if (!t.zone().isOnField()) ctx.negateActivation(link);
                        }));

        // Mist Valley Thunder Lord
        add(r, 89310929L,
                on("thunder", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.damageNotYetCalculated())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.returnToHand(t);
                            if (!t.zone().isOnField() && monsterUp(ctx.source()))
                                ctx.modifyStatsUntil(ctx.source(), 500, 0, EffectContext.Until.END_OF_TURN);
                        }));
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Naturia Forest
        add(r, 37322745L,
                on("activate", CARD_ACTIVATION),
                on("forest_search", TRIGGER).optional().allowedInDamageStep()
                        .when(DrevScriptsA::negatedByMe)
                        .condition(ctx -> !forestPool(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = forestPool(ctx);
                            if (found.isEmpty()) return;
                            CardInstance pick = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(pick);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Landoise's Luminous Moss
        add(r, 74717840L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> !ownNaturias(ctx).isEmpty())
                        .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                                (c2, c) -> c.controller() == c2.opponent() && c2.isEffectMonster(c))));

        // Miracle's Wake
        add(r, 21636650L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(DrevScriptsA::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD
                                && ctx.myMonstersDestroyedByBattleThisTurn().contains(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
    }

    private static List<CardInstance> forestPool(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> naturia(c) && ctx.level(c) <= 3).toList();
    }

    /** « If you negate the activation of a card your opponent controls » : l'annuleur est le maillon qui finit juste après. */
    private static boolean negatedByMe(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.ActivationNegated n)) return false;
        CardInstance negated = ctx.state().card(n.uid());
        if (negated == null || negated.owner == ctx.controller()) return false;
        List<DuelEvent> events = ctx.recentEvents();
        for (int i = events.indexOf(e) + 1; i < events.size(); i++)
            if (events.get(i) instanceof DuelEvent.ChainLinkResolved res && res.number() != n.chainLink()) {
                CardInstance by = ctx.state().card(res.uid());
                return by != null && by.owner == ctx.controller();
            }
        return false;
    }
}
