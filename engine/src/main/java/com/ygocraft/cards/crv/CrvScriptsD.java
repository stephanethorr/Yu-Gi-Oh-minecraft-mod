package com.ygocraft.cards.crv;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.crv.CrvScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** CRV, lot D : combat / Damage Step. */
final class CrvScriptsD {
    private CrvScriptsD() {}

    /** Skyscraper : la comparaison des ATK relit les auras ; pendant ce calcul, Skyscraper ne s'applique pas (EDOPro : s[0]). */
    private static final ThreadLocal<Boolean> COMPARING = ThreadLocal.withInitial(() -> false);

    /** Monstres que l'adversaire vient de Poser, de retourner face verso ou d'Invoquer Spécialement face verso (D.D. Trap Hole). */
    private static List<CardInstance> justHidden(EffectContext ctx) {
        return ctx.recentEvents().stream().map(e -> switch (e) {
            case DuelEvent.MonsterSet s when s.player() == ctx.opponent() -> ctx.state().card(s.uid());
            case DuelEvent.Summoned s when s.player() == ctx.opponent() -> ctx.state().card(s.uid());
            case DuelEvent.PositionChanged p when !p.position().isFaceUp() && ctx.state().card(p.uid()) != null
                    && ctx.turnedFaceDownBy(ctx.state().card(p.uid())) == ctx.opponent() -> ctx.state().card(p.uid());
            default -> null;
        }).filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp()).distinct().toList();
    }

    private static boolean faceUpOnField(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    /** Cible d'attaque adverse face recto en Défense (Prepare to Strike Back), sinon null. */
    private static CardInstance defendingTarget(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        return a != null && a.controller() == ctx.opponent() && faceUpOnField(t) && t.position() == BattlePosition.FACE_UP_DEFENSE ? t : null;
    }

    private static void strikeBack(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = defendingTarget(ctx);
        if (t == null || !faceUpOnField(a)) return;
        if (ctx.callCoin()) ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
        else if (ctx.effectiveAtk(a) > ctx.effectiveDef(t)) ctx.inflictDamage(ctx.controller(), ctx.effectiveAtk(a) - ctx.effectiveDef(t));
    }

    static void register(CardScriptRegistry r) {
        // Steamroid — If this card attacks an opponent's monster, this card gains 500 ATK during the Damage Step only. If this card
        // is attacked by an opponent's monster, this card loses 500 ATK during the Damage Step only.
        add(r, SimpleScript.of(44729197L, EffectDefinition.builder("steam", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> ctx.state().battleStep() != BattleStep.DAMAGE ? 0
                        : ctx.attacker() == ctx.source() && ctx.attackTarget() != null ? 500
                        : ctx.attackTarget() == ctx.source() && ctx.attacker() != null ? -500 : 0, ctx -> 0).build()));

        // Skyscraper — If an "Elemental HERO" monster attacks a monster that has a higher ATK, the attacking monster gains 1000 ATK
        // during damage calculation only.
        add(r, new SimpleScript(63035430L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("skyscraper", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c == ctx.attacker() && Filters.isArchetype(c, "Elemental HERO"), ctx -> {
                            CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                            if (COMPARING.get() || a == null || t == null || ctx.state().damageTiming() != DamageStepTiming.CALCULATION) return 0;
                            COMPARING.set(true);
                            try { return ctx.effectiveAtk(a) < ctx.effectiveAtk(t) ? 1000 : 0; } finally { COMPARING.set(false); }
                        }, ctx -> 0).build())));

        // Drillroid — Before damage calculation, if this card attacks a Defense Position monster: Destroy that monster.
        add(r, SimpleScript.of(71218746L, EffectDefinition.builder("drill", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION
                        && ctx.attacker() == ctx.source() && ctx.attackTarget() != null && ctx.attackTarget().position() != null
                        && ctx.attackTarget().zone() == ZoneType.MONSTER_ZONE && ctx.attackTarget().position().isDefense())
                .resolve(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    if (t != null && t.zone() == ZoneType.MONSTER_ZONE && t.position().isDefense()) ctx.destroy(t);
                }).build()));

        // Gyroid — Once per turn, this card cannot be destroyed by battle.
        add(r, SimpleScript.of(18325492L, EffectDefinition.builder("gyro", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self()).build()));

        // Goblin Elite Attack Force — If this card attacks, it is changed to Defense Position at the end of the Battle Phase, and its
        // battle position cannot be changed until the end of your next turn.
        add(r, SimpleScript.of(85306040L, PsvScripts.restAfterAttacking()));

        // Indomitable Fighter Lei Lei — If this card attacks, it is changed to Defense Position at the end of the Battle Phase. This
        // card's battle position cannot be changed until the end of your next turn, except with a card effect.
        add(r, SimpleScript.of(84173492L, PsvScripts.restAfterAttacking()));

        // Jetroid — At the time this card is selected as an attack target by an opponent's monster, you can activate Trap Card(s)
        // from your hand.
        add(r, SimpleScript.of(43697559L, EffectDefinition.builder("jet", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.TRAPS_FROM_HAND_WHEN_ATTACKED, Filters.self()).build()));

        // Dimension Wall — Activate only when an opponent's monster declares an attack. Instead of you, your opponent takes the
        // Battle Damage you would have taken from this battle.
        add(r, SimpleScript.of(67095270L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(MrdScripts::opponentJustAttacked)
                .resolve(ctx -> ctx.reflectBattleDamageThisBattle(ctx.controller())).build()));

        // Prepare to Strike Back — Each time your opponent declares a face-up Defense Position monster as an attack target, toss a
        // coin and call it. If you call it right, change the targeted monster to Attack Position. If you call it wrong, the
        // controller of this card takes damage equal to the amount that the ATK of the attacking monster is higher than the DEF of
        // the attack target. (Activée en réponse à une telle attaque : elle s'applique aussi à celle-ci, comme EDOPro.)
        add(r, new SimpleScript(4483989L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).inflictsDamage(DamageThreat.CONTROLLER)
                        .resolve(ctx -> { if (MrdScripts.opponentJustAttacked(ctx)) strikeBack(ctx); }).build(),
                EffectDefinition.builder("strike_back", EffectType.TRIGGER).inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && defendingTarget(ctx) != null)
                        .resolve(CrvScriptsD::strikeBack).build())));

        // D.D. Trap Hole — When your opponent Sets exactly 1 monster (and no other cards): Target that Set monster and 1 monster you
        // control; destroy those targets, and if you do, banish them.
        add(r, SimpleScript.of(5606466L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> justHidden(ctx).size() == 1
                        && ctx.recentEvents().stream().noneMatch(e -> e instanceof DuelEvent.SpellTrapSet))
                .target(Targeting.oneEach((ctx, c) -> justHidden(ctx).contains(c),
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    // les deux ou rien, et le monstre visé d'abord doit être encore face verso
                    if (!ctx.targets().stream().allMatch(ctx::isStillValidTarget) || ctx.targets().stream().noneMatch(t -> !t.isFaceUp()
                            && (t.controller() == ctx.opponent() || ctx.turnedFaceDownBy(t) == ctx.opponent()))) return;
                    ctx.targets().forEach(ctx::destroyAndBanish);
                }).build()));
    }
}
