package com.ygocraft.cards.tlm;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.tlm.TlmScripts.add;

/** TLM, lot D : Rocks (Lost Guardian, Megarock Dragon, Criosphinx, Grave Ohja, Dummy Golem). */
final class TlmScriptsD {
    private TlmScriptsD() {}

    private static boolean faceUpInMonsterZone(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    /** Criosphinx : un monstre dont {@code owner} est le propriétaire vient de revenir du Terrain dans sa main. */
    private static EffectDefinition sphinx(String key, boolean mine) {
        return EffectDefinition.builder(key, EffectType.TRIGGER).makesDiscard()
                .when((ctx, e) -> {
                    if (!faceUpInMonsterZone(ctx.source()) || !(e instanceof DuelEvent.CardMoved m)
                            || m.from() != ZoneType.MONSTER_ZONE || m.to() != ZoneType.HAND) return false;
                    CardInstance c = ctx.state().card(m.uid());
                    return c != null && c.data.isMonster() && c.owner == (mine ? ctx.controller() : ctx.opponent());
                })
                .resolve(ctx -> {
                    int p = mine ? ctx.controller() : ctx.opponent();
                    List<CardInstance> hand = ctx.state().player(p).hand();
                    if (faceUpInMonsterZone(ctx.source()) && !hand.isEmpty())
                        ctx.select(p, "ygocraft.select.discard", hand, 1, 1).forEach(ctx::discard);
                }).build();
    }

    static void register(CardScriptRegistry r) {
        // Lost Guardian — The original DEF of this card equals the number of your banished Rock-Type monsters × 700.
        // shortcut: DEF par une aura (comme Gren Maju Da Eiza), pas une vraie DEF d'origine ; à revoir si un effet relit la DEF d'origine.
        add(r, SimpleScript.of(45871897L, EffectDefinition.builder("def", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> 0,
                ctx -> 700 * (int) ctx.state().player(ctx.controller()).banished().stream()
                        .filter(c -> c.isFaceUp() && c.data.isMonster() && ctx.race(c) == MonsterRace.ROCK).count()).build()));

        // Megarock Dragon — This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except by removing
        // from play a Rock-Type monster(s) in your Graveyard. The original ATK and DEF of this card become the number of
        // Rock-Type monsters you removed from play when you Special Summoned this card x 700.
        // shortcut: ATK/DEF par une aura (même limite que Lost Guardian).
        EffectParts.CardFilter rock = (ctx, c) -> ctx.race(c) == MonsterRace.ROCK;
        add(r, new SimpleScript(71544954L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).banishingAtLeastProcedure(1, rock).build(),
                EffectDefinition.builder("stats", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 700 * ctx.banishedForSummon(ctx.source()), ctx -> 700 * ctx.banishedForSummon(ctx.source())).build())));

        // Criosphinx — When a monster is returned from the field to the owner's hand, the owner of the returned monster selects
        // and sends 1 card in their hand to the Graveyard.
        // shortcut: 2 monstres du même joueur renvoyés ensemble = 2 défausses (EDOPro : 1) ; rare.
        add(r, new SimpleScript(18654201L, List.of(sphinx("sphinx_mine", true), sphinx("sphinx_theirs", false))));

        // Grave Ohja — While there is a face-down Defense Position monster(s) on your side of the field, no player can select
        // this card as an attack target. Each time a monster on your side of the field is Flip Summoned, inflict 300 damage
        // to your opponent.
        add(r, new SimpleScript(40937767L, List.of(
                EffectDefinition.builder("hidden", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED,
                        (ctx, c) -> c == ctx.source() && ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(m -> m.position() == BattlePosition.FACE_DOWN_DEFENSE)).build(),
                EffectDefinition.builder("ohja", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpInMonsterZone(ctx.source()) && e instanceof DuelEvent.Summoned s
                                && s.type() == SummonType.FLIP && s.player() == ctx.controller() && s.uid() != ctx.source().uid)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 300)).build()))
                .inflictsDamage("ohja", EffectParts.DamageThreat.OPPONENT));

        // Dummy Golem — FLIP: Your opponent selects 1 monster they control. Switch control of the selected monster and this card.
        add(r, SimpleScript.of(13532663L, EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
            if (ctx.source().zone() != ZoneType.MONSTER_ZONE || !ctx.controlCanChange()) return;
            int foe = ctx.opponent();
            List<CardInstance> pool = ctx.state().player(foe).monsters().stream()
                    .filter(c -> Filters.controlCanChange().test(ctx, c)).toList();
            if (pool.isEmpty()) return;
            CardInstance t = ctx.select(foe, "ygocraft.select.target", pool, 1, 1).getFirst();
            ctx.giveControl(t, ctx.controller());
            ctx.giveControl(ctx.source(), foe);
        }).build()));
    }
}
