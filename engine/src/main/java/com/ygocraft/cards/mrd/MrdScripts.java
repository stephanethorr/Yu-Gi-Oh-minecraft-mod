package com.ygocraft.cards.mrd;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts de Metal Raiders (MRD). Les 15 Fusions n'ont pas besoin de script (matériels nommés dans les données).
 * Écrit par lots (voir docs/ROADMAP.md, étape 20) ; une carte n'est scriptée que si TOUT son texte est géré.
 *
 * <p>Lot A : attaquants directs, monstres « Attribut +500 / Attribut -400 », Tremendous Fire, Heavy Storm,
 * Block Attack, Soul Release, Magician of Faith, Mask of Darkness, Princess of Tsurugi, Mirror Force.</p>
 */
public final class MrdScripts {
    private MrdScripts() {}

    /** IDs des cartes à effet de MRD déjà scriptées (pour les tests et le suivi des lots). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        // --- « This monster can/may attack your opponent's Life Points directly. » ---------------------------
        for (long id : new long[]{98049915L /* Mystic Lamp */, 12472242L /* Leghul */, 58861941L /* Ooguchi */,
                32809211L /* Jinzo #7 */, 21347810L /* Rainbow Flower */, 5901497L /* Queen's Double */})
            add(r, SimpleScript.of(id, EffectDefinition.builder("direct", EffectType.CONTINUOUS)
                    .restriction(EffectParts.RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build()));

        // --- « All X monsters on the field gain 500 ATK, all Y monsters lose 400 ATK » (face recto) ----------
        add(r, attributeAuras(67629977L, Attribute.LIGHT, Attribute.DARK));    // Hoshiningen
        add(r, attributeAuras(8201910L, Attribute.WATER, Attribute.FIRE));     // Star Boy
        add(r, attributeAuras(7489323L, Attribute.EARTH, Attribute.WIND));     // Milus Radiant
        add(r, attributeAuras(68658728L, Attribute.FIRE, Attribute.WATER));    // Little Chimera
        add(r, attributeAuras(28470714L, Attribute.WIND, Attribute.EARTH));    // Bladefly
        add(r, attributeAuras(80741828L, Attribute.DARK, Attribute.LIGHT));    // Witch's Apprentice

        // --- Magies ---------------------------------------------------------------------------------------------
        // Tremendous Fire : Inflict 1000 damage to your opponent and 500 damage to yourself.
        add(r, spell(46918794L, Condition.ALWAYS, Targeting.NONE, ctx -> {
            ctx.inflictDamage(ctx.opponent(), 1000);
            ctx.inflictDamage(ctx.controller(), 500);
        }));
        // Heavy Storm : Destroy all Spell and Trap Cards on the field.
        add(r, spell(19613556L, ctx -> allSpellTraps(ctx).size() > 1, Targeting.NONE,
                ctx -> allSpellTraps(ctx).forEach(ctx::destroy)));
        // Block Attack : Target 1 face-up Attack Position monster your opponent controls ; change it to face-up Defense Position.
        add(r, spell(25880422L, Condition.ALWAYS,
                Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())
                        .and((ctx, c) -> c.position() == BattlePosition.FACE_UP_ATTACK)),
                ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.position() == BattlePosition.FACE_UP_ATTACK)
                        ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                }));
        // Soul Release : Target up to 5 cards in any GY(s) ; banish them.
        add(r, spell(5758500L, Condition.ALWAYS, Targeting.upTo(5, Filters.cardInGraveyard()),
                ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(ctx::banish)));

        // --- FLIP -------------------------------------------------------------------------------------------------
        // Magician of Faith — FLIP: Target 1 Spell in your GY ; add that target to your hand.
        add(r, flip(31560081L, Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou())
                .and((ctx, c) -> c.data.isSpell())), ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
        }));
        // Mask of Darkness — FLIP: Target 1 Trap in your GY ; add that target to your hand.
        add(r, flip(28933734L, Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou())
                .and((ctx, c) -> c.data.isTrap())), ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
        }));
        // Princess of Tsurugi — FLIP: Inflict 500 damage to your opponent for each Spell and Trap on their field.
        add(r, flip(51371017L, Targeting.NONE,
                ctx -> ctx.inflictDamage(ctx.opponent(), 500 * ctx.state().player(ctx.opponent()).spellTraps().size())));

        // --- Pièges -------------------------------------------------------------------------------------------------
        // Mirror Force : When an opponent's monster declares an attack: Destroy all your opponent's Attack Position monsters.
        add(r, SimpleScript.of(44095762L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(MrdScripts::opponentJustAttacked)
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream()
                        .filter(m -> m.position() != null && m.position().isAttack()).toList()
                        .forEach(ctx::destroy))
                .build()));
    }

    // =========================================================================== helpers

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }

    private static SimpleScript spell(long id, Condition cond, Targeting targeting, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(cond).target(targeting).resolve(res).build());
    }

    private static SimpleScript flip(long id, Targeting targeting, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("flip", EffectType.FLIP).target(targeting).resolve(res).build());
    }

    /** Monstre « tous les {@code up} gagnent 500 ATK, tous les {@code down} perdent 400 ATK » (tant qu'il est face recto). */
    private static SimpleScript attributeAuras(long id, Attribute up, Attribute down) {
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("aura_up", EffectType.CONTINUOUS)
                        .aura(new StatAura(Filters.faceUpMonster().and(Filters.attribute(up)), 500, 0)).build(),
                EffectDefinition.builder("aura_down", EffectType.CONTINUOUS)
                        .aura(new StatAura(Filters.faceUpMonster().and(Filters.attribute(down)), -400, 0)).build()));
    }

    private static List<CardInstance> allSpellTraps(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(ctx.state().player(0).spellTraps());
        out.addAll(ctx.state().player(1).spellTraps());
        return out;
    }

    /** Un monstre de l'adversaire vient de déclarer une attaque. */
    private static boolean opponentJustAttacked(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents()) {
            if (e instanceof DuelEvent.AttackDeclared a) {
                CardInstance attacker = ctx.state().card(a.attackerUid());
                if (attacker != null && attacker.controller() == ctx.opponent() && attacker.zone() == ZoneType.MONSTER_ZONE) return true;
            }
        }
        return false;
    }
}
