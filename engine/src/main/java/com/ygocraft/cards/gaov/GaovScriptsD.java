package com.ygocraft.cards.gaov;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

/** Galactic Overlord et produits spéciaux, lot D. */
final class GaovScriptsD {
    private GaovScriptsD() {}

    static void register(CardScriptRegistry r) {
        evols(r);
        others(r);
        specials(r);
    }

    private static void evols(CardScriptRegistry r) {
        // Evoltile Lagosucho
        r.register(SimpleScript.of(3283679L,
                on("bury", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> normalSummoned(e, ctx.source().uid))
                        .condition(ctx -> !saurs(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = saurs(ctx);
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("hatch", EffectType.FLIP).optional().specialSummons()
                        .condition(ctx -> room(ctx) && !tiles(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = tiles(ctx).stream().filter(ctx::canBeSpecialSummoned).toList();
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Evolsaur Darwino
        r.register(SimpleScript.of(39672388L, on("evolve", EffectType.TRIGGER).optional()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || s.type() != SummonType.SPECIAL) return false;
                    return byEvoltile(ctx, ctx.source());
                })
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && ctx.level(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int n = 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.level",
                            List.of("ygocraft.option.level_one", "ygocraft.option.level_two"));
                    ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER) + n);
                }).build()));

        // Evo-Diversity
        r.register(SimpleScript.of(88760522L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> !evoMonsters(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = evoMonsters(ctx);
                    if (found.isEmpty()) return;
                    ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Evo-Price
        r.register(SimpleScript.of(14154221L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("price", EffectType.TRIGGER).optional().oncePerTurn().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SPECIAL
                                    || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.source().isFaceUp()) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            return m != null && byEvoltile(ctx, m);
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Evoltile Elginero
        r.register(SimpleScript.of(91903221L, on("molt", EffectType.TRIGGER).drawsCards().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                        && m.to() == ZoneType.GRAVEYARD && ctx.tributedThisTurn(ctx.source(), false))
                .resolve(ctx -> {
                    ctx.draw(ctx.controller(), 1);
                    ctx.andThen(next -> {
                        List<CardInstance> dinos = me(next).hand().stream()
                                .filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.DINOSAUR).toList();
                        List<CardInstance> found = tiles(next);
                        if (dinos.isEmpty() || found.isEmpty()) return;
                        List<CardInstance> back = next.select("ygocraft.select.return_deck", dinos, 0, 1);
                        if (back.isEmpty()) return;
                        CardInstance tile = next.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                        next.shuffleIntoDeckOf(back.getFirst(), next.controller());
                        next.then();
                        next.returnToHand(tile);
                        next.shuffleDeck(next.controller());
                    });
                }).build()));
    }

    private static void others(CardScriptRegistry r) {
        // Mini-Guts
        r.register(SimpleScript.of(99004752L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .inflictsDamage(DamageThreat.OPPONENT)
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> me(ctx).monsters().stream().filter(ctx::canBeTributed).toList(), 1,
                        (ctx, l) -> ctx.tribute(l.getFirst())))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    ctx.setFinalAtkThisTurn(t, 0);
                    int turn = ctx.state().turnNumber();
                    int uid = t.uid;
                    ctx.whenDestroyedByBattle(t, next -> {
                        CardInstance dead = next.state().card(uid);
                        if (dead != null && next.state().turnNumber() == turn && dead.zone() == ZoneType.GRAVEYARD && dead.owner == next.opponent())
                            next.inflictDamage(next.opponent(), Math.max(0, dead.data.monster().atk()));
                    });
                }).build()));

        // Buten
        r.register(SimpleScript.of(83991690L, on("grave_tune", EffectType.IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard())
                .cost(Cost.banishing(Cost.of(c -> c.source().zone() == ZoneType.GRAVEYARD && c.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.levelAtMost(c, 4)
                        && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.race(c) == MonsterRace.FAIRY))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.setCardCounter(t, EffectContext.TUNER_COUNTER, 1);
                }).build()));

        // Xyz Wrath
        r.register(SimpleScript.of(99064191L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("wrath", EffectType.QUICK).oncePerTurn().threatensMonsters(MonsterThreat.NEGATED_MONSTER).makesDiscard()
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && link != null
                                    && link.effect().type() != EffectType.CARD_ACTIVATION && link.source().data.isMonster()
                                    && ctx.level(link.source()) >= 5
                                    && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && c.data.isExtraDeck() && c.data.monster().isXyz());
                        })
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null || !ctx.negateEffect(link)) return;
                            CardInstance m = link.source();
                            if (m.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(m);
                        }).build()));

        // Bright Star Dragon
        r.register(SimpleScript.of(16719802L, on("shine", EffectType.TRIGGER).optional()
                .when((ctx, e) -> normalSummoned(e, ctx.source().uid))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c != ctx.source() && ctx.level(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.changeLevelThisTurn(t, 2);
                }).build()));

        // Draconnection
        r.register(SimpleScript.of(90887783L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !revealable(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> shown = revealable(ctx);
                    if (shown.isEmpty()) return;
                    CardInstance mine = ctx.select("ygocraft.select.reveal", shown, 1, 1).getFirst();
                    CardInstance found = ctx.select("ygocraft.select.add_to_hand", sameLevel(ctx, mine), 1, 1).getFirst();
                    ctx.reveal(mine);
                    ctx.returnToHand(found);
                    ctx.then();
                    ctx.shuffleIntoDeckOf(mine, mine.owner);
                }).build()));

        // Ancient Dragon
        r.register(SimpleScript.of(38520918L, on("age", EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.victimUid() == -1
                        && b.player() == ctx.opponent())
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (!up(self)) return;
                    ctx.setCardCounter(self, EffectContext.LEVEL_COUNTER, ctx.cardCounter(self, EffectContext.LEVEL_COUNTER) + 1);
                    ctx.modifyStats(self, 500, 0);
                }).build()));
    }

    private static void specials(CardScriptRegistry r) {
        // Rosaria, the Stately Fallen Angel
        r.register(SimpleScript.of(81146288L,
                on("procedure", EffectType.CONTINUOUS).banishingEachProcedure(
                        (ctx, c) -> c.zone() == ZoneType.HAND && bigPlant(ctx, c),
                        (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && bigPlant(ctx, c)).build(),
                on("hand_materials", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.PROCEDURE_BANISHES_HAND_FIELD_GRAVEYARD, (ctx, c) -> false).build(),
                on("eclipse", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !otherFaceUps(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<int[]> hit = otherFaceUps(ctx).stream().map(c -> new int[]{c.uid, c.incarnation()}).toList();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                                    (x, c) -> hit.stream().anyMatch(h -> h[0] == c.uid && h[1] == c.incarnation()));
                        }).build()));

        // Sephylon, the Ultimate Timelord
        r.register(SimpleScript.of(8967776L,
                on("procedure", EffectType.CONTINUOUS).summonProcedure(new EffectParts.NoMaterials(
                        ctx -> me(ctx).graveyard().stream().filter(c -> c.data.isMonster()).count() >= 10)).build(),
                on("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                on("host", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx) && !fairies(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = fairies(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (!ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                            CardInstance now = ctx.state().card(c.uid);
                            ctx.negateEffects(now);
                            ctx.setFinalAtk(now, 4000);
                        }).build()));

        // Blaze Fenix, the Burning Bombardment Bird
        r.register(SimpleScript.of(6602300L, on("bombard", EffectType.IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> up(ctx.source()) && ctx.source().attacksThisTurn() == 0)
                .cost(Cost.of(c -> true, ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber())))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(),
                        300 * (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY).count()))
                .build()));

        // Machina Cannon
        r.register(SimpleScript.of(39284521L,
                on("procedure", EffectType.CONTINUOUS).procedure(new SummonProcedure((ctx, mats) -> mats.isEmpty(), false, 1,
                        (ctx, c) -> c.zone() == ZoneType.HAND && c.data.isMonster() && c.data.monster().race() == MonsterRace.MACHINE,
                        false, false, List.of(), true, true, false)).build(),
                on("charge", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> 800 * ctx.banishedForSummon(ctx.source()), ctx -> 0)
                        .build()));

        // Scarred Warrior
        r.register(SimpleScript.of(45298492L,
                on("vanguard", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED,
                        (ctx, c) -> c != ctx.source() && up(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.WARRIOR)
                        .build(),
                on("scar", EffectType.CONTINUOUS).restriction(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self())
                        .build()));

        // Kagemucha Knight
        r.register(SimpleScript.of(19353570L, on("shadow", EffectType.TRIGGER).optional().canMissTiming().fromHand().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.controller() || ctx.source().zone() != ZoneType.HAND
                            || s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && up(m) && ctx.level(m) == 3;
                })
                .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }).build()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static com.ygocraft.engine.state.PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean normalSummoned(DuelEvent e, int uid) {
        return e instanceof DuelEvent.Summoned s && s.uid() == uid && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean byEvoltile(EffectContext ctx, CardInstance c) {
        CardInstance by = ctx.specialSummonedByEffectOf(c);
        return by != null && by.data.isMonster() && Filters.isArchetype(by, "Evoltile");
    }

    private static List<CardInstance> deckOf(EffectContext ctx, String... archetypes) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster()
                && Stream.of(archetypes).anyMatch(a -> Filters.isArchetype(c, a))).toList();
    }

    private static List<CardInstance> saurs(EffectContext ctx) { return deckOf(ctx, "Evolsaur"); }

    private static List<CardInstance> tiles(EffectContext ctx) { return deckOf(ctx, "Evoltile"); }

    private static List<CardInstance> evoMonsters(EffectContext ctx) { return deckOf(ctx, "Evoltile", "Evolsaur"); }

    private static boolean dragon(CardInstance c) { return c.data.isMonster() && c.data.monster().race() == MonsterRace.DRAGON; }

    private static List<CardInstance> sameLevel(EffectContext ctx, CardInstance shown) {
        return me(ctx).deck().stream().filter(c -> dragon(c) && c.data.monster().hasLevel() && ctx.level(c) == ctx.level(shown)).toList();
    }

    private static List<CardInstance> revealable(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> dragon(c) && !sameLevel(ctx, c).isEmpty()).toList();
    }

    private static boolean bigPlant(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.monster().race() == MonsterRace.PLANT && ctx.level(c) >= 7;
    }

    private static List<CardInstance> otherFaceUps(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c != ctx.source() && c.zone().isOnField() && c.zone() != ZoneType.OVERLAY
                && c.isFaceUp()).toList();
    }

    private static List<CardInstance> fairies(EffectContext ctx) {
        return Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                .filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.FAIRY && ctx.level(c) >= 8
                        && ctx.canBeSpecialSummoned(c)).toList();
    }
}
