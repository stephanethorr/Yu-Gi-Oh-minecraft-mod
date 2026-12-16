package com.ygocraft.cards.rds;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.rds.RdsScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** RDS, lot A : Pièges interdits (Invocation Normale « sans Piège », Battle Phase sans Piège, Xing Zhen Hu). */
final class RdsScriptsA {
    private RdsScriptsA() {}

    /**
     * « When this card is Normal Summoned successfully, no Trap Cards can be activated » : aucun Piège en réponse à
     * l'Invocation, jusqu'à la fin de la chaîne qui y répond (EDOPro : SetChainLimitTillChainEnd).
     * shortcut: bloque aussi les effets des Pièges face recto, pas seulement leur activation ; à affiner si une carte le demande.
     */
    static SimpleScript noTrapsOnNormalSummon(long id) {
        return SimpleScript.of(id, EffectDefinition.builder("no_traps", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CANNOT_BE_ACTIVATED, (ctx, c) -> c.data.isTrap() && ctx.beingNormalSummoned(ctx.source())).build());
    }

    /** « Your opponent cannot activate Trap Cards during the Battle Phase. » */
    static SimpleScript noOpponentTrapsInBattle(long id) {
        return SimpleScript.of(id, EffectDefinition.builder("no_traps", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CANNOT_BE_ACTIVATED, (ctx, c) -> c.data.isTrap() && c.controller() == ctx.opponent()
                        && ctx.state().phase() == Phase.BATTLE).build());
    }

    /** Une des 2 cartes choisies par Xing Zhen Hu (cette incarnation de Xing Zhen Hu). */
    private static boolean lockedByXing(EffectContext ctx, CardInstance c) {
        CardInstance x = ctx.source();
        for (String k : List.of("1", "2"))
            if (ctx.cardCounter(x, "xzh_uid" + k) == c.uid + 1 && ctx.cardCounter(x, "xzh_inc" + k) == c.incarnation() + 1) return true;
        return false;
    }

    static void register(CardScriptRegistry r) {
        // Eagle Eye / Tactical Espionage Expert / Invasion of Flames / Creeping Doom Manta — When this card is Normal
        // Summoned successfully, no Trap Cards can be activated.
        for (long id : new long[]{53693416L, 89698120L, 26082229L, 52571838L}) add(r, noTrapsOnNormalSummon(id));

        // Pitch-Black Warwolf / Mirage Dragon — Your opponent cannot activate Trap Cards during the Battle Phase.
        for (long id : new long[]{88975532L, 15960641L}) add(r, noOpponentTrapsInBattle(id));

        // Xing Zhen Hu — Activate by selecting 2 Set Spell or Trap Cards on the field. The selected Spell or Trap Cards cannot be activated.
        add(r, new SimpleScript(76515293L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && !c.isFaceUp()))
                        .resolve(ctx -> {
                            int k = 1;
                            for (CardInstance t : ctx.targets()) {
                                if (!ctx.isStillValidTarget(t)) continue;
                                ctx.setCardCounter(ctx.source(), "xzh_uid" + k, t.uid + 1);
                                ctx.setCardCounter(ctx.source(), "xzh_inc" + k, t.incarnation() + 1);
                                k++;
                            }
                        }).build(),
                EffectDefinition.builder("lock", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_ACTIVATED, RdsScriptsA::lockedByXing).build())));
    }
}
