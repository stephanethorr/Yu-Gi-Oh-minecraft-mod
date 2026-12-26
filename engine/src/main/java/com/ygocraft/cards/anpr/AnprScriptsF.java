package com.ygocraft.cards.anpr;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Ancient Prophecy, lot F. */
final class AnprScriptsF {
    private AnprScriptsF() {}

    private static final String END_PHASES = "discord_end_phases";

    static void register(CardScriptRegistry r) {
        monsters(r);
        spellsAndTraps(r);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, com.ygocraft.engine.effect.EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean self(EffectContext ctx, DuelEvent e, SummonType... types) {
        if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid) return false;
        return java.util.Arrays.asList(types).contains(s.type());
    }

    /** Monstre adverse que la source vient de détruire au combat, sinon null. */
    private static CardInstance victim(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == ctx.source().uid) return null;
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                .filter(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()).findFirst().orElse(null);
    }

    private static List<CardInstance> summonable(EffectContext ctx, List<CardInstance> from, java.util.function.Predicate<CardInstance> f) {
        return from.stream().filter(c -> c.data.isMonster() && f.test(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean lightMachine(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.race(c) == MonsterRace.MACHINE && c.data.monster().atk() <= 1200;
    }

    private static void monsters(CardScriptRegistry r) {
        // Archfiend Zombie-Skull
        add(r, 59969392L, rule("shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) ->
                c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.ZOMBIE));

        // Ancient Sacred Wyvern
        add(r, 25958491L,
                on("life", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> me(ctx).lifePoints() - ctx.state().player(ctx.opponent()).lifePoints(), ctx -> 0),
                on("revive", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> room(ctx) && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.payLp(1000))
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (s.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(s))
                                ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                        }));

        // Morphtronic Magnen Bar
        add(r, 45593005L,
                on("bar_power", IGNITION).oncePerTurn()
                        .condition(ctx -> barPartners(ctx) != null && barPartners(ctx).stream().allMatch(c -> c.attacksThisTurn() == 0))
                        .cost(Cost.of(ctx -> true, ctx -> barPartners(ctx).forEach(c -> ctx.forbidAttackUntilTurn(c, ctx.state().turnNumber()))))
                        .resolve(ctx -> {
                            List<CardInstance> two = barPartners(ctx);
                            if (two != null) ctx.modifyStatsUntil(ctx.source(), two.stream().mapToInt(ctx::effectiveAtk).sum(), 0,
                                    EffectContext.Until.END_OF_TURN);
                        }),
                rule("bar_wall", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.controller() == ctx.controller()
                        && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE));

        // Card Guard
        add(r, 4694209L,
                on("guard_in", TRIGGER)
                        .when((ctx, e) -> self(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE) || self(ctx, e, SummonType.SPECIAL))
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (monsterUp(s)) ctx.setCardCounter(s, EffectContext.GUARD_COUNTER, ctx.cardCounter(s, EffectContext.GUARD_COUNTER) + 1);
                        }),
                on("guard_atk", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 300 * ctx.cardCounter(ctx.source(), EffectContext.GUARD_COUNTER), ctx -> 0),
                on("guard_give", IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.cardCounter(ctx.source(), EffectContext.GUARD_COUNTER) > 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone().isOnField() && c.isFaceUp()
                                && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance s = ctx.source(), t = ctx.target(0);
                            int n = ctx.cardCounter(s, EffectContext.GUARD_COUNTER);
                            if (!monsterUp(s) || n <= 0 || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.setCardCounter(s, EffectContext.GUARD_COUNTER, n - 1);
                            ctx.setCardCounter(s, EffectContext.GUARD_SHIELD, Math.min(n - 1, ctx.cardCounter(s, EffectContext.GUARD_SHIELD)));
                            ctx.setCardCounter(t, EffectContext.GUARD_COUNTER, ctx.cardCounter(t, EffectContext.GUARD_COUNTER) + 1);
                            ctx.setCardCounter(t, EffectContext.GUARD_SHIELD, ctx.cardCounter(t, EffectContext.GUARD_SHIELD) + 1);
                        }));

        // Armored Axon Kicker
        add(r, 62742651L,
                rule("swift", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> me(ctx).monsters().stream()
                        .anyMatch(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.PSYCHIC)),
                on("backlash", TRIGGER).allowedInDamageStep().specialSummons().inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> victim(ctx, e) != null)
                        .resolve(ctx -> {
                            List<CardInstance> dead = ctx.destroyedByBattleThisTurn(ctx.source());
                            if (dead.isEmpty()) return;
                            int before = me(ctx).lifePoints();
                            var fallen = dead.getLast().data.monster();   // null : Piège-Monstre, redevenu Piège au Cimetière
                            ctx.inflictDamage(ctx.controller(), fallen == null ? 0 : Math.max(0, fallen.atk()) / 2);
                            ctx.andThen(next -> {
                                int taken = before - me(next).lifePoints();
                                if (taken <= 0 || !room(next)) return;
                                List<CardInstance> found = summonable(next, me(next).graveyard(), c -> c.data.monster().atk() <= taken);
                                if (found.isEmpty()) return;
                                List<CardInstance> pick = next.select("ygocraft.select.special_summon", found, 0, 1);
                                if (!pick.isEmpty()) next.specialSummon(pick.getFirst(), next.controller(), next.choosePosition(pick.getFirst()));
                            });
                        }));

        // Elemental HERO Gaia
        add(r, 16304628L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("gaia_drain", TRIGGER)
                        .when((ctx, e) -> self(ctx, e, SummonType.FUSION))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int lost = ctx.effectiveAtk(t) / 2;
                            ctx.modifyStatsUntil(t, -lost, 0, EffectContext.Until.END_OF_TURN);
                            if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), lost, 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Falchion Beta
        add(r, 86170989L,
                on("beta#send", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> victim(ctx, e) != null)
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> lightMachine(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(c -> lightMachine(ctx, c)).toList();
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("beta#revive", TRIGGER).allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> victim(ctx, e) != null)
                        .condition(AnprScriptsF::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && lightMachine(ctx, c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // White Potan
        add(r, 98024118L,
                rule("potan_shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source() && me(ctx).monsters().stream()
                        .anyMatch(m -> m.isFaceUp() && m.data.monster().has(MonsterAbility.TUNER))),
                on("potan_burn", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && c.data.monster().isTuner()
                                    && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.wasFaceUpWhenItLeftTheField(c);
                        })
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)));

        // Cyborg Doctor — le Niveau et l'Attribut du Sacrifié (tels qu'ils étaient sur le Terrain) passent par costValue.
        add(r, 51020079L,
                on("cyborg", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> !doctorTributes(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.tribute", AnprScriptsF::doctorTributes, 1, (ctx, l) -> {
                            CardInstance t = l.getFirst();
                            ctx.setCostValue(ctx.level(t) * 100 + ctx.attribute(t).ordinal());
                            ctx.tribute(t);
                        }))
                        .resolve(ctx -> {
                            int level = ctx.costValue() / 100;
                            Attribute a = Attribute.values()[ctx.costValue() % 100];
                            List<CardInstance> found = summonable(ctx, me(ctx).graveyard(),
                                    c -> c.data.monster().level() == level && ctx.hasAttribute(c, a));
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                        }));

        // Shark Cruiser
        add(r, 20358953L,
                on("shark_call", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.destroyedBy(ctx.source()) == ctx.opponent() && ctx.wasFaceUpWhenItLeftTheField(ctx.source())
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller())
                        .condition(ctx -> room(ctx) && !sharks(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = sharks(ctx);
                            int zones = 0;
                            for (int i = 0; i < 5; i++) if (me(ctx).monsterZone(i) == null) zones++;
                            int max = Math.min(2, Math.min(zones, found.size()));
                            if (max <= 0) return;
                            List<CardInstance> picks = ctx.select("ygocraft.select.special_summon", found, 1, max);
                            List<BattlePosition> at = new ArrayList<>();
                            picks.forEach(p -> at.add(ctx.choosePosition(p)));
                            for (int i = 0; i < picks.size(); i++) ctx.specialSummon(picks.get(i), ctx.controller(), at.get(i));
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static List<CardInstance> sharks(EffectContext ctx) {
        return summonable(ctx, me(ctx).deck(), c -> ctx.hasAttribute(c, Attribute.WATER) && c.data.monster().levelAtMost(4));
    }

    /** Les 2 autres monstres en Attaque, si la source est en Attaque et qu'il n'y a qu'eux. */
    private static List<CardInstance> barPartners(EffectContext ctx) {
        CardInstance s = ctx.source();
        List<CardInstance> all = me(ctx).monsters();
        if (s.position() != BattlePosition.FACE_UP_ATTACK || all.size() != 3 || !all.contains(s)
                || !all.stream().allMatch(c -> c.position() == BattlePosition.FACE_UP_ATTACK)) return null;
        return all.stream().filter(c -> c != s).toList();
    }

    private static List<CardInstance> doctorTributes(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(m -> m.data.monster().isTuner() && ctx.canBeTributed(m))
                // le Sacrifié va au Cimetière et peut lui-même être Réinvoqué (sauf Jeton)
                .toList();
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // A Major Upset
        add(r, 32207100L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> !bigOnes(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c.position() == BattlePosition.FACE_UP_ATTACK && ctx.levelAtMost(c, 2) && ctx.canBeTributed(c)).toList(),
                                1, (ctx, l) -> ctx.tribute(l.getFirst())))
                        .resolve(ctx -> bigOnes(ctx).forEach(ctx::returnToHand)));

        // Iron Core Luster
        add(r, 34545235L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return link != null && link.effect().type() == CARD_ACTIVATION && link.controller() == ctx.opponent()
                                    && (link.source().data.isSpell() || link.source().data.isTrap());
                        })
                        .cost(Cost.choose("ygocraft.select.reveal_iron_core", ctx -> me(ctx).hand().stream()
                                .filter(c -> Filters.hasName(c, "Iron Core of Koa'ki Meiru")).toList(), 1, (ctx, l) -> ctx.reveal(l.getFirst())))
                        .destroysSpellTraps(ctx -> true)
                        .resolve(ctx -> {
                            if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo());
                        }));

        // Discord
        add(r, 46480475L,
                on("activate", CARD_ACTIVATION),
                rule("discord", RestrictionKind.NO_SYNCHRO_SUMMONS, (ctx, c) -> false),
                on("fade", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller())
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (!s.zone().isOnField() || !s.isFaceUp()) return;
                            int n = ctx.cardCounter(s, END_PHASES) + 1;
                            ctx.setCardCounter(s, END_PHASES, n);
                            if (n >= 3) ctx.sendToGraveyard(s);
                        }));

        // Fossil Dig
        add(r, 47325505L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> !dinos(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = dinos(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.selectRevealed("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static List<CardInstance> bigOnes(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(c -> ctx.level(c) >= 7 && ctx.wasSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> dinos(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.DINOSAUR
                && c.data.monster().levelAtMost(6)).toList();
    }
}
