package com.ygocraft.cards.stor;

import com.ygocraft.cards.lod.LodScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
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
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Storm of Ragnarok, lot G : les Six Samouraïs Légendaires et leurs soutiens. */
final class StorScriptsG {
    private StorScriptsG() {}

    /** Compteurs de Bushido : « shown_bushido » ; Gateway of the Six les range sous « shown_counter ». */
    private static final String BUSHIDO = "shown_bushido", GATEWAY = "Gateway of the Six", GATEWAY_COUNTER = "shown_counter";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    // ---- aides ----

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean six(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Six Samurai"); }

    private static List<CardInstance> monsters(EffectContext ctx, int p) { return ctx.state().player(p).monsters(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    /** Vos « Six Samurai » face recto, autres que cette carte. */
    private static Stream<CardInstance> others(EffectContext ctx) {
        return monsters(ctx, ctx.controller()).stream().filter(c -> c != ctx.source() && c.isFaceUp() && six(c));
    }

    /** … et d'un autre nom que la carte source. */
    private static Stream<CardInstance> otherNames(EffectContext ctx) {
        return others(ctx).filter(c -> !Filters.hasName(c, ctx.source().data.name()));
    }

    private static List<CardInstance> handSix(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> six(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean destroysSomething(EffectContext ctx, com.ygocraft.engine.chain.ChainLink link) {
        return link.effect().destroysTargets() || ctx.threatensMonsters(link) || ctx.destroysSpellTrapsOf(link)
                || ctx.threatensTrapsOf(link, ctx.controller());
    }

    // ---- Compteurs de Bushido ----

    private static String bushidoKey(CardInstance c) { return Filters.hasName(c, GATEWAY) ? GATEWAY_COUNTER : BUSHIDO; }

    private static List<CardInstance> fieldCards(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return Stream.concat(p.monsters().stream(), p.spellTraps().stream()).distinct().filter(CardInstance::isFaceUp).toList();
    }

    private static List<CardInstance> bushidoHolders(EffectContext ctx) {
        return fieldCards(ctx).stream().filter(c -> ctx.cardCounter(c, bushidoKey(c)) > 0).toList();
    }

    /** « Cartes où l'on peut placer un Compteur de Bushido » (Daredevil). */
    private static boolean takesBushido(EffectContext ctx, CardInstance c) {
        if (!c.isFaceUp() || !c.zone().isOnField()) return false;
        if (Filters.hasName(c, "Shien's Daredevil")) return ctx.cardCounter(c, BUSHIDO) == 0;
        if (Filters.hasName(c, "Six Samurai United")) return ctx.cardCounter(c, BUSHIDO) < 2;
        return Filters.hasName(c, GATEWAY) || Filters.hasName(c, "Temple of the Six");
    }

    private static boolean normalOrSpecialSix(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() == SummonType.FLIP) return false;
        CardInstance c = ctx.state().card(s.uid());
        return c != null && up(c) && six(c);
    }

    // ---- enregistrement ----

    static void register(CardScriptRegistry r) {
        samurai(r);
        support(r);
        others2(r);
    }

    private static void samurai(CardScriptRegistry r) {
        // Kizan — Special Summon from hand if you control a "Six Samurai" with a different name; +300 with 2+ others.
        card(r, 49721904L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty() && otherNames(ctx).findAny().isPresent()),
                on("boost", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> others(ctx).count() >= 2 ? 300 : 0, ctx -> others(ctx).count() >= 2 ? 300 : 0));

        // Enishi — Quick, once per turn: banish 2 from your GY; return 1 face-up monster to the hand. +500 with 2+ others.
        CardFilter graveSix = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && six(c);
        card(r, 75116619L,
                on("enishi", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && otherNames(ctx).findAny().isPresent()
                                && ctx.banishableGraveyardMonsters(graveSix).size() >= 2)
                        .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> ctx.banishableGraveyardMonsters(graveSix), 2,
                                (ctx, two) -> two.forEach(ctx::banish)))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (otherNames(ctx).findAny().isPresent() && ctx.isStillValidTarget(t) && up(t)) ctx.returnToHand(t);
                        }),
                on("boost", CONTINUOUS).scalingAura(Filters.self(), ctx -> otherNames(ctx).count() >= 2 ? 500 : 0,
                        ctx -> otherNames(ctx).count() >= 2 ? 500 : 0));

