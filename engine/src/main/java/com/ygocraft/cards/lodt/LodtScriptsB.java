package com.ygocraft.cards.lodt;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.lodt.LodtScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** LODT, lot B : Lightsworn. Les envois du Deck par leurs effets sont marqués (compteur « ls_by ») pour Garoth et Light Spiral. */
final class LodtScriptsB {
    private LodtScriptsB() {}

    static final long GAROTH = 59019082L;
    private static final String BY = "ls_by", SHINE = "shown_shine";

    static boolean lightsworn(CardInstance c) { return Filters.isArchetype(c, "Lightsworn"); }

    /** Envoie {@code n} cartes du dessus de son Deck au Cimetière par l'effet de la source ; renvoie les cartes envoyées. */
    static List<CardInstance> mill(EffectContext ctx, int n) {
        List<CardInstance> top = new ArrayList<>(me(ctx).deck().subList(0, Math.min(n, me(ctx).deck().size())));
        ctx.sendTopOfDeckToGraveyard(ctx.controller(), n);
        top.removeIf(c -> c.zone() != ZoneType.GRAVEYARD);
        for (CardInstance c : top) ctx.setCardCounter(c, BY, ctx.source().uid + 1);
        return top;
    }

    /** « Once per turn, during your End Phase: send the top N cards of your Deck to the GY. » */
    private static EffectDefinition endMill(int n) {
        return EffectDefinition.builder("end_mill", TRIGGER).oncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.state().turnPlayer() == ctx.controller())
                .condition(ctx -> up(ctx.source()) && !me(ctx).deck().isEmpty())
                .resolve(ctx -> mill(ctx, n)).build();
    }

    /** Un envoi du Deck par l'effet d'un monstre « Lightsworn » de ce joueur (autre que Garoth). */
    private static boolean byLightsworn(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.SentByEffect s) || s.from() != ZoneType.DECK || s.byPlayer() != ctx.controller()) return false;
        CardInstance sent = ctx.state().card(s.uid());
        if (sent == null) return false;
        CardInstance by = ctx.state().card(ctx.cardCounter(sent, BY) - 1);
        return by != null && by.data.isMonster() && lightsworn(by) && by.data.id() != GAROTH;
    }

    private static List<CardInstance> distinctInGrave(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && lightsworn(c))
                .collect(java.util.stream.Collectors.toMap(c -> c.data.name(), c -> c, (a, b) -> a)).values().stream().toList();
    }

    static void register(CardScriptRegistry r) {
        // Jain : +300 à l'attaque pendant la Damage Step ; End Phase : 2 cartes.
        add(r, SimpleScript.of(96235275L, EffectDefinition.builder("boost", CONTINUOUS).scalingAura(Filters.self(),
                ctx -> ctx.state().battleStep() == com.ygocraft.engine.phase.BattleStep.DAMAGE && ctx.attacker() == ctx.source()
                        && ctx.attackTarget() != null ? 300 : 0, ctx -> 0).build(), endMill(2)));
        // Lyla : cible 1 Magie/Piège adverse, passe en Défense, figée jusqu'à la fin de votre prochain tour ; End Phase : 3.
        add(r, SimpleScript.of(22624373L, EffectDefinition.builder("lyla", IGNITION).destroysTargets()
                .condition(ctx -> up(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance self = ctx.source(), t = ctx.target(0);
                    if (!up(self) || self.position() != BattlePosition.FACE_UP_ATTACK) return;
                    ctx.changePosition(self, BattlePosition.FACE_UP_DEFENSE);
                    ctx.lockPositionUntilTurn(self, ctx.state().turnNumber() + 2);
                    if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                }).build(), endMill(3)).destroysSpellTraps("lyla", ctx -> true));
        // Garoth : quand un effet d'un autre « Lightsworn » envoie des cartes de votre Deck, 2 de plus et piochez par « Lightsworn ».
        add(r, SimpleScript.of(GAROTH, EffectDefinition.builder("garoth", TRIGGER).drawsCards()
                .when(LodtScriptsB::byLightsworn)
                .condition(ctx -> up(ctx.source()))
                .resolve(ctx -> {
                    int n = (int) mill(ctx, 2).stream().filter(c -> c.data.isMonster() && lightsworn(c)).count();
                    if (n > 0) ctx.draw(ctx.controller(), n);
                }).build()));
        // Lumina : défaussez 1 carte, Invoquez 1 « Lightsworn » Niveau 4 ou - du Cimetière ; End Phase : 3.
        CardFilter lumina = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && lightsworn(c) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c);
        add(r, SimpleScript.of(95503687L, EffectDefinition.builder("lumina", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0)
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> List.copyOf(me(ctx).hand()), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .target(Targeting.exactly(1, lumina).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build(), endMill(3)));
        // Ryko : FLIP — détruisez éventuellement 1 carte, puis 3 cartes du Deck.
        add(r, SimpleScript.of(21502796L, EffectDefinition.builder("flip", FLIP).destroysTargets()
                .resolve(ctx -> {
                    List<CardInstance> all = ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
                    if (!all.isEmpty() && ctx.chooseOption(ctx.controller(), "ygocraft.select.ryko",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0)
                        ctx.destroy(ctx.select("ygocraft.select.destroy", all, 1, 1).getFirst());
                    mill(ctx, 3);
                }).build()).threatensMonsters("flip", com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER)
                .destroysSpellTraps("flip", ctx -> true));
        // Wulf : envoyé du Deck au Cimetière, Invoqué Spécialement.
        add(r, SimpleScript.of(58996430L, EffectDefinition.builder("wulf_rule", CONTINUOUS).cannotNormalSummon().build(),
                rule("free", RestrictionKind.FREELY_SPECIAL_SUMMONABLE, Filters.self()),
                EffectDefinition.builder("wulf", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.DECK && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }).build()));
        // Celestia : Invoquée en Sacrifiant un « Lightsworn », 4 cartes du Deck puis détruit jusqu'à 2 cartes adverses.
        add(r, SimpleScript.of(94381039L, EffectDefinition.builder("celestia", TRIGGER).optional().destroysTargets()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE
                        && ctx.tributesOf(ctx.source()).stream().anyMatch(LodtScriptsB::lightsworn))
                .condition(ctx -> up(ctx.source()) && me(ctx).deck().size() >= 4)
                .cost(Cost.of(ctx -> me(ctx).deck().size() >= 4, ctx -> mill(ctx, 4)))
                .target(Targeting.upTo(2, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()).chosenAfterCost())
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())).build())
                .destroysSpellTraps("celestia", ctx -> true).threatensMonsters("celestia", com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER));
        // Gragonith : +300 par « Lightsworn » de nom différent au Cimetière, perforant ; End Phases : 3.
        add(r, SimpleScript.of(21785144L, EffectDefinition.builder("boost", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 300 * distinctInGrave(ctx).size(), ctx -> 300 * distinctInGrave(ctx).size()).build(),
                rule("piercing", RestrictionKind.PIERCING, Filters.self()), endMill(3)));
        // Judgment Dragon : Invoqué avec 4 « Lightsworn » de noms différents au Cimetière ; 1000 LP : détruit toutes les autres cartes.
        add(r, SimpleScript.of(57774843L,
                EffectDefinition.builder("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty() && distinctInGrave(ctx).size() >= 4).build(),
                rule("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                EffectDefinition.builder("judgment", IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c != ctx.source()))
                        .cost(Cost.payLp(1000))
                        .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source()).toList())).build(),
                endMill(4)).threatensMonsters("judgment", com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER)
                .destroysSpellTraps("judgment", ctx -> true));
        // Aurkus : les « Lightsworn » ne peuvent pas être ciblés ; End Phases : 2.
        add(r, SimpleScript.of(7183277L, rule("aurkus", RestrictionKind.CANNOT_BE_TARGETED, (ctx, c) -> c.data.isMonster() && lightsworn(c)), endMill(2)));
        // Ehren : attaque un monstre en Défense, il est mélangé dans le Deck avant le calcul.
        add(r, SimpleScript.of(44178886L, EffectDefinition.builder("ehren", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION
                        && ctx.attacker() == ctx.source() && ctx.attackTarget() != null && ctx.attackTarget().position().isDefense())
                .condition(ctx -> up(ctx.source()) && ctx.attackTarget() != null)
                .resolve(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    if (t != null && t.zone() == ZoneType.MONSTER_ZONE && t.position().isDefense()) ctx.shuffleIntoDeckOf(t, t.owner);
                }).build(), endMill(3)).threatensMonsters("ehren", com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER));
        // Honest : revient en main ; depuis la main, +ATK de l'adversaire au monstre LUMIÈRE qui combat.
        add(r, SimpleScript.of(37742478L, EffectDefinition.builder("return", IGNITION)
                        .condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.returnToHand(ctx.source()); }).build(),
                EffectDefinition.builder("honest", QUICK).fromHand().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.damageNotYetCalculated() && honestTarget(ctx) != null)
                        .cost(Cost.of(ctx -> !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS), ctx -> {
                            ctx.setCostValue(honestTarget(ctx).uid);
                            ctx.sendToGraveyard(ctx.source());
                        }))
                        .resolve(ctx -> {
                            CardInstance mine = ctx.state().card(ctx.costValue());
                            CardInstance other = mine == ctx.attacker() ? ctx.attackTarget() : ctx.attacker();
                            if (mine != null && up(mine) && other != null && up(other))
                                ctx.modifyStatsUntil(mine, ctx.effectiveAtk(other), 0, EffectContext.Until.END_OF_TURN);
                        }).build()));
        // Solar Recharge : défaussez 1 monstre « Lightsworn », piochez 2 puis 2 cartes du Deck.
        add(r, SimpleScript.of(691925L, act().drawsCards().condition(ctx -> me(ctx).deck().size() >= 2)
                .cost(Cost.choose("ygocraft.select.discard_cost",
                        ctx -> me(ctx).hand().stream().filter(c -> c.data.isMonster() && lightsworn(c)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> { ctx.draw(ctx.controller(), 2); ctx.then(); mill(ctx, 2); }).build()));
        // Realm of Light : +100 par compteur ; un compteur par envoi du Deck ; 2 compteurs à la place de la destruction.
        add(r, SimpleScript.of(36099620L, act().build(),
                EffectDefinition.builder("count", CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    boolean sent = events.stream().anyMatch(e -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.DECK
                            && m.to() == ZoneType.GRAVEYARD && ctx.state().card(m.uid()) != null && ctx.state().card(m.uid()).owner == ctx.controller());
                    if (sent) ctx.setCardCounter(ctx.source(), SHINE, ctx.cardCounter(ctx.source(), SHINE) + 1);
                })).build(),
                EffectDefinition.builder("boost", CONTINUOUS).scalingAura(
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && lightsworn(c),
                        ctx -> 100 * ctx.cardCounter(ctx.source(), SHINE), ctx -> 0).build(),
                rule("shield", RestrictionKind.SHINE_COUNTERS_INSTEAD, Filters.self())));
        // Light Spiral : à chaque envoi par un « Lightsworn », la carte du dessus du Deck adverse est bannie.
        add(r, SimpleScript.of(35577420L, act().build(),
                EffectDefinition.builder("spiral", CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    if (events.stream().anyMatch(e -> byLightsworn(ctx, e)) && !foe(ctx).deck().isEmpty()) ctx.banish(foe(ctx).deck().getFirst());
                })).build()));
        // Glorious Illusion : réanime 1 « Lightsworn » (lié à ce Piège) ; vos End Phases : 2 cartes.
        CardFilter illusion = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && lightsworn(c) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK);
        add(r, SimpleScript.of(61962135L, act().specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, illusion))
                        .resolve(ctx -> LodtScripts.reviveLinked(ctx, ctx.target(0))).build(),
                EffectDefinition.builder("end_mill", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.state().turnPlayer() == ctx.controller())
                        .condition(ctx -> up(ctx.source()) && !me(ctx).deck().isEmpty())
                        .resolve(ctx -> mill(ctx, 2)).build(),
                leavesWithMonster()));
        // Vanquishing Light : annule une Invocation en Sacrifiant 1 « Lightsworn ».
        add(r, SimpleScript.of(32233746L, act().threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> !ctx.beingSummoned().isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute",
                        ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && lightsworn(c) && !ctx.beingSummoned().contains(c)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> List.copyOf(ctx.beingSummoned()).forEach(ctx::negateSummon)).build()));
    }

    private static CardInstance honestTarget(EffectContext ctx) {
        for (CardInstance c : new CardInstance[]{ctx.attacker(), ctx.attackTarget()}) {
            CardInstance other = c == ctx.attacker() ? ctx.attackTarget() : ctx.attacker();
            if (c != null && other != null && c.controller() == ctx.controller() && c.isFaceUp()
                    && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.LIGHT)) return c;
        }
        return null;
    }
}
