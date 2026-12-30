package com.ygocraft.cards.lval;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Legacy of the Valiant, lot B. */
final class LvalScriptsB {
    private LvalScriptsB() {}

    static void register(CardScriptRegistry r) {
        bujin(r);
        others(r);
    }

    private static void bujin(CardScriptRegistry r) {
        // Bujin Arasuda
        add(r, 23979249L,
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("arasuda", EffectType.TRIGGER).optional().fromHand().specialSummons()
                        .when((ctx, e) -> inHand(ctx) && e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.BANISHED
                                && lostByBanishing(ctx, ctx.state().card(m.uid()), m.from()))
                        .condition(ctx -> inHand(ctx) && room(ctx) && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                        .resolve(ctx -> {
                            if (inHand(ctx) && room(ctx)) ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                // « while you controlled this face-up card » : le compteur est perdu si la carte quitte le Terrain
                on("watch", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!up(ctx.source()) || !(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.DECK || m.to() != ZoneType.HAND) return;
                    CardInstance c = ctx.state().card(m.uid());
                    if (c != null && bujin(c) && c.owner == ctx.controller())
                        ctx.setCardCounter(ctx.source(), "bujin_added", ctx.state().turnNumber());
                }).build(),
                on("cycle", EffectType.TRIGGER).optional().oncePerTurn().drawsCards()
                        .when((ctx, e) -> endPhase(e) && up(ctx.source()) && ctx.cardCounter(ctx.source(), "bujin_added") == ctx.state().turnNumber())
                        .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .resolve(ctx -> {
                            ctx.draw(ctx.controller(), 1);
                            ctx.andThen(next -> {
                                var hand = List.copyOf(next.state().player(next.controller()).hand());
                                if (!hand.isEmpty()) next.discard(next.select("ygocraft.select.discard_one", hand, 1, 1).getFirst());
                            });
                        }).build());

        // Bujingi Peacock
        add(r, 50474354L, on("peacock", EffectType.IGNITION).fromHand().hardOncePerTurn()
                .condition(ctx -> inHand(ctx) && ctx.state().phase() == Phase.MAIN2 && !bujinDeck(ctx).isEmpty()
                        && ctx.activationsThisTurn().stream().noneMatch(a -> a.player() == ctx.controller()
                        && !a.data().name().contains("Bujin")))
                .cost(Cost.sending(Cost.of(LvalScriptsB::inHand, ctx -> {
                    int me = ctx.controller();
                    ctx.sendToGraveyard(ctx.source());
                    CardFilter others = (x, c) -> c.controller() == me && !bujin(c);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, others);
                    ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, others);
                })))
                .resolve(ctx -> {
                    var found = bujinDeck(ctx);
                    if (found.isEmpty()) return;
                    ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build());

        // Bujingi Swallow
        add(r, 86868952L, on("swallow", EffectType.IGNITION).fromHand()
                .condition(ctx -> inHand(ctx) && ctx.state().phase() == Phase.MAIN1 && ctx.canStillEnterBattlePhase())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && bujin(c) && c.controller() == ctx.controller() && !ctx.hasExtraAttack(c)))
                .cost(Cost.sending(Cost.of(LvalScriptsB::inHand, ctx -> {
                    ctx.sendToGraveyard(ctx.source());
                    // serment : les autres ne peuvent pas attaquer, même si l'effet est annulé
                    int uid = ctx.target(0).uid, body = ctx.target(0).incarnation(), me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK,
                            (x, c) -> c.controller() == me && (c.uid != uid || c.incarnation() != body));
                })))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.allowAttacks(t, 2);
                }).build());

        // Bujingi Fox
        add(r, 23857661L, on("grave_fox", EffectType.QUICK)
                .condition(LvalScriptsB::inGrave)
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> !ctx.canBanishFromGraveyard() ? List.<CardInstance>of()
                                : ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster() && bujin(c)).toList(),
                        1, (ctx, l) -> {
                            ctx.banish(ctx.source());
                            l.forEach(ctx::sendToGraveyard);
                        })))
                .resolve(ctx -> ctx.preventAllDamageTo(ctx.controller(), ctx.state().turnNumber())).build());

        // Bujingi Hare
        add(r, 59251766L, on("grave_hare", EffectType.QUICK).hardOncePerTurn()
                .condition(LvalScriptsB::inGrave)
                .cost(banishSelf())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && bujinBeast(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.addTurnShield(t);
                }).build());

        // Bujintei Tsukuyomi
        add(r, 73289035L,
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("tsuku_swap", EffectType.IGNITION).oncePerTurn().drawsCards()
                        .condition(ctx -> up(ctx.source()) && !ctx.state().player(ctx.controller()).hand().isEmpty()
                                && ctx.state().player(ctx.controller()).deck().size() >= 2)
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            var hand = List.copyOf(ctx.state().player(ctx.controller()).hand());
                            hand.forEach(ctx::sendToGraveyard);
                            if (hand.stream().anyMatch(c -> c.zone() == ZoneType.GRAVEYARD)) ctx.draw(ctx.controller(), 2);
                        }).build(),
                on("tsuku_revive", EffectType.TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance me = ctx.source();
                            return e instanceof DuelEvent.CardMoved m && m.uid() == me.uid && m.from() == ZoneType.MONSTER_ZONE
                                    && m.to() != ZoneType.OVERLAY && ctx.wasFaceUpWhenItLeftTheField(me)
                                    && ctx.controllerWhenItLeftTheField(me) == ctx.controller()
                                    && ctx.removedByOpponentEffect(me) && ctx.materialsWhenItLeftTheField(me) > 0;
                        })
                        .condition(ctx -> room(ctx))
                        .target(new Targeting(1, 5, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && c.data.monster().level() == 4 && bujinBeast(ctx, c) && ctx.canBeSpecialSummoned(c))
                                .withSetRule((ctx, s) -> s.size() <= Math.min(ctx.materialsWhenItLeftTheField(ctx.source()), freeZones(ctx))))
                        .resolve(ctx -> {
                            var back = new ArrayList<CardInstance>();
                            for (CardInstance t : ctx.targets()) if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD) back.add(t);
                            if (back.size() > freeZones(ctx)) return;
                            var positions = back.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < back.size(); i++) ctx.specialSummon(back.get(i), ctx.controller(), positions.get(i));
                        }).build());

        // Bujinunity
        add(r, 33611061L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> ctx.state().allCards().stream().noneMatch(c -> c != ctx.source() && c.zone().isOnField()
                        && c.controller() == ctx.controller())
                        && ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> c != ctx.source())
                        && !unityGrave(ctx).isEmpty())
                .resolve(ctx -> {
                    var back = unityGrave(ctx);
                    if (back.isEmpty()) return;
                    int gone = 0;
                    for (CardInstance c : back) if (ctx.shuffleIntoDeckOf(c, c.owner) != null) gone++;
                    if (gone == 0) return;
                    ctx.shuffleDeck(ctx.controller());
                    var hand = ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList();
                    if (hand.isEmpty()) return;
                    hand.forEach(ctx::sendToGraveyard);
                    ctx.andThen(next -> {
                        var found = new ArrayList<>(next.state().player(next.controller()).deck().stream()
                                .filter(c -> c.data.isMonster() && bujinBeast(next, c)).toList());
                        var picked = new ArrayList<CardInstance>();
                        while (picked.size() < 3 && !found.isEmpty()) {
                            var one = next.select("ygocraft.select.add_to_hand", List.copyOf(found), 0, 1);
                            if (one.isEmpty()) break;
                            picked.add(one.getFirst());
                            found.removeIf(c -> c.data.name().equals(one.getFirst().data.name()));
                        }
                        picked.forEach(c -> { next.reveal(c); next.returnToHand(c); });
                        next.shuffleDeck(next.controller());
                    });
                }).build());

        // Bujin Regalia - The Jewel
        add(r, 63049052L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.rank() == 4))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t) && t.controller() == ctx.controller()) ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                on("jewel_atk", EffectType.CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()),
                        ctx -> ctx.equippedMonster(ctx.source()) == null ? 0 : 300 * ctx.overlayCount(ctx.equippedMonster(ctx.source())), ctx -> 0).build(),
                // limite d'équipement : un Xyz que son contrôleur contrôle, sinon envoyée au Cimetière
                rule("limit", RestrictionKind.SENT_TO_GRAVEYARD_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null || m.controller() == ctx.source().controller() && m.data.monster().isXyz();
                }),
                on("jewel_feed", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> ctx.equippedMonster(ctx.source()) != null && !bujinHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            var hand = bujinHand(ctx);
                            if (m != null && !hand.isEmpty())
                                ctx.attachMaterial(ctx.select("ygocraft.select.material", hand, 1, 1).getFirst(), m);
                        }).build());

        // Bujingi Pavo
        add(r, 10860121L, on("pavo", EffectType.TRIGGER).optional().fromHand().hardOncePerTurn().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> inHand(ctx) && e instanceof DuelEvent.CardDestroyed d && d.byBattle() && lostBeast(ctx, ctx.state().card(d.uid())))
                .condition(ctx -> inHand(ctx) && room(ctx) && !bujinDeck(ctx).isEmpty())
                .cost(Cost.sending(Cost.of(LvalScriptsB::inHand, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> {
                    var found = bujinDeck(ctx).stream().filter(ctx::canBeSpecialSummoned).toList();
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }).build());

        // Bujintervention : le monstre visé « gagne » le déclencheur de cette carte jusqu'à la fin du tour
        add(r, 55599882L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.source().data.isSpell())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && bujin(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.gainEffectsThisTurn(t, ctx.source().data.id());
                        }).build(),
                on("intervention", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && avenged(ctx, d.uid()) != null)
                        .resolve(ctx -> {
                            var dead = ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                    .filter(c -> avenged(ctx, c.uid) != null).toList();
                            if (dead.isEmpty()) return;
                            CardInstance victim = dead.getLast();
                            String name = victim.data.name();
                            ctx.banish(victim);
                            if (victim.zone() != ZoneType.BANISHED) return;
                            var foe = ctx.state().player(ctx.opponent());
                            var same = new ArrayList<CardInstance>();
                            for (var zone : List.of(foe.hand(), foe.deck(), foe.extraDeck(), foe.graveyard()))
                                zone.stream().filter(c -> c.data.isMonster() && c.data.name().equals(name)).forEach(same::add);
                            if (same.isEmpty()) return;
                            ctx.andThen(next -> {
                                same.forEach(next::banish);
                                next.shuffleDeck(next.opponent());
                            });
                        }).build());
    }

    private static void others(CardScriptRegistry r) {
        // Skill Prisoner
        add(r, 63227401L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, LvalScriptsB::ownOtherCard))
                        .resolve(LvalScriptsB::imprison).build(),
                on("grave_prison", EffectType.QUICK)
                        .condition(ctx -> inGrave(ctx) && !ctx.sentToGraveyardThisTurn(ctx.source()))
                        .cost(banishSelf())
                        .target(Targeting.exactly(1, LvalScriptsB::ownOtherCard))
                        .resolve(LvalScriptsB::imprison).build());

        // Interplanetarypurplythorny Beast
        add(r, 80208323L, on("grave_thorn", EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn().allowedInDamageStep()
                .specialSummons()
                .when((ctx, e) -> {
                    if (!inGrave(ctx) || !(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == ctx.source().uid) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && c.data.isMonster() && c.zone() == ZoneType.GRAVEYARD
                            && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                })
                .condition(ctx -> inGrave(ctx) && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (inGrave(ctx) && room(ctx) && ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self)))
                        ctx.banishWhenItLeaves(self);
                }).build());

        // Tri-Edge Levia
        add(r, 68836428L,
                rule("vanish", RestrictionKind.BANISH_BATTLE_VICTIMS, Filters.self()),
                on("levia", EffectType.QUICK).oncePerTurn().allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.damageNotYetCalculated())
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && (c.data.monster().frame() != com.ygocraft.engine.card.MonsterFrame.NORMAL || ctx.effectiveAtk(c) > 0)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, c) -> c.uid == uid && c.incarnation() == life);
                            ctx.modifyStatsUntil(t, -800, 0, EffectContext.Until.END_OF_TURN);
                        }).build());

        // Dynatherium
        add(r, 7409792L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> !ctx.usedOncePerDuel(
                        "procedure:" + ctx.source().data.id() + ":" + ctx.state().turnNumber())).build(),
                rule("once", RestrictionKind.PROCEDURE_ONCE_PER_TURN, Filters.self()),
                on("gift", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.summonedByOwnProcedure(ctx.source()))
                        .target(Targeting.opponentMayTarget(ctx -> ctx.state().player(ctx.opponent()).freeMonsterZone() < 0
                                ? List.of() : levelFour(ctx)))
                        .resolve(ctx -> {
                            if (ctx.targets().isEmpty()) return;
                            CardInstance t = ctx.target(0);
                            int foe = ctx.opponent();
                            if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD && ctx.state().player(foe).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, foe, ctx.choosePosition(foe, t));
                        }).build());

        // Gillagillancer
        add(r, 76436988L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()).build(),
                on("upkeep", EffectType.TRIGGER).inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> endPhase(e) && up(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.inflictDamage(ctx.controller(), 500); }).build());

        // Mighty Warrior
        add(r, 53981499L, on("mighty", EffectType.TRIGGER).allowedInDamageStep()
                .inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source()) && beaten(ctx, d.uid()) != null)
                .resolve(ctx -> {
                    var dead = ctx.destroyedByBattleThisTurn(ctx.source());
                    for (int i = dead.size() - 1; i >= 0; i--) {
                        CardInstance v = beaten(ctx, dead.get(i).uid);
                        if (v != null) { ctx.inflictDamage(ctx.opponent(), Math.max(0, v.data.monster().atk()) / 2); return; }
                    }
                }).build());

        // Snapdragon
        add(r, 75673220L, on("snap", EffectType.TRIGGER).hardOncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    var hand = ctx.state().player(ctx.opponent()).hand();
                    if (hand.isEmpty() || !ctx.canBanish()) return;
                    CardInstance c = hand.get(ctx.randomIndex(hand.size()));
                    ctx.banish(c);
                    if (c.zone() != ZoneType.BANISHED) return;
                    int uid = c.uid, body = c.incarnation();
                    ctx.atNextEndPhase(x -> {
                        CardInstance back = x.state().card(uid);
                        if (back != null && back.zone() == ZoneType.BANISHED && back.incarnation() == body) x.returnToHand(back);
                    });
                }).build());

        // Deep-Space Cruiser IX
        add(r, 1586457L, on("procedure", EffectType.CONTINUOUS).alsoSendingProcedure(
                (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.HAND && c.data.isMonster() && ctx.race(c) == MonsterRace.MACHINE).build());

        // Gorgonic Gargoyle
        add(r, 64379261L, on("gargoyle", EffectType.TRIGGER).optional().canMissTiming().fromHand().specialSummons()
                .when((ctx, e) -> {
                    if (!inHand(ctx) || !(e instanceof DuelEvent.Summoned s) || s.player() != ctx.controller()
                            || s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE) return false;
                    CardInstance c = ctx.state().card(s.uid());
                    return c != null && up(c) && ctx.race(c) == MonsterRace.ROCK;
                })
                .condition(ctx -> inHand(ctx) && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (inHand(ctx) && room(ctx)) ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                }).build());
    }

    // ------------------------------------------------------------------ aides

    private static boolean ownOtherCard(EffectContext ctx, CardInstance c) {
        return c != ctx.source() && c.zone().isOnField() && c.controller() == ctx.controller();
    }

    private static void imprison(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (!ctx.isStillValidTarget(t) || !t.zone().isOnField()) return;
        int uid = t.uid, body = t.incarnation();
        ctx.restrictThisTurn(RestrictionKind.NEGATE_MONSTER_EFFECTS_THAT_TARGETED, (x, c) -> c.uid == uid && c.incarnation() == body);
    }

    /** « Bujin » que je contrôlais face recto (Terrain) ou dans mon Cimetière, et qui vient d'être banni. */
    private static boolean lostByBanishing(EffectContext ctx, CardInstance c, ZoneType from) {
        if (c == null || !c.data.isMonster() || !bujin(c)) return false;
        if (from == ZoneType.GRAVEYARD) return c.owner == ctx.controller();
        return from == ZoneType.MONSTER_ZONE && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.wasFaceUpWhenItLeftTheField(c);
    }

    private static boolean lostBeast(EffectContext ctx, CardInstance c) {
        return c != null && c.zone() == ZoneType.GRAVEYARD && bujin(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                && ctx.raceWhenItLeftTheField(c) == MonsterRace.BEAST_WARRIOR;
    }

    /** Bujintervention : le monstre détruit par la source, au Cimetière, assez fort pour être banni. */
    private static CardInstance avenged(EffectContext ctx, int uid) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> c.uid == uid && c.zone() == ZoneType.GRAVEYARD
                && ctx.effectiveAtk(c) >= ctx.originalAtk(ctx.source())).findFirst().orElse(null);
    }

    private static CardInstance beaten(EffectContext ctx, int uid) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                .filter(c -> c.uid == uid && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()).findFirst().orElse(null);
    }

    private static List<CardInstance> levelFour(EffectContext ctx) {
        var all = new ArrayList<CardInstance>();
        for (int p = 0; p < 2; p++)
            ctx.state().player(p).graveyard().stream().filter(c -> c.data.isMonster() && c.data.monster().level() == 4
                    && !c.data.monster().isXyz() && ctx.canBeSpecialSummoned(c)).forEach(all::add);
        return all;
    }

    private static int freeZones(EffectContext ctx) {
        return 5 - ctx.state().player(ctx.controller()).monsters().size();
    }

    private static List<CardInstance> unityGrave(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster() && bujinBeast(ctx, c)).toList();
    }

    private static List<CardInstance> bujinDeck(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && bujin(c)).toList();
    }

    private static List<CardInstance> bujinHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster() && bujin(c)).toList();
    }

    private static boolean bujinBeast(EffectContext ctx, CardInstance c) { return bujin(c) && ctx.race(c) == MonsterRace.BEAST_WARRIOR; }

    private static Cost banishSelf() {
        return Cost.of(ctx -> inGrave(ctx) && ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()));
    }

    private static boolean endPhase(DuelEvent e) { return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END; }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean inHand(EffectContext ctx) { return ctx.source().zone() == ZoneType.HAND; }

    private static boolean inGrave(EffectContext ctx) { return ctx.source().zone() == ZoneType.GRAVEYARD; }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean bujin(CardInstance c) { return Filters.isArchetype(c, "Bujin"); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) {
        r.register(new SimpleScript(id, List.of(effects)));
    }
}
