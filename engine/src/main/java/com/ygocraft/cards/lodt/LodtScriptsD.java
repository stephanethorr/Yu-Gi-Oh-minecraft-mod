package com.ygocraft.cards.lodt;

import com.ygocraft.cards.rds.RdsScriptsC;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.lodt.LodtScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** LODT, lot D : Batteryman, Grenouilles, Cloudian, Nimble Musasabi, Flame Spirit Ignis, Super-Ancient Dinobeast. */
final class LodtScriptsD {
    private LodtScriptsD() {}

    private static final long CHARGER = 83446909L, MICRO = 56839613L, MUSASABI = 57844634L;
    private static final String FLIPPED = "flipped_up", JAM = "Frog the Jam";

    private static boolean battery(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Batteryman"); }
    private static boolean frog(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Frog") && !Filters.hasName(c, JAM); }
    private static boolean cloudian(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Cloudian"); }

    private static List<CardInstance> handDeck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream()).filter(f).toList();
    }

    private static void summonOne(EffectContext ctx, List<CardInstance> found, BattlePosition forced) {
        if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        boolean deck = c.zone() == ZoneType.DECK;
        ctx.specialSummon(c, ctx.controller(), forced != null ? forced : ctx.choosePosition(c));
        if (deck) ctx.shuffleDeck(ctx.controller());
    }

    static void register(CardScriptRegistry r) {
        batteries(r);
        frogs(r);
        clouds(r);
        // Nimble Musasabi : détruit au combat, 500 dommages et 2 exemplaires chez l'adversaire ; pas de Sacrifice d'Invocation.
        add(r, SimpleScript.of(MUSASABI, EffectDefinition.builder("no_tribute", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid || e instanceof DuelEvent.MonsterSet m && m.uid() == ctx.source().uid)
                        ctx.forbidTribute(ctx.source(), true);
                }).build(),
                EffectDefinition.builder("musasabi", TRIGGER).inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(c -> c.data.id() == MUSASABI).limit(2).toList();
                            int room = 5 - foe(ctx).monsters().size();
                            int n = 0;
                            if (!found.isEmpty() && room > 0 && ctx.chooseOption(ctx.controller(), "ygocraft.select.musasabi",
                                    List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0) n = Math.min(found.size(), room);
                            ctx.inflictDamage(ctx.opponent(), 500);
                            for (int i = 0; i < n; i++) ctx.specialSummon(found.get(i), ctx.opponent(), BattlePosition.FACE_UP_ATTACK);
                            if (n > 0) ctx.shuffleDeck(ctx.controller());
                        }).build()));
        // Flame Spirit Ignis : Sacrifiez 1 monstre FEU face recto, 100 dommages par monstre FEU de votre Cimetière.
        add(r, SimpleScript.of(79444933L, EffectDefinition.builder("ignis", IGNITION).inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.FIRE)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    int n = (int) me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE)).count();
                    if (n > 0) ctx.inflictDamage(ctx.opponent(), 100 * n);
                }).build()));
        // Super-Ancient Dinobeast : 1 seul Sacrifice s'il est Dinosaure ; Dinosaure Invoqué depuis votre Cimetière : piochez 1.
        add(r, SimpleScript.of(6849042L,
                rule("one_tribute", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> ctx.race(c) == MonsterRace.DINOSAUR),
                EffectDefinition.builder("draw", TRIGGER).optional().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type().isSpecial() && s.player() == ctx.controller()
                                && ctx.state().card(s.uid()) != null && ctx.arrivedFrom(ctx.state().card(s.uid())) == ZoneType.GRAVEYARD
                                && ctx.race(ctx.state().card(s.uid())) == MonsterRace.DINOSAUR)
                        .condition(ctx -> up(ctx.source()) && !me(ctx).deck().isEmpty())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));
    }

    private static void batteries(CardScriptRegistry r) {
        // Batteryman Charger : Invoqué Normalement, 1 « Batteryman » de la main ou du Deck ; +300 par monstre Tonnerre.
        add(r, SimpleScript.of(CHARGER, EffectDefinition.builder("charger", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && !s.type().isSpecial() && s.type() != SummonType.FLIP)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !chargeable(ctx).isEmpty())
                        .resolve(ctx -> summonOne(ctx, chargeable(ctx), null)).build(),
                EffectDefinition.builder("boost", CONTINUOUS).scalingAura(Filters.self(), LodtScriptsD::thunder, LodtScriptsD::thunder).build()));
        // Batteryman Industrial Strength : en bannissant 2 « Batteryman » ; 1 Tonnerre banni : détruit 1 monstre et 1 M/P.
        CardFilter batteryGrave = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && battery(c);
        add(r, SimpleScript.of(19441018L,
                EffectDefinition.builder("procedure", CONTINUOUS).banishingProcedure(2, batteryGrave).build(),
                rule("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                EffectDefinition.builder("industrial", IGNITION).oncePerTurn().destroysTargets()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> me(ctx).graveyard().stream()
                                        .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.THUNDER).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .target(Targeting.oneEach(Filters.monsterOnField(), Filters.spellTrapOnField()))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())).build())
                .destroysSpellTraps("industrial", ctx -> true)
                .threatensMonsters("industrial", com.ygocraft.engine.effect.EffectParts.MonsterThreat.TARGETED_MONSTER));
        // Batteryman Micro-Cell : FLIP Invoque 1 « Batteryman » du Deck ; retourné puis détruit au combat : piochez 1.
        add(r, SimpleScript.of(MICRO, EffectDefinition.builder("flip", FLIP).specialSummons()
                        .resolve(ctx -> summonOne(ctx, me(ctx).deck().stream().filter(c -> battery(c) && c.data.id() != MICRO
                                && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c)).toList(), null)).build(),
                EffectDefinition.builder("remember", CONTINUOUS).onEvent((ctx, e) -> {
                    if (RdsScriptsC.flippedFaceUp(ctx, e)) ctx.setCardCounter(ctx.source(), FLIPPED, 1);
                }).build(),
                EffectDefinition.builder("draw", TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.previousCardCounter(ctx.source(), FLIPPED) > 0 || ctx.cardCounter(ctx.source(), FLIPPED) > 0
                                || ctx.attackTargetWasFaceDown())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));
        // Quick Charger : 2 « Batteryman » Niveau 4 ou - du Cimetière en main.
        add(r, SimpleScript.of(49479374L, act()
                .target(Targeting.exactly(2, batteryGrave.and((ctx, c) -> c.data.monster().levelAtMost(4))))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)).build()));
        // Short Circuit : 3 « Batteryman » ou plus, détruit toutes les cartes adverses.
        add(r, SimpleScript.of(75967082L, act()
                .condition(ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && battery(c)).count() >= 3
                        && ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream()
                        .filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList())).build())
                .destroysSpellTraps("activate", ctx -> true)
                .threatensMonsters("activate", com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER));
        // Portable Battery Pack : 2 « Batteryman » réanimés ; le Piège quitte le Terrain → ils sont détruits, et inversement.
        add(r, SimpleScript.of(61840587L, act().specialSummons()
                        .condition(ctx -> 5 - me(ctx).monsters().size() >= 2)
                        .target(Targeting.exactly(2, batteryGrave.and((ctx, c) -> ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK))))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(t -> reviveLinked(ctx, t))).build(),
                EffectDefinition.builder("link", CONTINUOUS).onEvent(com.ygocraft.engine.effect.EffectParts.EventListener.alsoJustSentToGraveyard(
                        com.ygocraft.engine.effect.EffectParts.EventListener.batch((ctx, events) -> {
                            CardInstance self = ctx.source();
                            boolean lost = false;
                            for (DuelEvent e : events) {
                                if (!(e instanceof DuelEvent.CardMoved m) || !m.from().isOnField() || m.to().isOnField()) continue;
                                if (m.uid() == self.uid) linked(ctx).forEach(ctx::destroy);
                                else if (ctx.state().card(m.uid()) != null
                                        && ctx.previousCardCounter(ctx.state().card(m.uid()), "linked_to") == self.uid + 1) lost = true;
                            }
                            if (lost && self.zone().isOnField() && linked(ctx).isEmpty()) ctx.destroy(self);
                        }))).build()));
    }

    private static List<CardInstance> chargeable(EffectContext ctx) {
        return handDeck(ctx, c -> battery(c) && c.data.id() != CHARGER && ctx.canBeSpecialSummoned(c));
    }

    private static int thunder(EffectContext ctx) {
        return 300 * (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.THUNDER).count();
    }

    private static void frogs(CardScriptRegistry r) {
        // Substitoad : Sacrifiez 1 monstre, 1 « Frog » du Deck ; les « Frog » ne sont pas détruits au combat.
        add(r, SimpleScript.of(20663556L, EffectDefinition.builder("substitoad", IGNITION).specialSummons()
                        .condition(ctx -> up(ctx.source()) && me(ctx).deck().stream().anyMatch(c -> frog(c) && ctx.canBeSpecialSummoned(c)))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> List.copyOf(me(ctx).monsters()), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .resolve(ctx -> summonOne(ctx, me(ctx).deck().stream().filter(c -> frog(c) && ctx.canBeSpecialSummoned(c)).toList(), null)).build(),
                rule("frogs", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && frog(c))));
        // Unifrog : attaque directe ; réussie avec une autre Grenouille : détruisez 1 Magie/Piège adverse.
        add(r, SimpleScript.of(56052205L, rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                EffectDefinition.builder("unifrog", TRIGGER).optional().destroysTargets()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid
                                && b.player() == ctx.opponent() && b.victimUid() < 0)
                        .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && frog(c) && !Filters.hasName(c, "Unifrog")))
                        .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())
                .destroysSpellTraps("unifrog", ctx -> true));
        // Froggy Forcefield : votre Grenouille est visée par une attaque, détruit les monstres adverses en Attaque.
        add(r, SimpleScript.of(34351849L, act()
                .condition(ctx -> com.ygocraft.cards.mrd.MrdScripts.opponentJustAttacked(ctx) && ctx.attackTarget() != null
                        && ctx.attackTarget().controller() == ctx.controller() && ctx.attackTarget().isFaceUp() && frog(ctx.attackTarget()))
                .resolve(ctx -> ctx.destroyAll(foe(ctx).monsters().stream().filter(c -> c.position() == BattlePosition.FACE_UP_ATTACK).toList())).build())
                .threatensMonsters("activate", com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER));
    }

    private static void clouds(CardScriptRegistry r) {
        // Cloudian - Storm Dragon : en bannissant 1 « Cloudian » ; indestructible au combat ; en Défense, détruit ; 1 Compteur Brouillard.
        add(r, SimpleScript.of(13474291L,
                EffectDefinition.builder("procedure", CONTINUOUS)
                        .banishingProcedure(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && cloudian(c)).build(),
                rule("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                rule("battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                rule("defense", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> c.position() != BattlePosition.FACE_UP_DEFENSE),
                EffectDefinition.builder("shown_fog", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
                            if (all.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.fog_counter", all, 1, 1).getFirst();
                            ctx.setCardCounter(c, "shown_fog", ctx.cardCounter(c, "shown_fog") + 1);
                        }).build()));
        // Raging Cloudian : « Cloudian » détruit par son propre effet, 1 revient en Attaque avec 1 Compteur Brouillard.
        add(r, SimpleScript.of(23639291L, act().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !storms(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = storms(ctx);
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummonProperly(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                    ctx.setCardCounter(c, "shown_fog", 1);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.FORCED_ATTACK, (c2, x) -> x == c, Integer.MAX_VALUE);
                }).build()));
    }

    /**
     * « Cloudian » détruits par leur propre règle ce tour-ci. shortcut: le Piège reste proposé jusqu'à la fin du tour (pas
     * seulement à l'instant de la destruction) ; fenêtre stricte si une carte en dépend.
     */
    private static List<CardInstance> storms(EffectContext ctx) {
        return me(ctx).graveyard().stream()
                .filter(c -> cloudian(c) && ctx.destroyedByOwnRuleThisTurn(c) && ctx.canBeSpecialSummonedProperly(c)).toList();
    }
}
