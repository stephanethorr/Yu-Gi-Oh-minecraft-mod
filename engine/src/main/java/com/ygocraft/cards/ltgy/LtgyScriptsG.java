package com.ygocraft.cards.ltgy;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.NoMaterials;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Lord of the Tachyon Galaxy, lot G. */
final class LtgyScriptsG {
    private LtgyScriptsG() {}

    static void register(CardScriptRegistry r) {
        monsters(r);
        dragonRulers(r);
        spellsAndTraps(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }
    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) { r.register(new SimpleScript(id, List.of(effects))); }
    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f).build(); }
    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }
    private static boolean harpie(CardInstance c) { return Filters.isArchetype(c, "Harpie"); }
    private static boolean dragon(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON; }
    private static boolean attr(EffectContext ctx, CardInstance c, Attribute a) { return c.data.isMonster() && ctx.hasAttribute(c, a); }
    private static boolean selfSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial();
    }

    private static void monsters(CardScriptRegistry r) {
        // Radius — Invocation Spéciale depuis la main si l'adversaire a un Xyz face recto ; son Niveau devient alors 8.
        add(r, 6483224L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.opponent()).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && c.data.monster().isXyz())).build(),
                on("level", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.setCardCounter(ctx.source(), DuelEngine.LEVEL_FIXED_KEY, 8);
                }).build());

        // Parsec — Invocation Normale sans Sacrifice si vous contrôlez un monstre de Niveau 8.
        add(r, 32872833L, rule("swift", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                (ctx, c) -> c.zone() == ZoneType.HAND && c == ctx.source()
                        && me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && ctx.level(m) == 8)));

        // Harpie Channeler (le nom « Harpie Lady » est lu dans le texte : Filters.nameOf).
        add(r, 90238142L,
                on("call", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && room(ctx) && !harpiesInDeck(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.discard_cost",
                                ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source() && harpie(c)).toList(), 1,
                                (ctx, l) -> l.forEach(ctx::discard)))
                        .resolve(ctx -> {
                            List<CardInstance> found = harpiesInDeck(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                rule("seven", RestrictionKind.LEVEL_BECOMES_SEVEN, (ctx, c) -> c == ctx.source()
                        && me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && dragon(ctx, m))));

        // Windrose — procédure : exactement 5 VENT au Cimetière.
        add(r, 53027855L,
                on("procedure", CONTINUOUS).procedure(new SummonProcedure(new NoMaterials(ctx -> me(ctx).graveyard().stream()
                        .filter(c -> attr(ctx, c, Attribute.WIND)).count() == 5), false, 0, null, false, false)).build(),
                rule("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                on("gale", TRIGGER).hardOncePerTurn().destroysSpellTraps(ctx -> true)
                        .when(LtgyScriptsG::selfSummoned)
                        .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream()
                                .filter(c -> c.controller() == ctx.opponent() && (c.zone() == ZoneType.SPELL_TRAP_ZONE
                                        || c.zone() == ZoneType.FIELD_ZONE || c.zone() == ZoneType.MONSTER_ZONE && !c.data.isMonster()))
                                .toList())).build(),
                rule("skip", RestrictionKind.SKIPS_NEXT_BATTLE_PHASE_WHEN_IT_LEAVES, Filters.self()));

        // Harpie's Pet Phantasmal Dragon — tout ne vaut que tant qu'il a des Matériels.
        java.util.function.Predicate<EffectContext> fed = ctx -> ctx.overlayCount(ctx.source()) > 0;
        add(r, 85909450L,
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source() && fed.test(ctx)),
                rule("no_attack_on", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> fed.test(ctx)
                        && c.controller() == ctx.controller() && monsterUp(c) && harpie(c)),
                rule("no_target", RestrictionKind.CANNOT_BE_TARGETED_BY_SOURCE_OPPONENT, (ctx, c) -> fed.test(ctx) && harpie(c)),
                on("fade", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller() && monsterUp(ctx.source()) && fed.test(ctx))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (monsterUp(self) && fed.test(ctx))
                                ctx.detachMaterial(ctx.select("ygocraft.select.detach", self.overlayUnits(), 1, 1).getFirst());
                        }).build());

        // Risebell — le Niveau d'un monstre augmente de 1 à 3 jusqu'à la fin du tour.
        add(r, 25788011L, on("ring", TRIGGER).optional()
                .when(LtgyScriptsG::selfSummoned)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && ctx.level(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    int up = 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.level_gain",
                            List.of("ygocraft.option.level_one", "ygocraft.option.level_two", "ygocraft.option.level_three"));
                    ctx.changeLevelThisTurn(t, up);
                }).build());

        // Gauntlet Launcher
        add(r, 15561463L, on("blast", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());

        // Gash the Dust Lord — +1 Niveau (max. 12) à chaque dommage de combat infligé à l'adversaire.
        add(r, 19012345L, on("grow", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid
                        && b.player() == ctx.opponent() && monsterUp(ctx.source()) && ctx.level(ctx.source()) < 12)
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (monsterUp(self) && ctx.level(self) < 12)
                        ctx.setCardCounter(self, EffectContext.LEVEL_COUNTER, ctx.cardCounter(self, EffectContext.LEVEL_COUNTER) + 1);
                }).build());
    }

    private static List<CardInstance> harpiesInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && harpie(c) && !c.data.name().equals("Harpie Channeler")
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    // ---------------------------------------------------------------- les Dragons Dirigeants

    private static void dragonRulers(CardScriptRegistry r) {
        // Redox
        ruler(r, 90411554L, Attribute.EARTH, on("ruler#discard", IGNITION).fromHand().hardOncePerTurn().specialSummons()
                .condition(ctx -> discardable(ctx, Attribute.EARTH) && room(ctx)
                        && me(ctx).graveyard().stream().anyMatch(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c)))
                .cost(discardToGrave(Attribute.EARTH))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && ctx.canBeSpecialSummoned(c)).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx) && ctx.canBeSpecialSummoned(t))
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build());

        // Tidal
        ruler(r, 26400609L, Attribute.WATER, on("ruler#discard", IGNITION).fromHand().hardOncePerTurn()
                .condition(ctx -> discardable(ctx, Attribute.WATER) && me(ctx).deck().stream().anyMatch(c -> c.data.isMonster()))
                .cost(discardToGrave(Attribute.WATER))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> c.data.isMonster()).toList();
                    if (found.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build());

        // Blaster
        ruler(r, 53804307L, Attribute.FIRE, on("ruler#discard", IGNITION).fromHand().hardOncePerTurn().destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                .condition(ctx -> discardable(ctx, Attribute.FIRE))
                .cost(discardToGrave(Attribute.FIRE))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());

        // Tempest (tout Dragon, pas seulement VENT)
        ruler(r, 89399912L, Attribute.WIND, on("ruler#discard", IGNITION).fromHand().hardOncePerTurn()
                .condition(ctx -> discardable(ctx, Attribute.WIND) && me(ctx).deck().stream().anyMatch(c -> dragon(ctx, c)))
                .cost(discardToGrave(Attribute.WIND))
                .resolve(ctx -> search(ctx, me(ctx).deck().stream().filter(c -> dragon(ctx, c)).toList())).build());

        // Les petits
        baby(r, 91020571L, Attribute.EARTH, "Redox, Dragon Ruler of Boulders");
        baby(r, 27415516L, Attribute.WATER, "Tidal, Dragon Ruler of Waterfalls");
        baby(r, 53797637L, Attribute.FIRE, "Blaster, Dragon Ruler of Infernos");
        baby(r, 89185742L, Attribute.WIND, "Tempest, Dragon Ruler of Storms");
    }

    /**
     * Les quatre effets d'un Dragon Dirigeant partagent le même « une fois par tour » (clés « ruler#… »), renvoi en
     * End Phase compris (EDOPro : SetCountLimit(1,id) sur les quatre).
     */
    private static void ruler(CardScriptRegistry r, long id, Attribute a, EffectDefinition discardEffect) {
        add(r, id,
                rise("ruler#rise", a).fromHand().build(),
                rise("grave_ruler#rise", a).build(),   // la clé « grave_ » propose l'effet depuis le Cimetière
                on("ruler#back", TRIGGER).hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() != ctx.controller() && monsterUp(ctx.source())
                                && ctx.wasSpecialSummoned(ctx.source()))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.returnToHand(ctx.source()); }).build(),
                discardEffect,
                on("ruler#banished", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.BANISHED)
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> dragon(ctx, c) && attr(ctx, c, a)))
                        .resolve(ctx -> search(ctx, me(ctx).deck().stream().filter(c -> dragon(ctx, c) && attr(ctx, c, a)).toList())).build());
    }

    private static EffectDefinition.Builder rise(String key, Attribute a) {
        return on(key, IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                                .filter(c -> c != ctx.source() && (dragon(ctx, c) || attr(ctx, c, a))).toList(), 2,
                        (ctx, l) -> l.forEach(ctx::banish)))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if ((self.zone() == ZoneType.HAND || self.zone() == ZoneType.GRAVEYARD) && room(ctx) && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                });
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        ctx.reveal(c);
        ctx.returnToHand(c);
        ctx.shuffleDeck(ctx.controller());
    }

    /** « You can discard this card and 1 X monster to the GY » : la carte en main, plus un autre monstre de l'Attribut. */
    private static boolean discardable(EffectContext ctx, Attribute a) {
        return ctx.source().zone() == ZoneType.HAND && me(ctx).hand().stream().anyMatch(c -> c != ctx.source() && attr(ctx, c, a));
    }

    private static Cost discardToGrave(Attribute a) {
        return Cost.choose("ygocraft.select.discard_cost",
                ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source() && attr(ctx, c, a)).toList(), 1,
                (ctx, l) -> {
                    List<CardInstance> all = new ArrayList<>(l);
                    all.add(ctx.source());
                    all.forEach(ctx::discard);
                });
    }

    /** Dragon Dirigeant de petite taille : défausse avec un Dragon ou un monstre de l'Attribut, appelle son aîné du Deck. */
    private static void baby(CardScriptRegistry r, long id, Attribute a, String elder) {
        java.util.function.Function<EffectContext, List<CardInstance>> elders = ctx -> me(ctx).deck().stream()
                .filter(c -> c.data.name().equals(elder) && ctx.canBeSpecialSummoned(c)).toList();
        add(r, id, on("hatch", IGNITION).fromHand().hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && !elders.apply(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.discard_cost",
                        ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source() && (dragon(ctx, c) || attr(ctx, c, a))).toList(), 1,
                        (ctx, l) -> {
                            List<CardInstance> all = new ArrayList<>(l);
                            all.add(ctx.source());
                            all.forEach(ctx::discard);
                        }))
                .resolve(ctx -> {
                    List<CardInstance> found = elders.apply(ctx);
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance c = found.getFirst();
                    if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c)))
                        ctx.forbidAttackUntilTurn(c, ctx.state().turnNumber());
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Hysteric Sign
        add(r, 19337371L,
                on("sign#act", CARD_ACTIVATION).hardOncePerTurn()
                        .condition(ctx -> !egotists(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = egotists(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.search_deck_or_graveyard", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.reveal(c);
                            ctx.returnToHand(c);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("sent", CONTINUOUS).onEvent(EventListener.alsoSentFromHandOrField((ctx, e) -> {
                    if (e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                            && (m.from() == ZoneType.HAND || m.from().isOnField()))
                        ctx.setCardCounter(ctx.source(), "sign", ctx.state().turnNumber());
                })).build(),
                on("sign#end", TRIGGER).hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.cardCounter(ctx.source(), "sign") == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            List<CardInstance> picked = new ArrayList<>();
                            while (picked.size() < 3) {
                                List<CardInstance> left = me(ctx).deck().stream().filter(c -> harpie(c) && !picked.contains(c)
                                        && picked.stream().noneMatch(p -> p.data.name().equals(c.data.name()))).toList();
                                if (left.isEmpty()) break;
                                List<CardInstance> one = ctx.select("ygocraft.select.add_to_hand", left, picked.isEmpty() ? 1 : 0, 1);
                                if (one.isEmpty()) break;
                                picked.add(one.getFirst());
                            }
                            if (picked.isEmpty()) return;
                            picked.forEach(c -> { ctx.reveal(c); ctx.returnToHand(c); });
                            ctx.shuffleDeck(ctx.controller());
                        }).build());

        // Dragoncarnation
        add(r, 5325424L, on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                        && dragon(ctx, c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());

        // Pinpoint Guard
        add(r, 44509898L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().turnPlayer() != ctx.controller() && room(ctx) && ctx.attacker() != null)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !room(ctx)
                            || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                    int uid = t.uid, inc = t.incarnation(), turn = ctx.state().turnNumber();
                    CardFilter it = (c2, c) -> c.uid == uid && c.incarnation() == inc;
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, it, turn);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, it, turn);
                }).build());

        // Mind Drain — 1000 LP à l'activation ; aucun monstre en main n'active d'effet (les deux joueurs).
        add(r, 68937720L,
                on("activate", CARD_ACTIVATION).cost(Cost.payLp(1000)).build(),
                rule("drain", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, (ctx, c) -> c.zone() == ZoneType.HAND));
    }

    private static List<CardInstance> egotists(EffectContext ctx) {
        return Stream.concat(me(ctx).deck().stream(), me(ctx).graveyard().stream())
                .filter(c -> Filters.hasName(c, "Elegant Egotist") && ctx.addable(c)).toList();
    }
}
