package com.ygocraft.cards.stbl;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Starstrike Blast, lot C : Blackwing, Dragunity (DT04, Dragon Legion), divers. */
final class StblScriptsC {
    private StblScriptsC() {}

    private static boolean blackwing(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Blackwing"); }

    private static boolean dragunity(CardInstance c) { return Filters.isArchetype(c, "Dragunity"); }

    private static boolean dragunityMonster(CardInstance c) { return c.data.isMonster() && dragunity(c); }

    private static boolean dragunityDragon(EffectContext ctx, CardInstance c) {
        return dragunityMonster(c) && ctx.race(c) == MonsterRace.DRAGON;
    }

    private static boolean dragunityBeast(EffectContext ctx, CardInstance c) {
        return dragunityMonster(c) && ctx.race(c) == MonsterRace.WINGED_BEAST;
    }

    private static boolean tuner(EffectContext ctx, CardInstance c) {
        return c.data.monster().isTuner() || ctx.cardCounter(c, EffectContext.TUNER_COUNTER) > 0;
    }

    private static boolean faceUpBlackwing(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && blackwing(c));
    }

    /** Le monstre que cette carte d'Équipement équipe, sinon null. */
    private static CardInstance holder(EffectContext ctx) {
        return ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE ? ctx.equippedMonster(ctx.source()) : null;
    }

