package com.ygocraft.cards.duea;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellSpeed;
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

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.FLIP;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Duelist Alliance et ses produits, lot F. */
final class DueaScriptsF {
    private DueaScriptsF() {}

    private static final String SAMURAI = "Superheavy Samurai";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, List.of(effects).stream().map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean onFieldUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.controller() == ctx.controller(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP;
    }

    private static boolean normalSummonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().usesNormalSummon();
    }

    private static boolean samurai(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && mine(ctx, c) && Filters.isArchetype(c, SAMURAI);
    }

    /** « When this card is Normal or Special Summoned: You can change its battle position. » */
    private static EffectDefinition.Builder changesOwnPosition() {
        return on("position", TRIGGER).optional().canMissTiming().allowedInDamageStep()
                .when(DueaScriptsF::summonedSelf)
                .condition(ctx -> onFieldUp(ctx.source()))
                .resolve(ctx -> {
                    CardInstance c = ctx.source();
                    if (c.zone() != ZoneType.MONSTER_ZONE) return;
                    ctx.changePosition(c, c.position() == BattlePosition.FACE_UP_ATTACK
                            ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                });
    }

    /** Le monstre adverse qui combat un « Superheavy Samurai » à moi, ou null. */
    private static CardInstance samuraiFoe(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        if (a == null || d == null) return null;
        if (!mine(ctx, a)) { CardInstance x = a; a = d; d = x; }
        return samurai(ctx, a) && !mine(ctx, d) && d.zone() == ZoneType.MONSTER_ZONE && d.isFaceUp() ? d : null;
    }

    /** Soulfire Suit : s'équipe depuis la main ou depuis le Terrain. */
    private static EffectDefinition.Builder equip(String key, ZoneType from) {
        return on(key, IGNITION)
                .condition(ctx -> ctx.source().zone() == from && ctx.source().isFaceUp() == (from == ZoneType.MONSTER_ZONE)
                        && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && samurai(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), self = ctx.source();
                    if (self.zone() == from && ctx.isStillValidTarget(t) && samurai(ctx, t)) ctx.equipMonster(self, t);
                });
    }

    private static List<CardInstance> deck(EffectContext ctx, CardFilter f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> f.test(ctx, c)).toList();
    }

    private static void search(EffectContext ctx, CardFilter f) {
        List<CardInstance> found = deck(ctx, f);
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    static void register(CardScriptRegistry r) {
        // Golden Dragon Summoner — Sacrifiez 1 monstre, puis ciblez 1 monstre sur le Terrain ; renvoyez-le à la main.
        card(r, 28565527L, on("return", IGNITION).hardOncePerTurn()
                .condition(ctx -> ctx.state().monstersOnField().size() >= 2)
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .target(new Targeting(1, 1, Filters.monsterOnField(), null, true, null))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Blue Dragon Summoner — envoyée du Terrain au Cimetière : 1 Monstre Normal Dragon, Guerrier ou Magicien.
        CardFilter normals = (ctx, c) -> c.data.isNormalMonster()
                && (c.data.monster().race() == MonsterRace.DRAGON || c.data.monster().race() == MonsterRace.WARRIOR
                || c.data.monster().race() == MonsterRace.SPELLCASTER);
        card(r, 55969226L, on("search", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.GRAVEYARD)
                .condition(ctx -> !deck(ctx, normals).isEmpty())
                .resolve(ctx -> search(ctx, normals)));

        // Red Sparrow Summoner — détruite au combat par un monstre adverse attaquant, envoyée à VOTRE Cimetière.
        CardFilter warrior = (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR && c.data.monster().atk() >= 0
                && c.data.monster().atk() <= 1500 && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK);
        card(r, 81354330L,
                on("track", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    int uid = ctx.source().uid;
                    if (e instanceof DuelEvent.AttackDeclared a && (a.targetUid() == uid || a.attackerUid() == uid))
                        ctx.setCardCounter(ctx.source(), "attacked", a.targetUid() == uid ? 1 : 0);
                    else if (e instanceof DuelEvent.AttackRedirected a && a.targetUid() == uid)
                        ctx.setCardCounter(ctx.source(), "attacked", 1);
                })),
                on("call", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.previousCardCounter(ctx.source(), "attacked") == 1
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                        .condition(ctx -> room(ctx) && !deck(ctx, warrior).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, warrior);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // White Tiger Summoner — Invoquée Normalement : 1 Monstre Normal de Niveau 4 ou moins de la main ; aura +100/+100.
        CardFilter small = (ctx, c) -> c.zone() == ZoneType.HAND && mine(ctx, c) && c.data.isNormalMonster()
                && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c);
        card(r, 28348939L,
                on("call", TRIGGER).optional().canMissTiming().specialSummons().when(DueaScriptsF::normalSummonedSelf)
                        .condition(ctx -> room(ctx) && ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> small.test(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> found = ctx.state().player(ctx.controller()).hand().stream()
                                    .filter(c -> small.test(ctx, c)).toList();
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon_hand", found, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                        }),
                on("aura", CONTINUOUS).aura(new EffectParts.StatAura(
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && mine(ctx, c), 100, 100)));

        // Green Turtle Summoner — FLIP : détruisez 1 monstre adverse ciblé.
        card(r, 54747648L, on("flip", FLIP).destroysTargets().threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Superheavy Samurai Blue Brawler
        card(r, 41628550L, changesOwnPosition(),
                rule("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()));

        // Superheavy Samurai Swordsman — après le calcul des dommages : ATK/DEF du monstre adverse à 0 (obligatoire).
        card(r, 77013169L, changesOwnPosition(),
                on("cut", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp() && samuraiFoe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = samuraiFoe(ctx);
                            if (foe == null) return;
                            ctx.setFinalAtk(foe, 0);
                            ctx.setFinalDef(foe, 0);
                        }));

        // Superheavy Samurai Big Benkei — les « Superheavy Samurai » attaquent en Défense et appliquent leur DEF.
        card(r, 3117804L, changesOwnPosition(),
                rule("defense_attack", RestrictionKind.CAN_ATTACK_IN_DEFENSE, DueaScriptsF::samurai),
                rule("with_def", RestrictionKind.ATTACKS_WITH_DEF, DueaScriptsF::samurai));

        // Battleguard King — 1 attaque de plus par Guerrier sacrifié, ce tour.
        card(r, 39389320L, on("rage", IGNITION).oncePerTurn()
                .condition(ctx -> onFieldUp(ctx.source()) && ctx.canStillEnterBattlePhase())
                .cost(Cost.chooseUpTo("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c != ctx.source() && ctx.race(c) == MonsterRace.WARRIOR).toList(), 5,
                        (ctx, chosen) -> { ctx.setCostValue(chosen.size()); chosen.forEach(ctx::tribute); }))
                .resolve(ctx -> { if (onFieldUp(ctx.source())) ctx.allowAttacks(ctx.source(), 1 + ctx.costValue()); }));

        // Deskbot 001 — +500/+500 par Machine ; se relève si 2+ Machines sont Invoquées Spécialement en même temps.
        java.util.function.ToIntFunction<EffectContext> machines = ctx -> 500 * (int) ctx.state().player(ctx.controller()).monsters()
                .stream().filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.MACHINE).count();
        card(r, 94693857L,
                on("stats", CONTINUOUS).scalingAura(Filters.self(), machines, machines),
                on("grave_revive", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.recentEvents().stream().filter(o -> {
                                    if (!(o instanceof DuelEvent.Summoned s) || !s.type().isSpecial()) return false;
                                    CardInstance m = ctx.state().card(s.uid());
                                    return m != null && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp() && ctx.race(m) == MonsterRace.MACHINE;
                                }).count() >= 2)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Battleguard Rage — ciblez 1 Guerrier : +1000 ATK, ses victimes de combat retournent en main ; détruite avec lui.
        CardFilter bound = com.ygocraft.cards.rds.RdsScriptsE::bound;
        card(r, 42233477L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> ctx.state().damageTiming() == null || ctx.state().damageTiming() == DamageStepTiming.START
                                || ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && mine(ctx, c)
                                && ctx.race(c) == MonsterRace.WARRIOR))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp() && onFieldUp(ctx.source()))
                                com.ygocraft.cards.rds.RdsScriptsE.bind(ctx, ctx.target(0));
                        }),
                on("power", CONTINUOUS).scalingAura(bound, ctx -> 1000, ctx -> 0),
                rule("back", RestrictionKind.BATTLE_VICTIMS_TO_HAND, bound),
                on("unbind", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PositionChanged p && p.position() == BattlePosition.FACE_DOWN_DEFENSE
                            && p.uid() == ctx.cardCounter(ctx.source(), "bound")) ctx.setCardCounter(ctx.source(), "bound", 0);
                }),
                on("broken", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> onFieldUp(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE
                                && m.uid() != 0 && m.uid() == ctx.cardCounter(ctx.source(), "bound"))
                        .resolve(ctx -> { if (onFieldUp(ctx.source())) ctx.destroy(ctx.source()); }));

        // Battleguard Howling — un Guerrier à vous ciblé par une attaque ou un effet de monstre adverse.
        card(r, 78621186L, on("activate", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> {
                    CardFilter myWarrior = (c2, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && mine(c2, c)
                            && c2.race(c) == MonsterRace.WARRIOR;
                    var link = ctx.respondingTo();
                    if (link != null && link.source().data.isMonster() && link.controller() == ctx.opponent()
                            && link.targetUids().stream().map(ctx.state()::card).anyMatch(t -> t != null && myWarrior.test(ctx, t))) return true;
                    return ctx.state().damageTiming() == null && ctx.attacker() != null && ctx.attackTarget() != null
                            && myWarrior.test(ctx, ctx.attackTarget());
                })
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int before = lpTotal(ctx);
                    ctx.inflictDamage(ctx.opponent(), Math.max(0, t.data.monster().atk()));
                    if (lpTotal(ctx) < before) ctx.returnToHand(t);
                }));

        // Superheavy Samurai Soulfire Suit — s'équipe (main ou Terrain), Niveau 5 ; défaussée : -800 DEF et indestructible.
        CardFilter wearer = (ctx, c) -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE
                && Integer.valueOf(c.uid).equals(ctx.source().equippedToUid());
        card(r, 4786063L,
                equip("equip_hand", ZoneType.HAND).fromHand(),
                equip("equip_field", ZoneType.MONSTER_ZONE),
                rule("five", RestrictionKind.LEVEL_BECOMES_FIVE, wearer),
                on("samurai_guard", QUICK).fromHand().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND
                                && (ctx.state().damageTiming() == null || ctx.state().damageTiming() == DamageStepTiming.START
                                || ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION
                                || ctx.state().damageTiming() == DamageStepTiming.CALCULATION))
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND && !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS),
                                ctx -> ctx.discard(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> samurai(ctx, c) && c.position() == BattlePosition.FACE_UP_DEFENSE))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int uid = t.uid, incarnation = t.incarnation();
                            CardFilter same = (c2, c) -> c.uid == uid && c.incarnation() == incarnation;
                            ctx.modifyStatsUntil(t, 0, -800, EffectContext.Until.END_OF_TURN);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, same);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, same);
                        }));

        // Deskbot 002 — Invoquée Spécialement : cherche 1 « Deskbot » ; les autres Machines gagnent 500/500.
        CardFilter deskbot = (ctx, c) -> Filters.isArchetype(c, "Deskbot");
        card(r, 59368956L,
                on("search", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .condition(ctx -> !deck(ctx, deskbot).isEmpty())
                        .resolve(ctx -> search(ctx, deskbot)),
                on("aura", CONTINUOUS).aura(new EffectParts.StatAura((ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE
                        && c.isFaceUp() && mine(ctx, c) && ctx.race(c) == MonsterRace.MACHINE, 500, 500)));

        // Stegocyber — depuis le Cimetière pendant le calcul des dommages d'une attaque adverse.
        card(r, 99733359L, on("grave_revive", QUICK).hardOncePerTurn().allowedInDamageStep().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD
                        && ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION && ctx.attacker() != null
                        && ctx.attacker().controller() == ctx.opponent() && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.payLp(1000))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.GRAVEYARD || !room(ctx)
                            || !ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                    ctx.banishWhenItLeaves(self);
                    ctx.preventBattleDamage(ctx.controller());
                }));

        // Dracocension — 1 fois par tour : sacrifiez 1 Dragon avec un Niveau, Invoquez 1 Wyrm du même Niveau du Deck.
        card(r, 16960351L,
                on("activate", CARD_ACTIVATION),
                on("wyrm_call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> onFieldUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                        .filter(c -> ctx.race(c) == MonsterRace.DRAGON && c.data.monster().hasLevel()
                                                && !wyrms(ctx, c.data.monster().level(), c).isEmpty()).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(c -> { ctx.setCostValue(c.data.monster().level()); ctx.tribute(c); })))
                        .resolve(ctx -> {
                            if (!onFieldUp(ctx.source()) || !room(ctx)) return;
                            List<CardInstance> found = wyrms(ctx, ctx.costValue(), null);
                            if (found.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m)))
                                ctx.setCardCounter(m, EffectContext.VICTIMS_TO_DECK_COUNTER, 1);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Spy-C-Spy — Invoquée Normalement (obligatoire) : 1 carte au hasard de l'Extra Deck adverse.
        card(r, 21088856L, on("spy", TRIGGER).when(DueaScriptsF::normalSummonedSelf)
                .resolve(ctx -> {
                    List<CardInstance> extra = ctx.state().player(ctx.opponent()).extraDeck();
                    if (extra.isEmpty()) return;
                    CardInstance seen = extra.get(ctx.randomIndex(extra.size()));
                    ctx.selectRevealed(ctx.controller(), "ygocraft.select.look_at", List.of(seen), 0, 1);
                    int atk = Math.max(0, seen.data.monster().atk());
                    if (atk >= 2000) { if (onFieldUp(ctx.source())) ctx.modifyStats(ctx.source(), 1000, 0); }
                    else ctx.gainLifePoints(ctx.controller(), atk);
                }));

        // Chaos Seed — LUMIÈRE et TÉNÈBRES sur le Terrain : récupérez 1 Guerrier LUMIÈRE/TÉNÈBRES banni. 1 par tour.
        card(r, 76766706L, on("activate", CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> controls(ctx, Attribute.LIGHT) && controls(ctx, Attribute.DARK))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                        && c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR
                        && (ctx.hasAttribute(c, Attribute.LIGHT) || ctx.hasAttribute(c, Attribute.DARK))))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Face-Off — activation d'une Magie/d'un Piège ou d'un effet de monstre pendant la Damage Step : annulez et détruisez.
        card(r, 39276790L, on("activate", CARD_ACTIVATION).speed(SpellSpeed.THREE).allowedInDamageStep().threatensMonsters()
                .condition(ctx -> {
                    var l = ctx.respondingTo();
                    return l != null && ctx.state().damageTiming() != null
                            && (l.effect().type() == CARD_ACTIVATION || l.source().data.isMonster());
                })
                .resolve(ctx -> {
                    var l = ctx.respondingTo();
                    if (l == null) return;
                    ctx.negateActivation(l);
                    CardInstance src = l.source();
                    if (src.zone().isOnField() || src.zone() == ZoneType.HAND) ctx.destroyAnywhere(src);
                }));
    }

    /** Total des LP : sert à savoir si des dommages ont bien été infligés (même renvoyés). */
    private static int lpTotal(EffectContext ctx) {
        return ctx.state().player(0).lifePoints() + ctx.state().player(1).lifePoints();
    }

    private static boolean controls(EffectContext ctx, Attribute a) {
        return ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.hasAttribute(c, a));
    }

    private static List<CardInstance> wyrms(EffectContext ctx, int level, CardInstance gone) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().race() == MonsterRace.WYRM && c.data.monster().level() == level
                && (gone == null ? ctx.canBeSpecialSummoned(c) : ctx.canBeSpecialSummonedWithout(c, gone))).toList();
    }
}
