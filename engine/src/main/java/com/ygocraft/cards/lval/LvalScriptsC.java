package com.ygocraft.cards.lval;

import com.ygocraft.cards.pgd.PgdScripts;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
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
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Legacy of the Valiant, lot C (+ Dragonecro Nethersoul Dragon, Premium Gold). */
final class LvalScriptsC {
    private LvalScriptsC() {}

    private static final EffectType CONTINUOUS = EffectType.CONTINUOUS, TRIGGER = EffectType.TRIGGER,
            IGNITION = EffectType.IGNITION, QUICK = EffectType.QUICK, ACTIVATE = EffectType.CARD_ACTIVATION;

    /** Jeton de Dragonecro : Niveau et ATK ajoutés à chaque Invocation. */
    static final long DARK_SOUL_TOKEN = 8198621L;

    static void register(CardScriptRegistry r) {
        gravekeepers(r);
        gorgonics(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static boolean gk(CardInstance c) { return Filters.isArchetype(c, "Gravekeeper's"); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static List<CardInstance> mine(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static List<CardInstance> theirs(EffectContext ctx) { return ctx.state().player(ctx.opponent()).monsters(); }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> p) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(p).toList();
    }

    private static boolean valley(EffectContext ctx) { return PgdScripts.necrovalleyOnField(ctx); }

    /** « a "Gravekeeper's" monster and "Necrovalley" are on the field » (des deux joueurs). */
    private static boolean valleyAndKeeper(EffectContext ctx) {
        return valley(ctx) && ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp() && gk(c));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter affected) {
        return on(key, CONTINUOUS).restriction(kind, affected);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean toGraveFromField(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e, SummonType type) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && (type == null || s.type() == type);
    }

    // ------------------------------------------------------------------ Gravekeeper's

    private static void gravekeepers(CardScriptRegistry r) {
        // Gravekeeper's Nobleman
        add(r, 85646474L, on("noble", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() != ctx.controller()
                        && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                .condition(ctx -> room(ctx) && !noblemanTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = noblemanTargets(ctx);
                    if (!room(ctx) || found.isEmpty()) return;
                    ctx.specialSummon(ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst(), ctx.controller(),
                            BattlePosition.FACE_DOWN_DEFENSE);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Gravekeeper's Ambusher
        add(r, 22134079L,
                rule("valley_proof", RestrictionKind.UNAFFECTED_BY_NECROVALLEY, (ctx, c) -> false),
                on("bottom", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> flippedUp(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckBottom(ctx.target(0)); }),
                on("recover", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> toGraveFromField(ctx, e) && ctx.source().leftFieldAfterBeingFlippedUp())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && Filters.isArchetype(c, "Necrovalley")))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Gravekeeper's Shaman
        add(r, 58139128L,
                on("guard", CONTINUOUS).scalingAura(Filters.self(), ctx -> 0, ctx -> 200 * (int) ctx.state().player(ctx.controller())
                        .graveyard().stream().filter(c -> c.data.isMonster() && gk(c)).count()),
                rule("seal", RestrictionKind.NEGATE_GRAVEYARD_MONSTER_EFFECTS, (ctx, c) -> !gk(c)),
                rule("no_field", RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> fieldSpell(c)
                        && c.controller() == ctx.opponent() && valley(ctx)),
                rule("field_proof", RestrictionKind.CANNOT_BE_DESTROYED_BY_SOURCE_OPPONENT_EFFECT,
                        (ctx, c) -> fieldSpell(c) && c.zone().isOnField() && valley(ctx)));

        // Gravekeeper's Oracle
        add(r, 25524823L,
                rule("three", RestrictionKind.MAY_TRIBUTE_THREE, (ctx, c) -> false),
                rule("one", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> gk(c)),
                on("oracle", TRIGGER).optional().canMissTiming()
                        .threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.TRIBUTE))
                        .condition(ctx -> keepersTributed(ctx) > 0 && !oracleChoices(ctx, 0).isEmpty())
                        .cost(Cost.of(ctx -> true, LvalScriptsC::chooseOracle))
                        .resolve(LvalScriptsC::resolveOracle));

        // Hidden Temples of Necrovalley
        add(r, 70000776L,
                on("activate", ACTIVATE).condition(LvalScriptsC::valleyAndKeeper),
                rule("closed", RestrictionKind.SPECIAL_SUMMON_BLOCKED, (ctx, c) -> !gk(c)),
                rule("fragile", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> valleyAndKeeper(ctx)));

        // Imperial Tombs of Necrovalley
        add(r, 90434657L, on("activate", ACTIVATE).hardOncePerTurn()
                .condition(ctx -> ctx.respondingTo() != null && valleyAndKeeper(ctx)
                        && (ctx.respondingTo().effect().type() == ACTIVATE || ctx.respondingTo().source().data.isMonster()))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));

        // Gravekeeper's Heretic
        add(r, 46955770L, rule("heretic", RestrictionKind.UNAFFECTED_BY_ALL_OTHER_CARDS_IF, (ctx, c) -> valley(ctx)));
    }

