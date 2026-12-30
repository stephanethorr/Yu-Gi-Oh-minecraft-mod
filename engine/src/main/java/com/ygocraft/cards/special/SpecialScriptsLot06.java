package com.ygocraft.cards.special;

import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.tlm.TlmScriptsB;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static com.ygocraft.cards.mrd.MrdScripts.opponentJustAttacked;
import static com.ygocraft.cards.special.SpecialScriptsJ.onlyProperly;
import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Janvier et février 2008 : Jump Vol. 6, Limited Edition 1, CP05, DP06 (Evil HERO) et DP07 (Jesse Anderson). */
final class SpecialScriptsLot06 {
    private SpecialScriptsLot06() {}

    static final long METAL_FIEND = 24874631L;
    private static final CardData METAL_FIEND_TOKEN = token(METAL_FIEND, "Metal Fiend Token", Attribute.DARK, MonsterRace.FIEND, 1, 0, 0);
    private static final CardData GRINDER_TOKEN = token(75732623L, "Grinder Token", Attribute.DARK, MonsterRace.FIEND, 1, 0, 0);
    private static final CardData SKYBLASTER_TOKEN = token(12958920L, "Skyblaster Token", Attribute.DARK, MonsterRace.FIEND, 4, 500, 500);

    private static CardData token(long id, String name, Attribute a, MonsterRace race, int level, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), a, race, level, atk, def), "");
    }

    static void register(CardScriptRegistry r) {
        jumps(r);
        champion(r);
        evilHeroes(r);
        jesse(r);
    }

    private static void jumps(CardScriptRegistry r) {
        // The Wicked Dreadroot — jamais Spéciale, 3 Sacrifices, ATK et DEF des autres monstres divisées par 2.
        r.register(SimpleScript.of(62180201L,
                rule("never_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("offering", RestrictionKind.MUST_TRIBUTE_THREE, (ctx, c) -> c.controller() == ctx.controller()),
                rule("dread_atk", RestrictionKind.HALVE_ATK, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE),
                rule("dread_def", RestrictionKind.HALVE_DEF, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE)));
        // Van'Dalgyon the Dark Dragon Lord — vous annulez une activation adverse avec un Contre-Piège : Invocation Spéciale
        // depuis la main, puis l'effet qui correspond au type annulé.
        r.register(SimpleScript.of(24857466L,
                EffectDefinition.builder("arrive", TRIGGER).optional().specialSummons().fromHand()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && negatedByMyCounter(ctx, e) != null)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            int mask = 0;
                            for (DuelEvent e : ctx.recentEvents()) {
                                CardInstance n = negatedByMyCounter(ctx, e);
                                if (n != null) mask |= n.data.isSpell() ? 1 : n.data.isTrap() ? 2 : 4;
                            }
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.HAND || !ctx.canBeSpecialSummoned(self)) return;
                            if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.setCardCounter(self, "vandal", mask);
                        }).build(),
                EffectDefinition.builder("vandal#spell", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> vandalArrived(ctx, e, 1))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1500)).build(),
                EffectDefinition.builder("vandal#trap", TRIGGER).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> vandalArrived(ctx, e, 2))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build(),
                EffectDefinition.builder("vandal#monster", TRIGGER).specialSummons()
                        .when((ctx, e) -> vandalArrived(ctx, e, 4))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));
        // Blast Sphere — attaqué face verso : s'équipe à l'attaquant ; à la prochaine Standby adverse, le détruit et inflige son ATK.
        r.register(SimpleScript.of(26302522L,
                EffectDefinition.builder("latch", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid
                                && p.from() == BattlePosition.FACE_DOWN_DEFENSE && ctx.attackTarget() == ctx.source()
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                                && ctx.state().battleStep() == BattleStep.DAMAGE)
                        .resolve(ctx -> {
                            if (up(ctx.source()) && ctx.attacker() != null && !ctx.equipSelfTo(ctx.attacker())) ctx.destroy(ctx.source());
                        }).build(),
                EffectDefinition.builder("blast", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent()) && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE
                                && ctx.equippedMonster(ctx.source()) != null)
                        .resolve(ctx -> {
                            CardInstance m = ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE ? ctx.equippedMonster(ctx.source()) : null;
                            if (m == null) return;
                            int atk = ctx.effectiveAtk(m);
                            if (ctx.destroy(m)) ctx.inflictDamage(ctx.opponent(), atk);
                        }).build()));
        // Copycat — à l'Invocation : prend l'ATK / DEF d'origine d'un monstre adverse face recto.
        r.register(SimpleScript.of(26376390L, EffectDefinition.builder("mimic", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.SET)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), self = ctx.source();
                    if (!up(self) || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int atk = ctx.originalAtk(t), def = ctx.originalDef(t);
                    ctx.setOriginalAtk(self, atk, null);
                    ctx.setOriginalDef(self, def);
                }).build()));
        // Relieve Monster — à une déclaration d'attaque adverse : 1 de vos monstres en main, puis 1 monstre Niveau 4 de la main.
        r.register(SimpleScript.of(37507488L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> opponentJustAttacked(ctx) && (me(ctx).hand().stream().anyMatch(SpecialScriptsLot06::levelFour)
                        || me(ctx).monsters().stream().anyMatch(SpecialScriptsLot06::levelFour)))
                .target(Targeting.exactly(1, Filters.controlledByYou().and((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    List<CardInstance> found = new ArrayList<>(me(ctx).hand().stream().filter(c -> levelFour(c) && ctx.canBeSpecialSummoned(c)).toList());
                    if (levelFour(t) && !t.isToken() && t.owner == ctx.controller()) found.add(t);
                    CardInstance next = found.isEmpty() ? null : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    BattlePosition pos = next == null ? null : ctx.choosePosition(next);
                    ctx.returnToHand(t);
                    ctx.then();
                    if (next != null && next.zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0) ctx.specialSummon(next, ctx.controller(), pos);
                }).build()));
        // Cloning — Invocation Normale / Flip adverse : 1 « Clone Token » copie du monstre ciblé, détruit avec lui.
        r.register(SimpleScript.of(86871614L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.opponent()
                        && c.data.monster().hasLevel() && justNormalSummoned(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || me(ctx).freeMonsterZone() < 0) return;
                    CardData data = token(86871615L, "Clone Token", ctx.attribute(t), ctx.race(t), ctx.level(t),
                            Math.max(0, ctx.originalAtk(t)), Math.max(0, ctx.originalDef(t)));
                    BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                    if (!ctx.specialSummonToken(data, ctx.controller(), pos)) return;
                    CardInstance clone = me(ctx).monsters().stream().filter(m -> m.isToken() && m.data.id() == data.id())
                            .max(Comparator.comparingInt(m -> m.uid)).orElse(null);
                    if (clone != null) ctx.whenDestroyed(t, next -> {
                        if (clone.zone() == ZoneType.MONSTER_ZONE) next.destroy(clone);
                    });
                }).build()));
    }

    private static void champion(CardScriptRegistry r) {
        // Fiend's Sanctuary — 1 « Metal Fiend Token » : ne peut pas attaquer, renvoie les dommages de combat, se paie ou meurt.
        r.register(SimpleScript.of(24874630L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                    ctx.specialSummonToken(METAL_FIEND_TOKEN, ctx.controller(), pos);
                }).build()));
        r.register(SimpleScript.of(METAL_FIEND,
                rule("still", RestrictionKind.CANNOT_ATTACK, Filters.self()),
                rule("mirror", RestrictionKind.REFLECT_BATTLE_DAMAGE, Filters.self()),
                EffectDefinition.builder("upkeep", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.MONSTER_ZONE) return;
                            boolean pay = me(ctx).lifePoints() >= 1000 && ctx.chooseOption(ctx.controller(), "ygocraft.select.upkeep",
                                    List.of("ygocraft.option.pay_1000", "ygocraft.option.destroy_card")) == 0;
                            if (pay) ctx.payLifePoints(1000);
                            else ctx.destroy(ctx.source());
                        }).build()));
    }

    private static void evilHeroes(CardScriptRegistry r) {
        // Evil HERO Infernal Prodigy — sans monstre : depuis la main ; Sacrifié pour un « HERO » : piochez 1 à l'End Phase.
        r.register(SimpleScript.of(50304345L,
                EffectDefinition.builder("procedure", CONTINUOUS).handSpecialSummonInAttack(ctx -> me(ctx).monsters().isEmpty()).build(),
                EffectDefinition.builder("legacy", TRIGGER).oncePerTurn().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.tributedThisTurn(ctx.source(), false)
                                && ctx.state().allCards().stream().anyMatch(c -> Filters.isArchetype(c, "HERO") && ctx.tributedForSummonOf(ctx.source(), c)))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));
        // Armor Breaker — Union Guerrier ; dommages de combat du monstre équipé : détruit 1 carte.
        r.register(new SimpleScript(87798440L, MfcScripts.union((ctx, c) -> up(c) && ctx.race(c) == MonsterRace.WARRIOR,
                0, 0, true, true,
                EffectDefinition.builder("break", TRIGGER).destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.opponent()
                                && ctx.unionHolder(ctx.source()) != null && b.sourceUid() == ctx.unionHolder(ctx.source()).uid)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));
        // Evil HERO Wild Cyclone — attaque sans Magies/Pièges adverses ; dommages : détruit ses Magies/Pièges face verso.
        r.register(SimpleScript.of(13293158L, onlyProperly(), TlmScriptsB.gearLock(),
                EffectDefinition.builder("gale", TRIGGER).destroysSpellTraps(ctx -> true)
                        .threatensTraps((ctx, p) -> p == ctx.opponent() && !hidden(ctx).isEmpty())
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                        .resolve(ctx -> ctx.destroyAll(hidden(ctx))).build()));
        // Evil HERO Infernal Sniper — insensible à la destruction par Magies ; 1000 à votre Standby Phase, en Défense face recto.
        r.register(SimpleScript.of(50282757L, onlyProperly(),
                rule("ward", RestrictionKind.CANNOT_BE_DESTROYED_BY_SPELLS, Filters.self()),
                EffectDefinition.builder("snipe", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE)
                        .resolve(ctx -> {
                            if (up(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE) ctx.inflictDamage(ctx.opponent(), 1000);
                        }).build()));
        // Evil HERO Malicious Fiend — pendant la Battle Phase adverse, leurs monstres passent en Attaque et doivent l'attaquer.
        r.register(SimpleScript.of(86676862L,
                rule("lure", RestrictionKind.MUST_BE_ATTACKED, Filters.self()),
                rule("frenzy", RestrictionKind.MUST_ATTACK, (ctx, c) -> c.controller() == ctx.opponent() && foeBattle(ctx)),
                EffectDefinition.builder("provoke", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!up(ctx.source()) || !foeBattle(ctx) || !(e instanceof DuelEvent.PhaseChanged || e instanceof DuelEvent.Summoned)) return;
                    for (CardInstance m : List.copyOf(ctx.state().player(ctx.opponent()).monsters()))
                        if (m.position() != BattlePosition.FACE_UP_ATTACK) ctx.flipWithoutEffect(m, BattlePosition.FACE_UP_ATTACK);
                }).build()));
        // Dark Calling — Fusion « Dark Fusion » en bannissant les Matériels de la main et/ou du Cimetière.
        r.register(SimpleScript.of(12071500L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !callable(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> fusions = callable(ctx);
                    if (fusions.isEmpty()) return;
                    CardInstance f = ctx.select("ygocraft.select.special_summon", fusions, 1, 1).getFirst();
                    List<CardInstance> pool = callPool(ctx);
                    List<CardInstance> firsts = pool.stream().filter(a -> partners(ctx, f, a).size() > 0).toList();
                    CardInstance a = ctx.select("ygocraft.select.fusion_materials", firsts, 1, 1).getFirst();
                    CardInstance b = ctx.select("ygocraft.select.fusion_materials", partners(ctx, f, a), 1, 1).getFirst();
                    ctx.darkFusionSummon(f, List.of(a, b), ZoneType.BANISHED);
                }).build()));
        // Revoke Fusion — défaussez « Polymerization » ; 1 Fusion au Cimetière, 1 de ses Matériels de la main, jusqu'à l'End Phase.
        r.register(SimpleScript.of(49469105L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !revokable(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.discard", ctx -> me(ctx).hand().stream()
                                .filter(c -> c != ctx.source() && Filters.hasName(c, "Polymerization")).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> {
                    List<CardInstance> fusions = revokable(ctx);
                    if (fusions.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance f = ctx.select("ygocraft.select.send_to_graveyard", fusions, 1, 1).getFirst();
                    CardInstance m = ctx.select("ygocraft.select.special_summon", materialsInHand(ctx, f), 1, 1).getFirst();
                    BattlePosition pos = ctx.choosePosition(m);
                    ctx.sendToGraveyard(f);
                    if (ctx.specialSummon(m, ctx.controller(), pos))
                        ctx.atEndPhase(next -> { if (m.zone() == ZoneType.MONSTER_ZONE) next.sendToGraveyard(m); });
                }).build()));
        // Hero's Rule 2 — annule une carte ou un effet qui cible une carte d'un Cimetière.
        r.register(SimpleScript.of(85854214L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().targetUids().stream()
                        .anyMatch(u -> ctx.state().card(u) != null && ctx.state().card(u).zone() == ZoneType.GRAVEYARD))
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }).build()));
    }

    private static void jesse(CardScriptRegistry r) {
        // Grave Squirmer — détruit au combat : détruit 1 carte.
        r.register(SimpleScript.of(48343627L, EffectDefinition.builder("squirm", TRIGGER).allowedInDamageStep().destroysTargets()
                .destroysSpellTraps(ctx -> true).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
        // Grinder Golem — chez l'adversaire, en échange de 2 « Grinder Token » de votre côté ; plus d'Invocation Normale ce tour.
        r.register(SimpleScript.of(75732622L,
                EffectDefinition.builder("procedure", CONTINUOUS).opponentFieldProcedure(new EffectParts.NoMaterials(ctx -> freeZones(ctx) >= 2)).build(),
                rule("lock", RestrictionKind.NO_NORMAL_SUMMON_THE_TURN_SUMMONED, (ctx, c) -> false),
                EffectDefinition.builder("grind", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || !ctx.summonedByOwnProcedure(ctx.source())) return;
                    for (int i = 0; i < 2; i++) ctx.specialSummonToken(GRINDER_TOKEN, ctx.source().owner, BattlePosition.FACE_UP_ATTACK);
                }).build()));
        // Phantom Skyblaster — Jetons à l'Invocation ; 300 par « Skyblaster » à votre Standby Phase, sans attaque ce tour.
        r.register(SimpleScript.of(12958919L,
                EffectDefinition.builder("flock", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP))
                        .condition(ctx -> freeZones(ctx) > 0)
                        .resolve(ctx -> {
                            int max = Math.min(me(ctx).monsters().size(), freeZones(ctx));
                            if (max <= 0) return;
                            int n = 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.how_many",
                                    IntStream.rangeClosed(1, max).mapToObj(i -> "ygocraft.option.count_" + i).toList());
                            for (int i = 0; i < n; i++) ctx.specialSummonToken(SKYBLASTER_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                EffectDefinition.builder("salvo", TRIGGER).optional().oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            int n = (int) me(ctx).monsters().stream().filter(SpecialScriptsLot06::skyblaster).count();
                            if (n > 0) ctx.inflictDamage(ctx.opponent(), 300 * n);
                            int me = ctx.controller();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == me && skyblaster(c));
                        }).build()));
        // Hand Destruction — chaque joueur envoie 2 cartes de sa main au Cimetière puis pioche 2.
        r.register(SimpleScript.of(74519184L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> hand(ctx, ctx.controller()).size() >= 2 && hand(ctx, ctx.opponent()).size() >= 2)
                .resolve(ctx -> {
                    int first = ctx.state().turnPlayer();
                    List<CardInstance> gone = new ArrayList<>();
                    for (int p : new int[]{first, 1 - first}) {
                        List<CardInstance> hand = hand(ctx, p);
                        if (hand.size() >= 2) gone.addAll(ctx.select(p, "ygocraft.select.send_to_graveyard", hand, 2, 2));
                    }
                    gone.forEach(ctx::sendToGraveyard);
                    for (int p : new int[]{first, 1 - first})
                        if (gone.stream().filter(c -> c.owner == p).count() == 2) ctx.draw(p, 2);
                }).build()));
        // Crystal Release — Équipement « Crystal Beast » +800 ; parti du Terrain : 1 « Crystal Beast » du Deck en Magie Continue.
        r.register(SimpleScript.of(10004783L,
                com.ygocraft.cards.mrd.MrdScripts.equipActivation((ctx, c) -> up(c) && crystal(c), 800, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo((ctx, c) -> crystal(c)),
                EffectDefinition.builder("release", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0 && !deckCrystals(ctx).isEmpty())
                        .resolve(ctx -> place(ctx, 1)).build()));
        // Crystal Tree — 1 compteur à chaque pose de « Crystal Beast » ; envoyé au Cimetière : autant de « Crystal Beast » du Deck.
        r.register(SimpleScript.of(47408488L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("grow", CONTINUOUS).onEvent(com.ygocraft.engine.effect.EffectParts.EventListener.batch((ctx, events) -> {
                    if (!ctx.source().isFaceUp() || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return;
                    if (events.stream().anyMatch(e -> e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.SPELL_TRAP_ZONE
                            && crystal(ctx.state().card(m.uid()))))
                        ctx.setCardCounter(ctx.source(), TREE, ctx.cardCounter(ctx.source(), TREE) + 1);
                })).build(),
                EffectDefinition.builder("harvest", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && ctx.cardCounter(ctx.source(), TREE) > 0 && !deckCrystals(ctx).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE, ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), TREE));
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> place(ctx, ctx.costValue())).build()));
        // Counter Gem — toute la Zone Magie/Piège au Cimetière, les « Crystal Beast » du Cimetière reviennent jusqu'à l'End Phase.
        r.register(SimpleScript.of(11136371L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !gemTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> back = gemTargets(ctx), others = otherBackrow(ctx);
                    int room = PlayerState.SPELL_TRAP_ZONES - (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE ? 1 : 0);
                    if (back.size() > room) back = ctx.select("ygocraft.select.crystal_place", back, room, room);
                    others.forEach(ctx::sendToGraveyard);
                    back.forEach(ctx::placeAsSpell);
                    int me = ctx.controller();
                    ctx.atEndPhase(next -> next.destroyAll(next.state().allCards().stream()
                            .filter(c -> c.zone().isOnField() && c.isFaceUp() && c.controller() == me && c.data.name().contains("Crystal Beast"))
                            .toList()));
                }).build()));
        // Crystal Pair — un « Crystal Beast » détruit au combat : 1 « Crystal Beast » du Deck en Magie Continue, plus de dommages
        // de combat ce tour. Le moteur range d'office le monstre détruit en Zone Magie/Piège : activer ce Piège vaut « je l'envoie
        // au Cimetière » (coût), même résultat que le choix de la vraie carte.
        r.register(SimpleScript.of(47121070L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> !deckCrystals(ctx).isEmpty() && !fallen(ctx).isEmpty())
                .cost(Cost.sending(Cost.of(ctx -> !fallen(ctx).isEmpty(), ctx -> fallen(ctx).stream()
                        .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE).toList().forEach(ctx::sendToGraveyard)), ctx -> fallen(ctx).stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE).toList()))
                .resolve(ctx -> {
                    place(ctx, 1);
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, (c2, c) -> true);
                }).build()));
    }

    // ------------------------------------------------------------------ aides

    private static final String TREE = com.ygocraft.cards.crv.CrvScriptsE.COUNTER;

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean standbyOf(EffectContext ctx, DuelEvent e, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == player
                && ctx.source().zone().isOnField() && ctx.source().isFaceUp();
    }

    private static int freeZones(EffectContext ctx) {
        return (int) IntStream.range(0, PlayerState.MONSTER_ZONES).filter(i -> me(ctx).monsterZoneUsable(i)).count();
    }

    private static boolean levelFour(CardInstance c) {
        return c.data.isMonster() && c.data.monster().hasLevel() && c.data.monster().level() == 4;
    }

    private static boolean justNormalSummoned(EffectContext ctx, CardInstance c) {
        return ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.uid() == c.uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP));
    }

    /** La carte adverse dont {@code e} annule l'activation, si c'est un de vos Contre-Pièges qui l'annule ; sinon null. */
    private static CardInstance negatedByMyCounter(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.ActivationNegated n)) return null;
        List<DuelEvent> events = ctx.recentEvents();
        CardInstance negated = ctx.state().card(n.uid());
        if (negated == null || negated.owner == ctx.controller()) return null;
        // le Contre-Piège est le maillon qui finit de se résoudre juste après l'annulation
        for (int i = events.indexOf(e) + 1; i < events.size(); i++)
            if (events.get(i) instanceof DuelEvent.ChainLinkResolved r) {
                CardInstance c = ctx.state().card(r.uid());
                return c != null && c.owner == ctx.controller() && c.data.isTrap()
                        && c.data.trapType() == com.ygocraft.engine.card.TrapType.COUNTER ? negated : null;
            }
        return null;
    }

    private static boolean vandalArrived(EffectContext ctx, DuelEvent e, int bit) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && (ctx.cardCounter(ctx.source(), "vandal") & bit) != 0;
    }

    private static List<CardInstance> hidden(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE
                && !c.isFaceUp() && c.controller() == ctx.opponent()).toList();
    }

    private static boolean foeBattle(EffectContext ctx) {
        return ctx.state().turnPlayer() == ctx.opponent() && ctx.state().phase() == Phase.BATTLE;
    }

    private static List<CardInstance> callPool(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>(me(ctx).hand().stream().filter(c -> c.data.isMonster()).toList());
        if (ctx.canBanishFromGraveyard()) pool.addAll(me(ctx).graveyard().stream().filter(c -> c.data.isMonster()).toList());
        return pool;
    }

    private static List<CardInstance> partners(EffectContext ctx, CardInstance fusion, CardInstance a) {
        return callPool(ctx).stream().filter(b -> b != a && MaterialRules.fusion(fusion.data, List.of(ctx.materialData(a), ctx.materialData(b))))
                .toList();
    }

    private static List<CardInstance> callable(EffectContext ctx) {
        if (me(ctx).freeMonsterZone() < 0) return List.of();
        List<CardInstance> pool = callPool(ctx);
        return me(ctx).extraDeck().stream().filter(f -> MaterialRules.darkOnly(f.data)
                && pool.stream().anyMatch(a -> !partners(ctx, f, a).isEmpty())).toList();
    }

    private static List<CardInstance> materialsInHand(EffectContext ctx, CardInstance fusion) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && fusion.data.monster().namedMaterials().contains(c.data.id())
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> revokable(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(f -> f.data.isMonster() && f.data.monster().frame() == MonsterFrame.FUSION
                && !materialsInHand(ctx, f).isEmpty()).toList();
    }

    private static List<CardInstance> hand(EffectContext ctx, int player) {
        return ctx.state().player(player).hand().stream().filter(c -> c != ctx.source()).toList();
    }

    private static boolean skyblaster(CardInstance c) { return c.data.name().contains("Skyblaster"); }

    private static boolean crystal(CardInstance c) { return c != null && c.data.isMonster() && c.data.name().contains("Crystal Beast"); }

    private static List<CardInstance> deckCrystals(EffectContext ctx) {
        return me(ctx).deck().stream().filter(SpecialScriptsLot06::crystal).toList();
    }

    /** Jusqu'à {@code n} « Crystal Beast » du Deck face recto en Zone Magie/Piège (autant que possible), puis mélange. */
    private static void place(EffectContext ctx, int n) {
        List<CardInstance> found = deckCrystals(ctx);
        long free = IntStream.range(0, PlayerState.SPELL_TRAP_ZONES).filter(i -> me(ctx).spellTraps().stream()
                .noneMatch(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.sequence() == i)).count();
        int count = (int) Math.min(Math.min(n, found.size()), free);
        if (count <= 0) return;
        ctx.select("ygocraft.select.crystal_place", found, count, count).forEach(ctx::placeAsSpell);
        ctx.shuffleDeck(ctx.controller());
    }

    private static List<CardInstance> otherBackrow(EffectContext ctx) {
        return me(ctx).spellTraps().stream().filter(c -> c != ctx.source() && c.zone() == ZoneType.SPELL_TRAP_ZONE).toList();
    }

    private static List<CardInstance> gemTargets(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(me(ctx).graveyard().stream().filter(SpecialScriptsLot06::crystal).toList());
        out.addAll(otherBackrow(ctx).stream().filter(SpecialScriptsLot06::crystal).toList());
        return out;
    }

    /** Vos « Crystal Beast » détruits au combat à l'instant. */
    private static List<CardInstance> fallen(EffectContext ctx) {
        return ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle())
                .map(e -> ctx.state().card(((DuelEvent.CardDestroyed) e).uid()))
                .filter(c -> crystal(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                        && (c.zone() == ZoneType.GRAVEYARD || c.zone() == ZoneType.SPELL_TRAP_ZONE))
                .toList();
    }
}
