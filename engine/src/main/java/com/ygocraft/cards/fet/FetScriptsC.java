package com.ygocraft.cards.fet;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;

import java.util.List;

import static com.ygocraft.cards.fet.FetScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** FET, lot C : « chaque fois que … » sans chaîne (destructions, dommages de combat, Magies résolues). */
final class FetScriptsC {
    private FetScriptsC() {}

    /** « Each time a &lt;race&gt; monster(s) [on your side of the field] is destroyed, this card gains 500 ATK » (une fois par lot). */
    static EffectDefinition gains500WhenDestroyed(MonsterRace race, boolean onlyYours) {
        return EffectDefinition.builder("grow", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.batch((ctx, events) -> {
            boolean any = events.stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && destroyedOnField(ctx, d.uid(), race, onlyYours));
            if (any) ctx.modifyStats(ctx.source(), 500, 0);
        })).build();
    }

    private static boolean destroyedOnField(EffectContext ctx, int uid, MonsterRace race, boolean onlyYours) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.data.isMonster() && c.data.monster().race() == race && ctx.destroyedOnFieldThisTurn(c)
                && (!onlyYours || ctx.controllerWhenItLeftTheField(c) == ctx.controller());
    }

    /** Sans chaîne : {@code action} juste après la résolution de chaque Magie activée (pas la sienne ; pas si annulée). */
    static EffectDefinition afterEachSpellResolves(java.util.function.Consumer<EffectContext> action) {
        return EffectDefinition.builder("each_spell", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.ChainLinkAdded a) {
                ctx.setCardCounter(ctx.source(), "spell_link_" + a.number(), ctx.isSpellCardActivation(a) && a.uid() != ctx.source().uid ? 1 : 0);
            } else if (e instanceof DuelEvent.ChainLinkResolved res) {
                boolean seen = ctx.cardCounter(ctx.source(), "spell_link_" + res.number()) == 1;
                if (seen) ctx.setCardCounter(ctx.source(), "spell_link_" + res.number(), 0);
                if (seen && !res.fizzled()) action.accept(ctx);
            }
        }).build();
    }

    static void register(CardScriptRegistry r) {
        // Maji-Gire Panda — Each time a Beast-Type monster(s) on the field is destroyed, this card gains 500 ATK.
        add(r, SimpleScript.of(60102563L, gains500WhenDestroyed(MonsterRace.BEAST, false)));

        // Firebird — Each time a Winged Beast-Type monster(s) on your side of the field is destroyed, this card gains 500 ATK.
        add(r, SimpleScript.of(87473172L, gains500WhenDestroyed(MonsterRace.WINGED_BEAST, true)));

        // Poison Fangs — Each time a Beast-Type monster inflicts Battle Damage to your opponent, inflict 500 damage to your opponent.
        add(r, new SimpleScript(76539047L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("fangs", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.BattleDamage b) || b.player() != ctx.opponent() || b.amount() <= 0) return;
                    CardInstance src = ctx.state().card(b.sourceUid());
                    if (src != null && src.data.isMonster() && src.controller() == ctx.controller() && ctx.race(src) == MonsterRace.BEAST)
                        ctx.inflictDamage(ctx.opponent(), 500);
                }).build())));

        // Spell Absorption — Each time a Spell Card is activated, gain 500 LP immediately after it resolves.
        add(r, new SimpleScript(51481927L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                afterEachSpellResolves(ctx -> ctx.gainLifePoints(ctx.controller(), 500)))));

        // Blast Magician — Each time a Spell Card is activated, place 1 Spell Counter on this card when that Spell Card resolves.
        // You can remove any number of Spell Counters from this card, then target 1 face-up monster on the field with ATK less
        // than or equal to the number of counters you removed x 700; destroy that target.
        // (shortcut: retire juste assez de compteurs pour l'ATK de la cible, comme le minimum d'EDOPro)
        add(r, new SimpleScript(21051146L, List.of(MfcScripts.spellCounterCharger(),
                EffectDefinition.builder("blast", EffectType.IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> FetScriptsB.faceUp(ctx.source()))
                        .cost(EffectParts.Cost.of(ctx -> MfcScripts.spellCounters(ctx, ctx.source()) > 0,
                                ctx -> MfcScripts.removeSpellCounters(ctx, ctx.source(), countersFor(ctx, ctx.target(0)))))
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) ->
                                countersFor(ctx, c) <= MfcScripts.spellCounters(ctx, ctx.source()))))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp()) ctx.destroy(ctx.target(0)); })
                        .build())));
    }

    /** Compteurs à retirer pour cibler {@code c} : ATK / 700 arrondi au-dessus, au moins 1. */
    private static int countersFor(EffectContext ctx, CardInstance c) {
        return Math.max(1, (ctx.effectiveAtk(c) + 699) / 700);
    }
}
