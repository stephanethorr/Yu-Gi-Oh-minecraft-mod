package com.ygocraft.cards.tdgs;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.tdgs.TdgsScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Synchros, Golems et Syntoniseurs / non-Syntoniseurs du début de TDGS (plus les promos CP07, CT05, JUMP). */
final class TdgsScriptsA {
    private TdgsScriptsA() {}

    private static final String FROM_GRAVE = "from_grave", SPELL_TURN = "spell_boost", HELD = "held", ATTACKER = "attacker_uid";

    static final CardData OYSTER_TOKEN = CardData.monster(83239740L, "Oyster Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.WATER, MonsterRace.FISH, 1, 0, 0), "");

    static void register(CardScriptRegistry r) {
        synchros(r);
        monsters(r);
        golems(r);
    }

    private static void synchros(CardScriptRegistry r) {
        // Avenging Knight Parshath — 1 fois par tour : changer la position d'un monstre adverse ; perce-défense.
        add(r, 69514125L,
                on("turn", IGNITION).oncePerTurn().target(Targeting.exactly(1, (ctx, c) -> oppMonster(ctx, c) && c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.changePosition(t, t.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }),
                rule("pierce", RestrictionKind.PIERCING, (ctx, c) -> c == ctx.source()));

        // Stardust Dragon — Sacrifier : annuler un effet qui détruirait des cartes du Terrain ; revient à la End Phase.
        add(r, 44508094L,
                on("protect", QUICK).allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> ctx.respondingTo() != null
                                && (ctx.threatensMonsters(ctx.respondingTo()) || ctx.destroysSpellTrapsOf(ctx.respondingTo())))
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            if (ctx.negateActivationOnly(ctx.respondingTo())) {
                                ctx.destroyAnywhere(ctx.respondingTo().source());
                                ctx.markUsedOncePerDuel(stardustKey(ctx));
                            }
                        }),
                on("grave_return", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> phase(ctx, e, Phase.END) && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.usedOncePerDuel(stardustKey(ctx)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD)
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Red Dragon Archfiend — après avoir attaqué un monstre en Défense : détruit tous les Défenseurs adverses ;
        // à votre End Phase, détruit vos autres monstres qui n'ont pas attaqué.
        add(r, 70902743L,
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a) || a.attackerUid() != ctx.source().uid) return;
                    CardInstance t = a.targetUid() > 0 ? ctx.state().card(a.targetUid()) : null;
                    ctx.setCardCounter(ctx.source(), ATTACKER, t != null && !t.position().isAttack() ? 1 : 0);
                }),
                on("burst", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && monsterUp(ctx.source()) && ctx.cardCounter(ctx.source(), ATTACKER) == 1)
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source())) return;
                            ctx.setCardCounter(ctx.source(), ATTACKER, 0);
                            ctx.destroyAll(foe(ctx).monsters().stream().filter(c -> !c.position().isAttack()).toList());
                        }),
                on("purge", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> myPhase(ctx, e, Phase.END) && monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source())) ctx.destroyAll(me(ctx).monsters().stream()
                                    .filter(c -> c != ctx.source() && c.attacksThisTurn() == 0).toList());
                        }));

        // Nitro Warrior — Magie activée pendant votre tour : +1000 ATK au prochain calcul ; après une destruction au combat,
        // redresse un Défenseur adverse et attaque une 2e fois.
        add(r, 18013090L,
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded a && a.player() == ctx.controller() && ctx.isSpellCardActivation(a)
                            && ctx.state().turnPlayer() == ctx.controller())
                        ctx.setCardCounter(ctx.source(), SPELL_TURN, ctx.state().turnNumber());
                    else if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION && fighting(ctx))
                        ctx.setCardCounter(ctx.source(), SPELL_TURN, 0);
                }),
                on("nitro", CONTINUOUS).scalingAura(Filters.self(), ctx -> fighting(ctx) && ctx.state().battleStep() == BattleStep.DAMAGE
                        && ctx.damageNotYetCalculated() && ctx.cardCounter(ctx.source(), SPELL_TURN) == ctx.state().turnNumber() ? 1000 : 0, ctx -> 0),
                on("again", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> monsterUp(ctx.source()) && ctx.state().turnPlayer() == ctx.controller()
                                && killed(ctx, e, ctx.source()) != null)
                        .target(Targeting.exactly(1, (ctx, c) -> oppMonster(ctx, c) && c.position() == BattlePosition.FACE_UP_DEFENSE))
                        .resolve(ctx -> {
                            if (!ctx.isStillValidTarget(ctx.target(0)) || !monsterUp(ctx.source())) return;
                            ctx.changePosition(ctx.target(0), BattlePosition.FACE_UP_ATTACK);
                            ctx.allowAttackAgain(ctx.source());           // shortcut: la 2e attaque n'est pas imposée sur ce monstre
                        }));

        // Goyo Guardian — reprend le monstre détruit au combat, en Défense.
        add(r, 7391448L,
                on("arrest", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> killed(ctx, e, ctx.source()) != null)
                        .condition(ctx -> lastVictim(ctx, ctx.source()) != null && ctx.canBeSpecialSummoned(lastVictim(ctx, ctx.source()))
                                && me(ctx).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            CardInstance v = lastVictim(ctx, ctx.source());
                            if (v != null) ctx.specialSummon(v, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Magical Android — à votre End Phase : +600 LP par monstre Psychique.
        add(r, 43385557L,
                on("heal", TRIGGER).recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> myPhase(ctx, e, Phase.END) && monsterUp(ctx.source()))
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 600 * mine(ctx, c -> ctx.race(c) == MonsterRace.PSYCHIC).size())));

        // Thought Ruler Archfiend — LP = ATK d'origine du monstre détruit ; annule une Magie/un Piège qui cible 1 Psychique.
        add(r, 70780151L,
                on("drain", TRIGGER).recoversLp(DamageThreat.CONTROLLER).allowedInDamageStep()
                        .when((ctx, e) -> killed(ctx, e, ctx.source()) != null)
                        .resolve(ctx -> {
                            CardInstance v = lastVictim(ctx, ctx.source());
                            if (v != null) ctx.gainLifePoints(ctx.controller(), Math.max(0, v.data.monster().atk()));
                        }),
                on("ward", QUICK).allowedInDamageStep()
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null || link.source().data.isMonster() || link.targetUids().size() != 1) return false;
                            CardInstance t = ctx.state().card(link.targetUids().getFirst());
                            return t != null && t.zone() == ZoneType.MONSTER_ZONE && t.isFaceUp() && ctx.race(t) == MonsterRace.PSYCHIC;
                        })
                        .cost(Cost.payLp(1000))
                        .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); })
                        .threatensMonsters(MonsterThreat.NEGATED_MONSTER));
    }

    private static String stardustKey(EffectContext ctx) { return "stardust:" + ctx.source().uid + ":" + ctx.state().turnNumber(); }

    private static boolean fighting(EffectContext ctx) {
        return ctx.source() == ctx.attacker() || ctx.source() == ctx.attackTarget();
    }

    private static void monsters(CardScriptRegistry r) {
        // Voltic Kong — dommages de combat : mille 1 carte par monstre LUMIÈRE face recto.
        add(r, 93151201L,
                on("mill", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), mine(ctx, c -> ctx.hasAttribute(c, Attribute.LIGHT)).size())));

        // Dragonic Knight — un effet de monstre adverse cible et détruirait vos cartes : envoyez-les pour l'Invoquer.
        add(r, 38109772L,
                on("shield", QUICK).fromHand().allowedInDamageStep().specialSummons()
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return link != null && link.controller() == ctx.opponent() && link.source().data.isMonster()
                                    && (ctx.threatensMonsters(link) || ctx.destroysSpellTrapsOf(link)) && !targetedOwn(ctx).isEmpty()
                                    && ctx.canBeSpecialSummoned(ctx.source());
                        })
                        .cost(Cost.of(ctx -> !targetedOwn(ctx).isEmpty(), ctx -> targetedOwn(ctx).forEach(ctx::sendToGraveyard)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND)
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Turbo Booster — Invocation depuis la main si vous avez Invoqué Normalement ; Sacrifier : détruit un adversaire combattu.
        add(r, 60187739L,
                on("boost", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty() && me(ctx).normalSummonUsed()),
                on("crash", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .cost(Cost.tributeSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> oppMonster(ctx, c) && ctx.involvedInDamageCalculationThisTurn().contains(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Nitro Synchron — Matériel d'un Synchro « Nitro » : piochez 1 carte.
        add(r, 96182448L,
                on("draw", TRIGGER).drawsCards()
                        .when((ctx, e) -> { CardInstance m = usedForSynchro(ctx, e); return m != null && m.data.name().contains("Nitro"); })
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Quillbolt Hedgehog — revient du Cimetière si vous avez un Syntoniseur ; banni quand il repart.
        add(r, 23571046L,
                on("grave_return", IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0
                                && !mine(ctx, c -> c.data.monster().isTuner()).isEmpty() && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && !mine(ctx, c -> c.data.monster().isTuner()).isEmpty())
                                banishWhenLeaving(ctx, self, ctx.choosePosition(self));
                        }));

        // Ghost Gardna — redirige une attaque vers elle ; détruite : un monstre adverse perd 1000 ATK.
        add(r, 59965151L,
                on("guard", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && monsterUp(ctx.source()) && a.targetUid() != ctx.source().uid
                                && a.targetUid() > 0 && ctx.state().card(a.targetUid()) != null
                                && ctx.state().card(a.targetUid()).controller() == ctx.controller() && ctx.state().card(a.targetUid()).isFaceUp())
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.retargetAttack(ctx.source()); }),
                on("curse", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            List<CardInstance> foes = foe(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList();
                            if (!foes.isEmpty()) ctx.select("ygocraft.select.monster", foes, 1, 1)
                                    .forEach(c -> ctx.modifyStatsUntil(c, -1000, 0, EffectContext.Until.END_OF_TURN));
                        }));

        // Shield Warrior — pendant le calcul : banni du Cimetière, vos monstres ne sont pas détruits par ce combat.
        add(r, 95360850L,
                on("grave_shield", QUICK).allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().battleStep() == BattleStep.DAMAGE
                                && ctx.damageNotYetCalculated() && ctx.attacker() != null && ctx.canBanishFromGraveyard())
                        .cost(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())))
                        .resolve(ctx -> {
                            if (ctx.attacker() == null) return;
                            int attack = ctx.attacker().uid, me = ctx.controller(), turn = ctx.state().turnNumber();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (c2, c) -> c.controller() == me
                                    && c2.state().turnNumber() == turn && c2.attacker() != null && c2.attacker().uid == attack);
                        }));

        // Sinister Sprocket — Matériel d'un Synchro TÉNÈBRES : détruisez 1 Magie/Piège face recto.
        add(r, 61632317L,
                on("break", TRIGGER).optional().destroysTargets().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> { CardInstance m = usedForSynchro(ctx, e); return m != null && ctx.hasAttribute(m, Attribute.DARK); })
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.zone() != ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Dark Resonator — la 1re destruction au combat de chaque tour est évitée.
        add(r, 97021916L, rule("tough", RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, (ctx, c) -> c == ctx.source()));

        // Twin-Shield Defender — détruit au combat : divise l'ATK d'un monstre adverse jusqu'à la End Phase.
        add(r, 24025620L,
                on("halve", TRIGGER).optional().allowedInDamageStep().when(TdgsScripts::diedInBattle)
                        .target(Targeting.exactly(1, (ctx, c) -> oppMonster(ctx, c) && c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t))
                                ctx.modifyStatsUntil(t, -(ctx.effectiveAtk(t) / 2), 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Jutte Fighter — 1 fois par tour : un Attaquant adverse passe en Défense.
        add(r, 60410769L,
                on("pin", IGNITION).oncePerTurn()
                        .target(Targeting.exactly(1, (ctx, c) -> oppMonster(ctx, c) && c.position() == BattlePosition.FACE_UP_ATTACK))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.changePosition(ctx.target(0), BattlePosition.FACE_UP_DEFENSE); }));

        // Handcuffs Dragon — détruit par un attaquant : s'équipe à lui (-1800) ; il est détruit : revient.
        add(r, 97904474L,
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), ATTACKER, a.attackerUid());
                }),
                on("cuff", TRIGGER).optional().allowedInDamageStep()
                        .when(TdgsScripts::diedInBattle)
                        .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0 && captor(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance m = captor(ctx);
                            if (m == null || ctx.source().zone() != ZoneType.GRAVEYARD || !ctx.equipMonster(ctx.source(), m)) return;
                            CardInstance self = ctx.state().card(ctx.source().uid);
                            ctx.adjustEquipBonus(self, -1800, 0);
                            ctx.setCardCounter(self, HELD, m.uid + 1);
                        }),
                on("free", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.previousCardCounter(ctx.source(), HELD) == d.uid() + 1)
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(ctx.source()))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Montage Dragon — Invocation en envoyant 3 monstres de la main ; ATK = somme des Niveaux × 300.
        add(r, 23303072L,
                on("sent", CONTINUOUS).sendingEachProcedure(handMonster(), handMonster(), handMonster()),
                on("atk", CONTINUOUS).originalStats(ctx -> 300 * ctx.cardCounter(ctx.source(), "material_levels"), ctx -> 0));

        // Gonogo — fin de la Damage Step : le monstre adverse combattu passe en Défense face verso.
        add(r, com.ygocraft.cards.ioc.IocScriptsB.afterBattle(59797187L, "curl", (ctx, c) -> true,
                (ctx, foe) -> ctx.changePosition(foe, BattlePosition.FACE_DOWN_DEFENSE)));

        // Mind Master — 800 LP + 1 autre Psychique : Invoque 1 Psychique Niveau 4 ou moins du Deck.
        add(r, 96782886L,
                on("call", IGNITION).specialSummons()
                        .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).lifePoints() <= 800 ? List.of()
                                : me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.PSYCHIC
                                        && !c.data.name().equals("Mind Master") && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, chosen) -> { ctx.payLifePoints(800); chosen.forEach(ctx::tribute); }))
                        .resolve(ctx -> {
                            var found = me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC
                                    && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK)).toList();
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            ctx.specialSummon(ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Doctor Cranium — détruit au combat : 800 LP pour chercher un Psychique.
        add(r, 22171591L,
                on("search", TRIGGER).optional().when(TdgsScripts::diedInBattle).cost(Cost.payLp(800))
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC))
                        .resolve(ctx -> com.ygocraft.cards.tdgs.TdgsScriptsB.search(ctx, me(ctx).deck().stream()
                                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC).toList())));

        // Krebons — quand elle est visée par une attaque : 800 LP pour l'annuler.
        add(r, 59575539L,
                on("parry", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid)
                        .cost(Cost.payLp(800)).resolve(ctx -> ctx.negateAttack()));

        // Mind Protector — 500 LP à chaque Standby ; les monstres non Psychiques de 2000 ATK ou moins n'attaquent pas.
        add(r, 85060248L,
                on("upkeep", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> myPhase(ctx, e, Phase.STANDBY) && monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source())) return;
                            if (me(ctx).lifePoints() > 500) ctx.payLifePoints(500);
                            else ctx.destroy(ctx.source());
                        }),
                rule("wall", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> monsterUp(c) && ctx.race(c) != MonsterRace.PSYCHIC && ctx.effectiveAtk(c) <= 2000));

        // Psychic Commander — pendant la Damage Step : payez 100 à 500 LP, le monstre adverse perd autant.
        add(r, 21454943L,
                on("drain", QUICK).allowedInDamageStep()
                        .condition(ctx -> ctx.state().battleStep() == BattleStep.DAMAGE && ctx.damageNotYetCalculated()
                                && psychicFoe(ctx) != null && me(ctx).lifePoints() > 100)
                        .cost(Cost.declaring("ygocraft.select.lp_amount",
                                ctx -> java.util.stream.IntStream.rangeClosed(1, 5).filter(i -> me(ctx).lifePoints() > i * 100)
                                        .mapToObj(i -> "ygocraft.option.lp" + i).toList()))
                        .resolve(ctx -> {
                            CardInstance foe = psychicFoe(ctx);
                            int n = 100 * (ctx.costValue() + 1);
                            if (foe == null || me(ctx).lifePoints() <= n) return;
                            ctx.payLifePoints(n);                                   // shortcut: les LP sont payés à la résolution
                            ctx.modifyStatsUntil(foe, -n, -n, EffectContext.Until.END_OF_TURN);
                        }));

        // Psychic Snail — 800 LP : un autre Psychique attaque 2 fois ; cette carte n'attaque pas ce tour.
        add(r, 58453942L,
                on("haste", IGNITION)
                        .cost(Cost.of(ctx -> me(ctx).lifePoints() > 800 && ctx.source().attacksThisTurn() == 0, ctx -> {
                            ctx.payLifePoints(800);
                            ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                        }))
                        .target(Targeting.exactly(1, (ctx, c) -> ownMonster(ctx, c) && c != ctx.source() && ctx.race(c) == MonsterRace.PSYCHIC))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.allowAttacks(ctx.target(0), 2); }));

        // Telekinetic Shocker — un Psychique qui serait détruit : payez 500 LP et détruisez cette carte à sa place.
        add(r, 84847656L, rule("guard", RestrictionKind.GUARDS_PAYING_500, (ctx, c) -> c.isFaceUp() && ctx.race(c) == MonsterRace.PSYCHIC));

        // Destructotron — seul Psychique à la End Phase : détruit ; 1000 LP : détruit une Magie/un Piège posé adverse.
        add(r, 11232355L,
                on("lonely", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> phase(ctx, e, Phase.END) && monsterUp(ctx.source()) && alonePsychic(ctx))
                        .resolve(ctx -> { if (monsterUp(ctx.source()) && alonePsychic(ctx)) ctx.destroy(ctx.source()); }),
                on("blast", IGNITION).destroysTargets().destroysSpellTraps(ctx -> true).cost(Cost.payLp(1000))
                        .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.opponent() && !c.isFaceUp()
                                && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Gladiator Beast Equeste — Invoqué par un Gladiator Beast : récupère un Gladiator Beast ; repart en fin de Battle Phase.
        add(r, 57731460L, List.of(
                com.ygocraft.cards.glas.GlasScriptsB.battledNote(),
                com.ygocraft.cards.glas.GlasScriptsB.onGladSummon("recall")
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && Filters.isArchetype(c, "Gladiator Beast")))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build(),
                com.ygocraft.cards.glas.GlasScriptsB.swap("Gladiator Beast Equeste")));
    }

    private static boolean alonePsychic(EffectContext ctx) {
        return mine(ctx, c -> ctx.race(c) == MonsterRace.PSYCHIC).size() == 1;
    }

    private static CardInstance psychicFoe(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null) return null;
        if (a.controller() == ctx.controller() && ctx.race(a) == MonsterRace.PSYCHIC) return t;
        return t.controller() == ctx.controller() && t.isFaceUp() && ctx.race(t) == MonsterRace.PSYCHIC ? a : null;
    }

    private static CardInstance captor(EffectContext ctx) {
        CardInstance m = ctx.state().card(ctx.cardCounter(ctx.source(), ATTACKER));
        if (m == null) m = ctx.state().card(ctx.previousCardCounter(ctx.source(), ATTACKER));
        return m != null && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp() && m.controller() == ctx.opponent() ? m : null;
    }

    private static List<CardInstance> targetedOwn(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null) return List.of();
        return link.targetUids().stream().map(ctx.state()::card)
                .filter(c -> c != null && c.zone().isOnField() && c.controller() == ctx.controller()).toList();
    }

    static void banishWhenLeaving(EffectContext ctx, CardInstance c, BattlePosition position) {
        if (!ctx.specialSummon(c, ctx.controller(), position)) return;
        int uid = c.uid, life = c.incarnation();
        ctx.restrictUntilEndOfTurn(RestrictionKind.BANISHED_WHEN_IT_LEAVES, (c2, x) -> x.uid == uid && x.incarnation() == life, Integer.MAX_VALUE);
    }

    private static EffectParts.CardFilter handMonster() {
        return (ctx, c) -> c.zone() == ZoneType.HAND && c != ctx.source() && c.owner == ctx.controller() && c.data.isMonster();
    }

    private static void golems(CardScriptRegistry r) {
        add(r, 22754505L, golem("Medium Piece Golem"));
        add(r, 58843503L, golem("Small Piece Golem"));
        // Big Piece Golem — sans Sacrifice si l'adversaire contrôle un monstre et vous aucun.
        add(r, 25247218L, rule("swift", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                (ctx, c) -> c.zone() == ZoneType.HAND && c == ctx.source() && me(ctx).monsters().isEmpty() && !foe(ctx).monsters().isEmpty()));

        // Multiple Piece Golem — fin de la Battle Phase : retour dans l'Extra Deck, les matériels reviennent.
        add(r, 71628381L, List.of(
                com.ygocraft.cards.glas.GlasScriptsB.battledNote(),
                on("split", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> com.ygocraft.cards.glas.GlasScriptsB.endOfBattleAfterFighting(ctx, e))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!monsterUp(self)) return;
                            var materials = ctx.fusionMaterialsOf(self);
                            boolean all = materials.size() >= 2 && materials.stream().allMatch(c -> c.zone() == ZoneType.GRAVEYARD);
                            List<BattlePosition> positions = all ? materials.stream().map(ctx::choosePosition).toList() : List.of();
                            ctx.returnToHand(self);
                            if (!all || ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() < materials.size()) return;
                            for (int i = 0; i < materials.size(); i++) ctx.specialSummon(materials.get(i), ctx.controller(), positions.get(i));
                        }).build()));
    }

    private static com.ygocraft.engine.effect.EffectDefinition.Builder golem(String other) {
        return on("piece", TRIGGER).optional().specialSummons()
                .when(TdgsScripts::summonedSelf)
                .condition(ctx -> !mine(ctx, c -> c.data.name().equals("Big Piece Golem")).isEmpty() && me(ctx).freeMonsterZone() >= 0
                        && me(ctx).deck().stream().anyMatch(c -> c.data.name().equals(other) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    var found = me(ctx).deck().stream().filter(c -> c.data.name().equals(other) && ctx.canBeSpecialSummoned(c)).toList();
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = found.getFirst();
                    if (!ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                    int uid = c.uid, life = c.incarnation();
                    ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                            (c2, x) -> x.uid == uid && x.incarnation() == life, Integer.MAX_VALUE);
                    ctx.shuffleDeck(ctx.controller());
                });
    }
}
