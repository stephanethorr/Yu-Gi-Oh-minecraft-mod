package com.ygocraft.cards.ast;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.ygocraft.cards.ast.AstScripts.add;
import static com.ygocraft.cards.ast.AstScripts.spell;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * AST, lot B : les cartes « Monstre Normal » (The Law of the Normal, Delta Attacker, Thousand Energy, Triangle Power) et
 * deux Équipements (Opti-Camouflage Armor, Sword of the Soul-Eater). Aide commune : {@link #yourNormals}.
 */
public final class AstScriptsB {
    private AstScriptsB() {}

    static void register(CardScriptRegistry r) {
        // The Law of the Normal — You can only activate this card while there are 5 face-up Level 2 or lower Normal Monsters on
        // your side of the field. Both players discard all cards in their hands, and destroy all cards on the field except
        // Level 2 or lower Normal Monsters.
        add(r, spell(66926224L, ctx -> yourNormals(ctx, 2).size() >= 5, Targeting.NONE, ctx -> {
            for (int p = 0; p < 2; p++) ctx.state().player(p).hand().forEach(ctx::discard);
            List<CardInstance> doomed = new ArrayList<>();
            for (int p = 0; p < 2; p++) {
                doomed.addAll(ctx.state().player(p).monsters().stream().filter(m -> !(m.isFaceUp() && m.isNormalMonster() && ctx.levelAtMost(m, 2))).toList());
                doomed.addAll(ctx.state().player(p).spellTraps());
                if (ctx.state().player(p).fieldZone() != null) doomed.add(ctx.state().player(p).fieldZone());
            }
            doomed.stream().filter(c -> c != ctx.source()).forEach(ctx::destroy);
        }).threatensMonsters("activate", EffectParts.MonsterThreat.ANY_MONSTER).makesDiscard("activate").destroysSpellTraps("activate", ctx -> true));

        // Delta Attacker — You can only activate this card while there are 3 Normal Monsters of the same name (except Tokens) on
        // your side of the field. The 3 Normal Monsters of the same name can attack your opponent's Life Points directly
        // during the turn this card is activated.
        add(r, spell(39719977L, ctx -> !triplets(ctx).isEmpty(), Targeting.NONE, ctx -> {
            Set<String> names = triplets(ctx).stream().map(m -> m.data.name()).collect(Collectors.toSet());
            if (names.isEmpty()) return;
            ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c.controller() == c2.controller()
                    && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && !c.isToken() && c.isNormalMonster() && names.contains(c.data.name()));
        }).destroysSpellTraps("activate", ctx -> true));

        // Thousand Energy — Increase the original ATK and DEF of all face-up Level 2 Normal Monsters (except Tokens) on your side
        // of the field by 1000 points until the End Phase. Destroy all Level 2 Normal Monsters on your side of the field during
        // the End Phase.
        add(r, boost(5703682L, 2, 1000));
        // Triangle Power — (même effet : Niveau 1, +2000).
        add(r, boost(32298781L, 1, 2000));

        // Opti-Camouflage Armor — You can only equip this card to a Level 1 monster. A monster equipped with this card can
        // attack your opponent's Life Points directly.
        add(r, new SimpleScript(44762290L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1,
                                (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.level(c) == 1))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                EffectDefinition.builder("direct", EffectType.CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build())));

        // Sword of the Soul-Eater — You can only equip this card to a Level 3 or lower Normal Monster on your side of the field.
        // When you activate this card, Tribute all Normal Monsters (except Tokens) on your side of the field, except the equipped
        // monster. Increase the ATK of the equipped monster by 1000 points for each Normal Monster that you Tributed.
        add(r, SimpleScript.of(5371656L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> yourNormals(ctx, 3).contains(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    List<CardInstance> others = ctx.state().player(ctx.controller()).monsters().stream()
                            .filter(m -> m != t && !m.isToken() && m.isNormalMonster() && m.isFaceUp()).toList();
                    others.forEach(ctx::tribute);
                    ctx.equip(ctx.source(), t, 1000 * (int) others.stream().filter(m -> m.zone() == ZoneType.GRAVEYARD).count(), 0);
                }).build()));
    }

    // ------------------------------------------------------------------ aides

    /** Vos monstres Normaux face recto (sans Jetons) de Niveau ≤ {@code maxLevel}. */
    static List<CardInstance> yourNormals(EffectContext ctx, int maxLevel) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m.isFaceUp() && !m.isToken() && m.isNormalMonster() && ctx.levelAtMost(m, maxLevel)).toList();
    }

    /** Vos monstres Normaux dont 3 portent le même nom. */
    private static List<CardInstance> triplets(EffectContext ctx) {
        List<CardInstance> normals = ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m.isFaceUp() && !m.isToken() && m.isNormalMonster()).toList();
        return normals.stream().filter(m -> normals.stream().filter(o -> o.data.name().equals(m.data.name())).count() >= 3).toList();
    }

    /** Thousand Energy / Triangle Power : bonus jusqu'à la End Phase, puis destruction de ces monstres pendant la End Phase. */
    private static SimpleScript boost(long id, int level, int bonus) {
        return spell(id, ctx -> !levelNormals(ctx, level).isEmpty(), Targeting.NONE, ctx -> {
            levelNormals(ctx, level).forEach(m -> ctx.modifyStatsUntil(m, bonus, bonus, EffectContext.Until.END_OF_TURN));
            ctx.atEndPhase(c2 -> c2.state().player(c2.controller()).monsters().stream()
                    .filter(m -> m.isNormalMonster() && c2.level(m) == level).toList().forEach(c2::destroy));
        });
    }

    private static List<CardInstance> levelNormals(EffectContext ctx, int level) {
        return yourNormals(ctx, level).stream().filter(m -> ctx.level(m) == level).toList();
    }
}
