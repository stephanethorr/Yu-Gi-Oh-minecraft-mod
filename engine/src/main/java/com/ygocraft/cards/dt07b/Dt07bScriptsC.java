package com.ygocraft.cards.dt07b;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectContext.Until;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.FLIP;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Lot C (ABYR, DT07b, CBLZ, ZTIN). */
final class Dt07bScriptsC {
    private Dt07bScriptsC() {}

    static void register(CardScriptRegistry r) {
        constellar(r);
        evilswarm(r);
        xyz(r);
        spellsAndTraps(r);
        others(r);
    }

    // ------------------------------------------------------------------ Constellar

    private static void constellar(CardScriptRegistry r) {
        // Constellar Siat — procédure depuis la main ; une fois par tour : prend le Niveau d'un « Constellar ».
        // (« pas de Matériel Xyz sauf pour un Constellar » : lu par MaterialRules.)
        card(r, 44635489L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()),
                on("copy_level", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.controller() && c != ctx.source()
                                && (up(c) || c.zone() == ZoneType.GRAVEYARD) && c.data.isMonster() && named(c, "Constellar")
                                && c.data.monster().hasLevel() && ctx.level(c) != ctx.level(ctx.source())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), me = ctx.source();
                            if (!up(me) || !ctx.isStillValidTarget(t) || t.zone() == ZoneType.MONSTER_ZONE && !t.isFaceUp()) return;
                            ctx.setCardCounter(me, EffectContext.LEVEL_COUNTER,
                                    ctx.cardCounter(me, EffectContext.LEVEL_COUNTER) + ctx.level(t) - ctx.level(me));
                        }));

        // Constellar Rasalhague — Sacrifiez : Invoque un autre « Constellar » de la main ou du Cimetière en Défense.
        card(r, 70624184L, on("call", IGNITION).specialSummons().cost(Cost.tributeSelf())
                .condition(ctx -> up(ctx.source()) && !rasalOptions(ctx).isEmpty())
                .resolve(ctx -> summonOne(ctx, rasalOptions(ctx), BattlePosition.FACE_UP_DEFENSE)));

        // Constellar Leonis — une Invocation Normale « Constellar » en plus (une fois par tour).
        card(r, 17129783L, rule("extra", RestrictionKind.EXTRA_NORMAL_SUMMON,
                (ctx, c) -> c != ctx.source() && named(c, "Constellar")));

        // Constellar Acubens — Invoqué Normalement ou Spécialement : tous vos « Constellar » gagnent 500 ATK.
        card(r, 43513897L, on("pinch", TRIGGER).when(Dt07bScriptsC::summonedSelf)
                .resolve(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c.isFaceUp() && named(c, "Constellar")).forEach(c -> ctx.modifyStats(c, 500, 0))));

        // Constellar Alrescha — Invoqué Normalement : Invoque un « Constellar » de la main en Défense.
        card(r, 16906241L, on("call", TRIGGER).optional().canMissTiming().specialSummons().when(Dt07bScriptsC::normalSummonedSelf)
                .condition(ctx -> !constellarInHand(ctx).isEmpty())
                .resolve(ctx -> summonOne(ctx, constellarInHand(ctx), BattlePosition.FACE_UP_DEFENSE)));

        // Constellar Antares — Invoqué : reprend un « Constellar » du Cimetière.
        card(r, 42391240L, on("recall", TRIGGER).optional().canMissTiming().when(Dt07bScriptsC::summonedSelf)
                .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster() && named(c, "Constellar")))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Constellar Praesepe — Damage Step : détachez 1, le « Constellar » qui combat gagne 1000 ATK (jusqu'à l'End Phase).
        card(r, 2091298L, on("star", QUICK).oncePerTurn().allowedInDamageStep().cost(Cost.detach(1))
                .condition(ctx -> up(ctx.source()) && ctx.state().battleStep() == BattleStep.DAMAGE
                        && ctx.damageNotYetCalculated() && battlingConstellar(ctx) != null)
                .resolve(ctx -> {
                    CardInstance c = battlingConstellar(ctx);
                    if (c != null) ctx.modifyStatsUntil(c, 1000, 0, Until.END_OF_TURN);
                }));

        // Constellar Ptolemy M7 — aussi Invocable sur un Xyz « Constellar » (MaterialRules) ; détachez 1 : 1 monstre en main.
        card(r, 38495396L, on("return", IGNITION).oncePerTurn().cost(Cost.detach(1))
                .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), EffectContext.XYZ_ON_TOP) != ctx.state().turnNumber())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE
                        || c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Constellar Star Cradle — 2 « Constellar » du Cimetière en main ; pas de Battle Phase ce tour.
        card(r, 90156158L, on("activate", CARD_ACTIVATION)
                .cost(Cost.of(ctx -> ctx.state().phase() != Phase.MAIN2, EffectContext::noBattlePhaseThisTurn))
                .target(Targeting.exactly(2, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster() && named(c, "Constellar")))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));

        // Constellar Meteor — ce tour : le monstre adverse non détruit en combattant un « Constellar » retourne dans le Deck.
        card(r, 63545861L, on("activate", CARD_ACTIVATION).resolve(ctx -> {
            int[] pair = {0, 0};                                    // uid du monstre adverse, incarnation
            int turn = ctx.state().turnNumber();
            ctx.watchEvents(turn, (c2, e) -> {
                if (c2.state().turnNumber() != turn) return true;
                if (!(e instanceof DuelEvent.PhaseChanged p)) return false;
                if (p.timing() == DamageStepTiming.BEFORE_CALCULATION) {
                    CardInstance a = c2.attacker(), t = c2.attackTarget();
                    CardInstance foe = a == null || t == null ? null
                            : a.controller() != c2.controller() && named(t, "Constellar") ? a
                            : t.controller() != c2.controller() && named(a, "Constellar") ? t : null;
                    pair[0] = foe == null ? 0 : foe.uid;
                    pair[1] = foe == null ? 0 : foe.incarnation();
                } else if (p.timing() == DamageStepTiming.END && pair[0] != 0) {
                    CardInstance foe = c2.state().card(pair[0]);
                    pair[0] = 0;
                    if (foe != null && foe.zone() == ZoneType.MONSTER_ZONE && foe.incarnation() == pair[1])
                        c2.shuffleIntoDeckOf(foe, foe.owner);
                }
                return false;
            });
        }));
    }

    // ------------------------------------------------------------------ Evilswarm

    private static void evilswarm(CardScriptRegistry r) {
        // Evilswarm Castor — le tour où il est Invoqué Normalement : une Invocation Normale « lswarm » en plus.
        card(r, 79785958L, rule("extra", RestrictionKind.EXTRA_NORMAL_SUMMON,
                (ctx, c) -> c != ctx.source() && named(c, "lswarm") && ctx.normalOrFlipSummonedThisTurn(ctx.source())));

        // Evilswarm Obliviwisp — après le calcul : annule les effets du monstre combattu (même au Cimetière).
        card(r, 5284653L,
                on("track", CONTINUOUS).onEvent(EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p) || p.timing() != DamageStepTiming.BEFORE_CALCULATION) return;
                    CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                    CardInstance foe = a == ctx.source() ? t : t == ctx.source() ? a : null;
                    ctx.setCardCounter(ctx.source(), "wisp", foe != null && ctx.isEffectMonster(foe) ? foe.uid + 1 : 0);
                })),
                on("nullify", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && wispFoe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = wispFoe(ctx);
                            if (foe != null) ctx.negateEffectsAnywhere(foe);
                        }));

        // Evilswarm Azzathoth — FLIP : mélange dans le Deck 1 monstre Invoqué Spécialement.
        card(r, 42679662L, on("flip", FLIP)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && ctx.wasSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                }));

        // Evilswarm Thunderbird — quand une carte ou un effet est activé : bannie jusqu'à la prochaine Standby Phase, +300 ATK.
        card(r, 78663366L, on("warp", QUICK).hardOncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null && ctx.canBanish())
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (!up(me)) return;
                    BattlePosition position = me.position();
                    int uid = me.uid, player = ctx.controller(), turn = ctx.state().turnNumber();
                    boolean inStandby = ctx.state().phase() == Phase.STANDBY;
                    ctx.banish(me);
                    CardInstance gone = ctx.state().card(uid);
                    if (gone == null || gone.zone() != ZoneType.BANISHED) return;
                    int life = gone.incarnation();
                    ctx.watchEvents(turn + 1, (c2, e) -> {
                        if (!(e instanceof DuelEvent.PhaseChanged p) || p.phase() != Phase.STANDBY || p.timing() != null
                                || inStandby && c2.state().turnNumber() == turn) return false;
                        CardInstance back = c2.state().card(uid);
                        if (back == null || back.zone() != ZoneType.BANISHED || back.incarnation() != life) return true;
                        if (c2.returnToField(back, player, position)) {
                            CardInstance now = c2.state().card(uid);
                            if (now != null && now.zone() == ZoneType.MONSTER_ZONE && now.isFaceUp()) c2.modifyStats(now, 300, 0);
                        }
                        return true;
                    });
                }));

        // Evilswarm Salamandra — deux fois par tour : bannissez 1 monstre du Cimetière, +300 ATK jusqu'à la fin du tour adverse.
        card(r, 4058065L, on("scorch", IGNITION)
                .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("salamandra2"))
                .cost(Cost.choose("ygocraft.select.banish_graveyard",
                        ctx -> ctx.banishableGraveyardMonsters(CardFilter.ANY), 1, (ctx, chosen) -> {
                            ctx.markUsedThisTurn(ctx.usedThisTurn("salamandra1") ? "salamandra2" : "salamandra1");
                            chosen.forEach(ctx::banish);
                        }))
                .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 300, 0, Until.END_OF_NEXT_TURN); }));

        // Evilswarm Golem — une fois par tour : détruit 1 monstre non TÉNÈBRES de Niveau 5 ou plus.
        card(r, 31456110L, on("crush", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && !ctx.hasAttribute(c, Attribute.DARK)
                        && c.data.monster().hasLevel() && ctx.level(c) >= 5))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.level(t) >= 5 && !ctx.hasAttribute(t, Attribute.DARK)) ctx.destroy(t);
                }));

        // Evilswarm Coppelia — jamais Invocable Spécialement ; retiré par l'adversaire : prend le contrôle d'un monstre.
        card(r, 77841719L,
                rule("no_ss", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("revenge", TRIGGER).optional().allowedInDamageStep()
                        .when(Dt07bScriptsC::removedByOpponent)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.controlCanChange()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int uid = t.uid, life = t.incarnation(), from = t.controller();
                            if (!ctx.takeControl(t, null)) return;
                            // jusqu'à VOTRE prochaine End Phase
                            boolean mine = ctx.state().turnPlayer() == ctx.controller();
                            int turn = ctx.state().turnNumber() + (mine ? (ctx.state().phase() == Phase.END ? 2 : 0) : 1);
                            ctx.atEndPhaseOfTurn(turn, c2 -> {
                                CardInstance now = c2.state().card(uid);
                                if (now != null && now.zone() == ZoneType.MONSTER_ZONE && now.incarnation() == life) c2.giveControl(now, from);
                            });
                        }));
    }

    // ------------------------------------------------------------------ Xyz

    private static void xyz(CardScriptRegistry r) {
        // Tin Archduke — détachez 1 : change la position d'un monstre adverse (les FLIP ne s'activent pas).
        card(r, 66506689L, on("turn", QUICK).oncePerTurn().cost(Cost.detach(1))
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    if (!t.isFaceUp()) ctx.flipWithoutEffect(t, BattlePosition.FACE_UP_ATTACK);
                    else ctx.changePosition(t, t.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                }));

        // Evilswarm Thanatos — détachez 1 : insensible aux effets des autres monstres ce tour.
        card(r, 65884091L, on("shroud", QUICK).oncePerTurn().cost(Cost.detach(1))
                .condition(ctx -> up(ctx.source()))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (up(me)) ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_OTHER_MONSTER_EFFECTS, same(me));
                }));

        // Evilswarm Ophion — avec Matériel : aucun monstre Niveau 5+ Invoqué Spécialement ; détachez 1 : « Infestation ».
        card(r, 91279700L,
                rule("jaws", RestrictionKind.SPECIAL_SUMMON_BLOCKED, (ctx, c) -> ctx.overlayCount(ctx.source()) > 0
                        && c.data.isMonster() && c.data.monster().hasLevel() && ctx.level(c) >= 5),
                on("search", IGNITION).oncePerTurn().cost(Cost.detach(1))
                        .condition(ctx -> up(ctx.source()) && !deck(ctx, Dt07bScriptsC::infestation).isEmpty())
                        .resolve(ctx -> fetch(ctx, Dt07bScriptsC::infestation)));

        // Evilswarm Ouroboros — détachez 1 : un des 3 effets (chacun une fois tant qu'il reste face recto).
        card(r, 38273745L,
                ouroboros("ouro#bounce", "bounce", ctx -> true)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                ouroboros("ouro#hand", "hand", ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (!hand.isEmpty()) ctx.sendToGraveyard(hand.get(ctx.randomIndex(hand.size())));
                        }),
                ouroboros("ouro#banish", "banish", ctx -> ctx.canBanish())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }));

        // Starliege Paladynamo — détachez 2 : ATK 0 et effets annulés ; détruit par l'adversaire : piochez 1.
        card(r, 61344030L,
                on("drain", IGNITION).oncePerTurn().cost(Cost.detach(2))
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.effectiveAtk(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || ctx.effectiveAtk(t) <= 0) return;
                            ctx.setFinalAtk(t, 0);
                            ctx.negateEffects(t);
                        }),
                on("legacy", TRIGGER).allowedInDamageStep().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.source().owner == ctx.controller()
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller()
                                && ctx.destroyedOnFieldByOpponentThisTurn(ctx.source()))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Lightning Chidori — Invoqué par Xyz : 1 carte posée adverse sous le Deck ; détachez 1 : 1 carte face recto dessus.
        card(r, 22653490L,
                on("strike", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.sendToDeckBottom(t);
                        }),
                on("flash", IGNITION).oncePerTurn().cost(Cost.detach(1))
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.sendToDeckTop(t);
                        }));
    }

    // ------------------------------------------------------------------ Magies / Pièges

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Infestation Pandemic — vos « lswarm » face recto ignorent les autres Magies / Pièges ce tour.
        card(r, 27541267L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && named(c, "lswarm")))
                .resolve(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c.isFaceUp() && named(c, "lswarm")).toList().forEach(c -> {
                            ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_SPELLS, same(c));
                            ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_TRAPS_AURA, same(c));
                        })));

        // Infestation Terminus — bannit 1 « lswarm » à vous, renvoie 2 cartes adverses en main.
        card(r, 90934570L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.canBanish())
                .target(new Targeting(3, 3, (ctx, c) -> c.controller() == ctx.opponent() ? c.zone().isOnField() : terminusMine(ctx, c))
                        .withSetRule((ctx, s) -> s.stream().filter(c -> c.controller() == ctx.controller()).count() == 1
                                && s.stream().filter(c -> c.controller() == ctx.opponent()).count() == 2))
                .resolve(ctx -> {
                    CardInstance own = ctx.targets().stream().filter(c -> c.controller() == ctx.controller()).findFirst().orElse(null);
                    if (own == null || !ctx.isStillValidTarget(own) || !own.isFaceUp()) return;
                    int uid = own.uid;
                    List<CardInstance> theirs = ctx.targets().stream().filter(c -> c != own && ctx.isStillValidTarget(c)).toList();
                    ctx.banish(own);
                    CardInstance gone = ctx.state().card(uid);
                    if (gone != null && gone.zone() != ZoneType.BANISHED) return;
                    theirs.forEach(ctx::returnToHand);
                }));

        // Final Gesture — copie d'un monstre de Niveau 3 (effets annulés) ; le ciblé est détruit à l'End Phase.
        card(r, 23269426L, on("activate", CARD_ACTIVATION).specialSummons().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> room(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.monster().hasLevel()
                        && ctx.level(c) == 3 && !twins(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!room(ctx) || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    List<CardInstance> found = twins(ctx, t);
                    int uid = t.uid, life = t.incarnation();
                    if (!found.isEmpty()) {
                        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                        if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) ctx.negateEffects(c);
                    }
                    ctx.atEndPhase(c2 -> {
                        CardInstance now = c2.state().card(uid);
                        if (now != null && now.zone() == ZoneType.MONSTER_ZONE && now.incarnation() == life && now.isFaceUp()) c2.destroy(now);
                    });
                }));

        // The Humble Sentry — montrez votre main, mélangez 1 de ses cartes dans le Deck.
        card(r, 95642274L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> c != ctx.source()))
                .resolve(ctx -> {
                    List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.controller()).hand());
                    if (hand.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.shuffle_into_deck", hand, 1, 1).getFirst();
                    hand.forEach(ctx::reveal);
                    ctx.shuffleIntoDeckOf(c, c.owner);
                }));

        // The Big Cattle Drive — piochez 1 par Type (Bête, Bête-Guerrier, Bête Ailée) ; aucune autre Magie / Piège ce tour.
        card(r, 82386016L, on("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> herds(ctx) > 0 && ctx.state().player(ctx.controller()).deck().size() >= herds(ctx)
                        && ctx.activationsThisTurn().stream().noneMatch(a -> a.player() == ctx.controller() && !a.negated() && spellOrTrap(ctx.state().card(a.uid()))))
                .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED,
                        (c2, c) -> c.controller() == c2.controller() && c != c2.source() && spellOrTrap(c))))
                .resolve(ctx -> { int n = herds(ctx); if (n > 0) ctx.draw(ctx.controller(), n); }));

        // March of the Monarchs — vos monstres Invoqués par Sacrifice sont protégés ; pas d'Invocation depuis l'Extra Deck.
        card(r, 19870120L,
                on("activate", CARD_ACTIVATION),
                rule("no_target", RestrictionKind.CANNOT_BE_TARGETED, Dt07bScriptsC::monarch),
                rule("no_destroy", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, Dt07bScriptsC::monarch),
                rule("no_extra", RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                        (ctx, c) -> c.zone() == ZoneType.EXTRA_DECK && c.owner == ctx.controller()));

        // Kickfire — compteurs quand vos monstres FEU sont détruits par un effet ; Standby : envoyez-le, 1000 par compteur.
        card(r, 11501629L,
                on("activate", CARD_ACTIVATION),
                on("load", CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    CardInstance me = ctx.source();
                    if (me.zone() != ZoneType.SPELL_TRAP_ZONE || !me.isFaceUp() || ctx.usedThisTurn("kickfire")) return;
                    int n = (int) events.stream().filter(e -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle()
                            && blazeLost(ctx, ctx.state().card(d.uid()))).count();
                    if (n == 0) return;
                    ctx.markUsedThisTurn("kickfire");
                    ctx.setCardCounter(me, COUNTER, ctx.cardCounter(me, COUNTER) + n);
                })),
                on("burn", QUICK).inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && ctx.state().phase() == Phase.STANDBY && ctx.cardCounter(ctx.source(), COUNTER) > 0)
                        .cost(Cost.sending(Cost.of(ctx -> true, ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), COUNTER));
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000 * ctx.costValue())));

        // One-Shot Wand — Magicien équipé +800 ; après son combat : détruisez-la et piochez 1.
        CardFilter caster = Filters.faceUpMonster().and(Filters.race(MonsterRace.SPELLCASTER));
        r.register(SimpleScript.of(36042825L,
                MrdScripts.equipActivation(caster, 800, 0),
                LobScripts.equipOnlyTo(caster),
                on("track", CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p) || p.timing() != DamageStepTiming.BEFORE_CALCULATION) return;
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    ctx.setCardCounter(ctx.source(), "wand", m != null && (m == ctx.attacker() || m == ctx.attackTarget()) ? m.uid + 1 : 0);
                })).build(),
                on("shot", TRIGGER).optional().allowedInDamageStep().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION && wandFought(ctx))
                        .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            // le monstre détruit au combat a déjà emporté la baguette (le moteur détruit au calcul) : la pioche reste due
                            if (me.zone() == ZoneType.SPELL_TRAP_ZONE && !ctx.destroy(me)) return;
                            ctx.draw(ctx.controller(), 1);
                        }).build()));
    }

    // ------------------------------------------------------------------ autres monstres

    private static void others(CardScriptRegistry r) {
        // Tin Goldfish — Invoqué Normalement : Invoque un Niveau 4 de la main.
        card(r, 18063928L, on("school", TRIGGER).optional().canMissTiming().specialSummons().when(Dt07bScriptsC::normalSummonedSelf)
                .condition(ctx -> !level4InHand(ctx).isEmpty())
                .resolve(ctx -> summonOne(ctx, level4InHand(ctx), null)));

        // Planet Pathfinder — Sacrifiez : ajoute une Magie de Terrain.
        card(r, 97526666L, on("scout", IGNITION).cost(Cost.tributeSelf())
                .condition(ctx -> up(ctx.source()) && !deck(ctx, Dt07bScriptsC::fieldSpell).isEmpty())
                .resolve(ctx -> fetch(ctx, Dt07bScriptsC::fieldSpell)));

        // Phoenix Beast Gairuda — +300 ATK pendant la Damage Step quand il attaque un monstre.
        card(r, 43791861L, on("dive", CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.state().battleStep() == BattleStep.DAMAGE
                && ctx.attacker() == ctx.source() && ctx.attackTarget() != null ? 300 : 0, ctx -> 0));

        // Ape Magician — jamais Invocable Spécialement ; envoie 1 monstre de la main : vole un monstre en Défense.
        card(r, 31975743L,
                rule("no_ss", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("hypnotize", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.source().position().isAttack())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                                ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster()).toList(), 1,
                                (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst()))))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()
                                && c.position().isDefense() && ctx.controlCanChange()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || !t.position().isDefense()) return;
                            if (ctx.takeControl(t, Until.END_OF_TURN)) ctx.lockPositionThisTurn(t);
                        }));

        // Bull Blader — attaque impliquant cette carte et un monstre : ni dommages, et le monstre adverse est détruit.
        card(r, 36088082L, on("gore", TRIGGER).optional().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() > 0
                        && (a.attackerUid() == ctx.source().uid || a.targetUid() == ctx.source().uid))
                .resolve(ctx -> {
                    CardInstance me = ctx.source(), a = ctx.attacker(), t = ctx.attackTarget();
                    if (!up(me) || a != me && t != me) return;
                    ctx.preventBattleDamage(0);
                    ctx.preventBattleDamage(1);
                    CardInstance first = a == me ? t : a;
                    int[] foe = {first == null ? 0 : first.uid};
                    int turn = ctx.state().turnNumber(), mine = me.uid;
                    ctx.watchEvents(turn, (c2, e) -> {
                        if (c2.state().turnNumber() != turn) return true;
                        if (!(e instanceof DuelEvent.PhaseChanged p)) return false;
                        if (p.timing() == DamageStepTiming.BEFORE_CALCULATION) {          // après un replay : le combat réel
                            CardInstance x = c2.attacker(), y = c2.attackTarget();
                            if (x != null && y != null) foe[0] = x.uid == mine ? y.uid : y.uid == mine ? x.uid : foe[0];
                            return false;
                        }
                        if (p.timing() != DamageStepTiming.AFTER_CALCULATION) return false;
                        CardInstance victim = c2.state().card(foe[0]);
                        if (victim != null && victim.zone() == ZoneType.MONSTER_ZONE) c2.destroy(victim);
                        return true;
                    });
                }));

        // Zubaba Buster — dommages de combat : détruit le monstre face recto le plus faible, perd 800 ATK.
        card(r, 57036718L,
                on("track", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.BattleDamage d && d.sourceUid() == ctx.source().uid && d.player() == ctx.opponent())
                        ctx.setCardCounter(ctx.source(), "zubaba", 1);
                }),
                on("bust", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && up(ctx.source()) && ctx.cardCounter(ctx.source(), "zubaba") == 1)
                        .resolve(ctx -> {
                            List<CardInstance> up = ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
                            if (up.isEmpty()) {
                                ctx.setCardCounter(ctx.source(), "zubaba", 0);
                                return;
                            }
                            int low = up.stream().mapToInt(ctx::effectiveAtk).min().orElse(0);
                            List<CardInstance> weakest = up.stream().filter(c -> ctx.effectiveAtk(c) == low).toList();
                            CardInstance t = weakest.size() == 1 ? weakest.getFirst()
                                    : ctx.select("ygocraft.select.destroy", weakest, 1, 1).getFirst();
                            ctx.setCardCounter(ctx.source(), "zubaba", 0);
                            if (ctx.destroy(t) && t != ctx.source() && up(ctx.source())) ctx.modifyStats(ctx.source(), -800, 0);
                        }));

        // Bonfire Colossus — procédure si vous avez un monstre FEU ; Invoqué Spécialement : détruit 2 de vos monstres FEU.
        card(r, 59834564L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.FIRE))),
                on("ashes", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER).destroysTargets()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .target(Targeting.exactly(2, (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.hasAttribute(c, Attribute.FIRE)))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && c.isFaceUp()
                                && c.controller() == ctx.controller() && ctx.hasAttribute(c, Attribute.FIRE)).toList())));
    }

    // ------------------------------------------------------------------ aides

    /** Compteurs affichés par le client (« Compteurs : N »), comme ceux de CRV. */
    private static final String COUNTER = com.ygocraft.cards.crv.CrvScriptsE.COUNTER;

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter affected) {
        return on(key, CONTINUOUS).restriction(kind, affected);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean named(CardInstance c, String archetype) { return Filters.isArchetype(c, archetype); }

    private static boolean mine(EffectContext ctx, CardInstance c, ZoneType zone) {
        return c.zone() == zone && c.owner == ctx.controller();
    }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    /** « ce monstre-là » pour un effet « ce tour » : même carte, même passage sur le Terrain. */
    private static CardFilter same(CardInstance m) {
        int uid = m.uid, life = m.incarnation();
        return (ctx, c) -> c.uid == uid && c.incarnation() == life;
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type().isSpecial());
    }

    private static boolean normalSummonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static List<CardInstance> hand(EffectContext ctx, Predicate<CardInstance> f, BattlePosition position) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && f.test(c) && ctx.canBeSpecialSummoned(c, position)).toList();
    }

    private static List<CardInstance> constellarInHand(EffectContext ctx) {
        return room(ctx) ? hand(ctx, c -> named(c, "Constellar"), BattlePosition.FACE_UP_DEFENSE) : List.of();
    }

    private static List<CardInstance> level4InHand(EffectContext ctx) {
        return room(ctx) ? hand(ctx, c -> c.data.monster().hasLevel() && ctx.level(c) == 4, BattlePosition.FACE_UP_ATTACK) : List.of();
    }

    /** Appelable aussi avant le Sacrifice (la zone de Rasalhague se libère) : jamais un autre Rasalhague. */
    private static List<CardInstance> rasalOptions(EffectContext ctx) {
        return java.util.stream.Stream.concat(ctx.state().player(ctx.controller()).hand().stream(),
                        ctx.state().player(ctx.controller()).graveyard().stream())
                .filter(c -> c.data.isMonster() && named(c, "Constellar") && !Filters.hasName(c, ctx.source().data.name())
                        && ctx.canBeSpecialSummonedWithout(c, ctx.source())).toList();
    }

    private static void summonOne(EffectContext ctx, List<CardInstance> options, BattlePosition forced) {
        if (options.isEmpty() || !room(ctx)) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        ctx.specialSummon(c, ctx.controller(), forced == null ? ctx.choosePosition(c) : forced);
    }

    private static CardInstance battlingConstellar(EffectContext ctx) {
        CardInstance a = ctx.attacker();
        if (a == null) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : ctx.attackTarget();
        return mine != null && up(mine) && mine.controller() == ctx.controller() && named(mine, "Constellar") ? mine : null;
    }

    private static CardInstance wispFoe(EffectContext ctx) {
        int uid = Math.max(ctx.cardCounter(ctx.source(), "wisp"), ctx.previousCardCounter(ctx.source(), "wisp"));
        return uid == 0 ? null : ctx.state().card(uid - 1);
    }

    private static boolean wandFought(EffectContext ctx) {
        CardInstance me = ctx.source();
        if (me.zone() == ZoneType.SPELL_TRAP_ZONE)
            return me.isFaceUp() && ctx.equippedMonster(me) != null
                    && ctx.cardCounter(me, "wand") == ctx.equippedMonster(me).uid + 1;
        int holder = ctx.previousCardCounter(me, "wand") - 1;
        CardInstance m = holder < 0 ? null : ctx.state().card(holder);
        return me.zone() == ZoneType.GRAVEYARD && m != null && m.zone() == ZoneType.GRAVEYARD && ctx.wasDestroyedByBattleThisTurn(m)
                && ctx.equipHolderWhenItLeftTheField(me) == holder;
    }

    private static boolean removedByOpponent(EffectContext ctx, DuelEvent e) {
        CardInstance me = ctx.source();
        if (ctx.controllerWhenItLeftTheField(me) != ctx.controller()) return false;
        if (e instanceof DuelEvent.CardDestroyed d) return d.byBattle() && d.uid() == me.uid;
        return e instanceof DuelEvent.CardMoved m && m.uid() == me.uid && m.from() == ZoneType.MONSTER_ZONE
                && ctx.removedByOpponentEffect(me);
    }

    private static List<CardInstance> deck(EffectContext ctx, Predicate<CardInstance> f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(f).toList();
    }

    private static void fetch(EffectContext ctx, Predicate<CardInstance> wanted) {
        List<CardInstance> found = deck(ctx, wanted);
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
        ctx.reveal(c);
        ctx.returnToHand(c);
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean infestation(CardInstance c) { return !c.data.isMonster() && named(c, "Infestation"); }

    private static boolean fieldSpell(CardInstance c) { return c.data.isSpell() && c.data.spellType() == SpellType.FIELD; }

    private static EffectDefinition.Builder ouroboros(String key, String option,
                                                      com.ygocraft.engine.effect.EffectParts.Condition possible) {
        return on(key, IGNITION)
                .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("ouroboros") && !ctx.usedWhileFaceUp(option) && possible.test(ctx))
                .cost(Cost.detachAnd(1, ctx -> true, ctx -> {
                    ctx.markUsedThisTurn("ouroboros");
                    ctx.markUsedWhileFaceUp(option);
                }));
    }

    private static boolean terminusMine(EffectContext ctx, CardInstance c) { return up(c) && named(c, "lswarm"); }

    private static List<CardInstance> twins(EffectContext ctx, CardInstance t) {
        String name = Filters.nameOf(t);
        return java.util.stream.Stream.concat(ctx.state().player(ctx.controller()).hand().stream(),
                        ctx.state().player(ctx.controller()).graveyard().stream())
                .filter(c -> c.data.isMonster() && Filters.hasName(c, name) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean spellOrTrap(CardInstance c) { return c != null && (c.data.isSpell() || c.data.isTrap()); }

    private static int herds(EffectContext ctx) {
        return (int) ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).map(ctx::race)
                .filter(x -> x == MonsterRace.BEAST || x == MonsterRace.BEAST_WARRIOR || x == MonsterRace.WINGED_BEAST)
                .distinct().count();
    }

    private static boolean monarch(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && ctx.wasTributeSummoned(c);
    }

    private static boolean blazeLost(EffectContext ctx, CardInstance c) {
        return c != null && c.data.isMonster() && c.data.monster().attribute() == Attribute.FIRE
                && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                && ctx.leftFieldByEffect(c);      // parti d'une Zone Monstre
    }
}
