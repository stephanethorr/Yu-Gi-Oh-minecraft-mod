package com.ygocraft.cards.docs;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.lon.LonScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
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
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Dimension of Chaos, lot A : la famille « D/D » et « Dark Contract ». */
final class DocsScriptsA {
    private DocsScriptsA() {}

    static void register(CardScriptRegistry r) {
        contracts(r);
        monsters(r);
        extraDeck(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        List<EffectDefinition> all = new ArrayList<>();
        for (var b : effects) all.add(b.build());
        r.register(new SimpleScript(id, all));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean dd(CardInstance c) { return Filters.isArchetype(c, "D/D"); }

    private static boolean ddd(CardInstance c) { return Filters.isArchetype(c, "D/D/D"); }

    private static boolean contract(CardInstance c) { return Filters.isArchetype(c, "Dark Contract"); }

    private static boolean monster(CardInstance c) { return c.data.isMonster(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.controller() == ctx.controller(); }

    private static boolean sourceInGrave(EffectContext ctx) { return ctx.source().zone() == ZoneType.GRAVEYARD; }

    private static List<CardInstance> deck(EffectContext ctx, CardFilter f) {
        return me(ctx).deck().stream().filter(c -> f.test(ctx, c)).toList();
    }

    private static void search(EffectContext ctx, CardFilter f) {
        List<CardInstance> found = deck(ctx, f);
        if (found.isEmpty()) return;
        ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
        ctx.shuffleDeck(ctx.controller());
    }

    private static void summon(EffectContext ctx, CardInstance c) { ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c)); }

    private static boolean summonable(EffectContext ctx, CardInstance c) { return monster(c) && ctx.canBeSpecialSummoned(c); }

    private static boolean summoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP;
    }

    private static boolean effectDamageToMe(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.EffectDamage d && d.player() == ctx.controller() && d.amount() > 0
                && ctx.state().battleStep() != BattleStep.DAMAGE;
    }

