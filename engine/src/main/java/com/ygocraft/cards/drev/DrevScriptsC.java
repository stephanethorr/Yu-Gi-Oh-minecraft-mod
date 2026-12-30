package com.ygocraft.cards.drev;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Duelist Revolution, lot C : Fabled, Ally of Justice, Liberty at Last! */
final class DrevScriptsC {
    private DrevScriptsC() {}

    private static boolean fabled(CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "Fabled");
    }

    private static boolean ally(CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "Ally of Justice");
    }

    private static boolean inGrave(EffectContext ctx) {
        return ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static boolean discardedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDiscarded d && d.uid() == ctx.source().uid && inGrave(ctx);
    }

    private static List<CardInstance> hand(EffectContext ctx) {
        return me(ctx).hand();
    }

    private static boolean isTuner(EffectContext ctx, CardInstance c) {
        return c.data.monster().isTuner() || ctx.cardCounter(c, EffectContext.TUNER_COUNTER) > 0;
    }

    private static int faceUpTuners(EffectContext ctx) {
        return (int) ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && isTuner(ctx, c)).count();
    }

    private static List<CardInstance> foeSpellTraps(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).spellTraps().stream().toList();
    }

    private static boolean foeLightUp(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.LIGHT));
    }

    /** Uid + 1 du monstre face verso que la source attaque (retenu à la déclaration). */
    private static com.ygocraft.engine.effect.EffectDefinition.Builder noteFaceDownTarget() {
        return on("note", CONTINUOUS).onEvent((ctx, e) -> {
            if (!(e instanceof DuelEvent.AttackDeclared a) || a.attackerUid() != ctx.source().uid) return;
            CardInstance t = a.targetUid() < 0 ? null : ctx.state().card(a.targetUid());
            ctx.setCardCounter(ctx.source(), "facedown", t != null && !t.isFaceUp() ? t.uid + 1 : 0);
        });
    }

    static void register(CardScriptRegistry r) {
        fabled(r);
        allies(r);
        others(r);
    }

    private static void fabled(CardScriptRegistry r) {
        // Fabled Raven — « and if you do » : la défausse fait partie de l'effet, pas un coût.
        add(r, 47217354L, on("raven", IGNITION).oncePerTurn().makesDiscard()
                .condition(ctx -> monsterUp(ctx.source()) && !hand(ctx).isEmpty())
                .resolve(ctx -> {
                    if (hand(ctx).isEmpty()) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.discard_cost", List.copyOf(hand(ctx)), 1, hand(ctx).size());
                    chosen.forEach(ctx::discard);
                    CardInstance me = ctx.source();
                    if (!monsterUp(me)) return;
                    ctx.changeLevelThisTurn(me, chosen.size());
                    ctx.modifyStatsUntil(me, 400 * chosen.size(), 0, EffectContext.Until.END_OF_TURN);
                }));

        // Fabled Lurrie
        add(r, 97651498L, on("back", TRIGGER).allowedInDamageStep().specialSummons()
                .when(DrevScriptsC::discardedSelf)
                .condition(ctx -> inGrave(ctx) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (inGrave(ctx) && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }));

        // Fabled Grimro
        CardFilter otherThanGrimro = (ctx, c) -> fabled(c) && !Filters.hasName(c, "Fabled Grimro");
        add(r, 24040093L, on("grimro", IGNITION).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND
                        && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && fabled(c))
                        && !deck(ctx, otherThanGrimro).isEmpty())
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> search(ctx, otherThanGrimro)));

        // Fabled Gallabas — DEF comparée à l'ATK de cette carte ; une carte face verso n'a pas de DEF connue.
        CardFilter weaker = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() && c.isFaceUp()
                && ctx.effectiveDef(c) <= ctx.effectiveAtk(ctx.source());
        add(r, 60434101L, on("gallabas", IGNITION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                .target(Targeting.exactly(1, weaker))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.effectiveDef(t) <= ctx.effectiveAtk(ctx.source())) ctx.destroy(t);
                }));

        // Fabled Kushano
        CardFilter otherThanKushano = (ctx, c) -> fabled(c) && !Filters.hasName(c, "Fabled Kushano");
        add(r, 97439806L, on("grave_kushano", IGNITION)
                .condition(DrevScriptsC::inGrave)
                .cost(Cost.choose("ygocraft.select.discard_cost",
                        ctx -> hand(ctx).stream().filter(c -> otherThanKushano.test(ctx, c)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> { if (inGrave(ctx)) ctx.returnToHand(ctx.source()); }));

        // Fabled Valkyrus
        add(r, 54048462L, on("valkyrus", IGNITION).oncePerTurn().drawsCards()
                .condition(ctx -> monsterUp(ctx.source()) && !me(ctx).deck().isEmpty())
                .cost(Cost.choose("ygocraft.select.discard_cost",
                        ctx -> hand(ctx).stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Fabled Urustos
        add(r, 73040500L, on("rally", CONTINUOUS).scalingAura(
                (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && fabled(c) && hand(ctx).size() <= 2,
                ctx -> 400, ctx -> 0));

        // Fabled Krus
        CardFilter low = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c != ctx.source() && fabled(c)
                && c.data.monster().hasLevel() && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c);
        add(r, 19439119L, on("krus", TRIGGER).allowedInDamageStep().specialSummons()
                .when(DrevScriptsC::discardedSelf)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, low))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Fabled Topi — « 2 or more cards in their hand than you do » : 2 de plus au moins.
        CardFilter foeSpell = (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent() && foeSpellTraps(ctx).contains(c);
        add(r, 46833854L, on("topi", IGNITION).destroysSpellTraps(ctx -> true)
                .condition(ctx -> monsterUp(ctx.source())
                        && ctx.state().player(ctx.opponent()).hand().size() - hand(ctx).size() >= 2)
                .cost(Cost.chooseSet("ygocraft.select.reveal_cost",
                        ctx -> hand(ctx).stream().filter(DrevScriptsC::fabled).toList(), 1,
                        ctx -> ctx.canBeTributed(ctx.source()) && hand(ctx).stream().anyMatch(DrevScriptsC::fabled),
                        (ctx, chosen) -> true,
                        (ctx, chosen) -> { chosen.forEach(ctx::reveal); ctx.tribute(ctx.source()); }))
                .target(Targeting.exactly(2, foeSpell))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Fabled Soulkius — 2 cartes envoyées (pas défaussées), jamais un autre Soulkius.
        add(r, 72328962L, on("grave_soulkius", IGNITION).specialSummons()
                .condition(ctx -> inGrave(ctx) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.choose("ygocraft.select.send_cost",
                        ctx -> hand(ctx).stream().filter(c -> !Filters.hasName(c, "Fabled Soulkius")).toList(), 2,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .resolve(ctx -> {
                    if (inGrave(ctx) && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }));

        // Fabled Miztoji
        CardFilter nonTuner = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && fabled(c) && !isTuner(ctx, c);
        add(r, 8316661L, on("miztoji", IGNITION).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .target(Targeting.exactly(1, nonTuner))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.setCardCounter(t, EffectContext.TUNER_COUNTER, 1);
                }));

        // Fabled Leviathan — Synchro (matériels lus par MaterialRules)
        CardFilter inMyGrave = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && fabled(c)
                && !c.data.isExtraDeck();
        add(r, 39477584L, on("leviathan", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .condition(DrevScriptsC::inGrave)
                .target(new Targeting(1, 3, inMyGrave))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));

        // Fabled Dyf — « those monster(s) » : retenus au moment du déclenchement.
        add(r, 86840720L, on("dyf", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> monsterUp(ctx.source()) && fromHandToMyGrave(ctx, e))
                .condition(ctx -> monsterUp(ctx.source()) && !dyfCandidates(ctx).isEmpty())
                .cost(Cost.tributeSelf())
                .target(Targeting.exactly(1, (ctx, c) -> dyfCandidates(ctx).contains(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Fabled Ashenveil — une fois par combat, au calcul des dommages.
        add(r, 12235475L, on("ashenveil", QUICK).allowedInDamageStep()
                .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION
                        && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source())
                        && ctx.cardCounter(ctx.source(), "ashenveil") != battleKey(ctx))
                .cost(Cost.choose("ygocraft.select.send_cost", ctx -> List.copyOf(hand(ctx)), 1, (ctx, chosen) -> {
                    ctx.setCardCounter(ctx.source(), "ashenveil", battleKey(ctx));
                    chosen.forEach(ctx::sendToGraveyard);
                }))
                .resolve(ctx -> {
                    if (monsterUp(ctx.source()))
                        ctx.modifyStatsUntil(ctx.source(), 600, 0, EffectContext.Until.END_OF_DAMAGE_STEP);
                }));

        // Fabled Oltro — le coût ne peut pas emporter le seul monstre à Invoquer.
        CardFilter level3 = (ctx, c) -> fabled(c) && c.data.monster().level() == 3;
        add(r, 49633574L, on("oltro", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeMonsterZone() >= 0)
                .cost(Cost.choose("ygocraft.select.send_cost",
                        ctx -> hand(ctx).stream().filter(c -> summonable(ctx, hand(ctx), level3).stream().anyMatch(o -> o != c)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .resolve(ctx -> summonOne(ctx, summonable(ctx, hand(ctx), level3))));

        // Fabled Ragin
        add(r, 47395382L, on("ragin", TRIGGER).optional().canMissTiming().drawsCards()
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                .condition(ctx -> hand(ctx).size() < 2 && !me(ctx).deck().isEmpty())
                .resolve(ctx -> { if (hand(ctx).size() < 2) ctx.draw(ctx.controller(), 2 - hand(ctx).size()); }));
    }

    private static boolean fromHandToMyGrave(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.HAND || m.to() != ZoneType.GRAVEYARD) return false;
        CardInstance c = ctx.state().card(m.uid());
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && fabled(c);
    }

    private static List<CardInstance> dyfCandidates(EffectContext ctx) {
        return ctx.triggerEvents().stream().filter(e -> fromHandToMyGrave(ctx, e))
                .map(e -> ctx.state().card(((DuelEvent.CardMoved) e).uid()))
                .filter(c -> ctx.canBeSpecialSummonedWithout(c, ctx.source())).distinct().toList();
    }

    private static int battleKey(EffectContext ctx) {
        return ctx.attacker() == null ? 0 : ctx.state().turnNumber() * 100000 + ctx.attacker().uid;
    }

    private static void allies(CardScriptRegistry r) {
        // Ally of Justice Cyclone Creator — exactement autant de cartes que de Syntoniseurs face recto.
        add(r, 45586855L, on("cyclone", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && faceUpTuners(ctx) > 0)
                .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                .target(new Targeting(1, 10, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                        .withSetRule((ctx, s) -> s.size() == faceUpTuners(ctx)))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));

        // Ally of Justice Nullfier — les monstres LUMIÈRE qui l'ont combattue sont annulés à partir d'après le calcul.
        add(r, 76650663L, on("nullify", CONTINUOUS).onEvent(com.ygocraft.engine.effect.EffectParts.EventListener
                .alsoJustSentToGraveyard((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p)) return;
                    if (p.timing() == DamageStepTiming.BEFORE_CALCULATION) {
                        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                        CardInstance foe = a == ctx.source() ? t : t == ctx.source() ? a : null;
                        ctx.setCardCounter(ctx.source(), "nullfier",
                                foe != null && ctx.hasAttribute(foe, Attribute.LIGHT) ? foe.uid + 1 : 0);
                    } else if (p.timing() == DamageStepTiming.AFTER_CALCULATION) {
                        int uid = Math.max(ctx.cardCounter(ctx.source(), "nullfier"), ctx.previousCardCounter(ctx.source(), "nullfier"));
                        CardInstance foe = uid == 0 ? null : ctx.state().card(uid - 1);
                        if (foe != null) ctx.negateEffectsAnywhere(foe);
                    }
                })));

        // Ally of Justice Searcher
        add(r, 3648368L, on("searcher", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                        && c.position() == BattlePosition.FACE_DOWN_DEFENSE))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.position() == BattlePosition.FACE_DOWN_DEFENSE)
                        ctx.flipWithoutEffect(t, BattlePosition.FACE_UP_ATTACK);
                }));

        // Ally of Justice Enemy Catcher
        CardFilter set = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                && c.position() == BattlePosition.FACE_DOWN_DEFENSE;
        add(r, 45033006L, on("catch", TRIGGER).optional().canMissTiming()
                .when(com.ygocraft.cards.special.SpecialScripts10C::normalSummonedSelf)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, set))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.takeControl(t, EffectContext.Until.END_OF_TURN);
                }));

        // Ally of Justice Thunder Armor
        add(r, 71438011L,
                on("no_ss", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()),
                on("pierce", CONTINUOUS).restriction(RestrictionKind.PIERCING,
                        (ctx, c) -> c.controller() == ctx.controller() && ally(c)));

        // Ally of Justice Cosmic Gateway
        add(r, 8822710L, on("procedure", CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.opponent()).monsters().size() >= 2 && foeLightUp(ctx)));

        // Ally of Justice Field Marshal
        add(r, 69461394L,
                on("only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                noteFaceDownTarget(),
                on("marshal", TRIGGER).allowedInDamageStep().drawsCards()
                        .when((ctx, e) -> killed(ctx, e)
                                && ((DuelEvent.CardDestroyed) e).uid() + 1 == ctx.cardCounter(ctx.source(), "facedown"))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Ally of Justice Reverse Break
        add(r, 55982698L,
                on("light", CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> ctx.state().monstersOnField()
                        .stream().noneMatch(m -> m.isFaceUp() && ctx.hasAttribute(m, Attribute.LIGHT))),
                on("break", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                                && ctx.attacker() == ctx.source() && ctx.attackTarget() != null && !ctx.attackTarget().isFaceUp())
                        .resolve(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            if (t != null && t.zone() == ZoneType.MONSTER_ZONE && !t.isFaceUp()) ctx.destroy(t);
                        }));

        // Ally of Justice Unlimiter
        add(r, 82377606L, on("unlimit", IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE)
                .cost(Cost.tributeSelf())
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && c != ctx.source() && ally(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.setOriginalAtk(t, 2 * ctx.originalAtk(t), EffectContext.Until.END_OF_TURN);
                }));

        // Ally of Justice Omni-Weapon — la carte piochée est Invocable à la révélation.
        add(r, 45450218L, on("omni", TRIGGER).allowedInDamageStep().drawsCards().specialSummons()
                .when((ctx, e) -> killed(ctx, e) && ctx.hasAttribute(ctx.state().card(((DuelEvent.CardDestroyed) e).uid()), Attribute.LIGHT))
                .resolve(ctx -> {
                    if (me(ctx).deck().isEmpty()) { ctx.draw(ctx.controller(), 1); return; }
                    ctx.draw(ctx.controller(), 1);
                    ctx.andThen(next -> {
                        List<CardInstance> hand = next.state().player(next.controller()).hand();
                        if (hand.isEmpty()) return;
                        CardInstance drawn = hand.getLast();
                        if (!drawn.data.isMonster() || !next.hasAttribute(drawn, Attribute.DARK) || drawn.data.monster().level() > 4
                                || next.state().player(next.controller()).freeMonsterZone() < 0 || !next.canBeSpecialSummoned(drawn)) return;
                        if (next.select("ygocraft.select.special_summon", List.of(drawn), 0, 1).isEmpty()) return;
                        BattlePosition pos = next.choosePosition(drawn);
                        next.reveal(drawn);
                        next.specialSummon(drawn, next.controller(), pos);
                    });
                }));

        // Ally of Justice Quarantine
        add(r, 72845813L, on("quarantine", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                (ctx, c) -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)));

        // Ally of Justice Cycle Reader
        add(r, 8233522L, on("cycle", QUICK).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.discard(ctx.source())))
                .target(new Targeting(1, 2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()
                        && c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::banish)));

        decisiveArmor(r);
    }

    private static void decisiveArmor(CardScriptRegistry r) {
        com.ygocraft.engine.effect.EffectParts.Condition open = ctx -> monsterUp(ctx.source()) && foeLightUp(ctx)
                && !ctx.usedThisTurn("decisive");
        CardFilter foeSet = (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent() && !c.isFaceUp();
        add(r, 9888196L,
                on("armor#set", IGNITION).threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(open)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedThisTurn("decisive")))
                        .target(Targeting.exactly(1, foeSet))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.destroy(t);
                        }),
                on("armor#wipe", IGNITION).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> open.test(ctx) && !foeSpellTraps(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.send_cost", ctx -> List.copyOf(hand(ctx)), 1, (ctx, chosen) -> {
                            ctx.markUsedThisTurn("decisive");
                            chosen.forEach(ctx::sendToGraveyard);
                        }))
                        .resolve(ctx -> ctx.destroyAll(foeSpellTraps(ctx))),
                on("armor#hand", IGNITION).inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> open.test(ctx) && !hand(ctx).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> !hand(ctx).isEmpty(), ctx -> {
                            ctx.markUsedThisTurn("decisive");
                            List.copyOf(hand(ctx)).forEach(ctx::sendToGraveyard);
                        }), ctx -> hand(ctx)))
                        .resolve(ctx -> {
                            List<CardInstance> theirs = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                            if (theirs.isEmpty()) return;
                            ctx.selectRevealed("ygocraft.select.look", theirs, 0, 1);
                            List<CardInstance> light = theirs.stream()
                                    .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)).toList();
                            int total = light.stream().mapToInt(c -> Math.max(0, c.data.monster().atk())).sum();
                            light.forEach(ctx::sendToGraveyard);
                            if (total > 0) ctx.inflictDamage(ctx.opponent(), total);
                        }));
    }

    private static void others(CardScriptRegistry r) {
        // Liberty at Last!
        add(r, 72022087L, on("activate", CARD_ACTIVATION).speed(com.ygocraft.engine.card.SpellSpeed.TWO).allowedInDamageStep()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                        && ctx.state().card(d.uid()) != null && ctx.state().card(d.uid()).zone() == ZoneType.GRAVEYARD
                        && ctx.controllerWhenItLeftTheField(ctx.state().card(d.uid())) == ctx.controller()))
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList()
                        .forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))));
    }
}
