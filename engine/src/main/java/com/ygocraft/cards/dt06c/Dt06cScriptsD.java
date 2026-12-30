package com.ygocraft.cards.dt06c;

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
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.summon.MaterialRules;

import java.util.List;

/** Duel Terminal 6b, lot D : Chevaliers-Gemmes et Laval. */
final class Dt06cScriptsD {
    private Dt06cScriptsD() {}

    private static boolean laval(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Laval"); }

    private static boolean gemKnight(CardInstance c) { return Filters.isArchetype(c, "Gem-Knight"); }

    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static boolean threeLavalNames(EffectContext ctx) {
        return grave(ctx).stream().filter(Dt06cScriptsD::laval).map(c -> c.data.name()).distinct().count() >= 3;
    }

    static void register(CardScriptRegistry r) {
        // Gem-Knight Obsidian — envoyé de la main à votre Cimetière : Monstre Normal de Niveau 4 ou moins de votre Cimetière.
        r.register(SimpleScript.of(19163116L, on("polish", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.HAND
                        && m.to() == ZoneType.GRAVEYARD && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.source().owner == ctx.controller())
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.isNormalMonster()
                        && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));

        // Gem-Knight Iolite (Gemini) — bannissez 1 « Gem- » de votre Cimetière ; 1 carte « Gem-Knight » du Cimetière revient en main.
        CardFilter gemCard = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && gemKnight(c);
        r.register(SimpleScript.of(45662855L, on("recover", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.banishableGraveyardMonsters((c2, c) -> Filters.isArchetype(c, "Gem-")
                        && grave(c2).stream().anyMatch(o -> o != c && gemKnight(o))), 1, (ctx, l) -> ctx.banish(l.getFirst())))
                .target(Targeting.exactly(1, gemCard).chosenAfterCost())
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Gem-Knight Amber (Gemini) — 1 « Gem-Knight » de la main au Cimetière ; 1 de vos monstres bannis revient en main.
        r.register(SimpleScript.of(72056560L, on("recall", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_grave", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(Dt06cScriptsD::gemKnight).toList(), 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                        && c.data.isMonster() && !c.data.isExtraDeck()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Laval Lakeside Lady — depuis le Cimetière (3 noms « Laval ») : bannissez-la avec 1 autre « Laval » ; détruit 1 carte Posée.
        r.register(SimpleScript.of(8041569L, on("grave_burn", EffectType.IGNITION).destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && threeLavalNames(ctx))
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> {
                    var lavals = ctx.banishableGraveyardMonsters((c2, c) -> laval(c));
                    return lavals.contains(ctx.source()) ? lavals.stream().filter(c -> c != ctx.source()).toList() : List.of();
                }, 1, (ctx, l) -> { ctx.banish(ctx.source()); ctx.banish(l.getFirst()); }))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.destroy(t);
                }).build()));

        // Laval Coatl — 3 noms « Laval » au Cimetière : Invocation Spéciale depuis la main.
        r.register(SimpleScript.of(45439263L, on("procedure", EffectType.CONTINUOUS).handSpecialSummon(Dt06cScriptsD::threeLavalNames).build()));

        // Laval Blaster — Invoqué Normalement avec un autre « Laval » au Cimetière : envoyez 1 à 5 cartes du dessus (coût).
        r.register(SimpleScript.of(11834972L, on("blast", EffectType.TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE))
                .condition(ctx -> !deck(ctx).isEmpty() && grave(ctx).stream().anyMatch(c -> laval(c) && !Filters.hasName(c, "Laval Blaster")))
                .cost(Cost.milling(1, Cost.declaring(Cost.of(ctx -> !deck(ctx).isEmpty(), ctx -> {
                    // payé APRÈS la déclaration : costValue = nombre - 1
                    var top = List.copyOf(deck(ctx).subList(0, Math.min(ctx.costValue() + 1, deck(ctx).size())));
                    ctx.sendTopOfDeckToGraveyard(ctx.controller(), top.size());
                    ctx.setCardCounter(ctx.source(), "blaster", (int) top.stream().filter(c -> laval(c) && c.zone() == ZoneType.GRAVEYARD).count());
                }), "ygocraft.select.mill_amount",
                        ctx -> java.util.stream.IntStream.rangeClosed(1, Math.min(5, deck(ctx).size())).mapToObj(i -> "ygocraft.option.count_" + i).toList())))
                .resolve(ctx -> {
                    int sent = ctx.cardCounter(ctx.source(), "blaster");
                    if (sent > 0 && up(ctx.source())) ctx.modifyStats(ctx.source(), 200 * sent, 0);
                }).build()));

