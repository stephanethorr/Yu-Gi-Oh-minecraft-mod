package com.ygocraft.cards.stbl;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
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
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static com.ygocraft.engine.effect.EffectType.*;

/** Starstrike Blast (et STOR / YMP1), lot A : les « Karakuri » et des cartes diverses. */
final class StblScriptsA {
    private StblScriptsA() {}

    private static final String KARAKURI = "Karakuri", SYMPHONIC = "Symphonic Warrior", ANATOMY = "shown_karakuri";
    private static final Attribute[] ATTRIBUTES = {Attribute.LIGHT, Attribute.DARK, Attribute.EARTH, Attribute.WATER, Attribute.FIRE, Attribute.WIND};

    static void register(CardScriptRegistry r) {
        karakuri(r);
        karakuriSpells(r);
        others(r);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static boolean monsterUp(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean karakuri(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, KARAKURI); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return monsterUp(c) && c.controller() == ctx.controller(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean summoned(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && Arrays.asList(types).contains(s.type());
    }

    private static boolean destroyedSelfByBattle(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static boolean standbyOrEnd(EffectContext ctx, DuelEvent e, Phase phase) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == phase && p.timing() == null && ctx.state().turnPlayer() == ctx.controller();
    }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> filter) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(filter).toList();
    }

    private static void summonFromDeck(EffectContext ctx, java.util.function.Predicate<CardInstance> filter, boolean attack) {
        List<CardInstance> found = deck(ctx, c -> filter.test(c) && ctx.canBeSpecialSummoned(c));
        if (!room(ctx) || found.isEmpty()) return;
        CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        ctx.specialSummon(pick, ctx.controller(), attack ? BattlePosition.FACE_UP_ATTACK : ctx.choosePosition(pick));
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean canSummonFromDeck(EffectContext ctx, java.util.function.Predicate<CardInstance> filter) {
        return room(ctx) && !deck(ctx, c -> filter.test(c) && ctx.canBeSpecialSummoned(c)).isEmpty();
    }

    private static void addFromDeck(EffectContext ctx, java.util.function.Predicate<CardInstance> filter, Runnable then) {
        List<CardInstance> found = deck(ctx, filter);
        if (!found.isEmpty()) {
            CardInstance pick = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
            ctx.reveal(pick);
            ctx.returnToHand(pick);
            ctx.shuffleDeck(ctx.controller());
        }
        then.run();
    }

    // ------------------------------------------------------------------ positions

    private static void toggle(EffectContext ctx, CardInstance c) {
        if (c != null && c.zone() == ZoneType.MONSTER_ZONE)
            ctx.changePosition(c, c.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
    }

    /** La position d'un « Karakuri » face recto a changé (Attaque ↔ Défense) ; {@code own} : un des vôtres. */
    private static boolean turned(EffectContext ctx, DuelEvent e, boolean own) {
        if (!(e instanceof DuelEvent.PositionChanged p) || p.from() == null || p.from().isAttack() == p.position().isAttack()) return false;
        CardInstance c = ctx.state().card(p.uid());
        return monsterUp(c) && karakuri(c) && (!own || c.controller() == ctx.controller());
    }

    private static boolean selected(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && monsterUp(ctx.source());
    }

    /** « This card must attack if able » + changement de position quand elle est choisie pour cible d'attaque. */
    private static void karakuriMonster(CardScriptRegistry r, long id, boolean attackPositionOnly, EffectDefinition.Builder... more) {
        List<EffectDefinition> all = new java.util.ArrayList<>();
        all.add(rule("must_attack", RestrictionKind.MUST_ATTACK, Filters.self()).build());
        all.add(on("selected", TRIGGER)
                .when((ctx, e) -> selected(ctx, e) && (!attackPositionOnly || ctx.source().position().isAttack()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (monsterUp(self) && (!attackPositionOnly || self.position().isAttack())) toggle(ctx, self);
                }).build());
        for (EffectDefinition.Builder b : more) all.add(b.build());
        r.register(new SimpleScript(id, all));
    }

    private static void karakuri(CardScriptRegistry r) {
        // Karakuri Soldier mdl 236 "Nisamu"
        karakuriMonster(r, 3846170L, true,
                on("nisamu_call", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when(StblScriptsA::destroyedSelfByBattle)
                        .condition(ctx -> canSummonFromDeck(ctx, c -> karakuri(c) && ctx.levelAtMost(c, 4)))
                        .resolve(ctx -> summonFromDeck(ctx, c -> karakuri(c) && ctx.levelAtMost(c, 4), true)));

        // Karakuri Merchant mdl 177 "Inashichi"
        karakuriMonster(r, 30230789L, true,
                on("inashichi_search", TRIGGER)
                        .when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                        .resolve(ctx -> addFromDeck(ctx, c -> Filters.isArchetype(c, KARAKURI), () -> { })));

        // Karakuri Strategist mdl 248 "Nishipachi"
        karakuriMonster(r, 66625883L, true,
                on("nishipachi_turn", TRIGGER)
                        .when((ctx, e) -> summoned(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE, SummonType.SPECIAL, SummonType.SYNCHRO))
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) toggle(ctx, ctx.target(0)); }));

        // Karakuri Ninja mdl 339 "Sazank"
        karakuriMonster(r, 93724592L, true,
                on("sazank_flip", FLIP)
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToGraveyard(ctx.target(0)); }),
                on("sazank_seen", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() == BattlePosition.FACE_DOWN_DEFENSE)
                        ctx.setCardCounter(ctx.source(), "flipped", ctx.state().turnNumber());
                }),
                rule("sazank_direct", RestrictionKind.CAN_ATTACK_DIRECTLY,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, "flipped") == ctx.state().turnNumber()));

        // Karakuri Bushi mdl 6318 "Muzanichiha"
        karakuriMonster(r, 39118197L, true,
                on("muzanichiha_rage", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> monsterUp(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE
                                && m.uid() != ctx.source().uid && ctx.state().card(m.uid()) != null && karakuri(ctx.state().card(m.uid()))
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.state().card(m.uid()))
                                && ctx.triggerEvents().stream().anyMatch(x -> x instanceof DuelEvent.CardDestroyed d && d.uid() == m.uid()))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.modifyStats(ctx.source(), 400, 0); }));

        // Karakuri Shogun mdl 00 "Burei"
        karakuriShogun(r, 23874409L,
                on("burei_turn", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) toggle(ctx, ctx.target(0)); }));

        // Karakuri Steel Shogun mdl 00X "Bureido"
        karakuriShogun(r, 66976526L,
                on("bureido_draw", TRIGGER).oncePerTurn().drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> monsterUp(ctx.source()) && turned(ctx, e, true))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Karakuri Barrel mdl 96 "Shinkuro"
        karakuriMonster(r, 92300891L, true,
                rule("shinkuro_tough", RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self()));

        // Karakuri Spider — la proie est notée à la déclaration : l'Araignée peut mourir dans le combat.
        add(r, 45688586L,
                on("spider_mark", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "prey", a.attackerUid() == ctx.source().uid ? Math.max(0, a.targetUid()) : 0);
                }),
                on("spider_bite", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && monsterUp(ctx.source()) || destroyedSelfByBattle(ctx, e)) && darkPrey(ctx) != null)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(darkPrey(ctx) == null ? -1 : darkPrey(ctx).uid)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.state().card(ctx.costValue());
                            if (t != null && t.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(t);
                        }));

        // Karakuri Watchdog mdl 313 "Saizan"
        karakuriMonster(r, 70271583L, false,
                on("saizan_howl", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller()
                                && (b.sourceUid() == ctx.source().uid || b.victimUid() == ctx.source().uid))
                        .resolve(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> mine(ctx, c) && karakuri(c)).toList()
                                .forEach(c -> ctx.modifyStatsUntil(c, 800, 800, EffectContext.Until.END_OF_TURN))),
                rule("saizan_guard", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.source() && c.position() == BattlePosition.FACE_UP_ATTACK));

        // Karakuri Ninja mdl 919 "Kuick"
        karakuriMonster(r, 6276588L, false,
                on("kuick_call", TRIGGER).allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && monsterUp(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent()))
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> karakuri(c) && ctx.levelAtMost(c, 4)
                                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE))))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && room(ctx))
                                ctx.specialSummon(ctx.target(0), ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Karakuri Muso mdl 818 "Haipa"
        karakuriMonster(r, 24150026L, true,
                on("haipa_rest", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a) || a.attackerUid() != ctx.source().uid) return;
                    CardInstance self = ctx.source();
                    int born = self.incarnation();
                    ctx.atEndOfBattlePhase(end -> {
                        if (monsterUp(self) && self.incarnation() == born && self.position().isAttack())
                            end.changePosition(self, BattlePosition.FACE_UP_DEFENSE);
                    });
                }));
    }

    private static void karakuriShogun(CardScriptRegistry r, long id, EffectDefinition.Builder second) {
        add(r, id,
                on("shogun_call", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> summoned(ctx, e, SummonType.SYNCHRO))
                        .condition(ctx -> canSummonFromDeck(ctx, StblScriptsA::karakuri))
                        .resolve(ctx -> summonFromDeck(ctx, StblScriptsA::karakuri, false)),
                second);
    }

    private static void karakuriSpells(CardScriptRegistry r) {
        // Karakuri Showdown Castle
        add(r, 22751868L,
                on("activate", CARD_ACTIVATION),
                on("castle_turn", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && ctx.source().zone() == ZoneType.FIELD_ZONE
                                && ctx.source().isFaceUp() && castleAttack(ctx, a))
                        .resolve(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            if (monsterUp(t) && t.controller() == ctx.opponent()) toggle(ctx, t);
                        }),
                on("castle_call", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> karakuri(c) && ctx.level(c) >= 4 && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Golden Gearbox
        add(r, 59156966L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(EffectContext::damageNotYetCalculated)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && karakuri(c)))
                .resolve(ctx -> {
                    if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                        ctx.modifyStatsUntil(ctx.target(0), 500, 1500, EffectContext.Until.END_OF_TURN);
                }));

        // Karakuri Anatomy
        add(r, 85541675L,
                on("activate", CARD_ACTIVATION),
                on("gears", CONTINUOUS).onEvent((ctx, e) -> {
                    int n = ctx.cardCounter(ctx.source(), ANATOMY);
                    if (n < 2 && turned(ctx, e, false)) ctx.setCardCounter(ctx.source(), ANATOMY, n + 1);
                }),
                on("harvest", IGNITION).drawsCards()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && ctx.cardCounter(ctx.source(), ANATOMY) > 0
                                && ctx.state().player(ctx.controller()).deck().size() >= ctx.cardCounter(ctx.source(), ANATOMY))
                        .cost(Cost.sending(Cost.of(ctx -> ctx.cardCounter(ctx.source(), ANATOMY) > 0, ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), ANATOMY));
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> ctx.draw(ctx.controller(), ctx.costValue())));

        // Karakuri Trick House
        add(r, 33184236L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysTargets()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> turned(ctx, e, true)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Karakuri Klock
        add(r, 79178930L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> ctx.attacker() != null && mine(ctx, ctx.attackTarget()) && karakuri(ctx.attackTarget())
                        && ctx.attackTarget().position().isDefense()
                        && ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(CardInstance::isFaceUp))
                .resolve(ctx -> ctx.destroyAll(ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList())));

        // Karakuri Cash Cache
        add(r, 80204957L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !deck(ctx, c -> karakuri(c) && ctx.levelAtMost(c, 4)).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && karakuri(c)))
                .resolve(ctx -> addFromDeck(ctx, c -> karakuri(c) && ctx.levelAtMost(c, 4), () -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) toggle(ctx, t);
                })));

        // Karakuri Gold Dust
        add(r, 16708652L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().phase() == Phase.BATTLE)
                .target(Targeting.exactly(2, (ctx, c) -> goldDustTarget(c)))
                .resolve(ctx -> {
                    List<CardInstance> t = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && goldDustTarget(c)).toList();
                    if (t.size() < 2) return;
                    CardInstance down = ctx.select("ygocraft.select.change_position", t, 1, 1).getFirst();
                    CardInstance other = t.get(0) == down ? t.get(1) : t.get(0);
                    ctx.changePosition(down, BattlePosition.FACE_UP_DEFENSE);
                    if (down.position().isDefense())
                        ctx.modifyStatsUntil(other, ctx.effectiveAtk(down), 0, EffectContext.Until.END_OF_TURN);
                }));
    }

    private static CardInstance darkPrey(EffectContext ctx) {
        CardInstance self = ctx.source();
        int uid = self.zone() == ZoneType.MONSTER_ZONE ? ctx.cardCounter(self, "prey") : ctx.previousCardCounter(self, "prey");
        CardInstance t = uid > 0 ? ctx.state().card(uid) : null;
        return t != null && t.zone() == ZoneType.MONSTER_ZONE && ctx.hasAttribute(t, Attribute.DARK) ? t : null;
    }

    private static boolean goldDustTarget(CardInstance c) { return monsterUp(c) && karakuri(c) && c.position().isAttack(); }

    private static boolean castleAttack(EffectContext ctx, DuelEvent.AttackDeclared a) {
        CardInstance attacker = ctx.state().card(a.attackerUid());
        CardInstance target = a.targetUid() > 0 ? ctx.state().card(a.targetUid()) : null;
        return attacker != null && mine(ctx, attacker) && karakuri(attacker) && monsterUp(target) && target.controller() == ctx.opponent();
    }

    private static List<String> attributeKeys() {
        return Arrays.stream(ATTRIBUTES).map(a -> "ygocraft.attribute." + a.name().toLowerCase(Locale.ROOT)).toList();
    }

    private static boolean symphonic(CardInstance c) { return monsterUp(c) && Filters.isArchetype(c, SYMPHONIC); }

    private static boolean dragonOnField(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp() && Filters.hasName(c, "Red Dragon Archfiend"));
    }

    private static boolean beastPair(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.BEAST).count() == 2;
    }

    private static boolean chainDogReady(EffectContext ctx) {
        return ctx.source().zone() == ZoneType.GRAVEYARD && beastPair(ctx) && room(ctx) && ctx.canBeSpecialSummoned(ctx.source());
    }

    private static int synchroUid(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return -1;
        CardInstance m = ctx.state().card(s.uid());
        return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source()) ? m.uid : -1;
    }

    private static void others(CardScriptRegistry r) {
        // Red Screen
        add(r, 18634367L,
                on("activate", CARD_ACTIVATION),
                rule("no_attack", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.controller() == ctx.opponent()),
                on("upkeep", TRIGGER)
                        .when((ctx, e) -> ctx.source().isFaceUp() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && standbyOrEnd(ctx, e, Phase.END))
                        .resolve(ctx -> {
                            if (!ctx.source().isFaceUp() || !ctx.source().zone().isOnField()) return;
                            if (ctx.state().player(ctx.controller()).lifePoints() >= 1000) ctx.payLifePoints(1000);
                            else ctx.destroy(ctx.source());
                        }),
                on("screen_call", QUICK).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && dragonOnField(ctx)
                                && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> c.data.monster().isTuner() && ctx.level(c) == 1 && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (!dragonOnField(ctx) || !self.zone().isOnField()) return;
                            BattlePosition pos = ctx.isStillValidTarget(t) && room(ctx) ? ctx.choosePosition(t) : null;   // avant toute modification
                            if (ctx.destroy(self) && pos != null) ctx.specialSummon(t, ctx.controller(), pos);
                        }));

        // Malefic Red-Eyes Black Dragon
        add(r, 55343236L,
                on("procedure", CONTINUOUS).banishingProcedure(1, (ctx, c) -> Filters.hasName(c, "Red-Eyes Black Dragon")),
                rule("from_deck", RestrictionKind.PROCEDURE_BANISHES_FROM_DECK, Filters.self()),
                rule("unique", RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD, (ctx, c) -> Filters.isArchetype(c, "Malefic")),
                rule("alone", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller()),
                rule("needs_field", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> ctx.state().allCards().stream()
                        .anyMatch(f -> f.zone() == ZoneType.FIELD_ZONE && f.isFaceUp())));

        // Symphonic Warrior Drumss
        add(r, 94331452L,
                on("tune_field", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.declaring("ygocraft.select.declare_attribute", ctx -> attributeKeys()))
                        .target(Targeting.exactly(1, (ctx, c) -> symphonic(c)))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.changeAttribute(ctx.target(0), ATTRIBUTES[ctx.costValue()], false);
                        }),
                on("grave_tune", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.declaring(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                                ctx -> ctx.banish(ctx.source()))), "ygocraft.select.declare_attribute", ctx -> attributeKeys()))
                        .target(Targeting.exactly(1, (ctx, c) -> symphonic(c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.changeAttribute(ctx.target(0), ATTRIBUTES[ctx.costValue()], false);
                        }));

        // Chain Dog — la restriction de Matériel Synchro est lue dans le texte (MaterialRules).
        add(r, 96930127L, on("grave_dog", IGNITION).specialSummons()
                .condition(StblScriptsA::chainDogReady)
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (chainDogReady(ctx) && ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.banishWhenItLeaves(self);
                }));

        // Power Giant
        add(r, 7025445L,
                on("procedure", CONTINUOUS).alsoSendingProcedure((ctx, c) -> c.zone() == ZoneType.HAND && c.data.isMonster() && ctx.levelAtMost(c, 4)),
                on("shrink", CONTINUOUS).onEvent((ctx, e) -> {
                    int levels = ctx.cardCounter(ctx.source(), "material_levels");
                    if (levels > 0 && summoned(ctx, e, SummonType.SPECIAL)) ctx.lowerLevelOnField(ctx.source(), levels);
                }),
                rule("no_burn", RestrictionKind.CONTROLLER_TAKES_NO_EFFECT_DAMAGE,
                        (ctx, c) -> ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source()));

        // Majioshaleon
        add(r, 67211766L,
                rule("hidden", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c == ctx.source()
                        && ctx.state().allCards().stream().anyMatch(s -> s.controller() == ctx.opponent()
                        && (s.zone() == ZoneType.SPELL_TRAP_ZONE || s.zone() == ZoneType.FIELD_ZONE))),
                rule("pierce", RestrictionKind.PIERCING, Filters.self()));

        // Needle Soldier
        add(r, 17841097L, rule("needle", RestrictionKind.SYNCHRO_PIERCING, Filters.self()));

        // Vice Berserker
        add(r, 43014054L, on("vice", TRIGGER).inflictsDamage(DamageThreat.BOTH).allowedInDamageStep()
                .when((ctx, e) -> synchroUid(ctx, e) >= 0)
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.recentEvents().stream()
                        .mapToInt(e -> synchroUid(ctx, e)).filter(u -> u >= 0).findFirst().orElse(-1))))
                .resolve(ctx -> {
                    CardInstance m = ctx.state().card(ctx.costValue());
                    if (m == null) return;
                    ctx.inflictDamage(m.controller(), 2000);
                    if (monsterUp(m)) ctx.modifyStatsUntil(m, 2000, 0, EffectContext.Until.END_OF_TURN);
                }));

        // Vortex the Whirlwind
        add(r, 25373678L, on("vortex", TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when(StblScriptsA::destroyedSelfByBattle)
                .condition(ctx -> canSummonFromDeck(ctx, c -> c.data.isMonster() && ctx.race(c) == MonsterRace.WINGED_BEAST && ctx.levelAtMost(c, 4)))
                .resolve(ctx -> summonFromDeck(ctx, c -> c.data.isMonster() && ctx.race(c) == MonsterRace.WINGED_BEAST && ctx.levelAtMost(c, 4), false)));

        // Gravity Collapse
        add(r, 7811875L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> ctx.respondingTo() == null && !ctx.beingSummoned().isEmpty()
                        && ctx.beingSummoned().stream().allMatch(c -> c.controller() == ctx.opponent()))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> c.isFaceUp() && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO).toList(),
                        1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> {
                    List.copyOf(ctx.beingSummoned()).forEach(ctx::negateSummon);
                    int turn = ctx.state().turnNumber();
                    ctx.banNormalSummons(ctx.opponent(), turn, turn, false, true);
                    ctx.restrictThisTurn(RestrictionKind.OPPONENT_CANNOT_SPECIAL_SUMMON, (x, c) -> false);
                }));

        // Half Counter
        add(r, 6799227L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION && ctx.attacker() != null
                        && mine(ctx, ctx.attackTarget()))
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attackTarget() && mine(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), attacker = ctx.attacker();
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && attacker != null)
                        ctx.modifyStatsUntil(t, Math.max(0, ctx.originalAtk(attacker)) / 2, 0, EffectContext.Until.END_OF_TURN);
                }));

        // Darkworld Shackles
        add(r, 83584898L,
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp()) ctx.equip(ctx.source(), ctx.target(0), 0, 0);
                        }),
                rule("chained", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                rule("weak", RestrictionKind.STATS_BECOME_100, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                on("sting", TRIGGER).inflictsDamage(DamageThreat.BOTH)
                        .when((ctx, e) -> ctx.equippedMonster(ctx.source()) != null && standbyOrEnd(ctx, e, Phase.STANDBY))
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m != null) ctx.inflictDamage(m.controller(), 500);
                        }));

        // Skull Meister
        add(r, 67750322L, on("meister", QUICK).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.respondingTo() != null
                        && ctx.respondingTo().controller() == ctx.opponent() && ctx.activatedFromGraveyard(ctx.respondingTo()))
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateEffect(ctx.respondingTo()); }));

        // Creation Resonator
        add(r, 5780210L, on("procedure", CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && c.data.isMonster()
                && c.data.monster().frame() == MonsterFrame.SYNCHRO && ctx.level(c) >= 8)));

        // Token Sundae
        add(r, 52971673L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .destroysSpellTraps(ctx -> ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE && c != ctx.source()))
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(CardInstance::isToken))
                .resolve(ctx -> {
                    List<CardInstance> tokens = ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isToken).toList();
                    List<Integer> uids = tokens.stream().map(c -> c.uid).toList();
                    ctx.destroyAll(tokens);
                    int gone = (int) uids.stream().filter(u -> ctx.state().card(u) == null || ctx.state().card(u).zone() != ZoneType.MONSTER_ZONE).count();
                    if (gone == 0) return;
                    ctx.andThen(after -> {
                        List<CardInstance> field = after.state().allCards().stream()
                                .filter(c -> c.zone().isOnField() && c != after.source()).toList();
                        if (field.isEmpty()) return;
                        after.destroyAll(after.select("ygocraft.select.destroy", field, 1, Math.min(gone, field.size())));
                    });
                }));
    }
}
