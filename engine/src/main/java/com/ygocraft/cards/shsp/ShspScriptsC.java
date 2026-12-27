package com.ygocraft.cards.shsp;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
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
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/** Shadow Specters, lot C (+ Archfiend Commander, Jump). */
final class ShspScriptsC {
    private ShspScriptsC() {}

    static void register(CardScriptRegistry r) {
        malicevorous(r);
        vampires(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder own(RestrictionKind kind) {
        return on("own_" + kind.name().toLowerCase(), EffectType.CONTINUOUS).restriction(kind, Filters.self());
    }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean malicevorous(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Malicevorous"); }

    private static boolean vampire(CardInstance c) { return Filters.isArchetype(c, "Vampire"); }

    private static boolean darkVampire(CardInstance c) {
        return c.data.isMonster() && vampire(c) && c.data.monster().attribute() == Attribute.DARK;
    }

    private static boolean archfiend(CardInstance c) { return Filters.isArchetype(c, "Archfiend"); }

    private static List<CardInstance> graveTargets(EffectContext ctx, java.util.function.Predicate<CardInstance> p) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> p.test(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** « You can target 1 … in your Graveyard; Special Summon that target » (option : en Défense, effets annulés). */
    private static EffectDefinition.Builder revive(String key, java.util.function.BiPredicate<EffectContext, CardInstance> filter,
                                                   boolean defense, boolean negate) {
        CardFilter target = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && filter.test(ctx, c) && ctx.canBeSpecialSummoned(c);
        return on(key, EffectType.TRIGGER).optional().specialSummons()
                .condition(ShspScriptsC::room)
                .target(Targeting.exactly(1, target))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !room(ctx)) return;
                    int uid = t.uid;
                    if (ctx.specialSummon(t, ctx.controller(), defense ? BattlePosition.FACE_UP_DEFENSE : ctx.choosePosition(t)) && negate)
                        ctx.negateEffects(ctx.state().card(uid));
                });
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e, SummonType type) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == type;
    }

    // ------------------------------------------------------------------ Malicevore

