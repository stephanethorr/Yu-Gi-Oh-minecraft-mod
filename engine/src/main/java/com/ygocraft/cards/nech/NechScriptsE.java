package com.ygocraft.cards.nech;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellSpeed;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static com.ygocraft.engine.effect.EffectType.*;

/** The New Challengers, lot E. */
final class NechScriptsE {
    private NechScriptsE() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter affected) {
        return on(key, CONTINUOUS).restriction(kind, affected);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    static void register(CardScriptRegistry r) {
        tellarknights(r);
        yangZings(r);
        nobleAndNaturia(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static boolean tellar(CardInstance c) { return Filters.isArchetype(c, "tellarknight"); }

    private static boolean yangZing(CardInstance c) { return Filters.isArchetype(c, "Yang Zing"); }

    private static boolean noble(CardInstance c) { return Filters.isArchetype(c, "Noble Knight"); }

    /** Invoque depuis le Deck (puis le mélange) un monstre choisi parmi {@code found}. */
    private static void summonFromDeck(EffectContext ctx, List<CardInstance> found, BattlePosition position) {
        if (!room(ctx) || found.isEmpty()) return;
        CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        ctx.specialSummon(m, ctx.controller(), position != null ? position : ctx.choosePosition(m));
        ctx.shuffleDeck(ctx.controller());
    }

    private static List<CardInstance> deckMonsters(EffectContext ctx, Predicate<CardInstance> filter) {
        return deck(ctx).stream().filter(c -> c.data.isMonster() && filter.test(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ Satellarknights et Stellarknight

    /** « If this card is Summoned: You can … » une fois par tour (pas en Damage Step). */
    private static EffectDefinition.Builder summoned(String key) {
        return on(key, TRIGGER).optional().hardOncePerTurn()
                .when((ctx, e) -> ctx.state().damageTiming() == null && e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid);
    }

    private static List<CardInstance> handTellar(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> c.data.isMonster() && tellar(c) && ctx.canReachGraveyard(c)).toList();
    }

    private static void tellarknights(CardScriptRegistry r) {
        // Satellarknight Sirius
        CardFilter siriusTarget = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && tellar(c);
        add(r, 63274863L, summoned("sirius").drawsCards()
                .target(Targeting.exactly(5, siriusTarget))
                .resolve(ctx -> {
                    List<CardInstance> targets = List.copyOf(ctx.targets());
                    if (targets.size() != 5 || !targets.stream().allMatch(ctx::isStillValidTarget)) return;
                    targets.forEach(t -> ctx.shuffleIntoDeckOf(t, t.owner));
                    if (targets.stream().allMatch(t -> t.zone() == ZoneType.DECK || t.zone() == ZoneType.EXTRA_DECK)) {
                        ctx.then();
                        ctx.draw(ctx.controller(), 1);
                    }
                }));

        // Satellarknight Procyon
        add(r, 99668578L, summoned("procyon").drawsCards()
                .condition(ctx -> !handTellar(ctx).isEmpty() && !deck(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = handTellar(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
                    ctx.sendToGraveyard(c);
                    if (c.zone() == ZoneType.GRAVEYARD) {
                        ctx.then();
                        ctx.draw(ctx.controller(), 1);
                    }
                }));

        // Satellarknight Betelgeuse
        CardFilter beteTarget = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && tellar(c)
                && !Filters.hasName(c, "Satellarknight Betelgeuse");
        add(r, 26057276L, summoned("betelgeuse")
                .condition(ctx -> up(ctx.source()) && ctx.canReachGraveyard(ctx.source()))
                .target(Targeting.exactly(1, beteTarget))
                .resolve(ctx -> {
                    CardInstance me = ctx.source(), t = ctx.target(0);
                    if (me.zone() != ZoneType.MONSTER_ZONE) return;
                    ctx.sendToGraveyard(me);
                    if (me.zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                }));

        // Stellarknight Triverr — 3 « tellarknight » de Niveau 4 (MaterialRules)
        add(r, 42589641L,
                rule("only_tellar_before", RestrictionKind.SUMMON_REQUIRES, (ctx, c) -> c.zone() != ZoneType.EXTRA_DECK
                        || ctx.specialSummonsThisTurn(ctx.controller()).stream().allMatch(d -> d.name().contains("tellarknight"))),
                on("triverr_lock", CONTINUOUS).onEvent(new EventListener() {
                    public void on(EffectContext ctx, DuelEvent e) {
                        if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (x, c) -> c.data.isMonster() && !tellar(c));
                    }
                    public boolean evenIfNegated() { return true; }          // EDOPro : EFFECT_FLAG_CANNOT_DISABLE
                }),
                on("triverr_bounce", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .resolve(ctx -> List.copyOf(ctx.state().allCards()).stream()
                                .filter(c -> c != ctx.source() && c.zone().isOnField() && c.zone() != ZoneType.OVERLAY)
                                .toList().forEach(ctx::returnToHand)),
                on("triverr_hand", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            List<CardInstance> theirs = ctx.state().player(ctx.opponent()).hand();
                            if (!theirs.isEmpty()) ctx.sendToGraveyard(theirs.get(ctx.randomIndex(theirs.size())));
                        }),
                on("triverr_heir", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.MONSTER_ZONE && m.to() == ZoneType.GRAVEYARD
                                && ctx.materialsWhenItLeftTheField(ctx.source()) > 0)
                        .condition(NechScriptsE::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && tellar(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
    }

    // ------------------------------------------------------------------ Yang Zing

    /** « When this card you control is destroyed by battle or card effect and sent to your Graveyard: … » */
    private static EffectDefinition.Builder heir(TriFilter found, BattlePosition position) {
        return on("grave_heir", TRIGGER).optional().canMissTiming().hardOncePerTurn().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.source().owner == ctx.controller()
                        && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller()
                        && ctx.destroyedOnFieldThisTurn(ctx.source()) && room(ctx) && !deckMonsters(ctx, c -> found.test(ctx, c)).isEmpty())
                .resolve(ctx -> summonFromDeck(ctx, deckMonsters(ctx, c -> found.test(ctx, c)), position));
    }

    private interface TriFilter { boolean test(EffectContext ctx, CardInstance c); }

    private static boolean mainOrBattle(EffectContext ctx) {
        Phase p = ctx.state().phase();
        return p == Phase.MAIN1 || p == Phase.MAIN2 || p == Phase.BATTLE;
    }

    /** Synchros de l'Extra Deck Invocables avec des Matériels qui passent {@code allowed}. */
    private static List<CardInstance> synchros(EffectContext ctx, Predicate<CardInstance> synchro, Predicate<List<CardInstance>> allowed) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO && synchro.test(c)
                        && ctx.synchroMaterialSets(c).stream().anyMatch(allowed)).toList();
    }

    private static void synchroNow(EffectContext ctx, Predicate<CardInstance> synchro, Predicate<List<CardInstance>> allowed) {
        List<CardInstance> options = synchros(ctx, synchro, allowed);
        if (options.isEmpty()) return;
        CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        List<List<CardInstance>> sets = new ArrayList<>(ctx.synchroMaterialSets(m).stream().filter(allowed).toList());
        List<CardInstance> chosen = new ArrayList<>();
        while (sets.stream().noneMatch(s -> s.size() == chosen.size())) {
            var next = sets.stream().flatMap(List::stream).distinct().filter(c -> !chosen.contains(c)).toList();
            CardInstance pick = next.size() == 1 ? next.getFirst() : ctx.select("ygocraft.select.synchro_material", next, 1, 1).getFirst();
            chosen.add(pick);
            sets.removeIf(s -> !s.contains(pick));
        }
        ctx.synchroSummon(m, chosen, ctx.choosePosition(m));
    }

    private static List<CardInstance> spread(EffectContext ctx) {
        return deckMonsters(ctx, c -> yangZing(c) && c.data.monster().atk() == 0
                && deck(ctx).stream().anyMatch(d -> d != c && zeroDef(ctx, d)));
    }

    private static boolean zeroDef(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && yangZing(c) && c.data.monster().def() == 0 && ctx.canBeSpecialSummoned(c);
    }

    private static void yangZings(CardScriptRegistry r) {
        // Taotie, Shadow of the Yang Zing
        Predicate<List<CardInstance>> only = s -> s.stream().allMatch(c -> up(c) && yangZing(c));
        add(r, 99946920L,
                heir((ctx, c) -> yangZing(c) && !Filters.hasName(c, "Taotie, Shadow of the Yang Zing"), BattlePosition.FACE_UP_DEFENSE),
                on("yang_synchro", QUICK).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() == ctx.opponent() && mainOrBattle(ctx)
                                && !synchros(ctx, c -> true, s -> only.test(s) && s.stream().allMatch(c -> c.controller() == ctx.controller())).isEmpty())
                        .resolve(ctx -> synchroNow(ctx, c -> true,
                                s -> only.test(s) && s.stream().allMatch(c -> c.controller() == ctx.controller()))),
                rule("gift", RestrictionKind.SYNCHRO_CONTROL_LOCKED, Filters.self()));

        // Jiaotu, Darkness of the Yang Zing — « 1 effet de Jiaotu par tour » : les deux clés partagent « grave_heir ».
        add(r, 25935625L,
                heir((ctx, c) -> yangZing(c) && !Filters.hasName(c, "Jiaotu, Darkness of the Yang Zing"), BattlePosition.FACE_UP_ATTACK),
                on("heir#swarm", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).monsters().size() == 1
                                && ctx.state().player(ctx.controller()).roomForMonster(-1) && !spread(ctx).isEmpty())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost",
                                ctx -> hand(ctx).stream().filter(c -> yangZing(c)).toList(), 2,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> {
                            if (!ctx.state().player(ctx.controller()).roomForMonster(-1) || spread(ctx).isEmpty()) return;
                            CardInstance first = ctx.select("ygocraft.select.special_summon", spread(ctx), 1, 1).getFirst();
                            CardInstance second = ctx.select("ygocraft.select.special_summon",
                                    deck(ctx).stream().filter(c -> c != first && zeroDef(ctx, c)).toList(), 1, 1).getFirst();
                            for (CardInstance c : List.of(first, second)) {
                                if (!ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) continue;
                                int uid = c.uid, incarnation = c.incarnation();
                                ctx.atEndPhase(later -> {
                                    CardInstance m = later.state().card(uid);
                                    if (m != null && m.incarnation() == incarnation && m.zone() == ZoneType.MONSTER_ZONE) later.banish(m);
                                });
                            }
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Yazi, Evil of the Yang Zing
        add(r, 43202238L,
                rule("untargetable", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, Filters.self()),
                on("yazi_destroy", IGNITION).hardOncePerTurn()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.oneEach((ctx, c) -> up(c) && c.controller() == ctx.controller() && yangZing(c),
                                (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY && c.controller() == ctx.opponent()))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())),
                heir((ctx, c) -> ctx.race(c) == MonsterRace.WYRM, BattlePosition.FACE_UP_DEFENSE));

        // Yang Zing Brutality
        add(r, 67249508L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION && brawler(ctx) != null)
                .resolve(ctx -> {
                    CardInstance m = brawler(ctx);
                    if (m == null) return;
                    ctx.modifyStatsUntil(m, 2 * ctx.originalAtk(m) - ctx.effectiveAtk(m), 2 * ctx.originalDef(m) - ctx.effectiveDef(m),
                            EffectContext.Until.END_OF_DAMAGE_CALCULATION);
                    int uid = m.uid, incarnation = m.incarnation();
                    ctx.watchEvents(ctx.state().turnNumber(), (c, e) -> {
                        if (!(e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END)) return false;
                        c.applyOutsideChain(x -> {
                            CardInstance doomed = x.state().card(uid);
                            if (doomed != null && doomed.incarnation() == incarnation && doomed.zone() == ZoneType.MONSTER_ZONE) x.destroy(doomed);
                        });
                        return true;
                    });
                }));
    }

    /** Votre « Yang Zing » face recto qui combat un monstre adverse, ou null. */
    private static CardInstance brawler(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        if (!up(a) || !up(d)) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : d;
        return mine.controller() == ctx.controller() && (mine == a ? d : a).controller() == ctx.opponent() && yangZing(mine) ? mine : null;
    }

    // ------------------------------------------------------------------ Noble Knight et Naturia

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

    private static List<CardInstance> nobleXyz(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(x -> x.data.isMonster() && x.data.monster().isXyz() && noble(x) && !xyzSets(ctx, x).isEmpty()).toList();
    }

    private static EffectDefinition.Builder merlinGrave(String key, Predicate<EffectContext> can, java.util.function.Consumer<EffectContext> summon) {
        return on(key, QUICK).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard() && can.test(ctx))
                .cost(Cost.banishing(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                .resolve(summon::accept);
    }

    private static boolean earth(EffectContext ctx, CardInstance c, MonsterRace race) {
        return ctx.hasAttribute(c, Attribute.EARTH) && ctx.race(c) == race;
    }

    private static EffectDefinition.Builder tree(String key, MonsterRace paid, MonsterRace summoned) {
        Predicate<CardInstance> fits = c -> c.data.monster().race() == summoned && c.data.monster().attribute() == Attribute.EARTH
                && c.data.monster().level() <= 4;
        return on(key, QUICK).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && !deckMonsters(ctx, fits).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> earth(ctx, c, paid)).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) summonFromDeck(ctx, deckMonsters(ctx, fits), null);
                });
    }

    private static void nobleAndNaturia(CardScriptRegistry r) {
        // Merlin
        add(r, 3580032L,
                on("merlin_call", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.specialSummonsThisTurn(ctx.controller()).stream()
                                .allMatch(d -> d.name().contains("Noble Knight") || d.name().contains("Ignoble Knight"))
                                && !deckMonsters(ctx, NechScriptsE::noble).isEmpty())
                        .cost(Cost.tributing(Cost.of(ctx -> ctx.canBeTributed(ctx.source()), ctx -> {
                            ctx.tribute(ctx.source());
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (x, c) -> c.data.isMonster() && !noble(c));
                        })))
                        .resolve(ctx -> summonFromDeck(ctx, deckMonsters(ctx, NechScriptsE::noble), null)),
                merlinGrave("grave_synchro", ctx -> !synchros(ctx, NechScriptsE::noble, s -> true).isEmpty(),
                        ctx -> synchroNow(ctx, NechScriptsE::noble, s -> true)),
                merlinGrave("grave_xyz", ctx -> !nobleXyz(ctx).isEmpty(), ctx -> {
                    List<CardInstance> options = nobleXyz(ctx);
                    if (options.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    List<List<CardInstance>> sets = new ArrayList<>(xyzSets(ctx, x));
                    List<CardInstance> chosen = new ArrayList<>();
                    while (true) {
                        boolean exact = sets.stream().anyMatch(s -> s.size() == chosen.size());
                        List<CardInstance> next = sets.stream().flatMap(List::stream).distinct().filter(c -> !chosen.contains(c)).toList();
                        if (next.isEmpty()) break;
                        List<CardInstance> picked = next.size() == 1 && !exact ? next
                                : ctx.select("ygocraft.select.xyz_material", next, exact ? 0 : 1, 1);
                        if (picked.isEmpty()) break;
                        chosen.add(picked.getFirst());
                        sets.removeIf(s -> !s.contains(picked.getFirst()));
                    }
                    ctx.xyzSummon(x, chosen, ctx.choosePosition(x));
                }));

        // Naturia Sacred Tree
        add(r, 3734202L,
                on("activate", CARD_ACTIVATION),
                tree("tree#plant", MonsterRace.INSECT, MonsterRace.PLANT),
                tree("tree#insect", MonsterRace.PLANT, MonsterRace.INSECT),
                on("tree_search", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx).stream().filter(c -> Filters.isArchetype(c, "Naturia")
                                    && !Filters.hasName(c, "Naturia Sacred Tree")).toList();
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    // ------------------------------------------------------------------ le reste

    private static boolean ritual(CardInstance c) {
        return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.RITUAL
                || c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.RITUAL;
    }

    private static boolean zw(CardInstance c) { return c.data.name().contains("ZW -"); }        // « SZW - » en est un aussi

    private static boolean utopia(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, "Utopia");
    }

    private static void others(CardScriptRegistry r) {
        // SZW - Fenrir Sword
        add(r, 12927849L,
                on("revive_zw", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .condition(NechScriptsE::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                                && c.equippedToUid() != null && c.data.isMonster() && zw(c)
                                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("equip_hand", IGNITION).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, NechScriptsE::utopia))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() != ZoneType.HAND) return;
                            if (ctx.isStillValidTarget(t) && utopia(ctx, t) && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                                ctx.equipFromHand(ctx.source(), t, 0, 0);
                            else ctx.sendToGraveyard(ctx.source());
                        }),
                on("retrieve_zw", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance holder = ctx.equippedMonster(ctx.source());
                            if (holder == null || !(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == holder.uid) return false;
                            CardInstance dead = ctx.state().card(d.uid());
                            return dead != null && dead.zone() == ZoneType.GRAVEYARD && dead.data.isMonster()
                                    && ctx.controllerWhenItLeftTheField(dead) == ctx.opponent()
                                    && ctx.foughtInLastBattle(holder) && ctx.foughtInLastBattle(dead);
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && zw(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Herald of the Arc Light
        add(r, 79606837L,
                rule("exile", RestrictionKind.BANISH_INSTEAD,
                        (ctx, c) -> (c.zone() == ZoneType.HAND || c.zone() == ZoneType.DECK) && c.data.isMonster()),
                on("herald_negate", QUICK).speed(SpellSpeed.TWO).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null
                                && (ctx.respondingTo().effect().type() == CARD_ACTIVATION
                                // un monstre équipé qui s'active en Zone Magie & Piège est un effet de Magie
                                || ctx.respondingTo().source().data.isMonster() && ctx.activationZone(ctx.respondingTo()) != ZoneType.SPELL_TRAP_ZONE))
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link != null && ctx.negateActivationOnly(link)) ctx.destroyAnywhere(link.source());
                        }),
                on("herald_search", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> deck(ctx).stream().anyMatch(c -> ritual(c)))
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx).stream().filter(c -> ritual(c)).toList();
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Punch-in-the-Box
        add(r, 31077447L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                        && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared)
                        && ctx.state().player(ctx.opponent()).monsters().size() >= 2)
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.negateAttack()) return;
                    List<CardInstance> others = ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c != t).toList();
                    if (others.isEmpty()) return;
                    CardInstance sent = ctx.select("ygocraft.select.send_to_graveyard", others, 1, 1).getFirst();
                    ctx.sendToGraveyard(sent);
                    if (sent.zone() != ZoneType.GRAVEYARD || !up(t)) return;
                    int lost = Math.max(sent.data.monster().atk(), sent.data.monster().def());
                    ctx.then();
                    ctx.modifyStats(t, -Math.max(0, lost), 0);
                }));

        // Night Dragolich
        CardFilter chained = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.race(c) != MonsterRace.WYRM
                && (ctx.arrivedFrom(c) == ZoneType.DECK || ctx.arrivedFrom(c) == ZoneType.EXTRA_DECK);
        add(r, 88724332L,
                rule("dragolich_stance", RestrictionKind.FORCED_DEFENSE, chained),
                rule("dragolich_def", RestrictionKind.LOSES_ORIGINAL_DEF, chained));

        // Dark Rebellion Xyz Dragon — 2 monstres de Niveau 4
        add(r, 16195942L, on("rebellion", IGNITION)
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(2))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.effectiveAtk(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), me = ctx.source();
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int half = (ctx.effectiveAtk(t) + 1) / 2;
                    ctx.setFinalAtk(t, half);
                    if (up(me) && ctx.effectiveAtk(t) == half) ctx.modifyStats(me, half, 0);
                }));

        // Shogi Lance
        CardFilter warrior3 = (ctx, c) -> c != ctx.source() && up(c) && c.controller() == ctx.controller()
                && ctx.race(c) == MonsterRace.BEAST_WARRIOR && ctx.level(c) == 3;
        add(r, 32476434L, on("shogi", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, warrior3))
                .resolve(ctx -> {
                    CardInstance me = ctx.source(), t = ctx.target(0);
                    if (!up(me) || !ctx.isStillValidTarget(t) || !up(t)) return;
                    int sum = ctx.level(me) + ctx.level(t);
                    ctx.setCardCounter(me, com.ygocraft.engine.DuelEngine.LEVEL_FIXED_KEY, sum);
                    ctx.setCardCounter(t, com.ygocraft.engine.DuelEngine.LEVEL_FIXED_KEY, sum);
                }));

        // Unmasked Dragon
        Predicate<CardInstance> small = c -> c.data.monster().race() == MonsterRace.WYRM && c.data.monster().def() <= 1500;
        add(r, 24218047L, on("unmask", TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> room(ctx) && !deckMonsters(ctx, small).isEmpty())
                .resolve(ctx -> summonFromDeck(ctx, deckMonsters(ctx, small), null)));
    }
}
