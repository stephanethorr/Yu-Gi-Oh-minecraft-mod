package com.ygocraft.cards.gaov;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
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
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Galactic Overlord, lot G. */
final class GaovScriptsG {
    private GaovScriptsG() {}

    private static final String COUNTER = "shown_counter";

    static void register(CardScriptRegistry r) {
        bounzers(r);
        lightrays(r);
        others(r);
        traps(r);
    }

    // ------------------------------------------------------------------ Bounzer

    private static void bounzers(CardScriptRegistry r) {
        // Hammer Bounzer
        r.register(SimpleScript.of(44790889L,
                rule("light", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                        (ctx, c) -> c == ctx.source() && fieldCards(ctx, ctx.opponent()) > 0 && fieldCards(ctx, ctx.controller()) == 0),
                rule("lock", RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> c.controller() == ctx.opponent()
                        && (c.data.isSpell() || c.data.isTrap()) && ctx.attacker() == ctx.source() && ctx.attackTarget() != null
                        && me(ctx).spellTraps().isEmpty())));

        // Blade Bounzer : « once again » une fois par tour, monstres seulement
        r.register(SimpleScript.of(70194827L,
                on("track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "bounzer_attacked", a.attackerUid() == ctx.source().uid ? ctx.state().turnNumber() : 0);
                }).build(),
                on("again", EffectType.TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "bounzer_attacked") == ctx.state().turnNumber() && !foe(ctx).monsters().isEmpty())
                        .cost(com.ygocraft.cards.mfc.MfcScripts.discardOne())
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.allowAttackAgain(ctx.source());
                            ctx.setCardCounter(ctx.source(), "bounzer_no_direct", ctx.state().turnNumber());
                        }).build(),
                rule("no_direct", RestrictionKind.CANNOT_ATTACK_DIRECTLY,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, "bounzer_no_direct") == ctx.state().turnNumber())));

        // Phantom Bounzer
        r.register(SimpleScript.of(17189532L, on("call", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .condition(ctx -> deckBounzers(ctx).size() >= 2)
                .resolve(ctx -> {
                    List<CardInstance> options = deckBounzers(ctx);
                    if (options.size() < 2) return;
                    List<CardInstance> picked = ctx.selectRevealed("ygocraft.select.add_to_hand", options, 2, 2);
                    picked.forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Bounzer Guard
        r.register(SimpleScript.of(48582558L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, "Bounzer")))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int uid = t.uid, incarnation = t.incarnation();
                    com.ygocraft.engine.effect.EffectParts.CardFilter it = (c2, c) -> c.uid == uid && c.incarnation() == incarnation && up(c);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_TARGETED, it);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, it);
                    ctx.restrictThisTurn(RestrictionKind.MUST_BE_ATTACKED, it);
                }).build()));
    }

    // ------------------------------------------------------------------ Lightray, Rocket Arrow

    private static void lightrays(CardScriptRegistry r) {
        // Lightray Sorcerer
        r.register(SimpleScript.of(91349449L, onlyProperly(),
                fromHandOnly(ctx -> me(ctx).banished().stream().filter(c -> c.owner == ctx.controller() && light(ctx, c)).count() >= 3),
                on("purge", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.oneEach(
                                (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && light(ctx, c) && c.isFaceUp(),
                                (ctx, c) -> up(c)))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber())))
                        .resolve(ctx -> {
                            CardInstance back = null, gone = null;
                            for (CardInstance t : ctx.targets()) {
                                if (t.zone() == ZoneType.BANISHED) back = t;
                                else gone = t;
                            }
                            if (back == null || gone == null || !ctx.isStillValidTarget(back)) return;
                            ctx.shuffleIntoDeckOf(back, back.owner);
                            if (ctx.isStillValidTarget(gone) && up(gone)) ctx.banish(gone);
                        }).build()));

        // Lightray Diabolos (« must first be » : ressuscitable une fois Invoqué par sa procédure)
        r.register(SimpleScript.of(30126992L,
                rule("only", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> !c.properlySummoned()),
                fromHandOnly(ctx -> me(ctx).graveyard().stream().filter(c -> light(ctx, c)).map(c -> c.data.name()).distinct().count() >= 5),
                on("seal", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.canBanishFromGraveyard())
                        .cost(Cost.choose("ygocraft.select.banish_graveyard",
                                ctx -> me(ctx).graveyard().stream().filter(c -> light(ctx, c)).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || t.isFaceUp()) return;
                            boolean top = ctx.chooseOption(ctx.controller(), "ygocraft.select.deck_position",
                                    List.of("ygocraft.option.deck_top", "ygocraft.option.deck_bottom")) == 0;
                            ctx.reveal(t);
                            if (top) ctx.sendToDeckTop(t);
                            else ctx.sendToDeckBottom(t);
                        }).build()));

        // Rocket Arrow Express
        r.register(SimpleScript.of(79850798L, onlyProperly(),
                fromHandOnly(ctx -> fieldCards(ctx, ctx.controller()) == 0),
                on("no_battle", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()) ctx.noBattlePhaseThisTurn();
                }).build(),
                rule("no_cards", RestrictionKind.CANNOT_BE_ACTIVATED, (ctx, c) -> up(ctx.source()) && c.controller() == ctx.controller()),
                rule("no_effects", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                        (ctx, c) -> up(ctx.source()) && c != ctx.source() && c.controller() == ctx.controller()),
                rule("no_set", RestrictionKind.CONTROLLER_CANNOT_SET, Filters.self()),
                on("upkeep", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            List<CardInstance> hand = List.copyOf(me(ctx).hand());
                            if (!hand.isEmpty() && ctx.chooseOption(ctx.controller(), "ygocraft.select.rocket_upkeep",
                                    List.of("ygocraft.option.send_hand", "ygocraft.option.koaki_destroy")) == 0) hand.forEach(ctx::sendToGraveyard);
                            else ctx.destroy(ctx.source());
                        }).build()));
    }

    // ------------------------------------------------------------------ autres monstres

    private static void others(CardScriptRegistry r) {
        // Cardcar D
        r.register(SimpleScript.of(45812361L, rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        ctx.setCardCounter(ctx.source(), "cardcar", ctx.state().turnNumber());
                }).build(),
                on("draw", EffectType.IGNITION).drawsCards().ignitionDuring(Phase.MAIN1)
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), "cardcar") == ctx.state().turnNumber()
                                && !ctx.specialSummonedThisTurn(ctx.controller()) && me(ctx).deck().size() >= 2)
                        .cost(Cost.of(ctx -> ctx.canBeTributed(ctx.source()), ctx -> {
                            ctx.tribute(ctx.source());
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (c2, c) -> false);
                        }))
                        .resolve(ctx -> {
                            ctx.draw(ctx.controller(), 2);
                            ctx.then();
                            ctx.endPhaseNow();
                        }).build()));

        // Red-Headed Oni
        r.register(SimpleScript.of(30494314L, on("feed", EffectType.TRIGGER).optional()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || !up(ctx.source())
                            || ctx.arrivedFrom(ctx.source()) != ZoneType.GRAVEYARD) return false;
                    CardInstance by = ctx.specialSummonedByEffectOf(ctx.source());
                    return by != null && by.data.isMonster() && by.data.monster().race() == MonsterRace.ZOMBIE;
                })
                .condition(ctx -> !materials(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.ZOMBIE))
                .resolve(ctx -> {
                    List<CardInstance> units = materials(ctx);
                    if (units.isEmpty()) return;
                    CardInstance unit = ctx.select("ygocraft.select.detach_effect", units, 1, 1).getFirst();
                    ctx.detachMaterial(unit);
                    CardInstance t = ctx.target(0);
                    if (t.zone() != ZoneType.MONSTER_ZONE || !t.isFaceUp()) return;
                    if (t.data.monster().hasLevel()) {
                        int fixed = ctx.cardCounter(t, DuelEngine.LEVEL_FIXED_KEY);
                        ctx.setCardCounter(t, DuelEngine.LEVEL_FIXED_KEY, (fixed > 0 ? fixed : t.data.monster().level()) + 1);
                    }
                    ctx.modifyStats(t, 300, 0);
                }).build()));

        // Gaia Dragon, the Thunder Charger (le Xyz par-dessus un Rang 5/6 est lu par MaterialRules)
        r.register(SimpleScript.of(91949988L, rule("piercing", RestrictionKind.PIERCING, Filters.self())));

        // Hammer Shark
        r.register(SimpleScript.of(17201174L, on("dive", EffectType.IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && ctx.level(ctx.source()) > 1 && me(ctx).freeMonsterZone() >= 0 && !smallWater(ctx).isEmpty())
                .resolve(ctx -> {
                    if (!up(ctx.source()) || ctx.level(ctx.source()) <= 1) return;
                    List<CardInstance> options = smallWater(ctx);
                    CardInstance pick = options.isEmpty() ? null : ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    BattlePosition pos = pick == null ? null : ctx.choosePosition(pick);
                    ctx.lowerLevelOnField(ctx.source(), 1);
                    if (pick != null) ctx.specialSummon(pick, ctx.controller(), pos);
                }).build()));

        // Flame Tiger : « au lieu de la pioche normale »
        r.register(SimpleScript.of(66499018L, on("grave_rise", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.DRAW && ctx.state().turnPlayer() == ctx.controller()
                        && ctx.normalDrawPending() && ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).monsters().isEmpty())
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.of(EffectContext::normalDrawPending, EffectContext::skipNormalDraw))
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.GRAVEYARD || !me(ctx).monsters().isEmpty()) return;
                    if (ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_ATTACK)) ctx.banishWhenItLeaves(ctx.source());
                }).build()));

        // Swallowtail Butterspy
        r.register(SimpleScript.of(79972330L, on("drain", EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.BattleDamage b) || b.player() != ctx.opponent() || b.amount() <= 0 || !up(ctx.source())) return false;
                    CardInstance by = ctx.state().card(b.sourceUid());
                    return by != null && by != ctx.source() && by.controller() == ctx.controller();
                })
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.recentEvents().stream()
                        .filter(e -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.opponent() && b.sourceUid() != ctx.source().uid)
                        .mapToInt(e -> ((DuelEvent.BattleDamage) e).amount()).findFirst().orElse(0))))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.modifyStats(t, -ctx.costValue(), 0);
                }).build()));
    }

    // ------------------------------------------------------------------ Pièges

    private static void traps(CardScriptRegistry r) {
        // Double Payback
        r.register(SimpleScript.of(5914184L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> bigBurn(ctx) > 0)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(bigBurn(ctx))))
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), COUNTER, ctx.costValue() / 1000);
                            ctx.setCardCounter(ctx.source(), "payback_turn",
                                    ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 1 : 2));
                        }).build(),
                on("strike", EffectType.TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && faceUpTrap(ctx.source())
                                && ctx.cardCounter(ctx.source(), "payback_turn") == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            if (!faceUpTrap(ctx.source())) return;
                            int counters = ctx.cardCounter(ctx.source(), COUNTER);
                            if (!ctx.destroy(ctx.source())) return;
                            ctx.then();
                            ctx.inflictDamage(ctx.opponent(), 2000 * counters);
                        }).build()));

        // Gamushara
        r.register(SimpleScript.of(85709845L, on("activate", EffectType.CARD_ACTIVATION).inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> gamushara(ctx) != null)
                .resolve(ctx -> {
                    CardInstance t = gamushara(ctx);
                    CardInstance attacker = ctx.attacker();
                    if (t == null || attacker == null) return;
                    ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                    ctx.whenDestroyedByBattle(attacker, c2 -> {
                        if (attacker.zone() == ZoneType.GRAVEYARD) c2.inflictDamage(c2.opponent(), Math.max(0, attacker.data.monster().atk()));
                    });
                }).build()));

        // Sealing Ceremony of Raiton
        r.register(SimpleScript.of(42425831L, on("activate", EffectType.CARD_ACTIVATION).build(),
                on("seal", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> faceUpTrap(ctx.source()) && ctx.canBanishFromGraveyard())
                        .cost(Cost.choose("ygocraft.select.return_wind", ctx -> me(ctx).monsters().stream()
                                        .filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.WIND) && !extraDeckCard(c)).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToDeckBottom)))
                        .target(Targeting.upTo(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::banish)).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, com.ygocraft.engine.effect.EffectParts.CardFilter affected) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, affected).build();
    }

    private static EffectDefinition onlyProperly() { return rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false); }

    /** « Cannot be Normal Summoned/Set. Must be Special Summoned (from your hand) while … » */
    private static EffectDefinition fromHandOnly(com.ygocraft.engine.effect.EffectParts.Condition when) {
        return on("procedure", EffectType.CONTINUOUS)
                .procedure(new SummonProcedure(new com.ygocraft.engine.effect.EffectParts.NoMaterials(when), false)).build();
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean faceUpTrap(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp(); }

    private static int fieldCards(EffectContext ctx, int p) {
        return (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == p).count();
    }

    private static boolean light(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT); }

    private static boolean extraDeckCard(CardInstance c) {
        MonsterFrame f = c.data.monster().frame();
        return f == MonsterFrame.FUSION || f == MonsterFrame.SYNCHRO || f == MonsterFrame.XYZ;
    }

    private static List<CardInstance> deckBounzers(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, "Bounzer")).toList();
    }

    private static List<CardInstance> materials(EffectContext ctx) {
        List<CardInstance> units = new ArrayList<>();
        ctx.state().monstersOnField().forEach(m -> units.addAll(m.overlayUnits()));
        return units;
    }

    private static List<CardInstance> smallWater(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER) && ctx.levelAtMost(c, 3)
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Dommages d'un effet adverse de 1000 ou plus dans la fenêtre en cours (0 sinon). */
    private static int bigBurn(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents()) {
            if (e instanceof DuelEvent.EffectDamage d && d.player() == ctx.controller() && d.amount() >= 1000) {
                CardInstance by = ctx.state().card(d.sourceUid());
                if (by != null && by.controller() == ctx.opponent()) return d.amount();
            }
        }
        return 0;
    }

    /** Le monstre en Défense que j'ai et qui est visé par l'attaque en cours, sinon null. */
    private static CardInstance gamushara(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return t != null && t.controller() == ctx.controller() && t.position().isDefense() && ctx.attacker() != null ? t : null;
    }
}
