package com.ygocraft.cards.wira;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.EventListener;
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
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import java.util.List;

/** Wing Raiders, lot E : The Phantom Knights et Raidraptor. */
final class WiraScriptsE {
    private WiraScriptsE() {}

    private static final String PK = "Phantom Knights", TPK = "The Phantom Knights", RAPTOR = "Raidraptor", RUM = "Rank-Up-Magic";

    static void register(CardScriptRegistry r) {
        phantomKnights(r);
        phantomSpells(r);
        raidraptors(r);
        rankUps(r);
    }

    // ------------------------------------------------------------------ The Phantom Knights

    private static void phantomKnights(CardScriptRegistry r) {
        // The Phantom Knights of Ancient Cloak
        add(r, 90432163L,
                on("cloak_shift", IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.source().position().isAttack())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && ctx.hasAttribute(c, Attribute.DARK)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (!up(self) || !self.position().isAttack()) return;
                            ctx.changePosition(self, BattlePosition.FACE_UP_DEFENSE);
                            if (self.position().isAttack() || !ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.modifyStatsUntil(t, 800, 800, ctx.state().turnPlayer() == ctx.controller()
                                    ? EffectContext.Until.END_OF_NEXT_TURN : EffectContext.Until.END_OF_TURN);
                        }),
                graveSearch("grave_pk_cloak", c -> Filters.isArchetype(c, TPK) && !Filters.hasName(c, "The Phantom Knights of Ancient Cloak")));

