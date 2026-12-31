package com.ygocraft.cards.thsf;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** The Secret Forces, lot A : les « Nekroz » (et les aides partagées avec SECE). */
public final class ThsfScriptsA {
    private ThsfScriptsA() {}

    static void register(CardScriptRegistry r) {
        helpers(r);
        rituals(r);
        spells(r);
    }

    // ------------------------------------------------------------------ aides

    public static boolean nekroz(CardInstance c) { return Filters.isArchetype(c, "Nekroz"); }

    public static boolean nekrozMonster(CardInstance c) { return c.data.isMonster() && nekroz(c); }

    public static boolean nekrozRitual(CardInstance c) {
        return nekrozMonster(c) && c.data.monster().frame() == MonsterFrame.RITUAL;
    }

    public static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    public static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    public static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    public static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    public static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, Stream.of(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }

    /** « Add 1 … from your Deck to your hand » (révélée, Deck mélangé). */
    public static void search(EffectContext ctx, Predicate<CardInstance> which) {
        List<CardInstance> found = me(ctx).deck().stream().filter(which).toList();
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean inDeck(EffectContext ctx, Predicate<CardInstance> which) { return me(ctx).deck().stream().anyMatch(which); }

    private static Cost discardSelf() { return Cost.of(ctx -> true, ctx -> ctx.discard(ctx.source())); }

    /** « You can discard this card; add 1 X from your Deck to your hand. » */
    private static EffectDefinition.Builder discardSearch(String key, Predicate<CardInstance> which) {
        return on(key, IGNITION).fromHand().hardOncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && inDeck(ctx, which))
                .cost(discardSelf())
                .resolve(ctx -> search(ctx, which));
    }

    /** « If this card is Tributed by a card effect » : cette carte est dans le {@code TributedByEffect}. */
    public static boolean tributed(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.TributedByEffect t && t.uid() == ctx.source().uid;
    }

