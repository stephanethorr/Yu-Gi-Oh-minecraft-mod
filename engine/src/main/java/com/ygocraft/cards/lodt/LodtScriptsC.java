package com.ygocraft.cards.lodt;

import com.ygocraft.cards.crv.CrvScriptsE;
import com.ygocraft.cards.tlm.TlmScriptsB;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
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
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.lodt.LodtScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** LODT, lot C : Fusions, Destiny HERO, Elemental HERO, Neos, Jinzo, Helios, Ultimate Crystal. */
final class LodtScriptsC {
    private LodtScriptsC() {}

    private static final String JINZO = "Jinzo", BATTLED = "battled", DCOUNTER = CrvScriptsE.COUNTER;

    private static boolean dhero(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Destiny HERO"); }
    private static boolean gladiator(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Gladiator Beast"); }

    private static List<CardInstance> handDeck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream()).filter(f).toList();
    }

    private static boolean summonedMe(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    private static boolean sentToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD;
    }

    static void register(CardScriptRegistry r) {
        // Cross Porter : envoyez 1 de vos monstres, Invoquez 1 « Neo-Spacian » de la main ; envoyé au Cimetière : cherchez-en 1.
        CardFilter neoSpacian = (ctx, c) -> c.data.isMonster() && Filters.isArchetype(c, "Neo-Spacian");
        add(r, SimpleScript.of(73146473L, EffectDefinition.builder("porter", IGNITION).specialSummons()
                        .condition(ctx -> up(ctx.source()) && me(ctx).hand().stream().anyMatch(c -> neoSpacian.test(ctx, c) && ctx.canBeSpecialSummoned(c)))
                        .cost(Cost.choose("ygocraft.select.send_cost", ctx -> List.copyOf(me(ctx).monsters()), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).hand().stream().filter(c -> neoSpacian.test(ctx, c) && ctx.canBeSpecialSummoned(c)).toList();
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build(),
                EffectDefinition.builder("search", TRIGGER).optional().when(LodtScriptsC::sentToGrave)
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> neoSpacian.test(ctx, c)))
                        .resolve(ctx -> search(ctx, me(ctx).deck().stream().filter(c -> neoSpacian.test(ctx, c)).toList())).build()));
        // Destiny HERO - Dread Servant : 1 Compteur Horloge sur chaque Clock Tower Prison ; détruit au combat : 1 de vos M/P.
        add(r, SimpleScript.of(36625827L, EffectDefinition.builder("clock", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL)
                        .resolve(ctx -> ctx.state().allCards().stream().filter(c -> up(c) && Filters.hasName(c, "Clock Tower Prison"))
                                .forEach(c -> ctx.setCardCounter(c, DCOUNTER, ctx.cardCounter(c, DCOUNTER) + 1))).build(),
                EffectDefinition.builder("servant_destroy", TRIGGER).optional().destroysTargets().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByYou())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())
                .destroysSpellTraps("servant_destroy", ctx -> true));
        // Destiny End Dragoon : détruit 1 monstre adverse et inflige son ATK ; revient du Cimetière en bannissant 1 « Destiny HERO ».
        add(r, SimpleScript.of(76263644L,
                EffectDefinition.builder("dragoon", IGNITION).oncePerTurn().destroysTargets().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1)
                        .cost(Cost.of(com.ygocraft.engine.effect.EffectParts.Condition.ALWAYS, EffectContext::noBattlePhaseThisTurn))
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            boolean faceUp = t.isFaceUp();
                            int atk = faceUp ? ctx.effectiveAtk(t) : 0;
                            if (ctx.destroy(t) && faceUp) ctx.inflictDamage(ctx.opponent(), atk);
                        }).build(),
                EffectDefinition.builder("return", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> me(ctx).graveyard().stream()
                                .filter(c -> dhero(c) && c != ctx.source()).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }).build())
                .threatensMonsters("dragoon", com.ygocraft.engine.effect.EffectParts.MonsterThreat.TARGETED_MONSTER));
        // Ultimate Ancient Gear Golem : perforant, verrouille les Magies/Pièges en attaquant ; détruit : ranime Ancient Gear Golem.
        CardFilter golem = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && Filters.hasName(c, "Ancient Gear Golem");
        add(r, SimpleScript.of(12652643L, rule("piercing", RestrictionKind.PIERCING, Filters.self()), TlmScriptsB.gearLock(),
                EffectDefinition.builder("golem", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, golem))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummonProperly(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));
        gyzarus(r);
        // Hero Mask : le monstre prend le nom d'un « Elemental HERO » envoyé du Deck jusqu'à la End Phase.
        CardFilter eheroDeck = (ctx, c) -> c.data.isMonster() && Filters.isArchetype(c, "Elemental HERO");
        add(r, SimpleScript.of(75141056L, act()
                .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> eheroDeck.test(ctx, c)))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> eheroDeck.test(ctx, c)).toList();
                    if (!ctx.isStillValidTarget(t) || !up(t) || found.isEmpty()) return;
                    CardInstance sent = ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
                    ctx.sendToGraveyard(sent);
                    ctx.shuffleDeck(ctx.controller());
                    if (sent.zone() == ZoneType.GRAVEYARD) ctx.renameThisTurn(t, sent.data.name());
                }).build()));
        // Hero Blast : ajoute 1 « Elemental HERO » Normal du Cimetière, puis détruit 1 monstre adverse d'ATK inférieure ou égale.
        add(r, SimpleScript.of(37412656L, act().destroysTargets()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.isNormalMonster() && Filters.isArchetype(c, "Elemental HERO")))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int atk = t.data.monster().atk();
                    List<CardInstance> weak = foe(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.effectiveAtk(c) <= atk).toList();
                    CardInstance victim = weak.isEmpty() ? null : ctx.select("ygocraft.select.destroy", weak, 1, 1).getFirst();
                    ctx.returnToHand(t);
                    ctx.then();
                    if (victim != null) ctx.destroy(victim);
                }).build())
                .threatensMonsters("activate", com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER));
        // Spell Gear : envoyez 3 « Ancient Gear », Invoquez des Golems de la main et du Deck, détruisez vos autres monstres.
        add(r, SimpleScript.of(313513L, act().specialSummons()
                .condition(ctx -> !golems(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.send_cost", ctx -> ctx.state().allCards().stream()
                        .filter(c -> c != ctx.source() && up(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, "Ancient Gear")).toList(), 3,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .resolve(ctx -> {
                    List<CardInstance> picks = new ArrayList<>();
                    for (ZoneType z : new ZoneType[]{ZoneType.HAND, ZoneType.DECK}) {
                        List<CardInstance> found = golems(ctx).stream().filter(c -> c.zone() == z).toList();
                        if (!found.isEmpty() && ctx.chooseOption(ctx.controller(), "ygocraft.select.spell_gear",
                                List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0) picks.add(found.getFirst());
                    }
                    BattlePosition pos = picks.isEmpty() ? null : ctx.choosePosition(picks.getFirst());
                    for (CardInstance c : picks) {
                        boolean deck = c.zone() == ZoneType.DECK;
                        ctx.specialSummonProperly(c, ctx.controller(), pos);
                        if (deck) ctx.shuffleDeck(ctx.controller());
                    }
                    ctx.then();
                    ctx.destroyAll(me(ctx).monsters().stream().filter(c -> !Filters.hasName(c, "Ancient Gear Golem")).toList());
                    ctx.banNormalSummons(ctx.controller(), ctx.state().turnNumber(), ctx.state().turnNumber() + 2, true, false);
                }).build())
                .threatensMonsters("activate", com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER));
        // Space Gift : 1 carte par nom de « Neo-Spacian » différent sur votre Terrain.
        add(r, SimpleScript.of(1539051L, act().drawsCards().condition(ctx -> spaceNames(ctx) > 0)
                .resolve(ctx -> ctx.draw(ctx.controller(), spaceNames(ctx))).build()));
        dFormation(r);
        // D - Fortune : attaque directe adverse, bannissez 1 « Destiny HERO » du Cimetière, la Battle Phase se termine.
        add(r, SimpleScript.of(9201964L, act()
                .condition(ctx -> com.ygocraft.cards.mrd.MrdScripts.opponentJustAttacked(ctx) && ctx.attackTarget() == null)
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> me(ctx).graveyard().stream().filter(LodtScriptsC::dhero).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(EffectContext::endBattlePhase).build()));
        jinzo(r);
        // Dark General Freed : jamais Invoqué Spécialement ; les Magies qui ciblent vos monstres TÉNÈBRES sont annulées et détruites.
        add(r, SimpleScript.of(70676581L, rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("spells", RestrictionKind.NEGATE_TARGETING_SPELLS, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && c.controller() == ctx.controller() && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.DARK)),
                EffectDefinition.builder("search", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.DRAW && ctx.state().turnPlayer() == ctx.controller()
                                && ctx.normalDrawPending())
                        .condition(ctx -> up(ctx.source()) && !darkFour(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!up(ctx.source()) || !ctx.normalDrawPending() || darkFour(ctx).isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.search_deck", darkFour(ctx), 1, 1).getFirst();
                            ctx.skipNormalDraw();
                            ctx.returnToHand(c);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));
        // Helios Trice Megistus : par Sacrifice de Helios Duo ; ATK/DEF 300 x bannis ; 2e attaque ; revient à la End Phase.
        add(r, SimpleScript.of(17286057L,
                EffectDefinition.builder("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1
                        && Filters.hasName(mats.getFirst(), "Helios Duo Megistus")).build(),
                EffectDefinition.builder("suns", CONTINUOUS).originalStats(ctx -> 300 * banished(ctx), ctx -> 300 * banished(ctx)).build(),
                EffectDefinition.builder("again", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid && !foe(ctx).monsters().isEmpty())
                        ctx.allowAttacks(ctx.source(), 2);
                }).build(),
                EffectDefinition.builder("rise", TRIGGER).specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.atEndPhase(end -> {
                            CardInstance self = end.source();
                            if (self.zone() != ZoneType.GRAVEYARD || end.state().player(end.controller()).freeMonsterZone() < 0) return;
                            if (end.specialSummon(self, end.controller(), BattlePosition.FACE_UP_ATTACK))
                                end.modifyStats(self, 500, 500);
                        })).build()));
        // Rainbow Gravity : 7 « Crystal Beast » de noms différents : Invoque 1 « Ultimate Crystal » du Deck ou du Cimetière.
        add(r, SimpleScript.of(63806265L, act().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !ultimate(ctx).isEmpty() && Stream.concat(ctx.state().allCards().stream()
                                .filter(c -> up(c) && c.controller() == ctx.controller()), me(ctx).graveyard().stream())
                        .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Crystal Beast")).map(c -> c.data.name()).distinct().count() >= 7)
                .resolve(ctx -> {
                    if (ultimate(ctx).isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", ultimate(ctx), 1, 1).getFirst();
                    boolean deck = c.zone() == ZoneType.DECK;
                    ctx.specialSummonProperly(c, ctx.controller(), ctx.choosePosition(c));
                    if (deck) ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    private static List<CardInstance> ultimate(EffectContext ctx) {
        // « Ultimate Crystal » : Rainbow Dragon / Rainbow Dark Dragon (pas encore dans le mod)
        return deckOrGrave(ctx, c -> c.data.isMonster() && (c.data.name().startsWith("Ultimate Crystal")
                || c.data.name().equals("Rainbow Dragon") || c.data.name().equals("Rainbow Dark Dragon")));
    }

    private static int banished(EffectContext ctx) {
        return ctx.state().player(0).banished().size() + ctx.state().player(1).banished().size();
    }

    private static List<CardInstance> darkFour(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.DARK)
                && c.data.monster().level() == 4).toList();
    }

    private static List<CardInstance> golems(EffectContext ctx) {
        return handDeck(ctx, c -> Filters.hasName(c, "Ancient Gear Golem"));
    }

    private static int spaceNames(EffectContext ctx) {
        return (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && Filters.isArchetype(c, "Neo-Spacian"))
                .map(Filters::nameOf).distinct().count();
    }

    private static void gyzarus(CardScriptRegistry r) {
        add(r, SimpleScript.of(48156348L,
                EffectDefinition.builder("contact", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 2
                        && mats.stream().anyMatch(c -> Filters.hasName(c, "Gladiator Beast Bestiari"))
                        && mats.stream().allMatch(LodtScriptsC::gladiator)).build(),
                EffectDefinition.builder("materials", CONTINUOUS).restriction(RestrictionKind.CONTACT_MATERIALS_TO_DECK, (ctx, c) -> false).build(),
                EffectDefinition.builder("destroy", TRIGGER).optional().destroysTargets()
                        .when((ctx, e) -> summonedMe(ctx, e))
                        .target(Targeting.upTo(2, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())).build(),
                EffectDefinition.builder("watch", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance self = ctx.source();
                    int turn = ctx.state().turnNumber();
                    if (!(e instanceof DuelEvent.AttackDeclared a) || a.attackerUid() != self.uid && a.targetUid() != self.uid
                            || ctx.cardCounter(self, BATTLED) == turn) return;
                    ctx.setCardCounter(self, BATTLED, turn);
                    ctx.atEndOfBattlePhase(end -> gyzarusReturn(end, self));
                }).build())
                .destroysSpellTraps("destroy", ctx -> true)
                .threatensMonsters("destroy", com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER));
    }

    private static void gyzarusReturn(EffectContext ctx, CardInstance self) {
        if (self.zone() != ZoneType.MONSTER_ZONE || !self.isFaceUp()) return;
        List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> gladiator(c) && !Filters.hasName(c, "Gladiator Beast Bestiari") && ctx.canBeSpecialSummoned(c)).toList();
        if (found.size() < 2 || ctx.chooseOption(ctx.controller(), "ygocraft.select.gladiator_return",
                List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) return;
        List<CardInstance> two = ctx.select("ygocraft.select.special_summon", found, 2, 2);
        BattlePosition pos = ctx.choosePosition(two.getFirst());
        ctx.shuffleIntoDeckOf(self, self.owner);
        for (CardInstance c : two) ctx.specialSummon(c, ctx.controller(), pos);
        ctx.shuffleDeck(ctx.controller());
    }

    private static void dFormation(CardScriptRegistry r) {
        add(r, SimpleScript.of(74329404L, act().build(),
                EffectDefinition.builder("count", CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    int n = 0;
                    for (DuelEvent e : events) {
                        if (!(e instanceof DuelEvent.CardDestroyed d)) continue;
                        CardInstance c = ctx.state().card(d.uid());
                        if (c != null && dhero(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.wasFaceUpWhenItLeftTheField(c)) n++;
                    }
                    if (n > 0) ctx.setCardCounter(ctx.source(), DCOUNTER, ctx.cardCounter(ctx.source(), DCOUNTER) + n);
                })).build(),
                EffectDefinition.builder("formation", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.controller()
                                && (s.type() != SummonType.FLIP) && ctx.state().turnPlayer() == ctx.controller() && (ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2)
                                && up(ctx.source()) && ctx.cardCounter(ctx.source(), DCOUNTER) >= 2 && !named(ctx, s.uid()).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> ctx.cardCounter(ctx.source(), DCOUNTER) >= 2, ctx -> {
                            for (DuelEvent e : ctx.recentEvents())
                                if (e instanceof DuelEvent.Summoned s && s.player() == ctx.controller()) { ctx.setCostValue(s.uid()); break; }
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> {
                            List<CardInstance> found = named(ctx, ctx.costValue());
                            if (found.isEmpty()) return;
                            List<CardInstance> got = ctx.select("ygocraft.select.search_deck", found, 1, Math.min(2, found.size()));
                            boolean deck = got.stream().anyMatch(c -> c.zone() == ZoneType.DECK);
                            got.forEach(ctx::returnToHand);
                            if (deck) ctx.shuffleDeck(ctx.controller());
                        }).build()));
    }

    /** Cartes du Deck / Cimetière du même nom que la carte {@code uid}. */
    private static List<CardInstance> named(EffectContext ctx, int uid) {
        CardInstance m = ctx.state().card(uid);
        return m == null ? List.of() : deckOrGrave(ctx, c -> c != m && c.data.name().equals(m.data.name())).stream().filter(ctx::addable).toList();
    }

    private static void jinzo(CardScriptRegistry r) {
        // Jinzo - Returner : attaque directe ; envoyé au Cimetière, ranime 1 Jinzo jusqu'à votre End Phase.
        CardFilter jinzo = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && Filters.hasName(c, JINZO);
        add(r, SimpleScript.of(9418534L, rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                EffectDefinition.builder("returner", TRIGGER).optional().specialSummons()
                        .when(LodtScriptsC::sentToGrave)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, jinzo.and((ctx, c) -> ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || me(ctx).freeMonsterZone() < 0) return;
                            if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)))
                                ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnPlayer() == ctx.controller()
                                        ? ctx.state().turnNumber() : ctx.state().turnNumber() + 1);
                        }).build()));
        // Jinzo - Lord : par envoi de votre Jinzo ; annule les Pièges ; détruit les Pièges face recto (300 par carte).
        CardFilter traps = (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && (c.data.isTrap() || c.isTrapMonster());
        add(r, SimpleScript.of(35803249L,
                EffectDefinition.builder("procedure", CONTINUOUS).sendingEachProcedure(
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller() && Filters.hasName(c, JINZO)).build(),
                rule("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                EffectDefinition.builder("jammer", CONTINUOUS).restriction(RestrictionKind.NEGATE_TRAPS, (ctx, c) -> false).build(),
                EffectDefinition.builder("lord", IGNITION).oncePerTurn().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()) && ctx.state().allCards().stream().anyMatch(c -> traps.test(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.state().allCards().stream().filter(c -> traps.test(ctx, c)).toList();
                            ctx.destroyAll(all);
                            int n = (int) all.stream().filter(c -> !c.zone().isOnField()).count();
                            if (n > 0) ctx.inflictDamage(ctx.opponent(), 300 * n);
                        }).build())
                .destroysSpellTraps("lord", ctx -> true));
    }
}
