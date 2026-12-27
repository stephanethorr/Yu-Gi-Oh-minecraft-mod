package com.ygocraft.cards.cdip;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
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
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.cdip.CdipScripts.*;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import com.ygocraft.cards.sod.SodScriptsA;
import com.ygocraft.cards.sod.SodScriptsA.LvTiming;

/** CDIP, lot A : Cyberdark, Cyber Ogre, Cyber Esper, « Allure Queen », « Dark Lucius ». */
final class CdipScriptsA {
    private CdipScriptsA() {}

    private static final String BOOST = "ogre_boost";
    private static final String BY_LV = "by_lv";
    private static final String KILL_TURN = "kill_turn";

    /** Monstre devenu Carte d'Équipement de cette carte, sinon null. */
    private static CardInstance equipped(EffectContext ctx) {
        for (CardInstance c : me(ctx).spellTraps())
            if (c.data.isMonster() && c.equippedToUid() != null && c.equippedToUid() == ctx.source().uid) return c;
        return null;
    }

    /** « If this card would be destroyed by battle, destroy the monster equipped to it instead. » */
    private static EffectDefinition substitute() {
        return EffectDefinition.builder("substitute", CONTINUOUS).battleSubstitute(CdipScriptsA::equipped).build();
    }

    private static void equipDragon(EffectContext ctx, CardInstance dragon) {
        if (dragon.zone() != ZoneType.GRAVEYARD || !up(ctx.source()) || ctx.source().zone() != ZoneType.MONSTER_ZONE) return;
        int atk = Math.max(0, dragon.data.monster().atk());
        if (ctx.equipMonster(dragon, ctx.source())) ctx.adjustEquipBonus(ctx.state().card(dragon.uid), atk, 0);
    }

