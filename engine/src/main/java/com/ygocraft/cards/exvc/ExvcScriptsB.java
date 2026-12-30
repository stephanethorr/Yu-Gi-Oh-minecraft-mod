package com.ygocraft.cards.exvc;

import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.cards.drev.DrevScriptsE;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectContext.Until;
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
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Extreme Victory (et WQ11), lot B : les Meklord, Karakuri, Scrap et Morphtronic. */
public final class ExvcScriptsB {
    private ExvcScriptsB() {}

    private static final String MEKLORD = "Meklord", ARMY = "Meklord Army", KARAKURI = "Karakuri";
    /** Posé sur un monstre équipé par un Empereur / Astre Meklord : uid de celui-ci + 1. */
    private static final String EQUIPPED_BY = "meklord_equip";

    static void register(CardScriptRegistry r) {
        monsters(r);
        meklord(r);
        karakuri(r);
        spellsAndTraps(r);
    }

    // ------------------------------------------------------------------ aides

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return up(c) && c.controller() == ctx.controller(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean monster(CardInstance c, String archetype) { return c.data.isMonster() && Filters.isArchetype(c, archetype); }

    private static boolean meklord(CardInstance c) { return monster(c, MEKLORD); }

    private static int controlledMeklords(EffectContext ctx) {
        return (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && meklord(c)).count();
    }

    private static boolean self(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && List.of(types).contains(s.type());
    }

    private static boolean destroyedByBattleToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static boolean myStandby(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.timing() == null && ctx.state().turnPlayer() == ctx.controller();
    }

    private static boolean defensePosition(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.position().isDefense(); }

    private static void summonFromDeck(EffectContext ctx, java.util.function.Predicate<CardInstance> filter) {
        List<CardInstance> found = me(ctx).deck().stream().filter(c -> filter.test(c) && ctx.canBeSpecialSummoned(c)).toList();
        if (!room(ctx) || found.isEmpty()) return;
        CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
        ctx.shuffleDeck(ctx.controller());
    }

    // ------------------------------------------------------------------ monstres divers

    private static void monsters(CardScriptRegistry r) {
        // Junk Servant
        add(r, 78922939L, on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && monster(c, "Junk"))));

