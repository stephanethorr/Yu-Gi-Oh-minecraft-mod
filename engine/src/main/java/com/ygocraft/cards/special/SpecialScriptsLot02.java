package com.ygocraft.cards.special;

import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;

/** Lot parallèle 02 : Premium Pack (TCG) et cartes de prix du World Championship 2007. */
public final class SpecialScriptsLot02 {
    private SpecialScriptsLot02() {}

    private static EffectDefinition rule(String key, RestrictionKind kind, com.ygocraft.engine.effect.EffectParts.CardFilter filter) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, filter).build();
    }

    /** Monstre Rituel sans effet : la Magie Rituelle fait tout, il suffit d'un script. */
    private static SimpleScript ritualMonster(long id) {
        return SimpleScript.of(id, rule("ritual_only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()));
    }

    private static EffectDefinition.Builder act() { return EffectDefinition.builder("activate", CARD_ACTIVATION); }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static List<CardInstance> magicians(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> Filters.hasName(c, "Dark Magician") && ctx.canBeSpecialSummoned(c)).toList();
    }

    static void register(CardScriptRegistry r) {
        r.register(ritualMonster(30208479L));                                 // Magician of Black Chaos
        r.register(MrlScripts.ritualSpell(76792184L, 30208479L));             // Black Magic Ritual
        r.register(ritualMonster(69123138L));                                 // Zera the Mant
        r.register(MrlScripts.ritualSpell(81756897L, 69123138L));             // Zera Ritual
        r.register(ritualMonster(26932788L));                                 // Javelin Beetle
        r.register(MrlScripts.ritualSpell(41182875L, 26932788L));             // Javelin Beetle Pact

        // Marshmallon : indestructible au combat ; attaquée face verso, l'attaquant perd 1000.
        r.register(SimpleScript.of(31305911L, rule("soft", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                EffectDefinition.builder("sweet", EffectType.TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && ctx.attackTarget() == ctx.source() && ctx.attackTargetWasFaceDown())
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build()));
        // Marshmallon Glasses : avec Marshmallon, l'adversaire ne peut attaquer qu'elle.
        r.register(SimpleScript.of(66865880L, act().build(),
                rule("glasses", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c.controller() == ctx.controller()
                        && c.zone() == ZoneType.MONSTER_ZONE && !Filters.hasName(c, "Marshmallon")
                        && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && Filters.hasName(m, "Marshmallon")))));
        // Gemini Imps : depuis la main, annule ce qui pourrait vous faire défausser, puis piochez 1.
        r.register(SimpleScript.of(67688478L, EffectDefinition.builder("imps", EffectType.QUICK).fromHand().drawsCards()
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.controller() == ctx.opponent() && link.effect().makesDiscard()
                            && (link.source().data.isMonster() || link.effect().type() == CARD_ACTIVATION);
                })
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source())))
                .resolve(ctx -> {
                    ctx.negateActivation(ctx.respondingTo());
                    ctx.then();
                    ctx.draw(ctx.controller(), 1);
                }).threatensMonsters(MonsterThreat.NEGATED_MONSTER).build()));
        // Return Zombie : main vide, 500 LP à votre Standby Phase, revient du Cimetière.
        r.register(SimpleScript.of(3072077L, EffectDefinition.builder("grave_return", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == ctx.controller()
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> ctx.state().player(ctx.controller()).hand().isEmpty()).cost(Cost.payLp(500))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().player(ctx.controller()).hand().isEmpty()) ctx.returnToHand(ctx.source());
                }).build()));
        // Shield Crush : détruit 1 monstre en Défense.
        r.register(SimpleScript.of(30683373L, act().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .target(Targeting.exactly(1, Filters.defensePosition()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
        // Dark Magic Curtain : la moitié des LP, un « Dark Magician » du Deck ; aucune autre Invocation ce tour.
        r.register(SimpleScript.of(99789342L, act().specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !magicians(ctx).isEmpty())
                .cost(Cost.of(ctx -> !ctx.hasSummonedThisTurn(ctx.controller()),
                        ctx -> ctx.payLifePoints(ctx.state().player(ctx.controller()).lifePoints() / 2)))
                .resolve(ctx -> {
                    List<CardInstance> found = magicians(ctx);
                    if (!found.isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0) {
                        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        ctx.shuffleDeck(ctx.controller());
                    }
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SUMMON, (c2, c) -> true);
                }).build()));
        // Legacy of Yata-Garasu : piochez 1, ou 2 face à un monstre Spirit.
        r.register(SimpleScript.of(30461781L, act().drawsCards()
                .resolve(ctx -> {
                    boolean spirit = ctx.state().player(ctx.opponent()).monsters().stream()
                            .anyMatch(m -> up(m) && m.data.monster().has(MonsterAbility.SPIRIT));
                    boolean two = spirit && ctx.chooseOption(ctx.controller(), "ygocraft.select.effect",
                            List.of("ygocraft.option.draw_one", "ygocraft.option.draw_two")) == 1;
                    ctx.draw(ctx.controller(), two ? 2 : 1);
                }).build()));

        // World Championship 2007 : deux cartes de prix (Sacrifices), et « Get Your Game On! ».
        r.register(SpecialScriptsJ.prize(501000006L, MonsterRace.BEAST));
        r.register(SpecialScriptsJ.prize(501000007L, MonsterRace.THUNDER));
        r.register(SimpleScript.of(111000561L, act().build(),
                rule("double", RestrictionKind.DOUBLE_ATK, (ctx, c) -> c.controller() == ctx.controller() && c.data.isMonster()
                        && (Filters.isArchetype(c, "Elemental HERO") || Filters.isArchetype(c, "Neo-Spacian")))));
    }
}
