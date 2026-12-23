package com.ygocraft.cards.glas;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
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
import java.util.Set;

import static com.ygocraft.cards.glas.GlasScripts.add;
import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.engine.effect.EffectContext.FOG_COUNTER;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** GLAS, lot A : les « Cloudian » et leurs Compteurs de Brouillard. */
final class GlasScriptsA {
    private GlasScriptsA() {}

    static boolean cloudian(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Cloudian"); }

    static int fog(EffectContext ctx, CardInstance c) { return ctx.cardCounter(c, FOG_COUNTER); }

    static List<CardInstance> faceUpMonsters(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
    }

    static int fogOnField(EffectContext ctx) { return faceUpMonsters(ctx).stream().mapToInt(c -> fog(ctx, c)).sum(); }

    static void addFog(EffectContext ctx, CardInstance c, int n) {
        if (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()) ctx.setCardCounter(c, FOG_COUNTER, fog(ctx, c) + n);
    }

    /** « This card cannot be destroyed by battle. If this card is in face-up Defense Position, destroy it. » */
    private static EffectDefinition[] cloudBody(EffectDefinition... more) {
        List<EffectDefinition> out = new ArrayList<>(List.of(
                rule("battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                rule("no_defense", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> !c.isFaceUp() || c.position().isAttack())));
        out.addAll(List.of(more));
        return out.toArray(EffectDefinition[]::new);
    }

    /** « When you Normal Summon this card, place 1 Fog Counter on it for each "Cloudian" monster on the field. » */
    private static EffectDefinition fogOnSummon() {
        return EffectDefinition.builder("gather", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && s.type() != com.ygocraft.engine.summon.SummonType.SPECIAL && s.player() == ctx.controller())
                .resolve(ctx -> addFog(ctx, ctx.source(), (int) faceUpMonsters(ctx).stream().filter(GlasScriptsA::cloudian).count()))
                .build();
    }

    /** Retirer n Compteurs de Brouillard de cette carte (coût). */
    private static Cost removeOwn(int n) {
        return Cost.of(ctx -> fog(ctx, ctx.source()) >= n, ctx -> ctx.setCardCounter(ctx.source(), FOG_COUNTER, fog(ctx, ctx.source()) - n));
    }

    private static final CardData CLOUD_TOKEN = CardData.monster(56597273L, "Cloudian Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.WATER, MonsterRace.FAIRY, 1, 0, 0), "");

    private static List<CardInstance> smokeBalls(EffectContext ctx) {
        List<CardInstance> from = new ArrayList<>(me(ctx).deck());
        from.addAll(me(ctx).graveyard());
        from.addAll(foe(ctx).graveyard());
        return summonable(ctx, from, c -> Filters.hasName(c, "Cloudian - Smoke Ball"));
    }

    static void register(CardScriptRegistry r) {
        add(r, SimpleScript.of(57610714L, cloudBody(                                                  // Eye of the Typhoon
                EffectDefinition.builder("typhoon", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        .resolve(ctx -> faceUpMonsters(ctx).stream().filter(c -> !cloudian(c)).toList().forEach(c ->
                                ctx.changePosition(c, c.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK)))
                        .build())));

        add(r, SimpleScript.of(83604828L,                                                             // Ghost Fog
                rule("no_ss", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("no_damage", RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, Filters.self()),
                EffectDefinition.builder("vapor", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                        .resolve(ctx -> {
                            CardInstance by = ctx.state().card(ctx.previousCardCounter(ctx.source(), "fog_foe") - 1);
                            if (by == null) return;
                            int n = by.data.monster().level();
                            List<CardInstance> options = faceUpMonsters(ctx);
                            java.util.Map<CardInstance, Integer> counts = new java.util.LinkedHashMap<>();
                            for (int i = 0; i < n && !options.isEmpty(); i++)
                                counts.merge(ctx.select("ygocraft.select.fog_counter", options, 1, 1).getFirst(), 1, Integer::sum);
                            counts.forEach((m, k) -> addFog(ctx, m, k));
                        }).build(),
                EffectDefinition.builder("noted", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    int other = a.attackerUid() == ctx.source().uid ? a.targetUid() : a.targetUid() == ctx.source().uid ? a.attackerUid() : -1;
                    if (other >= 0) ctx.setCardCounter(ctx.source(), "fog_foe", other + 1);
                }).build()));

        add(r, SimpleScript.of(20003527L, cloudBody(                                                  // Nimbusman
                rule("tribute_any", RestrictionKind.MAY_TRIBUTE_ANY_NUMBER_OF, (ctx, c) -> ctx.hasAttribute(c, Attribute.WATER)),
                EffectDefinition.builder("condense", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.wasTributeSummoned(ctx.source()))
                        .resolve(ctx -> addFog(ctx, ctx.source(), (int) ctx.tributesOf(ctx.source()).stream()
                                .filter(t -> ctx.hasAttribute(t, Attribute.WATER)).count())).build(),
                EffectDefinition.builder("grow", CONTINUOUS).scalingAura(Filters.self(), ctx -> 500 * fogOnField(ctx), ctx -> 0).build())));

        add(r, SimpleScript.of(56597272L,                                                             // Sheep Cloud
                EffectDefinition.builder("flock", TRIGGER).specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            for (int i = 0; i < 2; i++)
                                if (ctx.specialSummonToken(CLOUD_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                                    me(ctx).monsters().stream().filter(m -> m.isToken() && m.data.name().equals("Cloudian Token"))
                                            .forEach(m -> ctx.restrictTributeToArchetype(m, "Cloudian"));
                        }).build()));

        add(r, SimpleScript.of(83982270L,                                                             // Poison Cloud
                EffectDefinition.builder("poison", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT).threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.previousCardCounter(ctx.source(), "poison_up") == 1)
                        .resolve(ctx -> {
                            CardInstance killer = ctx.state().card(ctx.previousCardCounter(ctx.source(), "poison_foe") - 1);
                            if (killer == null || killer.zone() != ZoneType.MONSTER_ZONE) return;
                            if (ctx.destroy(killer)) ctx.inflictDamage(ctx.opponent(), 800);
                        }).build(),
                EffectDefinition.builder("noted", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    int other = a.attackerUid() == ctx.source().uid ? a.targetUid() : a.targetUid() == ctx.source().uid ? a.attackerUid() : -1;
                    if (other < 0) return;
                    ctx.setCardCounter(ctx.source(), "poison_foe", other + 1);
                    ctx.setCardCounter(ctx.source(), "poison_up", ctx.source().isFaceUp() ? 1 : 0);
                }).build()));

        add(r, SimpleScript.of(17810268L, cloudBody(fogOnSummon(),                                     // Acid Cloud
                EffectDefinition.builder("acid", IGNITION).destroysTargets().cost(removeOwn(2))
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()))
                .destroysSpellTraps("acid", ctx -> true));

        add(r, SimpleScript.of(43318266L, cloudBody(fogOnSummon(),                                     // Cirrostratus
                EffectDefinition.builder("strike", IGNITION).destroysTargets().threatensMonsters().cost(removeOwn(2))
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));

        add(r, SimpleScript.of(79703905L, cloudBody(fogOnSummon(),                                     // Altus
                EffectDefinition.builder("gust", IGNITION).makesDiscard()
                        .cost(Cost.of(ctx -> fogOnField(ctx) >= 3 && !foe(ctx).hand().isEmpty(), ctx -> {
                            int left = 3;
                            for (CardInstance m : faceUpMonsters(ctx)) {
                                int take = Math.min(left, fog(ctx, m));
                                if (take > 0) ctx.setCardCounter(m, FOG_COUNTER, fog(ctx, m) - take);
                                left -= take;
                            }
                        }))
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build())));

        add(r, SimpleScript.of(16197610L, cloudBody(fogOnSummon(),                                     // Turbulence
                EffectDefinition.builder("stir", IGNITION).specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !smokeBalls(ctx).isEmpty())
                        .cost(removeOwn(1))
                        .resolve(ctx -> summonOne(ctx, smokeBalls(ctx))).build())));
    }
}
