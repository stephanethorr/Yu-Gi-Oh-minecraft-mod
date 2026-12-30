package com.ygocraft.cards.cblz;

import com.ygocraft.cards.rds.RdsScriptsE;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

/** Cosmo Blazer, lot D : Brotherhood of the Fire Fist, Fire Formation, Hazy. */
final class CblzScriptsD {
    private CblzScriptsD() {}

    static void register(CardScriptRegistry r) {
        fireFist(r);
        formations(r);
        hazy(r);
    }

    // ------------------------------------------------------------------ aides

    private static boolean formation(CardInstance c) { return Filters.isArchetype(c, "Fire Formation"); }

    private static boolean fist(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Fire Fist"); }

    private static boolean hazyFlame(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Hazy Flame"); }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean beast(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.race(c) == MonsterRace.BEAST_WARRIOR;
    }

    private static boolean myBeast(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && c.controller() == ctx.controller() && beast(ctx, c);
    }

    /** « Fire Formation » Magies/Pièges face recto que vous contrôlez. */
    private static List<CardInstance> myFormations(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).spellTraps().stream().filter(c -> c.isFaceUp() && formation(c)).toList();
    }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> p) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(p).toList();
    }

    private static boolean freeBack(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0; }

    private static boolean freeZones(EffectContext ctx, int n) {
        return n == 1 ? ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 : ctx.state().player(ctx.controller()).monsters().size() + n <= 5;
    }

    private static List<CardInstance> formationSpells(EffectContext ctx) { return deck(ctx, c -> formation(c) && c.data.isSpell()); }

    private static List<CardInstance> formationTraps(EffectContext ctx) { return deck(ctx, c -> formation(c) && c.data.isTrap()); }

    /** « Set 1 … directly from your Deck » : déjà vérifié par la condition, revérifié à la résolution. */
    private static void setFromDeck(EffectContext ctx, java.util.function.Function<EffectContext, List<CardInstance>> from) {
        List<CardInstance> found = from.apply(ctx);
        if (found.isEmpty() || !freeBack(ctx)) return;
        ctx.setFromHand(ctx.select("ygocraft.select.set_st_from_deck", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static EffectDefinition.Builder setter(String key, java.util.function.Function<EffectContext, List<CardInstance>> from) {
        return on(key, EffectType.TRIGGER).optional().condition(ctx -> freeBack(ctx) && !from.apply(ctx).isEmpty())
                .resolve(ctx -> setFromDeck(ctx, from));
    }

    /** Coût « envoyez N « Fire Formation » face recto que vous contrôlez au Cimetière ». */
    private static Cost sendFormations(int n) {
        return Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", CblzScriptsD::myFormations, n,
                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder untargetable() {
        return rule("untargetable", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, Filters.self());
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && List.of(types).contains(s.type());
    }

    private static boolean valid(EffectContext ctx) { return ctx.isStillValidTarget(ctx.target(0)); }

    // ------------------------------------------------------------------ Brotherhood of the Fire Fist

    private static void fireFist(CardScriptRegistry r) {
        // Hawk
        card(r, 17475251L,
                setter("nest", CblzScriptsD::formationSpells).allowedInDamageStep().when((ctx, e) -> {
                    CardInstance me = ctx.source();
                    return e instanceof DuelEvent.CardDestroyed d && d.uid() == me.uid && ctx.controllerWhenItLeftTheField(me) == me.owner
                            && ctx.destroyedBy(me) != me.owner;
                }),
                on("flock", EffectType.CONTINUOUS).scalingAura((ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && fist(c),
                        ctx -> myFormations(ctx).isEmpty() ? 0 : 500, ctx -> myFormations(ctx).isEmpty() ? 0 : 500));

        // Raven
        card(r, 44860890L,
                setter("roost", CblzScriptsD::formationSpells).allowedInDamageStep()
                        .when((ctx, e) -> leftFieldToGrave(ctx, e)),
                rule("guard", RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT,
                        (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE && c.isFaceUp()
                                && c.controller() == ctx.controller() && formation(c)));

        // Gorilla
        card(r, 70355994L,
                setter("rampage", CblzScriptsD::formationSpells).oncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && monsterUp(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                                && c.zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(c) == ctx.opponent())),
                on("smash", EffectType.IGNITION).oncePerTurn().destroysTargets()
                        .destroysSpellTraps(ctx -> true)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> myFormations(ctx).stream()
                                .filter(f -> spellTraps(ctx).stream().anyMatch(o -> o != f)).toList(), 1,
                                (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst()))))
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .resolve(ctx -> { if (valid(ctx)) ctx.destroy(ctx.target(0)); }));

        // Bear
        card(r, 6353603L,
                setter("maul", CblzScriptsD::formationSpells).oncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.sourceUid() == ctx.source().uid
                                && d.player() == ctx.opponent()),
                on("crush", EffectType.IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> ctx.state().monstersOnField().isEmpty()
                                ? List.of() : myFormations(ctx), 1, (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst()))))
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> { if (valid(ctx)) ctx.destroy(ctx.target(0)); }));

        // Dragon
        card(r, 43748308L,
                setter("herald", CblzScriptsD::formationTraps).oncePerTurn().when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.ChainLinkAdded a) || a.player() != ctx.controller() || ctx.state().damageTiming() != null
                            || !monsterUp(ctx.source()) || !(ctx.isSpellCardActivation(a) || ctx.isTrapCardActivation(a))) return false;
                    CardInstance used = ctx.state().card(a.uid());
                    return used != null && formation(used);
                }),
                on("summon_fist", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> freeZones(ctx, 1))
                        .cost(sendFormations(2))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && fist(c)
                                && !Filters.hasName(c, "Brotherhood of the Fire Fist - Dragon") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (valid(ctx) && freeZones(ctx, 1) && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Snake
        card(r, 75132317L,
                setter("shed", CblzScriptsD::formationTraps).oncePerTurn().when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardMoved m) || m.to() != ZoneType.GRAVEYARD || ctx.state().damageTiming() != null
                            || !monsterUp(ctx.source())) return false;
                    CardInstance c = ctx.state().card(m.uid());
                    return c != null && c.owner == ctx.controller() && (c.data.isSpell() || c.data.isTrap()) && formation(c);
                }),
                on("coil", EffectType.IGNITION).oncePerTurn().drawsCards()
                        .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().allMatch(c -> c == ctx.source())
                                && !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .cost(sendFormations(2))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Swallow
        CardFilter offering = (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE && c.isFaceUp()
                && c.controller() == ctx.controller() && formation(c);
        card(r, 2521011L,
                on("procedure", EffectType.CONTINUOUS).alsoSendingProcedure(offering, offering, offering),
                setter("swoop", CblzScriptsD::formationTraps).hardOncePerTurn().canMissTiming()
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE, SummonType.SPECIAL)),
                rule("flight", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, CblzScriptsD::myBeast));

        // Tiger King
        CardFilter effectBeastless = (ctx, c) -> monsterUp(c) && ctx.isEffectMonster(c) && ctx.race(c) != MonsterRace.BEAST_WARRIOR;
        card(r, 96381979L,
                setter("command", ctx -> deck(ctx, c -> formation(c) && (c.data.isSpell() || c.data.isTrap()))).canMissTiming()
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.XYZ)),
                on("roar", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.state().monstersOnField().stream().anyMatch(c -> effectBeastless.test(ctx, c)))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            var these = ctx.state().monstersOnField().stream().filter(c -> effectBeastless.test(ctx, c))
                                    .map(c -> c.uid + ":" + c.incarnation()).toList();
                            int last = ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 1 : 0);
                            ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                                    (x, c) -> these.contains(c.uid + ":" + c.incarnation()), last);
                        }),
                on("cubs", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> leftFieldToGrave(ctx, e))
                        .condition(ctx -> freeZones(ctx, 2) && !twins(ctx).isEmpty())
                        .cost(sendFormations(3))
                        .resolve(ctx -> {
                            List<CardInstance> pool = twins(ctx);
                            if (!freeZones(ctx, 2) || pool.isEmpty()) return;
                            CardInstance a = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
                            CardInstance b = ctx.select("ygocraft.select.special_summon", pool.stream()
                                    .filter(c -> c != a && c.data.monster().atk() == a.data.monster().atk()).toList(), 1, 1).getFirst();
                            ctx.specialSummon(a, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                            ctx.specialSummon(b, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Horse Prince
        card(r, 74168099L,
                on("charge", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                        .condition(ctx -> freeZones(ctx, 1) && !foals(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!freeZones(ctx, 1) || foals(ctx).isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", foals(ctx), 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("bridle", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (summonedSelf(ctx, e, SummonType.SYNCHRO))
                        ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                (x, c) -> c.data.isMonster() && !x.levelAtMost(c, 4) && !c.data.monster().isXyz()
                                        && !c.data.monster().isLink());
                }));

        // Spirit : « except for a Beast-Warrior Synchro Monster » = MaterialRules (d'après le texte)
        card(r, 1662004L,
                on("kindle", EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                        .condition(ctx -> freeZones(ctx, 1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.level(c) == 3 && ctx.hasAttribute(c, Attribute.FIRE)
                                && c.data.monster().def() <= 200 && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!valid(ctx) || !freeZones(ctx, 1) || !ctx.hasAttribute(t, Attribute.FIRE)) return;
                            if (!ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                            int me = ctx.controller();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (x, c) -> c.controller() == me && !beast(x, c));
                        }));

        // Lion Emperor
        card(r, 37057743L,
                on("recall", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE)))
                        .resolve(ctx -> {
                            if (!valid(ctx)) return;
                            String name = Filters.nameOf(ctx.target(0));
                            ctx.returnToHand(ctx.target(0));
                            CardFilter same = (x, c) -> c.data.isMonster() && Filters.hasName(c, name);
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, same);
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_MATCHING, same);
                        }));
    }

    private static boolean leftFieldToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    private static List<CardInstance> spellTraps(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> Filters.spellTrapOnField().test(ctx, c)).toList();
    }

    /** Bêtes-Guerriers de Niveau 4 ou moins du Deck qui ont un jumeau de même ATK. */
    private static List<CardInstance> twins(EffectContext ctx) {
        List<CardInstance> pool = deck(ctx, c -> beast(ctx, c) && ctx.levelAtMost(c, 4)
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE));
        return pool.stream().filter(a -> pool.stream().anyMatch(b -> b != a && b.data.monster().atk() == a.data.monster().atk())).toList();
    }

    private static List<CardInstance> foals(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && ctx.level(c) == 3 && ctx.hasAttribute(c, Attribute.FIRE) && ctx.canBeSpecialSummoned(c));
    }

    // ------------------------------------------------------------------ Fire Formation

    private static void formations(CardScriptRegistry r) {
        // Tensu
        card(r, 10719350L,
                on("activate", EffectType.CARD_ACTIVATION),
                rule("extra", RestrictionKind.EXTRA_NORMAL_SUMMON, CblzScriptsD::beast),
                on("rally", EffectType.CONTINUOUS).aura(new EffectParts.StatAura(CblzScriptsD::myBeast, 100, 0)));

        // Tenki
        card(r, 57103969L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    List<CardInstance> found = deck(ctx, c -> beast(ctx, c) && ctx.levelAtMost(c, 4));
                    if (found.isEmpty()) return;
                    var picked = ctx.select("ygocraft.select.search_deck", found, 0, 1);
                    if (picked.isEmpty()) return;
                    ctx.returnToHand(picked.getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }),
                on("rally", EffectType.CONTINUOUS).aura(new EffectParts.StatAura(CblzScriptsD::myBeast, 100, 0)));

        // Tensen
        card(r, 44920699L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                        .condition(EffectContext::damageNotYetCalculated)
                        .target(Targeting.exactly(1, CblzScriptsD::myBeast))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (valid(ctx) && monsterUp(t)) ctx.modifyStatsUntil(t, 700, 0, EffectContext.Until.END_OF_TURN);
                        }),
                on("rally", EffectType.CONTINUOUS).aura(new EffectParts.StatAura(CblzScriptsD::myBeast, 300, 0)));

        // Tenken
        card(r, 70329348L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().phase() == Phase.MAIN1)
                        .target(Targeting.exactly(1, CblzScriptsD::myBeast))
                        .resolve(ctx -> {
                            if (up(ctx.source()) && valid(ctx) && monsterUp(ctx.target(0))) ctx.negateAndShieldThisPhase(ctx.target(0));
                        }),
                on("rally", EffectType.CONTINUOUS).aura(new EffectParts.StatAura(CblzScriptsD::myBeast, 300, 0)));

        // Seito
        card(r, 6713443L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> freeZones(ctx, 1) && !revivable(ctx).isEmpty() && ctx.canBanishFromGraveyard())
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.state().player(ctx.controller()).graveyard().stream()
                                .filter(c -> formation(c) && (c.data.isSpell() || c.data.isTrap())).toList(), 7,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            int room = 5 - ctx.state().player(ctx.controller()).monsters().size();
                            List<CardInstance> dead = revivable(ctx);
                            int n = Math.min(room, dead.size());
                            if (n <= 0) return;
                            List<CardInstance> chosen = dead.size() == n ? dead : ctx.select("ygocraft.select.special_summon", dead, n, n);
                            List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
                            int done = 0;
                            for (int i = 0; i < chosen.size(); i++)
                                if (ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i))) done++;
                            int max = done;
                            if (max > 0) ctx.andThen(next -> {
                                int zones = (int) java.util.stream.IntStream.range(0, 5)
                                        .filter(i -> next.state().player(next.controller()).spellTrapZone(i) == null).count();
                                List<CardInstance> sets = deck(next, c -> formation(c) && (c.data.isSpell() || c.data.isTrap())
                                        && !Filters.hasName(c, "Ultimate Fire Formation - Seito"));
                                int k = Math.min(max, zones);
                                if (k <= 0 || sets.isEmpty()) return;
                                var picked = next.select("ygocraft.select.set_st_from_deck", sets, 0, Math.min(k, sets.size()));
                                if (picked.isEmpty()) return;
                                picked.forEach(next::setFromHand);
                                next.shuffleDeck(next.controller());
                            });
                        }));
    }

    private static List<CardInstance> revivable(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> fist(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ Hazy

    private static List<CardInstance> hazyDeck(EffectContext ctx) {
        return deck(ctx, c -> hazyFlame(c) && ctx.canBeSpecialSummoned(c));
    }

    private static boolean fireMonster(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE); }

    private static EffectDefinition.Builder lessTribute() {
        return rule("less_tribute", RestrictionKind.ONE_FEWER_TRIBUTE_SUMMON,
                (ctx, c) -> c.controller() == ctx.controller() && hazyFlame(c));
    }

    private static void hazy(CardScriptRegistry r) {
        // Cerbereus
        r.register(new SimpleScript(38525760L, List.of(
                rule("free", RestrictionKind.MAY_SUMMON_WITHOUT_TRIBUTES, (ctx, c) -> false).build(),
                rule("no_set", RestrictionKind.FEWER_TRIBUTES_NOT_FOR_SET, (ctx, c) -> false).build(),
                untargetable().build(),
                on("howl", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !deck(ctx, c -> Filters.isArchetype(c, "Hazy")).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, c -> Filters.isArchetype(c, "Hazy"));
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                RdsScriptsE.originalStatsSetBySummon("weakened",
                        ctx -> ctx.cardCounter(ctx.source(), DuelEngine.NO_TRIBUTE_KEY) > 0, ctx -> 1000, null))));

        // Griffin
        card(r, 74010769L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty()
                        && Stream.concat(ctx.state().player(ctx.controller()).monsters().stream(),
                                        ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster()))
                        .allMatch(c -> (c.zone() != ZoneType.MONSTER_ZONE || c.isFaceUp()) && ctx.hasAttribute(c, Attribute.FIRE))),
                untargetable());

        // Sphynx
        card(r, 1409474L, untargetable(),
                on("riddle", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .cost(Cost.declaring("ygocraft.select.declare_type_card",
                                ctx -> List.of("ygocraft.option.card_monster", "ygocraft.option.card_spell", "ygocraft.option.card_trap")))
                        .resolve(ctx -> {
                            var deck = ctx.state().player(ctx.controller()).deck();
                            if (deck.isEmpty()) return;
                            CardInstance top = deck.getFirst();
                            int kind = ctx.costValue();
                            boolean hit = kind == 0 ? top.data.isMonster() : kind == 1 ? top.data.isSpell() : top.data.isTrap();
                            ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1);
                            if (!hit) return;
                            ctx.andThen(next -> {
                                if (!freeZones(next, 1)) return;
                                var me = next.state().player(next.controller());
                                List<CardInstance> fire = Stream.concat(me.hand().stream(), me.graveyard().stream())
                                        .filter(c -> fireMonster(next, c) && next.canBeSpecialSummoned(c)).toList();
                                if (fire.isEmpty()) return;
                                var picked = next.select("ygocraft.select.special_summon", fire, 0, 1);
                                if (!picked.isEmpty()) next.specialSummon(picked.getFirst(), next.controller(),
                                        next.choosePosition(picked.getFirst()));
                            });
                        }));

        // Peryton
        card(r, 37803172L,
                rule("only_hazy", RestrictionKind.SPECIAL_SUMMONED_ONLY_BY,
                        (ctx, by) -> by.data.isMonster() && Filters.isArchetype(by, "Hazy Flame")),
                untargetable(),
                on("molt", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.tributesAllowed() && ctx.canBeTributed(ctx.source())
                                && ctx.state().player(ctx.controller()).monsters().size() - 1 + 2 <= 5 && hazyDeck(ctx).size() >= 2)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> fireMonster(ctx, c)).toList(), 1, (ctx, chosen) -> {
                            ctx.sendToGraveyard(chosen.getFirst());
                            ctx.tribute(ctx.source());
                        })))
                        .resolve(ctx -> {
                            List<CardInstance> found = hazyDeck(ctx);
                            if (!freeZones(ctx, 2) || found.size() < 2) return;
                            var two = ctx.select("ygocraft.select.special_summon", found, 2, 2);
                            List<BattlePosition> positions = two.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < two.size(); i++) ctx.specialSummon(two.get(i), ctx.controller(), positions.get(i));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Basiltrice
        card(r, 23776077L,
                on("charge", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> materials(ctx) >= 3 ? 200 * materials(ctx) : 0, ctx -> materials(ctx) >= 3 ? 200 * materials(ctx) : 0),
                rule("veil", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, (ctx, c) -> c == ctx.source() && materials(ctx) >= 4),
                rule("stone", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> c == ctx.source() && materials(ctx) == 5),
                on("gaze", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.canBanish())
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.opponent() && c.zone() == ZoneType.MONSTER_ZONE
                                || c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && c.data.isMonster()
                                && ctx.canBanishFromGraveyard()))
                        .resolve(ctx -> { if (valid(ctx)) ctx.banish(ctx.target(0)); }));

        // Mantikor
        card(r, 96051150L, untargetable(),
                on("armor", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> Stream.concat(
                                        ctx.state().player(ctx.controller()).hand().stream(),
                                        ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp))
                                .filter(c -> c != ctx.source() && fireMonster(ctx, c)).toList(), 1,
                                (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst()))))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (!monsterUp(me)) return;
                            int life = me.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (x, c) -> c == me && c.incarnation() == life);
                        }));

        // Hazy Pillar
        card(r, 83108603L,
                on("activate", EffectType.CARD_ACTIVATION),
                lessTribute(),
                on("feed", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(x -> overlayHost(ctx, x)))
                        .target(Targeting.exactly(1, CblzScriptsD::overlayHost))
                        .resolve(ctx -> {
                            CardInstance x = ctx.target(0);
                            if (!up(ctx.source()) || !valid(ctx) || !monsterUp(x)) return;
                            List<CardInstance> units = units(ctx, x);
                            if (!units.isEmpty()) ctx.attachMaterial(ctx.select("ygocraft.select.material", units, 1, 1).getFirst(), x);
                        }));

        // Hazy Glory
        card(r, 43708041L,
                on("activate", EffectType.CARD_ACTIVATION),
                lessTribute(),
                on("salvage", EffectType.QUICK)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.sending(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && Filters.isArchetype(c, "Hazy") && !Filters.hasName(c, "Hazy Glory")))
                        .resolve(ctx -> { if (valid(ctx)) ctx.returnToHand(ctx.target(0)); }));
    }

    private static int materials(EffectContext ctx) { return ctx.overlayCount(ctx.source()); }

    private static boolean overlayHost(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && c.controller() == ctx.controller() && c.data.monster().isXyz() && !units(ctx, c).isEmpty();
    }

    private static List<CardInstance> units(EffectContext ctx, CardInstance host) {
        var me = ctx.state().player(ctx.controller());
        return Stream.concat(me.hand().stream(), me.monsters().stream().filter(CardInstance::isFaceUp))
                .filter(c -> c != host && !c.isToken() && hazyFlame(c)).toList();
    }
}
