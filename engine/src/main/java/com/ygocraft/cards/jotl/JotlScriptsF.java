package com.ygocraft.cards.jotl;

import com.ygocraft.cards.rds.RdsScriptsE;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Judgment of the Light, lot F. */
final class JotlScriptsF {
    private JotlScriptsF() {}

    private static final String ARCHFIEND = "Archfiend", ROBOT = "Super Defense Robot", ORBITAL = "Orbital 7", HORROR = "Umbral Horror";

    static void register(CardScriptRegistry r) {
        harpies(r);
        monsters(r);
        robots(r);
        umbral(r);
        synchros(r);
        spellsAndTraps(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }
    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) { r.register(new SimpleScript(id, List.of(effects))); }
    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f).build(); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }
    private static boolean fiend(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND; }
    private static boolean robot(CardInstance c) { return c.data.isMonster() && (Filters.isArchetype(c, ROBOT) || Filters.hasName(c, ORBITAL)); }

    private static void special(EffectContext ctx, CardInstance c) {
        if (room(ctx) && ctx.canBeSpecialSummoned(c)) ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    private static void selectAndSummon(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty() || !room(ctx)) return;
        special(ctx, ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst());
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.reveal(c);
        ctx.shuffleDeck(ctx.controller());
    }

    // ------------------------------------------------------------------ Harpies

    private static List<CardInstance> sisterhood(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp()
                && (Filters.hasName(c, "Harpie Lady") || Filters.hasName(c, "Harpie Lady Sisters"))).toList();
    }

    private static List<CardInstance> windHand(EffectContext ctx) {
        return ctx.normalSummonableNow().stream().filter(c -> ctx.hasAttribute(c, Attribute.WIND)).toList();
    }

    private static void harpies(CardScriptRegistry r) {
        // Harpie Lady Phoenix Formation — autant de cibles adverses que possible, au plus le nombre de Harpie Ladies.
        add(r, 86308219L, on("activate", CARD_ACTIVATION).inflictsDamage(DamageThreat.OPPONENT).destroysTargets().threatensMonsters()
                .condition(ctx -> sisterhood(ctx).size() >= 3 && !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                .cost(Cost.of(ctx -> ctx.state().phase() == Phase.MAIN1 && !ctx.specialSummonedFromDeckThisTurn(ctx.controller()), ctx -> {
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                            (x, c) -> c.zone() == ZoneType.DECK || c.zone() == ZoneType.EXTRA_DECK);
                    ctx.noBattlePhaseThisTurn();
                }))
                .target(Targeting.copying(ctx -> Targeting.exactly(
                        Math.max(1, Math.min(sisterhood(ctx).size(), ctx.state().player(ctx.opponent()).monsters().size())),
                        (x, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == x.opponent())))
                .resolve(ctx -> {
                    List<CardInstance> chosen = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    int[] atk = chosen.stream().mapToInt(ctx::originalAtk).toArray();
                    ctx.destroyAll(chosen);
                    int best = 0;
                    for (int i = 0; i < chosen.size(); i++)
                        if (chosen.get(i).zone() != ZoneType.MONSTER_ZONE) best = Math.max(best, atk[i]);
                    if (best > 0) ctx.inflictDamage(ctx.opponent(), best);
                }).build());

        // Harpie Dancer — le nom « Harpie Lady » (Terrain/Cimetière) est lu dans le texte (Filters.nameOf).
        add(r, 68815132L, on("dance", IGNITION).hardOncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.hasAttribute(c, Attribute.WIND)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.returnToHand(t);
                    if (t.zone() != ZoneType.HAND) return;
                    ctx.andThen(next -> {                       // choix faits après le retour en main
                        if (windHand(next).isEmpty() || next.chooseOption(next.controller(), "ygocraft.option.harpie_dancer",
                                List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) return;
                        next.normalSummonNow(c -> next.hasAttribute(c, Attribute.WIND), false);
                    });
                }).build());
    }

    // ------------------------------------------------------------------ monstres

    private static List<CardInstance> fireWarriors(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c != ctx.source() && c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR
                && ctx.hasAttribute(c, Attribute.FIRE) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static CardFilter banishableArchfiend() {
        return (ctx, c) -> (c.zone() == ZoneType.HAND || c.zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard())
                && Filters.isArchetype(c, ARCHFIEND);
    }

    private static void monsters(CardScriptRegistry r) {
        // Blue Flame Swordsman
        add(r, 50903514L,
                on("pass", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.BATTLE && ctx.damageNotYetCalculated()
                                && ctx.effectiveAtk(ctx.source()) >= 600)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c != ctx.source() && c.controller() == ctx.controller()
                                && ctx.race(c) == MonsterRace.WARRIOR))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), self = ctx.source();
                            if (!up(self) || !ctx.isStillValidTarget(t) || !t.isFaceUp() || ctx.effectiveAtk(self) < 600) return;
                            ctx.modifyStats(self, -600, 0);
                            ctx.modifyStats(t, 600, 0);
                        }).build(),
                on("legacy", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance self = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && d.uid() == self.uid && self.zone() == ZoneType.GRAVEYARD
                                    && ctx.controllerWhenItLeftTheField(self) == self.owner && ctx.destroyedBy(self) != self.owner
                                    && ctx.destroyedOnFieldThisTurn(self);
                        })
                        .condition(ctx -> room(ctx) && ctx.canBanishFromGraveyard())
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> fireWarriors(ctx).contains(c)).chosenAfterCost())
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) special(ctx, ctx.target(0)); }).build());

        // Archfiend Emperor, the First Lord of Horror — sans Sacrifice : ATK/DEF d'origine réduites de moitié, détruit à la End Phase.
        add(r, 28423537L,
                rule("swift", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                        (ctx, c) -> c == ctx.source() && c.zone() == ZoneType.HAND),
                RdsScriptsE.originalStatsSetBySummon("halved", ctx -> ctx.cardCounter(ctx.source(), DuelEngine.NO_TRIBUTE_KEY) > 0,
                        ctx -> ctx.source().data.monster().atk() / 2, ctx -> ctx.source().data.monster().def() / 2),
                on("doom", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                            && ctx.cardCounter(ctx.source(), DuelEngine.NO_TRIBUTE_KEY) > 0)
                        ctx.destroyAtEndPhaseOfTurn(ctx.source(), ctx.state().turnNumber());
                }).build(),
                rule("only_fiends", RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                        (ctx, c) -> c.data.isMonster() && ctx.race(c) != MonsterRace.FIEND),
                on("decree", IGNITION).oncePerTurn().destroysTargets().threatensMonsters().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> ctx.state().allCards().stream().filter(c -> c.owner == ctx.controller()
                                        && banishableArchfiend().test(ctx, c)).toList(), 1,
                                (ctx, l) -> ctx.banish(l.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());

        // Fire King Avatar Yaksha — seul le 2e effet est « une fois par tour » (EDOPro : SetCountLimit sur e2).
        add(r, 66413481L,
                on("leap", TRIGGER).optional().fromHand().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || d.byBattle() || ctx.source().zone() != ZoneType.HAND
                                    || ctx.state().damageTiming() != null) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c != ctx.source() && c.data.isMonster() && Filters.isArchetype(c, "Fire King")
                                    && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                        })
                        .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.HAND) special(ctx, ctx.source()); }).build(),
                on("pyre", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().threatensMonsters().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !handAndField(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> mine = handAndField(ctx);
                            if (mine.isEmpty()) return;
                            ctx.destroyAnywhere(ctx.select("ygocraft.select.destroy_card", mine, 1, 1).getFirst());
                        }).build());

        // Archfiend Heiress
        add(r, 66540884L, on("heir", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD
                        && (e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid
                        || e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid))
                .condition(ctx -> !heirs(ctx).isEmpty())
                .resolve(ctx -> search(ctx, heirs(ctx))).build());

        // Interceptomato
        add(r, 19113101L, on("grave_ward", QUICK)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.opponent()
                        && ctx.canBanishFromGraveyard())
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source())))
                .resolve(ctx -> ctx.preventEffectDamageThisTurn(ctx.controller())).build());

        // Yellow Duston — matériels : MaterialRules (texte). Détruit sur le Terrain : son contrôleur mélange 1 monstre de son Cimetière.
        add(r, 16366810L,
                rule("cling", RestrictionKind.CANNOT_BE_TRIBUTED, (ctx, c) -> c == ctx.source()),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("sweep", TRIGGER).allowedInDamageStep()
                        .when(new TriggerWhen() {
                            @Override public boolean test(EffectContext ctx, DuelEvent e) {
                                return e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                        && ctx.destroyedOnFieldThisTurn(ctx.source());
                            }
                            @Override public int player(EffectContext ctx, DuelEvent e) {
                                return ctx.controllerWhenItLeftTheField(ctx.source());
                            }
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                        }).build());

        // Cheepcheepcheep
        add(r, 27189308L, on("flip", FLIP).optional().specialSummons()
                .condition(ctx -> room(ctx) && !bigTuners(ctx).isEmpty())
                .resolve(ctx -> {
                    selectAndSummon(ctx, bigTuners(ctx));
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    private static List<CardInstance> handAndField(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.HAND && c.owner == ctx.controller()
                || c.zone().isOnField() && c.controller() == ctx.controller()).toList();
    }

    private static List<CardInstance> heirs(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, ARCHFIEND) && !Filters.hasName(c, "Archfiend Heiress")).toList();
    }

    private static List<CardInstance> bigTuners(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.isTuner(c) && ctx.level(c) >= 5
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ Super Defense Robot

    private static List<CardInstance> robotsInHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> robot(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static EffectDefinition scramble() {
        return on("scramble", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .condition(ctx -> room(ctx) && !robotsInHand(ctx).isEmpty())
                .resolve(ctx -> selectAndSummon(ctx, robotsInHand(ctx))).build();
    }

    /** La carte unique ajoutée de mon Cimetière à ma main (null si d'autres cartes l'ont été en même temps). */
    private static CardInstance loneRecovered(EffectContext ctx) {
        List<DuelEvent.CardMoved> moved = new ArrayList<>();
        for (DuelEvent e : ctx.triggerEvents())
            if (e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.GRAVEYARD && m.to() == ZoneType.HAND) {
                CardInstance c = ctx.state().card(m.uid());
                if (c != null && c.owner == ctx.controller()) moved.add(m);
            }
        if (moved.size() != 1) return null;
        CardInstance c = ctx.state().card(moved.getFirst().uid());
        return c.zone() == ZoneType.HAND && robot(c) ? c : null;
    }

    private static void robots(CardScriptRegistry r) {
        // Super Defense Robot Lio
        add(r, 8091563L, scramble(),
                on("redeploy", TRIGGER).optional().canMissTiming().oncePerTurn().specialSummons()
                        .when((ctx, e) -> {
                            if (!up(ctx.source()) || ctx.state().damageTiming() != null
                                    || !(e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.GRAVEYARD && m.to() == ZoneType.HAND))
                                return false;
                            CardInstance c = loneRecovered(ctx);
                            return c != null && c.uid == m.uid();
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c == loneRecovered(ctx) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) special(ctx, ctx.target(0)); }).build());

        // Super Defense Robot Monki
        CardFilter wanted = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && robot(c);
        add(r, 71880877L, scramble(),
                on("salvage", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> ctx.banishableGraveyardMonsters((x, c) -> x.race(c) == MonsterRace.MACHINE).stream()
                                        .filter(c -> me(ctx).graveyard().stream().anyMatch(o -> o != c && wanted.test(ctx, o))).toList(), 1,
                                (ctx, l) -> ctx.banish(l.getFirst())))
                        .target(Targeting.exactly(1, wanted).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.returnToHand(t);
                            ctx.reveal(t);
                        }).build());
    }

    // ------------------------------------------------------------------ Umbral Horror

    private static List<CardInstance> horrors(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, HORROR)
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void umbral(CardScriptRegistry r) {
        // Umbral Horror Will o' the Wisp
        add(r, 70546737L,
                on("glow", TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.data.isMonster() && Filters.isArchetype(c, HORROR)
                                && c.controller() == ctx.controller() && (up(c) || c.zone() == ZoneType.GRAVEYARD)
                                && ctx.level(c) >= 1 && ctx.level(c) != ctx.level(ctx.source())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && (t.zone() == ZoneType.GRAVEYARD || t.isFaceUp())
                                    && ctx.level(t) >= 1)
                                ctx.setCardCounter(ctx.source(), DuelEngine.LEVEL_FIXED_KEY, ctx.level(t));
                        }).build(),
                // position au début de la Damage Step : uid + 1 de l'autre combattant, 0 si la carte n'était pas en Attaque recto
                on("noted", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p) || p.timing() != DamageStepTiming.START) return;
                    CardInstance self = ctx.source(), a = ctx.attacker(), d = ctx.attackTarget();
                    CardInstance foe = a == self ? d : d == self ? a : null;
                    ctx.setCardCounter(self, "wisp_foe",
                            foe != null && self.position() == BattlePosition.FACE_UP_ATTACK ? foe.uid + 1 : 0);
                }).build(),
                on("backfire", TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.previousCardCounter(ctx.source(), "wisp_foe") > 0)
                        .resolve(ctx -> {
                            CardInstance killer = ctx.state().card(ctx.previousCardCounter(ctx.source(), "wisp_foe") - 1);
                            if (killer != null && killer.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(killer);
                        }).build());

        // Umbral Horror Unform
        add(r, 33551032L,
                on("noted", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START)
                        ctx.setCardCounter(ctx.source(), "unform_attacking",
                                ctx.attacker() == ctx.source() && ctx.attackTarget() != null ? 1 : 0);
                }).build(),
                on("split", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.previousCardCounter(ctx.source(), "unform_attacking") == 1)
                        .condition(ctx -> ctx.freeMonsterZoneCodes().size() >= 2 && horrors(ctx).size() >= 2)
                        .resolve(ctx -> {
                            List<CardInstance> found = horrors(ctx);
                            if (ctx.freeMonsterZoneCodes().size() < 2 || found.size() < 2) return;
                            List<CardInstance> two = ctx.select("ygocraft.select.special_summon", found, 2, 2);
                            List<BattlePosition> positions = two.stream().map(ctx::choosePosition).toList();   // avant toute Invocation
                            for (int i = 0; i < 2; i++) ctx.specialSummon(two.get(i), ctx.controller(), positions.get(i));
                            ctx.shuffleDeck(ctx.controller());
                        }).build());
    }

    // ------------------------------------------------------------------ Synchros

    private static boolean fighting(EffectContext ctx) {
        return ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source();
    }

    private static void synchros(CardScriptRegistry r) {
        // Vulcan the Divine
        CardFilter faceUp = (ctx, c) -> c.zone().isOnField() && c.isFaceUp();
        add(r, 98012938L, on("forge", TRIGGER).hardOncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                .target(Targeting.oneEach(faceUp.and(Filters.controlledByYou()), faceUp.and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    for (CardInstance t : ctx.targets()) {
                        if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) continue;
                        ctx.returnToHand(t);
                        if (t.zone() == ZoneType.HAND) ctx.lockCardName(ctx.controller(), Filters.nameOf(t));
                    }
                }).build());

        // Underworld Fighter Balmung
        add(r, 52639377L, on("valhalla", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> room(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) special(ctx, ctx.target(0)); }).build());

        // Armades, Keeper of Boundaries
        add(r, 88033975L,
                rule("seal_cards", RestrictionKind.CANNOT_BE_ACTIVATED, (ctx, c) -> c.controller() == ctx.opponent() && fighting(ctx)),
                rule("seal_monsters", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                        (ctx, c) -> c.controller() == ctx.opponent() && fighting(ctx)));
    }

    // ------------------------------------------------------------------ Magies / Pièges

    private static List<CardInstance> palaceTargets(EffectContext ctx, CardInstance t) {
        return ctx.state().allCards().stream().filter(c -> c.owner == ctx.controller()
                && (c.zone() == ZoneType.HAND || c.zone() == ZoneType.DECK || c.zone() == ZoneType.GRAVEYARD)
                && c.data.isMonster() && Filters.isArchetype(c, ARCHFIEND) && ctx.level(c) == ctx.level(t)
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> palaceFodder(EffectContext ctx, CardInstance t) {
        return me(ctx).monsters().stream().filter(c -> c != t && c.isFaceUp() && fiend(ctx, c)).toList();
    }

    private static List<CardInstance> monstersInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster()).toList();
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Archfiend Palabyrinth
        add(r, 63883999L,
                on("activate", CARD_ACTIVATION).build(),
                on("aura", CONTINUOUS).aura(new StatAura(
                        Filters.faceUpMonster().and(Filters.controlledByYou()).and(Filters.race(MonsterRace.FIEND)), 500, 0)).build(),
                on("shift", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.source().isFaceUp())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                                && Filters.isArchetype(c, ARCHFIEND) && ctx.level(c) >= 1
                                && !palaceFodder(ctx, c).isEmpty() && !palaceTargets(ctx, c).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            List<CardInstance> fodder = palaceFodder(ctx, t);
                            if (fodder.isEmpty()) return;
                            CardInstance out = ctx.select("ygocraft.select.banish_field", fodder, 1, 1).getFirst();
                            ctx.banish(out);
                            if (out.zone() != ZoneType.BANISHED && !out.isToken()) return;
                            ctx.andThen(next -> {
                                List<CardInstance> found = palaceTargets(next, t);
                                if (found.isEmpty() || !room(next)) return;
                                CardInstance c = next.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                                boolean fromDeck = c.zone() == ZoneType.DECK;
                                special(next, c);
                                if (fromDeck) next.shuffleDeck(next.controller());
                            });
                        }).build());

        // Single Purchase
        add(r, 68661341L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !monstersInDeck(ctx).isEmpty())
                .cost(Cost.of(ctx -> {
                    List<CardInstance> rest = me(ctx).hand().stream().filter(c -> c != ctx.source()).toList();
                    return rest.size() >= 3 && ctx.canBanish() && rest.stream().noneMatch(c -> c.data.isMonster());
                }, ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).toList().forEach(ctx::banish)))
                .resolve(ctx -> {
                    List<CardInstance> found = monstersInDeck(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                    String name = c.data.name();
                    ctx.returnToHand(c);
                    ctx.reveal(c);
                    ctx.shuffleDeck(ctx.controller());
                    CardFilter other = (x, m) -> m.data.isMonster() && !Filters.hasName(m, name);
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, other);
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_MATCHING, other);
                }).build());

        // Armageddon Designator
        add(r, 28493337L, on("activate", CARD_ACTIVATION)
                .cost(Cost.choose("ygocraft.select.banish_cost",
                        ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).toList(), 1,
                        (ctx, l) -> {
                            ctx.setCostValue(l.getFirst().uid);
                            ctx.banish(l.getFirst());
                        }))
                .resolve(ctx -> {
                    CardInstance gone = ctx.state().card(ctx.costValue());
                    if (gone == null) return;
                    ctx.lockCardNameForDuel(0, gone.data.name());
                    ctx.lockCardNameForDuel(1, gone.data.name());
                }).build());
    }
}