    /** Invocation Normale d'un « Cyberdark » : équipe 1 Dragon de Niveau 3 ou moins de votre Cimetière. */
    private static EffectDefinition summonEquip() {
        return EffectDefinition.builder("cyberdark", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && s.type() == com.ygocraft.engine.summon.SummonType.NORMAL)
                .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                        .and((ctx, c) -> ctx.race(c) == MonsterRace.DRAGON && ctx.levelAtMost(c, 3))))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) equipDragon(ctx, ctx.target(0)); }).build();
    }

    private static boolean ogre(CardInstance c) { return Filters.hasName(c, "Cyber Ogre"); }

    /** Le « Cyber Ogre » engagé dans l'attaque en cours (votre côté), sinon null. */
    private static CardInstance fightingOgre(EffectContext ctx) {
        for (CardInstance c : new CardInstance[]{ctx.attacker(), ctx.attackTarget()})
            if (c != null && c.controller() == ctx.controller() && c.isFaceUp() && ogre(c)) return c;
        return null;
    }

    // ------------------------------------------------------------------ Allure Queen

    private static EffectDefinition allureAbsorb(int maxLevel, boolean needsLv) {
        return EffectDefinition.builder("absorb", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && equipped(ctx) == null && me(ctx).freeSpellTrapZone() >= 0
                        && (!needsLv || ctx.cardCounter(ctx.source(), BY_LV) == 1))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())
                        .and((ctx, c) -> maxLevel == 0 || ctx.levelAtMost(c, maxLevel))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (up(ctx.source()) && equipped(ctx) == null && ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equipMonster(t, ctx.source());
                }).build();
    }

    private static EffectDefinition allureUp(String next) {
        return SodScriptsA.lvUp("lv", next, LvTiming.OWN_STANDBY, false, ctx -> equipped(ctx) != null,
                (ctx, m) -> ctx.setCardCounter(m, BY_LV, 1));
    }

    // ------------------------------------------------------------------ Dark Lucius

    private static boolean byLv(EffectContext ctx) { return ctx.cardCounter(ctx.source(), BY_LV) == 1; }

    /** Retient le tour d'une destruction au combat (LV6 : seulement celle d'un Monstre à Effet annulé). */
    private static EffectDefinition noteKill(boolean lv6) {
        return EffectDefinition.builder("note", CONTINUOUS).onEvent((ctx, e) -> {
            if (!(e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END) || !up(ctx.source())) return;
            if (lv6 && !byLv(ctx)) return;
            if (ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(v -> v.owner != ctx.controller() && (!lv6 || ctx.isEffectMonster(v))))
                ctx.setCardCounter(ctx.source(), KILL_TURN, ctx.state().turnNumber());
        }).build();
    }

    private static EffectDefinition luciusUp(String next) {
        return SodScriptsA.lvUp("lv", next, LvTiming.OWN_STANDBY, true, ctx -> {
            int t = ctx.cardCounter(ctx.source(), KILL_TURN), now = ctx.state().turnNumber();
            return t > 0 && t < now && now - t <= 2;
        }, (ctx, m) -> ctx.setCardCounter(m, BY_LV, 1));
    }

    static void register(CardScriptRegistry r) {
        // Cyberdark Horn — équipement d'un Dragon ; perce-défense.
        add(r, SimpleScript.of(41230939L, summonEquip(), substitute(), rule("pierce", RestrictionKind.PIERCING, Filters.self())));
        // Cyberdark Edge — équipement ; attaque directe, ATK divisée par deux au calcul (= dommages divisés par deux).
        add(r, SimpleScript.of(77625948L, summonEquip(), substitute(), rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                rule("half", RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT, (ctx, c) -> c == ctx.source() && ctx.attackTarget() == null
                        && !foe(ctx).monsters().isEmpty())));
        // Cyberdark Keel — équipement ; 300 dommages quand elle détruit un monstre adverse au combat.
        add(r, SimpleScript.of(3019642L, summonEquip(), substitute(),
                EffectDefinition.builder("keel", TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && up(ctx.source())
                                && ctx.foughtInLastBattle(ctx.source()) && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .anyMatch(v -> v.owner != ctx.controller()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 300)).build()));

        // Cyberdark Dragon — Fusion seulement ; équipe 1 Dragon du Cimetière ; +100 par monstre dans votre Cimetière.
        add(r, SimpleScript.of(40418351L, rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false), substitute(),
                EffectDefinition.builder("dragon", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> ctx.race(c) == MonsterRace.DRAGON)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) equipDragon(ctx, ctx.target(0)); }).build(),
                EffectDefinition.builder("grave", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 100 * (int) me(ctx).graveyard().stream().filter(c -> c.data.isMonster()).count(), ctx -> 0).build()));

        // Cyber Ogre — depuis la main : annule 1 combat impliquant votre « Cyber Ogre », +2000 ATK jusqu'à la fin de son prochain combat.
        add(r, SimpleScript.of(64268668L,
                EffectDefinition.builder("ogre", EffectType.QUICK).fromHand().allowedInDamageStep()
                        .condition(ctx -> ctx.damageNotYetCalculated() && fightingOgre(ctx) != null)
                        .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND && !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS),
                                ctx -> {
                                    ctx.setCostValue(fightingOgre(ctx).uid);
                                    ctx.discard(ctx.source());
                                }))
                        .resolve(ctx -> {
                            CardInstance o = ctx.state().card(ctx.costValue());
                            if (ctx.negateAttack() && o != null && up(o)) ctx.setCardCounter(o, BOOST, ctx.cardCounter(o, BOOST) + 1);
                        }).build(),
                EffectDefinition.builder("boost", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 2000 * ctx.cardCounter(ctx.source(), BOOST), ctx -> 0).build(),
                EffectDefinition.builder("boost_end", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && ctx.foughtInLastBattle(ctx.source())
                            && ctx.cardCounter(ctx.source(), BOOST) > 0) ctx.setCardCounter(ctx.source(), BOOST, 0);
                }).build()));

        // Cyber Ogre 2 — matériels exacts (MaterialRules) ; en attaquant, + la moitié de l'ATK de la cible au calcul des dommages.
        add(r, SimpleScript.of(37057012L, EffectDefinition.builder("half", CONTINUOUS).scalingAura(Filters.self(), ctx -> {
            CardInstance t = ctx.attackTarget();
            return ctx.state().damageTiming() == DamageStepTiming.CALCULATION && ctx.attacker() == ctx.source() && t != null
                    ? ctx.effectiveAtk(t) / 2 : 0;
        }, ctx -> 0).build()));

        // Cyber Esper — en Position d'Attaque face recto : vous voyez chaque carte piochée par l'adversaire.
        add(r, SimpleScript.of(91663373L, EffectDefinition.builder("esper", CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.CardDrawn d && d.player() == ctx.opponent() && up(ctx.source())
                    && ctx.source().position() == BattlePosition.FACE_UP_ATTACK) ctx.reveal(ctx.state().card(d.uid()));
        }).build()));

        // Allure Queen LV3 / LV5 / LV7
        add(r, SimpleScript.of(87257460L, allureAbsorb(3, false), substitute(), allureUp("Allure Queen LV5")));
        add(r, SimpleScript.of(23756165L, allureAbsorb(5, true), substitute(), allureUp("Allure Queen LV7")));
        add(r, SimpleScript.of(50140163L, allureAbsorb(0, true), substitute()));

        // Dark Lucius LV4 / LV6 / LV8
        add(r, SimpleScript.of(85313220L, rule("negate", RestrictionKind.NEGATE_BATTLE_VICTIMS, Filters.self()), noteKill(false),
                luciusUp("Dark Lucius LV6")));
        add(r, SimpleScript.of(12817939L, rule("negate", RestrictionKind.NEGATE_BATTLE_VICTIMS, (ctx, c) -> c == ctx.source() && byLv(ctx)),
                noteKill(true), luciusUp("Dark Lucius LV8")));
        add(r, SimpleScript.of(58206034L, rule("negate", RestrictionKind.NEGATE_BATTLE_VICTIMS, (ctx, c) -> c == ctx.source() && byLv(ctx)),
                rule("banish", RestrictionKind.BANISH_BATTLE_VICTIMS, (ctx, c) -> c == ctx.source() && byLv(ctx))));

        // Queen's Bodyguard — vos « Allure Queen » ne peuvent pas être choisies comme cible d'attaque.
        add(r, SimpleScript.of(71411377L, rule("guard", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE
                && c.isFaceUp() && c.controller() == ctx.controller() && c.data.name().startsWith("Allure Queen"))));

        // Byroad Sacrifice — votre monstre détruit au combat : Invoque « Cyber Ogre » de la main.
        add(r, SimpleScript.of(36935434L, act().allowedInDamageStep().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !ogres(ctx).isEmpty() && ctx.recentEvents().stream().anyMatch(e -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                }))
                .resolve(ctx -> {
                    List<CardInstance> options = ogres(ctx);
                    if (options.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance m = options.getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }).build()));
    }

    private static List<CardInstance> ogres(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ogre(c) && ctx.canBeSpecialSummoned(c)).toList();
    }
}
