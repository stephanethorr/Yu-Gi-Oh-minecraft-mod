package com.ygocraft.cards.abyr;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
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
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Abyss Rising, lot A. */
final class AbyrScriptsA {
    private AbyrScriptsA() {}

    // ------------------------------------------------------------------ aides

    private static boolean mermail(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Mermail"); }

    private static boolean water(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER); }

    private static boolean myGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean mine(EffectContext ctx, CardInstance c) { return monsterUp(c) && c.controller() == ctx.controller(); }

    /** « Discard {@code n} (other) WATER monsters to the GY ». */
    private static Cost discardWater(int n) {
        return Cost.choose("ygocraft.select.discard_cost",
                ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source() && water(ctx, c)).toList(), n,
                (ctx, chosen) -> chosen.forEach(ctx::discard));
    }

    private static boolean summoned(EffectContext ctx, DuelEvent e) {          // « Normal or Special Summoned »
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP && s.type() != SummonType.SET;
    }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter affected) {
        return on(key, CONTINUOUS).restriction(kind, affected);
    }

    /** « You can … ; Special Summon this card from your hand. » puis « When Summoned this way » (marqueur sur la carte). */
    private static EffectDefinition.Builder riseFromHand(Cost cost) {
        return on("rise_hand", IGNITION).fromHand().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(cost)
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.HAND || !room(ctx) || !ctx.canBeSpecialSummoned(self)) return;
                    if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.setCardCounter(self, "risen", 1);
                });
    }

    private static EffectDefinition.Builder whenRisen(String key) {
        return on(key, TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> summoned(ctx, e) && ctx.cardCounter(ctx.source(), "risen") == 1);
    }

    /** Abyss-scale : équipé à un « Mermail », annule à la résolution un effet adverse activé sur son Terrain, puis part. */
    private static void scale(CardScriptRegistry r, long id, int atk, CardFilter negates) {
        r.register(new SimpleScript(id, List.of(
                MrdScripts.equipActivation((ctx, c) -> monsterUp(c) && mermail(c), atk, 0),
                LobScripts.equipOnlyTo((ctx, c) -> mermail(c)),
                rule("snare", RestrictionKind.NEGATES_RESOLVING_THEN_SENT, (ctx, src) -> {
                    var link = ctx.resolvingLink();
                    return link != null && link.source().uid == src.uid && link.controller() != ctx.controller() && negates.test(ctx, src);
                }).build())));
    }

    // ------------------------------------------------------------------ cartes

    static void register(CardScriptRegistry r) {
        // Mermail Abysslinde
        CardFilter otherThanLinde = (ctx, c) -> mermail(c) && !Filters.hasName(c, "Mermail Abysslinde");
        add(r, 23899727L, on("sink", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .condition(ctx -> canSummonFromDeck(ctx, otherThanLinde))
                .resolve(ctx -> summonFromDeck(ctx, otherThanLinde)));

        // Mermail Abyssgunde
        add(r, 69293721L, on("surface", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDiscarded d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(AbyrScriptsA::room)
                .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && mermail(c) && !Filters.hasName(c, "Mermail Abyssgunde")
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Mermail Abysshilde
        CardFilter otherThanHilde = (ctx, c) -> mermail(c) && !Filters.hasName(c, "Mermail Abysshilde");
        add(r, 96682430L, on("call", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> room(ctx) && !summonable(ctx, me(ctx).hand(), otherThanHilde).isEmpty())
                .resolve(ctx -> summonOne(ctx, summonable(ctx, me(ctx).hand(), otherThanHilde))));

        // Mermail Abyssturge
        add(r, 22076135L, on("salvage", TRIGGER).optional().canMissTiming().hardOncePerTurn().allowedInDamageStep()
                .when(AbyrScriptsA::summoned)
                .cost(discardWater(1))
                .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && water(ctx, c) && ctx.levelAtMost(c, 3)).chosenAfterCost())
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Mermail Abysspike
        CardFilter level3Water = (ctx, c) -> water(ctx, c) && c.data.monster().level() == 3;
        add(r, 58471134L, on("search", TRIGGER).optional().canMissTiming().hardOncePerTurn().allowedInDamageStep()
                .when(AbyrScriptsA::summoned)
                .condition(ctx -> !deck(ctx, level3Water).isEmpty())
                .cost(discardWater(1))
                .resolve(ctx -> search(ctx, level3Water)));

        // Mermail Abysslung
        add(r, 95466842L,
                rule("veil", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c != ctx.source() && mine(ctx, c) && water(ctx, c)),
                on("tide", CONTINUOUS).scalingAura((ctx, c) -> mine(ctx, c) && water(ctx, c), ctx -> 300, ctx -> 0));

        // Mermail Abyssmegalo
        CardFilter abyssSpellTrap = (ctx, c) -> !c.data.isMonster() && Filters.isArchetype(c, "Abyss-");
        add(r, 21954587L,
                riseFromHand(discardWater(2)),
                whenRisen("lore").condition(ctx -> !deck(ctx, abyssSpellTrap).isEmpty()).resolve(ctx -> search(ctx, abyssSpellTrap)),
                on("surge", IGNITION)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.state().turnNumber() > 1 && ctx.state().phase() != Phase.MAIN2
                                && ctx.cardCounter(ctx.source(), "surge") != ctx.state().turnNumber())
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c != ctx.source() && c.position() == BattlePosition.FACE_UP_ATTACK && water(ctx, c)).toList(), 1,
                                (ctx, chosen) -> {
                                    chosen.forEach(ctx::tribute);
                                    ctx.setCardCounter(ctx.source(), "surge", ctx.state().turnNumber());
                                }))
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source())) return;
                            int uid = ctx.source().uid, incarnation = ctx.source().incarnation();
                            ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, (x, c) -> c.uid == uid && c.incarnation() == incarnation);
                        }));

        // Abyss Warrior
        add(r, 88409165L, on("undertow", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(discardWater(1))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    boolean top = t.data.isExtraDeck() || ctx.chooseOption(ctx.controller(), "ygocraft.select.top_or_bottom",
                            List.of("ygocraft.option.deck_top", "ygocraft.option.deck_bottom")) == 0;
                    if (top) ctx.sendToDeckTop(t); else ctx.sendToDeckBottom(t);
                }));

        // Fishborg Planter — 1 seule fois tant qu'elle reste au Cimetière (marqueur), et 1 fois par tour par nom.
        add(r, 51282878L, on("grave_plant", IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.cardCounter(ctx.source(), "planted") == 0
                        && !me(ctx).deck().isEmpty() && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCardCounter(ctx.source(), "planted", 1)))
                .resolve(ctx -> {
                    if (me(ctx).deck().isEmpty()) return;
                    CardInstance self = ctx.source(), top = me(ctx).deck().getFirst();
                    boolean wet = water(ctx, top);                       // lu avant l'envoi : la question vient avant toute modification
                    BattlePosition position = wet && self.zone() == ZoneType.GRAVEYARD ? ctx.choosePosition(self) : null;
                    ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1);
                    CardInstance sent = ctx.state().card(top.uid);
                    if (position == null || sent == null || sent.zone() != ZoneType.GRAVEYARD || !water(ctx, sent)
                            || self.zone() != ZoneType.GRAVEYARD || !room(ctx) || !ctx.canBeSpecialSummoned(self)) return;
                    ctx.then();
                    ctx.specialSummon(self, ctx.controller(), position);
                }));

        // Number C32: Shark Drake Veiss — bannir 1 monstre du Cimetière et détacher 1 Matériel (un seul choix de 2 cartes).
        Cost veiss = Cost.detach(1);                             // accepte aussi Freezadon et Xyz Override
        add(r, 49221191L, on("abyss", QUICK).allowedInDamageStep()
                .condition(ctx -> monsterUp(ctx.source()) && me(ctx).lifePoints() <= 1000 && ctx.damageNotYetCalculated())
                .cost(Cost.chooseSet("ygocraft.select.detach_and_banish",
                        ctx -> Stream.concat(veiss.choice(ctx).candidates().stream(), ctx.banishableGraveyardMonsters((x, c) -> true).stream()).toList(), 2,
                        ctx -> veiss.canPay(ctx) && !ctx.banishableGraveyardMonsters((x, c) -> true).isEmpty(),
                        (ctx, chosen) -> chosen.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).count() == 1,
                        (ctx, chosen) -> {                      // le monstre d'abord : le Matériel détaché ne peut pas être banni
                            chosen.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).toList().forEach(ctx::banish);
                            veiss.pay(ctx, chosen.stream().filter(c -> c.zone() != ZoneType.GRAVEYARD && c.zone() != ZoneType.BANISHED).toList());
                        }))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && (ctx.effectiveAtk(c) > 0 || ctx.effectiveDef(c) > 0)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    ctx.setFinalAtkThisTurn(t, 0);
                    ctx.setFinalDefThisTurn(t, 0);
                }));

        // Mermail Abyssgaios
        add(r, 74371660L,
                rule("pressure", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.data.isMonster() && ctx.level(c) >= 5 && ctx.overlayCount(ctx.source()) > 0),
                on("crush", QUICK).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && !weakerFoes(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source())) return;
                            for (CardInstance m : weakerFoes(ctx)) {
                                int uid = m.uid, incarnation = m.incarnation();
                                ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, c) -> c.uid == uid && c.incarnation() == incarnation);
                            }
                        }));

        // Abyss-scale of the Kraken
        scale(r, 8719957L, 400, (ctx, src) -> src.data.isMonster() && ctx.activationZone(ctx.resolvingLink()) == ZoneType.MONSTER_ZONE);

        // Lemuria, the Forgotten City (toujours « Umi » : Filters.isUmi)
        add(r, 34103656L,
                on("activate", CARD_ACTIVATION),
                on("tide", CONTINUOUS).scalingAura((ctx, c) -> monsterUp(c) && water(ctx, c), ctx -> 200, ctx -> 200),
                on("rise_levels", IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.source().isFaceUp() && !levelledWaters(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!ctx.source().isFaceUp()) return;
                            int n = (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && water(ctx, c)).count();
                            levelledWaters(ctx).forEach(c -> ctx.changeLevelThisTurn(c, n));
                        }));

        // Abyss-squall
        add(r, 34707034L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.freeMonsterZoneCodes().size() >= 3)
                .target(Targeting.exactly(3, (ctx, c) -> myGrave(ctx, c) && mermail(c)
                        && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream()
                            .filter(c -> ctx.isStillValidTarget(c) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
                    if (ctx.freeMonsterZoneCodes().size() < back.size()) return;
                    List<CardInstance> in = new ArrayList<>();
                    for (CardInstance c : back) {
                        int uid = c.uid;
                        if (!ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) continue;
                        CardInstance m = ctx.state().card(uid);
                        ctx.negateEffects(m);
                        ctx.forbidAttackUntilTurn(m, Integer.MAX_VALUE);
                        in.add(m);
                    }
                    List<int[]> marked = in.stream().map(m -> new int[]{m.uid, m.incarnation()}).toList();
                    ctx.atEndPhase(end -> end.destroyAll(marked.stream().map(x -> end.state().card(x[0]))
                            .filter(m -> m != null && m.zone() == ZoneType.MONSTER_ZONE).toList()));
                }));

        // Abyss-sphere
        CardFilter sphereMermail = (ctx, c) -> mermail(c);
        add(r, 60202749L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> canSummonFromDeck(ctx, sphereMermail))
                        .cost(Cost.of(ctx -> true, AbyrScriptsA::sinkSphereLater))
                        .resolve(ctx -> {
                            if (!ctx.source().isFaceUp() || !room(ctx)) return;
                            List<CardInstance> found = summonable(ctx, me(ctx).deck(), sphereMermail);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            BattlePosition position = ctx.choosePosition(c);
                            int uid = c.uid;
                            if (ctx.specialSummon(c, ctx.controller(), position)) {
                                ctx.negateEffects(ctx.state().card(uid));
                                ctx.setCardCounter(ctx.source(), "linked", uid + 1);
                            }
                            ctx.shuffleDeck(ctx.controller());
                        }),
                rule("no_spells", RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> c.data.isSpell() && c.controller() == ctx.controller()),
                on("left", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField())
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.previousCardCounter(ctx.source(), "linked") - 1);
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(m);
                        }));

        // Abyss-strom
        add(r, 97697447L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> myUmis(ctx).stream().anyMatch(u -> allSpellTraps(ctx).stream().anyMatch(c -> c != u)))
                .cost(Cost.choose("ygocraft.select.send_cost", ctx -> myUmis(ctx).stream()
                        .filter(u -> allSpellTraps(ctx).stream().anyMatch(c -> c != u)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .resolve(ctx -> allSpellTraps(ctx).forEach(ctx::sendToGraveyard)));

        // Mermail Abyssmander
        add(r, 21767650L, on("grave_mander", IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !levelledMermails(ctx).isEmpty())
                .cost(Cost.declaring(Cost.banishing(Cost.of(EffectContext::canBanishFromGraveyard, ctx -> ctx.banish(ctx.source()))),
                        "ygocraft.select.level_gain", ctx -> List.of("ygocraft.option.level_one", "ygocraft.option.level_two")))
                .resolve(ctx -> levelledMermails(ctx).forEach(c -> ctx.setCardCounter(c, EffectContext.LEVEL_COUNTER,
                        ctx.cardCounter(c, EffectContext.LEVEL_COUNTER) + 1 + ctx.costValue()))));

        // Abyss Dweller
        add(r, 21044178L,
                on("tide", CONTINUOUS).scalingAura((ctx, c) -> mine(ctx, c) && water(ctx, c), ctx -> ctx.source().overlayUnits().stream()
                        .anyMatch(u -> u.data.isMonster() && u.data.monster().attribute() == Attribute.WATER) ? 500 : 0, ctx -> 0),
                on("seal", QUICK).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            int foe = ctx.opponent();
                            CardFilter theirs = (x, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == foe;
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, theirs);
                            ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, theirs);
                        }));

        // Uminotaurus
        add(r, 30464153L, rule("pierce", RestrictionKind.PIERCING, (ctx, c) -> mine(ctx, c)
                && (ctx.race(c) == MonsterRace.FISH || ctx.race(c) == MonsterRace.SEA_SERPENT || ctx.race(c) == MonsterRace.AQUA)));

        // Fishborg Launcher (Matériel Synchro : lu dans le texte par MaterialRules)
        add(r, 66853752L, on("grave_launch", IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && onlyWaterInGrave(ctx) && room(ctx)
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.GRAVEYARD || !onlyWaterInGrave(ctx) || !room(ctx) || !ctx.canBeSpecialSummoned(self)) return;
                    if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.banishWhenItLeaves(self);
                }));

        // Bahamut Shark
        add(r, 440556L, on("call", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && room(ctx) && !smallSharks(ctx).isEmpty())
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    List<CardInstance> found = smallSharks(ctx);
                    if (!found.isEmpty() && room(ctx)) {
                        CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                        ctx.specialSummonFromExtra(c, ctx.choosePosition(c));
                    }
                    if (monsterUp(ctx.source())) ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                }));

        // Attack the Moon!
        add(r, 83715234L,
                on("activate", CARD_ACTIVATION),
                on("moonshot", TRIGGER).optional().canMissTiming().oncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> {
                            if (!ctx.source().isFaceUp() || !(e instanceof DuelEvent.PositionChanged p)
                                    || p.from().isAttack() == p.position().isAttack()) return false;
                            CardInstance m = ctx.state().card(p.uid());
                            return m != null && m.zone() == ZoneType.MONSTER_ZONE && m.controller() == ctx.controller()
                                    && ctx.race(m) == MonsterRace.ROCK;
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.opponent()
                                && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)))
                        .resolve(ctx -> {
                            if (ctx.source().isFaceUp() && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }));

        // Cash Back
        add(r, 59957503L, on("activate", CARD_ACTIVATION).allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.controller() == ctx.opponent() && ctx.paidLifePoints(link)
                            && (link.source().data.isMonster() || link.effect().type() == CARD_ACTIVATION);
                })
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null || !ctx.negateActivationOnly(link)) return;
                    CardInstance c = ctx.sourceStillThere(link);
                    if (c != null && c.zone() != ZoneType.DECK && c.zone() != ZoneType.EXTRA_DECK) ctx.shuffleIntoDeckOf(c, c.owner);
                }));

        // Gagagigo the Risen : aucun effet (les Matériels Xyz sont lus dans le texte).
    }

    private static List<CardInstance> weakerFoes(EffectContext ctx) {
        int atk = ctx.effectiveAtk(ctx.source());
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.isFaceUp() && ctx.effectiveAtk(c) < atk).toList();
    }

    private static List<CardInstance> levelledWaters(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && water(ctx, c) && ctx.level(c) > 0).toList();
    }

    private static List<CardInstance> levelledMermails(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && mermail(c) && ctx.level(c) > 0).toList();
    }

    private static List<CardInstance> allSpellTraps(EffectContext ctx) {
        return Stream.of(0, 1).flatMap(p -> Stream.concat(ctx.state().player(p).spellTraps().stream(),
                        ctx.state().player(p).monsters().stream().filter(c -> c.data.isTrap())))
                .filter(c -> c != ctx.source()).distinct().toList();
    }

    private static List<CardInstance> myUmis(EffectContext ctx) {
        return me(ctx).spellTraps().stream().filter(c -> c.isFaceUp() && c != ctx.source()
                && (Filters.isUmi(c) || Filters.nameOf(c).equals("Umi"))).toList();
    }

    private static boolean onlyWaterInGrave(EffectContext ctx) {
        List<CardInstance> others = me(ctx).graveyard().stream()
                .filter(c -> c.data.isMonster() && !Filters.hasName(c, "Fishborg Launcher")).toList();
        return !others.isEmpty() && others.stream().allMatch(c -> water(ctx, c));
    }

    private static List<CardInstance> smallSharks(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> c.data.isMonster() && c.data.monster().isXyz() && c.rank() <= 3
                && water(ctx, c)).toList();                             // l'Extra Deck : pas d'« Invocation correcte » exigée
    }

    /** « Destroy this card during your opponent's next End Phase after activation. » */
    private static void sinkSphereLater(EffectContext ctx) {
        int turn = ctx.state().turnNumber();
        int when = ctx.state().turnPlayer() != ctx.opponent() ? turn + 1 : ctx.state().phase() == Phase.END ? turn + 2 : turn;
        CardInstance self = ctx.source();
        int incarnation = self.incarnation();
        ctx.atEndPhaseOfTurn(when, end -> {
            CardInstance now = end.state().card(self.uid);
            if (now != null && now.zone().isOnField() && now.incarnation() == incarnation) end.destroy(now);
        });
    }
}
