package com.ygocraft.cards.rgbt;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Raging Battle, lot B (et le Structure Deck Spellcaster's Command). */
final class RgbtScriptsB {
    private RgbtScriptsB() {}

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder self(String key, RestrictionKind kind) {
        return on(key, CONTINUOUS).restriction(kind, Filters.self());
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean blackwing(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Blackwing"); }

    private static long myWings(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && blackwing(c)).count();
    }

    private static List<CardInstance> handSpells(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c != ctx.source() && ctx.isSpellCard(c)).toList();
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    private static boolean normally(DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean normalSummonedSelf(EffectContext ctx, DuelEvent e) { return summonedSelf(ctx, e) && normally(e); }

    private static boolean counterOnField(EffectContext ctx) { return !holders(ctx).isEmpty(); }

    private static List<CardInstance> holders(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> up(c) && MfcScripts.spellCounters(ctx, c) > 0).toList();
    }

    /** Monstre « Blackwing » à moi qui attaque ou est attaqué. */
    private static CardInstance wingInBattle(EffectContext ctx) {
        return Stream.of(ctx.attacker(), ctx.attackTarget())
                .filter(c -> c != null && up(c) && c.controller() == ctx.controller() && blackwing(c)).findFirst().orElse(null);
    }

    private static boolean normalTrap(CardInstance c) { return c.data.isTrap() && c.data.trapType() == TrapType.NORMAL; }

    private static List<CardInstance> featherTraps(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).graveyard().stream().filter(c -> normalTrap(c) && ctx.canCopyTrap(c)).toList();
    }

    private static List<CardInstance> handWings(EffectContext ctx) {
        return me(ctx).hand().stream().filter(RgbtScriptsB::blackwing).toList();
    }

    static void register(CardScriptRegistry r) {
        // Endymion, the Master Magician
        CardFilter graveSpell = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && ctx.isSpellCard(c);
        add(r, 40732515L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> true),
                self("from_gy", RestrictionKind.PROCEDURE_ALSO_FROM_GRAVEYARD),
                on("pay", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_REMOVES_SIX_SPELL_COUNTERS,
                        (ctx, c) -> Filters.hasName(c, "Magical Citadel of Endymion")),
                on("recover", TRIGGER)
                        .when((ctx, e) -> summonedSelf(ctx, e) && ctx.summonedByOwnProcedure(ctx.source()))
                        .target(Targeting.exactly(1, graveSpell))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                on("destroy", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.discard_cost", RgbtScriptsB::handSpells, 1,
                                (ctx, chosen) -> ctx.discard(chosen.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Disenchanter
        CardFilter fieldSpell = Filters.spellTrapOnField().and((ctx, c) -> c.isFaceUp() && ctx.isSpellCard(c));
        add(r, 76137614L, on("disenchant", IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()) && counterOnField(ctx))
                .target(Targeting.exactly(1, fieldSpell))
                .resolve(ctx -> {
                    List<CardInstance> from = holders(ctx);
                    if (from.isEmpty()) return;
                    CardInstance h = from.size() == 1 ? from.getFirst()
                            : ctx.select("ygocraft.select.spell_counter_from", from, 1, 1).getFirst();
                    CardInstance t = ctx.target(0);
                    boolean valid = ctx.isStillValidTarget(t) && t.isFaceUp();
                    MfcScripts.removeSpellCounters(ctx, h, 1);
                    if (valid) ctx.returnToHand(t);
                }));

        // Defender, the Magical Knight
        add(r, 2525268L,
                on("charge", TRIGGER).when(RgbtScriptsB::normalSummonedSelf)
                        .resolve(ctx -> { if (up(ctx.source())) MfcScripts.placeSpellCounter(ctx, ctx.source()); }),
                self("guard", RestrictionKind.SPELLCASTERS_SAVED_BY_SPELL_COUNTERS));

        // Summoner Monk
        CardFilter level4 = (ctx, c) -> c.data.isMonster() && c.data.monster().level() == 4 && ctx.canBeSpecialSummoned(c);
        add(r, 423585L,
                self("no_tribute", RestrictionKind.CANNOT_BE_TRIBUTED),
                on("kneel", TRIGGER)
                        .when((ctx, e) -> summonedSelf(ctx, e) && (normally(e) || e instanceof DuelEvent.Summoned s && s.type() == SummonType.FLIP))
                        .resolve(ctx -> {
                            if (up(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                                ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0
                                && me(ctx).deck().stream().anyMatch(c -> level4.test(ctx, c)))
                        .cost(Cost.choose("ygocraft.select.discard_cost", RgbtScriptsB::handSpells, 1,
                                (ctx, chosen) -> ctx.discard(chosen.getFirst())))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(c -> level4.test(ctx, c)).toList();
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m)))
                                ctx.forbidAttackUntilTurn(ctx.state().card(m.uid), ctx.state().turnNumber());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Magical Citadel of Endymion
        r.register(new SimpleScript(39910367L, List.of(
                on("activate", CARD_ACTIVATION).build(),
                MfcScripts.spellCounterCharger(),
                self("shield", RestrictionKind.SPELL_COUNTER_INSTEAD_OF_DESTRUCTION).build(),
                on("inherit", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || d.uid() == ctx.source().uid) return;
                    CardInstance c = ctx.state().card(d.uid());
                    int n = c == null || c.zone().isOnField() ? 0 : ctx.previousCardCounter(c, MfcScripts.SPELL_COUNTER);
                    if (n > 0) ctx.setCardCounter(ctx.source(), MfcScripts.SPELL_COUNTER,
                            MfcScripts.spellCounters(ctx, ctx.source()) + n);
                }).build())));

        // Spell Power Grasp
        java.util.function.Predicate<CardInstance> grasp = c -> Filters.hasName(c, "Spell Power Grasp");
        add(r, 75014062L, on("activate", CARD_ACTIVATION).hardOncePerTurn()
                .target(Targeting.exactly(1, (ctx, c) -> MfcScripts.canTakeSpellCounter(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !MfcScripts.canTakeSpellCounter(ctx, t)) return;
                    List<CardInstance> copies = me(ctx).deck().stream().filter(grasp).toList();
                    List<CardInstance> picked = copies.isEmpty() ? copies : ctx.select("ygocraft.select.search_deck", copies, 0, 1);
                    MfcScripts.placeSpellCounter(ctx, t);
                    if (picked.isEmpty()) return;
                    ctx.then();
                    ctx.returnToHand(picked.getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Blackwing - Shura the Blue Flame
        CardFilter wing1500 = (ctx, c) -> blackwing(c) && c.data.monster().atk() <= 1500 && ctx.canBeSpecialSummoned(c);
        add(r, 58820853L, on("flame", TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return false;
                    CardInstance v = ctx.state().card(d.uid());
                    return v != null && v.owner == ctx.opponent() && v.zone() == ZoneType.GRAVEYARD && up(ctx.source())
                            && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(x -> x.uid == d.uid());
                })
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && me(ctx).deck().stream().anyMatch(c -> wing1500.test(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> wing1500.test(ctx, c)).toList();
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m))) ctx.negateEffects(ctx.state().card(m.uid));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Blackwing - Blizzard the Far North
        CardFilter lowWing = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && blackwing(c)
                && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c);
        add(r, 22835145L,
                self("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED),
                on("call", TRIGGER).optional().specialSummons().when(RgbtScriptsB::normalSummonedSelf)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, lowWing))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)))
                                ctx.specialSummon(ctx.target(0), ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Blackwing - Kalut the Moon Shadow
        add(r, 85215458L, on("shadow", QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().battleStep() == BattleStep.DAMAGE
                        && ctx.damageNotYetCalculated() && wingInBattle(ctx) != null)
                .cost(Cost.sending(Cost.of(ctx -> true, ctx -> {
                    ctx.setCostValue(wingInBattle(ctx).uid);
                    ctx.sendToGraveyard(ctx.source());
                })))
                .resolve(ctx -> {
                    CardInstance m = ctx.state().card(ctx.costValue());
                    if (m != null && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp())
                        ctx.modifyStatsUntil(m, 1400, 0, EffectContext.Until.END_OF_TURN);
                }));

        // Blackwing - Elphin the Raven
        add(r, 11613567L,
                on("swift", CONTINUOUS).restriction(RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> myWings(ctx) > 0),
                on("gust", TRIGGER).optional().when(RgbtScriptsB::normalSummonedSelf)
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.changePosition(t,
                                    t.position().isDefense() ? BattlePosition.FACE_UP_ATTACK : BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Blackwing Armed Wing
        add(r, 76913983L,
                self("pierce", RestrictionKind.PIERCING),
                on("armed", CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.state().battleStep() == BattleStep.DAMAGE
                        && ctx.attacker() == ctx.source() && ctx.attackTarget() != null && ctx.attackTarget().position() != null
                        && ctx.attackTarget().position().isDefense() ? 500 : 0, ctx -> 0));

        // Black Whirlwind
        add(r, 91351370L, on("activate", CARD_ACTIVATION), on("whirl", TRIGGER).optional()
                .when((ctx, e) -> {
                    if (!up(ctx.source()) || !normally(e)) return false;
                    CardInstance m = ctx.state().card(((DuelEvent.Summoned) e).uid());
                    return m != null && m.controller() == ctx.controller() && up(m) && blackwing(m);
                })
                .condition(ctx -> up(ctx.source()) && me(ctx).deck().stream().anyMatch(c -> blackwing(c) && c.data.monster().atk() < summonedAtk(ctx)))
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(summonedAtk(ctx))))
                .resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    List<CardInstance> found = me(ctx).deck().stream()
                            .filter(c -> blackwing(c) && c.data.monster().atk() < ctx.costValue()).toList();
                    if (!found.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Delta Crow - Anti Reverse
        CardFilter foeSet = (ctx, c) -> Filters.spellTrapOnField().test(ctx, c) && !c.isFaceUp() && c.controller() == ctx.opponent();
        add(r, 59839761L, on("activate", CARD_ACTIVATION).destroysSpellTraps(ctx -> true).fromHand()
                .condition(ctx -> (ctx.source().zone() == ZoneType.HAND ? myWings(ctx) == 3 : myWings(ctx) > 0)
                        && ctx.state().allCards().stream().anyMatch(c -> foeSet.test(ctx, c)))
                .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream().filter(c -> foeSet.test(ctx, c)).distinct().toList())));
        // Fake Feather
        // shortcut: les catégories « détruit / pioche / Invoque » sont déclarées quel que soit le Piège copié (pas les dommages,
        // lus sur lui) ; à lire aussi sur lui si une carte qui y répond (Muko) devient jouée avec Fake Feather.
        add(r, 22628574L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER).drawsCards().specialSummons()
                .inflictsDamage((ctx, p) -> ctx.trapThreatensDamage(ctx.state().card(ctx.costValue()), p))
                .cost(Cost.sending(Cost.chooseSet("ygocraft.select.feather",
                        ctx -> Stream.concat(handWings(ctx).stream(), featherTraps(ctx).stream()).toList(), 2,
                        ctx -> !handWings(ctx).isEmpty() && !featherTraps(ctx).isEmpty(),
                        (ctx, chosen) -> chosen.stream().filter(RgbtScriptsB::blackwing).count() == 1
                                && chosen.stream().filter(RgbtScriptsB::normalTrap).count() == 1,
                        (ctx, chosen) -> {
                            ctx.setCostValue(chosen.stream().filter(RgbtScriptsB::normalTrap).findFirst().orElseThrow().uid);
                            chosen.stream().filter(RgbtScriptsB::blackwing).forEach(ctx::sendToGraveyard);
                        })))
                .target(Targeting.copying(ctx -> ctx.trapTargeting(ctx.state().card(ctx.costValue()))))
                .resolve(ctx -> ctx.copyTrap(ctx.state().card(ctx.costValue()))));

        // Calming Magic
        add(r, 51773900L, on("activate", CARD_ACTIVATION).condition(EffectContext::atStartOfMainPhase1)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.NO_SUMMONS, (c2, c) -> true)));
    }

    private static int summonedAtk(EffectContext ctx) {
        return ctx.triggerEvents().stream().filter(RgbtScriptsB::normally).map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                .filter(m -> m != null && m.controller() == ctx.controller() && blackwing(m)).mapToInt(ctx::effectiveAtk).findFirst().orElse(0);
    }
}