        // Unknown Synchron — « once per Duel this way » : noté quand il arrive par sa propre procédure.
        add(r, 15310033L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty() && !ctx.usedOncePerDuel("unknown_synchron")),
                on("once", CONTINUOUS).onEvent((ctx, e) -> {
                    if (self(ctx, e, SummonType.SPECIAL) && ctx.summonedByOwnProcedure(ctx.source())) ctx.markUsedOncePerDuel("unknown_synchron");
                }));

        // Morphtronic Lantron — Attaque : dommages d'effet adverses renvoyés ; Défense détruite au combat : pas de dommages ce tour.
        add(r, 76865611L,
                rule("mirror", RestrictionKind.REFLECTS_EFFECT_DAMAGE, Filters.self()),
                on("lantern", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> destroyedByBattleToGrave(ctx, e) && ctx.battleDestructionPosition(ctx.source()) != null
                                && ctx.battleDestructionPosition(ctx.source()).isDefense())
                        .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, (x, c) -> true)));

        // Morphtronic Staplen
        add(r, 2250266L,
                rule("only_me", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> ctx.source().position() == BattlePosition.FACE_UP_ATTACK
                        && c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()),
                rule("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.source() && c.position() == BattlePosition.FACE_UP_DEFENSE),
                on("staple", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> destroyedByBattleToGrave(ctx, e) && ctx.battleDestructionPosition(ctx.source()) == BattlePosition.FACE_UP_ATTACK)
                        .resolve(ctx -> {
                            int[] b = ctx.lastBattle();
                            if (b == null) return;
                            CardInstance killer = ctx.state().card(b[0] == ctx.source().uid ? b[1] : b[0]);
                            if (up(killer)) ctx.modifyStats(killer, -300, 0);
                        }),
                // « attaquée » : noté à la déclaration, l'attaquant n'est plus connu après le calcul des dommages.
                on("staple_seen", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "stapled", a.targetUid() == ctx.source().uid ? 1 : 0);
                }),
                on("staple_turn", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && up(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE
                                && ctx.cardCounter(ctx.source(), "stapled") == 1)
                        .resolve(ctx -> {
                            List<CardInstance> foes = ctx.state().player(ctx.opponent()).monsters().stream()
                                    .filter(c -> c.position() == BattlePosition.FACE_UP_ATTACK).toList();
                            if (foes.isEmpty()) return;
                            CardInstance t = ctx.select("ygocraft.select.change_position", foes, 1, 1).getFirst();
                            ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                            if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_ATTACK);
                        }));

        // Scrap Kong
        add(r, 97000273L,
                on("collapse", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> self(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                        .resolve(ctx -> { if (up(ctx.source())) DrevScriptsE.scrapDestroy(ctx, List.of(ctx.source())); }),
                DrevScriptsE.recover("Scrap Kong"));

        // Scrap Orthros — « Must first » : la procédure ; « If Summoned this way » : seulement par elle.
        add(r, 64550682L,
                on("procedure", CONTINUOUS).summonProcedure(new EffectParts.NoMaterials(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && monster(c, "Scrap")))),
                on("bite", TRIGGER).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> self(ctx, e, SummonType.SPECIAL) && ctx.summonedByOwnProcedure(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && monster(c, "Scrap")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) DrevScriptsE.scrapDestroy(ctx, List.of(t));
                        }),
                DrevScriptsE.recover("Scrap Orthros"));

        // Junk Berserker (matériels : lus dans le texte)
        add(r, 59771339L,
                on("drain", IGNITION)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_graveyard",
                                ctx -> ctx.banishableGraveyardMonsters((x, c) -> monster(c, "Junk")), 1, (ctx, chosen) -> {
                                    ctx.setCostValue(Math.max(0, chosen.getFirst().data.monster().atk()));
                                    ctx.banish(chosen.getFirst());
                                }))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.modifyStats(t, -ctx.costValue(), 0);
                        }),
                on("crush", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                                && ctx.attacker() == ctx.source() && defensePosition(ctx.attackTarget()))
                        .resolve(ctx -> { if (defensePosition(ctx.attackTarget())) ctx.destroy(ctx.attackTarget()); }));
    }

    // ------------------------------------------------------------------ Meklord

    private static void meklord(CardScriptRegistry r) {
        // Meklord Army of Wisel — perçant « pendant ce combat » : tant que ce monstre est l'attaquant, ce tour-ci.
        add(r, 39648965L, armyBoost(100),
                on("pierce", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.AttackDeclared a && a.attackerUid() != ctx.source().uid
                                && otherArmyAttack(ctx, a))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.attacker() == null ? -1 : ctx.attacker().uid)))
                        .resolve(ctx -> {
                            int uid = ctx.costValue();
                            CardInstance by = ctx.state().card(uid);
                            if (by == null) return;
                            int attack = by.attacksThisTurn();                  // « during that battle » : cette attaque seulement
                            ctx.restrictThisTurn(RestrictionKind.PIERCING,
                                    (x, c) -> c.uid == uid && x.attacker() == c && c.attacksThisTurn() == attack);
                        }));

        // Meklord Army of Skiel
        add(r, 75733063L, armyBoost(200),
                on("reinforce", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when(ExvcScriptsB::destroyedByBattleToGrave)
                        .condition(ctx -> room(ctx) && me(ctx).deck().stream().anyMatch(c -> monster(c, ARMY) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> summonFromDeck(ctx, c -> monster(c, ARMY))));

        // Meklord Army of Granel
        add(r, 2137678L, armyBoost(100),
                on("halve", TRIGGER).optional()
                        .when((ctx, e) -> self(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t))
                                ctx.modifyStatsUntil(t, -(ctx.effectiveAtk(t) / 2), 0, Until.END_OF_TURN);
                        }));

        // Meklord Astro Dragon Asterisk
        add(r, 38522377L,
                on("procedure", CONTINUOUS).summonProcedure(new EffectParts.NoMaterials(ctx -> controlledMeklords(ctx) >= 3)),
                on("absorb", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .target(Targeting.upTo(5, (ctx, c) -> mine(ctx, c) && meklord(c) && c != ctx.source()))
                        .resolve(ctx -> {
                            int total = 0;
                            for (CardInstance t : ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && mine(ctx, c)).toList()) {
                                int atk = Math.max(0, ctx.originalAtk(t)), uid = t.uid;
                                ctx.sendToGraveyard(t);
                                CardInstance sent = ctx.state().card(uid);
                                if (sent != null && sent.zone() == ZoneType.GRAVEYARD) total += atk;
                            }
                            if (total > 0 && up(ctx.source())) ctx.setFinalAtk(ctx.source(), total);
                        }),
                on("punish", TRIGGER).inflictsDamage(DamageThreat.BOTH)
                        .when((ctx, e) -> up(ctx.source()) && synchroSummoner(ctx, e) >= 0)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.recentEvents().stream()
                                .mapToInt(e -> synchroSummoner(ctx, e)).filter(p -> p >= 0).findFirst().orElse(-1))))
                        .resolve(ctx -> { if (ctx.costValue() >= 0) ctx.inflictDamage(ctx.costValue(), 1000); }));

        // Meklord Astro Mekanikle
        CardFilter fodder = (ctx, c) -> c.zone() == ZoneType.HAND && c.controller() == ctx.controller() && c != ctx.source() && meklord(c);
        add(r, 63468625L,
                on("procedure", CONTINUOUS).sendingEachProcedure(fodder, fodder, fodder),
                onlyProperly(),
                equipSynchro(),
                equippedAtk(),
                on("devour", TRIGGER).optional().oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> up(ctx.source()) && myStandby(ctx, e))
                        .condition(ctx -> !equipped(ctx).isEmpty())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ExvcScriptsB::equipped, 1, (ctx, chosen) -> {
                            ctx.setCostValue(Math.max(0, chosen.getFirst().data.monster().atk()));
                            ctx.sendToGraveyard(chosen.getFirst());
                            ctx.noBattlePhaseThisTurn();
                        })))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())));

        // Meklord Emperor Granel
        add(r, 4545683L,
                on("procedure", CONTINUOUS).cannotNormalSummon(),
                onlyProperly(),
                emperorCall(),
                on("half_lp", CONTINUOUS).scalingAura(Filters.self(), ctx -> me(ctx).lifePoints() / 2, ctx -> me(ctx).lifePoints() / 2),
                equipSynchro(),
                equippedAtk(),
                on("release", IGNITION).specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> equippedBy(ctx, c) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Meklord Emperor Skiel
        add(r, 31930787L,
                on("procedure", CONTINUOUS).cannotNormalSummon(),
                onlyProperly(),
                emperorCall(),
                rule("alone", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE
                        && c.controller() == ctx.controller()),
                equipSynchro(),
                equippedAtk(),
                on("dive", IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ExvcScriptsB::equipped, 1,
                                (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst()))))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            int life = me.incarnation();
                            if (up(me)) ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (x, c) -> c == me && c.incarnation() == life);
                        }));
    }

    private static EffectDefinition.Builder armyBoost(int each) {
        return on("army", CONTINUOUS).scalingAura(Filters.self(), ctx -> each * (int) ctx.state().monstersOnField().stream()
                .filter(c -> c != ctx.source() && c.isFaceUp() && meklord(c)).count(), ctx -> 0);
    }

    private static boolean otherArmyAttack(EffectContext ctx, DuelEvent.AttackDeclared a) {
        CardInstance attacker = ctx.state().card(a.attackerUid());
        CardInstance target = a.targetUid() > 0 ? ctx.state().card(a.targetUid()) : null;
        return attacker != null && mine(ctx, attacker) && meklord(attacker) && defensePosition(target) && target.controller() == ctx.opponent();
    }

    /** Joueur qui vient d'Invoquer Spécialement un Monstre Synchro, sinon -1. */
    private static int synchroSummoner(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || !s.type().isSpecial()) return -1;
        CardInstance c = ctx.state().card(s.uid());
        return c != null && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO ? s.player() : -1;
    }

    public static EffectDefinition.Builder onlyProperly() {
        return rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false);
    }

    /** « When a face-up monster you control is destroyed by a card effect and sent to the GY (except during the Damage Step) ». */
    public static EffectDefinition.Builder emperorCall() {
        return on("emperor", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> {
                    if (ctx.source().zone() != ZoneType.HAND || !(e instanceof DuelEvent.CardDestroyed d) || d.byBattle()) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && c.data.isMonster() && c.zone() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(c)
                            && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                            && ctx.triggerEvents().stream().anyMatch(x -> x instanceof DuelEvent.CardMoved m && m.uid() == d.uid()
                            && m.from() == ZoneType.MONSTER_ZONE);
                })
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.HAND && room(ctx))
                        ctx.specialSummonProperly(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                });
    }

    private static boolean equippedBy(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && ctx.equippedMonster(c) == ctx.source()
                && ctx.cardCounter(c, EQUIPPED_BY) == ctx.source().uid + 1;
    }

    private static List<CardInstance> equipped(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> equippedBy(ctx, c)).toList();
    }

    public static EffectDefinition.Builder equipSynchro() {
        return on("absorb_synchro", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()
                        && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), me = ctx.source();
                    if (ctx.isStillValidTarget(t) && up(t) && up(me) && ctx.equipMonster(t, me))
                        ctx.setCardCounter(ctx.state().card(t.uid), EQUIPPED_BY, me.uid + 1);
                });
    }

    public static EffectDefinition.Builder equippedAtk() {
        return on("synchro_atk", CONTINUOUS).scalingAura(Filters.self(),
                ctx -> equipped(ctx).stream().mapToInt(c -> Math.max(0, c.data.monster().atk())).sum(), ctx -> 0);
    }

    // ------------------------------------------------------------------ Karakuri

    /** « This card must attack if able. When this face-up card is selected as an attack target, change its battle position. » */
    private static void karakuriMonster(CardScriptRegistry r, long id, EffectDefinition.Builder more) {
        add(r, id,
                rule("must_attack", RestrictionKind.MUST_ATTACK, Filters.self()),
                on("selected", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && up(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (up(s)) ctx.changePosition(s, s.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }),
                more);
    }

    private static boolean karakuriDefender(EffectContext ctx, CardInstance c) {
        return mine(ctx, c) && monster(c, KARAKURI) && c.position() == BattlePosition.FACE_UP_DEFENSE;
    }

    private static void karakuri(CardScriptRegistry r) {
        // Karakuri Komachi mdl 224 "Ninishi"
        karakuriMonster(r, 24621460L, rule("extra", RestrictionKind.EXTRA_NORMAL_SUMMON, (ctx, c) -> monster(c, KARAKURI)));

        // Karakuri Ninja mdl 7749 "Nanashick"
        karakuriMonster(r, 50615578L, on("scout", TRIGGER).optional().drawsCards()
                .when((ctx, e) -> self(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                .condition(ctx -> {
                    long n = me(ctx).monsters().stream().filter(c -> karakuriDefender(ctx, c)).count();
                    return n > 0 && me(ctx).deck().size() >= n;
                })
                .resolve(ctx -> ctx.draw(ctx.controller(), (int) me(ctx).monsters().stream().filter(c -> karakuriDefender(ctx, c)).count())));
    }

    // ------------------------------------------------------------------ Magies et Pièges

    private static boolean twoMeklordsOnly(EffectContext ctx) {
        List<CardInstance> faceUp = ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
        return faceUp.size() == 2 && faceUp.stream().allMatch(ExvcScriptsB::meklord);
    }

    private static boolean chaosTarget(EffectContext ctx, CardInstance c) {
        return (c.zone() == ZoneType.DECK || c.zone() == ZoneType.GRAVEYARD) && c.controller() == ctx.controller() && meklord(c)
                && ctx.canBeSpecialSummoned(c);
    }

    private static boolean emperor(CardInstance c) { return monster(c, "Meklord Emperor"); }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Fortissimo the Mobile Fortress
        add(r, 86997073L,
                on("activate", CARD_ACTIVATION),
                on("deploy", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.source().isFaceUp() && room(ctx)
                                && me(ctx).hand().stream().anyMatch(c -> monster(c, ARMY) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            List<CardInstance> hand = me(ctx).hand().stream().filter(c -> monster(c, ARMY) && ctx.canBeSpecialSummoned(c)).toList();
                            if (!room(ctx) || hand.isEmpty()) return;
                            CardInstance pick = ctx.select("ygocraft.select.special_summon", hand, 1, 1).getFirst();
                            ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                        }));

        // Boon of the Meklord Emperor
        add(r, 12986778L, on("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> twoMeklordsOnly(ctx) && me(ctx).deck().size() >= 2)
                .cost(Cost.of(ctx -> ctx.state().phase() != Phase.MAIN2, EffectContext::noBattlePhaseThisTurn))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // The Resolute Meklord Army
        CardFilter guard = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                && c.position() == BattlePosition.FACE_UP_ATTACK && monster(c, ARMY);
        add(r, 59371387L,
                on("activate", CARD_ACTIVATION),
                rule("unbroken", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, guard),
                rule("silent", RestrictionKind.NEGATES_EFFECTS, guard));

        // Reboot
        add(r, 85775486L, on("activate", CARD_ACTIVATION)
                .cost(Cost.choose("ygocraft.select.return_to_deck",
                        ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source() && meklord(c)).toList(), 1, (ctx, chosen) -> {
                            ctx.reveal(chosen.getFirst());
                            ctx.shuffleIntoDeckOf(chosen.getFirst(), ctx.controller());
                        }))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && Filters.isArchetype(c, MEKLORD)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Runaway Karakuri
        add(r, 83831356L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(EffectContext::damageNotYetCalculated)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && monster(c, KARAKURI)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int uid = t.uid, life = t.incarnation();
                    ctx.modifyStatsUntil(t, 1000, 0, Until.END_OF_TURN);
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, c) -> c.uid == uid && c.incarnation() == life);
                }));

        // Power-Up Adapter
        add(r, 78586116L,
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && monster(c, "Morphtronic")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || !ctx.source().zone().isOnField()) return;   // détruite en chaîne : rien
                            List<CardInstance> others = ctx.state().monstersOnField().stream().filter(c -> c != t && c.isFaceUp()).toList();
                            CardInstance boosted = others.isEmpty() ? null
                                    : ctx.select("ygocraft.select.gain_atk", others, 1, 1).getFirst();   // avant toute modification
                            ctx.equip(ctx.source(), t, 0, 0);
                            if (boosted == null) return;
                            ctx.then();
                            if (up(boosted)) ctx.modifyStats(boosted, ctx.effectiveAtk(t), 0);
                        }),
                rule("plugged", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.equippedMonster(ctx.source())));

        // Chaos Infinity
        add(r, 4081825L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx) && ctx.state().allCards().stream().anyMatch(c -> chaosTarget(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().allCards().stream().filter(c -> chaosTarget(ctx, c)).toList();
                    CardInstance pick = !room(ctx) || found.isEmpty() ? null
                            : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    BattlePosition pos = pick == null ? null : ctx.choosePosition(pick);
                    boolean fromDeck = pick != null && pick.zone() == ZoneType.DECK;
                    ctx.state().monstersOnField().stream().filter(c -> c.position().isDefense()).toList()
                            .forEach(c -> ctx.changePosition(c, BattlePosition.FACE_UP_ATTACK));
                    if (pick == null) return;
                    ctx.then();
                    if (ctx.specialSummon(pick, ctx.controller(), pos)) {
                        CardInstance m = ctx.state().card(pick.uid);
                        ctx.negateEffects(m);
                        ctx.destroyAtEndPhaseOfTurn(m, ctx.state().turnNumber());
                    }
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }));

        // Mektimed Blast
        add(r, 41475424L, on("activate", CARD_ACTIVATION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .destroysSpellTraps(ctx -> ctx.targets().stream().anyMatch(c -> c.zone() != ZoneType.MONSTER_ZONE))
                .target(Targeting.oneEach((ctx, c) -> mine(ctx, c) && meklord(c),
                        (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Meklord Factory
        add(r, 77864539L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> up(ctx.attackTarget()) && meklord(ctx.attackTarget())
                        && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && monster(c, ARMY)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), attacked = ctx.attackTarget();
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.returnToHand(t);
                    ctx.then();
                    if (attacked != null && attacked.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(attacked);
                }));

        // Karakuri Cash Shed
        add(r, 2924048L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> karakuriDefender(ctx, c))
                        && MrdScripts.cardActivationBelow(ctx, true, true) && opponentLink(ctx.respondingTo(), ctx))
                .destroysSpellTraps(ctx -> true)
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));

        // Meklord Fortress
        add(r, 67328336L,
                on("activate", CARD_ACTIVATION),
                rule("bulwark", RestrictionKind.CANNOT_BE_TARGETED_BY_SYNCHRO,
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && emperor(c)),
                on("blueprint", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.triggerEvents().stream().anyMatch(x -> x instanceof DuelEvent.CardMoved m && m.uid() == d.uid()
                                && m.from().isOnField()))
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(ExvcScriptsB::emperor))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(ExvcScriptsB::emperor).toList();
                            if (found.isEmpty()) return;
                            CardInstance pick = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.reveal(pick);
                            ctx.returnToHand(pick);
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static boolean opponentLink(ChainLink link, EffectContext ctx) { return link != null && link.controller() == ctx.opponent(); }
}
