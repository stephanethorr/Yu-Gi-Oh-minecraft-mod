package com.ygocraft.cards.special;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** Tournament Pack: 1st Season (TP1). */
final class SpecialScriptsC {
    private SpecialScriptsC() {}

    static void register(CardScriptRegistry r) {
        r.register(SpecialScriptsA.equip(39897277L, Attribute.LIGHT));   // Elf's Light
        r.register(SpecialScriptsA.equip(2370081L, Attribute.WATER));    // Steel Shell
        r.register(SpecialScriptsA.equip(18937875L, Attribute.FIRE));    // Burning Spear
        r.register(SpecialScriptsA.equip(55321970L, Attribute.WIND));    // Gust Fan
        r.register(LobScripts.heal(20871001L, 400));                     // Blue Medicine
        r.register(LobScripts.burn(56260110L, 300));                     // Raimei
        // Substituts de matériel de Fusion : la règle vient du texte (MaterialRules.substitute).
        r.register(SimpleScript.of(53493204L));                          // Goddess with the Third Eye
        r.register(SimpleScript.of(99426834L));                          // Beastking of the Swamps
        r.register(SimpleScript.of(50259460L));                          // Versago the Destroyer
        // Wodan the Resident of the Forest : +100 ATK par monstre Plante face recto.
        EffectParts.CardFilter plant = Filters.faceUpMonster().and(Filters.race(MonsterRace.PLANT));
        r.register(SimpleScript.of(42883273L, EffectDefinition.builder("forest", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> 100 * (int) ctx.state().monstersOnField().stream().filter(c -> plant.test(ctx, c)).count(), ctx -> 0)
                .build()));
        // Cockroach Knight : envoyé au Cimetière, il retourne sur le dessus du Deck (obligatoire).
        r.register(SimpleScript.of(33413638L, EffectDefinition.builder("return", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.sendToDeckTop(ctx.source()); }).build()));
        // Patrol Robo : pendant votre Standby Phase, vous pouvez regarder 1 carte Posée de l'adversaire.
        r.register(SimpleScript.of(76775123L, EffectDefinition.builder("patrol", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                        && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                        && ctx.source().isFaceUp() && !opponentSet(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> set = opponentSet(ctx);
                    if (!set.isEmpty()) ctx.selectRevealed("ygocraft.select.look_at", ctx.select("ygocraft.select.opponent_set", set, 1, 1), 0, 1);
                }).build()));
        // White Hole : quand l'adversaire active Dark Hole, vos monstres ne sont pas détruits par cet effet.
        r.register(SimpleScript.of(43487744L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() != ctx.controller()
                        && Filters.hasName(ctx.respondingTo().source(), "Dark Hole"))
                .resolve(ctx -> {
                    int safe = ctx.controller();
                    ctx.replaceEffect(ctx.respondingTo(), hole -> hole.state().monstersOnField().stream()
                            .filter(m -> m.controller() != safe).toList().forEach(hole::destroy));
                }).build()));
    }

    private static List<CardInstance> opponentSet(com.ygocraft.engine.effect.EffectContext ctx) {
        var foe = ctx.state().player(ctx.opponent());
        List<CardInstance> out = new ArrayList<>(foe.monsters());
        out.addAll(foe.spellTraps());
        out.removeIf(CardInstance::isFaceUp);
        return out;
    }
}
