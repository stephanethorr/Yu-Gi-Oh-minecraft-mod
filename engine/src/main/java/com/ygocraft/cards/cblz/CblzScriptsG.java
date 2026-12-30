package com.ygocraft.cards.cblz;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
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

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Cosmo Blazer, lot G. */
final class CblzScriptsG {
    private CblzScriptsG() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }
    private static void add(CardScriptRegistry r, long id, EffectDefinition... e) { r.register(new SimpleScript(id, List.of(e))); }
    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f).build(); }
    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static boolean monsterUp(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean warrior(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR; }
    private static boolean arms(CardInstance c) { return c.data.isSpell() && Filters.isArchetype(c, "Noble Arms"); }

    static void register(CardScriptRegistry r) {
        nobleKnights(r);
        others(r);
    }

    // ------------------------------------------------------------ Chevaliers Nobles

    private static boolean noOtherCaliburn(EffectContext ctx) {
        return me(ctx).spellTraps().stream().noneMatch(c -> c != ctx.source() && c.isFaceUp() && Filters.hasName(c, "Noble Arms - Caliburn"));
    }

    private static void nobleKnights(CardScriptRegistry r) {
        // Noble Arms - Caliburn
        CardFilter warriorUp = Filters.faceUpMonster().and(Filters.race(MonsterRace.WARRIOR));
        EffectDefinition activate = MrdScripts.equipActivation(warriorUp, 500, 0);
        add(r, 23562407L,
                on("activate", CARD_ACTIVATION).condition(CblzScriptsG::noOtherCaliburn).target(activate.targeting()).resolve(activate.resolution()).build(),
                LobScripts.equipOnlyTo(Filters.race(MonsterRace.WARRIOR)),
                on("cali_heal", IGNITION).oncePerTurn().resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 500)).build(),
                on("cali_return", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0 && noOtherCaliburn(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && warrior(ctx, c)
                                && Filters.isArchetype(c, "Noble Knight")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t) && noOtherCaliburn(ctx))
                                ctx.equipWithoutActivating(ctx.source(), t);
                        }).build());

        // Noble Knight Medraut : Monstre Normal tant qu'il n'a pas de « Noble Arms » (le moteur ignore alors ces effets)
        add(r, 59057152L,
                rule("dark", RestrictionKind.BECOMES_DARK, Filters.self()),
                rule("level", RestrictionKind.LEVEL_PLUS_ONE, Filters.self()),
                on("oath", IGNITION).oncePerTurn().specialSummons().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> monsterUp(ctx.source()) && me(ctx).monsters().size() == 1
                                && me(ctx).deck().stream().anyMatch(c -> medrautTarget(ctx, c)))
                        .resolve(ctx -> {
                            if (me(ctx).freeMonsterZone() < 0) return;
                            List<CardInstance> found = me(ctx).deck().stream().filter(c -> medrautTarget(ctx, c)).toList();
                            if (found.isEmpty()) return;
                            CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (!ctx.specialSummon(pick, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                            ctx.shuffleDeck(ctx.controller());
                            ctx.andThen(next -> {
                                List<CardInstance> equips = me(next).spellTraps().stream()
                                        .filter(c -> c.isFaceUp() && c.data.isSpell() && next.equippedMonster(c) != null).toList();
                                if (!equips.isEmpty()) next.destroy(next.select("ygocraft.select.destroy", equips, 1, 1).getFirst());
                            });
                        }).build());

        // Artorigus, King of the Noble Knights
        add(r, 21223277L,
                on("art_arsenal", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0)
                        .target(Targeting.upTo(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && arms(c)
                                        && ctx.canEquipTo(c, ctx.source())
                                        && me(ctx).spellTraps().stream().noneMatch(o -> o.isFaceUp() && Filters.hasName(o, c.data.name())))
                                .withSetRule((ctx, s) -> s.size() <= freeSpellTrapZones(ctx)
                                        && s.stream().map(c -> c.data.name()).distinct().count() == s.size()))
                        .resolve(ctx -> {
                            List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            if (!monsterUp(ctx.source()) || back.size() > freeSpellTrapZones(ctx)) return;
                            back.forEach(c -> ctx.equipWithoutActivating(c, ctx.source()));
                        }).build(),
                on("art_cleave", IGNITION).oncePerTurn().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> armsEquipped(ctx) > 0 && !backrow(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            int max = Math.min(armsEquipped(ctx), backrow(ctx).size());
                            if (max > 0) ctx.destroyAll(ctx.select("ygocraft.select.destroy", backrow(ctx), 1, max));
                        }).build());

        // Noble Knight Joan
        add(r, 18426196L,
                on("charge", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> ctx.state().damageTiming() != null && ctx.attacker() == ctx.source() ? -300 : 0, ctx -> 0).build(),
                on("joan_martyr", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.source().owner == ctx.controller()
                                && ctx.destroyedBy(ctx.source()) == ctx.opponent()
                                && (!ctx.destroyedOnFieldThisTurn(ctx.source()) || ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_grave", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && warrior(ctx, c) && ctx.levelAtMost(c, 4)).chosenAfterCost())
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());
    }

    private static boolean medrautTarget(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "Noble Knight") && !Filters.hasName(c, "Noble Knight Medraut")
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
    }

    private static int freeSpellTrapZones(EffectContext ctx) {
        return PlayerState.SPELL_TRAP_ZONES - (int) me(ctx).spellTraps().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE).count();
    }

    private static int armsEquipped(EffectContext ctx) {
        return (int) me(ctx).spellTraps().stream().filter(c -> c.isFaceUp() && arms(c) && ctx.equippedMonster(c) != null).count();
    }

    private static List<CardInstance> backrow(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)).toList();
    }

    // ------------------------------------------------------------ Autres

    private static void others(CardScriptRegistry r) {
        // Spell Wall
        CardFilter caster = (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.SPELLCASTER;
        add(r, 84117021L,
                on("wall#summon", CARD_ACTIVATION)
                        .resolve(ctx -> {
                            ctx.preventAllDamageTo(ctx.opponent(), ctx.state().turnNumber());
                            ctx.restrictThisTurn(RestrictionKind.SUMMONS_CANNOT_BE_NEGATED, caster);
                            ctx.restrictThisTurn(RestrictionKind.OPPONENT_CANNOT_ANSWER_SUMMON, caster);
                        }).build(),
                on("wall#attack", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && caster.test(ctx, c)))
                        .resolve(ctx -> {
                            ctx.preventAllDamageTo(ctx.opponent(), ctx.state().turnNumber());
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                            int life = t.incarnation();
                            CardFilter mute = (c2, c) -> c.controller() != c2.controller() && c2.attacker() == t && t.incarnation() == life;
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, mute);
                            ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, mute);
                        }).build());

        // Valkyrian Knight
        CardFilter guarded = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && warrior(ctx, c)
                && !Filters.hasName(c, "Valkyrian Knight");
        add(r, 99348756L,
                rule("rampart", RestrictionKind.CANNOT_BE_ATTACKED, guarded),
                on("valkyrie_revive", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle()
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !fodder(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.banish_cost", CblzScriptsG::fodder, 1, (ctx, l) -> {
                            ctx.banish(l.getFirst());
                            ctx.banish(ctx.source());
                        }))
                        .target(Targeting.exactly(1, (ctx, c) -> revivable(ctx, c)).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build());

        // Xyz Tribalrivals
        add(r, 32086564L,
                on("activate", CARD_ACTIVATION).build(),
                rule("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> monsterUp(c) && ctx.overlayCount(c) >= 2),
                on("memory", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() < 0) return;
                    for (int uid : new int[]{a.attackerUid(), a.targetUid()}) {
                        CardInstance c = ctx.state().card(uid);
                        if (c != null) ctx.setCardCounter(c, "xyz_units", ctx.overlayCount(c));
                    }
                }).build(),
                on("rivals", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && ctx.source().isFaceUp() && rival(ctx) != null)
                        .cost(Cost.of(ctx -> true, ctx -> {
                            CardInstance t = rival(ctx);
                            ctx.setCostValue(t == null ? -1 : t.uid);
                        }))
                        .resolve(ctx -> {
                            CardInstance t = ctx.state().card(ctx.costValue());
                            if (ctx.source().isFaceUp() && monsterUp(t) && rival(ctx) == t) ctx.destroy(t);   // déjà détruit : sans effet
                        }).build());

        // Dimension Gate
        add(r, 44046281L,
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.source().zone().isOnField()) return;
                            int uid = t.uid;
                            ctx.banish(t);
                            CardInstance gone = ctx.state().card(uid);
                            if (gone == null || gone.zone() != ZoneType.BANISHED) return;
                            ctx.setCardCounter(ctx.source(), "gate_uid", uid + 1);
                            ctx.setCardCounter(ctx.source(), "gate_life", gone.incarnation());
                        }).build(),
                on("gate_close", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() < 0 && ctx.source().isFaceUp()
                                && ctx.state().card(a.attackerUid()) != null && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) ctx.sendToGraveyard(ctx.source()); }).build(),
                on("gate_open", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && ctx.previousCardCounter(ctx.source(), "gate_uid") > 0)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && held(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance back = held(ctx);
                            if (back != null && me(ctx).freeMonsterZone() >= 0) ctx.specialSummon(back, ctx.controller(), ctx.choosePosition(back));
                        }).build());

        // Infernal Flame Vixen
        add(r, 58712976L,
                on("vixen_flare", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> { if (monsterUp(ctx.source()))
                            ctx.modifyStatsUntil(ctx.source(), 500, 0, EffectContext.Until.END_OF_NEXT_TURN); }).build(),
                on("vixen_ashes", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.atkWhenItLeftTheField(ctx.source()) >= 2500)
                        .target(Targeting.exactly(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::banish)).build());

        // Garbage Lord
        add(r, 44682448L, on("proc", CONTINUOUS).handSpecialSummonPaying(2000, ctx -> true).build());

        // Infernity Archer
        add(r, 18724123L, rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source() && me(ctx).hand().isEmpty()));
    }

    /** Guerriers du Cimetière bannissables avec Valkyrian Knight, en laissant une cible. */
    private static List<CardInstance> fodder(EffectContext ctx) {
        return ctx.banishableGraveyardMonsters((c2, c) -> c != c2.source() && warrior(c2, c)
                && me(c2).graveyard().stream().anyMatch(o -> o != c && revivable(c2, o)));
    }

    private static boolean revivable(EffectContext ctx, CardInstance c) {
        return c != ctx.source() && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && warrior(ctx, c)
                && c.data.monster().hasLevel() && c.data.monster().level() >= 5 && ctx.canBeSpecialSummoned(c);
    }

    /** Le monstre banni par cette Dimension Gate (lu après qu'elle a quitté le Terrain). */
    private static CardInstance held(EffectContext ctx) {
        CardInstance c = ctx.state().card(ctx.previousCardCounter(ctx.source(), "gate_uid") - 1);
        return c != null && c.zone() == ZoneType.BANISHED && c.incarnation() == ctx.previousCardCounter(ctx.source(), "gate_life")
                && ctx.canBeSpecialSummoned(c) ? c : null;
    }

    /**
     * Xyz Tribalrivals : le monstre adverse qui a combattu un de vos Xyz à 2 Matériels ou plus. Votre Xyz détruit par ce
     * combat compte avec les Matériels qu'il avait à l'attaque.
     */
    private static CardInstance rival(EffectContext ctx) {
        int[] battle = ctx.lastBattle();
        if (battle == null || battle[1] < 0) return null;
        for (int i = 0; i < 2; i++) {
            CardInstance mine = ctx.state().card(battle[i]), foe = ctx.state().card(battle[1 - i]);
            if (mine == null || foe == null || !mine.data.isMonster()
                    || (monsterUp(foe) ? foe.controller() : ctx.controllerWhenItLeftTheField(foe)) != ctx.opponent()
                    || !mine.data.monster().isXyz()) continue;
            boolean there = mine.zone() == ZoneType.MONSTER_ZONE;
            if (there ? mine.controller() != ctx.controller() : ctx.controllerWhenItLeftTheField(mine) != ctx.controller()) continue;
            if ((there ? ctx.overlayCount(mine) : ctx.previousCardCounter(mine, "xyz_units")) >= 2) return foe;
        }
        return null;
    }
}
