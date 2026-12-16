package com.ygocraft.cards.ast;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.ast.AstScripts.add;
import static com.ygocraft.cards.ast.AstScripts.faceUpOnField;
import static com.ygocraft.cards.ast.AstScripts.onlyOpponentCards;
import static com.ygocraft.cards.ast.AstScripts.phaseOf;

/**
 * AST, lot D : règles permanentes de monstres (protection d'attaque « tant qu'un autre … », ATK qui dépend du Terrain,
 * attaque directe / seconde attaque, dommages de combat doublés ou annulés). Primitives ajoutées au moteur :
 * {@code DOUBLE_DAMAGE_WHEN_ATTACKED} (Stone Statue) et {@code DOUBLE_DIRECT_ATTACK_DAMAGE} (Piranha Army).
 */
public final class AstScriptsD {
    private AstScriptsD() {}

    static void register(CardScriptRegistry r) {
        // Goblin King — While you control another Fiend-Type monster, this card cannot be attacked. The ATK and DEF of this card
        // are each equal to the number of Fiend-Type monsters on the field (excluding this card) x 1000.
        add(r, new SimpleScript(18590133L, List.of(
                protectedWhileAnother(MonsterRace.FIEND),
                EffectDefinition.builder("king", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 1000 * fiends(ctx), ctx -> 1000 * fiends(ctx)).build())));

        // Solar Flare Dragon — While you control another Pyro-Type monster, this card cannot be attacked. During each of your
        // End Phases: Inflict 500 damage to your opponent.
        add(r, new SimpleScript(45985838L, List.of(
                protectedWhileAnother(MonsterRace.PYRO),
                EffectDefinition.builder("flare", EffectType.TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> phaseOf(ctx, e, Phase.END, ctx.controller()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build())));

        // Theban Nightmare — Gains 1500 ATK while you have no cards in your hand nor in your Spell & Trap Zones.
        add(r, SimpleScript.of(51838385L, EffectDefinition.builder("nightmare", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                ctx -> ctx.state().player(ctx.controller()).hand().isEmpty() && ctx.state().player(ctx.controller()).spellTraps().isEmpty() ? 1500 : 0,
                ctx -> 0).build()));

        // Rocket Jumper — If the only cards on your opponent's side of the field are Defense Position monsters, this card can
        // attack your opponent's Life Points directly.
        add(r, SimpleScript.of(53890795L, EffectDefinition.builder("direct", EffectType.CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY,
                (ctx, c) -> c == ctx.source() && onlyOpponentCards(ctx, m -> m.zone() == ZoneType.MONSTER_ZONE && m.position().isDefense())).build()));

        // Mermaid Knight — While "Umi" is face-up on the field, this card can attack twice during the same Battle Phase.
        add(r, SimpleScript.of(24435369L, EffectDefinition.builder("twice", EffectType.CONTINUOUS).restriction(RestrictionKind.SECOND_ATTACK,
                (ctx, c) -> c == ctx.source() && ctx.umiOnField()).build()));

        // Arcane Archer of the Forest — While there is a Plant-Type monster on your side of the field, this card cannot be
        // attacked. By Tributing 1 Plant-Type monster on your side of the field, destroy 1 Spell or Trap Card on the field.
        add(r, new SimpleScript(55001420L, List.of(
                protectedWhileAnother(MonsterRace.PLANT),
                EffectDefinition.builder("arrow", EffectType.IGNITION)
                        .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> plants(ctx, null), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .condition(ctx -> faceUpOnField(ctx.source()))
                        .target(Targeting.exactly(1, Filters.spellTrapOnField())).destroysSpellTraps(ctx -> !ctx.targets().isEmpty())
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));

        // Soul-Absorbing Bone Tower — If you control another Zombie-Type monster, your opponent cannot target this card for
        // attacks. Each time a Zombie-Type monster(s) is Special Summoned: Send the top 2 cards of your opponent's Deck to the
        // Graveyard.
        add(r, new SimpleScript(63012333L, List.of(
                protectedWhileAnother(MonsterRace.ZOMBIE),
                EffectDefinition.builder("tower", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.Summoned s && s.type().isSpecial()
                                && ctx.state().card(s.uid()) != null && ctx.race(ctx.state().card(s.uid())) == MonsterRace.ZOMBIE)
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 2)).build())));

        // Gear Golem the Moving Fortress — Once per turn, during your Main Phase 1: You can pay 800 Life Points; this card can
        // attack your opponent directly this turn.
        add(r, SimpleScript.of(30190809L, EffectDefinition.builder("golem", EffectType.IGNITION).oncePerTurn().ignitionDuring(Phase.MAIN1)
                .condition(ctx -> faceUpOnField(ctx.source()))
                .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > 800, ctx -> ctx.payLifePoints(800)))
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c == c2.source())).build()));

        // Emissary of the Oasis — While a face-up Level 3 or lower Normal Monster is on your side of the field, your opponent
        // cannot select this card as an attack target. While this card is face-up on your side of the field, any Battle Damage
        // to the controller of this card from battle involving a Level 3 or lower Normal Monster becomes 0.
        add(r, new SimpleScript(6103294L, List.of(
                EffectDefinition.builder("shielded", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED,
                        (ctx, c) -> c == ctx.source() && !lowNormals(ctx).isEmpty()).build(),
                EffectDefinition.builder("peace", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES,
                        (ctx, c) -> c.controller() == ctx.controller() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                                && c.data.isNormalMonster() && ctx.level(c) <= 3).build())));

        // Piranha Army — The Battle Damage this card inflicts by attacking your opponent's Life Points directly is doubled.
        add(r, SimpleScript.of(50823978L, EffectDefinition.builder("piranha", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.DOUBLE_DIRECT_ATTACK_DAMAGE, Filters.self()).build()));

        // Stone Statue of the Aztecs — Double any Battle Damage your opponent takes when they attack this monster.
        add(r, SimpleScript.of(31812496L, EffectDefinition.builder("statue", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.DOUBLE_DAMAGE_WHEN_ATTACKED, Filters.self()).build()));

        // White Magician Pikeru — During your Standby Phase, increase your Life Points by 400 points for each monster on your
        // side of the field.
        add(r, SimpleScript.of(81383947L, EffectDefinition.builder("pikeru", EffectType.TRIGGER).recoversLp(DamageThreat.CONTROLLER)
                .when((ctx, e) -> phaseOf(ctx, e, Phase.STANDBY, ctx.controller()))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 400 * ctx.state().player(ctx.controller()).monsters().size())).build()));
    }

    // ------------------------------------------------------------------ aides

    /** « While you control another {@code race} monster, this card cannot be attacked. » */
    private static EffectDefinition protectedWhileAnother(MonsterRace race) {
        return EffectDefinition.builder("protected", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED,
                (ctx, c) -> c == ctx.source() && !plants(ctx, race).isEmpty()).build();
    }

    /** Vos autres monstres face recto du Type donné ({@code null} : Plante, pour le coût d'Arcane Archer : tous les Plantes, y compris elle). */
    private static List<CardInstance> plants(EffectContext ctx, MonsterRace race) {
        MonsterRace want = race == null ? MonsterRace.PLANT : race;
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m.isFaceUp() && (race == null || m != ctx.source()) && ctx.race(m) == want).toList();
    }

    private static int fiends(EffectContext ctx) {
        return (int) ctx.state().monstersOnField().stream().filter(m -> m != ctx.source() && m.isFaceUp() && ctx.race(m) == MonsterRace.FIEND).count();
    }

    private static List<CardInstance> lowNormals(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m.isFaceUp() && m.data.isNormalMonster() && ctx.level(m) <= 3).toList();
    }
}