    private static List<CardInstance> equipsOf(EffectContext ctx, CardInstance monster) {
        return ctx.state().allCards().stream()
                .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && ctx.equippedMonster(c) == monster).toList();
    }

    private static EffectDefinition.Builder whileEquipped(String key, RestrictionKind kind) {
        return on(key, CONTINUOUS).restriction(kind, (ctx, c) -> holder(ctx) == c);
    }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind) {
        return on(key, CONTINUOUS).restriction(kind, (ctx, c) -> c == ctx.source());
    }

    /** « When this card is Normal Summoned, you can Special Summon 1 … from your hand, then equip it with this card. » */
    private static EffectDefinition.Builder summonAndEquipSelf(CardFilter f) {
        return on("summon", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> normalSummonedSelf(ctx, e))
                .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && !summonable(ctx, me(ctx).hand(), f).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = summonable(ctx, me(ctx).hand(), f);
                    if (options.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    if (!ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m))) return;
                    ctx.then();
                    if (monsterUp(ctx.source())) ctx.equipMonster(ctx.source(), ctx.state().card(m.uid));
                });
    }

    /** « … you can select 1 … in your GY and equip it to this card. » */
    private static EffectDefinition.Builder equipFromGrave(String key, EffectDefinition.Builder base, int max, CardFilter f) {
        CardFilter inGrave = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c != ctx.source() && f.test(ctx, c);
        return base.optional().canMissTiming()
                .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0)
                .target(Targeting.upTo(max, inGrave))
                .resolve(ctx -> {
                    for (CardInstance t : ctx.targets())
                        if (ctx.isStillValidTarget(t) && monsterUp(ctx.source())) ctx.equipMonster(t, ctx.source());
                });
    }

    static void register(CardScriptRegistry r) {
        blackwings(r);
        dragunity(r);
        others(r);
    }

    private static void blackwings(CardScriptRegistry r) {
        // Blackwing - Etesian of Two Swords
        add(r, 78564023L, on("etesian", TRIGGER).optional().canMissTiming().allowedInDamageStep().fromHand()
                .inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p) || p.timing() != DamageStepTiming.END
                            || ctx.source().zone() != ZoneType.HAND) return false;
                    int[] b = ctx.lastBattle();
                    if (b == null || b[1] < 0) return false;
                    CardInstance a = ctx.state().card(b[0]), t = ctx.state().card(b[1]);
                    if (a == null || t == null) return false;
                    CardInstance mine = b[2] == ctx.controller() ? a : t, foe = mine == a ? t : a;
                    return blackwing(mine) && (mine.zone() == ZoneType.MONSTER_ZONE ? mine.controller() : ctx.controllerWhenItLeftTheField(mine)) == ctx.controller()
                            && foe.zone() == ZoneType.MONSTER_ZONE && foe.controller() == ctx.opponent();
                })
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source())))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)));

        // Blackwing - Aurora the Northern Lights
        CardFilter wingTuner = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && blackwing(c) && tuner(ctx, c);
        CardFilter nonTuner = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && !tuner(ctx, c);
        CardFilter wingSynchro = (ctx, c) -> blackwing(c) && c.data.monster().frame() == MonsterFrame.SYNCHRO;
        add(r, 4068622L,
                on("procedure", CONTINUOUS).banishingEachProcedure(wingTuner, nonTuner),
                rule("from_field", RestrictionKind.PROCEDURE_BANISHES_FROM_FIELD),
                rule("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY),
                on("copy", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> me(ctx).extraDeck().stream().filter(c -> wingSynchro.test(ctx, c)).toList(), 1,
                                (ctx, chosen) -> { ctx.setCostValue(chosen.getFirst().uid); ctx.banish(chosen.getFirst()); }))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), of = ctx.state().card(ctx.costValue());
                            if (!monsterUp(self) || of == null) return;
                            ctx.copyUntilEndPhase(self, of);
                            ctx.setOriginalAtk(self, of.data.monster().atk(), EffectContext.Until.END_OF_TURN);
                        }));

        // Blackwing - Abrolhos the Megaquake
        add(r, 31053337L,
                rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED),
                on("harmless", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                    CardInstance a = ctx.attacker(), t = ctx.attackTarget(), s = ctx.source();
                    return c != s && (a == s && t == c || t == s && a == c);
                }),
                on("bounce", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && ctx.foughtInLastBattle(ctx.source()) && opponentInBattle(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = opponentInBattle(ctx);
                            if (foe != null) ctx.returnToHand(foe);
                        }),
                on("sweep", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.state().phase() == Phase.MAIN1
                                && ctx.effectiveAtk(ctx.source()) >= 1000 && !foeSpellTraps(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source()) || ctx.effectiveAtk(ctx.source()) < 1000) return;
                            List<CardInstance> all = foeSpellTraps(ctx);
                            ctx.modifyStats(ctx.source(), -1000, 0);
                            all.forEach(ctx::returnToHand);
                        }));

        // Blackback
        CardFilter backable = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && blackwing(c)
                && c.data.monster().atk() <= 2000 && ctx.canBeSpecialSummoned(c);
        add(r, 44028461L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.controller() && me(ctx).freeMonsterZone() >= 0)
                .cost(Cost.of(ctx -> ctx.normalSummonCount(ctx.controller()) == 0,
                        ctx -> ctx.banNormalSummons(ctx.controller(), ctx.state().turnNumber(), ctx.state().turnNumber(), true, false)))
                .target(Targeting.exactly(1, backable))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Blackwing - Boobytrap
        add(r, 43906884L, on("boobytrap", TRIGGER).allowedInDamageStep().drawsCards().inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.wasFaceUpWhenItLeftTheField(ctx.source())
                        && ctx.destroyedOnFieldThisTurn(ctx.source()) && ctx.destroyedBy(ctx.source()) == ctx.opponent()
                        && faceUpBlackwing(ctx))
                .resolve(ctx -> {
                    ctx.inflictDamage(ctx.opponent(), 1000);
                    ctx.draw(ctx.controller(), 1);
                }));
    }

    private static List<CardInstance> foeSpellTraps(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).spellTraps().stream().toList();
    }

    /** L'autre monstre du dernier calcul des dommages, s'il est encore sur le Terrain. */
    private static CardInstance opponentInBattle(EffectContext ctx) {
        int[] b = ctx.lastBattle();
        if (b == null || b[1] < 0) return null;
        CardInstance foe = ctx.state().card(b[0] == ctx.source().uid ? b[1] : b[0]);
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE ? foe : null;
    }

    private static void dragunity(CardScriptRegistry r) {
        CardFilter beast = StblScriptsC::dragunityBeast;
        CardFilter lowDragon = (ctx, c) -> dragunityDragon(ctx, c) && c.data.monster().levelAtMost(3);

        // Dragunity Knight - Vajrayana
        add(r, 21249921L,
                equipFromGrave("equip", on("equip", TRIGGER).when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO)), 1, lowDragon),
                on("double", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.send_field", ctx -> equipsOf(ctx, ctx.source()), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source())) ctx.setFinalAtkThisTurn(ctx.source(), 2 * ctx.effectiveAtk(ctx.source()));
                        }));

        // Dragunity Knight - Gae Dearg
        CardFilter dragonOrBeast = (ctx, c) -> c.data.isMonster()
                && (ctx.race(c) == MonsterRace.DRAGON || ctx.race(c) == MonsterRace.WINGED_BEAST);
        CardFilter lowDragonOrBeast = (ctx, c) -> dragonOrBeast.test(ctx, c) && c.data.monster().levelAtMost(4);
        add(r, 34116027L, on("search", IGNITION).oncePerTurn().makesDiscard()
                .condition(ctx -> monsterUp(ctx.source()) && !deck(ctx, lowDragonOrBeast).isEmpty())
                .resolve(ctx -> {
                    if (deck(ctx, lowDragonOrBeast).isEmpty()) return;
                    search(ctx, lowDragonOrBeast);
                    ctx.andThen(next -> {
                        List<CardInstance> hand = me(next).hand().stream().filter(c -> dragonOrBeast.test(next, c)).toList();
                        if (!hand.isEmpty()) next.discard(next.select("ygocraft.select.discard_cost", hand, 1, 1).getFirst());
                    });
                }));

        // Dragunity Militum
        CardFilter stored = (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.controller() == ctx.controller() && c.isFaceUp()
                && dragunityMonster(c) && ctx.canBeSpecialSummoned(c);
        add(r, 81661951L, on("release", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, stored))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || me(ctx).freeMonsterZone() < 0 || !ctx.canBeSpecialSummoned(t)) return;
                    BattlePosition p = ctx.choosePosition(t);
                    if (ctx.equippedMonster(t) != null) ctx.unequipAndSummon(t, p);
                    else ctx.specialSummon(t, ctx.controller(), p);
                }));

        // Dragunity Primus Pilus
        add(r, 18060565L, on("arm", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0 && !deck(ctx, lowDragon).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && beast.test(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    List<CardInstance> found = deck(ctx, lowDragon);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || found.isEmpty() || me(ctx).freeSpellTrapZone() < 0) return;
                    ctx.equipMonster(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst(), t);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Dragunity Brandistock
        add(r, 54455664L, whileEquipped("twice", RestrictionKind.SECOND_ATTACK));

        // Dragunity Javelin — shortcut: passe par le Cimetière puis s'équipe (pas de remplacement avec choix dans le moteur)
        add(r, 80549379L, on("javelin", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                        && m.to() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source())
                        && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && beast.test(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.equipMonster(ctx.source(), t);
                }));

        // Dragunity Knight - Trident
        add(r, 80159717L, on("trident", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && !ctx.state().player(ctx.opponent()).extraDeck().isEmpty())
                .cost(Cost.chooseUpTo("ygocraft.select.send_field",
                        ctx -> ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.controller()).toList(),
                        ctx -> Math.min(3, ctx.state().player(ctx.opponent()).extraDeck().size()),
                        (ctx, chosen) -> { ctx.setCostValue(chosen.size()); chosen.forEach(ctx::sendToGraveyard); }))
                .resolve(ctx -> {
                    List<CardInstance> extra = List.copyOf(ctx.state().player(ctx.opponent()).extraDeck());
                    if (extra.isEmpty()) return;
                    int n = Math.min(ctx.costValue(), extra.size());
                    ctx.selectRevealed("ygocraft.select.send", extra, n, n).forEach(ctx::sendToGraveyard);
                }));

        // Dragunity Corsesca
        add(r, 99594764L, on("corsesca", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> {
                    CardInstance h = holder(ctx);
                    return h != null && e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.destroyedByBattleThisTurn(h).stream()
                            .anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent());
                })
                .condition(ctx -> holder(ctx) != null && !deck(ctx, StblScriptsC.sameKind(ctx)).isEmpty())
                .resolve(ctx -> {
                    if (holder(ctx) != null) search(ctx, sameKind(ctx));
                }));

        // Dragunity Partisan
        add(r, 25988873L, summonAndEquipSelf(beast), whileEquipped("tuner", RestrictionKind.TREATED_AS_TUNER));

        // Dragunity Pilum — les dommages ne sont divisés que pour une attaque directe faite grâce à cette carte
        add(r, 52977572L, summonAndEquipSelf(beast),
                whileEquipped("direct", RestrictionKind.CAN_ATTACK_DIRECTLY),
                on("halved", CONTINUOUS).restriction(RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT,
                        (ctx, c) -> holder(ctx) == c && ctx.attacker() == c && ctx.attackTarget() == null
                                && !ctx.state().player(1 - c.controller()).monsters().isEmpty()));

        // Dragunity Angusticlavii
        add(r, 88361177L, on("pierce", CONTINUOUS).restriction(RestrictionKind.PIERCING,
                (ctx, c) -> c == ctx.source() && equipsOf(ctx, c).stream().anyMatch(q -> dragunityDragon(ctx, q))));

        // Dragunity Knight - Barcha
        add(r, 25682811L,
                equipFromGrave("equip", on("equip", TRIGGER).when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO)), 5,
                        StblScriptsC::dragunityDragon),
                on("boost", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.source(),
                        ctx -> 300 * (int) equipsOf(ctx, ctx.source()).stream().filter(StblScriptsC::dragunity).count(), ctx -> 0));

        // Dragunity Arma Leyvaten — les monstres équipés sont retenus tant qu'il est sur le Terrain
        CardFilter equippedWithDragunity = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                && equipsOf(ctx, c).stream().anyMatch(StblScriptsC::dragunity);
        add(r, 63487632L,
                on("procedure", CONTINUOUS).alsoBanishingEachProcedure(equippedWithDragunity),
                rule("from_field", RestrictionKind.PROCEDURE_BANISHES_FROM_FIELD),
                rule("from_grave", RestrictionKind.PROCEDURE_ALSO_FROM_GRAVEYARD),
                equipFromGrave("equip", on("equip", TRIGGER)
                                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP), 1,
                        (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON && !Filters.hasName(c, "Dragunity Arma Leyvaten")),
                on("memory", CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (ctx.source().zone() != ZoneType.MONSTER_ZONE) return;
                    List<CardInstance> q = equipsOf(ctx, ctx.source()).stream().filter(c -> c.data.isMonster()).toList();
                    for (int i = 0; i < 5; i++) ctx.setCardCounter(ctx.source(), "eq" + i, i < q.size() ? q.get(i).uid + 1 : 0);
                })),
                on("revive", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                                && m.to() == ZoneType.GRAVEYARD && ctx.sentToGraveyardByOpponentThisTurn(ctx.source()))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> {
                            if (c.zone() != ZoneType.GRAVEYARD || !ctx.canBeSpecialSummoned(c)) return false;
                            for (int i = 0; i < 5; i++) if (ctx.previousCardCounter(ctx.source(), "eq" + i) == c.uid + 1) return true;
                            return false;
                        }))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Dragunity Arma Mystletainn
        add(r, 876330L,
                on("procedure", CONTINUOUS).alsoSendingProcedure((ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && dragunity(c)),
                equipFromGrave("equip", on("equip", TRIGGER)
                                .when((ctx, e) -> normalSummonedSelf(ctx, e) || summonedSelf(ctx, e, SummonType.SPECIAL)
                                        && ctx.arrivedFrom(ctx.source()) == ZoneType.HAND), 1,
                        StblScriptsC::dragunityDragon));

        // Dragunity Aklys
        add(r, 36870345L, summonAndEquipSelf((ctx, c) -> dragunityMonster(c)),
                on("break", TRIGGER).allowedInDamageStep().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && m.from() == ZoneType.SPELL_TRAP_ZONE && ctx.leftTheFieldEquipped(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }));

        // Dragon Ravine — « activate 1 of these effects » : une fois par tour pour les deux
        CardFilter lowDragunity = (ctx, c) -> dragunityMonster(c) && c.data.monster().levelAtMost(4);
        CardFilter dragon = (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON;
        add(r, 62265044L,
                on("activate", CARD_ACTIVATION),
                ravine("add", lowDragunity).resolve(ctx -> search(ctx, lowDragunity)),
                ravine("send", dragon).resolve(ctx -> {
                    List<CardInstance> found = deck(ctx, dragon);
                    if (found.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Dragon Mastery
        CardFilter handDragon = (ctx, c) -> c.zone() == ZoneType.HAND && dragunityDragon(ctx, c);
        add(r, 99659159L,
                on("activate", CARD_ACTIVATION),
                on("boost", CONTINUOUS).scalingAura((ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                        && equipsOf(ctx, c).stream().anyMatch(StblScriptsC::dragunityMonster), ctx -> 500, ctx -> 0),
                on("arm", IGNITION).oncePerTurn()
                        .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0 && me(ctx).hand().stream().anyMatch(c -> handDragon.test(ctx, c)))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            List<CardInstance> options = me(ctx).hand().stream().filter(c -> handDragon.test(ctx, c)).toList();
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || options.isEmpty() || me(ctx).freeSpellTrapZone() < 0) return;
                            ctx.equipMonster(ctx.select("ygocraft.select.equip_from_hand", options, 1, 1).getFirst(), t);
                        }));
    }

    /** Dragunity Corsesca : Niveau 4 ou moins, même Type et même Attribut que le monstre équipé. */
    private static CardFilter sameKind(EffectContext outer) {
        CardInstance h = holder(outer);
        return (ctx, c) -> h != null && c.data.isMonster() && c.data.monster().levelAtMost(4) && ctx.race(c) == ctx.race(h)
                && ctx.hasAttribute(h, ctx.attribute(c));
    }

    private static EffectDefinition.Builder ravine(String mode, CardFilter f) {
        return on("ravine#" + mode, IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.source().isFaceUp()
                        && !ctx.usedThisTurn("ravine") && !deck(ctx, f).isEmpty())
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1,
                        (ctx, chosen) -> { chosen.forEach(ctx::discard); ctx.markUsedThisTurn("ravine"); }));
    }

    private static void others(CardScriptRegistry r) {
        // Malefic World
        CardFilter malefic = (ctx, c) -> Filters.isArchetype(c, "Malefic");
        add(r, 27564031L,
                on("activate", CARD_ACTIVATION),
                on("instead", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.DRAW && p.timing() == null
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.normalDrawPending())
                        .condition(ctx -> ctx.normalDrawPending() && deck(ctx, malefic).size() >= 3)
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, malefic);
                            if (!ctx.normalDrawPending() || found.size() < 3) return;
                            List<CardInstance> three = ctx.select("ygocraft.select.search_deck", found, 3, 3);
                            ctx.skipNormalDraw();
                            ctx.returnToHand(three.get(ctx.randomIndex(3)));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Anarchist Monk Ranshin
        add(r, 58324930L, on("banish", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.GRAVEYARD && ctx.source().owner == ctx.controller()
                        && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller()
                        && (ctx.destroyedBy(ctx.source()) == ctx.opponent() || ctx.sentToGraveyardByOpponentThisTurn(ctx.source())))
                .condition(ctx -> ctx.canBanishFromGraveyard())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && c.data.isMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.canBanishFromGraveyard()) ctx.banish(t);
                }));

        // Rescue Warrior
        add(r, 70630741L,
                rule("no_damage", RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES),
                destroyedByBattle("rescue")
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent() && c.owner == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.giveControl(t, ctx.controller());
                        }));

        // Gaia Drake, the Universal Force — matériels : MaterialRules
        add(r, 58601383L,
                rule("untargetable", RestrictionKind.CANNOT_BE_TARGETED_BY_MONSTERS),
                rule("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_MONSTERS));

        // Defenders Intersect
        CardFilter defender = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() && !c.position().isAttack();
        add(r, 71417170L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().phase() == Phase.BATTLE
                        && ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(c -> defender.test(ctx, c)))
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> defender.test(ctx, c)).toList()
                        .forEach(c -> {
                            ctx.changePosition(c, BattlePosition.FACE_UP_ATTACK);
                            ctx.negateEffects(c);
                        })));

        // Vanity's Emptiness
        add(r, 5851097L,
                on("activate", CARD_ACTIVATION),
                on("lock", CONTINUOUS).restriction(RestrictionKind.NO_SPECIAL_SUMMONS, (ctx, c) -> false),
                on("collapse", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardMoved m) || m.to() != ZoneType.GRAVEYARD
                            || m.from() != ZoneType.DECK && !m.from().isOnField()) return;
                    CardInstance c = ctx.state().card(m.uid());
                    if (c != null && c.owner == ctx.controller() && c != ctx.source())
                        ctx.applyOutsideChain(c2 -> {
                            if (c2.source().zone() == ZoneType.SPELL_TRAP_ZONE && c2.source().isFaceUp()) c2.destroy(c2.source());
                        });
                }));
    }
}
