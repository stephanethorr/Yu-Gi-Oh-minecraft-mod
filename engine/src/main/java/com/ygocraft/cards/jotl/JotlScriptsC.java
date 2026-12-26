package com.ygocraft.cards.jotl;

import com.ygocraft.cards.ltgy.LtgyScriptsA;
import com.ygocraft.cards.sovr.SovrScriptsD;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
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

import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

import static com.ygocraft.engine.effect.EffectType.*;

/** Judgment of the Light, lot C : Mecha Phantom Beast, Fire Fist, Star Seraph, divers. */
final class JotlScriptsC {
    private JotlScriptsC() {}

    static void register(CardScriptRegistry r) {
        phantomBeasts(r);
        fireFist(r);
        seraphs(r);
        others(r);
    }

    // ---- aides ----

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static List<CardInstance> mine(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static int freeZones(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return (int) java.util.stream.IntStream.range(0, 5).filter(p::monsterZoneUsable).count();
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean faceUpOnField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && List.of(types).contains(s.type());
    }

    private static boolean summonedSpecially(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial();
    }

    /** « If this card is sent to the GY for the Synchro Summon of a … monster ». */
    private static boolean synchroMaterialOf(EffectContext ctx, DuelEvent e, Predicate<CardInstance> synchro) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
        CardInstance m = ctx.state().card(s.uid());
        return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source()) && synchro.test(m);
    }

    /** Invoque 1 « {@code filtre} » depuis ces cartes, choisi à la résolution. */
    private static void summonOne(EffectContext ctx, List<CardInstance> from) {
        if (from.isEmpty() || freeZones(ctx) < 1) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", from, 1, 1).getFirst();
        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    // ------------------------------------------------------------------ Mecha Phantom Beast

    private static final String BEAST = "Mecha Phantom Beast";

    private static boolean beast(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, BEAST); }

    private static boolean controlsToken(EffectContext ctx) { return mine(ctx).stream().anyMatch(CardInstance::isToken); }

    private static List<CardInstance> tokens(EffectContext ctx) {
        return mine(ctx).stream().filter(c -> c.isToken() && ctx.canBeTributed(c)).toList();
    }

    private static void token(EffectContext ctx) {
        ctx.specialSummonToken(LtgyScriptsA.PHANTOM_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
    }

    private static Cost tributeTokens(int n) {
        return Cost.choose("ygocraft.select.tribute_cost", JotlScriptsC::tokens, n, (ctx, chosen) -> chosen.forEach(ctx::tribute));
    }

    private static List<CardInstance> handBeasts(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> beast(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean otherBeast(EffectContext ctx) { return mine(ctx).stream().anyMatch(c -> c != ctx.source() && up(c) && beast(c)); }

    private static void phantomBeasts(CardScriptRegistry r) {
        // Warbluran — 1 effet par tour, une seule fois ce tour (les deux effets partagent la clé).
        LtgyScriptsA.addBeast(r, 31480215L, false,
                on("synchro", TRIGGER).specialSummons()
                        .when((ctx, e) -> !ctx.usedThisTurn("warbluran")
                                && synchroMaterialOf(ctx, e, m -> ctx.race(m) == MonsterRace.MACHINE))
                        .cost(Cost.of(ctx -> !ctx.usedThisTurn("warbluran"), ctx -> ctx.markUsedThisTurn("warbluran")))
                        .resolve(ctx -> {
                            if (freeZones(ctx) > 0) token(ctx);
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (x, c) -> !x.hasAttribute(c, Attribute.WIND));
                        }),
                on("grow", IGNITION)
                        .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("warbluran"))
                        .cost(Cost.choose("ygocraft.select.tribute_cost",
                                ctx -> mine(ctx).stream().filter(c -> c != ctx.source() && c.isFaceUp() && beast(c) && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, chosen) -> {
                                    ctx.markUsedThisTurn("warbluran");
                                    chosen.forEach(ctx::tribute);
                                }))
                        .resolve(ctx -> { if (up(ctx.source())) SovrScriptsD.changeLevel(ctx, ctx.source(), 1); }));

        // Blue Impala — Matériels de la main (hand partner) ; le reste du texte est lu par MaterialRules.
        LtgyScriptsA.addBeast(r, 67489919L, false,
                on("partners", CONTINUOUS).restriction(RestrictionKind.SYNCHRO_NON_TUNERS_FROM_HAND,
                        (ctx, c) -> c.data.monster().frame() == MonsterFrame.SYNCHRO || beast(c)),
                on("grave_token", IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard()
                                && !ctx.state().player(ctx.opponent()).monsters().isEmpty() && mine(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                                ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> { if (freeZones(ctx) > 0) token(ctx); }));

        // Coltwing
        LtgyScriptsA.addBeast(r, 94973028L, true,
                on("spawn", TRIGGER).specialSummons()
                        .when((ctx, e) -> summonedSpecially(ctx, e) && up(ctx.source()))
                        .condition(ctx -> otherBeast(ctx) && freeZones(ctx) >= 2)
                        .resolve(ctx -> {
                            if (!otherBeast(ctx) || freeZones(ctx) < 2) return;
                            token(ctx);
                            token(ctx);
                        }),
                on("purge", IGNITION).oncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .cost(tributeTokens(2))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()).chosenAfterCost())
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroyAndBanish(ctx.target(0)); }));

        // Harrliard
        LtgyScriptsA.addBeast(r, 20368763L, true,
                on("salute", TRIGGER).oncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.TributedForCost t && t.player() == ctx.controller()
                                && t.sourceUid() != ctx.source().uid && up(ctx.source()))
                        .resolve(ctx -> { if (freeZones(ctx) > 0) token(ctx); }),
                on("call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && !handBeasts(ctx).isEmpty())
                        .cost(tributeTokens(1))
                        .resolve(ctx -> summonOne(ctx, handBeasts(ctx))));

        // Aerosguin
        LtgyScriptsA.addBeast(r, 16943770L, true,
                on("recycle", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && freeZones(ctx) > 0)
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> ctx.canBanish() && ctx.canBanishFromGraveyard() ? grave(ctx).stream()
                                        .filter(c -> beast(c) && !Filters.hasName(c, "Mecha Phantom Beast Aerosguin")).toList() : List.<CardInstance>of(),
                                1, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> { if (freeZones(ctx) > 0) token(ctx); }));

        // Concoruda
        add(r, 53451824L,
                on("guard_battle", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c.isToken() && c.controller() == ctx.controller()),
                on("guard_effect", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> c.isToken() && c.controller() == ctx.controller()),
                on("legacy", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance me = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && d.uid() == me.uid && me.zone() == ZoneType.GRAVEYARD
                                    && ctx.controllerWhenItLeftTheField(me) == me.owner && ctx.destroyedBy(me) != me.owner;
                        })
                        .condition(ctx -> !tokens(ctx).isEmpty() && tokens(ctx).size() == mine(ctx).stream().filter(CardInstance::isToken).count()
                                && grave(ctx).stream().anyMatch(c -> lowBeast(ctx, c)))
                        .cost(Cost.of(ctx -> !tokens(ctx).isEmpty(), ctx -> tokens(ctx).forEach(ctx::tribute)))
                        .target(Targeting.exactly(1, JotlScriptsC::lowBeast))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && freeZones(ctx) > 0 && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Vertical Landing
        add(r, 904185L, on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !windFodder(ctx).isEmpty())
                .cost(Cost.chooseUpTo("ygocraft.select.tribute_cost", JotlScriptsC::windFodder,
                        (java.util.function.ToIntFunction<EffectContext>) ctx -> windFodder(ctx).size(), (ctx, chosen) -> {
                            chosen.forEach(ctx::tribute);
                            ctx.setCostValue(chosen.size());
                        }))
                .resolve(ctx -> {
                    int n = ctx.costValue();
                    if (freeZones(ctx) < n) return;
                    for (int i = 0; i < n; i++) token(ctx);
                }));

        // Sonic Boom
        add(r, 93211810L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.controller() && ctx.damageNotYetCalculated())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && beast(c) && !ctx.anotherMonsterAttackedThisTurn(c)))
                .cost(Cost.of(ctx -> true, ctx -> {
                    CardInstance t = ctx.target(0);
                    int uid = t.uid, life = t.incarnation(), me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK,
                            (x, c) -> c.controller() == me && !(c.uid == uid && c.incarnation() == life));
                }))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int uid = t.uid, life = t.incarnation(), me = ctx.controller();
                    CardFilter it = (x, c) -> c.uid == uid && c.incarnation() == life;
                    ctx.setFinalAtkThisTurn(t, 2 * ctx.originalAtk(t));
                    ctx.unaffectedByOtherSpellTrapsThisTurn(t);
                    ctx.restrictThisTurn(RestrictionKind.PIERCING, it);
                    ctx.atNextEndPhase(end -> end.state().player(me).monsters().stream()
                            .filter(c -> c.isFaceUp() && end.race(c) == MonsterRace.MACHINE).toList().forEach(end::destroy));
                }));
    }

    private static boolean lowBeast(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && beast(c) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c);
    }

    /** « Tribute any number of WIND monsters, except Tokens ». */
    private static List<CardInstance> windFodder(EffectContext ctx) {
        return mine(ctx).stream().filter(c -> !c.isToken() && ctx.hasAttribute(c, Attribute.WIND) && ctx.canBeTributed(c)).toList();
    }

    // ------------------------------------------------------------------ Brotherhood of the Fire Fist

    private static boolean fist(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Fire Fist"); }

    private static boolean formation(CardInstance c) { return Filters.isArchetype(c, "Fire Formation"); }

    private static List<CardInstance> myFormations(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).spellTraps().stream().filter(c -> c.isFaceUp() && formation(c)).toList();
    }

    private static List<CardInstance> deck(EffectContext ctx, Predicate<CardInstance> p) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(p).toList();
    }

    private static List<CardInstance> formationSpells(EffectContext ctx) { return deck(ctx, c -> formation(c) && c.data.isSpell()); }

    private static List<CardInstance> formations(EffectContext ctx) { return deck(ctx, c -> formation(c) && (c.data.isSpell() || c.data.isTrap())); }

    private static boolean freeBack(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0; }

    private static void setFromDeck(EffectContext ctx, Function<EffectContext, List<CardInstance>> from) {
        List<CardInstance> found = from.apply(ctx);
        if (found.isEmpty() || !freeBack(ctx)) return;
        ctx.setFromHand(ctx.select("ygocraft.select.set_st_from_deck", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static EffectDefinition.Builder setter(String key, Function<EffectContext, List<CardInstance>> from) {
        return on(key, TRIGGER).optional().condition(ctx -> freeBack(ctx) && !from.apply(ctx).isEmpty())
                .resolve(ctx -> setFromDeck(ctx, from));
    }

    private static List<CardInstance> levelFourFists(EffectContext ctx, String except) {
        return deck(ctx, c -> fist(c) && ctx.level(c) == 4 && !Filters.hasName(c, except) && ctx.canBeSpecialSummoned(c));
    }

    private static EffectDefinition.Builder recruit(String except) {
        return on("recruit", TRIGGER).optional().specialSummons()
                .condition(ctx -> freeZones(ctx) > 0 && !levelFourFists(ctx, except).isEmpty())
                .resolve(ctx -> {
                    summonOne(ctx, levelFourFists(ctx, except));
                    ctx.shuffleDeck(ctx.controller());
                });
    }

    private static void fireFist(CardScriptRegistry r) {
        // Boar (« except for the Synchro Summon of a FIRE monster » : lu par MaterialRules)
        add(r, 66762372L,
                recruit("Brotherhood of the Fire Fist - Boar").allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD),
                setter("forge", JotlScriptsC::formationSpells).oncePerTurn().canMissTiming()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || !s.type().isSpecial() || !up(ctx.source())) return false;
                            CardInstance c = ctx.state().card(s.uid());
                            return c != null && c.owner == ctx.controller() && c.controller() == ctx.controller() && fist(c)
                                    && ctx.triggerEvents().stream().anyMatch(o -> o instanceof DuelEvent.CardMoved m && m.uid() == s.uid()
                                    && m.from() == ZoneType.EXTRA_DECK);
                        }));

        // Caribou
        add(r, 93751476L,
                recruit("Brotherhood of the Fire Fist - Caribou")
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null
                                && ctx.destroyedByEffectThisTurn(ctx.source())),
                setter("antler", JotlScriptsC::formationSpells)
                        .when((ctx, e) -> synchroMaterialOf(ctx, e, JotlScriptsC::fist)));

        // Rooster
        add(r, 30929786L,
                on("crow", TRIGGER).optional().hardOncePerTurn().canMissTiming()
                        .when((ctx, e) -> {
                            if (!summonedSpecially(ctx, e)) return false;
                            CardInstance by = ctx.specialSummonedByEffectOf(ctx.source());
                            return by != null && fist(by);
                        })
                        .condition(ctx -> !deck(ctx, JotlScriptsC::fist).isEmpty())
                        .resolve(ctx -> {
                            var found = deck(ctx, JotlScriptsC::fist);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("swap", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !formations(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.send_to_graveyard", JotlScriptsC::myFormations, 1,
                                (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst())))
                        .resolve(ctx -> setFromDeck(ctx, JotlScriptsC::formations)));

        // Kirin
        add(r, 89856523L,
                setter("herald", JotlScriptsC::formations).canMissTiming()
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO)),
                on("roar", CONTINUOUS).scalingAura((ctx, c) -> up(c) && c.controller() == ctx.opponent(),
                        ctx -> -100 * faceUpSpellTraps(ctx), ctx -> 0));
    }

    private static int faceUpSpellTraps(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        CardInstance field = p.fieldZone();
        return (int) p.spellTraps().stream().filter(c -> c.isFaceUp() && c != field).count() + (field != null && field.isFaceUp() ? 1 : 0);
    }

    // ------------------------------------------------------------------ Star Seraph

    private static boolean seraph(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Star Seraph"); }

    private static List<CardInstance> handSeraphs(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> seraph(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void seraphs(CardScriptRegistry r) {
        // Sword
        add(r, 70668285L, on("edge", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> hand(ctx).stream().filter(JotlScriptsC::seraph).toList(), 1,
                        (ctx, chosen) -> {
                            ctx.setCostValue(ctx.originalAtk(chosen.getFirst()));
                            ctx.sendToGraveyard(chosen.getFirst());
                        }))
                .resolve(ctx -> {
                    if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                }));

        // Sage
        add(r, 44273680L, on("wisdom", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && freeZones(ctx) > 0 && !handSeraphs(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> hand(ctx).stream().filter(c -> c.data.isSpell()).toList(), 1,
                        (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst())))
                .resolve(ctx -> summonOne(ctx, handSeraphs(ctx))));

        // Scout
        add(r, 8875971L, on("call", TRIGGER).optional().specialSummons().canMissTiming()
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                .condition(ctx -> freeZones(ctx) > 0 && !handSeraphs(ctx).isEmpty())
                .resolve(ctx -> summonOne(ctx, handSeraphs(ctx))));
    }

    // ------------------------------------------------------------------ divers

    private static List<CardInstance> horrors(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Umbral Horror")
                && c.data.monster().atk() == 0 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> handBeastWarriors(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.BEAST_WARRIOR).toList();
    }

    private static void others(CardScriptRegistry r) {
        // Umbral Horror Ghoul
        add(r, 7152333L, on("haunt", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && ctx.effectiveAtk(ctx.source()) > 0 && freeZones(ctx) > 0 && !horrors(ctx).isEmpty())
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (!up(me) || ctx.effectiveAtk(me) <= 0) return;
                    var found = horrors(ctx);
                    CardInstance pick = found.isEmpty() || freeZones(ctx) < 1 ? null
                            : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();   // question avant de modifier le duel
                    var position = pick == null ? null : ctx.choosePosition(pick);
                    ctx.modifyStats(me, -ctx.effectiveAtk(me), 0);
                    if (pick != null && ctx.effectiveAtk(me) == 0) ctx.specialSummon(pick, ctx.controller(), position);
                }));

        // Fire Formation - Yoko
        add(r, 36499284L,
                on("activate", CARD_ACTIVATION)
                        .destroysTargets().destroysSpellTraps(ctx -> true)
                        .target(new Targeting(0, 1, (ctx, c) -> faceUpOnField(c) && c.controller() == ctx.opponent()
                                && !handBeastWarriors(ctx).isEmpty()))
                        .resolve(ctx -> {
                            if (ctx.targets().isEmpty() || !ctx.isStillValidTarget(ctx.target(0)) || !faceUpOnField(ctx.source())) return;
                            var fodder = handBeastWarriors(ctx);
                            if (fodder.isEmpty()) return;
                            ctx.discard(ctx.select("ygocraft.select.discard_cost", fodder, 1, 1).getFirst());
                            ctx.destroy(ctx.target(0));
                        }),
                on("rally", CONTINUOUS).aura(new EffectParts.StatAura(
                        (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.BEAST_WARRIOR, 100, 0)));

        // Shapesister
        MonsterData sister = new MonsterData(MonsterFrame.NORMAL, Set.of(MonsterAbility.TUNER), Attribute.EARTH, MonsterRace.FIEND, 2, 0, 0);
        add(r, 92099232L, on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> ctx.specialSummonAsTrapMonster(sister, ctx.choosePosition(ctx.source()))));

        // Silver's Cry
        add(r, 87025064L, on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> freeZones(ctx) > 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().frame() == MonsterFrame.NORMAL && ctx.race(c) == MonsterRace.DRAGON && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && freeZones(ctx) > 0) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));
    }
}
