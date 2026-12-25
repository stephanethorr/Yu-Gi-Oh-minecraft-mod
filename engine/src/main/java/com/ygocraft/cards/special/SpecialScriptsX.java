package com.ygocraft.cards.special;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Octobre 2006 : Structure Deck Dinosaur's Rage (SD9) et Special Set (SD9S). */
final class SpecialScriptsX {
    private SpecialScriptsX() {}

    private static final String COUNT = "sd9_count";

    static void register(CardScriptRegistry r) {
        // Super Conductor Tyranno — une fois par tour : Sacrifiez 1 monstre ; 1000 dommages, pas d'attaque ce tour.
        r.register(SimpleScript.of(85520851L, EffectDefinition.builder("zap", IGNITION).oncePerTurn()
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters(), 1,
                        (ctx, chosen) -> {
                            ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                            chosen.forEach(ctx::tribute);
                        }))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build()));

        // Big Evolution Pill — reste jusqu'à la 3e End Phase adverse ; Dinosaures de Niveau 5+ Invoqués sans Sacrifice.
        r.register(SimpleScript.of(84808313L,
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters()
                                .stream().filter(c -> dino(ctx, c)).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .resolve(ctx -> {
                            if (ctx.source().zone().isOnField()) ctx.keepOnFieldWithCount(ctx.source(), 3);
                        }).build(),
                rule("free", RestrictionKind.NORMAL_SUMMONED_WITHOUT_TRIBUTES, (ctx, c) -> c.controller() == ctx.controller() && dino(ctx, c)),
                EffectDefinition.builder("expire", TRIGGER)
                        .when((ctx, e) -> ownPhase(ctx, e, Phase.END, ctx.opponent()))
                        .resolve(ctx -> {
                            if (!faceUp(ctx.source())) return;
                            int seen = ctx.cardCounter(ctx.source(), COUNT) + 1;
                            ctx.setCardCounter(ctx.source(), COUNT, seen);
                            if (seen < 3) ctx.keepOnFieldWithCount(ctx.source(), 3 - seen);
                            else ctx.destroy(ctx.source());
                        }).build()));

        // Tail Swipe — 1 Dinosaure de Niveau 5+ : renvoie jusqu'à 2 monstres adverses face verso ou de Niveau inférieur.
        r.register(SimpleScript.of(83682725L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(com.ygocraft.engine.effect.EffectParts.Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE
                        && c.controller() == ctx.controller() && c.isFaceUp() && dino(ctx, c) && ctx.level(c) >= 5
                        && !swept(ctx, c).isEmpty()))
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !faceUp(t)) return;
                    List<CardInstance> found = swept(ctx, t);
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.return_to_hand", found, 1, Math.min(2, found.size())).forEach(ctx::returnToHand);
                }).build()));

        // Jurassic World — Terrain : Dinosaures +300/+300.
        r.register(SimpleScript.of(10080320L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("world", CONTINUOUS)
                        .aura(new EffectParts.StatAura(Filters.faceUpMonster().and(Filters.race(MonsterRace.DINOSAUR)), 300, 300)).build()));

        // Hunting Instinct — l'adversaire Invoque Spécialement : 1 Dinosaure de la main.
        r.register(SimpleScript.of(11925569L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s
                        && s.player() == ctx.opponent() && s.type().isSpecial())
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !hand(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = hand(ctx);
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }).build()));

        // Survival Instinct — bannissez des Dinosaures du Cimetière : 400 LP chacun.
        r.register(SimpleScript.of(58419204L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .recoversLp(EffectParts.DamageThreat.CONTROLLER)
                .cost(EffectParts.Cost.chooseUpTo("ygocraft.select.banish_graveyard",
                        ctx -> ctx.banishableGraveyardMonsters((c2, c) -> dino(c2, c)), 99, (ctx, chosen) -> {
                            chosen.forEach(ctx::banish);
                            ctx.setCostValue(chosen.size());
                        }))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 400 * ctx.costValue())).build()));

        // Volcanic Eruption — votre End Phase, avec « Jurassic World » : détruit toutes les cartes du Terrain.
        r.register(SimpleScript.of(42175079L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().phase() == Phase.END && ctx.state().turnPlayer() == ctx.controller()
                        && Stream.concat(ctx.state().player(ctx.controller()).spellTraps().stream(), ctx.state().player(ctx.opponent()).spellTraps().stream())
                        .anyMatch(c -> c.controller() == ctx.controller() && c.isFaceUp() && Filters.hasName(c, "Jurassic World")))
                .threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                .resolve(ctx -> ctx.destroyAll(Stream.of(0, 1).flatMap(p -> Stream.concat(ctx.state().player(p).monsters().stream(),
                        ctx.state().player(p).spellTraps().stream())).distinct().filter(c -> c != ctx.source()).toList())).build()));

        // Seismic Shockwave — bloque 3 Zones Magie/Piège adverses ; se détruit à la 3e Standby Phase, puis récupère un Dinosaure.
        r.register(SimpleScript.of(79569173L,
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d
                                && lostDino(ctx, ctx.state().card(d.uid()))))
                        .resolve(ctx -> {
                            if (!faceUp(ctx.source())) return;
                            List<Integer> free = new ArrayList<>(ctx.unusedSpellTrapZoneCodes().stream()
                                    .filter(z -> (z - 10) / 5 == ctx.opponent()).toList());
                            List<Integer> chosen = new ArrayList<>();
                            for (int n = Math.min(3, free.size()); n > 0; n--)
                                chosen.add(free.remove(ctx.chooseOption(ctx.controller(), "ygocraft.select.block_spell_zone",
                                        free.stream().map(z -> "ygocraft.option.spell_zone.theirs." + (z % 5 + 1)).toList())));
                            ctx.blockMonsterZones(ctx.source(), chosen);
                        }).build(),
                EffectDefinition.builder("expire", TRIGGER)
                        .when((ctx, e) -> ownPhase(ctx, e, Phase.STANDBY, ctx.controller()))
                        .resolve(ctx -> {
                            if (!faceUp(ctx.source())) return;
                            int seen = ctx.cardCounter(ctx.source(), COUNT) + 1;
                            ctx.setCardCounter(ctx.source(), COUNT, seen);
                            if (seen >= 3) ctx.destroy(ctx.source());
                        }).build(),
                EffectDefinition.builder("recover", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.previousCardCounter(ctx.source(), COUNT) >= 3)
                        .target(com.ygocraft.engine.effect.EffectParts.Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD
                                && c.owner == ctx.controller() && dino(ctx, c)))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
                        }).build()));

        // Five-Headed Dragon — 5 Dragons (MaterialRules) ; indestructible au combat contre TÉNÈBRES, TERRE, EAU, FEU, VENT.
        r.register(SimpleScript.of(99267150L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                rule("battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                    if (c != ctx.source()) return false;
                    CardInstance other = ctx.attacker() == c ? ctx.attackTarget() : ctx.attacker();
                    return other != null && Stream.of(Attribute.DARK, Attribute.EARTH, Attribute.WATER, Attribute.FIRE, Attribute.WIND)
                            .anyMatch(a -> ctx.hasAttribute(other, a));
                })));
    }

    private static boolean dino(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.DINOSAUR; }

    private static boolean faceUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean ownPhase(EffectContext ctx, DuelEvent e, Phase phase, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == phase && ctx.state().turnPlayer() == player && faceUp(ctx.source());
    }

    private static List<CardInstance> swept(EffectContext ctx, CardInstance dino) {
        return ctx.state().player(ctx.opponent()).monsters().stream()
                .filter(m -> !m.isFaceUp() || ctx.levelAtMost(m, ctx.level(dino) - 1)).toList();
    }

    private static List<CardInstance> hand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> dino(ctx, c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean lostDino(EffectContext ctx, CardInstance c) {
        return c != null && c.zone() == ZoneType.GRAVEYARD && dino(ctx, c) && ctx.wasFaceUpWhenItLeftTheField(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }
}
