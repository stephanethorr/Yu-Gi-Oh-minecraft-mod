package com.ygocraft.cards.tlm;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.rds.RdsScriptsE;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.tlm.TlmScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** TLM, lot C : soutiens de Chu-Ske / Monk Fighter / Master Monk. */
final class TlmScriptsC {
    private TlmScriptsC() {}

    /** « Chu-Ske the Mouse Fighter », « Monk Fighter » ou « Master Monk ». */
    static boolean fighter(CardInstance c) {
        return Filters.hasName(c, "Chu-Ske the Mouse Fighter") || Filters.hasName(c, "Monk Fighter") || Filters.hasName(c, "Master Monk");
    }

    private static final EffectParts.CardFilter FACE_UP_FIGHTER = Filters.faceUpMonster().and((ctx, c) -> fighter(c));

    /** Dernier monstre adverse que {@code killer} a détruit au combat et envoyé au Cimetière, ou null. */
    private static CardInstance lastVictimInGrave(EffectContext ctx, CardInstance killer) {
        List<CardInstance> v = ctx.destroyedByBattleThisTurn(killer);
        CardInstance last = v.isEmpty() ? null : ctx.state().card(v.getLast().uid);
        return last != null && last.zone() == ZoneType.GRAVEYARD && last.owner == ctx.opponent() ? last : null;
    }

    static void register(CardScriptRegistry r) {
        // Legendary Black Belt — Equip only to "Chu-Ske the Mouse Fighter", "Monk Fighter", or "Master Monk". When the equipped
        // monster destroys your opponent's monster by battle and sends it to the Graveyard, inflict damage to your opponent
        // equal to the DEF of the destroyed monster.
        add(r, new SimpleScript(96458440L, List.of(
                MrdScripts.equipActivation(FACE_UP_FIGHTER, 0, 0),
                LobScripts.equipOnlyTo((ctx, m) -> fighter(m)),
                EffectDefinition.builder("belt", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance h = ctx.equippedMonster(ctx.source());
                            CardInstance v = h == null ? null : lastVictimInGrave(ctx, h);
                            return v != null && e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == v.uid;
                        })
                        .resolve(ctx -> {
                            CardInstance h = ctx.equippedMonster(ctx.source());
                            CardInstance v = h == null ? null : lastVictimInGrave(ctx, h);
                            if (v != null) ctx.inflictDamage(ctx.opponent(), v.currentDef());
                        }).build())).inflictsDamage("belt", EffectParts.DamageThreat.OPPONENT));

        // Kaminote Blow — Activate only if there is at least 1 face-up "Chu-Ske the Mouse Fighter", "Monk Fighter", or "Master
        // Monk" on your side of the field. Destroy the monster(s) that battle with these monsters on your side of the field this
        // turn, at the end of each Damage Step.
        add(r, SimpleScript.of(97570038L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && fighter(c)))
                .resolve(ctx -> {
                    int me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.DESTROYS_BATTLE_OPPONENTS, (c2, c) -> fighter(c) && c.controller() == me);
                }).build()));

        // Lone Wolf — Activate only if the 1 and only monster on your side of the field is "Chu-Ske the Mouse Fighter", "Monk
        // Fighter", or "Master Monk". That monster cannot be destroyed as a result of battle, and is unaffected by any of your
        // opponent's monster effects.
        add(r, new SimpleScript(82452993L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().player(ctx.controller()).monsters().size() == 1)
                        .target(Targeting.exactly(1, FACE_UP_FIGHTER.and(Filters.controlledByYou())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) RdsScriptsE.bind(ctx, t);
                        }).build(),
                EffectDefinition.builder("wolf_battle", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, RdsScriptsE::bound).build(),
                EffectDefinition.builder("wolf_immune", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.UNAFFECTED_BY_OPPONENT_MONSTER_EFFECTS, RdsScriptsE::bound).build())));
    }
}
