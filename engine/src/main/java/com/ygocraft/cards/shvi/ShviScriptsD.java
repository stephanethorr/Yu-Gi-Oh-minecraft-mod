package com.ygocraft.cards.shvi;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Shining Victories, lot D. */
final class ShviScriptsD {
    private ShviScriptsD() {}

    private static final String BLUE = "Blue-Eyes", RDA = "Red Dragon Archfiend";

    static void register(CardScriptRegistry r) {
        blueEyes(r);
        dragons(r);
        others(r);
    }

    // ------------------------------------------------------------------ Blue-Eyes

    private static void blueEyes(CardScriptRegistry r) {
        // Dragon Spirit of White (Monstre Normal en main / au Cimetière : CardInstance.isNormalInHandOrGraveyard)
        add(r, 45467446L,
                on("spirit_banish", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        .target(Targeting.exactly(1, (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                                && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }),
                on("spirit_call", EffectType.QUICK).specialSummons()
                        .condition(ctx -> up(ctx.source()) && !ctx.state().player(ctx.opponent()).monsters().isEmpty()
                                && !whiteDragons(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> summonOne(ctx, whiteDragons(ctx))));

        // Protector with Eyes of Blue
        add(r, 72855441L,
                on("protector_tuner", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> normalSummoned(ctx, e))
                        .condition(ctx -> room(ctx) && !handTuners(ctx).isEmpty())
                        .resolve(ctx -> summonOne(ctx, handTuners(ctx))),
                on("protector_call", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> blue(ctx, c)))
                        .target(ownEffectMonster())
                        .resolve(ctx -> sendThenSummon(ctx, c -> c.zone() == ZoneType.HAND)));

        // Sage with Eyes of Blue
        add(r, 8240199L,
                on("sage_search", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> normalSummoned(ctx, e))
                        .condition(ctx -> !sageSearch(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = sageSearch(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("sage_call", EffectType.IGNITION).fromHand().hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND
                                && ctx.state().player(ctx.controller()).deck().stream().anyMatch(c -> blue(ctx, c)))
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.discard(ctx.source())))
                        .target(ownEffectMonster())
                        .resolve(ctx -> sendThenSummon(ctx, c -> c.zone() == ZoneType.DECK)));

        // Master with Eyes of Blue
        add(r, 45644898L,
                on("master_recover", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> normalSummoned(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && lightTuner(ctx, c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                on("grave_master", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD,
                                ctx -> { ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner); }))
                        .target(Targeting.exactly(1, (ctx, c) -> effectMonsterOfMine(ctx, c)
                                && ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(g -> g != ctx.source() && blue(ctx, g))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            sendThenSummon(ctx, c -> c.zone() == ZoneType.GRAVEYARD && c != t);
                        }));

        // The White Stone of Ancients
        add(r, 71039903L,
                on("stone_end", EffectType.TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.timing() == null
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.sentToGraveyardThisTurn(ctx.source()))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && !deckBlue(ctx).isEmpty())
                        .resolve(ctx -> summonOne(ctx, deckBlue(ctx))),
                on("grave_ancients", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD
                                && c.owner == ctx.controller() && blue(ctx, c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Priestess with Eyes of Blue — 1 effet par tour, une seule fois (clé partagée « priestess# »).
        add(r, 36734924L,
                on("priestess#add", EffectType.QUICK).hardOncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null
                                && ctx.respondingTo().targetUids().contains(ctx.source().uid)
                                && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> effectMonsterOfMine(ctx, c))
                                && ctx.state().player(ctx.controller()).deck().stream().anyMatch(c -> blue(ctx, c)))
                        .resolve(ShviScriptsD::priestessAdd),
                on("grave_priestess#return", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                                && Filters.isArchetype(c, BLUE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), me = ctx.source();
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            BattlePosition pos = me.zone() == ZoneType.GRAVEYARD ? ctx.choosePosition(me) : BattlePosition.FACE_UP_ATTACK;
                            int owner = t.owner;
                            ctx.shuffleIntoDeckOf(t, owner);
                            if (t.zone() != ZoneType.MONSTER_ZONE && me.zone() == ZoneType.GRAVEYARD) ctx.specialSummon(me, ctx.controller(), pos);
                        }));
    }

    private static void priestessAdd(EffectContext ctx) {
        List<CardInstance> mine = ctx.state().player(ctx.controller()).monsters().stream().filter(c -> effectMonsterOfMine(ctx, c)).toList();
        if (mine.isEmpty()) return;
        CardInstance sent = ctx.select("ygocraft.select.send_to_gy", mine, 1, 1).getFirst();
        ctx.sendToGraveyard(sent);
        if (sent.zone() != ZoneType.GRAVEYARD) return;
        ctx.andThen(next -> {
            List<CardInstance> deck = next.state().player(next.controller()).deck().stream().filter(c -> blue(next, c)).toList();
            if (deck.isEmpty()) return;
            CardInstance first = next.select("ygocraft.select.add_to_hand", deck, 1, 1).getFirst();
            List<CardInstance> others = deck.stream().filter(c -> !Filters.nameOf(c).equals(Filters.nameOf(first))).toList();
            List<CardInstance> picked = new ArrayList<>(List.of(first));
            if (!others.isEmpty()) picked.addAll(next.select("ygocraft.select.add_to_hand", others, 0, 1));
            picked.forEach(c -> { next.returnToHand(c); next.reveal(c); });
            next.shuffleDeck(next.controller());
        });
    }

    // ------------------------------------------------------------------ Dragons de l'Extra Deck

    private static void dragons(CardScriptRegistry r) {
        // Blue-Eyes Spirit Dragon
        add(r, 59822133L,
                on("one_summon", EffectType.CONTINUOUS).restriction(RestrictionKind.ONE_SPECIAL_SUMMON_AT_A_TIME, (ctx, c) -> false),
                on("spirit_negate", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null
                                && ctx.activationZone(ctx.respondingTo()) == ZoneType.GRAVEYARD)
                        .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }),
                on("spirit_shift", EffectType.QUICK).specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.wasSynchroSummoned(ctx.source()) && !lightSynchros(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> found = lightSynchros(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (ctx.specialSummonFromExtra(c, BattlePosition.FACE_UP_DEFENSE))
                                ctx.destroyAtEndPhaseOfTurn(c, ctx.state().turnNumber());
                        }));

        // Blue-Eyes Twin Burst Dragon
        add(r, 2129638L,
                on("procedure", EffectType.CONTINUOUS).sendingContactProcedure((ctx, mats) -> mats.size() == 2
                        && mats.stream().allMatch(c -> Filters.hasName(c, "Blue-Eyes White Dragon"))),
                on("fusion_only", EffectType.CONTINUOUS).restriction(RestrictionKind.FUSION_OR_PROCEDURE_ONLY, (ctx, c) -> false),
                on("sturdy", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source()),
                on("twice", EffectType.CONTINUOUS).restriction(RestrictionKind.TWO_ATTACKS_ON_MONSTERS, (ctx, c) -> c == ctx.source()),
                on("twin_track", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "twin_foe", a.attackerUid() == ctx.source().uid ? Math.max(a.targetUid(), 0) : 0);
                })),
                on("twin_banish", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && survivor(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = survivor(ctx);
                            ctx.setCardCounter(ctx.source(), "twin_foe", 0);
                            if (foe != null) ctx.banish(foe);
                        }));

        // Crystal Wing Synchro Dragon
        add(r, 50954680L,
                on("crystal_negate", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> {
                            ChainLink l = ctx.respondingTo();
                            return up(ctx.source()) && l != null && l.source() != ctx.source() && l.source().data.isMonster()
                                    && l.effect().type() != EffectType.CARD_ACTIVATION
                                    && ctx.activationZone(l) != ZoneType.SPELL_TRAP_ZONE && ctx.activationZone(l) != ZoneType.FIELD_ZONE;   // effet de Magie (Pendule, Union)
                        })
                        .resolve(ctx -> {
                            ChainLink l = ctx.respondingTo();
                            if (l == null || !ctx.negateActivationOnly(l)) return;
                            CardInstance by = l.source();
                            if (ctx.sourceStillThere(l) == null || !(by.zone().isOnField() || by.zone() == ZoneType.HAND)) return;
                            int atk = Math.max(0, ctx.originalAtk(by));
                            if (ctx.destroy(by) && up(ctx.source()) && atk > 0)
                                ctx.modifyStatsUntil(ctx.source(), atk, 0, EffectContext.Until.END_OF_TURN);
                        }),
                on("crystal_battle", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> {
                    if (ctx.state().damageTiming() != DamageStepTiming.CALCULATION) return 0;
                    CardInstance a = ctx.attacker(), d = ctx.attackTarget(), me = ctx.source();
                    CardInstance foe = a == me ? d : d == me ? a : null;
                    return foe != null && foe.controller() != me.controller() && foe.isFaceUp() && !ctx.levelAtMost(foe, 4)
                            && foe.data.monster().hasLevel() ? ctx.effectiveAtk(foe) : 0;
                }, ctx -> 0));

        // Number 37: Hope Woven Dragon Spider Shark
        add(r, 37279508L,
                on("shark_weaken", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && up(ctx.source()))
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(CardInstance::isFaceUp))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList()
                                .forEach(m -> ctx.modifyStatsUntil(m, -1000, 0, EffectContext.Until.END_OF_TURN))),
                on("shark_revive", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD
                                && c.owner == ctx.controller() && c.data.isMonster() && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Stardust Chronicle Spark Dragon
        add(r, 89474727L,
                on("synchro_only", EffectType.CONTINUOUS).restriction(RestrictionKind.FUSION_OR_PROCEDURE_ONLY, (ctx, c) -> false),
                on("chronicle_shield", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.state().player(ctx.controller()).graveyard()
                                        .stream().filter(c -> synchro(c) && ctx.canBanishFromGraveyard()).toList(), 1,
                                (ctx, l) -> l.forEach(ctx::banish))))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.unaffectedByOtherCardsThisTurn(ctx.source()); }),
                on("chronicle_return", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.destroyedBy(ctx.source()) != ctx.source().owner
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                        .condition(ctx -> room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.BANISHED && c.isFaceUp()
                                && c.owner == ctx.controller() && synchro(c) && ctx.race(c) == MonsterRace.DRAGON && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
    }

    // ------------------------------------------------------------------ Autres

    private static void others(CardScriptRegistry r) {
        // Magician's Robe
        add(r, 71696014L,
                on("robe_call", EffectType.QUICK).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() == ctx.opponent() && room(ctx) && !darkMagicians(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                        .filter(c -> c.data.isSpell() || c.data.isTrap()).toList(), 1,
                                (ctx, l) -> l.forEach(ctx::discard)))
                        .resolve(ctx -> {
                            summonOne(ctx, darkMagicians(ctx));
                        }),
                on("grave_robe", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.ChainLinkAdded a) || a.player() != ctx.controller()
                                    || ctx.source().zone() != ZoneType.GRAVEYARD || ctx.state().turnPlayer() != ctx.opponent()
                                    || ctx.state().damageTiming() != null) return false;
                            CardInstance c = ctx.state().card(a.uid());
                            return c != null && (c.data.isSpell() || c.data.isTrap());
                        })
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.GRAVEYARD || !room(ctx)
                                    || !ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me))) return;
                            ctx.banishWhenItLeaves(me);
                        }));

        // Rise to Full Height
        add(r, 19254117L,
                on("full_height", EffectType.CARD_ACTIVATION).hardOncePerTurn().allowedInDamageStep()
                        .condition(ctx -> ctx.state().damageTiming() == null || ctx.state().damageTiming() == DamageStepTiming.START
                                || ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.modifyStats(t, 0, ctx.effectiveDef(t));
                            int inc = t.incarnation();
                            ctx.atNextEndPhase(c2 -> {
                                if (up(t) && t.incarnation() == inc) c2.modifyStats(t, 0, -c2.effectiveDef(t));
                            });
                        }),
                on("grave_full_height", EffectType.QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.opponent()
                                && ctx.canBanishFromGraveyard()
                                && (ctx.state().phase() == Phase.DRAW || ctx.state().phase() == Phase.STANDBY
                                || ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.BATTLE))
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int inc = t.incarnation(), me = ctx.controller();
                            ctx.restrictThisTurn(RestrictionKind.MUST_BE_ATTACKED, (c2, c) -> c == t && c.incarnation() == inc);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() != me
                                    && !(t.zone() == ZoneType.MONSTER_ZONE && t.incarnation() == inc && t.controller() == me));
                        }));

        // Card of Demise
        add(r, 59750328L, on("card_demise", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> drawCount(ctx) > 0 && ctx.state().player(ctx.controller()).deck().size() >= drawCount(ctx))
                .cost(Cost.of(ctx -> !ctx.specialSummonedThisTurn(ctx.controller()),
                        ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (c2, c) -> true)))
                .resolve(ctx -> {
                    int n = drawCount(ctx), me = ctx.controller();
                    if (n > 0) ctx.draw(me, n);
                    ctx.restrictThisTurn(RestrictionKind.OPPONENT_TAKES_NO_DAMAGE, (c2, c) -> true);
                    ctx.atNextEndPhase(c2 -> List.copyOf(c2.state().player(me).hand()).forEach(c2::sendToGraveyard));
                }));

        // Geargia Change
        add(r, 29087919L, on("geargia", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .target(new Targeting(2, 5, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && Filters.isArchetype(c, "Geargiano") && ctx.canBeSpecialSummoned(c), null, false, null)
                        .withSetRule((ctx, s) -> s.size() >= 2 && s.stream().map(Filters::nameOf).distinct().count() == s.size()
                                && s.size() <= freeZones(ctx)
                                && ctx.state().player(ctx.controller()).extraDeck().stream()
                                .anyMatch(x -> x.data.isMonster() && ctx.xyzFitsCards(x, s))))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream()
                            .filter(c -> ctx.isStillValidTarget(c) && ctx.canBeSpecialSummoned(c)).toList();
                    int free = freeZones(ctx);                       // moins de Zones qu'à l'activation : on choisit
                    List<CardInstance> summoned = back.size() <= free || free == 0 ? back
                            : ctx.select("ygocraft.select.special_summon", back, free, free);
                    if (summoned.isEmpty() || !ctx.specialSummonTogether(summoned, ctx.controller(),
                            summoned.stream().map(c -> BattlePosition.FACE_UP_ATTACK).toList())) return;
                    ctx.andThen(next -> {
                        List<CardInstance> xyz = next.state().player(next.controller()).extraDeck().stream()
                                .filter(x -> x.data.isMonster() && next.xyzSummonable(x, summoned)).toList();
                        if (xyz.isEmpty()) return;
                        CardInstance x = next.select("ygocraft.select.special_summon", xyz, 1, 1).getFirst();
                        next.xyzSummon(x, summoned, next.choosePosition(x));
                    });
                }));

        // Red Supremacy
        add(r, 50584941L, on("supremacy", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(g -> supremacyModel(ctx, g)))
                .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.state().player(ctx.controller()).graveyard()
                                .stream().filter(g -> supremacyModel(ctx, g)).toList(), 1,
                        (ctx, l) -> { ctx.setCostValue(l.getFirst().uid); ctx.banish(l.getFirst()); })))
                .target(new Targeting(1, 1, (ctx, c) -> {
                    CardInstance model = ctx.state().card(ctx.costValue());
                    return ownRda(ctx, c) && (model == null || !Filters.nameOf(c).equals(model.data.name()));
                }, null, true, null))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), model = ctx.state().card(ctx.costValue());
                    if (model != null && ctx.isStillValidTarget(t) && up(t)) ctx.replaceWithEffectsOf(t, model, Integer.MAX_VALUE);
                }));

        // Fusion Tag
        add(r, 59432181L, on("fusion_tag", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                        && !tagNames(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    List<CardInstance> found = tagNames(ctx, t);
                    if (found.isEmpty()) return;
                    CardInstance f = ctx.select("ygocraft.select.reveal", found, 1, 1).getFirst();
                    ctx.reveal(f);
                    ctx.addFusionNameThisTurn(t, f);
                }));

        // Tenmataitei
        add(r, 90122655L, on("silence", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_NORMAL_SUMMONED, (ctx, c) -> false));

        // Wonder Xyz
        add(r, 73860462L, on("wonder", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !wonderXyz(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> xyz = wonderXyz(ctx);
                    if (xyz.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.special_summon", xyz, 1, 1).getFirst();
                    List<List<CardInstance>> sets = xyzSets(ctx, x);
                    List<CardInstance> mats = sets.getFirst();
                    if (sets.size() > 1) {
                        List<CardInstance> all = sets.stream().flatMap(List::stream).distinct().toList();
                        List<CardInstance> picked = ctx.select("ygocraft.select.xyz_material", all,
                                sets.stream().mapToInt(List::size).min().orElse(1), sets.stream().mapToInt(List::size).max().orElse(1));
                        if (ctx.xyzSummonable(x, picked)) mats = picked;
                    }
                    ctx.xyzSummon(x, mats, ctx.choosePosition(x));
                }));
    }

    // ------------------------------------------------------------------ aides

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static int freeZones(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return (int) java.util.stream.IntStream.range(0, 5).filter(p::monsterZoneUsable).count();
    }

    private static boolean up(CardInstance c) { return c != null && c.zone().isOnField() && c.isFaceUp(); }

    private static boolean normalSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean blue(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, BLUE) && (c.zone() == ZoneType.EXTRA_DECK || c.zone() != ZoneType.MONSTER_ZONE);
    }

    private static boolean lightTuner(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.monster().isTuner() && c.data.monster().level() == 1 && c.data.monster().attribute() == Attribute.LIGHT;
    }

    private static boolean effectMonsterOfMine(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller() && ctx.isEffectMonster(c);
    }

    private static Targeting ownEffectMonster() { return Targeting.exactly(1, ShviScriptsD::effectMonsterOfMine); }

    private static List<CardInstance> summonable(EffectContext ctx, List<CardInstance> from, Predicate<CardInstance> f) {
        return from.stream().filter(c -> f.test(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> whiteDragons(EffectContext ctx) {
        return summonable(ctx, ctx.state().player(ctx.controller()).hand(), c -> Filters.hasName(c, "Blue-Eyes White Dragon"));
    }

    private static List<CardInstance> darkMagicians(EffectContext ctx) {
        return summonable(ctx, ctx.state().player(ctx.controller()).deck(), c -> Filters.hasName(c, "Dark Magician"));
    }

    private static List<CardInstance> handTuners(EffectContext ctx) {
        return summonable(ctx, ctx.state().player(ctx.controller()).hand(), c -> lightTuner(ctx, c));
    }

    private static List<CardInstance> deckBlue(EffectContext ctx) {
        return summonable(ctx, ctx.state().player(ctx.controller()).deck(), c -> blue(ctx, c));
    }

    private static List<CardInstance> sageSearch(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> lightTuner(ctx, c) && !Filters.hasName(c, "Sage with Eyes of Blue")).toList();
    }

    /** Invoque Spécialement 1 carte de {@code found} (choix), et mélange le Deck si elle en venait. */
    private static void summonOne(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty() || !room(ctx)) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        boolean fromDeck = c.zone() == ZoneType.DECK;
        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    /** « Send it to the GY, and if you do, Special Summon 1 "Blue-Eyes" monster » depuis la zone choisie. */
    private static void sendThenSummon(EffectContext ctx, Predicate<CardInstance> from) {
        CardInstance t = ctx.target(0);
        if (!ctx.isStillValidTarget(t) || !up(t)) return;
        ctx.sendToGraveyard(t);
        if (t.zone() != ZoneType.GRAVEYARD) return;
        ctx.andThen(next -> {
            var p = next.state().player(next.controller());
            List<CardInstance> all = new ArrayList<>(p.hand());
            all.addAll(p.deck());
            all.addAll(p.graveyard());
            summonOne(next, summonable(next, all, c -> blue(next, c) && from.test(c)));
        });
    }

    private static boolean synchro(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO; }

    private static List<CardInstance> lightSynchros(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(c -> synchro(c)
                && c.data.monster().attribute() == Attribute.LIGHT && c.data.monster().race() == MonsterRace.DRAGON
                && !c.data.name().equals("Blue-Eyes Spirit Dragon") && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static CardInstance survivor(EffectContext ctx) {
        if (!up(ctx.source())) return null;
        int uid = ctx.cardCounter(ctx.source(), "twin_foe");
        CardInstance c = uid == 0 ? null : ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.controller() != ctx.controller() ? c : null;
    }

    private static int drawCount(EffectContext ctx) {
        return 3 - (int) ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).count();
    }

    private static boolean rda(CardInstance c) { return synchro(c) && Filters.isArchetype(c, RDA); }

    private static boolean ownRda(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller() && rda(c);
    }

    private static boolean supremacyModel(EffectContext ctx, CardInstance g) {
        return g.zone() == ZoneType.GRAVEYARD && rda(g) && ctx.canBanishFromGraveyard() && ctx.state().player(ctx.controller()).monsters()
                .stream().anyMatch(c -> ownRda(ctx, c) && !Filters.nameOf(c).equals(g.data.name()));
    }

    private static List<CardInstance> tagNames(EffectContext ctx, CardInstance t) {
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(f -> f.data.isMonster()
                && f.data.monster().frame() == MonsterFrame.FUSION && !f.data.name().equals(Filters.nameOf(t))).toList();
    }

    private static List<List<CardInstance>> xyzSets(EffectContext ctx, CardInstance x) {
        List<CardInstance> mine = ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && !c.isToken()).toList();
        List<List<CardInstance>> out = new ArrayList<>();
        for (int mask = 1; mask < 1 << mine.size(); mask++) {
            int m = mask;
            List<CardInstance> set = java.util.stream.IntStream.range(0, mine.size()).filter(i -> (m >> i & 1) == 1).mapToObj(mine::get).toList();
            if (ctx.xyzSummonable(x, set)) out.add(set);
        }
        return out;
    }

    private static List<CardInstance> wonderXyz(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(x -> x.data.isMonster() && x.data.monster().isXyz() && !xyzSets(ctx, x).isEmpty()).toList();
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
