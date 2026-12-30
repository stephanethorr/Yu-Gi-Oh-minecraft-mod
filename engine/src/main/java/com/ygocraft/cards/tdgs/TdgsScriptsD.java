package com.ygocraft.cards.tdgs;

import com.ygocraft.cards.lodt.LodtScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.tdgs.TdgsScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Pièges de TDGS. */
final class TdgsScriptsD {
    private TdgsScriptsD() {}

    private static final String GATE = "shown_counter";

    static void register(CardScriptRegistry r) {
        // Equip Shot — Battle Phase : un Équipement de votre Attaquant passe à un Attaquant adverse, puis les deux combattent.
        add(r, 62878208L,
                on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> ctx.state().phase() == Phase.BATTLE && ctx.state().battleStep() != BattleStep.DAMAGE)
                        .target(Targeting.oneEach((ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && holder(ctx, c) != null && !ctx.equipLocked(c),
                                (ctx, c) -> oppMonster(ctx, c) && c.position() == BattlePosition.FACE_UP_ATTACK))
                        .resolve(ctx -> {
                            CardInstance equip = ctx.target(0), foe = ctx.target(1);
                            if (!ctx.isStillValidTarget(equip) || !ctx.isStillValidTarget(foe)) return;
                            CardInstance mine = holder(ctx, equip);
                            if (mine != null && ctx.moveEquip(equip, foe)) ctx.forcedBattle(mine, foe);
                        }));

        // Graceful Revival — ramène un monstre Niveau 2 ou moins en Attaque ; liés l'un à l'autre.
        add(r, 98273947L, List.of(
                on("activate", CARD_ACTIVATION).specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && c.data.monster().hasLevel() && c.data.monster().levelAtMost(2) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> LodtScripts.reviveLinked(ctx, ctx.target(0))).build(),
                LodtScripts.leavesWithMonster()));

