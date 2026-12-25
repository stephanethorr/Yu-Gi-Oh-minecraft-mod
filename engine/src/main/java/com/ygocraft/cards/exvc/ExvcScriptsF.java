package com.ygocraft.cards.exvc;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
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

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Extreme Victory, lot F : Psychiques, Magies et Pièges divers (et quelques cartes de produits spéciaux). */
final class ExvcScriptsF {
    private ExvcScriptsF() {}

    private static final String LINK = "link";

    private static boolean psychic(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC; }

    private static boolean myGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static boolean myBanished(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp();
    }

    private static List<CardInstance> all(EffectContext ctx, CardFilter f) {
        return ctx.state().allCards().stream().filter(c -> f.test(ctx, c)).toList();
    }

    /** La source vient d'aller du Terrain au Cimetière. */
    private static boolean fieldToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    private static boolean leftField(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField();
    }

    private static boolean standby(DuelEvent e) { return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY; }

    /** Retient {@code c} (dans sa vie actuelle) sur la source, sous {@code key}. */
    private static void remember(EffectContext ctx, String key, CardInstance c) {
        ctx.setCardCounter(ctx.source(), key, c.uid + 1);
        ctx.setCardCounter(ctx.source(), key + "_inc", c.incarnation() + 1);
    }

    /** La carte retenue avant que la source ne change de zone, si elle n'a pas bougé depuis. */
    private static CardInstance remembered(EffectContext ctx, String key, boolean previousLife) {
        int uid = previousLife ? ctx.previousCardCounter(ctx.source(), key) : ctx.cardCounter(ctx.source(), key);
        int inc = previousLife ? ctx.previousCardCounter(ctx.source(), key + "_inc") : ctx.cardCounter(ctx.source(), key + "_inc");
        CardInstance c = uid == 0 ? null : ctx.state().card(uid - 1);
        return c != null && c.incarnation() + 1 == inc ? c : null;
    }

    static void register(CardScriptRegistry r) {
        psychics(r);
        spells(r);
        traps(r);
        monsters(r);
    }

    // ------------------------------------------------------------------ Psychiques

