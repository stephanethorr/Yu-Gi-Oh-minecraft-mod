package com.ygocraft.cards.drlg;

import com.ygocraft.engine.effect.*;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.Objects;

import static com.ygocraft.engine.effect.EffectType.*;

/** Dragons of Legend (et Special Schedule, ZDC1), lot H. */
final class DrlgScriptsH {
    private DrlgScriptsH() {}

    static void register(CardScriptRegistry r) {
        // Magic Hand — carte(s) ajoutées du Deck à la main adverse (hors pioche) : envoi au Cimetière et 800.
        add(r, 22530212L, on("magic", TRIGGER).optional().canMissTiming().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .when((ctx, e) -> ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE
                        && up(ctx.source()) && !ctx.usedWhileFaceUp("magic") && added(ctx, e) != null)
                .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedWhileFaceUp("magic")))
                .resolve(ctx -> {
                    List<CardInstance> cards = ctx.triggerEvents().stream().map(e -> added(ctx, e)).filter(Objects::nonNull).distinct().toList();
                    boolean sent = false;
                    for (CardInstance c : cards) {
                        ctx.sendToGraveyard(c);
                        CardInstance now = ctx.state().card(c.uid);
                        sent |= now != null && now.zone() == ZoneType.GRAVEYARD;
                    }
                    if (sent) ctx.inflictDamage(ctx.opponent(), 800);
                }));

        // Fire Hand / Ice Hand — détruit par l'adversaire : détruit 1 carte ciblée, puis Invoque l'autre depuis le Deck.
        add(r, 68535320L, hand("fire", (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent(), "Ice Hand")
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER));
        add(r, 95929069L, hand("ice", (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                && c.controller() == ctx.opponent(), "Fire Hand").destroysSpellTraps(ctx -> !ctx.targets().isEmpty()));

        // Prominence Hand
        add(r, 21414674L, on("procedure", CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                .anyMatch(c -> up(c) && (Filters.hasName(c, "Magic Hand") || Filters.hasName(c, "Fire Hand") || Filters.hasName(c, "Ice Hand")))));

        // Berserker Soul — après une attaque directe de 1500 ou moins : défausse la main, excave jusqu'à 8 cartes.
        add(r, 15381252L, on("soul", CARD_ACTIVATION).hardOncePerTurn().allowedInDamageStep().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .makesDiscard()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent()
                        && d.amount() > 0 && d.amount() <= 1500 && d.victimUid() < 0 && mine(ctx, d.sourceUid()))
                        && !ctx.state().player(ctx.controller()).deck().isEmpty())
                .cost(Cost.of(ctx -> ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> c != ctx.source()),
                        ctx -> List.copyOf(ctx.state().player(ctx.controller()).hand()).stream().filter(c -> c != ctx.source())
                                .forEach(ctx::discard)))
                .resolve(ctx -> {
                    for (int i = 0; i < 8 && ctx.state().player(ctx.opponent()).lifePoints() > 0
                            && !ctx.state().player(ctx.controller()).deck().isEmpty(); i++) {
                        CardInstance top = ctx.excavate(ctx.controller(), 1).getFirst();
                        if (!top.data.isMonster()) return;                  // elle reste sur le dessus du Deck
                        ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1);
                        CardInstance now = ctx.state().card(top.uid);
                        if (now == null || now.zone() != ZoneType.GRAVEYARD) return;
                        ctx.inflictDamage(ctx.opponent(), 500);
                    }
                }));

        // Sabatiel - The Philosopher's Stone
        add(r, 80831721L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().player(ctx.controller()).graveyard().stream()
                                .anyMatch(c -> c.data.isMonster() && Filters.nameOf(c).contains("Winged Kuriboh")) && !fusionSpells(ctx).isEmpty())
                        .cost(Cost.of(ctx -> true, ctx -> ctx.payLifePoints(ctx.state().player(ctx.controller()).lifePoints() / 2)))
                        .resolve(ctx -> {
                            List<CardInstance> found = fusionSpells(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("grave_stone", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && stones(ctx).size() >= 3)
                        .cost(Cost.of(ctx -> stones(ctx).size() >= 3, ctx -> stones(ctx).stream().limit(3).toList().forEach(c -> ctx.banish(c))))
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int best = ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).mapToInt(ctx::effectiveAtk).max().orElse(0);
                            ctx.modifyStatsUntil(t, best, 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Shadow Impulse
        add(r, 35329581L, on("impulse", CARD_ACTIVATION).hardOncePerTurn().allowedInDamageStep().specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(c -> fallen(ctx, c)))
                .target(Targeting.exactly(1, DrlgScriptsH::fallen))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    List<CardInstance> found = echoes(ctx, t);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummonFromExtra(c, ctx.choosePosition(c));
                }));

        // Battle Fusion
        add(r, 43225434L, on("battle_fusion", CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> attackJustDeclared(ctx) && fusionFighter(ctx) != null)
                .resolve(ctx -> {
                    CardInstance mine = fusionFighter(ctx);
                    if (mine == null) return;
                    CardInstance foe = mine == ctx.attacker() ? ctx.attackTarget() : ctx.attacker();
                    ctx.modifyStatsUntil(mine, ctx.effectiveAtk(foe), 0, EffectContext.Until.END_OF_DAMAGE_STEP);
                }));

        // Express Train Trolley Olley
        add(r, 7080743L, on("trolley", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == com.ygocraft.engine.summon.SummonType.XYZ
                        && ctx.source().zone() == ZoneType.OVERLAY && ctx.state().card(s.uid()) != null
                        && ctx.state().card(s.uid()).overlayUnits().contains(ctx.source()))
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(x -> x.overlayUnits().contains(ctx.source())).mapToInt(x -> x.uid).findFirst().orElse(-1))))
                .resolve(ctx -> {
                    CardInstance x = ctx.costValue() < 0 ? null : ctx.state().card(ctx.costValue());
                    if (x != null && up(x) && !ctx.effectsNegated(x)) ctx.modifyStats(x, 800, 0);
                }));

        // Lionhearted Locomotive
        add(r, 61692648L, on("halve", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid && up(ctx.source()))
                .resolve(ctx -> {
                    CardInstance c = ctx.source();
                    if (!up(c)) return;
                    ctx.modifyStatsUntil(c, (ctx.originalAtk(c) + 1) / 2 - ctx.effectiveAtk(c), 0, EffectContext.Until.END_OF_DAMAGE_STEP);
                }));

        // Special Schedule (ZDC1)
        add(r, 97520701L,
                on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && machine(ctx, c) && c.data.monster().atk() >= 3000
                                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("recover", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.SPELL_TRAP_ZONE
                                && m.to() == ZoneType.GRAVEYARD && ctx.source().zone() == ZoneType.GRAVEYARD
                                && !ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && machine(ctx, c) && ctx.level(c) == 10))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));
    }

    // ------------------------------------------------------------------ aides

    /** La carte que cet événement a ajoutée du Deck à la main de l'adversaire (la pioche n'émet pas CardMoved). */
    private static CardInstance added(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.DECK || m.to() != ZoneType.HAND) return null;
        CardInstance c = ctx.state().card(m.uid());
        return c != null && c.zone() == ZoneType.HAND && c.controller() == ctx.opponent() ? c : null;
    }

    private static EffectDefinition.Builder hand(String key, CardFilter targets, String partner) {
        return on(key, TRIGGER).optional().allowedInDamageStep().specialSummons().destroysTargets()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedBy(ctx.source()) != ctx.source().owner
                        && (ctx.arrivedFrom(ctx.source()) == ZoneType.HAND
                                || ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner))
                .target(Targeting.exactly(1, targets))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.destroy(t) || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream()
                            .filter(c -> Filters.hasName(c, partner) && ctx.canBeSpecialSummoned(c)).toList();
                    if (found.isEmpty()) return;
                    List<CardInstance> pick = ctx.select("ygocraft.select.special_summon", found, 0, 1);
                    if (pick.isEmpty()) return;
                    ctx.then();
                    ctx.specialSummon(pick.getFirst(), ctx.controller(), ctx.choosePosition(pick.getFirst()));
                    ctx.shuffleDeck(ctx.controller());
                });
    }

    private static boolean mine(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.controller() == ctx.controller();
    }

    private static List<CardInstance> fusionSpells(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isSpell() && (Filters.nameOf(c).contains("Polymerization") || Filters.nameOf(c).contains("Fusion"))).toList();
    }

    private static List<CardInstance> stones(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> Filters.hasName(c, "Sabatiel - The Philosopher's Stone")).toList();
    }

    /** « Synchro Monster you control destroyed and sent to the GY » par l'événement en cours. */
    private static boolean fallen(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.uid() == c.uid)
                && !echoes(ctx, c).isEmpty();
    }

    private static List<CardInstance> echoes(EffectContext ctx, CardInstance t) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO && ctx.level(c) == ctx.level(t)
                        && ctx.race(c) == ctx.race(t) && !Filters.nameOf(c).equals(Filters.nameOf(t)) && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static boolean attackJustDeclared(EffectContext ctx) {
        return ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared);
    }

    /** Mon monstre Fusion engagé contre un monstre adverse face recto. */
    private static CardInstance fusionFighter(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null || !up(a) || !up(t)) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : t;
        return mine.controller() == ctx.controller() && mine.data.monster().frame() == MonsterFrame.FUSION ? mine : null;
    }

    private static boolean myGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static boolean machine(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.MACHINE; }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }
}
