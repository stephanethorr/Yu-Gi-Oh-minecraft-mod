package com.ygocraft.cards.wsup;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

/** World Superstars, lot F (dont les cartes CROS du lot). */
final class WsupScriptsF {
    private WsupScriptsF() {}

    private static final String HI_FIVE = "shown_counter";

    static void register(CardScriptRegistry r) {
        chronomaly(r);
        heraldry(r);
        onomatopoeia(r);
        others(r);
    }

    private static void chronomaly(CardScriptRegistry r) {
        // Chronomaly Nebra Disk — 1 seul effet par tour (clés « nebra#… » : « une fois par tour » commun).
        add(r, 24861088L,
                on("nebra#search", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .condition(ctx -> !deck(ctx, c -> chrono(c) && !Filters.hasName(c, "Chronomaly Nebra Disk")).isEmpty())
                        .resolve(ctx -> search(ctx, c -> chrono(c) && !Filters.hasName(c, "Chronomaly Nebra Disk"))),
                on("grave_nebra#revive", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && allChronomaly(ctx) && room(ctx)
                                && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                        .cost(Cost.of(ctx -> ctx.activationsThisTurn().stream().noneMatch(a -> a.player() == ctx.controller() && !a.data().name().contains("Chronomaly")),
                                ctx -> {
                                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, (c2, c) -> c.controller() == c2.controller() && !chrono(c));
                                    ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                                            (c2, c) -> c.controller() == c2.controller() && !chrono(c));
                                }))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                                ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Number 36: Chronomaly Chateau Huyuk
        add(r, 50260683L,
                on("huyuk#zero", EffectType.QUICK).oncePerTurn().allowedInDamageStep().threatensMonsters()
                        .condition(ctx -> up(ctx.source()) && ctx.damageNotYetCalculated())
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.effectiveAtk(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.setFinalAtkThisTurn(t, 0);
                        }),
                on("huyuk#destroy", EffectType.IGNITION).destroysTargets().threatensMonsters()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> up(c) && chrono(c) && ctx.canBeTributed(c)).toList(), 1, (ctx, l) -> ctx.tribute(l.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && altered(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t) && altered(ctx, t)) ctx.destroy(t);
                        }));
    }

    private static void heraldry(CardScriptRegistry r) {
        // Heraldic Beast Amphisbaena
        add(r, 87255382L,
                on("amphis#summon", EffectType.IGNITION).fromHand().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(discardHeraldic())
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                on("amphis#boost", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(discardHeraldic())
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 800, 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Number 18: Heraldry Patriarch — les noms choisis sont gardés sur la carte (perdus si elle quitte le Terrain).
        CardFilter banned = (ctx, c) -> c.controller() != ctx.controller() && up(ctx.source())
                && ctx.cardCounter(ctx.source(), "ban:" + Filters.nameOf(c)) != 0;
        add(r, 23649496L,
                on("patriarch#choose", EffectType.QUICK).threatensMonsters()
                        .condition(ctx -> up(ctx.source()) && !chained(ctx) && !twins(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            List<CardInstance> found = twins(ctx);
                            if (found.isEmpty()) return;
                            CardInstance keep = ctx.select("ygocraft.select.choose_monster", found, 1, 1).getFirst();
                            String name = Filters.nameOf(keep);
                            if (up(ctx.source())) ctx.setCardCounter(ctx.source(), "ban:" + name, 1);
                            ctx.destroyAll(ctx.state().monstersOnField().stream()
                                    .filter(c -> c != keep && c.isFaceUp() && Filters.nameOf(c).equals(name)).toList());
                        }),
                on("no_normal", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_NORMAL_SUMMON, banned),
                on("no_flip", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_FLIP_SUMMON, banned),
                on("no_special", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_BLOCKED, banned),
                on("patriarch#grave", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> deck(ctx, WsupScriptsF::heraldicBeastMonster).size() >= 2)
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, WsupScriptsF::heraldicBeastMonster);
                            if (found.size() < 2) return;
                            ctx.select("ygocraft.select.send_to_graveyard", found, 2, 2).forEach(ctx::sendToGraveyard);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Augmented Heraldry
        add(r, 59048135L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("shield", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_SPELLS_TRAPS,
                        (ctx, c) -> c.data.isMonster() && c.data.monster().isXyz() && ctx.race(c) == MonsterRace.PSYCHIC),
                on("augment", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !deck(ctx, WsupScriptsF::heraldrySpellTrap).isEmpty())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.discard_cost",
                                ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(WsupScriptsF::heraldicBeastMonster).toList(), 1,
                                (ctx, l) -> {
                                    ctx.discard(l.getFirst());
                                    CardFilter other = (c2, c) -> c.controller() == c2.controller() && !allowedByAugmented(c);
                                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_MATCHING, other);
                                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, other);
                                })))
                        .condition(ctx -> up(ctx.source()) && !deck(ctx, WsupScriptsF::heraldrySpellTrap).isEmpty()
                                && !ctx.normalSummonedOutsideArchetypeThisTurn(ctx.controller(), "Heraldic Beast")
                                && ctx.specialSummonsThisTurn(ctx.controller()).stream().allMatch(d -> d.name().contains("Heraldic Beast")
                                || d.isMonster() && d.monster().isXyz() && d.monster().race() == MonsterRace.PSYCHIC))
                        .resolve(ctx -> {
                            if (up(ctx.source())) search(ctx, WsupScriptsF::heraldrySpellTrap);
                        }));
    }

    private static void onomatopoeia(CardScriptRegistry r) {
        // Gagaga Sister
        add(r, 387282L,
                on("sister#search", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .condition(ctx -> !deck(ctx, WsupScriptsF::gagagaSpellTrap).isEmpty())
                        .resolve(ctx -> search(ctx, WsupScriptsF::gagagaSpellTrap)),
                on("sister#levels", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.level(ctx.source()) > 0)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c != ctx.source() && c.controller() == ctx.controller()
                                && Filters.isArchetype(c, "Gagaga") && ctx.level(c) > 0))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), t = ctx.target(0);
                            if (!up(me) || !ctx.isStillValidTarget(t) || !up(t)) return;
                            int sum = ctx.level(me) + ctx.level(t);
                            ctx.setLevelThisTurn(me, sum);
                            ctx.setLevelThisTurn(t, sum);
                        }));

        // Number 55: Gogogo Goliath
        add(r, 46871387L,
                on("aura", EffectType.CONTINUOUS).aura(new StatAura((ctx, c) -> up(c) && c.controller() == ctx.controller()
                        && c.zone() == ZoneType.MONSTER_ZONE, 0, 800)),
                on("goliath#add", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster() && ctx.level(c) == 4
                                && ctx.hasAttribute(c, Attribute.EARTH) && ctx.race(c) == MonsterRace.ROCK))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }));

        // Dodododraw — le monstre « Dododo » (main, ou face recto sur le Terrain) est un coût.
        add(r, 73866096L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 2)
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost", ctx -> Stream.concat(
                                ctx.state().player(ctx.controller()).hand().stream(),
                                ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp))
                        .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Dododo")).toList(), 1,
                        (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // Onomatopia
        add(r, 26493435L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("count", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!up(ctx.source()) || !(e instanceof DuelEvent.Summoned s) || !s.type().isSpecial()) return;
                    CardInstance m = ctx.state().card(s.uid());
                    if (m == null || m.controller() != ctx.controller() || !up(m) || !Filters.isArchetype(m, "Utopia")) return;
                    // « Chaque fois » : un seul Compteur par Invocation, même de plusieurs « Utopia » simultanés.
                    int occasion = ctx.state().turnNumber() * 1000 + ctx.summonOccasionsThisTurn(ctx.controller());
                    if (ctx.cardCounter(ctx.source(), "occasion") == occasion) return;
                    ctx.setCardCounter(ctx.source(), "occasion", occasion);
                    ctx.setCardCounter(ctx.source(), HI_FIVE, ctx.cardCounter(ctx.source(), HI_FIVE) + 1);
                }),
                on("aura", EffectType.CONTINUOUS).scalingAura((ctx, c) -> up(c) && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller(),
                        ctx -> 200 * ctx.cardCounter(ctx.source(), HI_FIVE), ctx -> 200 * ctx.cardCounter(ctx.source(), HI_FIVE)),
                on("onomatopia#call", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx) && !deck(ctx, c -> onomato(c) && ctx.canBeSpecialSummoned(c)).isEmpty())
                        .cost(Cost.of(ctx -> ctx.cardCounter(ctx.source(), HI_FIVE) >= 2,
                                ctx -> ctx.setCardCounter(ctx.source(), HI_FIVE, ctx.cardCounter(ctx.source(), HI_FIVE) - 2)))
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || !room(ctx)) return;
                            List<CardInstance> found = deck(ctx, c -> onomato(c) && ctx.canBeSpecialSummoned(c));
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Gagaga Samurai
        add(r, 91499077L,
                on("samurai#twice", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1 && ctx.state().turnNumber() > 1)
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                                && Filters.isArchetype(c, "Gagaga") && !ctx.hasExtraAttack(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }),
                on("samurai#guard", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> (e instanceof DuelEvent.AttackDeclared || e instanceof DuelEvent.AttackRedirected) && up(ctx.source())
                                && ctx.source().position().isAttack() && ctx.attackTarget() != null && ctx.attackTarget() != ctx.source()
                                && ctx.attackTarget().controller() == ctx.controller())
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (!up(me) || !me.position().isAttack()) return;
                            ctx.changePosition(me, BattlePosition.FACE_UP_DEFENSE);
                            if (me.position() == BattlePosition.FACE_UP_DEFENSE && ctx.attacker() != null && ctx.retargetAttack(me))
                                ctx.proceedToDamageCalculation();
                        }));

        // Gagaga Mancer
        add(r, 28884172L,
                on("mancer#call", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster()
                                && Filters.isArchetype(c, "Gagaga") && !Filters.hasName(c, "Gagaga Mancer") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx) && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (c2, c) -> !Filters.isArchetype(c, "Gagaga"));
                        }),
                on("mancer#detached", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.OVERLAY
                                && m.to() == ZoneType.GRAVEYARD && ctx.sentAsCostBy(ctx.source()) != null && ctx.sentAsCostBy(ctx.source()).isMonster()
                                && ctx.sentAsCostBy(ctx.source()).monster().isXyz())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.isMonster() && c.data.monster().isXyz()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.modifyStatsUntil(t, 500, 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Guard Go!
        add(r, 64283880L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                .condition(ctx -> room(ctx) && !fallen(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> fallen(ctx).contains(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.GRAVEYARD || !room(ctx) || !ctx.canBeSpecialSummoned(t)) return;
                    ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                    if (t.zone() != ZoneType.MONSTER_ZONE) return;
                    List<CardInstance> hand = ctx.state().player(ctx.controller()).hand().stream()
                            .filter(c -> c.data.isMonster() && threeGo(c) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
                    int max = 0;
                    while (max < 2 && max < hand.size() && ctx.state().player(ctx.controller()).roomForMonster(-max)) max++;
                    if (max == 0) return;
                    List<CardInstance> picked = ctx.select("ygocraft.select.special_summon", hand, 0, max);
                    if (picked.isEmpty()) return;
                    ctx.then();
                    ctx.specialSummonTogether(picked, ctx.controller(), picked.stream().map(c -> BattlePosition.FACE_UP_DEFENSE).toList());
                }));
    }

    private static void others(CardScriptRegistry r) {
        // Fusion Conscription
        add(r, 17194258L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> !revealable(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> fusions = revealable(ctx);
                    if (fusions.isEmpty()) return;
                    CardInstance f = ctx.select("ygocraft.select.reveal_fusion", fusions, 1, 1).getFirst();
                    ctx.reveal(f);
                    List<CardInstance> found = materialsOf(ctx, f);
                    CardInstance m = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    boolean fromDeck = m.zone() == ZoneType.DECK;
                    ctx.returnToHand(m);
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                    if (m.zone() != ZoneType.HAND) return;
                    String name = Filters.nameOf(m);
                    CardFilter named = (c2, c) -> c.controller() == c2.controller() && Filters.nameOf(c).equals(name);
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_OR_SET_MATCHING, named);
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, named);
                    ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, named);
                }));

        // Marshalling Field
        add(r, 63881033L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("machines", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                        (ctx, c) -> ctx.race(c) != MonsterRace.MACHINE),
                on("muster", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !bigMachines(ctx).isEmpty())
                        .cost(Cost.declaringEncoded("ygocraft.select.level_declare",
                                ctx -> List.of("ygocraft.option.level_5", "ygocraft.option.level_6", "ygocraft.option.level_7",
                                        "ygocraft.option.level_8", "ygocraft.option.level_9"), (ctx, index) -> 5 + index))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            for (CardInstance m : bigMachines(ctx)) ctx.setCardCounter(m, com.ygocraft.engine.DuelEngine.LEVEL_FINAL_KEY, ctx.costValue());
                        }),
                on("cover", EffectType.CONTINUOUS).restriction(RestrictionKind.SENT_INSTEAD_OF_DESTRUCTION_GROUP,
                        (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.data.isMonster() && c.data.monster().isXyz()
                                && ctx.race(c) == MonsterRace.MACHINE),
                on("marshalling#argent", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> fromFieldToGraveyard(ctx, e))
                        .condition(ctx -> !argent(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = argent(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.returnToHand(c);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }));

        // Moon Mirror Shield
        add(r, 19508728L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.zone() == ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.equip(ctx.source(), t, 0, 0);
                        }),
                on("mirror", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION
                                && up(ctx.source()) && mirrored(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = up(ctx.source()) ? mirrored(ctx) : null;
                            if (foe == null) return;
                            CardInstance me = ctx.equippedMonster(ctx.source());
                            int[] theirs = ctx.statsDuringCalculation(foe), mine = ctx.statsDuringCalculation(me);
                            int value = Math.max(theirs[0], theirs[1]) + 100;
                            ctx.modifyStatsUntil(me, value - mine[0], value - mine[1],
                                    EffectContext.Until.END_OF_DAMAGE_CALCULATION);
                        }),
                on("mirror#back", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> fromFieldToGraveyard(ctx, e) && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .cost(Cost.payLp(500))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD) toDeckEnd(ctx, ctx.source());
                        }));

        // Kabuki Dragon
        add(r, 7541475L,
                on("kabuki#mine", EffectType.TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> beforeCalculation(e) && up(ctx.source()) && attacked(ctx, true) != null)
                        .resolve(ctx -> { CardInstance d = attacked(ctx, true); if (d != null) flipPosition(ctx, d); }),
                on("kabuki#theirs", EffectType.TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> beforeCalculation(e) && up(ctx.source()) && attacked(ctx, false) != null)
                        .resolve(ctx -> { CardInstance d = attacked(ctx, false); if (d != null) flipPosition(ctx, d); }));

        // P.M. Captor — Effet Pendule : les Zombies de cette Invocation Pendule sont indestructibles ce tour.
        add(r, 13760677L,
                on("pend_captor#guard", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.PENDULUM && s.player() == ctx.controller()
                                && inPendulumZone(ctx.source()) && pendulumZombie(ctx, ctx.state().card(s.uid())))
                        .resolve(ctx -> {
                            if (!inPendulumZone(ctx.source())) return;
                            for (CardInstance z : ctx.state().player(ctx.controller()).monsters().stream()
                                    .filter(c -> pendulumZombie(ctx, c) && ctx.summonedThisTurn(c)).toList()) {
                                int uid = z.uid, life = z.incarnation();
                                CardFilter it = (c2, c) -> c.uid == uid && c.incarnation() == life;
                                ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, it);
                                ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, it);
                            }
                        }),
                on("captor#recover", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && battled(ctx, d.uid()))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster() && c.data.monster().isPendulum()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }));

        // Wattsychic Fighter
        add(r, 81028112L, on("wattsychic#bury", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) toDeckEnd(ctx, t);
                }));

        // Harmonic Oscillation
        add(r, 31531170L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.opponent()).pendulumScales().size() == 2)
                .target(Targeting.exactly(2, (ctx, c) -> ctx.state().player(ctx.opponent()).pendulumScales().contains(c)))
                .resolve(ctx -> {
                    List<CardInstance> scales = ctx.targets();
                    if (scales.size() == 2 && scales.stream().allMatch(c -> c != null && ctx.isStillValidTarget(c) && inPendulumZone(c)))
                        ctx.borrowPendulumScales(scales.get(0), scales.get(1));
                }));

        // Diceversity
        add(r, 96015976L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("dice", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.zone() == ZoneType.MONSTER_ZONE && ctx.level(c) > 0
                                && ctx.level(c) != c.data.monster().level()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!up(ctx.source()) || !ctx.isStillValidTarget(t) || !up(t)) return;
                            int roll = ctx.rollDie();                              // CHANGE_LEVEL : efface les modifications antérieures
                            ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, 0);
                            ctx.setCardCounter(t, "level_fixed", roll);
                            int still = ctx.level(t) - roll;                       // bonus continus antérieurs (Powerful Rebirth)
                            if (still != 0) ctx.setCardCounter(t, "level_fixed", roll - still);
                        }));
    }

    // ------------------------------------------------------------------ aides

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, Stream.of(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c != null && c.zone().isOnField() && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean mine(EffectContext ctx, CardInstance c, ZoneType zone) { return c.zone() == zone && c.owner == ctx.controller(); }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> p) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(p).toList();
    }

    private static void search(EffectContext ctx, java.util.function.Predicate<CardInstance> p) {
        List<CardInstance> found = deck(ctx, p);
        if (found.isEmpty()) return;
        ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean chrono(CardInstance c) { return Filters.isArchetype(c, "Chronomaly"); }

    private static boolean allChronomaly(EffectContext ctx) {
        var mine = ctx.state().player(ctx.controller()).monsters();
        return !mine.isEmpty() && mine.stream().allMatch(c -> c.isFaceUp() && chrono(c));
    }

    private static boolean altered(EffectContext ctx, CardInstance c) { return ctx.effectiveAtk(c) != ctx.originalAtk(c); }

    private static boolean heraldicBeastMonster(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Heraldic Beast"); }

    private static Cost discardHeraldic() {
        return Cost.sending(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c != ctx.source() && heraldicBeastMonster(c)).toList(), 1, (ctx, l) -> ctx.discard(l.getFirst())));
    }

    private static boolean chained(EffectContext ctx) {
        return ctx.state().chain().links().stream().anyMatch(l -> l.source() == ctx.source());
    }

    /** Monstres face recto dont au moins un autre porte le même nom. */
    private static List<CardInstance> twins(EffectContext ctx) {
        List<CardInstance> up = ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
        return up.stream().filter(c -> up.stream().anyMatch(o -> o != c && Filters.nameOf(o).equals(Filters.nameOf(c)))).toList();
    }

    private static boolean heraldrySpellTrap(CardInstance c) {
        return (c.data.isSpell() || c.data.isTrap()) && Filters.isArchetype(c, "Heraldry") && !Filters.hasName(c, "Augmented Heraldry");
    }

    private static boolean allowedByAugmented(CardInstance c) {
        return Filters.isArchetype(c, "Heraldic Beast")
                || c.data.isMonster() && c.data.monster().isXyz() && c.data.monster().race() == MonsterRace.PSYCHIC;
    }

    private static boolean gagagaSpellTrap(CardInstance c) {
        return (c.data.isSpell() || c.data.isTrap()) && Filters.isArchetype(c, "Gagaga");
    }

    private static boolean onomato(CardInstance c) {
        return c.data.isMonster() && Stream.of("Zubaba", "Gagaga", "Gogogo", "Dododo").anyMatch(n -> Filters.isArchetype(c, n));
    }

    private static boolean threeGo(CardInstance c) {
        return Stream.of("Gagaga", "Dododo", "Gogogo").anyMatch(n -> Filters.isArchetype(c, n));
    }

    /** « Gagaga / Dododo / Gogogo » que vous contrôliez, détruits à l'instant et au Cimetière. */
    private static List<CardInstance> fallen(EffectContext ctx) {
        var fromField = ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.CardMoved m && m.from().isOnField()
                && m.to() == ZoneType.GRAVEYARD).map(e -> ((DuelEvent.CardMoved) e).uid()).collect(java.util.stream.Collectors.toSet());
        return ctx.recentEvents().stream().filter(DuelEvent.CardDestroyed.class::isInstance)
                .map(e -> ctx.state().card(((DuelEvent.CardDestroyed) e).uid()))
                .filter(c -> c != null && fromField.contains(c.uid) && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && threeGo(c)
                        && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.wasFaceUpWhenItLeftTheField(c)
                        && ctx.canBeSpecialSummoned(c)).distinct().toList();
    }

    private static List<CardInstance> materialsOf(EffectContext ctx, CardInstance fusion) {
        var me = ctx.state().player(ctx.controller());
        return Stream.concat(me.deck().stream(), me.graveyard().stream())
                .filter(c -> fusion.data.monster().namedMaterials().contains(c.data.id()) && ctx.addable(c)).toList();
    }

    private static List<CardInstance> revealable(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.data.monster().frame() == MonsterFrame.FUSION && !materialsOf(ctx, c).isEmpty()).toList();
    }

    private static List<CardInstance> bigMachines(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && ctx.level(c) >= 5 && ctx.race(c) == MonsterRace.MACHINE).toList();
    }

    private static boolean fromFieldToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static List<CardInstance> argent(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return Stream.concat(me.deck().stream(), me.graveyard().stream()).filter(c -> c.data.id() == 94220427L && ctx.addable(c)).toList();
    }

    /** Monstre adverse face recto que combat le monstre équipé, ou {@code null}. */
    private static CardInstance mirrored(EffectContext ctx) {
        CardInstance eq = ctx.equippedMonster(ctx.source()), a = ctx.attacker(), d = ctx.attackTarget();
        if (eq == null || a == null || d == null) return null;
        CardInstance foe = a == eq ? d : d == eq ? a : null;
        return foe != null && foe.controller() == ctx.opponent() && up(foe) ? foe : null;
    }

    private static boolean beforeCalculation(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION;
    }

    /** Le monstre attaqué (adverse si {@code theirs}, sinon le vôtre) par un monstre de l'autre camp. */
    private static CardInstance attacked(EffectContext ctx, boolean theirs) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        int defender = theirs ? ctx.opponent() : ctx.controller();
        return a != null && d != null && d.zone() == ZoneType.MONSTER_ZONE && d.controller() == defender && a.controller() != defender ? d : null;
    }

    private static void flipPosition(EffectContext ctx, CardInstance m) {
        ctx.changePosition(m, m.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
    }

    private static boolean inPendulumZone(CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.isPendulumCard();
    }

    private static boolean pendulumZombie(EffectContext ctx, CardInstance c) {
        return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                && ctx.race(c) == MonsterRace.ZOMBIE && ctx.wasPendulumSummoned(c);
    }

    /** La carte détruite au combat est l'adversaire de combat de la source. */
    private static boolean battled(EffectContext ctx, int uid) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        return a == ctx.source() && d != null && d.uid == uid || d == ctx.source() && a != null && a.uid == uid;
    }

    private static void toDeckEnd(EffectContext ctx, CardInstance c) {
        if (ctx.chooseOption(ctx.controller(), "ygocraft.select.top_or_bottom",
                List.of("ygocraft.option.deck_top", "ygocraft.option.deck_bottom")) == 1) ctx.sendToDeckBottom(c);
        else ctx.sendToDeckTop(c);
    }
}
