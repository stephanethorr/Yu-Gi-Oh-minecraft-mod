package com.ygocraft.cards.special;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.rds.RdsScriptsE;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Premières cartes avec Synchros : Starter Deck: Yu-Gi-Oh! 5D's (5DS1, 2008). DTP1 n'a que des réimpressions. */
final class SpecialScriptsSynchro {
    private SpecialScriptsSynchro() {}

    private static final String NORMAL_SUMMONED = "normal_summoned_turn";

    private static boolean faceUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean summoned(EffectContext ctx, DuelEvent e, boolean synchro) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (synchro ? s.type() == SummonType.SYNCHRO : s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean isSynchro(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO; }

    static void register(CardScriptRegistry r) {
        // Junk Synchron — When Normal Summoned: target 1 Level 2 or lower monster in your GY; Special Summon it in Defense, effects negated.
        r.register(SimpleScript.of(63977008L, EffectDefinition.builder("revive", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> summoned(ctx, e, false))
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().hasLevel() && c.data.monster().levelAtMost(2) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                    int uid = t.uid, life = t.incarnation();
                    ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                            (c2, c) -> c.uid == uid && c.incarnation() == life, Integer.MAX_VALUE);
                }).build()));

        // Junk Warrior — If Synchro Summoned: gains the total ATK of all Level 2 or lower monsters you control.
        r.register(SimpleScript.of(60800381L, EffectDefinition.builder("junk", TRIGGER)
                .when((ctx, e) -> summoned(ctx, e, true))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (!faceUp(self)) return;
                    int sum = ctx.state().player(ctx.controller()).monsters().stream()
                            .filter(c -> c != self && c.isFaceUp() && ctx.level(c) > 0 && ctx.levelAtMost(c, 2)).mapToInt(ctx::effectiveAtk).sum();
                    ctx.modifyStats(self, sum, 0);
                }).build()));

        // Colossal Fighter — +100 ATK per Warrior in any GY. Destroyed by battle: target 1 Warrior in either GY; Special Summon it.
        r.register(new SimpleScript(23693634L, List.of(
                EffectDefinition.builder("power", CONTINUOUS).scalingAura(Filters.self(), ctx -> 100 * (int) java.util.stream.IntStream.range(0, 2)
                        .flatMap(p -> ctx.state().player(p).graveyard().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR)
                                .mapToInt(c -> 1)).sum(), ctx -> 0).build(),
                EffectDefinition.builder("return", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()
                                && ctx.race(c) == MonsterRace.WARRIOR && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.specialSummon(ctx.target(0), ctx.controller(), BattlePosition.FACE_UP_ATTACK); })
                        .build())));

        // Frequency Magician — Normal Summoned: 1 Spell Counter (max. 1). Remove it: 1 face-up monster you control gains 500 ATK.
        r.register(new SimpleScript(62154416L, List.of(
                EffectDefinition.builder("charge", TRIGGER).when((ctx, e) -> summoned(ctx, e, false))
                        .resolve(ctx -> { if (faceUp(ctx.source())) MfcScripts.placeSpellCounter(ctx, ctx.source()); }).build(),
                EffectDefinition.builder("boost", IGNITION)
                        .cost(Cost.of(ctx -> MfcScripts.spellCounters(ctx, ctx.source()) > 0, ctx -> MfcScripts.removeSpellCounters(ctx, ctx.source(), 1)))
                        .resolve(ctx -> {
                            List<CardInstance> mine = ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).toList();
                            if (!mine.isEmpty()) ctx.select("ygocraft.select.monster", mine, 1, 1)
                                    .forEach(c -> ctx.modifyStatsUntil(c, 500, 0, EffectContext.Until.END_OF_TURN));
                        }).build())));

        // Magna Drago — If it inflicts battle damage to your opponent: gains 200 ATK.
        r.register(SimpleScript.of(36750412L, EffectDefinition.builder("grow", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent()
                        && faceUp(ctx.source()))
                .resolve(ctx -> { if (faceUp(ctx.source())) ctx.modifyStats(ctx.source(), 200, 0); }).build()));

        // Sonic Chick — Cannot be destroyed by battle with a monster that has 1900 or more ATK.
        r.register(SimpleScript.of(36472900L, EffectDefinition.builder("dodge", CONTINUOUS)
                .restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                    CardInstance a = ctx.attacker(), t = ctx.attackTarget(), foe = c == a ? t : c == t ? a : null;
                    return c == ctx.source() && foe != null && ctx.effectiveAtk(foe) >= 1900;
                }).build()));

        // Speed Warrior — Once per Battle Phase, if Normal Summoned this turn: ATK becomes double its original ATK until the end of the BP.
        r.register(new SimpleScript(9365703L, List.of(
                EffectDefinition.builder("summon_turn", CONTINUOUS).onEvent((ctx, e) -> {
                    if (summoned(ctx, e, false)) ctx.setCardCounter(ctx.source(), NORMAL_SUMMONED, ctx.state().turnNumber());
                }).build(),
                EffectDefinition.builder("rush", QUICK).oncePerTurn()
                        .condition(ctx -> ctx.state().phase() == Phase.BATTLE && ctx.state().turnPlayer() == ctx.controller()
                                && faceUp(ctx.source()) && ctx.cardCounter(ctx.source(), NORMAL_SUMMONED) == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (faceUp(self)) ctx.modifyStatsUntil(self, 2 * ctx.originalAtk(self) - ctx.effectiveAtk(self), 0,
                                    EffectContext.Until.END_OF_BATTLE_PHASE);
                        }).build())));

        // Synchro Boost — Equip: +500 ATK, Level +1.
        r.register(new SimpleScript(98143165L, List.of(MrdScripts.equipActivation(Filters.faceUpMonster(), 500, 0),
                EffectDefinition.builder("level", CONTINUOUS)
                        .restriction(RestrictionKind.LEVEL_PLUS_ONE, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build())));

        // Synchro Blast Wave — If you control a Synchro Monster: target 1 monster your opponent controls; destroy it.
        r.register(SimpleScript.of(35537860L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && isSynchro(c)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); })
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).build()));

        // Synchronized Realm — Each time you Synchro Summon a Synchro Monster: 500 damage to your opponent.
        r.register(new SimpleScript(61032879L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("burn", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.Summoned s && s.type() == SummonType.SYNCHRO
                                && s.player() == ctx.controller())
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.inflictDamage(ctx.opponent(), 500); }).build())));

        // Miniaturize — target 1 face-up monster with more than 1000 original ATK and a Level: Level -1, ATK -1000. Destroyed with it.
        r.register(new SimpleScript(34815282L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                                && c.data.monster().hasLevel() && ctx.originalAtk(c) > 1000))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && faceUp(ctx.source())) RdsScriptsE.bind(ctx, ctx.target(0)); })
                        .build(),
                EffectDefinition.builder("shrink", CONTINUOUS).scalingAura(RdsScriptsE::bound, ctx -> -1000, ctx -> 0).build(),
                EffectDefinition.builder("level", CONTINUOUS).restriction(RestrictionKind.LEVEL_MINUS_ONE, RdsScriptsE::bound).build(),
                EffectDefinition.builder("broken", TRIGGER)
                        .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE
                                && m.uid() == ctx.cardCounter(ctx.source(), "bound"))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.destroy(ctx.source()); }).build())));

        // Scrap-Iron Scarecrow — opponent's attack: target the attacker; negate the attack, then Set this card again.
        r.register(SimpleScript.of(98427577L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(MrdScripts::opponentJustAttacked)
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && ctx.negateAttack()) ctx.setAgain(ctx.source()); }).build()));
    }
}
