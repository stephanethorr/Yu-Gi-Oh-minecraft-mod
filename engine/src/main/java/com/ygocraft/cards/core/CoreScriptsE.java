package com.ygocraft.cards.core;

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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Clash of Rebellions, lot E. */
public final class CoreScriptsE {
    private CoreScriptsE() {}

    private static final String IGKNIGHT = "Igknight";

    static void register(CardScriptRegistry r) {
        magicians(r);
        dracoslayers(r);
        igknights(r);
        trapeze(r);
    }

    private static void magicians(CardScriptRegistry r) {
        // Xiangke Magician
        card(r, 71692913L,
                on("pend_xiang_rank", IGNITION).oncePerTurn()
                        .condition(ctx -> inPendulum(ctx, ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && up(c) && isXyz(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (inPendulum(ctx, ctx.source()) && ctx.isStillValidTarget(t) && up(t)) ctx.useRankAsXyzLevelThisTurn(t);
                        }),
                on("xiang_negate", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && ctx.hasAttribute(c, Attribute.LIGHT) && !c.data.isNormalMonster()
                                && !ctx.effectsNegated(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }));

        // Xiangsheng Magician
        CardFilter highLevel = (ctx, c) -> mine(ctx, c) && up(c) && ctx.level(c) >= 5;
        card(r, 17086528L,
                on("pend_sheng_rank", IGNITION).oncePerTurn()
                        .condition(ctx -> inPendulum(ctx, ctx.source()))
                        .target(Targeting.oneEach((ctx, c) -> mine(ctx, c) && up(c) && isXyz(c), highLevel))
                        .resolve(ctx -> {
                            CardInstance xyz = ctx.target(0), big = ctx.target(1);
                            if (inPendulum(ctx, ctx.source()) && ctx.isStillValidTarget(xyz) && up(xyz) && ctx.isStillValidTarget(big)
                                    && up(big) && ctx.level(big) >= 5) ctx.setRankThisTurn(xyz, ctx.level(big));
                        }),
                on("pend_scale4", CONTINUOUS).condition(ctx -> onField(ctx, ctx.controller()) > onField(ctx, ctx.opponent())),
                on("harmless", CONTINUOUS).restriction(RestrictionKind.OPPONENT_TAKES_NO_DAMAGE_FROM, Filters.self()),
                on("sheng_atk", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && mine(ctx, c) && up(c)
                                && ctx.effectiveAtk(c) != ctx.effectiveAtk(ctx.source())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), me = ctx.source();
                            if (ctx.isStillValidTarget(t) && up(t) && up(me))
                                ctx.setFinalAtkUntilTurn(me, ctx.effectiveAtk(t), ctx.state().turnNumber());
                        }));
    }

    private static void dracoslayers(CardScriptRegistry r) {
        // Luster Pendulum, the Dracoslayer (la condition de Matériel est lue par MaterialRules)
        card(r, 92746535L,
                on("pend_luster_fetch", IGNITION).oncePerTurn().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> inPendulum(ctx, ctx.source()) && otherScale(ctx) != null
                                && !named(ctx, Filters.nameOf(otherScale(ctx))).isEmpty())
                        .resolve(ctx -> {
                            CardInstance other = otherScale(ctx);
                            if (other == null) return;
                            String name = Filters.nameOf(other);
                            if (!ctx.destroy(other)) return;
                            add(ctx, named(ctx, name), "ygocraft.select.search_deck");
                        }));

        // Ignister Prominence, the Blasting Dracoslayer
        CardFilter pendulumThing = (ctx, c) -> (up(c) && c.data.isMonster() && c.data.monster().isPendulum() || inPendulum(ctx, c))
                && fieldCards(ctx).stream().anyMatch(o -> o != c);
        card(r, 18239909L,
                on("ignister_burst", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, pendulumThing))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.destroy(t)) return;
                            List<CardInstance> cards = fieldCards(ctx);
                            if (cards.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.field_to_deck", cards, 1, 1).getFirst();
                            ctx.shuffleIntoDeckOf(c, c.owner);
                        }),
                on("ignister_call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx) && !dracoslayers(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = dracoslayers(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (ctx.specialSummon(m, ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                                ctx.forbidSynchroMaterial(ctx.state().card(m.uid));
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static List<CardInstance> dracoslayers(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Dracoslayer")
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static void igknights(CardScriptRegistry r) {
        // Les 6 Igknights Pendule : même effet Pendule
        igknightScale(r, 24131534L);   // Squire
        igknightScale(r, 61639289L);   // Crusader
        igknightScale(r, 97024987L);   // Templar
        igknightScale(r, 24019092L);   // Paladin
        igknightScale(r, 50407691L);   // Margrave
        igknightScale(r, 96802306L);   // Gallant

        igknightBoss(r, 23296404L, c -> c.data.isSpell() || c.data.isTrap());   // Lancer : Magie/Piège adverse
        igknightBoss(r, 59785059L, c -> c.zone() == ZoneType.MONSTER_ZONE);        // Champion : monstre adverse

        // Ignition Phoenix
        CardFilter faceUpIgknight = (ctx, c) -> up(c) && igknight(c);
        card(r, 79555535L,
                on("activate", CARD_ACTIVATION),
                on("aura", CONTINUOUS).scalingAura(faceUpIgknight, ctx -> 300, ctx -> 300),
                on("phoenix_search", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && !igknightsInDeck(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && c.zone().isOnField() && c.isFaceUp() && igknight(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE || !ctx.isStillValidTarget(t) || !ctx.destroy(t)) return;
                            add(ctx, igknightsInDeck(ctx), "ygocraft.select.search_deck");
                        }));

        // Igknight Burst
        card(r, 65872270L,
                on("activate", CARD_ACTIVATION),
                on("burst_strike", QUICK).oncePerTurn().destroysSpellTraps(ctx -> true)
                        .threatensMonsters((ctx, below) -> otherIgknights(ctx).stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE))
                        .condition(ctx -> spellUp(ctx.source()) && ctx.state().turnPlayer() == ctx.controller()
                                && (ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2)
                                && !otherIgknights(ctx).isEmpty() && !opponentCards(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!spellUp(ctx.source())) return;
                            int max = Math.min(3, Math.min(opponentCards(ctx).size(), otherIgknights(ctx).size()));
                            if (max == 0) return;
                            List<CardInstance> chosen = ctx.select("ygocraft.select.destroy_cards", otherIgknights(ctx), 1, max);
                            List<int[]> lives = chosen.stream().map(c -> new int[]{c.uid, c.incarnation()}).toList();
                            ctx.destroyAll(chosen);
                            long gone = lives.stream().filter(l -> {
                                CardInstance c = ctx.state().card(l[0]);
                                return c == null || c.incarnation() != l[1] || !c.zone().isOnField();
                            }).count();
                            List<CardInstance> theirs = opponentCards(ctx);
                            int n = (int) Math.min(gone, theirs.size());
                            if (n > 0) ctx.select("ygocraft.select.return_hand", theirs, n, n).forEach(ctx::returnToHand);
                        }),
                on("burst_recover", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !extraIgknights(ctx).isEmpty())
                        .resolve(ctx -> add(ctx, extraIgknights(ctx), "ygocraft.select.add_to_hand")));
    }

    /** « You can destroy both cards in your Pendulum Zones, and if you do, add 1 FIRE Warrior… » */
    /** Aussi Igknight Cavalier (DOCS). */
    public static void igknightScale(CardScriptRegistry r, long id) {
        card(r, id, on("pend_igknight", IGNITION).destroysSpellTraps(ctx -> true)
                .condition(ctx -> {
                    CardInstance other = otherScale(ctx);
                    return inPendulum(ctx, ctx.source()) && other != null && igknight(other) && !fireWarriors(ctx).isEmpty();
                })
                .resolve(ctx -> {
                    if (!inPendulum(ctx, ctx.source())) return;
                    List<CardInstance> both = List.copyOf(ctx.state().player(ctx.controller()).pendulumScales());
                    if (both.size() < 2) return;
                    ctx.destroyAll(both);
                    if (both.stream().anyMatch(c -> inPendulum(ctx, c))) return;
                    add(ctx, fireWarriors(ctx), "ygocraft.select.search_deck_or_graveyard");
                }));
    }

    /** Lancer / Champion : de la main en détruisant 3 « Igknight » ; sur le Terrain, renvoie un Igknight pour enterrer une carte adverse. */
    private static void igknightBoss(CardScriptRegistry r, long id, Predicate<CardInstance> victim) {
        Predicate<CardInstance> mine = c -> c.zone().isOnField() && c.isFaceUp() && igknight(c);
        card(r, id,
                on("hand_igknight", IGNITION).fromHand().specialSummons().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> ctx.canBeSpecialSummoned(ctx.source()) && (room(ctx) || fieldCards(ctx).stream().anyMatch(c -> mine(ctx, c) && c.zone() == ZoneType.MONSTER_ZONE && mine.test(c))))
                        .target(new Targeting(3, 3, (ctx, c) -> mine(ctx, c) && mine.test(c),
                                (ctx, set) -> room(ctx) || set.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE)))
                        .resolve(ctx -> {
                            List<CardInstance> targets = ctx.targets().stream()
                                    .filter(t -> ctx.isStillValidTarget(t) && mine.test(t)).toList();
                            if (targets.isEmpty()) return;
                            List<int[]> lives = targets.stream().map(c -> new int[]{c.uid, c.incarnation()}).toList();
                            ctx.destroyAll(targets);
                            boolean destroyed = lives.stream().anyMatch(l -> {
                                CardInstance c = ctx.state().card(l[0]);
                                return c == null || c.incarnation() != l[1] || !c.zone().isOnField();
                            });
                            if (destroyed && ctx.source().zone() == ZoneType.HAND && room(ctx))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                on("bottom_igknight", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && opponentCards(ctx).stream().anyMatch(victim))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && mine(ctx, c) && up(c) && igknight(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.returnToHand(t);
                            if (t.zone() != ZoneType.HAND) return;
                            List<CardInstance> theirs = opponentCards(ctx).stream().filter(victim).toList();
                            if (theirs.isEmpty()) return;
                            ctx.sendToDeckBottom(ctx.select("ygocraft.select.opponent_to_deck_bottom", theirs, 1, 1).getFirst());
                        }));
    }

    private static void trapeze(CardScriptRegistry r) {
        // Performage Trapeze Magician
        card(r, 17016362L,
                on("aerial_shield", CONTINUOUS).restriction(RestrictionKind.CONTROLLER_TAKES_NO_DAMAGE_UP_TO_ATK, Filters.self()),
                on("trapeze_again", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1 && ctx.state().turnNumber() > 1)
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c != ctx.source() && c.position().isAttack()
                                && c.controller() == ctx.state().turnPlayer() && !ctx.hasExtraAttack(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.allowAttacks(t, 2);
                            int uid = t.uid, life = t.incarnation();
                            ctx.atEndOfBattlePhase(c2 -> {
                                CardInstance c = c2.state().card(uid);
                                if (c != null && c.incarnation() == life && c.zone() == ZoneType.MONSTER_ZONE) c2.destroy(c);
                            });
                        }),
                on("trapeze_revive", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && (d.byBattle() || ctx.destroyedBy(ctx.source()) == ctx.opponent()
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && !performages(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = performages(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static List<CardInstance> performages(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Performage") && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean spellUp(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.controller() == ctx.controller(); }

    private static boolean isXyz(CardInstance c) { return c.data.isMonster() && c.data.monster().isXyz(); }

    private static boolean igknight(CardInstance c) { return Filters.isArchetype(c, IGKNIGHT); }

    private static boolean inPendulum(EffectContext ctx, CardInstance c) {
        return ctx.state().player(c.controller()).pendulumScales().contains(c);
    }

    private static CardInstance otherScale(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).pendulumScales().stream().filter(c -> c != ctx.source()).findFirst().orElse(null);
    }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static List<CardInstance> fieldCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
    }

    private static long onField(EffectContext ctx, int player) {
        return fieldCards(ctx).stream().filter(c -> c.controller() == player).count();
    }

    private static List<CardInstance> opponentCards(EffectContext ctx) {
        return fieldCards(ctx).stream().filter(c -> c.controller() == ctx.opponent()).toList();
    }

    private static List<CardInstance> otherIgknights(EffectContext ctx) {
        return fieldCards(ctx).stream().filter(c -> c != ctx.source() && mine(ctx, c) && c.isFaceUp() && igknight(c)).toList();
    }

    private static List<CardInstance> named(EffectContext ctx, String name) {
        return deck(ctx).stream().filter(c -> Filters.hasName(c, name) && ctx.addable(c)).toList();
    }

    private static List<CardInstance> igknightsInDeck(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> igknight(c) && ctx.addable(c)).toList();
    }

    private static List<CardInstance> extraIgknights(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.isFaceUp() && c.data.isMonster() && c.data.monster().isPendulum() && igknight(c) && ctx.addable(c)).toList();
    }

    private static List<CardInstance> fireWarriors(EffectContext ctx) {
        return java.util.stream.Stream.concat(deck(ctx).stream(), ctx.state().player(ctx.controller()).graveyard().stream())
                .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE) && c.data.monster().race() == MonsterRace.WARRIOR
                        && ctx.addable(c)).toList();
    }

    /** Ajoute 1 carte à la main, la montre, et mélange le Deck si elle en vient. */
    private static void add(EffectContext ctx, List<CardInstance> found, String question) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select(question, found, 1, 1).getFirst();
        boolean fromDeck = c.zone() == ZoneType.DECK;
        ctx.returnToHand(c);
        ctx.reveal(c);
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }
}
