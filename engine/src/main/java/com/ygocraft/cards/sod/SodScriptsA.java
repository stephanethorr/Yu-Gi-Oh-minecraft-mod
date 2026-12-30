package com.ygocraft.cards.sod;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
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

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.sod.SodScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * SOD, lot A : la famille « LV » (évolution par envoi au Cimetière : {@link #lvUp}), Level Up!, The Graveyard in the
 * Fourth Dimension, et les « début de Damage Step : détruire » des Mystic Swordsman.
 */
public final class SodScriptsA {
    private SodScriptsA() {}

    /** Moment d'une évolution LV. */
    public enum LvTiming {
        /** « During your Standby Phase ». */
        OWN_STANDBY,
        /** « During the End Phase, if this card destroyed a monster by battle this turn ». */
        END_AFTER_KILL
    }

    /**
     * Évolution LV : « You can send this face-up card to the GY; Special Summon 1 "{@code next}" from your hand or Deck »
     * (Invocation correcte : les LV7/LV8 « Must be Special Summoned by … » l'acceptent). Le monstre suivant doit être
     * disponible pour activer (EDOPro). {@code key} : clé de l'effet ; {@code opt} : « Once per turn ».
     */
    public static EffectDefinition lvUp(String key, String next, LvTiming timing, boolean opt) {
        return lvUp(key, next, timing, opt, ctx -> true, (ctx, summoned) -> {});
    }

    /** Idem avec une condition en plus et une action sur le monstre Invoqué (Dark Mimic LV1 le marque). */
    public static EffectDefinition lvUp(String key, String next, LvTiming timing, boolean opt, EffectParts.Condition extra,
                                 java.util.function.BiConsumer<EffectContext, CardInstance> afterSummon) {
        EffectDefinition.Builder b = EffectDefinition.builder(key, EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && switch (timing) {
                    case OWN_STANDBY -> p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == ctx.controller();
                    case END_AFTER_KILL -> p.phase() == Phase.END && !ctx.destroyedByBattleThisTurn(ctx.source()).isEmpty();
                })
                .condition(ctx -> faceUp(ctx.source()) && extra.test(ctx) && !named(ctx, next).isEmpty())
                .cost(EffectParts.Cost.sending(EffectParts.Cost.of(ctx -> faceUp(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> {
                    CardInstance summoned = summonFromHandOrDeck(ctx, named(ctx, next));
                    if (summoned != null) afterSummon.accept(ctx, summoned);
                });
        if (opt) b.oncePerTurn();
        return b.build();
    }

    /** Monstres de ce nom dans la main ou le Deck du contrôleur, Invocables correctement. */
    static List<CardInstance> named(EffectContext ctx, String name) {
        var p = ctx.state().player(ctx.controller());
        return Stream.concat(p.hand().stream(), p.deck().stream())
                .filter(c -> c.data.isMonster() && c.data.name().equals(name) && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    /** Choisit 1 des {@code options} (main ou Deck), l'Invoque correctement (position au choix), puis mélange si Deck. */
    static CardInstance summonFromHandOrDeck(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return null;
        CardInstance chosen = options.size() == 1 ? options.getFirst() : ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        boolean fromDeck = chosen.zone() == ZoneType.DECK;
        BattlePosition pos = ctx.choosePosition(chosen);
        boolean ok = ctx.specialSummonProperly(chosen, ctx.controller(), pos);
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
        return ok ? ctx.state().card(chosen.uid) : null;
    }

    public static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    /** « At the start of the Damage Step, if this card attacks a {@code faceDown ? face-down : face-up} Defense Position monster: Destroy that monster. » */
    static EffectDefinition startOfDamageStepDestroy(boolean faceDown) {
        BattlePosition pos = faceDown ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_DEFENSE;
        return EffectDefinition.builder("cut", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && ctx.attacker() == ctx.source()
                        && ctx.attackTarget() != null && ctx.attackTarget().position() == pos)
                .resolve(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    if (t != null && t.zone() == ZoneType.MONSTER_ZONE && t.position() == pos) ctx.destroy(t);
                }).threatensMonsters().build();
    }

    /** Noms entre guillemets dans le texte d'une carte (« listed in the sent monster's text »). */
    static List<String> quotedNames(String text) {
        List<String> names = new ArrayList<>();
        var m = java.util.regex.Pattern.compile("\"([^\"]+)\"").matcher(text == null ? "" : text);
        while (m.find()) names.add(m.group(1));
        return names;
    }

    static boolean isLv(CardInstance c) { return c.data.isMonster() && c.data.name().contains(" LV"); }

    /** Level Up! : monstres de la main/Deck cités dans le texte de {@code lv}, Invocables correctement. */
    private static List<CardInstance> listedIn(EffectContext ctx, CardInstance lv) {
        List<String> names = quotedNames(lv.data.text());
        var p = ctx.state().player(ctx.controller());
        return Stream.concat(p.hand().stream(), p.deck().stream())
                .filter(c -> c.data.isMonster() && names.contains(c.data.name()) && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    /** Armed Dragon LV5/LV7 : monstres de la main envoyables ; la valeur du coût = ATK + 1 (0 = coût pas encore payé). */
    private static EffectParts.Cost sendHandMonsterForAtk(java.util.function.ToIntFunction<EffectContext> minAtk) {
        return EffectParts.Cost.sending(EffectParts.Cost.choose("ygocraft.select.send_to_graveyard",
                ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.isMonster() && Math.max(0, c.data.monster().atk()) >= minAtk.applyAsInt(ctx)).toList(), 1,
                (ctx, chosen) -> {
                    ctx.setCostValue(Math.max(0, chosen.getFirst().data.monster().atk()) + 1);
                    ctx.sendToGraveyard(chosen.getFirst());
                }));
    }

    private static List<CardInstance> foesFaceUp(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList();
    }

    private static int lowestFoeAtk(EffectContext ctx) {
        return foesFaceUp(ctx).stream().mapToInt(ctx::effectiveAtk).min().orElse(Integer.MAX_VALUE);
    }

    static void register(CardScriptRegistry r) {
        // Ultimate Insect LV1 — While this card is on the field, it is unaffected by the effects of Spell Cards. During your
        // Standby Phase, by sending this face-up card to the Graveyard, Special Summon 1 "Ultimate Insect LV3" from your hand or
        // Deck. (You cannot activate this effect the turn this card is Normal Summoned, Special Summoned, or flipped face-up.)
        add(r, new SimpleScript(49441499L, List.of(
                EffectDefinition.builder("spells", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_SPELLS, Filters.self()).build(),
                lvUp("lv", "Ultimate Insect LV3", LvTiming.OWN_STANDBY, false,
                        ctx -> !ctx.summonedThisTurn(ctx.source()) && ctx.source().turnPlaced() != ctx.state().turnNumber(),
                        (ctx, m) -> ctx.setCardCounter(m, "by_lv1", 1)))));

        // Horus the Black Flame Dragon LV4 — Control of this face-up card cannot switch. During the End Phase, if this card
        // destroyed a monster by battle this turn: You can send this face-up card to the Graveyard; Special Summon 1 "Horus the
        // Black Flame Dragon LV6" from your hand or Deck.
        add(r, new SimpleScript(75830094L, List.of(
                EffectDefinition.builder("control", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROL_LOCKED, Filters.self()).build(),
                lvUp("lv", "Horus the Black Flame Dragon LV6", LvTiming.END_AFTER_KILL, false))));

        // Horus the Black Flame Dragon LV6 — This card is unaffected by Spell effects. During the End Phase, if this card
        // destroyed a monster by battle this turn: You can send this face-up card to the Graveyard; Special Summon 1 "Horus the
        // Black Flame Dragon LV8" from your hand or Deck.
        add(r, new SimpleScript(11224103L, List.of(
                EffectDefinition.builder("spells", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_SPELLS, Filters.self()).build(),
                lvUp("lv", "Horus the Black Flame Dragon LV8", LvTiming.END_AFTER_KILL, false))));

        // Horus the Black Flame Dragon LV8 — Cannot be Normal Summoned/Set. Must be Special Summoned by "Horus the Black Flame
        // Dragon LV6", and cannot be Special Summoned by other ways. During either player's turn, when a Spell Card is
        // activated: You can negate the activation, and if you do, destroy it. You must control this face-up card to activate
        // and to resolve this effect.
        add(r, new SimpleScript(48229808L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("negate", EffectType.QUICK).allowedInDamageStep()
                        .condition(ctx -> faceUp(ctx.source()) && spellCardActivationBelow(ctx))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.negateActivation(ctx.respondingTo()); }).build())));

        // Dark Mimic LV1 — FLIP: Draw 1 card. Once per turn, during your Standby Phase: You can send this card to the GY;
        // Special Summon 1 "Dark Mimic LV3" from your hand or Deck.
        add(r, new SimpleScript(74713516L, List.of(
                EffectDefinition.builder("flip", EffectType.FLIP).drawsCards().resolve(ctx -> ctx.draw(ctx.controller(), 1)).build(),
                lvUp("lv", "Dark Mimic LV3", LvTiming.OWN_STANDBY, true, ctx -> true,
                        (ctx, m) -> ctx.setCardCounter(m, "by_lv1", 1)))));

        // Dark Mimic LV3 — If this card is destroyed by battle and sent to the GY: Draw 1 card, but if this card was Special
        // Summoned by the effect of "Dark Mimic LV1", draw 2 cards instead.
        add(r, SimpleScript.of(1102515L, EffectDefinition.builder("draw", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .drawsCards().resolve(ctx -> ctx.draw(ctx.controller(), ctx.previousCardCounter(ctx.source(), "by_lv1") > 0 ? 2 : 1)).build()));

        // Mystic Swordsman LV2 — At the start of the Damage Step, if this card attacked a face-down Defense Position monster:
        // Destroy that monster. During the End Phase, if this card destroyed a monster by battle this turn: You can send this
        // face-up card to the Graveyard; Special Summon 1 "Mystic Swordsman LV4" from your hand or Deck.
        add(r, new SimpleScript(47507260L, List.of(startOfDamageStepDestroy(true),
                lvUp("lv", "Mystic Swordsman LV4", LvTiming.END_AFTER_KILL, false))));

        // Mystic Swordsman LV4 — Cannot be Normal Summoned (but can be Normal Set). At the start of the Damage Step, if this
        // card attacked a face-down Defense Position monster: Destroy that monster. During the End Phase, if this card destroyed
        // a monster by battle this turn: You can send this face-up card to the Graveyard; Special Summon 1 "Mystic Swordsman LV6"
        // from your hand or Deck.
        add(r, new SimpleScript(74591968L, List.of(
                EffectDefinition.builder("no_summon", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_NORMAL_SUMMON,
                        (ctx, c) -> c == ctx.source() && c.zone() == ZoneType.HAND).build(),
                startOfDamageStepDestroy(true),
                lvUp("lv", "Mystic Swordsman LV6", LvTiming.END_AFTER_KILL, false))));

        // Ninja Grandmaster Sasuke — At the start of the Damage Step, if this card attacks a face-up Defense Position monster:
        // Destroy that monster.
        add(r, SimpleScript.of(4041838L, startOfDamageStepDestroy(false)));

        // Armed Dragon LV3 — During your Standby Phase: You can send this card to the GY; Special Summon 1 "Armed Dragon LV5"
        // from your hand or Deck.
        add(r, SimpleScript.of(980973L, lvUp("lv", "Armed Dragon LV5", LvTiming.OWN_STANDBY, false)));

        // Armed Dragon LV5 — You can send 1 monster from your hand to the GY, then target 1 monster your opponent controls with
        // ATK less than or equal to the sent monster's ATK; destroy that target. During the End Phase, if this card destroyed a
        // monster by battle this turn: You can send this card to the GY; Special Summon 1 "Armed Dragon LV7" from your hand or Deck.
        add(r, new SimpleScript(46384672L, List.of(
                EffectDefinition.builder("destroy", EffectType.IGNITION)
                        .condition(ctx -> faceUp(ctx.source()))
                        .cost(sendHandMonsterForAtk(SodScriptsA::lowestFoeAtk))
                        .target(new Targeting(1, 1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && c.isFaceUp() && (ctx.costValue() == 0 || ctx.effectiveAtk(c) <= ctx.costValue() - 1)).chosenAfterCost())
                        .destroysTargets().threatensMonsters()
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build(),
                lvUp("lv", "Armed Dragon LV7", LvTiming.END_AFTER_KILL, false))));

        // Armed Dragon LV7 — Cannot be Normal Summoned/Set. Must be Special Summoned by "Armed Dragon LV5". You can send 1
        // monster from your hand to the GY; destroy all monsters your opponent controls with ATK less than or equal to that sent
        // monster's ATK.
        add(r, new SimpleScript(73879377L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("destroy", EffectType.IGNITION)
                        .condition(ctx -> faceUp(ctx.source()))
                        .cost(sendHandMonsterForAtk(ctx -> Integer.MIN_VALUE))
                        .resolve(ctx -> ctx.destroyAll(foesFaceUp(ctx).stream()
                                .filter(c -> ctx.effectiveAtk(c) <= ctx.costValue() - 1).toList()))
                        .threatensMonsters().build())));

        // Level Up! — Send 1 face-up "LV" monster you control to the GY; Special Summon 1 monster from your hand or Deck that is
        // listed in the sent monster's text, ignoring its Summoning conditions.
        add(r, SimpleScript.of(25290459L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .cost(EffectParts.Cost.sending(EffectParts.Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> c.isFaceUp() && isLv(c) && !listedIn(ctx, c).isEmpty()).toList(), 1,
                        (ctx, chosen) -> {
                            ctx.setCostValue((int) chosen.getFirst().data.id());
                            ctx.sendToGraveyard(chosen.getFirst());
                        })))
                .resolve(ctx -> ctx.state().player(ctx.controller()).graveyard().stream()
                        .filter(c -> c.data.id() == ctx.costValue()).findFirst()
                        .ifPresent(sent -> summonFromHandOrDeck(ctx, listedIn(ctx, sent)))).build()));

        // The Graveyard in the Fourth Dimension — Add 2 "LV" monsters from your Graveyard to your Deck and shuffle it.
        add(r, SimpleScript.of(88089103L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(2, (ctx, c) -> lvInGraveyard(ctx).contains(c)))
                .resolve(ctx -> {
                    ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    private static List<CardInstance> lvInGraveyard(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(SodScriptsA::isLv).toList();
    }

    /** « When a Spell Card is activated » : le maillon juste en dessous est l'activation d'une carte Magie. */
    private static boolean spellCardActivationBelow(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.effect().type() == CARD_ACTIVATION && link.source().data.isSpell();
    }

}
