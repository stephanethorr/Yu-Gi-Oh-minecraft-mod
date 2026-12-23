package com.ygocraft.cards.special;

import com.ygocraft.cards.crv.CrvScriptsE;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** YG01 / LDPP, WC08, GX05, YDB1 (promos de fin 2007). */
final class SpecialScriptsLot05 {
    private SpecialScriptsLot05() {}

    private static final String COUNTER = CrvScriptsE.COUNTER;

    static void register(CardScriptRegistry r) {
        lightAndDarkness(r);
        almanac(r);
        championship(r);
        tagForce(r);
    }

    private static boolean faceUpOnField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static EffectDefinition rule(String key, RestrictionKind kind) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, Filters.self()).build();
    }

    // ------------------------------------------------------------------ Light and Darkness Dragon

    private static boolean chained(EffectContext ctx) {
        return ctx.state().chain().links().stream().anyMatch(l -> l.source() == ctx.source());
    }

    private static void lightAndDarkness(CardScriptRegistry r) {
        // Cannot be Special Summoned. While face-up, also DARK. Once per Chain, when a card or effect is activated: loses 500
        // ATK/DEF and that activation is negated (obligatoire). Destroyed and sent to the GY: target 1 monster in your GY (if
        // possible); destroy all cards you control, then Special Summon it.
        // shortcut: si plusieurs déclencheurs forment une chaîne, seul le dernier maillon est annulé.
        r.register(new SimpleScript(47297616L, List.of(
                rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED),
                rule("also_dark", RestrictionKind.ALSO_DARK),
                rule("must_negate", RestrictionKind.MANDATORY_CHAIN_RESPONSE),
                EffectDefinition.builder("negate", QUICK).allowedInDamageStep()
                        .condition(ctx -> faceUpOnField(ctx.source()) && ctx.respondingTo() != null && !chained(ctx)
                                && ctx.effectiveAtk(ctx.source()) >= 500 && ctx.effectiveDef(ctx.source()) >= 500)
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            ChainLink link = ctx.state().chain().links().stream().filter(l -> l.number() == ctx.resolvingLink().number() - 1).findFirst().orElse(null);
                            ctx.modifyStats(ctx.source(), -500, -500);
                            if (link == null || !ctx.negateActivationOnly(link)) return;
                            CardInstance c = link.source();
                            if (link.effect().type() == CARD_ACTIVATION && c.zone().isOnField()) ctx.sendToGraveyard(c);
                        }).build(),
                // « target 1 monster (if possible) » : une option avec cible, une sans quand il n'y en a aucune
                legacy("legacy#revive", true), legacy("legacy#alone", false))));
    }

    private static boolean revivable(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c != ctx.source() && c.data.isMonster()
                && ctx.canBeSpecialSummoned(c);
    }

    private static EffectDefinition legacy(String key, boolean revive) {
        EffectDefinition.Builder b = EffectDefinition.builder(key, TRIGGER).allowedInDamageStep()
                .threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD
                        && revive == ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(c -> revivable(ctx, c)));
        if (revive) b.target(Targeting.exactly(1, SpecialScriptsLot05::revivable));
        return b.resolve(ctx -> {
            List<CardInstance> mine = new ArrayList<>(ctx.state().player(ctx.controller()).monsters());
            ctx.state().allCards().stream().filter(c -> c.controller() == ctx.controller()
                    && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)).forEach(mine::add);
            CardInstance t = ctx.targets().isEmpty() ? null : ctx.target(0);
            var position = t == null ? null : ctx.choosePosition(t);      // question avant toute destruction
            mine.forEach(ctx::destroy);
            if (t != null && ctx.isStillValidTarget(t) && ctx.canBeSpecialSummoned(t)) ctx.specialSummon(t, ctx.controller(), position);
        }).build();
    }

    // ------------------------------------------------------------------ YDB1

    private static void placeCounters(CardScriptRegistry r, long id, boolean special, int perCounter, RestrictionKind shield) {
        r.register(new SimpleScript(id, List.of(
                EffectDefinition.builder("charge", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE
                                || special && s.type() != SummonType.FLIP))
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.setCardCounter(ctx.source(), COUNTER, 2); }).build(),
                EffectDefinition.builder("counters", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> perCounter * ctx.cardCounter(ctx.source(), COUNTER), ctx -> 0).build(),
                rule("shield", shield))));
    }

    private static void almanac(CardScriptRegistry r) {
        // Blizzard Dragon — une fois par tour : 1 monstre adverse ne peut ni changer de position ni attaquer jusqu'à la fin
        // du prochain tour de l'adversaire.
        r.register(SimpleScript.of(61802346L, EffectDefinition.builder("freeze", IGNITION).oncePerTurn()
                .condition(ctx -> faceUpOnField(ctx.source()))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.forbidAttackUntilTurn(t, ctx.state().turnNumber() + 1);
                    ctx.lockPositionUntilTurn(t, ctx.state().turnNumber() + 1);
                }).build()));
        // Des Mosquito — Invoqué Normalement ou Spécialement : 2 compteurs, +500 ATK chacun ; au combat, -1 compteur à la place.
        placeCounters(r, 33695750L, true, 500, RestrictionKind.COUNTER_INSTEAD_OF_BATTLE_DESTRUCTION);
        // Metal Shooter — Invoqué Normalement : 2 compteurs, +800 ATK chacun ; effet de carte, -1 compteur à la place.
        placeCounters(r, 7200041L, false, 800, RestrictionKind.COUNTER_INSTEAD_OF_EFFECT_DESTRUCTION);
    }

    // ------------------------------------------------------------------ WC08

    private static void championship(CardScriptRegistry r) {
        // Burden of the Mighty — chaque monstre face recto adverse perd 100 ATK x son Niveau.
        List<EffectDefinition> burden = new ArrayList<>();
        burden.add(EffectDefinition.builder("activate", CARD_ACTIVATION).build());
        for (int level = 1; level <= 12; level++) {
            int n = level;
            burden.add(EffectDefinition.builder("burden" + n, CONTINUOUS)
                    .aura(new StatAura(Filters.faceUpMonster().and(Filters.controlledByOpponent()).and((ctx, c) -> ctx.level(c) == n), -100 * n, 0))
                    .build());
        }
        r.register(new SimpleScript(44947065L, burden));

        // Deep Diver — à la fin de la Battle Phase, s'il a été détruit au combat : placez 1 monstre du Deck sur le Deck.
        r.register(SimpleScript.of(17559367L, EffectDefinition.builder("dive", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                        && ctx.source().zone() == ZoneType.GRAVEYARD
                        && ctx.myMonstersDestroyedByBattleThisTurn().stream().anyMatch(c -> c.uid == ctx.source().uid))
                .resolve(ctx -> {
                    List<CardInstance> monsters = ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()).toList();
                    if (monsters.isEmpty()) return;
                    ctx.sendToDeckTop(ctx.select("ygocraft.select.deck_top", monsters, 1, 1).getFirst());
                }).build()));

        // Dimensional Prison — à l'attaque adverse : bannit le monstre attaquant ciblé.
        r.register(SimpleScript.of(70342110L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(com.ygocraft.cards.lon.LonScripts::opponentDeclaredAttack)
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }).build()));
    }

    // ------------------------------------------------------------------ GX05

    private static void tagForce(CardScriptRegistry r) {
        // Darklord Nurse Reficule — tout gain de LP de l'adversaire devient des dommages (comme Bad Reaction to Simochi).
        r.register(SimpleScript.of(67316075L, EffectDefinition.builder("reverse", CONTINUOUS)
                .restriction(RestrictionKind.REVERSE_RECOVERY, EffectParts.CardFilter.ANY).build()));

        // Brutal Potion — s'équipe à 1 de vos monstres ; une fois par tour, quand vous infligez des dommages d'effet : +1000 ATK.
        r.register(new SimpleScript(30155789L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                        .resolve(ctx -> {
                            if (faceUpOnField(ctx.source()) && ctx.isStillValidTarget(ctx.target(0))) ctx.equip(ctx.source(), ctx.target(0), 0, 0);
                        }).build(),
                EffectDefinition.builder("potion", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.EffectDamage d && d.player() == ctx.opponent() && d.amount() > 0
                                && faceUpOnField(ctx.source()) && !ctx.usedThisTurn("potion") && ctx.equippedMonster(ctx.source()) != null && d.sourceUid() >= 0
                                && ctx.state().card(d.sourceUid()) != null && ctx.state().card(d.sourceUid()).controller() == ctx.controller())
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (ctx.usedThisTurn("potion")) return;
                            ctx.markUsedThisTurn("potion");
                            if (faceUpOnField(ctx.source()) && m != null) ctx.modifyStatsUntil(m, 1000, 0, EffectContext.Until.END_OF_TURN);
                        }).build())));

        // Dark Cure — quand l'adversaire Invoque : il gagne des LP égaux à la moitié de l'ATK d'1 des monstres Invoqués.
        r.register(new SimpleScript(3701074L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("cure", TRIGGER).allowedInDamageStep()
                        .recoversLp(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent())
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            List<CardInstance> summoned = ctx.recentEvents().stream()
                                    .filter(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent())
                                    .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                                    .filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()).distinct().toList();
                            if (summoned.isEmpty()) return;
                            CardInstance m = summoned.size() == 1 ? summoned.getFirst()
                                    : ctx.select("ygocraft.select.target", summoned, 1, 1).getFirst();
                            ctx.gainLifePoints(ctx.opponent(), (ctx.effectiveAtk(m) + 1) / 2);
                        }).build())));
    }
}
