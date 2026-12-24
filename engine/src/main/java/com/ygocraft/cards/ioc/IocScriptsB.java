package com.ygocraft.cards.ioc;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;

/**
 * IOC, lot B (24h-2) : combat et restrictions de monstres — perforation, attaque directe, 2e attaque, protections « tant
 * qu'Umi est face recto », et les monstres qui agissent « à la fin de la Damage Step » sur leur adversaire de combat
 * (Getsu Fuhma, Ryu Kokki, Hyper Hammerhead, Prickle Fairy : aide {@link #afterBattle}).
 */
public final class IocScriptsB {
    private IocScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Enraged Battle Ox — If a Beast, Beast-Warrior, or Winged Beast-Type monster you control attacks a Defense Position
        // monster, inflict piercing battle damage to your opponent.
        add(r, SimpleScript.of(76909279L, EffectDefinition.builder("pierce", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING,
                (ctx, c) -> c.controller() == ctx.controller() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && (ctx.race(c) == MonsterRace.BEAST || ctx.race(c) == MonsterRace.BEAST_WARRIOR
                        || ctx.race(c) == MonsterRace.WINGED_BEAST)).build()));

        // Dark Driceratops — If this card attacks a Defense Position monster, inflict piercing battle damage.
        add(r, SimpleScript.of(65287621L, EffectDefinition.builder("pierce", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.PIERCING, Filters.self()).build()));

        // Black Tyranno — If the only cards your opponent controls are Defense Position monsters, this card can attack directly.
        add(r, SimpleScript.of(38670435L, EffectDefinition.builder("direct", EffectType.CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY,
                (ctx, c) -> c == ctx.source() && onlyOpponentCards(ctx, m -> m.zone() == ZoneType.MONSTER_ZONE && m.position().isDefense())).build()));

        // Drillago — If the only cards your opponent controls are face-up monsters with 1600 or more ATK, this card can attack directly.
        add(r, SimpleScript.of(99050989L, EffectDefinition.builder("direct", EffectType.CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY,
                (ctx, c) -> c == ctx.source() && onlyOpponentCards(ctx, m -> m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp()
                        && ctx.effectiveAtk(m) >= 1600)).build()));

        // Amphibious Bugroth MK-3 — While "Umi" is face-up on the field, this card can attack your opponent's Life Points directly.
        add(r, SimpleScript.of(64342551L, EffectDefinition.builder("direct", EffectType.CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY,
                (ctx, c) -> c == ctx.source() && umiFaceUp(ctx)).build()));

        // Torpedo Fish / Cannonball Spear Shellfish — While "Umi" is face-up on the field, this card is unaffected by any Spell Cards.
        for (long id : new long[]{90337190L, 95614612L})
            add(r, SimpleScript.of(id, EffectDefinition.builder("umi", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_SPELLS,
                    (ctx, c) -> c == ctx.source() && umiFaceUp(ctx)).build()));

        // Mataza the Zapper — This card can make a second attack during each Battle Phase. Control of this face-up card on
        // the field cannot switch.
        add(r, new SimpleScript(22609617L, List.of(
                EffectDefinition.builder("second_attack", EffectType.CONTINUOUS).restriction(RestrictionKind.SECOND_ATTACK, Filters.self()).build(),
                EffectDefinition.builder("loyal", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROL_LOCKED, Filters.self()).build())));

        // Berserk Gorilla — If this card is in face-up Defense Position, destroy this card. This card must attack if able.
        add(r, new SimpleScript(39168895L, List.of(
                EffectDefinition.builder("must_attack", EffectType.CONTINUOUS).restriction(RestrictionKind.MUST_ATTACK, Filters.self()).build(),
                EffectDefinition.builder("defense", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS,
                        (ctx, c) -> ctx.source().position() != BattlePosition.FACE_UP_DEFENSE).build())));

        // Des Kangaroo — If the ATK of a monster that attacks this monster in Defense Position is lower than the DEF of this
        // card, destroy the attacking monster. (Damage calculation is applied normally.)
        add(r, SimpleScript.of(78613627L, EffectDefinition.builder("kangaroo", EffectType.CONTINUOUS)
                .afterBeingAttacked((ctx, atk) -> {
                    if (atk.zone() == ZoneType.MONSTER_ZONE && ctx.source().position().isDefense()
                            && ctx.effectiveAtk(atk) < ctx.effectiveDef(ctx.source())) ctx.destroy(atk);
                }).build()));

