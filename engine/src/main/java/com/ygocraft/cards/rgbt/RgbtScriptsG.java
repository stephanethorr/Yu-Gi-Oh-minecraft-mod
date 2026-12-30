package com.ygocraft.cards.rgbt;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.engine.effect.EffectContext.EFFECT_PROOF_COUNTER;
import static com.ygocraft.engine.effect.EffectContext.LEVEL_COUNTER;
import static com.ygocraft.engine.effect.EffectContext.TUNER_COUNTER;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Raging Battle, lot G : monstres génériques et leurs Magies / Pièges (dont Level Retuner, DPCT09). */
final class RgbtScriptsG {
    private RgbtScriptsG() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean inHand(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.HAND && c.controller() == ctx.controller(); }

    private static List<CardInstance> dragons(EffectContext ctx, List<CardInstance> from) {
        return summonable(ctx, from, c -> ctx.race(c) == MonsterRace.DRAGON && c.data.monster().levelAtMost(3));
    }

    private static long zones(EffectContext ctx) { return ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count(); }

    private static List<CardInstance> centaurs(EffectContext ctx) {
        return summonable(ctx, me(ctx).deck(), c -> c.data.isNormalMonster() && c.data.monster().level() == 4
                && ctx.race(c) == MonsterRace.BEAST_WARRIOR);
    }

    private static List<CardInstance> moja(EffectContext ctx) {
        return summonable(ctx, me(ctx).deck(), c -> Filters.hasName(c, "Moja"));
    }

    private static List<CardInstance> koaki(EffectContext ctx) {
        List<CardInstance> from = new java.util.ArrayList<>(me(ctx).hand());
        from.addAll(me(ctx).graveyard());
        return summonable(ctx, from, c -> Filters.isArchetype(c, "Koa'ki Meiru") && c.data.monster().levelAtMost(4));
    }

