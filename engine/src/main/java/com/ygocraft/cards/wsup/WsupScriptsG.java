package com.ygocraft.cards.wsup;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.CostChoice;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.card.SpellSpeed;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** World Superstars, lot G. */
final class WsupScriptsG {
    private WsupScriptsG() {}

    private static final long CLOUDRAGON = 9260791L, SCEPTER = 38331564L;
    private static final List<String> YES_NO = List.of("ygocraft.option.yes", "ygocraft.option.no");

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean arch(CardInstance c, String a) { return Filters.isArchetype(c, a); }
    private static boolean xyz(CardInstance c) { return c.data.isMonster() && c.data.monster().isXyz(); }
    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }
    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }
    private static List<CardInstance> monsters(EffectContext ctx, int p) { return ctx.state().player(p).monsters(); }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> p) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> p.test(c) && ctx.addable(c)).toList();
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static void summonOne(EffectContext ctx, List<CardInstance> from) {
        if (from.isEmpty() || !room(ctx)) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", from, 1, 1).getFirst();
        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && List.of(types).contains(s.type());
    }

    private static boolean specialSummonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial();
    }

    private static boolean tookDamage(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage d && d.player() == ctx.controller() && d.amount() > 0
                || e instanceof DuelEvent.EffectDamage f && f.player() == ctx.controller() && f.amount() > 0;
    }

    static void register(CardScriptRegistry r) {
        galaxy(r);
        boxersAndHeroes(r);
        seraphs(r);
        numbers(r);
    }

    // ------------------------------------------------------------------ Galaxy

    private static List<CardInstance> galaxyEyes(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.hand().stream(), p.graveyard().stream())
                .filter(c -> c.data.isMonster() && arch(c, "Galaxy-Eyes") && c.data.id() != CLOUDRAGON && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean hasUp(EffectContext ctx, int p, java.util.function.Predicate<CardInstance> f) {
        return monsters(ctx, p).stream().anyMatch(c -> c.isFaceUp() && f.test(c));
    }

    /** « Spell/Trap Card activations and monster effects » adverses, encore annulables, sous ce maillon. */
    private static boolean negatableByTachyon(EffectContext ctx, ChainLink l) {
        return l.controller() != ctx.controller()
                && (l.effect().type() == EffectType.CARD_ACTIVATION || l.source().data.isMonster());
    }

    private static void galaxy(CardScriptRegistry r) {
        // Galaxy-Eyes Cloudragon
        add(r, 9260791L,
                on("cloud", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && !galaxyEyes(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> summonOne(ctx, galaxyEyes(ctx))),
                on("grave_cloud", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.usedOncePerDuel("cloudragon"))
                        .cost(Cost.of(ctx -> !ctx.usedOncePerDuel("cloudragon"), ctx -> ctx.markUsedOncePerDuel("cloudragon")))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && xyz(c) && arch(c, "Galaxy-Eyes")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t) && up(t)) ctx.attachMaterial(ctx.source(), t);
                        }));

        // Galaxy Soldier
        add(r, 46659709L,
                on("soldier", EffectType.IGNITION).fromHand().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx)
                                && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost", ctx -> hand(ctx).stream()
                                        .filter(c -> c != ctx.source() && c.data.isMonster() && c.data.monster().attribute() == Attribute.LIGHT).toList(), 1,
                                (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst()))))
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (s.zone() == ZoneType.HAND && room(ctx)) ctx.specialSummon(s, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("recruit", EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn()
                        .when(WsupScriptsG::specialSummonedSelf)
                        .condition(ctx -> !deck(ctx, c -> c.data.isMonster() && arch(c, "Galaxy")).isEmpty())
                        .resolve(ctx -> search(ctx, deck(ctx, c -> c.data.isMonster() && arch(c, "Galaxy")))));

        // Photon Stream of Destruction
        add(r, 72044448L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> hasUp(ctx, ctx.controller(), c -> arch(c, "Galaxy-Eyes")) && ctx.canBanish()
                        && (ctx.state().turnPlayer() == ctx.controller() || ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && Filters.hasName(c, "Galaxy-Eyes Photon Dragon"))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }));

        // Tachyon Transmigration
        add(r, 8038143L, on("activate", EffectType.CARD_ACTIVATION).speed(SpellSpeed.THREE).allowedInDamageStep().fromHand()
                .condition(ctx -> hasUp(ctx, ctx.controller(), c -> arch(c, "Galaxy-Eyes"))
                        && (ctx.source().zone() != ZoneType.HAND || hasUp(ctx, ctx.controller(), c -> arch(c, "Galaxy-Eyes Tachyon Dragon")))
                        && ctx.state().chain().links().stream().anyMatch(l -> negatableByTachyon(ctx, l)))
                .resolve(ctx -> {
                    int mine = ctx.resolvingLink() == null ? Integer.MAX_VALUE : ctx.resolvingLink().number();
                    List<ChainLink> below = new ArrayList<>(ctx.state().chain().links().stream()
                            .filter(l -> l.number() < mine && negatableByTachyon(ctx, l)).toList());
                    java.util.Collections.reverse(below);
                    List<CardInstance> back = new ArrayList<>();
                    for (ChainLink l : below) {
                        if (!ctx.negateActivationOnly(l)) continue;
                        CardInstance c = ctx.sourceStillThere(l);
                        if (c != null && c.zone().isOnField() && !back.contains(c)) back.add(c);
                    }
                    back.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                }));
    }

    // ------------------------------------------------------------------ Battlin' Boxers et Heroic

    private static List<CardInstance> boxers(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.hand().stream(), p.graveyard().stream())
                .filter(c -> c.data.isMonster() && arch(c, "Battlin' Boxer")).toList();
    }

    private static boolean lowBoxer(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && arch(c, "Battlin' Boxer")
                && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c);
    }

    private static boolean heroic(CardInstance c) { return arch(c, "Heroic"); }

    private static List<CardInstance> heroicMonsters(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && heroic(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void boxersAndHeroes(CardScriptRegistry r) {
        // Number 79: Battlin' Boxer Nova Kaiser
        add(r, 71921856L,
                on("kaiser_attach", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !boxers(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = boxers(ctx);
                            if (!up(ctx.source()) || found.isEmpty()) return;
                            ctx.attachMaterial(ctx.select("ygocraft.select.attach_material", found, 1, 1).getFirst(), ctx.source());
                        }),
                on("kaiser_atk", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 100 * ctx.source().overlayUnits().size(), ctx -> 0),
                on("kaiser_revive", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedBy(ctx.source()) == ctx.opponent()
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner
                                && ctx.materialsWhenItLeftTheField(ctx.source()) > 0)
                        .condition(ctx -> room(ctx))
                        .target(new Targeting(1, 5, WsupScriptsG::lowBoxer, (ctx, picked) -> picked.size() <= Math.min(
                                ctx.materialsWhenItLeftTheField(ctx.source()),
                                (int) java.util.stream.IntStream.range(0, 5).filter(i -> ctx.state().player(ctx.controller()).monsterZone(i) == null).count())))
                        .resolve(ctx -> {
                            for (int i = 0; i < ctx.targets().size(); i++) {
                                CardInstance t = ctx.target(i);
                                if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD && room(ctx))
                                    ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                            }
                        }));

        // Heroic Challenger - Assault Halberd
        add(r, 65848811L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> monsters(ctx, ctx.controller()).isEmpty()
                        && !monsters(ctx, ctx.opponent()).isEmpty()),
                rule("pierce", RestrictionKind.PIERCING, Filters.self()),
                on("halberd", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.sourceUid() == ctx.source().uid
                                && d.player() == ctx.opponent() && d.amount() > 0)
                        .condition(ctx -> !deck(ctx, WsupScriptsG::heroic).isEmpty())
                        .resolve(ctx -> search(ctx, deck(ctx, WsupScriptsG::heroic))));

        // Heroic Challenger - Thousand Blades
        add(r, 1833916L,
                on("blades", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.source().position().isAttack() && room(ctx) && !heroicMonsters(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> hand(ctx).stream().filter(WsupScriptsG::heroic).toList(), 1,
                                (ctx, chosen) -> ctx.discard(chosen.getFirst())))
                        .resolve(ctx -> {
                            var found = heroicMonsters(ctx);
                            boolean summoned = false;
                            if (!found.isEmpty() && room(ctx)) {
                                CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                                summoned = ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                                ctx.shuffleDeck(ctx.controller());
                            }
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (x, c) -> !heroic(c));
                            if (summoned && up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("grave_blades", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && tookDamage(ctx, e))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx)
                                && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_ATTACK))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                                ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }));
    }

    // ------------------------------------------------------------------ Star Seraph

    private static boolean seraph(CardInstance c) { return arch(c, "Star Seraph"); }

    private static List<CardInstance> handSeraphs(EffectContext ctx) {
        return hand(ctx).stream().filter(c -> c.data.isMonster() && seraph(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean otherCardOnField(EffectContext ctx, CardInstance c) { return c.zone().isOnField() && c != ctx.source(); }

    private static void seraphs(CardScriptRegistry r) {
        // Star Seraph Scepter
        add(r, 38331564L, on("scepter_call", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep()
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE) || specialSummonedSelf(ctx, e))
                .condition(ctx -> !deck(ctx, c -> c.data.isMonster() && seraph(c) && c.data.id() != SCEPTER).isEmpty())
                .resolve(ctx -> search(ctx, deck(ctx, c -> c.data.isMonster() && seraph(c) && c.data.id() != SCEPTER))),
                on("xyz_gain3_scepter", EffectType.TRIGGER).optional().destroysTargets().destroysSpellTraps(ctx -> true)
                .threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.TARGETED_MONSTER)
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.XYZ))
                .target(Targeting.exactly(1, WsupScriptsG::otherCardOnField))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.destroy(t)) return;
                    if (ctx.state().player(ctx.controller()).deck().isEmpty()) return;
                    if (ctx.chooseOption(ctx.controller(), "ygocraft.select.draw_one", YES_NO) == 0) ctx.draw(ctx.controller(), 1);
                }));

        // Star Seraph Scale
        add(r, 64726269L, on("scale_call", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when(WsupScriptsG::specialSummonedSelf)
                .condition(ctx -> room(ctx) && !handSeraphs(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = handSeraphs(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                    var lights = ctx.state().player(ctx.controller()).graveyard().stream()
                            .filter(g -> g.data.isMonster() && g.data.monster().attribute() == Attribute.LIGHT).toList();
                    if (!lights.isEmpty()) ctx.select("ygocraft.select.to_deck_top", lights, 0, 1).forEach(ctx::sendToDeckTop);
                }),
                on("xyz_gain3_scale", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
            CardInstance x = ctx.source();
            if (!(e instanceof DuelEvent.Summoned s) || !s.type().isSpecial() || !up(x) || !xyz(x) || x.overlayUnits().isEmpty()) return;
            CardInstance m = ctx.state().card(s.uid());
            if (m == null || ctx.arrivedFrom(m) != ZoneType.HAND || ctx.cardCounter(x, "scale_turn") == ctx.state().turnNumber()) return;
            ctx.setCardCounter(x, "scale_turn", ctx.state().turnNumber());
            ctx.draw(ctx.controller(), ctx.gainedCopies(x, 64726269L));
        }));

        // Star Seraph Sovereignty
        add(r, 91110378L,
                rule("only_three", RestrictionKind.XYZ_MATERIAL_NEEDS_THREE, Filters.self()),
                on("sovereignty", EffectType.TRIGGER).optional().fromHand().specialSummons().drawsCards()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && e instanceof DuelEvent.Summoned s
                                && s.player() == ctx.controller() && s.type() != SummonType.FLIP
                                && ctx.state().card(s.uid()) != null && seraph(ctx.state().card(s.uid())))
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                                && !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (s.zone() != ZoneType.HAND || !room(ctx) || !ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s))) return;
                            Set<Integer> before = hand(ctx).stream().map(c -> c.uid).collect(java.util.stream.Collectors.toSet());
                            ctx.draw(ctx.controller(), 1);
                            CardInstance d = hand(ctx).stream().filter(c -> !before.contains(c.uid)).findFirst().orElse(null);
                            if (d == null || !d.data.isMonster() || !seraph(d) || !room(ctx) || !ctx.canBeSpecialSummoned(d)) return;
                            if (ctx.chooseOption(ctx.controller(), "ygocraft.select.summon_drawn", YES_NO) == 0)
                                ctx.specialSummon(d, ctx.controller(), ctx.choosePosition(d));
                        }));
    }

    // ------------------------------------------------------------------ Numbers et le reste

    private static boolean number(CardInstance c) { return xyz(c) && c.data.name().startsWith("Number"); }

    private static List<CardInstance> numbersOnField(EffectContext ctx) {
        return java.util.stream.Stream.of(0, 1).flatMap(p -> monsters(ctx, p).stream()).filter(c -> c.isFaceUp() && number(c)).toList();
    }

    private static int units(EffectContext ctx) { return ctx.source().overlayUnits().size(); }

    private static void numbers(CardScriptRegistry r) {
        // Numeral Hunter
        add(r, 37115973L,
                on("hunt", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                        .resolve(ctx -> numbersOnField(ctx).forEach(ctx::returnToHand)),
                rule("no_numbers", RestrictionKind.SPECIAL_SUMMON_BLOCKED, (ctx, c) -> number(c)),
                rule("steady", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                    if (c != ctx.source()) return false;
                    CardInstance foe = ctx.attacker() == c ? ctx.attackTarget() : ctx.attacker();
                    return foe != null && xyz(foe);
                }),
                rule("xyz_proof", RestrictionKind.UNAFFECTED_BY_XYZ_MONSTERS, Filters.self()));

        // Number 86: Heroic Champion - Rhongomyniad
        add(r, 63504681L,
                on("decay", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.opponent() && up(ctx.source()) && units(ctx) > 0)
                        .resolve(ctx -> { if (up(ctx.source()) && units(ctx) > 0) ctx.detachMaterials(ctx.source(), 1); }),
                rule("m1", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source() && units(ctx) >= 1),
                on("m2", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> units(ctx) >= 2 ? 1500 : 0, ctx -> units(ctx) >= 2 ? 1500 : 0),
                rule("m3", RestrictionKind.UNAFFECTED_BY_ALL_OTHER_CARDS_IF, (ctx, c) -> units(ctx) >= 3),
                rule("m4_normal", RestrictionKind.OPPONENT_CANNOT_NORMAL_SUMMON, (ctx, c) -> units(ctx) >= 4),
                rule("m4_special", RestrictionKind.OPPONENT_SPECIAL_SUMMON_BLOCKED, (ctx, c) -> units(ctx) >= 4),
                on("m5", EffectType.IGNITION).oncePerTurn()
                        .destroysSpellTraps(ctx -> true).threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && units(ctx) >= 5 && !opponentCards(ctx).isEmpty())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroyAll(opponentCards(ctx)); }));

        // Number F0: Utopic Future
        add(r, 65305468L,
                rule("steady", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                rule("no_damage", RestrictionKind.NO_BATTLE_DAMAGE_EITHER_PLAYER_IN_ITS_BATTLES, (ctx, c) -> c == ctx.source()),
                rule("shield", RestrictionKind.MAY_DETACH_INSTEAD, Filters.self()),
                on("future", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && foe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance t = foe(ctx);
                            if (t != null) ctx.takeControl(t, EffectContext.Until.END_OF_BATTLE_PHASE);
                        }));

        // The Door of Destiny
        MonsterData door = new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.LIGHT, MonsterRace.FIEND, 1, 0, 0,
                0, 0, Set.of(), 0, List.of(), 0);
        add(r, 27062594L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> room(ctx) && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                                && ctx.attackTarget() == null && com.ygocraft.cards.mrd.MrdScripts.opponentJustAttacked(ctx))
                        .resolve(ctx -> {
                            if (!ctx.negateAttack() || !room(ctx)) return;
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.SPELL_TRAP_ZONE) ctx.specialSummonAsTrapMonster(door, ctx.choosePosition(self));
                        }),
                on("door_burn", EffectType.TRIGGER).optional().oncePerTurn().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()) && ctx.source().isTrapMonster())
                        .condition(ctx -> up(ctx.source()))
                        .cost(utopiaBanish())
                        .resolve(ctx -> {
                            int before = ctx.state().player(ctx.opponent()).lifePoints();
                            ctx.inflictDamage(ctx.opponent(), 500 * ctx.costValue());
                            int taken = before - ctx.state().player(ctx.opponent()).lifePoints();
                            if (taken > 0 && up(ctx.source())) ctx.modifyStats(ctx.source(), taken, 0);
                        }));
    }

    private static List<CardInstance> opponentCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList();
    }

    /** Le monstre adverse que cette carte vient de combattre, encore sur le Terrain. */
    private static CardInstance foe(EffectContext ctx) {
        CardInstance me = ctx.source();
        if (!up(me)) return null;
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        CardInstance other = a == me ? d : d == me ? a : null;
        return other != null && other.zone() == ZoneType.MONSTER_ZONE && other.controller() == ctx.opponent() ? other : null;
    }

    /** « Banish any number of "Utopia" monsters with different names from your Graveyard. » */
    private static Cost utopiaBanish() {
        java.util.function.Function<EffectContext, List<CardInstance>> utopia = ctx -> ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isMonster() && arch(c, "Utopia")).toList();
        Cost many = Cost.chooseUpTo("ygocraft.select.banish_cost", utopia, 5, (ctx, chosen) -> {
            chosen.forEach(ctx::banish);
            ctx.setCostValue(chosen.size());
        });
        return new Cost() {
            public boolean canPay(EffectContext ctx) { return ctx.canBanishFromGraveyard() && many.canPay(ctx); }
            public void pay(EffectContext ctx) { many.pay(ctx); }
            public CostChoice choice(EffectContext ctx) {
                CostChoice c = many.choice(ctx);
                return new CostChoice("ygocraft.select.banish_cost", c.candidates(), 1,
                        (int) c.candidates().stream().map(x -> x.data.name()).distinct().count());
            }
            public boolean chosenAllowed(EffectContext ctx, List<CardInstance> chosen) {
                return chosen.stream().map(x -> x.data.name()).distinct().count() == chosen.size();
            }
            public void pay(EffectContext ctx, List<CardInstance> chosen) { many.pay(ctx, chosen); }
        };
    }
}
