package com.ygocraft.cards.glas;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.glas.GlasScripts.add;
import static com.ygocraft.cards.glas.GlasScriptsA.*;
import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.cards.potd.PotdScriptsB.leftDestroysLinked;
import static com.ygocraft.cards.potd.PotdScriptsB.link;
import static com.ygocraft.cards.potd.PotdScriptsB.linkedDestroysThis;
import static com.ygocraft.cards.glas.GlasScripts.samurai;
import static com.ygocraft.engine.effect.EffectContext.A_COUNTER;
import static com.ygocraft.engine.effect.EffectContext.FOG_COUNTER;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** GLAS, lot D : Magies et Pièges. */
final class GlasScriptsD {
    private GlasScriptsD() {}

    private static boolean normalMonster(EffectContext ctx, CardInstance c) {
        return c.data.isNormalMonster() || c.data.isGemini() && !ctx.isGeminiActive(c);
    }

    private static List<CardInstance> graveNormals(EffectContext ctx) {
        return summonable(ctx, me(ctx).graveyard(), c -> normalMonster(ctx, c));
    }

    /** Monstres de la main et du Terrain utilisables comme Matériels. */
    private static List<CardInstance> materials(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>(me(ctx).monsters());
        me(ctx).hand().stream().filter(c -> c.data.isMonster()).forEach(pool::add);
        return pool;
    }

    private static List<CardInstance> partners(EffectContext ctx, CardInstance fusion, CardInstance first) {
        return materials(ctx).stream().filter(c -> c != first
                && MaterialRules.fusion(fusion.data, List.of(ctx.materialData(first), ctx.materialData(c)))).toList();
    }

    /** Fusions Démon à 2 Matériels que « Dark Fusion » peut Invoquer maintenant. */
    private static List<CardInstance> darkTargets(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(f -> f.data.monster().frame() == MonsterFrame.FUSION
                && f.data.monster().race() == MonsterRace.FIEND && materials(ctx).stream().anyMatch(a -> !partners(ctx, f, a).isEmpty())).toList();
    }

    private static List<CardInstance> aMarked(EffectContext ctx, List<CardInstance> from) {
        return from.stream().filter(c -> c.isFaceUp() && ctx.cardCounter(c, A_COUNTER) > 0).toList();
    }

    private static SimpleScript mirror(long id, Attribute a) {
        return SimpleScript.of(id, act().build(), rule("mirror", RestrictionKind.NEGATE_ACTIVATED_MONSTER_EFFECTS,
                (ctx, c) -> c.data.isMonster() && ctx.hasAttribute(c, a)));
    }

    private static List<CardInstance> samuraiInGraves(EffectContext ctx, boolean mineOnly) {
        List<CardInstance> from = new ArrayList<>(me(ctx).graveyard());
        if (!mineOnly) from.addAll(foe(ctx).graveyard());
        return summonable(ctx, from, c -> samurai(c));
    }

