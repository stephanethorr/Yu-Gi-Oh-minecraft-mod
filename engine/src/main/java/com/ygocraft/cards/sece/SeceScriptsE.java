package com.ygocraft.cards.sece;

import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.cards.rgbt.RgbtScriptsD;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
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
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Secrets of Eternity, lot E. */
final class SeceScriptsE {
    private SeceScriptsE() {}

    private static final String VOID = "Infernoid", ABYSS = "Burning Abyss", UA = "U.A.", DESKBOT = "Deskbot";

    static final CardData INFERNOID_TOKEN = CardData.monster(34822851L, "Infernoid Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.FIRE, MonsterRace.FIEND, 1, 0, 0), "");

    static void register(CardScriptRegistry r) {
        infernoids(r);
        burningAbyss(r);
        ua(r);
        others(r);
    }

    // ------------------------------------------------------------------ Infernoid

    private static boolean myVoid(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, VOID);
    }

    private static void infernoids(CardScriptRegistry r) {
        // Void Seer
        add(r, 8437145L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, SeceScriptsE::myVoid))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !myVoid(ctx, t)) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_OPPONENT_CARDS,
                                    (c2, c) -> c.uid == uid && c.incarnation() == life && c.zone() == ZoneType.MONSTER_ZONE);
                        }),
                rule("guard", RestrictionKind.BANISH_SELF_INSTEAD_OF_EFFECT,
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && Filters.isArchetype(c, VOID)));
        // Void Expansion
        CardFilter lowerThanBest = (ctx, c) -> myVoid(ctx, c) && me(ctx).monsters().stream()
                .anyMatch(o -> myVoid(ctx, o) && ctx.level(o) > ctx.level(c));
        add(r, 34822850L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("token", EffectType.TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> standby(ctx, e) && up(ctx.source()))
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .resolve(ctx -> {
                            if (up(ctx.source()) && room(ctx))
                                ctx.specialSummonToken(INFERNOID_TOKEN, ctx.controller(),
                                        ctx.choosePosition(ctx.source()) == BattlePosition.FACE_UP_ATTACK
                                                ? BattlePosition.FACE_UP_ATTACK : BattlePosition.FACE_UP_DEFENSE);
                        }),
                rule("from_field", RestrictionKind.PROCEDURE_ALSO_BANISHES_OWN_FIELD, (ctx, c) -> Filters.isArchetype(c, VOID)),
                rule("no_target", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, lowerThanBest),
                rule("no_attack", RestrictionKind.CANNOT_BE_ATTACK_TARGET, lowerThanBest));
        // Eye of the Void
        add(r, 57047293L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx) && !voidInHand(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = voidInHand(ctx);
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummonIgnoringConditions(c, ctx.controller(), ctx.choosePosition(c))) return;
                    int uid = c.uid, life = c.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, x) -> x.uid == uid && x.incarnation() == life && up(x));
                }));
        // Void Launch
        add(r, 94432298L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("launch", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> standby(ctx, e) && up(ctx.source()))
                        .condition(ctx -> up(ctx.source()) && !voidInDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = voidInDeck(ctx);
                            if (!up(ctx.source()) || found.isEmpty()) return;
                            ctx.select("ygocraft.select.send_to_graveyard", found, 1, Math.min(2, found.size()))
                                    .forEach(ctx::sendToGraveyard);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                rule("only_void", RestrictionKind.SENT_TO_GRAVEYARD_UNLESS,
                        (ctx, self) -> me(ctx).monsters().stream().allMatch(c -> c.isFaceUp() && Filters.isArchetype(c, VOID))));
    }

    private static List<CardInstance> voidInHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, VOID)
                && ctx.canBeSpecialSummonedIgnoringConditions(c)).toList();
    }

    private static List<CardInstance> voidInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, VOID)).toList();
    }

    // ------------------------------------------------------------------ Burning Abyss

    private static boolean abyssMonster(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, ABYSS); }

    private static EffectDefinition.Builder abyssOnly() {
        return rule("abyss_only", RestrictionKind.DESTROYED_UNLESS,
                (ctx, self) -> me(ctx).monsters().stream().allMatch(c -> c.isFaceUp() && Filters.isArchetype(c, ABYSS)));
    }

    private static EffectDefinition.Builder abyssHandSummon(String key) {
        return on(key, EffectType.IGNITION).fromHand().hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && me(ctx).spellTraps().isEmpty()
                        && me(ctx).fieldZone() == null && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                });
    }

    private static EffectDefinition.Builder abyssGrave(String key) {
        return on(key, EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().when(SeceScriptsE::sentToGy);
    }

    private static List<CardInstance> libicHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.level(c) == 3 && ctx.race(c) == MonsterRace.FIEND
                && ctx.hasAttribute(c, Attribute.DARK) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> abyssSpellsInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> (c.data.isSpell() || c.data.isTrap()) && Filters.isArchetype(c, ABYSS)).toList();
    }

    private static void burningAbyss(CardScriptRegistry r) {
        // Farfa
        add(r, 36553319L, abyssOnly(), abyssHandSummon("farfa#summon"),
                abyssGrave("farfa#gy")
                        .threatensMonsters()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.MONSTER_ZONE) return;
                            int player = t.controller();
                            BattlePosition pos = t.position();
                            ctx.banish(t);
                            if (t.zone() != ZoneType.BANISHED) return;
                            int inc = t.incarnation();
                            ctx.atEndPhase(later -> {
                                if (t.zone() == ZoneType.BANISHED && t.incarnation() == inc) later.returnToField(t, player, pos);
                            });
                        }));
        // Libic
        add(r, 62957424L, abyssOnly(), abyssHandSummon("libic#summon"),
                abyssGrave("libic#gy").specialSummons()
                        .condition(ctx -> room(ctx) && !libicHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = libicHand(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) ctx.negateEffects(c);
                        }));
        // Cagna
        add(r, 9342162L, abyssOnly(), abyssHandSummon("cagna#summon"),
                abyssGrave("cagna#gy")
                        .condition(ctx -> !abyssSpellsInDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = abyssSpellsInDeck(ctx);
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));
        // Malacoda, Netherlord of the Burning Abyss
        add(r, 35330871L,
                rule("ritual_only", RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> false),
                on("mala_drain", EffectType.QUICK).oncePerTurn().allowedInDamageStep().threatensMonsters()
                        .condition(ctx -> up(ctx.source()) && ctx.state().damageTiming() != DamageStepTiming.CALCULATION)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                                ctx -> me(ctx).hand().stream().filter(SeceScriptsE::abyssMonster).toList(), 1,
                                (ctx, chosen) -> {
                                    CardInstance c = chosen.getFirst();
                                    // ATK/DEF imprimées de la carte au Cimetière (« ? » compte 0), empaquetées dans la valeur du coût
                                    ctx.setCostValue(Math.max(0, c.data.monster().atk()) << 16 | Math.max(0, c.data.monster().def()));
                                    ctx.sendToGraveyard(c);
                                })))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() != ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.modifyStatsUntil(t, -(ctx.costValue() >>> 16), -(ctx.costValue() & 0xFFFF), EffectContext.Until.END_OF_TURN);
                        }),
                on("mala_gy", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> sentToGy(ctx, e) && ((DuelEvent.CardMoved) e).from().isOnField())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.sendToGraveyard(t);
                        }));
        // Good & Evil in the Burning Abyss
        List<EffectDefinition> goodEvil = new ArrayList<>(MrlScripts.ritualSpell(62835876L,
                m -> m.name().equals("Malacoda, Netherlord of the Burning Abyss"), false, 6).effects());
        goodEvil.add(on("grave_search", EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.source().owner == ctx.controller()
                        && !ctx.sentToGraveyardThisTurn(ctx.source()) && !abyssInDeck(ctx).isEmpty())
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> ctx.canBanishFromGraveyard() ? me(ctx).hand().stream().filter(SeceScriptsE::abyssMonster).toList()
                                : List.<CardInstance>of(), 1,
                        (ctx, chosen) -> {
                            ctx.banish(ctx.source());
                            ctx.sendToGraveyard(chosen.getFirst());
                        })))
                .resolve(ctx -> {
                    List<CardInstance> found = abyssInDeck(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    ctx.returnToHand(c);
                    ctx.reveal(c);
                    ctx.shuffleDeck(ctx.controller());
                }).build());
        r.register(new SimpleScript(62835876L, goodEvil));
    }

    private static List<CardInstance> abyssInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, ABYSS)).toList();
    }

    // ------------------------------------------------------------------ U.A.

    private static EffectDefinition.Builder uaProcedure(String name) {
        return on("procedure", EffectType.CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1
                && !ctx.usedOncePerDuel("procedure:" + ctx.source().data.id() + ":" + ctx.state().turnNumber())
                && up(mats.getFirst()) && mats.getFirst().controller() == ctx.controller()
                && Filters.isArchetype(mats.getFirst(), UA) && !Filters.hasName(mats.getFirst(), name));
    }

    private static EffectDefinition.Builder uaReturns() { return rule("returns", RestrictionKind.PROCEDURE_RETURNS_TO_HAND, Filters.self()); }

    private static EffectDefinition.Builder uaOnce() { return rule("once", RestrictionKind.PROCEDURE_ONCE_PER_TURN, Filters.self()); }

    private static void ua(CardScriptRegistry r) {
        // U.A. Playmaker
        add(r, 98229575L, uaProcedure("U.A. Playmaker"), uaReturns(), uaOnce(),
                on("playmaker_pass", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && up(ctx.source()) && attackingUa(ctx) != null)
                        .condition(ctx -> up(ctx.source()) && ctx.effectiveAtk(ctx.source()) >= 800 && attackingUa(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), a = attackingUa(ctx);
                            if (!up(self) || ctx.effectiveAtk(self) < 800) return;
                            int before = ctx.effectiveAtk(self);
                            ctx.modifyStats(self, -800, 0);
                            if (before - ctx.effectiveAtk(self) == 800 && a != null) ctx.modifyStats(a, 800, 0);
                        }));
        // U.A. Blockbacker
        add(r, 34614289L, uaProcedure("U.A. Blockbacker"), uaReturns(), uaOnce(),
                on("block", EffectType.TRIGGER).optional().oncePerTurn().canMissTiming().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type().isSpecial() && s.player() != ctx.controller()
                                && up(ctx.source()) && !arrivals(ctx).isEmpty())
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.of(ctx -> true, ctx -> arrivals(ctx)
                                .forEach(c -> ctx.setCardCounter(c, "block" + ctx.source().uid, ctx.state().turnNumber()))))
                        .resolve(ctx -> {
                            for (CardInstance c : List.copyOf(ctx.state().monstersOnField())) {
                                if (ctx.cardCounter(c, "block" + ctx.source().uid) != ctx.state().turnNumber()) continue;
                                ctx.setCardCounter(c, "block" + ctx.source().uid, 0);
                                BattlePosition before = c.position();
                                ctx.changePosition(c, before.isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                                if (c.position() != before) ctx.negateEffects(c);
                            }
                        }));
        // U.A. Turnover Tactics
        add(r, 61613388L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> me(ctx).monsters().stream().filter(c -> monsterUp(c) && Filters.isArchetype(c, UA))
                        .map(Filters::nameOf).distinct().count() >= 2 && !uaInDeck(ctx).isEmpty())
                .resolve(SeceScriptsE::turnover));
    }

    private static CardInstance attackingUa(EffectContext ctx) {
        CardInstance a = ctx.attacker();
        return a != null && a != ctx.source() && monsterUp(a) && a.controller() == ctx.controller() && Filters.isArchetype(a, UA) ? a : null;
    }

    private static List<CardInstance> arrivals(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.triggerEvents())
            if (e instanceof DuelEvent.Summoned s && s.type().isSpecial() && s.player() != ctx.controller()) {
                CardInstance c = ctx.state().card(s.uid());
                if (c != null && c.zone() == ZoneType.MONSTER_ZONE && c.controller() != ctx.controller()) out.add(c);
            }
        return out;
    }

    private static List<CardInstance> uaInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, UA) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void turnover(EffectContext ctx) {
        int me = ctx.controller(), mine = 0, theirs = 0;
        for (CardInstance c : List.copyOf(ctx.state().monstersOnField())) {
            int owner = c.owner;
            CardInstance moved = ctx.shuffleIntoDeckOf(c, owner);
            if (moved != null && moved.zone() == ZoneType.DECK) {
                if (owner == me) mine++; else theirs++;
            }
        }
        ctx.shuffleDeck(me);
        ctx.shuffleDeck(ctx.opponent());
        List<CardInstance> chosen = new ArrayList<>();
        List<CardInstance> pool = new ArrayList<>(uaInDeck(ctx));
        int max = Math.min(mine, free(ctx.state().player(me)));
        while (chosen.size() < max && !pool.isEmpty()) {
            List<CardInstance> pick = ctx.select("ygocraft.select.special_summon", pool, chosen.isEmpty() ? 1 : 0, 1);
            if (pick.isEmpty()) break;
            chosen.add(pick.getFirst());
            String name = Filters.nameOf(pick.getFirst());
            pool.removeIf(c -> Filters.nameOf(c).equals(name));
        }
        if (mine <= 0) return;
        for (CardInstance c : chosen) {
            if (!ctx.specialSummon(c, me, ctx.choosePosition(c))) continue;
            int uid = c.uid, life = c.incarnation();
            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, x) -> x.uid == uid && x.incarnation() == life);
        }
        ctx.shuffleDeck(me);
        int opp = ctx.opponent();
        int room = Math.min(theirs, free(ctx.state().player(opp)));
        List<CardInstance> theirPool = ctx.state().player(opp).deck().stream()
                .filter(c -> c.data.isMonster() && ctx.canBeSpecialSummonedBy(c, opp, BattlePosition.FACE_UP_ATTACK)).toList();
        if (room <= 0 || theirPool.isEmpty()) return;
        List<CardInstance> picks = ctx.select(opp, "ygocraft.select.special_summon_any", theirPool, 0, Math.min(room, theirPool.size()));
        picks.forEach(c -> ctx.specialSummon(c, opp, ctx.choosePosition(opp, c)));
        ctx.shuffleDeck(opp);
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Unpossessed
        add(r, 25704359L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep(),
                rule("charmers", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c.controller() == ctx.controller() && Filters.isArchetype(c, "Charmer")),
                on("familiar", EffectType.CONTINUOUS).scalingAura((ctx, c) -> ctx.state().damageTiming() == DamageStepTiming.CALCULATION
                        && ctx.attacker() == c && c.controller() == ctx.controller() && Filters.isArchetype(c, "Familiar-Possessed")
                        && ctx.attackTarget() != null && ctx.attackTarget().controller() != ctx.controller(), ctx -> 800, ctx -> 0),
                on("unpossessed_summon", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> up(ctx.source()) && destroyedMine(ctx, e))
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .cost(Cost.of(ctx -> true, ctx -> {
                            int mask = 0;
                            for (DuelEvent e : ctx.triggerEvents())
                                if (destroyedMine(ctx, e))
                                    mask |= 1 << ctx.state().card(((DuelEvent.CardDestroyed) e).uid()).data.monster().attribute().ordinal();
                            ctx.setCostValue(mask);
                        }))
                        .resolve(ctx -> {
                            List<CardInstance> found = unpossessed(ctx, ctx.costValue());
                            if (!up(ctx.source()) || !room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                                    List.of("ygocraft.option.attack", "ygocraft.option.defense_set")) == 1
                                    ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                            if (ctx.specialSummon(c, ctx.controller(), pos) && pos == BattlePosition.FACE_DOWN_DEFENSE) ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));
        // A Wild Monster Appears!
        add(r, 23587624L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty() && me(ctx).monsters().isEmpty()
                        && room(ctx) && !wildHand(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = wildHand(ctx);
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (ctx.specialSummonIgnoringConditions(c, ctx.controller(), ctx.choosePosition(c))) {
                        ctx.unaffectedByYourOtherCards(c);
                        int life = c.incarnation();
                        ctx.atEndPhaseOfTurn(ctx.state().turnNumber() + 1, later -> {
                            if (c.zone() == ZoneType.MONSTER_ZONE && c.incarnation() == life) later.shuffleIntoDeckOf(c, c.owner);
                        });
                    }
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (c2, x) -> true);
                    ctx.banNormalSummons(ctx.controller(), ctx.state().turnNumber(), ctx.state().turnNumber(), true, false);
                    ctx.restrictThisTurn(RestrictionKind.OPPONENT_TAKES_NO_DAMAGE, (c2, x) -> true);
                }));
        // Uni-Zombie
        CardFilter leveled = (ctx, c) -> monsterUp(c) && ctx.level(c) > 0;
        add(r, 49959355L,
                on("zombie_discard", EffectType.IGNITION).hardOncePerTurn().makesDiscard()
                        .condition(ctx -> up(ctx.source()) && !me(ctx).hand().isEmpty())
                        .target(Targeting.exactly(1, leveled))
                        .resolve(ctx -> {
                            if (me(ctx).hand().isEmpty()) return;
                            CardInstance h = ctx.select("ygocraft.select.discard_one", me(ctx).hand(), 1, 1).getFirst();
                            ctx.discard(h);
                            if (h.zone() != ZoneType.HAND) levelUp(ctx, ctx.target(0));
                        }),
                on("zombie_mill", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !zombies(ctx).isEmpty())
                        .target(Targeting.exactly(1, leveled))
                        .resolve(ctx -> {
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK,
                                    (c2, x) -> x.controller() == c2.controller() && c2.race(x) != MonsterRace.ZOMBIE);
                            List<CardInstance> found = zombies(ctx);
                            if (found.isEmpty()) return;
                            CardInstance z = ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
                            ctx.sendToGraveyard(z);
                            ctx.shuffleDeck(ctx.controller());
                            if (z.zone() == ZoneType.GRAVEYARD) levelUp(ctx, ctx.target(0));
                        }));
        // Gottoms' Second Call
        add(r, 61948106L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.state().phase() == Phase.MAIN1 && free(me(ctx)) >= 2 && me(ctx).monsters().stream()
                        .anyMatch(c -> monsterUp(c) && c.data.monster().frame() == MonsterFrame.SYNCHRO && Filters.isArchetype(c, "X-Saber")))
                .cost(Cost.of(ctx -> ctx.state().phase() == Phase.MAIN1, EffectContext::noBattlePhaseThisTurn))
                .target(new Targeting(2, 2, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && Filters.isArchetype(c, "X-Saber")
                        && ctx.canBeSpecialSummonedIgnoringConditions(c)))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (back.size() != 2 || free(me(ctx)) < 2) return;
                    for (CardInstance c : back) {
                        if (!ctx.specialSummonIgnoringConditions(c, ctx.controller(), ctx.choosePosition(c))) continue;
                        ctx.setFinalAtk(c, 0);
                        ctx.destroyAtEndPhaseOfTurn(c, ctx.state().turnNumber());
                    }
                }));
        // Koa'ki Meiru Overload
        add(r, 14309486L, RgbtScriptsD.upkeepRace(MonsterRace.ROCK),
                on("overload", EffectType.QUICK).threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() == null && !summoning(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> summoning(ctx).forEach(ctx::negateSummon)));
        // Deskbot 003
        add(r, 75944053L,
                on("call", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE))
                        .condition(ctx -> room(ctx) && !deskbots(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deskbots(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("desk_boost", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.state().damageTiming() != DamageStepTiming.CALCULATION)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                                && Filters.isArchetype(c, DESKBOT)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int n = 500 * (int) java.util.stream.Stream.concat(me(ctx).monsters().stream(), me(ctx).spellTraps().stream())
                                    .filter(c -> c.isFaceUp() && Filters.isArchetype(c, DESKBOT)).count();
                            if (me(ctx).fieldZone() != null && me(ctx).fieldZone().isFaceUp()
                                    && Filters.isArchetype(me(ctx).fieldZone(), DESKBOT)) n += 500;
                            ctx.modifyStatsUntil(t, n, n, EffectContext.Until.END_OF_TURN);
                        }));
        // Pot of Riches
        add(r, 96598015L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> riches(ctx).size() >= 3)
                .cost(Cost.of(ctx -> !ctx.nonPendulumSpecialSummonedThisTurn(ctx.controller()), ctx ->
                        ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_EXCEPT_PENDULUM, (c2, x) -> true)))
                .resolve(ctx -> {
                    List<CardInstance> found = riches(ctx);
                    if (found.size() < 3) return;
                    int back = 0;
                    for (CardInstance c : ctx.select("ygocraft.select.shuffle_into_deck", found, 3, 3)) {
                        CardInstance moved = ctx.shuffleIntoDeckOf(c, c.owner);
                        if (moved != null && (moved.zone() == ZoneType.DECK || moved.zone() == ZoneType.EXTRA_DECK)) back++;
                    }
                    ctx.shuffleDeck(ctx.controller());
                    if (back == 3) ctx.draw(ctx.controller(), 2);
                }));
        // Marmiting Captain
        add(r, 48737767L, on("marmite", EffectType.TRIGGER).optional().canMissTiming().drawsCards().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE))
                .condition(ctx -> !me(ctx).hand().isEmpty())
                .resolve(ctx -> {
                    if (me(ctx).hand().isEmpty()) return;
                    CardInstance back = ctx.select("ygocraft.select.shuffle_into_deck", me(ctx).hand(), 1, 1).getFirst();
                    ctx.shuffleIntoDeckOf(back, back.owner);
                    ctx.shuffleDeck(ctx.controller());
                    List<CardInstance> held = List.copyOf(me(ctx).hand());
                    ctx.draw(ctx.controller(), 1);
                    CardInstance drawn = me(ctx).hand().stream().filter(c -> !held.contains(c)).findFirst().orElse(null);
                    if (drawn == null || !drawn.data.isMonster() || !room(ctx) || !ctx.canBeSpecialSummoned(drawn)) return;
                    if (ctx.chooseOption(ctx.controller(), "ygocraft.select.marmite_summon",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0)
                        ctx.specialSummon(drawn, ctx.controller(), ctx.choosePosition(drawn));
                }));
        // Lightning Rod Lord
        add(r, 40672993L, rule("rod", RestrictionKind.CARD_CANNOT_BE_ACTIVATED,
                (ctx, c) -> ctx.state().phase() == Phase.MAIN1 && (c.data.isSpell()
                        || c.data.isMonster() && c.data.monster().isPendulum() && c.zone() == ZoneType.HAND)));
    }

    private static List<CardInstance> wildHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && !ctx.canBeNormalSummonedOrSet(c)
                && (!c.data.monster().hasLevel() || c.data.monster().level() <= 10) && ctx.canBeSpecialSummonedIgnoringConditions(c)).toList();
    }

    private static List<CardInstance> zombies(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.ZOMBIE).toList();
    }

    private static void levelUp(EffectContext ctx, CardInstance t) {
        if (!ctx.isStillValidTarget(t) || !up(t) || ctx.level(t) <= 0) return;
        ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER) + 1);
    }

    private static boolean destroyedMine(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d)) return false;
        CardInstance c = ctx.state().card(d.uid());
        return c != null && c.data.isMonster() && !c.zone().isOnField() && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                && (ctx.destroyedOnFieldThisTurn(c) || c.zone() == ZoneType.BANISHED || c.zone() == ZoneType.EXTRA_DECK);
    }

    private static List<CardInstance> unpossessed(EffectContext ctx, int mask) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.SPELLCASTER
                && c.data.monster().def() == 1500 && (mask & ~(1 << c.data.monster().attribute().ordinal())) != 0
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> summoning(EffectContext ctx) {
        return ctx.beingSummoned().stream().filter(c -> c.controller() == ctx.opponent()).toList();
    }

    private static List<CardInstance> deskbots(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, DESKBOT)
                && !Filters.hasName(c, "Deskbot 003") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> riches(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).graveyard().stream(), me(ctx).extraDeck().stream().filter(CardInstance::isFaceUp))
                .filter(c -> c.data.isMonster() && c.data.monster().isPendulum()).toList();
    }

    // ------------------------------------------------------------------ aides

    private static boolean sentToGy(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static boolean standby(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.step() == null && p.timing() == null
                && ctx.state().turnPlayer() == ctx.controller();
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static int free(PlayerState p) {
        int n = 0;
        for (int i = 0; i < PlayerState.MONSTER_ZONES; i++) if (p.monsterZoneUsable(i)) n++;
        return n;
    }

    private static boolean up(CardInstance c) { return c != null && c.zone().isOnField() && c.isFaceUp(); }

    private static boolean monsterUp(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean myGrave(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller();
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        List<EffectDefinition> out = new ArrayList<>();
        for (EffectDefinition.Builder b : effects) out.add(b.build());
        r.register(new SimpleScript(id, out));
    }
}
