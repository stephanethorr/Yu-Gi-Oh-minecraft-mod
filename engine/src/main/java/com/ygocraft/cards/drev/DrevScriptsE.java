package com.ygocraft.cards.drev;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectContext.Until;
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

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Duelist Revolution, lot E : Jurrac, Scrap, Draco-Equiste, Shooting Star / Red Nova Dragon. */
public final class DrevScriptsE {
    private DrevScriptsE() {}

    private static final CardData SPINOS_TOKEN = CardData.monster(44689689L, "Spinos Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.FIRE, MonsterRace.DINOSAUR, 1, 300, 0), "");
    private static final CardData JURRAC_TOKEN = CardData.monster(48411997L, "Jurrac Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.FIRE, MonsterRace.DINOSAUR, 1, 0, 0), "");

    /** Marque « détruit par l'effet d'une carte Scrap » quand la destruction n'est pas un maillon (effet différé). */
    private static final String SCRAPPED = "scrapped";
    private static final String ATTACK_POS = "attack_position";

    static void register(CardScriptRegistry r) {
        jurrac(r);
        scrap(r);
        dragons(r);
    }

    // ------------------------------------------------------------------ aides

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean jurrac(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Jurrac"); }

    private static boolean scrap(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Scrap"); }

    private static boolean scrapTuner(CardInstance c) { return scrap(c) && c.data.monster().isTuner(); }

    private static boolean room(EffectContext ctx, int player) { return ctx.state().player(player).freeMonsterZone() >= 0; }

    /** Monstre que cette carte vient de détruire au combat, sinon null. */
    private static CardInstance killed(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == ctx.source().uid) return null;
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> c.uid == d.uid()).findFirst().orElse(null);
    }

    private static boolean killedToGrave(EffectContext ctx, DuelEvent e) {
        CardInstance v = killed(ctx, e);
        return v != null && v.zone() == ZoneType.GRAVEYARD;
    }

    private static boolean diedInBattle(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid;
    }

    private static List<CardInstance> jurracPool(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> jurrac(c) && c.data.monster().atk() <= 1700 && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Invoque 1 « Jurrac » (1700 ATK ou moins) du Deck ; renvoie le monstre, ou null. */
    private static CardInstance callJurrac(EffectContext ctx) {
        List<CardInstance> options = jurracPool(ctx);
        if (options.isEmpty() || !room(ctx, ctx.controller())) return null;
        CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        BattlePosition pos = ctx.choosePosition(c);
        boolean ok = ctx.specialSummon(c, ctx.controller(), pos);
        ctx.shuffleDeck(ctx.controller());
        return ok ? c : null;
    }

    public static void scrapDestroy(EffectContext ctx, List<CardInstance> cards) {
        cards.forEach(c -> ctx.setCardCounter(c, SCRAPPED, 1));
        ctx.destroyAll(cards);
        cards.stream().filter(c -> c.zone().isOnField()).forEach(c -> ctx.setCardCounter(c, SCRAPPED, 0));
    }

    private static boolean scrappedToGrave(EffectContext ctx, DuelEvent e) {
        CardInstance s = ctx.source();
        if (!(e instanceof DuelEvent.CardDestroyed d) || d.byBattle() || d.uid() != s.uid || s.zone() != ZoneType.GRAVEYARD) return false;
        CardData by = ctx.sentToGraveyardBy(s);
        return ctx.previousCardCounter(s, SCRAPPED) == 1 || by != null && by.name().contains("Scrap");
    }

    private static String dodged(EffectContext ctx) { return "dodged:" + ctx.source().uid + ":" + ctx.state().turnNumber(); }

    /** « Banish this card, and if you do, negate that attack. » */
    private static EffectDefinition.Builder dodge() {
        return on("dodge", QUICK)
                .condition(ctx -> monsterUp(ctx.source()) && MrdScripts.opponentJustAttacked(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (!ctx.isStillValidTarget(ctx.target(0)) || !monsterUp(self)) return;
                    ctx.banish(self);
                    if (self.zone() != ZoneType.BANISHED) return;
                    ctx.negateAttack();
                    ctx.markUsedOncePerDuel(dodged(ctx));
                });
    }

    /** « During the next End Phase: Special Summon this card banished by this effect. » */
    private static EffectDefinition.Builder comeBack() {
        return on("return", TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null && p.timing() == null
                        && ctx.source().zone() == ZoneType.BANISHED && ctx.usedOncePerDuel(dodged(ctx)))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.BANISHED && room(ctx, ctx.controller()))
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                });
    }