    private static void psychics(CardScriptRegistry r) {
        // Silent Psychic Wizard
        add(r, 62950604L,
                on("banish", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> normalSummonedSelf(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && psychic(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !psychic(ctx, t)) return;
                            ctx.banish(t);
                            // la carte doit être encore sur le Terrain pour « cet effet »
                            if (t.zone() == ZoneType.BANISHED && ctx.source().zone() == ZoneType.MONSTER_ZONE) remember(ctx, LINK, t);
                        }),
                on("back", TRIGGER).specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> fieldToGrave(ctx, e) && remembered(ctx, LINK, true) != null)
                        .resolve(ctx -> {
                            CardInstance c = remembered(ctx, LINK, true);
                            if (c != null && c.zone() == ZoneType.BANISHED && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(c))
                                ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Serene Psychic Witch
        CardFilter witchPick = (ctx, c) -> psychic(ctx, c) && c.data.monster().atk() <= 2000;
        add(r, 98358303L,
                on("banish", TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !deck(ctx, witchPick).isEmpty())
                        .resolve(ctx -> {
                            if (deck(ctx, witchPick).isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.banish_deck", deck(ctx, witchPick), 1, 1).getFirst();
                            ctx.banish(c);
                            ctx.shuffleDeck(ctx.controller());
                            if (c.zone() != ZoneType.BANISHED || ctx.source().zone() != ZoneType.GRAVEYARD) return;
                            remember(ctx, LINK, c);
                            // « the next Standby Phase » : celle de ce tour si on est encore en Draw Phase
                            int turn = ctx.state().turnNumber() + (ctx.state().phase() == Phase.DRAW ? 0 : 1);
                            ctx.setCardCounter(ctx.source(), "witch_turn", turn);
                        }),
                on("back", TRIGGER).specialSummons()
                        .when((ctx, e) -> standby(e) && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.cardCounter(ctx.source(), "witch_turn") == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD) return;
                            CardInstance c = remembered(ctx, LINK, false);
                            if (c != null && c.zone() == ZoneType.BANISHED && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(c))
                                ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Hushed Psychic Cleric — chaque monstre banni par son effet est marqué sur elle
        CardFilter banishedByCleric = (ctx, c) -> c.zone() == ZoneType.BANISHED && c.data.isMonster()
                && (ctx.source().zone() == ZoneType.MONSTER_ZONE ? ctx.cardCounter(ctx.source(), "cl" + c.uid)
                : ctx.previousCardCounter(ctx.source(), "cl" + c.uid)) == c.incarnation() + 1;
        add(r, 25343017L,
                on("turtle", TRIGGER)
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE, SummonType.FLIP))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source()) && ctx.source().position().isAttack())
                                ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("exile", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.send_cost", ctx -> me(ctx).hand(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && psychic(ctx, c)).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.banish(t);
                            if (t.zone() == ZoneType.BANISHED && ctx.source().zone() == ZoneType.MONSTER_ZONE)
                                ctx.setCardCounter(ctx.source(), "cl" + t.uid, t.incarnation() + 1);
                        }),
                on("back", TRIGGER).specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> fieldToGrave(ctx, e))
                        .target(Targeting.exactly(1, banishedByCleric))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Psi-Beast
        CardFilter leveled = (ctx, c) -> psychic(ctx, c) && c.data.monster().hasLevel();
        add(r, 46291010L, on("copy", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> normalSummonedSelf(ctx, e))
                .condition(ctx -> !deck(ctx, leveled).isEmpty())
                .resolve(ctx -> {
                    if (deck(ctx, leveled).isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.banish_deck", deck(ctx, leveled), 1, 1).getFirst();
                    int level = c.data.monster().level();
                    ctx.banish(c);
                    ctx.shuffleDeck(ctx.controller());
                    if (c.zone() == ZoneType.BANISHED && monsterUp(ctx.source())) ctx.setCardCounter(ctx.source(), "level_fixed", level);
                }));

        // Mental Seeker
        add(r, 36565699L, on("seek", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()
                        && ctx.arrivedFrom(ctx.source()) == ZoneType.BANISHED)
                .resolve(ctx -> {
                    var deck = ctx.state().player(ctx.opponent()).deck();
                    if (deck.isEmpty()) return;
                    List<CardInstance> top = List.copyOf(deck.subList(0, Math.min(3, deck.size())));
                    CardInstance pick = ctx.selectRevealed("ygocraft.select.banish_deck", top, 1, 1).getFirst();
                    top.forEach(ctx::reveal);
                    ctx.banish(pick);
                    ctx.shuffleDeck(ctx.opponent());
                }));
    }

    // ------------------------------------------------------------------ Magies

    private static boolean waterUp(EffectContext ctx, CardInstance c) { return c.isFaceUp() && ctx.hasAttribute(c, Attribute.WATER); }

