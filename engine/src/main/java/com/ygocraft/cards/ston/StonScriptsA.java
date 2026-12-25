package com.ygocraft.cards.ston;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.cards.ston.StonScripts.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** STON, lot A : les « Six Samurai ». */
final class StonScriptsA {
    private StonScriptsA() {}

    /** Un autre « Six Samurai » face recto au nom différent. */
    private static boolean ally(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c != ctx.source() && c.isFaceUp() && samurai(c)
                && !Filters.hasName(c, ctx.source().data.name()));
    }

    /** « If this card would be destroyed, you can destroy a face-up "Six Samurai" monster you control instead. » */
    private static EffectDefinition shield() {
        return rule("shield", RestrictionKind.DESTROYS_INSTEAD_OF_SELF, (ctx, c) -> c != ctx.source() && c.isFaceUp() && samurai(c));
    }

    /** Yaichi (Posées) et Kamon (face recto) : détruire 1 Magie/Piège ; ce monstre ne déclare pas d'attaque ce tour. */
    private static SimpleScript breaker(long id, boolean set) {
        CardFilter f = Filters.spellTrapOnField().and((ctx, c) -> c.isFaceUp() != set);
        return SimpleScript.of(id, shield(), EffectDefinition.builder("break", IGNITION).oncePerTurn().destroysTargets()
                .condition(ctx -> up(ctx.source()) && ally(ctx))
                .target(Targeting.exactly(1, f))
                .destroysSpellTraps(ctx -> true)
                .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .cost(Cost.of(ctx -> true, ctx -> {
                    int uid = ctx.source().uid;
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.uid == uid);
                }))
                .resolve(ctx -> { if (up(ctx.source()) && ally(ctx) && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());
    }

    private static List<CardInstance> smallSamurai(EffectContext ctx) {
        return summonable(ctx, me(ctx).deck(), c -> samurai(c) && c.data.monster().levelAtMost(3));
    }

    static void register(CardScriptRegistry r) {
        add(r, breaker(64398890L, true));       // Yaichi
        add(r, breaker(90397998L, false));      // Kamon

        // Yariza : attaque directe avec un autre Six Samurai.
        add(r, SimpleScript.of(69025477L, shield(), rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY,
                (ctx, c) -> c == ctx.source() && ally(ctx))));
        // Nisashi : deux attaques avec un autre Six Samurai.
        add(r, SimpleScript.of(31904181L, shield(), rule("twice", RestrictionKind.SECOND_ATTACK,
                (ctx, c) -> c == ctx.source() && ally(ctx))));
        // Irou : au début de la Damage Step contre un monstre face verso : détruit.
        add(r, SimpleScript.of(27782503L, shield(), EffectDefinition.builder("cut", TRIGGER).threatensMonsters()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && ctx.attacker() == ctx.source()
                        && ctx.attackTarget() != null && !ctx.attackTarget().isFaceUp() && ally(ctx))
                .resolve(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    if (ally(ctx) && t != null && t.zone() == ZoneType.MONSTER_ZONE && !t.isFaceUp()) ctx.destroy(t);
                }).build()));

        // Grandmaster of the Six Samurai.
        add(r, SimpleScript.of(83039729L, rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                EffectDefinition.builder("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && samurai(c))).build(),
                EffectDefinition.builder("recover", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.destroyedBy(ctx.source()) == ctx.opponent() && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && samurai(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Great Shogun Shien : Invocation avec 2 Six Samurai ; l'adversaire n'active qu'1 Magie/Piège par tour.
        String activated = "shien_turn";
        add(r, SimpleScript.of(63176202L, shield(),
                EffectDefinition.builder("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && me(ctx).monsters().stream().filter(c -> c.isFaceUp() && samurai(c)).count() >= 2).build(),
                // shortcut: une activation faite avant que Shien soit face recto n'est pas comptée
                EffectDefinition.builder("count", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded a && a.player() == ctx.opponent()
                            && (ctx.isSpellCardActivation(a) || ctx.isTrapCardActivation(a)))
                        ctx.setCardCounter(ctx.source(), activated, ctx.state().turnNumber());
                }).build(),
                rule("limit", RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> c.controller() == ctx.opponent()
                        && !c.data.isMonster() && ctx.cardCounter(ctx.source(), activated) == ctx.state().turnNumber())));

        // Shien's Footsoldier : détruit au combat : 1 « Six Samurai » de Niveau 3 ou moins du Deck.
        add(r, SimpleScript.of(99675356L, EffectDefinition.builder("recruit", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> !smallSamurai(ctx).isEmpty() && me(ctx).freeMonsterZone() >= 0)
                .resolve(ctx -> summonOne(ctx, smallSamurai(ctx))).build()));

        // Legendary Ebon Steed : Équipement « Six Samurai », +200/+200, détruit à la place.
        add(r, new SimpleScript(12324546L, List.of(
                com.ygocraft.cards.mrd.MrdScripts.equipActivation(Filters.faceUpMonster().and((ctx, c) -> samurai(c)), 200, 200),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo((ctx, c) -> samurai(c)),
                rule("shield", RestrictionKind.DESTROYED_INSTEAD, (ctx, c) -> c == ctx.equippedMonster(ctx.source())))));

        // Shien's Castle of Mist : l'attaquant d'un « Six Samurai » perd 500 ATK pendant le calcul.
        add(r, SimpleScript.of(11102908L, act().build(), EffectDefinition.builder("mist", CONTINUOUS).aura(new StatAura(
                (ctx, c) -> ctx.state().damageTiming() == DamageStepTiming.CALCULATION && ctx.attacker() == c
                        && ctx.attackTarget() != null && ctx.attackTarget().isFaceUp() && samurai(ctx.attackTarget()), -500, 0)).build()));

        // Return of the Six Samurai.
        add(r, SimpleScript.of(46874015L, act().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && samurai(c)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)))
                        ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnNumber());
                }).build()));

        // Swift Samurai Storm! : après le 1er combat d'un « Six Samurai » ce tour, tous +300 jusqu'à la fin du tour.
        String storm = "storm_turn";
        add(r, SimpleScript.of(71934924L, act().build(),
                EffectDefinition.builder("watch", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && ctx.source().isFaceUp()
                            && me(ctx).monsters().stream().anyMatch(c -> samurai(c) && ctx.foughtInLastBattle(c)))
                        ctx.setCardCounter(ctx.source(), storm, ctx.state().turnNumber());
                }).build(),
                EffectDefinition.builder("storm", CONTINUOUS).aura(new StatAura((ctx, c) -> c.controller() == ctx.controller() && c.isFaceUp()
                        && c.zone() == ZoneType.MONSTER_ZONE && samurai(c)
                        && ctx.cardCounter(ctx.source(), storm) == ctx.state().turnNumber(), 300, 0)).build()));
    }
}
