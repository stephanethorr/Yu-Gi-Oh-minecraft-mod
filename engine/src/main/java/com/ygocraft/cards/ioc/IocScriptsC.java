package com.ygocraft.cards.ioc;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.function.BiPredicate;

/**
 * IOC, lot C (24h-3) : déclencheurs de LP / dégâts / Cimetière et ATK qui dépend d'un compte — Granadora, Burning Algae,
 * Skull-Mark Ladybug, Bowganian, Guardian Angel Joan, Sasuke Samurai #3, Chaos Necromancer, Gren Maju Da Eiza, Lord Poison,
 * Pinch Hopper, The Thing in the Crater. (Balloon Lizard, Strike Ninja, Freed, Gustaph, Insect Princess : plus tard.)
 */
public final class IocScriptsC {
    private IocScriptsC() {}

    static void register(CardScriptRegistry r) {
        // Granadora — When this monster is Normal Summoned, Flip Summoned or Special Summoned, increase your Life Points by
        // 1000 points. When this card is destroyed and sent to the Graveyard, you take 2000 points of damage.
        add(r, new SimpleScript(13944422L, List.of(
                EffectDefinition.builder("gain", EffectType.TRIGGER).recoversLp(EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 1000)).build(),
                EffectDefinition.builder("pain", EffectType.TRIGGER).inflictsDamage(EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.inflictDamage(ctx.source().owner, 2000)).build())));

        // Burning Algae — When this card is sent to the Graveyard, increase your opponent's Life Points by 1000 points.
        add(r, SimpleScript.of(41859700L, EffectDefinition.builder("algae", EffectType.TRIGGER)
                .recoversLp(EffectParts.DamageThreat.OPPONENT).when(IocScriptsC::sentSelfToGraveyard)
                .resolve(ctx -> ctx.gainLifePoints(1 - ctx.source().owner, 1000)).build()));

        // Skull-Mark Ladybug — When this card is sent to the Graveyard, increase your Life Points by 1000 points.
        add(r, SimpleScript.of(64306248L, EffectDefinition.builder("ladybug", EffectType.TRIGGER)
                .recoversLp(EffectParts.DamageThreat.CONTROLLER).when(IocScriptsC::sentSelfToGraveyard)
                .resolve(ctx -> ctx.gainLifePoints(ctx.source().owner, 1000)).build()));

        // Bowganian — Once per turn, during your Standby Phase: Inflict 600 damage to your opponent.
        add(r, SimpleScript.of(52090844L, EffectDefinition.builder("bow", EffectType.TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .when((ctx, e) -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp()
                        && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == ctx.controller())
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 600)).build()));

        // Guardian Angel Joan — When this card destroys a monster by battle and sends it to the Graveyard: Gain Life Points
        // equal to the original ATK of that destroyed monster in the Graveyard.
        add(r, SimpleScript.of(68007326L, EffectDefinition.builder("joan", EffectType.TRIGGER).recoversLp(EffectParts.DamageThreat.CONTROLLER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                        && victim(ctx, d.uid()) != null)
                .resolve(ctx -> {
                    CardInstance v = victim(ctx, lastVictim(ctx));          // plus au Cimetière (banni en chaîne) : rien
                    if (v != null) ctx.gainLifePoints(ctx.controller(), Math.max(0, ctx.originalAtk(v)));
                }).build()));

        // Sasuke Samurai #3 — When this card inflicts Battle Damage to your opponent's Life Points, your opponent draws cards
        // until his/her hand has 7 cards.
        add(r, SimpleScript.of(77379481L, EffectDefinition.builder("sasuke", EffectType.TRIGGER).drawsCards()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                .resolve(ctx -> {
                    int missing = 7 - ctx.state().player(ctx.opponent()).hand().size();
                    if (missing > 0) ctx.draw(ctx.opponent(), missing);
                }).build()));

        // Chaos Necromancer — The ATK of this card is the number of Monster Cards in your Graveyard x 300.
        add(r, SimpleScript.of(1434352L, EffectDefinition.builder("atk", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                ctx -> 300 * (int) ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster()).count(),
                ctx -> 0).build()));

        // Gren Maju Da Eiza — This card's ATK/DEF are each equal to the number of your banished cards x 400.
        add(r, SimpleScript.of(36584821L, EffectDefinition.builder("banished", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                ctx -> 400 * ctx.state().player(ctx.controller()).banished().size(),
                ctx -> 400 * ctx.state().player(ctx.controller()).banished().size()).build()));

        // Lord Poison — If this card is destroyed by battle and sent to the Graveyard: Target 1 Plant-Type monster in your
        // Graveyard, except "Lord Poison"; Special Summon that target.
        add(r, SimpleScript.of(40320754L, EffectDefinition.builder("poison", EffectType.TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .target(EffectParts.Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                        && c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT && !c.data.name().equals(ctx.source().data.name())
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));

        // Pinch Hopper — When this card you control is sent to your GY: You can Special Summon 1 Insect monster from your hand.
        add(r, SimpleScript.of(26185991L, handSummon("hopper", MonsterRace.INSECT, IocScriptsC::sentSelfToGraveyard)));

        // The Thing in the Crater — When this card is destroyed and sent from the field to the Graveyard, you can Special
        // Summon 1 Pyro-Type Monster from your hand.
        add(r, SimpleScript.of(78243409L, handSummon("crater", MonsterRace.PYRO, (ctx, e) -> e instanceof DuelEvent.CardDestroyed d
                && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD)));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition handSummon(String key, MonsterRace race, EffectParts.TriggerWhen when) {
        return EffectDefinition.builder(key, EffectType.TRIGGER).optional().canMissTiming().specialSummons().when(when).resolve(ctx -> {
            List<CardInstance> options = ctx.state().player(ctx.controller()).hand().stream()
                    .filter(c -> c.data.isMonster() && ctx.race(c) == race && ctx.canBeSpecialSummoned(c)).toList();
            if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
            CardInstance pick = ctx.select("ygocraft.select.special_summon_hand", options, 1, 1).getFirst();
            ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
        }).build();
    }

    private static boolean sentSelfToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    /** Monstre adverse détruit au combat par cette carte et qui est au Cimetière (uid donné), sinon null. */
    private static CardInstance victim(EffectContext ctx, int uid) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> c.uid == uid && c.owner == ctx.opponent()).findFirst().orElse(null);
    }

    /** Dernier monstre adverse que cette carte a détruit au combat ce tour-ci. */
    private static int lastVictim(EffectContext ctx) {
        List<CardInstance> v = ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> c.owner == ctx.opponent()).toList();
        return v.isEmpty() ? -1 : v.getLast().uid;
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        IocScripts.SCRIPTED.add(s.cardId());
    }
}
