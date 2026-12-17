package com.ygocraft.cards.tlm;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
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
import java.util.function.Predicate;

import static com.ygocraft.cards.tlm.TlmScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** TLM, lot A : cartes branchées sur des primitives existantes (dommages, combat, retournement face verso, contre-Pièges). */
final class TlmScriptsA {
    private TlmScriptsA() {}

    static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    static boolean flipSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP;
    }

    static boolean destroyedToGraveyard(EffectContext ctx, DuelEvent e, boolean byBattle) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() == byBattle && d.uid() == ctx.source().uid
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static final Targeting OPPONENT_MONSTER = Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent()));

    /** « Once per turn, you can flip this card into face-down Defense Position. » (modèle : Golem Sentry). */
    static EffectDefinition hide() {
        return EffectDefinition.builder("hide", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> faceUp(ctx.source()) && ctx.faceDownAllowed())
                .resolve(ctx -> { if (faceUp(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); }).build();
    }

    /** Contre-Piège « When your opponent activates a [Continuous] card of this kind: negate the activation and destroy it ». */
    private static SimpleScript counterContinuous(long id, Predicate<CardInstance> kind) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.effect().type() == CARD_ACTIVATION && link.source().controller() == ctx.opponent()
                            && kind.test(link.source());
                })
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build());
    }

    private static List<CardInstance> mineGolems(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && Filters.hasName(c, "Mine Golem")).toList();
    }

    private static List<CardInstance> graveBatterymen(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isMonster() && c.data.name().contains("Batteryman") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> deckRocks(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.ROCK).toList();
    }

    static void register(CardScriptRegistry r) {
        // Winged Kuriboh — If this card on the field is destroyed and sent to the Graveyard: For the rest of this turn, you
        // take no battle damage.
        add(r, SimpleScript.of(57116034L, EffectDefinition.builder("wing", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, (c2, c) -> true)).build()));

        // Des Wombat — Any damage to you from a card effect becomes 0.
        add(r, SimpleScript.of(9637706L, EffectDefinition.builder("wombat", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CONTROLLER_TAKES_NO_EFFECT_DAMAGE, (ctx, c) -> true).build()));

        // Monk Fighter — Battle Damage to this card's controller from a battle involving this card becomes 0.
        add(r, SimpleScript.of(3810071L, EffectDefinition.builder("monk", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, Filters.self()).build()));

        // Master Monk — Cannot be Normal Summoned/Set. Special Summon only by Tributing 1 "Monk Fighter". Can attack twice.
        add(r, new SimpleScript(49814180L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                        .summonProcedure((ctx, mats) -> mats.size() == 1 && Filters.hasName(mats.getFirst(), "Monk Fighter")).build(),
                EffectDefinition.builder("twice", EffectType.CONTINUOUS).restriction(RestrictionKind.SECOND_ATTACK, Filters.self()).build())));

        // Mine Golem — When this card is destroyed by battle and sent to the Graveyard, inflict 500 damage to your opponent.
        add(r, SimpleScript.of(76321376L, EffectDefinition.builder("mine", TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .when((ctx, e) -> destroyedToGraveyard(ctx, e, true))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));

        // Minefield Eruption — Inflict 1000 damage to your opponent for each face-up "Mine Golem" on your side of the field.
        // After that, destroy all face-up "Mine Golem"(s) on your side of the field.
        add(r, SimpleScript.of(85519211L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !mineGolems(ctx).isEmpty())
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .resolve(ctx -> {
                    ctx.inflictDamage(ctx.opponent(), 1000 * mineGolems(ctx).size());
                    ctx.then();
                    ctx.destroyAll(mineGolems(ctx));
                }).build()));

        // Rock Bombardment — Send 1 Rock monster from your Deck to the GY; inflict 500 damage to your opponent.
        add(r, SimpleScript.of(20781762L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !deckRocks(ctx).isEmpty()).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .resolve(ctx -> {
                    List<CardInstance> rocks = deckRocks(ctx);
                    if (rocks.isEmpty()) return;
                    CardInstance rock = ctx.select("ygocraft.select.send_to_graveyard", rocks, 1, 1).getFirst();
                    ctx.sendToGraveyard(rock);
                    if (ctx.state().card(rock.uid).zone() == ZoneType.GRAVEYARD) ctx.inflictDamage(ctx.opponent(), 500);
                }).build()));

        // Battery Charger — Pay 500 Life Points. Special Summon 1 "Batteryman" monster from your Graveyard.
        add(r, SimpleScript.of(61181383L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .cost(EffectParts.Cost.payLp(500))
                .condition(ctx -> !graveBatterymen(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> options = graveBatterymen(ctx);
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }).build()));

        // White Ninja — FLIP: Target 1 Defense Position monster on the field; destroy that target.
        add(r, SimpleScript.of(1571945L, EffectDefinition.builder("flip", EffectType.FLIP).destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.position().isDefense()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.position().isDefense()) ctx.destroy(t);
                }).build()));

        // Spell-Stopping Statute — Activate only when your opponent activates a Continuous Spell Card. Negate the activation and
        // the effect of the card and destroy it.
        add(r, counterContinuous(10069180L, c -> c.data.isSpell() && c.data.spellType() == SpellType.CONTINUOUS));
        // Royal Surrender — … when your opponent activates a Continuous Trap Card. …
        add(r, counterContinuous(56058888L, c -> c.data.isTrap() && c.data.trapType() == TrapType.CONTINUOUS));

        // Hieracosphinx — Your opponent cannot select a face-down Defense Position monster as an attack target.
        add(r, SimpleScript.of(82260502L, EffectDefinition.builder("sphinx", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c.controller() == ctx.controller()
                        && c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_DOWN_DEFENSE).build()));

        // Millennium Scorpion — Each time this card destroys 1 monster on your opponent's side of the field by battle and sends
        // it to the Graveyard, this card gains 500 ATK.
        add(r, SimpleScript.of(82482194L, EffectDefinition.builder("scorpion", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && faceUp(ctx.source())
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent() && c.zone() == ZoneType.GRAVEYARD))
                .resolve(ctx -> { if (faceUp(ctx.source())) ctx.modifyStats(ctx.source(), 500, 0); }).build()));

        // Moai Interceptor Cannons — Once per turn, you can flip this card into face-down Defense Position.
        add(r, SimpleScript.of(45159319L, hide()));

        // Guardian Statue — Once per turn, you can flip this card into face-down Defense Position. When this card is Flip
        // Summoned, return 1 monster on your opponent's side of the field to its owner's hand.
        add(r, new SimpleScript(75209824L, List.of(hide(),
                EffectDefinition.builder("bounce", TRIGGER).when(TlmScriptsA::flipSummoned).target(OPPONENT_MONSTER)
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build())));

        // Medusa Worm — Once per turn, you can flip this card into face-down Defense Position. When this card is Flip Summoned,
        // destroy 1 monster on your opponent's side of the field.
        add(r, new SimpleScript(2694423L, List.of(hide(),
                EffectDefinition.builder("destroy", TRIGGER).when(TlmScriptsA::flipSummoned).target(OPPONENT_MONSTER)
                        .destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));
    }
}
