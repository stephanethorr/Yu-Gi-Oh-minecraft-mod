package com.ygocraft.cards.een;

import com.ygocraft.cards.fusion.FusionScripts;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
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

import java.util.List;

import static com.ygocraft.cards.een.EenScripts.add;
import static com.ygocraft.cards.een.EenScriptsA.faceUp;
import static com.ygocraft.cards.een.EenScriptsA.me;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** EEN, lot C : cartes à règle propre (Wildheart, Familiar-Possessed, Dark Deal…) et monstres d'Extra Deck. */
final class EenScriptsC {
    private EenScriptsC() {}

    /**
     * Familiar-Possessed — You can Special Summon this card (from your hand or Deck) by sending 1 face-up [Charmer] and 1 face-up
     * [Attribute] monster you control to the GY. If this card Special Summoned by its own effect attacks a Defense Position
     * monster, inflict piercing battle damage.
     */
    private static SimpleScript familiar(long id, String charmer, Attribute attribute) {
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 2
                        && mats.stream().allMatch(CardInstance::isFaceUp)
                        && (Filters.hasName(mats.get(0), charmer) && ctx.hasAttribute(mats.get(1), attribute)
                        || Filters.hasName(mats.get(1), charmer) && ctx.hasAttribute(mats.get(0), attribute))).build(),
                EffectDefinition.builder("from_deck", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.PROCEDURE_ALSO_FROM_DECK, (ctx, c) -> false).build(),
                EffectDefinition.builder("pierce", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.PIERCING, (ctx, c) -> c == ctx.source() && ctx.summonedByOwnProcedure(c)).build()));
    }

    /** « Change that target's battle position. (Flip Effects are not activated.) » */
    private static void switchPosition(EffectContext ctx, CardInstance t) {
        if (!t.isFaceUp()) ctx.flipWithoutEffect(t, BattlePosition.FACE_UP_ATTACK);
        else ctx.changePosition(t, t.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
    }

    private static void switchTarget(EffectContext ctx) {
        if (ctx.isStillValidTarget(ctx.target(0))) switchPosition(ctx, ctx.target(0));
    }

    private static EffectDefinition continuous(String key, RestrictionKind kind, CardFilter affected) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).restriction(kind, affected).build();
    }

    /** « Must be Fusion Summoned and cannot be Special Summoned by other ways. » */
    private static EffectDefinition fusionOnly() {
        return continuous("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false);
    }

    /** Procédure « by banishing the above cards you control ». */
    private static EffectDefinition contact(String... materials) {
        return EffectDefinition.builder("procedure", EffectType.CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == materials.length
                && List.of(materials).stream().allMatch(n -> mats.stream().anyMatch(c -> Filters.hasName(c, n)))).build();
    }

    private static int opponentMonsters(EffectContext ctx) { return ctx.state().player(ctx.opponent()).monsters().size(); }

    static void register(CardScriptRegistry r) {
        // Elemental HERO Wildheart — This card is unaffected by Trap effects.
        add(r, SimpleScript.of(86188410L, continuous("wild", RestrictionKind.UNAFFECTED_BY_TRAPS, Filters.self())));

        // Infernal Incinerator — This card can only be Normal Summoned or Set by discarding all other card(s) in your hand and
        // Tributing 1 card you control with 2000 or more ATK. Gains 200 ATK for each monster your opponent controls. Loses 500 ATK
        // for each other monster you control.
        add(r, new SimpleScript(23309606L, List.of(continuous("furnace", RestrictionKind.NORMAL_SUMMON_DISCARDS_HAND, (ctx, c) -> false),
                EffectDefinition.builder("burning", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 200 * opponentMonsters(ctx) - 500 * (int) me(ctx).monsters().stream().filter(c -> c != ctx.source()).count(), ctx -> 0).build())));

        add(r, familiar(31887905L, "Aussa the Earth Charmer", Attribute.EARTH));
        add(r, familiar(68881650L, "Eria the Water Charmer", Attribute.WATER));
        add(r, familiar(4376659L, "Hiita the Fire Charmer", Attribute.FIRE));
        add(r, familiar(31764354L, "Wynn the Wind Charmer", Attribute.WIND));

        // Feather Shot — Target 1 face-up "Elemental HERO Avian" you control; during this turn, that target can attack a number of
        // times equal to the number of monsters you control when this card resolves, but cannot attack directly, and other monsters
        // you control cannot attack this turn. (Attaque directe interdite seulement s'il gagne des attaques, comme EDOPro.)
        add(r, SimpleScript.of(19394153L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.controller() && ctx.state().turnNumber() > 1 && ctx.state().phase() == Phase.MAIN1)
                .target(Targeting.exactly(1, (ctx, c) -> faceUp(c) && c.controller() == ctx.controller() && Filters.hasName(c, "Elemental HERO Avian")))
                .cost(Cost.of(ctx -> true, ctx -> {
                    CardInstance avian = ctx.target(0);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c != avian && c.controller() == c2.controller());
                }))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    int n = me(ctx).monsters().size(), inc = t.incarnation();
                    if (!ctx.isStillValidTarget(t) || n < 2) return;
                    ctx.allowAttacks(t, n);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (c2, c) -> c == t && c.incarnation() == inc);
                }).build()));

        // Dark Deal — When your opponent activates a Normal Spell Card: Pay 1000 Life Points; the effect of that Normal Spell Card
        // becomes "Your opponent discards 1 random card". (« Your opponent » = celui du joueur de la Magie : vous.)
        add(r, SimpleScript.of(65824822L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.controller() == ctx.opponent() && link.effect().type() == CARD_ACTIVATION
                            && link.source().data.spellType() == SpellType.NORMAL && !me(ctx).hand().isEmpty();
                })
                .cost(Cost.payLp(1000))
                .resolve(ctx -> ctx.replaceEffect(ctx.respondingTo(), c2 -> c2.discardRandom(c2.opponent(), 1))).build()));

        // Non-Fusion Area — Neither player can Fusion Summon.
        add(r, new SimpleScript(27581098L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                continuous("no_fusion", RestrictionKind.NO_FUSION_SUMMONS, (ctx, c) -> false))));

        extraDeck(r);
    }

    private static void extraDeck(CardScriptRegistry r) {
        // VW-Tiger Catapult — You can discard 1 card, then target 1 monster your opponent controls; change that target's battle
        // position. (Flip Effects are not activated.)
        r.register(new SimpleScript(58859575L, List.of(contact("V-Tiger Jet", "W-Wing Catapult"),
                EffectDefinition.builder("vw_position", EffectType.IGNITION).cost(MfcScripts.discardOne())
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(EenScriptsC::switchTarget).build())));

        // VWXYZ-Dragon Catapult Cannon — Once per turn: You can target 1 card your opponent controls; banish that target. When this
        // card declares an attack on an opponent's monster: You can target the attack target; change its battle position.
        r.register(new SimpleScript(84243274L, List.of(contact("VW-Tiger Catapult", "XYZ-Dragon Cannon"),
                EffectDefinition.builder("vwxyz_banish", EffectType.IGNITION).oncePerTurn()
                        .target(Targeting.exactly(1, Filters.controlledByOpponent().and((ctx, c) -> c.zone().isOnField())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }).build(),
                EffectDefinition.builder("vwxyz_turn", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid && ctx.attackTarget() != null)
                        .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attackTarget()))
                        .resolve(EenScriptsC::switchTarget).build())));

        // Cyber Blader — While your opponent controls only 1 monster, this card cannot be destroyed by battle. Only 2 monsters:
        // double this card's ATK. Only 3 monsters: negate the effects of your opponent's Spell, Trap, and Effect Monster Cards.
        // (Effets activés, à leur résolution, comme EDOPro. Pas de substitut de Matériel : MaterialRules.substitute.)
        r.register(new SimpleScript(10248389L, List.of(
                continuous("pas_de_deux", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source() && opponentMonsters(ctx) == 1),
                continuous("pas_de_trois", RestrictionKind.DOUBLE_ATK, (ctx, c) -> c == ctx.source() && opponentMonsters(ctx) == 2),
                continuous("pas_de_quatre", RestrictionKind.NEGATE_OPPONENT_ACTIVATIONS, (ctx, c) -> opponentMonsters(ctx) == 3))));

        // Elemental HERO Rampart Blaster — This card can attack while in face-up Defense Position, but only if your opponent
        // controls no monsters, and if it does, this card's ATK is halved during damage calculation only.
        r.register(new SimpleScript(47737087L, List.of(fusionOnly(),
                continuous("rampart", RestrictionKind.CAN_ATTACK_IN_DEFENSE, (ctx, c) -> c == ctx.source() && opponentMonsters(ctx) == 0),
                continuous("rampart_half", RestrictionKind.HALVE_ATK, (ctx, c) -> c == ctx.source() && ctx.attacker() == c
                        && c.position().isDefense() && ctx.state().damageTiming() == DamageStepTiming.CALCULATION))));

        // Elemental HERO Tempest — You can send 1 other card you control to the Graveyard to target 1 monster you control; while this
        // card is face-up on the field, that monster cannot be destroyed by battle.
        r.register(new SimpleScript(83121692L, List.of(fusionOnly(),
                EffectDefinition.builder("tempest", EffectType.IGNITION)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> ctx.state().allCards().stream()
                                .filter(c -> c != ctx.source() && c.zone().isOnField() && c.controller() == ctx.controller()).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByYou())).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (faceUp(ctx.source()) && ctx.isStillValidTarget(t)) ctx.setCardCounter(ctx.source(), "tempest_" + t.uid, t.incarnation() + 1);
                        }).build(),
                continuous("tempest_guard", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> ctx.cardCounter(ctx.source(), "tempest_" + c.uid) == c.incarnation() + 1))));

        // Elemental HERO Wildedge — This card can attack every monster your opponent controls (one attack on each per Battle Phase).
        r.register(new SimpleScript(10526791L, List.of(fusionOnly(), continuous("wildedge", RestrictionKind.ATTACKS_ALL_MONSTERS, Filters.self()))));

        // Elemental HERO Shining Flare Wingman — Gains 300 ATK for each "Elemental HERO" card in your Graveyard. When this card
        // destroys a monster by battle and sends it to the Graveyard: Inflict damage to your opponent equal to its ATK in the GY.
        r.register(new SimpleScript(25366484L, List.of(fusionOnly(), FusionScripts.skydive(),
                EffectDefinition.builder("shining", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 300 * (int) me(ctx).graveyard().stream().filter(c -> Filters.isArchetype(c, "Elemental HERO")).count(), ctx -> 0).build())));
    }
}
