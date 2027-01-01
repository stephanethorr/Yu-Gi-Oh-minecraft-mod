package com.ygocraft.cards.shvi;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StandbyDuty;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Shining Victories, lot C : Amorphage, Dinomist Spinos / Eruption et divers. */
final class ShviScriptsC {
    private ShviScriptsC() {}

    private static final String FLIPPED = "amorph_flipped", JUNK_LEVEL = "ygocraft.select.level_change";

    static void register(CardScriptRegistry r) {
        amorphages(r);
        dracos(r);
        dinomists(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean pendulum(CardInstance c) { return c.data.isMonster() && c.data.monster().isPendulum(); }

    private static boolean amorphage(CardInstance c) { return Filters.isArchetype(c, "Amorphage"); }

    private static boolean inScale(EffectContext ctx) { return me(ctx).pendulumScales().contains(ctx.source()); }

    /** Échelle Amorphage : « While you control an "Amorphage" monster ». */
    private static boolean amorphScale(EffectContext ctx) {
        return inScale(ctx) && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && amorphage(c));
    }

    private static List<CardInstance> deck(EffectContext ctx, Predicate<CardInstance> p) { return me(ctx).deck().stream().filter(p).toList(); }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.shuffleDeck(ctx.controller());
    }

    private static int amorphageCards(EffectContext ctx) {
        return (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp() && amorphage(c)).count();
    }

    // ------------------------------------------------------------------ Amorphage

    private static void amorphages(CardScriptRegistry r) {
        CardFilter notAmorphMonster = (ctx, c) -> amorphScale(ctx) && !amorphage(c);
        // Gluttony / Lechery / Greed / Envy / Wrath / Pride : verrou ED seulement après Invocation Pendule ou retournement
        card(r, 34522216L, upkeep(), flipMark(), extraLock(true), extraLockFoe(true),
                on("pend_gluttony", EffectType.CONTINUOUS).restriction(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, notAmorphMonster));
        card(r, 70917315L, upkeep(), flipMark(), extraLock(true), extraLockFoe(true),
                on("pend_lechery", EffectType.CONTINUOUS).restriction(RestrictionKind.SPELL_ACTIVATIONS_FORBIDDEN, notAmorphMonster));
        card(r, 7305060L, upkeep(), flipMark(), extraLock(true), extraLockFoe(true),
                on("pend_greed", EffectType.CONTINUOUS).restriction(RestrictionKind.TRAP_ACTIVATIONS_FORBIDDEN, notAmorphMonster));
        card(r, 33300669L, upkeep(), flipMark(), extraLock(true), extraLockFoe(true),
                on("pend_envy", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_CHAIN_LINK_TWO, (ctx, c) -> amorphScale(ctx)));
        card(r, 79794767L, upkeep(), flipMark(), extraLock(true), extraLockFoe(true),
                on("pend_wrath", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TRIBUTED,
                        (ctx, c) -> c.data.isMonster() && notAmorphMonster.test(ctx, c)));
        card(r, 6283472L, upkeep(), flipMark(), extraLock(true), extraLockFoe(true),
                on("pend_pride", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_EFFECT_DAMAGE_AT_ALL, (ctx, c) -> amorphScale(ctx)));
        // Sloth / Goliath : le verrou ED est permanent
        card(r, 32687071L, upkeep(), extraLock(false), extraLockFoe(false),
                on("pend_sloth", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_DECK_ADDS, (ctx, c) -> amorphScale(ctx)));
        // EDOPro : un Amorphage détruit en même temps ne compte déjà plus
        CardFilter goliath = (ctx, c) -> !amorphage(c) && inScale(ctx) && me(ctx).monsters().stream()
                .anyMatch(m -> m.isFaceUp() && amorphage(m) && !ctx.leavingTogether(m));
        card(r, 69072185L, upkeep(), extraLock(false), extraLockFoe(false),
                on("pend_goliath", EffectType.CONTINUOUS).restriction(RestrictionKind.BANISH_INSTEAD, goliath),
                on("pend_goliath_scales", EffectType.CONTINUOUS).restriction(RestrictionKind.BANISH_SCALES_INSTEAD, goliath));
    }

