package com.ygocraft.cards.shvi;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.*;
import com.ygocraft.engine.effect.*;
import com.ygocraft.engine.effect.EffectContext.Until;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Shining Victories, lot H (avec SR02, PGL3, J1607, MIL1). */
final class ShviScriptsH {
    private ShviScriptsH() {}

    private static final CardData UTCHATZIMIME = CardData.monster(90884404L, "Utchatzimime Token", new MonsterData(
            MonsterFrame.NORMAL, Set.of(), Attribute.DARK, MonsterRace.FIEND, 1, 0, 0), "");
    private static final String BURN = "gainer_link_", CARROT = "World Carrotweight Champion";

    static void register(CardScriptRegistry r) {
        xyz(r);
        synchro(r);
        monsters(r);
        spellTraps(r);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static EffectDefinition.Builder selfRule(String key, RestrictionKind kind) { return rule(key, kind, Filters.self()); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    /** « If this card in its owner's possession is destroyed by an opponent's card ». */
    private static boolean destroyedByOpponent(EffectContext ctx, DuelEvent e) {
        CardInstance s = ctx.source();
        return e instanceof DuelEvent.CardDestroyed d && d.uid() == s.uid && ctx.destroyedBy(s) == ctx.opponent()
                && ctx.controllerWhenItLeftTheField(s) == s.owner;
    }

    /** Monstre que cette carte vient de détruire au combat. */
    private static CardInstance battleVictim(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || !up(ctx.source()) || d.uid() == ctx.source().uid) return null;
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> c.uid == d.uid()).findFirst().orElse(null);
    }

