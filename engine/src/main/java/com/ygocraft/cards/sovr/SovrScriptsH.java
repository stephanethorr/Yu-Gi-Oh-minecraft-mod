package com.ygocraft.cards.sovr;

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
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.*;

/** Stardust Overdrive, lot H (avec Tragoedia, Gemini Soldier et Regretful Rebirth). */
final class SovrScriptsH {
    private SovrScriptsH() {}

    static final CardData SPIDER_TOKEN = CardData.monster(56051649L, "Spider Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.INSECT, 1, 100, 100), "");
    static final CardData SOUL_TOKEN = CardData.monster(82324106L, "Soul Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.DARK, MonsterRace.FIEND, 1, 0, 0), "");

    private static final String PROTECTOR = "northwemko", PROTECTING = "northwemko_on", SEALED = "sealed_wickedness";

    private static void cardH(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder effectH(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder ruleH(String key, RestrictionKind kind, EffectParts.CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean ownMonster(EffectContext ctx, CardInstance c) { return monsterUp(c) && c.controller() == ctx.controller(); }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) { return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid; }

    private static boolean afterCalculation(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION;
    }

    private static int freeZones(EffectContext ctx) { return 5 - me(ctx).monsters().size(); }

    static void register(CardScriptRegistry r) {
        lotMonsters(r);
        lotTraps(r);
    }

    private static void lotMonsters(CardScriptRegistry r) {
        // Tragoedia
        EffectParts.CardFilter stolen = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() && c.isFaceUp();
        cardH(r, 98777036L,
                effectH("rise", TRIGGER).optional().fromHand().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller()
                                && ctx.source().zone() == ZoneType.HAND && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND)
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                effectH("grow", CONTINUOUS).scalingAura(Filters.self(), ctx -> 600 * me(ctx).hand().size(), ctx -> 600 * me(ctx).hand().size()),
                effectH("take", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_grave",
                                ctx -> me(ctx).hand().stream().filter(h -> h.data.isMonster() && foe(ctx).monsters().stream()
                                        .anyMatch(m -> m.isFaceUp() && ctx.level(m) == ctx.level(h))).toList(), 1,
                                (ctx, chosen) -> {
                                    ctx.setCostValue(ctx.level(chosen.getFirst()));
                                    chosen.forEach(ctx::sendToGraveyard);
                                })))
                        .target(Targeting.exactly(1, (ctx, c) -> stolen.test(ctx, c) && (ctx.costValue() > 0 ? ctx.level(c) == ctx.costValue()
                                : me(ctx).hand().stream().anyMatch(h -> h.data.isMonster() && ctx.level(h) == ctx.level(c)))).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.giveControl(t, ctx.controller());
                        }),
                effectH("level", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.level(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterUp(ctx.source())) ctx.setLevelThisTurn(ctx.source(), ctx.level(t));
                        }));