    private static List<CardInstance> core(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> Filters.hasName(c, "Iron Core of Koa'ki Meiru")).toList();
    }

    /** Tuners de votre Cimetière de Niveau au plus la moitié de {@code level}. */
    private static List<CardInstance> smallTuners(EffectContext ctx, int level) {
        return me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && c.data.monster().isTuner()
                && c.data.monster().level() * 2 <= level).toList();
    }

    /** « Cette carte est envoyée à votre Cimetière » depuis le Terrain, face recto, par un effet (de {@code byOpponent} seulement). */
    private static boolean sentByEffect(EffectContext ctx, DuelEvent e, boolean byOpponent) {
        CardInstance self = ctx.source();
        int by;
        if (e instanceof DuelEvent.SentByEffect s && s.uid() == self.uid && s.from().isOnField()) by = s.byPlayer();
        else if (e instanceof DuelEvent.CardMoved m && m.uid() == self.uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD)
            by = ctx.sentFromFieldByEffect(self);
        else return false;
        return by >= 0 && (!byOpponent || by == ctx.opponent() && self.owner == ctx.controller())
                && ctx.controllerWhenItLeftTheField(self) == ctx.controller() && ctx.wasFaceUpWhenItLeftTheField(self);
    }

    /** « You can Tribute 1 face-up "Moja" you control to Special Summon this card from your hand or Graveyard. » */
    private static EffectDefinition kingSummon(String key, ZoneType from) {
        EffectDefinition.Builder b = on(key, IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == from && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(m -> m.isFaceUp() && Filters.hasName(m, "Moja")).toList(), 1, (ctx, one) -> one.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == from && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                });
        return (from == ZoneType.HAND ? b.fromHand() : b).build();
    }

    static void register(CardScriptRegistry r) {
        // Level Retuner : réduisez de 1 ou 2 le Niveau d'un de vos monstres face recto.
        r.register(SimpleScript.of(86223870L, on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && ctx.level(c) > 1))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t) || ctx.levelAtMost(t, 1)) return;
                    int down = ctx.level(t) == 2 ? 1 : 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.level_down",
                            List.of("ygocraft.option.level_one", "ygocraft.option.level_two"));
                    ctx.setCardCounter(t, LEVEL_COUNTER, ctx.cardCounter(t, LEVEL_COUNTER) - down);
                }).build()));

        // Brain Golem : annule les monstres LUMIÈRE face recto ; en détruit un au combat : une attaque de plus.
        r.register(SimpleScript.of(17313545L,
                rule("dim", RestrictionKind.NEGATES_EFFECTS, (ctx, c) -> monsterUp(c) && ctx.hasAttribute(c, Attribute.LIGHT)),
                on("again", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == ctx.source().uid) return;
                    CardInstance victim = ctx.state().card(d.uid());
                    if (victim == null || !victim.data.isMonster() || !ctx.foughtInLastBattle(ctx.source()) || !ctx.foughtInLastBattle(victim)
                            || victim.data.monster().attribute() != Attribute.LIGHT || ctx.usedThisTurn("again")) return;
                    ctx.markUsedThisTurn("again");
                    ctx.allowAttackAgain(ctx.source());
                }).build()));

        // Minoan Centaur : jamais Invoqué Spécialement ; Sacrifiez-le : 2 Bêtes-Guerriers Normaux de Niveau 4 du Deck.
        r.register(SimpleScript.of(43708640L,
                rule("no_ss", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("split", IGNITION).specialSummons().cost(Cost.tributeSelf())
                        .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && centaurs(ctx).size() >= 2)
                        .resolve(ctx -> {
                            List<CardInstance> options = centaurs(ctx);
                            if (options.size() < 2 || zones(ctx) < 2) return;
                            List<CardInstance> two = ctx.select("ygocraft.select.special_summon", options, 2, 2);
                            List<BattlePosition> pos = two.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < 2; i++) ctx.specialSummon(two.get(i), ctx.controller(), pos.get(i));
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Gigastone Omega : bannir 2 TERRE ; envoyé par un effet, détruit les Magies/Pièges adverses.
        r.register(SimpleScript.of(79080761L,
                on("procedure", CONTINUOUS).banishingProcedure(2, (ctx, c) -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.EARTH)).build(),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("quake", TRIGGER).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> sentByEffect(ctx, e, false))
                        .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream().filter(c -> c.controller() == ctx.opponent()
                                && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)).toList())).build()));

        // Lava Dragon : Sacrifiez-le en Défense : 1 Dragon de Niveau 3 ou moins de la main et 1 du Cimetière.
        r.register(SimpleScript.of(41741922L, on("erupt", IGNITION).specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && ctx.source().position().isDefense() && me(ctx).freeMonsterZone() >= 0
                        && !dragons(ctx, me(ctx).hand()).isEmpty() && !dragons(ctx, me(ctx).graveyard()).isEmpty())
                .cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    List<CardInstance> hand = dragons(ctx, me(ctx).hand()), grave = dragons(ctx, me(ctx).graveyard());
                    if (hand.isEmpty() || grave.isEmpty() || zones(ctx) < 2) return;
                    CardInstance a = ctx.select("ygocraft.select.special_summon", hand, 1, 1).getFirst();
                    CardInstance b = ctx.select("ygocraft.select.special_summon", grave, 1, 1).getFirst();
                    BattlePosition pa = ctx.choosePosition(a), pb = ctx.choosePosition(b);
                    ctx.specialSummon(a, ctx.controller(), pa);
                    ctx.specialSummon(b, ctx.controller(), pb);
                }).build()));

        // Vanguard of the Dragon : envoyez un Dragon de la main : +300 ; envoyé par l'adversaire : ranime un Dragon Normal.
        r.register(SimpleScript.of(77135531L,
                on("feed", IGNITION).condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).hand().stream()
                                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.modifyStats(ctx.source(), 300, 0); }).build(),
                on("heir", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> sentByEffect(ctx, e, true))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isNormalMonster()
                                && ctx.race(c) == MonsterRace.DRAGON && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));

        // G.B. Hunter : rien ne retourne du Terrain au Deck.
        r.register(SimpleScript.of(4130270L, rule("seal", RestrictionKind.CANNOT_RETURN_TO_DECK, (ctx, c) -> false)));

        // Immortal Ruler : jamais Invoqué Spécialement ; Sacrifiez-le : « Zombie World » du Cimetière en main.
        r.register(SimpleScript.of(32485518L,
                rule("no_ss", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("reclaim", IGNITION).cost(Cost.tributeSelf()).condition(ctx -> monsterUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && Filters.hasName(c, "Zombie World")))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Hardened Armed Dragon : envoyez un Niveau 8+ de la main pour l'Invoquer ; Sacrifié pour un Niveau 7+, il le protège.
        r.register(SimpleScript.of(68473226L,
                on("procedure", CONTINUOUS).alsoSendingProcedure((ctx, c) -> inHand(ctx, c) && c.data.isMonster() && ctx.level(c) >= 8).build(),
                on("armor", CONTINUOUS).onEvent(EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.TRIBUTE || ctx.source().zone() != ZoneType.GRAVEYARD) return;
                        CardInstance m = ctx.state().card(s.uid());
                        if (m != null && ctx.level(m) >= 7 && ctx.tributedForSummonOf(ctx.source(), m))
                            ctx.setCardCounter(m, EFFECT_PROOF_COUNTER, 1);
                })).build()));

        // Beast Striker : une fois par tour, défaussez 1 carte : « Moja » du Deck.
        r.register(SimpleScript.of(21362970L, on("call", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && !moja(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, one) -> one.forEach(ctx::discard)))
                .resolve(ctx -> summonOne(ctx, moja(ctx))).build()));

        // King of the Beasts : Sacrifiez 1 « Moja » (main ou Cimetière) ; un seul face recto sur tout le Terrain.
        r.register(SimpleScript.of(67757079L, rule("one", RestrictionKind.UNIQUE_ON_FIELD, (ctx, c) -> false),
                kingSummon("moja", ZoneType.HAND), kingSummon("grave_moja", ZoneType.GRAVEYARD)));

        // Mind Trust : Sacrifiez un Niveau 2+ : un Syntoniseur de Niveau au plus la moitié revient du Cimetière.
        r.register(SimpleScript.of(38680149L, on("activate", CARD_ACTIVATION)
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(m -> ctx.level(m) >= 2 && !smallTuners(ctx, ctx.level(m)).isEmpty()).toList(), 1, (ctx, one) -> {
                    ctx.setCostValue(ctx.level(one.getFirst()));
                    ctx.tribute(one.getFirst());
                }))
                .resolve(ctx -> {
                    List<CardInstance> options = smallTuners(ctx, ctx.costValue());
                    if (!options.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", options, 1, 1).getFirst());
                }).build()));

        // Urgent Synthesis : « Iron Core » au Deck ; un « Koa'ki Meiru » de Niveau 4 ou moins de la main ou du Cimetière.
        r.register(SimpleScript.of(99002135L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !core(ctx).isEmpty() && me(ctx).freeMonsterZone() >= 0 && !koaki(ctx).isEmpty())
                .resolve(ctx -> {
                    if (core(ctx).isEmpty() || koaki(ctx).isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", koaki(ctx), 1, 1).getFirst();
                    BattlePosition pos = ctx.choosePosition(m);
                    ctx.shuffleIntoDeckOf(core(ctx).getFirst(), ctx.controller());
                    ctx.specialSummon(m, ctx.controller(), pos);
                }).build()));

        // Natural Tune : un Monstre Normal de Niveau 4 ou moins devient Syntoniseur.
        r.register(SimpleScript.of(62896588L, on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, normalSmall()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.setCardCounter(t, TUNER_COUNTER, 1);
                }).build()));
    }

    private static CardFilter normalSmall() {
        return (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && c.isNormalMonster() && ctx.levelAtMost(c, 4);
    }
}
