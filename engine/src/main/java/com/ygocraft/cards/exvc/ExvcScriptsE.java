package com.ygocraft.cards.exvc;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Extreme Victory, lot E (et ses produits spéciaux : SDLS, WC11, GLD4). */
final class ExvcScriptsE {
    private ExvcScriptsE() {}

    private static final String NEOS = "Elemental HERO Neos", SKY = "The Sanctuary in the Sky", HYPERION = "Master Hyperion";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean upMonster(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }
    private static boolean inGrave(EffectContext ctx) { return ctx.source().zone() == ZoneType.GRAVEYARD; }
    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(f).toList();
    }
    private static boolean sentFromField(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }
    private static boolean summonedSelf(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && List.of(types).contains(s.type());
    }
    /** Lien « carte retirée par CE monstre » : posé sur la carte bannie, relu quand le monstre a quitté le Terrain. */
    private static int link(CardInstance source, int incarnation) { return source.uid * 1000 + incarnation + 1; }

    private static List<CardInstance> linked(EffectContext ctx, String key) {
        CardInstance s = ctx.source();
        int want = link(s, s.incarnation() - 1);
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.BANISHED && ctx.cardCounter(c, key) == want).toList();
    }

    private static boolean sanctuary(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.isFaceUp() && Filters.hasName(c, SKY));
    }
    private static boolean agent(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "The Agent"); }

    private static boolean lightFairy(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.race(c) == MonsterRace.FAIRY;
    }

    static void register(CardScriptRegistry r) {
        neosKnight(r);
        fleurs(r);
        agents(r);
        others(r);
    }

    private static void neosKnight(CardScriptRegistry r) {
        add(r, 72926163L,
                on("only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("memorise", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!summonedSelf(ctx, e, SummonType.FUSION)) return;
                    int atk = ctx.fusionMaterialsOf(ctx.source()).stream()
                            .filter(m -> m.data.isMonster() && m.data.monster().race() == MonsterRace.WARRIOR && !Filters.hasName(m, NEOS))
                            .mapToInt(m -> Math.max(0, m.data.monster().atk())).max().orElse(0);
                    ctx.setCardCounter(ctx.source(), "neos_knight", atk / 2);
                }),
                on("atk", CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.cardCounter(ctx.source(), "neos_knight"), ctx -> 0),
                on("twice", CONTINUOUS).restriction(RestrictionKind.SECOND_ATTACK, Filters.self()),
                on("harmless", CONTINUOUS).restriction(RestrictionKind.OPPONENT_TAKES_NO_DAMAGE_FROM, Filters.self()));
    }

    private static void fleurs(CardScriptRegistry r) {
        // Necro Fleur
        CardFilter witch = (ctx, c) -> Filters.hasName(c, "Sorciere de Fleur") && ctx.canBeSpecialSummoned(c);
        add(r, 99000151L, on("fleur", TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid && inGrave(ctx))
                .condition(ctx -> room(ctx) && !deck(ctx, c -> witch.test(ctx, c)).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = deck(ctx, c -> witch.test(ctx, c));
                    if (found.isEmpty() || !room(ctx)) return;
                    BattlePosition pos = ctx.choosePosition(found.getFirst());
                    ctx.specialSummon(found.getFirst(), ctx.controller(), pos);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Sorciere de Fleur
        add(r, 36405256L, on("witch", TRIGGER).hardOncePerTurn().specialSummons()
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE, SummonType.SPECIAL))
                .condition(ExvcScriptsE::room)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()
                        && c.data.isMonster() && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !room(ctx)) return;
                    BattlePosition pos = ctx.choosePosition(t);
                    if (!ctx.specialSummon(t, ctx.controller(), pos)) return;
                    CardInstance m = ctx.state().card(t.uid);
                    int life = m.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (c2, c) -> c == m && c.incarnation() == life);
                    ctx.atEndPhase(c2 -> { if (m.zone() == ZoneType.MONSTER_ZONE && m.incarnation() == life) c2.destroy(m); });
                }));
    }

    private static void agents(CardScriptRegistry r) {
        // Master Hyperion — bannit 1 « The Agent » de la main, du Terrain ou du Cimetière.
        add(r, 55794644L,
                on("procedure", CONTINUOUS).alsoBanishingProcedure(1, (ctx, c) -> agent(c) && (c.zone() != ZoneType.MONSTER_ZONE || c.isFaceUp())),
                on("anywhere", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_BANISHES_HAND_FIELD_GRAVEYARD, Filters.self()),
                on("hyperion", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> !ctx.usedThisTurn("first") || sanctuary(ctx) && !ctx.usedThisTurn("second"))
                        .cost(EffectParts.Cost.choose("ygocraft.select.banish_cost",
                                ctx -> ctx.banishableGraveyardMonsters((c2, c) -> lightFairy(c2, c)), 1, (ctx, chosen) -> {
                                    chosen.forEach(ctx::banish);
                                    ctx.markUsedThisTurn(ctx.usedThisTurn("first") ? "second" : "first");
                                }))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }));

        // The Agent of Mystery - Earth
        CardFilter earthPick = (ctx, c) -> agent(c) && !Filters.hasName(c, "The Agent of Mystery - Earth")
                || sanctuary(ctx) && Filters.hasName(c, HYPERION);
        add(r, 91188343L, on("earth", TRIGGER).optional()
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL))
                .condition(ctx -> !deck(ctx, c -> earthPick.test(ctx, c)).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = deck(ctx, c -> earthPick.test(ctx, c));
                    if (found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    ctx.reveal(pick);
                    ctx.returnToHand(pick);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // The Agent of Miracles - Jupiter
        add(r, 28573958L,
                on("agent_atk", IGNITION).oncePerTurn()
                        .cost(EffectParts.Cost.choose("ygocraft.select.banish_cost",
                                ctx -> ctx.banishableGraveyardMonsters((c2, c) -> agent(c)), 1, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .target(Targeting.exactly(1, (ctx, c) -> upMonster(c) && c.controller() == ctx.controller() && lightFairy(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && upMonster(t)) ctx.modifyStatsUntil(t, 800, 0, EffectContext.Until.END_OF_TURN);
                        }),
                on("agent_revive", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> sanctuary(ctx) && room(ctx))
                        .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost",
                                ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                        .filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.FAIRY).toList(),
                                1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp()
                                && c.owner == ctx.controller() && lightFairy(ctx, c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
    }

    private static void others(CardScriptRegistry r) {
        // Overmind Archfiend
        add(r, 24221808L,
                on("overmind", IGNITION).oncePerTurn()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), self = ctx.source();
                            if (!ctx.isStillValidTarget(t)) return;
                            int life = self.incarnation();
                            boolean stillThere = upMonster(self);
                            ctx.banish(t);
                            CardInstance gone = ctx.state().card(t.uid);
                            if (stillThere && gone.zone() == ZoneType.BANISHED) ctx.setCardCounter(gone, "overmind", link(self, life));
                        }),
                on("return", TRIGGER).specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> sentFromField(ctx, e) && !linked(ctx, "overmind").isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = new ArrayList<>(linked(ctx, "overmind").stream().filter(ctx::canBeSpecialSummoned).toList());
                            int zones = (int) java.util.stream.IntStream.range(0, 5)
                                    .filter(i -> ctx.state().player(ctx.controller()).monsterZoneUsable(i)).count();
                            int n = Math.min(zones, found.size());
                            if (n == 0) return;
                            if (n < found.size()) found = new ArrayList<>(ctx.select("ygocraft.select.special_summon", found, n, n));
                            List<BattlePosition> positions = found.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < found.size(); i++) ctx.specialSummon(found.get(i), ctx.controller(), positions.get(i));
                        }));

        // Necro Defender
        add(r, 77700347L, on("grave_guard", IGNITION)
                .condition(ExvcScriptsE::inGrave)
                .cost(EffectParts.Cost.banishing(EffectParts.Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int life = t.incarnation(), last = ctx.state().turnNumber() + 1;
                    CardFilter it = (c2, c) -> c == t && c.incarnation() == life;
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, it, last);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, it, last);
                }));

        // Esper Girl
        add(r, 99070951L,
                on("banish_top", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.arrivedFrom(ctx.source()) == ZoneType.BANISHED)
                        .resolve(ctx -> {
                            var deck = ctx.state().player(ctx.controller()).deck();
                            if (deck.isEmpty()) return;
                            CardInstance top = deck.getFirst(), self = ctx.source();
                            boolean stillThere = self.zone() == ZoneType.MONSTER_ZONE;
                            int life = self.incarnation(), uid = top.uid;
                            ctx.banishFaceDown(top);
                            CardInstance gone = ctx.state().card(uid);
                            if (stillThere && gone.zone() == ZoneType.BANISHED) ctx.setCardCounter(gone, "esper", link(self, life));
                        }),
                on("recover", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> sentFromField(ctx, e) && !linked(ctx, "esper").isEmpty())
                        .resolve(ctx -> linked(ctx, "esper").forEach(ctx::returnToHand)));

        // Tour Guide From the Underworld
        CardFilter fiend3 = (ctx, c) -> c.data.isMonster() && c.data.monster().level() == 3 && c.data.monster().race() == MonsterRace.FIEND
                && ctx.canBeSpecialSummoned(c);
        add(r, 10802915L, on("guide", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL))
                .condition(ctx -> room(ctx) && !guided(ctx, fiend3).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = guided(ctx, fiend3);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    boolean fromDeck = pick.zone() == ZoneType.DECK;
                    BattlePosition pos = ctx.choosePosition(pick);
                    if (ctx.specialSummon(pick, ctx.controller(), pos)) {
                        CardInstance m = ctx.state().card(pick.uid);
                        ctx.negateEffects(m);
                        ctx.forbidSynchroMaterial(m);
                    }
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }));

        // Mystic Piper
        add(r, 14198496L, on("pipe", IGNITION).hardOncePerTurn().drawsCards()
                .cost(EffectParts.Cost.tributeSelf())
                .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                .resolve(ctx -> {
                    var p = ctx.state().player(ctx.controller());
                    if (p.deck().isEmpty()) { ctx.draw(ctx.controller(), 1); return; }
                    int uid = p.deck().getFirst().uid;
                    ctx.draw(ctx.controller(), 1);
                    CardInstance drawn = ctx.state().card(uid);
                    ctx.reveal(drawn);
                    if (drawn.data.isMonster() && drawn.data.monster().level() == 1) ctx.draw(ctx.controller(), 1);
                }));

        // Tradetoad
        add(r, 23408872L, on("trade", IGNITION).oncePerTurn().specialSummons()
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute_cost",
                        ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> ctx.race(c) == MonsterRace.AQUA).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && Filters.isArchetype(c, "Frog") && !Filters.hasName(c, "Frog the Jam") && ctx.canBeSpecialSummoned(c)).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Vampire Dragon
        CardFilter small = (ctx, c) -> c.data.isMonster() && c.data.monster().hasLevel() && c.data.monster().levelAtMost(4);
        add(r, 36352429L, on("thirst", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> sentFromField(ctx, e) && ctx.previousCardCounter(ctx.source(), "~tribute_summoned") == 1)
                .condition(ctx -> !deck(ctx, c -> small.test(ctx, c)).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = deck(ctx, c -> small.test(ctx, c));
                    if (found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    ctx.reveal(pick);
                    ctx.returnToHand(pick);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Sealing Ceremony of Mokuton
        add(r, 1802450L, on("activate", CARD_ACTIVATION),
                on("seal", QUICK).oncePerTurn()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp())
                        .cost(EffectParts.Cost.choose("ygocraft.select.tribute_cost",
                                ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                        .filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.EARTH)).toList(),
                                1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .target(Targeting.upTo(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::banish)));

        // Lancer Dragonute
        add(r, 11125718L, on("piercing", CONTINUOUS).restriction(RestrictionKind.PIERCING, Filters.self()));

        // Full House
        CardFilter otherSt = (ctx, c) -> c != ctx.source() && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE);
        add(r, 45178472L, on("activate", CARD_ACTIVATION).destroysSpellTraps(ctx -> true).destroysTargets()
                .target(Targeting.exactly(5, otherSt).withSetRule((ctx, s) -> s.size() == 5
                        && s.stream().filter(CardInstance::isFaceUp).count() == 2))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Eradicating Aerosol — les monstres face verso n'ont pas de Type.
        add(r, 94716515L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !insects(ctx).isEmpty())
                .resolve(ctx -> ctx.destroyAll(insects(ctx))));
    }

    private static List<CardInstance> insects(EffectContext ctx) {
        return Stream.concat(ctx.state().player(0).monsters().stream(), ctx.state().player(1).monsters().stream())
                .filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.INSECT).toList();
    }

    private static List<CardInstance> guided(EffectContext ctx, CardFilter f) {
        var p = ctx.state().player(ctx.controller());
        return Stream.concat(p.hand().stream(), p.deck().stream()).filter(c -> f.test(ctx, c)).toList();
    }
}
