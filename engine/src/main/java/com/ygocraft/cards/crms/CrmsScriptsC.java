package com.ygocraft.cards.crms;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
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

/** Crimson Crisis, lot C : Morphtronic, Réacteurs, Machines. */
final class CrmsScriptsC {
    private CrmsScriptsC() {}

    private static final String MORPH = "Morphtronic";
    private static final String TRAP_REACTOR = "Trap Reactor Y FI", SPELL_REACTOR = "Spell Reactor RE", SKY_FIRE = "Flying Fortress SKY FIRE";
    /** Compteurs affichés « Compteurs : N ». */
    private static final String COUNTER = com.ygocraft.cards.crv.CrvScriptsE.COUNTER;

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean onField(CardInstance c) { return c.zone().isOnField(); }

    private static boolean attack(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_ATTACK; }

    private static boolean defense(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_DEFENSE; }

    private static boolean morph(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, MORPH); }

    private static boolean myMorph(EffectContext ctx, CardInstance c) { return monsterUp(c) && c.controller() == ctx.controller() && morph(c); }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) { return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid; }

    static void register(CardScriptRegistry r) {
        morphtronics(r);
        reactors(r);
        machines(r);
    }

    private static void morphtronics(CardScriptRegistry r) {
        // Morphtronic Boarden
        add(r, 48381268L,
                rule("board_direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> attack(ctx.source()) && myMorph(ctx, c)),
                rule("board_wall", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> defense(ctx.source()) && c != ctx.source() && myMorph(ctx, c)));

        // Morphtronic Slingen
        CardFilter fodder = (ctx, c) -> myMorph(ctx, c) && !Filters.hasName(c, "Morphtronic Slingen");
        add(r, 75775867L,
                on("sling", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> attack(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream().filter(c -> fodder.test(ctx, c)).toList(),
                                1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .target(Targeting.exactly(1, (ctx, c) -> onField(c)).chosenAfterCost())
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                rule("sling_shield", RestrictionKind.MAY_DESTROY_INSTEAD,
                        (ctx, c) -> defense(ctx.source()) && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && morph(c)));

        // Morphtronic Rusty Engine
        CardFilter morphMonster = (ctx, c) -> monsterUp(c) && morph(c);
        r.register(new SimpleScript(20686759L, List.of(
                com.ygocraft.cards.mrd.MrdScripts.equipActivation(morphMonster, 0, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(morphMonster),
                on("rust_track", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m != null) ctx.setCardCounter(ctx.source(), "rusted", m.uid + 1);
                }).build(),
                // l'Équipement et son monstre partent dans le même lot d'événements
                on("rust", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.BOTH)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d
                                && d.uid() + 1 == ctx.previousCardCounter(ctx.source(), "rusted")
                                && ctx.triggerEvents().stream().anyMatch(x -> x instanceof DuelEvent.CardMoved m
                                && m.uid() == ctx.source().uid && m.from() == ZoneType.SPELL_TRAP_ZONE))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.previousCardCounter(ctx.source(), "rusted") - 1);
                            int damage = m == null ? 0 : Math.max(0, m.data.monster().atk());
                            ctx.inflictDamage(ctx.controller(), damage);
                            ctx.inflictDamage(ctx.opponent(), damage);
                        }).build())));

        // Morphtronic Map
        add(r, 56074358L,
                on("activate", CARD_ACTIVATION),
                on("map_count", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PositionChanged p && p.from() != null && p.from() != p.position())
                        ctx.setCardCounter(ctx.source(), COUNTER, ctx.cardCounter(ctx.source(), COUNTER) + 1);
                }),
                on("map_atk", CONTINUOUS).scalingAura((ctx, c) -> monsterUp(c) && morph(c),
                        ctx -> 300 * ctx.cardCounter(ctx.source(), COUNTER), ctx -> 0),
                on("map_revive", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> morph(c) && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Morphtronic Forcefield
        add(r, 77229910L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(CrmsScriptsC::threatensMyMorph)
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, MORPH)).toList();
                            List<CardInstance> pick = found.isEmpty() ? found : ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1);
                            ctx.negateActivation(ctx.respondingTo());
                            pick.forEach(c -> {
                                ctx.reveal(c);
                                ctx.returnToHand(c);
                            });
                            if (!found.isEmpty()) ctx.shuffleDeck(ctx.controller());
                        }));

        // Morphtronic Mix-up
        add(r, 14613029L,
                on("activate", CARD_ACTIVATION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> me(ctx).monsters().stream().filter(c -> myMorph(ctx, c)).count() >= 2)
                        .target(Targeting.exactly(2, (ctx, c) -> onField(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            List<CardInstance> left = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            if (left.isEmpty()) return;
                            ctx.destroy(left.size() == 1 ? left.getFirst()
                                    : ctx.select(ctx.opponent(), "ygocraft.select.destroy_one", left, 1, 1).getFirst());
                        }));
    }

    /**
     * Le maillon auquel on répond est l'activation d'une Magie / d'un Piège qui détruirait un de vos Morphtronic.
     * shortcut: un effet « non ciblé » compte dès qu'il peut détruire des monstres (on ne sait pas lesquels).
     */
    private static boolean threatensMyMorph(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || link.effect().type() != CARD_ACTIVATION || !ctx.threatensMonsters(link)) return false;
        List<CardInstance> mine = me(ctx).monsters().stream().filter(c -> myMorph(ctx, c)).toList();
        boolean targetsMonster = link.targetUids().stream().map(ctx.state()::card)
                .anyMatch(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE);
        return targetsMonster ? mine.stream().anyMatch(c -> link.targetUids().contains(c.uid)) : !mine.isEmpty();
    }

    private static void reactors(CardScriptRegistry r) {
        // Summon Reactor SK
        // shortcut: brûle à la première Invocation VUE par cette carte, même si une autre a eu lieu avant son arrivée ce tour.
        add(r, 89493368L,
                on("sk_burn", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                                && monsterUp(ctx.source()) && !ctx.usedThisTurn("sk_burn"))
                        .cost(Cost.of(ctx -> !ctx.usedThisTurn("sk_burn"), ctx -> ctx.markUsedThisTurn("sk_burn")))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800)),
                on("sk_block", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && monsterUp(ctx.source()) && ctx.usedThisTurn("sk_burn")
                                && !ctx.usedThisTurn("sk_block") && ctx.state().card(a.attackerUid()) != null
                                && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                        .cost(Cost.of(ctx -> !ctx.usedThisTurn("sk_block"), ctx -> ctx.markUsedThisTurn("sk_block")))
                        .resolve(EffectContext::negateAttack),
                on("sk_fortress", IGNITION).specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && !fortresses(ctx).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> monsterUp(ctx.source()) && reactor(ctx, TRAP_REACTOR) != null && reactor(ctx, SPELL_REACTOR) != null,
                                ctx -> {
                                    CardInstance trap = reactor(ctx, TRAP_REACTOR), spell = reactor(ctx, SPELL_REACTOR);
                                    ctx.sendToGraveyard(trap);
                                    ctx.sendToGraveyard(spell);
                                    ctx.sendToGraveyard(ctx.source());
                                }), ctx -> java.util.Arrays.asList(reactor(ctx, TRAP_REACTOR), reactor(ctx, SPELL_REACTOR), ctx.source())))
                        .resolve(ctx -> {
                            List<CardInstance> found = fortresses(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = pick.zone() == ZoneType.DECK;
                            ctx.specialSummonProperly(pick, ctx.controller(), ctx.choosePosition(pick));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }));

        // Trap Reactor Y FI / Spell Reactor RE
        add(r, 52286175L, reactorShot("trap_shot", c -> c.data.isTrap()));
        add(r, 15175429L, reactorShot("spell_shot", c -> c.data.isSpell()));

        // Flying Fortress SKY FIRE
        add(r, 16898077L,
                on("procedure", CONTINUOUS).cannotNormalSummon(),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("sky_cannon", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send", ctx -> me(ctx).hand(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.exactly(1, (ctx, c) -> onField(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                intercept("sky_summon", (ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                        && s.type() != SummonType.FLIP ? s.uid() : 0),
                intercept("sky_set", (ctx, e) -> e instanceof DuelEvent.MonsterSet m && m.player() == ctx.opponent() ? m.uid()
                        : e instanceof DuelEvent.SpellTrapSet t && t.player() == ctx.opponent() ? t.uid() : 0));
    }

    private static CardInstance reactor(EffectContext ctx, String name) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && Filters.hasName(c, name) && c != ctx.source()).findFirst().orElse(null);
    }

    private static List<CardInstance> fortresses(EffectContext ctx) {
        return Stream.of(me(ctx).hand(), me(ctx).deck(), me(ctx).graveyard()).flatMap(List::stream)
                .filter(c -> Filters.hasName(c, SKY_FIRE)).toList();
    }

    private static EffectDefinition.Builder reactorShot(String key, java.util.function.Predicate<CardInstance> kind) {
        return on(key, QUICK).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return monsterUp(ctx.source()) && link != null && link.controller() == ctx.opponent()
                            && link.effect().type() == CARD_ACTIVATION && kind.test(link.source()) && onField(link.source());
                })
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link != null && onField(link.source()) && ctx.destroy(link.source())) ctx.inflictDamage(ctx.opponent(), 800);
                });
    }

    /** « Une fois par tour adverse, 1 effet parmi 2 » : la carte Invoquée ou Posée ({@code uidOf} ≠ 0) est détruite. */
    private static EffectDefinition.Builder intercept(String key, java.util.function.ToIntBiFunction<EffectContext, DuelEvent> uidOf) {
        return on(key, TRIGGER).optional().allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT).threatensMonsters()
                .when((ctx, e) -> monsterUp(ctx.source()) && ctx.state().turnPlayer() == ctx.opponent() && !ctx.usedThisTurn("sky")
                        && uidOf.applyAsInt(ctx, e) != 0)
                .cost(Cost.of(ctx -> !ctx.usedThisTurn("sky"), ctx -> ctx.markUsedThisTurn("sky")))
                .resolve(ctx -> {
                    List<CardInstance> fresh = ctx.triggerEvents().stream().mapToInt(e -> uidOf.applyAsInt(ctx, e)).filter(u -> u != 0)
                            .mapToObj(ctx.state()::card).filter(c -> c != null && onField(c)).toList();
                    if (fresh.isEmpty()) return;
                    CardInstance t = fresh.size() == 1 ? fresh.getFirst()
                            : ctx.select("ygocraft.select.destroy_one", fresh, 1, 1).getFirst();
                    if (ctx.destroy(t)) ctx.inflictDamage(ctx.opponent(), 800);
                });
    }

    private static void machines(CardScriptRegistry r) {
        // Hyper Synchron
        add(r, 40348946L,
                on("hyper", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance s = synchroUsing(ctx, e);
                            return s != null && ctx.race(s) == MonsterRace.DRAGON;
                        })
                        .resolve(ctx -> ctx.triggerEvents().stream().map(e -> synchroUsing(ctx, e)).filter(java.util.Objects::nonNull)
                                .forEach(s -> {
                                    if (!monsterUp(s)) return;
                                    ctx.modifyStats(s, 800, 0);
                                    int turn = ctx.state().turnNumber(), uid = s.uid;
                                    ctx.setCardCounter(s, "hyper_banish", turn);
                                    ctx.atEndPhase(end -> {
                                        CardInstance now = end.state().card(uid);
                                        if (now != null && monsterUp(now) && end.cardCounter(now, "hyper_banish") == turn) end.banish(now);
                                    });
                                })));

        // B.E.S. Big Core MK-2
        add(r, 75937826L,
                rule("free", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                        (ctx, c) -> ctx.state().player(c.controller()).monsters().isEmpty()),
                on("counters", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type().isSpecial())
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.setCardCounter(ctx.source(), COUNTER, 3); }),
                rule("battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                // le combat est fini quand les déclencheurs d'après-calcul sont relevés : il est retenu à la déclaration
                on("fight", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a) ctx.setCardCounter(ctx.source(), "fight",
                            a.attackerUid() == ctx.source().uid || a.targetUid() == ctx.source().uid ? 1 : 0);
                }),
                on("wear", TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && monsterUp(ctx.source()) && ctx.cardCounter(ctx.source(), "fight") == 1)
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), "fight", 0);
                            if (!monsterUp(ctx.source())) return;
                            int n = ctx.cardCounter(ctx.source(), COUNTER);
                            if (n > 0) ctx.setCardCounter(ctx.source(), COUNTER, n - 1); else ctx.destroy(ctx.source());
                        }));

        // Dimension Fortress Weapon
        add(r, 1596508L, rule("seal", RestrictionKind.NO_DECK_TO_GRAVEYARD, (ctx, c) -> false));

        // Hydra Viper
        add(r, 37869028L,
                on("aqua", CONTINUOUS).attackTribute((ctx, c) -> ctx.race(c) == MonsterRace.AQUA),
                rule("triple", RestrictionKind.THIRD_ATTACK, Filters.self()));

        // Armoroid
        add(r, 73333463L,
                on("armor_clear", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.TRIBUTE
                                && ctx.tributesOf(ctx.source()).stream().anyMatch(c -> c.data.name().contains("roid")
                                && c.data.monster().race() == MonsterRace.MACHINE))
                        .resolve(ctx -> ctx.state().allCards().stream()
                                .filter(c -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE))
                                .toList().forEach(ctx::banish)));

        // Black Salvo
        add(r, 88671720L,
                on("salvo", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.NORMAL)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> ctx.level(c) == 4 && ctx.hasAttribute(c, Attribute.DARK)
                                        && ctx.race(c) == MonsterRace.MACHINE && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                                ctx.negateEffects(t);
                        }));

        // Inmato
        add(r, 39703254L,
                on("inmato", QUICK).drawsCards()
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            if (!monsterUp(ctx.source()) || link == null || link.controller() != ctx.opponent()
                                    || !(link.source().data.isSpell() || link.source().data.isTrap()) || link.targetUids().size() != 1) return false;
                            CardInstance t = ctx.state().card(link.targetUids().getFirst());
                            return t != null && t != ctx.source() && monsterUp(t) && ctx.race(t) == MonsterRace.PLANT;
                        })
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // Scanner — nom, Attribut, Niveau, ATK et DEF du monstre banni jusqu'à la End Phase ; banni s'il quitte le Terrain.
        add(r, 75198893L,
                on("scan", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.opponent()
                                && c.isFaceUp() && c.data.isMonster()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (!monsterUp(self) || !ctx.isStillValidTarget(t)) return;
                            ctx.setCardCounter(self, "scan", ctx.state().turnNumber());
                            ctx.renameThisTurn(self, t.data.name());
                            ctx.declareAttribute(t.data.monster().attribute());
                            if (t.data.monster().hasLevel()) ctx.setLevelThisTurn(self, t.data.monster().level());
                            ctx.setOriginalAtk(self, Math.max(0, t.data.monster().atk()), EffectContext.Until.END_OF_TURN);
                            ctx.setOriginalDef(self, Math.max(0, t.data.monster().def()), EffectContext.Until.END_OF_TURN);
                        }),
                rule("scan_attribute", RestrictionKind.BECOMES_DECLARED_ATTRIBUTE, CrmsScriptsC::scanning),
                rule("scan_leave", RestrictionKind.BANISHED_WHEN_IT_LEAVES, CrmsScriptsC::scanning));
    }

    private static boolean scanning(EffectContext ctx, CardInstance c) {
        return c == ctx.source() && ctx.cardCounter(c, "scan") == ctx.state().turnNumber();
    }

    /** Monstre Synchro pour lequel cette carte vient d'être envoyée au Cimetière, sinon null. */
    private static CardInstance synchroUsing(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return null;
        CardInstance m = ctx.state().card(s.uid());
        return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source()) ? m : null;
    }
}
