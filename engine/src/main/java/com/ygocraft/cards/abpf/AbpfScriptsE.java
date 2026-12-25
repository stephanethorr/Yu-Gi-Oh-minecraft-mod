package com.ygocraft.cards.abpf;

import com.ygocraft.cards.tlm.TlmScriptsB;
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
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.*;

/** Absolute Powerforce, lot E. */
final class AbpfScriptsE {
    private AbpfScriptsE() {}

    static final CardData CEREMONIAL_TOKEN = CardData.monster(82340057L, "Ceremonial Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.EARTH, MonsterRace.ROCK, 1, 0, 0), "Special Summoned by a card effect.");

    private static final String ATTACKED = "attacked_e", DRILL = "drill_back", DIED = "inti_died";

    static void register(CardScriptRegistry r) {
        monsters(r);
        synchros(r);
        spellsAndTraps(r);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean tuner(CardInstance c) { return c.data.isMonster() && c.data.monster().isTuner(); }

    private static boolean synchro(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO; }

    private static boolean mine(EffectContext ctx, CardInstance c, ZoneType z) { return c.zone() == z && c.owner == ctx.controller(); }

    /** Monstre de votre Cimetière portant ce nom et Invocable Spécialement. */
    private static CardFilter graveNamed(String... names) {
        return (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster() && java.util.Arrays.stream(names).anyMatch(n -> Filters.hasName(c, n))
                && ctx.canBeSpecialSummoned(c);
    }

    private static boolean destroyedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static boolean diedInBattle(EffectContext ctx, DuelEvent e) {
        return destroyedSelf(ctx, e) && ((DuelEvent.CardDestroyed) e).byBattle();
    }

    /** Invoque la cible (au Cimetière) dans la position choisie. */
    private static void reviveTarget(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.reveal(c);
        ctx.shuffleDeck(ctx.controller());
    }

    private static void monsters(CardScriptRegistry r) {
        // Drill Synchron
        add(r, 56286179L,
                rule("drill", RestrictionKind.PIERCING, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                        && ctx.race(c) == MonsterRace.WARRIOR),
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    CardInstance by = ctx.state().card(a.attackerUid()), t = a.targetUid() > 0 ? ctx.state().card(a.targetUid()) : null;
                    ctx.setCardCounter(ctx.source(), ATTACKED, by != null && t != null && by.controller() == ctx.controller()
                            && ctx.race(by) == MonsterRace.WARRIOR && !t.position().isAttack() ? by.uid + 1 : 0);
                }),
                // shortcut: la position du monstre attaqué est celle de la déclaration d'attaque
                on("draw", TRIGGER).optional().oncePerTurn().drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent() && monsterUp(ctx.source())
                                && ctx.cardCounter(ctx.source(), ATTACKED) == d.sourceUid() + 1)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Dark Bug
        add(r, 44341034L, on("dig", TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && tuner(c) && ctx.level(c) == 3 && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !room(ctx)) return;
                    if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) ctx.negateEffects(t);
                }));

        // Oracle of the Sun
        add(r, 42280216L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty() && me(ctx).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()),
                on("search", TRIGGER).optional().allowedInDamageStep()
                        .when(AbpfScriptsE::destroyedSelf)
                        .condition(ctx -> !antsAndSupays(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, antsAndSupays(ctx))));

        // Fire Ant Ascator
        add(r, 78275321L, on("dig", TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when(AbpfScriptsE::diedInBattle)
                .condition(AbpfScriptsE::room)
                .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster() && ctx.level(c) == 5
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    ctx.negateEffects(t);
                    int uid = t.uid, life = ctx.state().card(uid).incarnation();
                    ctx.atEndPhase(c2 -> {
                        CardInstance now = c2.state().card(uid);
                        if (now != null && now.zone() == ZoneType.MONSTER_ZONE && now.incarnation() == life) c2.sendToGraveyard(now);
                    });
                }));

        // Weeping Idol
        add(r, 5763020L, on("procedure", CONTINUOUS).alsoBanishingProcedure(1, (ctx, c) -> tuner(c)));

        // Apocatequil
        add(r, 41158734L,
                rule("level", RestrictionKind.LEVEL_PLUS_ONE, (ctx, c) -> c == ctx.source() && monsterUp(c)
                        && me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && tuner(m))),
                on("oracle", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when(AbpfScriptsE::destroyedSelf)
                        .condition(AbpfScriptsE::room)
                        .target(Targeting.exactly(1, graveNamed("Oracle of the Sun")))
                        .resolve(AbpfScriptsE::reviveTarget));

        // Supay
        add(r, 78552773L, on("oracle", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD
                        && (ctx.sentFromFieldByEffect(ctx.source()) >= 0 && e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                        && m.from() == ZoneType.MONSTER_ZONE && m.to() == ZoneType.GRAVEYARD
                        || e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && !d.byBattle()))
                .condition(ctx -> room(ctx) && !deckOracles(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = deckOracles(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = found.getFirst();
                    BattlePosition pos = ctx.choosePosition(c);
                    if (!ctx.specialSummon(c, ctx.controller(), pos)) return;
                    CardInstance now = ctx.state().card(c.uid);
                    ctx.modifyStats(now, ctx.effectiveAtk(now), 0);
                    ctx.returnToHandAtEndOfTurn(now);
                    ctx.shuffleDeck(ctx.controller());
                }));
    }

    private static List<CardInstance> antsAndSupays(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Fire Ant Ascator") || Filters.hasName(c, "Supay")).toList();
    }

    private static List<CardInstance> deckOracles(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Oracle of the Sun") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void synchros(CardScriptRegistry r) {
        // Majestic Red Dragon
        add(r, 67030233L,
                rule("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, Filters.self()),
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a) ctx.setCardCounter(ctx.source(), ATTACKED, a.attackerUid() == ctx.source().uid ? 1 : 0);
                }),
                on("burst", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && monsterUp(ctx.source()) && ctx.cardCounter(ctx.source(), ATTACKED) == 1)
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), ATTACKED, 0);
                            ctx.destroyAll(ctx.state().monstersOnField().stream().filter(c -> !c.position().isAttack()).toList());
                        }),
                on("drain", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                            int atk = ctx.effectiveAtk(t), life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, c) -> c == t && c.incarnation() == life);
                            if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), atk, 0, Until.END_OF_TURN);
                        }),
                on("return", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD)
                                && Filters.hasName(c, "Red Dragon Archfiend") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!monsterUp(ctx.source())) return;
                            BattlePosition pos = ctx.isStillValidTarget(t) ? ctx.choosePosition(t) : null;
                            ctx.returnToHand(ctx.source());
                            if (ctx.source().zone() != ZoneType.EXTRA_DECK || pos == null) return;
                            ctx.then();
                            ctx.specialSummon(t, ctx.controller(), pos);
                        }));

        // Drill Warrior
        add(r, 3429238L,
                on("drill", IGNITION).oncePerTurn().ignitionDuring(Phase.MAIN1)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!monsterUp(self)) return;
                            int atk = ctx.effectiveAtk(self);
                            ctx.modifyStats(self, -(atk - atk / 2), 0);
                            int life = self.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (x, c) -> c == self && c.incarnation() == life);
                        }),
                on("burrow", IGNITION).oncePerTurn().makesDiscard()
                        .condition(ctx -> monsterUp(ctx.source()) && !me(ctx).hand().isEmpty())
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source()) || me(ctx).hand().isEmpty()) return;
                            CardInstance d = ctx.select("ygocraft.select.discard_one", me(ctx).hand(), 1, 1).getFirst();
                            ctx.discard(d);
                            int uid = ctx.source().uid;
                            ctx.banish(ctx.source());
                            CardInstance now = ctx.state().card(uid);
                            if (now.zone() == ZoneType.BANISHED) ctx.setCardCounter(now, DRILL, ctx.state().turnNumber());
                        }),
                on("surface", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.BANISHED
                                && ctx.cardCounter(ctx.source(), DRILL) > 0 && ctx.cardCounter(ctx.source(), DRILL) < ctx.state().turnNumber())
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.BANISHED) return;
                            if (!room(ctx) || !ctx.canBeSpecialSummoned(self)) { ctx.setCardCounter(self, DRILL, 0); return; }
                            if (!ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                            ctx.andThen(next -> {
                                List<CardInstance> found = me(next).graveyard().stream().filter(c -> c.data.isMonster()).toList();
                                if (!found.isEmpty()) next.returnToHand(next.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            });
                        }));

        // Sun Dragon Inti
        add(r, 39823987L,
                on("avenge", TRIGGER).allowedInDamageStep().destroysTargets().inflictsDamage(DamageThreat.OPPONENT)
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when(AbpfScriptsE::diedInBattle)
                        .resolve(ctx -> ctx.state().monstersOnField().stream()
                                .filter(m -> ctx.destroyedByBattleThisTurn(m).stream().anyMatch(c -> c.uid == ctx.source().uid)).findFirst()
                                .ifPresent(killer -> {
                                    int atk = ctx.effectiveAtk(killer);
                                    if (ctx.destroy(killer)) ctx.inflictDamage(ctx.opponent(), atk / 2);
                                })),
                on("quilla", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldTurn(ctx.source()) >= 0
                                && ctx.destroyedOnFieldTurn(ctx.source()) == ctx.state().turnNumber() - 1)
                        .condition(AbpfScriptsE::room)
                        .target(Targeting.exactly(1, graveNamed("Moon Dragon Quilla")))
                        .resolve(AbpfScriptsE::reviveTarget));

        // Moon Dragon Quilla
        add(r, 66818682L,
                on("moon", TRIGGER).recoversLp(DamageThreat.CONTROLLER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance by = ctx.attacker();
                            if (by != null && by.zone() == ZoneType.MONSTER_ZONE) ctx.gainLifePoints(ctx.controller(), ctx.effectiveAtk(by) / 2);
                        }),
                on("inti", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when(AbpfScriptsE::destroyedSelf)
                        .condition(AbpfScriptsE::room)
                        .target(Targeting.exactly(1, graveNamed("Sun Dragon Inti")))
                        .resolve(AbpfScriptsE::reviveTarget));

        // Underground Arachnid — shortcut: la substitution (monstre équipé détruit à la place) est automatique, sans demander
        add(r, 63465535L,
                gearLock(),
                on("web", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0 && !wrapped(ctx))
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (monsterUp(ctx.source()) && !wrapped(ctx) && ctx.isStillValidTarget(t) && monsterUp(t)
                                    && ctx.equipMonster(t, ctx.source())) ctx.setCardCounter(t, "arachnid", ctx.source().uid + 1);
                        }),
                rule("shell", RestrictionKind.DESTROYS_EQUIP_INSTEAD, (ctx, c) -> ctx.state().battleStep() == com.ygocraft.engine.phase.BattleStep.DAMAGE
                        && ctx.cardCounter(c, "arachnid") == ctx.source().uid + 1));

        // Zeman the Ape King
        add(r, 22858242L,
                gearLock(),
                on("guard", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && monsterUp(ctx.source())
                                && ctx.state().card(a.attackerUid()) != null && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                        .condition(ctx -> !offerings(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.send_to_graveyard", AbpfScriptsE::offerings, 1,
                                (ctx, l) -> ctx.sendToGraveyard(l.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.negateAttack(); }));
    }

    private static EffectDefinition.Builder gearLock() {
        var lock = TlmScriptsB.gearLock();
        return on(lock.key(), CONTINUOUS).restriction(lock.restriction().kind(), lock.restriction().affected());
    }

    private static boolean wrapped(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE
                && ctx.cardCounter(c, "arachnid") == ctx.source().uid + 1);
    }

    private static List<CardInstance> offerings(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream().filter(c -> c.data.isMonster()), me(ctx).monsters().stream()).toList();
    }

    private static boolean noSynchroOfMine(EffectContext ctx) {
        return me(ctx).monsters().stream().noneMatch(c -> c.isFaceUp() && synchro(c)) && me(ctx).graveyard().stream().noneMatch(AbpfScriptsE::synchro);
    }

    private static List<CardInstance> returnable(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && synchro(c)).toList();
    }

    private static List<CardInstance> graveTuners(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> tuner(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Peut-on atteindre exactement {@code level} avec des Syntoniseurs du Cimetière (1 par Zone libre, +1 si le Synchro en libère une) ? */
    private static boolean reachable(EffectContext ctx, CardInstance synchro) {
        int level = ctx.level(synchro);
        boolean[][] can = new boolean[8][level + 1];                       // nombre de cartes → somme des Niveaux
        can[0][0] = true;
        int room = tokenZones(ctx) + (synchro.sequence() < 5 ? 1 : 0);
        for (CardInstance c : graveTuners(ctx)) {
            int l = ctx.level(c);
            for (int n = Math.min(room, 7); n >= 1; n--)
                for (int s = level; s >= l; s--) if (can[n - 1][s - l]) can[n][s] = true;
        }
        for (int n = 1; n < 8; n++) if (can[n][level]) return true;
        return false;
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Cards of Consonance
        add(r, 39701395L, on("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> me(ctx).deck().size() >= 2)
                .cost(Cost.choose("ygocraft.select.discard_one", ctx -> me(ctx).hand().stream().filter(c -> tuner(c)
                        && ctx.race(c) == MonsterRace.DRAGON && c.data.monster().atk() <= 1000).toList(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // Variety Comes Out
        add(r, 65196094L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !ctx.synchroSummonedThisTurn(ctx.controller())
                        && returnable(ctx).stream().anyMatch(s -> reachable(ctx, s)))
                .cost(Cost.choose("ygocraft.select.deck_return", ctx -> returnable(ctx).stream().filter(s -> reachable(ctx, s)).toList(),
                        1, (ctx, l) -> {
                            ctx.setCostValue(ctx.level(l.getFirst()));
                            ctx.returnToHand(l.getFirst());
                            ctx.forbidSynchroSummonThisTurn(ctx.controller());
                        }))
                .target(new Targeting(1, 5, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && tuner(c) && ctx.canBeSpecialSummoned(c))
                        // avant le coût (Niveau encore inconnu), la condition a déjà vérifié qu'un total est atteignable
                        .withSetRule((ctx, s) -> ctx.costValue() == 0
                                || s.stream().mapToInt(ctx::level).sum() == ctx.costValue() && s.size() <= tokenZones(ctx)).chosenAfterCost())
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (back.isEmpty() || back.size() != ctx.targets().size()) return;
                    List<BattlePosition> pos = back.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < back.size() && room(ctx); i++) ctx.specialSummon(back.get(i), ctx.controller(), pos.get(i));
                }));

        // Temple of the Sun
        add(r, 91468551L,
                on("activate", CARD_ACTIVATION),
                on("sunlight", CONTINUOUS).scalingAura((ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                        && ctx.arrivedFrom(c) == ZoneType.GRAVEYARD, ctx -> 300, ctx -> 0));

        // Synchro Control
        add(r, 88289295L, on("activate", CARD_ACTIVATION)
                .condition(AbpfScriptsE::noSynchroOfMine)
                .cost(Cost.payLp(1000))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent() && synchro(c) && ctx.controlCanChange()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    if (ctx.state().turnPlayer() == ctx.controller()) { ctx.takeControl(t, Until.END_OF_TURN); return; }
                    int was = t.controller(), uid = t.uid, life = t.incarnation();
                    if (!ctx.takeControl(t, null)) return;                   // jusqu'à VOTRE prochaine End Phase
                    ctx.atEndPhaseOfTurn(ctx.state().turnNumber() + 1, c2 -> {
                        CardInstance now = c2.state().card(uid);
                        if (now != null && now.zone() == ZoneType.MONSTER_ZONE && now.incarnation() == life && now.controller() != was)
                            c2.giveControl(now, was);
                    });
                }));

        // Offering to the Immortals
        add(r, 82340056L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent() && ctx.attackTarget() == null
                        && me(ctx).lifePoints() <= 3000 && tokenZones(ctx) >= 2)
                .resolve(ctx -> {
                    if (ctx.attacker() == null) return;
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, "Earthbound Immortal")
                            || c.data.name().equals("Earthbound Revival") || c.data.name().startsWith("Roar of the Earthbound")).toList();
                    CardInstance wanted = found.isEmpty() ? null : ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    if (!ctx.negateAttack() || tokenZones(ctx) < 2) return;
                    List<CardInstance> before = List.copyOf(me(ctx).monsters());
                    boolean two = ctx.specialSummonToken(CEREMONIAL_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)
                            & ctx.specialSummonToken(CEREMONIAL_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                    me(ctx).monsters().stream().filter(c -> !before.contains(c)).forEach(t -> {
                        ctx.restrictTributeToArchetype(t, "Earthbound Immortal");
                        ctx.forbidTributeExceptSummon(t);
                        ctx.forbidSynchroMaterial(t);
                    });
                    if (two && wanted != null) {
                        ctx.returnToHand(wanted);
                        ctx.reveal(wanted);
                        ctx.shuffleDeck(ctx.controller());
                    }
                }));

        // Call of the Reaper
        add(r, 45133463L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx) && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s
                        && s.type().isSpecial() && ctx.state().card(s.uid()) != null && ctx.state().card(s.uid()).owner == ctx.controller()
                        && ctx.arrivedFrom(ctx.state().card(s.uid())) == ZoneType.GRAVEYARD))
                .target(Targeting.exactly(1, graveNamed("Supay", "Fire Ant Ascator")))
                .resolve(AbpfScriptsE::reviveTarget));

        // Tuner's Scheme
        add(r, 70284332L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> scheme(ctx) != null)
                        .cost(Cost.of(ctx -> scheme(ctx) != null, ctx -> ctx.setCostValue(scheme(ctx).uid)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.state().card(ctx.costValue());
                            if (t == null || !monsterUp(t) || !ctx.takeControlWhileOnField(t)) return;
                            ctx.banishWhenDestroyed(t);
                            ctx.setCardCounter(ctx.source(), "scheme", t.uid + 1);
                        }),
                on("cut", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE && !m.to().isOnField()
                            && ctx.cardCounter(ctx.source(), "scheme") == m.uid() + 1) ctx.destroy(ctx.source());
                }));
    }

    private static int tokenZones(EffectContext ctx) {
        return (int) java.util.stream.IntStream.range(0, 5).filter(me(ctx)::monsterZoneUsable).count();
    }

    private static CardInstance scheme(EffectContext ctx) {
        if (!me(ctx).monsters().isEmpty() && me(ctx).freeMonsterZone() < 0 || !ctx.controlCanChange()) return null;
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.Summoned s && s.type().isSpecial() && s.player() == ctx.opponent()) {
                CardInstance c = ctx.state().card(s.uid());
                if (c != null && monsterUp(c) && synchro(c) && c.controller() == ctx.opponent()) return c;
            }
        return null;
    }
}
