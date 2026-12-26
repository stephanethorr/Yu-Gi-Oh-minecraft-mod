package com.ygocraft.cards.abyr;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.MonsterRace;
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
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/** Abyss Rising, lot E : Héraldique, Numbers, ZW et cartes liées (CBLZ, ZTIN, promos). */
final class AbyrScriptsE {
    private AbyrScriptsE() {}

    static void register(CardScriptRegistry r) {
        heraldic(r);
        numbers(r);
        zexalWeapons(r);
        others(r);
    }

    // ------------------------------------------------------------------ Heraldic Beast

    private static void heraldic(CardScriptRegistry r) {
        // Heraldic Beast Aberconway
        add(r, 60316373L, on("grave_recall", EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard() && twin(ctx) != null)
                .cost(Cost.banishing(Cost.of(ctx -> twin(ctx) != null, ctx -> ctx.banish(twin(ctx)))))
                .target(new Targeting(1, 1, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && heraldicBeast(c), null, true, null))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                }));

        // Heraldic Beast Berners Falcon
        add(r, 96704018L, on("level", EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                .condition(ctx -> !highLevels(ctx).isEmpty())
                .resolve(ctx -> highLevels(ctx).forEach(c -> ctx.setCardCounter(c, DuelEngine.LEVEL_FIXED_KEY, 4))));

        // Heraldic Beast Basilisk — après le calcul des dommages : détruit le monstre adverse qui l'a combattue (le moteur
        // détruit les perdants avant de relever les déclencheurs : le monstre affronté est retenu à la déclaration d'attaque).
        add(r, 56921677L,
                on("track", EffectType.CONTINUOUS).onEvent(com.ygocraft.engine.effect.EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    int me = ctx.source().uid;
                    int foe = a.attackerUid() == me ? a.targetUid() : a.targetUid() == me ? a.attackerUid() : -1;
                    ctx.setCardCounter(ctx.source(), "foe", foe + 1);
                })),
                on("petrify", EffectType.TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && foe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance f = foe(ctx);
                            ctx.setCardCounter(ctx.source(), "foe", 0);
                            if (f != null) ctx.destroy(f);
                        }));

        // Heraldic Beast Eale
        add(r, 82315772L, on("herd", EffectType.CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && heraldicBeast(c)).count() >= 2));

        // Heraldic Beast Twin-Headed Eagle
        add(r, 19310321L, on("grave_attach", EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard())
                .cost(Cost.banishing(Cost.of(ctx -> true, ctx -> ctx.banish(ctx.source()))))
                .target(new Targeting(3, 3, (ctx, c) -> c != ctx.source() && (emptyXyz(ctx, c)
                        || myGrave(ctx, c) && c.data.isMonster() && heraldicBeast(c)))
                        .withSetRule((ctx, s) -> s.stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE).count() == 1 && s.size() == 3))
                .resolve(ctx -> {
                    CardInstance xyz = ctx.targets().stream().filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE).findFirst().orElse(null);
                    if (xyz == null || !ctx.isStillValidTarget(xyz) || !xyz.isFaceUp()) return;
                    ctx.targets().stream().filter(c -> c != null && c != xyz && c.zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(c))
                            .toList().forEach(c -> ctx.attachMaterial(c, xyz));
                }));

        // Heraldic Beast Unicorn
        add(r, 45705025L, on("grave_revive", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard() && room(ctx))
                .cost(Cost.banishing(Cost.of(ctx -> true, ctx -> ctx.banish(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && myGrave(ctx, c) && c.data.isMonster() && c.data.monster().isXyz()
                        && c.data.monster().race() == MonsterRace.PSYCHIC && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    CardInstance back = ctx.state().card(t.uid);
                    if (back != null) ctx.negateEffects(back);
                }));

        // Heraldic Beast Leo
        add(r, 82293134L,
                on("note", EffectType.CONTINUOUS).onEvent(com.ygocraft.engine.effect.EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                            && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        ctx.setCardCounter(ctx.source(), "leo_turn", ctx.state().turnNumber());
                })),
                on("fade", EffectType.TRIGGER).threatensMonsters()
                        .when((ctx, e) -> endPhase(e) && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "leo_turn") == ctx.state().turnNumber())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }),
                on("roar", EffectType.TRIGGER).hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> search(ctx, c -> c.data.isMonster() && heraldicBeast(c) && !c.data.name().equals("Heraldic Beast Leo"))));

        // Heraldry Reborn
        add(r, 84220251L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && heraldicBeast(c) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Heraldry Change
        add(r, 17536995L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> com.ygocraft.cards.mrd.MrdScripts.opponentJustAttacked(ctx) && room(ctx) && !inHand(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = inHand(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) {
                        ctx.then();
                        ctx.endBattlePhase();
                    }
                }));

        // Advanced Heraldry Art — 2 Heraldic du Cimetière, puis, juste après, leur Invocation Xyz.
        add(r, 61314842L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).roomForMonster(-1) && freeZones(ctx) >= 2)
                .target(new Targeting(2, 2, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && heraldicBeast(c) && ctx.canBeSpecialSummoned(c))
                        .withSetRule((ctx, s) -> s.size() == 2 && ctx.state().player(ctx.controller()).extraDeck().stream()
                                .anyMatch(x -> x.data.isMonster() && x.data.monster().isXyz()
                                        && MaterialRules.xyz(x.data, s.stream().map(c -> c.data).toList()))))
                .resolve(ctx -> {
                    List<CardInstance> two = ctx.targets();
                    if (two.stream().anyMatch(c -> !ctx.isStillValidTarget(c)) || freeZones(ctx) < 2) return;
                    List<BattlePosition> positions = two.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < 2; i++) ctx.specialSummon(two.get(i), ctx.controller(), positions.get(i));
                    int a = two.get(0).uid, b = two.get(1).uid;
                    ctx.andThen(next -> {
                        List<CardInstance> mats = java.util.stream.Stream.of(a, b).map(u -> next.state().card(u)).toList();
                        List<CardInstance> xyz = next.state().player(next.controller()).extraDeck().stream()
                                .filter(x -> x.data.isMonster() && x.data.monster().isXyz() && next.xyzSummonable(x, mats)).toList();
                        if (xyz.isEmpty()) return;
                        CardInstance x = next.select("ygocraft.select.special_summon", xyz, 1, 1).getFirst();
                        next.xyzSummon(x, mats, next.choosePosition(x));
                    });
                }));
    }

    // ------------------------------------------------------------------ Numbers

    private static void numbers(CardScriptRegistry r) {
        // Number 9: Dyson Sphere
        add(r, 1992816L,
                on("shell", EffectType.QUICK).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() == ctx.opponent()
                                && ctx.state().battleStep() != BattleStep.DAMAGE && ctx.overlayCount(ctx.source()) > 0
                                && ctx.attackTarget() == ctx.source() && ctx.cardCounter(ctx.source(), "shell") != attackId(ctx))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCardCounter(ctx.source(), "shell", attackId(ctx))))
                        .resolve(ctx -> { if (ctx.attackTarget() == ctx.source()) ctx.negateAttack(); }),
                on("absorb", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && up(ctx.source())
                                && ctx.overlayCount(ctx.source()) == 0)
                        .target(Targeting.exactly(2, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && c.zone() == ZoneType.GRAVEYARD).toList()
                                    .forEach(c -> ctx.attachMaterial(c, ctx.source()));
                            ctx.reopenAttackWindow();
                        }),
                on("pierce", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1 && outclassed(ctx))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (!up(me) || !outclassed(ctx)) return;
                            int life = me.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c == me && c.incarnation() == life);
                        }));

        // Number 8: Heraldic King Genom-Heritage
        add(r, 47387961L, on("heritage", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.data.monster().isXyz()))
                .resolve(ctx -> {
                    CardInstance me = ctx.source(), t = ctx.target(0);
                    if (!up(me) || !ctx.isStillValidTarget(t) || !up(t)) return;
                    String name = t.data.name();
                    int atk = ctx.effectiveAtk(t), life = t.incarnation();
                    ctx.copyUntilEndPhase(me, t);
                    ctx.renameThisTurn(me, name);
                    ctx.setOriginalAtk(me, atk, EffectContext.Until.END_OF_TURN);
                    ctx.setFinalAtkThisTurn(t, 0);
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c == t && c.incarnation() == life);
                }));

        // Number 50: Blackship of Corn
        add(r, 51735257L, on("harvest", EffectType.IGNITION).oncePerTurn().inflictsDamage((ctx, p) -> p == ctx.opponent())
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detachAnd(1, ctx -> ctx.source().attacksThisTurn() == 0, ctx -> {
                    CardInstance me = ctx.source();
                    int life = me.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c == me && c.incarnation() == life);
                }))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()
                        && ctx.effectiveAtk(c) <= ctx.effectiveAtk(ctx.source())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int uid = t.uid;
                    ctx.sendToGraveyard(t);
                    CardInstance gone = ctx.state().card(uid);
                    if (gone != null && gone.zone() == ZoneType.GRAVEYARD) ctx.inflictDamage(ctx.opponent(), 1000);
                }));

        // Number 40: Gimmick Puppet of Strings
        add(r, 75433814L,
                on("strings", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !others(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            List<CardInstance> all = others(ctx);
                            all.forEach(c -> ctx.setCardCounter(c, STRING, ctx.cardCounter(c, STRING) + 1));
                            if (!all.isEmpty() && up(ctx.source())) ctx.setCardCounter(ctx.source(), "placed", ctx.state().turnNumber());
                        }),
                on("cut", EffectType.TRIGGER).inflictsDamage((ctx, p) -> p == ctx.opponent()).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> endPhase(e) && up(ctx.source()) && ctx.state().turnPlayer() != ctx.controller()
                                && ctx.cardCounter(ctx.source(), "placed") > 0 && !stringed(ctx).isEmpty())
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), "placed", 0);
                            List<CardInstance> doomed = stringed(ctx);
                            List<Integer> uids = doomed.stream().map(c -> c.uid).toList();
                            ctx.destroyAll(doomed);
                            long gone = uids.stream().map(u -> ctx.state().card(u)).filter(c -> c == null || c.zone() != ZoneType.MONSTER_ZONE).count();
                            if (gone > 0) {
                                ctx.then();
                                ctx.inflictDamage(ctx.opponent(), (int) gone * 500);
                            }
                        }));

        // Number 61: Volcasaurus
        add(r, 29669359L,
                on("note", EffectType.CONTINUOUS).onEvent(com.ygocraft.engine.effect.EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid && a.targetUid() == Action.DeclareAttack.DIRECT)
                        ctx.setCardCounter(ctx.source(), "direct", ctx.state().turnNumber());
                })),
                on("erupt", EffectType.IGNITION).oncePerTurn().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysTargets()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detachAnd(1, ctx -> ctx.cardCounter(ctx.source(), "direct") != ctx.state().turnNumber(), ctx -> {
                            CardInstance me = ctx.source();
                            int life = me.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (c2, c) -> c == me && c.incarnation() == life);
                        }))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.opponent()) return;
                            int atk = Math.max(0, ctx.originalAtk(t));
                            if (ctx.destroy(t) && atk > 0) ctx.inflictDamage(ctx.opponent(), atk);
                        }));

        // Number 19: Freezadon — le remplacement est dans Cost.detach (le moteur lit ce texte sur la carte).
        add(r, 55067058L, on("lend", EffectType.CONTINUOUS));

        // Number 56: Gold Rat
        add(r, 55935416L, on("hoard", EffectType.IGNITION).oncePerTurn().drawsCards()
                .condition(ctx -> up(ctx.source()) && !ctx.state().player(ctx.controller()).deck().isEmpty())
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    int before = ctx.state().player(ctx.controller()).hand().size();
                    ctx.draw(ctx.controller(), 1);
                    if (ctx.state().player(ctx.controller()).hand().size() <= before) return;
                    ctx.andThen(next -> {
                        List<CardInstance> hand = next.state().player(next.controller()).hand();
                        if (hand.isEmpty()) return;
                        next.shuffleIntoDeckOf(next.select("ygocraft.select.hand_to_deck", List.copyOf(hand), 1, 1).getFirst(), next.controller());
                    });
                }));

        // Number 88: Gimmick Puppet of Leo
        add(r, 48995978L, on("destiny", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1 && ctx.overlayCount(ctx.source()) > 0
                        && ctx.state().player(ctx.controller()).spellTraps().stream().noneMatch(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE))
                .cost(Cost.of(ctx -> true, EffectContext::noBattlePhaseThisTurn))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (!up(me) || !ctx.detachMaterials(me, 1)) return;
                    int n = ctx.cardCounter(me, DESTINY) + 1;
                    ctx.setCardCounter(me, DESTINY, n);
                    if (n >= 3) ctx.decideDuel(ctx.controller(), "puppet_leo");
                }));

        // Number 92: Heart-eartH Dragon
        add(r, 97403510L,
                rule("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                rule("mirror", RestrictionKind.REFLECT_BATTLE_DAMAGE, Filters.self()),
                on("erase", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> endPhase(e) && up(ctx.source()) && ctx.state().turnPlayer() == ctx.opponent() && !fresh(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> fresh(ctx).forEach(ctx::banish)),
                on("rebirth", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.materialsWhenItLeftTheField(ctx.source()) > 0)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.GRAVEYARD || !room(ctx) || !ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me))) return;
                            CardInstance back = ctx.state().card(me.uid);
                            int gone = (int) ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.BANISHED).count();
                            if (back != null && gone > 0) ctx.modifyStats(back, 1000 * gone, 0);
                        }));

        // Number 53: Heart-eartH
        add(r, 23998625L,
                on("swell", EffectType.TRIGGER).oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && up(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance foe = ctx.attacker();
                            if (foe != null && up(ctx.source()))
                                ctx.modifyStatsUntil(ctx.source(), Math.max(0, ctx.originalAtk(foe)), 0, EffectContext.Until.END_OF_TURN);
                        }),
                rule("shield", RestrictionKind.MAY_DETACH_INSTEAD, Filters.self()),
                on("ascend", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && !d.byBattle()
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()) && ctx.materialsWhenItLeftTheField(ctx.source()) == 0)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && heartDragon(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance d = heartDragon(ctx);
                            if (d != null && ctx.source().zone() == ZoneType.GRAVEYARD) ctx.xyzSummonOver(d, ctx.source(), ctx.choosePosition(d));
                        }));
    }

    // ------------------------------------------------------------------ ZW

    private static void zexalWeapons(CardScriptRegistry r) {
        // ZW - Lightning Blade
        add(r, 45082499L,
                equipFromHand(1200),
                equipFromField("equip", 1200, 0),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                rule("guard", RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT, (ctx, c) -> ctx.equippedMonster(ctx.source()) != null
                        && c.controller() == ctx.controller() && c.isFaceUp() && c.data.name().startsWith("ZW -")),
                rule("instead", RestrictionKind.DESTROYED_INSTEAD_BY_EFFECT, (ctx, c) -> c == ctx.equippedMonster(ctx.source())));

        // ZW - Tornado Bringer
        add(r, 81471108L,
                equipFromHand(1300),
                equipFromField("equip", 1300, 0),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                rule("guard", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                rule("instead", RestrictionKind.DESTROYED_INSTEAD_IN_BATTLE, (ctx, c) -> c == ctx.equippedMonster(ctx.source())));

        // ZW - Ultimate Shield
        add(r, 18865703L,
                on("recover", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        .condition(ctx -> room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                                && c.data.isMonster() && c.data.monster().isXyz() && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                equipFromField("equip", 0, 2000),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false));

        // ZW - Leo Arms
        add(r, 60992364L,
                rule("no_direct", RestrictionKind.CANNOT_ATTACK_DIRECTLY, Filters.self()),
                on("search", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).deck().stream().anyMatch(AbyrScriptsE::zw))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> search(ctx, AbyrScriptsE::zw)),
                equipFromField("equip", 3000, 0),
                on("note", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance holder = ctx.equippedMonster(ctx.source());
                    if (holder != null && e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == holder.uid)
                        ctx.setCardCounter(ctx.source(), "attacked", ctx.state().turnNumber());
                }),
                on("twice", EffectType.QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.state().turnPlayer() == ctx.controller()
                                && ctx.state().phase() == Phase.BATTLE && ctx.state().chain().isEmpty()
                                && ctx.equippedMonster(ctx.source()) != null
                                && ctx.cardCounter(ctx.source(), "attacked") == ctx.state().turnNumber())
                        .cost(Cost.of(ctx -> ctx.equippedMonster(ctx.source()) != null, ctx -> {
                            ctx.setCostValue(ctx.equippedMonster(ctx.source()).uid);
                            ctx.sendToGraveyard(ctx.source());
                        }))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.costValue());
                            if (m == null || !up(m)) return;
                            int life = m.incarnation();
                            CardFilter it = (c2, c) -> c == m && c.incarnation() == life;
                            ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, it);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, it);
                        }));
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Mystical Fairy Elfuria
        add(r, 85239662L, on("harmony", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && !winds(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.reveal", AbyrScriptsE::winds, 1, (ctx, s) -> {
                    ctx.reveal(s.getFirst());
                    ctx.setCostValue(ctx.level(s.getFirst()));
                }))
                .resolve(ctx -> {
                    int level = ctx.costValue(), turn = ctx.state().turnNumber();
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_XYZ_MATERIAL, (c2, c) -> c2.level(c) != level,
                            turn + (ctx.state().turnPlayer() == ctx.opponent() ? 0 : 1));
                }));

        // Electromagnetic Bagworm
        add(r, 7914843L,
                on("flip", EffectType.FLIP)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.race(c) == MonsterRace.MACHINE))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || ctx.race(t) != MonsterRace.MACHINE) return;
                            int owner = t.controller(), me = ctx.controller(), life = t.incarnation(), now = ctx.state().turnNumber();
                            if (!ctx.takeControl(t, null)) return;
                            int back = ctx.state().turnPlayer() != me ? now + 1 : ctx.state().phase() == Phase.END ? now + 2 : now;
                            ctx.atEndPhaseOfTurn(back, c2 -> {
                                if (up(t) && t.incarnation() == life && t.controller() == me) c2.giveControl(t, owner);
                            });
                        }),
                on("short", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                        .resolve(ctx -> List.copyOf(ctx.state().monstersOnField()).stream()
                                .filter(m -> m.isFaceUp() && ctx.destroyedByBattleThisTurn(m).contains(ctx.source()))
                                .forEach(m -> ctx.modifyStats(m, -500, -500))));

        // Triple Star Trion
        add(r, 34796454L, on("return", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> endPhase(e) && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.sentToGraveyardThisTurn(ctx.source())
                        && ctx.cardsSummonedThisTurn().stream().anyMatch(m -> ctx.tributedForSummonOf(ctx.source(), m)))
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() == ZoneType.GRAVEYARD && room(ctx)) ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me));
                }));

        // Amarylease
        add(r, 18988391L, on("grave_fertilize", EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard()
                        && ctx.state().turnPlayer() == ctx.controller())
                .cost(Cost.banishing(Cost.of(ctx -> true, ctx -> ctx.banish(ctx.source()))))
                .resolve(EffectContext::reduceNextNormalSummonTributes));

        // Dice-nied — le dé est lancé à chaque Invocation Spéciale adverse (aussi si activé à ce moment-là).
        add(r, 31863912L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .resolve(ctx -> dice(ctx, ctx.recentEvents())),
                on("roll", EffectType.TRIGGER)
                        .when((ctx, e) -> ctx.source().isFaceUp() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && theirSpecial(ctx, e))
                        .resolve(ctx -> dice(ctx, ctx.triggerEvents())));

        // Shore Knight
        add(r, 14771222L, on("tide", EffectType.TRIGGER).oncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null
                        && p.from().isFaceUp())
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(c -> water(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(c -> water(ctx, c)).toList();
                    if (found.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_gy", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Aye-Iron
        add(r, 42969214L, on("forge", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.of(ctx -> ctx.source().attacksThisTurn() == 0, ctx -> {
                    CardInstance me = ctx.source();
                    int life = me.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c == me && c.incarnation() == life);
                }))
                .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 400, 0); }));

        // Magic Deflector
        add(r, 96474800L, on("activate", EffectType.CARD_ACTIVATION)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c.zone().isOnField()
                        && c.data.isSpell() && switch (c.data.spellType()) {
                            case EQUIP, FIELD, CONTINUOUS, QUICK_PLAY -> true;
                            default -> false;
                        })));
    }

    // ------------------------------------------------------------------ aides

    private static final String STRING = "shown_string", DESTINY = "shown_destiny";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static void add(CardScriptRegistry r, long id, Object... effects) {
        r.register(SimpleScript.of(id, java.util.Arrays.stream(effects)
                .map(e -> e instanceof EffectDefinition.Builder b ? b.build() : (EffectDefinition) e).toArray(EffectDefinition[]::new)));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).roomForMonster(-1); }

    private static int freeZones(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return 5 - (int) p.monsters().stream().filter(c -> c.sequence() < 5).count();
    }

    private static boolean myGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static boolean heraldicBeast(CardInstance c) { return Filters.isArchetype(c, "Heraldic Beast"); }

    private static boolean zw(CardInstance c) { return c.data.isMonster() && c.data.name().startsWith("ZW -"); }

    private static boolean endPhase(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null && p.timing() == null;
    }

    private static boolean water(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.WATER);
    }

    private static CardInstance twin(EffectContext ctx) {
        return ctx.state().player(ctx.source().owner).graveyard().stream()
                .filter(c -> c != ctx.source() && c.data.id() == ctx.source().data.id()).findFirst().orElse(null);
    }

    private static List<CardInstance> highLevels(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && !c.data.monster().isXyz() && ctx.level(c) >= 5).toList();
    }

    private static CardInstance foe(EffectContext ctx) {
        int v = ctx.cardCounter(ctx.source(), "foe");
        if (v == 0 && ctx.source().zone() == ZoneType.GRAVEYARD) v = ctx.previousCardCounter(ctx.source(), "foe");   // détruite au combat
        CardInstance f = v <= 0 ? null : ctx.state().card(v - 1);
        return f != null && f.zone() == ZoneType.MONSTER_ZONE && f.controller() != ctx.controller() ? f : null;
    }

    private static boolean emptyXyz(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && c.data.monster().isXyz() && ctx.overlayCount(c) == 0;
    }

    private static List<CardInstance> inHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && heraldicBeast(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void search(EffectContext ctx, java.util.function.Predicate<CardInstance> which) {
        List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(which).toList();
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    /** Identifie l'attaque en cours (« une fois par Battle Step »). */
    private static int attackId(EffectContext ctx) {
        CardInstance a = ctx.attacker();
        return a == null ? -1 : ctx.state().turnNumber() * 10_000 + a.uid * 10 + a.attacksThisTurn();
    }

    private static boolean outclassed(EffectContext ctx) {
        int mine = ctx.effectiveAtk(ctx.source());
        return ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.effectiveAtk(c) > mine);
    }

    private static List<CardInstance> others(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(c -> c != ctx.source() && c.isFaceUp()).toList();
    }

    private static List<CardInstance> stringed(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && ctx.cardCounter(c, STRING) > 0).toList();
    }

    /** Cartes adverses Invoquées Normalement / Spécialement ou Posées pendant ce tour. */
    private static List<CardInstance> fresh(EffectContext ctx) {
        var p = ctx.state().player(ctx.opponent());
        return java.util.stream.Stream.concat(p.monsters().stream(), p.spellTraps().stream()).distinct()
                .filter(ctx::summonedOrSetThisTurn).toList();
    }

    private static CardInstance heartDragon(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> Filters.hasName(c, "Number 92: Heart-eartH Dragon")).findFirst().orElse(null);
    }

    /** « Target 1 "Utopia" monster you control; equip this monster from your hand … » */
    private static EffectDefinition equipFromHand(int atk) {
        return on("equip_hand", EffectType.IGNITION).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && alone(ctx))
                .target(Targeting.exactly(1, AbyrScriptsE::utopia))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.source().zone() != ZoneType.HAND) return;
                    if (ctx.isStillValidTarget(t) && utopia(ctx, t) && alone(ctx)) ctx.equipFromHand(ctx.source(), t, atk, 0);
                }).build();
    }

    /** « … equip this monster on the field to that target. » */
    private static EffectDefinition equipFromField(String key, int atk, int def) {
        return on(key, EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()) && alone(ctx) && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && utopia(ctx, c)))
                .resolve(ctx -> {
                    CardInstance me = ctx.source(), t = ctx.target(0);
                    if (!up(me)) return;
                    if (!ctx.isStillValidTarget(t) || !utopia(ctx, t) || !ctx.equipMonster(me, t)) {
                        ctx.sendToGraveyard(me);                        // cible perdue : la carte va au Cimetière
                        return;
                    }
                    ctx.adjustEquipBonus(ctx.state().card(me.uid), atk, def);
                }).build();
    }

    private static boolean utopia(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, "Utopia");
    }

    /** « You can only control 1 face-up … » : aucun autre exemplaire face recto de votre côté. */
    private static boolean alone(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.monsters().stream(), p.spellTraps().stream())
                .noneMatch(c -> c != ctx.source() && c.isFaceUp() && c.data.id() == ctx.source().data.id());
    }

    private static List<CardInstance> winds(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.WIND)).toList();
    }

    private static boolean theirSpecial(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.type().isSpecial() && s.player() == ctx.opponent();
    }

    private static void dice(EffectContext ctx, List<DuelEvent> events) {
        List<CardInstance> summoned = events.stream().filter(e -> theirSpecial(ctx, e)).map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                .filter(c -> c != null && up(c)).distinct().toList();
        if (summoned.isEmpty() || !ctx.source().isFaceUp()) return;
        int die = ctx.rollDie();
        summoned.stream().filter(c -> !c.data.monster().isXyz() && !c.data.monster().isLink() && ctx.level(c) == die).toList()
                .forEach(ctx::returnToHand);
    }
}
