package com.ygocraft.cards.drev;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Duelist Revolution, lot B : Genex, R-Genex, Dragunity, Flamvell et Wild Tornado. */
final class DrevScriptsB {
    private DrevScriptsB() {}

    private static final String SWAP = "geo_swap";

    static void register(CardScriptRegistry r) {
        genex(r);
        rgenex(r);
        dragunity(r);
        others(r);
    }

    // ------------------------------------------------------------------ filtres

    private static boolean genex(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Genex"); }

    private static boolean isController(CardInstance c) { return Filters.hasName(c, "Genex Controller"); }

    private static boolean controller(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && c.controller() == ctx.controller() && isController(c);
    }

    private static boolean dragunity(CardInstance c) { return Filters.isArchetype(c, "Dragunity"); }

    private static boolean iControl(EffectContext ctx, java.util.function.Predicate<CardInstance> p) {
        return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && p.test(c));
    }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static EffectDefinition.Builder selfAtk(java.util.function.ToIntFunction<EffectContext> bonus) {
        return on("atk", CONTINUOUS).scalingAura(Filters.self(), bonus, ctx -> 0);
    }

    /** « When this card is Normal Summoned: you can add 1 … from your Deck to your hand. » */
    private static EffectDefinition.Builder searchOnNormal(CardFilter f) {
        return on("search", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> normalSummonedSelf(ctx, e))
                .condition(ctx -> !deck(ctx, f).isEmpty())
                .resolve(ctx -> search(ctx, f));
    }

