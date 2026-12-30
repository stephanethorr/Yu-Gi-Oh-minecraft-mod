package com.ygocraft.cards.eoj;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Condition;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.eoj.EojScripts.add;
import static com.ygocraft.cards.eoj.EojScriptsA.*;
import static com.ygocraft.cards.sod.SodScriptsA.faceUp;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.FLIP;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** EOJ, lot B : monstres et Fusions sur des primitives existantes. */
public final class EojScriptsB {
    private EojScriptsB() {}

    // ------------------------------------------------------------------ aides

    /** « Must be Fusion Summoned and cannot be Special Summoned by other ways. » */
    private static EffectDefinition fusionOnly() { return rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false); }

    private static EffectDefinition selfRule(String key, RestrictionKind kind) { return rule(key, kind, Filters.self()); }

    private static boolean tributeSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE;
    }

    /** Déclencheur obligatoire de l'End Phase : « Send it to the Graveyard ». */
    private static EffectDefinition sentAtEndPhase(Condition applies) {
        return EffectDefinition.builder("end", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && faceUp(ctx.source())
                        && ctx.summonedThisTurn(ctx.source()) && applies.test(ctx))
                .resolve(ctx -> { if (faceUp(ctx.source())) ctx.sendToGraveyard(ctx.source()); }).build();
    }

    /** Sans chaîne : {@code action} juste après la résolution de chaque Contre-Piège activé (pas s'il est annulé). */
    public static EffectDefinition afterEachCounterTrapResolves(java.util.function.Consumer<EffectContext> action) {
        return EffectDefinition.builder("each_counter", CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.ChainLinkAdded a) {
                ctx.setCardCounter(ctx.source(), "counter_link_" + a.number(), counterTrap(ctx, a) ? 1 : 0);
            } else if (e instanceof DuelEvent.ChainLinkResolved res) {
                boolean seen = ctx.cardCounter(ctx.source(), "counter_link_" + res.number()) == 1;
                if (seen) ctx.setCardCounter(ctx.source(), "counter_link_" + res.number(), 0);
                if (seen && !res.fizzled()) action.accept(ctx);
            }
        }).build();
    }

    static boolean counterTrap(EffectContext ctx, DuelEvent.ChainLinkAdded a) {
        return ctx.isTrapCardActivation(a) && ctx.state().card(a.uid()).data.trapType() == TrapType.COUNTER;
    }

    /** Herald of … Light : envoyer cette carte et 1 autre Fée de la main au Cimetière, annuler l'activation de l'adversaire. */
    private static SimpleScript herald(long id, boolean spell) {
        return SimpleScript.of(id, EffectDefinition.builder("herald", QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> MrdScripts.cardActivationBelow(ctx, spell, !spell) && ctx.respondingTo().controller() == ctx.opponent())
                .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send", ctx -> me(ctx).hand().stream()
                        .filter(c -> c != ctx.source() && c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY).toList(), 1, (ctx, one) -> {
                            ctx.sendToGraveyard(ctx.source());
                            one.forEach(ctx::sendToGraveyard);
                        })))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build());
    }

    private static List<CardInstance> inHand(EffectContext ctx, Attribute a) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, a) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Charmeuses : Sacrifier 1 monstre de l'Attribut, Invoquer Spécialement 1 monstre de l'Attribut depuis la main, lié à cette carte. */
    private static SimpleScript charmer(long id, Attribute a) {
        return SimpleScript.of(id, EffectDefinition.builder("charm", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> !inHand(ctx, a).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(c -> c != ctx.source() && ctx.hasAttribute(c, a)).toList(), 1, (ctx, one) -> one.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    CardInstance m = summonOne(ctx, inHand(ctx, a)), self = ctx.source();
                    if (m == null || self.zone() != ZoneType.MONSTER_ZONE) return;
                    int life = self.incarnation(), linked = m.incarnation(), side = ctx.controller();
                    ctx.watchEvents(Integer.MAX_VALUE, (c2, e) -> {
                        if (m.incarnation() != linked || m.zone() != ZoneType.MONSTER_ZONE) return true;
                        if (self.incarnation() == life && self.zone() == ZoneType.MONSTER_ZONE && self.controller() == side) return false;
                        c2.destroy(m);
                        return true;
                    });
                }).build());
    }

    private static int harpies(EffectContext ctx) {
        return (int) me(ctx).monsters().stream().filter(c -> otherHarpie(c)).count();
    }

    private static boolean otherHarpie(CardInstance c) {
        return c.isFaceUp() && Filters.isArchetype(c, "Harpie") && !Filters.hasName(c, "Harpie's Pet Baby Dragon");
    }

    private static CardInstance victim(EffectContext ctx) {
        List<CardInstance> v = ctx.destroyedByBattleThisTurn(ctx.source());
        return v.isEmpty() ? null : v.getLast();
    }

    /** L'effet en cours de résolution ne cible qu'une carte. */
    private static boolean onlyOneTarget(EffectContext ctx) {
        return ctx.resolvingLink() != null && ctx.resolvingLink().targetUids().size() == 1;
    }

    private static boolean charged(EffectContext ctx, CardInstance c, String battery) {
        return c == ctx.source() && ctx.cardCounter(c, "volt_" + battery) == 1;
    }

    // ------------------------------------------------------------------ cartes

    static void register(CardScriptRegistry r) {
        // Searchlightman — FLIP: Your opponent cannot Set (or flip face-down) any cards for the rest of this turn.
        add(r, SimpleScript.of(67646312L, EffectDefinition.builder("flip", FLIP)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.OPPONENT_CANNOT_SET, (c2, c) -> false)).build()));

        // Guard Dog — FLIP: Your opponent cannot Special Summon for the rest of this turn.
        add(r, SimpleScript.of(57346400L, EffectDefinition.builder("flip", FLIP)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.OPPONENT_CANNOT_SPECIAL_SUMMON, (c2, c) -> false)).build()));

        // Whirlwind Weasel — FLIP: Your opponent cannot activate any Spell or Trap Cards for the rest of this turn.
        add(r, SimpleScript.of(93730409L, EffectDefinition.builder("flip", FLIP)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED,
                        (c2, c) -> c.controller() == c2.opponent() && !c.data.isMonster())).build()));

        // Elemental HERO Phoenix Enforcer — This card cannot be destroyed by battle.
        add(r, SimpleScript.of(41436536L, fusionOnly(), selfRule("battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE)));

        // Elemental HERO Shining Phoenix Enforcer — This card gains 300 ATK for each "Elemental HERO" card in your Graveyard. This
        // card cannot be destroyed by battle.
        add(r, SimpleScript.of(88820235L, fusionOnly(), selfRule("battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE),
                EffectDefinition.builder("shining", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 300 * (int) me(ctx).graveyard().stream().filter(c -> Filters.isArchetype(c, EHERO)).count(), ctx -> 0).build()));

        // Elemental HERO Mariner — While you have any face-down card(s) in your Spell & Trap Card Zones, this card can attack directly.
        add(r, SimpleScript.of(14225239L, fusionOnly(), rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source()
                && me(ctx).spellTraps().stream().anyMatch(s -> s.zone() == ZoneType.SPELL_TRAP_ZONE && !s.isFaceUp()))));

        // Elemental HERO Wild Wingman — You can discard 1 card to target 1 Spell/Trap Card on the field; destroy that target.
        add(r, SimpleScript.of(55615891L, fusionOnly(), EffectDefinition.builder("wingman", IGNITION).destroysTargets().destroysSpellTraps(ctx -> true)
                .cost(MfcScripts.discardOne()).target(Targeting.exactly(1, Filters.spellTrapOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Elemental HERO Necroid Shaman — When this card is Special Summoned: Target 1 monster your opponent controls; destroy that
        // target, then Special Summon 1 monster from your opponent's Graveyard to their side of the field.
        add(r, SimpleScript.of(81003500L, fusionOnly(), EffectDefinition.builder("necroid", TRIGGER).destroysTargets().specialSummons()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.controller() != ctx.opponent() || !ctx.destroy(t)) return;
                    ctx.andThen(c2 -> {
                        List<CardInstance> dead = foe(c2).graveyard().stream().filter(c -> c.data.isMonster() && c2.canBeSpecialSummoned(c)).toList();
                        if (dead.isEmpty() || foe(c2).freeMonsterZone() < 0) return;
                        CardInstance m = c2.select("ygocraft.select.special_summon", dead, 1, 1).getFirst();
                        c2.specialSummon(m, c2.opponent(), c2.choosePosition(m));
                    });
                }).build()));

        // Cyber Tutu — If the ATK of each monster your opponent controls is higher than the ATK of this card, this card can attack
        // your opponent directly. (un monstre face verso n'a pas d'ATK connue : l'attaque directe est refusée, comme EDOPro)
        add(r, SimpleScript.of(49375719L, rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source()
                && foe(ctx).monsters().stream().allMatch(m -> m.isFaceUp() && ctx.effectiveAtk(m) > ctx.effectiveAtk(c)))));

        // Cyber Gymnast — Once per turn: You can discard 1 card, then target 1 face-up Attack Position monster your opponent
        // controls; destroy that target.
        add(r, SimpleScript.of(76763417L, EffectDefinition.builder("gymnast", IGNITION).oncePerTurn().destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).cost(MfcScripts.discardOne())
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and((ctx, c) -> c.position().isAttack())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && faceUp(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Cyber Prima — If this card is Tribute Summoned: Destroy all face-up Spell Cards on the field.
        add(r, SimpleScript.of(2158562L, EffectDefinition.builder("prima", TRIGGER).destroysSpellTraps(ctx -> true)
                .when(EojScriptsB::tributeSummoned)
                .resolve(ctx -> ctx.destroyAll(spellTraps(ctx).stream().filter(c -> c.isFaceUp() && ctx.isSpellCard(c)).toList())).build()));

        // Cyber Kirin — You can Tribute this card to make any effect damage you take this turn 0.
        add(r, SimpleScript.of(76986005L, EffectDefinition.builder("kirin", IGNITION).cost(Cost.tributeSelf())
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_EFFECT_DAMAGE, (c2, c) -> true)).build()));

        // Cyber Phoenix — While this card is in Attack Position, negate any Spell/Trap effects that target 1 Machine monster you
        // control (and no other cards). When this card is destroyed by battle and sent to the GY: You can draw 1 card.
        var machine = (com.ygocraft.engine.effect.EffectParts.CardFilter) (ctx, c) -> faceUp(c) && c.controller() == ctx.controller()
                && ctx.race(c) == MonsterRace.MACHINE && ctx.source().position().isAttack() && onlyOneTarget(ctx);
        add(r, SimpleScript.of(3370104L, rule("spells", RestrictionKind.NEGATE_TARGETING_SPELLS_KEEP, machine),
                rule("traps", RestrictionKind.NEGATE_TARGETING_TRAPS_KEEP, machine),
                EffectDefinition.builder("phoenix", TRIGGER).optional().canMissTiming().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        // Swift Birdman Joe — If you Tribute Summon this card by Tributing a WIND monster, return all Spell and Trap Cards on the
        // field to the owners' hands.
        add(r, SimpleScript.of(81896370L, EffectDefinition.builder("joe", TRIGGER)
                .when((ctx, e) -> tributeSummoned(ctx, e) && ctx.tributesOf(ctx.source()).stream().anyMatch(c -> ctx.hasAttribute(c, Attribute.WIND)))
                .resolve(ctx -> spellTraps(ctx).forEach(ctx::returnToHand)).build()));

        // Harpie's Pet Baby Dragon — Effects based on the number of "Harpie" monsters you control, except "Harpie's Pet Baby
        // Dragon". ● 1+: Your opponent cannot target your other "Harpie" monsters for attacks. ● 2+: Double the original ATK and
        // DEF of this card. ● 3+: Once per turn: You can target 1 card your opponent controls; destroy that target.
        add(r, SimpleScript.of(6924874L, rule("guard", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c.controller() == ctx.controller() && otherHarpie(c)),
                EffectDefinition.builder("double", CONTINUOUS).originalStats(ctx -> harpies(ctx) >= 2 ? 2400 : 1200, ctx -> harpies(ctx) >= 2 ? 1200 : 600).build(),
                EffectDefinition.builder("claw", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true).condition(ctx -> harpies(ctx) >= 3)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Batteryman D — Your opponent cannot select a Thunder-Type monster you control as an attack target (except "Batteryman D").
        add(r, SimpleScript.of(55401221L, rule("guard", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c.controller() == ctx.controller()
                && faceUp(c) && ctx.race(c) == MonsterRace.THUNDER && !Filters.hasName(c, "Batteryman D"))));

        // Super-Electromagnetic Voltech Dragon — If you Tribute Summon this card by Tributing: ● Batteryman D: Negate the effect of a
        // Spell or Trap Card that targets this 1 card. ● Batteryman C: piercing. ● Batteryman AA: This card gains 1000 ATK.
        add(r, SimpleScript.of(20529766L, EffectDefinition.builder("charge", CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                            if (!tributeSummoned(ctx, e)) return;
                            for (String b : List.of("D", "C", "AA"))
                                if (ctx.tributesOf(ctx.source()).stream().anyMatch(c -> Filters.hasName(c, "Batteryman " + b)))
                                    ctx.setCardCounter(ctx.source(), "volt_" + b, 1);
                        })).build(),
                rule("spells", RestrictionKind.NEGATE_TARGETING_SPELLS_KEEP, (ctx, c) -> charged(ctx, c, "D") && onlyOneTarget(ctx)),
                rule("traps", RestrictionKind.NEGATE_TARGETING_TRAPS_KEEP, (ctx, c) -> charged(ctx, c, "D") && onlyOneTarget(ctx)),
                rule("piercing", RestrictionKind.PIERCING, (ctx, c) -> charged(ctx, c, "C")),
                EffectDefinition.builder("volt", CONTINUOUS).scalingAura((ctx, c) -> charged(ctx, c, "AA"), ctx -> 1000, ctx -> 0).build()));

        // Majestic Mech - Senku — When this card inflicts Battle Damage to your opponent by a direct attack: Draw 1 card. During the
        // End Phase of the turn this card was Summoned: Send it to the Graveyard.
        add(r, SimpleScript.of(32918479L, EffectDefinition.builder("senku", TRIGGER).drawsCards()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent()
                        && b.amount() > 0 && b.victimUid() == -1)
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build(), sentAtEndPhase(ctx -> true)));

        // Majestic Mech - Ohka — You can Normal Summon this card without Tributing. If you do, during the End Phase: Send it to the
        // Graveyard.
        add(r, SimpleScript.of(69303178L, rule("no_tribute", RestrictionKind.MAY_SUMMON_WITHOUT_TRIBUTES, (ctx, c) -> false),
                rule("summon_only", RestrictionKind.FEWER_TRIBUTES_NOT_FOR_SET, (ctx, c) -> false),
                sentAtEndPhase(ctx -> ctx.cardCounter(ctx.source(), DuelEngine.NO_TRIBUTE_KEY) == 1)));

        // Majestic Mech - Goryu — You can Tribute Summon (but not Set) this card with 1 Tribute. If Summoned this way, during the End
        // Phase: Send it to the Graveyard. Piercing.
        add(r, SimpleScript.of(95701283L, rule("one", RestrictionKind.MAY_TRIBUTE_ONE, (ctx, c) -> false),
                rule("summon_only", RestrictionKind.FEWER_TRIBUTES_NOT_FOR_SET, (ctx, c) -> false),
                selfRule("piercing", RestrictionKind.PIERCING),
                sentAtEndPhase(ctx -> ctx.tributesForSummon(ctx.source()) == 1)));

        // Royal Knight — When this card destroys a monster by battle and sends it to the Graveyard, gain Life Points equal to the DEF
        // of the destroyed monster.
        add(r, SimpleScript.of(68280530L, EffectDefinition.builder("royal", TRIGGER).recoversLp(DamageThreat.CONTROLLER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                        && victim(ctx) != null && victim(ctx).uid == d.uid())
                .resolve(ctx -> { if (victim(ctx) != null) ctx.gainLifePoints(ctx.controller(), Math.max(0, ctx.originalDef(victim(ctx)))); }).build()));

        // Herald of Green Light / Herald of Purple Light — When your opponent activates a Spell / Trap Card (Quick Effect): You can
        // send this card and 1 other Fairy monster from your hand to the GY; negate the activation, and if you do, destroy it.
        add(r, herald(21074344L, true));
        add(r, herald(94689635L, false));

        // Bountiful Artemis — Each time a Counter Trap Card is activated, immediately after it resolves, draw 1 card.
        add(r, SimpleScript.of(32296881L, afterEachCounterTrapResolves(ctx -> ctx.draw(ctx.controller(), 1))));

        // Avalanching Aussa / Raging Eria / Blazing Hiita / Storming Wynn — Once per turn, you can Tribute 1 [Attribute] monster
        // (except this card) to Special Summon 1 [Attribute] monster from your hand. That monster is destroyed if this card is
        // removed from your side of the field.
        add(r, charmer(29139104L, Attribute.EARTH));
        add(r, charmer(56524813L, Attribute.WATER));
        add(r, charmer(92518817L, Attribute.FIRE));
        add(r, charmer(29013526L, Attribute.WIND));
    }
}
