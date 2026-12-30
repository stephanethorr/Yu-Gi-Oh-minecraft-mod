package com.ygocraft.cards.tshd;

import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** The Shining Darkness, lot A. */
final class TshdScriptsA {
    private TshdScriptsA() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static List<CardInstance> iceBarriers(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Ice Barrier")).toList();
    }

    private static boolean threeNames(List<CardInstance> cards) { return cards.stream().map(c -> c.data.name()).distinct().count() >= 3; }

    /** Monstre Invoqué Spécialement depuis le Deck Principal et toujours face recto (Corridor of Agony). */
    private static boolean fromDeck(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.arrivedFrom(c) == ZoneType.DECK;
    }

    static void register(CardScriptRegistry r) {
        // Testudo erat Numen — Neither player can Special Summon monsters with 1800 or more ATK.
        card(r, 74952447L, rule("turtle", RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                (ctx, c) -> c.data.isMonster() && c.data.monster().atk() >= 1800));

        // Corridor of Agony — Monsters that were Special Summoned from the Main Deck cannot activate their effects, their effects
        // are negated, and they cannot declare an attack, as long as they remain face-up on the field.
        card(r, 26257572L, on("activate", CARD_ACTIVATION),
                rule("no_attack", RestrictionKind.CANNOT_ATTACK, TshdScriptsA::fromDeck),
                rule("no_activation", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, TshdScriptsA::fromDeck),
                rule("negated", RestrictionKind.NEGATES_EFFECTS, TshdScriptsA::fromDeck));

        // Herald of Perfection — You can Ritual Summon this card with "Dawn of the Herald". During either player's turn, when your
        // opponent activates a Spell Card, Trap Card, or monster effect: You can send 1 Fairy-Type monster from your hand to the
        // Graveyard; negate the activation, and if you do, destroy it.
        card(r, 44665365L, on("herald", QUICK).allowedInDamageStep().threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp() && ctx.respondingTo() != null
                        && ctx.respondingTo().controller() == ctx.opponent()
                        && (ctx.respondingTo().source().data.isMonster() || ctx.respondingTo().effect().type() == CARD_ACTIVATION))
                .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY).toList(), 1,
                        (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));

        dawn(r);

        // Magic Triangle of the Ice Barrier — Reveal 3 "Ice Barrier" monsters with different names in your hand to select 1 card
        // your opponent controls. Destroy the opponent's card and Special Summon 1 "Ice Barrier" monster from your hand.
        card(r, 64990807L, on("activate", CARD_ACTIVATION).specialSummons().destroysTargets()
                .destroysSpellTraps(ctx -> true).threatensMonsters()
                .condition(ctx -> threeNames(iceBarriers(ctx)) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                        && iceBarriers(ctx).stream().anyMatch(ctx::canBeSpecialSummoned))
                .cost(Cost.chooseSet("ygocraft.select.reveal_ice_barriers", TshdScriptsA::iceBarriers, 3, ctx -> threeNames(iceBarriers(ctx)),
                        (ctx, chosen) -> threeNames(chosen), (ctx, chosen) -> chosen.forEach(ctx::reveal)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    List<CardInstance> found = iceBarriers(ctx).stream().filter(ctx::canBeSpecialSummoned).toList();
                    CardInstance summon = found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0 ? null
                            : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    var pos = summon == null ? null : ctx.choosePosition(summon);
                    if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                    if (summon != null && summon.zone() == ZoneType.HAND) ctx.specialSummon(summon, ctx.controller(), pos);
                }));
    }

    /**
     * Dawn of the Herald — This card is used to Ritual Summon "Herald of Perfection". You must also Tribute monsters from your
     * hand or field whose total Levels equal exactly 6. When "Herald of Perfection" is Ritual Summoned by this card's effect: You
     * can banish this card from your Graveyard, then target 1 of the monsters in your Graveyard that was Tributed for that Ritual
     * Summon; return that target to your hand.
     */
    private static void dawn(CardScriptRegistry r) {
        EffectDefinition ritual = MrlScripts.ritualSpell(27383110L, (CardData m) -> m.name().equals("Herald of Perfection"), true).effects().getFirst();
        EffectDefinition activate = on("activate", CARD_ACTIVATION).specialSummons().condition(ritual.condition())
                .resolve(ctx -> {
                    ritual.resolution().resolve(ctx);
                    for (CardInstance m : ctx.state().player(ctx.controller()).monsters())
                        if (Filters.hasName(m, "Herald of Perfection") && m.summonedThisTurn()) ctx.setCardCounter(m, "dawn", ctx.source().uid + 1);
                }).build();
        EffectDefinition recall = on("dawn_recall", TRIGGER).optional()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && e instanceof DuelEvent.Summoned s && s.type() == SummonType.RITUAL
                        && ctx.state().card(s.uid()) != null && ctx.cardCounter(ctx.state().card(s.uid()), "dawn") == ctx.source().uid + 1)
                .cost(Cost.banishing(Cost.of(ctx -> true, ctx -> ctx.banish(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && ctx.state().monstersOnField().stream().anyMatch(m -> ctx.cardCounter(m, "dawn") == ctx.source().uid + 1
                        && ctx.tributedForSummonOf(c, m))))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build();
        r.register(SimpleScript.of(27383110L, activate, recall));
    }
}
