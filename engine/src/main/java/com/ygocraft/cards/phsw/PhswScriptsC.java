package com.ygocraft.cards.phsw;

import com.ygocraft.cards.exvc.ExvcScriptsB;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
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
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Photon Shockwave, lot C (et les cartes SDGU, J908 et LC02 du lot). */
final class PhswScriptsC {
    private PhswScriptsC() {}

    private static boolean darkWorld(CardInstance c) { return Filters.isArchetype(c, "Dark World"); }

    private static boolean aquatic(MonsterRace r) {
        return r == MonsterRace.FISH || r == MonsterRace.SEA_SERPENT || r == MonsterRace.AQUA;
    }

    private static boolean normalSummon(DuelEvent.Summoned s) {
        return s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE;
    }

    private static boolean myStandby(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.timing() == null
                && ctx.state().turnPlayer() == ctx.controller();
    }

    /** « If this card is discarded to the Graveyard by a card effect » ; {@code byOpponent} : seulement par un effet adverse. */
    private static EffectDefinition.Builder discarded(String key, boolean byOpponent) {
        return on(key, TRIGGER).when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid
                && s.from() == ZoneType.HAND && ctx.source().zone() == ZoneType.GRAVEYARD && (!byOpponent || s.byPlayer() == ctx.opponent()));
    }

    private static boolean byOpponent(EffectContext ctx) {
        return ctx.triggerEvents().stream().anyMatch(e -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid
                && s.byPlayer() == ctx.opponent());
    }

    static void register(CardScriptRegistry r) {
        darkWorld(r);
        monsters(r);
        spellsAndTraps(r);
    }

    /** Grapha : regarde 1 carte au hasard de la main adverse ; un monstre peut être Invoqué de votre côté. */
    private static void lookAndSteal(EffectContext ctx) {
        List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
        if (hand.isEmpty()) return;
        CardInstance c = hand.get(ctx.randomIndex(hand.size()));
        boolean can = c.data.isMonster() && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(c);
        if (!ctx.selectRevealed(ctx.controller(), can ? "ygocraft.select.special_summon" : "ygocraft.select.look_at",
                List.of(c), 0, 1).isEmpty() && can)
            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    // ------------------------------------------------------------------ Dark World (SDGU, PHSW)

    private static void darkWorld(CardScriptRegistry r) {
        // Grapha, Dragon Lord of Dark World
        add(r, 34230233L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> ctx.source().zone() == ZoneType.GRAVEYARD && mats.size() == 1
                        && monsterUp(mats.getFirst()) && mats.getFirst().controller() == ctx.controller() && darkWorld(mats.getFirst())
                        && !Filters.hasName(mats.getFirst(), "Grapha, Dragon Lord of Dark World")),
                on("from_gy", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_ALSO_FROM_GRAVEYARD, Filters.self()),
                on("returns", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_RETURNS_TO_HAND, Filters.self()),
                discarded("breath", false).specialSummons().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            boolean steals = byOpponent(ctx);
                            if (!ctx.isStillValidTarget(t) || !ctx.destroy(t) || !steals) return;
                            ctx.andThen(next -> lookAndSteal(next));
                        }));

        // Snoww, Unlight of Dark World
        add(r, 60228941L, discarded("snow", true).optional().specialSummons()
                .condition(ctx -> !deck(ctx, (x, c) -> darkWorld(c)).isEmpty())
                .target(new Targeting(0, 1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && c.data.isMonster()
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    search(ctx, (x, c) -> darkWorld(c));
                    if (ctx.targets().isEmpty()) return;
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }));

        // Ceruli, Guru of Dark World — Invoqué chez l'adversaire, c'est « son » adversaire (nous) qui défausse.
        add(r, 7623640L,
                discarded("defect", false).specialSummons().resolve(ctx -> {
                    CardInstance c = ctx.source();
                    if (c.zone() == ZoneType.GRAVEYARD && ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0
                            && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE))
                        ctx.specialSummon(c, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE);
                }),
                on("toll", TRIGGER).makesDiscard()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || !s.type().isSpecial()) return false;
                            CardInstance by = ctx.specialSummonedByEffectOf(ctx.source());
                            return by != null && darkWorld(by);
                        })
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (!hand.isEmpty()) ctx.discard(ctx.select(ctx.opponent(), "ygocraft.select.discard", hand, 1, 1).getFirst());
                        }));

        // The Gates of Dark World
        CardFilter fiend = (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND;
        add(r, 33017655L,
                on("activate", CARD_ACTIVATION),
                on("aura", CONTINUOUS).aura(new com.ygocraft.engine.effect.EffectParts.StatAura(Filters.faceUpMonster().and(fiend), 300, 300)),
                on("trade", IGNITION).oncePerTurn().drawsCards().makesDiscard()
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.canBanishFromGraveyard() && !me(ctx).deck().isEmpty()
                                && me(ctx).hand().stream().anyMatch(c -> fiend.test(ctx, c)))
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.banishableGraveyardMonsters(fiend), 1,
                                (ctx, l) -> ctx.banish(l.getFirst())))
                        .resolve(ctx -> {
                            List<CardInstance> fiends = me(ctx).hand().stream().filter(c -> fiend.test(ctx, c)).toList();
                            if (fiends.isEmpty()) return;
                            ctx.discard(ctx.select("ygocraft.select.discard", fiends, 1, 1).getFirst());
                            ctx.then();
                            ctx.draw(ctx.controller(), 1);
                        }));

        // Latinum, Exarch of Dark World
        add(r, 15667446L, discarded("return", true).specialSummons()
                .target(new Targeting(0, 1, (ctx, c) -> monsterUp(c) && ctx.race(c) == MonsterRace.FIEND))
                .resolve(ctx -> {
                    CardInstance c = ctx.source();
                    if (c.zone() != ZoneType.GRAVEYARD || me(ctx).freeMonsterZone() < 0 || !ctx.canBeSpecialSummoned(c)
                            || !ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                    if (!ctx.targets().isEmpty() && ctx.isStillValidTarget(ctx.target(0)) && monsterUp(ctx.target(0)))
                        ctx.modifyStats(ctx.target(0), 500, 0);
                }));
    }

    // ------------------------------------------------------------------ monstres

    private static void monsters(CardScriptRegistry r) {
        // Meklord Emperor Wisel
        add(r, 68140974L,
                on("procedure", CONTINUOUS).cannotNormalSummon(),
                ExvcScriptsB.onlyProperly(),
                ExvcScriptsB.emperorCall(),
                on("alone", CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c != ctx.source()
                        && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()),
                ExvcScriptsB.equipSynchro(),
                ExvcScriptsB.equippedAtk(),
                on("null", QUICK).allowedInDamageStep().oncePerTurn()
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return monsterUp(ctx.source()) && link != null && link.controller() == ctx.opponent()
                                    && link.source().data.isSpell() && link.effect().type() == CARD_ACTIVATION;
                        })
                        .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }));

        // Junk Defender
        add(r, 68120130L,
                on("rush", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> {
                            if (ctx.source().zone() != ZoneType.HAND || !(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() > 0) return false;
                            CardInstance atk = ctx.state().card(a.attackerUid());
                            return atk != null && atk.controller() == ctx.opponent();
                        })
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (s.zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(s))
                                ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                        }),
                on("guard", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.damageNotYetCalculated())
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 0, 300, EffectContext.Until.END_OF_TURN); }));

        // Infernity Knight
        add(r, 71341529L, on("revive", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 2, (ctx, l) -> l.forEach(ctx::discard)))
                .resolve(ctx -> {
                    CardInstance s = ctx.source();
                    if (s.zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(s))
                        ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                }));

        // Metaion, the Timelord
        add(r, 74530899L,
                on("deck", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_DECK, Filters.self()),
                on("free", CONTINUOUS).restriction(RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                        (ctx, c) -> ctx.state().player(ctx.controller()).monsters().isEmpty()),
                on("battle", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                on("effect", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, Filters.self()),
                on("no_damage", CONTINUOUS).restriction(RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES,
                        (ctx, c) -> c == ctx.source() && !c.position().isDefense()),
                on("mark", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance me = ctx.source();
                    if (monsterUp(me) && e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                            && (ctx.attacker() == me || ctx.attackTarget() == me))
                        ctx.setCardCounter(me, "battled", ctx.state().turnNumber());
                }),
                on("sweep", TRIGGER).inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                                && monsterUp(ctx.source()) && ctx.cardCounter(ctx.source(), "battled") == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            int n = 0;
                            for (CardInstance c : ctx.state().monstersOnField().stream().filter(c -> c != ctx.source()).toList()) {
                                int uid = c.uid;
                                ctx.returnToHand(c);
                                CardInstance now = ctx.state().card(uid);
                                if (now == null || now.zone() != ZoneType.MONSTER_ZONE) n++;
                            }
                            if (n > 0) ctx.inflictDamage(ctx.opponent(), 300 * n);
                        }),
                on("leave", TRIGGER).oncePerTurn().when(PhswScriptsC::myStandby)
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source())) return;
                            ctx.sendToDeckBottom(ctx.source());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Friller Rabca
        add(r, 93830681L, on("parry", TRIGGER).optional().hardOncePerTurn()
                .when((ctx, e) -> {
                    if (ctx.source().zone() != ZoneType.GRAVEYARD || !(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() <= 0
                            || !ctx.canBanishFromGraveyard()) return false;
                    CardInstance t = ctx.state().card(a.targetUid());
                    return t != null && monsterUp(t) && t.controller() == ctx.controller() && aquatic(ctx.race(t));
                })
                .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.attacker() == t && ctx.negateAttack())
                        ctx.modifyStatsUntil(t, -500, 0, EffectContext.Until.END_OF_NEXT_TURN);
                }));

        // D.D. Telepon
        add(r, 51701885L, on("call", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.BANISHED
                        && m.from().isOnField() && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                .condition(ctx -> !deck(ctx, PhswScriptsC::smallPsychic).isEmpty() && ctx.canBanish())
                .resolve(ctx -> {
                    List<CardInstance> found = deck(ctx, PhswScriptsC::smallPsychic);
                    if (found.isEmpty()) return;
                    int uid = ctx.select("ygocraft.select.banish_from_deck", found, 1, 1).getFirst().uid;
                    ctx.banish(ctx.state().card(uid));
                    ctx.shuffleDeck(ctx.controller());
                    CardInstance b = ctx.state().card(uid), tele = ctx.source();
                    if (b == null || b.zone() != ZoneType.BANISHED) return;
                    int life = b.incarnation(), teleLife = tele.incarnation(), teleUid = tele.uid, turn = ctx.state().turnNumber();
                    ctx.watchEvents(turn + 2, (c2, e) -> {
                        if (!myStandby(c2, e) || c2.state().turnNumber() == turn) return false;
                        CardInstance d = c2.state().card(teleUid), m = c2.state().card(uid);
                        if (d != null && d.zone() == ZoneType.BANISHED && d.incarnation() == teleLife && m != null && m.zone() == ZoneType.BANISHED
                                && m.incarnation() == life && c2.state().player(c2.controller()).freeMonsterZone() >= 0 && c2.canBeSpecialSummoned(m))
                            c2.applyOutsideChain(c3 -> c3.specialSummon(m, c3.controller(), c3.choosePosition(m)));
                        return true;
                    });
                }));

        // Kagetokage
        add(r, 94656263L,
                on("procedure", CONTINUOUS).cannotNormalSummon(),
                on("no_synchro", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SYNCHRO_MATERIAL, Filters.self()),
                on("follow", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> {
                            if (ctx.source().zone() != ZoneType.HAND || !(e instanceof DuelEvent.Summoned s) || !normalSummon(s)
                                    || s.player() != ctx.controller()) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            return m != null && monsterUp(m) && ctx.level(m) == 4;
                        })
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (s.zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0) ctx.specialSummonProperly(s, ctx.controller(), ctx.choosePosition(s));
                        }));

        // Lion Alligator
        add(r, 4611269L, on("pierce", CONTINUOUS).restriction(RestrictionKind.PIERCING, (ctx, c) ->
                monsterUp(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.REPTILE
                        && ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(o -> o != ctx.source() && o.isFaceUp() && ctx.race(o) == MonsterRace.REPTILE)));

        // Thunder End Dragon
        add(r, 698785L, on("end", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> monsterUp(ctx.source()) && ctx.state().monstersOnField().size() > 1)
                .cost(Cost.detach(1))
                .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream().filter(c -> c != ctx.source()).toList())));
    }

    private static boolean smallPsychic(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.monster().race() == MonsterRace.PSYCHIC && c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1500;
    }

    // ------------------------------------------------------------------ Magies / Pièges

    private static CardInstance summonedWarrior(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.Summoned s && normalSummon(s) && s.player() == ctx.controller()) {
                CardInstance m = ctx.state().card(s.uid());
                if (m != null && monsterUp(m) && ctx.race(m) == MonsterRace.WARRIOR && ctx.levelAtMost(m, 4)) return m;
            }
        return null;
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Copy Knight
        add(r, 21843307L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> summonedWarrior(ctx) != null && me(ctx).freeMonsterZone() >= 0)
                .cost(Cost.of(ctx -> summonedWarrior(ctx) != null, ctx -> ctx.setCostValue(summonedWarrior(ctx).uid)))
                .resolve(ctx -> {
                    CardInstance m = ctx.state().card(ctx.costValue()), self = ctx.source();
                    if (m == null) return;
                    int level = m.zone() == ZoneType.MONSTER_ZONE ? ctx.level(m) : m.data.monster().level();
                    String name = Filters.nameOf(m);
                    MonsterData as = new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT, MonsterRace.WARRIOR, level, 0, 0,
                            0, 0, Set.of(), 0, List.of(), 0);
                    if (ctx.specialSummonAsTrapMonster(as, ctx.choosePosition(self))) ctx.rename(self, name);
                }));

        // Shard of Greed
        add(r, 33904024L,
                on("activate", CARD_ACTIVATION),
                on("greed", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance me = ctx.source();
                    if (me.zone() == ZoneType.SPELL_TRAP_ZONE && me.isFaceUp() && e instanceof DuelEvent.CardDrawn d
                            && d.player() == ctx.controller() && ctx.state().phase() == Phase.DRAW && !ctx.drawnByEffect(d))
                        ctx.setCardCounter(me, "shown_greed", ctx.cardCounter(me, "shown_greed") + 1);
                }),
                on("cash", IGNITION).drawsCards()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && ctx.cardCounter(ctx.source(), "shown_greed") >= 2 && me(ctx).deck().size() >= 2)
                        .cost(Cost.sending(Cost.of(ctx -> ctx.cardCounter(ctx.source(), "shown_greed") >= 2, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // Eisbahn
        add(r, 54059040L,
                on("activate", CARD_ACTIVATION),
                on("slip", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() != SummonType.FLIP && ctx.source().isFaceUp()
                                && slips(ctx, s.uid()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return;
                            for (DuelEvent e : ctx.triggerEvents())
                                if (e instanceof DuelEvent.Summoned s && s.type() != SummonType.FLIP && slips(ctx, s.uid()))
                                    ctx.changePosition(ctx.state().card(s.uid()), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Dark Scheme
        add(r, 69402394L, on("activate", CARD_ACTIVATION).drawsCards().makesDiscard()
                .condition(ctx -> {
                    for (int p = 0; p < 2; p++) {
                        var ps = ctx.state().player(p);
                        if (ps.hand().stream().filter(c -> c != ctx.source()).count() < 2 || ps.deck().size() < 2) return false;
                    }
                    return true;
                })
                .resolve(ctx -> {
                    var foe = ctx.state().player(ctx.opponent());
                    if (!foe.hand().isEmpty()) {
                        var paid = ctx.select(ctx.opponent(), "ygocraft.select.discard_or_negate", foe.hand(), 0, 1);
                        if (!paid.isEmpty()) { ctx.discard(paid.getFirst()); return; }
                    }
                    List<CardInstance> thrown = new java.util.ArrayList<>();
                    for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                        var hand = ctx.state().player(p).hand();
                        thrown.addAll(ctx.select(p, "ygocraft.select.discard", hand, Math.min(2, hand.size()), Math.min(2, hand.size())));
                    }
                    thrown.forEach(ctx::discard);
                    ctx.then();
                    ctx.draw(ctx.controller(), 2);
                    ctx.draw(ctx.opponent(), 2);
                }));

        // One Day of Peace
        add(r, 33782437L, on("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> !me(ctx).deck().isEmpty() && !ctx.state().player(ctx.opponent()).deck().isEmpty())
                .resolve(ctx -> {
                    ctx.draw(ctx.controller(), 1);
                    ctx.draw(ctx.opponent(), 1);
                    int last = ctx.state().turnNumber() + 1;
                    ctx.preventAllDamageTo(ctx.controller(), last);
                    ctx.preventAllDamageTo(ctx.opponent(), last);
                }));

        // Dragonic Tactics
        CardFilter bigDragon = (ctx, c) -> c.data.isMonster() && c.data.monster().race() == MonsterRace.DRAGON && ctx.levelAtMost(c, 8)
                && !ctx.levelAtMost(c, 7);
        add(r, 72549351L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !summonable(ctx, me(ctx).deck(), bigDragon).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters().stream()
                        .filter(c -> ctx.race(c) == MonsterRace.DRAGON).toList(), 2, (ctx, l) -> l.forEach(ctx::tribute)))
                .resolve(ctx -> summonFromDeck(ctx, bigDragon)));

        // Space Cyclone
        add(r, 69176131L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !materials(ctx).isEmpty())
                .resolve(ctx -> {
                    var units = materials(ctx);
                    if (!units.isEmpty()) ctx.detachMaterial(ctx.select("ygocraft.select.detach", units, 1, 1).getFirst());
                }));
    }

    private static boolean slips(EffectContext ctx, int uid) {
        CardInstance m = ctx.state().card(uid);
        return m != null && monsterUp(m) && !m.position().isDefense() && !ctx.hasAttribute(m, Attribute.WATER)
                && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.WATER));
    }

    private static List<CardInstance> materials(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().flatMap(c -> c.overlayUnits().stream()).toList();
    }
}