    static void register(CardScriptRegistry r) {
        add(r, SimpleScript.of(69270537L, act().specialSummons()                                      // Contact Out
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> neosFusion(c)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && neosFusion(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    List<Long> wanted = t.data.monster().namedMaterials();
                    ctx.returnToHand(t);                                                               // retour à l'Extra Deck
                    List<CardInstance> found = new ArrayList<>();
                    for (long id : wanted)
                        me(ctx).deck().stream().filter(c -> c.data.id() == id && !found.contains(c) && ctx.canBeSpecialSummoned(c)).findFirst().ifPresent(found::add);
                    if (found.size() == wanted.size() && me(ctx).monsters().size() + found.size() <= 5) {
                        found.forEach(c -> ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK));
                        ctx.shuffleDeck(ctx.controller());
                    }
                }).build()));

        add(r, SimpleScript.of(96765646L, act().specialSummons()                                      // Swing of Memories
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !graveNormals(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> c.owner == ctx.controller() && c.zone() == ZoneType.GRAVEYARD && normalMonster(ctx, c)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance m = ctx.target(0);
                    if (ctx.isStillValidTarget(m) && ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m)))
                        ctx.destroyAtEndPhaseOfTurn(m, ctx.state().turnNumber());
                }).build()));

        add(r, SimpleScript.of(94820406L, act().specialSummons()                                      // Dark Fusion
                .condition(ctx -> !darkTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> fusions = darkTargets(ctx);
                    if (fusions.isEmpty()) return;
                    CardInstance f = ctx.select("ygocraft.select.fusion_monster", fusions, 1, 1).getFirst();
                    CardInstance a = ctx.select("ygocraft.select.fusion_materials",
                            materials(ctx).stream().filter(m -> !partners(ctx, f, m).isEmpty()).toList(), 1, 1).getFirst();
                    CardInstance b = ctx.select("ygocraft.select.fusion_materials", partners(ctx, f, a), 1, 1).getFirst();
                    BattlePosition position = ctx.choosePosition(f);
                    int gaia = Math.max(0, a.data.monster().atk()) + Math.max(0, b.data.monster().atk());
                    boolean ok = MaterialRules.darkOnly(f.data) ? ctx.darkFusionSummon(f, List.of(a, b), ZoneType.GRAVEYARD)
                            : ctx.fusionSummon(f, List.of(a, b));
                    if (!ok) return;
                    ctx.summonedInPosition(f, position);
                    int inc = f.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_TARGETED_BY_SOURCE_OPPONENT, (c2, c) -> c == f && c.incarnation() == inc);
                    if (Filters.hasName(f, "Evil HERO Dark Gaia")) ctx.setCardCounter(f, "gaia_atk", gaia);
                }).build()));

        add(r, SimpleScript.of(19980975L, act().drawsCards().destroysTargets().threatensMonsters()    // Diamond-Dust Cyclone
                .condition(ctx -> faceUpMonsters(ctx).stream().anyMatch(c -> fog(ctx, c) >= 4))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && fog(ctx, c) >= 4))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int n = fog(ctx, t) / 4;
                    if (ctx.destroy(t)) ctx.draw(ctx.controller(), n);
                }).build()));

        add(r, SimpleScript.of(55375684L, act().build(),                                              // Summon Cloud
                EffectDefinition.builder("call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && me(ctx).monsters().isEmpty() && !cloudCalls(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!me(ctx).monsters().isEmpty()) return;
                            List<CardInstance> options = cloudCalls(ctx);
                            if (options.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                            boolean grave = m.zone() == ZoneType.GRAVEYARD;
                            if (ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m)) && grave) ctx.destroy(ctx.source());
                        }).build()));

        add(r, SimpleScript.of(82760689L, act().drawsCards()                                          // Lucky Cloud
                .resolve(ctx -> ctx.atEndPhase(c2 -> {
                    java.util.Map<String, Long> names = c2.cardsSummonedThisTurn().stream().filter(c -> c.owner == c2.controller() && cloudian(c))
                            .collect(java.util.stream.Collectors.groupingBy(c -> c.data.name(), java.util.stream.Collectors.counting()));
                    if (names.values().stream().anyMatch(n -> n >= 2)) c2.draw(c2.controller(), 2);
                })).build()));

        add(r, SimpleScript.of(63741331L, act()                                                       // Fog Control
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && me(ctx).monsters().stream().anyMatch(m -> m != c && m.isFaceUp() && cloudian(m))))
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(c -> c.isFaceUp() && cloudian(c) && !ctx.targets().contains(c)).toList(), 1, (ctx, chosen) -> ctx.tribute(chosen.getFirst())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) addFog(ctx, ctx.target(0), 3); }).build()));

        add(r, SimpleScript.of(90135989L, act().build(),                                              // Cloudian Squall
                EffectDefinition.builder("squall", TRIGGER)
                        .when((ctx, e) -> up(ctx.source()) && standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> faceUpMonsters(ctx).forEach(c -> addFog(ctx, c, 1))).build()));

        add(r, SimpleScript.of(26120084L, act()                                                       // Super Double Summon
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && c.data.isGemini() && !ctx.isGeminiActive(c)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                        && c.isFaceUp() && c.data.isGemini() && !ctx.isGeminiActive(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.geminiSummon(t)) ctx.returnToHandAtEndOfTurn(t);
                }).build()));

        add(r, SimpleScript.of(51670553L, act()                                                       // Soul Devouring Bamboo Sword
                .condition(ctx -> ctx.state().monstersOnField().stream().anyMatch(m -> bambooArmed(ctx, m)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && bambooArmed(ctx, c)))
                .resolve(ctx -> {
                    ctx.setCardCounter(ctx.source(), "bamboo_target", ctx.target(0).uid + 1);
                    ctx.setCardCounter(ctx.source(), "bamboo_end", ctx.state().turnNumber() + 4);
                }).build(),
                EffectDefinition.builder("starve", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent()
                                && d.sourceUid() == ctx.cardCounter(ctx.source(), "bamboo_target") - 1)
                        .resolve(ctx -> ctx.skipNextPhase(ctx.opponent(), Phase.DRAW)).build(),
                EffectDefinition.builder("expire", TRIGGER)
                        .when((ctx, e) -> up(ctx.source()) && standbyOf(ctx, e, ctx.controller())
                                && ctx.state().turnNumber() >= ctx.cardCounter(ctx.source(), "bamboo_end"))
                        .resolve(ctx -> ctx.destroy(ctx.source())).build()));

        add(r, SimpleScript.of(27178262L, act().specialSummons()                                      // Cunning of the Six Samurai
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && samurai(c)) && !samuraiInGraves(ctx, false).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && samurai(c) && ctx.canBeSpecialSummoned(c)))
                .cost(Cost.choose("ygocraft.select.send_to_grave", ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && samurai(c)).toList(), 1,
                        (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst())))
                .resolve(ctx -> {
                    CardInstance m = ctx.target(0);
                    if (ctx.isStillValidTarget(m)) ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }).build()));

        add(r, SimpleScript.of(64163367L, act().build(),                                              // « A » Cell Incubator
                rule("absorb", RestrictionKind.GAINS_A_COUNTER_ON_REMOVAL, Filters.self()),
                EffectDefinition.builder("spill", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.previousCardCounter(ctx.source(), A_COUNTER) > 0)
                        .resolve(ctx -> {
                            List<CardInstance> options = faceUpMonsters(ctx);
                            java.util.Map<CardInstance, Integer> counts = new java.util.LinkedHashMap<>();
                            for (int i = 0; i < ctx.previousCardCounter(ctx.source(), A_COUNTER) && !options.isEmpty(); i++)
                                counts.merge(ctx.select("ygocraft.select.a_counter", options, 1, 1).getFirst(), 1, Integer::sum);
                            counts.forEach((m, n) -> ctx.setCardCounter(m, A_COUNTER, ctx.cardCounter(m, A_COUNTER) + n));
                        }).build()));

        add(r, SimpleScript.of(23282832L, act().specialSummons()                                      // Over Limit
                .condition(ctx -> !overLimit(ctx).isEmpty())
                .cost(Cost.payLp(500))
                .resolve(ctx -> overLimit(ctx).forEach(m -> {
                    if (ctx.state().player(m.owner).freeMonsterZone() >= 0) ctx.specialSummon(m, m.owner, BattlePosition.FACE_UP_DEFENSE);
                })).build()));

        add(r, SimpleScript.of(60306104L, act()                                                       // No Entry!!
                .condition(ctx -> ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp() && c.position().isAttack()))
                .resolve(ctx -> ctx.state().monstersOnField().stream().filter(c -> c.position().isAttack()).toList()
                        .forEach(c -> ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE))).build()));

        add(r, SimpleScript.of(18158397L, act().build(),                                              // Natural Disaster
                EffectDefinition.builder("havoc", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance c = up(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && !d.byBattle() ? ctx.state().card(d.uid()) : null;
                            return c != null && c.zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()
                                    && ctx.sentToGraveyardBy(c) != null && ctx.sentToGraveyardBy(c).name().contains("Cloudian");
                        })
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));

        add(r, SimpleScript.of(45653036L,                                                             // Rain Storm
                rain("small", 1000, 1), rain("big", 2000, 2)).destroysSpellTraps("storm#small", ctx -> true).destroysSpellTraps("storm#big", ctx -> true));

        add(r, SimpleScript.of(90557975L, act().inflictsDamage(DamageThreat.OPPONENT)                 // Updraft
                .condition(ctx -> fogOnField(ctx) > 0)
                .resolve(ctx -> {
                    int n = 0;
                    for (CardInstance c : faceUpMonsters(ctx)) {
                        n += fog(ctx, c);
                        ctx.setCardCounter(c, FOG_COUNTER, 0);
                    }
                    ctx.inflictDamage(ctx.opponent(), 300 * n);
                }).build()));

        add(r, SimpleScript.of(26956670L, act().specialSummons()                                      // Release from Stone
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !banishedRocks(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> banishedRocks(ctx).contains(c)))
                .resolve(ctx -> {
                    CardInstance m = ctx.target(0);
                    if (up(ctx.source()) && ctx.isStillValidTarget(m) && ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m))) link(ctx, m);
                }).build(), leftDestroysLinked(), linkedDestroysThis()));

        add(r, mirror(53341729L, Attribute.LIGHT));                                                   // Light-Imprisoning Mirror
        add(r, mirror(99735427L, Attribute.DARK));                                                    // Shadow-Imprisoning Mirror

        add(r, SimpleScript.of(84613836L, act().build(),                                              // Swiftstrike Armor
                EffectDefinition.builder("leap", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardDrawn d && d.player() == ctx.controller()
                                && ctx.state().phase() == Phase.DRAW && drawnSamurai(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance m = drawnSamurai(ctx);
                            if (m == null || me(ctx).freeMonsterZone() < 0) return;
                            BattlePosition position = ctx.choosePosition(m);
                            ctx.reveal(m);
                            ctx.specialSummon(m, ctx.controller(), position);
                        }).build()));

        add(r, SimpleScript.of(21007444L, act().specialSummons().inflictsDamage(DamageThreat.CONTROLLER)   // Double-Edged Sword Technique
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && samuraiInGraves(ctx, true).size() >= 2)
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && samurai(c)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    List<CardInstance> back = new ArrayList<>();
                    for (CardInstance m : ctx.targets())
                        if (ctx.isStillValidTarget(m) && ctx.specialSummon(m, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) back.add(m);
                    ctx.atEndPhase(c2 -> {
                        List<CardInstance> there = back.stream().filter(m -> m.zone() == ZoneType.MONSTER_ZONE).toList();
                        java.util.Map<CardInstance, Integer> atk = new java.util.HashMap<>();
                        there.forEach(m -> atk.put(m, c2.effectiveAtk(m)));
                        c2.destroyAll(there);                               // ensemble : « détruit à sa place » ne les sauve pas
                        int damage = there.stream().filter(m -> m.zone() != ZoneType.MONSTER_ZONE).mapToInt(atk::get).sum();
                        if (damage > 0) c2.inflictDamage(c2.controller(), damage);
                    });
                }).build()));

        add(r, SimpleScript.of(57006589L, act()                                                       // Energy-Absorbing Monolith
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                        && ctx.wouldInflictDamage(ctx.respondingTo(), ctx.controller()))
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.absorbDamage(ctx.respondingTo(), ctx.controller()); }).build()));

        add(r, SimpleScript.of(84491298L, act().threatensMonsters()                                   // Cell Explosion Virus
                .condition(ctx -> com.ygocraft.cards.mrd.MrdScripts.opponentJustAttacked(ctx) && ctx.attacker() != null
                        && ctx.cardCounter(ctx.attacker(), A_COUNTER) > 0)
                .resolve(ctx -> ctx.destroyAll(foe(ctx).monsters().stream().filter(c -> c.position().isAttack()).toList())).build()));

        add(r, SimpleScript.of(20985997L, act().destroysTargets().threatensMonsters().inflictsDamage(DamageThreat.BOTH)   // Detonator Circle "A"
                .condition(ctx -> !aMarked(ctx, ctx.state().monstersOnField()).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.cardCounter(c, A_COUNTER) > 0))
                .resolve(ctx -> {
                    if (ctx.isStillValidTarget(ctx.target(0)) && ctx.destroy(ctx.target(0))) {
                        ctx.inflictDamage(ctx.opponent(), 1000);
                        ctx.inflictDamage(ctx.controller(), 1000);
                    }
                }).build()));

        add(r, SimpleScript.of(57384901L, act()                                                       // Interdimensional Warp
                .condition(ctx -> ctx.controlCanChange() && !me(ctx).monsters().isEmpty() && !aMarked(ctx, foe(ctx).monsters()).isEmpty())
                .target(Targeting.oneEach((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller(),
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() && c.isFaceUp() && ctx.cardCounter(c, A_COUNTER) > 0))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (!ctx.isStillValidTarget(a) || !ctx.isStillValidTarget(b) || !ctx.controlCanChange()) return;
                    int mine = a.controller(), theirs = b.controller();
                    if (mine == theirs) return;
                    ctx.giveControl(a, theirs);
                    ctx.giveControl(b, mine);
                }).build()));

        add(r, SimpleScript.of(83778600L, act().specialSummons()                                      // Foolish Revival
                .condition(ctx -> foe(ctx).freeMonsterZone() >= 0 && !foe(ctx).graveyard().isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && c.data.isMonster()
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance m = ctx.target(0);
                    if (ctx.isStillValidTarget(m)) ctx.specialSummon(m, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE);
                }).build()));

        add(r, SimpleScript.of(19763315L, act()                                                       // An Unfortunate Report
                .resolve(ctx -> ctx.grantSecondBattlePhase(ctx.opponent())).build()));

        add(r, SimpleScript.of(90434926L, act().build(),                                              // Veil of Darkness
                EffectDefinition.builder("darkness", TRIGGER).optional().drawsCards()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardDrawn d && d.player() == ctx.controller()
                                && ctx.state().phase() == Phase.DRAW && !drawnDark(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> dark = drawnDark(ctx);
                            if (dark.isEmpty()) return;
                            List<CardInstance> chosen = ctx.select("ygocraft.select.send_to_grave", dark, 1, dark.size());
                            chosen.forEach(ctx::reveal);
                            chosen.forEach(ctx::sendToGraveyard);
                            ctx.draw(ctx.controller(), 1);
                        }).build()));

        add(r, SimpleScript.of(26533075L,                                                             // Security Orb
                act().condition(com.ygocraft.cards.mrd.MrdScripts::opponentJustAttacked)
                        .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.changePosition(t, t.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }).build(),
                EffectDefinition.builder("revenge", TRIGGER).destroysTargets().threatensMonsters().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.wasFaceUpWhenItLeftTheField(ctx.source())
                                && ctx.destroyedBy(ctx.source()) == ctx.opponent())
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        add(r, SimpleScript.of(81510157L, act().destroysTargets().threatensMonsters().recoversLp(DamageThreat.OPPONENT)   // Soul Taker
                .condition(ctx -> foe(ctx).monsters().stream().anyMatch(CardInstance::isFaceUp))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    if (ctx.isStillValidTarget(ctx.target(0)) && ctx.destroy(ctx.target(0))) ctx.gainLifePoints(ctx.opponent(), 1000);
                }).build()));

        add(r, SimpleScript.of(67227834L, com.ygocraft.cards.mrd.MrdScripts.equipActivation((ctx, c) ->   // Magic Formula
                        Filters.hasName(c, "Dark Magician") || Filters.hasName(c, "Dark Magician Girl"), 700, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo((ctx, c) -> Filters.hasName(c, "Dark Magician") || Filters.hasName(c, "Dark Magician Girl")),
                EffectDefinition.builder("refund", TRIGGER).recoversLp(DamageThreat.CONTROLLER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 1000)).build()));

        add(r, SimpleScript.of(42534368L, act().specialSummons()                                      // Silent Doom
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !graveNormals(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> c.owner == ctx.controller() && c.zone() == ZoneType.GRAVEYARD && normalMonster(ctx, c)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance m = ctx.target(0);
                    if (ctx.isStillValidTarget(m) && ctx.specialSummon(m, ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                        ctx.forbidAttackUntilTurn(m, Integer.MAX_VALUE);
                }).build()));
    }

    private static boolean neosFusion(CardInstance c) {
        return c.isFaceUp() && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION && c.data.text().contains("\"Elemental HERO Neos\"");
    }

    private static List<CardInstance> cloudCalls(EffectContext ctx) {
        List<CardInstance> from = new ArrayList<>(me(ctx).hand());
        from.addAll(me(ctx).graveyard());
        from.addAll(foe(ctx).graveyard());
        return me(ctx).freeMonsterZone() < 0 ? List.of() : summonable(ctx, from, c -> cloudian(c) && c.data.monster().level() <= 4);
    }

    private static boolean bambooArmed(EffectContext ctx, CardInstance m) {
        return m.isFaceUp() && ctx.state().allCards().stream().anyMatch(q -> q.zone() == ZoneType.SPELL_TRAP_ZONE && q.isFaceUp()
                && q.data.name().contains("Bamboo Sword") && !q.data.name().equals("Soul Devouring Bamboo Sword") && ctx.equippedMonster(q) == m);
    }

    private static List<CardInstance> overLimit(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && normalMonster(ctx, c)
                && c.data.monster().atk() <= 1000 && ctx.wasDestroyedByBattleThisTurn(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> banishedRocks(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                && c.data.isMonster() && c.data.monster().race() == MonsterRace.ROCK && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static CardInstance drawnSamurai(EffectContext ctx) {
        return ctx.triggerEvents().stream().filter(e -> e instanceof DuelEvent.CardDrawn d && d.player() == ctx.controller())
                .map(e -> ctx.state().card(((DuelEvent.CardDrawn) e).uid()))
                .filter(c -> c != null && c.zone() == ZoneType.HAND && c.data.isMonster() && samurai(c) && ctx.canBeSpecialSummoned(c))
                .findFirst().orElse(null);
    }

    private static List<CardInstance> drawnDark(EffectContext ctx) {
        return ctx.triggerEvents().stream().filter(e -> e instanceof DuelEvent.CardDrawn d && d.player() == ctx.controller())
                .map(e -> ctx.state().card(((DuelEvent.CardDrawn) e).uid()))
                .filter(c -> c != null && c.zone() == ZoneType.HAND && c.data.isMonster() && ctx.hasAttribute(c, Attribute.DARK)).toList();
    }

    /** Une des deux formes de « Rain Storm » : baisser l'ATK d'un « Cloudian » de {@code cost} pour détruire {@code n} cartes adverses. */
    private static EffectDefinition rain(String key, int cost, int n) {
        return EffectDefinition.builder("storm#" + key, CARD_ACTIVATION).destroysTargets().threatensMonsters()
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && cloudian(c) && ctx.effectiveAtk(c) >= cost)
                        && foeCards(ctx, n).size() >= n)
                .target(Targeting.exactly(n, (ctx, c) -> foeCards(ctx, n).contains(c)))
                .resolve(ctx -> {
                    List<CardInstance> mine = me(ctx).monsters().stream().filter(c -> c.isFaceUp() && cloudian(c) && ctx.effectiveAtk(c) >= cost).toList();
                    if (mine.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.destroy", mine, 1, 1).getFirst();
                    List<CardInstance> doomed = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    ctx.modifyStats(m, -cost, 0);
                    ctx.destroyAll(doomed);
                }).build();
    }

    private static List<CardInstance> foeCards(EffectContext ctx, int n) {
        List<CardInstance> all = new ArrayList<>(foe(ctx).spellTraps());
        if (n == 2) foe(ctx).monsters().stream().filter(c -> !all.contains(c)).forEach(all::add);
        return all;
    }
}
