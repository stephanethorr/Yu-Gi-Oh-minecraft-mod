package com.ygocraft.cards.core;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Clash of Rebellions, lot H. */
final class CoreScriptsH {
    private CoreScriptsH() {}

    private static final String SHS = "Superheavy Samurai", GEM = "Gem-Knight", MELO = "Melodious", MOUSE = "Fluffal Mouse";

    static void register(CardScriptRegistry r) {
        monsters(r);
        extraDeck(r);
        spells(r);
    }

    // =========================================================================== Monstres du Deck principal

    private static void monsters(CardScriptRegistry r) {
        // Superheavy Samurai Blowtorch
        add(r, 7864030L,
                on("blowtorch_hand", EffectType.TRIGGER).optional().fromHand()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && opponentAttacks(ctx, e) && noSpellTrapInGrave(ctx))
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.attacker() != null && noSpellTrapInGrave(ctx))
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, SHS)))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) calculateWith(ctx, ctx.target(0));
                        }),
                on("blowtorch_guard", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> monsterUp(ctx.source()) && opponentAttacks(ctx, e) && ((DuelEvent.AttackDeclared) e).targetUid() != ctx.source().uid)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.canRetargetAttack(ctx.source()))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) calculateWith(ctx, ctx.source()); }),
                rule("blowtorch_iron", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()));

        // Opera the Melodious Diva
        add(r, 43268675L,
                rule("rest", RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> c == ctx.source() && ctx.normalSummonedOrFlippedThisTurn(c)),
                asMaterial("grave_opera")
                        .resolve(ctx -> {
                            CardFilter mine = (c2, c) -> c.controller() == c2.controller() && Filters.isArchetype(c, MELO);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, mine);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, mine);
                        }));

        // Tamtam the Melodious Diva
        add(r, 79757784L,
                on("tamtam_search", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP
                                && me(ctx).monsters().stream().anyMatch(c -> c != ctx.source() && c.isFaceUp() && Filters.isArchetype(c, MELO)))
                        .condition(ctx -> !polymerizations(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = polymerizations(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.returnToHand(c);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }),
                asMaterial("grave_tamtam")
                        .inflictsDamage(DamageThreat.OPPONENT)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                                && Filters.isArchetype(c, MELO) && ctx.effectiveAtk(c) >= 500))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int before = ctx.effectiveAtk(t);
                            if (before < 500) return;
                            ctx.modifyStats(t, -500, 0);
                            if (before - ctx.effectiveAtk(t) == 500) ctx.inflictDamage(ctx.opponent(), 500);
                        }));

        // Fluffal Mouse
        add(r, 6142488L,
                on("mouse_call", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && !ctx.usedWhileFaceUp("mouse") && me(ctx).freeMonsterZone() >= 0
                                && !mice(ctx).isEmpty())
                        .cost(Cost.of(ctx -> !ctx.specialSummonedFromExtraThisTurn(ctx.controller(), c -> Filters.isArchetype(c, "Frightfur")),
                                ctx -> {
                                    ctx.markUsedWhileFaceUp("mouse");
                                    ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED, (c2, c) -> c.zone() == ZoneType.EXTRA_DECK
                                            && c.owner == c2.controller() && !Filters.isArchetype(c, "Frightfur"));
                                }))
                        .resolve(ctx -> {
                            List<CardInstance> found = mice(ctx);
                            int free = 5 - (int) me(ctx).monsters().stream().filter(c -> c.sequence() < 5).count();
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            int max = Math.min(found.size(), Math.min(2, free));
                            for (CardInstance c : ctx.select("ygocraft.select.special_summon", found, 1, max)) {
                                if (ctx.canBeSpecialSummoned(c)) ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            }
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // D/D Pandora
        add(r, 32146097L,
                on("pandora_box", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && noCards(ctx)
                                && (d.byBattle() || ctx.destroyedBy(ctx.source()) == 1 - ctx.source().owner
                                        && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner))
                        .condition(ctx -> me(ctx).deck().size() >= 2)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // Crystal Rose
        add(r, 79531196L,
                on("rose_bloom", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && !roseSends(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = roseSends(ctx);
                            if (found.isEmpty()) return;
                            CardInstance pick = ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst();
                            int uid = pick.uid;
                            boolean fromDeck = pick.zone() == ZoneType.DECK;
                            String name = pick.data.name();
                            ctx.sendToGraveyard(pick);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                            CardInstance gone = ctx.state().card(uid);
                            if (gone != null && gone.zone() == ZoneType.GRAVEYARD && monsterUp(ctx.source())) ctx.renameThisTurn(ctx.source(), name);
                        }),
                on("grave_rose", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> ctx.banishableGraveyardMonsters((x, c) -> c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION), 1,
                                (ctx, l) -> l.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Deskbot 005
        add(r, 10117149L,
                on("pend_lock_unnegatable", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CONTROLLER_CANNOT_PENDULUM_SUMMON_MATCHING, (ctx, c) -> !Filters.isArchetype(c, "Deskbot")),
                on("deskbot_sweep", EffectType.TRIGGER).optional().destroysTargets().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.FLIP && s.type() != SummonType.SET)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                EffectDefinition.builder("deskbot_boost", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> 500 * (int) me(ctx).extraDeck().stream()
                                .filter(c -> c.isFaceUp() && Filters.isArchetype(c, "Deskbot")).count(), ctx -> 0),
                on("deskbot_backup", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.leftFromPendulumZone(ctx.source()))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && Filters.isArchetype(c, "Deskbot") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
    }

    // =========================================================================== Extra Deck

    private static void extraDeck(CardScriptRegistry r) {
        // D/D/D Oracle King d'Arc
        add(r, 82956492L, rule("oracle", RestrictionKind.EFFECT_DAMAGE_TO_RECOVERY_FOR_CONTROLLER, (ctx, c) -> false));

        // Gem-Knight Lady Brilliant Diamond
        add(r, 19355597L,
                rule("once", RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME, (ctx, c) -> false),
                on("diamond_exchange", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && !exchangeable(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> mine = exchangeable(ctx);
                            if (mine.isEmpty()) return;
                            CardInstance sent = ctx.select("ygocraft.select.send_to_grave", mine, 1, 1).getFirst();
                            int uid = sent.uid;
                            ctx.sendToGraveyard(sent);
                            CardInstance gone = ctx.state().card(uid);
                            if (gone == null || gone.zone() != ZoneType.GRAVEYARD) return;
                            List<CardInstance> found = gemExtras(ctx);
                            if (found.isEmpty()) return;
                            CardInstance f = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummonIgnoringConditions(f, ctx.controller(), ctx.choosePosition(f));
                        }));

        // D/D/D Marksman King Tell
        add(r, 71612253L,
                on("tell_arrow", EffectType.QUICK).oncePerTurn().allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.effectDamageCountThisTurn(ctx.controller()) > 0
                                && ctx.state().damageTiming() != com.ygocraft.engine.phase.DamageStepTiming.CALCULATION)
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || ctx.unaffectedByThisEffect(t)) return;
                            ctx.modifyStats(t, -1000, -1000);
                            ctx.inflictDamage(ctx.opponent(), 1000);
                        }),
                on("tell_contract", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && m.from().isOnField() && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !tellSends(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = tellSends(ctx);
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Superheavy Samurai Ogre Shutendoji
        add(r, 36953371L,
                rule("defense_attack", RestrictionKind.CAN_ATTACK_IN_DEFENSE, Filters.self()),
                rule("with_def", RestrictionKind.ATTACKS_WITH_DEF, Filters.self()),
                on("ogre_purge", EffectType.TRIGGER).optional().canMissTiming().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO
                                && noSpellTrapInGrave(ctx))
                        .condition(ctx -> !opponentBackrow(ctx).isEmpty())
                        .resolve(ctx -> ctx.destroyAll(opponentBackrow(ctx))));

        // Hi-Speedroid Kendama
        add(r, 97007933L,
                rule("pierce", RestrictionKind.PIERCING, Filters.self()),
                on("kendama_string", EffectType.IGNITION).hardOncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> ctx.banishableGraveyardMonsters((x, c) -> c.data.isMonster()
                                        && x.race(c) == com.ygocraft.engine.card.MonsterRace.MACHINE), 1,
                                (ctx, l) -> l.forEach(ctx::banish)))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)),
                on("grave_kendama", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && noCards(ctx) && me(ctx).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.of(ctx -> ctx.normalSummonCount(ctx.controller()) == 0,
                                ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_OR_SET_MATCHING, (c2, c) -> true)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));
    }

    // =========================================================================== Magies et Pièges

    private static void spells(CardScriptRegistry r) {
        // Brilliant Fusion
        add(r, 7394770L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> !deckFusions(ctx).isEmpty())
                        .resolve(CoreScriptsH::brilliantFusion),
                on("shine", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> linked(ctx) != null && !spellsInHand(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.discard_cost", CoreScriptsH::spellsInHand, 1, (ctx, l) -> l.forEach(ctx::discard)))
                        .resolve(ctx -> {
                            CardInstance m = linked(ctx);
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && m != null)
                                ctx.modifyStatsUntil(m, ctx.originalAtk(m), ctx.originalDef(m), EffectContext.Until.END_OF_NEXT_TURN);
                        }),
                on("left", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField())
                        .resolve(ctx -> {
                            CardInstance m = linkedFrom(ctx, ctx.previousCardCounter(ctx.source(), "brilliant"),
                                    ctx.previousCardCounter(ctx.source(), "brilliant_life"));
                            if (m != null) ctx.destroy(m);
                        }));

        // Brilliant Spark
        add(r, 3105404L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && sparkVictim(ctx, ctx.state().card(d.uid()), d.byBattle())))
                        .target(Targeting.exactly(1, (ctx, c) -> (c.zone() == ZoneType.GRAVEYARD || c.zone() == ZoneType.BANISHED)
                                && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.uid() == c.uid && sparkVictim(ctx, c, d.byBattle()))))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.inflictDamage(ctx.opponent(), Math.max(0, ctx.originalAtk(ctx.target(0))));
                        }),
                on("grave_spark", EffectType.QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !gemsInHand(ctx).isEmpty()
                                // une seule fois par chaîne (EDOPro : RESET_CHAIN)
                                && ctx.state().chain().links().stream().noneMatch(l -> l.source() == ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.discard_cost", CoreScriptsH::gemsInHand, 1,
                                (ctx, l) -> l.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }));

        // Absorb Fusion
        add(r, 71422989L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> !gemDeck(ctx).isEmpty())
                        .cost(Cost.of(ctx -> ctx.specialSummonsThisTurn(ctx.controller()).stream().allMatch(d -> d.name().contains(GEM)),
                                ctx -> ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                                        (c2, c) -> c.controller() == c2.controller() && !Filters.isArchetype(c, GEM))))
                        .resolve(ctx -> {
                            List<CardInstance> found = gemDeck(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                            if (!LobScripts.canFuse(ctx, f -> Filters.isArchetype(f, GEM), false)) return;
                            if (ctx.chooseOption(ctx.controller(), "ygocraft.select.fusion_apply",
                                    List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) return;
                            ctx.then();
                            LobScripts.fuse(ctx, true, f -> Filters.isArchetype(f, GEM), false);
                        }));

        // Back-Up Rider
        add(r, 68833958L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                                ctx.modifyStatsUntil(ctx.target(0), 1500, 0, EffectContext.Until.END_OF_TURN);
                        }));
    }

    // =========================================================================== aides

    private static List<CardInstance> deckFusions(EffectContext ctx) {
        if (ctx.isRuleActive(RestrictionKind.NO_FUSION_SUMMONS)) return List.of();
        List<CardInstance> pool = me(ctx).deck().stream().filter(c -> c.data.isMonster()).toList();
        return me(ctx).extraDeck().stream().filter(f -> f.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION && Filters.isArchetype(f, GEM) && !ctx.controlsUniqueCopy(f)
                && !ctx.specialSummonBlocked(f) && MaterialRules.fusionPossible(f.data, pool.stream().map(ctx::materialData).toList())).toList();
    }

    private static void brilliantFusion(EffectContext ctx) {
        if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return;
        List<CardInstance> options = deckFusions(ctx);
        if (options.isEmpty()) return;
        CardInstance fusion = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
        List<CardInstance> pool = me(ctx).deck().stream()
                .filter(c -> c.data.isMonster() && MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c))).toList();
        List<CardInstance> mats = LobScripts.selectMaterials(ctx, fusion, pool, MaterialRules.fusionCount(fusion.data));
        BattlePosition pos = ctx.choosePosition(fusion);
        int uid = fusion.uid;
        if (!ctx.fusionSummonFromDeck(fusion, mats)) return;
        ctx.shuffleDeck(ctx.controller());
        ctx.summonedInPosition(fusion, pos);
        CardInstance m = ctx.state().card(uid);
        if (m == null || m.zone() != ZoneType.MONSTER_ZONE) return;
        ctx.setFinalAtk(m, 0);
        ctx.setFinalDef(m, 0);
        ctx.setCardCounter(ctx.source(), "brilliant", uid + 1);
        ctx.setCardCounter(ctx.source(), "brilliant_life", m.incarnation() + 1);
    }

    private static CardInstance linked(EffectContext ctx) {
        return linkedFrom(ctx, ctx.cardCounter(ctx.source(), "brilliant"), ctx.cardCounter(ctx.source(), "brilliant_life"));
    }

    private static CardInstance linkedFrom(EffectContext ctx, int uid, int life) {
        CardInstance m = uid > 0 ? ctx.state().card(uid - 1) : null;
        return m != null && m.zone() == ZoneType.MONSTER_ZONE && m.incarnation() == life - 1 ? m : null;
    }

    private static boolean sparkVictim(EffectContext ctx, CardInstance c, boolean byBattle) {
        if (c == null || !c.data.isMonster() || !Filters.isArchetype(c, GEM) || !ctx.wasFaceUpWhenItLeftTheField(c)
                || ctx.zoneWhenItLeftTheField(c) != ZoneType.MONSTER_ZONE || ctx.controllerWhenItLeftTheField(c) != ctx.controller()) return false;
        if (byBattle) return ctx.state().turnPlayer() == ctx.opponent();   // détruit par l'attaque de l'adversaire
        return ctx.destroyedBy(c) == ctx.opponent();
    }

    private static void calculateWith(EffectContext ctx, CardInstance defender) {
        CardInstance attacker = ctx.attacker();
        if (attacker == null || attacker.zone() != ZoneType.MONSTER_ZONE) return;
        if (ctx.attackTarget() == defender || ctx.retargetAttack(defender)) ctx.proceedToDamageCalculation();
    }

    private static boolean opponentAttacks(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.AttackDeclared && ctx.state().turnPlayer() == ctx.opponent();
    }

    private static boolean noSpellTrapInGrave(EffectContext ctx) {
        return me(ctx).graveyard().stream().noneMatch(c -> c.data.isSpell() || c.data.isTrap());
    }

    private static boolean noCards(EffectContext ctx) {
        PlayerState p = me(ctx);
        return p.monsters().isEmpty() && p.spellTraps().isEmpty() && p.fieldZone() == null;
    }

    private static List<CardInstance> polymerizations(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : me(ctx).deck()) if (Filters.hasName(c, "Polymerization") && ctx.addable(c)) out.add(c);
        for (CardInstance c : me(ctx).graveyard()) if (Filters.hasName(c, "Polymerization") && ctx.addable(c)) out.add(c);
        return out;
    }

    private static List<CardInstance> mice(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, MOUSE) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> roseSends(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : me(ctx).hand()) if (roseFits(c)) out.add(c);
        for (CardInstance c : me(ctx).deck()) if (roseFits(c)) out.add(c);
        return out.stream().filter(ctx::canReachGraveyard).toList();
    }

    private static boolean roseFits(CardInstance c) {
        return c.data.isMonster() && (Filters.isArchetype(c, GEM) || Filters.isArchetype(c, MELO));
    }

    private static List<CardInstance> exchangeable(EffectContext ctx) {
        if (gemExtras(ctx).isEmpty()) return List.of();
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && Filters.isArchetype(c, GEM) && ctx.canReachGraveyard(c)).toList();
    }

    private static List<CardInstance> gemExtras(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION && Filters.isArchetype(c, GEM)
                && !ctx.controlsUniqueCopy(c) && ctx.canBeSpecialSummonedIgnoringConditions(c)).toList();
    }

    private static List<CardInstance> tellSends(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> (Filters.isArchetype(c, "D/D") || Filters.isArchetype(c, "Dark Contract"))
                && ctx.canReachGraveyard(c)).toList();
    }

    private static List<CardInstance> opponentBackrow(EffectContext ctx) {
        PlayerState p = ctx.state().player(ctx.opponent());
        List<CardInstance> out = new ArrayList<>(p.spellTraps());
        if (p.fieldZone() != null) out.add(p.fieldZone());
        return out;
    }

    private static List<CardInstance> spellsInHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isSpell()).toList();
    }

    private static List<CardInstance> gemsInHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> Filters.isArchetype(c, GEM)).toList();
    }

    private static List<CardInstance> gemDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, GEM) && ctx.addable(c)).toList();
    }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static EffectDefinition.Builder asMaterial(String key) {
        return on(key, EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                        && ctx.fusionMaterialsInGraveyard().contains(ctx.source()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter affected) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, affected);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