    private static List<CardInstance> noblemanTargets(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && gk(c) && !Filters.hasName(c, "Gravekeeper's Nobleman")
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE));
    }

    private static boolean flippedUp(EffectContext ctx, DuelEvent e) {
        if (e instanceof DuelEvent.Summoned s) return s.uid() == ctx.source().uid && s.type() == SummonType.FLIP;
        return e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                && p.position().isFaceUp();
    }

    private static boolean fieldSpell(CardInstance c) {
        return c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD;
    }

    private static int keepersTributed(EffectContext ctx) {
        return (int) ctx.tributesOf(ctx.source()).stream().filter(c -> c.data.isMonster() && gk(c)).count();
    }

    private static final String[] ORACLE = {"ygocraft.option.oracle_atk", "ygocraft.option.oracle_destroy", "ygocraft.option.oracle_weaken"};

    /** Effets encore possibles (indices), hors ceux déjà dans {@code chosen} (masque). */
    private static List<Integer> oracleChoices(EffectContext ctx, int chosen) {
        List<Integer> out = new ArrayList<>();
        if ((chosen & 1) == 0 && monsterUp(ctx.source())) out.add(0);
        if ((chosen & 2) == 0 && theirs(ctx).stream().anyMatch(c -> !c.isFaceUp())) out.add(1);
        if ((chosen & 4) == 0 && theirs(ctx).stream().anyMatch(CardInstance::isFaceUp)) out.add(2);
        return out;
    }

    /** Choix à l'activation, jusqu'au nombre de « Gravekeeper's » Sacrifiés ; résolus dans l'ordre des puces. */
    private static void chooseOracle(EffectContext ctx) {
        int mask = 0, max = keepersTributed(ctx);
        for (int i = 0; i < max; i++) {
            List<Integer> left = oracleChoices(ctx, mask);
            if (left.isEmpty()) break;
            List<String> keys = new ArrayList<>(left.stream().map(n -> ORACLE[n]).toList());
            if (i > 0) keys.add("ygocraft.option.done");
            int choice = ctx.chooseOption(ctx.controller(), "ygocraft.select.effect", keys);
            if (choice >= left.size()) break;
            mask |= 1 << left.get(choice);
        }
        ctx.setCostValue(mask);
    }

    private static void resolveOracle(EffectContext ctx) {
        int mask = ctx.costValue();
        CardInstance self = ctx.source();
        if ((mask & 1) != 0 && monsterUp(self))
            ctx.modifyStats(self, 100 * ctx.tributesOf(self).stream().mapToInt(ctx::tributedLevel).sum(), 0);
        if ((mask & 2) != 0) {
            ctx.then();
            List.copyOf(theirs(ctx)).stream().filter(c -> !c.isFaceUp()).forEach(ctx::destroy);
        }
        if ((mask & 4) != 0) {
            ctx.then();
            List.copyOf(theirs(ctx)).stream().filter(CardInstance::isFaceUp).forEach(c -> ctx.modifyStats(c, -2000, -2000));
        }
    }

    // ------------------------------------------------------------------ Gorgonic

    private static void gorgonics(CardScriptRegistry r) {
        // Gorgonic Guardian
        add(r, 84401683L,
                on("petrify", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> monsterUp(ctx.source())
                                && (ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE || ctx.damageNotYetCalculated()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent() && ctx.effectiveAtk(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !monsterUp(t) || ctx.effectiveAtk(t) <= 0) return;
                            ctx.setFinalAtkThisTurn(t, 0);
                            int life = t.incarnation();
                            if (ctx.effectiveAtk(t) == 0)
                                ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c == t && c.incarnation() == life);
                        }),
                on("crush", IGNITION).oncePerTurn()
                        .threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && ctx.effectiveAtk(c) == 0))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Gorgonic Ghoul — deux fois par tour par nom
        add(r, 90764875L, on("ghoul", IGNITION).specialSummons().fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && !ctx.usedThisTurn("ghoul2")
                        && ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.isFaceUp()
                                && c.controller() == ctx.controller() && Filters.hasName(c, "Gorgonic Ghoul"))
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > 300, ctx -> {
                    ctx.markUsedThisTurn(ctx.usedThisTurn("ghoul1") ? "ghoul2" : "ghoul1");
                    ctx.payLifePoints(300);
                }))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                }));

        // Gorgonic Cerberus
        add(r, 37168514L, on("howl", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL) || summonedSelf(ctx, e, SummonType.TRIBUTE))
                .condition(ctx -> !rocksToChange(ctx).isEmpty())
                .resolve(ctx -> rocksToChange(ctx).forEach(c -> ctx.setCardCounter(c, DuelEngine.LEVEL_FIXED_KEY, 3))));
    }

    private static List<CardInstance> rocksToChange(EffectContext ctx) {
        return mine(ctx).stream().filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.ROCK && !c.data.monster().isXyz()
                && ctx.level(c) != 3).toList();
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Dragonecro Nethersoul Dragon — « Must first be Fusion Summoned » : règle d'Extra Deck par défaut
        add(r, 8198620L,
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                rule("shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == battlePartner(ctx)),
                on("soul", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && hasOriginalLevel(battlePartner(ctx)))
                        .resolve(LvalScriptsC::soul));

        // Overlay Booster
        add(r, 75214390L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> !ctx.usedOncePerDuel(way(ctx))
                        && mine(ctx).stream().anyMatch(c -> c.isFaceUp() && ctx.effectiveAtk(c) >= 2000)),
                rule("defense", RestrictionKind.PROCEDURE_IN_DEFENSE, (ctx, c) -> false),
                on("way", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.markUsedOncePerDuel(way(ctx));
                }),
                on("boost", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.sentToGraveyardThisTurn(ctx.source())
                                && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.of(ctx -> true, ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                                && c.data.monster().isXyz() && ctx.overlayCount(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.modifyStats(t, 500 * ctx.overlayCount(t), 0);
                        }));

        // Tackle Crusader : la cible choisit l'effet (monstre adverse : face verso ; Magie/Piège face recto : retour en main)
        add(r, 12467005L, on("tackle", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.opponent() && c.isFaceUp()
                        && (c.zone() == ZoneType.MONSTER_ZONE ? !c.isToken() && !c.data.monster().isLink() && ctx.faceDownAllowed()
                                : c.zone().isOnField())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    if (t.zone() == ZoneType.MONSTER_ZONE) {
                        ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                        return;
                    }
                    String name = Filters.nameOf(t);
                    ctx.returnToHand(t);
                    if (t.zone() != ZoneType.HAND && t.zone() != ZoneType.EXTRA_DECK) return;
                    int opponent = ctx.opponent();
                    ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED,
                            (c2, c) -> c.controller() == opponent && Filters.hasName(c, name));
                }));

        // Overlay Sentinel
        add(r, 39229392L,
                rule("only", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()),
                on("guard", TRIGGER)
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL) || summonedSelf(ctx, e, SummonType.TRIBUTE))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (monsterUp(self) && self.position() == BattlePosition.FACE_UP_ATTACK)
                                ctx.changePosition(self, BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("drain", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard()
                                && mine(ctx).stream().anyMatch(c -> c.isFaceUp() && c.data.monster().isXyz() && ctx.overlayCount(c) > 0))
                        .cost(Cost.banishing(Cost.of(ctx -> true, ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            int units = mine(ctx).stream().mapToInt(ctx::overlayCount).sum();
                            if (ctx.isStillValidTarget(t) && monsterUp(t) && units > 0) ctx.modifyStats(t, -500 * units, 0);
                        }));

        // Majiosheldon
        add(r, 59951714L,
                rule("only_own", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()),
                on("return", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.timing() == null
                                && ctx.state().turnPlayer() == ctx.controller() && tributedLately(ctx))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx)
                                && !ctx.specialSummonedFromExtraDeckThisTurn(ctx.controller()))
                        .cost(Cost.of(ctx -> !ctx.specialSummonedFromExtraDeckThisTurn(ctx.controller()), ctx -> {
                            int me = ctx.controller();
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (c2, c) -> c.controller() == me && c.zone() == ZoneType.EXTRA_DECK);
                        }))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && room(ctx))
                                ctx.specialSummonProperly(self, ctx.controller(), ctx.choosePosition(self));
                        }));

        // Duston Roller
        add(r, 25700114L,
                on("activate", ACTIVATE)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.forbidTributeThisTurn(t);
                            int uid = t.uid, life = t.incarnation();
                            CardFilter it = (c2, c) -> c.uid == uid && c.incarnation() == life;
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_FUSION_MATERIAL, it);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_SYNCHRO_MATERIAL, it);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_XYZ_MATERIAL, it);
                        }),
                on("dust", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> toGraveFromField(ctx, e) && ctx.destroyedByEffectThisTurn(ctx.source())
                                && ctx.destroyedBy(ctx.source()) == 1 - ctx.source().owner
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner
                                && !ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> !dustons(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = dustons(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Starship Spy Plane
        add(r, 15458892L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> theirs(ctx).stream()
                        .anyMatch(c -> c.isFaceUp() && c.data.monster().isXyz())),
                on("spy", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> summonedSelf(ctx, e, null) && ((DuelEvent.Summoned) e).type().isSpecial()
                                && ctx.arrivedFrom(ctx.source()) == ZoneType.HAND)
                        .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.opponent()
                                && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Shared Ride
        add(r, 1372887L, on("activate", ACTIVATE).hardOncePerTurn().drawsCards()
                .resolve(ctx -> ctx.watchAdditions(ctx.opponent(), later -> later.draw(later.controller(), 1))));

        // Rose Witch
        add(r, 23087070L, rule("double", RestrictionKind.DOUBLE_TRIBUTE, (ctx, c) -> ctx.race(c) == MonsterRace.PLANT));
    }

    private static List<CardInstance> dustons(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && Filters.isArchetype(c, "Duston"));
    }

    private static String way(EffectContext ctx) { return "lval_way:" + ctx.source().data.id() + ":" + ctx.state().turnNumber(); }

    private static boolean tributedLately(EffectContext ctx) {
        int turn = ctx.tributedForSummonTurn(ctx.source());
        int ago = ctx.state().turnNumber() - turn;
        return turn >= 0 && ago >= 1 && ago <= 2;
    }

    /** Le monstre que la source combat (ou vient de combattre). */
    private static CardInstance battlePartner(EffectContext ctx) {
        CardInstance self = ctx.source(), attacker = ctx.attacker(), target = ctx.attackTarget();
        return attacker == self ? target : target == self ? attacker : null;
    }

    private static boolean hasOriginalLevel(CardInstance c) {
        return c != null && c.data.isMonster() && !c.data.monster().isXyz() && !c.data.monster().isLink() && c.data.monster().level() > 0;
    }

    private static void soul(EffectContext ctx) {
        CardInstance t = battlePartner(ctx);
        if (!hasOriginalLevel(t) || !monsterUp(t)) return;
        int atk = Math.max(0, t.data.monster().atk()), level = t.data.monster().level();
        ctx.setFinalAtk(t, 0);
        if (!monsterUp(t) || !room(ctx)) return;
        ctx.specialSummonToken(CardData.monster(DARK_SOUL_TOKEN, "Dark Soul Token",
                        new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.DARK, MonsterRace.ZOMBIE, level, atk, 0), ""),
                ctx.controller(), BattlePosition.FACE_UP_ATTACK);
    }
}
