package com.ygocraft.cards.anpr;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Ancient Prophecy, lot C. */
final class AnprScriptsC {
    private AnprScriptsC() {}

    private static final String CORE = "Iron Core of Koa'ki Meiru";

    static void register(CardScriptRegistry r) {
        // Beast Machine King Barbaros Ür — bannissez 1 Machine et 1 Bête-Guerrier (main, Terrain, Cimetière) ;
        // l'adversaire ne subit aucun dommage de ses combats.
        add(r, 19028307L,
                on("procedure", CONTINUOUS).alsoBanishingEachProcedure(
                        (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.MACHINE,
                        (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.BEAST_WARRIOR),
                on("anywhere", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_BANISHES_HAND_FIELD_GRAVEYARD, Filters.self()),
                on("harmless", CONTINUOUS).restriction(RestrictionKind.OPPONENT_TAKES_NO_DAMAGE_FROM, Filters.self()));

        // Kuribon — attaqué : aucun dommage, l'adversaire gagne l'ATK de l'attaquant, Kuribon revient en main.
        add(r, 47432275L, on("bounce", QUICK).allowedInDamageStep().recoversLp(DamageThreat.OPPONENT)
                .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION
                        && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.attackTarget() == ctx.source()
                        && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent())
                .resolve(ctx -> {
                    CardInstance attacker = ctx.attacker();
                    ctx.preventBattleDamage(ctx.controller());
                    if (attacker != null && attacker.zone() == ZoneType.MONSTER_ZONE)
                        ctx.gainLifePoints(ctx.opponent(), ctx.effectiveAtk(attacker));
                    if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.returnToHand(ctx.source());
                }));

        // Sunlight Unicorn — excave 1 carte : Magie d'Équipement en main, sinon sous le Deck.
        add(r, 10321588L, on("excavate", IGNITION).oncePerTurn()
                .condition(ctx -> !me(ctx).deck().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> top = ctx.excavate(ctx.controller(), 1);
                    if (top.isEmpty()) return;
                    CardInstance c = top.getFirst();
                    if (c.data.isSpell() && c.data.spellType() == SpellType.EQUIP) ctx.returnToHand(c);
                    else ctx.sendToDeckBottom(c);
                }));

        // Psychic Emperor — Invoqué Normalement ou Spécialement : 500 LP par monstre Psychique au Cimetière.
        add(r, 77600660L, on("heal", TRIGGER).recoversLp(DamageThreat.CONTROLLER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP
                        && s.type() != SummonType.SET && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                .resolve(ctx -> {
                    int n = (int) me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC).count();
                    if (n > 0) ctx.gainLifePoints(ctx.controller(), 500 * n);
                }));

        // Pixie Ring — 2 monstres ou plus en Attaque : ceux à la plus basse ATK ne peuvent pas être attaqués.
        add(r, 46502013L, activation(),
                on("ring", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> {
                    List<CardInstance> mine = me(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList();
                    return mine.contains(c) && mine.stream().filter(m -> m.position().isAttack()).count() >= 2
                            && mine.stream().allMatch(m -> ctx.effectiveAtk(c) <= ctx.effectiveAtk(m));
                }));

        // Core Compression — révélez « Iron Core », défaussez 1 monstre « Koa'ki Meiru » : piochez 2.
        add(r, 13997673L, activation().drawsCards()
                .condition(ctx -> core(ctx) != null && me(ctx).deck().size() >= 2)
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream()
                        .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Koa'ki Meiru")).toList(), 1, (ctx, chosen) -> {
                    ctx.reveal(core(ctx));
                    chosen.forEach(ctx::discard);
                }))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // Solidarity — un seul Type d'origine au Cimetière : vos monstres de ce Type gagnent 800 ATK.
        add(r, 86780027L, activation(),
                on("unity", CONTINUOUS).scalingAura((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && c.controller() == ctx.controller() && ctx.race(c) == onlyType(ctx), ctx -> 800, ctx -> 0));
    }

    private static CardInstance core(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> Filters.hasName(c, CORE)).findFirst().orElse(null);
    }

    private static MonsterRace onlyType(EffectContext ctx) {
        List<MonsterRace> types = me(ctx).graveyard().stream().filter(c -> c.data.isMonster()).map(c -> c.data.monster().race())
                .distinct().toList();
        return types.size() == 1 ? types.getFirst() : null;
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder activation() { return on("activate", CARD_ACTIVATION); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static com.ygocraft.engine.state.PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
}
