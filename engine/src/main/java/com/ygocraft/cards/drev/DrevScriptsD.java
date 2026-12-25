package com.ygocraft.cards.drev;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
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
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static com.ygocraft.engine.effect.EffectType.*;

/** Duelist Revolution, lot D : Worm, Ice Barrier, Psychic. */
final class DrevScriptsD {
    private static final String WORM = "Worm", ICE = "Ice Barrier";
    private static final List<Attribute> ATTRIBUTES = Arrays.stream(Attribute.values()).filter(a -> a != Attribute.DIVINE).toList();

    private DrevScriptsD() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean sourceUp(EffectContext ctx) { return monsterUp(ctx.source()); }

    private static boolean worm(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, WORM) && ctx.race(c) == MonsterRace.REPTILE;
    }

    private static boolean ice(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, ICE); }

    private static List<CardInstance> monsters(EffectContext ctx, int p) { return ctx.state().player(p).monsters(); }

    private static List<CardInstance> mine(EffectContext ctx, ZoneType zone, java.util.function.Predicate<CardInstance> f) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == zone
                && (zone.isOnField() ? c.controller() : c.owner) == ctx.controller() && f.test(c)).toList();
    }

    private static int wormsInGrave(EffectContext ctx) { return mine(ctx, ZoneType.GRAVEYARD, c -> worm(ctx, c)).size(); }

    private static boolean inPhase(EffectContext ctx, DuelEvent e, Phase phase) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == phase;
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && List.of(types).contains(s.type());
    }

    private static boolean destroyedOpponentMonster(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent());
    }

    private static void returnAll(EffectContext ctx, List<CardInstance> cards) { cards.forEach(ctx::returnToHand); }

    static void register(CardScriptRegistry r) {
        worms(r);
        iceBarrier(r);
        psychics(r);
    }

    // ------------------------------------------------------------------ Worm

    private static void worms(CardScriptRegistry r) {
        // Worm Linx — FLIP: during each End Phase, if face-up, draw 1.
        add(r, 44811425L,
                on("flip", FLIP).resolve(ctx -> { if (sourceUp(ctx)) ctx.setCardCounter(ctx.source(), "linx", 1); }),
                on("draw", TRIGGER).drawsCards()
                        .when((ctx, e) -> inPhase(ctx, e, Phase.END) && sourceUp(ctx) && ctx.cardCounter(ctx.source(), "linx") > 0
                                && !ctx.usedThisTurn("linx"))
                        .resolve(ctx -> {
                            if (!sourceUp(ctx)) return;
                            ctx.markUsedThisTurn("linx");
                            ctx.draw(ctx.controller(), 1);
                        }));

        // Worm Millidith — FLIP: equip to an opponent's monster; 400 damage to its controller each Standby Phase.
        add(r, 71315423L,
                on("flip", FLIP).optional()
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (sourceUp(ctx) && ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.equipMonsterOnSide(ctx.source(), t, ctx.controller());
                        }),
                on("burn", TRIGGER).inflictsDamage(DamageThreat.BOTH)
                        .when((ctx, e) -> inPhase(ctx, e, Phase.STANDBY) && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE
                                && ctx.equippedMonster(ctx.source()) != null && !ctx.usedThisTurn("burn"))
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m == null || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return;
                            ctx.markUsedThisTurn("burn");
                            ctx.inflictDamage(m.controller(), 400);
                        }));

        // Worm Noble — FLIP: flipped by an opponent's monster's attack: damage equal to half its ATK.
        // L'attaquant est retenu au moment du retournement : l'effet FLIP se résout après la Damage Step.
        add(r, 7700132L,
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PositionChanged p) || p.uid() != ctx.source().uid || p.from() == null || p.from().isFaceUp()) return;
                    CardInstance a = ctx.attackTarget() != null && ctx.attackTarget().uid == ctx.source().uid ? ctx.attacker() : null;
                    ctx.setCardCounter(ctx.source(), "by", a != null && a.controller() == ctx.opponent() ? a.uid + 1 : 0);
                }),
                on("flip", FLIP).inflictsDamage(DamageThreat.OPPONENT).resolve(ctx -> {
                    int uid = (ctx.source().zone() == ZoneType.MONSTER_ZONE ? ctx.cardCounter(ctx.source(), "by")
                            : ctx.previousCardCounter(ctx.source(), "by")) - 1;
                    CardInstance a = uid < 0 ? null : ctx.state().card(uid);
                    if (a != null && a.zone() == ZoneType.MONSTER_ZONE) ctx.inflictDamage(ctx.opponent(), ctx.effectiveAtk(a) / 2);
                }));

        // Worm Opera — FLIP: all face-up monsters lose 500 ATK, except Reptile "Worm" monsters.
        add(r, 28465301L, on("flip", FLIP).resolve(ctx -> ctx.state().monstersOnField().stream()
                .filter(c -> c.isFaceUp() && !worm(ctx, c)).toList().forEach(c -> ctx.modifyStats(c, -500, 0))));

        // Worm Prince — destroys by battle: add 1 "Worm" from Deck; End Phase: destroyed if no other "Worm".
        add(r, 54860010L,
                on("search", TRIGGER).optional().allowedInDamageStep()
                        .when(DrevScriptsD::destroyedOpponentMonster)
                        .condition(ctx -> !mine(ctx, ZoneType.DECK, c -> worm(ctx, c)).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> worms = mine(ctx, ZoneType.DECK, c -> worm(ctx, c));
                            if (worms.isEmpty()) return;
                            ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", worms, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("lonely", TRIGGER).threatensMonsters((ctx, below) -> alone(ctx))
                        .when((ctx, e) -> inPhase(ctx, e, Phase.END) && alone(ctx))
                        .resolve(ctx -> { if (alone(ctx)) ctx.destroy(ctx.source()); }));

        // Worm Queen — Tribute Summon with 1 "Worm"; Tribute 1 "Worm": Special Summon a "Worm" of Level <= from Deck.
        add(r, 81254059L,
                on("one_tribute", CONTINUOUS).restriction(RestrictionKind.MAY_TRIBUTE_ONE_IF, DrevScriptsD::worm),
                on("no_set", CONTINUOUS).restriction(RestrictionKind.FEWER_TRIBUTES_NOT_FOR_SET, (ctx, c) -> false),
                on("call", IGNITION).oncePerTurn().specialSummons()
                        .condition(DrevScriptsD::sourceUp)
                        .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> monsters(ctx, ctx.controller()).stream()
                                .filter(c -> worm(ctx, c) && ctx.canBeTributed(c) && !queenCalls(ctx, ctx.level(c)).isEmpty()).toList(), 1,
                                (ctx, chosen) -> {
                                    ctx.setCostValue(ctx.level(chosen.getFirst()));
                                    ctx.tribute(chosen.getFirst());
                                }))
                        .resolve(ctx -> {
                            List<CardInstance> worms = queenCalls(ctx, ctx.costValue());
                            if (worms.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", worms, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Worm Rakuyeh — attacks only the turn it is flipped face-up; after attacking: face-down at end of Battle Phase.
        add(r, 17649753L,
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                            && p.position().isFaceUp()) ctx.setCardCounter(ctx.source(), "flipped", ctx.state().turnNumber());
                }),
                on("still", CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, "flipped") != ctx.state().turnNumber()),
                on("hide", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                                && sourceUp(ctx) && ctx.source().attacksThisTurn() > 0)
                        .resolve(ctx -> { if (sourceUp(ctx)) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); }));

        // Worm Solid — +100 DEF per "Worm" in GY; opponent damaged by attacking it: destroy 1 of their Spells/Traps.
        add(r, 3204467L,
                on("def", CONTINUOUS).scalingAura(Filters.self(), ctx -> 0, ctx -> 100 * wormsInGrave(ctx)),
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "hit", a.targetUid() == ctx.source().uid ? 1 : 0);
                    else if (e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent() && d.sourceUid() == ctx.source().uid
                            && ctx.cardCounter(ctx.source(), "hit") == 1) ctx.setCardCounter(ctx.source(), "hit", 2);
                }),
                on("break", TRIGGER).allowedInDamageStep().destroysTargets().destroysSpellTraps(ctx -> !opponentSpellTraps(ctx).isEmpty())
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && sourceUp(ctx)
                                && ctx.cardCounter(ctx.source(), "hit") == 2)
                        .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }));

        // Worm Tentacles — once per turn, banish 1 "Worm" from GY: attack twice.
        add(r, 30299166L, on("twice", IGNITION).oncePerTurn()
                .condition(DrevScriptsD::sourceUp)
                .cost(Cost.choose("ygocraft.select.banish", ctx -> ctx.banishableGraveyardMonstersOf(ctx.controller(), (x, c) -> worm(x, c)), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(ctx -> { if (sourceUp(ctx)) ctx.allowAttacks(ctx.source(), 2); }));

        // Worm Ugly — Tributed for the Tribute Summon of a "Worm": Special Summon it from GY to the opponent's field.
        add(r, 76683171L, on("revive", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE && s.player() == ctx.source().owner
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().card(s.uid()) != null
                        && worm(ctx, ctx.state().card(s.uid())) && ctx.tributedForSummonOf(ctx.source(), ctx.state().card(s.uid())))
                .condition(ctx -> ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(ctx.source()))
                        ctx.specialSummon(ctx.source(), ctx.opponent(), BattlePosition.FACE_UP_ATTACK);
                }));

        // Worm Victory — FLIP: destroy all face-up monsters except "Worm"; +500 ATK per "Worm" in GY.
        add(r, 2088870L,
                on("flip", FLIP).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream()
                                .filter(c -> c.isFaceUp() && !worm(ctx, c)).toList())),
                on("atk", CONTINUOUS).scalingAura(Filters.self(), ctx -> 500 * wormsInGrave(ctx), ctx -> 0));

        // Worm Warlord — no Special Summon; negates battle victims; attacks once again after destroying by battle.
        add(r, 35638627L,
                on("only", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()),
                on("negate", CONTINUOUS).restriction(RestrictionKind.NEGATE_BATTLE_VICTIMS, Filters.self()),
                on("again", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> sourceUp(ctx) && !ctx.usedThisTurn("again") && destroyedOpponentMonster(ctx, e))
                        .resolve(ctx -> {
                            if (!sourceUp(ctx) || ctx.usedThisTurn("again")) return;
                            ctx.markUsedThisTurn("again");
                            ctx.allowAttackAgain(ctx.source());
                        }));

        // Worm Xex — Normal Summoned: send 1 "Worm" from Deck to GY; with "Worm Yagan", no destruction by battle.
        add(r, 11722335L,
                on("mill", TRIGGER).optional()
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                        .condition(ctx -> !mine(ctx, ZoneType.DECK, c -> worm(ctx, c)).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> worms = mine(ctx, ZoneType.DECK, c -> worm(ctx, c));
                            if (worms.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", worms, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("guard", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.source() && monsters(ctx, ctx.controller()).stream()
                                .anyMatch(m -> m.isFaceUp() && Filters.hasName(m, "Worm Yagan"))));

        // Worm Yagan — revive face-down if only "Worm Xex" (banished when it leaves); flipped: bounce 1 opponent's monster.
        add(r, 47111934L,
                on("grave_revive", IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && onlyXex(ctx))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD || !onlyXex(ctx)
                                    || !ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE)) return;
                            if (ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE))
                                ctx.banishWhenItLeaves(ctx.state().card(ctx.source().uid));
                        }),
                on("flip", FLIP)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Worm Zero — +500 ATK and effects according to the number of different Fusion Material names.
        add(r, 74506079L,
                on("note", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FUSION)
                        ctx.setCardCounter(ctx.source(), "names", names(ctx));
                })),
                EffectDefinition.builder("stats", CONTINUOUS).scalingAura(Filters.self(), ctx -> 500 * ctx.cardCounter(ctx.source(), "names"), ctx -> 0),
                on("revive", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> sourceUp(ctx) && ctx.cardCounter(ctx.source(), "names") >= 2
                                && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.REPTILE
                                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)))
                                ctx.specialSummon(ctx.target(0), ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                        }),
                on("send", IGNITION)
                        .condition(ctx -> sourceUp(ctx) && ctx.cardCounter(ctx.source(), "names") >= 4)
                        .cost(Cost.choose("ygocraft.select.banish", ctx -> ctx.banishableGraveyardMonstersOf(ctx.controller(),
                                (x, c) -> x.race(c) == MonsterRace.REPTILE), 1, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.state().monstersOnField();
                            if (!all.isEmpty()) ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", all, 1, 1).getFirst());
                        }),
                on("draw", IGNITION).oncePerTurn().drawsCards()
                        .condition(ctx -> sourceUp(ctx) && ctx.cardCounter(ctx.source(), "names") >= 6)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));
    }

    private static boolean alone(EffectContext ctx) {
        return sourceUp(ctx) && monsters(ctx, ctx.controller()).stream().noneMatch(c -> c != ctx.source() && worm(ctx, c));
    }

    private static List<CardInstance> queenCalls(EffectContext ctx, int level) {
        return mine(ctx, ZoneType.DECK, c -> worm(ctx, c) && ctx.levelAtMost(c, level) && ctx.canBeSpecialSummoned(c));
    }

    private static List<CardInstance> opponentSpellTraps(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE
                && c.controller() == ctx.opponent()).toList();
    }

    private static boolean onlyXex(EffectContext ctx) {
        List<CardInstance> m = monsters(ctx, ctx.controller());
        return m.size() == 1 && m.getFirst().isFaceUp() && Filters.hasName(m.getFirst(), "Worm Xex");
    }

    private static int names(EffectContext ctx) {
        return (int) ctx.fusionMaterialsOf(ctx.source()).stream().map(c -> c.data.name()).distinct().count();
    }

    // ------------------------------------------------------------------ Ice Barrier

    private static void iceBarrier(CardScriptRegistry r) {
        // Dai-sojo — Normal/Flip Summoned: Defense Position; your "Ice Barrier" monsters survive Spells/Traps.
        add(r, 41090784L,
                on("sit", TRIGGER)
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE, SummonType.FLIP))
                        .resolve(ctx -> {
                            if (sourceUp(ctx)) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("guard", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_SPELL_TRAP,
                        (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && ice(c)));

        // Medium — Special Summon from hand if the opponent controls 4+ more cards; they activate 1 Spell/Trap per turn.
        add(r, 88494899L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && onField(ctx, ctx.opponent()) >= onField(ctx, ctx.controller()) + 4),
                on("limit", CONTINUOUS).restriction(RestrictionKind.ONE_SPELL_TRAP_ACTIVATION_PER_TURN,
                        (ctx, c) -> c.controller() == ctx.opponent()));

        // Dewloren — return any number of your face-up cards: +500 ATK each until the End Phase.
        add(r, 70583986L, on("bounce", IGNITION).oncePerTurn()
                .condition(ctx -> sourceUp(ctx) && !myFaceUp(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> all = myFaceUp(ctx);
                    if (all.isEmpty()) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.return_to_hand", all, 1, all.size());
                    returnAll(ctx, chosen);
                    int back = (int) chosen.stream().map(c -> ctx.state().card(c.uid))
                            .filter(c -> c != null && (c.zone() == ZoneType.HAND || c.zone() == ZoneType.EXTRA_DECK)).count();
                    CardInstance me = ctx.state().card(ctx.source().uid);
                    if (back > 0 && me != null && monsterUp(me)) ctx.modifyStatsUntil(me, 500 * back, 0, EffectContext.Until.END_OF_TURN);
                }));

        // Pilgrim — not destroyed by battle with a monster with 1900+ ATK.
        add(r, 20700531L, on("sturdy", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
            if (c != ctx.source()) return false;
            CardInstance a = ctx.attacker(), t = ctx.attackTarget();
            CardInstance foe = a == c ? t : t == c ? a : null;
            return foe != null && ctx.effectiveAtk(foe) >= 1900;
        }));

        // Geomancer — discard 1, declare 1 Attribute: cannot be attacked by monsters with it (once while face-up).
        add(r, 56704140L,
                on("ward", IGNITION)
                        .condition(ctx -> sourceUp(ctx) && !ctx.usedWhileFaceUp("ward"))
                        .cost(Cost.declaring(MfcScripts.discardOne(), "ygocraft.select.declare_attribute",
                                ctx -> ATTRIBUTES.stream().map(a -> "ygocraft.attribute." + a.name().toLowerCase(Locale.ROOT)).toList()))
                        .resolve(ctx -> {
                            if (!sourceUp(ctx)) return;
                            ctx.markUsedWhileFaceUp("ward");
                            ctx.setCardCounter(ctx.source(), "warded", ctx.costValue() + 1);
                        }),
                on("guard", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED_BY, (ctx, c) -> {
                    int w = ctx.cardCounter(ctx.source(), "warded");
                    return w > 0 && ctx.hasAttribute(c, ATTRIBUTES.get(w - 1));
                }));

        // Shock Troops — Tribute: destroy 1 face-up WATER monster and add 1 "Ice Barrier" from Deck.
        add(r, 38528901L, on("strike", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> !mine(ctx, ZoneType.DECK, DrevScriptsD::ice).isEmpty())
                .cost(Cost.tributeSelf())
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.notSelf())
                        .and((ctx, c) -> ctx.hasAttribute(c, Attribute.WATER))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    List<CardInstance> found = mine(ctx, ZoneType.DECK, DrevScriptsD::ice);
                    CardInstance add = found.isEmpty() ? null
                            : ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    ctx.destroy(t);
                    if (add != null) {
                        ctx.returnToHand(add);
                        ctx.shuffleDeck(ctx.controller());
                    }
                }));

        // Samurai — face-up Attack to face-up Defense: destroy it and draw 1.
        add(r, 64926005L, on("seppuku", TRIGGER).drawsCards().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid
                        && p.from() == BattlePosition.FACE_UP_ATTACK && p.position() == BattlePosition.FACE_UP_DEFENSE)
                .resolve(ctx -> {
                    if (!sourceUp(ctx)) return;
                    ctx.destroy(ctx.source());
                    if (ctx.state().card(ctx.source().uid).zone() != ZoneType.MONSTER_ZONE) ctx.draw(ctx.controller(), 1);
                }));

        // Dewdark — direct attack if your only face-up monsters are Level 2 or lower.
        add(r, 90311614L, on("sneak", CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY,
                (ctx, c) -> c == ctx.source() && monsters(ctx, ctx.controller()).stream()
                        .allMatch(m -> !m.isFaceUp() || ctx.levelAtMost(m, 2))));

        // Caravan — return 2 "Ice Barrier" monsters from your GY to the Deck; each player draws 1.
        add(r, 37806313L, on("trade", IGNITION).oncePerTurn().drawsCards()
                .condition(DrevScriptsD::sourceUp)
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && ice(c)))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (back.size() < 2) return;
                    back.forEach(ctx::sendToDeckBottom);
                    ctx.shuffleDeck(ctx.controller());
                    ctx.then();
                    ctx.draw(ctx.controller(), 1);
                    ctx.draw(ctx.opponent(), 1);
                }));

        // Gungnir — discard up to 2: destroy as many of the opponent's cards (targeted).
        Targeting spear = new Targeting(1, 2, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent(),
                (ctx, s) -> ctx.costValue() == 0 || s.size() == ctx.costValue()).chosenAfterCost();
        add(r, 65749035L, on("spear", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .destroysSpellTraps(ctx -> !opponentSpellTraps(ctx).isEmpty())
                .condition(DrevScriptsD::sourceUp)
                .cost(Cost.chooseUpTo("ygocraft.select.discard_cost", ctx -> List.copyOf(ctx.state().player(ctx.controller()).hand()),
                        ctx -> Math.min(2, spear.candidates(ctx).size()), (ctx, chosen) -> {
                            chosen.forEach(ctx::discard);
                            ctx.setCostValue(chosen.size());
                        }))
                .target(spear)
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Spellbreaker — send an "Ice Barrier" from hand: no Spell Cards until the End Phase of your next turn.
        add(r, 73061465L,
                on("seal", IGNITION).oncePerTurn()
                        .condition(DrevScriptsD::sourceUp)
                        .cost(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> mine(ctx, ZoneType.HAND, DrevScriptsD::ice), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                        .resolve(ctx -> {
                            if (!sourceUp(ctx)) return;
                            int turn = ctx.state().turnNumber();
                            ctx.setCardCounter(ctx.source(), "seal", turn + (ctx.state().turnPlayer() == ctx.controller() ? 2 : 1));
                        }),
                on("silence", CONTINUOUS).restriction(RestrictionKind.CARD_CANNOT_BE_ACTIVATED,
                        (ctx, c) -> c.data.isSpell() && ctx.cardCounter(ctx.source(), "seal") >= ctx.state().turnNumber()));

        // General Grunard — one additional Normal Summon of an "Ice Barrier" monster each turn.
        add(r, 9056100L, on("drill", CONTINUOUS).restriction(RestrictionKind.EXTRA_NORMAL_SUMMON, (ctx, c) -> ice(c)));
    }

    private static int onField(EffectContext ctx, int p) {
        return (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == p).count();
    }

    private static List<CardInstance> myFaceUp(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.controller() && c.isFaceUp()).toList();
    }

    // ------------------------------------------------------------------ Psychic

    private static void psychics(CardScriptRegistry r) {
        // Final Psychic Ogre — destroys by battle: pay 800 to add 1 Psychic from GY.
        add(r, 87622767L, on("recall", TRIGGER).optional().allowedInDamageStep()
                .when(DrevScriptsD::destroyedOpponentMonster)
                .cost(Cost.payLp(800))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Psychic Nightmare — call the type of 1 random card in the opponent's hand: +1000 ATK if right.
        add(r, 7582066L, on("guess", IGNITION).oncePerTurn()
                .condition(ctx -> sourceUp(ctx) && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                    if (hand.isEmpty()) return;
                    int call = ctx.chooseOption(ctx.controller(), "ygocraft.select.call_card_type",
                            List.of("ygocraft.option.card_monster", "ygocraft.option.card_spell", "ygocraft.option.card_trap"));
                    CardInstance shown = hand.get(ctx.randomIndex(hand.size()));
                    ctx.reveal(shown);
                    int type = shown.data.isMonster() ? 0 : shown.data.isSpell() ? 1 : 2;
                    if (type == call && sourceUp(ctx)) ctx.modifyStatsUntil(ctx.source(), 1000, 0, ctx.state().turnPlayer() == ctx.controller()
                            ? EffectContext.Until.END_OF_NEXT_TURN : EffectContext.Until.END_OF_TURN);
                }));
    }
}
