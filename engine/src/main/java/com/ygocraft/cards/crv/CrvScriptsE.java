package com.ygocraft.cards.crv;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.crv.CrvScripts.add;

/** CRV, lot E : compteurs, Unions, auras, Cimetière, regarder une carte face verso. */
public final class CrvScriptsE {
    private CrvScriptsE() {}

    /** Compteur générique affiché aux joueurs (« put N counters on this card »). */
    public static final String COUNTER = "shown_counter";

    private static int counters(EffectContext ctx) { return ctx.cardCounter(ctx.source(), COUNTER); }

    private static boolean faceUpOnField(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> named(List<CardInstance> cards, String name) {
        return cards.stream().filter(c -> Filters.hasName(c, name)).toList();
    }

    /** Batteryman C : +500 par Batteryman C face recto si TOUS sont dans la position voulue (chaque exemplaire applique son aura, comme EDOPro). */
    private static int batteryBonus(EffectContext ctx, boolean attack) {
        List<CardInstance> all = ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && Filters.hasName(c, "Batteryman C")).toList();
        return !all.isEmpty() && all.stream().allMatch(c -> c.position().isAttack() == attack) ? 500 * all.size() : 0;
    }

    private static List<CardInstance> desFrogs(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>(named(me.hand(), "Des Frog"));
        out.addAll(named(me.deck(), "Des Frog"));
        return out.stream().filter(ctx::canBeSpecialSummoned).toList();
    }

    /** « attacked while face-down and destroyed by battle » : retournée par l'attaque puis détruite, dans la même Damage Step. */
    private static boolean flippedByAttackAndDestroyed(EffectContext ctx, int uid) {
        List<DuelEvent> ev = ctx.recentEvents();
        return ev.stream().anyMatch(x -> x instanceof DuelEvent.CardDestroyed d && d.uid() == uid && d.byBattle())
                && ev.stream().anyMatch(x -> x instanceof DuelEvent.PositionChanged p && p.uid() == uid && p.from() != null && !p.from().isFaceUp());
    }

