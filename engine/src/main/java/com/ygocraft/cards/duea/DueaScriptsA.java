package com.ygocraft.cards.duea;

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
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/**
 * Duelist Alliance, lot A : les Pendules (et les cartes des decks de démarrage associés). Clés « pend_ » = Effets Pendule
 * (zone Pendule seulement), « pendulum_scale » = activation depuis la main, les autres = Effets de Monstre.
 */
final class DueaScriptsA {
    private DueaScriptsA() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean pendulum(CardInstance c) { return c != null && c.data.isMonster() && c.data.monster().isPendulum(); }

    private static List<CardInstance> scales(EffectContext ctx, int player) { return ctx.state().player(player).pendulumScales(); }

    private static int scaleCount(EffectContext ctx) { return scales(ctx, 0).size() + scales(ctx, 1).size(); }

    /** La carte « Magician » / « Odd-Eyes » de l'autre zone Pendule manque : l'Échelle devient 4. */
    private static EffectDefinition.Builder scaleBecomes4() {
        return on("pend_scale4", EffectType.CONTINUOUS).condition(ctx -> scales(ctx, ctx.controller()).stream()
                .noneMatch(c -> c != ctx.source() && (Filters.isArchetype(c, "Magician") || Filters.isArchetype(c, "Odd-Eyes"))));
    }

    /** « Si un monstre Pendule que vous contrôlez combat » : l'adversaire ne peut activer de carte concernée jusqu'à la fin de la Damage Step. */
    private static EffectDefinition.Builder battleLock(java.util.function.Predicate<CardInstance> locked) {
        return on("pend_lock", EffectType.CONTINUOUS).restriction(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> {
            if (c.controller() == ctx.controller() || !locked.test(c)) return false;
            CardInstance a = ctx.attacker(), t = ctx.attackTarget();
            return pendulum(a) && a.controller() == ctx.controller() || pendulum(t) && t.controller() == ctx.controller();
        });
    }

