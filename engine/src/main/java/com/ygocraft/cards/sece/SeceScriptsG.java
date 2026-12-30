package com.ygocraft.cards.sece;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.FLIP;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Secrets of Eternity, lot G : Performapal, Superheavy Samurai, Raidraptor, Gogogo / Dododo. */
final class SeceScriptsG {
    private SeceScriptsG() {}

    private static final String PAL = "Performapal", SAMURAI = "Superheavy Samurai", RAIDRAPTOR = "Raidraptor";

    static void register(CardScriptRegistry r) {
        performapals(r);
        samurai(r);
        raidraptors(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    /** Carte face recto en Zone Magie/Piège ou Pendule. */
    private static boolean spellUp(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.controller() == ctx.controller(); }

    private static boolean is(CardInstance c, String archetype) { return Filters.isArchetype(c, archetype); }

    private static List<CardInstance> monsters(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).roomForMonster(0); }

    private static boolean noSpellTrapInGrave(EffectContext ctx) { return grave(ctx).stream().noneMatch(c -> c.data.isSpell() || c.data.isTrap()); }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP;
    }

    /** Ce monstre précis, tant qu'il n'a pas quitté le Terrain. */
    private static CardFilter only(CardInstance t) {
        int uid = t.uid, life = t.incarnation();
        return (ctx, c) -> c.uid == uid && c.incarnation() == life;
    }

    private static List<CardInstance> summonable(EffectContext ctx, List<CardInstance> from, Predicate<CardInstance> f) {
        return from.stream().filter(c -> c.data.isMonster() && f.test(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void summonOne(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty() || !room(ctx)) return;
        CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
    }

    private static List<CardInstance> deckOrGrave(EffectContext ctx, Predicate<CardInstance> f) {
        List<CardInstance> all = new ArrayList<>(deck(ctx));
        all.addAll(grave(ctx));
        return all.stream().filter(c -> f.test(c) && ctx.addable(c)).toList();
    }

    private static void addOne(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        boolean fromDeck = c.zone() == ZoneType.DECK;
        ctx.returnToHand(c);
        ctx.reveal(c);
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    /** « This card gains … ATK » : total retenu sur la carte, perdu si elle est retournée face verso, muet si ses effets sont annulés. */
    private static EffectDefinition.Builder ownPower() {
        return on("power", CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.cardCounter(ctx.source(), "power"), ctx -> 0);
    }

    private static EffectDefinition.Builder powerLost() {
        return on("power_lost", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
            if (e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && !p.position().isFaceUp())
                ctx.setCardCounter(ctx.source(), "power", 0);
        }));
    }

    private static void addPower(EffectContext ctx, int atk) {
        ctx.setCardCounter(ctx.source(), "power", ctx.cardCounter(ctx.source(), "power") + atk);
    }

    /** Un monstre adverse vient de déclarer une attaque. */
    private static boolean opponentDeclares(EffectContext ctx) {
        return ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent() && ctx.attacker().zone() == ZoneType.MONSTER_ZONE
                && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared);
    }

    // ------------------------------------------------------------------ « Performapal »

    private static boolean pendulum(CardInstance c) { return c.data.isMonster() && c.data.monster().isPendulum(); }

    /** Mon Monstre Pendule face recto qui vient de détruire au combat le monstre adverse {@code victimUid}, sinon null. */
    private static CardInstance pendulumKiller(EffectContext ctx, int victimUid) {
        return monsters(ctx).stream().filter(c -> up(c) && pendulum(c) && c.uid != victimUid
                && (c == ctx.attacker() || c == ctx.attackTarget())
                && ctx.destroyedByBattleThisTurn(c).stream().anyMatch(v -> v.uid == victimUid)).findFirst().orElse(null);
    }