        // Gemini Soldier (le moteur ignore ces effets tant que le Gemini n'est pas réveillé)
        EffectParts.CardFilter gemini = (ctx, c) -> c.data.isMonster() && c.isGemini() && ctx.levelAtMost(c, 4)
                && !Filters.hasName(c, "Gemini Soldier") && ctx.canBeSpecialSummoned(c);
        cardH(r, 68366996L,
                ruleH("endure", RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self()),
                // shortcut: détruit au combat (2e fois du tour), il est déjà au Cimetière et redevient Normal : pas d'effet
                effectH("call", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> afterCalculation(e) && monsterUp(ctx.source()) && ctx.foughtInLastBattle(ctx.source())
                                && freeZones(ctx) > 0 && me(ctx).deck().stream().anyMatch(c -> gemini.test(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(c -> gemini.test(ctx, c)).toList();
                            if (found.isEmpty() || freeZones(ctx) <= 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Crusader of Endymion
        cardH(r, 73853830L, effectH("charge", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .target(Targeting.exactly(1, MfcScripts::canTakeSpellCounter))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !MfcScripts.canTakeSpellCounter(ctx, t)) return;
                    MfcScripts.placeSpellCounter(ctx, t);
                    if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 600, 0, EffectContext.Until.END_OF_TURN);
                }));

        // Divine Grace - Northwemko
        cardH(r, 61757117L,
                effectH("grace", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.RITUAL)
                        .target(new Targeting(1, 5, (ctx, c) -> up(c) && c != ctx.source())
                                .withSetRule((ctx, set) -> set.size() <= ctx.ritualTributeCount(ctx.source())))
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source())) return;
                            for (CardInstance t : ctx.targets())
                                if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.setCardCounter(t, PROTECTOR, ctx.source().uid + 1);
                            ctx.setCardCounter(ctx.source(), PROTECTING, 1);
                        }),
                ruleH("protected", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> c == ctx.source()
                        && ctx.cardCounter(c, PROTECTING) == 1 && ctx.state().allCards().stream()
                        .anyMatch(o -> up(o) && ctx.cardCounter(o, PROTECTOR) == c.uid + 1)));

        // Clear Vice Dragon
        cardH(r, 97811903L,
                ruleH("clear_immune", RestrictionKind.IGNORES_CLEAR_WORLD, Filters.self()),
                // shortcut: « devient » = 2 × ATK de la cible moins l'ATK courante ; les auras qui le touchent s'ajoutent encore
                effectH("mirror", CONTINUOUS).scalingAura(Filters.self(), ctx -> {
                    if (ctx.state().damageTiming() != DamageStepTiming.CALCULATION || ctx.attacker() != ctx.source()
                            || ctx.attackTarget() == null || ctx.attackTarget().controller() == ctx.controller()) return 0;
                    return 2 * ctx.effectiveAtk(ctx.attackTarget()) - ctx.source().currentAtk();
                }, ctx -> 0),
                ruleH("discard_instead", RestrictionKind.DISCARD_INSTEAD_OF_OPPONENT_EFFECT, Filters.self()));

        // Oshaleon
        EffectParts.CardFilter reptile = (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.REPTILE && c.data.monster().atk() <= 500;
        cardH(r, 71519605L,
                ruleH("lure", RestrictionKind.MUST_BE_ATTACKED, (ctx, c) -> monsterUp(ctx.source()) && ctx.source().position().isAttack()
                        && ownMonster(ctx, c) && Filters.hasName(c, "Oshaleon")),
                effectH("fetch", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).deck().stream().anyMatch(c -> reptile.test(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(c -> reptile.test(ctx, c)).toList();
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Djinn Presider of Rituals
        cardH(r, 34358408L,
                ruleH("ritual", RestrictionKind.RITUAL_FROM_GRAVEYARD, Filters.self()),
                effectH("ritual_used", CONTINUOUS).resolve(ctx -> {
                    CardInstance ritual = ctx.target(0);
                    int uid = ritual.uid, life = ritual.incarnation();
                    Set<Integer> counted = new java.util.HashSet<>();
                    ctx.watchEvents(Integer.MAX_VALUE, (c2, e) -> {
                        CardInstance m = c2.state().card(uid);
                        if (m == null || m.incarnation() != life) return m == null || m.zone() != ZoneType.MONSTER_ZONE;
                        if (e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() != uid
                                && c2.destroyedByBattleThisTurn(m).stream().anyMatch(v -> v.uid == d.uid())) c2.draw(m.controller(), 1);
                        return false;
                    });
                }));

        // Level Eater
        cardH(r, 57421866L,
                effectH("grave_eat", IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && freeZones(ctx) > 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> ownMonster(ctx, c) && ctx.level(c) >= 5))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || ctx.levelAtMost(t, 1) || ctx.source().zone() != ZoneType.GRAVEYARD) return;
                            BattlePosition pos = ctx.choosePosition(ctx.source());
                            ctx.lowerLevelOnField(t, 1);
                            ctx.specialSummon(ctx.source(), ctx.controller(), pos);
                        }),
                ruleH("no_tribute", RestrictionKind.CANNOT_BE_TRIBUTED_BY_EFFECTS, Filters.self()));
    }

    private static void lotTraps(CardScriptRegistry r) {
        // Seal of Wickedness
        cardH(r, 17874674L,
                effectH("activate", CARD_ACTIVATION),
                effectH("seal", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && up(ctx.source())
                                && ctx.state().turnPlayer() == ctx.opponent())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!up(ctx.source()) || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, c) -> c.uid == uid && c.incarnation() == life);
                        }),
                effectH("upkeep", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && up(ctx.source())
                                && ctx.state().turnPlayer() == ctx.controller())
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            boolean pays = me(ctx).lifePoints() >= 500 && ctx.chooseOption(ctx.controller(), "ygocraft.select.upkeep",
                                    List.of("ygocraft.option.pay_500", "ygocraft.option.destroy_card")) == 0;
                            if (pays) ctx.payLifePoints(500); else ctx.destroy(ctx.source());
                        }));

        // Enlightenment
        cardH(r, 57274196L, effectH("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.controller() && !ctx.hasSummonedThisTurn(ctx.controller()) && !winners(ctx).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SUMMON, (x, c) -> false)))
                .resolve(ctx -> winners(ctx).forEach(ctx::allowAttackAgain)));

        // Gemini Booster
        EffectParts.CardFilter faceUpGemini = (ctx, c) -> monsterUp(c) && c.isGemini();
        cardH(r, 18096222L,
                effectH("activate", CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                        .target(Targeting.exactly(1, (ctx, c) -> faceUpGemini.test(ctx, c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 700, 0);
                        }),
                effectH("release", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.leftTheFieldEquipped(ctx.source()))
                        .target(Targeting.exactly(1, faceUpGemini))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.unlockGemini(t);
                        }));

        // Spider Egg
        cardH(r, 56051648L, effectH("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent() && ctx.attackTarget() == null
                        && ctx.state().damageTiming() == null && freeZones(ctx) >= 3
                        && me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.INSECT).count() >= 3)
                .resolve(ctx -> {
                    if (!ctx.negateAttack()) return;
                    if (freeZones(ctx) >= 3)
                        for (int i = 0; i < 3; i++) ctx.specialSummonToken(SPIDER_TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }));

        // Wolf in Sheep's Clothing
        cardH(r, 83546647L, effectH("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.BattleDamage b
                        && b.player() == ctx.controller() && b.victimUid() < 0) && freeZones(ctx) >= 2 && !pairs(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = pairs(ctx);
                    if (found.isEmpty() || freeZones(ctx) < 2) return;
                    CardInstance h = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    CardInstance twin = me(ctx).deck().stream().filter(d -> d.data.name().equals(h.data.name())).findFirst().orElseThrow();
                    BattlePosition pos = ctx.choosePosition(h);
                    ctx.reveal(h);
                    ctx.specialSummon(h, ctx.controller(), pos);
                    ctx.specialSummon(twin, ctx.controller(), pos);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Regretful Rebirth
        cardH(r, 79544790L, effectH("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                .condition(ctx -> freeZones(ctx) > 0 && !fallen(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> fallen(ctx).contains(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.GRAVEYARD
                            || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                    int turn = ctx.state().turnNumber();
                    ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnPlayer() == ctx.controller() ? turn : turn + 1);
                }));

        // Slip Summon
        EffectParts.CardFilter small = (ctx, c) -> c.data.isMonster() && ctx.levelAtMost(c, 4)
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
        cardH(r, 94484482L, effectH("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent())
                        && freeZones(ctx) > 0 && me(ctx).hand().stream().anyMatch(c -> small.test(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).hand().stream().filter(c -> small.test(ctx, c)).toList();
                    if (found.isEmpty() || freeZones(ctx) <= 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                    int uid = c.uid, life = c.incarnation();
                    ctx.atEndPhase(c2 -> {
                        CardInstance m = c2.state().card(uid);
                        if (m != null && m.incarnation() == life && m.zone() == ZoneType.MONSTER_ZONE) c2.returnToHand(m);
                    });
                }));

        // Appointer of the Red Lotus
        cardH(r, 43262273L, effectH("activate", CARD_ACTIVATION)
                .condition(ctx -> !foe(ctx).hand().isEmpty())
                .cost(Cost.of(ctx -> me(ctx).lifePoints() >= 2000, ctx -> {
                    ctx.payLifePoints(2000);
                    me(ctx).hand().stream().filter(c -> c != ctx.source()).toList().forEach(ctx::reveal);
                }))
                .resolve(ctx -> {
                    if (foe(ctx).hand().isEmpty()) return;
                    CardInstance c = ctx.selectRevealed("ygocraft.select.banish_from_hand", List.copyOf(foe(ctx).hand()), 1, 1).getFirst();
                    ctx.banish(c);
                    if (c.zone() != ZoneType.BANISHED) return;
                    int uid = c.uid, life = c.incarnation(), turn = ctx.state().turnNumber();
                    boolean opponentTurn = ctx.state().turnPlayer() == ctx.opponent();
                    int back = !opponentTurn ? turn + 1 : ctx.state().phase() == Phase.END ? turn + 2 : turn;
                    ctx.atEndPhaseOfTurn(back, c2 -> {
                        CardInstance gone = c2.state().card(uid);
                        if (gone != null && gone.incarnation() == life && gone.zone() == ZoneType.BANISHED) c2.returnToHand(gone);
                    });
                }));

        // Ritual Buster
        cardH(r, 54094821L, effectH("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.RITUAL))
                .resolve(ctx -> {
                    int turn = ctx.state().turnNumber(), me = ctx.controller();
                    int last = ctx.state().turnPlayer() == me ? turn + 2 : turn + 1;
                    EffectParts.CardFilter locked = (x, c) -> c.controller() != me && (c.data.isSpell() || c.data.isTrap())
                            && !(x.state().turnNumber() == last && x.state().phase() != Phase.DRAW);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_ACTIVATED, locked, last);
                }));

        // Limit Impulse
        cardH(r, 82324105L, effectH("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> freeZones(ctx) >= 2)
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_grave",
                        ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).toList(), 2,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> {
                    if (freeZones(ctx) < 2) return;
                    int choice = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.attack", "ygocraft.option.defense"));
                    List<CardInstance> before = List.copyOf(me(ctx).monsters());
                    for (int i = 0; i < 2; i++) ctx.specialSummonToken(SOUL_TOKEN, ctx.controller(),
                            choice == 0 ? BattlePosition.FACE_UP_ATTACK : BattlePosition.FACE_UP_DEFENSE);
                    me(ctx).monsters().stream().filter(c -> !before.contains(c)).forEach(ctx::forbidTributeExceptSummon);
                }));

        // Gemini Counter
        cardH(r, 81601517L, effectH("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                        && ctx.respondingTo().effect().type() == CARD_ACTIVATION && ctx.isSpellCard(ctx.respondingTo().source()))
                .cost(Cost.choose("ygocraft.select.set_face_down",
                        ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && c.isGemini()).toList(), 1,
                        (ctx, chosen) -> ctx.changePosition(chosen.getFirst(), BattlePosition.FACE_DOWN_DEFENSE)))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));
    }

    /** Vos Magiciens face recto qui viennent d'attaquer et de détruire un monstre au combat. */
    private static List<CardInstance> winners(EffectContext ctx) {
        List<Integer> justDied = ctx.recentEvents().stream()
                .map(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() ? d.uid() : -1).toList();
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.SPELLCASTER && c.attacksThisTurn() > 0
                && ctx.destroyedByBattleThisTurn(c).stream().anyMatch(v -> justDied.contains(v.uid))).toList();
    }

    /** Monstres de Niveau 1 de la main qui ont un jumeau dans le Deck. */
    private static List<CardInstance> pairs(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.level(c) == 1 && ctx.canBeSpecialSummoned(c)
                && me(ctx).deck().stream().anyMatch(d -> d.data.name().equals(c.data.name()))).toList();
    }

    /** Vos monstres détruits au combat à l'instant et envoyés à votre Cimetière. */
    private static List<CardInstance> fallen(EffectContext ctx) {
        return ctx.recentEvents().stream()
                .map(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() ? ctx.state().card(d.uid()) : null)
                .filter(c -> c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }
}