    static void register(CardScriptRegistry r) {
        // Stargazer Magician
        card(r, 94415058L,
                battleLock(c -> !c.data.isTrap()),       // Magies, et Échelles activées comme Magies
                scaleBecomes4(),
                on("echo", EffectType.TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> returnedAlone(ctx, e) != null && !ctx.freeMonsterZoneCodes().isEmpty()
                                && !sameName(ctx, returnedAlone(ctx, e).data.name()).isEmpty())
                        .resolve(ctx -> {
                            CardInstance back = ctx.triggerEvents().stream().map(ev -> returnedAlone(ctx, ev))
                                    .filter(java.util.Objects::nonNull).findFirst().orElse(null);
                            if (back == null || ctx.freeMonsterZoneCodes().isEmpty()) return;
                            List<CardInstance> pool = sameName(ctx, back.data.name());
                            if (pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Timegazer Magician
        card(r, 20409757L,
                on("pendulum_scale", EffectType.CARD_ACTIVATION).condition(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()),
                battleLock(c -> c.data.isTrap()),
                scaleBecomes4(),
                on("magician_shield", EffectType.CONTINUOUS).restriction(RestrictionKind.PENDULUM_ZONE_SHIELD, Filters.self()));

        // Aether, the Empowering Dragon
        card(r, 56804361L,
                on("bounce", EffectType.TRIGGER).optional().hardOncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.PENDULUM)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.zone().isOnField()) ctx.returnToHand(t);
                        }));

        // Odd-Eyes Dragon
        card(r, 53025096L,
                on("eyes_burn", EffectType.TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> killed(ctx, e, ctx.source()) != null)
                        .resolve(ctx -> {
                            for (DuelEvent ev : ctx.triggerEvents()) {
                                CardInstance v = killed(ctx, ev, ctx.source());
                                if (v != null) {
                                    ctx.inflictDamage(ctx.opponent(), Math.max(0, v.data.monster().atk()) / 2);
                                    return;
                                }
                            }
                        }));

        // Dragon Horn Hunter
        CardFilter normal = (ctx, c) -> monsterUp(c) && c.isNormalMonster();
        card(r, 21970285L,
                on("pend_horns", EffectType.CONTINUOUS).aura(new com.ygocraft.engine.effect.EffectParts.StatAura(normal, 200, 0)),
                on("pend_hide", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES,
                        normal.and((ctx, c) -> c.controller() == ctx.controller())));

        // Flash Knight : monstre Pendule Normal
        card(r, 17390179L);

        // Foucault's Cannon
        CardFilter faceUpSpellTrap = Filters.spellTrapOnField().and((ctx, c) -> c.isFaceUp());
        card(r, 43785278L,
                on("pend_blast", EffectType.TRIGGER).optional().oncePerTurn().destroysTargets()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null && p.timing() == null
                                && ctx.source().turnPlaced() == ctx.state().turnNumber())
                        .target(Targeting.exactly(1, faceUpSpellTrap))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                        }));

        // Odd-Eyes Pendulum Dragon
        CardFilter small = (ctx, c) -> pendulum(c) && c.data.monster().atk() <= 1500;
        card(r, 16178681L,
                on("pend_unanswerable_guard", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION
                                && mayHurt(ctx))
                        .resolve(ctx -> ctx.preventBattleDamage(ctx.controller())),
                on("pend_search", EffectType.TRIGGER).optional().hardOncePerTurn().destroysTargets()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null && p.timing() == null
                                && ctx.state().turnPlayer() == ctx.controller() && !deck(ctx, small).isEmpty())
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.destroy(ctx.source())) return;
                            List<CardInstance> found = deck(ctx, small);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("double", EffectType.CONTINUOUS).restriction(RestrictionKind.DOUBLE_DAMAGE_IN_MONSTER_BATTLES, Filters.self()));

        // Performapal Kaleidoscorp
        card(r, 78835747L,
                on("pend_light", EffectType.CONTINUOUS).scalingAura((ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                        && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.LIGHT), ctx -> 300, ctx -> 0),
                on("kaleido_sting", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.state().phase() == Phase.MAIN1 && ctx.state().turnNumber() > 1)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int inc = t.incarnation();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.ATTACKS_ALL_SPECIAL_SUMMONED,
                                    (c2, c) -> c == t && c.incarnation() == inc, ctx.state().turnNumber());
                        }));

        // Performapal Turn Toad
        card(r, 4239451L,
                on("pend_flip", EffectType.IGNITION).oncePerTurn()
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.isStillValidTarget(t) && t.isFaceUp()) swap(ctx, t);
                        }),
                on("leap", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.state().turnPlayer() == ctx.controller()
                                && ctx.state().phase() == Phase.BATTLE && ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE
                                && ctx.state().chain().isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                                && !c.data.monster().isLink()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            BattlePosition before = t.position();
                            ctx.changePosition(t, before.isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                            if (t.position() != before && t.isFaceUp()) swap(ctx, t);
                        }));

        // Hypnosister
        card(r, 22200403L,
                on("trance", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> scaleCount(ctx) >= 1 ? 800 : 0,
                        ctx -> scaleCount(ctx) >= 1 ? 800 : 0),
                on("hyp_crush", EffectType.TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                                && scaleCount(ctx) >= 2 && pendulumFoe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = pendulumFoe(ctx);
                            if (foe != null) ctx.destroy(foe);
                        }),
                on("lure", EffectType.CONTINUOUS).restriction(RestrictionKind.MUST_BE_ATTACKED,
                        (ctx, c) -> c == ctx.source() && scaleCount(ctx) >= 3),
                on("hyp_draw", EffectType.TRIGGER).allowedInDamageStep().drawsCards()
                        .when((ctx, e) -> scaleCount(ctx) >= 4 && e instanceof DuelEvent.CardDestroyed d
                                && ctx.state().card(d.uid()) != null && ctx.state().card(d.uid()).data.isMonster()
                                && (d.byBattle() ? ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid())
                                : ctx.destroyedByEffectOf(d.uid(), ctx.source())))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Pendulum Back
        CardFilter between = (ctx, c) -> {
            if (c.zone() != ZoneType.GRAVEYARD || c.owner != ctx.controller() || !c.data.isMonster()) return false;
            List<CardInstance> s = scales(ctx, ctx.controller());
            if (s.size() < 2 || c.data.monster().isXyz() || c.data.monster().isLink()) return false;
            int a = ctx.pendulumScale(s.get(0)), b = ctx.pendulumScale(s.get(1)), level = ctx.level(c);
            return level > Math.min(a, b) && level < Math.max(a, b);
        };
        card(r, 76660409L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> scales(ctx, ctx.controller()).size() == 2)
                        .target(Targeting.exactly(2, between))
                        .resolve(ctx -> {
                            for (CardInstance t : List.of(ctx.target(0), ctx.target(1)))
                                if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD) ctx.returnToHand(t);
                        }));

        // Doomstar Magician
        card(r, 58369990L,
                on("eclipse", EffectType.IGNITION).oncePerTurn().destroysTargets().drawsCards()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.discard",
                                ctx -> new ArrayList<>(ctx.state().player(ctx.controller()).hand()), 1,
                                (ctx, one) -> one.forEach(ctx::discard)))
                        .target(Targeting.exactly(1, (ctx, c) -> scales(ctx, c.controller()).contains(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.destroy(t)) ctx.draw(ctx.controller(), 1);
                        }));
    }

    private static void swap(EffectContext ctx, CardInstance t) {
        int atk = ctx.effectiveAtk(t), def = ctx.effectiveDef(t);
        ctx.modifyStatsUntil(t, def - atk, atk - def, EffectContext.Until.END_OF_TURN);
    }

    private static List<CardInstance> deck(EffectContext ctx, CardFilter f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> f.test(ctx, c)).toList();
    }

    /** Monstre de l'adversaire détruit au combat par {@code by} et envoyé au Cimetière. */
    private static CardInstance killed(EffectContext ctx, DuelEvent e, CardInstance by) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return null;
        return ctx.destroyedByBattleThisTurn(by).stream()
                .filter(c -> c.uid == d.uid() && c.owner == ctx.opponent() && c.zone() == ZoneType.GRAVEYARD).findFirst().orElse(null);
    }

    /** Stargazer : exactement 1 autre Pendule à vous (et rien d'autre) revient dans votre main par un effet adverse. */
    private static CardInstance returnedAlone(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.ReturnedByEffect x) || x.controller() != ctx.controller() || x.from() != ZoneType.MONSTER_ZONE
                || x.byPlayer() != ctx.opponent() || x.uid() == ctx.source().uid || !monsterUp(ctx.source())) return null;
        if (ctx.triggerEvents().stream().filter(ev -> ev instanceof DuelEvent.ReturnedByEffect).count() != 1) return null;
        CardInstance c = ctx.state().card(x.uid());
        return c != null && c.zone() == ZoneType.HAND && c.owner == ctx.controller() && pendulum(c) ? c : null;
    }

    private static List<CardInstance> sameName(EffectContext ctx, String name) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && c.data.name().equals(name) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Hypnosister : l'adversaire au combat, s'il a été Invoqué par Pendule. */
    private static CardInstance pendulumFoe(EffectContext ctx) {
        CardInstance self = ctx.source(), a = ctx.attacker(), t = ctx.attackTarget();
        CardInstance foe = a == self ? t : t == self ? a : null;
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE && ctx.wasPendulumSummoned(foe) ? foe : null;
    }

    /** Odd-Eyes Pendulum Dragon : l'attaque implique un de vos Pendules et vous infligerait des dommages. */
    private static boolean mayHurt(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null) return false;
        CardInstance mine = a.controller() == ctx.controller() ? a : t, foe = mine == a ? t : a;
        if (!pendulum(mine) || mine.controller() != ctx.controller()) return false;
        int foeStat = foe == a || foe.position().isAttack() ? ctx.effectiveAtk(foe) : ctx.effectiveDef(foe);
        if (mine == a) return foeStat > ctx.effectiveAtk(mine);
        // en Défense, vous ne subissez des dommages que d'une attaque perçante
        return ctx.effectiveAtk(foe) > (mine.position().isAttack() ? ctx.effectiveAtk(mine) : ctx.effectiveDef(mine));
    }
}
