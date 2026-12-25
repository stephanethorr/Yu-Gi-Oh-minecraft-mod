package com.ygocraft.cards.phsw;

import com.ygocraft.cards.ioc.IocScriptsB;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import java.util.List;

/** Photon Shockwave, lot F. */
final class PhswScriptsF {
    private PhswScriptsF() {}

    static void register(CardScriptRegistry r) {
        // Galaxy-Eyes Photon Dragon — 2 Sacrifices à 2000+ ATK depuis la main ; au combat, bannit les deux monstres jusqu'à la fin de la BP.
        r.register(SimpleScript.of(93717133L,
                on("tribute", EffectType.CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 2
                        && mats.stream().allMatch(m -> ctx.effectiveAtk(m) >= 2000 && ctx.canBeTributed(m))).build(),
                on("banish", EffectType.QUICK)
                        .condition(ctx -> foe(ctx) != null)
                        .target(Targeting.exactly(1, (ctx, c) -> c == foe(ctx)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (!up(self) || !valid(ctx, t)) return;
                            int materials = isXyz(t) ? ctx.overlayCount(t) : 0;
                            int myId = self.uid, theirId = t.uid, mine = self.controller(), theirs = t.controller();
                            BattlePosition myPos = self.position(), theirPos = t.position();
                            ctx.banish(self);
                            ctx.banish(t);
                            ctx.atEndOfBattlePhase(later -> {
                                CardInstance back = later.state().card(theirId), me = later.state().card(myId);
                                if (back != null) later.returnToField(back, theirs, theirPos);
                                if (me != null && later.returnToField(me, mine, myPos) && materials > 0) later.modifyStats(me, 500 * materials, 0);
                            });
                        }).build()));

        // Photon Cerberus — le tour où il est Invoqué Normalement, aucun joueur ne peut activer de Piège.
        r.register(SimpleScript.of(28990150L, on("lock", EffectType.CONTINUOUS)
                .onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                            && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        ctx.setCardCounter(ctx.source(), "cerberus", ctx.state().turnNumber());
                })
                .restriction(RestrictionKind.CANNOT_BE_ACTIVATED, (ctx, c) -> c.data.isTrap() && ctx.source().isFaceUp()
                        && ctx.cardCounter(ctx.source(), "cerberus") == ctx.state().turnNumber()).build()));

        // Photon Sabre Tiger — cherche un autre exemplaire ; -800 ATK sans un autre Tigre face recto chez vous.
        r.register(SimpleScript.of(80495985L,
                on("search", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.FLIP))
                        .condition(ctx -> !tigers(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = ctx.selectRevealed("ygocraft.select.add_to_hand", tigers(ctx), 1, 1);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(found.getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("lonely", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m != ctx.source() && m.isFaceUp()
                                && Filters.hasName(m, "Photon Sabre Tiger")) ? 0 : -800,
                        ctx -> 0).build()));

        // Senior Silver Ninja — FLIP : Invoque vos « Ninja » de la main et du Cimetière face verso.
        r.register(SimpleScript.of(87483942L,
                on("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_ON_FIELD, (ctx, c) -> false).build(),
                on("call", EffectType.FLIP).optional().specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).roomForMonster(-1) && !ninjas(ctx).isEmpty())
                        .resolve(ctx -> {
                            var me = ctx.state().player(ctx.controller());
                            var found = ninjas(ctx);
                            int room = (int) java.util.stream.IntStream.range(0, 5).filter(i -> me.monsterZone(i) == null && me.monsterZoneUsable(i)).count();
                            if (found.isEmpty() || room == 0) return;
                            for (CardInstance c : ctx.select("ygocraft.select.special_summon", found, 1, Math.min(room, found.size())))
                                ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                        }).build()));

        // Fenghuang — Spirit ; Invoqué Normalement ou retourné : détruit les Magies / Pièges Posés adverses.
        r.register(new SimpleScript(50866755L, com.ygocraft.cards.lod.LodScripts.spirit(
                on("burn", EffectType.TRIGGER).destroysSpellTraps(ctx -> !setCards(ctx).isEmpty())
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .resolve(ctx -> ctx.destroyAll(setCards(ctx))).build(),
                on("flip", EffectType.FLIP).destroysSpellTraps(ctx -> !setCards(ctx).isEmpty())
                        .resolve(ctx -> ctx.destroyAll(setCards(ctx))).build())));

        // Number 83: Galaxy Queen
        r.register(SimpleScript.of(48928529L, on("reign", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    var mine = ctx.state().player(ctx.controller()).monsters().stream().map(c -> c.uid + ":" + c.incarnation()).toList();
                    int last = ctx.state().turnNumber() + 1;   // Ignition : votre tour, donc la prochaine End Phase adverse
                    com.ygocraft.engine.effect.EffectParts.CardFilter these = (c2, c) -> mine.contains(c.uid + ":" + c.incarnation());
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, these, last);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.PIERCING, these, last);
                }).build()));

        // Number 20: Giga-Brilliant
        r.register(SimpleScript.of(47805931L, on("shine", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .resolve(ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).toList()
                        .forEach(c -> ctx.modifyStats(c, 300, 0))).build()));

        // Number 10: Illumiknight
        r.register(SimpleScript.of(11411223L, on("trade", EffectType.IGNITION).oncePerTurn().drawsCards()
                .condition(ctx -> up(ctx.source()) && !ctx.state().player(ctx.controller()).hand().isEmpty()
                        && !ctx.state().player(ctx.controller()).deck().isEmpty())
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    var sent = ctx.select("ygocraft.select.send_to_gy", List.copyOf(ctx.state().player(ctx.controller()).hand()), 1, 1);
                    if (sent.isEmpty()) return;
                    ctx.sendToGraveyard(sent.getFirst());
                    ctx.draw(ctx.controller(), 1);
                }).build()));

        // Black Ray Lancer
        r.register(SimpleScript.of(74416224L, on("ray", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (valid(ctx, t)) ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c == t && up(c));
                }).build()));

        // Xyz Gift
        r.register(SimpleScript.of(72355441L, on("activate", EffectType.CARD_ACTIVATION).drawsCards()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && isXyz(c)).count() >= 2
                        && !twoUnits(ctx).isEmpty() && ctx.state().player(ctx.controller()).deck().size() >= 2)
                .resolve(ctx -> {
                    var holders = twoUnits(ctx);
                    if (holders.isEmpty()) return;
                    var x = ctx.select("ygocraft.select.detach_from", holders, 1, 1).getFirst();
                    ctx.select("ygocraft.select.detach", List.copyOf(x.overlayUnits()), 2, 2).forEach(ctx::detachMaterial);
                    ctx.draw(ctx.controller(), 2);
                }).build()));

        // Photon Veil — 3 LUMIÈRE de la main au Deck, puis 1 à 3 LUMIÈRE Niveau 4 ou moins (même nom) en main.
        r.register(SimpleScript.of(9354555L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> {
                    var hand = lightsInHand(ctx);
                    return hand.size() >= 3 && java.util.stream.Stream.concat(ctx.state().player(ctx.controller()).deck().stream(), hand.stream())
                            .anyMatch(c -> smallLight(ctx, c));
                })
                .resolve(ctx -> {
                    var hand = lightsInHand(ctx);
                    if (hand.size() < 3) return;
                    var back = ctx.selectRevealed("ygocraft.select.shuffle_into_deck", hand, 3, 3);
                    // choix faits AVANT de modifier : les cartes rendues au Deck en font partie
                    var pool = new java.util.ArrayList<>(java.util.stream.Stream.concat(ctx.state().player(ctx.controller()).deck().stream(), back.stream())
                            .filter(c -> smallLight(ctx, c)).toList());
                    List<String> names = new java.util.ArrayList<>();
                    if (!pool.isEmpty()) {
                        CardInstance first = ctx.select("ygocraft.select.add_to_hand", pool, 1, 1).getFirst();
                        names.add(first.data.name());
                        var same = pool.stream().filter(c -> c != first && c.data.name().equals(first.data.name())).toList();
                        if (!same.isEmpty()) ctx.select("ygocraft.select.add_to_hand", same, 0, Math.min(2, same.size()))
                                .forEach(c -> names.add(c.data.name()));
                    }
                    back.forEach(ctx::sendToDeckBottom);
                    for (String name : names)
                        ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.name().equals(name)).findFirst().ifPresent(c -> {
                            ctx.reveal(c);
                            ctx.returnToHand(c);
                        });
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Photon Lead
        r.register(SimpleScript.of(35848254L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).roomForMonster(-1) && !leadable(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = leadable(ctx);
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    ctx.select("ygocraft.select.special_summon", found, 1, 1)
                            .forEach(c -> ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK));
                }).build()));

        // Photon Booster
        r.register(SimpleScript.of(71233859L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && !c.isToken() && smallLight(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!valid(ctx, t)) return;
                    String name = Filters.nameOf(t);
                    ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && Filters.nameOf(c).equals(name)).toList()
                            .forEach(c -> ctx.setFinalAtkThisTurn(c, 2000));
                }).build()));

        // Xyz Territory — Xyz en combat : +200 ATK/DEF × Rang au calcul ; détacher à la place de la destruction par un effet.
        var territory = new java.util.ArrayList<EffectDefinition>(java.util.stream.IntStream.rangeClosed(1, 13).mapToObj(rank ->
                on("boost" + rank, EffectType.CONTINUOUS).scalingAura((ctx, c) -> battlingXyz(ctx, c, rank),
                        ctx -> 200 * rank, ctx -> 200 * rank).build()).toList());
        territory.add(on("shelter", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_DETACH_ANY_INSTEAD, (ctx, c) -> c == ctx.source()).build());
        r.register(new SimpleScript(4545854L, territory));

        // Extra Gate
        r.register(SimpleScript.of(7405310L, on("activate", EffectType.CARD_ACTIVATION).makesDiscard()
                .cost(Cost.declaring("ygocraft.select.declare_level",
                        ctx -> java.util.stream.IntStream.rangeClosed(1, 12).mapToObj(i -> "number:" + i).toList()))
                .resolve(ctx -> {
                    int level = ctx.costValue() + 1;
                    var found = ctx.state().player(ctx.opponent()).extraDeck().stream()
                            .filter(c -> c.data.monster().hasLevel() && c.data.monster().level() == level && !c.isFaceUp()).toList();
                    if (!found.isEmpty()) {
                        ctx.select(ctx.opponent(), "ygocraft.select.banish", found, 1, 1).forEach(ctx::banish);
                        return;
                    }
                    var hand = List.copyOf(ctx.state().player(ctx.controller()).hand());
                    if (!hand.isEmpty()) ctx.select("ygocraft.select.discard", hand, 1, 1).forEach(ctx::discard);
                }).build()));

        // Sergeant Electro
        r.register(SimpleScript.of(43359262L,
                on("jam", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && !c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t))
                                ctx.setCardCounter(t, "electro" + ctx.source().uid, ctx.source().incarnation() + 1);
                        }).build(),
                on("field", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ACTIVATED, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE
                        && ctx.cardCounter(c, "electro" + ctx.source().uid) == ctx.source().incarnation() + 1).build()));

        // Heartfelt Appeal
        r.register(SimpleScript.of(32065885L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.BattleDamage b
                        && b.player() == ctx.controller() && b.amount() > 0 && b.victimUid() < 0) && !bestDefense(ctx).isEmpty())
                .resolve(ctx -> {
                    var best = bestDefense(ctx);
                    if (best.isEmpty()) return;
                    CardInstance m = best.size() == 1 ? best.getFirst() : ctx.select("ygocraft.select.take_control", best, 1, 1).getFirst();
                    int from = m.controller(), me = ctx.controller(), last = ctx.state().turnNumber() + 1;
                    if (!ctx.takeControl(m, EffectContext.Until.END_OF_NEXT_TURN)) return;
                    com.ygocraft.engine.effect.EffectParts.CardFilter held = (c2, c) -> c == m && c.controller() == me;
                    ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, held, last);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_ATTACK, held, last);
                    int inc = m.incarnation();
                    ctx.atEndPhaseOfTurn(last, later -> {
                        if (up(m) && m.incarnation() == inc && m.controller() == me) later.giveControl(m, from);
                    });
                }).build()));

        // Monster Slots
        r.register(SimpleScript.of(9576193L, on("activate", EffectType.CARD_ACTIVATION).drawsCards().specialSummons()
                .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                .target(Targeting.oneEach((ctx, c) -> mineUp(ctx, c) && c.data.monster().hasLevel(),
                                (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster())
                        .withSetRule((ctx, s) -> s.size() == 2 && ctx.level(s.get(0)) == ctx.level(s.get(1))
                                && s.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).count() == 1))
                .resolve(ctx -> {
                    CardInstance field = ctx.targets().stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE).findFirst().orElse(null);
                    CardInstance grave = ctx.targets().stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).findFirst().orElse(null);
                    if (grave == null || !ctx.isStillValidTarget(grave)) return;
                    ctx.banish(grave);
                    var deck = ctx.state().player(ctx.controller()).deck();
                    if (grave.zone() != ZoneType.BANISHED || deck.isEmpty()) return;
                    CardInstance top = deck.getFirst();
                    ctx.draw(ctx.controller(), 1);
                    if (top.zone() != ZoneType.HAND) return;
                    ctx.reveal(top);
                    if (field == null || !valid(ctx, field) || !top.data.isMonster() || ctx.level(top) != ctx.level(field)
                            || !ctx.canBeSpecialSummoned(top) || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    ctx.andThen(next -> next.specialSummon(top, next.controller(), next.choosePosition(top)));
                }).build()));

        // Champion's Vigilance
        r.register(SimpleScript.of(82382815L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && c.isNormalMonster() && ctx.level(c) >= 7)
                        && (!MrdScripts.summonToNegate(ctx).isEmpty() || MrdScripts.cardActivationBelow(ctx, true, true)))
                .resolve(ctx -> {
                    if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo());
                    else ctx.beingSummoned().forEach(ctx::negateSummon);
                }).build()));

        // Tyrant's Throes
        r.register(SimpleScript.of(55271628L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> c.isNormalMonster() && !c.isToken()).toList(), 2, (ctx, l) -> l.forEach(ctx::tribute)))
                        .build(),
                on("no_normal", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_NORMAL_SUMMON, (ctx, c) -> ctx.isEffectMonster(c)).build(),
                on("no_special", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_BLOCKED, (ctx, c) -> ctx.isEffectMonster(c)).build()));

        // Sound the Retreat!
        r.register(SimpleScript.of(81665333L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !ctx.state().player(ctx.controller()).monsters().isEmpty())
                .resolve(ctx -> List.copyOf(ctx.state().player(ctx.controller()).monsters()).forEach(ctx::returnToHand)).build()));

        // Tri-Wight
        r.register(SimpleScript.of(96383838L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> {
                    var me = ctx.state().player(ctx.controller());
                    return java.util.stream.IntStream.range(0, 5).filter(i -> me.monsterZone(i) == null && me.monsterZoneUsable(i)).count() >= 3;
                })
                .target(Targeting.exactly(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.isNormalMonster()
                        && ctx.levelAtMost(c, 2) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    var found = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    var positions = found.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < found.size(); i++)
                        if (ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                            ctx.specialSummon(found.get(i), ctx.controller(), positions.get(i));
                }).build()));

        // Rai Rider — le monstre adverse qu'il combat ne peut plus attaquer.
        r.register(IocScriptsB.afterBattle(31173519L, "shock", (ctx, foe) -> foe.controller() == ctx.opponent(),
                (ctx, foe) -> ctx.forbidAttackUntilTurn(foe, Integer.MAX_VALUE)));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mineUp(EffectContext ctx, CardInstance c) { return up(c) && c.controller() == ctx.controller(); }

    private static boolean valid(EffectContext ctx, CardInstance t) { return ctx.isStillValidTarget(t) && up(t); }

    private static boolean isXyz(CardInstance c) { return c.data.isMonster() && c.data.monster().isXyz(); }

    /** L'adversaire que la source combat pendant la Battle Step, ou null. */
    private static CardInstance foe(EffectContext ctx) {
        if (ctx.state().phase() != Phase.BATTLE || ctx.state().damageTiming() != null || !up(ctx.source())) return null;
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null) return null;
        CardInstance other = a == ctx.source() ? t : t == ctx.source() ? a : null;
        return other != null && other.zone() == ZoneType.MONSTER_ZONE && other.controller() != ctx.source().controller() ? other : null;
    }

    private static boolean battlingXyz(EffectContext ctx, CardInstance c, int rank) {
        if (ctx.state().damageTiming() != DamageStepTiming.CALCULATION || !isXyz(c) || c.data.monster().rank() != rank) return false;
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        return a != null && t != null && (a == c || t == c);
    }

    private static List<CardInstance> tigers(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> Filters.hasName(c, "Photon Sabre Tiger")).toList();
    }

    private static List<CardInstance> ninjas(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.hand().stream(), me.graveyard().stream())
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Ninja") && !Filters.hasName(c, "Senior Silver Ninja")
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList();
    }

    private static List<CardInstance> setCards(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).spellTraps().stream().filter(c -> !c.isFaceUp()).toList();
    }

    private static List<CardInstance> twoUnits(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.overlayUnits().size() >= 2).toList();
    }

    private static List<CardInstance> lightsInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c != ctx.source() && c.data.isMonster() && c.data.monster().attribute() == Attribute.LIGHT).toList();
    }

    private static boolean smallLight(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.levelAtMost(c, 4);
    }

    private static List<CardInstance> leadable(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> smallLight(ctx, c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> bestDefense(EffectContext ctx) {
        var theirs = ctx.state().player(ctx.opponent()).monsters().stream()
                .filter(c -> c.isFaceUp() && !c.data.monster().isLink()).toList();
        int max = theirs.stream().mapToInt(ctx::effectiveDef).max().orElse(-1);
        return theirs.stream().filter(c -> ctx.effectiveDef(c) == max).toList();
    }
}
