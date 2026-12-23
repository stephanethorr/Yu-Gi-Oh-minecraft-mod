package com.ygocraft.cards.rds;

import com.ygocraft.cards.ioc.IocScriptsB;
import com.ygocraft.cards.sod.SodScriptsA;
import com.ygocraft.cards.sod.SodScriptsA.LvTiming;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.rds.RdsScripts.add;
import static com.ygocraft.cards.sod.SodScriptsA.faceUp;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** RDS, lot E : combat (annulation de Magie sans destruction, attaque rendue directe, Invocation sans Sacrifice…). */
public final class RdsScriptsE {
    private RdsScriptsE() {}

    private static boolean onFieldFaceUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean endPhase(DuelEvent e) { return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END; }

    /** Ce monstre combat (attaquant ou attaqué) ; renvoie son adversaire de combat, ou null. */
    private static CardInstance foe(EffectContext ctx) {
        if (ctx.attacker() == ctx.source()) return ctx.attackTarget();
        return ctx.attackTarget() == ctx.source() ? ctx.attacker() : null;
    }

    /** Piège Continu lié à 1 monstre (modèle : Nightmare Wheel) : uid + incarnation retenus sur la carte source. */
    public static void bind(EffectContext ctx, CardInstance t) {
        ctx.setCardCounter(ctx.source(), "bound", t.uid);
        ctx.setCardCounter(ctx.source(), "bound_inc", t.incarnation() + 1);
    }

    public static boolean bound(EffectContext ctx, CardInstance c) {
        return onFieldFaceUp(ctx.source()) && c.zone() == ZoneType.MONSTER_ZONE && c.uid == ctx.cardCounter(ctx.source(), "bound")
                && c.incarnation() + 1 == ctx.cardCounter(ctx.source(), "bound_inc");
    }

