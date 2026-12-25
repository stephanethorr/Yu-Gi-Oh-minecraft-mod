package com.ygocraft.cards.glas;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.glas.GlasScripts.add;
import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** GLAS, lot B : les « Gladiator Beast », leurs Équipements et leurs cartes. */
public final class GlasScriptsB {
    private GlasScriptsB() {}

    /** Compteur : Invoqué Spécialement par l'effet d'un « Gladiator Beast ». */
    static final String BY_GLAD = "by_gladiator";
    private static final String BATTLED = "gladiator_battled";

    static boolean gladiator(CardInstance c) { return Filters.isArchetype(c, "Gladiator Beast"); }

    static boolean gladiatorMonster(CardInstance c) { return c.data.isMonster() && gladiator(c); }

    static boolean byGladiator(EffectContext ctx) { return ctx.cardCounter(ctx.source(), BY_GLAD) == 1; }

    /** « cannot be Special Summoned except by the effect of "X" » : X doit être l'effet qui se résout. */
    private static EffectDefinition onlyBy(String name) {
        return rule("only_by", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()
                && (ctx.resolvingLink() == null || !Filters.hasName(ctx.resolvingLink().source(), name)));
    }

    /** « attacked or was attacked » : retenu sans chaîne à la déclaration d'attaque. */
    public static EffectDefinition battledNote() {
        return EffectDefinition.builder("battled", CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.AttackDeclared a && (a.attackerUid() == ctx.source().uid || a.targetUid() == ctx.source().uid))
                ctx.setCardCounter(ctx.source(), BATTLED, ctx.state().turnNumber());
        }).build();
    }

    public static boolean endOfBattleAfterFighting(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                && up(ctx.source()) && ctx.cardCounter(ctx.source(), BATTLED) == ctx.state().turnNumber();
    }

    /** « Gladiator Beast » du Deck que l'effet de {@code self} peut Invoquer (sauf ceux de même nom et les « only by » d'un autre). */
    private static List<CardInstance> fromDeck(EffectContext ctx, String self) {
        return me(ctx).deck().stream().filter(c -> gladiatorMonster(c) && !Filters.hasName(c, self)
                && (!Filters.hasName(c, "Gladiator Beast Alexander") || "Gladiator Beast Dimacari".equals(self))
                && (!Filters.hasName(c, "Gladiator Beast Spartacus") || "Gladiator Beast Hoplomus".equals(self))).toList();
    }

    /** Invoque {@code n} Gladiator Beast du Deck (autant qu'il y a de place) : toutes les questions d'abord. */
    private static void callFromDeck(EffectContext ctx, String self, int n) {
        List<CardInstance> options = summonable(ctx, fromDeck(ctx, self), c -> true);
        int count = Math.min(Math.min(n, options.size()), (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count());
        if (count > 0) {
            List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", options, count, count);
            List<com.ygocraft.engine.state.BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
            for (int i = 0; i < chosen.size(); i++)
                if (ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i))) ctx.setCardCounter(chosen.get(i), BY_GLAD, 1);
        }
        ctx.shuffleDeck(ctx.controller());
    }

    /** « At the end of the Battle Phase … shuffle it into the Deck; Special Summon 1 "Gladiator Beast" from your Deck. » */
    public static EffectDefinition swap(String self) {
        return EffectDefinition.builder("swap", TRIGGER).optional().specialSummons()
                .when(GlasScriptsB::endOfBattleAfterFighting)
                .condition(ctx -> !fromDeck(ctx, self).isEmpty())
                .cost(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner)))
                .resolve(ctx -> callFromDeck(ctx, self, 1)).build();
    }

    /** « When this card is Special Summoned by the effect of a "Gladiator Beast" monster: … » */
    public static EffectDefinition.Builder onGladSummon(String key) {
        return EffectDefinition.builder(key, TRIGGER).when((ctx, e) -> e instanceof DuelEvent.Summoned s
                && s.uid() == ctx.source().uid && byGladiator(ctx) && up(ctx.source()));
    }

    private static List<CardInstance> equipSpells(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.EQUIP && gladiator(c)).toList();
    }

    /** « Return to your hand » quand le monstre équipé retourne dans votre Deck et que cette carte va au Cimetière. */
    private static SimpleScript gladiatorEquip(long id, EffectDefinition activation, EffectDefinition... more) {
        List<EffectDefinition> all = new ArrayList<>(List.of(activation,
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo((ctx, c) -> gladiator(c)),
                EffectDefinition.builder("holder", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m != null) ctx.setCardCounter(ctx.source(), "holder", m.uid + 1);
                }).build(),
                EffectDefinition.builder("come_back", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && ctx.previousCardCounter(ctx.source(), "holder") > 0
                                && ctx.state().card(ctx.previousCardCounter(ctx.source(), "holder") - 1) == null     // mélangé : nouvelle carte
                                && ctx.triggerEvents().stream().anyMatch(o -> o instanceof DuelEvent.CardMoved d
                                        && d.from() == ZoneType.MONSTER_ZONE && d.to() == ZoneType.DECK))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build()));
        all.addAll(List.of(more));
        return new SimpleScript(id, all);
    }

    private static List<CardInstance> handGladiators(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> gladiator(c) && c != ctx.source()).toList();
    }

    /** « Return 1 "Gladiator Beast" card from your hand to the Deck, and negate … and destroy it. » */
    private static SimpleScript counter(long id, java.util.function.Predicate<CardInstance> kind) {
        return SimpleScript.of(id, act()
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().effect().type() == com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION
                        && kind.test(ctx.respondingTo().source()) && !handGladiators(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.deck_return", GlasScriptsB::handGladiators, 1,
                        (ctx, chosen) -> ctx.shuffleIntoDeckOf(chosen.getFirst(), ctx.controller())))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build());
    }

    private static boolean glad(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && gladiatorMonster(c));
    }

    private static List<CardInstance> graveGladiators(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(GlasScriptsB::gladiator).toList();
    }

    static void register(CardScriptRegistry r) {
        add(r, SimpleScript.of(29590752L, battledNote(),                                              // Octavius
                onGladSummon("break").destroysTargets()
                        .target(Targeting.exactly(1, Filters.spellTrapOnField().and((ctx, c) -> !c.isFaceUp())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build(),
                EffectDefinition.builder("toll", TRIGGER).makesDiscard()
                        .when((ctx, e) -> ctx.state().turnPlayer() == ctx.controller() && endOfBattleAfterFighting(ctx, e))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            List<String> options = new ArrayList<>(List.of("ygocraft.option.deck_return"));
                            if (!me(ctx).hand().isEmpty()) options.add("ygocraft.option.discard");
                            if (options.size() == 1 || ctx.chooseOption(ctx.controller(), "ygocraft.select.octavius", options) == 0)
                                ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner);
                            else ctx.discard(ctx.select("ygocraft.select.discard", me(ctx).hand(), 1, 1).getFirst());
                        }).build())
                .destroysSpellTraps("break", ctx -> true));

        add(r, SimpleScript.of(42592719L, battledNote(), onlyBy("Gladiator Beast Dimacari"),           // Alexander
                rule("immune", RestrictionKind.UNAFFECTED_BY_SPELLS, (ctx, c) -> c == ctx.source() && ctx.wasSpecialSummoned(c)),
                swap("Gladiator Beast Alexander")));

        add(r, SimpleScript.of(79580323L, battledNote(), onlyBy("Gladiator Beast Hoplomus"),           // Spartacus
                EffectDefinition.builder("arm", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() == com.ygocraft.engine.summon.SummonType.SPECIAL)
                        .condition(ctx -> !equipSpells(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (equipSpells(ctx).isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", equipSpells(ctx), 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                swap("Gladiator Beast Spartacus")));

        add(r, SimpleScript.of(5975022L, battledNote(),                                                // Murmillo
                onGladSummon("slay").destroysTargets().threatensMonsters()
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build(),
                swap("Gladiator Beast Murmillo")));

        add(r, SimpleScript.of(41470137L, battledNote(),                                               // Bestiari
                onGladSummon("crush").destroysTargets()
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build(),
                swap("Gladiator Beast Bestiari")).destroysSpellTraps("crush", ctx -> true));

        add(r, SimpleScript.of(78868776L, battledNote(),                                               // Laquari
                EffectDefinition.builder("power", CONTINUOUS).originalStats(ctx -> byGladiator(ctx) ? 2100 : 1800, ctx -> 400).build(),
                swap("Gladiator Beast Laquari")));

        add(r, SimpleScript.of(4253484L, battledNote(),                                                // Hoplomus
                EffectDefinition.builder("shield", CONTINUOUS).originalStats(ctx -> 700, ctx -> byGladiator(ctx) ? 2400 : 2100).build(),
                swap("Gladiator Beast Hoplomus")));

        add(r, SimpleScript.of(31247589L, battledNote(),                                               // Dimacari
                rule("twice", RestrictionKind.SECOND_ATTACK, (ctx, c) -> c == ctx.source() && byGladiator(ctx)),
                swap("Gladiator Beast Dimacari")));

        add(r, SimpleScript.of(77642288L, battledNote(),                                               // Secutor
                EffectDefinition.builder("pair", TRIGGER).specialSummons()
                        .when((ctx, e) -> byGladiator(ctx) && endOfBattleAfterFighting(ctx, e))
                        .condition(ctx -> !fromDeck(ctx, "Gladiator Beast Secutor").isEmpty())
                        .resolve(ctx -> callFromDeck(ctx, "Gladiator Beast Secutor", 2)).build()));

        add(r, SimpleScript.of(65984457L, battledNote(),                                               // Torax
                EffectDefinition.builder("draw", TRIGGER).optional().drawsCards()
                        .when((ctx, e) -> byGladiator(ctx) && endOfBattleAfterFighting(ctx, e))
                        .cost(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner)))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        add(r, SimpleScript.of(90957527L,                                                              // Gaiodiaz
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 2
                        && mats.stream().anyMatch(c -> Filters.hasName(c, "Gladiator Beast Spartacus"))
                        && mats.stream().filter(GlasScriptsB::gladiatorMonster).count() == 2).build(),
                rule("to_deck", RestrictionKind.CONTACT_MATERIALS_TO_DECK, (ctx, c) -> false),
                rule("only_extra", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                battledNote(),
                EffectDefinition.builder("crush", TRIGGER).allowedInDamageStep().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()))
                        .resolve(ctx -> ctx.destroyedByBattleThisTurn(ctx.source()).stream().reduce((a, b) -> b)
                                .ifPresent(c -> ctx.inflictDamage(ctx.opponent(), Math.max(0, c.data.monster().def())))).build(),
                EffectDefinition.builder("split", TRIGGER).optional().specialSummons()
                        .when(GlasScriptsB::endOfBattleAfterFighting)
                        .condition(ctx -> fromDeck(ctx, "Gladiator Beast Spartacus").size() >= 2)
                        .cost(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.returnToHand(ctx.source())))
                        .resolve(ctx -> callFromDeck(ctx, "Gladiator Beast Spartacus", 2)).build()));

        add(r, SimpleScript.of(27346636L,                                                              // Heraklinos
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 3
                        && mats.stream().anyMatch(c -> Filters.hasName(c, "Gladiator Beast Laquari"))
                        && mats.stream().filter(GlasScriptsB::gladiatorMonster).count() == 3).build(),
                rule("to_deck", RestrictionKind.CONTACT_MATERIALS_TO_DECK, (ctx, c) -> false),
                rule("only_extra", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                EffectDefinition.builder("veto", QUICK).allowedInDamageStep().speed(com.ygocraft.engine.card.SpellSpeed.THREE)
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null
                                && ctx.respondingTo().effect().type() == com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION
                                && !ctx.respondingTo().source().data.isMonster() && !me(ctx).hand().isEmpty())
                        .cost(com.ygocraft.cards.mfc.MfcScripts.discardOne())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.negateActivation(ctx.respondingTo()); }).build()));

        add(r, SimpleScript.of(92373006L,                                                              // Test Tiger
                EffectDefinition.builder("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty() && glad(ctx)).build(),
                EffectDefinition.builder("relay", com.ygocraft.engine.effect.EffectType.IGNITION).specialSummons()
                        .condition(ctx -> up(ctx.source()) && !fromDeck(ctx, "").isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                                && c.controller() == ctx.controller() && c != ctx.source() && gladiatorMonster(c)))
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            if (!ctx.isStillValidTarget(ctx.target(0))) return;
                            ctx.shuffleIntoDeckOf(ctx.target(0), ctx.target(0).owner);
                            ctx.andThen(next -> callFromDeck(next, "", 1));
                        }).build()));

        add(r, SimpleScript.of(3030892L, EffectDefinition.builder("monkey", TRIGGER).optional().specialSummons().allowedInDamageStep()   // Test Ape
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> !summonable(ctx, me(ctx).deck(), c -> gladiatorMonster(c) && c.data.monster().levelAtMost(4)).isEmpty())
                .resolve(ctx -> summonOne(ctx, summonable(ctx, me(ctx).deck(), c -> gladiatorMonster(c) && c.data.monster().levelAtMost(4)))).build()));

        // ---------------------------------------------------------------- Équipements
        add(r, gladiatorEquip(99013397L, com.ygocraft.cards.mrd.MrdScripts.equipActivation((ctx, c) -> gladiator(c), 0, 0),   // Battle Halberd
                EffectDefinition.builder("halberd", TRIGGER).destroysTargets().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == com.ygocraft.engine.phase.DamageStepTiming.END
                                && up(ctx.source()) && ctx.cardCounter(ctx.source(), "halberd_attacked") == ctx.state().turnNumber())
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), "halberd_attacked", 0);
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }).build(),
                EffectDefinition.builder("halberd_note", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m != null && e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == m.uid)
                        ctx.setCardCounter(ctx.source(), "halberd_attacked", ctx.state().turnNumber());
                }).build())
                .destroysSpellTraps("halberd", ctx -> true));
        add(r, gladiatorEquip(25407406L, com.ygocraft.cards.mrd.MrdScripts.equipActivation((ctx, c) -> gladiator(c), 300, 0)));   // Gladius
        add(r, gladiatorEquip(52496105L, com.ygocraft.cards.mrd.MrdScripts.equipActivation((ctx, c) -> gladiator(c), 0, 0),      // Manica
                rule("manica", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.equippedMonster(ctx.source()))));

        // ---------------------------------------------------------------- Colosseum, Magies, Pièges
        add(r, SimpleScript.of(52518793L, act().build(),                                               // Colosseum
                EffectDefinition.builder("crowd", CONTINUOUS).onEvent((ctx, e) -> {
                    if (up(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.DECK && m.to() == ZoneType.MONSTER_ZONE)
                        ctx.setCardCounter(ctx.source(), "shown_counter", ctx.cardCounter(ctx.source(), "shown_counter") + 1);
                }).build(),
                EffectDefinition.builder("cheer", CONTINUOUS).scalingAura((ctx, c) -> gladiatorMonster(c),
                        ctx -> 100 * ctx.cardCounter(ctx.source(), "shown_counter"),
                        ctx -> 100 * ctx.cardCounter(ctx.source(), "shown_counter")).build(),
                rule("survive", RestrictionKind.DISCARD_COPY_TO_SURVIVE, Filters.self())));

        add(r, SimpleScript.of(98891840L, act().drawsCards()                                           // Respite
                .condition(ctx -> handGladiators(ctx).size() >= 2 && !me(ctx).deck().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = handGladiators(ctx);
                    if (options.size() < 2) return;
                    ctx.select("ygocraft.select.deck_return", options, 2, 2).forEach(c -> ctx.shuffleIntoDeckOf(c, ctx.controller()));
                    ctx.draw(ctx.controller(), 3);
                }).build()));

        add(r, SimpleScript.of(24285858L, act().drawsCards()                                           // Gladiator's Return
                .condition(ctx -> graveGladiators(ctx).size() >= 3)
                .target(Targeting.exactly(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && gladiator(c)))
                .resolve(ctx -> {
                    if (!ctx.targets().stream().allMatch(ctx::isStillValidTarget)) return;
                    ctx.targets().forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                    ctx.draw(ctx.controller(), 1);
                }).build()));

        add(r, SimpleScript.of(28877100L, act().condition(GlasScriptsB::glad)                          // Defensive Tactics
                .resolve(ctx -> {
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.controlledByYou());
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, (c2, c) -> true);
                    ctx.sendToDeckBottom(ctx.source());
                }).build()));

        add(r, counter(26834022L, c -> c.data.isSpell()));                                             // Disarm
        add(r, counter(52228131L, c -> c.data.isTrap()));                                              // Parry
    }
}
