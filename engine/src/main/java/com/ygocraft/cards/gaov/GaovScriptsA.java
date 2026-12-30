package com.ygocraft.cards.gaov;

import com.ygocraft.cards.orcs.OrcsScriptsA;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.orcs.OrcsScriptsA.*;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Galactic Overlord, lot A : suite des Inzektor et les cartes autour. */
final class GaovScriptsA {
    private GaovScriptsA() {}

    private static List<CardInstance> setCards(EffectContext ctx) {
        return ctx.state().allCards().stream()
                .filter(c -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()).toList();
    }

    static void register(CardScriptRegistry r) {
        // Inzektor Firefly
        r.register(new SimpleScript(66066482L, effects(1, ownStats(),
                on("inz_look", TRIGGER).optional()
                        .when((ctx, e) -> monsterUp(ctx.source())
                                && e instanceof DuelEvent.Equipped q && q.monsterUid() == ctx.source().uid && inzektor(ctx.state().card(q.equipUid())))
                        .condition(ctx -> !setCards(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> set = setCards(ctx);
                            if (!set.isEmpty()) ctx.selectRevealed("ygocraft.select.look_at", set, 0, 1);
                        }).build())));

        // Inzektor Ladybug
        CardFilter myLevelled = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && c.data.monster().hasLevel();
        r.register(new SimpleScript(2461031L, effects(2, ownStats(),
                on("inz_level_up", IGNITION)
                        .condition(ctx -> holder(ctx) != null)
                        .cost(Cost.sending(Cost.of(ctx -> holder(ctx) != null, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .target(Targeting.exactly(1, myLevelled).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                            int n = 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.level_up",
                                    List.of("ygocraft.option.level_plus_1", "ygocraft.option.level_plus_2"));
                            ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER) + n);
                        }).build())));

