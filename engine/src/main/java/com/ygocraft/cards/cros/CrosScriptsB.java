package com.ygocraft.cards.cros;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Crossed Souls, lot B : Musique, Peluchimaux, Lutins Tranchants, Frourreurs. */
final class CrosScriptsB {
    private CrosScriptsB() {}

    static void register(CardScriptRegistry r) {
        melodious(r);
        fluffals(r);
        fusions(r);
        spellsAndTraps(r);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, com.ygocraft.engine.effect.EffectParts.CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean upMonster(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean inZone(EffectContext ctx, ZoneType z) { return ctx.source().zone() == z; }

    private static boolean arch(CardInstance c, String x) { return Filters.isArchetype(c, x); }

    private static boolean monsterOf(CardInstance c, String x) { return c.data.isMonster() && arch(c, x); }

    private static List<CardInstance> where(List<CardInstance> l, Predicate<CardInstance> p) { return l.stream().filter(p).toList(); }

    private static boolean sentToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    // =========================================================================== Fusions avec matériels choisis

    private static boolean frightfur(CardInstance f) { return arch(f, "Frightfur"); }

    /** Ensembles de {@code n} Matériels de {@code pool} valides pour {@code f} et acceptés par {@code keep}. */
    private static List<List<CardInstance>> sets(EffectContext ctx, CardInstance f, List<CardInstance> pool,
                                                 Predicate<List<CardInstance>> keep) {
        List<CardInstance> usable = where(pool, c -> MaterialRules.fusionMaterial(f.data, ctx.materialData(c)));
        List<List<CardInstance>> out = new ArrayList<>();
        combine(ctx, f, usable, new ArrayList<>(), 0, MaterialRules.fusionCount(f.data), keep, out);
        return out;
    }

    private static void combine(EffectContext ctx, CardInstance f, List<CardInstance> pool, List<CardInstance> chosen, int from, int n,
                                Predicate<List<CardInstance>> keep, List<List<CardInstance>> out) {
        if (chosen.size() == n) {
            if (keep.test(chosen) && MaterialRules.fusion(f.data, chosen.stream().map(ctx::materialData).toList())) out.add(List.copyOf(chosen));
            return;
        }
        for (int i = from; i < pool.size(); i++) {
            chosen.add(pool.get(i));
            combine(ctx, f, pool, chosen, i + 1, n, keep, out);
            chosen.removeLast();
        }
    }

    private static List<CardInstance> fusionsWith(EffectContext ctx, String archetype, List<CardInstance> pool,
                                                  Predicate<List<CardInstance>> keep) {
        if (ctx.isRuleActive(RestrictionKind.NO_FUSION_SUMMONS)) return List.of();
        return where(me(ctx).extraDeck(), f -> f.data.monster().frame() == MonsterFrame.FUSION && arch(f, archetype)
                && !ctx.controlsUniqueCopy(f) && !sets(ctx, f, pool, keep).isEmpty());
    }

    private static List<CardInstance> pickSet(EffectContext ctx, List<List<CardInstance>> sets) {
        List<CardInstance> chosen = new ArrayList<>();
        int n = sets.getFirst().size();
        while (chosen.size() < n) {
            List<CardInstance> next = sets.stream().filter(s -> s.containsAll(chosen)).flatMap(List::stream)
                    .filter(c -> !chosen.contains(c)).distinct().toList();
            chosen.add(ctx.select("ygocraft.select.fusion_materials", next, 1, 1).getFirst());
        }
        return chosen;
    }

    // =========================================================================== Musique

    private static List<CardInstance> sopranoMats(EffectContext ctx) { return new ArrayList<>(me(ctx).monsters()); }

    private static Predicate<List<CardInstance>> including(EffectContext ctx) { return s -> s.contains(ctx.source()); }

    private static void melodious(CardScriptRegistry r) {
        // Soprano the Melodious Songstress
        add(r, 62895219L,
                on("soprano_recover", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when(CrosScriptsB::summonedSelf_special)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && monsterOf(c, "Melodious") && !Filters.hasName(c, "Soprano the Melodious Songstress") && ctx.addable(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                on("soprano_fuse", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> upMonster(ctx.source()) && !fusionsWith(ctx, "Melodious", sopranoMats(ctx), including(ctx)).isEmpty())
                        .resolve(ctx -> {
                            if (!upMonster(ctx.source())) return;
                            List<CardInstance> options = fusionsWith(ctx, "Melodious", sopranoMats(ctx), including(ctx));
                            if (options.isEmpty()) return;
                            CardInstance f = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
                            List<CardInstance> mats = pickSet(ctx, sets(ctx, f, sopranoMats(ctx), including(ctx)));
                            BattlePosition pos = ctx.choosePosition(f);
                            if (ctx.fusionSummonFromField(f, mats)) ctx.summonedInPosition(f, pos);
                        }));

        // Schuberta the Melodious Maestra — effet rapide, une fois tant qu'elle reste face recto.
        add(r, 57594700L, on("schuberta", EffectType.QUICK).allowedInDamageStep()
                .condition(ctx -> upMonster(ctx.source()) && !ctx.usedWhileFaceUp("schuberta")
                        && (ctx.state().damageTiming() == null || ctx.damageNotYetCalculated()))
                .cost(Cost.of(ctx -> !ctx.usedWhileFaceUp("schuberta"), ctx -> ctx.markUsedWhileFaceUp("schuberta")))
                .target(new Targeting(1, 3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(ctx.controller())))
                .resolve(ctx -> {
                    int banished = 0;
                    for (CardInstance t : ctx.targets()) {
                        if (!ctx.isStillValidTarget(t)) continue;
                        ctx.banish(t);
                        if (t.zone() == ZoneType.BANISHED) banished++;
                    }
                    if (banished > 0 && upMonster(ctx.source())) ctx.modifyStats(ctx.source(), banished * 200, 0);
                }));

        // Bloom Diva the Melodious Choir
        add(r, 84988419L,
                rule("shield_battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                rule("shield_effect", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, Filters.self()),
                rule("no_damage", RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, Filters.self()),
                on("bloom_track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    int self = ctx.source().uid, foe;
                    if (e instanceof DuelEvent.AttackDeclared a) foe = a.attackerUid() == self ? a.targetUid() : a.targetUid() == self ? a.attackerUid() : 0;
                    else if (e instanceof DuelEvent.AttackRedirected a) foe = a.attackerUid() == self ? a.targetUid() : a.targetUid() == self ? a.attackerUid() : 0;
                    else return;
                    CardInstance f = foe > 0 ? ctx.state().card(foe) : null;
                    ctx.setCardCounter(ctx.source(), "bloom_foe", f != null && ctx.wasSpecialSummoned(f) ? foe : 0);
                }),
                on("bloom", EffectType.TRIGGER).optional().allowedInDamageStep().destroysTargets()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER).inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && bloomVictim(ctx) != null)
                        .cost(Cost.of(ctx -> bloomVictim(ctx) != null, ctx -> ctx.setCostValue(bloomVictim(ctx).uid)))
                        .resolve(ctx -> {
                            CardInstance foe = ctx.state().card(ctx.costValue());
                            if (foe == null) return;
                            int diff = Math.abs(originalAtkOf(ctx, foe) - ctx.originalAtk(ctx.source()));
                            if (diff == 0) return;
                            int lp = ctx.state().player(ctx.opponent()).lifePoints();
                            ctx.inflictDamage(ctx.opponent(), diff);
                            if (ctx.state().player(ctx.opponent()).lifePoints() < lp && upMonster(foe)) ctx.destroy(foe);
                        }));
    }

    private static boolean summonedSelf_special(EffectContext ctx, DuelEvent e) {
        return summonedSelf(ctx, e) && e instanceof DuelEvent.Summoned s && ctx.wasSpecialSummoned(ctx.source());
    }

    private static int originalAtkOf(EffectContext ctx, CardInstance c) {
        return upMonster(c) ? ctx.originalAtk(c) : c.data.monster().atk();
    }

    /** Le monstre Invoqué Spécialement combattu, retenu à la déclaration (il peut déjà être au Cimetière après le calcul). */
    private static CardInstance bloomVictim(EffectContext ctx) {
        CardInstance self = ctx.source();
        int uid = ctx.cardCounter(self, "bloom_foe");
        CardInstance foe = uid == 0 ? null : ctx.state().card(uid);
        return upMonster(self) && foe != null && (upMonster(foe) || foe.zone() == ZoneType.GRAVEYARD)
                && originalAtkOf(ctx, foe) != ctx.originalAtk(self) ? foe : null;
    }

    // =========================================================================== Peluchimaux et Lutins Tranchants

    private static List<CardInstance> edgeImpsFor(EffectContext ctx) {
        List<CardInstance> l = new ArrayList<>(me(ctx).hand());
        l.addAll(me(ctx).graveyard());
        return where(l, c -> monsterOf(c, "Edge Imp") && ctx.canBeSpecialSummoned(c));
    }

    private static List<CardInstance> deckNamed(EffectContext ctx, Predicate<CardInstance> p) {
        return where(me(ctx).deck(), c -> p.test(c) && ctx.addable(c));
    }

    private static void search(EffectContext ctx, Predicate<CardInstance> p) {
        List<CardInstance> found = deckNamed(ctx, p);
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static void fluffals(CardScriptRegistry r) {
        // Fluffal Sheep
        add(r, 98280324L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && arch(c, "Fluffal") && !Filters.hasName(c, "Fluffal Sheep"))),
                on("sheep_swap", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> upMonster(ctx.source()) && !edgeImpsFor(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.return_cost", ctx -> where(me(ctx).monsters(),
                                c -> c != ctx.source() && c.isFaceUp() && arch(c, "Fluffal")), 1, (ctx, l) -> ctx.returnToHand(l.getFirst())))
                        .resolve(ctx -> {
                            List<CardInstance> found = edgeImpsFor(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Edge Imp Saw
        add(r, 34688023L, on("saw", EffectType.TRIGGER).optional().hardOncePerTurn().drawsCards()
                .when((ctx, e) -> summonedSelf(ctx, e) && e instanceof DuelEvent.Summoned s
                        && s.type() == com.ygocraft.engine.summon.SummonType.NORMAL)
                .condition(ctx -> me(ctx).deck().size() >= 2)
                .cost(Cost.sending(Cost.choose("ygocraft.select.hand_card_to_send", ctx -> where(me(ctx).hand(),
                        c -> monsterOf(c, "Fluffal")), 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                .resolve(ctx -> {
                    if (me(ctx).deck().size() < 2) return;
                    ctx.draw(ctx.controller(), 2);
                    ctx.andThen(next -> {
                        if (me(next).hand().isEmpty()) return;
                        CardInstance c = next.select("ygocraft.select.card_to_deck", me(next).hand(), 1, 1).getFirst();
                        if (next.chooseOption(next.controller(), "ygocraft.select.deck_top_or_bottom",
                                List.of("ygocraft.option.deck_top", "ygocraft.option.deck_bottom")) == 0) next.sendToDeckTop(c);
                        else next.sendToDeckBottom(c);
                    });
                }));

        // Edge Imp Chain — 1 effet « Edge Imp Chain » par tour.
        Predicate<CardInstance> chain = c -> Filters.hasName(c, "Edge Imp Chain");
        Predicate<CardInstance> frightfurCard = CrosScriptsB::frightfur;
        add(r, 61173621L,
                on("chain#attack", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        .condition(ctx -> !deckNamed(ctx, chain).isEmpty())
                        .resolve(ctx -> search(ctx, chain)),
                on("chain#grave", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> sentToGraveyard(ctx, e) && e instanceof DuelEvent.CardMoved m
                                && (m.from() == ZoneType.HAND || m.from().isOnField()))
                        .condition(ctx -> !deckNamed(ctx, frightfurCard).isEmpty())
                        .resolve(ctx -> search(ctx, frightfurCard)));

        // Edge Imp Tomahawk
        add(r, 97567736L,
                on("tomahawk_burn", EffectType.IGNITION).hardOncePerTurn().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> upMonster(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.hand_card_to_send", ctx -> where(me(ctx).hand(),
                                c -> monsterOf(c, "Edge Imp")), 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800)),
                on("tomahawk_copy", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> upMonster(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_from_deck", ctx -> where(me(ctx).deck(),
                                c -> monsterOf(c, "Edge Imp") && !Filters.hasName(c, "Edge Imp Tomahawk")), 1, (ctx, l) -> {
                            ctx.setCostValue(l.getFirst().uid);
                            ctx.sendToGraveyard(l.getFirst());
                        })))
                        .resolve(ctx -> {
                            CardInstance sent = ctx.state().card(ctx.costValue());
                            if (sent != null && upMonster(ctx.source())) ctx.renameThisTurn(ctx.source(), sent.data.name());
                        }));

        // Edge Imp Frightfuloid
        add(r, 34566435L, on("copy", EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> upMonster(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> (upMonster(c) && c.controller() == ctx.controller()
                        || c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller())
                        && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION && frightfur(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!upMonster(ctx.source()) || !ctx.isStillValidTarget(t)) return;
                    ctx.setFinalAtkThisTurn(ctx.source(), ctx.originalAtk(t));
                    ctx.setFinalDefThisTurn(ctx.source(), ctx.originalDef(t));
                }));
    }

    // =========================================================================== Fusions Frourreur

    private static CardInstance destroyedVictim(EffectContext ctx) {
        List<CardInstance> v = ctx.destroyedByBattleThisTurn(ctx.source());
        return v.isEmpty() ? null : v.getLast();
    }

    private static void fusions(CardScriptRegistry r) {
        // Frightfur Leo
        add(r, 10383554L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("maul", EffectType.IGNITION).hardOncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER).inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> upMonster(ctx.source()))
                        .cost(Cost.of(ctx -> !ctx.directAttackersThisBattlePhase().contains(ctx.source()), ctx -> {
                            int uid = ctx.source().uid;
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (c2, c) -> c.uid == uid);
                        }))
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int atk = Math.max(0, ctx.originalAtk(t));
                            if (ctx.destroy(t)) ctx.inflictDamage(ctx.opponent(), atk);
                        }));

