package com.ygocraft.cards.cros;

import com.ygocraft.cards.duea.DueaScriptsB;
import com.ygocraft.cards.sece.SeceScriptsD;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Crossed Souls, lot E. */
final class CrosScriptsE {
    private CrosScriptsE() {}

    private static final String REBIRTH = "pr_link", CHAOFENG = "cf_synchro", FALLEN = "cf_fallen";
    private static final int SYNCHRO_FLAG = 1 << 20;

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, com.ygocraft.engine.effect.EffectParts.CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) {
        r.register(new SimpleScript(id, List.of(effects)));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean arch(CardInstance c, String a) { return Filters.isArchetype(c, a); }

    private static boolean standby(EffectContext ctx, DuelEvent e, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == player
                && ctx.source().zone().isOnField() && ctx.source().isFaceUp();
    }

    /** « when a [monster] effect is activated » : un effet de monstre (jamais une carte Magie / Piège ni une Échelle). */
    private static boolean monsterEffect(com.ygocraft.engine.chain.ChainLink l) {
        CardInstance s = l.source();
        return l.effect().type() != EffectType.CARD_ACTIVATION && !l.effect().key().startsWith(DuelEngine.PEND)
                && !l.effect().key().equals(DuelEngine.SCALE_KEY) && (s.data.isMonster() || s.isTrapMonster());
    }

    private static Cost tributeOne() {
        return Cost.choose("ygocraft.select.tribute_cost", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                .filter(ctx::canBeTributed).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute));
    }

    static void register(CardScriptRegistry r) {
        infernoids(r);
        extra(r);
        spellsAndTraps(r);
        monsters(r);
    }

    private static void infernoids(CardScriptRegistry r) {
        // Infernoid Pirmais
        r.register(new SimpleScript(60551528L, SeceScriptsD.nomi(1, true,
                on("inf_return", EffectType.IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY && !c.isFaceUp()))
                        .restriction(RestrictionKind.TARGETS_CANNOT_RESPOND, (ctx, c) -> false)
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.zone().isOnField() && !t.isFaceUp()) ctx.shuffleIntoDeckOf(t, t.owner);
                        }).build())));
        // Infernoid Sjette
        r.register(new SimpleScript(96055137L, SeceScriptsD.nomi(2, false,
                on("inf_extra", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid
                                && !ctx.state().player(ctx.opponent()).extraDeck().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> extra = ctx.state().player(ctx.opponent()).extraDeck().stream()
                                    .filter(c -> c.data.isMonster()).toList();
                            if (!extra.isEmpty() && ctx.canBanish())
                                ctx.banish(ctx.select(ctx.opponent(), "ygocraft.select.banish", extra, 1, 1).getFirst());
                        }).build())));
        // Infernoid Devyaty : détruit les Magies / Pièges hors « Void » ; annule et bannit un effet de monstre.
        List<EffectDefinition> devyaty = SeceScriptsD.nomi(3, false,
                on("inf_purge", EffectType.TRIGGER).optional().canMissTiming().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && !purgeable(ctx).isEmpty())
                        .resolve(ctx -> ctx.destroyAll(purgeable(ctx))).build(),
                on("inf_negate", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().source() != ctx.source()
                                && monsterEffect(ctx.respondingTo()))
                        .cost(tributeOne())
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null || !ctx.negateActivationOnly(link)) return;
                            CardInstance c = link.source();
                            if (ctx.state().card(c.uid) == c && (c.zone().isOnField() || c.zone() == ZoneType.HAND
                                    || c.zone() == ZoneType.GRAVEYARD) && ctx.canBanish()) ctx.banish(c);
                        }).build());
        devyaty.removeIf(d -> d.key().equals("inf_exile"));
        r.register(new SimpleScript(23440231L, devyaty));
    }

    private static List<CardInstance> purgeable(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY
                && c.zone() != ZoneType.MONSTER_ZONE && (!c.isFaceUp() || !arch(c, "Void"))).toList();
    }

    private static void extra(CardScriptRegistry r) {
        // Nekroz of Sophia : Rituel par 3 monstres de Types différents (MaterialRules.ritualThreeTypes).
        add(r, 21105106L,
                rule("nk_only_nekroz", RestrictionKind.RITUAL_ONLY_BY, (ctx, c) -> arch(c, "Nekroz") && c.data.isSpell()),
                rule("nk_only_ritual", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("nk_sophia_lock", EffectType.QUICK).fromHand().hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().phase() == Phase.MAIN1
                                && !nekrozSpells(ctx).isEmpty() && !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS))
                        .cost(Cost.choose("ygocraft.select.discard", CrosScriptsE::nekrozSpells, 1, (ctx, chosen) -> {
                            ctx.discard(ctx.source());
                            chosen.forEach(ctx::discard);
                        }))
                        .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.OPPONENT_SPECIAL_SUMMON_BLOCKED,
                                (c2, c) -> c.zone() == ZoneType.EXTRA_DECK && c2.state().phase() == Phase.MAIN1)).build(),
                on("nk_sophia_purge", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.RITUAL
                                && !everythingElse(ctx).isEmpty())
                        .condition(ctx -> ctx.normalSummonCount(ctx.controller()) == 0
                                && !ctx.otherSpecialSummonedThisTurn(ctx.controller(), ctx.source()))
                        .cost(Cost.of(ctx -> ctx.normalSummonCount(ctx.controller()) == 0
                                && !ctx.otherSpecialSummonedThisTurn(ctx.controller(), ctx.source()), ctx -> {
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SUMMON, (c2, c) -> false);
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_OR_SET, (c2, c) -> false);
                        }))
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .resolve(ctx -> { if (ctx.canBanish()) everythingElse(ctx).forEach(ctx::banish); }).build());

        // El Shaddoll Anoyatyllis (« Must first be Fusion Summoned » : MaterialRules.fusionFirst)
        add(r, 19261966L,
                rule("anoya_lock", RestrictionKind.NO_HAND_GRAVE_SUMMON_BY_SPELL_TRAP, (ctx, c) -> true),
                DueaScriptsB.recover("grave_anoya#recover").build());

        // Ritual Beast Ulti-Gaiapelio
        add(r, 56655675L,
                on("procedure", EffectType.CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 3 && oneEachBeast(mats)).build(),
                rule("only_extra", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("gaia_negate", EffectType.QUICK).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.wasSpecialSummoned(ctx.source()) && ctx.respondingTo() != null
                                && (ctx.respondingTo().effect().type() == EffectType.CARD_ACTIVATION || monsterEffect(ctx.respondingTo())))
                        .cost(Cost.choose("ygocraft.select.banish_hand_card", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> arch(c, "Ritual Beast")).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }).build());

        // Chaofeng, Phantom of the Yang Zing
        add(r, 19048328L,
                on("cf_record", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || s.type() != SummonType.SYNCHRO) return;
                    int mask = SYNCHRO_FLAG;
                    for (CardInstance m : ctx.synchroMaterialCards(ctx.source()))
                        if (arch(m, "Yang Zing") && m.data.isMonster()) mask |= 1 << m.data.monster().attribute().ordinal();
                    ctx.setCardCounter(ctx.source(), CHAOFENG, mask);
                }).build(),
                on("cf_watch", EffectType.CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    int mask = 0;
                    for (DuelEvent e : events) {
                        if (!(e instanceof DuelEvent.CardDestroyed d)) continue;
                        CardInstance c = ctx.state().card(d.uid());
                        if (c != null && c.data.isMonster() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()
                                && ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE) mask |= 1 << c.data.monster().attribute().ordinal();
                    }
                    if (mask != 0 && ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.setCardCounter(ctx.source(), FALLEN, mask);
                })).build(),
                rule("cf_mute", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, (ctx, c) -> up(ctx.source())
                        && c.controller() == ctx.opponent() && c.data.isMonster()
                        && (ctx.cardCounter(ctx.source(), CHAOFENG) & 1 << c.data.monster().attribute().ordinal()) != 0),
                on("grave_cf_tuner", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.previousCardCounter(ctx.source(), CHAOFENG) != 0
                                && !tuners(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = tuners(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("cf_call", EffectType.TRIGGER).optional().oncePerTurn().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && up(ctx.source()) && d.uid() != ctx.source().uid
                                && ctx.cardCounter(ctx.source(), FALLEN) != 0 && !wyrms(ctx).isEmpty()
                                && ctx.state().card(d.uid()) != null && ctx.controllerWhenItLeftTheField(ctx.state().card(d.uid())) == ctx.opponent())
                        .resolve(ctx -> {
                            List<CardInstance> found = wyrms(ctx);
                            if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            ctx.specialSummon(ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst(), ctx.controller(),
                                    BattlePosition.FACE_UP_DEFENSE);
                            ctx.shuffleDeck(ctx.controller());
                        }).build());
    }

    private static List<CardInstance> nekrozSpells(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isSpell() && arch(c, "Nekroz")).toList();
    }

    private static List<CardInstance> everythingElse(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c != ctx.source() && c.zone() != ZoneType.OVERLAY
                && (c.zone().isOnField() || c.zone() == ZoneType.GRAVEYARD)).toList();
    }

    /** 1 « Ritual Beast Ulti » + 1 « Ritual Beast Tamer » + 1 « Spiritual Beast », chacun dans un rôle distinct. */
    private static boolean oneEachBeast(List<CardInstance> m) {
        for (int u = 0; u < 3; u++) for (int t = 0; t < 3; t++) {
            if (u == t) continue;
            CardInstance s = m.get(3 - u - t);
            if (arch(m.get(u), "Ritual Beast Ulti") && arch(m.get(t), "Ritual Beast Tamer") && arch(s, "Spiritual Beast")
                    && m.stream().allMatch(c -> c.data.isMonster())) return true;
        }
        return false;
    }

    private static List<CardInstance> tuners(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().isTuner()).toList();
    }

    private static List<CardInstance> wyrms(EffectContext ctx) {
        int mask = ctx.cardCounter(ctx.source(), FALLEN);
        if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return List.of();
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().race() == MonsterRace.WYRM && (mask & 1 << c.data.monster().attribute().ordinal()) != 0
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Void Vanishment
        add(r, 78748366L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("vv_seek", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && !voids(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.discard", ctx -> ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS) ? List.of()
                                : ctx.state().player(ctx.controller()).hand(), 1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField() || !ctx.source().isFaceUp()) return;
                            List<CardInstance> found = voids(ctx);
                            if (!found.isEmpty()) {
                                ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                                ctx.shuffleDeck(ctx.controller());
                            }
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (c2, c) -> !arch(c, "Infernoid"));
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_MATCHING, (c2, c) -> !arch(c, "Infernoid"));
                        }).build(),
                on("vv_battle", EffectType.TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && ctx.source().isFaceUp() && duel(ctx) != null)
                        .cost(Cost.sending(Cost.of(ctx -> duel(ctx) != null, ctx -> {
                            List<CardInstance> d = duel(ctx);
                            ctx.setCostValue(d.get(0).uid * 100_000 + d.get(1).uid);
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> {
                            for (int uid : new int[]{ctx.costValue() / 100_000, ctx.costValue() % 100_000}) {
                                CardInstance c = ctx.state().card(uid);
                                if (c != null && (c.zone() == ZoneType.MONSTER_ZONE || c.zone() == ZoneType.GRAVEYARD) && ctx.canBanish())
                                    ctx.banish(c);
                            }
                        }).build());

        // Void Purification
        add(r, 61965407L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                rule("only_infernoid", RestrictionKind.SENT_TO_GRAVEYARD_UNLESS, (ctx, self) -> ctx.state().player(ctx.controller())
                        .monsters().stream().allMatch(c -> c.isFaceUp() && arch(c, "Infernoid"))),
                on("vp_recover", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> standby(ctx, e, ctx.opponent()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && arch(c, "Infernoid")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone().isOnField() && ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD) ctx.returnToHand(t);
                        }).build(),
                on("vp_return", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> standby(ctx, e, ctx.controller()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                                && c.data.isMonster() && arch(c, "Infernoid")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone().isOnField() && ctx.isStillValidTarget(t) && t.zone() == ZoneType.BANISHED) ctx.sendToGraveyard(t);
                        }).build());

        // Statue of Anguish Pattern
        add(r, 23626223L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> ctx.specialSummonAsTrapMonster(new com.ygocraft.engine.card.MonsterData(MonsterFrame.EFFECT,
                                java.util.Set.of(), com.ygocraft.engine.card.Attribute.EARTH, MonsterRace.ROCK, 7, 0, 2500),
                                ctx.choosePosition(ctx.source()))).build(),
                rule("anguish_shield", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, (ctx, c) -> c == ctx.source() && c.isTrapMonster()
                        && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(o -> o != c && o.isTrapMonster())),
                on("anguish_break", EffectType.TRIGGER).optional().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.SPELL_TRAP_ZONE
                                && m.to() == ZoneType.MONSTER_ZONE && m.uid() != ctx.source().uid && ctx.source().isTrapMonster()
                                && ctx.state().card(m.uid()).controller() == ctx.controller())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());

        // Cybernetic Fusion Support (la Fusion elle-même est dans Polymerization / Power Bond…)
        add(r, 58199906L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .cost(Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > 1,
                        ctx -> ctx.payLifePoints(ctx.state().player(ctx.controller()).lifePoints() / 2)))
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CYBERNETIC_FUSION_SUPPORT, (c2, c) -> false)).build());

        // Powerful Rebirth
        com.ygocraft.engine.effect.EffectParts.CardFilter reborn = (ctx, c) -> up(c) && ctx.source().zone().isOnField()
                && ctx.source().isFaceUp() && ctx.cardCounter(c, REBIRTH) == ctx.source().uid + 1;
        add(r, 84298614L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && c.data.monster().hasLevel() && c.data.monster().levelAtMost(4)
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.source().zone().isOnField() || !ctx.isStillValidTarget(t) || t.zone() != ZoneType.GRAVEYARD
                                    || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) ctx.setCardCounter(t, REBIRTH, ctx.source().uid + 1);
                        }).build(),
                rule("rebirth_level", RestrictionKind.LEVEL_PLUS_ONE, reborn),
                on("rebirth_stats", EffectType.CONTINUOUS).aura(new StatAura(reborn, 100, 100)).build(),
                on("rebirth_link", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !ctx.source().zone().isOnField() || !ctx.source().isFaceUp()) return;
                    CardInstance c = ctx.state().card(d.uid());
                    if (c != null && ctx.previousCardCounter(c, REBIRTH) == ctx.source().uid + 1) ctx.destroy(ctx.source());
                }).build());

        // Fiend Griefing
        add(r, 60743819L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && c.data.isMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.GRAVEYARD) return;
                    if (ctx.shuffleIntoDeckOf(t, t.owner) == null) return;
                    List<CardInstance> fiends = ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()
                            && c.data.monster().race() == MonsterRace.FIEND && ctx.canReachGraveyard(c)).toList();
                    if (fiends.isEmpty() || ctx.chooseOption(ctx.controller(), "ygocraft.select.send_fiend_too",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) return;
                    ctx.then();
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", fiends, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    private static List<CardInstance> voids(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> !c.data.isMonster() && arch(c, "Void")
                && !Filters.hasName(c, "Void Vanishment") && !Filters.hasName(c, "Null and Void")).toList();
    }

    /**
     * Votre « Infernoid » qui vient de combattre un monstre adverse, puis ce monstre ({@code null} sinon). Le moteur détruit les
     * monstres avant de relever les déclencheurs : un monstre détruit au combat (au Cimetière) reste bannissable.
     */
    private static List<CardInstance> duel(EffectContext ctx) {
        int[] b = ctx.lastBattle();
        if (b == null || b[1] < 0) return null;
        for (int i = 0; i < 2; i++) {
            CardInstance mine = ctx.state().card(b[i]), foe = ctx.state().card(b[1 - i]);
            if (mine != null && foe != null && involved(ctx, mine, ctx.controller()) && involved(ctx, foe, ctx.opponent())
                    && arch(mine, "Infernoid")) return List.of(mine, foe);
        }
        return null;
    }

    private static boolean involved(EffectContext ctx, CardInstance c, int player) {
        return c.zone() == ZoneType.MONSTER_ZONE ? c.controller() == player
                : c.zone() == ZoneType.GRAVEYARD && ctx.wasDestroyedByBattleThisTurn(c) && ctx.controllerWhenItLeftTheField(c) == player;
    }

    private static void monsters(CardScriptRegistry r) {
        // Junk Anchor — la substitution « Synchron » est dans MaterialRules.
        add(r, 25148255L, on("anchor", EffectType.IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .cost(Cost.choose("ygocraft.select.discard", ctx -> ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS) ? List.of()
                        : ctx.state().player(ctx.controller()).hand(), 1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && arch(c, "Junk") && !c.data.monster().isTuner() && ctx.canBeSpecialSummoned(c)
                        && ctx.state().player(ctx.controller()).extraDeck().stream().anyMatch(s -> synchronSynchro(s)
                                && MaterialRules.synchro(s.data, List.of(ctx.source().data, c.data)))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), self = ctx.source();
                    if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.GRAVEYARD
                            || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)) || !up(self)) return;
                    List<CardInstance> pair = List.of(self, t);
                    List<CardInstance> options = ctx.state().player(ctx.controller()).extraDeck().stream().filter(s -> synchronSynchro(s)
                            && ctx.synchroMaterialSets(s).stream().anyMatch(m -> m.size() == 2 && m.containsAll(pair))).toList();
                    if (options.isEmpty()) return;
                    CardInstance synchro = ctx.select("ygocraft.select.synchro_monster", options, 1, 1).getFirst();
                    ctx.then();
                    ctx.banishWhenItLeaves(self);
                    ctx.banishWhenItLeaves(t);
                    ctx.synchroSummon(synchro, pair, ctx.choosePosition(synchro));
                }).build());

        // Magma Dragon
        add(r, 95833645L, on("magma", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .condition(CrosScriptsE::onlyWyrmsSummoned)
                .cost(Cost.of(CrosScriptsE::onlyWyrmsSummoned, ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                        (c2, c) -> c2.race(c) != MonsterRace.WYRM)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().race() == MonsterRace.WYRM && !Filters.hasName(c, "Magma Dragon")
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.GRAVEYARD
                            || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    if (ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) ctx.negateEffects(t);
                }).build());
    }

    private static boolean synchronSynchro(CardInstance s) {
        return s.data.isMonster() && s.data.monster().frame() == MonsterFrame.SYNCHRO && s.data.text().split("\n", 2)[0].contains("Synchron\"");
    }

    private static boolean onlyWyrmsSummoned(EffectContext ctx) {
        return ctx.specialSummonsThisTurn(ctx.controller()).stream().allMatch(d -> d.monster().race() == MonsterRace.WYRM);
    }
}
