package com.ygocraft.cards.ast;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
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
import static com.ygocraft.cards.ast.AstScripts.faceUpOnField;

/**
 * AST, lot F : effets de monstres activés (Ignition) — coût « défausser / Sacrifier / envoyer », pièces à lancer — et
 * trois effets de combat (Two Thousand Needles, Disc Fighter, Legendary Jujitsu Master).
 */
public final class AstScriptsF {
    private AstScriptsF() {}

    static void register(CardScriptRegistry r) {
        // Avatar of The Pot — By sending 1 "Pot of Greed" from your hand to the Graveyard, draw 3 cards from your Deck.
        add(r, SimpleScript.of(99284890L, EffectDefinition.builder("avatar", EffectType.IGNITION)
                .condition(ctx -> faceUpOnField(ctx.source()))
                .cost(EffectParts.Cost.sending(EffectParts.Cost.choose("ygocraft.select.send_to_graveyard", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.name().equals("Pot of Greed")).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .drawsCards().resolve(ctx -> ctx.draw(ctx.controller(), 3)).build()));

        // Lady Ninja Yae — By discarding 1 WIND monster from your hand to the Graveyard, return all Spell and Trap Cards on your
        // opponent's side of the field to the owner's hand.
        add(r, SimpleScript.of(82005435L, EffectDefinition.builder("yae", EffectType.IGNITION)
                .condition(ctx -> faceUpOnField(ctx.source()) && !ctx.state().player(ctx.opponent()).spellTraps().isEmpty())
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.isMonster() && c.data.monster().attribute() == Attribute.WIND).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> ctx.state().player(ctx.opponent()).spellTraps().forEach(ctx::returnToHand)).build()));

        // Man-Thro' Tro' — By Tributing 1 Normal Monster (except a Token) on your side of the field, inflict 800 points of
        // damage to your opponent's Life Points.
        add(r, SimpleScript.of(43714890L, EffectDefinition.builder("tro", EffectType.IGNITION).inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> faceUpOnField(ctx.source()))
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(m -> !m.isToken() && m.isNormalMonster()).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800)).build()));

        // 3-Hump Lacooda — If there are 3 face-up "3-Hump Lacooda" cards on your side of the field, Tribute 2 of them to draw 3 cards.
        add(r, SimpleScript.of(86988864L, EffectDefinition.builder("lacooda", EffectType.IGNITION)
                .condition(ctx -> faceUpOnField(ctx.source()) && lacoodas(ctx).size() >= 3)
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", AstScriptsF::lacoodas, 2, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .drawsCards().resolve(ctx -> ctx.draw(ctx.controller(), 3)).build()));

        // Blowback Dragon — Once per turn: You can target 1 card your opponent controls; toss a coin 3 times and destroy that
        // target if at least 2 of the results are heads.
        add(r, SimpleScript.of(25551951L, EffectDefinition.builder("blowback", EffectType.IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> faceUpOnField(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.opponent() && c.zone().isOnField()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.tossCoins(3).stream().filter(h -> h).count() >= 2 && ctx.isStillValidTarget(t)) ctx.destroy(t);
                }).build()));

        // Sand Gambler — Toss a coin 3 times. If all 3 results are Heads, destroy all monsters on your opponent's side of the
        // field. If all 3 results are Tails, destroy all monsters on your side of the field. You can only activate this effect
        // once per turn, during your Main Phase.
        add(r, SimpleScript.of(50593156L, EffectDefinition.builder("gambler", EffectType.IGNITION).oncePerTurn()
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> faceUpOnField(ctx.source()))
                .resolve(ctx -> {
                    List<Boolean> tosses = ctx.tossCoins(3);
                    if (tosses.stream().allMatch(h -> h)) List.copyOf(ctx.state().player(ctx.opponent()).monsters()).forEach(ctx::destroy);
                    else if (tosses.stream().noneMatch(h -> h)) List.copyOf(ctx.state().player(ctx.controller()).monsters()).forEach(ctx::destroy);
                }).build()));

        // Zaborg the Thunder Monarch — If this card is Tribute Summoned: Target 1 monster on the field; destroy that target.
        add(r, SimpleScript.of(51945556L, EffectDefinition.builder("zaborg", EffectType.TRIGGER).destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                .target(Targeting.exactly(1, Filters.monsterOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Two Thousand Needles — When this Defense Position card is attacked and the ATK of the attacking monster is lower than the
        // DEF of this card, destroy the attacking monster at the end of the Damage Step.
        add(r, SimpleScript.of(83228073L, EffectDefinition.builder("needles", EffectType.CONTINUOUS)
                .afterBeingAttacked((ctx, atk) -> {
                    if (ctx.source().position().isDefense() && ctx.effectiveAtk(atk) < ctx.effectiveDef(ctx.source()))
                        ctx.destroyWeakerAttackerAfterBattle();
                }).build()));

        // Disc Fighter — If this card attacks a Defense Position monster with DEF 2000 or more, destroy the monster with this
        // card's effect without applying damage calculation.
        add(r, SimpleScript.of(19612721L, EffectDefinition.builder("disc", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid
                        && heavyDefender(ctx))
                .resolve(ctx -> {
                    CardInstance foe = ctx.attackTarget();
                    if (foe == null || !heavyDefender(ctx) || !ctx.negateAttack()) return;      // pas de calcul des dommages
                    ctx.destroy(foe);
                }).build()));

        // Legendary Jujitsu Master — If this Defense Position card battled a monster, at the end of the Damage Step: Place that
        // monster on the top of the Deck.
        add(r, com.ygocraft.cards.ioc.IocScriptsB.afterBattle(25773409L, "jujitsu",
                (ctx, foe) -> ctx.source().position() == BattlePosition.FACE_UP_DEFENSE, (ctx, foe) -> ctx.sendToDeckTop(foe)));
    }

    // ------------------------------------------------------------------ aides

    private static boolean heavyDefender(EffectContext ctx) {
        CardInstance foe = ctx.attackTarget();
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE && foe.position().isDefense() && ctx.effectiveDef(foe) >= 2000;
    }

    private static List<CardInstance> lacoodas(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m.isFaceUp() && m.data.name().equals("3-Hump Lacooda")).toList();
    }
}