    /** B.E.S. (Crystal Core, Tetran) : 3 compteurs à l'Invocation Normale, indestructible au combat, -1 par combat, puis l'effet propre {@code own}. */
    public static List<EffectDefinition> besAnd(EffectDefinition own) {
        return List.of(
                EffectDefinition.builder("core_charge", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.setCardCounter(ctx.source(), COUNTER, 3); }).build(),
                EffectDefinition.builder("core_shield", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()).build(),
                EffectDefinition.builder("core_track", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "core_fought", a.attackerUid() == ctx.source().uid || a.targetUid() == ctx.source().uid ? 1 : 0);
                })).build(),
                EffectDefinition.builder("core_drain", EffectType.TRIGGER).allowedInDamageStep()
                        .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && ctx.cardCounter(ctx.source(), "core_fought") == 1 && faceUpOnField(ctx.source()))
                        .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.setCardCounter(ctx.source(), "core_fought", 0)))
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            if (counters(ctx) > 0) ctx.setCardCounter(ctx.source(), COUNTER, counters(ctx) - 1);
                            else ctx.destroy(ctx.source());
                        }).build(),
                own);
    }

    static void register(CardScriptRegistry r) {
        // B.E.S. Crystal Core — When this card is Normal Summoned, put 3 counters on it. This card cannot be destroyed by battle.
        // If this card attacks or is attacked, remove 1 counter from this card at the end of the Damage Step. If you cannot,
        // destroy it. Once per turn, during your Main Phase, you can change 1 face-up Attack Position monster your opponent
        // controls to face-up Defense Position. (Combat retenu à la déclaration d'attaque ; cible, comme EDOPro.)
        add(r, new SimpleScript(22790789L, besAnd(
                EffectDefinition.builder("core_position", EffectType.IGNITION).oncePerTurn()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && c.position() == BattlePosition.FACE_UP_ATTACK))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.position() == BattlePosition.FACE_UP_ATTACK)
                                ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                        }).build())));

        // Dark Catapulter — During your Standby Phase, if this card is in Defense Position, put 1 counter on this card. You can
        // remove from play a number of card(s) in your Graveyard equal to the number of counters on this card to destroy that
        // many Spell or Trap Card(s) on the field. Then remove all counter(s) from this card. (Cibles, comme EDOPro.)
        EffectParts.CardFilter spellTrap = (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE;
        add(r, new SimpleScript(33875961L, List.of(
                EffectDefinition.builder("catapult_charge", EffectType.TRIGGER).oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && faceUpOnField(ctx.source()) && ctx.source().position().isDefense())
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.setCardCounter(ctx.source(), COUNTER, counters(ctx) + 1); }).build(),
                EffectDefinition.builder("catapult_fire", EffectType.IGNITION).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> ctx.canBanishFromGraveyard())
                        .cost(EffectParts.Cost.chooseCount("ygocraft.select.banish_graveyard",
                                ctx -> ctx.state().player(ctx.controller()).graveyard(), CrvScriptsE::counters,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .target(new Targeting(1, 12, spellTrap).withSetRule((ctx, s) -> s.size() == counters(ctx)))
                        .resolve(ctx -> {
                            if (ctx.targets().stream().allMatch(ctx::isStillValidTarget)) ctx.targets().forEach(ctx::destroy);
                            ctx.setCardCounter(ctx.source(), COUNTER, 0);
                        }).build())));

        // Batteryman C — If all "Batteryman C"(s) you control are in Attack Position, all Machine-Type monsters you control gain
        // 500 ATK for each "Batteryman C" you control. If all "Batteryman C"(s) you control are in Defense Position, all
        // Machine-Type monsters you control gain 500 DEF for each "Batteryman C" you control.
        add(r, SimpleScript.of(19733961L, EffectDefinition.builder("battery", EffectType.CONTINUOUS)
                .scalingAura((ctx, c) -> faceUpOnField(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.MACHINE,
                        ctx -> batteryBonus(ctx, true), ctx -> batteryBonus(ctx, false)).build()));

        // Tyranno Infinity — The original ATK of this card is the number of your banished Dinosaur-Type monsters x 1000.
        // shortcut: ATK par une aura (comme Lost Guardian), pas une vraie ATK d'origine ; à revoir si un effet relit l'ATK d'origine.
        add(r, SimpleScript.of(83235263L, EffectDefinition.builder("atk", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                ctx -> 1000 * (int) ctx.state().player(ctx.controller()).banished().stream()
                        .filter(c -> c.isFaceUp() && c.data.isMonster() && ctx.race(c) == MonsterRace.DINOSAUR).count(), ctx -> 0).build()));

        // Giant Kozaky — If there is no face-up "Kozaky" on the field, destroy this card. If this face-up card is destroyed,
        // inflict damage equal to the original ATK of this card to its current controller.
        add(r, new SimpleScript(58185394L, List.of(
                EffectDefinition.builder("kozaky_only", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS,
                        (ctx, c) -> ctx.state().allCards().stream().anyMatch(k -> k.zone().isOnField() && k.isFaceUp() && Filters.hasName(k, "Kozaky"))).build(),
                EffectDefinition.builder("kozaky_burn", EffectType.TRIGGER).inflictsDamage(DamageThreat.CONTROLLER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.controllerWhenItLeftTheField(ctx.source()), 2500)).build())));

        // Doitsu — Once per turn, you can equip this card to a "Soitsu" you control, OR unequip it to Special Summon this card in
        // face-up Attack Position. When equipped to a monster by this card's effect, that monster gains 2500 ATK. (A monster
        // can only be equipped with 1 Union Monster at a time. If the equipped monster would be destroyed by battle, destroy
        // this card instead.)
        add(r, new SimpleScript(57062206L, MfcScripts.union(Set.of("Soitsu"), 2500, 0, true, true)));

        // Protective Soul Ailin — Once per turn, you can equip this card to an "Indomitable Fighter Lei Lei" you control, OR
        // unequip it to Special Summon this card in face-up Attack Position. When equipped to a monster by this card's effect,
        // you can change that monster's battle position once per turn. (A monster can only be equipped with 1 Union Monster at
        // a time. If the equipped monster would be destroyed by battle, destroy this card instead.)
        add(r, new SimpleScript(11678191L, MfcScripts.union(Set.of("Indomitable Fighter Lei Lei"), 0, 0, true, true,
                MfcScripts.unionPositionChange())));

        // Des Frog — When this card is Tribute Summoned, you can Special Summon "Des Frog"(s) from your hand or Deck up to the
        // number of "T.A.D.P.O.L.E."(s) in your Graveyard. (Une position pour tous.)
        add(r, SimpleScript.of(84451804L, EffectDefinition.builder("frogs", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !desFrogs(ctx).isEmpty()
                        && !named(ctx.state().player(ctx.controller()).graveyard(), "T.A.D.P.O.L.E.").isEmpty())
                .resolve(ctx -> {
                    var me = ctx.state().player(ctx.controller());
                    int n = Math.min(named(me.graveyard(), "T.A.D.P.O.L.E.").size(), 5 - me.monsters().size());
                    List<CardInstance> frogs = desFrogs(ctx);
                    if (n <= 0 || frogs.isEmpty()) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", frogs, 1, Math.min(n, frogs.size()));
                    BattlePosition pos = ctx.choosePosition(chosen.getFirst());
                    boolean fromDeck = chosen.stream().anyMatch(c -> c.zone() == ZoneType.DECK);
                    for (CardInstance f : chosen) ctx.specialSummon(f, ctx.controller(), pos);
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // T.A.D.P.O.L.E. — When this card you control is destroyed by battle and sent to your Graveyard, you can add any
        // "T.A.D.P.O.L.E."(s) from your Deck to your hand.
        add(r, SimpleScript.of(10456559L, EffectDefinition.builder("tadpoles", EffectType.TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle()
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                .condition(ctx -> !named(ctx.state().player(ctx.controller()).deck(), "T.A.D.P.O.L.E.").isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = named(ctx.state().player(ctx.controller()).deck(), "T.A.D.P.O.L.E.");
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.search_deck", found, 1, found.size()).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Poison Draw Frog — When this face-up card on the field is sent to the Graveyard (unless it was attacked while face-down
        // and destroyed by battle), you can draw 1 card.
        add(r, SimpleScript.of(56840658L, EffectDefinition.builder("draw", EffectType.TRIGGER).optional().drawsCards().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source())
                        && !flippedByAttackAndDestroyed(ctx, m.uid()))
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        // UFOroid — When this card is destroyed by battle and sent to the Graveyard, you can Special Summon 1 Machine-Type monster
        // with 1500 or less ATK from your Deck in face-up Attack Position.
        add(r, MrlScripts.recruiter(7602840L, (ctx, c) -> ctx.race(c) == MonsterRace.MACHINE));

        // D.D.M. - Different Dimension Master — Once per turn, you can discard 1 Spell Card to Special Summon 1 of your removed
        // from play monsters. (Cible un monstre banni face recto, comme EDOPro.)
        add(r, SimpleScript.of(82112775L, EffectDefinition.builder("ddm", EffectType.IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isSpell()).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                        && c.data.isMonster() && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));

        // Patroid — Once per turn, during your Main Phase, you can look at 1 face-down card your opponent controls, then return
        // it to its original position. (Cible, comme EDOPro ; seul le contrôleur la voit.)
        add(r, SimpleScript.of(71930383L, EffectDefinition.builder("patrol", EffectType.IGNITION).oncePerTurn()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.selectRevealed("ygocraft.select.look_at", List.of(t), 1, 1);
                }).build()));
    }
}
