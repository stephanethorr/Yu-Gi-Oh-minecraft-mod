package com.ygocraft.cards.gaov;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.stream.Stream;

/** Galactic Overlord, lot F : Musto (DT06), les quatre Génies (YS12), Queen Dragun Djinn, Constellar Belt, Aquamirror Cycle. */
final class GaovScriptsF {
    private GaovScriptsF() {}

    static void register(CardScriptRegistry r) {
        // Musto, Oracle of Gusto — mélange 1 « Gusto » du Cimetière, annule les effets d'un monstre face recto.
        CardFilter inGrave = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && Filters.isArchetype(c, "Gusto");
        add(r, 9837195L, on("oracle", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.oneEach(inGrave, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);                // null : Jeton disparu
                    CardInstance g = a != null && a.zone() == ZoneType.GRAVEYARD ? a : b, f = g == a ? b : a;
                    if (g == null || !ctx.isStillValidTarget(g) || ctx.shuffleIntoDeckOf(g, g.owner) == null) return;
                    if (ctx.isStillValidTarget(f) && up(f)) {
                        int inc = f.incarnation();
                        ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c == f && c.incarnation() == inc);
                    }
                }));

        // Muzurhythm — un Xyz « Djinn » attaque : détachez, son ATK est doublée.
        add(r, 26563200L, on("strum", EffectType.QUICK).hardOncePerTurn().allowedInDamageStep()
                .condition(ctx -> up(ctx.source()) && ctx.state().battleStep() == BattleStep.DAMAGE && ctx.damageNotYetCalculated()
                        && ctx.attacker() != null && ctx.attacker().controller() == ctx.controller() && djinnXyz(ctx.attacker())
                        && ctx.attackTarget() != null)
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    CardInstance a = ctx.attacker();
                    if (a != null && up(a)) ctx.modifyStatsUntil(a, ctx.effectiveAtk(a), 0, EffectContext.Until.END_OF_TURN);
                }));

        // Temtempo — détachez : détache 1 Matériel adverse, vos « Djinn » Xyz gagnent 500 ATK.
        add(r, 52558805L, on("beat", EffectType.QUICK).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && isXyz(c) && ctx.overlayCount(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t) || !ctx.detachMaterials(t, 1)) return;
                    ctx.state().player(ctx.controller()).monsters().stream().filter(c -> up(c) && djinnXyz(c)).toList()
                            .forEach(c -> ctx.modifyStats(c, 500, 0));
                }));

        // Melomelody — détachez : un « Djinn » Xyz attaque deux fois ce tour.
        add(r, 88942504L, on("fanfare", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && djinnXyz(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int inc = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, (c2, c) -> c == t && c.incarnation() == inc);
                }));

        // Maestroke — détachez : met 1 monstre adverse en Défense face verso ; vos « Djinn » Xyz détachent à la place d'être détruits.
        add(r, 25341652L,
                on("symphony", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.position().isAttack() && !c.isToken()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                        }),
                on("encore", EffectType.CONTINUOUS).restriction(RestrictionKind.GRANTS_DETACH_INSTEAD,
                        (ctx, c) -> up(c) && c.controller() == ctx.controller() && djinnXyz(c) && ctx.overlayCount(c) > 0));

        // Queen Dragun Djinn — vos autres Dragons ne sont pas détruits au combat ; détachez : réanime un Dragon de Niveau 5+.
        add(r, 90726340L,
                on("aegis", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.DRAGON
                                && !Filters.hasName(c, "Queen Dragun Djinn")),
                on("summon", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON && ctx.level(c) >= 5 && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) {
                                CardInstance on = ctx.state().card(t.uid);
                                ctx.negateEffects(on);
                                ctx.forbidAttackUntilTurn(on, ctx.state().turnNumber());
                            }
                        }));

        // Constellar Belt — l'activation des effets des monstres LUMIÈRE ne peut pas être annulée.
        add(r, 86825483L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("belt", EffectType.CONTINUOUS).restriction(RestrictionKind.LIGHT_ACTIVATIONS_CANNOT_BE_NEGATED, (ctx, c) -> false));

        // Aquamirror Cycle — 1 de vos monstres EAU au Deck, 2 monstres EAU du Cimetière en main.
        CardFilter field = (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.hasAttribute(c, Attribute.WATER) && !c.isToken();
        CardFilter grave = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && ctx.hasAttribute(c, Attribute.WATER);
        add(r, 78910579L, on("activate", EffectType.CARD_ACTIVATION)
                .target(new Targeting(3, 3, field.or(grave), (ctx, s) -> s.stream().filter(c -> field.test(ctx, c)).count() == 1
                        && s.stream().filter(c -> grave.test(ctx, c)).count() == 2))
                .resolve(ctx -> {
                    CardInstance out = ctx.targets().stream().filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE).findFirst().orElse(null);
                    if (out == null || !ctx.isStillValidTarget(out) || ctx.shuffleIntoDeckOf(out, out.owner) == null) return;
                    ctx.targets().stream().filter(c -> c != null && c != out && ctx.isStillValidTarget(c)).toList().forEach(ctx::returnToHand);
                }));
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean isXyz(CardInstance c) { return c.data.isMonster() && c.data.monster().isXyz(); }

    private static boolean djinnXyz(CardInstance c) { return isXyz(c) && Filters.isArchetype(c, "Djinn"); }
}