    private static Cost banishSelfFromGrave() {
        return Cost.banishing(Cost.of(ctx -> sourceInGrave(ctx) && ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())));
    }

    // ------------------------------------------------------------------ « Dark Contract »

    /** « Once per turn, during your Standby Phase: Take 1000 damage. » (obligatoire) */
    private static EffectDefinition.Builder toll() {
        return on("contract_toll", EffectType.TRIGGER).oncePerTurn().inflictsDamage(EffectParts.DamageThreat.CONTROLLER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                        && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                .resolve(ctx -> { if (up(ctx.source())) ctx.inflictDamage(ctx.controller(), 1000); });
    }

    private static EffectDefinition.Builder activation() { return on("activate", EffectType.CARD_ACTIVATION); }

    private static void contracts(CardScriptRegistry r) {
        // Dark Contract with the Gate
        CardFilter ddMonster = (ctx, c) -> monster(c) && dd(c);
        add(r, 46372010L, activation(),
                on("gate_fetch", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !deck(ctx, ddMonster).isEmpty())
                        .resolve(ctx -> { if (up(ctx.source())) search(ctx, ddMonster); }),
                toll());

        // Dark Contract with the Swamp King
        add(r, 73360025L, activation(),
                on("swamp_fusion", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && !options(ctx, Fuse.SWAMP).isEmpty())
                        .resolve(ctx -> { if (up(ctx.source())) fuse(ctx, Fuse.SWAMP); }),
                toll());

        // Dark Contract with the Witch
        add(r, 9765723L, activation(),
                on("witch_curse", EffectType.QUICK).hardOncePerTurn().destroysTargets().threatensMonsters()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                                ctx -> me(ctx).hand().stream().filter(c -> dd(c) || contract(c)).toList(), 1,
                                (ctx, l) -> l.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                on("witch_pact", EffectType.CONTINUOUS).aura(new EffectParts.StatAura((ctx, c) -> mine(ctx, c) && monsterUp(c)
                        && ctx.race(c) == com.ygocraft.engine.card.MonsterRace.FIEND && ctx.state().turnPlayer() != ctx.controller(), 1000, 0)),
                toll());

        // Dark Contract with Errors
        add(r, 37209439L, activation(),
                on("errors_void", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && dd(c)))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            int self = ctx.source().uid;
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                                    (x, c) -> c.uid != self && c.data.isTrap() && c.zone().isOnField());
                        }),
                toll());

        // Contract Laundering
        add(r, 46259438L, activation().drawsCards()
                .condition(ctx -> !myContracts(ctx).isEmpty() && !me(ctx).deck().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> list = myContracts(ctx);
                    if (list.isEmpty()) return;
                    List<Integer> uids = list.stream().map(c -> c.uid).toList();
                    ctx.destroyAll(list);
                    int destroyed = (int) uids.stream().map(u -> ctx.state().card(u))
                            .filter(c -> c == null || c.zone() != ZoneType.SPELL_TRAP_ZONE).count();
                    if (destroyed == 0) return;
                    int before = me(ctx).hand().size();
                    ctx.draw(ctx.controller(), destroyed);
                    int drawn = me(ctx).hand().size() - before;
                    if (drawn > 0) ctx.gainLifePoints(ctx.controller(), drawn * 1000);
                }));

        // D/D/D Contract Change
        CardFilter banishable = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && monster(c) && ddd(c)
                && c.data.monster().atk() > 0;
        CardFilter pendulum = (ctx, c) -> dd(c) && c.data.isMonster() && c.data.monster().isPendulum() && c.data.monster().level() <= 4;
        add(r, 811734L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> LonScripts.opponentDeclaredAttack(ctx) && ctx.canBanishFromGraveyard()
                                && !graveOf(ctx, banishable).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = graveOf(ctx, banishable);
                            CardInstance attacker = ctx.attacker();
                            if (found.isEmpty()) return;
                            CardInstance sacrificed = ctx.select("ygocraft.select.banish_graveyard", found, 1, 1).getFirst();
                            int atk = sacrificed.data.monster().atk(), uid = sacrificed.uid;
                            ctx.banish(sacrificed);
                            CardInstance gone = ctx.state().card(uid);
                            if (gone != null && gone.zone() == ZoneType.BANISHED && attacker != null && monsterUp(attacker))
                                ctx.modifyStats(attacker, -atk, 0);
                        }),
                on("contract_recruit", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> LonScripts.opponentDeclaredAttack(ctx) && !deck(ctx, pendulum).isEmpty())
                        .resolve(ctx -> search(ctx, pendulum)));

        // D/D/D Human Resources
        add(r, 72648577L, activation()
                .condition(ctx -> resources(ctx).size() >= 3)
                .resolve(ctx -> {
                    List<CardInstance> pool = resources(ctx);
                    if (pool.size() < 3) return;
                    List<CardInstance> picked = ctx.select("ygocraft.select.shuffle_three", pool, 3, 3);
                    for (CardInstance c : picked) if (c.zone() == ZoneType.HAND) ctx.reveal(c);
                    for (CardInstance c : picked) ctx.shuffleIntoDeckOf(c, c.owner);
                    CardFilter ddMon = (x, c) -> monster(c) && dd(c);
                    List<CardInstance> found = deck(ctx, ddMon);
                    if (found.size() >= 2 && ctx.chooseOption(ctx.controller(), "ygocraft.select.resources_search",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0) {
                        ctx.select("ygocraft.select.add_to_hand", found, 2, 2).forEach(ctx::returnToHand);
                        ctx.shuffleDeck(ctx.controller());
                    }
                }));
    }

    private static List<CardInstance> graveOf(EffectContext ctx, CardFilter f) {
        return me(ctx).graveyard().stream().filter(c -> f.test(ctx, c)).toList();
    }

    private static List<CardInstance> myContracts(EffectContext ctx) {
        return me(ctx).spellTraps().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && contract(c)).toList();
    }

    /** Human Resources : monstres « D/D » de la main, du Terrain, du Cimetière et cartes « D/D » des Zones Pendule. */
    private static List<CardInstance> resources(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : me(ctx).hand()) if (monster(c) && dd(c)) out.add(c);
        for (CardInstance c : me(ctx).monsters()) if (c.isFaceUp() && dd(c)) out.add(c);
        for (CardInstance c : me(ctx).graveyard()) if (monster(c) && dd(c)) out.add(c);
        for (CardInstance c : me(ctx).pendulumScales()) if (dd(c)) out.add(c);
        return out;
    }

    // ------------------------------------------------------------------ Fusions « D/D » (Slimes et Contrat)

    private enum Fuse { HAND_WITH_SOURCE, GRAVE_WITH_SOURCE, SWAMP }

    private static List<CardInstance> materialPool(EffectContext ctx, Fuse how, CardInstance fusion) {
        List<CardInstance> pool = new ArrayList<>();
        if (how == Fuse.GRAVE_WITH_SOURCE) {
            if (ctx.canBanishFromGraveyard()) for (CardInstance c : me(ctx).graveyard()) if (monster(c)) pool.add(c);
        } else {
            for (CardInstance c : me(ctx).hand()) if (monster(c)) pool.add(c);
            if (how == Fuse.SWAMP) {
                pool.addAll(me(ctx).monsters());
                if (dd(fusion) && ctx.canBanishFromGraveyard()) for (CardInstance c : me(ctx).graveyard()) if (monster(c)) pool.add(c);
            }
            if (ctx.chainMaterial()) LobScripts.addChainMaterials(ctx, pool);
        }
        pool.removeIf(c -> !MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c)));
        return pool;
    }

    /** Tous les ensembles de Matériels valables (avec la source pour les Slimes), et la zone de l'Extra Deck disponible. */
    private static List<List<CardInstance>> materialSets(EffectContext ctx, Fuse how, CardInstance fusion) {
        List<List<CardInstance>> out = new ArrayList<>();
        combine(ctx, fusion, materialPool(ctx, how, fusion), MaterialRules.fusionCount(fusion.data), 0, new ArrayList<>(), out);
        if (how != Fuse.SWAMP) out.removeIf(s -> !s.contains(ctx.source()));
        boolean zone = ctx.canBeSpecialSummonedFromExtra(fusion);
        out.removeIf(s -> !zone && s.stream().noneMatch(c -> c.zone() == ZoneType.MONSTER_ZONE));
        return out;
    }

    private static void combine(EffectContext ctx, CardInstance fusion, List<CardInstance> pool, int n, int from,
                                List<CardInstance> chosen, List<List<CardInstance>> out) {
        if (chosen.size() == n) {
            if (MaterialRules.fusion(fusion.data, chosen.stream().map(ctx::materialData).toList())) out.add(List.copyOf(chosen));
            return;
        }
        for (int i = from; i < pool.size(); i++) {
            chosen.add(pool.get(i));
            combine(ctx, fusion, pool, n, i + 1, chosen, out);
            chosen.removeLast();
        }
    }

    private static List<CardInstance> options(EffectContext ctx, Fuse how) {
        if (ctx.isRuleActive(RestrictionKind.NO_FUSION_SUMMONS)) return List.of();
        return me(ctx).extraDeck().stream().filter(f -> f.data.monster().frame() == MonsterFrame.FUSION
                && !f.data.text().contains("You do not use \"Polymerization\"")
                && (how == Fuse.SWAMP ? f.data.monster().race() == com.ygocraft.engine.card.MonsterRace.FIEND : ddd(f))
                && !ctx.specialSummonBlocked(f) && !ctx.controlsUniqueCopy(f) && !materialSets(ctx, how, f).isEmpty()).toList();
    }

    private static void fuse(EffectContext ctx, Fuse how) {
        List<CardInstance> options = options(ctx, how);
        if (options.isEmpty()) return;
        CardInstance fusion = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
        List<List<CardInstance>> sets = materialSets(ctx, how, fusion);
        int n = MaterialRules.fusionCount(fusion.data);
        List<CardInstance> mats = new ArrayList<>();
        if (how != Fuse.SWAMP) mats.add(ctx.source());
        while (mats.size() < n) {
            List<CardInstance> next = sets.stream().filter(s -> s.containsAll(mats)).flatMap(List::stream)
                    .filter(c -> !mats.contains(c)).distinct().toList();
            mats.add(ctx.select("ygocraft.select.fusion_materials", next, 1, 1).getFirst());
        }
        var position = ctx.choosePosition(fusion);
        boolean done;
        if (how == Fuse.GRAVE_WITH_SOURCE) done = ctx.fusionSummonBanishingFromFieldOrGraveyard(fusion, mats);
        else {
            Set<ZoneType> normal = how == Fuse.HAND_WITH_SOURCE ? Set.of(ZoneType.HAND)
                    : Set.of(ZoneType.HAND, ZoneType.MONSTER_ZONE, ZoneType.GRAVEYARD);
            if (LobScripts.useChain(ctx, fusion, mats, normal)) {
                done = ctx.fusionSummonBanishing(fusion, mats);
                if (done) LobScripts.chainMaterialPrice(ctx, fusion);
            } else done = how == Fuse.SWAMP ? ctx.fusionSummonSendingOrBanishing(fusion, mats) : ctx.fusionSummon(fusion, mats);
        }
        if (done) ctx.summonedInPosition(fusion, position);
    }

    // ------------------------------------------------------------------ monstres « D/D »

    /** « You cannot Pendulum Summon monsters, except "D/D" monsters. This effect cannot be negated. » */
    private static EffectDefinition.Builder pendulumLock() {
        return on("pend_lock_unnegatable", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CONTROLLER_CANNOT_PENDULUM_SUMMON_MATCHING, (ctx, c) -> !dd(c));
    }

    /** « Once per turn, during your Standby Phase: … this card's Pendulum Scale …, then destroy … » (Galilei, Kepler). */
    private static EffectDefinition.Builder savantScale(int step) {
        return on("pend_savant", EffectType.TRIGGER).oncePerTurn().threatensMonsters()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                        && ctx.state().turnPlayer() == ctx.controller())
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (!me(ctx).pendulumScales().contains(self)) return;
                    int old = ctx.pendulumScale(self);
                    int delta = step > 0 ? Math.min(2, 10 - old) : -Math.min(2, old - 1);
                    if (step > 0 ? delta <= 0 : delta >= 0) return;
                    ctx.shiftPendulumScale(self, delta);
                    int scale = ctx.pendulumScale(self);
                    if (scale == old) return;
                    ctx.then();
                    List<CardInstance> doomed = me(ctx).monsters().stream().filter(c -> c.isFaceUp() && !dd(c)
                            && c.data.isMonster() && c.data.monster().hasLevel() && ctx.level(c) > 0
                            && (step > 0 ? ctx.levelAtMost(c, scale) : !ctx.levelAtMost(c, scale - 1))).toList();
                    if (!doomed.isEmpty()) ctx.destroyAll(doomed);
                });
    }

    private static void monsters(CardScriptRegistry r) {
        // D/D Berfomet
        CardFilter lesser = (ctx, c) -> mine(ctx, c) && monsterUp(c) && dd(c) && c.data.isMonster() && c.data.monster().hasLevel()
                && ctx.level(c) > 0 && !Filters.hasName(c, "D/D Berfomet");
        add(r, 19808608L, on("berfomet_level", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.declaring("ygocraft.select.declare_level_one_to_eight",
                        ctx -> java.util.stream.IntStream.rangeClosed(1, 8).mapToObj(i -> "ygocraft.option.level_" + i).toList()))
                .target(Targeting.exactly(1, lesser))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.setLevelThisTurn(t, ctx.costValue() + 1);
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (x, c) -> !dd(c));
                }));

        // D/D Swirl Slime
        CardFilter ddInHand = (ctx, c) -> c.zone() == ZoneType.HAND && dd(c) && summonable(ctx, c);
        add(r, 45206713L,
                on("swirl_fusion", EffectType.IGNITION).fromHand().hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && !options(ctx, Fuse.HAND_WITH_SOURCE).isEmpty())
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.HAND) fuse(ctx, Fuse.HAND_WITH_SOURCE); }),
                on("grave_swirl", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> sourceInGrave(ctx) && room(ctx) && me(ctx).hand().stream().anyMatch(c -> ddInHand.test(ctx, c)))
                        .cost(banishSelfFromGrave())
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).hand().stream().filter(c -> ddInHand.test(ctx, c)).toList();
                            if (found.isEmpty() || !room(ctx)) return;
                            summon(ctx, ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst());
                        }));

        // D/D Necro Slime
        add(r, 72291412L, on("grave_necro", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> sourceInGrave(ctx) && !options(ctx, Fuse.GRAVE_WITH_SOURCE).isEmpty())
                .resolve(ctx -> { if (sourceInGrave(ctx)) fuse(ctx, Fuse.GRAVE_WITH_SOURCE); }));

        // D/D Savant Galilei
        CardFilter mineToHand = (ctx, c) -> mine(ctx, c) && up(c) && (dd(c) || contract(c));
        add(r, 74605254L, pendulumLock(), savantScale(2),
                on("galilei_recall", EffectType.QUICK).fromHand().hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.discard(ctx.source()))))
                        .target(Targeting.exactly(1, mineToHand))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // D/D Savant Kepler
        CardFilter otherDd = (ctx, c) -> c != ctx.source() && mine(ctx, c) && up(c) && dd(c);
        CardFilter contractCard = (ctx, c) -> contract(c);
        add(r, 11609969L, pendulumLock(), savantScale(-2),
                on("kepler#recall", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when(DocsScriptsA::summoned)
                        .target(Targeting.exactly(1, otherDd))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                on("kepler#contract", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when(DocsScriptsA::summoned)
                        .condition(ctx -> !deck(ctx, contractCard).isEmpty())
                        .resolve(ctx -> search(ctx, contractCard)));

        // D/D/D Rebel King Leonidas
        add(r, 92536468L,
                on("pend_leonidas", EffectType.TRIGGER).optional().canMissTiming().destroysSpellTraps(ctx -> false)
                        .when(DocsScriptsA::effectDamageToMe)
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!me(ctx).pendulumScales().contains(self)) return;
                            ctx.destroy(self);
                            if (self.zone() != ZoneType.SPELL_TRAP_ZONE)
                                ctx.restrictThisTurn(RestrictionKind.EFFECT_DAMAGE_TO_RECOVERY, (x, c) -> true);
                        }),
                on("leonidas_rise", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .recoversLp(EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && effectDamageToMe(ctx, e))
                        .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.recentEvents().stream()
                                .filter(e -> e instanceof DuelEvent.EffectDamage d && d.player() == ctx.controller())
                                .mapToInt(e -> ((DuelEvent.EffectDamage) e).amount()).sum())))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.HAND || !room(ctx) || !ctx.canBeSpecialSummoned(self)) return;
                            if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self)))
                                ctx.gainLifePoints(ctx.controller(), ctx.costValue());
                        }),
                on("leonidas_shell", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CONTROLLER_TAKES_NO_EFFECT_DAMAGE, (ctx, c) -> true));

        // D/D/D Oblivion King Abyss Ragnarok
        CardFilter graveDd = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && dd(c) && summonable(ctx, c);
        CardFilter graveDdd = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && ddd(c) && summonable(ctx, c);
        add(r, 74069667L,
                on("pend_abyss", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .inflictsDamage(EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type().isSpecial() && s.player() == ctx.controller()
                                && ctx.state().card(s.uid()) != null && dd(ctx.state().card(s.uid()))
                                && ctx.state().battleStep() != BattleStep.DAMAGE)
                        .condition(ctx -> room(ctx))
                        .target(Targeting.exactly(1, graveDd))
                        .resolve(ctx -> {
                            ctx.halveBattleDamageThisTurn(ctx.opponent());
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx) && ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)))
                                ctx.inflictDamage(ctx.controller(), 1000);
                        }),
                on("abyss_call", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .when(DocsScriptsA::summoned)
                        .condition(DocsScriptsA::room)
                        .target(Targeting.exactly(1, graveDdd))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) summon(ctx, t);
                        }),
                on("abyss_banish", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute",
                                ctx -> me(ctx).monsters().stream().filter(c -> c != ctx.source() && dd(c) && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, l) -> l.forEach(ctx::tribute)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !mine(ctx, c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }));
    }

    // ------------------------------------------------------------------ Extra Deck

    private static List<CardInstance> captives(EffectContext ctx, CardInstance battling) {
        return ctx.state().player(ctx.opponent()).monsters().stream()
                .filter(c -> c.isFaceUp() && c != battling && !c.isToken()).toList();
    }

    private static CardInstance battleFoe(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        return a == ctx.source() ? t : a;
    }

    private static void extraDeck(CardScriptRegistry r) {
        // D/D/D Wave Oblivion King Caesar Ragnarok
        CardFilter recall = (ctx, c) -> c != ctx.source() && mine(ctx, c) && up(c) && (dd(c) || contract(c));
        add(r, 27873305L, on("ragnarok_capture", EffectType.TRIGGER).optional().oncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a
                        && (a.attackerUid() == ctx.source().uid || a.targetUid() == ctx.source().uid))
                .condition(ctx -> !captives(ctx, battleFoe(ctx)).isEmpty())
                .target(Targeting.exactly(1, recall))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int uid = t.uid;
                    ctx.returnToHand(t);
                    CardInstance gone = ctx.state().card(uid);
                    if (gone != null && gone.zone().isOnField()) return;
                    CardInstance self = ctx.source();
                    if (!monsterUp(self) || me(ctx).freeSpellTrapZone() < 0) return;
                    List<CardInstance> found = captives(ctx, battleFoe(ctx));
                    if (found.isEmpty()) return;
                    CardInstance prey = ctx.select("ygocraft.select.equip_monster", found, 1, 1).getFirst();
                    int atk = Math.max(0, prey.data.monster().atk());
                    if (ctx.equipMonster(prey, self)) ctx.adjustEquipBonus(prey, atk, 0);
                }));

        // D/D/D Duo-Dawn King Kali Yuga
        add(r, 15939229L,
                on("kali_dawn", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || s.type() != SummonType.XYZ) return;
                    int self = ctx.source().uid;
                    CardFilter others = (x, c) -> c.uid != self && c.zone().isOnField();
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, others);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, others);
                    ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, others);
                }),
                on("kali_wipe", EffectType.QUICK).oncePerTurn().destroysSpellTraps(ctx -> !spellsOnField(ctx).isEmpty())
                        .condition(ctx -> monsterUp(ctx.source()) && !spellsOnField(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.destroyAll(spellsOnField(ctx))),
                on("kali_reset", EffectType.IGNITION)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && contract(c) && (c.data.isSpell() || c.data.isTrap()) && me(ctx).freeSpellTrapZone() >= 0))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.setFromHand(ctx.target(0)); }));

        // D/D/D Wave King Caesar
        CardFilter contractCard = (ctx, c) -> contract(c);
        add(r, 3758046L,
                on("caesar_recall", EffectType.QUICK).hardOncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && (ctx.state().phase() == Phase.BATTLE
                                || ctx.state().phase() == Phase.MAIN1 && ctx.state().turnNumber() > 1))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.atEndOfBattlePhase(hook -> hook.applyOutsideChain(end -> {
                            List<CardInstance> dead = me(end).graveyard().stream()
                                    .filter(c -> end.destroyedOnFieldThisTurn(c) && summonable(end, c)).toList();
                            int free = (int) end.freeMonsterZoneCodes().stream().filter(z -> z / 5 == end.controller()).count();
                            if (dead.isEmpty() || free == 0) return;
                            List<CardInstance> picked = dead.size() <= free ? dead
                                    : end.select("ygocraft.select.special_summon", dead, free, free);
                            var positions = picked.stream().map(end::choosePosition).toList();    // toutes les questions d'abord
                            int count = 0;
                            for (int i = 0; i < picked.size(); i++)
                                if (end.specialSummon(picked.get(i), end.controller(), positions.get(i))) count++;
                            int total = count * 1000;
                            if (count > 0) end.atNextStandbyPhase(standby -> standby.inflictDamage(standby.controller(), total));
                        }))),
                on("caesar_pact", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && sourceInGrave(ctx))
                        .condition(ctx -> !deck(ctx, contractCard).isEmpty())
                        .resolve(ctx -> search(ctx, contractCard)));
    }

    private static List<CardInstance> spellsOnField(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (int p = 0; p < 2; p++) {
            var ps = ctx.state().player(p);
            out.addAll(ps.spellTraps());
            if (ps.fieldZone() != null && !out.contains(ps.fieldZone())) out.add(ps.fieldZone());
        }
        return out;
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Super Rush Headlong
        List<Attribute> attributes = java.util.Arrays.stream(Attribute.values()).filter(a -> a != Attribute.DIVINE).toList();
        add(r, 48422921L, activation()
                .condition(ctx -> ctx.state().phase() == Phase.BATTLE
                        || ctx.state().phase() == Phase.MAIN1 && ctx.state().turnNumber() > 1)
                .cost(Cost.declaring("ygocraft.select.declare_attribute", ctx -> attributes.stream()
                        .map(a -> "ygocraft.attribute." + a.name().toLowerCase(java.util.Locale.ROOT)).toList()))
                .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && monsterUp(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    int uid = t.uid, life = t.incarnation();
                    Attribute declared = attributes.get(ctx.costValue());
                    ctx.atDamageStepStartsThisTurn(start -> {
                        CardInstance mine = start.state().card(uid);
                        if (mine == null || mine.incarnation() != life || !monsterUp(mine)) return;
                        CardInstance foe = start.attacker() == mine ? start.attackTarget() : start.attackTarget() == mine ? start.attacker() : null;
                        if (foe != null && foe.controller() != start.controller() && start.hasAttribute(foe, declared)) start.destroy(foe);
                    });
                }));
    }
}
