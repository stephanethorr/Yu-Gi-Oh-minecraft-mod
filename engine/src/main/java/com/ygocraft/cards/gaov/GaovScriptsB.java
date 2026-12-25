package com.ygocraft.cards.gaov;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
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
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Galactic Overlord, lot B. */
final class GaovScriptsB {
    private GaovScriptsB() {}

    private static final String NO_ATTACK = "tardy";

    static void register(CardScriptRegistry r) {
        // Lightray Daedalus
        add(r, 38737148L,
                on("procedure", CONTINUOUS).cannotNormalSummon().handSpecialSummon(ctx -> me(ctx).graveyard().stream()
                        .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)).count() >= 4),
                on("only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                on("lightray", IGNITION).oncePerTurn().threatensMonsters()
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(3, (ctx, c) -> c.zone().isOnField())
                                .withSetRule((ctx, s) -> s.size() == 3 && s.stream().anyMatch(c -> c.zone() == ZoneType.FIELD_ZONE)))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Butterflyoke
        add(r, 75987257L,
                on("activate", CARD_ACTIVATION)
                        .condition(MrdScripts::opponentJustAttacked)
                        .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker() && c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.position().isAttack()) return;
                            ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                            if (t.position().isDefense() && ctx.source().zone().isOnField()) ctx.equip(ctx.source(), t, 0, 0);
                        }),
                on("steer", QUICK).oncePerTurn()
                        .condition(ctx -> ctx.equippedMonster(ctx.source()) != null
                                && (ctx.state().phase().isMain() || ctx.state().phase() == Phase.BATTLE))
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m != null) ctx.changePosition(m, m.position().isAttack()
                                    ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }));

        // Lady of D.
        add(r, 67511500L,
                on("veil", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> c.controller() == ctx.controller()
                        && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.race(c) == MonsterRace.DRAGON),
                on("instead", CONTINUOUS).restriction(RestrictionKind.MAY_SEND_INSTEAD,
                        (ctx, c) -> c.data.isMonster() && c.data.monster().race() == MonsterRace.DRAGON));

        // Commander of Swords
        add(r, 12197543L, on("activate", CARD_ACTIVATION)
                .makesDiscard().destroysSpellTraps(ctx -> true)
                .condition(ctx -> drawn(ctx) != null)
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(drawn(ctx).uid)))
                .resolve(ctx -> {
                    CardInstance card = ctx.state().card(ctx.costValue());
                    if (card == null || card.zone() != ZoneType.HAND) return;
                    ctx.reveal(card);
                    if (!card.data.isSpell() && !card.data.isTrap()) return;
                    ctx.andThen(next -> {                    // choix après la révélation
                        List<CardInstance> theirs = next.state().player(next.opponent()).spellTraps();
                        int pick = theirs.isEmpty() ? 0 : next.chooseOption(next.controller(), "ygocraft.select.effect",
                                List.of("ygocraft.option.discard_drawn", "ygocraft.option.destroy_spell_trap"));
                        if (pick == 0) next.discard(card);
                        else next.destroy(next.select("ygocraft.select.destroy", theirs, 1, 1).getFirst());
                    });
                }));

        // Berserk Scales
        add(r, 52497105L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(EffectContext::damageNotYetCalculated)
                .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.controller() && up(c) && !attackingDirectly(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int incarnation = t.incarnation();
                    ctx.modifyStats(t, 1000, 0);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (c2, c) -> c == t && c.incarnation() == incarnation);
                    ctx.atEndPhase(later -> {
                        if (up(t) && t.incarnation() == incarnation) later.modifyStats(t, -2000, 0);
                    });
                }));

        // Lightray Grepher
        add(r, 27407330L,
                on("procedure", CONTINUOUS).discardingProcedure((ctx, c) -> light(ctx, c) && c != ctx.source()
                        && c.data.monster().hasLevel() && c.data.monster().level() >= 5),
                on("light_grepher", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.canBanish() && me(ctx).deck().stream().anyMatch(c -> light(ctx, c)))
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream().filter(c -> light(ctx, c)).toList(), 1,
                                (ctx, l) -> ctx.discard(l.getFirst())))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(c -> light(ctx, c)).toList();
                            if (found.isEmpty()) return;
                            ctx.banish(ctx.select("ygocraft.select.banish", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Xyz Unit
        r.register(SimpleScript.of(13032689L,
                MrdScripts.equipActivation((ctx, c) -> faceUpXyz(c), 0, 0),
                LobScripts.equipOnlyTo((ctx, c) -> faceUpXyz(c)),
                on("rank", CONTINUOUS).scalingAura((ctx, c) -> Integer.valueOf(c.uid).equals(ctx.source().equippedToUid()),
                        ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m == null ? 0 : m.data.monster().rank() * 200;
                        }, ctx -> 0).build()));

        // Nimble Manta
        add(r, 46384403L, on("school", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid && s.from().isOnField()
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !mantas(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = mantas(ctx);
                    int max = Math.min(found.size(), ctx.freeMonsterZoneCodes().size());
                    if (max == 0) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", found, 1, max);
                    List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Tardy Orc
        add(r, 64892035L,
                on("mark", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                            && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        ctx.setCardCounter(ctx.source(), NO_ATTACK, ctx.state().turnNumber());
                }),
                on("late", CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, NO_ATTACK) == ctx.state().turnNumber()));
    }

    // ------------------------------------------------------------------ aides

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean light(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT); }

    private static boolean faceUpXyz(CardInstance c) { return up(c) && c.data.monster().frame() == MonsterFrame.XYZ; }

    private static boolean attackingDirectly(EffectContext ctx, CardInstance c) { return ctx.attacker() == c && ctx.attackTarget() == null; }

    private static List<CardInstance> mantas(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Nimble Manta") && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** La carte que l'adversaire vient de piocher de sa pioche normale, encore dans sa main (null sinon). */
    private static CardInstance drawn(EffectContext ctx) {
        if (ctx.state().phase() != Phase.DRAW || ctx.state().turnPlayer() != ctx.opponent()) return null;
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.CardDrawn d && d.player() == ctx.opponent() && !ctx.drawnByEffect(d)) {
                CardInstance c = ctx.state().card(d.uid());
                if (c != null && c.zone() == ZoneType.HAND) return c;
            }
        return null;
    }
}
