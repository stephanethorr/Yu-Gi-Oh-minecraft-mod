package com.ygocraft.cards.sovr;

import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.*;

/** Stardust Overdrive (et HA01, SDWS), lot F. */
final class SovrScriptsF {
    private SovrScriptsF() {}

    static final CardData MULTI_TOKEN = CardData.monster(35514097L, "Multi Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.LIGHT, MonsterRace.MACHINE, 4, 1200, 1200), "Special Summoned by a card effect.");

    static void register(CardScriptRegistry r) {
        synchros(r);
        monsters(r);
        spells(r);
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

    private static boolean oppSpellTrap(EffectContext ctx, CardInstance c) {
        return (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE) && c.controller() == ctx.opponent();
    }

    /** Monstre adverse détruit au combat par la source. */
    private static boolean killed(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() != ctx.source().uid
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                .anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent());
    }

    private static List<CardInstance> gravemates(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && f.test(c)).toList();
    }

    private static List<CardInstance> setCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && !c.isFaceUp()).toList();
    }

    private static List<CardInstance> equips(EffectContext ctx) {
        return me(ctx).spellTraps().stream().filter(c -> c.isFaceUp()
                && (c.data.isSpell() && c.data.spellType() == SpellType.EQUIP || ctx.equippedMonster(c) != null)).toList();
    }

    private static void synchros(CardScriptRegistry r) {
        // Mist Wurm
        add(r, 27315304L,
                on("mist", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                        .target(Targeting.upTo(3, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));

        // Black Brutdrago
        add(r, 96029574L,
                on("brut_break", IGNITION).oncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).hand().stream().filter(CardInstance::isGemini).toList(),
                                1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .target(Targeting.exactly(1, SovrScriptsF::oppSpellTrap))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }),
                on("brut_heir", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(SovrScriptsF::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.isGemini() && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !room(ctx)) return;
                            BattlePosition pos = ctx.choosePosition(t);
                            if (ctx.specialSummon(t, ctx.controller(), pos)) ctx.unlockGemini(ctx.state().card(t.uid));
                        }));

        // Explosive Magician
        add(r, 33413279L,
                on("explode", IGNITION).destroysTargets().destroysSpellTraps(ctx -> true)
                        .cost(MfcScripts.removeOwnSpellCounters(2))
                        .target(Targeting.exactly(1, SovrScriptsF::oppSpellTrap))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }));
    }

    private static void monsters(CardScriptRegistry r) {
        // Evocator Chevalier (Gemini)
        add(r, 96872283L,
                on("evoke", IGNITION).destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", SovrScriptsF::equips, 1,
                                (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }));

        // Tuned Magician (Gemini)
        add(r, 47459126L, rule("tuned", RestrictionKind.TREATED_AS_TUNER, (ctx, c) -> c == ctx.source()));

        // Quickdraw Synchron — la substitution « Synchron » est dans MaterialRules.
        add(r, 20932152L, on("procedure", CONTINUOUS).alsoSendingProcedure(
                (ctx, c) -> c.zone() == ZoneType.HAND && c.data.isMonster() && c.controller() == ctx.controller()));

        // Lord British Space Fighter
        add(r, 35514096L,
                on("british#again", TRIGGER).allowedInDamageStep()
                        .when(SovrScriptsF::killed)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source())) ctx.allowAttackAgain(ctx.source());
                        }),
                on("british#break", TRIGGER).allowedInDamageStep().threatensMonsters().destroysSpellTraps(ctx -> true)
                        .when(SovrScriptsF::killed)
                        .condition(ctx -> !setCards(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> set = setCards(ctx);
                            if (!set.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", set, 1, 1).getFirst());
                        }),
                on("british#token", TRIGGER).allowedInDamageStep().specialSummons()
                        .when(SovrScriptsF::killed)
                        .condition(SovrScriptsF::room)
                        .resolve(ctx -> {
                            if (room(ctx)) ctx.specialSummonToken(MULTI_TOKEN, ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Woodland Archer
        add(r, 9848939L,
                on("procedure", CONTINUOUS).summonProcedure(new EffectParts.NoMaterials(ctx -> normalsInGrave(ctx))),
                rule("revival", RestrictionKind.SPECIAL_SUMMON_REQUIRES, (ctx, c) -> normalsInGrave(ctx)),
                on("scout", IGNITION)
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(CardInstance::isGemini))
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(CardInstance::isGemini).toList();
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.selectRevealed("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Yellow Baboon, Archer of the Forest
        add(r, 65303664L, on("baboon", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> {
                    if (ctx.source().zone() != ZoneType.HAND || !(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && c.data.monster().race() == MonsterRace.BEAST
                            && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                })
                .condition(ctx -> room(ctx) && ctx.source().zone() == ZoneType.HAND && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> ctx.canBanishFromGraveyard()
                        ? gravemates(ctx, c -> c.data.monster().race() == MonsterRace.BEAST) : List.of(), 2,
                        (ctx, l) -> l.forEach(ctx::banish)))
                .resolve(ctx -> {
                    CardInstance s = ctx.source();
                    if (s.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(s))
                        ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                }));

        // Ground Spider
        add(r, 17243896L, on("web", TRIGGER).optional().oncePerTurn()
                .when((ctx, e) -> ctx.source().position() == BattlePosition.FACE_UP_DEFENSE && normalOrSpecialByOpponent(ctx, e))
                .condition(ctx -> ctx.source().position() == BattlePosition.FACE_UP_DEFENSE)
                .resolve(ctx -> {
                    if (ctx.source().position() != BattlePosition.FACE_UP_DEFENSE) return;
                    for (DuelEvent e : ctx.triggerEvents())
                        if (normalOrSpecialByOpponent(ctx, e)) {
                            CardInstance m = ctx.state().card(((DuelEvent.Summoned) e).uid());
                            if (m.position() == BattlePosition.FACE_UP_ATTACK) ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE);
                        }
                }));

        // Relinquished Spider
        add(r, 54248491L, on("swarm", IGNITION).threatensMonsters()
                .condition(ctx -> gravemates(ctx, c -> c.data.monster().race() == MonsterRace.INSECT).size() >= 4 && !turtles(ctx).isEmpty())
                .cost(Cost.tributeSelf())
                .resolve(ctx -> ctx.destroyAll(turtles(ctx))));

        // Gemini Scorpion
        add(r, 91798373L, on("sting", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                .condition(ctx -> room(ctx) && !smallGeminis(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = smallGeminis(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                }));
    }

    private static boolean normalsInGrave(EffectContext ctx) {
        return gravemates(ctx, CardInstance::isNormalMonster).size() >= 2;
    }

    private static boolean normalOrSpecialByOpponent(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.opponent() || s.type() == SummonType.FLIP) return false;
        CardInstance m = ctx.state().card(s.uid());
        return m != null && monsterUp(m);
    }

    private static List<CardInstance> turtles(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.position() == BattlePosition.FACE_UP_DEFENSE).toList();
    }

    private static List<CardInstance> smallGeminis(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.isGemini() && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void spells(CardScriptRegistry r) {
        // Insect Neglect
        add(r, 22991179L,
                on("activate", CARD_ACTIVATION),
                on("neglect", TRIGGER).optional()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.AttackDeclared a)) return false;
                            CardInstance atk = ctx.state().card(a.attackerUid());
                            return atk != null && atk.controller() == ctx.opponent();
                        })
                        .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> ctx.canBanishFromGraveyard()
                                ? gravemates(ctx, c -> c.data.monster().race() == MonsterRace.INSECT) : List.of(), 1,
                                (ctx, l) -> ctx.banish(l.getFirst())))
                        .resolve(EffectContext::negateAttack));
    }
}
