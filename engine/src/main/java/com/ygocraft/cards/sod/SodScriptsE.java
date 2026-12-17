package com.ygocraft.cards.sod;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.sod.SodScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** SOD, lot E : dommages annulés (Barrières), Invocations (Malice Doll, Two-Man Cell Battle, Big Wave, doubles Sacrifices). */
final class SodScriptsE {
    private SodScriptsE() {}

    static boolean faceUpOnField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    static boolean freeZone(EffectContext ctx, int p) { return ctx.freeMonsterZoneCodes().stream().anyMatch(z -> z / 5 == p); }

    /** Position d'Invocation choisie par {@code p} (et non par le contrôleur de l'effet). */
    static BattlePosition positionChosenBy(EffectContext ctx, int p) {
        return ctx.chooseOption(p, "ygocraft.select.position", List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1
                ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
    }

    private static List<CardInstance> lowNormalsInHand(EffectContext ctx, int p) {
        return ctx.state().player(p).hand().stream().filter(c -> c.data.isNormalMonster() && ctx.level(c) == 4 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> myFaceUpWater(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(m -> m.isFaceUp() && ctx.hasAttribute(m, Attribute.WATER)).toList();
    }

    static void register(CardScriptRegistry r) {
        // Spirit Barrier — While you control a monster, you take no battle damage.
        add(r, new SimpleScript(53239672L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("barrier", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE,
                        (ctx, c) -> !ctx.state().player(ctx.controller()).monsters().isEmpty()).build())));

        // Hallowed Life Barrier — Discard 1 card from your hand. This turn, any damage you take from your opponent's cards and
        // effects becomes 0.
        add(r, SimpleScript.of(88789641L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(MfcScripts.discardOne())
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_DAMAGE_FROM,
                        (c2, c) -> c.controller() != c2.controller())).build()));

        // Malice Doll of Demise — During your next Standby Phase after this card was sent from the field to the Graveyard by
        // the effect of a Continuous Spell Card: Special Summon this card from the Graveyard.
        add(r, SimpleScript.of(72657739L, EffectDefinition.builder("doll", EffectType.TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                        && ctx.state().turnPlayer() == ctx.controller() && ctx.cardCounter(ctx.source(), "doll") == 0
                        && ctx.sentToGraveyardBy(ctx.source()) instanceof CardData by && by.isSpell() && by.spellType() == SpellType.CONTINUOUS)
                .resolve(ctx -> {
                    CardInstance doll = ctx.source();
                    boolean can = doll.zone() == ZoneType.GRAVEYARD && freeZone(ctx, ctx.controller()) && ctx.canBeSpecialSummoned(doll);
                    BattlePosition pos = can ? ctx.choosePosition(doll) : null;
                    ctx.setCardCounter(doll, "doll", 1);          // une seule Standby Phase, même si l'Invocation est impossible
                    if (can) ctx.specialSummon(doll, ctx.controller(), pos);
                }).build()));

        // Two-Man Cell Battle — During each player's End Phase, the turn player can Special Summon 1 Level 4 Normal Monster
        // from their hand. (EDOPro : déclencheur optionnel des deux côtés, activé par le joueur du tour, 1 fois par tour.)
        add(r, new SimpleScript(25578802L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("cell", EffectType.TRIGGER).specialSummons().optional().oncePerTurn()
                        .when(EffectParts.TriggerWhen.by((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && faceUpOnField(ctx.source()) && freeZone(ctx, ctx.state().turnPlayer())
                                && !lowNormalsInHand(ctx, ctx.state().turnPlayer()).isEmpty(), (ctx, e) -> ctx.state().turnPlayer()))
                        .resolve(ctx -> {
                            int tp = ctx.controller();
                            if (!freeZone(ctx, tp)) return;
                            List<CardInstance> pick = ctx.select(tp, "ygocraft.select.special_summon_any", lowNormalsInHand(ctx, tp), 1, 1);
                            if (pick.isEmpty()) return;
                            BattlePosition pos = positionChosenBy(ctx, tp);
                            ctx.specialSummon(pick.getFirst(), tp, pos);
                        }).build())));

        // Big Wave Small Wave — Destroy all face-up WATER monsters you control, then you can Special Summon WATER monsters
        // from your hand, up to the number of monsters destroyed by this effect.
        // (EDOPro : la destruction d'abord, puis les choix, jusqu'au nombre détruit et aux zones libres ; position par monstre.)
        add(r, SimpleScript.of(51562916L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons().threatensMonsters()
                .condition(ctx -> !myFaceUpWater(ctx).isEmpty())
                .resolve(ctx -> {
                    int destroyed = 0;
                    for (CardInstance m : myFaceUpWater(ctx)) if (ctx.destroy(m)) destroyed++;
                    int n = destroyed;
                    if (n > 0) ctx.andThen(c2 -> {
                        int room = (int) c2.freeMonsterZoneCodes().stream().filter(z -> z / 5 == c2.controller()).count();
                        List<CardInstance> hand = c2.state().player(c2.controller()).hand().stream()
                                .filter(c -> c.data.isMonster() && c2.hasAttribute(c, Attribute.WATER) && c2.canBeSpecialSummoned(c)).toList();
                        List<CardInstance> chosen = c2.select("ygocraft.select.special_summon_any", hand, 0, Math.min(n, room));
                        List<BattlePosition> pos = chosen.stream().map(c2::choosePosition).toList();
                        for (int i = 0; i < chosen.size(); i++)
                            if (chosen.get(i).zone() == ZoneType.HAND && freeZone(c2, c2.controller())) c2.specialSummon(chosen.get(i), c2.controller(), pos.get(i));
                    });
                }).build()));

        // Unshaven Angler — When Tribute Summoning a WATER monster, you can treat this 1 monster as 2 Tributes.
        add(r, SimpleScript.of(92084010L, EffectDefinition.builder("double", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.DOUBLE_TRIBUTE, (ctx, summoned) -> ctx.hasAttribute(summoned, Attribute.WATER)).build()));

        // The Trojan Horse — When Tribute Summoning an EARTH monster, you can treat this 1 monster as 2 Tributes.
        add(r, SimpleScript.of(38479725L, EffectDefinition.builder("double", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.DOUBLE_TRIBUTE, (ctx, summoned) -> ctx.hasAttribute(summoned, Attribute.EARTH)).build()));
    }
}
