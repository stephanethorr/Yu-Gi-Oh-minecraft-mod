package com.ygocraft.cards.dt07;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;

import java.util.List;

/** Duel Terminal 7a, lot D : Chevaliers-Gemmes, Laval et Kachi Kochi Dragon (YZ01). */
final class Dt07ScriptsD {
    private Dt07ScriptsD() {}

    private static boolean laval(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Laval"); }

    private static boolean gemKnight(CardInstance c) { return Filters.isArchetype(c, "Gem-Knight"); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    static void register(CardScriptRegistry r) {
        // Gem-Knight Sardonyx (Gemini) — détruit au combat un monstre adverse envoyé au Cimetière : cherchez une « Gem-Knight ».
        r.register(SimpleScript.of(43114901L, on("loot", EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> destroyedOpponent(ctx, e) && deck(ctx).stream().anyMatch(Dt07ScriptsD::gemKnight))
                .resolve(ctx -> {
                    var found = deck(ctx).stream().filter(Dt07ScriptsD::gemKnight).toList();
                    if (found.isEmpty()) return;
                    ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Laval Phlogis — envoyée au Cimetière : les « Laval » que vous contrôlez gagnent 300 ATK.
        r.register(SimpleScript.of(89609515L, on("ember", EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && laval(c)).toList()
                        .forEach(c -> ctx.modifyStats(c, 300, 0))).build()));

        // Lavalval Chain — détachez 1 : envoyez 1 carte du Deck au Cimetière, ou placez 1 monstre du Deck au-dessus.
        r.register(SimpleScript.of(34086406L, on("forge", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && !chainOptions(ctx).isEmpty())
                .cost(Cost.declaring(Cost.detach(1), "ygocraft.select.chain_effect", Dt07ScriptsD::chainOptions))
                .resolve(ctx -> {
                    // envoi interdit (Constellar Diamond) : la seule option proposée est « dessus du Deck »
                    boolean top = ctx.costValue() == 1 || !ctx.canSendDeckToGraveyard(1);
                    var cards = deck(ctx).stream().filter(c -> !top || c.data.isMonster()).toList();
                    if (cards.isEmpty()) return;
                    CardInstance c = ctx.select(top ? "ygocraft.select.deck_top" : "ygocraft.select.send_to_grave", cards, 1, 1).getFirst();
                    if (top) {
                        ctx.shuffleDeck(ctx.controller());
                        ctx.reorderDeckTop(ctx.controller(), List.of(c));
                    } else {
                        ctx.sendToGraveyard(c);
                        ctx.shuffleDeck(ctx.controller());
                    }
                }).build()));

        // Molten Conduction Field — 2 « Laval » du Deck au Cimetière.
        r.register(SimpleScript.of(72142276L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> deck(ctx).stream().filter(Dt07ScriptsD::laval).count() >= 2)
                .resolve(ctx -> {
                    var found = deck(ctx).stream().filter(Dt07ScriptsD::laval).toList();
                    if (found.size() < 2) return;
                    ctx.select("ygocraft.select.send_to_grave", found, 2, 2).forEach(ctx::sendToGraveyard);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Fragment Fusion — Fusion « Gem-Knight » en bannissant du Cimetière ; détruite à la End Phase.
        r.register(SimpleScript.of(72029628L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !graveFusions(ctx).isEmpty())
                .resolve(ctx -> {
                    var options = graveFusions(ctx);
                    if (options.isEmpty()) return;
                    CardInstance fusion = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
                    var pool = graveMaterials(ctx).stream().filter(c -> MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c))).toList();
                    int n = MaterialRules.fusionCount(fusion.data);
                    var mats = ctx.select("ygocraft.select.fusion_materials", pool, n, n);
                    BattlePosition pos = ctx.choosePosition(fusion);
                    if (!ctx.fusionSummonBanishingFromFieldOrGraveyard(fusion, mats)) return;
                    ctx.summonedInPosition(fusion, pos);
                    int uid = fusion.uid, life = fusion.incarnation();
                    ctx.atEndPhase(end -> {
                        CardInstance f = end.state().card(uid);
                        if (f != null && f.incarnation() == life && f.zone() == ZoneType.MONSTER_ZONE) end.destroy(f);
                    });
                }).build()));

        // Kachi Kochi Dragon — détruit au combat un monstre adverse : détachez 1 Matériel, une seconde attaque d'affilée.
        r.register(SimpleScript.of(69069911L, on("rush", EffectType.TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> destroyedOpponent(ctx, e))
                .cost(Cost.detach(1))
                .resolve(ctx -> { if (up(ctx.source())) ctx.allowAttackAgain(ctx.source()); }).build()));
    }

    /** Cette carte vient de détruire au combat un monstre adverse, envoyé au Cimetière. */
    private static boolean destroyedOpponent(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent()
                && c.zone() == ZoneType.GRAVEYARD);
    }

    private static List<CardInstance> graveMaterials(EffectContext ctx) {
        return ctx.banishableGraveyardMonsters((c2, c) -> true);
    }

    private static List<CardInstance> graveFusions(EffectContext ctx) {
        if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return List.of();
        var pool = graveMaterials(ctx).stream().map(ctx::materialData).toList();
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(f -> gemKnight(f) && f.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION
                        && MaterialRules.fusionPossible(f.data, pool)).toList();
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    /** Lavalval Chain : l'envoi disparaît tant que rien ne peut aller du Deck au Cimetière. */
    private static List<String> chainOptions(com.ygocraft.engine.effect.EffectContext ctx) {
        List<String> out = new java.util.ArrayList<>();
        if (!deck(ctx).isEmpty() && ctx.canSendDeckToGraveyard(1)) out.add("ygocraft.option.deck_to_grave");
        if (deck(ctx).stream().anyMatch(c -> c.data.isMonster())) out.add("ygocraft.option.deck_to_top");
        return out;
    }
}