    private static boolean ritualWater(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> waterUp(ctx, c) && c.data.isMonster()
                && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.RITUAL);
    }

    private static List<CardInstance> foeSet(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).spellTraps().stream().filter(c -> !c.isFaceUp()).toList();
    }

    private static boolean canPeekDecks(EffectContext ctx) {
        return ctx.state().player(0).deck().size() >= 2 || ctx.state().player(1).deck().size() >= 2;
    }

    private static void spells(CardScriptRegistry r) {
        // ESP Amplifier — les monstres présents à l'activation sont marqués (compteur sur chacun)
        CardFilter myPsychicUp = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && c.isFaceUp()
                && psychic(ctx, c);
        add(r, 84653834L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> !all(ctx, myPsychicUp).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> all(ctx, myPsychicUp)
                        .forEach(c -> ctx.setCardCounter(c, "esp" + ctx.source().uid, 1))))
                .resolve(ctx -> {
                    int gone = all(ctx, (c2, c) -> myBanished(c2, c) && psychic(c2, c)).size();
                    List<CardInstance> marked = all(ctx, (c2, c) -> monsterUp(c) && c2.cardCounter(c, "esp" + c2.source().uid) == 1);
                    marked.forEach(c -> ctx.setCardCounter(c, "esp" + ctx.source().uid, 0));
                    if (gone == 0 || marked.isEmpty()) return;
                    List<int[]> lives = new ArrayList<>();
                    for (CardInstance c : marked) {
                        ctx.modifyStats(c, 300 * gone, 0);
                        lives.add(new int[]{c.uid, c.incarnation()});
                    }
                    ctx.atEndPhase(c2 -> lives.forEach(l -> {
                        CardInstance c = c2.state().card(l[0]);
                        if (c != null && c.zone() == ZoneType.MONSTER_ZONE && c.incarnation() == l[1]) c2.banish(c);
                    }));
                }));

        // Psychic Feel Zone
        CardFilter tuner = (ctx, c) -> myBanished(ctx, c) && psychic(ctx, c) && c.data.monster().isTuner();
        CardFilter nonTuner = (ctx, c) -> myBanished(ctx, c) && psychic(ctx, c) && !c.data.monster().isTuner();
        add(r, 11047543L, on("activate", CARD_ACTIVATION).specialSummons()
                .target(Targeting.oneEach(tuner, nonTuner).withSetRule((ctx, s) -> s.size() == 2 && !feelZone(ctx, s).isEmpty()))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (back.size() != 2) return;
                    List<CardInstance> options = feelZone(ctx, back);
                    if (options.isEmpty()) return;
                    CardInstance synchro = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    back.forEach(ctx::sendToGraveyard);
                    ctx.specialSummonFromExtra(synchro, BattlePosition.FACE_UP_DEFENSE);
                }));

        // Contact with the Aquamirror
        add(r, 10925955L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> waterUp(ctx, c))
                        && (!foeSet(ctx).isEmpty() || canPeekDecks(ctx)))
                .resolve(ctx -> {
                    if (me(ctx).monsters().stream().noneMatch(c -> waterUp(ctx, c))) return;
                    boolean set = !foeSet(ctx).isEmpty(), decks = canPeekDecks(ctx);
                    List<String> options = new ArrayList<>();
                    if (set) options.add("ygocraft.option.aqua_set");
                    if (decks) options.add("ygocraft.option.aqua_deck");
                    if (set && decks && ritualWater(ctx)) options.add("ygocraft.option.aqua_both");
                    if (options.isEmpty()) return;
                    String choice = options.get(options.size() == 1 ? 0
                            : ctx.chooseOption(ctx.controller(), "ygocraft.select.aqua_effect", options));
                    boolean look = !choice.endsWith("deck"), peek = !choice.endsWith("set");
                    if (look) ctx.selectRevealed("ygocraft.select.look_at", foeSet(ctx), 0, 1);
                    if (!peek) return;
                    List<Integer> players = new ArrayList<>();
                    for (int p : new int[]{ctx.controller(), ctx.opponent()})
                        if (ctx.state().player(p).deck().size() >= 2) players.add(p);
                    int who = players.get(players.size() == 1 ? 0 : ctx.chooseOption(ctx.controller(), "ygocraft.select.aqua_deck",
                            List.of("ygocraft.option.my_deck", "ygocraft.option.opponent_deck")));
                    List<CardInstance> top = List.copyOf(ctx.state().player(who).deck().subList(0, 2));
                    ctx.reorderDeckTop(who, ctx.selectRevealed("ygocraft.select.big_eye", top, 2, 2));
                }));

        // Soundproofed — « jusqu'à la prochaine End Phase de l'adversaire »
        add(r, 42314669L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.atStartOfMainPhase1() && ctx.state().monstersOnField().stream()
                        .noneMatch(c -> c.controller() == ctx.controller() && c.isFaceUp() && synchro(c)))
                .resolve(ctx -> ctx.restrictUntilEndOfTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED, (c2, c) -> synchro(c),
                        ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 1 : 0))));

        // Out of the Blue
        CardFilter graveCard = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD;
        add(r, 79718768L,
                on("activate", CARD_ACTIVATION),
                on("watch", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded a && a.player() == ctx.opponent() && ctx.respondingTo() != null
                            && ctx.respondingTo().targetUids().stream().map(ctx.state()::card)
                            .anyMatch(t -> t != null && graveCard.test(ctx, t)))
                        ctx.setCardCounter(ctx.source(), "seen", a.number());
                }),
                on("vanish", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.ChainLinkAdded a && a.player() == ctx.opponent()
                                && ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && ctx.cardCounter(ctx.source(), "seen") == a.number())
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField()) return;
                            ctx.setCardCounter(ctx.source(), "seen", 0);
                            ctx.setCardCounter(ctx.source(), "self", 1);
                            if (!ctx.destroy(ctx.source())) ctx.setCardCounter(ctx.source(), "self", 0);
                        }),
                on("shuffle", TRIGGER)
                        .when((ctx, e) -> fieldToGrave(ctx, e) && ctx.previousCardCounter(ctx.source(), "self") == 1)
                        .resolve(ctx -> {
                            List<CardInstance> grave = List.copyOf(ctx.state().player(ctx.opponent()).graveyard());
                            if (grave.isEmpty()) return;
                            grave.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                            ctx.shuffleDeck(ctx.opponent());
                        }));

        // Self-Mummification
        add(r, 15103313L, on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToGraveyard(ctx.target(0)); }));

        // Z-ONE — détruite alors qu'elle était Posée
        CardFilter lasting = (ctx, c) -> myGrave(ctx, c) && c.data.isSpell()
                && (c.data.spellType() == SpellType.CONTINUOUS || c.data.spellType() == SpellType.FIELD);
        add(r, 62499965L, on("recover", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source())
                        && !ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                .target(Targeting.exactly(1, lasting))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));
    }

    private static boolean synchro(CardInstance c) {
        return c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO;
    }

    /** Synchros Psychiques de l'Extra Deck dont le Niveau est la somme des deux monstres renvoyés. */
    private static List<CardInstance> feelZone(EffectContext ctx, List<CardInstance> back) {
        int level = back.stream().mapToInt(c -> c.data.monster().level()).sum();
        return me(ctx).extraDeck().stream().filter(c -> synchro(c) && psychic(ctx, c) && c.data.monster().level() == level
                && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    // ------------------------------------------------------------------ Pièges

    /** Le monstre lié à cette carte (Safe Zone, Brain Hazard). */
    private static boolean bound(EffectContext ctx, CardInstance c) {
        return ctx.source().zone().isOnField() && ctx.source().isFaceUp() && c.zone() == ZoneType.MONSTER_ZONE
                && remembered(ctx, LINK, false) == c;
    }

    private static boolean shielded(EffectContext ctx, CardInstance c) { return bound(ctx, c) && c.isFaceUp(); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static void traps(CardScriptRegistry r) {
        // Safe Zone
        add(r, 38296564L,
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_ATTACK))
                        .resolve(ctx -> {
                            if (ctx.source().zone().isOnField() && ctx.isStillValidTarget(ctx.target(0)) && monsterUp(ctx.target(0)))
                                remember(ctx, LINK, ctx.target(0));
                        }),
                rule("battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, ExvcScriptsF::shielded),
                rule("effects", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> shielded(ctx, c)
                        && ctx.resolvingLink() != null && ctx.resolvingLink().controller() == ctx.opponent()),
                rule("target", RestrictionKind.CANNOT_BE_TARGETED_BY_SOURCE_OPPONENT, ExvcScriptsF::shielded),
                rule("direct", RestrictionKind.CANNOT_ATTACK_DIRECTLY, (ctx, c) -> shielded(ctx, c) && c.controller() == ctx.controller()),
                on("drag", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> leftField(ctx, e) && remembered(ctx, LINK, true) != null)
                        .resolve(ctx -> {
                            CardInstance m = remembered(ctx, LINK, true);
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(m);
                        }),
                on("broken", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE && m.to() != ZoneType.MONSTER_ZONE
                                && m.uid() + 1 == ctx.cardCounter(ctx.source(), LINK))
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.destroy(ctx.source()); }));

        // Brain Hazard
        CardFilter brainPick = (ctx, c) -> myBanished(ctx, c) && psychic(ctx, c) && ctx.canBeSpecialSummoned(c);
        add(r, 39531794L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, brainPick))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.source().zone().isOnField() || !ctx.isStillValidTarget(t) || me(ctx).freeMonsterZone() < 0) return;
                            if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) remember(ctx, LINK, t);
                        }),
                on("drag", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> leftField(ctx, e) && remembered(ctx, LINK, true) != null)
                        .resolve(ctx -> {
                            CardInstance m = remembered(ctx, LINK, true);
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(m);
                        }),
                on("broken", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && e instanceof DuelEvent.CardDestroyed d && d.uid() + 1 == ctx.cardCounter(ctx.source(), LINK))
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.destroy(ctx.source()); }));

        // Psychic Reactor
        add(r, 3146695L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && psychic(ctx, c)))
                .resolve(ctx -> {
                    List<int[]> marked = me(ctx).monsters().stream().filter(c -> c.isFaceUp() && psychic(ctx, c))
                            .map(c -> new int[]{c.uid, c.incarnation()}).toList();
                    int[] pair = {-1, -1};
                    ctx.watchEvents(ctx.state().turnNumber(), (c2, e) -> {
                        if (!(e instanceof DuelEvent.PhaseChanged p)) return false;
                        CardInstance a = c2.attacker(), t = c2.attackTarget();
                        if (p.timing() == DamageStepTiming.BEFORE_CALCULATION && a != null && t != null) {
                            for (CardInstance[] x : new CardInstance[][]{{a, t}, {t, a}})
                                if (x[0].controller() == c2.controller() && x[1].controller() == c2.opponent()
                                        && marked.stream().anyMatch(m -> m[0] == x[0].uid && m[1] == x[0].incarnation())) {
                                    pair[0] = x[0].uid;
                                    pair[1] = x[1].uid;
                                }
                        } else if (p.timing() == DamageStepTiming.AFTER_CALCULATION && pair[0] >= 0) {
                            int mine = pair[0], foe = pair[1];
                            pair[0] = -1;
                            c2.applyOutsideChain(c3 -> {
                                for (int uid : new int[]{mine, foe}) {
                                    CardInstance c = c3.state().card(uid);
                                    if (c != null && (c.zone() == ZoneType.MONSTER_ZONE || c.zone() == ZoneType.GRAVEYARD)) c3.banish(c);
                                }
                            });
                        }
                        return false;
                    });
                }));

        // Psychic Shockwave
        CardFilter machine = (ctx, c) -> c.data.isMonster() && c.data.monster().level() == 6 && ctx.hasAttribute(c, Attribute.DARK)
                && ctx.race(c) == MonsterRace.MACHINE;
        add(r, 72563071L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.controller() == ctx.opponent() && link.effect().type() == CARD_ACTIVATION
                            && link.source().data.isTrap() && canSummonFromDeck(ctx, machine);
                })
                .cost(Cost.choose("ygocraft.select.discard_cost",
                        ctx -> me(ctx).hand().stream().filter(c -> !c.data.isMonster()).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> summonFromDeck(ctx, machine)));

        // W Nebula Meteorite
        CardFilter nebula = (ctx, c) -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.race(c) == MonsterRace.REPTILE;
        add(r, 90075978L, on("activate", CARD_ACTIVATION).specialSummons()
                .resolve(ctx -> {
                    ctx.state().monstersOnField().stream().filter(c -> !c.isFaceUp()).toList()
                            .forEach(c -> ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE));
                    // hors chaîne : seul moyen de poser une question à l'End Phase
                    ctx.atEndPhase(c1 -> c1.applyOutsideChain(c2 -> {
                        List<CardInstance> mine = me(c2).monsters().stream().filter(c -> c.isFaceUp() && nebula.test(c2, c)).toList();
                        CardFilter big = (c3, c) -> nebula.test(c3, c) && c.data.monster().level() >= 7;
                        List<CardInstance> calls = me(c2).freeMonsterZone() >= 0 ? summonable(c2, me(c2).deck(), big) : List.of();
                        // le choix d'abord : aucune question après une modification du Duel
                        List<CardInstance> pick = calls.isEmpty() ? List.of()
                                : c2.select("ygocraft.select.special_summon", calls, 0, 1);
                        BattlePosition pos = pick.isEmpty() ? null : c2.choosePosition(pick.getFirst());
                        mine.forEach(c -> c2.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE));
                        if (!mine.isEmpty()) c2.draw(c2.controller(), mine.size());
                        if (pos != null && pick.getFirst().zone() == ZoneType.DECK) {
                            c2.specialSummon(pick.getFirst(), c2.controller(), pos);
                            c2.shuffleDeck(c2.controller());
                        }
                    }));
                }));

        // Divine Punishment
        add(r, 81066751L, on("activate", CARD_ACTIVATION)
                .threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && (link.source().data.isMonster() || link.effect().type() == CARD_ACTIVATION)
                            && ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.isFaceUp()
                            && Filters.hasName(c, "The Sanctuary in the Sky") && !ctx.effectsNegated(c));
                })
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));
    }

    // ------------------------------------------------------------------ Autres monstres

    private static void monsters(CardScriptRegistry r) {
        // Naturia Eggplant
        CardFilter naturia = (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && Filters.isArchetype(c, "Naturia")
                && !Filters.hasName(c, "Naturia Eggplant");
        add(r, 37349495L, on("recycle", TRIGGER).optional().canMissTiming().allowedInDamageStep()
                .when((ctx, e) -> fieldToGrave(ctx, e))
                .target(Targeting.exactly(1, naturia))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Reborn Tengu
        CardFilter tengu = (ctx, c) -> Filters.hasName(c, "Reborn Tengu");
        add(r, 10028593L, on("reborn", TRIGGER).specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                        && m.to() != ZoneType.MONSTER_ZONE && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                .resolve(ctx -> summonFromDeck(ctx, tengu)));

        // Dark Highlander — « 1 Fiend Tuner + … » : matériels lus dans les données
        CardFilter equipped = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                && !equipsOn(ctx, c).isEmpty();
        add(r, 75326861L,
                rule("seal", RestrictionKind.NO_SYNCHRO_SUMMONS, (ctx, c) -> true),
                on("strip", IGNITION).oncePerTurn().destroysTargets().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, equipped))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int gone = 0;
                            for (CardInstance c : equipsOn(ctx, t)) if (ctx.destroy(c)) gone++;
                            if (gone > 0) ctx.inflictDamage(ctx.opponent(), 400 * gone);
                        }));

        // Buster Blaster — Union sur n'importe quel monstre à soi
        CardFilter host = (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                && c.controller() == ctx.controller();
        List<EffectDefinition> blaster = new ArrayList<>(MfcScripts.union(host, -500, -500, false, true));
        blaster.add(on("wipe", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> victimType(ctx, e) != null)
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.recentEvents().stream()
                        .map(e -> victimType(ctx, e)).filter(java.util.Objects::nonNull).findFirst().map(Enum::ordinal).orElse(-1))))
                .resolve(ctx -> {
                    if (ctx.costValue() < 0) return;
                    MonsterRace race = MonsterRace.values()[ctx.costValue()];
                    ctx.destroyAll(ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && ctx.race(c) == race).toList());
                }).build());
        r.register(new SimpleScript(63676256L, blaster));
    }

    /** Le Type du monstre adverse que le porteur vient de détruire au combat, sinon null. */
    private static MonsterRace victimType(EffectContext ctx, DuelEvent e) {
        CardInstance h = ctx.unionHolder(ctx.source());
        if (h == null || !(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return null;
        return ctx.destroyedByBattleThisTurn(h).stream().filter(v -> v.uid == d.uid() && v != h && v.owner == ctx.opponent())
                .findFirst().map(ctx::raceWhenItLeftTheField).orElse(null);
    }

    private static List<CardInstance> equipsOn(EffectContext ctx, CardInstance m) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != m && ctx.equippedMonster(c) == m).toList();
    }
}