    static void register(CardScriptRegistry r) {
        // Silent Swordsman LV3 — Negate your opponent's Spell effects that target this card. During your Standby Phase: You can
        // send this face-up card to the Graveyard; Special Summon 1 "Silent Swordsman LV5" from your hand or Deck. You cannot
        // activate this effect the turn this card is Summoned or flipped face-up.
        add(r, new SimpleScript(1995985L, List.of(
                EffectDefinition.builder("spells", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_TARGETING_SPELLS_KEEP,
                        (ctx, c) -> c == ctx.source() && ctx.resolvingLink() != null && ctx.resolvingLink().controller() == ctx.opponent()).build(),
                SodScriptsA.lvUp("lv", "Silent Swordsman LV5", LvTiming.OWN_STANDBY, false,
                        ctx -> !ctx.summonedThisTurn(ctx.source()) && ctx.source().turnPlaced() != ctx.state().turnNumber(), (ctx, m) -> {}))));

        // Rare Metalmorph — Activate this card by targeting 1 Machine-Type monster on the field; it gains 500 ATK. Once, negate a
        // Spell effect that targets that monster. When that monster leaves the field, destroy this card.
        add(r, new SimpleScript(12503902L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .target(Targeting.exactly(1, (ctx, c) -> faceUp(c) && ctx.race(c) == MonsterRace.MACHINE))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && onFieldFaceUp(ctx.source())) bind(ctx, ctx.target(0)); }).build(),
                EffectDefinition.builder("power", EffectType.CONTINUOUS).scalingAura(RdsScriptsE::bound, ctx -> 500, ctx -> 0).build(),
                EffectDefinition.builder("shield", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_TARGETING_SPELLS_KEEP,
                        (ctx, c) -> bound(ctx, c) && ctx.cardCounter(ctx.source(), "spell_negated") == 0).build(),
                EffectDefinition.builder("broken", EffectType.TRIGGER)
                        .when((ctx, e) -> onFieldFaceUp(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE
                                && m.uid() != 0 && m.uid() == ctx.cardCounter(ctx.source(), "bound"))
                        .resolve(ctx -> { if (onFieldFaceUp(ctx.source())) ctx.destroy(ctx.source()); }).build())));

        // Mystic Swordsman LV6 — Cannot be Normal Summoned (but can be Normal Set). At the start of the Damage Step, if this card
        // attacked a face-down Defense Position monster: Destroy that monster, and if you do, you can place it on top of your
        // opponent's Deck instead of sending it to the Graveyard.
        add(r, new SimpleScript(60482781L, List.of(
                EffectDefinition.builder("no_summon", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_NORMAL_SUMMON,
                        (ctx, c) -> c == ctx.source() && c.zone() == ZoneType.HAND).build(),
                EffectDefinition.builder("cut", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && ctx.attacker() == ctx.source()
                                && ctx.attackTarget() != null && ctx.attackTarget().position() == BattlePosition.FACE_DOWN_DEFENSE)
                        .resolve(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            if (t == null || t.zone() != ZoneType.MONSTER_ZONE || t.position() != BattlePosition.FACE_DOWN_DEFENSE) return;
                            boolean top = ctx.chooseOption(ctx.controller(), "ygocraft.select.deck_top_instead",
                                    List.of("ygocraft.option.deck_top", "ygocraft.option.no")) == 0;
                            if (top) ctx.destroyToDeckTop(t); else ctx.destroy(t);
                        }).build())));

        // Sasuke Samurai #4 — If this card battles a monster, toss a coin and call heads or tails before damage calculation. If
        // you call it right, destroy the opponent's monster with this effect.
        add(r, SimpleScript.of(64538655L, EffectDefinition.builder("coin", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION && foe(ctx) != null)
                .resolve(ctx -> {
                    CardInstance foe = foe(ctx);
                    if (foe == null || ctx.source().zone() != ZoneType.MONSTER_ZONE) return;
                    if (ctx.callCoin() && foe.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(foe);
                }).build()));

        // Harpie Lady 3 — (This card's name is always treated as "Harpie Lady".) An opponent's monster that battles this card
        // cannot declare an attack during your opponent's next 2 turns.
        add(r, IocScriptsB.afterBattle(54415063L, "hl3", (ctx, foe) -> foe.controller() == ctx.opponent(), (ctx, foe) -> {
            int uid = foe.uid, inc = foe.incarnation(), turn = ctx.state().turnNumber();
            // 2 prochains tours adverses : T+1 et T+3 (combat à mon tour), T+2 et T+4 (combat au tour adverse)
            int last = turn + (ctx.state().turnPlayer() == ctx.controller() ? 3 : 4);
            ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.uid == uid && c.incarnation() == inc, last);
        }));

        // B.E.S. Big Core — If this card is Normal Summoned: Place 3 counters on it. Cannot be destroyed by battle. At the end of
        // the Damage Step, if this card battled: Remove 1 counter from this card. If you cannot, destroy it.
        add(r, new SimpleScript(14148099L, List.of(
                EffectDefinition.builder("counters", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.setCardCounter(ctx.source(), "core", 3); }).build(),
                EffectDefinition.builder("battle", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()).build(),
                // le combat est fini quand les déclencheurs d'après-calcul sont relevés : il est retenu à la déclaration d'attaque
                EffectDefinition.builder("fight", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a) ctx.setCardCounter(ctx.source(), "fight",
                            a.attackerUid() == ctx.source().uid || a.targetUid() == ctx.source().uid ? 1 : 0);
                }).build(),
                EffectDefinition.builder("wear", EffectType.TRIGGER).allowedInDamageStep().canMissTiming().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && faceUp(ctx.source()) && ctx.cardCounter(ctx.source(), "fight") == 1)
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), "fight", 0);
                            if (!faceUp(ctx.source())) return;
                            int n = ctx.cardCounter(ctx.source(), "core");
                            if (n > 0) ctx.setCardCounter(ctx.source(), "core", n - 1); else ctx.destroy(ctx.source());
                        }).build())));

        // Fox Fire — During the End Phase, if this card was destroyed by battle and sent to the Graveyard this turn and was face-up
        // at the start of the Damage Step: Special Summon this card from the Graveyard. This face-up card cannot be Tributed for a
        // Tribute Summon.
        add(r, new SimpleScript(88753985L, List.of(
                EffectDefinition.builder("track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance me = ctx.source();
                    if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && faceUp(me)
                            && (ctx.attacker() == me || ctx.attackTarget() == me)) ctx.setCardCounter(me, "fox", ctx.state().turnNumber());
                    // shortcut: reste non Sacrifiable s'il est remis face verso sans changer de zone (cas rare)
                    if ((e instanceof DuelEvent.Summoned s && s.uid() == me.uid || e instanceof DuelEvent.PositionChanged pc && pc.uid() == me.uid)
                            && faceUp(me)) ctx.forbidTribute(me, true);
                }).build(),
                EffectDefinition.builder("revive", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> endPhase(e) && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.previousCardCounter(ctx.source(), "fox") == ctx.state().turnNumber()
                                && ctx.myMonstersDestroyedByBattleThisTurn().contains(ctx.source()))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }).build())));

        // Gaia Soul the Combustible Collective — Once per turn: You can Tribute up to 2 Pyro-Type monsters; this card gains 1000
        // ATK for each. If this card attacks a Defense Position monster, inflict piercing battle damage to your opponent. During
        // the End Phase: Destroy this card.
        add(r, new SimpleScript(51355346L, List.of(
                EffectDefinition.builder("burn", EffectType.IGNITION).oncePerTurn().condition(ctx -> faceUp(ctx.source()))
                        .cost(EffectParts.Cost.chooseUpTo("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                        .filter(c -> c != ctx.source() && c.isFaceUp() && ctx.race(c) == MonsterRace.PYRO).toList(), 2,
                                (ctx, chosen) -> { ctx.setCostValue(chosen.size()); chosen.forEach(ctx::tribute); }))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.modifyStats(ctx.source(), 1000 * ctx.costValue(), 0); }).build(),
                EffectDefinition.builder("pierce", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING, Filters.self()).build(),
                EffectDefinition.builder("end", EffectType.TRIGGER).threatensMonsters()
                        .when((ctx, e) -> endPhase(e) && faceUp(ctx.source()))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.destroy(ctx.source()); }).build())));

        // Raging Flame Sprite — This card can attack your opponent directly. If this card inflicts battle damage to your opponent
        // by a direct attack: This card gains 1000 ATK.
        add(r, new SimpleScript(90810762L, List.of(
                EffectDefinition.builder("direct", EffectType.CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build(),
                EffectDefinition.builder("grow", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent()
                                && b.victimUid() == -1 && faceUp(ctx.source()))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.modifyStats(ctx.source(), 1000, 0); }).build())));

        // Covering Fire — During the Damage Step, while an opponent's monster is attacking a monster you control: Target 1 other
        // face-up monster you control; your attacked monster gains ATK equal to that target's ATK during the Damage Step only.
        add(r, SimpleScript.of(74458486L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> {
                    DamageStepTiming t = ctx.state().damageTiming();
                    CardInstance a = ctx.attacker(), d = ctx.attackTarget();
                    return t != null && t.ordinal() <= DamageStepTiming.CALCULATION.ordinal() && a != null && a.controller() == ctx.opponent()
                            && d != null && faceUp(d) && d.controller() == ctx.controller();
                })
                .target(Targeting.exactly(1, (ctx, c) -> faceUp(c) && c.controller() == ctx.controller() && c != ctx.attackTarget()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), d = ctx.attackTarget();
                    if (!ctx.isStillValidTarget(t) || d == null || !faceUp(d) || d.controller() != ctx.controller()) return;
                    ctx.modifyStatsUntil(d, Math.max(0, ctx.effectiveAtk(t)), 0, EffectContext.Until.END_OF_DAMAGE_STEP);
                }).build()));

        // Astral Barrier — If your opponent's monster attacks a monster you control: You can make the attack a direct attack instead.
        add(r, new SimpleScript(37053871L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("barrier", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> onFieldFaceUp(ctx.source()) && e instanceof DuelEvent.AttackDeclared && ctx.attacker() != null
                                && ctx.attacker().controller() == ctx.opponent() && ctx.attackTarget() != null
                                && ctx.attackTarget().controller() == ctx.controller())
                        .resolve(ctx -> { if (onFieldFaceUp(ctx.source())) ctx.makeAttackDirect(); }).build())));

        // Tragedy — When a face-up Attack Position monster(s) your opponent controls is changed to face-up Defense Position:
        // Destroy all Defense Position monsters your opponent controls.
        add(r, SimpleScript.of(35686188L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.PositionChanged p
                        && p.from() == BattlePosition.FACE_UP_ATTACK && p.position() == BattlePosition.FACE_UP_DEFENSE
                        && ctx.state().card(p.uid()) != null && ctx.state().card(p.uid()).controller() == ctx.opponent()) && !defenders(ctx).isEmpty())
                .resolve(ctx -> ctx.destroyAll(defenders(ctx))).build()));

        // Flint — The equipped monster loses 300 ATK and cannot change its battle position or declare an attack. If this card is
        // destroyed because the equipped monster is destroyed: Target 1 monster on the field; equip this card to that monster.
        add(r, new SimpleScript(75560629L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                EffectDefinition.builder("track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {   // retient le monstre équipé
                    if (e instanceof DuelEvent.Equipped q && q.equipUid() == ctx.source().uid) ctx.setCardCounter(ctx.source(), "flint", q.monsterUid() + 1);
                    if (e instanceof DuelEvent.EquipMoved m && m.equipUid() == ctx.source().uid) ctx.setCardCounter(ctx.source(), "flint", m.toUid() + 1);
                }).build(),
                EffectDefinition.builder("weaken", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> flinted(ctx, c), ctx -> -300, ctx -> 0).build(),
                EffectDefinition.builder("no_attack", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_ATTACK, RdsScriptsE::flinted).build(),
                EffectDefinition.builder("no_position", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_CHANGE_POSITION, RdsScriptsE::flinted).build(),
                EffectDefinition.builder("again", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.recentEvents().stream().anyMatch(ev -> ev instanceof DuelEvent.CardDestroyed md
                                        && md.uid() == ctx.previousCardCounter(ctx.source(), "flint") - 1))
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.equipWithoutActivating(ctx.source(), t);
                        }).build())));

        // Fusilier Dragon, the Dual-Mode Beast — You can Normal Summon/Set this card without Tributing, but its original ATK and DEF
        // become halved. (EDOPro : SET_BASE_ATTACK 1400 / SET_BASE_DEFENSE 1000 posés par la procédure, aussi à l'Invocation Flip
        // d'une Pose sans Sacrifice ; RESET_DISABLE : ses effets annulés ENSUITE, il retrouve 2800/2000 pour de bon)
        add(r, new SimpleScript(51632798L, List.of(
                EffectDefinition.builder("no_tribute", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_SUMMON_WITHOUT_TRIBUTES, (ctx, c) -> false).build(),
                originalStatsSetBySummon("halved", ctx -> ctx.cardCounter(ctx.source(), DuelEngine.NO_TRIBUTE_KEY) > 0,
                        ctx -> ctx.source().data.monster().atk() / 2, ctx -> ctx.source().data.monster().def() / 2))));
    }

    /**
     * ATK/DEF d'origine fixées sans chaîne quand la carte est Invoquée ou retournée face recto et que {@code applies}
     * ({@code def} null = DEF imprimée). RESET_DISABLE d'EDOPro : effets annulés ENSUITE, elle retrouve ses stats imprimées pour de bon.
     */
    public static EffectDefinition originalStatsSetBySummon(String key, java.util.function.Predicate<EffectContext> applies,
                                                            java.util.function.ToIntFunction<EffectContext> atk,
                                                            java.util.function.ToIntFunction<EffectContext> def) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
            CardInstance me = ctx.source();
            boolean summoned = e instanceof DuelEvent.Summoned s && s.uid() == me.uid;
            boolean flipped = e instanceof DuelEvent.PositionChanged p && p.uid() == me.uid && p.from() != null && !p.from().isFaceUp();
            boolean negated = ctx.effectsNegated(me);
            int set = ctx.cardCounter(me, STATS_SET);           // 1 : posées, non annulé ; 2 : posées pendant une annulation
            if ((summoned || flipped) && applies.test(ctx)) {
                ctx.setOriginalAtk(me, atk.applyAsInt(ctx), null);
                if (def != null) ctx.setOriginalDef(me, def.applyAsInt(ctx));
                ctx.setCardCounter(me, STATS_SET, negated ? 2 : 1);
            } else if (set == 2 && !negated) ctx.setCardCounter(me, STATS_SET, 1);
            else if (set == 1 && negated) {                     // annulé après coup : retour aux stats imprimées
                ctx.setOriginalAtk(me, me.data.monster().atk(), null);
                if (def != null) ctx.setOriginalDef(me, me.data.monster().def());
                ctx.setCardCounter(me, STATS_SET, 0);
            }
        })).build();
    }

    private static final String STATS_SET = "original_stats_set";

    private static List<CardInstance> defenders(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(m -> m.position().isDefense()).toList();
    }

    /** Monstre subissant « Flint » : Flint Lock n'est pas affecté par la sienne. */
    private static boolean flinted(com.ygocraft.engine.effect.EffectContext ctx, com.ygocraft.engine.state.CardInstance c) {
        return c == ctx.equippedMonster(ctx.source()) && !Filters.hasName(c, "Flint Lock");
    }
}
