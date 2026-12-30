package com.ygocraft.cards.drlg;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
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
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.*;

/** Dragons of Legend, lot F. */
final class DrlgScriptsF {
    private DrlgScriptsF() {}

    static final CardData STEAM_TOKEN = CardData.monster(9047461L, "Steam Token", new MonsterData(
            MonsterFrame.NORMAL, Set.of(), Attribute.WIND, MonsterRace.AQUA, 1, 100, 100), "");
    static final CardData CREST_TOKEN = CardData.monster(9925983L, "Blackwing - Black Crest Token", new MonsterData(
            MonsterFrame.NORMAL, Set.of(), Attribute.DARK, MonsterRace.WINGED_BEAST, 2, 0, 800), "");

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean blackwing(CardInstance c) { return Filters.isArchetype(c, "Blackwing"); }

    private static List<CardInstance> mine(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static int free(EffectContext ctx) { return 5 - mine(ctx).size(); }

    static void register(CardScriptRegistry r) {
        blackwings(r);
        others(r);
    }

    private static void blackwings(CardScriptRegistry r) {
        // Blackwing - Oroshi the Squall
        add(r, 73652465L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> !ctx.usedOncePerDuel(
                        "procedure:" + ctx.source().data.id() + ":" + ctx.state().turnNumber()) && mine(ctx).stream()
                        .anyMatch(c -> c.isFaceUp() && blackwing(c) && !Filters.hasName(c, "Blackwing - Oroshi the Squall"))),
                on("once", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_ONCE_PER_TURN, Filters.self()),
                on("grave_squall", TRIGGER).optional()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO
                                    || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source());
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.MONSTER_ZONE) return;
                            ctx.changePosition(t, t.position() == BattlePosition.FACE_UP_ATTACK
                                    ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }));

        // Blackwing - Steam the Cloak
        add(r, 9047460L,
                on("leave", TRIGGER).specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField() && m.to() != ZoneType.DECK && m.to() != ZoneType.OVERLAY
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> { if (free(ctx) > 0) ctx.specialSummonToken(STEAM_TOKEN, ctx.controller(),
                                ctx.choosePosition(ctx.source())); }),
                on("grave_steam", IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.usedOncePerDuel("steam_the_cloak")
                                && !mine(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.tribute",
                                ctx -> mine(ctx).stream().filter(ctx::canBeTributed).toList(), 1,
                                (ctx, chosen) -> {
                                    ctx.markUsedOncePerDuel("steam_the_cloak");
                                    chosen.forEach(ctx::tribute);
                                }))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.GRAVEYARD || free(ctx) <= 0 || !ctx.canBeSpecialSummoned(me)) return;
                            if (ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me)))
                                ctx.requireOtherSynchroMaterials(ctx.state().card(me.uid), "Blackwing");
                        }));

        // Blackwing - Hurricane the Tornado
        add(r, 36442179L, on("storm", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), me = ctx.source();
                    if (!up(me) || !ctx.isStillValidTarget(t) || !up(t)) return;
                    ctx.modifyStatsUntil(me, ctx.effectiveAtk(t) - ctx.effectiveAtk(me), 0, EffectContext.Until.END_OF_TURN);
                }));

        // Black Sonic
        add(r, 72930878L, on("activate", CARD_ACTIVATION).fromHand().threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER)
                .condition(ctx -> {
                    CardInstance a = ctx.attacker(), d = ctx.attackTarget();
                    if (!com.ygocraft.cards.mrd.MrdScripts.opponentJustAttacked(ctx) || a == null || d == null
                            || d.controller() != ctx.controller() || !up(d) || !blackwing(d)) return false;
                    if (ctx.source().zone() == ZoneType.HAND
                            && !(mine(ctx).size() == 3 && mine(ctx).stream().allMatch(c -> c.isFaceUp() && blackwing(c)))) return false;
                    return !sonicVictims(ctx).isEmpty();
                })
                .resolve(ctx -> sonicVictims(ctx).forEach(ctx::banish)));

        // Black Wing Revenge
        add(r, 9925982L, on("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                .condition(ctx -> free(ctx) >= 2 && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d
                        && d.byBattle() && fallenWingedBeast(ctx, d.uid())))
                .resolve(ctx -> {
                    if (free(ctx) < 2) return;
                    ctx.specialSummonToken(CREST_TOKEN, ctx.controller(), ctx.choosePosition(ctx.source()));
                    ctx.specialSummonToken(CREST_TOKEN, ctx.controller(), ctx.choosePosition(ctx.source()));
                }));
    }

    private static List<CardInstance> sonicVictims(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream()
                .filter(c -> c.position() == BattlePosition.FACE_UP_ATTACK).toList();
    }

    private static boolean fallenWingedBeast(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                && ctx.raceWhenItLeftTheField(c) == MonsterRace.WINGED_BEAST;
    }

    private static void others(CardScriptRegistry r) {
        // Amulet Dragon (matériels et « The Eye of Timaeus » : MaterialRules / DrlgScriptsG)
        CardFilter spellInGrave = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isSpell();
        add(r, 75380687L,
                on("only", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),   // « Must be Fusion Summoned »
                on("amulet", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .target(new Targeting(1, 99, spellInGrave))
                        .resolve(ctx -> {
                            int banished = 0;
                            for (CardInstance t : List.copyOf(ctx.targets())) {
                                if (!ctx.isStillValidTarget(t)) continue;
                                ctx.banish(t);
                                if (t.zone() == ZoneType.BANISHED) banished++;
                            }
                            if (banished > 0 && up(ctx.source())) ctx.modifyStats(ctx.source(), banished * 100, 0);
                        }),
                on("legacy", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                        .condition(ctx -> free(ctx) > 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.SPELLCASTER && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && free(ctx) > 0 && ctx.race(t) == MonsterRace.SPELLCASTER)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Construction Train Signal Red
        add(r, 34475451L, on("signal", TRIGGER).optional().fromHand().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a) || ctx.source().zone() != ZoneType.HAND) return false;
                    CardInstance attacker = ctx.state().card(a.attackerUid());
                    return attacker != null && attacker.controller() == ctx.opponent();
                })
                .condition(ctx -> free(ctx) > 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() != ZoneType.HAND || free(ctx) <= 0 || !ctx.canBeSpecialSummoned(me)) return;
                    if (!ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me))) return;
                    if (ctx.attacker() == null || !ctx.canRetargetAttack(me)) return;
                    ctx.surviveThisBattle(me);
                    ctx.retargetAttack(me);
                    ctx.proceedToDamageCalculation();
                }));

        // Kuribandit
        add(r, 16404809L,
                on("mark", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().usesNormalSummon()
                            && s.type() != SummonType.SET) ctx.setCardCounter(ctx.source(), "bandit_turn", ctx.state().turnNumber());
                }),
                on("bandit", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.timing() == null)
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), "bandit_turn") == ctx.state().turnNumber()
                                && ctx.state().player(ctx.controller()).deck().size() >= 5)
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            if (ctx.state().player(ctx.controller()).deck().size() < 5) return;
                            List<CardInstance> top = ctx.excavate(ctx.controller(), 5);
                            ctx.andThen(c2 -> {
                                List<CardInstance> found = top.stream().filter(c -> !c.data.isMonster()).toList();
                                List<CardInstance> pick = found.isEmpty() ? List.of()
                                        : c2.select("ygocraft.select.add_to_hand", found, 0, 1);
                                pick.forEach(c2::returnToHand);
                                top.stream().filter(c -> !pick.contains(c)).forEach(c2::sendToGraveyard);
                            });
                        }));

        // Gate Blocker
        add(r, 8102334L,
                on("no_field", CONTINUOUS).restriction(RestrictionKind.NEGATE_FIELD_EFFECTS_OF, (ctx, c) -> c.data.isSpell()
                        && c.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD && c.zone().isOnField()
                        && c.controller() == ctx.opponent()),
                on("no_counters", CONTINUOUS).restriction(RestrictionKind.OPPONENT_CANNOT_PLACE_COUNTERS, CardFilter.ANY),
                on("guard", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT,
                        (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()));

        // Relay Soul
        add(r, 42776960L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> free(ctx) > 0 && !relayTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    if (free(ctx) <= 0 || relayTargets(ctx).isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", relayTargets(ctx), 1, 1).getFirst();
                    BattlePosition position = ctx.choosePosition(m);
                    if (!ctx.specialSummon(m, ctx.controller(), position)) return;
                    CardInstance in = ctx.state().card(m.uid);
                    if (in == null || in.zone() != ZoneType.MONSTER_ZONE) return;
                    int uid = in.uid, life = in.incarnation(), me = ctx.controller(), foe = ctx.opponent();
                    // « while it is face-up on your side » : protection liée à cette carte, à ce joueur et à cet exemplaire
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CONTROLLER_TAKES_NO_DAMAGE_FROM, (c2, src) -> {
                        CardInstance now = c2.state().card(uid);
                        return up(now) && now.incarnation() == life && now.controller() == me;
                    }, Integer.MAX_VALUE);
                    ctx.watchEvents(Integer.MAX_VALUE, (c2, e) -> {
                        CardInstance now = c2.state().card(uid);
                        if (e instanceof DuelEvent.CardMoved mv && mv.uid() == uid && mv.from() == ZoneType.MONSTER_ZONE
                                && mv.to() != ZoneType.MONSTER_ZONE) {
                            if (mv.to() != ZoneType.OVERLAY) c2.decideDuel(foe, "special_win");
                            return true;
                        }
                        // retournée face verso : l'effet est perdu (EDOPro : RESET_TURN_SET)
                        return now != null && now.zone() == ZoneType.MONSTER_ZONE && !now.isFaceUp();
                    });
                }));
    }

    private static List<CardInstance> relayTargets(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c)).toList();
    }
}