    /** Ce monstre face recto vient de détruire au combat un monstre de l'adversaire. */
    private static boolean destroyedFoe(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && monsterUp(ctx.source())
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                .anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent());
    }

    private static boolean summonedAs(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type().isSpecial());
    }

    // ------------------------------------------------------------------ Genex (DT02)

    private static void genex(CardScriptRegistry r) {
        // Genex Furnace
        add(r, 53944920L, rule("swift", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                (ctx, c) -> iControl(ctx, DrevScriptsB::isController)));

        // Genex Gaia
        add(r, 89333528L, rule("shield", RestrictionKind.MAY_DESTROY_INSTEAD, (ctx, c) -> controller(ctx, c)));

        // Genex Spare
        CardFilter otherGenex = (ctx, c) -> c != ctx.source() && monsterUp(c) && c.controller() == ctx.controller() && genex(c);
        add(r, 16828633L, on("rename", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && iControl(ctx, c -> otherGenex.test(ctx, c)))
                .resolve(ctx -> {
                    if (monsterUp(ctx.source())) ctx.renameThisTurn(ctx.source(), "Genex Controller");
                }));

        // Genex Turbine
        add(r, 52222372L, on("aura", CONTINUOUS).aura(new StatAura(
                (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && genex(c), 400, 0)));

        // Genex Doctor
        add(r, 89211486L, on("destroy", IGNITION).destroysTargets().threatensMonsters()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.tribute_cost",
                        ctx -> me(ctx).monsters().stream().filter(c -> controller(ctx, c)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                .resolve(ctx -> {
                    if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                }));

        // Genex Solar
        add(r, 15605085L,
                rule("one_tribute", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> genex(c)),
                on("burn", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.MONSTER_ZONE
                                    || m.to() != ZoneType.GRAVEYARD || !monsterUp(ctx.source())) return false;
                            CardInstance c = ctx.state().card(m.uid());
                            return c != null && c != ctx.source() && genex(c) && !ctx.tributedForSummonOf(c, ctx.source()) && ctx.wasFaceUpWhenItLeftTheField(c)
                                    && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                        })
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)));

        // Thermal Genex
        add(r, 6588580L,
                selfAtk(ctx -> 200 * (int) me(ctx).graveyard().stream()
                        .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE)).count()),
                on("burn", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when(DrevScriptsB::destroyedFoe)
                        .resolve(ctx -> {
                            int n = (int) me(ctx).graveyard().stream().filter(DrevScriptsB::genex).count();
                            if (n > 0) ctx.inflictDamage(ctx.opponent(), 200 * n);
                        }));

        // Geo Genex : échange des ATK/DEF d'origine tant qu'un Genex de Niveau 4 ou moins reste là
        add(r, 33972299L,
                on("stats", CONTINUOUS).originalStats(ctx -> swapped(ctx) ? ctx.source().data.monster().def() : ctx.source().data.monster().atk(),
                        ctx -> swapped(ctx) ? ctx.source().data.monster().atk() : ctx.source().data.monster().def()),
                on("watch", CONTINUOUS).onEvent((ctx, e) -> {
                    if (ctx.cardCounter(ctx.source(), SWAP) > 0 && !lowGenex(ctx)) ctx.setCardCounter(ctx.source(), SWAP, 0);
                }),
                on("swap", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && lowGenex(ctx))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source()) && lowGenex(ctx)) ctx.setCardCounter(ctx.source(), SWAP, ctx.state().turnNumber());
                        }));

        // Genex Blastfan
        CardFilter darkGenex = (ctx, c) -> genex(c) && ctx.hasAttribute(c, Attribute.DARK);
        add(r, 24432029L, on("search", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                .condition(ctx -> !deck(ctx, darkGenex).isEmpty())
                .resolve(ctx -> search(ctx, darkGenex)));

        // Genex Recycled
        add(r, 51827737L, on("copy", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && genex(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(ctx.source())) ctx.renameThisTurn(ctx.source(), t.data.name());
                }));

        // Genex Army
        add(r, 93211836L, on("destroy", TRIGGER).optional().canMissTiming().destroysTargets().threatensMonsters()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE
                        && ctx.tributesOf(ctx.source()).stream().anyMatch(DrevScriptsB::genex))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                }));

        // Windmill Genex
        CardFilter faceDownSt = (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE) && !c.isFaceUp();
        add(r, 43925870L,
                selfAtk(ctx -> 300 * (int) ctx.state().allCards().stream().filter(c -> faceDownSt.test(ctx, c)).count()),
                on("destroy", IGNITION).destroysTargets()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send", ctx -> me(ctx).hand(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.exactly(1, faceDownSt))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.destroy(t);
                        }));
    }

    private static boolean lowGenex(EffectContext ctx) {
        return iControl(ctx, c -> genex(c) && ctx.levelAtMost(c, 4) && ctx.level(c) > 0);
    }

    private static boolean swapped(EffectContext ctx) {
        return ctx.cardCounter(ctx.source(), SWAP) == ctx.state().turnNumber();
    }

    // ------------------------------------------------------------------ R-Genex (DT03)

    private static void rgenex(CardScriptRegistry r) {
        // R-Genex Turbo, Crusher, Magma
        add(r, 6256844L, searchOnNormal((ctx, c) -> genex(c) && c.data.monster().level() == 1));
        add(r, 65149697L, searchOnNormal((ctx, c) -> rGenex(c) && c.data.monster().level() == 4));
        add(r, 1533292L, searchOnNormal((ctx, c) -> rGenex(c) && c.data.monster().level() == 2));

        // R-Genex Overseer
        CardFilter low = (ctx, c) -> genex(c) && c.data.monster().levelAtMost(3);
        add(r, 32744558L, on("summon", TRIGGER).optional().canMissTiming().specialSummons()
                .when(DrevScriptsB::summonedAs)
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !summonable(ctx, me(ctx).hand(), low).isEmpty())
                .resolve(ctx -> summonOne(ctx, summonable(ctx, me(ctx).hand(), low))));

        // Locomotion R-Genex
        add(r, 38354937L, on("take", TRIGGER)
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                .resolve(ctx -> {
                    List<CardInstance> foes = ctx.state().player(ctx.opponent()).monsters().stream()
                            .filter(c -> c.isFaceUp() && ctx.level(c) > 0).toList();
                    int top = foes.stream().mapToInt(ctx::level).max().orElse(0);
                    List<CardInstance> best = foes.stream().filter(c -> ctx.level(c) == top).toList();
                    if (best.isEmpty()) return;
                    CardInstance pick = best.size() == 1 ? best.getFirst()
                            : ctx.select("ygocraft.select.take_highest", best, 1, 1).getFirst();
                    ctx.takeControl(pick, null);
                }));

        // R-Genex Accelerator
        add(r, 73783043L, on("call", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> monsterUp(ctx.source()) && added(ctx, e))
                .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> found = new ArrayList<>();
                    for (DuelEvent e : ctx.triggerEvents())
                        if (added(ctx, e)) found.add(ctx.state().card(((DuelEvent.CardMoved) e).uid()));
                    found.removeIf(c -> c.zone() != ZoneType.HAND || !ctx.canBeSpecialSummoned(c));
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    var position = ctx.choosePosition(c);
                    ctx.reveal(c);
                    ctx.specialSummon(c, ctx.controller(), position);
                }));

        // R-Genex Oracle (« ne peut servir que pour un Synchro Genex » : lu dans son texte par MaterialRules)
        add(r, 10178757L, on("summon", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && byGenex(ctx))
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }));

        // R-Genex Ultimum
        add(r, 46572756L, on("recycle", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source())
                        && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && genex(c)))
                .resolve(ctx -> {
                    for (CardInstance t : new java.util.ArrayList<>(ctx.targets()))
                        if (ctx.isStillValidTarget(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                }));

        // Vindikite R-Genex
        CardFilter anyGenex = (ctx, c) -> genex(c);
        add(r, 73483491L,
                rule("guard", RestrictionKind.CANNOT_BE_ATTACK_TARGET, Filters.self()),
                on("search", TRIGGER).optional().allowedInDamageStep()
                        .when(DrevScriptsB::destroyedFoe)
                        .condition(ctx -> !deck(ctx, anyGenex).isEmpty())
                        .resolve(ctx -> search(ctx, anyGenex)));
    }

    private static boolean rGenex(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "R-Genex"); }

    /** Un monstre « Genex » vient d'être ajouté de votre Deck à votre main (la pioche ne compte pas). */
    private static boolean added(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.DECK || m.to() != ZoneType.HAND) return false;
        CardInstance c = ctx.state().card(m.uid());
        return c != null && c.controller() == ctx.controller() && genex(c);
    }

    private static boolean byGenex(EffectContext ctx) {
        var by = ctx.addedToHandBy(ctx.source());
        return by != null && by.isMonster() && by.name().contains("Genex");
    }

    // ------------------------------------------------------------------ Dragunity (DT03)

    /** « When this card is Normal Summoned: target 1 Level 3 or lower Dragon Dragunity in your GY; equip it to this card. » */
    private static EffectDefinition.Builder equipFromGrave() {
        return on("equip", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> normalSummonedSelf(ctx, e))
                .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && dragunity(c) && ctx.race(c) == MonsterRace.DRAGON && c.data.monster().levelAtMost(3)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(ctx.source())) ctx.equipMonster(t, ctx.source());
                });
    }

    private static void dragunity(CardScriptRegistry r) {
        // Dragunity Dux
        add(r, 28183605L,
                selfAtk(ctx -> 200 * (int) ctx.state().allCards().stream()
                        .filter(c -> c.zone().isOnField() && c.controller() == ctx.controller() && c.isFaceUp() && dragunity(c)).count()),
                equipFromGrave());

        // Dragunity Legionnaire
        add(r, 54578613L, equipFromGrave(),
                on("destroy", IGNITION).destroysTargets().threatensMonsters()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_field", ctx -> me(ctx).spellTraps().stream()
                                        .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && dragunity(c)).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                        }));

        // Dragunity Tribus
        CardFilter lowDragon = (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON && c.data.monster().levelAtMost(3);
        add(r, 81962318L, on("send", TRIGGER).optional().canMissTiming()
                .when(DrevScriptsB::summonedAs)
                .condition(ctx -> !deck(ctx, lowDragon).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = deck(ctx, lowDragon);
                    if (found.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Dragunity Darkspear
        CardFilter beast = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && ctx.race(c) == MonsterRace.WINGED_BEAST && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c);
        add(r, 13361027L, on("revive", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c.isFaceUp() && dragunity(c) && ctx.race(c) == MonsterRace.DRAGON).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .target(Targeting.exactly(1, beast))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Dragunity Phalanx
        add(r, 59755122L, on("release", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.equippedMonster(ctx.source()) != null
                        && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance s = ctx.source();
                    if (s.zone() == ZoneType.SPELL_TRAP_ZONE && ctx.equippedMonster(s) != null && me(ctx).freeMonsterZone() >= 0)
                        ctx.unequipAndSummon(s, ctx.choosePosition(s));
                }));

        // Dragunity Knight - Gae Bulg
        CardFilter beastInGrave = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && ctx.race(c) == MonsterRace.WINGED_BEAST;
        add(r, 900787L, on("lance", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION
                        && monsterUp(ctx.source()) && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source()))
                .cost(Cost.choose("ygocraft.select.banish_cost",
                        ctx -> ctx.state().allCards().stream().filter(c -> beastInGrave.test(ctx, c)).toList(), 1,
                        (ctx, chosen) -> {
                            ctx.setCostValue(Math.max(0, chosen.getFirst().data.monster().atk()));
                            chosen.forEach(ctx::banish);
                        }))
                .resolve(ctx -> {
                    if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                }));
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Flamvell Grunika
        add(r, 77372241L, on("burn", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                .when((ctx, e) -> killed(ctx, e))
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                        .filter(c -> c.zone() == ZoneType.GRAVEYARD).reduce((a, b) -> b)
                        .map(c -> c.data.monster().level()).orElse(0))))
                .resolve(ctx -> {
                    if (ctx.costValue() > 0) ctx.inflictDamage(ctx.opponent(), 200 * ctx.costValue());
                }));

        // Flamvell Baby
        add(r, 13761956L, on("boost", IGNITION).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                        && ctx.hasAttribute(c, Attribute.FIRE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStats(t, 400, 0);
                }));

        // Wild Tornado
        CardFilter faceUpSt = (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                && c.isFaceUp() && c != ctx.source();
        add(r, 47766694L,
                on("activate", CARD_ACTIVATION).destroysTargets()
                        .target(Targeting.exactly(1, faceUpSt))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int them = t.controller();
                            if (!ctx.destroy(t)) return;
                            ctx.andThen(next -> {
                                List<CardInstance> settable = next.state().player(them).hand().stream()
                                        .filter(c -> !c.data.isMonster()).toList();
                                if (settable.isEmpty()) return;
                                List<CardInstance> chosen = next.select(them, "ygocraft.select.set_from_hand", settable, 0, 1);
                                if (!chosen.isEmpty()) next.setFromHand(chosen.getFirst());
                            });
                        }),
                on("revenge", TRIGGER).destroysTargets().threatensMonsters().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.wasFaceUpWhenItLeftTheField(ctx.source())
                                && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                        }));
    }
}
