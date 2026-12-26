package com.ygocraft.cards.special;

import com.ygocraft.cards.ioc.IocScriptsB;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.sod.SodScriptsA;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.special.SpecialScriptsJ.cannotNormalSummon;
import static com.ygocraft.cards.special.SpecialScriptsJ.onlyProperly;
import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Août à octobre 2005 : SJC 2005, Nightmare Troubadour, Collectible Tins 2005. */
final class SpecialScriptsO {
    private SpecialScriptsO() {}

    static void register(CardScriptRegistry r) {
        // Des Volstgalph — détruit un monstre adverse au combat : 500 dommages ; +200 ATK ce tour après chaque Magie
        // Normale ou Jeu-Rapide résolue.
        r.register(new SimpleScript(81059524L, List.of(
                EffectDefinition.builder("burn", TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                        .anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent() && c.zone() == ZoneType.GRAVEYARD))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build(),
                EffectDefinition.builder("spells", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded a) {
                        CardInstance c = ctx.state().card(a.uid());
                        boolean counts = ctx.isSpellCardActivation(a) && c != null && c.data.isSpell()
                                && (c.data.spellType() == SpellType.NORMAL || c.data.spellType() == SpellType.QUICK_PLAY);
                        ctx.setCardCounter(ctx.source(), "spell_link_" + a.number(), counts ? 1 : 0);
                    } else if (e instanceof DuelEvent.ChainLinkResolved res && ctx.cardCounter(ctx.source(), "spell_link_" + res.number()) == 1) {
                        ctx.setCardCounter(ctx.source(), "spell_link_" + res.number(), 0);
                        if (!res.fizzled()) ctx.modifyStatsUntil(ctx.source(), 200, 0, EffectContext.Until.END_OF_TURN);
                    }
                }).build())));

        // Silent Magician LV4 — 1 Compteur de Magie (max 5) à chaque pioche adverse, +500 ATK chacun ; à votre Standby
        // Phase d'un tour après le 5e : envoyez-la au Cimetière, Invoquez « Silent Magician LV8 » (main ou Deck).
        r.register(new SimpleScript(73665146L, List.of(
                EffectDefinition.builder("draws", CONTINUOUS).onEvent(EffectParts.EventListener.batch((ctx, events) -> {
                    if (!ctx.source().isFaceUp() || events.stream().noneMatch(e -> e instanceof DuelEvent.CardDrawn d && d.player() == ctx.opponent())) return;
                    MfcScripts.placeSpellCounter(ctx, ctx.source());
                    if (MfcScripts.spellCounters(ctx, ctx.source()) == 5 && ctx.cardCounter(ctx.source(), "fifth") == 0)
                        ctx.setCardCounter(ctx.source(), "fifth", ctx.state().turnNumber());
                })).build(),
                EffectDefinition.builder("power", CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> 500 * MfcScripts.spellCounters(ctx, ctx.source()), ctx -> 0).build(),
                SodScriptsA.lvUp("lv", "Silent Magician LV8", SodScriptsA.LvTiming.OWN_STANDBY, false,
                        ctx -> MfcScripts.spellCounters(ctx, ctx.source()) == 5
                                && ctx.cardCounter(ctx.source(), "fifth") < ctx.state().turnNumber(), (ctx, m) -> {}))));

        // Silent Magician LV8 — Invoquée par « Silent Magician LV4 » ; insensible aux effets des Magies adverses.
        r.register(new SimpleScript(72443568L, List.of(cannotNormalSummon(), onlyProperly(),
                rule("spells", RestrictionKind.UNAFFECTED_BY_OPPONENT_SPELLS, Filters.self()))));

        // Magician's Circle — quand un Magicien déclare une attaque : chaque joueur Invoque de son Deck 1 Magicien
        // de 2000 ATK ou moins en Position d'Attaque.
        r.register(SimpleScript.of(50755L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().chain().isEmpty() && ctx.attacker() != null && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared a
                                && ctx.state().card(a.attackerUid()) != null && ctx.race(ctx.state().card(a.attackerUid())) == MonsterRace.SPELLCASTER)
                        && !circle(ctx, ctx.controller()).isEmpty()
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> picked = new ArrayList<>();
                    for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                        List<CardInstance> options = circle(ctx, p);
                        if (!options.isEmpty() && ctx.state().player(p).freeMonsterZone() >= 0)
                            picked.add(ctx.select(p, "ygocraft.select.special_summon", options, 1, 1).getFirst());
                    }
                    for (CardInstance c : picked) {
                        ctx.specialSummon(c, c.owner, BattlePosition.FACE_UP_ATTACK);
                        ctx.shuffleDeck(c.owner);
                    }
                }).build()));

        // Gilford the Lightning — Invocation par Sacrifice (pas Pose) possible avec 3 monstres : détruisez alors tous les
        // monstres adverses.
        r.register(new SimpleScript(36354007L, List.of(
                rule("three", RestrictionKind.MAY_TRIBUTE_THREE, (ctx, c) -> false),
                rule("not_set", RestrictionKind.FEWER_TRIBUTES_NOT_FOR_SET, (ctx, c) -> false),
                EffectDefinition.builder("lightning", TRIGGER).threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() == SummonType.TRIBUTE && ctx.tributesForSummon(ctx.source()) == 3)
                        .resolve(ctx -> List.copyOf(ctx.state().player(ctx.opponent()).monsters()).forEach(ctx::destroy)).build())));

        // Exarion Universe — Battle Step, attaque d'un monstre en Défense : -400 ATK et dommages perçants jusqu'à la fin du tour.
        r.register(SimpleScript.of(63749102L, EffectDefinition.builder("pierce", QUICK).oncePerTurn()
                .condition(ctx -> ctx.attacker() == ctx.source() && ctx.attackTarget() != null && ctx.attackTarget().position().isDefense()
                        && ctx.effectiveAtk(ctx.source()) >= 400)
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() != ZoneType.MONSTER_ZONE || !me.isFaceUp() || ctx.effectiveAtk(me) < 400) return;
                    int life = me.incarnation();
                    ctx.modifyStatsUntil(me, -400, 0, EffectContext.Until.END_OF_TURN);
                    ctx.restrictThisTurn(RestrictionKind.PIERCING, (c2, c) -> c == me && c.incarnation() == life);
                }).build()));

        // Rocket Warrior — pendant votre Battle Phase : ni détruit au combat ni dommages ; après qu'il a attaqué un
        // monstre, celui-ci perd 500 ATK jusqu'à la fin du tour.
        SimpleScript rocket = IocScriptsB.afterBattle(30860696L, "rocket", (ctx, foe) -> ctx.state().turnPlayer() == ctx.controller(),
                (ctx, foe) -> ctx.modifyStatsUntil(foe, -500, 0, EffectContext.Until.END_OF_TURN));
        List<EffectDefinition> effects = new ArrayList<>(rocket.effects());
        effects.add(rule("boost", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, SpecialScriptsO::boosting));
        effects.add(rule("shield", RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, SpecialScriptsO::boosting));
        r.register(new SimpleScript(30860696L, effects));

        // Panther Warrior — ne peut déclarer une attaque qu'en Sacrifiant 1 monstre.
        r.register(SimpleScript.of(42035044L, EffectDefinition.builder("feed", CONTINUOUS).attackTribute().build()));
    }

    private static boolean boosting(EffectContext ctx, CardInstance c) {
        Phase p = ctx.state().phase();
        return c == ctx.source() && ctx.state().turnPlayer() == ctx.controller() && p == Phase.BATTLE;
    }

    private static List<CardInstance> circle(EffectContext ctx, int player) {
        return ctx.state().player(player).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.SPELLCASTER
                && c.data.monster().atk() <= 2000 && ctx.canBeSpecialSummoned(c)).toList();
    }
}
