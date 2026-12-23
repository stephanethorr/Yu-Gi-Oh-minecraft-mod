package com.ygocraft.cards.special;

import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Mai 2006 : abonnement Shonen Jump, Shonen Jump Championship, Sneak Peek Enemy of Justice. */
final class SpecialScriptsT {
    private SpecialScriptsT() {}

    static void register(CardScriptRegistry r) {
        // Unity — la DEF du monstre choisi devient la somme des DEF d'origine de vos monstres face recto.
        r.register(SimpleScript.of(14731897L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, (ctx, c) -> SpecialScriptsK.faceUpMonster(c) && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.setFinalDefThisTurn(t, ctx.state().player(ctx.controller()).monsters().stream()
                            .filter(CardInstance::isFaceUp).mapToInt(m -> Math.max(0, ctx.originalDef(m))).sum());
                }).build()));

        // Yu-Jo Friendship — poignée de main acceptée (forcée en montrant « Unity ») : LP des deux joueurs égalisés.
        r.register(SimpleScript.of(81332143L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .resolve(ctx -> {
                    CardInstance unity = ctx.state().player(ctx.controller()).hand().stream()
                            .filter(c -> Filters.hasName(c, "Unity")).findFirst().orElse(null);
                    boolean shown = unity != null && ctx.chooseOption(ctx.controller(), "ygocraft.select.show_unity", YES_NO) == 0;
                    if (!shown && ctx.chooseOption(ctx.opponent(), "ygocraft.select.handshake", YES_NO) != 0) return;
                    if (shown) ctx.reveal(unity);
                    int half = (ctx.state().player(0).lifePoints() + ctx.state().player(1).lifePoints()) / 2;
                    ctx.setLifePoints(0, half);
                    ctx.setLifePoints(1, half);
                }).build()));

        // Judgment of the Pharaoh — la moitié de vos LP ; l'effet dépend de la carte présente au Cimetière.
        Cost half = Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > 1,
                ctx -> ctx.payLifePoints(ctx.state().player(ctx.controller()).lifePoints() / 2));
        r.register(new SimpleScript(55948544L, List.of(
                EffectDefinition.builder("pharaoh_yujo", CARD_ACTIVATION).cost(half)
                        .condition(ctx -> inGraveyard(ctx, "Yu-Jo Friendship"))
                        .resolve(ctx -> {
                            ctx.restrictThisTurn(RestrictionKind.OPPONENT_CANNOT_SUMMON_OR_SET_MONSTERS, Filters.self());
                            ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                                    (c2, c) -> c.controller() != c2.controller());
                        }).build(),
                EffectDefinition.builder("pharaoh_unity", CARD_ACTIVATION).cost(half)
                        .condition(ctx -> inGraveyard(ctx, "Unity"))
                        .resolve(ctx -> {
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) ->
                                    c.controller() != c2.controller() && !c.data.isMonster());
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, (c2, c) ->
                                    c.controller() != c2.controller() && !c.data.isMonster());
                            ctx.restrictThisTurn(RestrictionKind.OPPONENT_CANNOT_SET_SPELL_TRAPS, Filters.self());
                        }).build())));

        // Shrink — l'ATK d'origine du monstre est divisée par deux jusqu'à la fin du tour.
        r.register(SimpleScript.of(55713623L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t))
                        ctx.setOriginalAtk(t, Math.max(0, ctx.originalAtk(t)) / 2, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Toon Dark Magician Girl — Sacrifice 1 avec « Toon World » ; attaque Toon ; +300 ATK par magicien au Cimetière.
        r.register(new SimpleScript(90960358L, List.of(
                EffectDefinition.builder("procedure", CONTINUOUS)
                        .summonProcedure((ctx, mats) -> mats.size() == 1 && ctx.state().player(ctx.controller()).spellTraps().stream()
                                .anyMatch(w -> w.isFaceUp() && Filters.hasName(w, "Toon World"))).build(),
                EffectDefinition.builder("toon", CONTINUOUS).restriction(RestrictionKind.TOON, Filters.self()).build(),
                EffectDefinition.builder("magicians", CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> 300 * (int) ctx.state().allCards().stream()
                                .filter(c -> c.zone() == ZoneType.GRAVEYARD && (Filters.hasName(c, "Dark Magician")
                                        || Filters.hasName(c, "Magician of Black Chaos"))).count(), ctx -> 0).build(),
                EffectDefinition.builder("world_gone", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && SpecialScriptsK.faceUpMonster(ctx.source())
                                && ctx.state().card(d.uid()) != null && Filters.hasName(ctx.state().card(d.uid()), "Toon World"))
                        .resolve(ctx -> { if (SpecialScriptsK.faceUpMonster(ctx.source())) ctx.destroy(ctx.source()); }).build())));
    }

    private static final List<String> YES_NO = List.of("ygocraft.option.yes", "ygocraft.option.no");

    private static boolean inGraveyard(EffectContext ctx, String name) {
        return ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(c -> Filters.hasName(c, name));
    }
}
