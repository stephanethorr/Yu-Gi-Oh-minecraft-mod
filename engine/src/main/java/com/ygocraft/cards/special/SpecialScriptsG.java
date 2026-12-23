package com.ygocraft.cards.special;

import com.ygocraft.cards.lon.LonScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectContext.Until;
import com.ygocraft.engine.effect.EffectDefinition;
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
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** Promos de fin 2003 : The Falsebound Kingdom, The Sacred Cards, Power of Chaos. */
final class SpecialScriptsG {
    private SpecialScriptsG() {}

    static void register(CardScriptRegistry r) {
        // Goblin Fan — un monstre de Niveau 2 ou moins Invoqué par Flip est détruit.
        // shortcut: son effet FLIP se déclenche quand même ; à annuler quand le moteur saura taire un FLIP précis.
        r.register(new SimpleScript(4149689L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("fan", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> ctx.source().isFaceUp() && flipped(ctx, e) != null)
                        .resolve(ctx -> ctx.recentEvents().stream().map(e -> flipped(ctx, e)).filter(c -> c != null).toList()
                                .forEach(ctx::destroy)).build())));
        // Fairy King Truesdale — en Défense, vos monstres Plante gagnent 500 ATK/DEF.
        r.register(SimpleScript.of(45425051L, EffectDefinition.builder("court", EffectType.CONTINUOUS)
                .scalingAura((ctx, c) -> c.controller() == ctx.controller() && c.isFaceUp() && c.zone() == ZoneType.MONSTER_ZONE && ctx.race(c) == MonsterRace.PLANT,
                        SpecialScriptsG::courtBonus, SpecialScriptsG::courtBonus).build()));
        // Cipher Soldier — contre un Guerrier : +2000 ATK/DEF pendant le calcul des dommages.
        r.register(SimpleScript.of(79853073L, EffectDefinition.builder("cipher", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), SpecialScriptsG::cipherBonus, SpecialScriptsG::cipherBonus).build()));
        // Slate Warrior — FLIP : +500 ATK/DEF ; détruit au combat : son destructeur perd 500 ATK/DEF.
        r.register(SimpleScript.of(78636495L,
                EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp()) ctx.modifyStats(ctx.source(), 500, 500);
                }).build(),
                EffectDefinition.builder("curse", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                        .resolve(ctx -> {
                            CardInstance other = ctx.attacker() != null && ctx.attacker().uid != ctx.source().uid ? ctx.attacker() : ctx.attackTarget();
                            if (other != null && other.zone() == ZoneType.MONSTER_ZONE) ctx.modifyStats(other, -500, -500);
                        }).build()));
        // Perfectly Ultimate Great Moth — Petit Moth équipé du Cocon depuis 6 de vos tours.
        r.register(SimpleScript.of(48579379L, EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                .summonProcedure((ctx, mats) -> MrdScripts.cocoonReady(ctx, mats, 6)).build()));
        // Riryoku — la moitié de l'ATK d'un monstre passe à un autre jusqu'à la fin du tour.
        r.register(SimpleScript.of(34016756L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(2, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    List<CardInstance> pair = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (pair.size() < 2) return;
                    CardInstance from = ctx.select("ygocraft.select.halve_atk", pair, 1, 1).getFirst();
                    CardInstance to = pair.get(0) == from ? pair.get(1) : pair.get(0);
                    int lost = ctx.effectiveAtk(from) / 2;
                    ctx.modifyStatsUntil(from, -lost, 0, Until.END_OF_TURN);
                    ctx.modifyStatsUntil(to, lost, 0, Until.END_OF_TURN);
                }).build()));
        // Negate Attack — annule l'attaque et termine la Battle Phase.
        r.register(SimpleScript.of(14315573L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(LonScripts::opponentDeclaredAttack)
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> { if (ctx.negateAttack()) ctx.endBattlePhase(); }).build()));
        // Windstorm of Etaqua — change la position de tous les monstres face recto adverses.
        r.register(SimpleScript.of(59744639L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(CardInstance::isFaceUp))
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList()
                        .forEach(m -> ctx.changePosition(m, m.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK))).build()));
        // Anti-Spell Fragrance.
        r.register(new SimpleScript(58921041L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("fragrance", EffectType.CONTINUOUS).restriction(RestrictionKind.SPELLS_MUST_BE_SET, (ctx, c) -> false).build())));
        // Thousand Knives — avec « Dark Magician » : détruit 1 monstre adverse.
        r.register(SimpleScript.of(63391643L, EffectDefinition.builder("activate", CARD_ACTIVATION).destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && Filters.hasName(m, "Dark Magician")))
                .target(Targeting.exactly(1, Filters.monsterOnField().and((ctx, c) -> c.controller() == ctx.opponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
    }

    private static CardInstance flipped(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.FLIP) return null;
        CardInstance c = ctx.state().card(s.uid());
        return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.level(c) <= 2 ? c : null;
    }

    private static int courtBonus(EffectContext ctx) {
        return ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().position().isDefense() ? 500 : 0;
    }

    private static int cipherBonus(EffectContext ctx) {
        if (ctx.state().damageTiming() != DamageStepTiming.CALCULATION || ctx.attacker() == null || ctx.attackTarget() == null) return 0;
        CardInstance foe = ctx.attacker() == ctx.source() ? ctx.attackTarget() : ctx.attackTarget() == ctx.source() ? ctx.attacker() : null;
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE && ctx.race(foe) == MonsterRace.WARRIOR ? 2000 : 0;
    }
}
