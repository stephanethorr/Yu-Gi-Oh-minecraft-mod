package com.ygocraft.cards.wsup;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;

/** World Superstars, lot A. */
final class WsupScriptsA {
    private WsupScriptsA() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    /** Ghostrick Break : exactement 1 carte détruite, un « Ghostrick » face recto à vous, au combat ou par l'adversaire, au Cimetière. */
    private static CardInstance lostGhostrick(EffectContext ctx) {
        List<DuelEvent.CardDestroyed> destroyed = ctx.recentEvents().stream()
                .filter(e -> e instanceof DuelEvent.CardDestroyed).map(e -> (DuelEvent.CardDestroyed) e).toList();
        if (destroyed.size() != 1) return null;
        DuelEvent.CardDestroyed d = destroyed.getFirst();
        CardInstance c = ctx.state().card(d.uid());
        if (c == null || c.zone() != ZoneType.GRAVEYARD || c.owner != ctx.controller() || !c.data.isMonster()
                || !Filters.isArchetype(c, "Ghostrick") || ctx.controllerWhenItLeftTheField(c) != ctx.controller()
                || !ctx.wasFaceUpWhenItLeftTheField(c) || ctx.zoneWhenItLeftTheField(c) != ZoneType.MONSTER_ZONE) return null;
        return d.byBattle() || ctx.destroyedBy(c) == ctx.opponent() ? c : null;
    }

    static void register(CardScriptRegistry r) {
        // Ghostrick Break
        CardFilter ghost = (ctx, c) -> {
            CardInstance lost = lostGhostrick(ctx);
            return lost != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                    && Filters.isArchetype(c, "Ghostrick") && !c.data.name().equals(lost.data.name())
                    && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE);
        };
        card(r, 80802524L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                        .condition(ctx -> lostGhostrick(ctx) != null && ctx.faceDownAllowed() && ctx.freeMonsterZoneCodes().size() >= 2)
                        .target(Targeting.exactly(2, ghost))
                        .resolve(ctx -> {
                            List<CardInstance> t = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c)
                                    && c.zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList();
                            int free = ctx.freeMonsterZoneCodes().size();
                            if (free < t.size()) t = free == 0 ? List.of() : ctx.select("ygocraft.select.special_summon", t, free, free);
                            for (CardInstance c : t) ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                        }));

        // Hi-Five the Sky : une 2e attaque pour un Xyz qui a attaqué ; l'adversaire ne peut rien activer pendant celle-ci.
        CardFilter attacked = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                && c.data.isMonster() && c.data.monster().isXyz() && c.attacksThisTurn() == 1;
        card(r, 91677585L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().turnPlayer() == ctx.controller() && ctx.state().phase() == Phase.BATTLE)
                        .target(Targeting.exactly(1, attacked))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.allowAttacks(t, 2);
                            CardFilter during = (c2, c) -> {
                                CardInstance a = c2.attacker();
                                return c.controller() != c2.controller() && c2.state().phase() == Phase.BATTLE && a != null
                                        && a.uid == uid && a.incarnation() == life && a.attacksThisTurn() >= 2;
                            };
                            // « cards or effects » : activations de cartes et effets de monstre (EDOPro)
                            ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, during);
                            ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, during);
                        }));

        // Spiritual Whisper
        CardFilter ritualCard = (ctx, c) -> c.data.isMonster() ? c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.RITUAL
                : c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.RITUAL;
        card(r, 50155385L,
                on("whisper_guard", EffectType.CONTINUOUS).restriction(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self()),
                on("whisper", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.PENDULUM)
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> ritualCard.test(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> pool = me(ctx).deck().stream().filter(c -> ritualCard.test(ctx, c)).toList();
                            if (pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", pool, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Pendulum Impenetrable
        card(r, 60434189L,
                on("activate", EffectType.CARD_ACTIVATION).resolve(EffectContext::negateTargetingAndProtectPendulumZonesThisTurn));
    }
}
