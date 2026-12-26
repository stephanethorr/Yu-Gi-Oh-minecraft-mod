package com.ygocraft.cards.anpr;

import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Ancient Prophecy, lot E : Sabre X, Cloche de Feu, Aile Noire, Enfernité. */
final class AnprScriptsE {
    private AnprScriptsE() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }
    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean saber(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "X-Saber"); }
    private static boolean flamvell(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Flamvell"); }
    private static boolean wing(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Blackwing"); }
    private static boolean tuner(CardInstance c) { return c.data.monster().isTuner(); }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    /** {@code m} vient de détruire au combat un monstre adverse, envoyé au Cimetière. */
    private static boolean killedBy(EffectContext ctx, CardInstance m, DuelEvent e) {
        return m != null && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                && ctx.destroyedByBattleThisTurn(m).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent());
    }

    private static List<CardInstance> weakFire(EffectContext ctx) {
        return ctx.banishableGraveyardMonsters((x, c) -> c.data.monster().def() == 200);
    }

    static void register(CardScriptRegistry r) {
        sabers(r);
        flamvells(r);
        wings(r);
    }

    private static void sabers(CardScriptRegistry r) {
        CardFilter lowSaber = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && saber(c)
                && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c);

        // XX-Saber Faultroll
        add(r, 51808422L,
                on("procedure", CONTINUOUS).summonProcedure(new EffectParts.NoMaterials(ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && saber(c)).count() >= 2)),
                on("only", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("revive", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, lowSaber))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // XX-Saber Ragigura
        add(r, 87292536L, on("recover", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && summonedSelf(ctx, e)
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.SPECIAL))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && saber(c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // XX-Saber Gottoms
        add(r, 52352005L, on("strip", IGNITION).makesDiscard()
                .condition(ctx -> monsterUp(ctx.source()) && !foe(ctx).hand().isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute_cost",
                        ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && saber(c)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)));

        // XX-Saber Fulhelmknight
        add(r, 78422252L,
                on("parry", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && monsterUp(ctx.source())
                                && ctx.state().card(a.attackerUid()) != null && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                        .condition(ctx -> monsterUp(ctx.source()) && !ctx.usedWhileFaceUp("parry") && ctx.attacker() != null)
                        .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                        .cost(Cost.of(ctx -> !ctx.usedWhileFaceUp("parry"), ctx -> ctx.markUsedWhileFaceUp("parry")))
                        .resolve(ctx -> { if (ctx.attacker() == ctx.target(0)) ctx.negateAttack(); }),
                // la position de la cible est retenue avant le calcul : ensuite elle n'est plus sur le Terrain
                on("watch", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION)) return;
                    CardInstance t = ctx.attacker() == ctx.source() ? ctx.attackTarget() : null;
                    ctx.setCardCounter(ctx.source(), "def_foe", t != null && t.position().isDefense() ? t.uid + 1 : 0);
                }),
                on("recall", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> monsterUp(ctx.source()) && killedBy(ctx, ctx.source(), e)
                                && ctx.cardCounter(ctx.source(), "def_foe") == ((DuelEvent.CardDestroyed) e).uid() + 1)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, lowSaber))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Sword of Sparkles
        CardFilter xSaber = (ctx, c) -> saber(c);
        add(r, 48447192L,
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && saber(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 0, 0);
                        }),
                on("only", CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(c);
                    return m == null || xSaber.test(ctx, m);
                }),
                on("slash", TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .destroysSpellTraps(ctx -> foeCards(ctx).stream().anyMatch(c -> c.zone() != ZoneType.MONSTER_ZONE))
                        .when((ctx, e) -> killedBy(ctx, ctx.equippedMonster(ctx.source()), e))
                        .condition(ctx -> !foeCards(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> cards = foeCards(ctx);
                            if (!cards.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", cards, 1, 1).getFirst());
                        }),
                on("grave_return", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.sendToDeckTop(ctx.source()); }));

        // At One With the Sword
        add(r, 6112401L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> me(ctx).monsters().size() == 1 && me(ctx).monsters().getFirst().isFaceUp()
                                && saber(me(ctx).monsters().getFirst()))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && saber(c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 800, 0);
                        }),
                on("draw", TRIGGER).allowedInDamageStep().drawsCards()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && killedBy(ctx, ctx.equippedMonster(ctx.source()), e))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Saber Slash
        add(r, 11052544L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .destroysSpellTraps(ctx -> faceUpCards(ctx).stream().anyMatch(c -> c.zone() != ZoneType.MONSTER_ZONE))
                .condition(ctx -> attackSabers(ctx) > 0 && faceUpCards(ctx).size() >= attackSabers(ctx))
                .resolve(ctx -> {
                    List<CardInstance> cards = faceUpCards(ctx);
                    int n = Math.min(attackSabers(ctx), cards.size());
                    if (n > 0) ctx.destroyAll(ctx.select("ygocraft.select.destroy", cards, n, n));
                }));

        // Infernity Beast
        add(r, 7264861L, on("lock", CONTINUOUS).restriction(RestrictionKind.CARD_CANNOT_BE_ACTIVATED,
                (ctx, c) -> c.controller() == ctx.opponent() && (c.data.isSpell() || c.data.isTrap())
                        && ctx.attacker() == ctx.source() && me(ctx).hand().isEmpty()));
    }

    private static List<CardInstance> foeCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList();
    }

    private static List<CardInstance> faceUpCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c != ctx.source() && c.zone().isOnField() && c.isFaceUp()).toList();
    }

    private static int attackSabers(EffectContext ctx) {
        return (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && c.position() == BattlePosition.FACE_UP_ATTACK && saber(c)).count();
    }

    private static List<CardInstance> firedogTargets(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.FIRE)
                && c.data.monster().def() >= 0 && c.data.monster().def() <= 200 && !Filters.hasName(c, "Flamvell Firedog")
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void flamvells(CardScriptRegistry r) {
        // Flamvell Firedog
        add(r, 23297235L, on("summon", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> monsterUp(ctx.source()) && killedBy(ctx, ctx.source(), e))
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !firedogTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = firedogTargets(ctx);
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Flamvell Counter
        add(r, 60718396L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> com.ygocraft.cards.mrd.MrdScripts.cardActivationBelow(ctx, true, true))
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.banishableGraveyardMonsters((x, c) ->
                                x.hasAttribute(c, com.ygocraft.engine.card.Attribute.FIRE) && c.data.monster().def() == 200), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));

        // Flamvell Commando
        add(r, 40189917L,
                on("no_special", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("tribute", CONTINUOUS).restriction(RestrictionKind.ONLY_WITH_ONE_MATCHING_TRIBUTE,
                        (ctx, c) -> c.controller() == ctx.controller() && c.isFaceUp() && flamvell(c)),
                on("burn", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost", AnprScriptsE::weakFire, 1, (ctx, chosen) -> {
                            ctx.setCostValue(Math.max(0, chosen.getFirst().data.monster().atk()));
                            chosen.forEach(ctx::banish);
                        }))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())));
    }

    private static List<CardInstance> vayuSynchros(EffectContext ctx, int level) {
        return me(ctx).extraDeck().stream().filter(c -> wing(c) && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                && c.data.monster().level() == level).toList();
    }

    private static void wings(CardScriptRegistry r) {
        // Blackwing - Mistral the Silver Shield
        add(r, 46710683L, on("shield", TRIGGER).allowedInDamageStep()
                .when(TriggerWhen.by((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.triggerEvents().stream()
                                .anyMatch(o -> o instanceof DuelEvent.CardMoved m && m.uid() == d.uid() && m.from().isOnField()),
                        (ctx, e) -> ctx.controllerWhenItLeftTheField(ctx.source())))
                .resolve(ctx -> ctx.reduceNextBattleDamageToZero(ctx.controller())));

        // Blackwing - Vayu the Emblem of Honor — « ne peut pas être Matériel Synchro » : MaterialRules (d'après le texte)
        add(r, 72714392L, on("grave_synchro", IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard() && me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && wing(c) && !tuner(c) && !vayuSynchros(ctx, ctx.level(c) + ctx.level(ctx.source())).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), self = ctx.source();
                    if (self.zone() != ZoneType.GRAVEYARD || !ctx.isStillValidTarget(t) || !ctx.canBanishFromGraveyard()) return;
                    List<CardInstance> found = vayuSynchros(ctx, ctx.level(t) + ctx.level(self));
                    CardInstance s = found.isEmpty() ? null : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    BattlePosition pos = s == null ? null : ctx.choosePosition(s);
                    ctx.banish(self);
                    ctx.banish(t);
                    if (s != null && self.zone() != ZoneType.GRAVEYARD && t.zone() != ZoneType.GRAVEYARD && ctx.specialSummonFromExtra(s, pos))
                        ctx.negateEffects(ctx.state().card(s.uid));
                }));

        // Blackwing - Fane the Steel Chain
        add(r, 9109991L,
                on("direct", CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                on("chain", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid
                                && b.victimUid() == -1 && b.player() == ctx.opponent())
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()
                                && c.position() == BattlePosition.FACE_UP_ATTACK))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.position() == BattlePosition.FACE_UP_ATTACK)
                                ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                        }));
    }
}
