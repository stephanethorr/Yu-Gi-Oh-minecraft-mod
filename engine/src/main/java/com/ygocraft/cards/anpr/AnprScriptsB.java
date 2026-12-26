package com.ygocraft.cards.anpr;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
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
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.rgbt.RgbtScriptsD.upkeep;
import static com.ygocraft.cards.rgbt.RgbtScriptsD.upkeepRace;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Ancient Prophecy, lot B : Koa'ki Meiru et cartes diverses. */
final class AnprScriptsB {
    private static final String KOAKI = "Koa'ki Meiru";
    private static final String CORE = "Iron Core of Koa'ki Meiru";

    private AnprScriptsB() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean koaki(CardInstance c) { return Filters.isArchetype(c, KOAKI); }

    private static List<CardInstance> cores(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> Filters.hasName(c, CORE)).toList();
    }

    /** Monstre adverse que cette carte vient de détruire au combat. */
    private static boolean killedOpponent(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() != ctx.source().uid
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent());
    }

    /** « If this card is sent to the GY for the Synchro Summon of a … Synchro Monster ». */
    private static boolean synchroMaterialOf(EffectContext ctx, DuelEvent e, java.util.function.Predicate<CardInstance> synchro) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
        CardInstance m = ctx.state().card(s.uid());
        return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source()) && synchro.test(m);
    }

    static void register(CardScriptRegistry r) {
        // Koa'ki Meiru Boulder
        add(r, 6320631L, on("search", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> !boulderTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = boulderTargets(ctx);
                    if (found.isEmpty()) return;
                    ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Koa'ki Meiru Crusader
        add(r, 32314730L, upkeepRace(MonsterRace.BEAST_WARRIOR),
                on("salvage", TRIGGER).optional().allowedInDamageStep()
                        .when(AnprScriptsB::killedOpponent)
                        .condition(ctx -> me(ctx).graveyard().stream().anyMatch(AnprScriptsB::koaki))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).graveyard().stream().filter(AnprScriptsB::koaki).toList();
                            if (!found.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                        }));

        // Koa'ki Meiru Speeder
        add(r, 68809475L, upkeepRace(MonsterRace.MACHINE),
                on("bonus", TRIGGER).optional().drawsCards()
                        .when((ctx, e) -> drawnCore(ctx, e) != null)
                        .cost(Cost.of(ctx -> ctx.triggerEvents().stream().anyMatch(e -> drawnCore(ctx, e) != null), ctx ->
                                ctx.triggerEvents().stream().map(e -> drawnCore(ctx, e)).filter(java.util.Objects::nonNull)
                                        .findFirst().ifPresent(ctx::reveal)))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Koa'ki Meiru Tornado
        add(r, 95204084L, on("sweep", IGNITION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> monsterUp(ctx.source()) && !specials(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.return_to_deck", AnprScriptsB::cores, 1, (ctx, l) -> ctx.sendToDeckTop(l.getFirst())))
                .resolve(ctx -> ctx.destroyAll(specials(ctx))));

        // Koa'ki Meiru Hydro Barrier : jusqu'à la Standby Phase de votre prochain tour (tour + 2, Draw Phase comprise).
        add(r, 31692182L, on("barrier", IGNITION)
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.return_to_deck", AnprScriptsB::cores, 1, (ctx, l) -> ctx.sendToDeckTop(l.getFirst())))
                .resolve(ctx -> {
                    int end = ctx.state().turnNumber() + 2;
                    ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> monsterUp(c)
                            && c2.isEffectMonster(c) && !koaki(c)
                            && (c2.state().turnNumber() < end || c2.state().phase() == Phase.DRAW), end);
                }));

        // Core Blaster
        CardFilter koakiUp = Filters.faceUpMonster().and((ctx, c) -> koaki(c));
        r.register(new SimpleScript(59385322L, List.of(MrdScripts.equipActivation(koakiUp, 0, 0), LobScripts.equipOnlyTo(koakiUp),
                on("blast", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION
                                && blastTarget(ctx) != null)
                        .resolve(ctx -> { if (blastTarget(ctx) != null) ctx.destroy(blastTarget(ctx)); }).build(),
                on("back", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && ctx.equipControllerWhenItLeftTheField(ctx.source()) >= 0
                                && !ctx.leftTheFieldEquipped(ctx.source()))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build())));

        // Core Reinforcement
        add(r, 8057630L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && koaki(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(ctx.source())
                                    || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                            ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                            ctx.setCardCounter(ctx.source(), "atk", ctx.effectiveAtk(t));
                        }),
                // ATK retenue au début de chaque phase et avant la destruction : au Cimetière, les bonus sont déjà perdus.
                on("watch", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = linked(ctx, ctx.cardCounter(ctx.source(), "linked"));
                    if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.setCardCounter(ctx.source(), "atk", ctx.effectiveAtk(m));
                }),
                on("left", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField())
                        .resolve(ctx -> {
                            CardInstance m = linked(ctx, ctx.previousCardCounter(ctx.source(), "linked"));
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(m);
                        }),
                on("fallen", TRIGGER).allowedInDamageStep().inflictsDamage((ctx, p) -> p == ctx.controller())
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardDestroyed d
                                && ctx.cardCounter(ctx.source(), "linked") == d.uid() + 1)
                        .resolve(ctx -> {
                            if (ctx.state().phase() == Phase.END && ctx.state().turnPlayer() == ctx.controller())
                                ctx.inflictDamage(ctx.controller(), ctx.cardCounter(ctx.source(), "atk"));
                            if (up(ctx.source())) ctx.destroy(ctx.source());
                        }));

        // Koa'ki Meiru Ghoulungulate
        add(r, 5817857L, upkeepRace(MonsterRace.ZOMBIE),
                on("instead", CONTINUOUS).restriction(RestrictionKind.GRAVE_BANISH_SUBSTITUTE,
                        (ctx, c) -> c.data.isMonster() && koaki(c) && c.controller() == ctx.controller()));

        // Koa'ki Meiru Gravirose
        add(r, 41201555L, upkeepRace(MonsterRace.PLANT),
                on("mill", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && monsterUp(ctx.source()))
                        .condition(ctx -> !lowMonsters(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = lowMonsters(ctx);
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Shiny Black "C"
        add(r, 94081496L, on("grave_c", TRIGGER).optional().canMissTiming().allowedInDamageStep()
                .destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && loneSynchro(ctx) != null)
                .condition(ctx -> ctx.canBanishFromGraveyard())
                .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> c == loneSynchro(ctx)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                }));

        // Magicat
        add(r, 25531465L, on("recycle", TRIGGER).optional()
                .when((ctx, e) -> synchroMaterialOf(ctx, e, m -> ctx.race(m) == MonsterRace.SPELLCASTER))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && ctx.isSpellCard(c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }));

        // Sunny Pixie
        add(r, 73837870L, on("sunny", TRIGGER).recoversLp((ctx, p) -> p == ctx.controller())
                .when((ctx, e) -> synchroMaterialOf(ctx, e, m -> ctx.hasAttribute(m, Attribute.LIGHT)))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 1000)));

        // Advance Draw
        add(r, 51630558L, on("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> me(ctx).deck().size() >= 2)
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(m -> m.isFaceUp() && ctx.level(m) >= 8).toList(), 1, (ctx, l) -> ctx.tribute(l.getFirst())))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));
    }

    private static List<CardInstance> boulderTargets(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, CORE)
                || c.data.isMonster() && koaki(c) && ctx.levelAtMost(c, 4)).toList();
    }

    private static CardInstance drawnCore(EffectContext ctx, DuelEvent e) {
        if (!monsterUp(ctx.source()) || ctx.state().phase() != Phase.DRAW || !(e instanceof DuelEvent.CardDrawn d)
                || d.player() != ctx.controller()) return null;
        CardInstance c = ctx.state().card(d.uid());
        return c != null && c.zone() == ZoneType.HAND && Filters.hasName(c, CORE) ? c : null;
    }

    private static List<CardInstance> specials(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(ctx::wasSpecialSummoned).toList();
    }

    private static CardInstance blastTarget(EffectContext ctx) {
        CardInstance m = ctx.equippedMonster(ctx.source()), a = ctx.attacker(), t = ctx.attackTarget();
        if (m == null || a == null || t == null || a != m && t != m) return null;
        CardInstance foe = a == m ? t : a;
        return foe.zone() == ZoneType.MONSTER_ZONE && foe.isFaceUp()
                && (ctx.hasAttribute(foe, Attribute.LIGHT) || ctx.hasAttribute(foe, Attribute.DARK)) ? foe : null;
    }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static CardInstance linked(EffectContext ctx, int counter) { return counter > 0 ? ctx.state().card(counter - 1) : null; }

    private static List<CardInstance> lowMonsters(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().hasLevel() && ctx.levelAtMost(c, 3)).toList();
    }

    /** « Exactly 1 Synchro Monster is Special Summoned to your opponent's side of the field », sinon null. */
    private static CardInstance loneSynchro(EffectContext ctx) {
        List<CardInstance> found = new ArrayList<>();
        for (DuelEvent e : ctx.triggerEvents()) {
            if (!(e instanceof DuelEvent.Summoned s) || !s.type().isSpecial()) continue;
            CardInstance c = ctx.state().card(s.uid());
            if (c != null && monsterUp(c) && c.controller() == ctx.opponent() && c.data.monster().frame() == MonsterFrame.SYNCHRO)
                found.add(c);
        }
        return found.size() == 1 ? found.getFirst() : null;
    }
}