        // Kageki — When Normal Summoned: Special Summon a Level 4 or lower "Six Samurai" from hand. +1500 with another name.
        card(r, 2511717L,
                on("kageki", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .condition(ctx -> room(ctx) && handSix(ctx).stream().anyMatch(c -> ctx.levelAtMost(c, 4)))
                        .resolve(ctx -> {
                            List<CardInstance> list = handSix(ctx).stream().filter(c -> ctx.levelAtMost(c, 4)).toList();
                            if (list.isEmpty() || !room(ctx)) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon_hand", list, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                        }),
                on("boost", CONTINUOUS).scalingAura(Filters.self(), ctx -> otherNames(ctx).findAny().isPresent() ? 1500 : 0, ctx -> 0));

        // Shinai — Special Summon from hand with Mizuho. If Tributed on the field: add a "Six Samurai" from your GY.
        CardFilter recover = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && six(c)
                && !Filters.hasName(c, "Legendary Six Samurai - Shinai");
        card(r, 48505422L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && others(ctx).anyMatch(c -> Filters.hasName(c, "Legendary Six Samurai - Mizuho"))),
                on("shinai", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.MONSTER_ZONE && ctx.tributedThisTurn(ctx.source(), false))
                        .target(Targeting.exactly(1, recover))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Mizuho — Special Summon from hand with Shinai. Once per turn: Tribute another "Six Samurai"; destroy 1 card.
        card(r, 74094021L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && others(ctx).anyMatch(c -> Filters.hasName(c, "Legendary Six Samurai - Shinai"))),
                on("mizuho", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                        .condition(ctx -> up(ctx.source()) && ctx.tributesAllowed() && others(ctx).anyMatch(ctx::canBeTributed))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> others(ctx).filter(ctx::canBeTributed).toList(), 1,
                                (ctx, one) -> ctx.tribute(one.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()).chosenAfterCost())
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Kagemusha — When exactly 1 "Six Samurai" you control is targeted: this card becomes the target instead.
        card(r, 1498130L, on("kagemusha", QUICK).allowedInDamageStep()
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null || !up(ctx.source()) || link.targetUids().size() != 1) return false;
                    CardInstance t = ctx.state().card(link.targetUids().getFirst());
                    return t != null && t != ctx.source() && up(t) && six(t) && t.controller() == ctx.controller()
                            && ctx.isAppropriateTarget(link, ctx.source());
                })
                .resolve(ctx -> { if (ctx.respondingTo() != null && up(ctx.source())) ctx.retarget(ctx.respondingTo(), ctx.source()); }));

