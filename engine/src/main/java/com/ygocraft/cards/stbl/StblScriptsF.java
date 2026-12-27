package com.ygocraft.cards.stbl;

import com.ygocraft.cards.rgbt.RgbtScriptsD;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.rds.RdsScriptsC.flippedFaceUp;
import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Starstrike Blast (et Duel Terminal 04, JUMP), lot F : Ice Barrier, Fabled, Koa'ki Meiru, Monarque, Pièges. */
final class StblScriptsF {
    private StblScriptsF() {}

    private static boolean ice(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Ice Barrier"); }

    private static boolean fabled(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Fabled"); }

    private static boolean anotherIce(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c != ctx.source() && c.isFaceUp() && ice(c));
    }

    private static List<CardInstance> fabledHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c != ctx.source() && fabled(c)).toList();
    }

    private static List<CardInstance> iceHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(StblScriptsF::ice).toList();
    }

    private static boolean inGrave(EffectContext ctx) { return ctx.source().zone() == ZoneType.GRAVEYARD; }

    private static boolean discardedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDiscarded d && d.uid() == ctx.source().uid && inGrave(ctx);
    }

    private static boolean endPhase(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END;
    }

    private static Cost discardFabled() {
        return Cost.choose("ygocraft.select.discard_cost", StblScriptsF::fabledHand, 1, (ctx, chosen) -> chosen.forEach(ctx::discard));
    }

    /** « During your Main Phase: discard 1 "Fabled" monster, and if you do, Special Summon this card from your hand. » */
    private static com.ygocraft.engine.effect.EffectDefinition.Builder handSummon(java.util.function.Consumer<EffectContext> then) {
        return on("hand_summon", IGNITION).fromHand().makesDiscard().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && !fabledHand(ctx).isEmpty()
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.HAND || fabledHand(ctx).isEmpty()) return;
                    CardInstance cost = ctx.select("ygocraft.select.discard_cost", fabledHand(ctx), 1, 1).getFirst();
                    BattlePosition pos = ctx.choosePosition(ctx.source());
                    ctx.discard(cost);
                    if (ctx.source().zone() == ZoneType.HAND && ctx.specialSummon(ctx.source(), ctx.controller(), pos))
                        then.accept(ctx);
                });
    }

    private static List<CardInstance> smallFabled(EffectContext ctx) {
        return summonable(ctx, me(ctx).hand(), (c2, c) -> fabled(c) && c.data.monster().levelAtMost(2));
    }

    static final CardData DOPPEL_TOKEN = CardData.monster(53855410L, "Doppel Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            com.ygocraft.engine.card.Attribute.DARK, MonsterRace.WARRIOR, 1, 400, 400), "");

    static void register(CardScriptRegistry r) {
        iceBarrier(r);
        fabledCards(r);
        others(r);
    }

    private static void iceBarrier(CardScriptRegistry r) {
        // Dance Princess of the Ice Barrier — révéler N « Ice Barrier », renvoyer N Magies/Pièges Posés adverses.
        CardFilter foeSet = (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                && c.controller() == ctx.opponent() && !c.isFaceUp();
        add(r, 59546528L, on("dance", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && anotherIce(ctx))
                .cost(Cost.chooseUpTo("ygocraft.select.reveal_cost", StblScriptsF::iceHand,
                        (java.util.function.ToIntFunction<EffectContext>) ctx -> (int) ctx.state().player(ctx.opponent()).spellTraps().stream()
                                .filter(c -> !c.isFaceUp()).count(),
                        (ctx, chosen) -> { chosen.forEach(ctx::reveal); ctx.setCostValue(chosen.size()); }))
                .target(new Targeting(1, 6, foeSet).withSetRule((ctx, s) -> ctx.costValue() == 0 || s.size() == ctx.costValue()).chosenAfterCost())
                .resolve(ctx -> ctx.targets().stream().filter(t -> ctx.isStillValidTarget(t) && !t.isFaceUp()).toList()
                        .forEach(ctx::returnToHand)));

        // Medallion of the Ice Barrier
        add(r, 84206435L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !deck(ctx, (c2, c) -> ice(c)).isEmpty())
                .resolve(ctx -> search(ctx, (c2, c) -> ice(c))));

        // Mirror of the Ice Barrier — ce tour, riposte à chaque bannissement par un effet de monstre adverse.
        add(r, 10691144L, on("activate", CARD_ACTIVATION).resolve(ctx -> {
            boolean[] pending = new boolean[3];                          // main, Terrain, Cimetière : une fois par lot
            ctx.watchEvents(ctx.state().turnNumber(), (c2, e) -> {
                if (!(e instanceof DuelEvent.CardMoved m) || m.to() != ZoneType.BANISHED) return false;
                CardInstance c = c2.state().card(m.uid());
                if (c == null || c2.banishedByMonsterEffectOf(c) != c2.opponent()) return false;
                int zone = m.from() == ZoneType.HAND && c.owner == c2.controller() ? 0
                        : m.from() == ZoneType.GRAVEYARD && c.owner == c2.controller() ? 2
                        : m.from().isOnField() && c2.controllerWhenItLeftTheField(c) == c2.controller() ? 1 : -1;
                if (zone < 0 || pending[zone]) return false;
                pending[zone] = true;
                c2.applyOutsideChain(c3 -> mirror(c3, zone, pending));
                return false;
            });
        }));

        // Defender of the Ice Barrier
        add(r, 82498947L, on("wall", CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK,
                (ctx, c) -> monsterUp(ctx.source()) && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                        && c.isFaceUp() && anotherIce(ctx) && ctx.effectiveAtk(c) >= ctx.effectiveDef(ctx.source())));

        // Warlock of the Ice Barrier
        add(r, 18482591L, on("seal", CONTINUOUS).restriction(RestrictionKind.SPELLS_MUST_BE_SET, (ctx, c) -> anotherIce(ctx)));

        // Sacred Spirit of the Ice Barrier
        CardFilter foeMonster = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent();
        add(r, 44877690L,
                on("no_ss", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()),
                on("home", TRIGGER)
                        .when((ctx, e) -> endPhase(ctx, e) && monsterUp(ctx.source()) && ctx.normalSummonedOrFlippedThisTurn(ctx.source()))
                        .condition(ctx -> !anotherIce(ctx))
                        .resolve(ctx -> { if (monsterUp(ctx.source()) && !anotherIce(ctx)) ctx.returnToHand(ctx.source()); }),
                on("push", TRIGGER)
                        .when((ctx, e) -> endPhase(ctx, e) && monsterUp(ctx.source()) && ctx.normalSummonedOrFlippedThisTurn(ctx.source()))
                        .condition(StblScriptsF::anotherIce)
                        .target(Targeting.exactly(1, foeMonster))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // General Raiho of the Ice Barrier (question posée par le moteur à la résolution)
        add(r, 81275309L, on("tax", CONTINUOUS).restriction(RestrictionKind.OPPONENT_MONSTER_EFFECTS_TAXED, (ctx, c) -> false));

        // Strategist of the Ice Barrier
        add(r, 50032342L, on("draw", IGNITION).oncePerTurn().drawsCards()
                .condition(ctx -> monsterUp(ctx.source()) && !me(ctx).deck().isEmpty())
                .cost(Cost.choose("ygocraft.select.send_cost", StblScriptsF::iceHand, 1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Secret Guards of the Ice Barrier
        add(r, 27527047L, on("guard", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT_MONSTERS,
                (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && ice(c)));

        // General Gantala of the Ice Barrier
        CardFilter otherIceDead = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && ice(c)
                && !Filters.hasName(c, "General Gantala of the Ice Barrier") && ctx.canBeSpecialSummoned(c);
        add(r, 53921056L, on("rally", TRIGGER).optional().oncePerTurn().specialSummons()
                .when((ctx, e) -> endPhase(ctx, e) && ctx.state().turnPlayer() == ctx.controller() && monsterUp(ctx.source()))
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, otherIceDead))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Trishula, Dragon of the Ice Barrier — sans cibler ; la carte de la main est tirée au hasard.
        add(r, 52687916L, on("trishula", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                .condition(ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty() || !foeField(ctx).isEmpty() || !foeGrave(ctx).isEmpty())
                .resolve(ctx -> {
                    var foe = ctx.state().player(ctx.opponent());
                    List<CardInstance> gone = new ArrayList<>();
                    if (!foeField(ctx).isEmpty()) gone.addAll(ctx.select("ygocraft.select.banish", foeField(ctx), 0, 1));
                    if (!foeGrave(ctx).isEmpty()) gone.addAll(ctx.select("ygocraft.select.banish", foeGrave(ctx), 0, 1));
                    if (!foe.hand().isEmpty()) {
                        CardInstance random = foe.hand().get(ctx.randomIndex(foe.hand().size()));
                        if (ctx.chooseOption(ctx.controller(), "ygocraft.select.banish_hand_card",
                                List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0) gone.add(random);
                    }
                    gone.forEach(ctx::banish);
                }));
    }

    private static List<CardInstance> foeField(EffectContext ctx) {
        var foe = ctx.state().player(ctx.opponent());
        return java.util.stream.Stream.concat(foe.monsters().stream(), foe.spellTraps().stream()).distinct().toList();
    }

    private static List<CardInstance> foeGrave(EffectContext ctx) {
        return ctx.canBanishFromGraveyard() ? ctx.state().player(ctx.opponent()).graveyard() : List.of();
    }

    /** Une branche de Mirror of the Ice Barrier : 0 = main (au hasard), 1 = Terrain, 2 = Cimetière. */
    private static void mirror(EffectContext ctx, int zone, boolean[] pending) {
        var foe = ctx.state().player(ctx.opponent());
        if (zone == 0) {
            List<CardInstance> hand = new ArrayList<>(foe.hand()), picked = new ArrayList<>();
            while (picked.size() < 2 && !hand.isEmpty()) picked.add(hand.remove(ctx.randomIndex(hand.size())));
            pending[zone] = false;
            picked.forEach(ctx::banish);
            return;
        }
        List<CardInstance> from = zone == 1 ? foeField(ctx) : foeGrave(ctx);
        List<CardInstance> chosen = from.isEmpty() ? List.of() : ctx.select("ygocraft.select.banish", from, 1, Math.min(2, from.size()));
        pending[zone] = false;
        chosen.forEach(ctx::banish);
    }

    private static void fabledCards(CardScriptRegistry r) {
        // The Fabled Rubyruda
        add(r, 94845226L, on("block", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && monsterUp(ctx.source()))
                .cost(discardFabled())
                .resolve(EffectContext::negateAttack));

        // The Fabled Chawa / Nozoochee
        add(r, 29905795L, handSummon(ctx -> { }));
        add(r, 55277252L,
                handSummon(ctx -> ctx.setCardCounter(ctx.source(), "nozoochee", 1)),
                on("friend", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.cardCounter(ctx.source(), "nozoochee") == 1)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !smallFabled(ctx).isEmpty())
                        .resolve(ctx -> summonOne(ctx, smallFabled(ctx))));

        // The Fabled Catsith
        add(r, 56399890L, on("scratch", TRIGGER).allowedInDamageStep().destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                .when(StblScriptsF::discardedSelf)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // The Fabled Cerburrel
        add(r, 82888408L, on("back", TRIGGER).allowedInDamageStep().specialSummons()
                .when(StblScriptsF::discardedSelf)
                .condition(ctx -> inGrave(ctx) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (inGrave(ctx) && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }));

        // The Fabled Ganashia — +200 ATK et bannie en quittant le Terrain, si Invoquée de cette façon.
        add(r, 18282103L, on("back", TRIGGER).allowedInDamageStep().specialSummons()
                .when(StblScriptsF::discardedSelf)
                .condition(ctx -> inGrave(ctx) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (!inGrave(ctx) || me(ctx).freeMonsterZone() < 0) return;
                    if (!ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                    CardInstance now = ctx.state().card(self.uid);
                    ctx.modifyStats(now, 200, 0);
                    ctx.banishWhenItLeaves(now);
                }));

        // Defender / Unicore / Kudabbi (Synchros : matériels lus par MaterialRules)
        add(r, 44155002L, on("silence", CONTINUOUS).restriction(RestrictionKind.NEGATE_AND_DESTROY_OPPONENT_ACTIVATIONS,
                (ctx, c) -> ctx.state().player(0).hand().size() == ctx.state().player(1).hand().size()));
        add(r, 89194103L,
                on("shield", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.source() && me(ctx).hand().isEmpty()),
                on("shield2", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> c == ctx.source() && me(ctx).hand().isEmpty()),
                on("crumble", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> endPhase(ctx, e) && monsterUp(ctx.source()) && me(ctx).hand().size() >= 3)
                        .resolve(ctx -> { if (monsterUp(ctx.source()) && me(ctx).hand().size() >= 3) ctx.destroy(ctx.source()); }));

        // The Fabled Peggulsus
        add(r, 90616316L,
                on("hide", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when(StblScriptsF::discardedSelf)
                        .condition(ctx -> inGrave(ctx) && me(ctx).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE))
                        .resolve(ctx -> {
                            if (inGrave(ctx) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                        }),
                on("flip", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> flippedFaceUp(ctx, e))
                        .condition(ctx -> !deck(ctx, (c2, c) -> fabled(c)).isEmpty())
                        .cost(Cost.choose("ygocraft.select.reveal_cost", StblScriptsF::fabledHand, 1,
                                (ctx, chosen) -> chosen.forEach(ctx::reveal)))
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, (c2, c) -> fabled(c));
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // The Fabled Kokkator
        add(r, 26704411L, on("draw", TRIGGER).optional().canMissTiming().allowedInDamageStep().drawsCards()
                .when((ctx, e) -> killed(ctx, e))
                .condition(ctx -> !me(ctx).deck().isEmpty())
                .cost(discardFabled())
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Fabled Dianaira — la 1re Magie Normale adverse du tour devient « votre adversaire défausse 1 carte ».
        add(r, 53199020L,
                on("one_tribute", CONTINUOUS).restriction(RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> fabled(c)),
                on("no_set", CONTINUOUS).restriction(RestrictionKind.FEWER_TRIBUTES_NOT_FOR_SET, (ctx, c) -> c == ctx.source()),
                on("twist", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.ChainLinkAdded added) || added.player() != ctx.opponent()) return;
                    CardInstance dianaira = ctx.source();
                    int turn = ctx.state().turnNumber();
                    if (ctx.cardCounter(dianaira, "twist") == turn) return;
                    var link = ctx.state().chain().links().stream().filter(l -> l.number() == added.number()).findFirst().orElse(null);
                    if (link == null || link.effect().type() != CARD_ACTIVATION || !link.source().data.isSpell()
                            || link.source().data.spellType() != com.ygocraft.engine.card.SpellType.NORMAL) return;
                    ctx.replaceEffect(link, c2 -> {
                        // « your opponent » de la Magie = le contrôleur de Dianaira, qui choisit sa carte
                        List<CardInstance> hand = c2.state().player(c2.opponent()).hand();
                        if (!hand.isEmpty()) c2.discard(c2.select(c2.opponent(), "ygocraft.select.discard_cost", hand, 1, 1).getFirst());
                        c2.setCardCounter(dianaira, "twist", turn);
                    });
                }));
    }

    private static void others(CardScriptRegistry r) {
        // Koa'ki Meiru Wall
        add(r, 66816282L, RgbtScriptsD.upkeepRace(MonsterRace.ROCK),
                on("negate", QUICK).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null
                                && ctx.respondingTo().controller() == ctx.opponent()
                                && ctx.respondingTo().effect().type() == CARD_ACTIVATION && ctx.respondingTo().source().data.isSpell())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link != null && ctx.negateActivationOnly(link)) ctx.destroyAnywhere(link.source());
                        }));

        // Delg the Dark Monarch
        CardFilter foeDead = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent();
        add(r, 85718645L,
                on("tired", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                            && s.type() != SummonType.FLIP && s.type() != SummonType.SET)
                        ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                }),
                on("drain", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.FLIP && s.type() != SummonType.SET)
                        .condition(EffectContext::canBanishFromGraveyard)
                        .target(Targeting.upTo(2, foeDead))
                        .resolve(ctx -> {
                            List<CardInstance> valid = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            valid.forEach(ctx::banish);
                            if (!valid.isEmpty()) ctx.sendTopOfDeckToGraveyard(ctx.opponent(), valid.size());
                        }));

        // Doppelwarrior
        add(r, 53855409L,
                on("appear", TRIGGER).optional().fromHand().specialSummons()
                        .when((ctx, e) -> {
                            if (ctx.source().zone() != ZoneType.HAND || !(e instanceof DuelEvent.Summoned s) || !s.type().isSpecial()) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            return m != null && m.owner == ctx.controller() && ctx.arrivedFrom(m) == ZoneType.GRAVEYARD;
                        })
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                on("split", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || !inGrave(ctx)) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source());
                        })
                        .condition(StblScriptsF::twoZones)
                        .resolve(ctx -> {
                            if (!twoZones(ctx)) return;
                            for (int i = 0; i < 2; i++) ctx.specialSummonToken(DOPPEL_TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }));

        // Powersink Stone
        add(r, 67234805L,
                on("activate", CARD_ACTIVATION),
                on("charge", CONTINUOUS).onEvent((ctx, e) -> {
                    int n = ctx.cardCounter(ctx.source(), STONE);
                    if (e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END) {
                        if (n > 0) ctx.setCardCounter(ctx.source(), STONE, 0);
                        return;
                    }
                    if (!(e instanceof DuelEvent.ChainLinkAdded added) || n >= 2) return;
                    if (ctx.state().chain().links().stream().anyMatch(l -> l.number() == added.number()
                            && l.effect().type() != CARD_ACTIVATION && l.source().data.isMonster()))
                        ctx.setCardCounter(ctx.source(), STONE, n + 1);
                }),
                on("mute", CONTINUOUS).restriction(RestrictionKind.NEGATES_EFFECTS, StblScriptsF::drained),
                on("mute2", CONTINUOUS).restriction(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, StblScriptsF::drained));

        // Mischief of the Yokai
        add(r, 29795530L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp() && ctx.level(c) > 0))
                        .resolve(ctx -> ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList()
                                .forEach(c -> ctx.changeLevelThisTurn(c, -2))),
                on("grave_yokai", IGNITION)
                        .condition(ctx -> inGrave(ctx) && !ctx.sentToGraveyardThisTurn(ctx.source()) && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.of(StblScriptsF::inGrave, ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && ctx.level(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.changeLevelThisTurn(t, -1);
                        }));

        // Lightning Warrior (JMPS)
        add(r, 87259077L, on("bolt", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> killed(ctx, e))
                .resolve(ctx -> {
                    int n = ctx.state().player(ctx.opponent()).hand().size();
                    if (n > 0) ctx.inflictDamage(ctx.opponent(), 300 * n);
                }));

        // Axe of Fools
        add(r, 19578592L,
                on("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 1000, 0);
                        }),
                on("negate", CONTINUOUS).restriction(RestrictionKind.NEGATES_EFFECTS, (ctx, c) -> ctx.equippedMonster(ctx.source()) == c),
                on("bleed", TRIGGER).inflictsDamage(DamageThreat.BOTH)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.equippedMonster(ctx.source()) != null)
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m != null) ctx.inflictDamage(m.controller(), 500);
                        }));
        // Different Dimension Ground
        add(r, 31849106L, on("activate", CARD_ACTIVATION)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.BANISH_INSTEAD, (c2, c) -> c.data.isMonster())));
    }

    private static final String STONE = "shown_counter";

    private static boolean drained(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && ctx.cardCounter(ctx.source(), STONE) >= 2;
    }

    private static boolean twoZones(EffectContext ctx) {
        return ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() >= 2;
    }
}
