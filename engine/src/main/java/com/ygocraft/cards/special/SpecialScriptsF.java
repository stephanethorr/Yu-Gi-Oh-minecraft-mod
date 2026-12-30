package com.ygocraft.cards.special;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** Produits de 2003 : Tournament Pack 3 et 4, Starter Decks Joey et Pegasus, promos SDD. */
final class SpecialScriptsF {
    private static final long ALPHA = 99785935L, BETA = 39256679L, GAMMA = 11549357L;
    private static final Set<Long> MAGNETS = Set.of(ALPHA, BETA, GAMMA);
    static final CardData SHEEP_TOKEN = CardData.monster(73915052L, "Sheep Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.BEAST, 1, 0, 0), "");

    private SpecialScriptsF() {}

    static void register(CardScriptRegistry r) {
        // Needle Worm — FLIP : les 5 cartes du dessus du Deck adverse vont au Cimetière.
        r.register(SimpleScript.of(81843628L, EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx ->
                ctx.state().player(ctx.opponent()).deck().stream().limit(5).toList().forEach(ctx::sendToGraveyard)).build()));
        // Penguin Soldier — FLIP : jusqu'à 2 monstres du Terrain retournent en main.
        r.register(SimpleScript.of(93920745L, EffectDefinition.builder("flip", EffectType.FLIP).optional()
                .target(Targeting.upTo(2, Filters.monsterOnField()))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)).build()));
        // Anti Raigeki / Gryphon Wing : l'effet adverse se retourne contre celui qui l'a activé.
        r.register(counter(42364257L, "Raigeki", c -> List.copyOf(c.state().player(c.controller()).monsters()).forEach(c::destroy)));
        r.register(counter(55608151L, "Harpie's Feather Duster", c -> c.state().player(c.controller()).spellTraps().forEach(c::destroy)).destroysSpellTraps("activate", ctx -> true));
        // Harpie's Feather Duster.
        r.register(SimpleScript.of(18144506L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .threatensTraps((ctx, p) -> p == ctx.opponent() && ctx.state().player(p).spellTraps().stream().anyMatch(c -> c.data.isTrap()))
                .destroysSpellTraps(ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty())
                .condition(ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty())
                .resolve(ctx -> ctx.state().player(ctx.opponent()).spellTraps().forEach(ctx::destroy)).build()));
        // Graceful Charity — piochez 3, défaussez 2.
        r.register(SimpleScript.of(79571449L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 3)
                .resolve(ctx -> {
                    // Le moteur choisit avant de modifier : la défausse se décide parmi la main et les 3 cartes qui vont être piochées.
                    var me = ctx.state().player(ctx.controller());
                    List<CardInstance> options = new java.util.ArrayList<>(me.hand().stream().filter(c -> c != ctx.source()).toList());
                    options.addAll(me.deck().stream().limit(3).toList());
                    int n = Math.min(2, options.size());
                    List<CardInstance> out = ctx.selectRevealed("ygocraft.select.discard", options, n, n);
                    ctx.draw(ctx.controller(), 3);
                    ctx.then();
                    out.stream().filter(c -> c.zone() == ZoneType.HAND).forEach(ctx::discard);
                }).build()));
        // Scapegoat — 4 Jetons Mouton ; aucune autre Invocation ce tour (Poser reste permis).
        r.register(SimpleScript.of(73915051L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !ctx.hasSummonedThisTurn(ctx.controller()) && ctx.state().player(ctx.controller()).monsters().size() <= 1)
                .resolve(ctx -> {
                    int me = ctx.controller();
                    if (ctx.state().player(me).monsters().size() > 1) return;
                    for (int i = 0; i < 4; i++) {
                        List<CardInstance> before = ctx.state().player(me).monsters();
                        if (!ctx.specialSummonToken(SHEEP_TOKEN, me, BattlePosition.FACE_UP_DEFENSE)) break;
                        ctx.state().player(me).monsters().stream().filter(t -> !before.contains(t)).forEach(t -> ctx.forbidTribute(t, true));
                    }
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SUMMON, (c2, c) -> false);
                }).build()));
        // Royal Decree — annule les effets de tous les autres Pièges.
        r.register(new SimpleScript(51452091L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("decree", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_OTHER_TRAPS, (ctx, c) -> false).build())));
        // Valkyrion the Magna Warrior — Invoqué en Sacrifiant les trois Magnet Warriors ; peut se Sacrifier pour les rappeler.
        r.register(SimpleScript.of(75347539L,
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                        .summonProcedure((ctx, mats) -> mats.size() == 3 && mats.stream().map(c -> c.data.id()).collect(java.util.stream.Collectors.toSet()).equals(MAGNETS))
                        .build(),
                EffectDefinition.builder("split", EffectType.IGNITION).specialSummons()
                        .cost(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE, ctx -> ctx.tribute(ctx.source())))
                        .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.state().player(ctx.controller()).monsters().size() <= 3)
                        .target(Targeting.exactly(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && MAGNETS.contains(c.data.id())
                                && ctx.canBeSpecialSummoned(c)).withSetRule((ctx, chosen) -> chosen.stream().map(c -> c.data.id()).distinct().count() == 3))
                        .resolve(ctx -> {
                            for (CardInstance t : ctx.targets())
                                if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));
        // Sinister Serpent — Standby Phase : revient du Cimetière en main ; à la prochaine End Phase adverse, bannissez 1 Sinister Serpent.
        r.register(SimpleScript.of(8131171L, EffectDefinition.builder("return", EffectType.TRIGGER).optional().hardOncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == ctx.controller()
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.GRAVEYARD) return;
                    ctx.returnToHand(ctx.source());
                    ctx.atEndPhaseOfTurn(ctx.state().turnNumber() + 1, SpecialScriptsF::banishSerpent);
                }).build()));
    }

    private static void banishSerpent(EffectContext ctx) {
        ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> Filters.hasName(c, "Sinister Serpent")).findFirst().ifPresent(ctx::banish);
    }

    private static SimpleScript counter(long id, String name, EffectParts.Resolution instead) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() != ctx.controller()
                        && Filters.hasName(ctx.respondingTo().source(), name))
                .resolve(ctx -> ctx.replaceEffect(ctx.respondingTo(), instead)).build());
    }
}