        // Shien's Squire — During damage calculation: send from hand to GY; your battling "Six Samurai" is not destroyed this turn.
        card(r, 33883834L, on("squire", QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND
                        && ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION && battlingSix(ctx) != null)
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source())))
                .resolve(ctx -> {
                    CardInstance m = battlingSix(ctx);
                    if (m == null) return;
                    int uid = m.uid, incarnation = m.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (c2, c) -> c.uid == uid && c.incarnation() == incarnation);
                }));

        // Shi En — 1 Warrior Tuner + 1+ non-Tuner "Six Samurai". Negate 1 opponent Spell/Trap activation per turn ;
        // may destroy another "Six Samurai" instead.
        card(r, 29981921L,
                on("shien", QUICK).oncePerTurn().allowedInDamageStep().threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && com.ygocraft.cards.mrd.MrdScripts.cardActivationBelow(ctx, true, true)
                                && ctx.respondingTo().source().controller() == ctx.opponent())
                        .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }),
                rule("instead", RestrictionKind.MAY_DESTROY_INSTEAD,
                        (ctx, c) -> c != ctx.source() && up(c) && c.controller() == ctx.controller() && six(c)));

        // Shien's Daredevil — Normal Summoned: 1 Bushido Counter (max 1); +300 ; move the counter to another card.
        card(r, 98162021L,
                on("place", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.setCardCounter(ctx.source(), BUSHIDO, 1); }),
                on("boost", CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.cardCounter(ctx.source(), BUSHIDO) > 0 ? 300 : 0, ctx -> 0),
                on("daredevil", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), BUSHIDO) > 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && takesBushido(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!up(ctx.source()) || ctx.cardCounter(ctx.source(), BUSHIDO) == 0
                                    || !ctx.isStillValidTarget(t) || !takesBushido(ctx, t)) return;
                            ctx.setCardCounter(ctx.source(), BUSHIDO, 0);
                            ctx.setCardCounter(t, bushidoKey(t), ctx.cardCounter(t, bushidoKey(t)) + 1);
                        }));
    }

    private static CardInstance battlingSix(EffectContext ctx) {
        for (CardInstance c : Arrays.asList(ctx.attacker(), ctx.attackTarget()))
            if (up(c) && c.controller() == ctx.controller() && six(c)) return c;
        return null;
    }

    // ---- Magies et Pièges des Six Samouraïs ----


    private static void support(CardScriptRegistry r) {
        // Shien's Smoke Signal
        card(r, 54031490L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !smallSix(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> list = smallSix(ctx);
                    if (list.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.search_deck", list, 1, 1).getFirst();
                    ctx.reveal(c);
                    ctx.returnToHand(c);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Six Strike - Triple Impact — 3+ "Six Samurai": destroy all face-up monsters / face-up S/T / Set S/T of the opponent.
        card(r, 81426505L,
                on("monsters", CARD_ACTIVATION).threatensMonsters()
                        .condition(ctx -> threeSix(ctx) && !theirMonsters(ctx).isEmpty())
                        .resolve(ctx -> ctx.destroyAll(theirMonsters(ctx))),
                on("faceup", CARD_ACTIVATION).destroysSpellTraps(ctx -> true).threatensTraps((ctx, p) -> p != ctx.controller())
                        .condition(ctx -> threeSix(ctx) && !theirSpellTraps(ctx, true).isEmpty())
                        .resolve(ctx -> ctx.destroyAll(theirSpellTraps(ctx, true))),
                on("set", CARD_ACTIVATION).destroysSpellTraps(ctx -> true).threatensTraps((ctx, p) -> p != ctx.controller())
                        .condition(ctx -> threeSix(ctx) && !theirSpellTraps(ctx, false).isEmpty())
                        .resolve(ctx -> ctx.destroyAll(theirSpellTraps(ctx, false))));

        // Asceticism of the Six Samurai
        card(r, 27821104L, on("activate", CARD_ACTIVATION).specialSummons()
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && six(c)
                        && !sameAtk(ctx, c).isEmpty()))
                .condition(StorScriptsG::room)
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t) || !room(ctx)) return;
                    List<CardInstance> list = sameAtk(ctx, t);
                    if (list.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                    if (ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m))) {
                        ctx.destroyAtEndPhaseOfTurn(m, ctx.state().turnNumber());
                        ctx.shuffleDeck(ctx.controller());
                    }
                }));

        // Temple of the Six — 1 Bushido Counter per summon of "Six Samurai"; opponent's monsters lose 100 ATK per counter.
        card(r, 53819808L,
                on("activate", CARD_ACTIVATION),
                on("bushido", CONTINUOUS).onEvent(EffectParts.EventListener.batch((ctx, events) -> {
                    if (events.stream().anyMatch(e -> normalOrSpecialSix(ctx, e)))
                        ctx.setCardCounter(ctx.source(), BUSHIDO, ctx.cardCounter(ctx.source(), BUSHIDO) + 1);
                })),
                on("drain", CONTINUOUS).scalingAura((ctx, c) -> up(c) && c.controller() == ctx.opponent(),
                        ctx -> -100 * ctx.cardCounter(ctx.source(), BUSHIDO), ctx -> 0));

        // Musakani Magatama — counter: an activation that destroys, while you control a "Six Samurai".
        card(r, 41458579L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> ctx.respondingTo() != null && monsters(ctx, ctx.controller()).stream().anyMatch(c -> c.isFaceUp() && six(c))
                        && destroysSomething(ctx, ctx.respondingTo()))
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }));

        // Shien's Scheme — If your "Six Samurai" is destroyed by battle: Special Summon up to 2 from your hand.
        card(r, 77847678L, on("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                .condition(ctx -> room(ctx) && !handSix(ctx).isEmpty() && ctx.recentEvents().stream().anyMatch(e -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && six(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                }))
                .resolve(ctx -> {
                    List<CardInstance> list = handSix(ctx);
                    int max = Math.min(2, Math.min(list.size(), ctx.freeMonsterZoneCodes().stream()
                            .filter(z -> z / 5 == ctx.controller()).toList().size()));
                    if (max < 1) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon_hand", list, 1, max);
                    List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                }));

        // Six Strike - Thunder Blast — remove 1 Bushido Counter; destroy a monster, or return a card.
        card(r, 23212990L,
                on("destroy", CARD_ACTIVATION).destroysTargets().threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .cost(payBushido())
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                on("bounce", CARD_ACTIVATION).cost(payBushido())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));
    }

    private static List<CardInstance> smallSix(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> six(c) && c.data.monster().levelAtMost(3)).toList();
    }

    private static boolean threeSix(EffectContext ctx) {
        return monsters(ctx, ctx.controller()).stream().filter(c -> c.isFaceUp() && six(c)).count() >= 3;
    }

    private static List<CardInstance> theirMonsters(EffectContext ctx) {
        return monsters(ctx, ctx.opponent()).stream().filter(CardInstance::isFaceUp).toList();
    }

    private static List<CardInstance> theirSpellTraps(EffectContext ctx, boolean faceUp) {
        return ctx.state().player(ctx.opponent()).spellTraps().stream().filter(c -> c.isFaceUp() == faceUp).toList();
    }

    private static List<CardInstance> sameAtk(EffectContext ctx, CardInstance t) {
        int atk = ctx.effectiveAtk(t);
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> six(c) && c.data.monster().atk() == atk
                && !Filters.hasName(c, Filters.nameOf(t)) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static Cost payBushido() {
        return Cost.choose("ygocraft.select.bushido", StorScriptsG::bushidoHolders, 1, (ctx, one) -> {
            CardInstance c = one.getFirst();
            ctx.setCardCounter(c, bushidoKey(c), ctx.cardCounter(c, bushidoKey(c)) - 1);
        });
    }

    // ---- autres ----

    private static void others2(CardScriptRegistry r) {
        // Stardust Phantom
        card(r, 80244114L,
                on("phantom", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller()
                                && (d.byBattle() || ctx.destroyedBy(ctx.source()) == ctx.opponent()))
                        .condition(StorScriptsG::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && Filters.hasName(c, "Stardust Dragon") && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && room(ctx))
                                ctx.specialSummon(ctx.target(0), ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("grave_guard", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard())
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                                && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                                && ctx.race(c) == MonsterRace.DRAGON))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.guardFromBattle(ctx.target(0), 800); }));

        // Stardust Shimmer — banish other monsters whose total Levels equal the target's Level; Special Summon it.
        card(r, 89181369L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(StorScriptsG::room)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                        && c.data.monster().race() == MonsterRace.DRAGON && ctx.canBeSpecialSummoned(c)
                        && reachable(ctx, fodder(ctx, c), c.data.monster().level())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.canBeSpecialSummoned(t)) return;
                    List<CardInstance> pool = new ArrayList<>(fodder(ctx, t)), chosen = new ArrayList<>();
                    int left = t.data.monster().level();
                    while (left > 0) {
                        int need = left;
                        List<CardInstance> next = pool.stream().filter(c -> ctx.levelAtMost(c, need) && reachable(ctx,
                                pool.stream().filter(o -> o != c).toList(), need - ctx.level(c))).toList();
                        if (next.isEmpty()) return;
                        CardInstance pick = ctx.select("ygocraft.select.banish_graveyard", next, 1, 1).getFirst();
                        pool.remove(pick);
                        chosen.add(pick);
                        left -= ctx.level(pick);
                    }
                    BattlePosition pos = ctx.choosePosition(t);
                    chosen.forEach(ctx::banish);
                    ctx.specialSummon(t, ctx.controller(), pos);
                }));

        // Barrier Resonator
        card(r, 89127526L, on("barrier", QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source())))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.monster().isTuner()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int uid = t.uid, incarnation = t.incarnation();
                    CardFilter it = (c2, c) -> c.uid == uid && c.incarnation() == incarnation;
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, it);
                    ctx.restrictThisTurn(RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, it);
                }));

        // Yaksha — Spirit; When Normal Summoned or flipped face-up: return 1 opponent Spell/Trap to the hand.
        List<EffectDefinition> yaksha = LodScripts.spirit(on("yaksha", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP)
                        || e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid
                        && p.from() == BattlePosition.FACE_DOWN_DEFENSE)
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());
        r.register(new SimpleScript(94215860L, yaksha));

        // Hope for Escape
        card(r, 80036543L, on("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> lead(ctx) >= 1000 && ctx.state().player(ctx.controller()).lifePoints() > 1000)
                .cost(Cost.payLp(1000))
                .resolve(ctx -> { if (lead(ctx) >= 2000) ctx.draw(ctx.controller(), lead(ctx) / 2000); }));

        // Blood Sucker
        card(r, 97783659L, on("sucker", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent() && d.sourceUid() == ctx.source().uid)
                .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 1)));

        // Token Stampede
        card(r, 14342283L,
                on("activate", CARD_ACTIVATION),
                on("boost", CONTINUOUS).scalingAura((ctx, c) -> token(c), ctx -> 1000, ctx -> 0),
                rule("tough", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> token(c)));
    }

    private static boolean token(CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isToken() && c.position() == BattlePosition.FACE_UP_ATTACK;
    }

    private static int lead(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).lifePoints() - ctx.state().player(ctx.controller()).lifePoints();
    }

    private static List<CardInstance> fodder(EffectContext ctx, CardInstance target) {
        return ctx.banishableGraveyardMonsters((c2, c) -> c != target && c.data.monster().level() > 0);
    }

    private static boolean reachable(EffectContext ctx, List<CardInstance> pool, int sum) {
        java.util.BitSet bits = new java.util.BitSet();
        bits.set(0);
        for (CardInstance c : pool)
            for (int s = sum - ctx.level(c); s >= 0; s--) if (bits.get(s)) bits.set(s + ctx.level(c));
        return bits.get(sum);
    }
}
