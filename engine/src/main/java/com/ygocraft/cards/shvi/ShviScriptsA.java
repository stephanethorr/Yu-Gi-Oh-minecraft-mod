package com.ygocraft.cards.shvi;

import com.ygocraft.cards.psv.PsvScripts;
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
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.FLIP;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Shining Victories, lot A (avec les cartes YS16 / MIL1 / PGL3 du lot). */
final class ShviScriptsA {
    private ShviScriptsA() {}

    private static final String PAL = "Performapal";
    private static final String ODD = "Odd-Eyes";

    static void register(CardScriptRegistry r) {
        performapals(r);
        others(r);
    }

    private static void performapals(CardScriptRegistry r) {
        // Performapal Sellshell Crab
        card(r, 23377694L,
                on("pend_crab", TRIGGER).optional().oncePerTurn().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> inScale(ctx, ctx.source()) && e instanceof DuelEvent.CardDestroyed d && d.byBattle() && fallenPal(ctx, d))
                        .condition(ShviScriptsA::room)
                        .target(Targeting.exactly(1, (ctx, c) -> inScale(ctx, c) && c.controller() == ctx.controller()
                                && (is(c, PAL) || is(c, ODD)) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (inScale(ctx, ctx.source()) && ctx.isStillValidTarget(t) && inScale(ctx, t) && room(ctx))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }),
                on("crab_boost", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && mine(ctx, c) && c.data.monster().isPendulum()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t))
                                ctx.modifyStatsUntil(t, 300 * (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && is(c, PAL)).count(),
                                        0, EffectContext.Until.END_OF_TURN);
                        }));

        // Performapal Odd-Eyes Light Phoenix
        card(r, 59762399L,
                on("pend_phoenix", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> inScale(ctx, ctx.source()) && e instanceof DuelEvent.AttackDeclared a && a.targetUid() < 0
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent())
                        .condition(ctx -> me(ctx).pendulumScales().size() == 2 && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            CardInstance other = otherScale(ctx);
                            if (!inScale(ctx, self) || other == null) return;
                            ctx.destroy(other);
                            if (!inScale(ctx, other) && room(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }),
                on("phoenix_boost", QUICK).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.damageNotYetCalculated())
                        .cost(Cost.tributeSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && up(c) && mine(ctx, c) && is(c, PAL)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.modifyStatsUntil(t, 1000, 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Performapal Odd-Eyes Unicorn
        card(r, 86157908L,
                on("pend_unicorn", TRIGGER).optional()
                        .when((ctx, e) -> inScale(ctx, ctx.source()) && e instanceof DuelEvent.AttackDeclared && oddAttacker(ctx) != null)
                        .condition(ctx -> !ctx.usedWhileFaceUp("unicorn"))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && mine(ctx, c) && is(c, PAL) && c != ctx.attacker()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), a = oddAttacker(ctx);
                            if (!inScale(ctx, ctx.source()) || a == null || !ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.modifyStatsUntil(a, ctx.originalAtk(t), 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                        })
                        .cost(Cost.of(ctx -> !ctx.usedWhileFaceUp("unicorn"), ctx -> ctx.markUsedWhileFaceUp("unicorn"))),
                on("unicorn_heal", TRIGGER).optional().allowedInDamageStep().recoversLp(DamageThreat.CONTROLLER)
                        .when(ShviScriptsA::summonedSelf)
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && is(c, PAL) && c.data.monster().atk() > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.gainLifePoints(ctx.controller(), ctx.effectiveAtk(t));
                        }));

        // Performapal Fireflux
        card(r, 12255007L,
                rule("firefly_lock", RestrictionKind.THEIR_ATTACKS_LOCK_SPELL_TRAPS,
                        (ctx, c) -> up(ctx.source()) && up(c) && mine(ctx, c) && (is(c, PAL) || is(c, ODD))),
                on("pend_firefly", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> inScale(ctx, ctx.source()) && e instanceof DuelEvent.AttackDeclared
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent())
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c.isFaceUp() && is(c, PAL)).toList(), 1, (ctx, l) -> ctx.tribute(l.getFirst())))
                        .resolve(ctx -> { if (inScale(ctx, ctx.source()) && ctx.negateAttack()) ctx.endBattlePhase(); }));

        // Performapal Sleight Hand Magician
        card(r, 20403123L,
                on("sleight_proc", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 1 && is(mats.getFirst(), PAL)
                        && mats.getFirst().data.isMonster() && !mats.getFirst().data.monster().isPendulum()),
                on("sleight_break", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.discard(l.getFirst()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }));

        // Performapal King Bear
        card(r, 67808837L,
                on("pend_bear_note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PendulumScaleActivated p && p.uid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), "bear_turn", ctx.state().turnNumber());
                }),
                on("pend_bear", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> inScale(ctx, ctx.source()) && endPhase(e)
                                && ctx.cardCounter(ctx.source(), "bear_turn") == ctx.state().turnNumber())
                        .condition(ctx -> inScale(ctx, ctx.source()) && !bearPool(ctx).isEmpty())
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!inScale(ctx, self)) return;
                            ctx.destroy(self);
                            List<CardInstance> pool = bearPool(ctx);
                            if (inScale(ctx, self) || pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", pool, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                        }),
                rule("bear_guard", RestrictionKind.CANNOT_BE_DESTROYED_BY_SPELL_TRAP,
                        (ctx, c) -> c == ctx.source() && up(c) && c.position().isAttack()),
                on("bear_rage", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.source() && up(c)
                                && ctx.state().phase() == Phase.BATTLE && ctx.state().turnPlayer() == ctx.controller(),
                        ctx -> 100 * (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp()
                                && mine(ctx, c) && is(c, PAL)).count(), ctx -> 0));

        // Performapal Swincobra
        r.register(new SimpleScript(93892436L, List.of(
                on("pend_cobra_mill", TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> inScale(ctx, ctx.source()) && e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent()
                                && d.sourceUid() >= 0 && ctx.state().card(d.sourceUid()) != null
                                && ctx.state().card(d.sourceUid()).controller() == ctx.controller())
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                        .resolve(ctx -> { if (inScale(ctx, ctx.source())) ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 1); }).build(),
                rule("cobra_direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build(),
                // « is changed to Defense Position at the end of the Battle Phase » : effet obligatoire
                PsvScripts.restAfterAttacking())));

        // Performapal Momoncarpet
        card(r, 20281581L,
                rule("pend_carpet_alone", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> !inScale(ctx, c) || ctx.state().player(c.controller()).pendulumScales().size() == 2),
                rule("pend_carpet_half", RestrictionKind.HALVE_BATTLE_DAMAGE_TAKEN, CardFilter.ANY.and((ctx, c) -> inScale(ctx, c))),
                on("carpet_flip", FLIP).optional().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }),
                on("carpet_hide", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP)
                        .condition(ctx -> up(ctx.source()) && ctx.canBeTurnedFaceDown(ctx.source()))
                        .resolve(ctx -> {
                            if (up(ctx.source()) && ctx.canBeTurnedFaceDown(ctx.source()))
                                ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE);
                        }));

        // Performapal Parrotrio
        card(r, 56675280L,
                on("pend_parrot", IGNITION).oncePerTurn()
                        .condition(ctx -> inScale(ctx, ctx.source()) && ctx.pendulumScale(ctx.source()) != 7 && partner(ctx))
                        .resolve(ctx -> {
                            if (inScale(ctx, ctx.source()) && ctx.pendulumScale(ctx.source()) != 7) ctx.setPendulumScaleThisTurn(ctx.source(), 7, true);
                        }),
                on("parrot_call", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                        .condition(ctx -> room(ctx) && !palRecruits(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = palRecruits(ctx);
                            if (!room(ctx) || pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Performapal Longphone Bull
        card(r, 92170894L,
                on("longphone", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP)
                        .condition(ctx -> !longphonePool(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = longphonePool(ctx);
                            if (pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", pool, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Performapal Teeter Totter Hopper
        card(r, 29169993L,
                rule("hopper_tough", RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE,
                        (ctx, c) -> c == ctx.source() && ctx.wasSpecialSummoned(c)),
                on("hopper_swap", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> up(ctx.source()) && endPhase(e) && ctx.state().turnPlayer() == ctx.opponent())
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && is(c, PAL) && ctx.levelAtMost(c, 3)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (!up(self)) return;
                            boolean valid = ctx.isStillValidTarget(t);
                            ctx.sendToGraveyard(self);
                            if (self.zone() == ZoneType.GRAVEYARD && valid && myGrave(ctx, t)) ctx.returnToHand(t);
                        }),
                on("grave_hopper", TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD || ctx.state().damageTiming() != null) return false;
                            // arrivée en même temps que l'autre : elle n'était pas encore au Cimetière
                            if (ctx.triggerEvents().stream().anyMatch(x -> x instanceof DuelEvent.CardMoved s && s.uid() == ctx.source().uid
                                    && s.to() == ZoneType.GRAVEYARD)) return false;
                            if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.HAND || m.to() != ZoneType.GRAVEYARD
                                    || m.uid() == ctx.source().uid) return false;
                            CardInstance c = ctx.state().card(m.uid());
                            return c != null && c.owner == ctx.controller() && c.data.isMonster() && is(c, PAL);
                        })
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Performapal Dramatic Theater
        card(r, 55553602L,
                on("activate", CARD_ACTIVATION),
                on("theater_aura", CONTINUOUS).scalingAura((ctx, c) -> up(c) && mine(ctx, c),
                        ctx -> 200 * (int) me(ctx).monsters().stream().filter(CardInstance::isFaceUp).map(ctx::race).distinct().count(), ctx -> 0),
                on("theater_call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && fourPals(ctx) && room(ctx) && !oddPool(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = oddPool(ctx);
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE || !room(ctx) || pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
                            boolean deck = c.zone() == ZoneType.DECK;
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            if (deck) ctx.shuffleDeck(ctx.controller());
                        }));

        // Performapal Show Down
        card(r, 92958307L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> faceUpSpells(ctx) > 0)
                        .target(new Targeting(1, 5, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.canBeTurnedFaceDown(c),
                                (ctx, l) -> l.size() <= faceUpSpells(ctx)))
                        .resolve(ctx -> {
                            for (CardInstance t : ctx.targets())
                                if (ctx.isStillValidTarget(t) && up(t) && ctx.canBeTurnedFaceDown(t)) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                        }));
    }

    private static void others(CardScriptRegistry r) {
        // Smile World : le bonus compte tous les monstres (face verso compris), les face recto le gagnent
        card(r, 2099841L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> allMonsters(ctx).stream().anyMatch(CardInstance::isFaceUp))
                        .resolve(ctx -> {
                            int n = allMonsters(ctx).size();
                            for (CardInstance c : allMonsters(ctx))
                                if (c.isFaceUp()) ctx.modifyStatsUntil(c, 100 * n, 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Ghost Reaper & Winter Cherries
        card(r, 62015408L,
                on("cherries", QUICK).fromHand().hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND
                                && me(ctx).monsters().size() < ctx.state().player(ctx.opponent()).monsters().size()
                                && ctx.canBanish() && !me(ctx).extraDeck().isEmpty() && !ctx.state().player(ctx.opponent()).extraDeck().isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.discard(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> mine = List.copyOf(me(ctx).extraDeck());
                            if (mine.isEmpty()) return;
                            CardInstance shown = ctx.select("ygocraft.select.reveal", mine, 1, 1).getFirst();
                            ctx.reveal(shown);
                            List<CardInstance> theirs = List.copyOf(ctx.state().player(ctx.opponent()).extraDeck());
                            if (theirs.isEmpty()) return;
                            ctx.selectRevealed("ygocraft.select.look_at", theirs, 0, 1);
                            for (CardInstance c : theirs)
                                if (c.data.name().equals(shown.data.name()) && ctx.canBanish()) ctx.banish(c);
                        }));

        // Holding Arms
        card(r, 43730887L,
                on("arms_grab", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .when(ShviScriptsA::summonedSelf)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!up(ctx.source()) || !ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.setCardCounter(ctx.source(), "arms_uid", t.uid + 1);
                            ctx.setCardCounter(ctx.source(), "arms_inc", t.incarnation() + 1);
                        }),
                rule("arms_negate", RestrictionKind.NEGATES_EFFECTS, ShviScriptsA::held),
                rule("arms_bind", RestrictionKind.CANNOT_ATTACK, ShviScriptsA::held),
                rule("arms_battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source() && holding(ctx)),
                rule("arms_effect", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> c == ctx.source() && holding(ctx)),
                // le lien est rompu pour de bon si le monstre est retourné face verso
                on("arms_release", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PositionChanged p && !p.position().isFaceUp()
                            && (ctx.cardCounter(ctx.source(), "arms_uid") == p.uid() + 1 || p.uid() == ctx.source().uid)) ctx.setCardCounter(ctx.source(), "arms_uid", 0);
                }));

        // Tsukumo Slash
        card(r, 25334372L,
                on("calc_slash", CARD_ACTIVATION).hardOncePerTurn().allowedInDamageStep()
                        .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.CALCULATION && outmatched(ctx)
                                && me(ctx).lifePoints() != ctx.state().player(ctx.opponent()).lifePoints())
                        .resolve(ctx -> {
                            if (outmatched(ctx)) ctx.modifyStatsUntil(ctx.attacker(),
                                    Math.abs(me(ctx).lifePoints() - ctx.state().player(ctx.opponent()).lifePoints()), 0, EffectContext.Until.END_OF_DAMAGE_CALCULATION);
                        }));

        // Frost Blast of the Monarchs
        card(r, 99940363L,
                blast("frost_activate", CARD_ACTIVATION)
                        .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.effectiveAtk(c) >= 2400
                                && ctx.effectiveDef(c) == 1000)),
                blast("grave_frost", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.banishing(Cost.choose("ygocraft.select.banish", ctx -> me(ctx).graveyard().stream()
                                .filter(c -> c != ctx.source() && (c.data.isSpell() || c.data.isTrap()) && is(c, "Monarch")).toList(), 1,
                                (ctx, l) -> {
                                    ctx.banish(l.getFirst());
                                    ctx.banish(ctx.source());
                                }))));

        // Dicelops
        r.register(new SimpleScript(62893810L, List.of(
                on("dicelops", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !(me(ctx).hand().isEmpty() && ctx.state().player(ctx.opponent()).hand().isEmpty()))
                        .resolve(ctx -> {
                            int die = ctx.rollDie();
                            if (die == 1) {
                                List<CardInstance> theirs = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                                if (!theirs.isEmpty()) ctx.discard(ctx.selectRevealed("ygocraft.select.discard_opponent", theirs, 1, 1).getFirst());
                            } else if (die == 6) {
                                for (CardInstance c : List.copyOf(me(ctx).hand())) ctx.discard(c);
                            } else if (!me(ctx).hand().isEmpty()) {
                                ctx.discard(ctx.select("ygocraft.select.discard_own", me(ctx).hand(), 1, 1).getFirst());
                            }
                        }).build())).makesDiscard("dicelops"));

        // Unwavering Bond
        card(r, 72648810L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return link != null && link.controller() == ctx.opponent() && link.effect().type() != CARD_ACTIVATION
                                    && link.source().isPendulumCard();
                        })
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null) return;
                            CardInstance c = link.source();
                            int life = c.incarnation();
                            if (ctx.negateActivationOnly(link) && c.incarnation() == life && c.zone() != ZoneType.BANISHED && ctx.canBanish())
                                ctx.banish(c);
                        }));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static com.ygocraft.engine.state.PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.controller() == ctx.controller(); }

    private static boolean myGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static boolean is(CardInstance c, String archetype) { return Filters.isArchetype(c, archetype); }

    private static boolean room(EffectContext ctx) { return me(ctx).roomForMonster(0); }

    private static boolean inScale(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && ctx.state().player(c.controller()).pendulumScales().contains(c);
    }

    private static CardInstance otherScale(EffectContext ctx) {
        return me(ctx).pendulumScales().stream().filter(c -> c != ctx.source()).findFirst().orElse(null);
    }

    private static boolean partner(EffectContext ctx) {
        CardInstance o = otherScale(ctx);
        return o != null && (is(o, PAL) || is(o, "Magician") || is(o, ODD)) && !o.data.name().equals(ctx.source().data.name());
    }

    private static boolean endPhase(DuelEvent e) { return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END; }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP;
    }

    private static boolean fallenPal(EffectContext ctx, DuelEvent.CardDestroyed d) {
        CardInstance c = ctx.state().card(d.uid());
        return c != null && c.data.isMonster() && is(c, PAL) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    private static CardInstance oddAttacker(EffectContext ctx) {
        CardInstance a = ctx.attacker();
        return a != null && up(a) && mine(ctx, a) && is(a, ODD) ? a : null;
    }

    private static List<CardInstance> bearPool(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>(me(ctx).graveyard());
        me(ctx).extraDeck().stream().filter(CardInstance::isFaceUp).forEach(pool::add);
        pool.removeIf(c -> !c.data.isMonster() || ctx.level(c) < 7);
        return pool;
    }

    private static List<CardInstance> palRecruits(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && is(c, PAL) && !c.data.monster().isPendulum()
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> longphonePool(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && is(c, PAL) && !c.data.monster().isPendulum()).toList();
    }

    private static boolean fourPals(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && is(c, PAL)).map(ctx::race).distinct().count() == 4;   // « ４種類の場合 » (EDOPro : ct==4)
    }

    private static List<CardInstance> oddPool(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>(me(ctx).hand());
        pool.addAll(me(ctx).deck());
        pool.addAll(me(ctx).graveyard());
        pool.removeIf(c -> !c.data.isMonster() || !is(c, ODD) || !ctx.canBeSpecialSummoned(c));
        return pool;
    }

    private static int faceUpSpells(EffectContext ctx) {
        return (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp() && mine(ctx, c)
                && (c.zone() != ZoneType.MONSTER_ZONE && (c.data.isSpell() || inScale(ctx, c))
                || c.data.isMonster() && ctx.equippedMonster(c) != null)).count();   // monstre Union équipé = Magie d'Équipement
    }

    private static List<CardInstance> allMonsters(EffectContext ctx) {
        List<CardInstance> all = new ArrayList<>(ctx.state().player(0).monsters());
        all.addAll(ctx.state().player(1).monsters());
        return all;
    }

    private static boolean holding(EffectContext ctx) {
        CardInstance s = ctx.source();
        int uid = ctx.cardCounter(s, "arms_uid") - 1;
        CardInstance t = uid < 0 ? null : ctx.state().card(uid);
        return up(s) && t != null && up(t) && t.incarnation() == ctx.cardCounter(s, "arms_inc") - 1;
    }

    private static boolean held(EffectContext ctx, CardInstance c) {
        return holding(ctx) && c.uid == ctx.cardCounter(ctx.source(), "arms_uid") - 1;
    }

    private static boolean outmatched(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        return a != null && d != null && up(a) && mine(ctx, a) && d.zone() == ZoneType.MONSTER_ZONE && ctx.effectiveAtk(a) < ctx.effectiveAtk(d);
    }

    private static EffectDefinition.Builder blast(String key, EffectType type) {
        return on(key, type).destroysTargets().destroysSpellTraps(ctx -> true).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c != ctx.source()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                });
    }
}
