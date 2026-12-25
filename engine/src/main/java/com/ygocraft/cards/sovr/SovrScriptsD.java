package com.ygocraft.cards.sovr;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Stardust Overdrive (et produits spéciaux), lot D : Demoiselles de Fortune, Dragon Majestueux, Néosphère… */
public final class SovrScriptsD {
    private SovrScriptsD() {}

    static void register(CardScriptRegistry r) {
        fortuneLadies(r);
        fortuneCards(r);
        monsters(r);
        spells(r);
    }

    // ------------------------------------------------------------------ aides (partagées avec AnprScriptsD)

    public static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    public static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f).build();
    }

    public static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    public static boolean isLady(CardInstance c) { return c.data.isMonster() && c.data.name().contains("Fortune Lady"); }

    public static boolean phase(EffectContext ctx, DuelEvent e, Phase phase) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == phase && p.step() == null && p.timing() == null;
    }

    /** « ATK/DEF become its Level x N ». */
    public static EffectDefinition ladyStats(int factor) {
        return on("stats", CONTINUOUS).originalStats(ctx -> factor * ctx.level(ctx.source()), ctx -> factor * ctx.level(ctx.source())).build();
    }

    /** « During your Standby Phase: increase this card's Level by 1 (max. 12) ». */
    public static EffectDefinition ladyLevelUp() {
        return on("level_up", TRIGGER)
                .when((ctx, e) -> phase(ctx, e, Phase.STANDBY) && monsterUp(ctx.source()) && ctx.state().turnPlayer() == ctx.controller())
                .condition(ctx -> ctx.levelAtMost(ctx.source(), 11))
                .resolve(ctx -> { if (monsterUp(ctx.source()) && ctx.levelAtMost(ctx.source(), 11)) changeLevel(ctx, ctx.source(), 1); }).build();
    }

    /** Change durablement le Niveau d'un monstre face recto (compteur de Niveau). */
    public static void changeLevel(EffectContext ctx, CardInstance c, int delta) {
        ctx.setCardCounter(c, EffectContext.LEVEL_COUNTER, ctx.cardCounter(c, EffectContext.LEVEL_COUNTER) + delta);
    }

    private static List<CardInstance> mine(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static CardFilter myLady() { return (ctx, c) -> monsterUp(c) && isLady(c) && c.controller() == ctx.controller(); }

    private static CardFilter myGraveLady() {
        return (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && isLady(c) && ctx.canBeSpecialSummoned(c);
    }

    private static List<CardInstance> fieldCards(EffectContext ctx, int player) {
        return Stream.concat(ctx.state().player(player).monsters().stream(), ctx.state().player(player).spellTraps().stream())
                .distinct().toList();
    }

    // ------------------------------------------------------------------ Demoiselles de Fortune

    private static void fortuneLadies(CardScriptRegistry r) {
        // Fortune Lady Wind — à son Invocation Normale, détruit autant de Magies/Pièges adverses que vos Demoiselles.
        r.register(SimpleScript.of(82693917L, ladyStats(300), ladyLevelUp(),
                on("gust", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE) && monsterUp(ctx.source()))
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> foes = ctx.state().player(ctx.opponent()).spellTraps();
                            int n = (int) Math.min(mine(ctx).stream().filter(c -> monsterUp(c) && isLady(c)).count(), foes.size());
                            if (n > 0) ctx.destroyAll(ctx.select("ygocraft.select.destroy", foes, n, n));
                        }).build()));

        // Fortune Lady Water — Invoquée Spécialement avec une autre Demoiselle : piochez 2.
        r.register(SimpleScript.of(29088922L, ladyStats(300), ladyLevelUp(),
                on("tide", TRIGGER).drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .condition(ctx -> mine(ctx).stream().anyMatch(c -> monsterUp(c) && isLady(c) && !Filters.hasName(c, "Fortune Lady Water")))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));

        // Fortune Lady Dark — une de vos Demoiselles détruit un monstre adverse au combat : réanimez-en une.
        r.register(SimpleScript.of(55586621L, ladyStats(400), ladyLevelUp(),
                on("requiem", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || !monsterUp(ctx.source())) return false;
                            CardInstance v = ctx.state().card(d.uid());
                            return v != null && v.zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(v) != ctx.controller()
                                    && mine(ctx).stream().anyMatch(c -> monsterUp(c) && isLady(c)
                                    && ctx.destroyedByBattleThisTurn(c).contains(v));
                        })
                        .target(Targeting.exactly(1, myGraveLady()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));

        // Fortune Lady Earth — chaque fois que son Niveau augmente : 400 dommages.
        r.register(SimpleScript.of(82971335L, ladyStats(400), ladyLevelUp(),
                on("quake", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.LevelIncreased l && l.uid() == ctx.source().uid)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 400)).build()));
    }

    private static boolean oneOfLadyAndOther(EffectContext ctx, List<CardInstance> t) {
        return t.size() == 2 && (strongLady(ctx, t.get(0)) || strongLady(ctx, t.get(1)));
    }

    private static boolean strongLady(EffectContext ctx, CardInstance c) { return myLady().test(ctx, c) && ctx.level(c) > 3; }

    private static void fortuneCards(CardScriptRegistry r) {
        // Solitaire Magician — Niveau d'une Demoiselle -3, détruisez un autre monstre face recto.
        r.register(SimpleScript.of(28966434L, on("solitaire", IGNITION).oncePerTurn().destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> monsterUp(ctx.source()))
                .target(Targeting.exactly(2, (ctx, c) -> monsterUp(c)).withSetRule(SovrScriptsD::oneOfLadyAndOther))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    CardInstance lady = strongLady(ctx, a) ? a : b, other = lady == a ? b : a;
                    if (!ctx.isStillValidTarget(lady) || !monsterUp(lady)) return;
                    changeLevel(ctx, lady, -3);
                    if (ctx.isStillValidTarget(other)) ctx.destroy(other);
                }).build()));

        // Fortune's Future — 1 Demoiselle bannie retourne au Cimetière, puis piochez 2.
        r.register(SimpleScript.of(68663748L, on("activate", CARD_ACTIVATION).drawsCards()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller() && isLady(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.sendToGraveyard(t);
                    if (t.zone() != ZoneType.GRAVEYARD) return;
                    ctx.then();
                    ctx.draw(ctx.controller(), 2);
                }).build()));

        // Time Passage — Niveau d'une Demoiselle +3 jusqu'à la End Phase.
        r.register(SimpleScript.of(94068856L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, myLady()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.changeLevelThisTurn(t, 3);
                }).build()));

        // Bending Destiny — annulez une Magie/un Piège ou une Invocation Normale, bannie jusqu'à la End Phase.
        r.register(SimpleScript.of(94662235L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> {
                    List<CardInstance> up = mine(ctx).stream().filter(CardInstance::isFaceUp).toList();
                    if (up.isEmpty() || !up.stream().allMatch(SovrScriptsD::isLady)) return false;
                    var link = ctx.respondingTo();
                    return link != null ? link.effect().type() == CARD_ACTIVATION
                            : ctx.beingSummoned().stream().anyMatch(ctx::beingNormalSummoned);
                })
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link != null) {
                        if (ctx.negateActivationOnly(link)) {
                            ctx.banish(link.source());
                            backAtEndPhase(ctx, link.source());
                        }
                        return;
                    }
                    for (CardInstance m : ctx.beingSummoned().stream().filter(ctx::beingNormalSummoned).toList()) {
                        ctx.negateSummonAndBanish(m);
                        backAtEndPhase(ctx, m);
                    }
                }).build()));

        // Inherited Fortune — Invoque jusqu'à 2 Demoiselles de la main à votre prochaine Standby Phase.
        r.register(SimpleScript.of(20057949L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().allCards().stream().anyMatch(c -> isLady(c) && ctx.destroyedOnFieldThisTurn(c)
                        && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller()))
                .resolve(ctx -> {
                    int turn = ctx.state().turnNumber();
                    ctx.watchEvents(turn + 2, (c, e) -> {
                        if (!phase(c, e, Phase.STANDBY) || c.state().turnPlayer() != c.controller() || c.state().turnNumber() <= turn) return false;
                        c.applyOutsideChain(SovrScriptsD::inherit);
                        return true;
                    });
                }).build()));
    }

    private static void backAtEndPhase(EffectContext ctx, CardInstance c) {
        if (c.zone() != ZoneType.BANISHED) return;
        int incarnation = c.incarnation();
        ctx.atEndPhase(later -> { if (c.zone() == ZoneType.BANISHED && c.incarnation() == incarnation) later.returnToHand(c); });
    }

    private static void inherit(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> hand = me.hand().stream().filter(c -> isLady(c) && ctx.canBeSpecialSummoned(c)).toList();
        int zones = (int) (5 - me.monsters().size());
        int max = Math.min(2, Math.min(zones, hand.size()));
        if (max <= 0) return;
        List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", hand, 1, max);
        List<com.ygocraft.engine.state.BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
        for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
    }

    // ------------------------------------------------------------------ monstres

    private static boolean fiend(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND; }

    private static List<CardInstance> fiendCost(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return Stream.concat(me.monsters().stream(), me.hand().stream()).filter(c -> c != ctx.source() && fiend(ctx, c)).toList();
    }

    private static boolean oneFieldOneHand(List<CardInstance> s) {
        return s.size() == 2 && s.stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE).count() == 1
                && s.stream().filter(c -> c.zone() == ZoneType.HAND).count() == 1;
    }

    private static boolean darkAndWind(EffectContext ctx, List<CardInstance> s) {
        if (s.size() != 2) return false;
        CardInstance a = s.get(0), b = s.get(1);
        return ctx.hasAttribute(a, Attribute.DARK) && ctx.hasAttribute(b, Attribute.WIND)
                || ctx.hasAttribute(a, Attribute.WIND) && ctx.hasAttribute(b, Attribute.DARK);
    }

    private static boolean pairExists(EffectContext ctx, List<CardInstance> cards) {
        for (CardInstance a : cards) for (CardInstance b : cards) if (a != b && darkAndWind(ctx, List.of(a, b))) return true;
        return false;
    }

    private static Cost darkAndWindCost(String prompt, java.util.function.Function<EffectContext, List<CardInstance>> from) {
        return Cost.chooseSet(prompt, from, 2, ctx -> pairExists(ctx, from.apply(ctx)), SovrScriptsD::darkAndWind,
                (ctx, chosen) -> chosen.forEach(ctx::banish));
    }

    private static EffectDefinition simorgh(String key, ZoneType from, Cost cost) {
        EffectDefinition.Builder b = on(key, IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == from && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(cost)
                .resolve(ctx -> {
                    if (ctx.source().zone() == from) ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                });
        return (from == ZoneType.HAND ? b.fromHand() : b).build();
    }

    private static void monsters(CardScriptRegistry r) {
        // Darkness Neosphere — Invocation seulement pendant une attaque adverse, en envoyant 2 Démons (Terrain et main).
        r.register(SimpleScript.of(60417395L,
                on("nomi", CONTINUOUS).cannotNormalSummon().build(),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("ambush", QUICK).fromHand().specialSummons().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && MrdScripts.opponentJustAttacked(ctx)
                                && ctx.canBeSpecialSummonedProperly(ctx.source()))
                        .cost(Cost.chooseSet("ygocraft.select.send_cost", SovrScriptsD::fiendCost, 2,
                                ctx -> fiendCost(ctx).stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE)
                                        && fiendCost(ctx).stream().anyMatch(c -> c.zone() == ZoneType.HAND),
                                (ctx, s) -> oneFieldOneHand(s), (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                                ctx.specialSummonProperly(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }).build(),
                rule("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                on("recall", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && !faceUpTraps(ctx).isEmpty())
                        .resolve(ctx -> faceUpTraps(ctx).forEach(ctx::returnToHand)).build()));

        // Dark Spider — Niveau d'un Insecte à vous +2 jusqu'à la End Phase.
        r.register(SimpleScript.of(81759748L, on("web", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.INSECT))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.changeLevelThisTurn(t, 2);
                }).build()));

        // Dark Simorgh — aussi VENT ; s'Invoque en bannissant TÉNÈBRES + VENT ; l'adversaire ne peut rien Poser.
        r.register(SimpleScript.of(11366199L,
                rule("wind", RestrictionKind.ALSO_WIND, Filters.self()),
                rule("no_set", RestrictionKind.OPPONENT_CANNOT_SET, CardFilter.ANY),
                simorgh("from_hand", ZoneType.HAND, darkAndWindCost("ygocraft.select.banish_graveyard",
                        ctx -> ctx.banishableGraveyardMonsters((x, c) -> c != x.source()
                                && (x.hasAttribute(c, Attribute.DARK) || x.hasAttribute(c, Attribute.WIND))))),
                simorgh("grave_summon", ZoneType.GRAVEYARD, darkAndWindCost("ygocraft.select.banish_cost",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster()
                                && (ctx.hasAttribute(c, Attribute.DARK) || ctx.hasAttribute(c, Attribute.WIND))).toList()))));

        // Majestic Dragon — Matériel Synchro des seuls monstres « Majestic » (MaterialRules lit le texte).
        r.register(SimpleScript.of(21159309L, on("majestic_only", CONTINUOUS).build()));

        // Majestic Star Dragon — annule et ravage ; copie l'effet d'un monstre ; redevient Stardust Dragon à la End Phase.
        r.register(SimpleScript.of(7841112L,
                on("negate", QUICK).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().controller() != ctx.controller())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            if (ctx.negateActivationOnly(ctx.respondingTo())) ctx.destroyAll(fieldCards(ctx, ctx.opponent()));
                        }).build(),
                on("mimic", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                            int incarnation = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, c) -> c == t && c.incarnation() == incarnation);
                            if (monsterUp(ctx.source())) ctx.borrowActivatedEffects(ctx.source(), t.data.id());
                        }).build(),
                on("return", TRIGGER).specialSummons()
                        .when((ctx, e) -> phase(ctx, e, Phase.END) && monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && Filters.hasName(c, "Stardust Dragon") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!monsterUp(ctx.source())) return;
                            var position = ctx.isStillValidTarget(t) ? ctx.choosePosition(t) : null;
                            ctx.returnToHand(ctx.source());
                            if (ctx.source().zone() != ZoneType.EXTRA_DECK || position == null) return;
                            ctx.then();
                            ctx.specialSummon(t, ctx.controller(), position);
                        }).build()));

        // Shire, Lightsworn Spirit — +300 ATK par « Lightsworn » de nom différent au Cimetière ; 2 cartes à vos End Phases.
        r.register(SimpleScript.of(2420921L,
                on("atk", CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * (int) ctx.state().player(ctx.controller()).graveyard().stream()
                        .filter(c -> c.data.isMonster() && c.data.name().contains("Lightsworn")).map(c -> c.data.name()).distinct().count(),
                        ctx -> 0).build(),
                on("mill", TRIGGER)
                        .when((ctx, e) -> phase(ctx, e, Phase.END) && monsterUp(ctx.source()) && ctx.state().turnPlayer() == ctx.controller())
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.controller(), 2)).build()));
    }

    private static List<CardInstance> faceUpTraps(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).spellTraps().stream().filter(c -> c.isFaceUp() && c.data.isTrap()).toList();
    }

    // ------------------------------------------------------------------ Magies et Pièges

    private static void spells(CardScriptRegistry r) {
        // Spiritual Forest — le premier Bête / Bête-Guerrier / Plante détruit au combat chaque tour survit.
        r.register(SimpleScript.of(69112325L, on("activate", CARD_ACTIVATION).build(),
                rule("canopy", RestrictionKind.ONE_BATTLE_SHIELD_PER_TURN, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                        && (ctx.race(c) == MonsterRace.BEAST || ctx.race(c) == MonsterRace.BEAST_WARRIOR || ctx.race(c) == MonsterRace.PLANT))));

        // Wrath of Neos — 1 « Elemental HERO Neos » retourne dans le Deck, détruisez toutes les cartes du Terrain.
        r.register(SimpleScript.of(52098461L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .destroysSpellTraps(ctx -> true)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && Filters.hasName(c, "Elemental HERO Neos")))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    CardInstance moved = ctx.shuffleIntoDeckOf(t, t.owner);
                    if (moved == null || moved.zone().isOnField()) return;
                    ctx.then();
                    List<CardInstance> all = new ArrayList<>(fieldCards(ctx, ctx.controller()));
                    all.addAll(fieldCards(ctx, ctx.opponent()));
                    all.remove(ctx.source());
                    ctx.destroyAll(all);
                }).build()));

        // Stygian Dirge — les monstres adverses perdent 1 Niveau.
        r.register(SimpleScript.of(81489939L, on("activate", CARD_ACTIVATION).build(),
                rule("dirge", RestrictionKind.LEVEL_MINUS_ONE,
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() != ctx.controller())));
    }
}
