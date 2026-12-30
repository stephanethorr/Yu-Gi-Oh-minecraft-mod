package com.ygocraft.cards.rgbt;

import com.ygocraft.cards.rds.RdsScriptsB;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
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
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Raging Battle, lot H : Magies et Pièges génériques. */
final class RgbtScriptsH {
    private RgbtScriptsH() {}

    private static final String CORE = "Iron Core of Koa'ki Meiru";

    static void register(CardScriptRegistry r) {
        // One for One — Send 1 monster from your hand to the GY; Special Summon 1 Level 1 monster from your hand or Deck.
        r.register(SimpleScript.of(2295440L, activation().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send", ctx -> me(ctx).hand().stream()
                        .filter(c -> c.data.isMonster() && levelOnes(ctx).stream().anyMatch(o -> o != c)).toList(), 1,
                        (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                .resolve(ctx -> {
                    if (me(ctx).freeMonsterZone() < 0) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", levelOnes(ctx), 1, 1);
                    if (chosen.isEmpty()) return;
                    CardInstance c = chosen.getFirst();
                    boolean fromDeck = c.zone() == ZoneType.DECK;
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Magic Planter — Send 1 face-up Continuous Trap you control to the GY; draw 2 cards.
        r.register(SimpleScript.of(1073952L, activation().drawsCards()
                .condition(ctx -> me(ctx).deck().size() >= 2)
                .cost(Cost.sending(Cost.choose("ygocraft.select.continuous_trap_to_send", ctx -> ctx.state().allCards().stream()
                        .filter(c -> c.controller() == ctx.controller() && c.zone().isOnField() && c.isFaceUp() && c.data.isTrap()
                                && c.data.trapType() == TrapType.CONTINUOUS).toList(), 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));

        // Wonder Clover — Select 1 face-up monster you control and send 1 Level 4 Plant monster from your hand to the GY. This
        // turn it can attack twice, but other monsters you control cannot declare an attack.
        r.register(SimpleScript.of(38568567L, activation()
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send", ctx -> me(ctx).hand().stream()
                        .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT && ctx.level(c) == 4).toList(), 1,
                        (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int life = t.incarnation(), me = ctx.controller();
                    ctx.allowAttacks(t, 2);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == me && (c != t || c.incarnation() != life));
                }).build()));

        // Forbidden Chalice — Target 1 face-up monster; until the end of this turn it gains 400 ATK, but its effects are negated.
        r.register(SimpleScript.of(25789292L, activation()
                .condition(EffectContext::damageNotYetCalculated)
                .allowedInDamageStep()
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c == t && c.incarnation() == life);
                    ctx.modifyStatsUntil(t, 400, 0, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Miracle Locus — Target 1 face-up Attack Position monster you control; your opponent draws 1 card, also it gains 1000 ATK
        // and can make up to 2 attacks on monsters; if it attacks or is attacked, your opponent takes no battle damage from it.
        r.register(SimpleScript.of(97168905L, activation().drawsCards()
                .condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou()).and((ctx, c) -> c.position().isAttack())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    ctx.draw(ctx.opponent(), 1);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int life = t.incarnation();
                    ctx.modifyStatsUntil(t, 1000, 0, EffectContext.Until.END_OF_TURN);
                    ctx.allowAttacks(t, 2);
                    EffectParts.CardFilter it = (c2, c) -> c == t && c.incarnation() == life;
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, it.and((c2, c) -> c.attacksThisTurn() > 0));
                    ctx.restrictThisTurn(RestrictionKind.OPPONENT_TAKES_NO_DAMAGE_FROM, it);
                }).build()));

        // Crimson Fire — Counter : your opponent activates a Spell/Trap Card that would inflict damage to you, while you control
        // "Red Dragon Archfiend": they take twice the effect damage you would have taken, instead.
        r.register(SimpleScript.of(24566654L, activation()
                .condition(ctx -> {
                    var l = ctx.respondingTo();
                    return l != null && l.controller() == ctx.opponent() && l.effect().type() == EffectType.CARD_ACTIVATION
                            && !l.source().data.isMonster() && ctx.wouldInflictDamage(l, ctx.controller())
                            && me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && Filters.hasName(m, "Red Dragon Archfiend"));
                })
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.redirectDoubleDamage(ctx.respondingTo(), ctx.controller()); }).build()));

        // Spell of Pain — When your opponent activates a card or effect that would inflict effect damage to you: your opponent
        // takes it instead.
        r.register(SimpleScript.of(76714458L, activation()
                .condition(ctx -> {
                    var l = ctx.respondingTo();
                    return l != null && l.controller() == ctx.opponent() && ctx.wouldInflictDamage(l, ctx.controller());
                })
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.redirectDamage(ctx.respondingTo(), ctx.controller()); }).build()));

        // Tuner Capture — When your opponent Synchro Summons a monster: Special Summon 1 Tuner used for it from their GY.
        r.register(SimpleScript.of(50951359L, activation().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !capturable(ctx, opponentSynchro(ctx)).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(opponentSynchro(ctx).uid)))
                .resolve(ctx -> {
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", capturable(ctx, ctx.state().card(ctx.costValue())), 1, 1);
                    if (chosen.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    ctx.specialSummon(chosen.getFirst(), ctx.controller(), ctx.choosePosition(chosen.getFirst()));
                }).build()));

        // Overdoom Line — If a Plant monster is Special Summoned from the GY to your field: it gains 1000 ATK while this card is
        // face-up. Destroy this card during your 2nd End Phase after activation.
        r.register(SimpleScript.of(87046457L,
                activation().resolve(ctx -> {
                    boolean mine = ctx.state().turnPlayer() == ctx.controller();
                    int delay = !mine ? 3 : ctx.state().phase() == Phase.END ? 4 : 2;
                    ctx.destroyAtEndPhaseOfTurn(ctx.source(), ctx.state().turnNumber() + delay);
                }).build(),
                EffectDefinition.builder("line", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUp(ctx.source()) && revivedPlant(ctx, e) != null)
                        .resolve(ctx -> {
                            if (!faceUp(ctx.source())) return;
                            for (DuelEvent e : ctx.triggerEvents()) {
                                CardInstance p = revivedPlant(ctx, e);
                                if (p != null) ctx.boostWhileSourceFaceUp(p, 1000, 0);
                            }
                        }).build()));

        // Wicked Rebirth — Pay 800 LP, target 1 Synchro in your GY; Special Summon it in Attack Position, effects negated, it
        // cannot declare an attack this turn. Leaves the field : destroy it ; it is destroyed : destroy this card.
        r.register(SimpleScript.of(23440062L,
                activation().specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .cost(Cost.payLp(800))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !faceUp(ctx.source())
                                    || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                            ctx.negateEffects(t);
                            ctx.forbidAttackUntilTurn(t, ctx.state().turnNumber());
                            ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }).build(),
                EffectDefinition.builder("left", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField())
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.previousCardCounter(ctx.source(), "linked") - 1);
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(m);
                        }).threatensMonsters(MonsterThreat.ANY_MONSTER).build(),
                EffectDefinition.builder("monster_destroyed", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.CardDestroyed d
                                && ctx.cardCounter(ctx.source(), "linked") == d.uid() + 1)
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.destroy(ctx.source()); }).build()));

        // Trap Stun — Negate all other Trap effects on the field this turn.
        r.register(SimpleScript.of(59616123L, activation()
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c != self && c.data.isTrap());
                }).build()));

        // Reckoned Power — Reveal 1 "Iron Core of Koa'ki Meiru"; destroy all face-down Spells/Traps your opponent controls.
        r.register(SimpleScript.of(11596936L, activation().destroysSpellTraps(ctx -> true)
                .condition(ctx -> !hidden(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.reveal_iron_core", RgbtScriptsH::cores, 1, (ctx, l) -> ctx.reveal(l.getFirst())))
                .threatensTraps((ctx, p) -> p == ctx.opponent())
                .resolve(ctx -> ctx.destroyAll(hidden(ctx))).build()));

        // Automatic Laser — Your opponent Normal or Special Summons a monster with 1000 or more ATK, reveal 1 "Iron Core of
        // Koa'ki Meiru": destroy that Summoned monster(s). (Ne cible pas : marqués à l'activation.)
        r.register(SimpleScript.of(58990631L, activation()
                .condition(ctx -> !laserVictims(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.reveal_iron_core", RgbtScriptsH::cores, 1, (ctx, l) -> {
                    ctx.reveal(l.getFirst());
                    mark(ctx, laserVictims(ctx));
                }))
                .resolve(ctx -> ctx.destroyAll(marked(ctx))).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));

        // Attack of the Cornered Rat — If a Level 3 or lower Normal Monster you control battles, during the Damage Step pay LP in
        // multiples of 100 (no more than the ATK of the opponent's monster): it loses that much ATK until the End Phase.
        r.register(SimpleScript.of(84389640L, activation().build(),
                EffectDefinition.builder("rat", EffectType.QUICK).allowedInDamageStep()
                        .condition(ctx -> faceUp(ctx.source()) && !ratAmounts(ctx).isEmpty())
                        .cost(Cost.declaring(Cost.of(ctx -> !ratAmounts(ctx).isEmpty(), ctx -> ctx.payLifePoints(100 * (ctx.costValue() + 1))),
                                "ygocraft.select.rat_amount", RgbtScriptsH::ratAmounts))
                        .resolve(ctx -> {
                            CardInstance foe = ratFoe(ctx);
                            if (faceUp(ctx.source()) && foe != null)
                                ctx.modifyStatsUntil(foe, -100 * (ctx.costValue() + 1), 0, EffectContext.Until.END_OF_TURN);
                        }).build()));

        // Proof of Powerlessness — While you control a face-up Level 7+ monster: destroy all face-up Level 5 or lower monsters your
        // opponent controls. Monsters you control cannot attack this turn.
        r.register(SimpleScript.of(11373345L, activation()
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && ctx.level(m) >= 7))
                .resolve(ctx -> {
                    ctx.destroyAll(ctx.state().player(ctx.opponent()).monsters().stream()
                            .filter(m -> m.isFaceUp() && ctx.level(m) >= 1 && ctx.levelAtMost(m, 5)).toList());
                    int me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == me);
                }).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));

        // Bone Temple Block — Discard 1 card; each player Special Summons 1 Level 4 or lower monster from the other's GY; they are
        // destroyed during the End Phase of the next turn.
        r.register(SimpleScript.of(47778083L, activation().specialSummons()
                .condition(ctx -> !lowInGrave(ctx, ctx.opponent(), ctx.controller()).isEmpty()
                        && !lowInGrave(ctx, ctx.controller(), ctx.opponent()).isEmpty()
                        && me(ctx).freeMonsterZone() >= 0 && ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0)
                .cost(RdsScriptsB.DISCARD_1)
                .resolve(ctx -> {
                    int me = ctx.controller(), opp = ctx.opponent();
                    List<CardInstance> mine = me(ctx).freeMonsterZone() < 0 ? List.of()
                            : ctx.select(me, "ygocraft.select.special_summon", lowInGrave(ctx, opp, me), 1, 1);
                    List<CardInstance> theirs = ctx.state().player(opp).freeMonsterZone() < 0 ? List.of()
                            : ctx.select(opp, "ygocraft.select.special_summon", lowInGrave(ctx, me, opp), 1, 1);
                    BattlePosition p1 = mine.isEmpty() ? null : ctx.choosePosition(me, mine.getFirst());
                    BattlePosition p2 = theirs.isEmpty() ? null : ctx.choosePosition(opp, theirs.getFirst());
                    int end = ctx.state().turnNumber() + 1;
                    if (p1 != null && ctx.specialSummon(mine.getFirst(), me, p1)) ctx.destroyAtEndPhaseOfTurn(mine.getFirst(), end);
                    if (p2 != null && ctx.specialSummon(theirs.getFirst(), opp, p2)) ctx.destroyAtEndPhaseOfTurn(theirs.getFirst(), end);
                }).build()));

        // Grave of the Super Ancient Organism — All Level 6 or higher Special Summoned monsters cannot attack or activate effects.
        r.register(SimpleScript.of(83266092L, activation().build(),
                EffectDefinition.builder("no_attack", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_ATTACK, RgbtScriptsH::ancient).build(),
                EffectDefinition.builder("no_effects", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, RgbtScriptsH::ancient).build()));

        // Swallow Flip — Counter : negate the activation of an Effect Monster's effect that activates when a monster is Special
        // Summoned, and destroy it.
        r.register(SimpleScript.of(10651797L, activation()
                .condition(ctx -> {
                    var l = ctx.respondingTo();
                    return l != null && l.source().data.isMonster() && ctx.activatedOnSpecialSummon(l);
                })
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); })
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER).build()));

        // Mirror of Oaths — When your opponent Special Summons a monster(s) from their Main Deck: destroy it, and if you do, draw 1.
        r.register(SimpleScript.of(46656406L, activation().drawsCards()
                .condition(ctx -> !oathVictims(ctx).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> mark(ctx, oathVictims(ctx))))
                .resolve(ctx -> {
                    List<CardInstance> victims = marked(ctx);
                    if (victims.isEmpty()) return;
                    boolean any = false;
                    for (CardInstance v : victims) any |= ctx.destroy(v);
                    if (any) ctx.draw(ctx.controller(), 1);
                }).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));

        // Swallow's Nest — Tribute 1 face-up Winged Beast; Special Summon 1 Winged Beast with the same Level from your Deck.
        r.register(SimpleScript.of(94145683L, activation().specialSummons()
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream().filter(m -> m.isFaceUp()
                        && ctx.race(m) == MonsterRace.WINGED_BEAST && !birds(ctx, ctx.level(m)).isEmpty()).toList(), 1, (ctx, l) -> {
                    ctx.setCostValue(ctx.level(l.getFirst()));
                    ctx.tribute(l.getFirst());
                }))
                .resolve(ctx -> {
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", birds(ctx, ctx.costValue()), 1, 1);
                    if (chosen.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    ctx.specialSummon(chosen.getFirst(), ctx.controller(), ctx.choosePosition(chosen.getFirst()));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Overwhelm — Counter, while you control a Tribute Summoned face-up Level 7+ monster: negate the activation of a Trap
        // Card or Effect Monster's effect and destroy that card.
        r.register(SimpleScript.of(20140382L, activation()
                .condition(ctx -> {
                    var l = ctx.respondingTo();
                    return l != null && (l.source().data.isMonster() || l.source().data.isTrap() && l.effect().type() == EffectType.CARD_ACTIVATION)
                            && me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && ctx.level(m) >= 7 && ctx.wasTributeSummoned(m));
                })
                .threatensTraps((ctx, p) -> ctx.respondingTo() != null && ctx.respondingTo().source().data.isTrap()
                        && ctx.respondingTo().controller() == p)
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); })
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER).build()));

        // Berserking — Once per turn, your Main Phase or your opponent's Battle Phase: select 2 face-up Beast monsters ; until the
        // end of turn one loses half its ATK and the other gains the same amount.
        r.register(SimpleScript.of(56535497L, activation().build(),
                EffectDefinition.builder("berserk", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> faceUp(ctx.source()) && ctx.damageNotYetCalculated()
                                && (ctx.state().turnPlayer() == ctx.controller()
                                ? ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2
                                : ctx.state().phase() == Phase.BATTLE))
                        .target(Targeting.exactly(2, Filters.faceUpMonster().and((ctx, c) -> ctx.race(c) == MonsterRace.BEAST)))
                        .resolve(ctx -> {
                            CardInstance a = ctx.target(0), b = ctx.target(1);
                            if (!faceUp(ctx.source()) || !ctx.isStillValidTarget(a) || !ctx.isStillValidTarget(b)
                                    || !a.isFaceUp() || !b.isFaceUp()) return;
                            List<CardInstance> chosen = ctx.select("ygocraft.select.berserk_loser", List.of(a, b), 1, 1);
                            CardInstance loser = chosen.getFirst(), winner = loser == a ? b : a;
                            int half = ctx.effectiveAtk(loser) / 2;
                            ctx.modifyStatsUntil(loser, -half, 0, EffectContext.Until.END_OF_TURN);
                            ctx.modifyStatsUntil(winner, half, 0, EffectContext.Until.END_OF_TURN);
                        }).build()));
    }

    private static EffectDefinition.Builder activation() { return EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean faceUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static List<CardInstance> levelOnes(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(me(ctx).hand());
        out.addAll(me(ctx).deck());
        out.removeIf(c -> !c.data.isMonster() || ctx.level(c) != 1 || !ctx.canBeSpecialSummoned(c));
        return out;
    }

    /** Monstre adverse Invoqué par Synchronisation dans le lot d'événements courant. */
    private static CardInstance opponentSynchro(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.Summoned s && s.type() == SummonType.SYNCHRO && s.player() == ctx.opponent())
                return ctx.state().card(s.uid());
        return null;
    }

    private static List<CardInstance> capturable(EffectContext ctx, CardInstance synchro) {
        if (synchro == null) return List.of();
        return ctx.synchroMaterialsInGraveyard(synchro).stream().filter(c -> c.data.monster().has(com.ygocraft.engine.card.MonsterAbility.TUNER)
                && c.owner == ctx.opponent() && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static CardInstance revivedPlant(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s)) return null;
        CardInstance c = ctx.state().card(s.uid());
        return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                && ctx.race(c) == MonsterRace.PLANT && ctx.arrivedFrom(c) == ZoneType.GRAVEYARD ? c : null;
    }

    private static List<CardInstance> cores(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> Filters.hasName(c, CORE)).toList();
    }

    private static List<CardInstance> hidden(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).spellTraps().stream().filter(c -> !c.isFaceUp()).toList();
    }

    private static List<CardInstance> summoned(EffectContext ctx, java.util.function.BiPredicate<SummonType, CardInstance> f) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.recentEvents()) {
            if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.opponent()) continue;
            CardInstance c = ctx.state().card(s.uid());
            if (c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && f.test(s.type(), c) && !out.contains(c)) out.add(c);
        }
        return out;
    }

    private static List<CardInstance> laserVictims(EffectContext ctx) {
        return summoned(ctx, (type, c) -> type != SummonType.FLIP && ctx.effectiveAtk(c) >= 1000);
    }

    private static List<CardInstance> oathVictims(EffectContext ctx) {
        return summoned(ctx, (type, c) -> ctx.arrivedFrom(c) == ZoneType.DECK);
    }

    private static void mark(EffectContext ctx, List<CardInstance> victims) {
        victims.forEach(m -> ctx.setCardCounter(m, "marked_" + ctx.source().uid, 1));
    }

    private static List<CardInstance> marked(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(m -> ctx.cardCounter(m, "marked_" + ctx.source().uid) == 1).toList();
    }

    /** Monstre adverse qui combat un de vos Monstres Normaux de Niveau 3 ou moins, pendant le Damage Step avant le calcul. */
    private static CardInstance ratFoe(EffectContext ctx) {
        if (ctx.state().damageTiming() == null || !ctx.damageNotYetCalculated()) return null;
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : t, foe = mine == a ? t : a;
        return mine.controller() == ctx.controller() && foe.controller() != ctx.controller() && mine.isFaceUp() && foe.isFaceUp()
                && mine.isNormalMonster() && ctx.levelAtMost(mine, 3) ? foe : null;
    }

    private static List<String> ratAmounts(EffectContext ctx) {
        CardInstance foe = ratFoe(ctx);
        List<String> out = new ArrayList<>();
        if (foe == null) return out;
        for (int v = 100; v <= Math.min(ctx.effectiveAtk(foe), me(ctx).lifePoints() - 1); v += 100) out.add("number:" + v);
        return out;
    }

    private static List<CardInstance> lowInGrave(EffectContext ctx, int owner, int summoner) {
        return ctx.state().player(owner).graveyard().stream().filter(c -> c.data.isMonster() && c.data.monster().hasLevel()
                && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> birds(EffectContext ctx, int level) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.WINGED_BEAST && ctx.level(c) == level
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Niveau 6+ Invoqué Spécialement, face recto (une carte face verso n'a pas de propriété connue). */
    private static boolean ancient(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.level(c) >= 6 && ctx.wasSpecialSummoned(c);
    }
}