        // Defense Draw — calcul des dommages pendant le tour adverse : aucun dommage de ce combat, piochez 1.
        add(r, 24268052L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep().drawsCards()
                        .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.state().battleStep() == BattleStep.DAMAGE
                                && ctx.damageNotYetCalculated() && ctx.expectedBattleDamage(ctx.controller()) > 0)
                        .resolve(ctx -> { ctx.preventBattleDamage(ctx.controller()); ctx.draw(ctx.controller(), 1); }));

        // Remote Revenge — un effet cible votre monstre pour le détruire : redirigé vers un monstre adverse.
        add(r, 61656650L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> remote(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance to = remote(ctx);
                            if (to != null) {
                                var options = foe(ctx).monsters().stream().filter(c -> ctx.isAppropriateTarget(ctx.respondingTo(), c)).toList();
                                ctx.retarget(ctx.respondingTo(), ctx.select("ygocraft.select.monster", options, 1, 1).getFirst());
                            }
                        }));

        // Spacegate — un compteur par attaque d'un monstre adverse ; envoyez-la pour Invoquer un monstre de la main.
        add(r, 97151365L,
                on("activate", CARD_ACTIVATION),
                on("count", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!up(ctx.source())) return;
                    if (e instanceof DuelEvent.AttackDeclared a) {
                        CardInstance x = ctx.state().card(a.attackerUid()), t = a.targetUid() > 0 ? ctx.state().card(a.targetUid()) : null;
                        if (x != null && x.controller() == ctx.opponent() || t != null && t.controller() == ctx.opponent())
                            ctx.setCardCounter(ctx.source(), "pending", 1);
                    } else if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && ctx.cardCounter(ctx.source(), "pending") == 1) {
                        ctx.setCardCounter(ctx.source(), "pending", 0);
                        ctx.setCardCounter(ctx.source(), GATE, ctx.cardCounter(ctx.source(), GATE) + 1);
                    }
                }),
                on("gate", IGNITION).specialSummons()
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && !gated(ctx, ctx.cardCounter(ctx.source(), GATE)).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> up(ctx.source()), ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), GATE));
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> {
                            var found = gated(ctx, ctx.costValue());
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Synchro Deflector — votre Synchro est attaqué : annule l'attaque et détruit 1 monstre adverse.
        add(r, 24545464L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> MrdScripts.opponentJustAttacked(ctx) && ctx.attackTarget() != null && synchro(ctx.attackTarget())
                                && ctx.attackTarget().isFaceUp())
                        .resolve(ctx -> {
                            var foes = foe(ctx).monsters();
                            var chosen = foes.isEmpty() ? List.<CardInstance>of() : ctx.select("ygocraft.select.monster", foes, 1, 1);
                            ctx.negateAttack();
                            chosen.forEach(ctx::destroy);
                        }));

        // Broken Blocker — un Défenseur (DEF > ATK) détruit au combat : jusqu'à 2 de même nom depuis le Deck.
        add(r, 60930169L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !blockers(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = blockers(ctx);
                            int free = (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
                            int max = Math.min(Math.min(2, free), found.size());
                            if (max <= 0) return;
                            ctx.select("ygocraft.select.special_summon", found, 1, max)
                                    .forEach(c -> ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Psychic Overload — 3 Psychiques du Cimetière dans le Deck, puis piochez 2.
        add(r, 82633308L,
                on("activate", CARD_ACTIVATION).drawsCards()
                        .target(Targeting.exactly(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && ctx.race(c) == MonsterRace.PSYCHIC))
                        .resolve(ctx -> {
                            for (CardInstance c : ctx.targets()) if (ctx.isStillValidTarget(c)) ctx.shuffleIntoDeckOf(c, c.owner);
                            ctx.shuffleDeck(ctx.controller());
                            ctx.draw(ctx.controller(), 2);
                        }));

        // Psychic Rejuvenation — 1000 LP par Psychique face recto.
        add(r, 21488686L,
                on("activate", CARD_ACTIVATION).recoversLp(DamageThreat.CONTROLLER)
                        .condition(ctx -> !mine(ctx, c -> ctx.race(c) == MonsterRace.PSYCHIC).isEmpty())
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 1000 * mine(ctx, c -> ctx.race(c) == MonsterRace.PSYCHIC).size())));

        // Telepathic Power — Psychique détruit par un attaquant adverse : détruit l'attaquant, gagnez son ATK.
        add(r, 23323812L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .recoversLp(DamageThreat.CONTROLLER)
                        .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent()
                                && ctx.myMonstersDestroyedByBattleThisTurn().stream().anyMatch(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC))
                        .target(Targeting.exactly(1, (ctx, c) -> oppMonster(ctx, c) && ctx.foughtInLastBattle(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int atk = ctx.effectiveAtk(t);
                            if (ctx.destroy(t)) ctx.gainLifePoints(ctx.controller(), atk);
                        }));

        // Mind Over Matter — Sacrifiez 1 Psychique : annule une Invocation ou une Magie/un Piège.
        add(r, 59718521L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> !MrdScripts.summonToNegate(ctx).isEmpty() || MrdScripts.cardActivationBelow(ctx, true, true))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> ctx.race(c) == MonsterRace.PSYCHIC && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::tribute)))
                        .resolve(ctx -> {
                            if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo());
                            else ctx.beingSummoned().forEach(ctx::negateSummon);
                        }).threatensMonsters(MonsterThreat.NEGATED_MONSTER));

        // Gladiator Beast War Chariot — avec un Gladiator Beast : annule l'effet d'un monstre.
        add(r, 96216229L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().source().data.isMonster()
                                && !mine(ctx, c -> is(c, "Gladiator Beast")).isEmpty())
                        .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }));

        // Lightsworn Barrier — un « Lightsworn » attaqué : envoyez 2 cartes du Deck, annulez l'attaque.
        add(r, 22201234L,
                on("activate", CARD_ACTIVATION),
                on("ward", QUICK).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && MrdScripts.opponentJustAttacked(ctx) && ctx.attackTarget() != null
                                && is(ctx.attackTarget(), "Lightsworn") && ctx.attackTarget().isFaceUp() && me(ctx).deck().size() >= 2)
                        .cost(Cost.milling(2, Cost.of(ctx -> me(ctx).deck().size() >= 2, ctx -> ctx.sendTopOfDeckToGraveyard(ctx.controller(), 2))))
                        .resolve(ctx -> ctx.negateAttack()));

        // Intercept — un monstre Invoqué avec 1 Sacrifice : prenez-en le contrôle.
        add(r, 59695933L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> intercepted(ctx) != null)
                        .cost(Cost.of(ctx -> intercepted(ctx) != null, ctx -> ctx.setCostValue(intercepted(ctx).uid)))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.costValue());
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.giveControl(m, ctx.controller());
                        }));

        // Judgment of Thunder — vous Invoquez un Tonnerre : détruisez 1 carte adverse.
        add(r, 85080048L,
                on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.controller()
                                && ctx.state().card(s.uid()) != null && monsterUp(ctx.state().card(s.uid()))
                                && ctx.race(ctx.state().card(s.uid())) == MonsterRace.THUNDER))
                        .resolve(ctx -> {
                            var foes = ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList();
                            if (!foes.isEmpty()) ctx.select("ygocraft.select.destroy", foes, 1, 1).forEach(ctx::destroy);
                        }));

        // Fish Depth Charge — Sacrifiez 1 Poisson : détruisez 1 carte, piochez 1.
        add(r, 58873391L,
                on("activate", CARD_ACTIVATION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                        .drawsCards()
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> ctx.race(c) == MonsterRace.FISH && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::tribute)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && ctx.destroy(ctx.target(0))) ctx.draw(ctx.controller(), 1); }));

        // Needlebug Nest — envoyez 5 cartes du dessus de votre Deck au Cimetière.
        add(r, 84968490L,
                on("activate", CARD_ACTIVATION).condition(ctx -> !me(ctx).deck().isEmpty())
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.controller(), 5)));

        // Overworked — détruit les monstres dont l'ATK dépasse l'ATK d'origine.
        add(r, 71272951L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> fieldMonsters(ctx).stream().anyMatch(c -> boosted(ctx, c)))
                        .resolve(ctx -> ctx.destroyAll(fieldMonsters(ctx).stream().filter(c -> boosted(ctx, c)).toList())));

        // The Selection — 1000 LP : annule l'Invocation d'un monstre du même Type qu'un monstre du Terrain.
        add(r, 30888983L,
                on("activate", CARD_ACTIVATION).condition(ctx -> !sameType(ctx).isEmpty()).cost(Cost.payLp(1000))
                        .resolve(ctx -> sameType(ctx).forEach(ctx::negateSummon)).threatensMonsters(MonsterThreat.NEGATED_MONSTER));

        // Trap of Darkness — 3000 LP ou moins : 1000 LP, reprend l'effet d'un Piège Normal du Cimetière, puis le bannit.
        add(r, 79766336L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> me(ctx).lifePoints() <= 3000 && !darkness(ctx).isEmpty())
                        .cost(Cost.payLp(1000))
                        .target(Targeting.exactly(1, (ctx, c) -> darkness(ctx).contains(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.useAsOwnSpell(t)) ctx.banish(t);
                        }));

        // Kunai with Chain — l'attaquant passe en Défense et/ou cette carte s'équipe à votre monstre (+500).
        add(r, 37390589L,
                on("kunai_stop", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> MrdScripts.opponentJustAttacked(ctx) && ctx.attacker().position().isAttack())
                        .resolve(ctx -> { if (ctx.attacker() != null) ctx.changePosition(ctx.attacker(), BattlePosition.FACE_UP_DEFENSE); }),
                on("kunai_equip", CARD_ACTIVATION).allowedInDamageStep()
                        .target(Targeting.exactly(1, TdgsScripts::ownMonster))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.equip(ctx.source(), ctx.target(0), 500, 0); }),
                on("kunai_both", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> MrdScripts.opponentJustAttacked(ctx) && ctx.attacker().position().isAttack())
                        .target(Targeting.exactly(1, TdgsScripts::ownMonster))
                        .resolve(ctx -> {
                            if (ctx.attacker() != null) ctx.changePosition(ctx.attacker(), BattlePosition.FACE_UP_DEFENSE);
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.equip(ctx.source(), ctx.target(0), 500, 0);
                        }));
    }

    private static CardInstance holder(EffectContext ctx, CardInstance equip) {
        CardInstance m = ctx.equippedMonster(equip);
        return m != null && m.controller() == ctx.controller() && m.position() == BattlePosition.FACE_UP_ATTACK ? m : null;
    }

    private static CardInstance remote(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || !ctx.threatensMonsters(link) || link.targetUids().size() != 1) return null;
        CardInstance t = ctx.state().card(link.targetUids().getFirst());
        if (t == null || t.zone() != ZoneType.MONSTER_ZONE || t.controller() != ctx.controller()) return null;
        return foe(ctx).monsters().stream().filter(c -> ctx.isAppropriateTarget(link, c)).findFirst().orElse(null);
    }

    private static List<CardInstance> gated(EffectContext ctx, int counters) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && c.data.monster().hasLevel() && c.data.monster().levelAtMost(counters)
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> blockers(EffectContext ctx) {
        var names = ctx.myMonstersDestroyedByBattleThisTurn().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().def() > c.data.monster().atk()
                        && ctx.battleDestructionPosition(c) != null && !ctx.battleDestructionPosition(c).isAttack())
                .map(c -> c.data.name()).toList();
        return me(ctx).deck().stream().filter(c -> names.contains(c.data.name()) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static CardInstance intercepted(EffectContext ctx) {
        return ctx.beingSummoned().stream().filter(m -> m.controller() == ctx.opponent() && ctx.wasTributeSummoned(m)
                && ctx.tributesOf(m).size() == 1).findFirst().orElse(null);
    }

    private static boolean boosted(EffectContext ctx, CardInstance c) { return c.isFaceUp() && ctx.effectiveAtk(c) > ctx.originalAtk(c); }

    private static List<CardInstance> sameType(EffectContext ctx) {
        var coming = MrdScripts.summonToNegate(ctx);
        return coming.stream().filter(s -> fieldMonsters(ctx).stream().anyMatch(o -> !coming.contains(o) && o.isFaceUp()
                && ctx.race(o) == ctx.race(s))).toList();
    }

    private static List<CardInstance> darkness(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c.data.isTrap() && c.data.trapType() == com.ygocraft.engine.card.TrapType.NORMAL
                && !c.data.name().equals("Trap of Darkness")).toList();
    }
}
