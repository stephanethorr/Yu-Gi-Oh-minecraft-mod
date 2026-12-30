package com.ygocraft.cards.drlg;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;

import java.util.List;

/** Dragons of Legend, lot A. */
final class DrlgScriptsA {
    private DrlgScriptsA() {}

    static void register(CardScriptRegistry r) {
        // Doble Passe
        r.register(SimpleScript.of(79997591L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> {
                    CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                    return a != null && t != null && a.controller() == ctx.opponent() && t.controller() == ctx.controller()
                            && t.isFaceUp() && t.position() == BattlePosition.FACE_UP_ATTACK && ctx.mayAttackDirectly(a);
                })
                .resolve(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    if (ctx.attacker() == null || t == null || t.zone() != ZoneType.MONSTER_ZONE || t.controller() != ctx.controller()) return;
                    int atk = ctx.effectiveAtk(t), uid = t.uid, life = t.incarnation(), turn = ctx.state().turnNumber(), me = ctx.controller();
                    int before = ctx.state().player(ctx.opponent()).lifePoints();
                    ctx.inflictDamage(ctx.opponent(), atk);
                    if (ctx.state().player(ctx.opponent()).lifePoints() < before) ctx.makeAttackDirect();
                    // « during your next turn » : le Piège se joue pendant le tour adverse
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CAN_ATTACK_DIRECTLY,
                            (x, c) -> c.uid == uid && c.incarnation() == life && x.state().turnNumber() == turn + 1
                                    && x.state().turnPlayer() == me, turn + 1);
                }).build()));

        // Flash Fusion
        r.register(SimpleScript.of(17236839L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !flashOptions(ctx).isEmpty() || !com.ygocraft.cards.lob.LobScripts.supportOptions(ctx).isEmpty())
                .resolve(ctx -> {
                    var normal = flashOptions(ctx);
                    var options = new java.util.ArrayList<>(normal);
                    com.ygocraft.cards.lob.LobScripts.supportOptions(ctx).stream().filter(c -> !options.contains(c)).forEach(options::add);
                    if (options.isEmpty()) return;
                    CardInstance f = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
                    if (com.ygocraft.cards.lob.LobScripts.useSupport(ctx, f, normal.contains(f))) {
                        if (com.ygocraft.cards.lob.LobScripts.supportFuse(ctx, f)) ctx.destroyAtEndPhaseOfTurn(f, ctx.state().turnNumber());
                        return;
                    }
                    if (!com.ygocraft.cards.duea.DueaScriptsB.borrowable(ctx, f).isEmpty()) {          // Prison de l'Ombre
                        if (com.ygocraft.cards.duea.DueaScriptsB.summon(ctx, f, ctx.state().player(ctx.controller()).monsters(),
                                m -> ctx.fusionSummonFromField(f, m))) ctx.destroyAtEndPhaseOfTurn(f, ctx.state().turnNumber());
                        return;
                    }
                    var pool = ctx.state().player(ctx.controller()).monsters().stream()
                            .filter(c -> MaterialRules.fusionMaterial(f.data, ctx.materialData(c))).toList();
                    int n = MaterialRules.fusionCount(f.data);
                    if (pool.size() < n) return;
                    var mats = com.ygocraft.cards.lob.LobScripts.selectMaterials(ctx, f, pool, n);
                    BattlePosition pos = ctx.choosePosition(f);
                    if (ctx.fusionSummonFromField(f, mats)) {
                        ctx.summonedInPosition(f, pos);
                        ctx.destroyAtEndPhaseOfTurn(f, ctx.state().turnNumber());
                    }
                }).build()));

        // Wiretap
        r.register(SimpleScript.of(34507039L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> MrdScripts.cardActivationBelow(ctx, false, true))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null || !ctx.negateActivationOnly(link)) return;
                    CardInstance c = link.source();
                    if (c.zone() == ZoneType.SPELL_TRAP_ZONE) ctx.shuffleIntoDeckOf(c, c.owner);
                }).build()));
    }

    private static List<CardInstance> flashOptions(EffectContext ctx) {
        if (ctx.isRuleActive(RestrictionKind.NO_FUSION_SUMMONS)) return List.of();
        var pool = ctx.state().player(ctx.controller()).monsters().stream().map(ctx::materialData).toList();
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(f -> f.data.monster().frame() == MonsterFrame.FUSION && !f.data.text().contains("You do not use \"Polymerization\"")
                        && (MaterialRules.fusionPossible(f.data, pool) || MaterialRules.fusionPossible(f.data, java.util.stream.Stream.concat(
                                pool.stream(), com.ygocraft.cards.duea.DueaScriptsB.borrowable(ctx, f).stream().map(ctx::materialData)).toList()))).toList();
    }
}
