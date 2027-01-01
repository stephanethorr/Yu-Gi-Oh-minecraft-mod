package com.ygocraft.cards.shvi;

import static com.ygocraft.cards.core.CoreScriptsG.jump;
import static com.ygocraft.cards.core.CoreScriptsG.kaijuCost;
import static com.ygocraft.cards.core.CoreScriptsG.kaijuCounters;
import static com.ygocraft.cards.core.CoreScriptsG.kaijuProcedure;
import static com.ygocraft.cards.core.CoreScriptsG.onlyOneKaiju;
import static com.ygocraft.cards.core.CoreScriptsG.wreck;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import com.ygocraft.cards.mrd.MrdScripts;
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
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.NoMaterials;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Shining Victories (et MIL1 / PGL3 / SR02), lot E. */
final class ShviScriptsE {
    private ShviScriptsE() {}

    private static final String KOZMO = "Kozmo", KAIJU = "Kaiju", DESKBOT = "Deskbot";
    private static final CardData BLACK_SHEEP_TOKEN = CardData.monster(67284108L, "Black Sheep Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.DARK, MonsterRace.ZOMBIE, 1, 0, 0), "");

    static void register(CardScriptRegistry r) {
        deskbots(r);
        kozmo(r);
        kaiju(r);
        others(r);
    }

    // ------------------------------------------------------------------ Deskbot

    private static void deskbots(CardScriptRegistry r) {
        // Deskbot 009
        add(r, 25494711L,
                on("desk_sum", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1 && me(ctx).monsters().stream().anyMatch(c -> otherDeskbot(c)))
                        .cost(Cost.of(ctx -> true, ctx -> {
                            int uid = ctx.source().uid, player = ctx.controller();      // « Only this card can attack » : dès l'activation
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == player && c.uid != uid);
                        }))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            int sum = me(ctx).monsters().stream().filter(ShviScriptsE::otherDeskbot).mapToInt(ctx::effectiveAtk).sum();
                            ctx.modifyStatsUntil(ctx.source(), sum, 0, EffectContext.Until.END_OF_NEXT_TURN);
                        }),
                rule("desk_mute", RestrictionKind.MUTES_OPPONENT_WHILE_BATTLING, Filters.self()),
                rule("desk_instead", RestrictionKind.MAY_DESTROY_OWN_CARD_INSTEAD, (ctx, c) -> Filters.isArchetype(c, DESKBOT)));

        // Deskbot Base
        CardFilter desk = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && Filters.isArchetype(c, DESKBOT);
        add(r, 12215894L,
                on("activate", CARD_ACTIVATION),
                on("base_aura", CONTINUOUS).scalingAura(desk, ctx -> 500, ctx -> 500),
                on("base_shuffle", IGNITION).oncePerTurn().drawsCards()
                        .condition(ctx -> fieldSpell(ctx.source()) && !me(ctx).deck().isEmpty() && !deskbotsIn(me(ctx).hand()).isEmpty())
                        .resolve(ctx -> {
                            if (!fieldSpell(ctx.source())) return;
                            List<CardInstance> found = deskbotsIn(me(ctx).hand());
                            if (found.isEmpty()) return;
                            List<CardInstance> chosen = ctx.selectRevealed("ygocraft.select.shuffle_into_deck", found, 1, found.size());
                            for (CardInstance c : chosen) ctx.shuffleIntoDeckOf(c, c.owner);
                            ctx.shuffleDeck(ctx.controller());
                            ctx.then();
                            ctx.draw(ctx.controller(), chosen.size());
                        }),
                on("base_purge", IGNITION)
                        .condition(ctx -> fieldSpell(ctx.source()) && !theirCards(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.chooseSet("ygocraft.select.banish_cost", ShviScriptsE::purgeFuel, 9,
                                ctx -> purgeFuel(ctx).stream().map(c -> c.data.name()).distinct().count() >= 9,
                                (ctx, l) -> l.stream().map(c -> c.data.name()).distinct().count() == l.size(),
                                (ctx, l) -> l.forEach(ctx::banish))))
                        .resolve(ctx -> {
                            if (!fieldSpell(ctx.source())) return;
                            for (CardInstance c : theirCards(ctx)) ctx.shuffleIntoDeckOf(c, c.owner);
                            ctx.shuffleDeck(ctx.opponent());
                        }));
    }

    private static boolean otherDeskbot(CardInstance c) {
        return c.isFaceUp() && Filters.isArchetype(c, DESKBOT) && !c.data.name().equals("Deskbot 009");
    }

    private static List<CardInstance> deskbotsIn(List<CardInstance> cards) {
        return cards.stream().filter(c -> Filters.isArchetype(c, DESKBOT)).toList();
    }

    private static List<CardInstance> purgeFuel(EffectContext ctx) {
        return Stream.concat(fieldOf(ctx, ctx.controller()).stream(), me(ctx).graveyard().stream())
                .filter(c -> Filters.isArchetype(c, DESKBOT) && !c.data.name().equals("Deskbot Base")).toList();
    }

    private static List<CardInstance> theirCards(EffectContext ctx) {
        PlayerState them = ctx.state().player(ctx.opponent());
        return Stream.of(them.hand(), fieldOf(ctx, ctx.opponent()), them.graveyard()).flatMap(List::stream).toList();
    }

    private static List<CardInstance> fieldOf(EffectContext ctx, int player) {
        return ctx.state().allCards().stream().filter(c -> c.controller() == player && c.zone().isOnField()).toList();
    }

    // ------------------------------------------------------------------ Kozmo

    private static void kozmo(CardScriptRegistry r) {
        // Kozmo Scaredy Lion
        add(r, 86013171L,
                jump("lion_jump", 3),
                on("lion_recall", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.payLp(500))
                        .target(Targeting.exactly(3, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                                && kozmoMonster(c)))
                        .resolve(ctx -> {
                            boolean moved = false;
                            for (CardInstance t : ctx.targets()) {
                                if (!ctx.isStillValidTarget(t)) continue;
                                ctx.sendToGraveyard(t);
                                moved |= t.zone() == ZoneType.GRAVEYARD;
                            }
                            if (moved) ctx.inflictDamage(ctx.opponent(), 500);
                        }));

        // Kozmoll Dark Lady
        add(r, 12408276L,
                jump("lady_jump", 6),
                on("lady_negate", QUICK).oncePerTurn().allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return up(ctx.source()) && link != null && link.effect().type() != EffectType.CARD_ACTIVATION
                                    && link.source().data.isMonster() && link.source() != ctx.source();
                        })
                        .cost(Cost.payLp(1000))
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));

        // Kozmo Landwalker
        add(r, 59496924L,
                rule("walker_guard", RestrictionKind.GUARDS_BY_DESTROYING_OTHER, (ctx, c) -> Filters.isArchetype(c, KOZMO)),
                wreck("grave_walker", 5));

        // Kozmo Dark Planet
        add(r, 85991529L,
                on("procedure", CONTINUOUS).procedure(new SummonProcedure(
                        (ctx, mats) -> mats.stream().mapToInt(ctx::level).sum() >= 10, false, 1,
                        (ctx, c) -> kozmoMonster(c), false, false, List.of(), true)),
                rule("from_hand", RestrictionKind.PROCEDURE_BANISHES_FROM_HAND, Filters.self()),
                rule("checked", RestrictionKind.PROCEDURE_CHECKS_CHOSEN, Filters.self()),
                rule("only", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()),
                rule("veil", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, Filters.self()),
                on("planet_negate", QUICK).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && MrdScripts.cardActivationBelow(ctx, true, false) && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> me(ctx).graveyard().stream().filter(ShviScriptsE::kozmoMonster).toList(), 1, (ctx, l) -> ctx.banish(l.getFirst()))))
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())),
                on("grave_planet", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard() && !planetFinds(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> search(ctx, planetFinds(ctx))));

        // Kozmourning
        add(r, 12385638L,
                on("activate", CARD_ACTIVATION),
                rule("mourning", RestrictionKind.BATTLE_VICTIMS_SHUFFLED_INTO_DECK, (ctx, c) -> {
                    CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                    CardInstance other = c == a ? t : c == t ? a : null;
                    return other != null && other.controller() == ctx.controller() && Filters.isArchetype(other, KOZMO);
                }),
                on("grave_mourning", QUICK).allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.FIRST_BATTLE_DAMAGE_BECOMES_LP, (c2, c) -> Filters.isArchetype(c, KOZMO))));
    }

    private static boolean kozmoMonster(CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, KOZMO);
    }

    private static List<CardInstance> planetFinds(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> kozmoMonster(c) && c.data.monster().level() <= 9).toList();
    }

    // ------------------------------------------------------------------ Kaiju

    private static void kaiju(CardScriptRegistry r) {
        // Thunder King, the Lightningstrike Kaiju
        add(r, 48770333L,
                kaijuProcedure(), onlyOneKaiju(),
                on("thunder_storm", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.canStillEnterBattlePhase() && kaijuCounters(ctx) >= 3)
                        .cost(kaijuCost(3, ctx -> {}))
                        .resolve(ctx -> {
                            ctx.restrictThisTurn(RestrictionKind.OPPONENT_CANNOT_ACTIVATE_THIS_TURN, (c2, c) -> false);
                            if (!up(ctx.source())) return;
                            int uid = ctx.source().uid, life = ctx.source().incarnation();
                            ctx.restrictThisTurn(RestrictionKind.THREE_ATTACKS_ON_MONSTERS, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }));

        // Super Anti-Kaiju War Machine Mecha-Dogoran
        add(r, 84769941L,
                on("procedure", CONTINUOUS).procedure(new SummonProcedure(new NoMaterials(ctx -> ctx.state().player(ctx.opponent()).monsters()
                        .stream().anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, KAIJU))), false)),
                rule("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                onlyOneKaiju(),
                on("mecha_equip", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0 && kaijuCounters(ctx) >= 2 && !mechaParts(ctx).isEmpty())
                        .cost(kaijuCost(2, ctx -> {}))
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || me(ctx).freeSpellTrapZone() < 0) return;
                            List<CardInstance> found = mechaParts(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.equip_monster", found, 1, 1).getFirst();
                            if (ctx.equipMonster(c, ctx.source())) ctx.setCardCounter(c, "mecha", ctx.source().uid + 1);
                        }),
                on("mecha_atk", CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.state().allCards().stream()
                        .filter(c -> c.zone().isOnField() && ctx.equippedMonster(c) == ctx.source() && ctx.cardCounter(c, "mecha") == ctx.source().uid + 1)
                        .mapToInt(ctx::originalAtk).sum(), ctx -> 0));

        // The Kaiju Files
        add(r, 11163040L,
                on("activate", CARD_ACTIVATION),
                on("files_count", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!faceUpSpell(ctx.source()) || !(e instanceof DuelEvent.Summoned s) || !s.type().isSpecial()) return;
                    CardInstance m = ctx.state().card(s.uid());
                    if (m == null || !m.isFaceUp() || !Filters.isArchetype(m, KAIJU)) return;
                    ZoneType from = ctx.arrivedFrom(m);
                    if (from != ZoneType.HAND && from != ZoneType.GRAVEYARD) return;
                    int occasion = ctx.state().turnNumber() * 1000 + ctx.summonOccasionsThisTurn(s.player());
                    if (ctx.cardCounter(ctx.source(), "occasion") == occasion) return;
                    ctx.setCardCounter(ctx.source(), "occasion", occasion);
                    int now = ctx.cardCounter(ctx.source(), EffectContext.KAIJU_COUNTER);
                    if (now < 5) ctx.setCardCounter(ctx.source(), EffectContext.KAIJU_COUNTER, now + 1);
                }),
                on("files_swap", IGNITION).oncePerTurn().specialSummons().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> faceUpSpell(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && Filters.isArchetype(c, KAIJU) && !swaps(ctx, c).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!faceUpSpell(ctx.source()) || !ctx.isStillValidTarget(t)) return;
                            int side = t.controller();
                            List<CardInstance> found = swaps(ctx, t);
                            if (!ctx.destroy(t) || found.isEmpty() || !ctx.state().player(side).roomForMonster(0)) return;
                            ctx.then();
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, side, ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("files_search", IGNITION)
                        .condition(ctx -> faceUpSpell(ctx.source()) && ctx.cardCounter(ctx.source(), EffectContext.KAIJU_COUNTER) >= 3
                                && !fileFinds(ctx).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> ctx.cardCounter(ctx.source(), EffectContext.KAIJU_COUNTER) >= 3,
                                ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> search(ctx, fileFinds(ctx))));
    }

    private static List<CardInstance> mechaParts(EffectContext ctx) {
        return Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, KAIJU)).toList();
    }

    private static List<CardInstance> swaps(EffectContext ctx, CardInstance t) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, KAIJU) && !c.data.name().equals(t.data.name())
                && ctx.canBeSpecialSummonedWithout(c, t, t.controller())).toList();
    }

    private static List<CardInstance> fileFinds(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> !c.data.isMonster() && Filters.isArchetype(c, KAIJU) && !c.data.name().equals("The Kaiju Files")).toList();
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Arkbrave Dragon
        add(r, 33282498L,
                on("brave_purge", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()
                                && ctx.arrivedFrom(ctx.source()) == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.canBanish() && !theirSpellTraps(ctx).isEmpty())
                        .resolve(ctx -> {
                            int n = 0;
                            for (CardInstance c : theirSpellTraps(ctx)) {
                                ctx.banish(c);
                                if (c.zone() == ZoneType.BANISHED) n++;
                            }
                            if (n > 0 && up(ctx.source())) ctx.modifyStats(ctx.source(), 200 * n, 200 * n);
                        }),
                on("grave_brave", TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.step() == null
                                && p.timing() == null && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.sentToGraveyardLastTurn(ctx.source()) && room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && c.data.monster().race() == MonsterRace.DRAGON && (ctx.level(c) == 7 || ctx.level(c) == 8)
                                && !c.data.name().equals("Arkbrave Dragon") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Blackwing - Decay the Ill Wind
        add(r, 19462747L,
                decayLevel("decay#up", 1),
                decayLevel("decay#down", -1),
                on("grave_decay", TRIGGER).oncePerTurn().allowedInDamageStep().inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null
                                && p.timing() == null && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.sentToGraveyardThisTurn(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.controller(), 1000)));

        // Symbol of Friendship
        add(r, 2295831L,
                on("reveal", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDrawn d && d.uid() == ctx.source().uid && !ctx.drawnByEffect(d)
                                && ctx.state().phase() == Phase.DRAW && ctx.source().zone() == ZoneType.HAND)
                        .condition(ctx -> fieldOf(ctx, ctx.controller()).isEmpty() && ctx.state().player(ctx.opponent()).monsters().size() >= 3)
                        .resolve(ctx -> {
                            CardInstance card = ctx.source();
                            if (card.zone() != ZoneType.HAND) return;
                            int uid = card.uid, life = card.incarnation();
                            ctx.reveal(card);
                            ctx.setCardCounter(card, "friendship", ctx.state().turnNumber());
                            ctx.restrictThisTurn(RestrictionKind.HANDS_REVEALED, (c2, c) -> c.uid == uid && c.incarnation() == life
                                    && (c2.state().phase() == Phase.DRAW || c2.state().phase() == Phase.STANDBY || c2.state().phase() == Phase.MAIN1));
                        }),
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().phase() == Phase.MAIN1 && ctx.state().turnPlayer() == ctx.controller()
                                && ctx.source().zone() == ZoneType.HAND && ctx.cardCounter(ctx.source(), "friendship") == ctx.state().turnNumber()
                                && !me(ctx).deck().isEmpty())
                        .resolve(ctx -> {
                            if (!me(ctx).deck().isEmpty()) search(ctx, List.copyOf(me(ctx).deck()));
                        }));

        // Red-Eyes Toon Dragon
        add(r, 31733941L,
                rule("sickness", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source() && ctx.summonedThisTurn(c)),
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source()
                        && Filters.controlsToonWorld(ctx, ctx.controller())
                        && ctx.state().player(ctx.opponent()).monsters().stream().noneMatch(m -> m.isFaceUp() && ctx.isToon(m))),
                on("toon_call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx) && !toonHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = toonHand(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummonIgnoringConditions(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Shining Hope Road
        add(r, 62829077L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && freeZones(ctx) >= 3)
                .cost(Cost.of(ctx -> !ctx.specialSummonedThisTurn(ctx.controller()),
                        ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (c2, c) -> false)))
                .target(new Targeting(3, 3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && ctx.canBeSpecialSummoned(c))
                        // même Niveau / Rang d'abord : la lecture des Matériels est trop chère pour tous les trios du Cimetière
                        .withSetRule((ctx, s) -> s.size() == 3 && s.stream().map(c -> c.data.monster().level()).distinct().count() == 1
                                && me(ctx).extraDeck().stream()
                                .anyMatch(x -> utopia(x) && MaterialRules.xyz(x.data, s.stream().map(c -> c.data).toList()))))
                .resolve(ctx -> {
                    List<CardInstance> three = ctx.targets();
                    if (three.stream().anyMatch(c -> !ctx.isStillValidTarget(c) || !ctx.canBeSpecialSummoned(c)) || freeZones(ctx) < 3) return;
                    List<BattlePosition> positions = three.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < 3; i++) {
                        ctx.specialSummon(three.get(i), ctx.controller(), positions.get(i));
                        ctx.negateEffects(three.get(i));
                    }
                    List<Integer> uids = three.stream().map(c -> c.uid).toList();
                    ctx.andThen(next -> {
                        List<CardInstance> mats = uids.stream().map(u -> next.state().card(u)).toList();
                        List<CardInstance> xyz = next.state().player(next.controller()).extraDeck().stream()
                                .filter(x -> utopia(x) && next.xyzSummonable(x, mats)).toList();
                        if (xyz.isEmpty()) return;
                        CardInstance x = next.select("ygocraft.select.special_summon", xyz, 1, 1).getFirst();
                        next.xyzSummon(x, mats, next.choosePosition(x));
                    });
                }));

        // Rebellion
        add(r, 87567063L, on("activate", CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> ctx.state().phase() == Phase.BATTLE && ctx.controlCanChange() && me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.takeControl(t, EffectContext.Until.END_OF_BATTLE_PHASE);
                    int uid = t.uid, player = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == player && c.uid != uid);
                }));

        // Angmarl the Fiendish Monarch
        add(r, 65612386L, on("angmarl_recall", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                .condition(ctx -> ctx.canBanishFromGraveyard() && !angmarlSpells(ctx).isEmpty())
                .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost", ShviScriptsE::angmarlSpells, 1, (ctx, l) -> {
                    ctx.setCostValue(l.getFirst().uid);
                    ctx.banish(l.getFirst());
                })))
                .resolve(ctx -> {
                    CardInstance paid = ctx.state().card(ctx.costValue());
                    if (paid != null && !copies(ctx, paid).isEmpty()) search(ctx, copies(ctx, paid));
                }));

        // Tuner's High : la valeur du coût retient la carte défaussée et son Niveau en main
        add(r, 85821180L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream()
                                .filter(c -> c != ctx.source() && c.data.isMonster() && !tuners(ctx, c, ctx.level(c)).isEmpty()).toList(), 1,
                        (ctx, l) -> {
                            CardInstance c = l.getFirst();
                            ctx.setCostValue(c.uid * 100 + ctx.level(c));
                            ctx.discard(c);
                        }))
                .resolve(ctx -> {
                    CardInstance paid = ctx.state().card(ctx.costValue() / 100);
                    if (paid == null || !room(ctx)) return;
                    List<CardInstance> found = tuners(ctx, paid, ctx.costValue() % 100);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Scapeghost
        add(r, 67284107L, on("flip", EffectType.FLIP).optional().specialSummons()
                .condition(ctx -> room(ctx))
                .resolve(ctx -> {
                    int free = (int) (5 - me(ctx).monsters().stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE).count());
                    if (free <= 0) return;
                    int n = free == 1 ? 1 : 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.how_many",
                            java.util.stream.IntStream.rangeClosed(1, Math.min(free, 5)).mapToObj(i -> "ygocraft.option.count_" + i).toList());
                    BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                    for (int i = 0; i < n; i++) if (!ctx.specialSummonToken(BLACK_SHEEP_TOKEN, ctx.controller(), pos)) break;
                }));
    }

    private static EffectDefinition.Builder decayLevel(String key, int delta) {
        return on(key, TRIGGER).optional().hardOncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP && s.type() != SummonType.SET)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, "Blackwing")
                        && c.data.monster().hasLevel() && ctx.level(c) + delta >= 1))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t))
                        ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER) + delta);
                });
    }

    private static List<CardInstance> theirSpellTraps(EffectContext ctx) {
        return fieldOf(ctx, ctx.opponent()).stream().filter(c -> c.zone() != ZoneType.MONSTER_ZONE && c.isFaceUp()).toList();
    }

    private static List<CardInstance> toonHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.isToon(c) && !c.data.name().equals("Red-Eyes Toon Dragon")
                && ctx.canBeSpecialSummonedIgnoringConditions(c)).toList();
    }

    private static boolean utopia(CardInstance c) {
        return c.data.isMonster() && c.data.monster().isXyz() && (c.data.name().contains("Utopia") || c.data.name().contains("Utopic"));
    }

    private static int freeZones(EffectContext ctx) {
        return 5 - (int) me(ctx).monsters().stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE).count();
    }

    private static List<CardInstance> angmarlSpells(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c.data.isSpell() && !copies(ctx, c).isEmpty()).toList();
    }

    private static List<CardInstance> copies(EffectContext ctx, CardInstance of) {
        return me(ctx).deck().stream().filter(c -> c.data.name().equals(of.data.name())).toList();
    }

    private static List<CardInstance> tuners(EffectContext ctx, CardInstance paid, int level) {
        MonsterData p = paid.data.monster();
        if (!p.hasLevel()) return List.of();
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.isTuner(c) && c.data.monster().race() == p.race()
                && c.data.monster().attribute() == p.attribute() && c.data.monster().hasLevel() && c.data.monster().level() == level + 1
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ commun

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.reveal(c);
        ctx.shuffleDeck(ctx.controller());
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static boolean room(EffectContext ctx) { return me(ctx).roomForMonster(0); }
    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean fieldSpell(CardInstance c) { return c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp(); }
    private static boolean faceUpSpell(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
