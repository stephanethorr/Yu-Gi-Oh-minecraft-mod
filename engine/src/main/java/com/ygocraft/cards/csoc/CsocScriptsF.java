package com.ygocraft.cards.csoc;

import com.ygocraft.cards.glas.GlasScriptsB;
import com.ygocraft.cards.lodt.LodtScripts;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.csoc.CsocScripts.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** CSOC, lot F (monstres) et les promos Thunder King Rai-Oh, The Light Ruler et Gandora. */
final class CsocScriptsF {
    private CsocScriptsF() {}

    static final CardData FIREBALL_TOKEN = CardData.monster(23116809L, "Fireball Token", new MonsterData(MonsterFrame.NORMAL,
            Set.of(), Attribute.FIRE, MonsterRace.PYRO, 1, 100, 100), "");

    private static EffectDefinition selfRule(String key, RestrictionKind kind) {
        return rule(key, kind, (ctx, c) -> c == ctx.source()).build();
    }

    private static boolean onFieldUp(EffectContext ctx) { return monsterUp(ctx.source()); }

    private static List<CardInstance> light(EffectContext ctx, List<CardInstance> cards) {
        return cards.stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)).toList();
    }

    private static boolean ownFire(EffectContext ctx, CardInstance c) { return ownMonster(ctx, c) && ctx.hasAttribute(c, Attribute.FIRE); }

    private static List<CardInstance> spellCounterMonsters(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> MfcScripts.canTakeSpellCounter(ctx, c)).toList();
    }

    private static List<CardInstance> counterHolders(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> up(c) && MfcScripts.spellCounters(ctx, c) > 0).toList();
    }

    private static boolean divineMonster(CardInstance c) { return MaterialRules.divineMaterial(c.data); }

    private static List<CardInstance> divineGrave(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(CsocScriptsF::divineMonster).toList();
    }

    private static List<CardInstance> otherFieldCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source()).toList();
    }

    /** « your opponent would Special Summon exactly 1 monster » (Rai-Oh). */
    private static boolean opponentSpecialSummonsOne(EffectContext ctx) {
        List<CardInstance> s = ctx.beingSummoned();
        return s.size() == 1 && s.getFirst().controller() == ctx.opponent() && !ctx.normalOrFlipSummonedThisTurn(s.getFirst());
    }

    private static final String COIN = "coin", BATTLED = "wiseman_foe", FOE_ATK = "wiseman_atk", FOE_DEF = "wiseman_def",
            MANTICORE = "manticore_turn";

    static void register(CardScriptRegistry r) {
        // Rai-Jin
        add(r, 37829468L,
                on("unique", CONTINUOUS).restriction(RestrictionKind.UNIQUE_ON_FIELD, (ctx, c) -> false),
                on("boost", CONTINUOUS).scalingAura((ctx, c) -> ownMonster(ctx, c) && ctx.hasAttribute(c, Attribute.LIGHT),
                        ctx -> 100 * light(ctx, me(ctx).graveyard()).size(), ctx -> 0),
                on("toll", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> myPhase(ctx, e, Phase.END))
                        .condition(ctx -> onFieldUp(ctx) && !light(ctx, mine(ctx, c -> true)).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> all = light(ctx, mine(ctx, c -> true));
                            if (!all.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", all, 1, 1).getFirst());
                        }));
        // Rai-Mei
        CardFilter tinyLight = (ctx, c) -> c.data.isMonster() && c.data.monster().level() <= 2 && ctx.hasAttribute(c, Attribute.LIGHT);
        add(r, 63223467L, on("search", TRIGGER).optional().allowedInDamageStep().when(CsocScripts::diedInBattle)
                .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> tinyLight.test(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> tinyLight.test(ctx, c)).toList();
                    if (!found.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));
        // Gladiator Beast Retiari
        add(r, 612115L, List.of(GlasScriptsB.battledNote(),
                GlasScriptsB.onGladSummon("banish").optional()
                        .condition(ctx -> !foe(ctx).graveyard().isEmpty() && ctx.canBanishFromGraveyard())
                        .resolve(ctx -> {
                            if (!foe(ctx).graveyard().isEmpty())
                                ctx.banish(ctx.select("ygocraft.select.banish", List.copyOf(foe(ctx).graveyard()), 1, 1).getFirst());
                        }).build(),
                GlasScriptsB.swap("Gladiator Beast Retiari")));
        // Night's End Sorcerer
        add(r, 36107810L, on("banish", TRIGGER).optional()
                .when((ctx, e) -> summonedSelf(ctx, e) && e instanceof DuelEvent.Summoned s && s.type() != SummonType.NORMAL
                        && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP)
                .condition(ctx -> ctx.canBanishFromGraveyard())
                .target(Targeting.upTo(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(ctx::banish)));
        // Tempest Magician
        add(r, 63101919L,
                on("charge", TRIGGER).when((ctx, e) -> summonedSelf(ctx, e) && e instanceof DuelEvent.Summoned s && s.type() == SummonType.SYNCHRO)
                        .resolve(ctx -> { if (onFieldUp(ctx)) MfcScripts.placeSpellCounter(ctx, ctx.source()); }),
                on("tempest_feed", IGNITION).oncePerTurn()
                        .condition(ctx -> onFieldUp(ctx) && !spellCounterMonsters(ctx).isEmpty())
                        .cost(Cost.chooseUpTo("ygocraft.select.discard_cost", ctx -> List.copyOf(me(ctx).hand()), 60, (ctx, chosen) -> {
                            chosen.forEach(ctx::discard);
                            ctx.setCostValue(chosen.size());
                        }))
                        .resolve(ctx -> {
                            List<CardInstance> picked = new ArrayList<>();
                            for (int i = 0; i < ctx.costValue(); i++) {
                                List<CardInstance> holders = spellCounterMonsters(ctx);
                                if (holders.isEmpty()) break;
                                picked.add(holders.size() == 1 ? holders.getFirst()
                                        : ctx.select("ygocraft.select.spell_counter", holders, 1, 1).getFirst());
                            }
                            picked.forEach(c -> MfcScripts.placeSpellCounter(ctx, c));
                        }),
                on("tempest_burst", IGNITION).inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> onFieldUp(ctx) && !counterHolders(ctx).isEmpty())
                        .cost(Cost.of(ctx -> !counterHolders(ctx).isEmpty(), ctx -> {
                            int n = 0;
                            for (CardInstance c : counterHolders(ctx)) {
                                int k = MfcScripts.spellCounters(ctx, c);
                                n += k;
                                MfcScripts.removeSpellCounters(ctx, c, k);
                            }
                            ctx.setCostValue(n);
                        }))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500 * ctx.costValue())));
        // Puppet Master
        CardFilter graveFiend = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && ctx.race(c) == MonsterRace.FIEND && ctx.canBeSpecialSummoned(c);
        add(r, 41442341L, on("strings", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> summonedSelf(ctx, e) && e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE)
                .condition(ctx -> ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() >= 2)
                .cost(Cost.payLp(2000))
                .target(Targeting.exactly(2, graveFiend))
                .resolve(ctx -> {
                    List<CardInstance> t = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    List<BattlePosition> pos = t.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < t.size(); i++)
                        if (ctx.specialSummon(t.get(i), ctx.controller(), pos.get(i)))
                            ctx.forbidAttackUntilTurn(t.get(i), ctx.state().turnNumber());
                }));
        // Machine Lord Ur
        add(r, 96938777L, List.of(selfRule("all", RestrictionKind.ATTACKS_ALL_MONSTERS),
                selfRule("harmless", RestrictionKind.OPPONENT_TAKES_NO_DAMAGE_FROM)));
        // Mosaic Manticore
        add(r, 8483333L,
                on("remember", CONTINUOUS).onEvent((ctx, e) -> {
                    if (summonedSelf(ctx, e) && e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE)
                        ctx.setCardCounter(ctx.source(), MANTICORE, ctx.state().turnNumber());
                }),
                on("mosaic", TRIGGER).specialSummons()
                        .when((ctx, e) -> {
                            int t = ctx.cardCounter(ctx.source(), MANTICORE);
                            return t > 0 && myPhase(ctx, e, Phase.STANDBY) && ctx.state().turnNumber() > t && ctx.state().turnNumber() <= t + 2;
                        })
                        .condition(ctx -> onFieldUp(ctx) && ctx.tributesOf(ctx.source()).stream().anyMatch(c -> back(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.tributesOf(ctx.source()).stream().filter(c -> back(ctx, c)).toList();
                            int free = (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
                            if (free <= 0 || all.isEmpty()) return;
                            List<CardInstance> chosen = all.size() <= free ? all
                                    : ctx.select("ygocraft.select.special_summon", all, free, free);
                            List<BattlePosition> pos = chosen.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < chosen.size(); i++)
                                if (ctx.specialSummon(chosen.get(i), ctx.controller(), pos.get(i))) {
                                    ctx.negateEffects(chosen.get(i));
                                    ctx.forbidAttackUntilTurn(chosen.get(i), Integer.MAX_VALUE);
                                }
                        }));
        // Goka, the Pyre of Malice
        add(r, 23116808L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && me(ctx).monsters().stream().anyMatch(c -> ownFire(ctx, c))),
                on("pyre", TRIGGER).destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> summonedSelf(ctx, e) && ctx.summonedByOwnProcedure(ctx.source()))
                        .target(Targeting.exactly(1, CsocScriptsF::ownFire))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                on("fireball", TRIGGER).specialSummons()
                        .when((ctx, e) -> myPhase(ctx, e, Phase.STANDBY)).condition(CsocScriptsF::onFieldUp)
                        .resolve(ctx -> ctx.specialSummonToken(FIREBALL_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)),
                on("feed", IGNITION).condition(CsocScriptsF::onFieldUp)
                        .cost(Cost.choose("ygocraft.select.tribute_cost",
                                ctx -> mine(ctx, c -> c != ctx.source() && ctx.hasAttribute(c, Attribute.FIRE)), 1,
                                (ctx, chosen) -> ctx.tribute(chosen.getFirst())))
                        .resolve(ctx -> { if (onFieldUp(ctx)) ctx.modifyStatsUntil(ctx.source(), 500, 0, EffectContext.Until.END_OF_TURN); }));
        // Red Ogre
        Targeting bounce = new Targeting(1, 20, (ctx, c) -> c.zone().isOnField(), (ctx, s) -> ctx.costValue() == 0 || s.size() == ctx.costValue())
                .chosenAfterCost();
        add(r, 68722455L, on("bounce", TRIGGER).optional().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when(CsocScripts::normalSummonedSelf)
                .cost(Cost.chooseUpTo("ygocraft.select.send_cost", ctx -> List.copyOf(me(ctx).hand()), 20, (ctx, chosen) -> {
                    chosen.forEach(ctx::sendToGraveyard);
                    ctx.setCostValue(chosen.size());
                }))
                .target(bounce)
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));
        // Neos Wiseman
        CardFilter faceUpNeos = (ctx, c) -> ownMonster(ctx, c) && Filters.hasName(c, "Elemental HERO Neos");
        CardFilter faceUpYubel = (ctx, c) -> ownMonster(ctx, c) && Filters.hasName(c, "Yubel");
        add(r, 5126490L,
                on("procedure", CONTINUOUS).sendingEachProcedure(faceUpNeos, faceUpYubel),
                on("only", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()),
                on("sturdy", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> c == ctx.source()),
                on("track", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a) {
                        int other = a.attackerUid() == ctx.source().uid ? a.targetUid() : a.targetUid() == ctx.source().uid ? a.attackerUid() : 0;
                        ctx.setCardCounter(ctx.source(), BATTLED, Math.max(other, 0));
                    } else if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.CALCULATION) {
                        CardInstance f = wisemanFoe(ctx);       // ATK/DEF retenues avant la destruction
                        if (f == null || f.zone() != ZoneType.MONSTER_ZONE) return;
                        ctx.setCardCounter(ctx.source(), FOE_ATK, ctx.effectiveAtk(f));
                        ctx.setCardCounter(ctx.source(), FOE_DEF, ctx.effectiveDef(f));
                    }
                }),
                on("drain", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && ctx.cardCounter(ctx.source(), BATTLED) > 0 && onFieldUp(ctx))
                        .resolve(ctx -> {
                            int atk = ctx.cardCounter(ctx.source(), FOE_ATK), def = ctx.cardCounter(ctx.source(), FOE_DEF);
                            ctx.setCardCounter(ctx.source(), BATTLED, 0);
                            ctx.inflictDamage(ctx.opponent(), atk);
                            ctx.gainLifePoints(ctx.controller(), def);
                        }));
        // Elemental HERO Divine Neos
        add(r, 31111109L,
                on("only", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()),
                on("absorb", IGNITION).oncePerTurn()
                        .condition(CsocScriptsF::onFieldUp)
                        .cost(Cost.choose("ygocraft.select.banish_cost", CsocScriptsF::divineGrave, 1, (ctx, chosen) -> {
                            ctx.setCostValue((int) chosen.getFirst().data.id());
                            ctx.banish(chosen.getFirst());
                        }))
                        .resolve(ctx -> {
                            if (!onFieldUp(ctx)) return;
                            ctx.modifyStats(ctx.source(), 500, 0);
                            ctx.gainEffectsThisTurn(ctx.source(), ctx.costValue());
                        }));

        // --- promos -------------------------------------------------------------------------------------------
        // Thunder King Rai-Oh (YG02)
        add(r, 71564252L,
                on("lock", CONTINUOUS).restriction(RestrictionKind.NO_SEARCH, (ctx, c) -> false),
                on("negate", QUICK).threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> onFieldUp(ctx) && opponentSpecialSummonsOne(ctx))
                        .cost(Cost.of(CsocScriptsF::onFieldUp, ctx -> ctx.sendToGraveyard(ctx.source())))
                        .resolve(ctx -> ctx.beingSummoned().forEach(ctx::negateSummon)));
        // Arcana Force EX - The Light Ruler (J612)
        CardFilter any = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller();
        add(r, 5861892L,
                on("procedure", CONTINUOUS).sendingEachProcedure(any, any, any),
                on("only", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()),
                on("arcana_toss", TRIGGER).when(CsocScripts::summonedSelf).condition(CsocScriptsF::onFieldUp)
                        .resolve(ctx -> { if (onFieldUp(ctx)) ctx.setCardCounter(ctx.source(), COIN, LodtScripts.arcanaHeads(ctx) ? 1 : 2); }),
                on("heads", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance v = killed(ctx, e, ctx.source());
                            return v != null && v.zone() == ZoneType.GRAVEYARD && onFieldUp(ctx) && ctx.cardCounter(ctx.source(), COIN) == 1;
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                on("tails", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.ChainLinkAdded a && onFieldUp(ctx) && a.uid() != ctx.source().uid
                                && ctx.cardCounter(ctx.source(), COIN) == 2 && ctx.respondingTo() != null
                                && ctx.respondingTo().number() == a.number() && ctx.respondingTo().targetUids().contains(ctx.source().uid))
                        .condition(ctx -> onFieldUp(ctx) && ctx.effectiveAtk(ctx.source()) >= 1000)
                        .resolve(ctx -> {
                            if (!onFieldUp(ctx) || ctx.effectiveAtk(ctx.source()) < 1000 || ctx.respondingTo() == null) return;
                            ctx.modifyStats(ctx.source(), -1000, 0);
                            ctx.negateActivation(ctx.respondingTo());
                        }));
        // Gandora the Dragon of Destruction (J701)
        add(r, 64681432L,
                on("only", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()),
                on("ruin", IGNITION).threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> onFieldUp(ctx) && !otherFieldCards(ctx).isEmpty())
                        .cost(Cost.of(ctx -> me(ctx).lifePoints() > 1, ctx -> ctx.payLifePoints(me(ctx).lifePoints() / 2)))
                        .resolve(ctx -> {
                            int n = 0;
                            for (CardInstance c : otherFieldCards(ctx)) if (ctx.destroyAndBanish(c)) n++;
                            if (onFieldUp(ctx)) ctx.modifyStats(ctx.source(), 300 * n, 0);
                        }),
                on("leave", TRIGGER)
                        .when((ctx, e) -> phase(ctx, e, Phase.END))
                        .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.normalOrFlipSummonedThisTurn(ctx.source()))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.sendToGraveyard(ctx.source()); }));
    }

    private static CardInstance wisemanFoe(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), BATTLED);
        return uid > 0 ? ctx.state().card(uid) : null;
    }

    private static boolean back(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(c);
    }
}