        // Frightfur Sheep
        add(r, 57477163L,
                rule("mute", RestrictionKind.MUTES_OPPONENT_WHILE_BATTLING, Filters.self()),
                on("grave_rise", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.GRAVEYARD) return false;
                            if (e instanceof DuelEvent.CardDestroyed d) return d.byBattle() && d.uid() == self.uid;
                            return sentToGraveyard(ctx, e) && self.owner == ctx.controller() && ctx.destroyedByEffectThisTurn(self)
                                    && ctx.sentByOpponentFromMyPossessionThisTurn(self);
                        })
                        .condition(ctx -> inZone(ctx, ZoneType.GRAVEYARD) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!inZone(ctx, ZoneType.GRAVEYARD) || me(ctx).freeMonsterZone() < 0 || !ctx.canBeSpecialSummoned(self)) return;
                            if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.modifyStats(self, 800, 0);
                        }));

        // Frightfur Chimera
        add(r, 83866861L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                rule("mute", RestrictionKind.MUTES_OPPONENT_WHILE_BATTLING, Filters.self()),
                on("stolen", EffectType.CONTINUOUS).scalingAura((ctx, c) -> c == ctx.source(),
                        ctx -> 300 * (int) me(ctx).monsters().stream().filter(m -> m.owner != ctx.controller()).count(), ctx -> 0),
                on("stitch", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && upMonster(ctx.source())
                                && destroyedVictim(ctx) != null && destroyedVictim(ctx).uid == d.uid())
                        .condition(ctx -> upMonster(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && destroyedVictim(ctx) != null
                                && destroyedVictim(ctx).zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(destroyedVictim(ctx)))
                        .resolve(ctx -> {
                            CardInstance v = destroyedVictim(ctx);
                            if (v == null || v.zone() != ZoneType.GRAVEYARD || me(ctx).freeMonsterZone() < 0) return;
                            int half = v.data.monster().atk() / 2;
                            if (ctx.specialSummon(v, ctx.controller(), ctx.choosePosition(v))) ctx.modifyStats(v, -(v.data.monster().atk() - half), 0);
                        }));
    }

    // =========================================================================== Magies et Pièges

    private static boolean fusionSpell(CardInstance c) {
        return c.data.isSpell() && (arch(c, "Polymerization") || arch(c, "Fusion")) && !Filters.hasName(c, "Diffusion Wave-Motion");
    }

    private static List<CardInstance> fieldAndGraveMonsters(EffectContext ctx) {
        List<CardInstance> l = new ArrayList<>(me(ctx).monsters());
        if (ctx.canBanishFromGraveyard()) l.addAll(where(me(ctx).graveyard(), c -> c.data.isMonster()));
        return l;
    }

    private static Predicate<List<CardInstance>> fits(EffectContext ctx) {
        boolean full = me(ctx).freeMonsterZone() < 0;
        return s -> !full || s.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE);
    }

    private static boolean crane(EffectContext ctx, CardInstance c) {
        if (c.zone() != ZoneType.GRAVEYARD || c.owner != ctx.controller() || !monsterOf(c, "Fluffal") || !ctx.addable(c)) return false;
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.CardDestroyed d && d.uid() == c.uid && ctx.wasFaceUpWhenItLeftTheField(c))
                return d.byBattle() ? ctx.state().turnPlayer() == ctx.opponent()
                        : ctx.destroyedByEffectThisTurn(c) && ctx.recentEvents().stream().anyMatch(x ->
                        x instanceof DuelEvent.SentByEffect sent && sent.uid() == c.uid && sent.byPlayer() == ctx.opponent());
        return false;
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Frightfur Factory
        add(r, 43698897L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("factory", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> inZone(ctx, ZoneType.SPELL_TRAP_ZONE) && ctx.source().isFaceUp()
                                && LobScripts.canFuse(ctx, CrosScriptsB::frightfur, false))
                        .cost(Cost.choose("ygocraft.select.banish_from_grave", ctx -> ctx.canBanishFromGraveyard()
                                ? where(me(ctx).graveyard(), CrosScriptsB::fusionSpell) : List.of(), 1, (ctx, l) -> ctx.banish(l.getFirst())))
                        .resolve(ctx -> {
                            if (inZone(ctx, ZoneType.SPELL_TRAP_ZONE) && ctx.source().isFaceUp())
                                LobScripts.fuse(ctx, false, CrosScriptsB::frightfur, false);
                        }),
                on("factory_return", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when(CrosScriptsB::sentToGraveyard)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller()
                                && c.isFaceUp() && Filters.hasName(c, "Frightfur Fusion") && ctx.addable(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Suture Rebirth
        add(r, 70083592L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && (arch(c, "Fluffal") || frightfur(c)) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || me(ctx).freeMonsterZone() < 0) return;
                    if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) ctx.negateEffects(t);
                }));

        // Frightfur Fusion
        add(r, 6077601L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !fusionsWith(ctx, "Frightfur", fieldAndGraveMonsters(ctx), fits(ctx)).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = fusionsWith(ctx, "Frightfur", fieldAndGraveMonsters(ctx), fits(ctx));
                    if (options.isEmpty()) return;
                    CardInstance f = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
                    List<CardInstance> pool = fieldAndGraveMonsters(ctx);
                    List<CardInstance> mats = new ArrayList<>(pickSet(ctx, sets(ctx, f, pool, fits(ctx))));
                    if (MaterialRules.openEnded(f.data)) {
                        List<CardInstance> extra = where(pool, c -> !mats.contains(c) && MaterialRules.extraMaterial(f.data, ctx.materialData(c)));
                        if (!extra.isEmpty()) mats.addAll(ctx.select("ygocraft.select.fusion_materials", extra, 0, extra.size()));
                    }
                    BattlePosition pos = ctx.choosePosition(f);
                    if (ctx.fusionSummonBanishingFromFieldOrGraveyard(f, mats)) ctx.summonedInPosition(f, pos);
                }));

        // Melodious Illusion
        add(r, 63804637L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> upMonster(c) && c.controller() == ctx.controller() && arch(c, "Melodious")))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !upMonster(t) || t.controller() != ctx.controller()) return;
                    int uid = t.uid, body = t.incarnation(), p = ctx.controller();
                    com.ygocraft.engine.effect.EffectParts.CardFilter here = (c2, c) -> c.uid == uid && c.incarnation() == body && c.controller() == p;
                    ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_OPPONENT_SPELLS, here);
                    ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_OPPONENT_TRAPS, here);
                    ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, here);
                }));

        // Fluffal Crane
        add(r, 9298235L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().drawsCards()
                .condition(ctx -> !me(ctx).deck().isEmpty())
                .target(Targeting.exactly(1, CrosScriptsB::crane))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.returnToHand(t);
                    if (t.zone() == ZoneType.HAND) ctx.draw(ctx.controller(), 1);
                }));

        // Designer Frightfur
        add(r, 36693940L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && (monsterOf(c, "Edge Imp") || monsterOf(c, "Fluffal")) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || me(ctx).freeMonsterZone() < 0) return;
                    if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)))
                        ctx.setCardCounter(t, DuelEngine.TREATED_AS_FRIGHTFUR, 1);
                }));
    }
}