    /** Standby Phase : Sacrifiez 1 monstre ou détruisez cette carte (sans maillon). */
    private static EffectDefinition.Builder upkeep() {
        return on("pend_upkeep", EffectType.CONTINUOUS).onEvent(new StandbyDuty(ctx -> {
            List<CardInstance> pool = me(ctx).monsters().stream().filter(ctx::canBeTributed).toList();
            if (!pool.isEmpty() && ctx.chooseOption(ctx.controller(), "ygocraft.select.amorphage_upkeep",
                    List.of("ygocraft.option.tribute", "ygocraft.option.destroy_card")) == 0) {
                ctx.tribute(ctx.select("ygocraft.select.tribute", pool, 1, 1).getFirst());
            } else {
                ctx.destroy(ctx.source());
            }
        }));
    }

    private static EffectDefinition.Builder flipMark() {
        return on("flip_mark", EffectType.CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
            boolean flipped = e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP
                    || e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null
                    && !p.from().isFaceUp() && p.position().isFaceUp();
            if (flipped) ctx.setCardCounter(ctx.source(), FLIPPED, 1);
        }));
    }

    private static CardFilter extraBarred(boolean needsMark) {
        return (ctx, c) -> c.zone() == ZoneType.EXTRA_DECK && !amorphage(c) && up(ctx.source())
                && (!needsMark || ctx.wasPendulumSummoned(ctx.source()) || ctx.cardCounter(ctx.source(), FLIPPED) == 1);
    }

    private static EffectDefinition.Builder extraLock(boolean needsMark) {
        return on("extra_lock", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, extraBarred(needsMark));
    }

    private static EffectDefinition.Builder extraLockFoe(boolean needsMark) {
        return on("extra_lock_foe", EffectType.CONTINUOUS).restriction(RestrictionKind.OPPONENT_SPECIAL_SUMMON_BLOCKED, extraBarred(needsMark));
    }

    // ------------------------------------------------------------------ Dracoverlords et cartes « Amorphage »

    private static void dracos(CardScriptRegistry r) {
        // Lector Pendulum, the Dracoverlord
        card(r, 7127502L,
                on("pend_lector", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATES_EFFECTS,
                        (ctx, c) -> inScale(ctx) && up(c) && pendulum(c) && c.controller() != ctx.controller()),
                on("lector_strike", EffectType.TRIGGER).allowedInDamageStep().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                                && battledPendulum(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance other = battledPendulum(ctx);
                            if (other != null && up(ctx.source())) ctx.destroyAll(List.of(other, ctx.source()));
                        }));
        // Amorphactor Pain, the Imagination Dracoverlord
        card(r, 98287529L,
                on("pain_skip", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.RITUAL
                            && !ctx.skipsNextPhase(ctx.opponent(), Phase.MAIN1))
                        ctx.skipNextPhase(ctx.opponent(), Phase.MAIN1);
                }),
                on("pain_mute", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATES_EFFECTS,
                        (ctx, c) -> up(ctx.source()) && up(c) && c.data.isExtraDeck()),
                on("pain_search", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !deck(ctx, ShviScriptsC::overlord).isEmpty())
                        .resolve(ctx -> search(ctx, deck(ctx, ShviScriptsC::overlord))));
        // Amorphous Persona (Terrain)
        CardFilter amorphMonsters = (ctx, c) -> up(c) && amorphage(c);
        card(r, 23160024L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("persona_aura", EffectType.CONTINUOUS).scalingAura(amorphMonsters, ctx -> 300, ctx -> 300),
                on("persona_draw", EffectType.CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    if (ctx.source().zone() != ZoneType.FIELD_ZONE || !ctx.source().isFaceUp()) return;
                    boolean mine = events.stream().anyMatch(e -> e instanceof DuelEvent.Tributed t && leftFrom(ctx, events, t.uid(), ZoneType.MONSTER_ZONE)
                            && amorphage(ctx.state().card(t.uid())) && ctx.controllerWhenItLeftTheField(ctx.state().card(t.uid())) == ctx.controller());
                    if (!mine) return;
                    int turn = ctx.state().turnNumber(), used = ctx.cardCounter(ctx.source(), "persona_turn") == turn
                            ? ctx.cardCounter(ctx.source(), "persona_draws") : 0;
                    if (used >= 2) return;
                    ctx.setCardCounter(ctx.source(), "persona_turn", turn);
                    ctx.setCardCounter(ctx.source(), "persona_draws", used + 1);
                    ctx.draw(ctx.controller(), 1);
                })),
                on("grave_persona", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanish() && !painTributes(ctx).isEmpty())
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source())))
                        .resolve(ctx -> {
                            List<CardInstance> pains = pains(ctx), pool = painTributes(ctx);
                            if (pool.isEmpty()) return;
                            CardInstance pain = pains.size() == 1 ? pains.getFirst()
                                    : ctx.select("ygocraft.select.special_summon", pains, 1, 1).getFirst();
                            List<CardInstance> usable = pool.stream().filter(c -> c != pain).toList();
                            List<CardInstance> tributes = null;        // mauvaise somme : redemandé (comme les autres Rituels)
                            for (int attempt = 0; attempt < 8 && tributes == null; attempt++) {
                                List<CardInstance> pick = ctx.select("ygocraft.select.ritual_tributes", usable, 1, usable.size());
                                if (exact8(ctx, pick, pain)) tributes = pick;
                            }
                            if (tributes == null) tributes = firstExact(ctx, usable, pain);
                            if (tributes != null) ctx.ritualSummon(pain, tributes, true);
                        }));
        // Amorphage Infection
        CardFilter allAmorph = (ctx, c) -> up(c) && amorphage(c);
        card(r, 50554729L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("infection_aura", EffectType.CONTINUOUS).scalingAura(allAmorph, ctx -> 100 * amorphageCards(ctx), ctx -> 100 * amorphageCards(ctx)),
                on("infection_search", EffectType.TRIGGER).optional().allowedInDamageStep().hardOncePerTurn()
                        .when((ctx, e) -> lostMonster(ctx, e))
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && !deck(ctx, ShviScriptsC::amorphage).isEmpty())
                        .resolve(ctx -> { if (ctx.source().isFaceUp() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) search(ctx, deck(ctx, ShviScriptsC::amorphage)); }));
        // Amorphage Lysis
        card(r, 47598941L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep(),
                on("lysis_aura", EffectType.CONTINUOUS).scalingAura((ctx, c) -> up(c) && !amorphage(c),
                        ctx -> -100 * amorphageCards(ctx), ctx -> -100 * amorphageCards(ctx)),
                on("lysis_place", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE && lostScale(ctx, d.uid()))
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && freeScale(ctx) && !scales(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!ctx.source().isFaceUp() || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !freeScale(ctx) || scales(ctx).isEmpty()) return;
                            ctx.placeInPendulumZone(ctx.select("ygocraft.select.pendulum_zone", scales(ctx), 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static CardInstance battledPendulum(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null) return null;
        CardInstance other = a == ctx.source() ? t : t == ctx.source() ? a : null;
        return other != null && up(ctx.source()) && up(other) && pendulum(other) ? other : null;
    }

    private static boolean overlord(CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "Dracoverlord") && !Filters.hasName(c, "Amorphactor Pain, the Imagination Dracoverlord");
    }

    private static List<CardInstance> pains(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> Filters.hasName(c, "Amorphactor Pain, the Imagination Dracoverlord") && ctx.ritualAllowed(c)).toList();
    }

    private static boolean exact8(EffectContext ctx, List<CardInstance> tributes, CardInstance pain) {
        return !tributes.isEmpty() && tributes.stream().mapToInt(ctx::level).sum() == 8
                && (me(ctx).freeMonsterZone() >= 0 || tributes.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE));
    }

    private static List<CardInstance> firstExact(EffectContext ctx, List<CardInstance> pool, CardInstance pain) {
        for (int mask = 1; mask < 1 << Math.min(pool.size(), 16); mask++) {
            List<CardInstance> pick = new ArrayList<>();
            for (int i = 0; i < 16 && i < pool.size(); i++) if ((mask & 1 << i) != 0) pick.add(pool.get(i));
            if (exact8(ctx, pick, pain)) return pick;
        }
        return null;
    }

    /** Monstres Pendule Sacrifiables de la main et du Terrain, s'il existe une combinaison de Niveaux totalisant 8. */
    private static List<CardInstance> painTributes(EffectContext ctx) {
        List<CardInstance> pains = pains(ctx);
        if (pains.isEmpty()) return List.of();
        List<CardInstance> pool = Stream.concat(me(ctx).hand().stream(), me(ctx).monsters().stream())
                .filter(c -> pendulum(c) && ctx.canBeTributed(c)).toList();
        return firstExact(ctx, pool, pains.getFirst()) == null ? List.of() : pool;
    }

    private static boolean leftFrom(EffectContext ctx, List<DuelEvent> events, int uid, ZoneType zone) {
        return events.stream().anyMatch(e -> e instanceof DuelEvent.CardMoved m && m.uid() == uid && m.from() == zone);
    }

    /** « a monster(s) in your hand or you control is Tributed, or destroyed by battle or card effect ». */
    private static boolean lostMonster(EffectContext ctx, DuelEvent e) {
        int uid = e instanceof DuelEvent.Tributed t ? t.uid() : e instanceof DuelEvent.CardDestroyed d ? d.uid() : -1;
        CardInstance c = uid < 0 ? null : ctx.state().card(uid);
        if (c == null || !c.data.isMonster()) return false;
        if (leftFrom(ctx, ctx.recentEvents(), uid, ZoneType.MONSTER_ZONE)) return ctx.controllerWhenItLeftTheField(c) == ctx.controller();
        return leftFrom(ctx, ctx.recentEvents(), uid, ZoneType.HAND) && c.owner == ctx.controller();
    }

    private static boolean lostScale(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && ctx.leftFromPendulumZone(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    private static boolean freeScale(EffectContext ctx) {
        return me(ctx).spellTrapZone(PlayerState.PENDULUM_LEFT) == null || me(ctx).spellTrapZone(PlayerState.PENDULUM_RIGHT) == null;
    }

    private static List<CardInstance> scales(EffectContext ctx) { return deck(ctx, c -> pendulum(c) && amorphage(c)); }

    // ------------------------------------------------------------------ Dinomist

    private static final String SPINOS = "spinos", DIRECT = "ygocraft.option.attack_directly", TWICE = "ygocraft.option.attack_twice";

    private static boolean dinomist(CardInstance c) { return Filters.isArchetype(c, "Dinomist"); }

    private static List<String> spinosOptions(EffectContext ctx) {
        int turn = ctx.state().turnNumber();
        return Stream.of(DIRECT, TWICE).filter(o -> ctx.cardCounter(ctx.source(), SPINOS + o) != turn).toList();
    }

    private static List<CardInstance> spinosTributes(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c != ctx.source() && c.isFaceUp() && dinomist(c) && ctx.canBeTributed(c)).toList();
    }

    private static void dinomists(CardScriptRegistry r) {
        // Dinomist Spinos
        card(r, 5067884L,
                on("pend_stand_in", EffectType.CONTINUOUS).restriction(RestrictionKind.SCALE_SAVES_FIELD_FROM_OPPONENT,
                        (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller() && c.isFaceUp() && dinomist(c) && inScale(ctx)),
                on("spinos_frenzy", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.state().turnNumber() > 1 && !spinosOptions(ctx).isEmpty()
                                && ctx.state().phase() == Phase.MAIN1)
                        .cost(Cost.declaring(Cost.choose("ygocraft.select.tribute", ShviScriptsC::spinosTributes, 1, (ctx, chosen) -> {
                            ctx.setCardCounter(ctx.source(), SPINOS, spinosOptions(ctx).get(ctx.costValue()).equals(DIRECT) ? 1 : 2);
                            chosen.forEach(ctx::tribute);
                        }), "ygocraft.select.rex_option", ShviScriptsC::spinosOptions))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!up(self)) return;
                            boolean direct = ctx.cardCounter(self, SPINOS) == 1;
                            ctx.setCardCounter(self, SPINOS + (direct ? DIRECT : TWICE), ctx.state().turnNumber());
                            int life = self.incarnation();
                            ctx.restrictThisTurn(direct ? RestrictionKind.CAN_ATTACK_DIRECTLY : RestrictionKind.SECOND_ATTACK,
                                    (c2, c) -> c == self && c.incarnation() == life);
                        }));
        // Dinomist Eruption
        card(r, 74582050L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && lostDinomist(ctx, d.uid())))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));
    }

    private static boolean lostDinomist(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.data.isMonster() && dinomist(c) && ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE
                && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    // ------------------------------------------------------------------ Divers

    private static List<CardInstance> setSpellTraps(EffectContext ctx, int player) {
        PlayerState p = ctx.state().player(player);
        List<CardInstance> out = new ArrayList<>(p.spellTraps());
        if (p.fieldZone() != null) out.add(p.fieldZone());
        return out.stream().distinct().filter(c -> !c.isFaceUp() && (c.data.isSpell() || c.data.isTrap())).toList();
    }

    private static List<CardInstance> junks(EffectContext ctx, boolean lower) {
        return ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && Filters.isArchetype(c, "Junk")
                && ctx.level(c) >= (lower ? 2 : 1)).toList();
    }

    private static List<String> levelOptions(EffectContext ctx) {
        return junks(ctx, true).isEmpty() ? List.of("ygocraft.option.level_up")
                : List.of("ygocraft.option.level_up", "ygocraft.option.level_down");
    }

    private static boolean ritualSpell(CardInstance c) {
        return c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.RITUAL;
    }

    private static List<CardInstance> ritualMonsters(EffectContext ctx, CardInstance spell) {
        return Stream.concat(me(ctx).deck().stream(), me(ctx).graveyard().stream()).filter(c -> c.data.isMonster()
                && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.RITUAL
                && spell.data.text().contains("\"" + c.data.name() + "\"") && ctx.addable(c)).toList();
    }

    private static List<CardInstance> ritualSpells(EffectContext ctx) {
        return deck(ctx, c -> ritualSpell(c) && ctx.addable(c) && !ritualMonsters(ctx, c).isEmpty());
    }

    private static List<CardInstance> otherHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c != ctx.source()).toList();
    }

    private static void others(CardScriptRegistry r) {
        // Holding Legs
        card(r, 70124586L,
                on("legs_return", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.SET)
                        .resolve(ctx -> Stream.concat(setSpellTraps(ctx, ctx.controller()).stream(), setSpellTraps(ctx, ctx.opponent()).stream())
                                .toList().forEach(ctx::returnToHand)),
                on("grave_legs", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanish())
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> setSpellTraps(ctx, ctx.opponent()).contains(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || t.isFaceUp()) return;
                            int life = t.incarnation();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_ACTIVATED,
                                    (c2, c) -> c == t && c.incarnation() == life, ctx.state().turnNumber() + 1);
                        }));
        // Junk Changer
        card(r, 1006081L,
                on("changer", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.SET && s.type() != SummonType.FLIP)
                        .condition(ctx -> !junks(ctx, false).isEmpty())
                        .cost(Cost.declaring(Cost.of(ctx -> true, ctx -> {}), JUNK_LEVEL, ShviScriptsC::levelOptions))
                        .target(Targeting.exactly(1, (ctx, c) -> junks(ctx, ctx.costValue() == 1).contains(c)).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int delta = ctx.costValue() == 1 ? -1 : 1;
                            if (delta < 0 && ctx.level(t) < 2) return;
                            ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER) + delta);
                        }));
        // Pre-Preparation of Rites
        card(r, 13048472L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                        .condition(ctx -> !ritualSpells(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> spells = ritualSpells(ctx);
                            if (spells.isEmpty()) return;
                            CardInstance spell = ctx.selectRevealed("ygocraft.select.add_to_hand", spells, 1, 1).getFirst();
                            CardInstance monster = ctx.selectRevealed("ygocraft.select.add_to_hand", ritualMonsters(ctx, spell), 1, 1).getFirst();
                            ctx.returnToHand(spell);
                            ctx.returnToHand(monster);
                            ctx.shuffleDeck(ctx.controller());
                        }));
        // Left Arm Offering
        card(r, 86541496L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> !deck(ctx, c -> c.data.isSpell() && ctx.addable(c)).isEmpty())
                        .cost(Cost.of(ctx -> otherHand(ctx).size() >= 2 && ctx.canBanish() && !ctx.spellTrapSetThisTurn(ctx.controller()),
                                ctx -> {
                                    otherHand(ctx).forEach(ctx::banish);
                                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SET_SPELL_TRAPS, (c2, c) -> false);
                                }))
                        .resolve(ctx -> search(ctx, deck(ctx, c -> c.data.isSpell()))));
        // Drowning Mirror Force
        card(r, 47475363L,
                on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared)
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent() && ctx.attackTarget() == null
                                && !inAttackPosition(ctx).isEmpty())
                        .resolve(ctx -> inAttackPosition(ctx).forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))));
    }

    private static List<CardInstance> inAttackPosition(EffectContext ctx) {
        return foe(ctx).monsters().stream().filter(m -> m.position() != null && m.position().isAttack()).toList();
    }
}
