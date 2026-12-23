package com.ygocraft.cards.fotb;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.fotb.FotbScripts.*;
import static com.ygocraft.engine.effect.EffectContext.A_COUNTER;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** FOTB, lot D : Magies Continues, « Six Samurai », Aliens et Pièges. */
final class FotbScriptsD {
    private FotbScriptsD() {}

    private static List<CardInstance> myContinuousSpells(EffectContext ctx) {
        return me(ctx).spellTraps().stream().filter(c -> continuousSpell(ctx, c)).toList();
    }

    private static List<CardInstance> myContinuous(EffectContext ctx) {
        return me(ctx).spellTraps().stream().filter(c -> continuous(ctx, c)).toList();
    }

    private static Cost sendContinuousSpell() {
        return Cost.choose("ygocraft.select.send_cost", FotbScriptsD::myContinuousSpells, 1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard));
    }

    private static boolean samurai(CardInstance c) { return c.data.isMonster() && c.data.name().contains("Six Samurai"); }

    private static boolean alien(CardInstance c) { return Filters.isArchetype(c, "Alien"); }

    private static List<CardInstance> handLow(EffectContext ctx, int player) {
        return ctx.state().player(player).hand().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().level() <= 4 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> backUp(EffectContext ctx) {
        List<String> named = me(ctx).monsters().stream().filter(CardInstance::isFaceUp).map(c -> c.data.name()).toList();
        return me(ctx).graveyard().stream().filter(c -> samurai(c) && !named.contains(c.data.name()) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** « Chaque fois qu'un de vos monstres inflige des dommages de combat à votre adversaire ». */
    private static boolean myBattleDamage(EffectContext ctx, DuelEvent e) {
        return up(ctx.source()) && e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent()
                && ctx.state().card(d.sourceUid()).controller() == ctx.controller();
    }

    private static boolean handFive(EffectContext ctx) { return foe(ctx).hand().size() >= 5; }

    static void register(CardScriptRegistry r) {
        // Seismic Crasher : deux fois par tour, envoie une Magie/un Piège Continu pour 500.
        add(r, SimpleScript.of(114932L, EffectDefinition.builder("seismic", IGNITION).inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("seismic#2"))
                .cost(Cost.choose("ygocraft.select.send_cost", FotbScriptsD::myContinuous, 1, (ctx, chosen) -> {
                    ctx.markUsedThisTurn(ctx.usedThisTurn("seismic#1") ? "seismic#2" : "seismic#1");
                    chosen.forEach(ctx::sendToGraveyard);
                }))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));
        // Dweller in the Depths : +300 par Magie Continue.
        add(r, SimpleScript.of(46508640L, EffectDefinition.builder("dweller", CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> 300 * myContinuousSpells(ctx).size(), ctx -> 0).build()));
        // Magna-Slash Dragon / Gravi-Crush Dragon : envoient une Magie Continue pour détruire.
        add(r, SimpleScript.of(72903645L, EffectDefinition.builder("magna", IGNITION)
                .condition(ctx -> up(ctx.source()) && !theirSpellTraps(ctx).isEmpty()).cost(sendContinuousSpell())
                .resolve(ctx -> {
                    List<CardInstance> found = theirSpellTraps(ctx);
                    if (!found.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy_spell_trap", found, 1, 1).getFirst());
                }).build())
                .destroysSpellTraps("magna", ctx -> true));
        add(r, SimpleScript.of(9391354L, EffectDefinition.builder("gravi", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> up(ctx.source())).cost(sendContinuousSpell())
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
        // Lucky Iron Axe : +500 ; détruite par l'adversaire, pioche 1.
        add(r, SimpleScript.of(34664411L, MrdScripts.equipActivation(Filters.faceUpMonster(), 500, 0),
                EffectDefinition.builder("axe", TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.sentToGraveyardByOpponentThisTurn(ctx.source()))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));
        // Tornado : l'adversaire a 3 Magies/Pièges ou plus, détruisez-en une.
        add(r, SimpleScript.of(61068510L, act().destroysTargets()
                .condition(ctx -> foe(ctx).spellTraps().size() >= 3)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())
                .destroysSpellTraps("activate", ctx -> true));
        // Field Barrier : les Magies de Terrain sont indestructibles et ne peuvent plus être activées.
        CardFilter field = (ctx, c) -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD;
        add(r, SimpleScript.of(7153114L, act().build(),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                rule("shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, field.and((ctx, c) -> c.zone() == ZoneType.FIELD_ZONE)),
                rule("closed", RestrictionKind.CARD_CANNOT_BE_ACTIVATED, field)));
        // "A" Cell Breeding Device : un Compteur A à chacune de vos Standby Phases.
        add(r, SimpleScript.of(34541863L, act().build(), EffectDefinition.builder("breed", TRIGGER)
                .when((ctx, e) -> up(ctx.source()) && standbyOf(ctx, e, ctx.controller()))
                .condition(ctx -> foe(ctx).monsters().stream().anyMatch(CardInstance::isFaceUp))
                .resolve(ctx -> {
                    List<CardInstance> options = foe(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList();
                    if (!up(ctx.source()) || options.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.a_counter", options, 1, 1).getFirst();
                    ctx.setCardCounter(m, A_COUNTER, ctx.cardCounter(m, A_COUNTER) + 1);
                }).build()));
        // Otherworld - The "A" Zone : −300 au calcul des dommages face à vos « Alien ».
        CardFilter facing = (ctx, c) -> {
            CardInstance a = ctx.attacker(), t = ctx.attackTarget();
            if (a == null || t == null || c.controller() == ctx.controller() || ctx.state().damageTiming() != DamageStepTiming.CALCULATION) return false;
            CardInstance other = c == a ? t : c == t ? a : null;
            return other != null && other.controller() == ctx.controller() && alien(other);
        };
        add(r, SimpleScript.of(60946968L, act().build(),
                EffectDefinition.builder("zone", CONTINUOUS).aura(new com.ygocraft.engine.effect.EffectParts.StatAura(facing, -300, -300)).build()));
        // Triggered Summon : l'adversaire Invoque Spécialement, chacun Invoque un niveau 4 ou moins de sa main.
        add(r, SimpleScript.of(96148285L, act().specialSummons()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                        && s.type().isSpecial()))
                .resolve(ctx -> {
                    List<CardInstance> chosen = new ArrayList<>();
                    List<BattlePosition> positions = new ArrayList<>();
                    for (int p : new int[]{ctx.state().turnPlayer(), 1 - ctx.state().turnPlayer()}) {
                        List<CardInstance> options = handLow(ctx, p);
                        if (options.isEmpty() || ctx.state().player(p).freeMonsterZone() < 0) continue;
                        List<CardInstance> one = ctx.select(p, "ygocraft.select.special_summon", options, 0, 1);
                        if (one.isEmpty()) continue;
                        chosen.add(one.getFirst());
                        positions.add(ctx.choosePosition(one.getFirst()));
                    }
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), chosen.get(i).owner, positions.get(i));
                }).build()));
        // Terrible Deal : 1000 LP contre une carte au hasard de l'adversaire qui active une Magie.
        add(r, SimpleScript.of(69724380L, act().makesDiscard().allowedInDamageStep()
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().effect().type() == CARD_ACTIVATION
                        && ctx.respondingTo().source().data.isSpell() && ctx.respondingTo().controller() == ctx.opponent() && !foe(ctx).hand().isEmpty())
                .cost(Cost.payLp(1000)).resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build()));
        // Breakthrough! : si le Six Samurai choisi détruit un monstre au combat, les Samurai attaquent directement ce tour.
        add(r, SimpleScript.of(96218085L, act()
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou()).and((ctx, c) -> samurai(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int me = ctx.controller(), turn = ctx.state().turnNumber();
                    ctx.watchEvents(turn, (c2, e) -> {
                        if (!(e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && c2.destroyedByBattleThisTurn(t).stream().anyMatch(v -> v.uid == d.uid()))) return false;
                        c2.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c3, c) -> c.controller() == me
                                && (samurai(c) || Filters.hasName(c, "Great Shogun Shien")));
                        return true;
                    });
                }).build()));
        // Backs to the Wall : ne garde que 100 LP, ramène des Six Samurai de noms différents.
        add(r, SimpleScript.of(32603633L, act().specialSummons()
                .condition(ctx -> me(ctx).lifePoints() > 100 && !backUp(ctx).isEmpty() && me(ctx).freeMonsterZone() >= 0)
                .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.payLifePoints(me(ctx).lifePoints() - 100)))
                .resolve(ctx -> {
                    List<CardInstance> options = backUp(ctx);
                    int n = Math.min((int) options.stream().map(c -> c.data.name()).distinct().count(), 5 - me(ctx).monsters().size());
                    if (n <= 0) return;
                    List<CardInstance> chosen = new ArrayList<>();
                    for (int i = 0; i < n; i++) {
                        List<CardInstance> left = options.stream().filter(c -> chosen.stream().noneMatch(x -> x.data.name().equals(c.data.name()))).toList();
                        chosen.add(left.size() == 1 ? left.getFirst() : ctx.select("ygocraft.select.special_summon", left, 1, 1).getFirst());
                    }
                    BattlePosition position = ctx.choosePosition(chosen.getFirst());
                    for (CardInstance c : chosen) ctx.specialSummon(c, ctx.controller(), position);
                }).build()));
        // Introduction to Gallantry : l'adversaire a 5 cartes ou plus, il en défausse 1 au hasard.
        add(r, SimpleScript.of(69091732L, act().makesDiscard().condition(FotbScriptsD::handFive)
                .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build()));
        // Secrets of the Gallant : le monstre Normal choisi fait défausser 2 cartes quand il inflige des dommages ce tour.
        add(r, SimpleScript.of(95096437L, act().makesDiscard()
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou()).and((ctx, c) -> c.data.isNormalMonster())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int foe = ctx.opponent(), uid = t.uid, life = t.incarnation();
                    ctx.watchEvents(ctx.state().turnNumber(), (c2, e) -> {
                        if (e instanceof DuelEvent.BattleDamage d && d.sourceUid() == uid && d.player() == foe && t.incarnation() == life)
                            c2.discardRandom(foe, 2);
                        return false;
                    });
                }).build()));
        // Radiant Mirror Force : 3 monstres adverses ou plus en Attaque, tous détruits.
        add(r, SimpleScript.of(21481146L, act().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> MrdScripts.opponentJustAttacked(ctx) && attackers(ctx).size() >= 3)
                .resolve(ctx -> ctx.destroyAll(attackers(ctx))).build()));
        // Hard-sellin' Goblin / Zombie : à chaque dommage de combat infligé.
        add(r, SimpleScript.of(68875140L, act().build(), EffectDefinition.builder("goblin", TRIGGER).allowedInDamageStep()
                .when(FotbScriptsD::myBattleDamage)
                .condition(ctx -> !foe(ctx).spellTraps().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = List.copyOf(foe(ctx).spellTraps());
                    if (up(ctx.source()) && !found.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.return_to_hand", found, 1, 1).getFirst());
                }).build()));
        add(r, SimpleScript.of(94374859L, act().build(), EffectDefinition.builder("zombie", TRIGGER).allowedInDamageStep()
                .when(FotbScriptsD::myBattleDamage)
                .condition(ctx -> !foe(ctx).graveyard().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = List.copyOf(foe(ctx).graveyard());
                    if (up(ctx.source()) && !found.isEmpty()) ctx.sendToDeckBottom(ctx.select("ygocraft.select.deck_bottom", found, 1, 1).getFirst());
                }).build()));
        // Mass Hypnosis : avec un « Alien », prend jusqu'à 3 monstres marqués ; détruite à la End Phase.
        CardFilter marked = Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())
                .and((ctx, c) -> ctx.cardCounter(c, A_COUNTER) > 0);
        add(r, SimpleScript.of(21768554L, act()
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && alien(c)) && me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.upTo(3, marked).withSetRule((ctx, chosen) -> chosen.size() <= 5 - me(ctx).monsters().size()))
                .resolve(ctx -> {
                    for (CardInstance t : ctx.targets()) if (up(ctx.source()) && ctx.isStillValidTarget(t)) ctx.takeControlWhileFaceUp(t);
                    ctx.setCardCounter(ctx.source(), "hypnosis", ctx.state().turnNumber());
                }).build(),
                EffectDefinition.builder("wake", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.END
                                && up(ctx.source()) && ctx.cardCounter(ctx.source(), "hypnosis") == ctx.state().turnNumber())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }).build()));
        // Gem Flash Energy : 300 par Magie Continue à chacune de vos Standby Phases.
        add(r, SimpleScript.of(57753602L, act().build(), EffectDefinition.builder("flash", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> up(ctx.source()) && standbyOf(ctx, e, ctx.controller()))
                .resolve(ctx -> {
                    int n = (int) ctx.state().allCards().stream().filter(c -> continuousSpell(ctx, c)).count();
                    if (up(ctx.source()) && n > 0) ctx.inflictDamage(ctx.opponent(), 300 * n);
                }).build()));
    }

    private static List<CardInstance> theirSpellTraps(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> Filters.spellTrapOnField().test(ctx, c) && c.controller() == ctx.opponent()).toList();
    }

    private static List<CardInstance> attackers(EffectContext ctx) {
        return foe(ctx).monsters().stream().filter(c -> c.position() == BattlePosition.FACE_UP_ATTACK).toList();
    }
}
