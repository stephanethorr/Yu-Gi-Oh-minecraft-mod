package com.ygocraft.cards.bosh;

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
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/** Breakers of Shadow, lot C : Dinomist, Majespecter, Dracoslayer et divers. */
final class BoshScriptsC {
    private BoshScriptsC() {}

    private static final String REX = "rex_again", CHARGE = "charge_added", ZEBRA = "zebra_on", DHARMA = "dharma_scale";

    static void register(CardScriptRegistry r) {
        dinomists(r);
        majespecters(r);
        dracos(r);
        others(r);
    }

    // ------------------------------------------------------------------ Dinomist

    private static void dinomists(CardScriptRegistry r) {
        // Stegosaur
        card(r, 1580833L, saveScale(),
                on("stego_hunt", EffectType.TRIGGER).optional().allowedInDamageStep().destroysTargets()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && up(ctx.source()) && !stegoBattlers(ctx).isEmpty())
                        .resolve(ctx -> ctx.destroyAll(stegoBattlers(ctx))));
        // Plesios
        card(r, 38988538L, negateScale(),
                on("plesios_fear", EffectType.CONTINUOUS).scalingAura(
                        (ctx, c) -> up(ctx.source()) && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() != ctx.controller(),
                        ctx -> -100 * dinomistsOnField(ctx), ctx -> -100 * dinomistsOnField(ctx)));
        // Pteran
        card(r, 64973287L, saveScale(),
                on("pteran_search", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(v -> v.uid == d.uid()
                                && ctx.controllerWhenItLeftTheField(v) != ctx.controller()))
                        .condition(ctx -> !deck(ctx, BoshScriptsC::dinomist).isEmpty())
                        .resolve(ctx -> search(ctx, BoshScriptsC::dinomist)));
        // Brachion
        card(r, 368382L, negateScale(),
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> {
                    List<CardInstance> up = monsters(ctx).stream().filter(CardInstance::isFaceUp).toList();
                    if (up.stream().anyMatch(c -> c.controller() == ctx.controller() && Filters.hasName(c, "Dinomist Brachion"))) return false;
                    int max = up.stream().mapToInt(ctx::effectiveAtk).max().orElse(-1);
                    return up.stream().anyMatch(c -> c.controller() != ctx.controller() && ctx.effectiveAtk(c) == max);
                }));
        // Ceratops
        card(r, 37752990L, saveScale(),
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> {
                    List<CardInstance> mine = ctx.state().player(ctx.controller()).monsters();
                    return !mine.isEmpty() && mine.stream().allMatch(c -> c.isFaceUp() && dinomist(c)
                            && !Filters.hasName(c, "Dinomist Ceratops"));
                }));
        // Rex
        card(r, 63251695L, negateScale(),
                on("rex_frenzy", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> false)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && up(ctx.source()) && ctx.attacker() == ctx.source())
                        .condition(ctx -> !rexOptions(ctx).isEmpty())
                        .cost(Cost.declaring(Cost.choose("ygocraft.select.tribute", BoshScriptsC::rexTributes, 1, (ctx, chosen) -> {
                            // le mode déclaré est retenu AVANT le Sacrifice (les options sont calculées avec lui)
                            ctx.setCardCounter(ctx.source(), REX + "#mode",
                                    rexOptions(ctx).get(ctx.costValue()).endsWith("again") ? 1 : 2);
                            chosen.forEach(ctx::tribute);
                        }), "ygocraft.select.rex_option", BoshScriptsC::rexOptions))
                        .resolve(BoshScriptsC::rexResolve),
                on("rex_bond", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source() && rexArmed(ctx)),
                on("rex_pierce", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.PIERCING, (ctx, c) -> c == ctx.source() && rexArmed(ctx)),
                on("rex_watch", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    boolean spent = e instanceof DuelEvent.AttackDeclared a && a.attackerUid() != ctx.source().uid
                            || e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && ctx.attacker() == ctx.source()
                            && ctx.cardCounter(ctx.source(), REX + "#seen") == 1;
                    if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                            && ctx.attacker() == ctx.source() && ctx.cardCounter(ctx.source(), REX) == ctx.state().turnNumber())
                        ctx.setCardCounter(ctx.source(), REX + "#seen", 1);
                    if (spent) {
                        ctx.setCardCounter(ctx.source(), REX, 0);
                        ctx.setCardCounter(ctx.source(), REX + "#seen", 0);
                    }
                }));
        // Dinomic Powerload
        CardFilter allDino = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && dinomist(c);
        card(r, 41128647L, on("activate", EffectType.CARD_ACTIVATION),
                on("powerload_aura", EffectType.CONTINUOUS).scalingAura(allDino, ctx -> 300, ctx -> 300),
                on("powerload_mute", EffectType.CONTINUOUS).restriction(RestrictionKind.MUTES_OPPONENT_WHILE_BATTLING,
                        (ctx, c) -> allDino.test(ctx, c) && c.controller() == ctx.controller()));
        // Dinomist Charge
        card(r, 77116346L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                        .condition(ctx -> !deck(ctx, BoshScriptsC::dinomistMonster).isEmpty())
                        .resolve(ctx -> search(ctx, BoshScriptsC::dinomistMonster)),
                on("charge_mark", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardMoved m) || m.to() != ZoneType.EXTRA_DECK || !m.from().isOnField()) return;
                    CardInstance c = ctx.state().card(m.uid());
                    if (c != null && c.owner == ctx.controller() && dinomist(c)) ctx.setCardCounter(c, CHARGE, ctx.state().turnNumber());
                }),
                on("charge_recover", EffectType.TRIGGER).oncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.EXTRA_DECK && m.from().isOnField()
                                && ctx.state().card(m.uid()) != null && ctx.state().card(m.uid()).owner == ctx.controller()
                                && dinomist(ctx.state().card(m.uid())) && ctx.state().card(m.uid()).isFaceUp())
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.source().isFaceUp()) return;
                            List<CardInstance> found = me(ctx).extraDeck().stream().filter(c -> c.isFaceUp() && dinomist(c)
                                    && ctx.cardCounter(c, CHARGE) == ctx.state().turnNumber() && ctx.addable(c)).toList();
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            found.forEach(x -> ctx.setCardCounter(x, CHARGE, 0));
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                        }));
        // Dinomist Rush
        card(r, 41554273L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !rushable(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = rushable(ctx);
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                    ctx.shuffleDeck(ctx.controller());
                    ctx.shieldFromOtherCards(c);
                    int life = c.incarnation();
                    ctx.atEndPhase(hook -> hook.applyOutsideChain(end -> {
                        if (c.zone() == ZoneType.MONSTER_ZONE && c.incarnation() == life) end.destroyIgnoringShield(c);
                    }));
                }));
    }

    /** « you can destroy this card instead » (Pendulum Effect de Stegosaur, Pteran, Ceratops). */
    private static EffectDefinition.Builder saveScale() {
        return on("pend_stand_in", EffectType.CONTINUOUS).restriction(RestrictionKind.SCALE_SAVES_FIELD_FROM_OPPONENT,
                (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller() && c.isFaceUp() && dinomist(c)
                        && me(ctx).pendulumScales().contains(ctx.source()));
    }

    /** « negate an activated card effect that targets another "Dinomist" card(s) you control, then destroy this card ». */
    private static EffectDefinition.Builder negateScale() {
        return on("pend_counter", EffectType.CONTINUOUS).restriction(RestrictionKind.OPTIONAL_NEGATES_TARGETING_THEN_DESTROYED,
                (ctx, c) -> c != ctx.source() && dinomist(c));
    }

    private static List<CardInstance> stegoBattlers(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null) return List.of();
        if (t.controller() == ctx.controller()) { CardInstance x = a; a = t; t = x; }
        // les détruits au combat sont déjà partis quand l'effet se résout (EDOPro : leur destruction est déjà marquée) : on ne
        // détruit que ce qui reste ; le Monstre Pendule qui combattait est reconnu à sa carte même parti
        if (a.controller() != ctx.controller() || t.controller() == ctx.controller() || a == ctx.source() || !a.isPendulumCard()) return List.of();
        return java.util.stream.Stream.of(a, t).filter(c -> c.zone() == ZoneType.MONSTER_ZONE).toList();
    }

    private static int dinomistsOnField(EffectContext ctx) {
        return (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp()
                && c.controller() == ctx.controller() && dinomist(c)).count();
    }

    private static boolean rexArmed(EffectContext ctx) { return ctx.cardCounter(ctx.source(), REX) == ctx.state().turnNumber(); }

    private static List<CardInstance> rexTributes(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c != ctx.source() && c.isFaceUp() && dinomist(c) && ctx.canBeTributed(c)).toList();
    }

    private static List<CardInstance> rexShufflable(EffectContext ctx, int zone) {
        PlayerState foe = ctx.state().player(ctx.opponent());
        List<CardInstance> out = new ArrayList<>();
        if (zone != 2) out.addAll(foe.hand());
        if (zone != 1) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).forEach(out::add);
        return out;
    }

    private static List<String> rexOptions(EffectContext ctx) {
        if (rexTributes(ctx).isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        if (ctx.source().position().isAttack()
                && ctx.state().player(ctx.opponent()).monsters().size() > 0) out.add("ygocraft.option.rex_again");
        if (!rexShufflable(ctx, 0).isEmpty()) out.add("ygocraft.option.rex_shuffle");
        return out;
    }

    private static void rexResolve(EffectContext ctx) {
        CardInstance me = ctx.source();
        if (ctx.cardCounter(me, REX + "#mode") == 1) {
            if (!up(me) || !me.position().isAttack()) return;
            ctx.setCardCounter(me, REX, ctx.state().turnNumber());
            ctx.setCardCounter(me, REX + "#seen", 0);
            ctx.attackAgainInARow(me);
            return;
        }
        List<CardInstance> hand = rexShufflable(ctx, 1), field = rexShufflable(ctx, 2);
        if (hand.isEmpty() && field.isEmpty()) return;
        boolean fromHand = !hand.isEmpty() && (field.isEmpty() || ctx.chooseOption(ctx.controller(), "ygocraft.select.rex_where",
                List.of("ygocraft.option.rex_hand", "ygocraft.option.rex_field")) == 0);
        CardInstance gone = fromHand ? hand.get(ctx.randomIndex(hand.size()))
                : ctx.select("ygocraft.select.field_to_deck", field, 1, 1).getFirst();
        // « 1 card … into the Deck, then » : le +100 seulement si elle y est arrivée (Jeton, carte bannie à la place : non)
        CardInstance moved = ctx.shuffleIntoDeckOf(gone, gone.owner);
        if (moved != null && (moved.zone() == ZoneType.DECK || moved.zone() == ZoneType.EXTRA_DECK) && up(me)) {
            ctx.then();
            ctx.modifyStats(me, 100, 0);
        }
    }

    private static List<CardInstance> rushable(EffectContext ctx) {
        return deck(ctx, c -> dinomistMonster(c) && ctx.canBeSpecialSummoned(c));
    }

    // ------------------------------------------------------------------ Majespecter

    private static void majespecters(CardScriptRegistry r) {
        // Toad - Ogama
        card(r, 645794L,
                on("protect_target", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, Filters.self()),
                on("protect_destroy", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT, Filters.self()),
                on("toad_set", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.FLIP && s.type() != SummonType.SET)
                        .condition(ctx -> !toadFinds(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = toadFinds(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.set_from_deck", found, 1, 1).getFirst();
                            if (!ctx.setFromHand(c)) return;
                            int life = c.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (x, o) -> o == c && o.incarnation() == life);
                            ctx.shuffleDeck(ctx.controller());
                        }));
        // Sonics
        card(r, 13611090L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().damageTiming() == null || ctx.state().damageTiming().ordinal() < DamageStepTiming.CALCULATION.ordinal())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && c.controller() == ctx.controller() && majespecter(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int atk = 2 * ctx.effectiveAtk(t), def = 2 * ctx.effectiveDef(t), life = t.incarnation();
                    ctx.setFinalAtkThisTurn(t, atk);
                    ctx.setFinalDefThisTurn(t, def);
                    ctx.restrictThisTurn(RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT, (x, o) -> o == t && o.incarnation() == life);
                }));
        // Supercell
        CardFilter graveSpectres = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && majespecter(c);
        card(r, 78949372L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("supercell_shield", EffectType.CONTINUOUS).restriction(RestrictionKind.ACTIVATIONS_AND_EFFECTS_CANNOT_BE_NEGATED,
                        (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller() && majespecter(c)
                                && me(ctx).pendulumScales().stream().anyMatch(BoshScriptsC::majespecter)),
                on("supercell_draw", EffectType.QUICK).oncePerTurn().drawsCards()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && !me(ctx).deck().isEmpty())
                        .target(Targeting.exactly(5, graveSpectres))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.source().isFaceUp()) return;
                            List<CardInstance> back = ctx.targets().stream().filter(c -> c != null && ctx.isStillValidTarget(c)
                                    && c.zone() == ZoneType.GRAVEYARD).toList();
                            if (back.size() != 5) return;
                            long in = back.stream().map(c -> ctx.shuffleIntoDeckOf(c, c.owner))
                                    .filter(m -> m != null && (m.zone() == ZoneType.DECK || m.zone() == ZoneType.EXTRA_DECK)).count();
                            if (in != 5) return;
                            ctx.then();
                            ctx.draw(ctx.controller(), 1);
                        }));
    }

    private static List<CardInstance> toadFinds(EffectContext ctx) {
        return deck(ctx, c -> !c.data.isMonster() && majespecter(c) && (me(ctx).freeSpellTrapZone() >= 0
                || c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD));
    }

    // ------------------------------------------------------------------ Dracoslayer / Dracoverlord

    private static void dracos(CardScriptRegistry r) {
        // Dinoster Power (matériels lus par MaterialRules ; le script déclare la procédure de Sacrifice)
        CardFilter pendulumsOfMine = (ctx, c) -> up(ctx.source()) && c.controller() == ctx.controller()
                && (c.zone() == ZoneType.MONSTER_ZONE && isPendulum(c) || me(ctx).pendulumScales().contains(c));
        card(r, 22638495L,
                on("procedure", EffectType.CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 2
                        && mats.stream().allMatch(c -> isPendulum(c))
                        && mats.stream().anyMatch(c -> Filters.isArchetype(c, "Dracoslayer"))),
                on("tributes", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTACT_MATERIALS_TRIBUTED, (ctx, c) -> false),
                on("dinoster_wall", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, pendulumsOfMine),
                on("dinoster_ward", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT, pendulumsOfMine),
                on("dinoster_call", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && !slayers(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = slayers(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (!ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                            int life = c.incarnation();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_FUSION_MATERIAL,
                                    (x, o) -> o == c && o.incarnation() == life, Integer.MAX_VALUE);
                        }));
        // Draco Face-Off
        card(r, 14733538L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> faceOff(ctx, "Dracoslayer").size() > 0 && faceOff(ctx, "Dracoverlord").size() > 0
                        && (freePendulum(ctx) || me(ctx).freeMonsterZone() >= 0))
                .resolve(ctx -> {
                    List<CardInstance> a = faceOff(ctx, "Dracoslayer"), b = faceOff(ctx, "Dracoverlord");
                    if (a.isEmpty() || b.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.reveal", a, 1, 1).getFirst();
                    CardInstance y = ctx.select("ygocraft.select.reveal", b, 1, 1).getFirst();
                    ctx.reveal(x);
                    ctx.reveal(y);
                    boolean first = ctx.randomIndex(2) == 0;          // « your opponent randomly picks 1 of them »
                    CardInstance picked = first ? x : y, other = first ? y : x;
                    boolean place = freePendulum(ctx);
                    boolean summon = me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(picked);
                    if (place && summon) place = ctx.chooseOption(ctx.controller(), "ygocraft.select.face_off",
                            List.of("ygocraft.option.pendulum_zone", "ygocraft.option.special_summon")) == 0;
                    if (place) ctx.placeInPendulumZone(picked);
                    else if (summon) ctx.specialSummon(picked, ctx.controller(), ctx.choosePosition(picked));
                    ctx.addToExtraDeckFaceUp(other);
                    ctx.shuffleDeck(ctx.controller());
                }));
        // Forge of the True Dracos
        card(r, 87765315L, on("activate", EffectType.CARD_ACTIVATION).specialSummons().destroysSpellTraps(ctx -> false)
                .condition(ctx -> monsters(ctx).stream().anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, "Dracoslayer") && !isPendulum(c))
                        && monsters(ctx).stream().anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, "Dracoverlord")))
                .resolve(ctx -> {
                    List<CardInstance> field = ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
                    int moved = 0;
                    for (CardInstance c : field) if (ctx.shuffleIntoDeckOf(c, c.owner) != null) moved++;
                    if (moved == 0 || me(ctx).freeMonsterZone() < 0) return;
                    List<CardInstance> found = deck(ctx, c -> c.data.isMonster() && (Filters.isArchetype(c, "Dracoslayer")
                            || Filters.isArchetype(c, "Dracoverlord")) && ctx.canBeSpecialSummonedIgnoringConditions(c));
                    if (found.isEmpty() || ctx.chooseOption(ctx.controller(), "ygocraft.select.forge_summon",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) return;
                    ctx.then();
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummonIgnoringConditions(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }));
    }

    private static List<CardInstance> slayers(EffectContext ctx) {
        PlayerState me = me(ctx);
        List<CardInstance> out = new ArrayList<>(me.hand());
        out.addAll(me.graveyard());
        return out.stream().filter(c -> isPendulum(c) && Filters.isArchetype(c, "Dracoslayer") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean freePendulum(EffectContext ctx) {
        return me(ctx).spellTrapZone(PlayerState.PENDULUM_LEFT) == null || me(ctx).spellTrapZone(PlayerState.PENDULUM_RIGHT) == null;
    }

    private static List<CardInstance> faceOff(EffectContext ctx, String archetype) {
        boolean place = freePendulum(ctx);
        return deck(ctx, c -> isPendulum(c) && Filters.isArchetype(c, archetype) && (place || ctx.canBeSpecialSummoned(c)));
    }

    // ------------------------------------------------------------------ Divers

    private static void others(CardScriptRegistry r) {
        // Dharma-Eye Magician
        card(r, 88757791L,
                on("pend_dharma_scale", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> me(ctx).pendulumScales().contains(ctx.source()) && !dharmaReveals(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.reveal", BoshScriptsC::dharmaReveals, 1, (ctx, chosen) -> {
                            ctx.reveal(chosen.getFirst());
                            ctx.setCostValue(ctx.pendulumScale(chosen.getFirst()));
                        }))
                        .target(Targeting.exactly(1, (ctx, c) -> me(ctx).pendulumScales().contains(c)
                                && Filters.isArchetype(c, "Magician") && (ctx.costValue() == 0 || ctx.pendulumScale(c) != ctx.costValue())).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.setPendulumScaleThisTurn(t, ctx.costValue(), false);
                        }),
                on("dharma_mark", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.PENDULUM)
                        ctx.setCardCounter(ctx.source(), DHARMA, ctx.state().turnNumber());
                }),
                on("dharma_ward", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT,
                        (ctx, c) -> up(ctx.source()) && ctx.wasPendulumSummoned(ctx.source())
                                && ctx.cardCounter(ctx.source(), DHARMA) == ctx.state().turnNumber()
                                && c.controller() == ctx.controller() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                                && isPendulum(c) && Filters.isArchetype(c, "Magician")));
        // Chimeratech Rampage Dragon
        card(r, 84058253L,
                on("rampage_burst", EffectType.TRIGGER).optional().allowedInDamageStep().destroysTargets().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FUSION)
                        .target(new Targeting(1, 9, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE)
                                .withSetRule((ctx, chosen) -> chosen.size() <= ctx.summonMaterialData(ctx.source()).size()))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream()
                                .filter(c -> c != null && ctx.isStillValidTarget(c)).toList())),
                on("rampage_rage", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !rampageFuel(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> fuel = rampageFuel(ctx);
                            if (fuel.isEmpty()) return;
                            List<CardInstance> sent = ctx.select("ygocraft.select.send_from_deck", fuel, 1, Math.min(2, fuel.size()));
                            sent.forEach(ctx::sendToGraveyard);
                            int n = (int) sent.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).count();
                            ctx.shuffleDeck(ctx.controller());
                            if (n > 0 && up(ctx.source())) ctx.addAttacksThisTurn(ctx.source(), n);
                        }));
        // Zany Zebra
        card(r, 97466438L,
                on("pend_zebra_flag", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PendulumScaleActivated p && p.uid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), ZEBRA, ctx.state().turnNumber());
                }),
                on("pend_zebra_block", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> me(ctx).pendulumScales().contains(ctx.source())
                                && ctx.cardCounter(ctx.source(), ZEBRA) == ctx.state().turnNumber() && !freeZones(ctx).isEmpty())
                        .resolve(ctx -> { if (me(ctx).pendulumScales().contains(ctx.source())) block(ctx); }),
                on("zebra_block", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.FLIP && s.type() != SummonType.SET)
                        .condition(ctx -> !freeZones(ctx).isEmpty())
                        .resolve(ctx -> { if (up(ctx.source())) block(ctx); }));
        // Enlightenment Paladin
        card(r, 59123194L,
                on("paladin_recall", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO
                                && ctx.summonMaterialData(ctx.source()).stream().anyMatch(m -> m.isMonster() && m.monster().isPendulum()
                                && m.name().contains("Magician")))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isSpell() && ctx.addable(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                on("paladin_burn", EffectType.TRIGGER).optional().allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(v -> v.uid == d.uid()
                                && ctx.controllerWhenItLeftTheField(v) != ctx.controller() && v.data.monster() != null
                                && v.data.monster().atk() > 0))
                        .resolve(ctx -> {
                            var victims = ctx.destroyedByBattleThisTurn(ctx.source());
                            if (victims.isEmpty()) return;
                            CardInstance v = victims.getLast();
                            if (v.data.monster() != null && v.data.monster().atk() > 0)
                                ctx.inflictDamage(ctx.opponent(), v.data.monster().atk());
                        }));
        // Fiendish Rhino Warrior
        CardFilter otherFiends = (ctx, c) -> up(ctx.source()) && c.controller() == ctx.controller() && c.zone() == ZoneType.MONSTER_ZONE
                && c.isFaceUp() && ctx.race(c) == MonsterRace.FIEND && !Filters.hasName(c, "Fiendish Rhino Warrior");
        card(r, 81035362L,
                on("rhino_wall", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, otherFiends),
                on("rhino_ward", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, otherFiends),
                on("grave_rhino_feed", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !rhinoFood(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = rhinoFood(ctx);
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_from_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static List<CardInstance> rhinoFood(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.FIEND
                && !Filters.hasName(c, "Fiendish Rhino Warrior"));
    }

    private static List<CardInstance> rampageFuel(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.MACHINE
                && c.data.monster().attribute() == Attribute.LIGHT);
    }

    private static List<CardInstance> dharmaReveals(EffectContext ctx) {
        List<CardInstance> magicians = me(ctx).pendulumScales().stream().filter(c -> Filters.isArchetype(c, "Magician")).toList();
        return me(ctx).hand().stream().filter(c -> isPendulum(c)
                && magicians.stream().anyMatch(m -> ctx.pendulumScale(m) != ctx.pendulumScale(c))).toList();
    }

    private static List<Integer> freeZones(EffectContext ctx) {
        List<Integer> out = new ArrayList<>(ctx.freeMonsterZoneCodes());
        out.addAll(ctx.unusedSpellTrapZoneCodes());
        return out;
    }

    private static void block(EffectContext ctx) {
        List<Integer> free = freeZones(ctx);
        if (free.isEmpty()) return;
        int me = ctx.controller();
        int pick = ctx.chooseOption(me, "ygocraft.select.block_any_zone", free.stream().map(z -> "ygocraft.option."
                + (z >= 10 ? "spell_zone." : "zone.") + ((z >= 10 ? z - 10 : z) / 5 == me ? "mine." : "theirs.") + (z % 5 + 1)).toList());
        ctx.blockMonsterZones(ctx.source(), List.of(free.get(pick)));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean isPendulum(CardInstance c) { return c.data.isMonster() && c.data.monster().isPendulum(); }

    private static boolean dinomist(CardInstance c) { return Filters.isArchetype(c, "Dinomist"); }

    private static boolean dinomistMonster(CardInstance c) { return c.data.isMonster() && dinomist(c); }

    private static boolean majespecter(CardInstance c) { return Filters.isArchetype(c, "Majespecter"); }

    private static List<CardInstance> monsters(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(ctx.state().player(0).monsters());
        out.addAll(ctx.state().player(1).monsters());
        return out;
    }

    private static List<CardInstance> deck(EffectContext ctx, Predicate<CardInstance> p) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(p).toList();
    }

    private static void search(EffectContext ctx, Predicate<CardInstance> p) {
        List<CardInstance> found = deck(ctx, p).stream().filter(ctx::addable).toList();
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.reveal(c);
        ctx.shuffleDeck(ctx.controller());
    }
}
