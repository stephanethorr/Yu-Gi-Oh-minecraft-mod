package com.ygocraft.cards.cros;

import com.ygocraft.cards.crv.CrvScriptsC;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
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
import java.util.stream.Stream;

/** Crossed Souls, lot D. */
final class CrosScriptsD {
    private CrosScriptsD() {}

    private static final String RAPTOR = "Raidraptor", YOSENJU = "Yosenju", ABYSS = "Burning Abyss", UA = "U.A.";
    private static final String COUNTER = DuelEngine.SHOWN_COUNTER + "counter";
    private static final String GROUNDS = "Yosen Training Grounds";

    static void register(CardScriptRegistry r) {
        raidraptors(r);
        yosenju(r);
        abyss(r);
        ua(r);
        others(r);
    }

    // ------------------------------------------------------------------ Raidraptor

    private static void raidraptors(CardScriptRegistry r) {
        // Raidraptor - Sharp Lanius
        add(r, 60950180L,
                on("turn_defense", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.normalOrSpecialSummonedThisTurn(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.position() == BattlePosition.FACE_UP_ATTACK))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("lanius_call", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN2
                                && ctx.source().attacksThisTurn() > 0 && room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && raptorMonster(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (room(ctx) && ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Raidraptor - Mimicry Lanius
        add(r, 96345188L,
                on("mimic_levels", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.normalOrSpecialSummonedThisTurn(ctx.source())
                                && !levelRaptors(ctx).isEmpty())
                        .resolve(ctx -> {
                            for (CardInstance m : levelRaptors(ctx)) {
                                int uid = m.uid, life = m.incarnation();
                                ctx.restrictUntilEndOfTurn(RestrictionKind.LEVEL_PLUS_ONE,
                                        (c2, c) -> c.uid == uid && c.incarnation() == life, Integer.MAX_VALUE);
                            }
                        }),
                on("grave_mimic", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.sentToGraveyardThisTurn(ctx.source())
                                && !mimicPool(ctx).isEmpty())
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source())))
                        .resolve(ctx -> search(ctx, mimicPool(ctx))));

        // Raidraptor - Blaze Falcon
        add(r, 45533023L,
                rule("blaze_direct", RestrictionKind.CAN_ATTACK_DIRECTLY,
                        (ctx, c) -> c == ctx.source() && !c.overlayUnits().isEmpty()),
                on("blaze_strike", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysTargets()
                        .when((ctx, e) -> inflictedBySource(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }),
                on("blaze_sweep", EffectType.IGNITION).oncePerTurn().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && !specialSummonedFoes(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            List<CardInstance> foes = specialSummonedFoes(ctx);
                            if (foes.isEmpty()) return;
                            ctx.destroyAll(foes);
                            int gone = (int) foes.stream().filter(c -> c.zone() != ZoneType.MONSTER_ZONE).count();
                            if (gone > 0) ctx.inflictDamage(ctx.opponent(), gone * 500);
                        }));

        // Raidraptor - Revolution Falcon
        add(r, 81927732L,
                on("revo_all", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1 && ctx.state().turnNumber() > 1
                                && ctx.cardCounter(ctx.source(), "attack_all") != ctx.state().turnNumber())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!up(self)) return;
                            ctx.setCardCounter(self, "attack_all", ctx.state().turnNumber());
                            int uid = self.uid, life = self.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.ATTACKS_ALL_MONSTERS, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }),
                on("revo_crush", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> damageStart(e) && crushVictim(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance v = crushVictim(ctx);
                            if (v == null) return;
                            ctx.setFinalAtk(v, 0);
                            if (!v.data.monster().isLink()) ctx.setFinalDef(v, 0);
                        }),
                on("revo_break", EffectType.IGNITION).oncePerTurn().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysTargets()
                        .condition(ctx -> up(ctx.source()) && ctx.source().overlayUnits().stream()
                                .anyMatch(c -> c.data.isMonster() && c.data.monster().isXyz() && Filters.isArchetype(c, RAPTOR)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int damage = t.isFaceUp() ? ctx.effectiveAtk(t) / 2 : 0;
                            if (ctx.destroy(t) && damage > 0) ctx.inflictDamage(ctx.opponent(), damage);
                        }));

        // Rank-Up-Magic Revolution Force
        add(r, 43476205L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> revolutionTarget(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            boolean mine = ctx.state().turnPlayer() == ctx.controller();
                            if (mine != (t.controller() == ctx.controller())) return;
                            if (mine ? !Filters.isArchetype(t, RAPTOR) : !ctx.takeControl(t, null)) return;
                            List<CardInstance> found = ctx.state().player(ctx.controller()).extraDeck().stream()
                                    .filter(x -> raptorRankUp(x, t) && ctx.rankUpSummonable(x, t)).toList();
                            if (found.isEmpty()) return;
                            CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.rankUpSummon(x, t, ctx.choosePosition(x));
                        }));
    }

    private static boolean raptorMonster(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, RAPTOR); }

    private static boolean raptorRankUp(CardInstance x, CardInstance base) {
        return x.data.isMonster() && x.data.monster().isXyz() && Filters.isArchetype(x, RAPTOR) && x.rank() == base.rank() + 1;
    }

    private static boolean revolutionTarget(EffectContext ctx, CardInstance c) {
        if (!up(c) || !c.data.isMonster() || !c.data.monster().isXyz() || c.isToken()) return false;
        List<CardInstance> extra = ctx.state().player(ctx.controller()).extraDeck();
        if (ctx.state().turnPlayer() == ctx.controller())
            return c.controller() == ctx.controller() && Filters.isArchetype(c, RAPTOR)
                    && extra.stream().anyMatch(x -> raptorRankUp(x, c) && ctx.rankUpSummonable(x, c));
        return c.controller() == ctx.opponent() && c.overlayUnits().isEmpty() && room(ctx)
                && extra.stream().anyMatch(x -> raptorRankUp(x, c) && ctx.canBeSpecialSummonedFromExtra(x));
    }

    private static List<CardInstance> levelRaptors(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> up(c) && raptorMonster(c) && c.data.monster().hasLevel()).toList();
    }

    private static List<CardInstance> mimicPool(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, RAPTOR)
                && !Filters.hasName(c, "Raidraptor - Mimicry Lanius")).toList();
    }

    private static List<CardInstance> specialSummonedFoes(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(ctx::wasSpecialSummoned).toList();
    }

    /** Adversaire Invoqué Spécialement, face recto, combattu par la source. */
    private static CardInstance crushVictim(EffectContext ctx) {
        CardInstance v = foeInBattle(ctx);
        return v != null && v.isFaceUp() && ctx.wasSpecialSummoned(v) ? v : null;
    }

    private static boolean inflictedBySource(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage d && d.sourceUid() == ctx.source().uid && d.player() == ctx.opponent()
                && d.amount() > 0 && up(ctx.source());
    }

    // ------------------------------------------------------------------ Yosenju

    private static void yosenju(CardScriptRegistry r) {
        // Yosenju Kodam
        add(r, 23740893L,
                on("kodam_offer", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.tributeSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp()
                                && c.controller() == ctx.controller() && Filters.hasName(c, GROUNDS)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.setCardCounter(t, COUNTER, ctx.cardCounter(t, COUNTER) + 3);
                        }),
                on("grave_kodam", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD
                                && !ctx.usedOncePerDuel("kodam:" + ctx.controller() + ":" + ctx.state().turnNumber()))
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source())))
                        .resolve(ctx -> {
                            String key = "kodam:" + ctx.controller() + ":" + ctx.state().turnNumber();
                            if (ctx.usedOncePerDuel(key)) return;
                            ctx.markUsedOncePerDuel(key);
                            ctx.allowExtraNormalSummon(c -> Filters.isArchetype(c, YOSENJU));
                        }));

        // Yosenju Oyam
        add(r, 69838592L,
                on("oyam_guard", EffectType.TRIGGER).optional().fromHand().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() < 0
                                && ctx.source().zone() == ZoneType.HAND && ctx.state().turnPlayer() != ctx.controller())
                        .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                                ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source() && c.data.isMonster()
                                        && Filters.isArchetype(c, YOSENJU) && !Filters.hasName(c, "Yosenju Oyam")).toList(),
                                1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }),
                on("oyam_mirror", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> damageStart(e) && mirrorFoe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance v = mirrorFoe(ctx), self = ctx.source();
                            if (v == null || !up(self)) return;
                            int atk = ctx.originalAtk(v);
                            ctx.setFinalAtkThisTurn(self, atk);
                            ctx.setFinalDefThisTurn(self, atk);
                        }),
                on("oyam_scout", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !yosenjuInDeck(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, yosenjuInDeck(ctx))));

        // Yosen Whirlwind
        add(r, 79861914L,
                on("activate", EffectType.CARD_ACTIVATION).cost(Cost.payLp(800)),
                on("whirl_toss", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.MONSTER_ZONE || m.to() != ZoneType.HAND
                                    || ctx.state().damageTiming() != null || !spellUp(ctx.source())) return false;
                            CardInstance c = ctx.state().card(m.uid());
                            return c != null && Filters.isArchetype(c, YOSENJU) && ctx.wasFaceUpWhenItLeftTheField(c)
                                    && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            if (!spellUp(ctx.source())) return;
                            ctx.setCardCounter(ctx.source(), "whirled", ctx.state().turnNumber());
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.zone().isOnField()) ctx.returnToHand(t);
                        }),
                on("whirl_fade", EffectType.TRIGGER)
                        .when((ctx, e) -> endPhase(e) && ctx.state().turnPlayer() == ctx.controller() && spellUp(ctx.source())
                                && ctx.cardCounter(ctx.source(), "whirled") != ctx.state().turnNumber())
                        .resolve(ctx -> {
                            if (spellUp(ctx.source()) && ctx.cardCounter(ctx.source(), "whirled") != ctx.state().turnNumber())
                                ctx.destroy(ctx.source());
                        }));

        // Dizzying Winds of Yosen Village
        add(r, 62681049L,
                on("activate", EffectType.CARD_ACTIVATION).condition(ctx -> me(ctx).monsters().stream()
                        .anyMatch(c -> up(c) && Filters.isArchetype(c, YOSENJU) && ctx.level(c) >= 6)),
                rule("village_winds", RestrictionKind.SHUFFLED_INSTEAD_OF_HAND,
                        (ctx, c) -> spellUp(ctx.source()) && ctx.state().player(ctx.controller()).pendulumScales().stream()
                                .anyMatch(p -> Filters.isArchetype(p, YOSENJU))
                                && !(c.isFaceUp() && Filters.isArchetype(c, YOSENJU))));
    }

    private static CardInstance mirrorFoe(EffectContext ctx) {
        CardInstance self = ctx.source(), v = foeInBattle(ctx);
        if (v == null || !v.isFaceUp()) return null;
        int atk = ctx.originalAtk(v);
        return ctx.effectiveAtk(self) != atk || ctx.effectiveDef(self) != atk ? v : null;
    }

    private static List<CardInstance> yosenjuInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, YOSENJU)).toList();
    }

    // ------------------------------------------------------------------ Burning Abyss

    private static void abyss(CardScriptRegistry r) {
        // Draghig, Malebranche of the Burning Abyss
        add(r, 45593826L, abyssOnly(), abyssHandSummon("draghig#summon"),
                on("draghig#gy", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when(CrosScriptsD::sentToGy)
                        .condition(ctx -> !abyssInDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = abyssInDeck(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.card_deck_top", found, 1, 1).getFirst();
                            ctx.shuffleDeck(ctx.controller());
                            ctx.sendToDeckTop(c);
                            ctx.reveal(c);
                        }));

        // Barbar, Malebranche of the Burning Abyss
        add(r, 81992475L, abyssOnly(), abyssHandSummon("barbar#summon"),
                on("barbar#gy", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when(CrosScriptsD::sentToGy)
                        .target(new Targeting(1, 3, (ctx, c) -> myGrave(ctx, c) && Filters.isArchetype(c, ABYSS)
                                && !Filters.hasName(c, "Barbar, Malebranche of the Burning Abyss"), null))
                        .resolve(ctx -> {
                            int gone = 0;
                            for (CardInstance t : ctx.targets()) {
                                if (!ctx.isStillValidTarget(t)) continue;
                                ctx.banish(t);
                                if (t.zone() == ZoneType.BANISHED) gone++;
                            }
                            if (gone > 0) ctx.inflictDamage(ctx.opponent(), gone * 300);
                        }));

        // Dante, Pilgrim of the Burning Abyss
        add(r, 18386170L,
                rule("fusion_only", RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> false),
                rule("pilgrim_veil", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, Filters.self()),
                on("pilgrim_draw", EffectType.QUICK).oncePerTurn().drawsCards()
                        .condition(ctx -> up(ctx.source()) && !me(ctx).deck().isEmpty())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                                ctx -> me(ctx).hand().stream().filter(c -> Filters.isArchetype(c, ABYSS)).toList(), 1,
                                (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)),
                on("pilgrim_wrath", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                || e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid && s.from().isOnField()
                                && s.byPlayer() == ctx.opponent() && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !foeHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = foeHand(ctx);
                            if (!hand.isEmpty()) ctx.sendToGraveyard(hand.get(ctx.randomIndex(hand.size())));
                        }));

        // The Terminus of the Burning Abyss
        CardFilter abyssFusion = (ctx, c) -> Filters.isArchetype(c, ABYSS);
        add(r, 44771289L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> CrvScriptsC.canFuse(ctx, abyssFusion, false))
                        .resolve(ctx -> CrvScriptsC.fuse(ctx, abyssFusion, false)),
                on("grave_terminus", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.sentToGraveyardThisTurn(ctx.source()))
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && Filters.isArchetype(c, ABYSS)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t))
                                ctx.modifyStatsUntil(t, 800, 800, EffectContext.Until.END_OF_NEXT_TURN);
                        }));
    }

    /** « If you control a monster that is not a "Burning Abyss" monster, destroy this card. » */
    private static EffectDefinition.Builder abyssOnly() {
        return rule("abyss_only", RestrictionKind.DESTROYED_UNLESS,
                (ctx, self) -> me(ctx).monsters().stream().allMatch(c -> c.isFaceUp() && Filters.isArchetype(c, ABYSS)));
    }

    private static EffectDefinition.Builder abyssHandSummon(String key) {
        return on(key, EffectType.IGNITION).fromHand().hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && me(ctx).spellTraps().isEmpty()
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                });
    }

    private static List<CardInstance> abyssInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, ABYSS)).toList();
    }

    private static List<CardInstance> foeHand(EffectContext ctx) { return ctx.state().player(ctx.opponent()).hand(); }

    // ------------------------------------------------------------------ U.A.

    private static void ua(CardScriptRegistry r) {
        // U.A. Dreadnought Dunker
        add(r, 71279983L, uaProcedure("U.A. Dreadnought Dunker"), uaReturns(), uaOnce(),
                rule("dunk_pierce", RestrictionKind.PIERCING, Filters.self()),
                on("dunk_break", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysTargets().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> inflictedBySource(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.zone().isOnField()) ctx.destroy(t);
                        }));

        // U.A. Rival Rebounder
        add(r, 17264592L, uaProcedure("U.A. Rival Rebounder"), uaReturns(), uaOnce(),
                on("rebound", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE
                                || s.type().isSpecial() && ctx.state().turnPlayer() != ctx.controller()))
                        .condition(ctx -> room(ctx) && !reboundPool(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = reboundPool(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // U.A. Signing Deal
        add(r, 43658697L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> room(ctx) && !signable(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = signable(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            BattlePosition pos = ctx.choosePosition(c);
                            boolean summoned = ctx.specialSummon(c, ctx.controller(), pos);
                            ctx.shuffleDeck(ctx.controller());
                            if (!summoned) return;
                            ctx.negateEffects(c);
                            int uid = c.uid, life = c.incarnation();
                            CardFilter it = (c2, x) -> x.uid == uid && x.incarnation() == life;
                            ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_SYNCHRO_MATERIAL, it, Integer.MAX_VALUE);
                            ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_XYZ_MATERIAL, it, Integer.MAX_VALUE);
                            ctx.setLifePoints(ctx.controller(), Math.max(0, me(ctx).lifePoints() - ctx.level(c) * 300));
                        }));

        // U.A. Penalty Box
        add(r, 70043345L,
                on("activate", EffectType.CARD_ACTIVATION),
                penalty("box#set", EffectType.CARD_ACTIVATION),
                penalty("box#up", EffectType.TRIGGER).optional(),
                on("grave_box", EffectType.QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !uaSpells(ctx).isEmpty())
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source())))
                        .resolve(ctx -> search(ctx, uaSpells(ctx))));
    }

    /** « At the start of the Damage Step, if your "U.A." monster battles an opponent's monster: banish it ». */
    private static EffectDefinition.Builder penalty(String key, EffectType type) {
        EffectDefinition.Builder b = on(key, type).hardOncePerTurn().allowedInDamageStep().threatensMonsters()
                .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.START && penaltyVictim(ctx) != null
                        && (type == EffectType.CARD_ACTIVATION || spellUp(ctx.source())))
                .resolve(ctx -> {
                    CardInstance v = penaltyVictim(ctx);
                    if (v != null && spellUp(ctx.source())) ctx.banishUntilOpponentEndPhase(v, 2);
                });
        return type == EffectType.TRIGGER ? b.when((ctx, e) -> damageStart(e) && spellUp(ctx.source())) : b;
    }

    private static CardInstance penaltyVictim(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null || a.zone() != ZoneType.MONSTER_ZONE || t.zone() != ZoneType.MONSTER_ZONE) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : t, foe = mine == a ? t : a;
        return mine.controller() == ctx.controller() && foe.controller() == ctx.opponent() && mine.isFaceUp()
                && Filters.isArchetype(mine, UA) ? foe : null;
    }

    private static List<CardInstance> uaSpells(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isSpell() && Filters.isArchetype(c, UA)).toList();
    }

    private static List<CardInstance> signable(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, UA) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> reboundPool(EffectContext ctx) {
        return Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, UA) && !Filters.hasName(c, "U.A. Rival Rebounder")
                        && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static EffectDefinition.Builder uaProcedure(String name) {
        return on("procedure", EffectType.CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1
                && !ctx.usedOncePerDuel("procedure:" + ctx.source().data.id() + ":" + ctx.state().turnNumber())
                && up(mats.getFirst()) && mats.getFirst().controller() == ctx.controller()
                && Filters.isArchetype(mats.getFirst(), UA) && !Filters.hasName(mats.getFirst(), name));
    }

    private static EffectDefinition.Builder uaReturns() { return rule("returns", RestrictionKind.PROCEDURE_RETURNS_TO_HAND, Filters.self()); }

    private static EffectDefinition.Builder uaOnce() { return rule("once", RestrictionKind.PROCEDURE_ONCE_PER_TURN, Filters.self()); }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Unexpected Dai
        add(r, 911883L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> me(ctx).monsters().isEmpty() && room(ctx) && !daiPool(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = daiPool(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Flowerbot
        add(r, 45010690L,
                on("flower", EffectType.TRIGGER).allowedInDamageStep().drawsCards()
                        .when(CrosScriptsD::sentToGy)
                        .resolve(ctx -> {
                            if (me(ctx).deck().isEmpty()) { ctx.draw(ctx.controller(), 1); return; }
                            ctx.draw(ctx.controller(), 1);
                            ctx.andThen(next -> {
                                List<CardInstance> hand = me(next).hand();
                                if (!hand.isEmpty())
                                    next.sendToDeckTop(next.select("ygocraft.select.card_deck_top", hand, 1, 1).getFirst());
                            });
                        }));

        // The Melody of Awakening Dragon
        add(r, 48800175L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> !melodyPool(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.discard_cost",
                                ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).toList(), 1,
                                (ctx, l) -> ctx.discard(l.getFirst())))
                        .resolve(ctx -> {
                            List<CardInstance> found = melodyPool(ctx);
                            if (found.isEmpty()) return;
                            ctx.select("ygocraft.select.search_deck", found, 1, Math.min(2, found.size())).forEach(c -> {
                                ctx.returnToHand(c);
                                ctx.reveal(c);
                            });
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static List<CardInstance> daiPool(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.NORMAL
                && c.data.monster().level() <= 4 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> melodyPool(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON
                && c.data.monster().atk() >= 3000 && c.data.monster().def() <= 2500 && c.data.monster().def() >= 0).toList();
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean room(EffectContext ctx) { return me(ctx).roomForMonster(0); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean spellUp(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp(); }

    private static boolean myGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static boolean endPhase(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null && p.timing() == null;
    }

    private static boolean damageStart(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START;
    }

    /** Le monstre adverse que la source combat, sinon null. */
    private static CardInstance foeInBattle(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget(), self = ctx.source();
        if (a == null || t == null || !up(self) || a != self && t != self) return null;
        CardInstance v = a == self ? t : a;
        return v.zone() == ZoneType.MONSTER_ZONE && v.controller() == ctx.opponent() ? v : null;
    }

    private static boolean sentToGy(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(c -> {
            ctx.returnToHand(c);
            ctx.reveal(c);
        });
        ctx.shuffleDeck(ctx.controller());
    }
}
