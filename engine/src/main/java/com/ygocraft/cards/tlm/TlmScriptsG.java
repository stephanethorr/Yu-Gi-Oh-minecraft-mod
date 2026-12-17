package com.ygocraft.cards.tlm;

import com.ygocraft.cards.rds.RdsScriptsE;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.tlm.TlmScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** TLM, lot G : auras et ATK calculées (Batteryman AA, Ultimate Insect LV7, King of the Skull Servants, Impenetrable Formation), Doriado. */
final class TlmScriptsG {
    private TlmScriptsG() {}

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> batterymenAA(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && Filters.hasName(c, "Batteryman AA")).toList();
    }

    /** +1000 par Batteryman AA face recto si TOUS sont dans la position voulue. */
    private static int batteryBonus(EffectContext ctx, boolean attack) {
        List<CardInstance> all = batterymenAA(ctx);
        return !all.isEmpty() && all.stream().allMatch(c -> c.position().isDefense() != attack) ? 1000 * all.size() : 0;
    }

    private static boolean skull(CardInstance c) { return Filters.hasName(c, "Skull Servant") || Filters.hasName(c, "King of the Skull Servants"); }

    static void register(CardScriptRegistry r) {
        // Batteryman AA — If all "Batteryman AA"(s) you control are in Attack Position, this card gains 1000 ATK for each. If all
        // "Batteryman AA"(s) you control are in Defense Position, this card gains 1000 DEF for each.
        add(r, SimpleScript.of(63142001L, EffectDefinition.builder("battery", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> batteryBonus(ctx, true), ctx -> batteryBonus(ctx, false)).build()));

        // Ultimate Insect LV7 — If this card was Special Summoned by the effect of "Ultimate Insect LV5", while it remains on the
        // field all your opponent's monsters lose 700 ATK and DEF. (Compteur « by_lv5 » posé par LV5.)
        add(r, SimpleScript.of(19877898L, EffectDefinition.builder("weaken", EffectType.CONTINUOUS)
                .scalingAura((ctx, c) -> faceUp(c) && c.controller() == ctx.opponent(),
                        ctx -> ctx.cardCounter(ctx.source(), "by_lv5") > 0 ? -700 : 0,
                        ctx -> ctx.cardCounter(ctx.source(), "by_lv5") > 0 ? -700 : 0).build()));

        // King of the Skull Servants — The original ATK of this card is the combined number of "King of the Skull Servants" and
        // "Skull Servant" in your GY x 1000. When this card is destroyed by battle and sent to the GY: You can banish 1 other
        // "King of the Skull Servants" or 1 "Skull Servant" from your GY; Special Summon this card.
        // shortcut: ATK par une aura (comme Lost Guardian), pas une vraie ATK d'origine ; à revoir si un effet relit l'ATK d'origine.
        add(r, new SimpleScript(36021814L, List.of(
                EffectDefinition.builder("atk", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 1000 * (int) ctx.state().player(ctx.controller()).graveyard().stream().filter(TlmScriptsG::skull).count(),
                        ctx -> 0).build(),
                EffectDefinition.builder("revive", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> TlmScriptsA.destroyedToGraveyard(ctx, e, true))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(EffectParts.Cost.choose("ygocraft.select.banish_graveyard",
                                ctx -> ctx.banishableGraveyardMonsters((c2, c) -> c != ctx.source() && skull(c)), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() == ZoneType.GRAVEYARD && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                                ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me));
                        }).build())));

        // Impenetrable Formation — Select 1 monster on your side of the field to activate this card. While you have 2 or more
        // monsters on your side of the field, and all monsters on your side of the field are in Defense Position, the selected
        // monster gains 700 DEF. When the selected monster is removed from the field, destroy this card.
        add(r, new SimpleScript(96631852L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp()) RdsScriptsE.bind(ctx, ctx.target(0)); }).build(),
                EffectDefinition.builder("formation", EffectType.CONTINUOUS).scalingAura(RdsScriptsE::bound, ctx -> 0, ctx -> {
                    List<CardInstance> mine = ctx.state().player(ctx.controller()).monsters();
                    return mine.size() >= 2 && mine.stream().allMatch(c -> c.position().isDefense()) ? 700 : 0;
                }).build(),
                EffectDefinition.builder("broken", EffectType.TRIGGER)
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE
                                && ctx.cardCounter(ctx.source(), "bound_inc") > 0 && m.uid() == ctx.cardCounter(ctx.source(), "bound"))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) ctx.destroy(ctx.source()); }).build())));

        // Doriado's Blessing — This card is used to Ritual Summon "Elemental Mistress Doriado". You must also Tribute monsters
        // whose total Levels equal 3 or more from the field or your hand.
        add(r, com.ygocraft.cards.mrl.MrlScripts.ritualSpell(23965037L, 99414168L));
        // Elemental Mistress Doriado — This card can only be Ritual Summoned with the Ritual Spell Card, "Doriado's Blessing". The
        // Attribute of this card is also treated as WIND, WATER, FIRE, and EARTH while it is face-up on the field.
        // shortcut: « seulement avec Doriado's Blessing » non vérifié ; aucune autre Magie Rituelle du pool ne peut l'Invoquer.
        add(r, SimpleScript.of(99414168L, EffectDefinition.builder("elements", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.ALSO_BASIC_ATTRIBUTES, Filters.self()).build()));
    }
}
