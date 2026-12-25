package com.ygocraft.cards.special;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Juillet et août 2006 : Structure Deck Lord of the Storm, Ultimate Beginner's Pack, Sneak Peek POTD. */
final class SpecialScriptsV {
    private SpecialScriptsV() {}

    static void register(CardScriptRegistry r) {
        // Simorgh, Bird of Divinity — pas d'Invocation Spéciale, Sacrifices VENT ; dommages à chaque End Phase.
        r.register(SimpleScript.of(14989021L,
                rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("wind_tributes", RestrictionKind.TRIBUTES_MUST_MATCH, (ctx, c) -> ctx.hasAttribute(c, Attribute.WIND)),
                EffectDefinition.builder("storm", TRIGGER).inflictsDamage(EffectParts.DamageThreat.BOTH)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.source().isFaceUp()
                                && ctx.source().zone() == ZoneType.MONSTER_ZONE)
                        .resolve(ctx -> {
                            int player = ctx.state().turnPlayer();
                            int damage = 1000 - 500 * (int) ctx.state().player(player).spellTraps().stream().distinct().count();
                            if (damage > 0) ctx.inflictDamage(player, damage);
                        }).build()));

        // Sonic Shooter — attaque directe si la Zone Magie/Piège adverse est vide ; les dommages sont alors son ATK d'origine.
        r.register(SimpleScript.of(40384720L,
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source() && noBackrow(ctx)),
                rule("original_atk", RestrictionKind.DIRECT_ATTACK_DAMAGE_IS_ORIGINAL_ATK, (ctx, c) -> c == ctx.source()
                        && noBackrow(ctx) && !ctx.state().player(ctx.opponent()).monsters().isEmpty())));

        // Hysteric Party — Défaussez 1 carte ; toutes vos « Harpie Lady » du Cimetière, détruites quand cette carte part.
        r.register(SimpleScript.of(77778835L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                        .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !harpies(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!ctx.source().isFaceUp() || !ctx.source().zone().isOnField()) return;
                            List<CardInstance> found = harpies(ctx);
                            int room = (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
                            if (found.isEmpty() || room == 0) return;
                            if (found.size() > room) found = ctx.select("ygocraft.select.special_summon", found, room, room);
                            BattlePosition position = ctx.choosePosition(found.getFirst());
                            for (CardInstance c : found)
                                if (ctx.specialSummon(c, ctx.controller(), position))
                                    ctx.setCardCounter(c, "hysteric", ctx.source().uid + 1);
                        }).build(),
                EffectDefinition.builder("left", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from().isOnField() && !m.to().isOnField())
                        .resolve(ctx -> ctx.state().monstersOnField().stream()
                                .filter(m -> m.isFaceUp() && ctx.cardCounter(m, "hysteric") == ctx.source().uid + 1)
                                .toList().forEach(ctx::destroy)).build()));

        // Hidden Soldiers — l'adversaire Invoque Normalement ou par Flip : un monstre TÉNÈBRES de Niveau 4 ou moins de la main.
        r.register(SimpleScript.of(2047519L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s
                                && s.player() == ctx.opponent() && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE
                                || s.type() == SummonType.FLIP))
                                && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !soldiers(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = soldiers(ctx);
                            if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build()));
    }

    private static boolean noBackrow(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).spellTraps().stream().noneMatch(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE);
    }

    private static List<CardInstance> harpies(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isMonster() && Filters.hasName(c, "Harpie Lady") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> soldiers(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().levelAtMost(4) && ctx.hasAttribute(c, Attribute.DARK)
                        && ctx.canBeSpecialSummoned(c)).toList();
    }
}
