package com.ygocraft.cards.lob;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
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
import com.ygocraft.engine.summon.SummonType;

import java.util.Comparator;
import java.util.List;

import static com.ygocraft.engine.card.MonsterRace.*;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts des cartes à effet de « Legend of Blue Eyes White Dragon » (LOB).
 * Les 72 Monstres Normaux n'ont pas de script.
 *
 * <p>Convention : 1 méthode courte par carte, le commentaire reprend le texte PSCT en
 * séparant [condition] : [coût/cible] ; [résolution].</p>
 *
 * TODO(étape 2) : Polymerization (24094653), Swords of Revealing Light (72302403),
 * Dragon Capture Jar (50045299), Two-Pronged Attack (83887306), Exodia (33396948).
 */
public final class LobScripts {
    private LobScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        // --- Magies : dommages / LP / pioche --------------------------------------------
        r.register(spell(55144522L, Condition.ALWAYS.and(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 2),
                Targeting.NONE, ctx -> ctx.draw(ctx.controller(), 2)));                       // Pot of Greed
        r.register(burn(46130346L, 500));   // Hinotama
        r.register(burn(76103675L, 200));   // Sparks
        r.register(burn(73134081L, 600));   // Final Flame
        r.register(heal(11868825L, 600));   // Goblin's Secret Remedy
        r.register(heal(38199696L, 500));   // Red Medicine

        // --- Magies : destruction ---------------------------------------------------------
        // Dark Hole : Destroy all monsters on the field.
        r.register(spell(53129443L, ctx -> !ctx.state().monstersOnField().isEmpty(), Targeting.NONE,
                ctx -> ctx.state().monstersOnField().forEach(ctx::destroy)));
        // Raigeki : Destroy all monsters your opponent controls.
        r.register(spell(12580477L, ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty(), Targeting.NONE,
                ctx -> ctx.state().player(ctx.opponent()).monsters().forEach(ctx::destroy)));
        // Fissure : Destroy the 1 face-up monster your opponent controls that has the lowest ATK.
        r.register(spell(66788016L, ctx -> !opponentFaceUpMonsters(ctx).isEmpty(), Targeting.NONE,
                ctx -> opponentFaceUpMonsters(ctx).stream()
                        .min(Comparator.comparingInt(ctx::effectiveAtk))   // TODO : choix du joueur si égalité
                        .ifPresent(ctx::destroy)));
        // Remove Trap : Target 1 face-up Trap on the field ; destroy it.
        r.register(spell(51482758L, Condition.ALWAYS, Targeting.exactly(1, Filters.faceUpTrap()),
                ctx -> destroyIfValid(ctx, ctx.target(0))));