    // ------------------------------------------------------------------ Jurrac

    private static void jurrac(CardScriptRegistry r) {
        // Jurrac Protops
        add(r, 23927545L, on("grow", CONTINUOUS).scalingAura(Filters.self(), ctx -> 100 * foe(ctx).monsters().size(), ctx -> 0));

        // Jurrac Velo
        add(r, 59312550L,
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance s = ctx.source();
                    if (e instanceof DuelEvent.AttackDeclared a && (a.attackerUid() == s.uid || a.targetUid() == s.uid))
                        ctx.setCardCounter(s, ATTACK_POS, s.position() == BattlePosition.FACE_UP_ATTACK ? 1 : 0);
                }),
                on("call", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> diedInBattle(ctx, e) && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.previousCardCounter(ctx.source(), ATTACK_POS) == 1)
                        .condition(ctx -> room(ctx, ctx.controller()) && !jurracPool(ctx).isEmpty())
                        .resolve(ctx -> callJurrac(ctx)));

        // Jurrac Monoloph
        add(r, 36717258L, rule("all", RestrictionKind.ATTACKS_ALL_MONSTERS, Filters.self()));

        // Jurrac Tyrannus
        add(r, 62701967L,
                on("feast", IGNITION)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                        .filter(c -> c != ctx.source() && ctx.race(c) == MonsterRace.DINOSAUR && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.modifyStats(ctx.source(), 500, 0); }),
                on("hunt", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> monsterUp(ctx.source()) && killedToGrave(ctx, e))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.modifyStats(ctx.source(), 300, 0); }));

        // Jurrac Giganoto
        add(r, 80032567L, on("pack", CONTINUOUS).scalingAura(
                (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && jurrac(c),
                ctx -> 200 * (int) me(ctx).graveyard().stream().filter(DrevScriptsE::jurrac).count(), ctx -> 0));

        // Jurrac Ptera — attaqué : après le calcul (maillon obligatoire, même détruit), l'attaquant retourne dans la main.
        add(r, 45711266L, on("sweep", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                        && ctx.lastBattle() != null && ctx.lastBattle()[1] == ctx.source().uid)
                .resolve(ctx -> {
                    CardInstance self = ctx.source(), attacker = ctx.state().card(ctx.lastBattle()[0]);
                    if (self.zone() != ZoneType.MONSTER_ZONE && ctx.wasNegatedWhenItLeftTheField(self)) return;
                    if (attacker == null || attacker.zone() != ZoneType.MONSTER_ZONE) return;
                    int level = ctx.level(attacker);
                    ctx.returnToHand(attacker);
                    if (attacker.zone() != ZoneType.MONSTER_ZONE && monsterUp(self)) ctx.modifyStats(self, 0, 100 * level);
                }));

        // Jurrac Iguanon
        add(r, 71106375L, on("sweep", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> killed(ctx, e) != null)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Jurrac Brachis
        add(r, 8594079L, rule("herd", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source()
                && Stream.of(me(ctx), foe(ctx)).flatMap(p -> p.monsters().stream()).anyMatch(m -> m != c && m.isFaceUp() && jurrac(m))));

        // Jurrac Spinos
        add(r, 44689688L, on("spawn", TRIGGER).specialSummons().allowedInDamageStep()
                .when(DrevScriptsE::killedToGrave)
                .resolve(ctx -> ctx.specialSummonToken(SPINOS_TOKEN, ctx.opponent(), BattlePosition.FACE_UP_ATTACK)));

        // Jurrac Velphito
        add(r, 65961683L,
                on("forge", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance s = ctx.source();
                    if (!(e instanceof DuelEvent.Summoned m) || m.uid() != s.uid || m.type() != SummonType.SYNCHRO) return;
                    int sum = ctx.synchroMaterialsInGraveyard(s).stream().mapToInt(c -> Math.max(0, c.data.monster().atk())).sum();
                    ctx.setOriginalAtk(s, sum, null);
                    ctx.setOriginalDef(s, sum, null);
                }),
                on("bite", TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && ambush(ctx))
                        .resolve(ctx -> { if (ambush(ctx)) ctx.destroy(ctx.attackTarget()); }));

        // Jurrac Titano
        add(r, 85028288L,
                rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("vs_monsters", RestrictionKind.CANNOT_BE_TARGETED_BY_MONSTERS, Filters.self()),
                rule("vs_traps", RestrictionKind.CANNOT_BE_TARGETED_BY_TRAPS, Filters.self()),
                on("rage", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> ctx.banishableGraveyardMonsters(
                                        (x, c) -> jurrac(c) && c.data.monster().atk() <= 1700), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 1000, 0, Until.END_OF_TURN); }));

        // Jurrac Guaiba
        add(r, 11012887L, on("call", TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> killed(ctx, e) != null)
                .condition(ctx -> room(ctx, ctx.controller()) && !jurracPool(ctx).isEmpty())
                .resolve(ctx -> {
                    CardInstance c = callJurrac(ctx);
                    if (c != null) ctx.forbidAttackUntilTurn(c, ctx.state().turnNumber());
                }));

        // Jurrac Stauriko et ses Jetons
        add(r, 48411996L, on("eggs", TRIGGER).specialSummons().allowedInDamageStep()
                .when(DrevScriptsE::diedInBattle)
                .resolve(ctx -> {
                    if (me(ctx).monsters().size() > 3) return;                 // « 2 Jetons » : tout ou rien (5 zones)
                    ctx.specialSummonToken(JURRAC_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                    ctx.specialSummonToken(JURRAC_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }));
        add(r, JURRAC_TOKEN.id(), rule("only_jurrac", RestrictionKind.TRIBUTABLE_ONLY_FOR, (ctx, c) -> jurrac(c)));
    }

    private static boolean ambush(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return monsterUp(ctx.source()) && ctx.attacker() == ctx.source() && t != null && t.position() == BattlePosition.FACE_DOWN_DEFENSE;
    }

    // ------------------------------------------------------------------ Scrap

    private static void scrap(CardScriptRegistry r) {
        // Scrap Chimera (restriction de Matériel : MaterialRules)
        add(r, 56746202L, on("salvage", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL && monsterUp(ctx.source()))
                .condition(ctx -> room(ctx, ctx.controller()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && scrapTuner(c)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx, ctx.controller())) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Scrap Goblin
        add(r, 83135907L, rule("tough", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()), brittle(), recover("Scrap Goblin"));
        // Scrap Beast
        add(r, 19139516L, brittle(), recover("Scrap Beast"));

        // Scrap Hunter
        add(r, 55624610L, on("hunt", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> monsterUp(ctx.source()) && me(ctx).deck().stream().anyMatch(c -> c.data.isMonster() && c.data.monster().isTuner()))
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && monsterUp(c) && c.controller() == ctx.controller() && scrap(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    List<CardInstance> tuners = me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().isTuner()).toList();
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t) || tuners.isEmpty()) return;
                    CardInstance sent = ctx.select("ygocraft.select.send_to_graveyard", tuners, 1, 1).getFirst();
                    scrapDestroy(ctx, List.of(t));
                    if (t.zone().isOnField()) return;
                    ctx.sendToGraveyard(sent);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Scrap Golem
        add(r, 82012319L, on("build", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && (room(ctx, ctx.controller()) || room(ctx, ctx.opponent())))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && scrap(c)
                        && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) summonToEitherSide(ctx, ctx.target(0), List.of()); }));

        // Scrap Dragon
        add(r, 76774528L,
                on("breath", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> ctx.targets().stream().anyMatch(c -> c.zone() != ZoneType.MONSTER_ZONE))
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.oneEach((ctx, c) -> c.zone().isOnField() && c.controller() == ctx.controller(),
                                (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> scrapDestroy(ctx, ctx.targets().stream().filter(ctx::isStillValidTarget).toList())),
                on("rise", TRIGGER).specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedBy(ctx.source()) != ctx.source().owner
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                        .condition(ctx -> room(ctx, ctx.controller()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && scrap(c)
                                && c.data.monster().frame() != MonsterFrame.SYNCHRO && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx, ctx.controller())) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Scrapyard
        add(r, 1050684L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> me(ctx).deck().stream().anyMatch(DrevScriptsE::scrapTuner))
                .resolve(ctx -> {
                    List<CardInstance> in = me(ctx).deck().stream().filter(DrevScriptsE::scrapTuner).toList();
                    if (in.isEmpty()) return;
                    ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", in, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Scrapstorm
        add(r, 48445393L, on("activate", CARD_ACTIVATION).drawsCards().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> me(ctx).deck().stream().anyMatch(DrevScriptsE::scrap) && me(ctx).deck().size() >= 2)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && scrap(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    List<CardInstance> in = me(ctx).deck().stream().filter(DrevScriptsE::scrap).toList();
                    if (!ctx.isStillValidTarget(t) || in.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", in, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                    ctx.then();
                    ctx.draw(ctx.controller(), 1);
                    ctx.then();
                    if (monsterUp(t)) scrapDestroy(ctx, List.of(t));
                }));

        // Scrap Sheen
        add(r, 74439492L, on("activate", CARD_ACTIVATION).allowedInDamageStep().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && scrap(c)))
                .resolve(ctx -> {
                    if (!ctx.isStillValidTarget(ctx.target(0))) return;
                    scrapDestroy(ctx, List.of(ctx.target(0)));
                    me(ctx).monsters().stream().filter(c -> c.isFaceUp() && scrap(c)).toList()
                            .forEach(c -> ctx.modifyStatsUntil(c, 1000, 0, Until.END_OF_TURN));
                }));

        // Scrap Rage
        add(r, 59699355L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION && raging(ctx))
                .resolve(ctx -> {
                    if (!raging(ctx)) return;
                    CardInstance t = ctx.attackTarget();
                    int life = t.incarnation();
                    ctx.modifyStats(t, 0, 2000);
                    ctx.atEndOfBattlePhase(x -> { if (t.zone() == ZoneType.MONSTER_ZONE && t.incarnation() == life) scrapDestroy(x, List.of(t)); });
                }));

        // Guts of Steel
        add(r, 33970665L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx, ctx.controller()) || room(ctx, ctx.opponent()))
                .target(Targeting.exactly(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && scrap(c)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    List<CardInstance> three = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (three.isEmpty()) return;
                    CardInstance pick = ctx.select(ctx.opponent(), "ygocraft.select.special_summon", three, 1, 1).getFirst();
                    summonToEitherSide(ctx, pick, three.stream().filter(c -> c != pick).toList());
                }));
    }

    /** Choix du Terrain puis de la position, avant toute modification ; {@code banished} : les cartes retirées ensuite. */
    private static void summonToEitherSide(EffectContext ctx, CardInstance c, List<CardInstance> banished) {
        int me = ctx.controller(), them = ctx.opponent(), side = -1;
        if (room(ctx, me) && room(ctx, them))
            side = ctx.chooseOption(me, "ygocraft.select.field_side", List.of("ygocraft.option.my_field", "ygocraft.option.opponent_field")) == 0 ? me : them;
        else if (room(ctx, me)) side = me;
        else if (room(ctx, them)) side = them;
        BattlePosition pos = side < 0 ? null : ctx.choosePosition(c);
        if (pos != null) ctx.specialSummon(c, side, pos);
        banished.forEach(ctx::banish);
    }

    private static boolean raging(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return t != null && monsterUp(t) && !t.position().isAttack() && scrap(t);
    }

    /** « Face-up Defense Position … targeted for an attack: destroy this card at the end of the Battle Phase. » */
    public static EffectDefinition.Builder brittle() {
        return on("brittle", CONTINUOUS).onEvent((ctx, e) -> {
            CardInstance s = ctx.source();
            if (!(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() != s.uid || s.position() != BattlePosition.FACE_UP_DEFENSE) return;
            int life = s.incarnation();
            ctx.atEndOfBattlePhase(x -> { if (s.zone() == ZoneType.MONSTER_ZONE && s.incarnation() == life) scrapDestroy(x, List.of(s)); });
        });
    }

    public static EffectDefinition.Builder recover(String except) {
        return on("recover", TRIGGER).optional().allowedInDamageStep()
                .when(DrevScriptsE::scrappedToGrave)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && scrap(c)
                        && !Filters.hasName(c, except)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); });
    }

    // ------------------------------------------------------------------ Dragons

    private static void dragons(CardScriptRegistry r) {
        // Dragon Knight Draco-Equiste
        add(r, 14017402L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                rule("mirror", RestrictionKind.REFLECTS_EFFECT_DAMAGE, Filters.self()),
                on("copy", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()
                                && c.data.monster().frame() == MonsterFrame.SYNCHRO && ctx.race(c) == MonsterRace.DRAGON))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), self = ctx.source();
                            if (!ctx.isStillValidTarget(t)) return;
                            String name = t.data.name();
                            long id = t.data.id();
                            ctx.banish(t);
                            if (t.zone() != ZoneType.BANISHED || !monsterUp(self)) return;
                            ctx.renameThisTurn(self, name);
                            ctx.gainEffectsThisTurn(self, id);
                        }));

        // Golem Dragon
        add(r, 9666558L, rule("guard", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c != ctx.source()
                && c.controller() == ctx.controller() && monsterUp(c) && ctx.race(c) == MonsterRace.DRAGON));

        // Alligator's Sword Dragon
        add(r, 3366982L, rule("fly", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> {
            if (c != ctx.source()) return false;
            List<CardInstance> up = foe(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList();
            return !up.isEmpty() && up.stream().allMatch(m -> ctx.hasAttribute(m, Attribute.EARTH) || ctx.hasAttribute(m, Attribute.WATER)
                    || ctx.hasAttribute(m, Attribute.FIRE));
        }));

        // Shooting Star Dragon (Matériels : MaterialRules)
        add(r, 24696097L,
                on("excavate", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && me(ctx).deck().size() >= 5)
                        .resolve(ctx -> {
                            if (me(ctx).deck().size() < 5) return;
                            int tuners = (int) ctx.excavate(ctx.controller(), 5).stream()
                                    .filter(c -> c.data.isMonster() && c.data.monster().isTuner()).count();
                            ctx.shuffleDeck(ctx.controller());
                            CardInstance self = ctx.source();
                            if (!monsterUp(self)) return;
                            if (tuners > 0) ctx.allowAttacks(self, tuners);
                            else ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (x, c) -> c == self);
                        }),
                on("shield", QUICK).oncePerTurn().allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null
                                && (ctx.threatensMonsters(ctx.respondingTo()) || ctx.destroysSpellTrapsOf(ctx.respondingTo())))
                        .resolve(ctx -> {
                            if (ctx.negateEffect(ctx.respondingTo())) ctx.destroyAnywhere(ctx.respondingTo().source());
                        }),
                dodge().oncePerTurn(), comeBack());

        // Red Nova Dragon (Matériels : MaterialRules)
        add(r, 97489701L,
                on("tuners", CONTINUOUS).scalingAura(Filters.self(), ctx -> 500 * (int) me(ctx).graveyard().stream()
                        .filter(c -> c.data.isMonster() && c.data.monster().isTuner()).count(), ctx -> 0),
                rule("tough", RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT, Filters.self()),
                dodge(), comeBack());
    }
}
