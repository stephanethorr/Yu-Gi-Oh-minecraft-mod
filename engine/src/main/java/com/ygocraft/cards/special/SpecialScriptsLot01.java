package com.ygocraft.cards.special;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Juillet 2007 : Starter Decks Jaden Yuki et Syrus Truesdale, bonus d'abonnement Shonen Jump 2007. */
final class SpecialScriptsLot01 {
    private SpecialScriptsLot01() {}

    static void register(CardScriptRegistry r) {
        // Expressroid — Invoquée : 2 monstres « roid » (sauf Expressroid) de votre Cimetière reviennent en main.
        CardFilter roid = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && c.data.monster().race() == MonsterRace.MACHINE && c.data.name().contains("roid") && c.data.id() != ctx.source().data.id();
        r.register(SimpleScript.of(984114L, EffectDefinition.builder("express", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.SET)
                .target(Targeting.exactly(2, roid))
                .resolve(ctx -> {
                    for (CardInstance t : ctx.targets()) if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                }).build()));
        // Dreadscythe Harvester — Sacrifiez 1 Insecte : +500 ATK jusqu'à la fin du tour.
        r.register(SimpleScript.of(66973070L, EffectDefinition.builder("scythe", IGNITION)
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> ctx.race(c) == MonsterRace.INSECT && ctx.canBeTributed(c)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.MONSTER_ZONE && self.isFaceUp())
                        ctx.modifyStatsUntil(self, 500, 0, EffectContext.Until.END_OF_TURN);
                }).build()));
        // Green Baboon — un monstre Bête face recto à vous est détruit et envoyé au Cimetière (hors Damage Step) :
        // payez 1000 LP, Invoquez Spécialement cette carte depuis la main ou le Cimetière.
        r.register(SimpleScript.of(46668237L, EffectDefinition.builder("baboon", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> (ctx.source().zone() == ZoneType.HAND || ctx.source().zone() == ZoneType.GRAVEYARD)
                        && ctx.state().battleStep() != BattleStep.DAMAGE && beastLost(ctx, e)
                        // détruit en même temps que la Bête : il n'était pas encore en main / au Cimetière
                        && ctx.triggerEvents().stream().noneMatch(o -> o instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid))
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.payLp(1000))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if ((self.zone() == ZoneType.HAND || self.zone() == ZoneType.GRAVEYARD)
                            && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                }).build()));
    }

    private static boolean beastLost(EffectContext ctx, DuelEvent e) {
        CardInstance c = e instanceof DuelEvent.CardDestroyed d && d.uid() != ctx.source().uid ? ctx.state().card(d.uid()) : null;
        return c != null && c.zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(c) && c.data.isMonster()
                && c.data.monster().race() == MonsterRace.BEAST && ctx.wasFaceUpWhenItLeftTheField(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }
}
