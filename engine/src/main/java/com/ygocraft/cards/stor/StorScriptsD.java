package com.ygocraft.cards.stor;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.Map;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Storm of Ragnarok, lot D : Watt, D.D. Sprite, Needle Ball, Cyber Shield. */
final class StorScriptsD {
    private StorScriptsD() {}

    static void register(CardScriptRegistry r) {
        CardFilter watt = (ctx, c) -> c.data.isMonster() && Filters.isArchetype(c, "Watt");

        // Wattberyx
        add(r, 5554990L, on("discard", TRIGGER).makesDiscard().allowedInDamageStep()
                .when(StorScriptsD::directDamage)
                .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)));

        // Wattmole : détruit le monstre face verso attaqué au début de la Damage Step, sans le retourner
        add(r, 32548609L,
                on("twice", CONTINUOUS).restriction(RestrictionKind.SECOND_ATTACK, Filters.self()),
                on("cut", TRIGGER).optional().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                                && ctx.attacker() == ctx.source() && faceDown(ctx.attackTarget()))
                        .resolve(ctx -> {
                            if (faceDown(ctx.attackTarget())) ctx.destroy(ctx.attackTarget());
                        }));

        // Watthydra : la carte bannie revient à la 2e de vos Standby Phases
        add(r, 29765339L,
                on("direct", CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                on("stash", TRIGGER).allowedInDamageStep()
                        .when(StorScriptsD::directDamage)
                        .resolve(ctx -> {
                            if (me(ctx).deck().isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.banish_deck", me(ctx).deck(), 1, 1).getFirst();
                            ctx.banish(c);
                            CardInstance gone = ctx.state().card(c.uid);
                            if (gone != null && gone.zone() == ZoneType.BANISHED) ctx.returnToHandAtStandby(gone, ctx.controller(), 2);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Wattkey
        add(r, 53193261L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && watt.test(ctx, c)))
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY,
                        (x, c) -> monsterUp(c) && c.controller() == x.controller() && watt.test(x, c))));

        // D.D. Sprite
        add(r, 16638212L,
                on("rule", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_BANISHES_FROM_FIELD, Filters.self()),
                on("procedure", CONTINUOUS).alsoBanishingProcedure(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()),
                on("return", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && !ctx.banishedCardsForSummon(ctx.source()).isEmpty())
                        .resolve(ctx -> {
                            Map<CardInstance, BattlePosition> gone = ctx.banishedCardsForSummon(ctx.source());
                            gone.forEach((card, position) -> returnAtNextStandby(ctx, card, position));
                        }));

        // Needle Ball
        add(r, 94230224L, on("flip", FLIP).optional().allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                .cost(Cost.payLp(2000))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)));

        // Cyber Shield
        add(r, 63224564L, on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c)
                        && (Filters.hasName(c, "Harpie Lady") || Filters.hasName(c, "Harpie Lady Sisters"))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), s = ctx.source();
                    if (s.zone().isOnField() && s.isFaceUp() && ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(s, t, 500, 0);
                }));
    }

    private static boolean faceDown(CardInstance c) {
        return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_DOWN_DEFENSE;
    }

    /** « When this card inflicts Battle Damage to your opponent by a direct attack ». */
    private static boolean directDamage(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.victimUid() < 0
                && b.player() == ctx.opponent() && b.amount() > 0;
    }

    /** « During your next Standby Phase: Return the banished monster to the field. » (même si D.D. Sprite est partie). */
    private static void returnAtNextStandby(EffectContext ctx, CardInstance card, BattlePosition position) {
        int turn = ctx.state().turnNumber(), uid = card.uid, life = card.incarnation(), side = ctx.controller();
        ctx.watchEvents(Integer.MAX_VALUE, (x, e) -> {
            if (!(e instanceof DuelEvent.PhaseChanged p) || p.phase() != Phase.STANDBY || x.state().turnPlayer() != side
                    || x.state().turnNumber() == turn) return false;
            CardInstance back = x.state().card(uid);
            if (back != null && back.zone() == ZoneType.BANISHED && back.incarnation() == life) x.returnToField(back, side, position);
            return true;
        });
    }
}