        // --- Magies : ciblage divers -------------------------------------------------------
        // Monster Reborn : Target 1 monster in either GY ; Special Summon it.
        r.register(spell(83764718L, ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0,
                Targeting.exactly(1, Filters.monsterInGraveyard()),
                ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }));
        // Stop Defense : Target 1 Defense Position monster your opponent controls ; change it to Attack Position.
        r.register(spell(63102017L, Condition.ALWAYS,
                Targeting.exactly(1, Filters.defensePosition().and(Filters.controlledByOpponent())),
                ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                }));
        // Gravedigger Ghoul : Target up to 2 monsters in your opponent's GY ; banish them.
        r.register(spell(82542267L, Condition.ALWAYS,
                Targeting.upTo(2, Filters.monsterInGraveyard().and(Filters.ownedByOpponent())),
                ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(ctx::banish)));

        // --- Magies d'Équipement (+300 ATK/DEF à un Type) ---------------------------------
        r.register(equip(46009906L, BEAST));          // Beast Fangs
        r.register(equip(91595718L, SPELLCASTER));    // Book of Secret Arts
        r.register(equip(4614116L, FIEND));           // Dark Energy
        r.register(equip(1435851L, DRAGON));          // Dragon Treasure
        r.register(equip(37820550L, THUNDER));        // Electro-Whip
        r.register(equip(98252586L, WINGED_BEAST));   // Follow Wind
        r.register(equip(77007920L, INSECT));         // Laser Cannon Armor
        r.register(equip(61854111L, WARRIOR));        // Legendary Sword
        r.register(equip(25769732L, MACHINE));        // Machine Conversion Factory
        r.register(equip(36607978L, BEAST_WARRIOR));  // Mystical Moon
        r.register(equip(77027445L, AQUA));           // Power of Kaishin
        r.register(equip(51267887L, DINOSAUR));       // Raise Body Heat
        r.register(equip(1557499L, FAIRY));           // Silver Bow and Arrow
        r.register(equip(39774685L, PLANT));          // Vile Germs
        r.register(equip(15052462L, ZOMBIE));         // Violet Crystal

        // --- Magies de Terrain (effets continus) -------------------------------------------
        r.register(field(87430998L, aura(200, INSECT, BEAST, PLANT, BEAST_WARRIOR)));                  // Forest
        r.register(field(50913601L, aura(200, DRAGON, WINGED_BEAST, THUNDER)));                         // Mountain
        r.register(field(86318356L, aura(200, WARRIOR, BEAST_WARRIOR)));                                // Sogen
        r.register(field(23424603L, aura(200, DINOSAUR, ZOMBIE, ROCK)));                                // Wasteland
        r.register(field(59197169L, aura(200, FIEND, SPELLCASTER), aura(-200, FAIRY)));                 // Yami
        r.register(field(22702055L, aura(200, FISH, SEA_SERPENT, THUNDER, AQUA), aura(-200, MACHINE, PYRO))); // Umi

        // --- Monstres FLIP -------------------------------------------------------------------
        // Man-Eater Bug — FLIP: Target 1 monster on the field ; destroy it.
        r.register(flip(54652250L, Targeting.exactly(1, Filters.monsterOnField()), ctx -> destroyIfValid(ctx, ctx.target(0))));
        // Hane-Hane — FLIP: Target 1 monster on the field ; return it to the hand.
        r.register(flip(7089711L, Targeting.exactly(1, Filters.monsterOnField()), ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
        }));
        // Armed Ninja — FLIP: Target 1 Spell on the field ; destroy it (si posée : révélée, détruite seulement si Magie).
        r.register(flip(9076207L, Targeting.exactly(1, Filters.setOrFaceUpSpell()), ctx -> {
            CardInstance t = ctx.target(0);
            if (ctx.isStillValidTarget(t) && t.data.isSpell()) ctx.destroy(t);
        }));
        // Reaper of the Cards — FLIP: Target 1 Trap on the field ; destroy it (même logique de révélation).
        r.register(flip(33066139L, Targeting.exactly(1, Filters.setOrFaceUpTrap()), ctx -> {
            CardInstance t = ctx.target(0);
            if (ctx.isStillValidTarget(t) && t.data.isTrap()) ctx.destroy(t);
        }));

        // --- Pièges -------------------------------------------------------------------------
        // Trap Hole : When your opponent Normal or Flip Summons 1 monster with 1000 or more ATK:
        //             Target that monster ; destroy that target.
        r.register(SimpleScript.of(4206964L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> trapHoleTarget(ctx) != null)
                .target(Targeting.exactly(1, (ctx, c) -> c == trapHoleTarget(ctx)))
                .resolve(ctx -> destroyIfValid(ctx, ctx.target(0)))
                .build()));
    }

    // =========================================================================== helpers

    private static SimpleScript spell(long id, Condition cond, Targeting targeting,
                                      com.ygocraft.engine.effect.EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(cond).target(targeting).resolve(res).build());
    }

    private static SimpleScript burn(long id, int amount) {
        return spell(id, Condition.ALWAYS, Targeting.NONE, ctx -> ctx.inflictDamage(ctx.opponent(), amount));
    }

    private static SimpleScript heal(long id, int amount) {
        return spell(id, Condition.ALWAYS, Targeting.NONE, ctx -> ctx.gainLifePoints(ctx.controller(), amount));
    }

    /** Équipement : cible 1 monstre face recto du Type ; s'équipe et donne +300 ATK/DEF. */
    private static SimpleScript equip(long id, MonsterRace race) {
        return spell(id, Condition.ALWAYS, Targeting.exactly(1, Filters.faceUpMonster().and(Filters.race(race))),
                ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 300, 300);
                });
    }

    private static StatAura aura(int amount, MonsterRace first, MonsterRace... more) {
        return new StatAura(Filters.faceUpMonster().and(Filters.race(first, more)), amount, amount);
    }

    private static SimpleScript field(long id, StatAura... auras) {
        List<EffectDefinition> effects = new java.util.ArrayList<>();
        effects.add(EffectDefinition.builder("activate", CARD_ACTIVATION).build());
        for (int i = 0; i < auras.length; i++)
            effects.add(EffectDefinition.builder("aura" + i, EffectType.CONTINUOUS).aura(auras[i]).build());
        return new SimpleScript(id, effects);
    }

    private static SimpleScript flip(long id, Targeting targeting, com.ygocraft.engine.effect.EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("flip", EffectType.FLIP)
                .target(targeting).resolve(res).build());
    }

    private static void destroyIfValid(EffectContext ctx, CardInstance t) {
        if (ctx.isStillValidTarget(t)) ctx.destroy(t);
    }

    private static List<CardInstance> opponentFaceUpMonsters(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList();
    }

    /** Monstre que l'adversaire vient d'Invoquer Normalement/par Flip avec 1000+ ATK, sinon null. */
    private static CardInstance trapHoleTarget(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents()) {
            if (e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                    && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP)) {
                CardInstance c = ctx.state().card(s.uid());
                if (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.effectiveAtk(c) >= 1000) return c;
            }
        }
        return null;
    }
}
