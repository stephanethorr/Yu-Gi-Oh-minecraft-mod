package com.ygocraft.cards.duea;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellSpeed;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Duelist Alliance, lot D. */
final class DueaScriptsD {
    private DueaScriptsD() {}

    static void register(CardScriptRegistry r) {
        tellarknights(r);
        spellsAndTraps(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter affected) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, affected);
    }

    private static boolean tellar(CardInstance c) { return Filters.isArchetype(c, "tellarknight"); }

    private static boolean tellarMonster(CardInstance c) { return c.data.isMonster() && tellar(c); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static List<CardInstance> mine(EffectContext ctx, List<CardInstance> from) {
        return from.stream().filter(c -> tellarMonster(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** « If this card is Summoned: You can … » une fois par tour (pas en Damage Step). */
    private static EffectDefinition.Builder summoned(String key) {
        return on(key, EffectType.TRIGGER).optional().hardOncePerTurn()
                .when((ctx, e) -> ctx.state().damageTiming() == null && e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid);
    }

    private static void summonOne(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty() || !room(ctx)) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    // ------------------------------------------------------------------ Satellarknights et Stellarknights

    private static void tellarknights(CardScriptRegistry r) {
        // Deneb
        card(r, 75878039L, summoned("search")
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(c -> denebTarget(c)))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(DueaScriptsD::denebTarget).toList();
                    if (!found.isEmpty()) ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                }));

        // Altair
        card(r, 2273734L, summoned("revive").specialSummons()
                .condition(DueaScriptsD::room)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && tellarMonster(c)
                        && !Filters.hasName(c, "Satellarknight Altair") && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    if (room(ctx)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                    int me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (x, c) -> c.controller() == me && !tellar(c));
                }));

        // Vega
        card(r, 38667773L, summoned("call").specialSummons()
                .condition(ctx -> room(ctx) && !vegaTargets(ctx).isEmpty())
                .resolve(ctx -> summonOne(ctx, vegaTargets(ctx))));

        // Alsahm
        card(r, 65056481L, summoned("burn").inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)));

        // Unukalhai
        card(r, 1050186L, summoned("mill")
                .condition(ctx -> !unukalhaiTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = unukalhaiTargets(ctx);
                    if (!found.isEmpty()) ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                }));

        // Delteros — 3 monstres de Niveau 4 (MaterialRules)
        card(r, 56638325L,
                rule("seal", RestrictionKind.OPPONENT_CANNOT_ACTIVATE_ON_OWN_SUMMON,
                        (ctx, c) -> c == ctx.source() && ctx.overlayCount(c) > 0),
                on("break", EffectType.IGNITION).oncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                on("heir", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> room(ctx) && !heirs(ctx).isEmpty())
                        .resolve(ctx -> summonOne(ctx, heirs(ctx))));
    }

    private static boolean denebTarget(CardInstance c) { return tellarMonster(c) && !Filters.hasName(c, "Satellarknight Deneb"); }

    private static List<CardInstance> vegaTargets(EffectContext ctx) {
        return mine(ctx, ctx.state().player(ctx.controller()).hand()).stream().filter(c -> !Filters.hasName(c, "Satellarknight Vega")).toList();
    }

    private static List<CardInstance> unukalhaiTargets(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> tellar(c) && !Filters.hasName(c, "Satellarknight Unukalhai")).toList();
    }

    private static List<CardInstance> heirs(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(mine(ctx, ctx.state().player(ctx.controller()).hand()));
        out.addAll(mine(ctx, ctx.state().player(ctx.controller()).deck()));
        return out;
    }

    // ------------------------------------------------------------------ Magies et Pièges

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Stellarknight Alpha
        card(r, 81810441L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && tellar(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.equip(ctx.source(), t, 500, 500);
                        }),
                rule("equip_only", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return (m == null || tellar(m) && m.controller() == ctx.controller())
                            && ctx.state().player(ctx.controller()).monsters().stream().noneMatch(o -> o.isFaceUp() && !tellar(o));
                }),
                rule("aegis", RestrictionKind.UNAFFECTED_BY_OPPONENT_CARDS, (ctx, c) -> ctx.equippedMonster(ctx.source()) == c));

        // Satellarknight Skybridge
        card(r, 18205590L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(DueaScriptsD::room)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && tellar(c)
                        && !c.isToken() && !bridge(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t) || !room(ctx)) return;
                    List<CardInstance> found = bridge(ctx, t);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                    int uid = c.uid, body = c.incarnation();
                    // « tant que ce monstre est face recto » : perdu pour de bon s'il part ou est retourné face verso
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (x, m) -> {
                        CardInstance s = x.state().card(uid);
                        return !tellar(m) && s != null && s.incarnation() == body && monsterUp(s)
                                && x.cardCounter(s, EffectContext.WAS_FACE_DOWN_COUNTER) == 0;
                    }, Integer.MAX_VALUE);
                }));

        // Stellarnova Wave
        card(r, 5026221L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("wave", EffectType.QUICK).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().isFaceUp() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE
                                && (ctx.state().turnPlayer() == ctx.controller() ? ctx.state().phase().isMain() : ctx.state().phase() == Phase.BATTLE)
                                && room(ctx) && !mine(ctx, ctx.state().player(ctx.controller()).hand()).isEmpty())
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp())
                                summonOne(ctx, mine(ctx, ctx.state().player(ctx.controller()).hand()));
                        }));

        // Stellarnova Alpha
        card(r, 41510920L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().drawsCards()
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> {
                    ChainLink link = ctx.respondingTo();
                    return link != null && (link.source().data.isMonster() || link.effect().type() == EffectType.CARD_ACTIVATION)
                            && !ctx.state().player(ctx.controller()).deck().isEmpty();
                })
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && tellar(c)).toList(), 1,
                        (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> {
                    ChainLink link = ctx.respondingTo();
                    if (link == null) return;
                    CardInstance src = link.source();
                    if (ctx.negateActivationOnly(link) && ctx.destroyAnywhere(src)) ctx.draw(ctx.controller(), 1);
                }));

        // Hexatellarknight : +200 par Matériel = somme de bits (200, 400, 800… jusqu'à 127 Matériels)
        List<EffectDefinition> hexa = new ArrayList<>();
        hexa.add(on("activate", EffectType.CARD_ACTIVATION).build());
        for (int bit = 0; bit < 7; bit++) {
            int b = 1 << bit;
            hexa.add(on("aura" + bit, EffectType.CONTINUOUS).aura(new StatAura((ctx, c) -> tellarXyz(c) && (ctx.overlayCount(c) & b) != 0,
                    200 * b, 200 * b)).build());
        }
        hexa.add(on("shield", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() >= 0 && ctx.state().card(a.targetUid()) != null
                        && tellarXyz(ctx.state().card(a.targetUid())) && ctx.state().card(a.targetUid()).controller() == ctx.controller())
                .condition(ctx -> ctx.source().isFaceUp() && ctx.source().zone() == ZoneType.FIELD_ZONE)
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(DueaScriptsD::tellar).toList(), 1,
                        (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> {
                    if (ctx.source().isFaceUp() && ctx.source().zone() == ZoneType.FIELD_ZONE) ctx.negateAttack();
                }).build());
        r.register(new SimpleScript(70422863L, hexa));

        // Time-Space Trap Hole
        card(r, 2055403L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !holeVictims(ctx).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> holeVictims(ctx).forEach(m -> ctx.setCardCounter(m, "timehole_" + ctx.source().uid, 1))))
                .resolve(ctx -> {
                    List<CardInstance> gone = ctx.state().player(ctx.opponent()).monsters().stream()
                            .filter(m -> ctx.cardCounter(m, "timehole_" + ctx.source().uid) == 1).toList();
                    if (gone.isEmpty()) gone = ctx.state().player(ctx.controller()).monsters().stream()
                            .filter(m -> ctx.cardCounter(m, "timehole_" + ctx.source().uid) == 1).toList();
                    int back = 0;
                    for (CardInstance m : List.copyOf(gone)) {
                        if (ctx.shuffleIntoDeckOf(m, m.owner) != null) back++;
                    }
                    if (back > 0) {
                        int me = ctx.controller();
                        ctx.setLifePoints(me, Math.max(0, ctx.state().player(me).lifePoints() - 1000 * back));
                    }
                }));

        // Supply Squad
        card(r, 17626381L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("resupply", EffectType.TRIGGER).oncePerTurn().drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || !ctx.source().isFaceUp()
                                    || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            if (c == null) return false;
                            return ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE
                                    && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                        })
                        .resolve(ctx -> {
                            if (ctx.source().isFaceUp() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) ctx.draw(ctx.controller(), 1);
                        }));
    }

    private static boolean tellarXyz(CardInstance c) { return monsterUp(c) && c.data.monster().isXyz() && tellar(c); }

    private static List<CardInstance> bridge(EffectContext ctx, CardInstance target) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> tellarMonster(c) && !Filters.hasName(c, Filters.nameOf(target)) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Monstres de l'adversaire Invoqués Spécialement (à l'instant) depuis la main ou l'Extra Deck, encore sur le Terrain. */
    private static List<CardInstance> holeVictims(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.recentEvents()) {
            if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.opponent() || !s.type().isSpecial()) continue;
            CardInstance c = ctx.state().card(s.uid());
            if (c == null || c.zone() != ZoneType.MONSTER_ZONE || out.contains(c)) continue;
            ZoneType from = ctx.arrivedFrom(c);
            if (from == ZoneType.HAND || from == ZoneType.EXTRA_DECK) out.add(c);
        }
        return out;
    }

    // ------------------------------------------------------------------ autres monstres

    private static void others(CardScriptRegistry r) {
        // Castel — 2 monstres de Niveau 4 (MaterialRules) ; un seul des deux effets par tour
        card(r, 82633039L,
                on("castel#flip", EffectType.IGNITION).hardOncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && !c.isToken() && !c.data.monster().isLink()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                        }),
                on("castel#tuck", EffectType.IGNITION).hardOncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.detach(2))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone().isOnField() && c.zone() != ZoneType.OVERLAY
                                && c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                        }));

        // Nefarious Archfiend Eater of Nefariousness
        card(r, 60666820L,
                rule("only_one", RestrictionKind.UNIQUE_FACE_UP, Filters.self()),
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.SPELLCASTER)),
                on("grave_devour", EffectType.TRIGGER).optional().oncePerTurn().specialSummons().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.opponent()
                                && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.destroy(t)) return;
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }));

        // Fishborg Doctor
        card(r, 10560119L,
                rule("alone", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> ctx.state().player(ctx.controller()).monsters().stream()
                        .allMatch(DueaScriptsD::fishborg)),
                on("grave_doctor", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && onlyFishborgs(ctx) && room(ctx)
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.GRAVEYARD || !onlyFishborgs(ctx) || !room(ctx) || !ctx.canBeSpecialSummoned(self)) return;
                            if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.banishWhenItLeaves(self);
                        }));

        // Djinn Demolisher of Rituals : règles moteur
        card(r, 33145233L,
                rule("ritual_grave", RestrictionKind.RITUAL_TRIBUTE_FROM_GRAVEYARD, Filters.self()),
                rule("ritual_shield", RestrictionKind.RITUAL_SHIELD_FROM_OTHER_PLAYER, Filters.self()));

        // Master Craftsman Gamil
        card(r, 25727454L, on("sharpen", EffectType.QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && damageStepBeforeCalculation(ctx) && fighter(ctx) != null)
                .cost(Cost.sending(Cost.of(ctx -> true, ctx -> {
                    ctx.setCostValue(fighter(ctx).uid);
                    ctx.sendToGraveyard(ctx.source());
                })))
                .resolve(ctx -> {
                    CardInstance m = ctx.state().card(ctx.costValue());
                    if (m != null && monsterUp(m) && m == fighter(ctx)) ctx.modifyStatsUntil(m, 300, 0, EffectContext.Until.END_OF_TURN);
                }));
    }

    private static boolean damageStepBeforeCalculation(EffectContext ctx) {
        var t = ctx.state().damageTiming();
        return t == com.ygocraft.engine.phase.DamageStepTiming.START || t == com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION;
    }

    private static boolean fishborg(CardInstance c) { return c.isFaceUp() && Filters.isArchetype(c, "Fishborg"); }

    private static boolean onlyFishborgs(EffectContext ctx) {
        var mine = ctx.state().player(ctx.controller()).monsters();
        return !mine.isEmpty() && mine.stream().allMatch(DueaScriptsD::fishborg);
    }

    /** Mon monstre face recto engagé dans le combat en cours (attaque directe comprise, comme EDOPro). */
    private static CardInstance fighter(EffectContext ctx) {
        for (CardInstance c : new CardInstance[]{ctx.attacker(), ctx.attackTarget()})
            if (c != null && monsterUp(c) && c.controller() == ctx.controller()) return c;
        return null;
    }
}