    private static boolean banishedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.BANISHED
                && ctx.source().zone() == ZoneType.BANISHED;
    }

    /** Monstres bannis face recto de votre côté. */
    private static boolean yourBanished(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp();
    }

    // ------------------------------------------------------------------ monstres à effet

    private static void helpers(CardScriptRegistry r) {
        // Shurit, Strategist of the Nekroz
        add(r, 90307777L,
                on("whole", CONTINUOUS).restriction(RestrictionKind.RITUAL_WHOLE_TRIBUTE, (ctx, ritual) -> nekrozRitual(ritual)),
                on("shurit#tribute", TRIGGER).optional().allowedInDamageStep().hardOncePerTurn()
                        .when(ThsfScriptsA::tributed)
                        .condition(ctx -> inDeck(ctx, c -> ritualOfRace(ctx, c, MonsterRace.WARRIOR)))
                        .resolve(ctx -> search(ctx, c -> ritualOfRace(ctx, c, MonsterRace.WARRIOR))));
        // Great Sorcerer of the Nekroz
        Predicate<CardInstance> dump = c -> nekrozMonster(c) && c.data.id() != 27796375L;
        add(r, 27796375L,
                on("sorc#tribute", TRIGGER).optional().allowedInDamageStep().hardOncePerTurn()
                        .when(ThsfScriptsA::tributed)
                        .condition(ctx -> inDeck(ctx, c -> ritualOfRace(ctx, c, MonsterRace.SPELLCASTER)))
                        .resolve(ctx -> search(ctx, c -> ritualOfRace(ctx, c, MonsterRace.SPELLCASTER))),
                on("sorc#banish", TRIGGER).optional().allowedInDamageStep().hardOncePerTurn()
                        .when(ThsfScriptsA::banishedSelf)
                        .condition(ctx -> inDeck(ctx, dump))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(dump).toList();
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));
        // Exa, Enforcer of the Nekroz
        add(r, 53180020L,
                on("exa#tribute", TRIGGER).optional().allowedInDamageStep().hardOncePerTurn()
                        .when(ThsfScriptsA::tributed)
                        .condition(ctx -> inDeck(ctx, c -> ritualOfRace(ctx, c, MonsterRace.DRAGON)))
                        .resolve(ctx -> search(ctx, c -> ritualOfRace(ctx, c, MonsterRace.DRAGON))),
                on("exa#banish", TRIGGER).optional().allowedInDamageStep().hardOncePerTurn().specialSummons()
                        .when(ThsfScriptsA::banishedSelf)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> yourBanished(ctx, c) && c != ctx.source() && nekrozMonster(c)
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
    }

    private static boolean ritualOfRace(EffectContext ctx, CardInstance c, MonsterRace race) {
        return nekrozRitual(c) && ctx.race(c) == race;
    }

    // ------------------------------------------------------------------ Monstres Rituels

    /** « cannot be Special Summoned by other ways » / ritlimit : uniquement par Invocation Rituelle. */
    private static EffectDefinition.Builder ritualOnly() {
        return on("ritual_only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> false);
    }

    private static boolean extraSummoned(EffectContext ctx, CardInstance c) { return up(c) && ctx.wasSummonedFromExtra(c); }

    private static boolean notAfterCalculation(EffectContext ctx) {
        return ctx.state().battleStep() != BattleStep.DAMAGE || ctx.state().damageTiming().ordinal() < DamageStepTiming.CALCULATION.ordinal();
    }

    private static void rituals(CardScriptRegistry r) {
        // Nekroz of Clausolas
        add(r, 99185129L, ritualOnly(),
                discardSearch("nk_seek_spell", c -> nekroz(c) && !c.data.isMonster()),
                on("nk_seal", QUICK).hardOncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && notAfterCalculation(ctx))
                        .target(Targeting.exactly(1, ThsfScriptsA::extraSummoned))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, c) -> c.uid == uid && c.incarnation() == life);
                            ctx.modifyStatsUntil(t, -ctx.effectiveAtk(t), 0, EffectContext.Until.END_OF_TURN);   // ATK lue une fois annulé
                        }));
        // Nekroz of Brionac
        add(r, 26674724L, ritualOnly(),
                discardSearch("nk_seek_monster", c -> nekrozMonster(c) && c.data.id() != 26674724L),
                on("nk_shuffle", IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.upTo(2, ThsfScriptsA::extraSummoned))
                        .resolve(ctx -> {
                            List<CardInstance> back = ctx.targets().stream().filter(c -> c != null && ctx.isStillValidTarget(c) && up(c)).toList();
                            back.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                        }));
        // Nekroz of Unicore
        add(r, 89463537L, ritualOnly(),
                on("nk_recover", IGNITION).fromHand().hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                        .cost(discardSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && nekroz(c) && c.data.id() != 89463537L))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                on("null", CONTINUOUS).restriction(RestrictionKind.NEGATES_EFFECTS, (ctx, c) -> up(ctx.source()) && extraSummoned(ctx, c)));
        // Nekroz of Catastor
        add(r, 52846880L, ritualOnly(),
                on("nk_revive", IGNITION).fromHand().hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0)
                        .cost(discardSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && nekrozMonster(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }),
                on("nk_slayer", TRIGGER).threatensMonsters().allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                                && catastorVictim(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance v = catastorVictim(ctx);
                            if (v != null) ctx.destroy(v);
                        }));
        // Nekroz of Trishula
        add(r, 52068432L, ritualOnly(),
                on("nk_shield", QUICK).fromHand().hardOncePerTurn().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && targetsNekroz(ctx, ctx.respondingTo()))
                        .cost(discardSelf())
                        .resolve(ctx -> {
                            ChainLink link = ctx.respondingTo();
                            if (link == null || !ctx.negateActivationOnly(link)) return;
                            if (link.effect().type() == CARD_ACTIVATION && link.source().zone().isOnField()) ctx.sendToGraveyard(link.source());
                        }),
                on("nk_triple", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.RITUAL)
                        .condition(ThsfScriptsA::canTriple)
                        .resolve(ctx -> {
                            if (!canTriple(ctx)) return;
                            List<CardInstance> hand = foe(ctx).hand();
                            CardInstance inHand = hand.get(ctx.randomIndex(hand.size()));
                            CardInstance onField = ctx.select("ygocraft.select.banish", foeField(ctx), 1, 1).getFirst();
                            CardInstance inGrave = ctx.select("ygocraft.select.banish", foe(ctx).graveyard(), 1, 1).getFirst();
                            ctx.banish(inHand);
                            ctx.banish(onField);
                            ctx.banish(inGrave);
                        }));
        // Nekroz of Valkyrus
        add(r, 25857246L, ritualOnly(),
                on("nk_halt", TRIGGER).optional().fromHand().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && ctx.source().zone() == ZoneType.HAND
                                && ctx.state().card(a.attackerUid()) != null && ctx.state().card(a.attackerUid()).controller() != ctx.controller())
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.canBanishFromGraveyard() && ctx.canBanish()
                                && me(ctx).graveyard().stream().anyMatch(ThsfScriptsA::nekroz))
                        .cost(Cost.choose("ygocraft.select.banish", ctx -> me(ctx).graveyard().stream().filter(ThsfScriptsA::nekroz).toList(), 1,
                                (ctx, one) -> {
                                    one.forEach(ctx::banish);
                                    ctx.discard(ctx.source());
                                }))
                        .resolve(ctx -> {
                            if (ctx.negateAttack()) ctx.endBattlePhase();
                        }),
                on("nk_offer", IGNITION).drawsCards().hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !me(ctx).deck().isEmpty() && !offerable(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = offerable(ctx);
                            if (pool.isEmpty() || me(ctx).deck().isEmpty()) return;
                            List<CardInstance> picked = ctx.select("ygocraft.select.tribute", pool, 1, Math.min(2, Math.min(pool.size(), me(ctx).deck().size())));
                            picked.forEach(ctx::tribute);
                            ctx.draw(ctx.controller(), picked.size());
                        }));
        // Nekroz of Decisive Armor
        add(r, 88240999L, ritualOnly(),
                on("nk_boost", QUICK).fromHand().hardOncePerTurn().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && notAfterCalculation(ctx))
                        .cost(discardSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && nekrozMonster(c)))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && up(ctx.target(0)))
                                ctx.modifyStatsUntil(ctx.target(0), 1000, 1000, EffectContext.Until.END_OF_TURN);
                        }),
                on("nk_unseal", IGNITION).hardOncePerTurn().destroysTargets().threatensMonsters()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.destroyAndBanish(t);
                        }));
    }

    private static CardInstance catastorVictim(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        if (a == null || d == null) return null;
        if (a.controller() != ctx.controller()) { CardInstance swap = a; a = d; d = swap; }
        return a.controller() == ctx.controller() && up(a) && nekrozMonster(a) && d.controller() == ctx.opponent() && extraSummoned(ctx, d) ? d : null;
    }

    private static boolean targetsNekroz(EffectContext ctx, ChainLink link) {
        return link != null && link.targetUids().stream().map(u -> ctx.state().card(u))
                .anyMatch(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && up(c) && nekrozMonster(c));
    }

    private static List<CardInstance> foeField(EffectContext ctx) {
        return Stream.concat(foe(ctx).monsters().stream(), foe(ctx).spellTraps().stream()).distinct().toList();
    }

    private static boolean canTriple(EffectContext ctx) {
        return ctx.canBanish() && ctx.canBanishFromGraveyard() && !foe(ctx).hand().isEmpty() && !foeField(ctx).isEmpty()
                && !foe(ctx).graveyard().isEmpty();
    }

    /** Monstres de la main et du Terrain que Valkyrus peut Sacrifier. */
    private static List<CardInstance> offerable(EffectContext ctx) {
        return Stream.concat(me(ctx).hand().stream(), me(ctx).monsters().stream())
                .filter(c -> c.data.isMonster() && ctx.canBeTributed(c)).toList();
    }

    // ------------------------------------------------------------------ Magies Rituelles

    private static void spells(CardScriptRegistry r) {
        // Nekroz Mirror (Cimetière banni en Sacrifice) ; Nekroz Cycle est dans SECE.
        add(r, 14735698L, ritualSpell(false, true), graveSearch());
        // Nekroz Kaleidoscope
        add(r, 51124303L, kaleidoscope(), graveSearch());
    }

    /** « If you control no monsters: You can banish this card and 1 "Nekroz" monster from your GY; add 1 "Nekroz" Spell … » */
    public static EffectDefinition.Builder graveSearch() {
        Predicate<CardInstance> spell = c -> c.data.isSpell() && nekroz(c);
        return on("grave_nk_seek", IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).monsters().isEmpty() && ctx.canBanish()
                        && ctx.canBanishFromGraveyard() && me(ctx).graveyard().stream().anyMatch(ThsfScriptsA::nekrozMonster) && inDeck(ctx, spell))
                .cost(Cost.choose("ygocraft.select.banish", ctx -> me(ctx).graveyard().stream().filter(ThsfScriptsA::nekrozMonster).toList(), 1,
                        (ctx, one) -> {
                            ctx.banish(ctx.source());
                            one.forEach(ctx::banish);
                        }))
                .resolve(ctx -> search(ctx, spell));
    }

    /**
     * Rituel « Nekroz » aux Niveaux exacts. {@code fromGrave} : le Rituel peut venir du Cimetière (Cycle) ;
     * {@code banishing} : on peut aussi bannir des « Nekroz » du Cimetière comme Sacrifices (Mirror).
     */
    public static EffectDefinition.Builder ritualSpell(boolean fromGrave, boolean banishing) {
        return on("activate", CARD_ACTIVATION).specialSummons().hardOncePerTurn()
                .condition(ctx -> ctx.tributesAllowed() && ritualCards(ctx, fromGrave).stream().anyMatch(m -> solve(ctx, m, banishing) != null))
                .resolve(ctx -> {
                    List<CardInstance> rituals = ritualCards(ctx, fromGrave).stream().filter(m -> solve(ctx, m, banishing) != null).toList();
                    if (rituals.isEmpty() || !ctx.tributesAllowed()) return;
                    CardInstance ritual = ctx.select("ygocraft.select.ritual_monster", rituals, 1, 1).getFirst();
                    List<CardInstance> pool = pool(ctx, ritual, banishing);
                    List<CardInstance> tributes = null;
                    for (int attempt = 0; attempt < 8 && tributes == null; attempt++) {
                        List<CardInstance> pick = ctx.select("ygocraft.select.ritual_tributes", pool, 1, pool.size());
                        if (valid(ctx, ritual, pick, pool)) tributes = pick;
                    }
                    if (tributes == null) tributes = solve(ctx, ritual, banishing);
                    BattlePosition pos = ctx.choosePosition(ritual);
                    if (ctx.ritualSummonAll(List.of(ritual), tributes)) ctx.summonedInPosition(ritual, pos);
                });
    }

    private static List<CardInstance> ritualCards(EffectContext ctx, boolean fromGrave) {
        Stream<CardInstance> all = me(ctx).hand().stream();
        if (fromGrave) all = Stream.concat(all, me(ctx).graveyard().stream());
        return all.filter(c -> nekrozRitual(c) && ctx.ritualAllowed(c)).toList();
    }

    /** Sacrifices possibles : Terrain d'abord (il libère des zones), main, puis Cimetière (bannis). */
    private static List<CardInstance> pool(EffectContext ctx, CardInstance ritual, boolean banishing) {
        List<CardInstance> pool = new ArrayList<>();
        for (CardInstance c : Stream.concat(me(ctx).monsters().stream(), me(ctx).hand().stream()).toList())
            if (c != ritual && c.data.isMonster() && c.data.monster().hasLevel() && ctx.canBeTributed(c)) pool.add(c);
        pool.addAll(ctx.graveRitualTributes());
        pool.addAll(ctx.ritualGraveyardMaterials(ritual));
        if (banishing && ctx.canBanishFromGraveyard() && ctx.canBanish()) for (CardInstance c : me(ctx).graveyard())
            if (c != ritual && nekrozMonster(c) && c.data.monster().hasLevel() && !pool.contains(c)) pool.add(c);
        CardInstance lent = ctx.borrowedTribute();                                    // Soul Exchange
        if (lent != null && ctx.canBeTributed(lent) && lent.data.monster().hasLevel()) pool.addFirst(lent);
        return pool;
    }

    private static boolean valid(EffectContext ctx, CardInstance ritual, List<CardInstance> set, List<CardInstance> pool) {
        CardInstance lent = ctx.borrowedTribute();
        if (lent != null && pool.contains(lent) && !set.contains(lent)) return false;
        if (!room(ctx, set, 1)) return false;
        if (set.stream().anyMatch(t -> MaterialRules.ritualForbids(ritual.data, t.data, ctx.level(t)))) return false;
        if (MaterialRules.ritualThreeTypes(ritual.data)) return ritual.zone() == ZoneType.HAND && set.size() == 3 && set.stream().allMatch(c -> c.zone() == ZoneType.MONSTER_ZONE
                && c.controller() == ctx.controller()) && set.stream().map(ctx::race).distinct().count() == 3;
        return set.size() == 1 && ctx.ritualAlone(set.getFirst(), ritual)
                || set.stream().mapToInt(ctx::level).sum() == ctx.level(ritual);
    }

    /** {@code n} zones Monstre libres une fois les Sacrifices du Terrain partis. */
    private static boolean room(EffectContext ctx, List<CardInstance> set, int n) {
        PlayerState mine = me(ctx);
        int freed = (int) set.stream().filter(m -> m.zone() == ZoneType.MONSTER_ZONE && m.controller() == ctx.controller()
                && m.sequence() < PlayerState.MONSTER_ZONES).count();
        long free = java.util.stream.IntStream.range(0, PlayerState.MONSTER_ZONES).filter(mine::monsterZoneUsable).count() + freed;
        return free >= n && mine.roomForMonster(freed - n + 1);
    }

    /** Un ensemble de Sacrifices valide, ou {@code null}. */
    private static List<CardInstance> solve(EffectContext ctx, CardInstance ritual, boolean banishing) {
        List<CardInstance> pool = pool(ctx, ritual, banishing);
        CardInstance lent = ctx.borrowedTribute();
        for (CardInstance c : pool)
            if (ctx.ritualAlone(c, ritual) && valid(ctx, ritual, List.of(c), pool)) return List.of(c);
        if (MaterialRules.ritualThreeTypes(ritual.data)) {                           // toutes les combinaisons de 3
            for (int i = 0; i < pool.size(); i++) for (int j = i + 1; j < pool.size(); j++) for (int k = j + 1; k < pool.size(); k++) {
                List<CardInstance> three = List.of(pool.get(i), pool.get(j), pool.get(k));
                if (valid(ctx, ritual, three, pool)) return three;
            }
            return null;
        }
        List<CardInstance> picked = new ArrayList<>();
        if (lent != null && pool.contains(lent)) picked.add(lent);
        return solve(ctx, ritual, pool, 0, picked);
    }

    private static List<CardInstance> solve(EffectContext ctx, CardInstance ritual, List<CardInstance> pool, int from, List<CardInstance> picked) {
        int sum = picked.stream().mapToInt(ctx::level).sum();
        if (sum == ctx.level(ritual) && !picked.isEmpty()) return valid(ctx, ritual, picked, pool) ? List.copyOf(picked) : null;
        if (sum > ctx.level(ritual)) return null;
        for (int i = from; i < pool.size(); i++) {
            CardInstance c = pool.get(i);
            if (picked.contains(c) || MaterialRules.ritualForbids(ritual.data, c.data, ctx.level(c))) continue;
            picked.add(c);
            List<CardInstance> found = solve(ctx, ritual, pool, i + 1, picked);
            picked.remove(picked.size() - 1);
            if (found != null) return found;
        }
        return null;
    }

    // ------------------------------------------------------------------ Kaleidoscope

    /** 1 Sacrifice (main, Terrain) ou 1 monstre de l'Extra Deck envoyé au Cimetière ; des Rituels dont les Niveaux font le sien. */
    private static EffectDefinition.Builder kaleidoscope() {
        return on("activate", CARD_ACTIVATION).specialSummons().hardOncePerTurn()
                .condition(ctx -> ctx.tributesAllowed() && kaleidoscopePool(ctx).stream().anyMatch(m -> kaleidoscopeSet(ctx, m) != null))
                .resolve(ctx -> {
                    List<CardInstance> materials = kaleidoscopePool(ctx).stream().filter(m -> kaleidoscopeSet(ctx, m) != null).toList();
                    if (materials.isEmpty() || !ctx.tributesAllowed()) return;
                    CardInstance material = ctx.select("ygocraft.select.ritual_tributes", materials, 1, 1).getFirst();
                    List<CardInstance> options = ritualCards(ctx, false).stream().filter(c -> c != material).toList();
                    List<CardInstance> rituals = null;
                    for (int attempt = 0; attempt < 8 && rituals == null; attempt++) {
                        List<CardInstance> pick = ctx.select("ygocraft.select.ritual_monster", options, 1, options.size());
                        if (kaleidoscopeValid(ctx, material, pick)) rituals = pick;
                    }
                    if (rituals == null) rituals = kaleidoscopeSet(ctx, material);
                    List<BattlePosition> positions = rituals.stream().map(ctx::choosePosition).toList();
                    if (ctx.ritualSummonAll(rituals, List.of(material)))
                        for (int i = 0; i < rituals.size(); i++) ctx.summonedInPosition(rituals.get(i), positions.get(i));
                });
    }

    private static List<CardInstance> kaleidoscopePool(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>(pool(ctx, null, false));
        me(ctx).extraDeck().stream().filter(c -> c.data.isMonster() && c.data.monster().hasLevel() && ctx.canReachGraveyard(c)).forEach(pool::add);
        return pool;
    }

    private static boolean kaleidoscopeValid(EffectContext ctx, CardInstance material, List<CardInstance> rituals) {
        CardInstance lent = ctx.borrowedTribute();
        if (lent != null && lent != material && kaleidoscopePool(ctx).contains(lent)) return false;
        if (rituals.isEmpty() || rituals.contains(material) || !room(ctx, List.of(material), rituals.size())) return false;
        if (rituals.stream().anyMatch(c -> MaterialRules.ritualForbids(c.data, material.data, ctx.level(material)))) return false;
        return rituals.size() == 1 && ctx.ritualAlone(material, rituals.getFirst())
                || rituals.stream().mapToInt(ctx::level).sum() == ctx.level(material);
    }

    private static List<CardInstance> kaleidoscopeSet(EffectContext ctx, CardInstance material) {
        List<CardInstance> options = ritualCards(ctx, false).stream().filter(c -> c != material).toList();
        for (CardInstance c : options)                     // Shurit : un seul Rituel, de n'importe quel Niveau
            if (ctx.ritualAlone(material, c) && kaleidoscopeValid(ctx, material, List.of(c))) return List.of(c);
        return kaleidoscopeSet(ctx, material, options, 0, new ArrayList<>());
    }

    private static List<CardInstance> kaleidoscopeSet(EffectContext ctx, CardInstance material, List<CardInstance> options, int from,
                                                      List<CardInstance> picked) {
        int left = ctx.level(material) - picked.stream().mapToInt(ctx::level).sum();
        if (left == 0 && !picked.isEmpty()) return kaleidoscopeValid(ctx, material, picked) ? List.copyOf(picked) : null;
        for (int i = from; i < options.size(); i++) {
            if (ctx.level(options.get(i)) > left) continue;
            picked.add(options.get(i));
            List<CardInstance> found = kaleidoscopeSet(ctx, material, options, i + 1, picked);
            picked.remove(picked.size() - 1);
            if (found != null) return found;
        }
        return null;
    }
}
