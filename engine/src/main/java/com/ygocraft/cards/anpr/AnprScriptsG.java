package com.ygocraft.cards.anpr;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.rds.RdsScriptsB;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Ancient Prophecy, lot G. */
final class AnprScriptsG {
    private AnprScriptsG() {}

    static void register(CardScriptRegistry r) {
        monsters(r);
        spells(r);
    }

    private static EffectDefinition rule(String key, RestrictionKind kind, EffectParts.CardFilter affected) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, affected).build();
    }

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static void monsters(CardScriptRegistry r) {
        // Sauropod Brachion — pas d'Invocation Spéciale du Deck ; 1 Dinosaure suffit ; se retourne ; à l'Invocation Flip, tous les autres.
        r.register(SimpleScript.of(41753322L,
                rule("no_deck", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_DECK, Filters.self()),
                rule("one", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> ctx.race(c) == MonsterRace.DINOSAUR),
                rule("double", RestrictionKind.DOUBLE_DAMAGE_WHEN_ATTACKED, Filters.self()),
                EffectDefinition.builder("hide", IGNITION).oncePerTurn()
                        .condition(ctx -> faceUp(ctx.source()) && ctx.faceDownAllowed())
                        .resolve(ctx -> {
                            if (faceUp(ctx.source()) && ctx.faceDownAllowed()) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE);
                        }).build(),
                EffectDefinition.builder("flip_all", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP)
                        .resolve(ctx -> {
                            if (!ctx.faceDownAllowed()) return;
                            for (CardInstance c : ctx.state().monstersOnField())
                                if (c != ctx.source() && c.isFaceUp()) ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE);
                        }).build()));

        // Kasha — Invoqué par 2 Zombies ; mélange tous les autres monstres ; +1000 ATK par Zombie face recto parti.
        r.register(SimpleScript.of(52512994L,
                EffectDefinition.builder("sealed", CONTINUOUS).summonProcedure((ctx, mats) -> mats.isEmpty()
                        && ctx.state().player(ctx.controller()).monsters().stream().filter(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.ZOMBIE).count() >= 2).build(),
                EffectDefinition.builder("sweep", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .resolve(ctx -> {
                            List<CardInstance> others = new ArrayList<>(ctx.state().monstersOnField());
                            others.remove(ctx.source());
                            List<CardInstance> zombies = others.stream()
                                    .filter(c -> c.isFaceUp() && !c.isToken() && c.data.monster().race() == MonsterRace.ZOMBIE).toList();
                            int n = 0;
                            for (CardInstance c : others) {
                                CardInstance moved = ctx.shuffleIntoDeckOf(c, c.owner);
                                if (zombies.contains(c) && (moved != null || c.zone() == ZoneType.EXTRA_DECK)) n++;
                            }
                            if (faceUp(ctx.source())) ctx.modifyStats(ctx.source(), 1000 * n, 0);
                        }).build()));

        // White Night Dragon — annule la Magie/le Piège qui le cible (obligatoire) ; détourne une attaque sur un autre monstre.
        r.register(SimpleScript.of(79473793L,
                EffectDefinition.builder("must", CONTINUOUS).restriction(RestrictionKind.MANDATORY_CHAIN_RESPONSE, Filters.self()).build(),
                EffectDefinition.builder("negate_targeting", QUICK).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> faceUp(ctx.source()) && spellTrapTargeting(ctx, ctx.source()))
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build(),
                EffectDefinition.builder("retarget", QUICK).optional()
                        .condition(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            return faceUp(ctx.source()) && t != null && t != ctx.source() && t.isFaceUp() && t.controller() == ctx.controller()
                                    && ctx.attacker() != null && ctx.canRetargetAttack(ctx.source());
                        })
                        .cost(Cost.choose("ygocraft.select.send_graveyard", ctx -> ctx.state().player(ctx.controller()).spellTraps(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.retargetAttack(ctx.source()); }).build()));

        // Jester Confit — 1 seul ; depuis la main en Attaque ; à la prochaine End Phase adverse, lui et 1 monstre adverse en main.
        r.register(SimpleScript.of(8487449L,
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, Filters.self()),
                EffectDefinition.builder("hand_summon", CONTINUOUS).handSpecialSummonInAttack(ctx -> true).build(),
                EffectDefinition.builder("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.setCardCounter(ctx.source(), "confit", ctx.state().turnNumber());
                }).build(),
                EffectDefinition.builder("bounce", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.timing() == null
                                && faceUp(ctx.source()) && ctx.state().turnPlayer() != ctx.controller()
                                && ctx.cardCounter(ctx.source(), "confit") > 0
                                && ctx.state().turnNumber() == ctx.cardCounter(ctx.source(), "confit") + 1)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || !faceUp(ctx.source())) return;
                            ctx.returnToHand(t);
                            ctx.returnToHand(ctx.source());
                        }).build()));

        // Gaap the Divine Soldier — tout le monde en Attaque ; révèle des Démons : +300 chacun ce tour.
        r.register(SimpleScript.of(37955049L,
                rule("attack_all", RestrictionKind.FORCED_ATTACK, (ctx, c) -> true),
                EffectDefinition.builder("flip_up", CONTINUOUS).onEvent((ctx, e) -> {
                    for (CardInstance c : ctx.state().monstersOnField())
                        if (!c.isFaceUp() && c.position() != null) ctx.flipWithoutEffect(c, BattlePosition.FACE_UP_ATTACK);
                }).build(),
                EffectDefinition.builder("reveal", IGNITION).oncePerTurn()
                        .condition(ctx -> faceUp(ctx.source()))
                        .cost(Cost.chooseUpTo("ygocraft.select.reveal", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND).toList(), 60, (ctx, chosen) -> {
                            chosen.forEach(ctx::reveal);
                            ctx.setCostValue(chosen.size());
                        }))
                        .resolve(ctx -> {
                            if (faceUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 300 * ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                        }).build()));

        // Fishborg Blaster — revient du Cimetière avec 1 défausse (la règle de Synchro est dans MaterialRules).
        r.register(SimpleScript.of(93369354L,
                EffectDefinition.builder("grave_revive", IGNITION).specialSummons().cost(RdsScriptsB.DISCARD_1)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(ctx.source())
                                && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                                && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp()
                                && ctx.level(m) >= 1 && ctx.levelAtMost(m, 3) && ctx.hasAttribute(m, Attribute.WATER)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(ctx.source()))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }).build()));
    }

    /** Le maillon auquel on répond est une carte Magie/Piège qu'on active et qui cible {@code c}. */
    private static boolean spellTrapTargeting(EffectContext ctx, CardInstance c) {
        var link = ctx.respondingTo();
        return link != null && link.effect().type() == CARD_ACTIVATION && (link.source().data.isSpell() || link.source().data.isTrap())
                && link.targetUids().contains(c.uid);
    }

    private static void spells(CardScriptRegistry r) {
        // Silver Wing — Dragon Synchro Niveau 8+ : 2 fois par tour non détruit au combat ; se détruit à sa place (effet).
        EffectParts.CardFilter wingTarget = (ctx, c) -> faceUp(c) && c.data.monster().frame() == MonsterFrame.SYNCHRO
                && ctx.race(c) == MonsterRace.DRAGON && ctx.level(c) >= 8;
        r.register(SimpleScript.of(25231813L,
                MrdScripts.equipActivation(wingTarget, 0, 0), LobScripts.equipOnlyTo(wingTarget),
                rule("battle", RestrictionKind.EQUIP_SAVES_TWICE, (ctx, c) -> false),
                rule("instead", RestrictionKind.OPTIONAL_DESTROYED_INSTEAD, (ctx, c) -> c == ctx.equippedMonster(ctx.source()))));

        // Emergency Assistance — Main Phase 2 : 1 monstre de Niveau 4 détruit par un effet ce tour.
        r.register(SimpleScript.of(24019261L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().phase() == Phase.MAIN2 && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                        && !rescuable(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> list = rescuable(ctx);
                    if (list.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }).build()));

        // Hydro Pressure Cannon — monstre EAU Niveau 3 ou moins : un monstre détruit au combat = 1 carte au hasard au Cimetière.
        EffectParts.CardFilter small = (ctx, c) -> faceUp(c) && ctx.hasAttribute(c, Attribute.WATER) && ctx.level(c) >= 1 && ctx.levelAtMost(c, 3);
        r.register(SimpleScript.of(12174035L,
                MrdScripts.equipActivation(small, 0, 0), LobScripts.equipOnlyTo(small),
                EffectDefinition.builder("splash", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() != m.uid && ctx.foughtInLastBattle(m)
                                    && ctx.state().card(d.uid()) != null
                                    && ctx.controllerWhenItLeftTheField(ctx.state().card(d.uid())) == ctx.opponent()
                                    && !ctx.state().player(ctx.opponent()).hand().isEmpty();
                        })
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (!hand.isEmpty()) ctx.sendToGraveyard(hand.get(ctx.randomIndex(hand.size())));
                        }).build()));

        // Water Hazard — une fois par tour, sans monstre : 1 EAU Niveau 4 ou moins depuis la main.
        r.register(SimpleScript.of(49669730L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("flood", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty() && !waters(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> list = waters(ctx);
                            if (!ctx.state().player(ctx.controller()).monsters().isEmpty() || list.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build()));

        // Greed Grado — si vous avez détruit un Synchro adverse ce tour : piochez 2.
        r.register(SimpleScript.of(3972721L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> ctx.destroyedOpponentSynchroThisTurn() && ctx.state().player(ctx.controller()).deck().size() >= 2)
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));

        // Release Restraint Wave — détruit votre Équipement ciblé et toutes les Magies/Pièges Posés adverses.
        r.register(SimpleScript.of(98847704L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .destroysSpellTraps(ctx -> true)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                        && c.data.spellType() == SpellType.EQUIP))
                .resolve(ctx -> {
                    CardInstance equip = ctx.target(0);
                    if (!ctx.isStillValidTarget(equip) || !equip.isFaceUp()) return;
                    List<CardInstance> all = new ArrayList<>(ctx.state().player(ctx.opponent()).spellTraps().stream()
                            .filter(c -> !c.isFaceUp()).toList());
                    all.add(equip);
                    ctx.destroyAll(all.stream().distinct().toList());
                }).build()));
    }

    private static List<CardInstance> rescuable(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster() && ctx.level(c) == 4
                && ctx.destroyedByEffectThisTurn(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> waters(EffectContext ctx) {
        if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return List.of();
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER)
                && ctx.level(c) >= 1 && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)).toList();
    }
}