    /** « your opponent's cards and effects cannot be activated this turn » (« fieldOnly » : leurs effets seulement sur le Terrain). */
    private static void silenceOpponent(EffectContext ctx, boolean fieldOnly) {
        int foe = ctx.opponent();
        CardFilter effects = (x, c) -> c.controller() == foe && (!fieldOnly || c.zone().isOnField());
        if (fieldOnly) ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (x, c) -> c.controller() == foe);
        ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, effects);
        ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, effects);
    }

    // ------------------------------------------------------------------ Xyz

    private static void xyz(CardScriptRegistry r) {
        // Beatrice, Lady of the Eternal (Invocation sur un « Dante » : MaterialRules)
        add(r, 27552504L,
                on("beatrice_mill", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !deck(ctx).isEmpty()
                                && ctx.cardCounter(ctx.source(), EffectContext.XYZ_ON_TOP) != ctx.state().turnNumber())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx).stream().filter(ctx::canReachGraveyard).toList();
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("beatrice_legacy", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> destroyedByOpponent(ctx, e) && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !abyssExtra(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = abyssExtra(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummonIgnoringConditions(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Number 84: Pain Gainer
        add(r, 26556950L,
                on("gainer_def", CONTINUOUS).scalingAura(Filters.self(), ctx -> 0, ctx -> 200 * ctx.state().player(ctx.controller())
                        .monsters().stream().filter(c -> c.isFaceUp() && c.data.monster() != null && c.data.monster().isXyz())
                        .mapToInt(CardInstance::rank).sum()),
                on("gainer_burn", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded a) {
                        boolean mark = a.player() == ctx.opponent() && !ctx.source().overlayUnits().isEmpty()
                                && (ctx.isSpellCardActivation(a) || ctx.isTrapCardActivation(a));
                        ctx.setCardCounter(ctx.source(), BURN + a.number(), mark ? 1 : 0);
                    } else if (e instanceof DuelEvent.ChainLinkResolved res && ctx.cardCounter(ctx.source(), BURN + res.number()) == 1) {
                        ctx.setCardCounter(ctx.source(), BURN + res.number(), 0);
                        if (!res.fizzled() && up(ctx.source()) && !ctx.source().overlayUnits().isEmpty())
                            ctx.inflictDamage(ctx.opponent(), 600);
                    }
                }),
                on("gainer_destroy", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && !weaker(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroyAll(weaker(ctx)); }));

        // Number S0: Utopic ZEXAL (Invocations : MaterialRules)
        add(r, 52653092L,
                selfRule("zexal_sure", RestrictionKind.SUMMON_CANNOT_BE_NEGATED),
                on("zexal_hush", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        ctx.muteUntilOpenState(ctx.opponent());
                }),
                on("zexal_stats", CONTINUOUS).scalingAura(Filters.self(), ctx -> 1000 * ctx.source().overlayUnits().size(),
                        ctx -> 1000 * ctx.source().overlayUnits().size()),
                on("zexal_lock", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() == ctx.opponent())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> silenceOpponent(ctx, false)));

        // Number 38: Hope Harbinger Dragon Titanic Galaxy
        add(r, 63767246L,
                on("titanic_negate", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return up(ctx.source()) && link != null && link.source().data.isSpell() && ctx.activationZone(link).isOnField();
                        })
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null || !ctx.negateEffect(link)) return;
                            CardInstance c = link.source(), self = ctx.source();
                            if (up(self) && c.zone().isOnField()) ctx.attachMaterial(c, self);
                        }),
                on("titanic_taunt", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && up(ctx.source()) && a.targetUid() != ctx.source().uid
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent())
                        .condition(ctx -> up(ctx.source()) && ctx.canRetargetAttack(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> { if (up(ctx.source()) && ctx.retargetAttack(ctx.source())) ctx.proceedToDamageCalculation(); }),
                on("titanic_rage", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && up(ctx.source()) && lostXyz(ctx, d.uid()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.monster() != null
                                && c.data.monster().isXyz()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            List<CardInstance> lost = ctx.triggerEvents().stream()
                                    .filter(e -> e instanceof DuelEvent.CardDestroyed d && lostXyz(ctx, d.uid()))
                                    .map(e -> ctx.state().card(((DuelEvent.CardDestroyed) e).uid())).toList();
                            if (lost.isEmpty()) return;
                            CardInstance pick = lost.size() == 1 ? lost.getFirst()
                                    : ctx.select("ygocraft.select.destroyed_atk", lost, 1, 1).getFirst();
                            ctx.modifyStats(t, Math.max(0, pick.data.monster().atk()), 0);
                        }));
    }

    private static List<CardInstance> abyssExtra(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(c -> c.data.isMonster()
                && Filters.isArchetype(c, "Burning Abyss") && ctx.canBeSpecialSummonedIgnoringConditions(c)).toList();
    }

    private static List<CardInstance> weaker(EffectContext ctx) {
        int def = ctx.effectiveDef(ctx.source());
        return ctx.state().player(ctx.opponent()).monsters().stream()
                .filter(c -> c.isFaceUp() && ctx.effectiveDef(c) <= def).toList();
    }

    /** « a face-up Xyz Monster(s) you control is destroyed by battle or card effect ». */
    private static boolean lostXyz(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.data.monster() != null && c.data.monster().isXyz() && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                && ctx.wasFaceUpWhenItLeftTheField(c);
    }

    // ------------------------------------------------------------------ Synchro

    private static void synchro(CardScriptRegistry r) {
        // Phantasmal Lord Ultimitl Bishbaalkin (Niveau 12 dans les données)
        add(r, 90884403L,
                on("procedure", CONTINUOUS).procedure(new EffectParts.SummonProcedure(ShviScriptsH::bishbaalkinPair,
                        false, 0, null, false, false, List.of(), false, true, false)),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, c) -> false),
                selfRule("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT),
                on("crowd", CONTINUOUS).scalingAura(Filters.self(), ctx -> 1000 * (ctx.state().player(0).monsters().size()
                        + ctx.state().player(1).monsters().size()), ctx -> 0),
                on("bishbaalkin", QUICK).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase().isMain() && tokenPairs(ctx) > 0)
                        .resolve(ctx -> {
                            int pairs = tokenPairs(ctx);
                            if (pairs == 0) return;
                            for (int i = 0; i < pairs; i++) {
                                ctx.specialSummonToken(UTCHATZIMIME, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                                ctx.specialSummonToken(UTCHATZIMIME, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE);
                            }
                            CardInstance self = ctx.source();
                            if (!up(self)) return;
                            int uid = self.uid, life = self.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (x, c) -> c.uid == uid && c.incarnation() == life);
                        }));

        // Hot Red Dragon Archfiend King Calamity
        add(r, 62242678L,
                on("calamity_lock", TRIGGER).optional()
                        .restriction(RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_THIS_EFFECT, (ctx, c) -> false)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                        .resolve(ctx -> silenceOpponent(ctx, true)),
                on("calamity_burn", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> battleVictim(ctx, e) != null)
                        .resolve(ctx -> ctx.triggerEvents().stream().map(e -> battleVictim(ctx, e)).filter(c -> c != null).findFirst()
                                .ifPresent(c -> ctx.inflictDamage(ctx.opponent(), Math.max(0, c.data.monster().atk())))),
                on("calamity_revive", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when(ShviScriptsH::destroyedByOpponent)
                        .condition(ShviScriptsH::room)
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO
                                && c.data.monster().level() <= 8 && ctx.attribute(c) == Attribute.DARK && ctx.race(c) == MonsterRace.DRAGON
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (room(ctx) && ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
    }

    private static boolean bishbaalkinPair(EffectContext ctx, List<CardInstance> mats) {
        return mats.size() == 2 && mats.stream().allMatch(c -> up(c) && ctx.level(c) >= 8)
                && ctx.level(mats.getFirst()) == ctx.level(mats.getLast())
                && mats.stream().filter(c -> c.data.monster().isTuner()).count() == 1;
    }

    private static int tokenPairs(EffectContext ctx) {
        return (int) Math.min(freeZones(ctx, ctx.controller()), freeZones(ctx, ctx.opponent()));
    }

    private static long freeZones(EffectContext ctx, int player) {
        var p = ctx.state().player(player);
        return java.util.stream.IntStream.range(0, com.ygocraft.engine.state.PlayerState.MONSTER_ZONES).filter(p::monsterZoneUsable).count();
    }

    // ------------------------------------------------------------------ monstres

    private static void monsters(CardScriptRegistry r) {
        // Dragon Knight of Creation
        CardFilter ownTurnOfFoe = (ctx, c) -> c == ctx.source() && ctx.state().turnPlayer() != ctx.controller();
        add(r, 87835759L,
                rule("creation_1", RestrictionKind.LEVEL_PLUS_ONE, ownTurnOfFoe),
                rule("creation_2", RestrictionKind.LEVEL_PLUS_ONE, ownTurnOfFoe),
                rule("creation_3", RestrictionKind.LEVEL_PLUS_ONE, ownTurnOfFoe),
                rule("creation_4", RestrictionKind.LEVEL_PLUS_ONE, ownTurnOfFoe),
                on("creation_send", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance v = battleVictim(ctx, e);
                            return v != null && v.zone() == ZoneType.GRAVEYARD;
                        })
                        .condition(ctx -> !bigDragons(ctx, deck(ctx)).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = bigDragons(ctx, deck(ctx));
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("creation_swap", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send", ShviScriptsH::hand, 1,
                                (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && bigDragon(ctx, c) && ctx.canBeSpecialSummoned(c))
                                .chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (!up(self)) return;
                            ctx.sendToGraveyard(self);
                            if (self.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.isStillValidTarget(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Magical King Moonstar
        add(r, 35058857L,
                selfRule("dark_synchro", RestrictionKind.SYNCHRO_MATERIAL_ONLY_FOR).restriction(RestrictionKind.SYNCHRO_MATERIAL_ONLY_FOR,
                        (ctx, c) -> c.data.monster().attribute() == Attribute.DARK),
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && c.data.monster() != null && c.data.monster().isTuner())),
                on("moonstar_level", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller()
                                && (up(c) || mine(ctx, c)) && c.data.isMonster() && ctx.level(c) > 0 && ctx.level(c) != ctx.level(ctx.source())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), self = ctx.source();
                            if (!up(self) || !ctx.isStillValidTarget(t)) return;
                            ctx.setLevelThisTurn(self, ctx.level(t));
                            ctx.restrictThisTurn(RestrictionKind.NO_SPECIAL_SUMMON_EXCEPT_SYNCHRO_USING, (x, c) -> true);
                        }));

        // World Carrotweight Champion
        add(r, 44928016L, on("grave_carrot", IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost", ShviScriptsH::plants, 1,
                        (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                }));

        // Junkuriboh
        add(r, 38491199L, junk("junk_hand").fromHand(),
                junk("junk_field"));

        // Gendo the Ascetic Monk
        CardFilter defending = (ctx, c) -> c == ctx.source() && c.position().isDefense();
        add(r, 99000107L,
                rule("gendo_hush", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, (ctx, c) -> up(c) && c.position().isAttack()),
                rule("gendo_target", RestrictionKind.CANNOT_BE_TARGETED, defending),
                rule("gendo_destroy", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, defending));

        // Ryu Okami
        add(r, 63737050L, on("ryu", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && up(ctx.source())
                        && s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP)
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.opponent()).extraDeck().stream()
                            .filter(ctx::canReachGraveyard).toList();
                    if (!found.isEmpty())
                        ctx.sendToGraveyard(ctx.select(ctx.opponent(), "ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                }));
    }

    private static boolean bigDragon(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON && (ctx.level(c) == 7 || ctx.level(c) == 8);
    }

    private static List<CardInstance> bigDragons(EffectContext ctx, List<CardInstance> from) {
        return from.stream().filter(c -> bigDragon(ctx, c) && ctx.canReachGraveyard(c)).toList();
    }

    private static List<CardInstance> plants(EffectContext ctx) {
        boolean full = !room(ctx);
        List<CardInstance> all = new ArrayList<>(ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).toList());
        if (!full) all.addAll(hand(ctx));
        return all.stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT && !Filters.hasName(c, CARROT)
                && ctx.canReachGraveyard(c)).toList();
    }

    private static EffectDefinition.Builder junk(String key) {
        return on(key, QUICK).allowedInDamageStep()
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return (ctx.source().zone() == ZoneType.HAND || up(ctx.source())) && link != null
                            && link.controller() == ctx.opponent() && ctx.wouldInflictDamage(link, ctx.controller());
                })
                .cost(Cost.sending(Cost.of(ctx -> ctx.canReachGraveyard(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null || !ctx.negateActivationOnly(link)) return;
                    CardInstance c = link.source();
                    if (c.zone().isOnField() || c.zone() == ZoneType.HAND) ctx.destroy(c);
                });
    }

    // ------------------------------------------------------------------ Magies / Pièges

    private static void spellTraps(CardScriptRegistry r) {
        // Mausoleum of White
        add(r, 24382602L,
                on("activate", CARD_ACTIVATION),
                rule("mausoleum_summon", RestrictionKind.EXTRA_NORMAL_SUMMON, (ctx, c) -> c.data.isMonster() && ctx.level(c) == 1
                        && c.data.monster().isTuner() && ctx.attribute(c) == Attribute.LIGHT),
                on("mausoleum_boost", IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && !normals(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            List<CardInstance> found = normals(ctx);
                            if (found.isEmpty()) return;
                            CardInstance sent = ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
                            int level = ctx.level(sent);
                            boolean fromDeck = sent.zone() == ZoneType.DECK;
                            ctx.sendToGraveyard(sent);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                            if (sent.zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t) && up(t))
                                ctx.modifyStatsUntil(t, 100 * level, 100 * level, Until.END_OF_TURN);
                        }),
                on("grave_mausoleum", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !burstStreams(ctx).isEmpty())
                        .cost(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())))
                        .resolve(ctx -> {
                            List<CardInstance> found = burstStreams(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(found.getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Graceful Tear
        add(r, 9032529L, on("activate", CARD_ACTIVATION).recoversLp(DamageThreat.CONTROLLER)
                .condition(ctx -> hand(ctx).stream().anyMatch(c -> c != ctx.source()))
                .resolve(ctx -> {
                    if (hand(ctx).isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.give_card", hand(ctx), 1, 1).getFirst();
                    ctx.giveToHandOf(c, ctx.opponent());
                    if (c.zone() == ZoneType.HAND && c.controller() == ctx.opponent()) ctx.gainLifePoints(ctx.controller(), 2000);
                }));

        // The True Name (nom déclaré à l'activation, comme EDOPro)
        add(r, 39913299L, on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !deck(ctx).isEmpty() && !ctx.allCardNames().isEmpty())
                .cost(MfcScripts.declareName(Cost.NONE))
                .resolve(ctx -> {
                    List<CardData> all = ctx.allCardNames();
                    if (all.isEmpty() || deck(ctx).isEmpty()) return;
                    String name = all.get(ctx.costValue()).name();
                    CardInstance top = ctx.excavate(ctx.controller(), 1).getFirst();
                    if (!top.data.name().equals(name)) { ctx.sendToGraveyard(top); return; }
                    ctx.returnToHand(top);
                    if (top.zone() != ZoneType.HAND) return;
                    List<CardInstance> gods = deck(ctx).stream().filter(c -> c.data.isMonster() && ctx.attribute(c) == Attribute.DIVINE).toList();
                    if (gods.isEmpty()) return;
                    List<CardInstance> pick = ctx.select("ygocraft.select.true_name_god", gods, 0, 1);
                    if (pick.isEmpty()) return;
                    CardInstance god = pick.getFirst();
                    if (room(ctx) && ctx.canBeSpecialSummoned(god) && ctx.chooseOption(ctx.controller(), "ygocraft.select.true_name_how",
                            List.of("ygocraft.option.add_to_hand", "ygocraft.option.special_summon")) == 1)
                        ctx.specialSummon(god, ctx.controller(), ctx.choosePosition(god));
                    else ctx.returnToHand(god);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // King's Consonance
        add(r, 24590232L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.attacker() != null && ctx.attackTarget() == null && ctx.attacker().controller() == ctx.opponent())
                .resolve(ctx -> {
                    if (!ctx.negateAttack() || !ctx.canBanishFromGraveyard()) return;
                    List<CardInstance> found = consonant(ctx);
                    if (found.isEmpty()) return;
                    List<CardInstance> pick = ctx.select("ygocraft.select.synchro_monster", found, 0, 1);
                    if (pick.isEmpty()) return;
                    CardInstance synchro = pick.getFirst();
                    BattlePosition pos = ctx.choosePosition(synchro);
                    int level = synchro.data.monster().level();
                    List<CardInstance> pool = nonTuners(ctx);
                    List<CardInstance> tuners = tuners(ctx).stream().filter(t -> reaches(ctx, pool, level - ctx.level(t))).toList();
                    CardInstance tuner = ctx.select("ygocraft.select.banish_graveyard", tuners, 1, 1).getFirst();
                    List<CardInstance> chosen = new ArrayList<>(List.of(tuner)), left = new ArrayList<>(pool);
                    for (int missing = level - ctx.level(tuner); missing > 0; ) {
                        int need = missing;
                        List<CardInstance> fits = left.stream().filter(c -> ctx.level(c) == need
                                || reaches(ctx, left.stream().filter(o -> o != c).toList(), need - ctx.level(c))).toList();
                        CardInstance c = ctx.select("ygocraft.select.banish_graveyard", fits, 1, 1).getFirst();
                        missing -= ctx.level(c);
                        chosen.add(c);
                        left.remove(c);
                    }
                    chosen.forEach(ctx::banish);
                    if (chosen.stream().noneMatch(c -> c.zone() == ZoneType.GRAVEYARD)) ctx.specialSummonTreatedAsSynchro(synchro, pos);
                }));

        // Dark Advance
        add(r, 97001138L, on("activate", CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> ctx.state().phase().isMain() || ctx.state().phase() == com.ygocraft.engine.phase.Phase.BATTLE)
                .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && advancer(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.returnToHand(t);
                    if (t.zone() != ZoneType.HAND) return;
                    ctx.andThen(next -> {
                        if (next.tributeSummonableNow().stream().anyMatch(ShviScriptsH::advancer)
                                && next.chooseOption(next.controller(), "ygocraft.select.tribute_summon_now",
                                List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0)
                            next.tributeSummonInAttackNow(ShviScriptsH::advancer);
                    });
                }));
    }

    private static boolean advancer(CardInstance c) {
        return c.data.isMonster() && c.data.monster().atk() >= 2400 && c.data.monster().def() == 1000;
    }

    private static List<CardInstance> normals(EffectContext ctx) {
        return Stream.concat(hand(ctx).stream(), deck(ctx).stream())
                .filter(c -> c.data.isNormalMonster() && ctx.canReachGraveyard(c)).toList();
    }

    private static List<CardInstance> burstStreams(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> Filters.hasName(c, "Burst Stream of Destruction")).toList();
    }

    private static List<CardInstance> tuners(EffectContext ctx) {
        return grave(ctx).stream().filter(c -> c.data.isMonster() && c.data.monster().isTuner()).toList();
    }

    private static List<CardInstance> nonTuners(EffectContext ctx) {
        return grave(ctx).stream().filter(c -> c.data.isMonster() && !c.data.monster().isTuner() && ctx.level(c) > 0).toList();
    }

    /** Un choix non vide parmi {@code pool} totalise-t-il exactement {@code total} Niveaux ? */
    private static boolean reaches(EffectContext ctx, List<CardInstance> pool, int total) {
        if (total <= 0) return false;
        boolean[] sum = new boolean[total + 1];
        sum[0] = true;
        for (CardInstance c : pool)
            for (int s = total, l = ctx.level(c); s >= l; s--) sum[s] |= sum[s - l];
        return sum[total];
    }

    /** Synchros que King's Consonance peut Invoquer maintenant (au moins 1 Syntoniseur et 1 non-Syntoniseur, comme EDOPro). */
    private static List<CardInstance> consonant(EffectContext ctx) {
        List<CardInstance> pool = nonTuners(ctx);
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(s -> s.data.isMonster() && s.data.monster().frame() == MonsterFrame.SYNCHRO
                && s.data.monster().level() <= 8 && room(ctx) && ctx.canBeSpecialSummonedFromExtra(s)
                && tuners(ctx).stream().anyMatch(t -> reaches(ctx, pool, s.data.monster().level() - ctx.level(t)))).toList();
    }
}