    private static void performapals(CardScriptRegistry r) {
        // Performapal Fire Mufflerlion
        card(r, 33823832L,
                on("pend_muffler", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || !spellUp(ctx.source())) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && pendulum(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                        })
                        .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (spellUp(self) && room(ctx)) ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }),
                on("muffler_again", TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.state().card(d.uid()) != null
                                && ctx.controllerWhenItLeftTheField(ctx.state().card(d.uid())) == ctx.opponent()
                                && pendulumKiller(ctx, d.uid()) != null)
                        // « that monster » : retenu à l'activation
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(up(ctx.attacker()) && mine(ctx, ctx.attacker())
                                ? ctx.attacker().uid : ctx.attackTarget().uid)))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.costValue());
                            if (m == null || !up(m) || !mine(ctx, m)) return;
                            ctx.modifyStatsUntil(m, 200, 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                            if (m == ctx.attacker()) ctx.attackAgainInARow(m);
                        }));

        // Performapal Partnaga
        card(r, 69211541L,
                on("pend_partnaga", IGNITION).oncePerTurn()
                        .condition(ctx -> spellUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && mine(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!spellUp(ctx.source()) || !ctx.isStillValidTarget(t) || !up(t)) return;
                            int pals = (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp()
                                    && mine(ctx, c) && is(c, PAL)).count();
                            ctx.modifyStatsUntil(t, 300 * pals, 0, EffectContext.Until.END_OF_TURN);
                        }),
                on("partnaga_boost", TRIGGER).optional().allowedInDamageStep()
                        .when(SeceScriptsG::summonedSelf)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && mine(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.modifyStats(t, 300 * (int) monsters(ctx).stream().filter(c -> c.isFaceUp() && is(c, PAL)).count(), 0);
                        }),
                rule("small_ones_rest", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> up(c) && ctx.levelAtMost(c, 5)));

        // Performapal Friendonkey
        Predicate<CardInstance> pal = c -> is(c, PAL);
        card(r, 96606246L, on("friend", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().usesNormalSummon())
                .condition(ctx -> room(ctx) && !friends(ctx).isEmpty())
                .resolve(ctx -> summonOne(ctx, friends(ctx))));

        // Performapal Spikeagle
        card(r, 22091345L, on("spike", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.canStillEnterBattlePhase())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && mine(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.restrictThisTurn(RestrictionKind.PIERCING, only(t));
                }));

        // Performapal Stamp Turtle
        card(r, 65195959L, on("stamp", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.upTo(2, (ctx, c) -> up(c) && ctx.level(c) > 0))
                .resolve(ctx -> {
                    for (CardInstance t : ctx.targets())
                        if (ctx.isStillValidTarget(t) && up(t))
                            ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER) + 1);
                }));

        // Performapal Trump Witch
        Predicate<CardInstance> polymerization = c -> Filters.hasName(c, "Polymerization");
        card(r, 91584698L,
                on("pend_trump", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> spellUp(ctx.source()) && LobScripts.canFuse(ctx, f -> true, true))
                        .resolve(ctx -> { if (spellUp(ctx.source())) LobScripts.fuse(ctx, false, f -> true, true); }),
                on("trump_search", IGNITION)
                        .condition(ctx -> up(ctx.source()) && !deckOrGrave(ctx, polymerization).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> addOne(ctx, deckOrGrave(ctx, polymerization))));

        // Illusion Balloons
        card(r, 62161698L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.lostMonsterByDestructionThisTurn() && deck(ctx).size() >= 5)
                .resolve(ctx -> {
                    List<Integer> top = ctx.excavate(ctx.controller(), 5).stream().map(c -> c.uid).toList();
                    // la question vient après la révélation
                    ctx.andThen(next -> {
                        List<CardInstance> found = summonable(next, deck(next).stream().filter(c -> top.contains(c.uid)).toList(), pal);
                        List<CardInstance> picked = found.isEmpty() || !room(next) ? List.of()
                                : next.select("ygocraft.select.special_summon", found, 0, 1);
                        if (!picked.isEmpty()) {
                            CardInstance m = picked.getFirst();
                            BattlePosition pos = next.choosePosition(m);
                            next.specialSummon(m, next.controller(), pos);
                        }
                        next.shuffleDeck(next.controller());
                    });
                }));

        // Performapal Call
        card(r, 22765132L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> opponentDeclares(ctx) && ctx.attackTarget() == null
                        && !called(ctx, ctx.effectiveAtk(ctx.attacker()), null).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    int me = ctx.controller();
                    int atk = ctx.isStillValidTarget(t) && up(t) ? ctx.effectiveAtk(t) : -1;
                    boolean negated = atk >= 0 && ctx.negateAttack();
                    ctx.restrictUntilEndOfTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                            (x, c) -> c.zone() == ZoneType.EXTRA_DECK && c.controller() == me,
                            ctx.state().turnNumber() + (ctx.state().turnPlayer() == me ? 2 : 1));
                    if (!negated) return;
                    ctx.andThen(next -> {
                        List<CardInstance> found = called(next, atk, null);
                        if (found.isEmpty()) return;
                        List<CardInstance> picked = new ArrayList<>(next.select("ygocraft.select.add_to_hand", found, 1, 1));
                        List<CardInstance> more = called(next, atk - picked.getFirst().data.monster().def(), picked.getFirst());
                        if (!more.isEmpty()) picked.addAll(next.select("ygocraft.select.add_to_hand", more, 0, 1));
                        for (CardInstance c : picked) {
                            next.returnToHand(c);
                            next.reveal(c);
                        }
                        next.shuffleDeck(next.controller());
                    });
                }));

        // Last Minute Cancel
        card(r, 95254840L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> opponentDeclares(ctx) && monsters(ctx).stream().anyMatch(c -> c.position().isAttack()))
                .resolve(ctx -> {
                    int me = ctx.controller();
                    for (CardInstance c : List.copyOf(monsters(ctx)))
                        if (c.position().isAttack()) ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE);
                    ctx.restrictThisTurn(RestrictionKind.DESTROYED_TO_HAND, (x, c) -> up(c) && c.controller() == me && is(c, PAL));
                }));
    }

    private static List<CardInstance> friends(EffectContext ctx) {
        List<CardInstance> all = new ArrayList<>(hand(ctx));
        all.addAll(grave(ctx));
        return summonable(ctx, all, c -> is(c, PAL) && ctx.levelAtMost(c, 4));
    }

    /** « Performapal » du Deck dont la DEF tient dans {@code max}, sauf {@code taken}. */
    private static List<CardInstance> called(EffectContext ctx, int max, CardInstance taken) {
        return deck(ctx).stream().filter(c -> c != taken && c.data.isMonster() && is(c, PAL) && c.data.monster().def() >= 0
                && c.data.monster().def() <= max && ctx.addable(c)).toList();
    }

    // ------------------------------------------------------------------ « Superheavy Samurai »

    private static boolean samuraiUp(EffectContext ctx, CardInstance c) { return up(c) && mine(ctx, c) && is(c, SAMURAI); }

    /** Porteur de la carte source, équipée par son effet. */
    private static final CardFilter WEARER = (ctx, c) -> spellUp(ctx.source()) && Integer.valueOf(c.uid).equals(ctx.source().equippedToUid());

    /** « equip this monster from your hand or your side of the field to that target » ; envoyée au Cimetière si la cible est perdue. */
    private static EffectDefinition.Builder equip(String key, ZoneType from) {
        return on(key, IGNITION)
                .condition(ctx -> ctx.source().zone() == from && (from == ZoneType.HAND || ctx.source().isFaceUp())
                        && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && samuraiUp(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), self = ctx.source();
                    if (self.zone() != from || from == ZoneType.MONSTER_ZONE && !self.isFaceUp()) return;
                    if (!ctx.isStillValidTarget(t) || !samuraiUp(ctx, t) || !ctx.equipMonster(self, t)) ctx.sendToGraveyard(self);
                });
    }

    private static CardInstance fallenDefender(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return null;
        CardInstance c = ctx.state().card(d.uid());
        return c != null && inMyGraveFromDefense(ctx, c) ? c : null;
    }

    private static boolean inMyGraveFromDefense(EffectContext ctx, CardInstance c) {
        BattlePosition last = ctx.battleDestructionPosition(c);
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && last != null && last.isDefense()
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK);
    }

    private static void samurai(CardScriptRegistry r) {
        Predicate<CardInstance> samurai = c -> is(c, SAMURAI);

        // Superheavy Samurai Flutist
        card(r, 27978707L,
                on("flute_call", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && !summonable(ctx, hand(ctx), samurai).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> summonOne(ctx, summonable(ctx, hand(ctx), samurai))),
                on("grave_flute", QUICK).hardOncePerTurn().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.respondingTo() != null
                                && ctx.respondingTo().targetUids().stream().map(ctx.state()::card)
                                .anyMatch(t -> t != null && samuraiUp(ctx, t)))
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                                ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }));

        // Superheavy Samurai Trumpeter
        card(r, 64373401L,
                on("procedure", CONTINUOUS).handSpecialSummon(SeceScriptsG::noSpellTrapInGrave),
                on("trumpet_lock", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (x, c) -> !is(c, SAMURAI));
                })),
                on("grave_trumpet", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().card(s.uid()) != null
                                && is(ctx.state().card(s.uid()), SAMURAI) && ctx.tributesOf(ctx.state().card(s.uid())).contains(ctx.source()))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && noSpellTrapInGrave(ctx) && room(ctx)
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && room(ctx)) ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }));

        // Superheavy Samurai Soulpiercer
        Predicate<CardInstance> comrade = c -> c.data.isMonster() && is(c, SAMURAI) && !Filters.hasName(c, "Superheavy Samurai Soulpiercer");
        card(r, 90361010L,
                equip("equip_hand", ZoneType.HAND).fromHand(),
                equip("equip_field", ZoneType.MONSTER_ZONE),
                rule("pierce", RestrictionKind.PIERCING, WEARER),
                on("pierce_search", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> deck(ctx).stream().anyMatch(comrade))
                        .resolve(ctx -> addOne(ctx, deck(ctx).stream().filter(c -> comrade.test(c) && ctx.addable(c)).toList())));

        // Superheavy Samurai Soulbeads
        card(r, 27756115L,
                equip("equip_hand", ZoneType.HAND).fromHand(),
                equip("equip_field", ZoneType.MONSTER_ZONE),
                rule("beads", RestrictionKind.EQUIP_SAVES_ONCE_FROM_EFFECTS, Filters.self()),
                on("beads_revive", TRIGGER).fromHand().optional().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && fallenDefender(ctx, e) != null)
                        .condition(SeceScriptsG::room)
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> {
                            ctx.recentEvents().stream().map(e -> fallenDefender(ctx, e)).filter(java.util.Objects::nonNull).findFirst()
                                    .ifPresent(c -> ctx.setCostValue(c.uid));
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> {
                            CardInstance t = ctx.state().card(ctx.costValue());
                            if (t != null && inMyGraveFromDefense(ctx, t) && room(ctx))
                                ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }));

        // Superheavy Samurai Warlord Susanowo
        card(r, 494922L,
                rule("defense_attack", RestrictionKind.CAN_ATTACK_IN_DEFENSE, Filters.self()),
                rule("with_def", RestrictionKind.ATTACKS_WITH_DEF, Filters.self()),
                on("susanowo_steal", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && noSpellTrapInGrave(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && settable(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && settable(ctx, t) && ctx.setFromHandOnto(t, ctx.controller())) ctx.banishWhenItLeaves(t);
                        }));
    }

    private static boolean settable(EffectContext ctx, CardInstance c) {
        return c.data.isTrap() && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0
                || c.data.isSpell() && (c.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD
                || ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0);
    }

    // ------------------------------------------------------------------ « Raidraptor »

    private static void raidraptors(CardScriptRegistry r) {
        // Raidraptor - Vanishing Lanius
        Predicate<CardInstance> raptor = c -> c.data.isMonster() && is(c, RAIDRAPTOR);
        card(r, 53251824L, on("lanius", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && ctx.normalOrSpecialSummonedThisTurn(ctx.source()) && room(ctx) && !nestlings(ctx).isEmpty())
                .resolve(ctx -> summonOne(ctx, nestlings(ctx))));

        // Raidraptor - Rise Falcon
        card(r, 73887236L,
                rule("sweep", RestrictionKind.ATTACKS_ALL_SPECIAL_SUMMONED, Filters.self()),
                ownPower(), powerLost(),
                on("falcon_rise", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.wasSpecialSummoned(c)
                                && ctx.effectiveAtk(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && up(t)) addPower(ctx, ctx.effectiveAtk(t));
                        }));

        // Raidraptor - Nest
        card(r, 8559793L,
                on("activate", CARD_ACTIVATION),
                on("nest_search", IGNITION).hardOncePerTurn()
                        .condition(ctx -> spellUp(ctx.source()) && monsters(ctx).stream().filter(c -> c.isFaceUp() && is(c, RAIDRAPTOR)).count() >= 2
                                && !deckOrGrave(ctx, raptor).isEmpty())
                        .resolve(ctx -> { if (spellUp(ctx.source())) addOne(ctx, deckOrGrave(ctx, raptor)); }));

        // Raidraptor - Readiness
        card(r, 21648584L,
                on("activate", CARD_ACTIVATION).resolve(ctx -> {
                    int me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (x, c) -> c.controller() == me && raptor.test(c));
                }),
                on("grave_ready", QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && grave(ctx).stream().anyMatch(raptor))
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                                ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> ctx.preventAllDamageTo(ctx.controller(), ctx.state().turnNumber())));
    }

    private static List<CardInstance> nestlings(EffectContext ctx) {
        return summonable(ctx, hand(ctx), c -> is(c, RAIDRAPTOR) && ctx.levelAtMost(c, 4));
    }

    // ------------------------------------------------------------------ « Gogogo », « Dododo »

    private static void others(CardScriptRegistry r) {
        // Gogogo Golem - Golden Form
        card(r, 2948263L,
                on("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 1 && is(mats.getFirst(), "Gogogo")),
                rule("only_way", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("golden", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        addPower(ctx, 2 * ctx.tributesOf(ctx.source()).stream().mapToInt(c -> Math.max(0, ctx.originalAtk(c))).sum());
                })),
                ownPower(), powerLost(),
                rule("half", RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT, Filters.self()),
                rule("must", RestrictionKind.MANDATORY_CHAIN_RESPONSE, Filters.self()),
                on("golden_negate", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                                && ctx.activatedFromMonsterZone(ctx.respondingTo()))
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || ctx.effectiveAtk(ctx.source()) < 1500 || ctx.respondingTo() == null) return;
                            addPower(ctx, -1500);
                            ctx.negateEffect(ctx.respondingTo());
                        }));

        // Dododo Witch
        card(r, 39432962L, on("dododo_call", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                .when(SeceScriptsG::summonedSelf)
                .condition(ctx -> room(ctx) && !dododos(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = dododos(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    boolean attack = ctx.canBeSpecialSummoned(m, BattlePosition.FACE_UP_ATTACK);
                    boolean down = ctx.canBeSpecialSummoned(m, BattlePosition.FACE_DOWN_DEFENSE);
                    if (attack && down) down = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.face_up_attack", "ygocraft.option.face_down_defense")) == 1;
                    ctx.specialSummon(m, ctx.controller(), down ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                }));

        // Dododo Swordsman
        card(r, 75421661L,
                on("sword_drawn", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP)
                        ctx.setCardCounter(ctx.source(), "power", 3500);
                })),
                ownPower(), powerLost(),
                on("sword_slash", FLIP).optional().destroysTargets().threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .target(Targeting.upTo(2, (ctx, c) -> up(c)))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(t -> ctx.isStillValidTarget(t) && up(t)).toList())));
    }

    private static List<CardInstance> dododos(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> c.data.isMonster() && is(c, "Dododo") && !Filters.hasName(c, "Dododo Witch")
                && (ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK) || ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE))).toList();
    }
}
