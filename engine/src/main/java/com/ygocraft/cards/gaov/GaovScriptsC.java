package com.ygocraft.cards.gaov;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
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
import java.util.stream.Stream;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Galactic Overlord, lot C. */
final class GaovScriptsC {
    private GaovScriptsC() {}

    private static boolean hieratic(CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "Hieratic");
    }

    private static boolean dragon(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON;
    }

    private static boolean dragonNormal(EffectContext ctx, CardInstance c) {
        return dragon(ctx, c) && c.isNormalMonster();
    }

    /** Main, Deck et Cimetière. */
    private static List<CardInstance> handDeckGrave(EffectContext ctx, CardFilter f) {
        return summonable(ctx, Stream.of(me(ctx).hand(), me(ctx).deck(), me(ctx).graveyard()).flatMap(List::stream).toList(), f);
    }

    /** Invoque Spécialement 1 carte de la main, du Deck ou du Cimetière ; {@code zeroed} : ATK et DEF 0. */
    private static void summonAnywhere(EffectContext ctx, CardFilter f, boolean zeroed, BattlePosition position) {
        List<CardInstance> options = handDeckGrave(ctx, f);
        if (options.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        boolean fromDeck = c.zone() == ZoneType.DECK;
        int uid = c.uid;
        if (ctx.specialSummon(c, ctx.controller(), position != null ? position : ctx.choosePosition(c)) && zeroed) {
            CardInstance s = ctx.state().card(uid);
            ctx.setFinalAtk(s, 0);
            ctx.setFinalDef(s, 0);
        }
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    /** « When this card is Tributed: Special Summon 1 … from your hand, Deck or GY ». */
    private static EffectDefinition.Builder whenTributed(String key, CardFilter f, boolean zeroed) {
        return on(key, TRIGGER).allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                        && (m.from() == ZoneType.MONSTER_ZONE || m.from() == ZoneType.HAND) && ctx.leftByTribute(ctx.source()))
                .resolve(ctx -> summonAnywhere(ctx, f, zeroed, null));
    }

    private static EffectDefinition.Builder normalDragonWhenTributed() {
        return whenTributed("tributed", GaovScriptsC::dragonNormal, true);
    }

    /** « You can Special Summon this card (from your hand) by Tributing 1 "Hieratic" monster. » */
    private static EffectDefinition.Builder byTributingHieratic() {
        return on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1 && hieratic(mats.getFirst())
                && mats.getFirst().zone() == ZoneType.MONSTER_ZONE && ctx.canBeTributed(mats.getFirst()));
    }

    private static List<CardInstance> otherHieratics(EffectContext ctx) {
        return Stream.concat(me(ctx).hand().stream(), me(ctx).monsters().stream())
                .filter(c -> c != ctx.source() && hieratic(c) && (c.zone() == ZoneType.HAND || c.isFaceUp())).toList();
    }

    /** Su / Nebthet : sacrifier 1 « Hieratic » (main ou Terrain) pour détruire 1 cible adverse. */
    private static EffectDefinition.Builder tributeToDestroy(CardFilter target) {
        return on("strike", IGNITION).oncePerTurn().destroysTargets()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.tribute", GaovScriptsC::otherHieratics, 1, (ctx, l) -> ctx.tribute(l.getFirst())))
                .target(Targeting.exactly(1, target))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); });
    }

    static void register(CardScriptRegistry r) {
        // Hieratic Dragon of Nuit
        add(r, 41639001L, on("call", TRIGGER).oncePerTurn().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> {
                    var link = ctx.respondingTo();
                    return e instanceof DuelEvent.ChainLinkAdded a && monsterUp(ctx.source()) && link != null
                            && link.number() == a.number() && link.targetUids().contains(ctx.source().uid);
                })
                .resolve(ctx -> summonAnywhere(ctx, GaovScriptsC::dragonNormal, true, null)));

        // Hieratic Dragon of Gebeb
        add(r, 78033100L,
                on("slay", TRIGGER).allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> killed(ctx, e))
                        .resolve(ctx -> summonAnywhere(ctx, GaovScriptsC::dragonNormal, true, null)),
                whenTributed("tributed", (ctx, c) -> hieratic(c) && c.isNormalMonster(), false));

        // Hieratic Dragon of Eset
        add(r, 4022819L,
                on("free", CONTINUOUS).restriction(RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> true),
                on("mark", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL
                            && ctx.tributesOf(ctx.source()).isEmpty())
                        ctx.setCardCounter(ctx.source(), "untributed", 1);
                }),
                on("weak", CONTINUOUS).originalStats(
                        ctx -> ctx.cardCounter(ctx.source(), "untributed") == 1 ? 1000 : ctx.source().originalAtk(),
                        ctx -> ctx.source().originalDef()),
                on("level", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && dragonNormal(ctx, c) && ctx.level(c) >= 1))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                            int level = ctx.level(t);
                            for (CardInstance m : ctx.state().monstersOnField())
                                if (m.isFaceUp() && hieratic(m) && ctx.level(m) >= 1) ctx.setLevelThisTurn(m, level);
                        }),
                normalDragonWhenTributed());

        // Hieratic Dragon of Nebthet / of Su
        add(r, 31516413L, byTributingHieratic(),
                tributeToDestroy((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent())
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER),
                normalDragonWhenTributed());
        add(r, 3300267L, byTributingHieratic(),
                tributeToDestroy((ctx, c) -> Filters.spellTrapOnField().test(ctx, c) && c.controller() == ctx.opponent())
                        .destroysSpellTraps(ctx -> true),
                normalDragonWhenTributed());

        // Hieratic Dragon of Tefnuit
        add(r, 77901552L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()),
                on("tired", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                }),
                normalDragonWhenTributed());

        // Hieratic Dragon of Asar
        add(r, 30794966L,
                on("procedure", CONTINUOUS).banishingEachProcedure(
                        (ctx, c) -> inMyGrave(ctx, c) && dragon(ctx, c) && ctx.hasAttribute(c, Attribute.LIGHT),
                        (ctx, c) -> inMyGrave(ctx, c) && dragonNormal(ctx, c)),
                on("guard", CONTINUOUS).restriction(RestrictionKind.MAY_TRIBUTE_INSTEAD,
                        (ctx, c) -> c != ctx.source() && monsterUp(c) && hieratic(c)));

        // Hieratic Dragon of Sutekh
        add(r, 66789970L,
                on("only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("procedure", CONTINUOUS).banishingProcedure(3, (ctx, c) -> inMyGrave(ctx, c) && dragonNormal(ctx, c)),
                on("blast", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> ctx.banishableGraveyardMonsters((x, c) -> dragon(x, c)), 1, (ctx, l) -> ctx.banish(l.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Hieratic Dragon King of Atum
        CardFilter anyDragon = GaovScriptsC::dragon;
        add(r, 27337596L, on("summon", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && canSummonFromDeck(ctx, anyDragon))
                .cost(new Cost() {
                    public boolean canPay(EffectContext ctx) { return Cost.detach(1).canPay(ctx); }
                    public void pay(EffectContext ctx) { throw new IllegalStateException("choice cost paid without a choice"); }
                    public com.ygocraft.engine.effect.EffectParts.CostChoice choice(EffectContext ctx) { return Cost.detach(1).choice(ctx); }
                    public void pay(EffectContext ctx, List<CardInstance> chosen) {
                        Cost.detach(1).pay(ctx, chosen);
                        ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                    }
                })
                .resolve(ctx -> {
                    List<CardInstance> options = summonable(ctx, me(ctx).deck(), anyDragon);
                    if (!options.isEmpty() && me(ctx).freeMonsterZone() >= 0) {
                        CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                        int uid = c.uid;
                        if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) {
                            ctx.setFinalAtk(ctx.state().card(uid), 0);
                            ctx.setFinalDef(ctx.state().card(uid), 0);
                        }
                    }
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Hieratic Sun Dragon Overlord of Heliopolis
        add(r, 64332231L, on("sun", IGNITION).oncePerTurn().destroysSpellTraps(ctx -> true)
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> monsterUp(ctx.source()) && tributable(ctx).stream()
                        .anyMatch(t -> ctx.state().allCards().stream().anyMatch(c -> c != t && c.zone().isOnField())))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    List<CardInstance> offer = tributable(ctx);
                    List<CardInstance> field = ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).distinct().toList();
                    // shortcut: au plus (cartes du Terrain - 1) Sacrifices ; le reste du Terrain couvre toujours les destructions
                    int max = Math.min(offer.size(), field.size());
                    while (max > 0) {
                        List<CardInstance> paid = ctx.select("ygocraft.select.tribute", offer, 1, max);
                        List<CardInstance> left = field.stream().filter(c -> !paid.contains(c)).toList();
                        if (left.size() < paid.size()) { max--; continue; }
                        List<CardInstance> doomed = ctx.select("ygocraft.select.destroy", left, paid.size(), paid.size());
                        paid.forEach(ctx::tribute);
                        ctx.destroyAll(doomed);
                        return;
                    }
                }));

        // Hieratic Seal of Convocation
        CardFilter anyHieratic = (ctx, c) -> hieratic(c);
        add(r, 25377819L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !deck(ctx, anyHieratic).isEmpty())
                .resolve(ctx -> search(ctx, anyHieratic)));

        // Hieratic Seal of Supremacy
        add(r, 51365514L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !summonable(ctx, me(ctx).hand(), anyHieratic).isEmpty())
                .resolve(ctx -> summonOne(ctx, summonable(ctx, me(ctx).hand(), anyHieratic))));

        // Hieratic Seal of Banishment
        Cost tributeHieratic = Cost.choose("ygocraft.select.tribute",
                ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && hieratic(c)).toList(), 1, (ctx, l) -> ctx.tribute(l.getFirst()));
        add(r, 11975962L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.canBanish())
                .cost(tributeHieratic)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }));

        // Hieratic Seal of Reflection
        add(r, 47360060L, on("activate", CARD_ACTIVATION).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.respondingTo() != null)
                .cost(tributeHieratic)
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null) return;
                    ctx.negateActivation(link);
                    if (link.source().zone() == ZoneType.HAND) ctx.destroyAnywhere(link.source());
                }));

        // Hieratic Seal of the Dragon King (Gemini)
        CardFilter otherSeal = (ctx, c) -> hieratic(c) && !Filters.nameOf(c).equals("Hieratic Seal of the Dragon King");
        add(r, 64514622L, on("release", IGNITION).specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && !handDeckGrave(ctx, otherSeal).isEmpty())
                .cost(Cost.tributeSelf())
                .resolve(ctx -> summonAnywhere(ctx, otherSeal, false, BattlePosition.FACE_UP_DEFENSE)));

        // Hieratic Seal From the Ashes
        CardFilter banishedHieratic = (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp() && hieratic(c);
        CardFilter graveHieratic = (ctx, c) -> inMyGrave(ctx, c) && hieratic(c);
        add(r, 53670497L,
                on("activate", CARD_ACTIVATION),
                on("ashes_mill", QUICK).oncePerTurn()
                        .condition(ctx -> ctx.source().isFaceUp() && ctx.state().turnPlayer() == ctx.opponent()
                                && !deck(ctx, anyHieratic).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, anyHieratic);
                            if (!ctx.source().isFaceUp() || found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("ashes_back", QUICK).oncePerTurn()
                        .condition(ctx -> ctx.source().isFaceUp() && ctx.state().turnPlayer() == ctx.controller())
                        .target(Targeting.exactly(1, banishedHieratic))
                        .resolve(ctx -> {
                            if (ctx.source().isFaceUp() && ctx.isStillValidTarget(ctx.target(0))) ctx.sendToGraveyard(ctx.target(0));
                        }),
                on("rise", TRIGGER).allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.SPELL_TRAP_ZONE && m.to() == ZoneType.GRAVEYARD
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .target(Targeting.exactly(1, graveHieratic))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Beetron
        add(r, 30587695L, on("call", IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeMonsterZone() >= 0)
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> me(ctx).spellTraps().stream().filter(CardInstance::isFaceUp).toList(), 1,
                        (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                .target(Targeting.exactly(1, (ctx, c) -> inMyGrave(ctx, c) && c.data.isMonster() && ctx.race(c) == MonsterRace.INSECT
                        && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }));

        // Nomadic Force
        add(r, 92887027L, on("ambush", TRIGGER).optional().allowedInDamageStep().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .when((ctx, e) -> killed(ctx, e))
                .cost(Cost.tributeSelf())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                        && c.position() == BattlePosition.FACE_DOWN_DEFENSE))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Absorbing Jar
        CardFilter setCard = (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE) && !c.isFaceUp();
        add(r, 3900605L, on("flip", FLIP).destroysSpellTraps(ctx -> true).drawsCards()
                .resolve(ctx -> {
                    List<CardInstance> set = ctx.state().allCards().stream().filter(c -> setCard.test(ctx, c)).distinct().toList();
                    int[] uids = set.stream().mapToInt(c -> c.uid).toArray();
                    int[] owners = set.stream().mapToInt(CardInstance::controller).toArray();
                    ctx.destroyAll(set);
                    int[] lost = new int[2];
                    for (int i = 0; i < uids.length; i++) {
                        CardInstance c = ctx.state().card(uids[i]);
                        if (c == null || !c.zone().isOnField()) lost[owners[i]]++;
                    }
                    for (int p : new int[]{ctx.state().turnPlayer(), 1 - ctx.state().turnPlayer()})
                        if (lost[p] > 0) ctx.draw(p, lost[p]);
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SET, CardFilter.ANY);
                }));

        // Morpho Butterspy
        add(r, 43573231L, on("sap", TRIGGER).oncePerTurn().optional()
                .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && ctx.state().damageTiming() == null && monsterUp(ctx.source())
                        && turnedBy(ctx, p.uid()) != null)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()
                        && ctx.triggerEvents().stream().anyMatch(e -> e instanceof DuelEvent.PositionChanged p && p.uid() == c.uid)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.modifyStats(t, -1000, -1000);
                }));

        // Spiritual Light Art - Hijiri
        add(r, 5037726L, on("activate", CARD_ACTIVATION).specialSummons()
                .cost(Cost.choose("ygocraft.select.tribute",
                        ctx -> me(ctx).monsters().stream().filter(c -> ctx.hasAttribute(c, Attribute.LIGHT)).toList(), 1,
                        (ctx, l) -> ctx.tribute(l.getFirst())))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.data.isMonster()
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    List<CardInstance> traps = ctx.state().player(ctx.opponent()).hand().stream().filter(c -> c.data.isTrap()).toList();
                    if (!traps.isEmpty() && !ctx.selectRevealed(ctx.opponent(), "ygocraft.select.reveal_to_negate", traps, 0, 1).isEmpty())
                        return;
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Night Beam
        add(r, 89882100L, on("activate", CARD_ACTIVATION).destroysTargets().destroysSpellTraps(ctx -> true)
                .restriction(RestrictionKind.TARGETS_CANNOT_RESPOND, (ctx, c) -> false)
                .target(Targeting.exactly(1, (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                        && !c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Influence Dragon
        add(r, 54936498L, on("sway", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.changeRaceUntilEndOfTurn(t, MonsterRace.DRAGON);
                }));

        // Return
        add(r, 47247413L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !recovered(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> cards = recovered(ctx);
                    if (cards.isEmpty()) return;
                    ctx.sendToDeckBottom(ctx.select(ctx.opponent(), "ygocraft.select.return_to_deck", cards, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.opponent());
                }));
    }

    private static boolean inMyGrave(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller();
    }

    private static List<CardInstance> tributable(EffectContext ctx) {
        if (!ctx.tributesAllowed()) return List.of();
        return Stream.concat(me(ctx).hand().stream(), me(ctx).monsters().stream())
                .filter(c -> c.data.isMonster() && ctx.canBeTributed(c)).toList();
    }

    private static CardInstance turnedBy(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.opponent() ? c : null;
    }

    /** Return : les cartes que l'adversaire vient de reprendre de son Cimetière, encore dans sa main. */
    private static List<CardInstance> recovered(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.GRAVEYARD && m.to() == ZoneType.HAND) {
                CardInstance c = ctx.state().card(m.uid());
                if (c != null && c.zone() == ZoneType.HAND && c.controller() == ctx.opponent()) out.add(c);
            }
        return out;
    }
}