        // The Phantom Knights of Silent Boots
        add(r, 36426778L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> !ctx.usedOncePerDuel("procedure:36426778:" + ctx.state().turnNumber())
                        && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && c.data.isMonster() && Filters.isArchetype(c, TPK))),
                rule("once", RestrictionKind.PROCEDURE_ONCE_PER_TURN, Filters.self()),
                graveSearch("grave_pk_boots", c -> Filters.isArchetype(c, PK) && (c.data.isSpell() || c.data.isTrap())));

        // The Phantom Knights of Ragged Gloves
        add(r, 63821877L,
                on("xyz_gain_ragged", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ
                                && up(ctx.source()) && ctx.hasAttribute(ctx.source(), Attribute.DARK)
                                && !ctx.usedOncePerDuel(raggedKey(ctx)))
                        .resolve(ctx -> {
                            if (ctx.usedOncePerDuel(raggedKey(ctx)) || !up(ctx.source())) return;
                            ctx.markUsedOncePerDuel(raggedKey(ctx));
                            ctx.modifyStats(ctx.source(), 1000, 0);
                        }),
                on("grave_pk_gloves", IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !deck(ctx, c -> Filters.isArchetype(c, PK)).isEmpty())
                        .cost(banishSelf())
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, c -> Filters.isArchetype(c, PK));
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // The Phantom Knights of Cloven Helm
        add(r, 99315585L,
                on("helm_boost", TRIGGER).hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.GRAVEYARD && up(ctx.source())
                                && ctx.state().card(m.uid()) != null && ctx.state().card(m.uid()).zone() == ZoneType.GRAVEYARD
                                && ctx.state().card(m.uid()).owner == ctx.controller()
                                && Filters.isArchetype(ctx.state().card(m.uid()), PK))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 500, 0); }),
                on("grave_pk_helm", IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(banishSelf())
                        .resolve(ctx -> ctx.atNextEndPhase(c2 -> c2.applyOutsideChain(c3 -> {
                            List<CardInstance> found = me(c3).graveyard().stream().filter(c -> Filters.isArchetype(c, PK) && c3.addable(c)).toList();
                            if (found.isEmpty()) return;
                            CardInstance picked = c3.select("ygocraft.select.return_to_hand", found, 1, 1).getFirst();
                            c3.returnToHand(picked);
                            c3.reveal(picked);
                        }))));

        // The Phantom Knights of Fragile Armor
        add(r, 36704180L,
                on("armor_drop", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().fromHand().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && e instanceof DuelEvent.CardDestroyed d && lostKnight(ctx, d.uid()))
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }),
                on("grave_pk_armor", IGNITION).hardOncePerTurn().drawsCards()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !me(ctx).deck().isEmpty())
                        .cost(Cost.sending(Cost.banishing(Cost.choose("ygocraft.select.hand_to_send",
                                ctx -> ctx.canBanishFromGraveyard() ? me(ctx).hand().stream().filter(c -> Filters.isArchetype(c, PK)).toList() : List.of(),
                                1, (ctx, one) -> {
                                    ctx.banish(ctx.source());
                                    one.forEach(ctx::sendToGraveyard);
                                }))))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // The Phantom Knights of Break Sword
        add(r, 62709239L,
                on("pk_break", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.oneEach((ctx, c) -> c.zone().isOnField() && c.controller() == ctx.controller(),
                                (ctx, c) -> c.zone().isOnField() && c.controller() != ctx.controller()))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())),
                on("pk_break_revive", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.zoneWhenItLeftTheField(ctx.source()) == ZoneType.MONSTER_ZONE
                                && ctx.previousCardCounter(ctx.source(), EffectContext.XYZ_SUMMONED) == 1)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !pairs(ctx).isEmpty() && freeZones(ctx) >= 2)
                        .target(new Targeting(2, 2, (ctx, c) -> pairs(ctx).contains(c),
                                (ctx, s) -> s.size() == 2 && ctx.level(s.get(0)) == ctx.level(s.get(1))))
                        .resolve(ctx -> {
                            List<CardInstance> found = ctx.targets().stream()
                                    .filter(t -> ctx.isStillValidTarget(t) && ctx.canBeSpecialSummoned(t)).toList();
                            if (found.size() <= freeZones(ctx)) for (CardInstance t : found) {
                                if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) ctx.lowerLevelOnField(ctx.state().card(t.uid), -1);
                            }
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (c2, c) -> !c2.hasAttribute(c, Attribute.DARK));
                        }));
    }

    private static String raggedKey(EffectContext ctx) { return "ragged:" + ctx.state().turnNumber(); }

    private static boolean lostKnight(EffectContext ctx, int uid) {
        CardInstance c = ctx.departed(uid);
        return c != null && c != ctx.source() && c.data.isMonster() && Filters.isArchetype(c, TPK)
                && ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE && ctx.wasFaceUpWhenItLeftTheField(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    private static List<CardInstance> graveKnights(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && !c.data.monster().isXyz()
                && Filters.isArchetype(c, TPK) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** « The Phantom Knights » du Cimetière dont un autre a le même Niveau. */
    private static List<CardInstance> pairs(EffectContext ctx) {
        List<CardInstance> all = graveKnights(ctx);
        return all.stream().filter(c -> all.stream().anyMatch(o -> o != c && ctx.level(o) == ctx.level(c) && ctx.canBeTargeted(o))).toList();
    }

    private static int freeZones(EffectContext ctx) {
        int n = 0;
        for (int i = 0; i < 5; i++) if (me(ctx).monsterZone(i) == null) n++;
        return n;
    }

    // ------------------------------------------------------------------ Magies / Pièges Phantom Knights

    private static void phantomSpells(CardScriptRegistry r) {
        // Phantom Knights' Spear
        add(r, 98153934L,
                on("activate", CARD_ACTIVATION),
                on("spear_burn", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance self = ctx.source();
                    if (e instanceof DuelEvent.ChainLinkAdded a) {
                        boolean aimed = a.player() != ctx.controller() && ctx.state().chain().links().stream()
                                .anyMatch(l -> l.number() == a.number() && l.targetUids().stream().map(u -> ctx.state().card(u))
                                        .anyMatch(t -> t != null && up(t) && t.controller() == ctx.controller() && Filters.isArchetype(t, TPK)));
                        ctx.setCardCounter(self, "spear_" + a.number(), aimed && self.zone() == ZoneType.SPELL_TRAP_ZONE && self.isFaceUp() ? 1 : 0);
                    } else if (e instanceof DuelEvent.ChainLinkResolved res && ctx.cardCounter(self, "spear_" + res.number()) == 1) {
                        ctx.setCardCounter(self, "spear_" + res.number(), 0);
                        if (!res.fizzled() && self.zone() == ZoneType.SPELL_TRAP_ZONE && self.isFaceUp()) ctx.inflictDamage(ctx.opponent(), 500);
                    }
                }),
                rule("spear_guard", RestrictionKind.BANISH_FROM_GRAVE_TO_GUARD_VS_OPPONENT, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE
                        && c.isFaceUp() && c.controller() == ctx.controller() && ctx.hasAttribute(c, Attribute.DARK)));

        // Phantom Knights' Fog Blade
        add(r, 25542642L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                                                .target(Targeting.exactly(1, (ctx, c) -> up(c) && ctx.isEffectMonster(c)))
                        .resolve(ctx -> link(ctx)),
                rule("fog_negate", RestrictionKind.NEGATES_EFFECTS, WiraScriptsE::linked),
                rule("fog_bind", RestrictionKind.CANNOT_ATTACK, WiraScriptsE::linked),
                rule("fog_shield", RestrictionKind.CANNOT_BE_ATTACK_TARGET, WiraScriptsE::linked),
                breaks("fog_broken"),
                reborn("grave_pk_fog"));

        // Phantom Knights' Sword
        add(r, 61936647L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(EffectContext::damageNotYetCalculated)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                        .resolve(ctx -> link(ctx)),
                on("sword_atk", CONTINUOUS).scalingAura(WiraScriptsE::linked, ctx -> 800, ctx -> 0),
                rule("sword_instead", RestrictionKind.OPTIONAL_LINKED_DESTROYED_INSTEAD, WiraScriptsE::linked),
                breaks("sword_broken"),
                reborn("grave_pk_sword"));

        // Phantom Knights' Wing
        add(r, 98431356L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(EffectContext::damageNotYetCalculated)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.modifyStats(t, 500, 0);
                            ctx.addTurnShield(t);
                        }),
                reborn("grave_pk_wing"));
    }

    private static void link(EffectContext ctx) {
        CardInstance t = ctx.target(0), self = ctx.source();
        if (!ctx.isStillValidTarget(t) || !up(t) || self.zone() != ZoneType.SPELL_TRAP_ZONE || !self.isFaceUp()) return;
        ctx.setCardCounter(self, "link_uid", t.uid + 1);
        ctx.setCardCounter(self, "link_inc", t.incarnation() + 1);
    }

    private static boolean linked(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.uid + 1 == ctx.cardCounter(ctx.source(), "link_uid")
                && c.incarnation() + 1 == ctx.cardCounter(ctx.source(), "link_inc");
    }

    /** « When it leaves the field, destroy this card. » */
    private static EffectDefinition.Builder breaks(String key) {
        return on(key, TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && e instanceof DuelEvent.CardMoved m
                        && m.from() == ZoneType.MONSTER_ZONE && m.to() != ZoneType.MONSTER_ZONE
                        && ctx.cardCounter(ctx.source(), "link_uid") == m.uid() + 1)
                .resolve(ctx -> { if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) ctx.destroy(ctx.source()); });
    }

    /** « Banish this card from your GY, then target 1 "The Phantom Knights" monster in your GY; Special Summon it… » */
    private static EffectDefinition.Builder reborn(String key) {
        return on(key, QUICK).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                .cost(banishSelf())
                .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && Filters.isArchetype(c, TPK)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx) && ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)))
                        ctx.banishWhenItLeaves(ctx.state().card(t.uid));
                });
    }

    // ------------------------------------------------------------------ Raidraptor

    private static void raidraptors(CardScriptRegistry r) {
        // Raidraptor - Necro Vulture
        add(r, 51814159L,
                on("rr_vulture", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute",
                                ctx -> me(ctx).monsters().stream().filter(c -> raptor(c) && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::tribute)))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && c.data.isSpell() && Filters.isArchetype(c, RUM) && ctx.addable(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_XYZ_SUMMON_EXCEPT_RANK_UP, (c2, c) -> false);
                        }));

        // Raidraptor - Last Strix
        add(r, 97219708L,
                on("rr_strix_hand", QUICK).fromHand().allowedInDamageStep().specialSummons().recoversLp(DamageThreat.CONTROLLER)
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND
                                && ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION
                                && (myRaptor(ctx, ctx.attacker()) || myRaptor(ctx, ctx.attackTarget()))
                                && spellTrapCount(ctx) > 0 && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.HAND || !room(ctx) || !ctx.canBeSpecialSummoned(self)
                                    || !ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                            int n = spellTrapCount(ctx);
                            if (n > 0) { ctx.then(); ctx.gainLifePoints(ctx.controller(), 100 * n); }
                        }),
                on("rr_strix_call", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && me(ctx).extraDeck().stream().anyMatch(c -> raptorXyz(c) && ctx.canBeSpecialSummonedFromExtra(c)))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.canBeTributed(ctx.source()) ? List.of(ctx.source()) : List.of(), 1,
                                (ctx, one) -> one.forEach(ctx::tribute)))
                        .resolve(ctx -> {
                            ctx.preventBattleDamageThisTurn(ctx.opponent());
                            List<CardInstance> found = me(ctx).extraDeck().stream()
                                    .filter(c -> raptorXyz(c) && ctx.canBeSpecialSummonedFromExtra(c)).toList();
                            if (found.isEmpty()) return;
                            CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (!ctx.specialSummonFromExtra(x, BattlePosition.FACE_UP_DEFENSE)) return;
                            CardInstance on = ctx.state().card(x.uid);
                            ctx.negateEffects(on);
                            int life = on.incarnation();
                            ctx.atNextEndPhase(c2 -> {
                                CardInstance now = c2.state().card(on.uid);
                                if (now != null && now.zone() == ZoneType.MONSTER_ZONE && now.incarnation() == life) c2.sendToDeckTop(now);
                            });
                        }));

        // Raidraptor - Tribute Lanius
        add(r, 83236601L,
                on("rr_trib_mill", IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.summonTypeThisTurn(ctx.source()) != null
                                && ctx.summonTypeThisTurn(ctx.source()) != SummonType.FLIP && !deck(ctx, WiraScriptsE::raptorCard).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, WiraScriptsE::raptorCard);
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                // « this card destroyed an opponent's monster by battle this turn » : noté au moment du combat (un Jeton disparaît)
                on("rr_trib_kill", CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return;
                    CardInstance v = ctx.departed(d.uid()), self = ctx.source();
                    if (v != null && ctx.controllerWhenItLeftTheField(v) != ctx.controller() && ctx.battleDestroyerOf(v) != null
                            && ctx.battleDestroyerOf(v).uid == self.uid && up(self))
                        ctx.setCardCounter(self, "rr_kill", ctx.state().turnNumber());
                })),
                on("rr_trib_search", IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN2
                                && ctx.cardCounter(ctx.source(), "rr_kill") == ctx.state().turnNumber() && !deck(ctx, WiraScriptsE::quickRum).isEmpty())
                        .resolve(ctx -> {
                            search(ctx, deck(ctx, WiraScriptsE::quickRum));
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (c2, c) -> !raptor(c));
                        }));

        // Raidraptor - Force Strix
        add(r, 73347079L,
                on("rr_force_boost", CONTINUOUS).scalingAura(Filters.self()::test, WiraScriptsE::forceBoost, WiraScriptsE::forceBoost),
                on("rr_force_search", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !deck(ctx, c -> forceFetch(ctx, c)).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> search(ctx, deck(ctx, c -> forceFetch(ctx, c)))));

        // Raidraptor - Satellite Cannon Falcon
        add(r, 23603403L,
                on("rr_cannon_wipe", TRIGGER).optional().destroysSpellTraps(ctx -> !enemySpells(ctx).isEmpty())
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ
                                && ctx.source().overlayUnits().stream().anyMatch(u -> u.data.name().contains(RAPTOR)))
                        .condition(ctx -> !enemySpells(ctx).isEmpty())
                        .restriction(RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_THIS_EFFECT, (ctx, c) -> false)
                        .resolve(ctx -> ctx.destroyAll(enemySpells(ctx))),
                on("rr_cannon_drain", QUICK).allowedInDamageStep().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.damageNotYetCalculated() && raptorsInGrave(ctx) > 0)
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() != ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.modifyStats(t, -800 * raptorsInGrave(ctx), 0);
                        }));

        // Raidraptor - Call
        add(r, 50692511L,
                on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> room(ctx))
                        .cost(Cost.of(ctx -> !ctx.specialSummonedOutsideArchetypeThisTurn(ctx.controller(), RAPTOR),
                                ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (c2, c) -> !raptor(c))))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && raptor(c)
                                && !twins(ctx, c).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || !room(ctx)) return;
                            List<CardInstance> found = twins(ctx, t);
                            if (found.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = m.zone() == ZoneType.DECK;
                            ctx.specialSummon(m, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static boolean raptor(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, RAPTOR); }

    private static boolean raptorCard(CardInstance c) { return Filters.isArchetype(c, RAPTOR); }

    private static boolean raptorXyz(CardInstance c) { return raptor(c) && c.data.monster().isXyz(); }

    private static boolean myRaptor(EffectContext ctx, CardInstance c) {
        return c != null && c.controller() == ctx.controller() && raptor(c);
    }

    private static int spellTrapCount(EffectContext ctx) {
        PlayerState ps = me(ctx);
        return ps.spellTraps().size()
                + (int) ps.graveyard().stream().filter(c -> c.data.isSpell() || c.data.isTrap()).count();
    }

    private static boolean quickRum(CardInstance c) {
        return c.data.isSpell() && Filters.isArchetype(c, RUM) && c.data.spellType() == com.ygocraft.engine.card.SpellType.QUICK_PLAY;
    }

    private static int forceBoost(EffectContext ctx) {
        return 500 * (int) me(ctx).monsters().stream().filter(c -> c != ctx.source() && c.isFaceUp()
                && ctx.race(c) == MonsterRace.WINGED_BEAST).count();
    }

    private static boolean forceFetch(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.monster().level() == 4 && c.data.monster().attribute() == Attribute.DARK
                && c.data.monster().race() == MonsterRace.WINGED_BEAST && !c.data.monster().isXyz() && ctx.addable(c);
    }

    private static List<CardInstance> enemySpells(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE
                && c.controller() != ctx.controller()).toList();
    }

    private static int raptorsInGrave(EffectContext ctx) {
        return (int) me(ctx).graveyard().stream().filter(WiraScriptsE::raptor).count();
    }

    private static List<CardInstance> twins(EffectContext ctx, CardInstance m) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream())
                .filter(c -> c.data.isMonster() && Filters.hasName(c, m.nameOverride() != null ? m.nameOverride() : m.data.name()) && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ Rank-Up-Magic

    private static void rankUps(CardScriptRegistry r) {
        // Rank-Up-Magic Doom Double Force
        add(r, 86196216L, rankUp(true));
        // Rank-Up-Magic Soul Shave Force
        add(r, 23581825L, rankUp(false));
    }

    private static EffectDefinition.Builder rankUp(boolean doom) {
        EffectDefinition.Builder b = on("activate", CARD_ACTIVATION).specialSummons();
        b.condition(ctx -> freeZones(ctx) > 0);
        if (!doom) b.cost(Cost.of(ctx -> me(ctx).lifePoints() > 1, ctx -> ctx.payLifePoints(me(ctx).lifePoints() / 2)));
        return b.target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && raptorXyz(c) && c.rank() > 0
                        && ctx.canBeSpecialSummoned(c)
                        && (!doom || ctx.wasDestroyedByBattleThisTurn(c) && ctx.sentToGraveyardThisTurn(c))
                        && me(ctx).extraDeck().stream().anyMatch(x -> above(x, c, doom) && ctx.canBeSpecialSummonedFromExtra(x))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    CardInstance base = ctx.state().card(t.uid);
                    List<CardInstance> found = me(ctx).extraDeck().stream()
                            .filter(x -> above(x, base, doom) && ctx.rankUpSummonable(x, base)).toList();
                    if (found.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.then();
                    ctx.rankUpSummon(x, base, ctx.choosePosition(x));
                });
    }

    private static boolean above(CardInstance x, CardInstance base, boolean doom) {
        return x.data.isMonster() && x.data.monster().isXyz() && x.rank() == (doom ? base.rank() * 2 : base.rank() + 2);
    }

    // ------------------------------------------------------------------ commun

    private static EffectDefinition.Builder graveSearch(String key, java.util.function.Predicate<CardInstance> wanted) {
        return on(key, IGNITION).hardOncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !deck(ctx, c -> wanted.test(c) && ctx.addable(c)).isEmpty())
                .cost(banishSelf())
                .resolve(ctx -> search(ctx, deck(ctx, c -> wanted.test(c) && ctx.addable(c))));
    }

    private static Cost banishSelf() {
        return Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                ctx -> ctx.banish(ctx.source())));
    }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return me(ctx).deck().stream().filter(f).toList();
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(c -> {
            ctx.returnToHand(c);
            ctx.reveal(c);
        });
        ctx.shuffleDeck(ctx.controller());
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean room(EffectContext ctx) { return me(ctx).roomForMonster(0); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean myGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
