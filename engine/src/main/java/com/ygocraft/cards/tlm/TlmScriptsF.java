package com.ygocraft.cards.tlm;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.tlm.TlmScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** TLM, lot F : Pièges et Équipement déclenchés (Hero Signal, Mispolymerization, Token Feastevil, Kozaky's Button, Nitro Unit). */
final class TlmScriptsF {
    private TlmScriptsF() {}

    private static List<CardInstance> heroes(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return Stream.concat(me.hand().stream(), me.deck().stream())
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Elemental HERO") && ctx.level(c) >= 1 && ctx.level(c) <= 4
                        && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean isFusion(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION; }

    private static List<CardInstance> faceUpFusions(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && isFusion(c)).toList();
    }

    private static List<CardInstance> tokens(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(CardInstance::isToken).toList();
    }

    private static boolean justSpecialSummoned(EffectContext ctx, java.util.function.Predicate<CardInstance> what) {
        return ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.type().isSpecial()
                && ctx.state().card(s.uid()) != null && what.test(ctx.state().card(s.uid())));
    }

    static void register(CardScriptRegistry r) {
        // Hero Signal — When a monster you control is destroyed by battle and sent to the Graveyard: Special Summon 1 Level 4
        // or lower "Elemental HERO" monster from your hand or Deck.
        add(r, SimpleScript.of(22020907L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !heroes(ctx).isEmpty()
                        && ctx.recentEvents().stream().anyMatch(e -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c.zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                        }))
                .resolve(ctx -> {
                    List<CardInstance> options = heroes(ctx);
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }).build()));

        // Mispolymerization — Activate only when a Fusion Monster is Special Summoned. Return all face-up Fusion Monsters to
        // their respective Extra Decks.
        add(r, SimpleScript.of(58392024L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> justSpecialSummoned(ctx, c -> c.isFaceUp() && isFusion(c)) && !faceUpFusions(ctx).isEmpty())
                .resolve(ctx -> faceUpFusions(ctx).forEach(ctx::returnToHand)).build()));   // une Fusion « en main » va dans l'Extra Deck

        // Token Feastevil — When a Token(s) is Special Summoned: Destroy as many Tokens on the field as possible, and if you do,
        // inflict 300 damage to your opponent for each Token destroyed.
        add(r, SimpleScript.of(83675475L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> justSpecialSummoned(ctx, CardInstance::isToken))
                .resolve(ctx -> {
                    List<CardInstance> before = tokens(ctx);
                    ctx.destroyAll(before);
                    long gone = before.stream().filter(t -> !tokens(ctx).contains(t)).count();
                    if (gone > 0) ctx.inflictDamage(ctx.opponent(), 300 * (int) gone);
                }).build()));

        // Kozaky's Self-Destruct Button — Inflict 1000 damage to the player who destroyed this Set card.
        // shortcut: seule la destruction envoyée au Cimetière est vue ; « détruite par » = par un effet adverse, sinon par vous.
        add(r, SimpleScript.of(21908319L, EffectDefinition.builder("button", EffectType.TRIGGER)
                .inflictsDamage(EffectParts.DamageThreat.BOTH)
                .when((ctx, e) -> {
                    CardInstance self = ctx.source();
                    return e instanceof DuelEvent.CardMoved m && m.uid() == self.uid && m.to() == ZoneType.GRAVEYARD
                            && m.from() == ZoneType.SPELL_TRAP_ZONE && self.zone() == ZoneType.GRAVEYARD
                            && ctx.destroyedOnFieldThisTurn(self) && !ctx.wasFaceUpWhenItLeftTheField(self);
                })
                .resolve(ctx -> ctx.inflictDamage(ctx.sentToGraveyardByOpponentThisTurn(ctx.source()) ? ctx.opponent() : ctx.controller(), 1000))
                .build()));

        // Nitro Unit — Equip only to a monster on your opponent's side of the field. When the equipped monster is destroyed by
        // battle and sent to the Graveyard, inflict damage to your opponent equal to the ATK of the equipped monster.
        // ATK = ATK imprimée (EDOPro : ATK lue au Cimetière).
        EffectParts.CardFilter foeMonster = Filters.faceUpMonster().and(Filters.controlledByOpponent());
        add(r, new SimpleScript(23842445L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, foeMonster))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(ctx.source(), "nitro", t.uid + 1);
                        }).build(),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(Filters.controlledByOpponent()),
                EffectDefinition.builder("nitro", EffectType.TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.SPELL_TRAP_ZONE && nitroVictim(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance v = nitroVictim(ctx);
                            if (v != null) ctx.inflictDamage(ctx.opponent(), Math.max(0, v.data.monster().atk()));
                        }).build())));
    }

    /** Le monstre équipé par Nitro Unit, s'il vient d'être détruit au combat et envoyé au Cimetière. */
    private static CardInstance nitroVictim(EffectContext ctx) {
        int uid = ctx.previousCardCounter(ctx.source(), "nitro") - 1;
        if (uid < 0) return null;
        CardInstance v = ctx.state().card(uid);
        boolean battle = ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == uid);
        return battle && v != null && v.zone() == ZoneType.GRAVEYARD ? v : null;
    }
}
