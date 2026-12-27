package com.ygocraft.cards.lval;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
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
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Legacy of the Valiant, lot G. */
final class LvalScriptsG {
    private LvalScriptsG() {}

    private static final String ASTRAL_FORCE = "Rank-Up-Magic Astral Force";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }
    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }
    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) { r.register(SimpleScript.of(id, effects)); }
    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean onField(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE; }
    private static boolean xyz(CardInstance c) { return c.data.isMonster() && c.data.monster().isXyz(); }
    private static boolean selfSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    static void register(CardScriptRegistry r) {
        photons(r);
        nobleKnights(r);
        xyzCards(r);
        monarchs(r);
        others(r);
    }

    // ------------------------------------------------------------------ Photons

    private static void photons(CardScriptRegistry r) {
        // Photon Chargeman : ATK = double de l'ATK d'origine jusqu'à votre prochaine Standby Phase ; pas d'attaque ce tour.
        add(r, 2618045L, on("charge", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.of(ctx -> ctx.source().attacksThisTurn() == 0, ctx -> {
                    int uid = ctx.source().uid, life = ctx.source().incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.uid == uid && c.incarnation() == life);
                }))
                .resolve(ctx -> {
                    if (up(ctx.source())) ctx.setFinalAtkUntilMyNextStandby(ctx.source(), 2 * ctx.originalAtk(ctx.source()));
                }).build());

        // Paladin of Photon Dragon
        add(r, 85346853L,
                on("galaxy", EffectType.IGNITION).specialSummons()
                        .condition(ctx -> !photonDragons(ctx).isEmpty() && (me(ctx).freeMonsterZone() >= 0 || ctx.source().sequence() < 5))
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> found = photonDragons(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("draw", EffectType.TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                                && c.controller() == ctx.opponent() && c.zone() == ZoneType.GRAVEYARD))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build());

        // Luminous Dragon Ritual : Niveaux exactement 4 (main / Terrain), ou bannie du Cimetière avec des monstres du Cimetière.
        EffectDefinition ritual = MrlScripts.ritualSpell(34834619L, d -> d.id() == 85346853L, true).effects().getFirst();
        add(r, 34834619L, ritual, on("grave_ritual", EffectType.IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard() && ctx.canBanish()
                        && me(ctx).freeMonsterZone() >= 0 && !paladinsInHand(ctx).isEmpty() && levelsReach4(graveLevels(ctx), ctx, 4))
                .cost(Cost.banishing(Cost.of(EffectContext::canBanishFromGraveyard, ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    List<CardInstance> pool = graveLevels(ctx);
                    if (!ctx.canBanishFromGraveyard() || !levelsReach4(pool, ctx, 4)) return;
                    List<CardInstance> picked = List.of();
                    while (picked.stream().mapToInt(ctx::level).sum() != 4)
                        picked = ctx.select("ygocraft.select.ritual_tributes", pool, 1, Math.min(4, pool.size()));
                    picked.forEach(ctx::banish);
                    ctx.andThen(next -> {
                        List<CardInstance> found = paladinsInHand(next);
                        if (found.isEmpty() || me(next).freeMonsterZone() < 0) return;
                        CardInstance c = next.select("ygocraft.select.ritual_monster", found, 1, 1).getFirst();
                        BattlePosition pos = next.choosePosition(c);
                        if (next.ritualSummonWithoutTributes(c)) next.summonedInPosition(c, pos);
                    });
                }).build());
    }

    private static List<CardInstance> photonDragons(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream())
                .filter(c -> Filters.hasName(c, "Galaxy-Eyes Photon Dragon") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> paladinsInHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.id() == 85346853L && ctx.ritualAllowed(c)).toList();
    }

    private static List<CardInstance> graveLevels(EffectContext ctx) {
        return me(ctx).graveyard().stream()
                .filter(c -> c != ctx.source() && c.data.isMonster() && c.data.monster().hasLevel()).toList();
    }

    /** Un sous-ensemble des monstres totalise exactement {@code total} Niveaux. */
    private static boolean levelsReach4(List<CardInstance> pool, EffectContext ctx, int total) {
        Set<Integer> sums = new java.util.HashSet<>(Set.of(0));
        for (CardInstance c : pool)
            for (int s : List.copyOf(sums)) if (s + ctx.level(c) <= total) sums.add(s + ctx.level(c));
        return sums.contains(total);
    }

    // ------------------------------------------------------------------ Chevaliers Nobles

    private static boolean wieldsArms(EffectContext ctx, CardInstance c) {
        return me(ctx).spellTraps().stream().anyMatch(e -> arms(ctx, e, c))
                || ctx.state().player(ctx.opponent()).spellTraps().stream().anyMatch(e -> arms(ctx, e, c));
    }

    private static boolean arms(EffectContext ctx, CardInstance equip, CardInstance monster) {
        return equip.isFaceUp() && equip.data.isSpell() && Filters.isArchetype(equip, "Noble Arms") && ctx.equippedMonster(equip) == monster;
    }

    private static boolean nobleKnight(CardInstance c) {
        return Filters.isArchetype(c, "Noble Knight") || c.data.name().contains("Ignoble Knight");
    }

    private static void nobleKnights(CardScriptRegistry r) {
        // Noble Knight Peredur
        CardFilter armed = (ctx, c) -> c == ctx.source() && wieldsArms(ctx, c);
        add(r, 73359475L,
                rule("dark", RestrictionKind.BECOMES_DARK, armed),
                rule("level", RestrictionKind.LEVEL_PLUS_ONE, armed),
                on("salvage", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                                && m.to() == ZoneType.GRAVEYARD && ctx.equipSpellsWhenItLeftTheField(ctx.source()).stream()
                                .anyMatch(d -> d.name().startsWith("Noble Arms")))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && Filters.isArchetype(c, "Noble Arms")))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
                        }).build());

        // Gwenhwyfar, Queen of Noble Arms
        add(r, 19748583L,
                gwenEquip("grave_equip#hand", ZoneType.HAND).fromHand().build(),
                gwenEquip("grave_equip#grave", ZoneType.GRAVEYARD).build(),
                LobScripts.equipOnlyTo((ctx, c) -> nobleKnight(c)),
                rule("guard", RestrictionKind.OPTIONAL_DESTROYED_INSTEAD_BY_EFFECT, (ctx, c) ->
                        ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.equippedMonster(ctx.source()) == c
                                && ctx.hasAttribute(c, Attribute.LIGHT)),
                on("strike", EffectType.TRIGGER).optional().allowedInDamageStep().destroysTargets()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && darkFoe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = darkFoe(ctx);
                            if (foe == null || !ctx.destroy(foe)) return;
                            ctx.then();
                            ctx.destroy(ctx.source());
                        }).build());
    }

    /** « equip this card from your hand or Graveyard » : une fois par tour pour les deux (clé « grave_equip »). */
    private static EffectDefinition.Builder gwenEquip(String key, ZoneType from) {
        return on(key, EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> ctx.source().zone() == from && me(ctx).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && nobleKnight(c)))
                .resolve(ctx -> {
                    CardInstance me = ctx.source(), t = ctx.target(0);
                    if (me.zone() != from) return;
                    if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller()
                            || !ctx.equipFromHand(me, t, 300, 0)) ctx.sendToGraveyard(me);
                });
    }

    /** Le monstre adverse que combat le porteur DARK de Gwenhwyfar. */
    private static CardInstance darkFoe(EffectContext ctx) {
        if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return null;
        CardInstance host = ctx.equippedMonster(ctx.source()), a = ctx.attacker(), t = ctx.attackTarget();
        if (host == null || !up(host) || !ctx.hasAttribute(host, Attribute.DARK) || a == null || t == null) return null;
        CardInstance foe = a == host ? t : t == host ? a : null;
        return foe != null && onField(foe) && foe.controller() == ctx.opponent() ? foe : null;
    }

    // ------------------------------------------------------------------ Xyz

    private static List<CardInstance> extra(EffectContext ctx, java.util.function.Predicate<CardInstance> which) {
        return me(ctx).extraDeck().stream().filter(which).toList();
    }

    private static List<CardInstance> astralUpgrades(EffectContext ctx, CardInstance base) {
        return extra(ctx, x -> xyz(x) && x.rank() == base.rank() + 2 && x.data.monster().race() == ctx.race(base)
                && x.data.monster().attribute() == ctx.attribute(base) && ctx.rankUpSummonable(x, base));
    }

    private static boolean highestXyz(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && xyz(c)
                && me(ctx).monsters().stream().noneMatch(m -> up(m) && xyz(m) && m.rank() > c.rank());
    }

    private static List<CardInstance> shiftTargets(EffectContext ctx, CardInstance t) {
        return extra(ctx, x -> xyz(x) && x.rank() == t.rank() && x.data.monster().race() == ctx.race(t)
                && x.data.monster().attribute() == ctx.attribute(t) && !x.data.name().equals(t.data.name())
                && summonableOutsideXyz(x));
    }

    /** Invocation hors procédure depuis l'Extra Deck : pas les Xyz « Must (first) be Xyz Summoned » / « Cannot be Special Summoned ». */
    private static boolean summonableOutsideXyz(CardInstance x) {
        String text = x.data.text();
        return !text.contains("be Xyz Summoned") && !text.contains("Cannot be Special Summoned");
    }

    private static List<CardInstance> shiftCosts(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> up(c) && xyz(c) && c.rank() > 0 && ctx.canBeTributed(c)
                && !shiftTargets(ctx, c).isEmpty()).toList();
    }

    private static void xyzCards(CardScriptRegistry r) {
        // Rank-Up-Magic Astral Force
        add(r, 45950291L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> highestXyz(ctx, c) && !astralUpgrades(ctx, c).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller()) return;
                            List<CardInstance> found = astralUpgrades(ctx, t);
                            if (found.isEmpty()) return;
                            CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.rankUpSummon(x, t, ctx.choosePosition(x));
                        }).build(),
                on("grave_back", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.DRAW
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.normalDrawPending()
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !ctx.specialSummonedThisTurn(ctx.controller()))
                        .cost(Cost.of(EffectContext::normalDrawPending, ctx -> {
                            ctx.skipNormalDraw();
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_EXCEPT_SAME_NAME, (c2, c) -> false);
                        }))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source());
                        }).build());

        // Xyz Shift : le Type, l'Attribut et le Rang sont ceux du monstre Sacrifié (lus au coût).
        add(r, 8339504L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !shiftCosts(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute_cost", LvalScriptsG::shiftCosts, 1, (ctx, l) -> {
                    CardInstance t = l.getFirst();
                    ctx.setCardCounter(ctx.source(), "shift_rank", t.rank());
                    ctx.setCardCounter(ctx.source(), "shift_race", ctx.race(t).ordinal());
                    ctx.setCardCounter(ctx.source(), "shift_attribute", ctx.attribute(t).ordinal());
                    ctx.setCardCounter(ctx.source(), "shift_card", t.uid);
                    ctx.tribute(t);
                }))
                .resolve(ctx -> {
                    CardInstance gone = ctx.state().card(ctx.cardCounter(ctx.source(), "shift_card"));
                    int rank = ctx.cardCounter(ctx.source(), "shift_rank");
                    MonsterRace race = MonsterRace.values()[ctx.cardCounter(ctx.source(), "shift_race")];
                    Attribute attribute = Attribute.values()[ctx.cardCounter(ctx.source(), "shift_attribute")];
                    List<CardInstance> found = extra(ctx, x -> xyz(x) && x.rank() == rank && x.data.monster().race() == race
                            && x.data.monster().attribute() == attribute && !x.data.name().equals(gone.data.name())
                            && summonableOutsideXyz(x));
                    if (found.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummonFromExtra(x, ctx.choosePosition(x))) return;
                    if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) ctx.attachMaterial(ctx.source(), x);
                    int life = x.incarnation();
                    ctx.atEndOfTurn(ctx.state().turnNumber(), end -> {
                        if (onField(x) && x.incarnation() == life) end.sendToGraveyard(x);
                    });
                }).build());

        // Downerd Magician (le Xyz par-dessus un Rang 3 ou moins en Main Phase 2 est lu par MaterialRules)
        add(r, 72167543L,
                on("gain", EffectType.CONTINUOUS).scalingAura((ctx, c) -> c == ctx.source(),
                        ctx -> 200 * ctx.source().overlayUnits().size(), ctx -> 0).build(),
                rule("piercing", RestrictionKind.PIERCING, Filters.self()),
                on("spent", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && up(ctx.source()) && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || ctx.source().overlayUnits().isEmpty()) return;
                            List<CardInstance> units = ctx.source().overlayUnits();
                            ctx.detachMaterial(units.size() == 1 ? units.getFirst()
                                    : ctx.select("ygocraft.select.detach_effect", units, 1, 1).getFirst());
                        }).build());
    }

    // ------------------------------------------------------------------ Monarques

    private static boolean tributedSelf(EffectContext ctx, DuelEvent e) {
        return selfSummoned(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.TRIBUTE;
    }

    private static boolean tributedWater(EffectContext ctx) {
        return ctx.tributesOf(ctx.source()).stream().anyMatch(c -> ctx.tributedAttribute(c) == Attribute.WATER);
    }

    private static EffectDefinition blizzard(boolean water) {
        EffectDefinition.Builder b = on(water ? "frost_water" : "frost", EffectType.TRIGGER).optional().destroysTargets()
                .destroysSpellTraps(ctx -> true)
                .when((ctx, e) -> tributedSelf(ctx, e) && tributedWater(ctx) == water)
                .target(Targeting.upTo(3, Filters.spellTrapOnField()))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList()));
        if (water) b.restriction(RestrictionKind.TARGETS_CANNOT_RESPOND, (ctx, c) -> false);
        return b.build();
    }

    private static boolean monarchWay(EffectContext ctx) {
        return up(ctx.source()) && ctx.cardCounter(ctx.source(), "monarch_way") == 1;
    }

    private static void monarchs(CardScriptRegistry r) {
        // Mobius the Mega Monarch
        add(r, 23689697L,
                rule("one_tribute", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> ctx.wasTributeSummoned(c)),
                rule("one_tribute_set", RestrictionKind.MAY_SET_WITH_ONE_TRIBUTE_TOO, (ctx, c) -> false),
                blizzard(false), blizzard(true));

        // The First Monarch
        MonsterData monarch = new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.DARK, MonsterRace.FIEND, 6, 1000, 2400);
        List<Attribute> attributes = Arrays.asList(Attribute.values());
        add(r, 8522996L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            if (ctx.specialSummonAsTrapMonster(monarch, ctx.choosePosition(ctx.source())))
                                ctx.setCardCounter(ctx.source(), "monarch_way", 1);
                        }).build(),
                on("declare", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> selfSummoned(ctx, e) && monarchWay(ctx))
                        .cost(Cost.declaring(Cost.chooseSet("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1,
                                        ctx -> !me(ctx).hand().isEmpty(), (ctx, l) -> true, (ctx, l) -> ctx.discard(l.getFirst())),
                                "ygocraft.select.declare_attribute", ctx -> attributes.stream()
                                        .map(a -> "ygocraft.attribute." + a.name().toLowerCase(Locale.ROOT)).toList()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.changeAttribute(ctx.source(), attributes.get(ctx.costValue()), false);
                            ctx.setCardCounter(ctx.source(), "monarch_declared", 1);
                        }).build(),
                rule("double", RestrictionKind.DOUBLE_TRIBUTE, (ctx, summoned) -> ctx.cardCounter(ctx.source(), "monarch_declared") == 1
                        && ctx.hasAttribute(summoned, ctx.attribute(ctx.source()))),
                rule("lock", RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (ctx, c) -> monarchWay(ctx)
                        && !ctx.hasAttribute(c, ctx.attribute(ctx.source()))));
    }

    // ------------------------------------------------------------------ Divers

    private static boolean effectMonsterUpAttack(EffectContext ctx, CardInstance c) {
        return up(c) && c.position() == BattlePosition.FACE_UP_ATTACK && ctx.isEffectMonster(c);
    }

    private static boolean fromExtra(EffectContext ctx, CardInstance c) { return up(c) && ctx.wasSummonedFromExtra(c); }

    private static void others(CardScriptRegistry r) {
        // Stand-Off
        add(r, 65384188L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(2, LvalScriptsG::effectMonsterUpAttack).withSetRule((ctx, s) ->
                        s.stream().filter(c -> c.controller() == ctx.controller()).count() == 1))
                .resolve(ctx -> {
                    List<CardInstance> t = ctx.targets();
                    if (!t.stream().allMatch(c -> ctx.isStillValidTarget(c) && up(c))) return;
                    boolean both = true;
                    for (CardInstance c : t) {
                        if (ctx.effectsNegated(c)) both = false;
                        else {
                            ctx.negateEffects(c);
                            both &= ctx.effectsNegated(c);
                        }
                    }
                    if (both && t.stream().allMatch(c -> c.position() == BattlePosition.FACE_UP_ATTACK)) ctx.standOff(t.get(0), t.get(1));
                }).build());

        // Alpacaribou, Mystical Beast of the Forest
        Set<MonsterRace> woods = Set.of(MonsterRace.WINGED_BEAST, MonsterRace.INSECT, MonsterRace.PLANT);
        CardFilter attacking = (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.position() == BattlePosition.FACE_UP_ATTACK
                && ctx.source().position() == BattlePosition.FACE_UP_ATTACK && woods.contains(ctx.race(c));
        CardFilter guarding = (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.position() == BattlePosition.FACE_UP_DEFENSE
                && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE && woods.contains(ctx.race(c));
        add(r, 77797992L,
                rule("fierce", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, attacking),
                rule("hidden", RestrictionKind.CANNOT_BE_TARGETED, guarding),
                rule("sheltered", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, guarding));

        // Oath of Companionship
        add(r, 99311109L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.controlCanChange() && me(ctx).monsters().stream().noneMatch(c -> ctx.wasSummonedFromExtra(c)))
                .cost(Cost.of(ctx -> !ctx.specialSummonedThisTurn(ctx.controller()),
                        ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (c2, c) -> false)))
                .target(Targeting.exactly(1, (ctx, c) -> fromExtra(ctx, c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.takeControl(t, EffectContext.Until.END_OF_TURN);
                }).build());

        // Queen Angel of Roses : Invocation (pas la Pose) avec 1 monstre Plante
        add(r, 96470883L,
                rule("one_tribute", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> ctx.race(c) == MonsterRace.PLANT),
                on("thorns", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.step() == null
                                && p.timing() == null && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
                            int low = all.stream().mapToInt(ctx::effectiveAtk).min().orElse(-1);
                            List<CardInstance> weakest = all.stream().filter(c -> ctx.effectiveAtk(c) == low).toList();
                            if (weakest.isEmpty()) return;
                            ctx.destroy(weakest.size() == 1 ? weakest.getFirst()
                                    : ctx.select("ygocraft.select.destroy", weakest, 1, 1).getFirst());
                        }).build());

        // Powered Inzektron
        add(r, 46132282L, on("charged", EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> selfSummoned(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.SYNCHRO)
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (up(me)) {
                        int uid = me.uid, life = me.incarnation();
                        CardFilter self = (c2, c) -> c.uid == uid && c.incarnation() == life;
                        ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, self);
                        ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, self);
                    }
                    ctx.preventAllDamageTo(ctx.controller(), ctx.state().turnNumber());
                }).build());

        // Kalantosa, Mystical Beast of the Forest
        add(r, 97317530L, on("hunt", EffectType.TRIGGER).optional().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                .when((ctx, e) -> {
                    if (!selfSummoned(ctx, e) || !((DuelEvent.Summoned) e).type().isSpecial()) return false;
                    CardInstance by = ctx.specialSummonedByEffectOf(ctx.source());
                    return by != null && by.data.isMonster() && ctx.race(by) == MonsterRace.BEAST;
                })
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());

        // Black Brachios
        add(r, 50896944L, on("tail", EffectType.TRIGGER).optional()
                .when((ctx, e) -> selfSummoned(ctx, e) && (((DuelEvent.Summoned) e).type() == SummonType.NORMAL
                        || ((DuelEvent.Summoned) e).type() == SummonType.TRIBUTE))
                .target(Targeting.exactly(1, (ctx, c) -> onField(c) && c.position() != BattlePosition.FACE_UP_DEFENSE))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.position() != BattlePosition.FACE_UP_DEFENSE)
                        ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                }).build());

        // Gimmick Puppet Shadow Feeler
        add(r, 34620088L,
                rule("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                rule("banished", RestrictionKind.BANISHED_INSTEAD_AS_MATERIAL, Filters.self()),
                on("revive", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.controller()
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.attackTarget() == null
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent())
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD
                                    && ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_ATTACK))
                                ctx.inflictDamage(ctx.controller(), 1000);
                        }).build());
    }
}