        // Invader of Darkness — Your opponent cannot activate Quick-Play Spell Cards.
        add(r, SimpleScript.of(56647086L, EffectDefinition.builder("quick", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ACTIVATED,
                (ctx, c) -> c.controller() == ctx.opponent() && c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.QUICK_PLAY).build()));

        // Getsu Fuhma — If this card battles a Fiend or Zombie-Type monster, destroy that monster at the end of the Damage Step.
        add(r, afterBattle(21887179L, "fuhma", (ctx, foe) -> ctx.race(foe) == MonsterRace.FIEND || ctx.race(foe) == MonsterRace.ZOMBIE,
                (ctx, foe) -> ctx.destroy(foe)));

        // Ryu Kokki — At the end of the Damage Step, if this card battled a Warrior or Spellcaster-Type monster: Destroy that monster.
        add(r, afterBattle(57281778L, "kokki", (ctx, foe) -> ctx.race(foe) == MonsterRace.WARRIOR || ctx.race(foe) == MonsterRace.SPELLCASTER,
                (ctx, foe) -> ctx.destroy(foe)));

        // Hyper Hammerhead — At the end of the Damage Step, if an opponent's monster that battled this card is not destroyed:
        // Return that opponent's monster to the hand.
        add(r, afterBattle(2671330L, "hammerhead", (ctx, foe) -> foe.controller() == ctx.opponent(), (ctx, foe) -> ctx.returnToHand(foe)));

        // Prickle Fairy — Your opponent cannot attack Insect monsters. If this card battled a monster, at the end of the
        // Damage Step: Change that monster to Defense Position.
        List<EffectDefinition> prickle = new java.util.ArrayList<>(List.of(EffectDefinition.builder("insects", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> c.controller() == ctx.controller()
                        && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.race(c) == MonsterRace.INSECT).build()));
        prickle.addAll(afterBattle(91559748L, "prickle", (ctx, foe) -> foe.position() == BattlePosition.FACE_UP_ATTACK,
                (ctx, foe) -> ctx.changePosition(foe, BattlePosition.FACE_UP_DEFENSE)).effects());
        add(r, new SimpleScript(91559748L, prickle));
    }

    // ------------------------------------------------------------------ aides

    /**
     * « À la fin de la Damage Step, si cette carte a combattu un monstre (qui convient) : … ». Le moteur détruit les monstres
     * avant de relever les déclencheurs : l'adversaire de combat est donc retenu à la déclaration d'attaque, puis relu
     * (seulement s'il est encore sur le Terrain) à la fin du calcul des dommages.
     */
    public static SimpleScript afterBattle(long cardId, String key, BiPredicate<EffectContext, CardInstance> foeFilter,
                                    BiConsumer<EffectContext, CardInstance> action) {
        return new SimpleScript(cardId, List.of(
                EffectDefinition.builder(key + "_track", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    int foe = a.attackerUid() == ctx.source().uid ? a.targetUid() : a.targetUid() == ctx.source().uid ? a.attackerUid() : 0;
                    ctx.setCardCounter(ctx.source(), key, Math.max(foe, 0));
                })).build(),
                EffectDefinition.builder(key, EffectType.TRIGGER).canMissTiming().allowedInDamageStep()
                        .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && foeOf(ctx, key, foeFilter) != null)
                        .resolve(ctx -> {
                            CardInstance foe = foeOf(ctx, key, foeFilter);
                            ctx.setCardCounter(ctx.source(), key, 0);
                            if (foe != null) action.accept(ctx, foe);
                        }).build()));
    }

    private static CardInstance foeOf(EffectContext ctx, String key, BiPredicate<EffectContext, CardInstance> filter) {
        int uid = ctx.cardCounter(ctx.source(), key);
        CardInstance foe = uid > 0 ? ctx.state().card(uid) : null;
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE && foe.isFaceUp() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                && ctx.source().isFaceUp() && filter.test(ctx, foe) ? foe : null;
    }

    /** Toutes les cartes que l'adversaire contrôle sur le Terrain vérifient {@code test} (et il en a au moins une). */
    private static boolean onlyOpponentCards(EffectContext ctx, java.util.function.Predicate<CardInstance> test) {
        List<CardInstance> cards = ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList();
        return !cards.isEmpty() && cards.stream().allMatch(test);
    }

    private static boolean umiFaceUp(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.isFaceUp() && com.ygocraft.engine.effect.Filters.nameOf(c).equals("Umi"));
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        IocScripts.SCRIPTED.add(s.cardId());
    }
}