    private static void malicevorous(CardScriptRegistry r) {
        // Malicevorous Spoon — un autre « Malicevorous » (nom différent) Invoqué Normalement / Spécialement chez vous
        card(r, 35307484L, revive("scoop", (ctx, c) -> ctx.race(c) == MonsterRace.FIEND && c.data.monster().hasLevel()
                && ctx.level(c) == 2, false, true)
                .hardOncePerTurn().canMissTiming()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.NORMAL && s.type() != SummonType.SPECIAL
                            || ctx.state().damageTiming() != null || !monsterUp(ctx.source())) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && m.controller() == ctx.controller() && monsterUp(m) && malicevorous(m)
                            && !Filters.nameOf(m).equals(Filters.nameOf(ctx.source()));
                }));

        // Malicevorous Fork
        card(r, 61791132L, on("serve", EffectType.IGNITION).fromHand().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> c != ctx.source() && c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                }));

        // Malicevorous Knife
        card(r, 98780137L, revive("carve", (ctx, c) -> malicevorous(c) && !Filters.hasName(c, "Malicevorous Knife"), false, false)
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL)));
    }

    // ------------------------------------------------------------------ Vampires

    /** « declare 1 card type ; your opponent sends 1 card of that type from their Deck to the Graveyard ». */
    private static EffectDefinition.Builder bite(EffectDefinition.Builder base) {
        return base.cost(Cost.declaring("ygocraft.select.declare_card_type",
                        ctx -> List.of("ygocraft.option.card_monster", "ygocraft.option.card_spell", "ygocraft.option.card_trap")))
                .condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                .resolve(ctx -> {
                    int kind = ctx.costValue();
                    List<CardInstance> found = ctx.state().player(ctx.opponent()).deck().stream()
                            .filter(c -> kind == 0 ? c.data.isMonster() : kind == 1 ? c.data.isSpell() : c.data.isTrap()).toList();
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select(ctx.opponent(), "ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
                    ctx.sendToGraveyard(c);
                    ctx.shuffleDeck(ctx.opponent());
                });
    }

    private static void vampires(CardScriptRegistry r) {
        // Vampire Sorcerer — envoyé au Cimetière par une carte adverse (effet ou combat) ; puis bannissement du Cimetière
        CardFilter search = (ctx, c) -> darkVampire(c) || !c.data.isMonster() && vampire(c);
        card(r, 88728507L,
                on("grimoire", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance s = ctx.source();
                            return e instanceof DuelEvent.CardMoved m && m.uid() == s.uid && m.to() == ZoneType.GRAVEYARD
                                    && s.zone() == ZoneType.GRAVEYARD && s.owner == ctx.controller()
                                    && (!m.from().isOnField() || ctx.controllerWhenItLeftTheField(s) == s.owner)
                                    && (ctx.sentToGraveyardByOpponentThisTurn(s) || ctx.destroyedOnFieldByOpponentThisTurn(s));
                        })
                        .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(c -> search.test(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream()
                                    .filter(c -> search.test(ctx, c)).toList();
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("grave_coffin", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.source().owner == ctx.controller())
                        .cost(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())))
                        .resolve(ctx -> ctx.oneSummonWithoutTributeThisTurn((c2, c) -> c.controller() == c2.controller() && darkVampire(c))));

        // Shadow Vampire — matériels Xyz : MaterialRules (texte)
        CardFilter guest = (ctx, c) -> darkVampire(c) && !Filters.hasName(c, "Shadow Vampire") && ctx.canBeSpecialSummoned(c);
        java.util.function.Function<EffectContext, List<CardInstance>> guests = ctx -> {
            var me = ctx.state().player(ctx.controller());
            return java.util.stream.Stream.concat(me.hand().stream(), me.deck().stream()).filter(c -> guest.test(ctx, c)).toList();
        };
        card(r, 14212201L, on("shadow", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL))
                .condition(ctx -> room(ctx) && !guests.apply(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = guests.apply(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    boolean fromDeck = c.zone() == ZoneType.DECK;
                    boolean done = ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                    if (!done) return;
                    int uid = c.uid, life = c.incarnation(), me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK,
                            (c2, m) -> m.controller() == me && (m.uid != uid || m.incarnation() != life));
                }));

        // Vampire Grace
        card(r, 40607210L,
                on("grave_return", EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SPECIAL
                                    || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            if (m == null || !monsterUp(m) || m.controller() != ctx.controller() || ctx.race(m) != MonsterRace.ZOMBIE
                                    || !m.data.monster().hasLevel() || ctx.level(m) < 5) return false;
                            CardInstance by = ctx.specialSummonedByEffectOf(m);
                            return by != null && by.data.isMonster() && ctx.race(by) == MonsterRace.ZOMBIE;
                        })
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.payLp(2000))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }),
                bite(on("drain", EffectType.IGNITION).oncePerTurn()));

        // Vampire Hunter
        card(r, 80485722L, on("stake", EffectType.TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && darkFoe(ctx) != null)
                .resolve(ctx -> {
                    CardInstance foe = darkFoe(ctx);
                    if (foe != null) ctx.destroy(foe);
                }));

        // Crimson Knight Vampire Bram — 2 monstres Zombie de Niveau 5 (MaterialRules)
        CardFilter theirs = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && c.data.isMonster()
                && ctx.canBeSpecialSummoned(c);
        card(r, 38250531L,
                on("thrall", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && room(ctx) && !ctx.source().overlayUnits().isEmpty())
                        .cost(Cost.choose("ygocraft.select.detach", ctx -> ctx.source().overlayUnits(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                        .target(Targeting.exactly(1, theirs))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !room(ctx)) return;
                            int uid = t.uid;
                            if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            int life = ctx.state().card(uid).incarnation(), me = ctx.controller();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK,
                                    (c2, m) -> m.controller() == me && (m.uid != uid || m.incarnation() != life));
                        }),
                on("grave_revival", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> {
                            return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.timing() == null
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.source().owner == ctx.controller()
                                && ctx.destroyedOnFieldTurn(ctx.source()) == ctx.state().turnNumber() - 1
                                && ctx.destroyedBy(ctx.source()) != ctx.controller()
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller(); })
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Vampire Takeover
        java.util.function.Function<EffectContext, List<CardInstance>> kingdoms = ctx -> ctx.state().player(ctx.controller()).deck()
                .stream().filter(c -> Filters.hasName(c, "Vampire Kingdom")).toList();
        card(r, 22900598L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> {
                    var up = ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).toList();
                    return ctx.state().player(ctx.controller()).fieldZone() == null && !up.isEmpty()
                            && up.stream().allMatch(c -> ctx.race(c) == MonsterRace.ZOMBIE) && !kingdoms.apply(ctx).isEmpty();
                })
                .resolve(ctx -> {
                    List<CardInstance> found = kingdoms.apply(ctx);
                    if (found.isEmpty() || !ctx.activateFieldSpell(found.getFirst())) return;
                    ctx.shuffleDeck(ctx.controller());
                    ctx.andThen(next -> {                                   // « then » : question après l'activation
                        List<CardInstance> back = graveTargets(next, ShspScriptsC::darkVampire);
                        if (back.isEmpty() || !room(next)) return;
                        next.select("ygocraft.select.special_summon", back, 0, 1)
                                .forEach(c -> next.specialSummon(c, next.controller(), BattlePosition.FACE_UP_DEFENSE));
                    });
                }));

        // Vampire Duke — matériels Xyz : MaterialRules (texte)
        card(r, 58947797L,
                revive("court", (ctx, c) -> darkVampire(c), true, false).when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL)),
                bite(on("drain", EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn()
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SPECIAL))));
    }

    private static CardInstance darkFoe(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        CardInstance foe = ctx.source() == a ? t : ctx.source() == t ? a : null;
        return foe != null && monsterUp(ctx.source()) && monsterUp(foe) && ctx.attribute(foe) == Attribute.DARK ? foe : null;
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Archfiend Giant
        CardFilter impHand = (ctx, c) -> c.data.isMonster() && archfiend(c) && ctx.canBeSpecialSummoned(c);
        card(r, 84341431L,
                on("toll", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_PAY_500_INSTEAD_OF_EFFECT,
                        (ctx, c) -> c == ctx.source() && ctx.state().player(ctx.controller()).lifePoints() > 500
                                && !ctx.usedWhileFaceUp("toll")),
                on("heir", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> room(ctx) && ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> impHand.test(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> found = ctx.state().player(ctx.controller()).hand().stream()
                                    .filter(c -> impHand.test(ctx, c)).toList();
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Archfiend Commander
        card(r, 68371799L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> !ctx.usedOncePerDuel("procedure:" + ctx.source().data.id() + ":" + ctx.state().turnNumber())
                        && onField(ctx.state().player(ctx.controller())).anyMatch(c -> c.isFaceUp() && archfiend(c))),
                own(RestrictionKind.PROCEDURE_ONCE_PER_TURN),
                on("oath", EffectType.CONTINUOUS).onEvent(new EventListener() {
                    @Override public void on(EffectContext ctx, DuelEvent e) {
                        if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid
                                || !ctx.summonedByOwnProcedure(ctx.source())) return;
                        ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                    }
                    @Override public boolean evenIfNegated() { return true; }
                }),
                on("purge", EffectType.TRIGGER).destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.summonedByOwnProcedure(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY
                                && c.isFaceUp() && c.controller() == ctx.controller() && archfiend(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                revive("court", (ctx, c) -> archfiend(c) && c.data.monster().hasLevel() && ctx.level(c) == 6, true, false)
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.TRIBUTE)));

        // Blue Duston — matériels : MaterialRules (texte)
        card(r, 40217358L,
                own(RestrictionKind.CANNOT_BE_TRIBUTED),
                own(RestrictionKind.UNIQUE_FACE_UP),
                on("dust", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .resolve(ctx -> {
                            int p = ctx.controllerWhenItLeftTheField(ctx.source());
                            List<CardInstance> hand = ctx.state().player(p).hand();
                            if (hand.isEmpty()) return;
                            CardInstance c = hand.get(ctx.randomIndex(hand.size()));
                            ctx.banishFaceDown(c);
                            if (c.zone() == ZoneType.BANISHED) ctx.returnToHandAtStandby(c, 1 - ctx.state().turnPlayer(), 1);
                        }));

        // Swords at Dawn
        CardFilter dawn = (ctx, c) -> {
            var all = ctx.state().player(ctx.controller()).graveyard();
            if (c.zone() == ZoneType.GRAVEYARD) return c.owner == ctx.controller() && equip(c)
                    && java.util.stream.IntStream.range(0, 2).anyMatch(p -> ctx.state().player(p).monsters().stream()
                    .anyMatch(m -> m.isFaceUp() && ctx.canEquipTo(c, m)));
            return monsterUp(c) && all.stream().anyMatch(q -> equip(q) && ctx.canEquipTo(q, c));
        };
        card(r, 25067275L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> (int) java.util.stream.IntStream.range(0, 5).filter(ctx.state().player(ctx.controller())::spellTrapZoneUsable).count()
                        >= (ctx.source().zone() == ZoneType.HAND ? 2 : 1))
                .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, CardFilter.ANY)))
                .target(new Targeting(2, 2, dawn, (ctx, chosen) -> {
                    if (chosen.size() < 2) return true;
                    CardInstance eq = chosen.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).findFirst().orElse(null);
                    CardInstance m = chosen.stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE).findFirst().orElse(null);
                    return eq != null && m != null && ctx.canEquipTo(eq, m);
                }))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    CardInstance eq = a.zone() == ZoneType.GRAVEYARD ? a : b, m = eq == a ? b : a;
                    if (!ctx.isStillValidTarget(eq) || !ctx.isStillValidTarget(m) || !ctx.equipWithoutActivating(eq, m)) return;
                    int uid = eq.uid, life = ctx.state().card(uid).incarnation();
                    ctx.atEndPhaseOfTurn(ctx.state().turnNumber(), later -> {
                        CardInstance c = later.state().card(uid);
                        if (c != null && c.incarnation() == life && c.zone().isOnField()) later.destroy(c);
                    });
                }));

        // Chow Chow Chan — seulement dans la fenêtre de déclaration d'attaque d'un de vos monstres contre un monstre adverse
        card(r, 99902789L, on("bark", EffectType.QUICK).fromHand()
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                    return ctx.source().zone() == ZoneType.HAND && link != null && link.controller() == ctx.opponent()
                            && link.effect().type() == EffectType.CARD_ACTIVATION && link.source().data.isTrap()
                            && link.source().data.trapType() == TrapType.NORMAL
                            && ctx.state().battleStep() == BattleStep.BATTLE && a != null && a.controller() == ctx.controller()
                            && t != null && t.controller() == ctx.opponent();
                })
                .cost(Cost.of(ctx -> true, ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));

        // Celestial Wolf Lord, Blue Sirius
        card(r, 32995007L, on("howl", EffectType.TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStats(t, -2400, 0);
                }));

        // Chain Ignition
        card(r, 85893201L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("spark", EffectType.TRIGGER).optional().oncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || d.byBattle() || ctx.state().damageTiming() != null
                                    || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.source().isFaceUp()) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            // un Jeton n'est plus nulle part ; sinon il doit avoir quitté une Zone Monstre (Cimetière ou banni)
                            return c != null && c.data.isMonster() && (c.isToken() || ctx.destroyedOnFieldThisTurn(c)
                                    || ctx.triggerEvents().stream().anyMatch(x -> x instanceof DuelEvent.CardMoved m && m.uid() == c.uid
                                    && m.from() == ZoneType.MONSTER_ZONE))
                                    && ctx.controllerWhenItLeftTheField(c) == ctx.opponent() && ctx.destroyedBy(c) == ctx.opponent();
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY))
                        .resolve(ctx -> {
                            if (ctx.source().isFaceUp() && ctx.source().zone().isOnField() && ctx.isStillValidTarget(ctx.target(0)))
                                ctx.destroy(ctx.target(0));
                        }));

        // Burst Rebirth
        card(r, 50243722L, on("activate", EffectType.CARD_ACTIVATION).specialSummons().cost(Cost.payLp(2000))
                .condition(ShspScriptsC::room)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                }));
    }

    private static java.util.stream.Stream<CardInstance> onField(com.ygocraft.engine.state.PlayerState p) {
        return java.util.stream.Stream.concat(java.util.stream.Stream.concat(p.monsters().stream(), p.spellTraps().stream()),
                java.util.stream.Stream.ofNullable(p.fieldZone()));
    }

    private static boolean equip(CardInstance c) {
        return c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.EQUIP;
    }
}
