package com.ygocraft.cards.ast;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.ast.AstScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * AST, lot L : règles propres à un monstre ou à un équipement — Grave Protector, The End of Anubis, Double Coston, The Unhappy Girl,
 * King of the Swamp, The Kick Man, Amplifier.
 */
public final class AstScriptsL {
    private AstScriptsL() {}

    static void register(CardScriptRegistry r) {
        // Grave Protector — Any monster destroyed by battle is shuffled into the Deck instead of going to the Graveyard.
        add(r, SimpleScript.of(11448373L, EffectDefinition.builder("protector", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.BATTLE_VICTIMS_SHUFFLED_INTO_DECK, (ctx, c) -> c.data.isMonster()).build()));

        // The End of Anubis — While face-up on the field, all effects of Spell, Trap and Monster Cards that target a card(s) in the
        // Graveyard or that activate in the Graveyard are negated.
        add(r, SimpleScript.of(65403020L, EffectDefinition.builder("anubis", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.NEGATE_GRAVEYARD_EFFECTS, (ctx, c) -> false).build()));

        // Double Coston — This card can be treated as 2 Tributes for the Tribute Summon of a DARK monster.
        add(r, SimpleScript.of(44436472L, EffectDefinition.builder("double", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.DOUBLE_TRIBUTE, (ctx, summoned) -> ctx.hasAttribute(summoned, Attribute.DARK)).build()));

        // The Unhappy Girl — While in face-up Attack Position, this card is not destroyed by battle (damage is applied normally).
        // A monster that battled with this card cannot change its battle position (except by a card effect) or attack while this
        // card is in face-up Attack Position.
        add(r, new SimpleScript(27618634L, List.of(
                EffectDefinition.builder("sturdy", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.source() && c.position() == BattlePosition.FACE_UP_ATTACK).build(),
                EffectDefinition.builder("track", EffectType.CONTINUOUS).onEvent(AstScriptsL::trackBattlers).build(),
                EffectDefinition.builder("no_attack", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK, AstScriptsL::bound).build(),
                EffectDefinition.builder("no_position", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_CHANGE_POSITION, AstScriptsL::bound).build())));

        // King of the Swamp — Substitute for any 1 Fusion Material (règle générale : MaterialRules.substitute, d'après le texte).
        // You can discard this card; add 1 "Polymerization" from your Deck to your hand.
        add(r, SimpleScript.of(79109599L, EffectDefinition.builder("search", EffectType.IGNITION).fromHand()
                .condition(ctx -> !polymerizations(ctx).isEmpty())
                .cost(Cost.of(ctx -> !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS), ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> {
                    List<CardInstance> found = polymerizations(ctx);
                    if (found.isEmpty()) return;
                    ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // The Kick Man — When this card is Special Summoned, you can equip 1 appropriate Equip Spell Card from your Graveyard to it.
        add(r, SimpleScript.of(90407382L, EffectDefinition.builder("equip", EffectType.TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SPECIAL)
                .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou())
                        .and((ctx, c) -> c.data.isSpell() && c.data.spellType() == SpellType.EQUIP && ctx.canEquipTo(c, ctx.source())
                                && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp() && ctx.isStillValidTarget(t))
                        ctx.equipWithoutActivating(t, ctx.source());
                }).build()));

        // Amplifier — Equip only to "Jinzo". The equipped monster's effect does not negate the effects of its controller's Trap Cards.
        // When this card is removed from the field, destroy the equipped monster. Its activation and effect cannot be negated.
        add(r, new SimpleScript(303660L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> isJinzo(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.source().zone().isOnField() || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(t, "amplifier", ctx.source().uid + 1);
                        }).build(),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo((ctx, m) -> isJinzo(m)),
                EffectDefinition.builder("amplify", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.DOES_NOT_NEGATE_OWN_TRAPS, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                EffectDefinition.builder("unnegatable", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_NEGATED, (ctx, c) -> false).build(),
                EffectDefinition.builder("collapse", EffectType.TRIGGER).threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField())
                        .resolve(ctx -> ctx.state().monstersOnField().stream()
                                .filter(c -> ctx.cardCounter(c, "amplifier") == ctx.source().uid + 1).toList().forEach(ctx::destroy)).build())));
    }

    private static boolean isJinzo(CardInstance c) { return c.data.name().equals("Jinzo"); }

    private static List<CardInstance> polymerizations(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.name().equals("Polymerization")).toList();
    }

    /** Le monstre a combattu cette carte (retenu par un compteur sur lui) et elle est toujours en Attaque face recto. */
    private static boolean bound(EffectContext ctx, CardInstance c) {
        return ctx.cardCounter(c, "unhappy") == ctx.source().uid + 1 && ctx.source().position() == BattlePosition.FACE_UP_ATTACK;
    }

    /** Retient l'adversaire déclaré ; il compte comme « ayant combattu » dès qu'il a réellement participé au calcul des dommages. */
    private static void trackBattlers(EffectContext ctx, DuelEvent e) {
        CardInstance ug = ctx.source();
        if (e instanceof DuelEvent.AttackDeclared a && ug.position() == BattlePosition.FACE_UP_ATTACK
                && (a.attackerUid() == ug.uid || a.targetUid() == ug.uid))
            ctx.setCardCounter(ug, "pending", (a.attackerUid() == ug.uid ? a.targetUid() : a.attackerUid()) + 1);
        int pending = ctx.cardCounter(ug, "pending") - 1;
        if (pending >= 0) {
            CardInstance foe = ctx.state().card(pending);
            if (foe != null && foe.zone() == ZoneType.MONSTER_ZONE && ug.position() == BattlePosition.FACE_UP_ATTACK
                    && ctx.involvedInDamageCalculationThisTurn().contains(foe)) {
                ctx.setCardCounter(foe, "unhappy", ug.uid + 1);
                ctx.setCardCounter(ug, "pending", 0);
            }
        }
        if (e instanceof DuelEvent.PositionChanged p && p.uid() == ug.uid)       // un changement de position efface la restriction
            for (CardInstance c : ctx.state().monstersOnField())
                if (ctx.cardCounter(c, "unhappy") == ug.uid + 1) ctx.setCardCounter(c, "unhappy", 0);
    }
}