        // Gem-Knight Amethyst — d'abord Invoqué par Fusion ; du Terrain au Cimetière : toutes les Magies / Pièges Posés reviennent en main.
        r.register(SimpleScript.of(71616908L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("sweep", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE
                                && !c.isFaceUp()).toList().forEach(ctx::returnToHand)).build()));

        // Lavalval Dragun — ajoutez 1 « Laval » du Deck à la main, puis envoyez 1 « Laval » de la main au Cimetière.
        r.register(SimpleScript.of(8611007L, on("stoke", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && deck(ctx).stream().anyMatch(Dt06cScriptsD::laval))
                .resolve(ctx -> {
                    var found = deck(ctx).stream().filter(Dt06cScriptsD::laval).toList();
                    if (found.isEmpty()) return;
                    CardInstance add = ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    var hand = new java.util.ArrayList<>(ctx.state().player(ctx.controller()).hand().stream().filter(Dt06cScriptsD::laval).toList());
                    hand.add(add);
                    CardInstance send = ctx.select("ygocraft.select.send_to_grave", hand, 1, 1).getFirst();
                    ctx.returnToHand(add);
                    ctx.shuffleDeck(ctx.controller());
                    if (ctx.state().card(add.uid).zone() != ZoneType.HAND) return;
                    ctx.then();
                    ctx.sendToGraveyard(ctx.state().card(send.uid));
                }).build()));

        // Lavalval Ignis — il attaque ou est attaqué, pendant la Damage Step : détachez 1 Matériel, +500 ATK (1 fois par combat).
        r.register(SimpleScript.of(3989465L, on("flare", EffectType.QUICK).allowedInDamageStep()
                .condition(ctx -> up(ctx.source()) && ctx.state().battleStep() == BattleStep.DAMAGE && ctx.attacker() != null
                        && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source())
                        && ctx.cardCounter(ctx.source(), "ignis") != battleKey(ctx))
                .cost(detachOncePerBattle())
                .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 500, 0, EffectContext.Until.END_OF_TURN); }).build()));

        // Particle Fusion — Fusion « Gem-Knight » avec le Terrain ; puis, du Cimetière, gagne l'ATK d'un Matériel.
        r.register(SimpleScript.of(39261576L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> !particleOptions(ctx).isEmpty())
                        .resolve(Dt06cScriptsD::particle).build(),
                on("grave_boost", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.previousCardCounter(ctx.source(), "particle") > 0)
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanish(), ctx -> {
                            ctx.setCostValue(ctx.previousCardCounter(ctx.source(), "particle") - 1);
                            ctx.banish(ctx.source());
                        })))
                        .target(Targeting.exactly(1, (ctx, c) -> {
                            int made = ctx.source().zone() == ZoneType.GRAVEYARD ? ctx.previousCardCounter(ctx.source(), "particle") - 1 : ctx.costValue();
                            CardInstance fusion = made < 0 ? null : ctx.state().card(made);
                            return fusion != null && up(fusion) && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && gemKnight(c)
                                    && ctx.fusionMaterialsOf(fusion).contains(c);
                        }))
                        .resolve(ctx -> {
                            CardInstance fusion = ctx.state().card(ctx.costValue());
                            CardInstance t = ctx.target(0);
                            if (fusion != null && up(fusion) && ctx.isStillValidTarget(t))
                                ctx.modifyStatsUntil(fusion, t.data.monster().atk(), 0, EffectContext.Until.END_OF_TURN);
                        }).build()));

        // Dustflame Blast — bannissez tous vos « Laval » du Cimetière : détruisez jusqu'à autant de cartes du Terrain.
        r.register(SimpleScript.of(38049934L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .destroysSpellTraps(ctx -> true)
                .condition(ctx -> !blastTargets(ctx).isEmpty())
                .cost(Cost.of(ctx -> {
                    var all = grave(ctx).stream().filter(Dt06cScriptsD::laval).toList();
                    return !all.isEmpty() && ctx.banishableGraveyardMonsters((c2, c) -> laval(c)).size() == all.size();
                }, ctx -> {
                    var all = ctx.banishableGraveyardMonsters((c2, c) -> laval(c));
                    ctx.setCostValue(all.size());
                    all.forEach(ctx::banish);
                }))
                .resolve(ctx -> {
                    var cards = blastTargets(ctx);
                    if (!cards.isEmpty())
                        ctx.destroyAll(ctx.select("ygocraft.select.destroy_cards", cards, 1, Math.min(ctx.costValue(), cards.size())));
                }).build()));
    }

    /** Une fois par combat : tour, attaquant et n° de son attaque. */
    private static int battleKey(EffectContext ctx) {
        CardInstance a = ctx.attacker();
        return ctx.state().turnNumber() * 10000 + a.uid * 10 + a.attacksThisTurn();
    }

    private static Cost detachOncePerBattle() {
        Cost detach = Cost.detach(1);
        return new Cost() {
            public boolean canPay(EffectContext ctx) { return detach.canPay(ctx); }
            public void pay(EffectContext ctx) { detach.pay(ctx); }
            public com.ygocraft.engine.effect.EffectParts.CostChoice choice(EffectContext ctx) { return detach.choice(ctx); }
            public void pay(EffectContext ctx, List<CardInstance> chosen) {
                ctx.setCardCounter(ctx.source(), "ignis", battleKey(ctx));
                detach.pay(ctx, chosen);
            }
        };
    }

    private static List<CardInstance> blastTargets(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source()).toList();
    }

    private static List<CardInstance> fieldMaterials(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.data.isMonster()).toList();
    }

    private static List<CardInstance> particleOptions(EffectContext ctx) {
        var pool = fieldMaterials(ctx).stream().map(ctx::materialData).toList();
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(f -> gemKnight(f) && f.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION
                        && MaterialRules.fusionPossible(f.data, pool)).toList();
    }

    private static void particle(EffectContext ctx) {
        var options = particleOptions(ctx);
        if (options.isEmpty()) return;
        CardInstance fusion = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
        var pool = fieldMaterials(ctx).stream().filter(c -> MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c))).toList();
        int n = MaterialRules.fusionCount(fusion.data);
        var mats = ctx.select("ygocraft.select.fusion_materials", pool, n, n);
        BattlePosition pos = ctx.choosePosition(fusion);
        if (!ctx.fusionSummon(fusion, mats)) return;
        ctx.summonedInPosition(fusion, pos);
        ctx.setCardCounter(ctx.source(), "particle", fusion.uid + 1);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter filter) { return on(key, EffectType.CONTINUOUS).restriction(kind, filter).build(); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
}
