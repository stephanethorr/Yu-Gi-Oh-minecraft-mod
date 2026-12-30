package com.ygocraft.cards.genf;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Generation Force, lot B. */
final class GenfScriptsB {
    private GenfScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Gem-Elephant
        add(r, 19019586L,
                on("bounce", IGNITION).condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.returnToHand(ctx.source()); }),
                on("harden", QUICK).allowedInDamageStep()
                        .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION && up(ctx.source())
                                && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_grave", ctx -> me(ctx).hand().stream().filter(CardInstance::isNormalMonster).toList(), 1,
                                (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 0, 1000); }));

        // Laval Magma Cannoneer — jusqu'à 2 fois par tour.
        add(r, 46404281L, on("cannon", IGNITION).inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("cannon2"))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_grave", ctx -> me(ctx).hand().stream()
                        .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE)).toList(), 1, (ctx, l) -> {
                    ctx.markUsedThisTurn(ctx.usedThisTurn("cannon1") ? "cannon2" : "cannon1");
                    ctx.sendToGraveyard(l.getFirst());
                })))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)));

        // Gishki Diviner — nom déclaré à l'activation, comme Archfiend's Oath.
        add(r, 72403299L, on("divine", IGNITION).oncePerTurn()
                .cost(MfcScripts.declareName(Cost.NONE))
                .condition(ctx -> !me(ctx).deck().isEmpty() && !ctx.allCardNames().isEmpty())
                .resolve(ctx -> {
                    var all = ctx.allCardNames();
                    if (all.isEmpty() || me(ctx).deck().isEmpty()) return;
                    CardInstance top = me(ctx).deck().getFirst();
                    ctx.reveal(top);
                    if (top.data.name().equals(all.get(ctx.costValue()).name())) ctx.returnToHand(top);
                }));

        // Gusto Codor
        add(r, 9897998L, on("call", TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                        && c.owner == ctx.opponent() && c.zone() == ZoneType.GRAVEYARD))
                .condition(ctx -> room(ctx) && me(ctx).deck().stream().anyMatch(c -> gustoRecruit(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> gustoRecruit(ctx, c)).toList();
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Vylon Filament
        CardFilter vylon = Filters.faceUpMonster().and((ctx, c) -> Filters.isArchetype(c, "Vylon"));
        r.register(new SimpleScript(90592429L, List.of(
                MrdScripts.equipActivation(vylon, 0, 0), LobScripts.equipOnlyTo(vylon),
                on("silence", CONTINUOUS).restriction(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> c.controller() == ctx.opponent()
                        && (c.data.isSpell() || c.data.isTrap()) && ctx.attacker() != null
                        && ctx.attacker() == ctx.equippedMonster(ctx.source())).build(),
                on("thread", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(GenfScriptsB::vylonSpell))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(GenfScriptsB::vylonSpell).toList();
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build())));

        // Burgeoning Whirlflame
        add(r, 86690572L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> MrdScripts.cardActivationBelow(ctx, false, true))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_grave", ctx -> me(ctx).hand().stream()
                                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Laval")).toList(), 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())),
                on("grave_rekindle", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard())
                        .cost(Cost.choose("ygocraft.select.banish_from_grave", ctx -> me(ctx).graveyard().stream()
                                .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE)).toList(), 2,
                                (ctx, l) -> l.forEach(ctx::banish)))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }));

        // Steelswarm Roach
        add(r, 37926346L, on("deny", QUICK).threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> up(ctx.source()) && ctx.respondingTo() == null && !bigSummons(ctx).isEmpty())
                .cost(Cost.detach(1))
                .resolve(ctx -> bigSummons(ctx).forEach(ctx::negateSummon)));
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean gustoRecruit(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.hasAttribute(c, Attribute.WIND) && ctx.race(c) == MonsterRace.PSYCHIC
                && c.data.monster().def() <= 1500 && ctx.canBeSpecialSummoned(c);
    }

    private static boolean vylonSpell(CardInstance c) { return c.data.isSpell() && Filters.isArchetype(c, "Vylon"); }

    private static List<CardInstance> bigSummons(EffectContext ctx) {
        return List.copyOf(ctx.beingSummoned()).stream()
                .filter(c -> !ctx.beingNormalSummoned(c) && c.data.monster().hasLevel() && !ctx.levelAtMost(c, 4)).toList();
    }
}