        // Inzektor Earwig
        r.register(new SimpleScript(38450736L, effects(0, ownStats(),
                on("inz_parting", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> sentWhileEquipped(ctx, e)
                                && monsterUp(ctx.state().card(ctx.equipHolderWhenItLeftTheField(ctx.source()))))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.equipHolderWhenItLeftTheField(ctx.source()));
                            if (monsterUp(m)) ctx.modifyStatsUntil(m, 1000, 0, EffectContext.Until.END_OF_TURN);
                        }).build())));

        // Inzektor Giga-Cricket
        CardFilter insect = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c != ctx.source() && c.data.isMonster()
                && c.data.monster().race() == com.ygocraft.engine.card.MonsterRace.INSECT;
        r.register(SimpleScript.of(65844845L,
                on("grave_cricket", IGNITION).hardOncePerTurn()
                        .condition(ctx -> spellTrapRoom(ctx))
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> ctx.canBanishFromGraveyard() ? ctx.state().player(ctx.controller()).graveyard().stream()
                                        .filter(c -> insect.test(ctx, c)).toList() : List.of(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .target(Targeting.exactly(1, MY_INZEKTOR))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t) && t.isFaceUp() && spellTrapRoom(ctx))
                                ctx.equipMonster(ctx.source(), t);
                        }).build(),
                on("inz_original", CONTINUOUS).equippedOriginalStats(ctx -> 2000, null).build(),
                on("inz_pierce", CONTINUOUS).restriction(RestrictionKind.PIERCING, HOLDER).build()));

        // Inzektor Exa-Stag
        CardFilter theirs = (ctx, c) -> c.data.isMonster() && (c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                || c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent());
        r.register(SimpleScript.of(26211048L, exaStats(),
                on("exa_seize", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && spellTrapRoom(ctx))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, theirs))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source()) && spellTrapRoom(ctx) && ctx.isStillValidTarget(ctx.target(0)))
                                exaEquip(ctx, ctx.target(0));
                        }).build()));

        // Final Inzektion
        CardFilter myUp = (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.controller() && inzektor(c);
        r.register(SimpleScript.of(51549976L, on("activate", CARD_ACTIVATION).threatensMonsters().destroysSpellTraps(Condition.ALWAYS)
                .condition(ctx -> ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_field",
                        ctx -> ctx.state().allCards().stream().filter(c -> myUp.test(ctx, c)).toList(), 5,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> {
                    int foe = ctx.opponent();
                    ctx.destroyAll(ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == foe).toList());
                    ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, (c2, c) -> c2.state().phase() == Phase.BATTLE
                            && (c.zone() == ZoneType.HAND && c.controller() == foe || c.zone() == ZoneType.GRAVEYARD && c.owner == foe));
                }).build()));

        // Inzektor Crossbow - Zektarrow
        r.register(new SimpleScript(87047074L, equipSpell(500, 0,
                on("arrow", CONTINUOUS).restriction(RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_EFFECTS,
                        (ctx, c) -> ctx.equippedMonster(ctx.source()) == c).build())));

        // Zekt Conversion
        r.register(SimpleScript.of(74854609L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent() && ctx.attackTarget() != null
                        && MY_INZEKTOR.test(ctx, ctx.attackTarget()) && !ctx.attackTarget().isToken() && spellTrapRoom(ctx))
                .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.setCostValue(ctx.attackTarget().uid)))
                .target(Targeting.exactly(1, (ctx, c) -> ctx.attacker() == c))
                .resolve(ctx -> {
                    CardInstance foe = ctx.target(0), worn = ctx.state().card(ctx.costValue());
                    if (ctx.isStillValidTarget(foe) && monsterUp(foe) && worn != null && MY_INZEKTOR.test(ctx, worn)
                            && ctx.equipMonsterOnSide(worn, foe, ctx.controller())) ctx.takeControlBoundTo(foe, worn);
                }).build()));

        // Inzektor Gauntlet
        r.register(SimpleScript.of(259314L, trapEquip(0, 1000),
                on("gauntlet", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT,
                        (ctx, c) -> ctx.equippedMonster(ctx.source()) == c).build()));

        // Overlay Eater
        CardFilter myXyz = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && c.data.monster().isXyz();
        r.register(SimpleScript.of(81816475L, on("grave_eat", IGNITION)
                .condition(ctx -> !units(ctx, ctx.opponent()).isEmpty() && ctx.state().allCards().stream().anyMatch(c -> myXyz.test(ctx, c)))
                .cost(Cost.banishing(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    List<CardInstance> theirUnits = units(ctx, ctx.opponent());
                    List<CardInstance> mine = ctx.state().player(ctx.controller()).monsters().stream().filter(c -> myXyz.test(ctx, c)).toList();
                    if (theirUnits.isEmpty() || mine.isEmpty()) return;
                    CardInstance unit = ctx.select("ygocraft.select.detach_from_opponent", theirUnits, 1, 1).getFirst();
                    ctx.moveMaterial(ctx.select("ygocraft.select.attach_to", mine, 1, 1).getFirst(), unit);
                }).build()));

        // That Wacky Magic!
        r.register(SimpleScript.of(50427388L, on("activate", CARD_ACTIVATION).threatensMonsters()
                .condition(ctx -> !weakerThan(ctx, spells(ctx).size() * 300).isEmpty())
                .cost(Cost.of(ctx -> !spells(ctx).isEmpty() && ctx.canBanishFromGraveyard(), ctx -> {
                    List<CardInstance> all = spells(ctx);
                    ctx.setCostValue(all.size());
                    all.forEach(ctx::banish);
                }))
                .resolve(ctx -> ctx.destroyAll(weakerThan(ctx, ctx.costValue() * 300))).build()));

        // Flelf
        CardFilter levelled = (ctx, c) -> c.data.isMonster() && c.data.monster().hasLevel();
        r.register(SimpleScript.of(61807040L, on("flelf", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.reveal_cost",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> levelled.test(ctx, c)).toList(), 1,
                        (ctx, chosen) -> {
                            ctx.reveal(chosen.getFirst());
                            ctx.setCostValue(chosen.getFirst().data.monster().level());
                        }))
                .resolve(ctx -> {
                    if (monsterUp(ctx.source())) ctx.changeLevelThisTurn(ctx.source(), ctx.costValue());
                }).build()));

        // Overlay Owl
        r.register(SimpleScript.of(59644958L, on("owl", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && !allUnits(ctx).isEmpty())
                .cost(Cost.payLp(600))
                .resolve(ctx -> {
                    List<CardInstance> all = allUnits(ctx);
                    if (!all.isEmpty()) ctx.detachMaterial(ctx.select("ygocraft.select.detach", all, 1, 1).getFirst());
                }).build()));

        // Doom Donuts
        CardFilter zero = (ctx, c) -> monsterUp(c) && (ctx.originalAtk(c) == 0 || ctx.originalDef(c) == 0);
        r.register(SimpleScript.of(10389794L, OrcsScriptsA.on("flip", com.ygocraft.engine.effect.EffectType.FLIP).threatensMonsters()
                .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream().filter(c -> zero.test(ctx, c)).toList())).build()));
    }

    private static List<CardInstance> units(EffectContext ctx, int player) {
        return ctx.state().player(player).monsters().stream().flatMap(m -> m.overlayUnits().stream()).toList();
    }

    private static List<CardInstance> allUnits(EffectContext ctx) {
        return java.util.stream.Stream.concat(units(ctx, 0).stream(), units(ctx, 1).stream()).toList();
    }

    private static List<CardInstance> spells(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(ctx::isSpellCard).toList();
    }

    private static List<CardInstance> weakerThan(EffectContext ctx, int def) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(m -> m.isFaceUp() && ctx.effectiveDef(m) <= def).toList();
    }
}
