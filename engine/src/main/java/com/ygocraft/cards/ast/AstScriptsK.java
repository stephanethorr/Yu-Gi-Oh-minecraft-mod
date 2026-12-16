package com.ygocraft.cards.ast;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.ast.AstScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * AST, lot K : Invocations Spéciales depuis le Deck — excavation (Monster Gate, Enchanting Fitting Room), Human-Wave Tactics,
 * Ninjitsu Art of Transformation, et « 7 ».
 */
public final class AstScriptsK {
    private AstScriptsK() {}

    static final BattlePosition UP = BattlePosition.FACE_UP_ATTACK;

    static void register(CardScriptRegistry r) {
        // Monster Gate — Tribute 1 monster; excavate cards from the top of your Deck until you excavate a monster that can be Normal
        // Summoned/Set. Special Summon it, also send the other excavated cards to the GY.
        add(r, SimpleScript.of(43040603L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(ctx::canBeNormalSummonedOrSet))
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> List.copyOf(ctx.state().player(ctx.controller()).monsters()), 1,
                        (ctx, chosen) -> ctx.tribute(chosen.getFirst())))
                .resolve(ctx -> {
                    List<CardInstance> dug = ctx.excavateUntil(ctx.controller(), ctx::canBeNormalSummonedOrSet);
                    if (dug.isEmpty()) { ctx.shuffleDeck(ctx.controller()); return; }
                    CardInstance hit = dug.getLast();
                    boolean summoned = ctx.specialSummon(hit, ctx.controller(), UP);
                    for (CardInstance c : dug) if (c != hit || !summoned) ctx.sendToGraveyard(c);
                }).build()));

        // Enchanting Fitting Room — Pay 800 LP; excavate the top 4 cards of your Deck and Special Summon all excavated Level 3 or lower
        // Normal Monsters, also, after that, shuffle the rest back into your Deck.
        add(r, SimpleScript.of(30531525L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> freeZones(ctx) > 0 && ctx.state().player(ctx.controller()).deck().size() > 3)
                .cost(Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > 800, ctx -> ctx.payLifePoints(800)))
                .resolve(ctx -> {
                    List<CardInstance> summonable = ctx.state().player(ctx.controller()).deck().stream().limit(4)
                            .filter(c -> c.data.isNormalMonster() && c.data.monster().level() <= 3 && ctx.canBeSpecialSummoned(c, UP)).toList();
                    int room = freeZones(ctx);
                    List<CardInstance> chosen = summonable.size() > room && room > 0
                            ? ctx.select("ygocraft.select.special_summon", summonable, room, room) : summonable;
                    ctx.excavate(ctx.controller(), 4);
                    for (CardInstance c : summonable) {
                        if (chosen.contains(c) && room-- > 0) ctx.specialSummon(c, ctx.controller(), UP);
                        else ctx.sendToGraveyard(c);                                  // pas de place : envoyé au Cimetière
                    }
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Human-Wave Tactics — During the End Phase of each turn, select a number of Level 2 or lower Normal Monsters from your Deck equal
        // to the number of your Level 2 or lower Normal Monsters destroyed as a result of battle during that turn, and Special Summon
        // them. The Deck is then shuffled.
        add(r, new SimpleScript(30353551L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("wave", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && e instanceof DuelEvent.PhaseChanged p
                                && p.phase() == Phase.END && !fallenSmall(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = ctx.state().player(ctx.controller()).deck().stream()
                                    .filter(c -> c.data.isNormalMonster() && c.data.monster().level() <= 2 && ctx.canBeSpecialSummoned(c, UP)).toList();
                            int n = Math.min(fallenSmall(ctx).size(), pool.size());
                            if (n == 0) return;
                            List<CardInstance> picked = ctx.select("ygocraft.select.special_summon", pool, n, n);
                            int room = freeZones(ctx);
                            List<CardInstance> summoned = picked.size() > room && room > 0
                                    ? ctx.select("ygocraft.select.special_summon", picked, room, room) : picked;
                            for (CardInstance c : picked) {
                                if (summoned.contains(c) && room-- > 0) ctx.specialSummon(c, ctx.controller(), UP);
                                else ctx.sendToGraveyard(c);
                            }
                            ctx.shuffleDeck(ctx.controller());
                        }).build())));

        // Ninjitsu Art of Transformation — Activate by Tributing 1 face-up "Ninja" monster; Special Summon 1 Beast, Winged Beast or Insect
        // monster from your hand or Deck whose Level is ≤ the Tributed monster's Level +3. When this card leaves the field, destroy that monster.
        add(r, new SimpleScript(70861343L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> ninja(ctx, c)
                                && !beasts(ctx, ctx.level(c) + 3).isEmpty()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                        .filter(c -> ninja(ctx, c) && !beasts(ctx, ctx.level(c) + 3).isEmpty()).toList(), 1,
                                (ctx, chosen) -> { ctx.setCostValue(ctx.level(chosen.getFirst()) + 3); ctx.tribute(chosen.getFirst()); }))
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            List<CardInstance> pool = beasts(ctx, ctx.costValue());
                            if (pool.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
                            if (ctx.specialSummon(m, ctx.controller(), UP)) ctx.setCardCounter(m, "ninjitsu", ctx.source().uid + 1);
                        }).build(),
                EffectDefinition.builder("collapse", EffectType.TRIGGER).threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField())
                        .resolve(ctx -> ctx.state().monstersOnField().stream()
                                .filter(c -> ctx.cardCounter(c, "ninjitsu") == ctx.source().uid + 1).toList().forEach(ctx::destroy)).build())));

        // 7 — When there are 3 face-up "7" cards on your side of the field, draw 3 cards from your Deck. Then destroy all "7" cards.
        // When this card is sent directly from the field to your Graveyard, increase your Life Points by 700 points.
        add(r, new SimpleScript(67048711L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards().destroysSpellTraps(ctx -> sevens(ctx, ctx.controller()) >= 3)
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField() || sevens(ctx, ctx.controller()) != 3) return;
                            ctx.draw(ctx.controller(), 3);
                            ctx.then();
                            ctx.destroyAll(ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp()
                                    && c.data.name().equals("7")).toList());
                        }).build(),
                EffectDefinition.builder("lucky", EffectType.TRIGGER).recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.gainLifePoints(ctx.source().owner, 700)).build())));
    }

    private static int freeZones(EffectContext ctx) {
        return (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
    }

    /** Vos monstres Normaux de Niveau 2 ou moins détruits au combat pendant ce tour. */
    private static List<CardInstance> fallenSmall(EffectContext ctx) {
        return ctx.myMonstersDestroyedByBattleThisTurn().stream().filter(c -> c.data.isNormalMonster() && c.data.monster().level() <= 2).toList();
    }

    private static boolean ninja(EffectContext ctx, CardInstance c) {
        return c.isFaceUp() && ctx.level(c) > 0 && Filters.isArchetype(c, "Ninja");
    }

    /** Bête / Bête Ailée / Insecte de Niveau ≤ {@code level}, dans la main ou le Deck. */
    private static List<CardInstance> beasts(EffectContext ctx, int level) {
        var p = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : java.util.stream.Stream.concat(p.hand().stream(), p.deck().stream()).toList())
            if (c.data.isMonster() && c.data.monster().level() <= level && ctx.canBeSpecialSummoned(c, UP) && switch (ctx.race(c)) {
                case BEAST, WINGED_BEAST, INSECT -> true;
                default -> false;
            }) out.add(c);
        return out;
    }

    /** « 7 » face recto dans la zone Magie/Piège de {@code player}. */
    private static int sevens(EffectContext ctx, int player) {
        return (int) ctx.state().player(player).spellTraps().stream().filter(c -> c.isFaceUp() && c.data.name().equals("7")).count();
    }
}
