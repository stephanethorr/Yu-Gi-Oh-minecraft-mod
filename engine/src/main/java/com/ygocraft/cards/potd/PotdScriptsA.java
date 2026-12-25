package com.ygocraft.cards.potd;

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
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static com.ygocraft.cards.potd.PotdScripts.add;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** POTD, lot A, monstres : Destiny HERO, « roid », dinosaures. */
public final class PotdScriptsA {
    private PotdScriptsA() {}

    // ------------------------------------------------------------------ aides de l'extension

    public static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    public static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    public static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    static boolean hero(CardInstance c) { return Filters.isArchetype(c, "Destiny HERO"); }

    /** « "roid" » monstre : tous sont des Machines (« Dark Jeroid » et « Necroid Shaman » n'en sont pas). */
    static boolean roid(CardInstance c) {
        return c.data.isMonster() && c.data.name().contains("roid") && c.data.monster().race() == MonsterRace.MACHINE;
    }

    static boolean dinosaur(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.DINOSAUR; }

    public static EffectDefinition.Builder act() { return EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION); }

    public static EffectDefinition rule(String key, RestrictionKind kind, CardFilter filter) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, filter).build();
    }

    static EffectDefinition onlyProperly() { return rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false); }

    public static boolean standbyOf(EffectContext ctx, DuelEvent e, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == player;
    }

    /** Fin de la Damage Step d'un combat de cette carte, encore face recto sur le Terrain. */
    public static boolean endOfItsDamageStep(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END && up(ctx.source()) && ctx.foughtInLastBattle(ctx.source());
    }

    /** « Special Summon 1 … from your Deck / hand » : choix, position, Invocation, Deck mélangé. */
    public static CardInstance summonOne(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty() || me(ctx).freeMonsterZone() < 0) return null;
        CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        boolean deck = m.zone() == ZoneType.DECK;
        boolean ok = ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
        if (deck) ctx.shuffleDeck(ctx.controller());
        return ok ? m : null;
    }

    public static List<CardInstance> summonable(EffectContext ctx, List<CardInstance> from, Predicate<CardInstance> filter) {
        return from.stream().filter(c -> c.data.isMonster() && filter.test(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    static CardData token(long id, String name, Attribute attribute, MonsterRace race, int level, int stats) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), attribute, race, level, stats, stats), "");
    }

    /** Monstre que vous contrôliez, détruit au combat et envoyé au Cimetière (lot d'événements qui déclenche), sinon null. */
    private static CardInstance lost(EffectContext ctx, DuelEvent e, Predicate<CardInstance> filter) {
        CardInstance c = e instanceof DuelEvent.CardDestroyed d && d.byBattle() ? ctx.state().card(d.uid()) : null;
        return c != null && c.data.isMonster() && c.zone() == ZoneType.GRAVEYARD && filter.test(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller() ? c : null;
    }

    private static CardInstance firstLost(EffectContext ctx, Predicate<CardInstance> filter) {
        return ctx.triggerEvents().stream().map(e -> lost(ctx, e, filter)).filter(c -> c != null).findFirst().orElse(null);
    }

    private static CardInstance roidBackInHand(EffectContext ctx, DuelEvent e) {
        CardInstance c = e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.GRAVEYARD && m.to() == ZoneType.HAND ? ctx.state().card(m.uid()) : null;
        return c != null && c.zone() == ZoneType.HAND && c.owner == ctx.controller() && roid(c) ? c : null;
    }

    private static final String DESTROYED = "destroyed_at";

    /** Note (sans chaîne) quand cette carte a été détruite et envoyée au Cimetière : tour × 10 + phase. */
    private static EffectDefinition noteDestruction(boolean onlyByBattle) {
        return EffectDefinition.builder("noted", CONTINUOUS).onEvent(EventListener.alsoJustSentToGraveyard((ctx, e) -> {
            CardInstance self = ctx.source();
            if (e instanceof DuelEvent.CardDestroyed d && d.uid() == self.uid && (d.byBattle() || !onlyByBattle) && self.zone() == ZoneType.GRAVEYARD)
                ctx.setCardCounter(self, DESTROYED, ctx.state().turnNumber() * 10 + ctx.state().phase().ordinal());
        })).build();
    }

    /** Votre Standby Phase, cette carte au Cimetière, détruite depuis la précédente. shortcut: suppose un tour sur deux ; à revoir si un tour sauté compte. */
    private static boolean standbyAfterDestruction(EffectContext ctx, DuelEvent e) {
        return standbyOf(ctx, e, ctx.source().owner) && ctx.source().zone() == ZoneType.GRAVEYARD
                && ctx.cardCounter(ctx.source(), DESTROYED) >= Math.max(1, (ctx.state().turnNumber() - 2) * 10 + Phase.STANDBY.ordinal());
    }

    private static List<CardInstance> drawnMonsters(EffectContext ctx, List<DuelEvent> events) {
        return events.stream().filter(e -> e instanceof DuelEvent.CardDrawn d && d.player() == ctx.controller())
                .map(e -> ctx.state().card(((DuelEvent.CardDrawn) e).uid()))
                .filter(c -> c != null && c.zone() == ZoneType.HAND && c.data.isMonster() && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static final CardData DOUBLE_DUDE_TOKEN = token(28355719L, "Double Dude Token", Attribute.DARK, MonsterRace.WARRIOR, 4, 1000);
    private static final String TYRANNO = "Ultimate Tyranno";

    static void register(CardScriptRegistry r) {
        // ------------------------------------------------------------------ Destiny HERO

        // Destiny HERO - Double Dude — Cannot be Special Summoned. This card can attack twice during each Battle Phase. During your
        // Standby Phase, if this card was destroyed since your last Standby Phase: You can Special Summon 2 "Double Dude Tokens"
        // (Warrior-Type/DARK/Level 4/ATK 1000/DEF 1000). This card must be in your Graveyard to activate and to resolve this effect.
        add(r, SimpleScript.of(28355718L, rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("twice", RestrictionKind.SECOND_ATTACK, Filters.self()), noteDestruction(false),
                EffectDefinition.builder("double", TRIGGER).optional().specialSummons().when(PotdScriptsA::standbyAfterDestruction)
                        .condition(ctx -> me(ctx).monsters().size() <= 3)
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD || me(ctx).monsters().size() > 3) return;
                            for (int i = 0; i < 2; i++) ctx.specialSummonToken(DOUBLE_DUDE_TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }).build()));

        // Destiny HERO - Defender — During each of your opponent's Standby Phases: Your opponent draws 1 card. This card must be in
        // face-up Defense Position to activate and to resolve this effect.
        add(r, SimpleScript.of(54749427L, EffectDefinition.builder("defender", TRIGGER).drawsCards()
                .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent()) && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE)
                .resolve(ctx -> {
                    if (up(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE) ctx.draw(ctx.opponent(), 1);
                }).build()));

        // Destiny HERO - Dogma — Cannot be Normal Summoned/Set. Must be Special Summoned (from your hand) by Tributing 3 monsters,
        // including at least 1 "Destiny HERO" monster. Once per turn, if you still control this face-up card during your opponent's
        // next Standby Phase after you Special Summoned it this way: Halve your opponent's LP.
        add(r, SimpleScript.of(17132130L, onlyProperly(),
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 3
                        && mats.stream().anyMatch(PotdScriptsA::hero)).build(),
                EffectDefinition.builder("dogma", TRIGGER).oncePerTurn()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent()) && up(ctx.source()) && ctx.controller() == ctx.source().owner
                                && ctx.summonedByOwnProcedure(ctx.source()) && ctx.source().turnPlaced() == ctx.state().turnNumber() - 1)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.setLifePoints(ctx.opponent(), (foe(ctx).lifePoints() + 1) / 2); }).build()));

        // Destiny HERO - Blade Master — During your opponent's Battle Phase: You can discard this card; all face-up "Destiny HERO"
        // monsters you control gain 800 ATK until the End Phase.
        add(r, SimpleScript.of(55461064L, EffectDefinition.builder("blade", EffectType.QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.state().phase() == Phase.BATTLE && ctx.state().turnPlayer() == ctx.opponent()
                        && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && hero(c)))
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND && !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS),
                        ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && hero(c))
                        .forEach(c -> ctx.modifyStatsUntil(c, 800, 0, EffectContext.Until.END_OF_TURN))).build()));

        // Destiny HERO - Fear Monger — During your Standby Phase, if this card is in your Graveyard because it was destroyed by battle
        // and sent there since your last Standby Phase: Target 1 "Destiny HERO" monster in your Graveyard, except a "Destiny HERO -
        // Fear Monger"; Special Summon that target.
        add(r, SimpleScript.of(80744121L, noteDestruction(true),
                EffectDefinition.builder("fear", TRIGGER).specialSummons().when(PotdScriptsA::standbyAfterDestruction)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou()).and((ctx, c) -> hero(c)
                                && !Filters.hasName(c, "Destiny HERO - Fear Monger") && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));

        // Destiny HERO - Dasher — Once per turn: You can Tribute 1 other monster; this card gains 1000 ATK until the End Phase. If
        // this card attacks, change it to Defense Position at the end of the Battle Phase. One time only, when you draw a Monster
        // Card during your Draw Phase while this card is in your Graveyard: You can reveal it; Special Summon it. This card must be
        // in the Graveyard to activate and to resolve this effect.
        add(r, SimpleScript.of(81866673L,
                EffectDefinition.builder("dash", IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream().filter(c -> c != ctx.source()).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::tribute)))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 1000, 0, EffectContext.Until.END_OF_TURN); }).build(),
                EffectDefinition.builder("rest", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                                && up(ctx.source()) && ctx.source().attacksThisTurn() > 0)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE); }).build(),
                EffectDefinition.builder("dasher", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().phase() == Phase.DRAW
                                && ctx.state().turnPlayer() == ctx.controller() && !drawnMonsters(ctx, List.of(e)).isEmpty()
                                && !ctx.usedOncePerDuel("dasher_" + ctx.source().uid))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .cost(Cost.choose("ygocraft.select.special_summon", ctx -> drawnMonsters(ctx, ctx.triggerEvents()), 1, (ctx, one) -> {
                            ctx.markUsedOncePerDuel("dasher_" + ctx.source().uid);
                            ctx.reveal(one.getFirst());
                            ctx.setCostValue(one.getFirst().uid);
                        }))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.costValue());
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && m != null && m.zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                        }).build()));

        // ------------------------------------------------------------------ « roid »

        // Submarineroid — This card can attack your opponent directly, but when it does so using this effect, the battle damage
        // inflicted to your opponent is the original ATK of this card. At the end of the Damage Step, if this card attacked or was
        // attacked: You can change this card to Defense Position.
        add(r, SimpleScript.of(99861526L, rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                rule("original_atk", RestrictionKind.DIRECT_ATTACK_DAMAGE_IS_ORIGINAL_ATK, (ctx, c) -> c == ctx.source() && !foe(ctx).monsters().isEmpty()),
                EffectDefinition.builder("dive", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> endOfItsDamageStep(ctx, e) && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE); }).build()));

        // Ambulanceroid — When a "roid" monster is added from your Graveyard to your hand, you can Special Summon that monster.
        add(r, SimpleScript.of(36378213L, EffectDefinition.builder("ambulance", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> up(ctx.source()) && roidBackInHand(ctx, e) != null && ctx.canBeSpecialSummoned(roidBackInHand(ctx, e)))
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .resolve(ctx -> summonOne(ctx, ctx.triggerEvents().stream().map(e -> roidBackInHand(ctx, e))
                        .filter(c -> c != null && ctx.canBeSpecialSummoned(c)).distinct().toList())).build()));

        // Decoyroid — While this card is face-up on your side of the field, your opponent cannot select a face-up monster as an
        // attack target except "Decoyroid".
        add(r, SimpleScript.of(25034083L, rule("decoy", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE
                && c.isFaceUp() && c.controller() == ctx.controller() && !Filters.hasName(c, "Decoyroid"))));

        // Rescueroid — When a "roid" monster you control is destroyed by battle and sent to the Graveyard, you can return that monster
        // to its owner's hand.
        add(r, SimpleScript.of(24311595L, EffectDefinition.builder("rescue", TRIGGER).optional().canMissTiming().allowedInDamageStep()
                .when((ctx, e) -> up(ctx.source()) && lost(ctx, e, PotdScriptsA::roid) != null)
                .resolve(ctx -> {
                    CardInstance c = firstLost(ctx, PotdScriptsA::roid);
                    if (c != null) ctx.returnToHand(c);
                }).build()));

        // Ambulance Rescueroid — This monster cannot be Special Summoned except by Fusion Summon. Once per turn, when a monster on
        // your side of the field is destroyed by battle and sent to the Graveyard, you can Special Summon that monster in Defense
        // Position.
        Predicate<CardInstance> any = c -> true;
        r.register(SimpleScript.of(98927491L, onlyProperly(),
                EffectDefinition.builder("rescue", TRIGGER).optional().canMissTiming().oncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && lost(ctx, e, any) != null
                                && ctx.canBeSpecialSummoned(lost(ctx, e, any), BattlePosition.FACE_UP_DEFENSE))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            CardInstance c = firstLost(ctx, any);
                            if (c != null) ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }).build()));

        // Super Vehicroid Jumbo Drill — A Fusion Summon of this card can only be conducted with the above Fusion Material Monsters.
        // During battle between this attacking card and a Defense Position monster whose DEF is lower than the ATK of this card,
        // inflict the difference as Battle Damage to your opponent. (matériels exacts : MaterialRules.exactMaterials)
        r.register(SimpleScript.of(36256625L, rule("pierce", RestrictionKind.PIERCING, Filters.self())));

        // Bitelon — During battle between this attacking card and a Defense Position monster whose DEF is lower than the ATK of this
        // card, inflict the difference as Battle Damage to your opponent.
        add(r, SimpleScript.of(44702857L, rule("pierce", RestrictionKind.PIERCING, Filters.self())));

        // Neo-Spacian Flare Scarab — Gains 400 ATK for each Spell/Trap your opponent controls.
        add(r, SimpleScript.of(89621922L, EffectDefinition.builder("scarab", CONTINUOUS).scalingAura(Filters.self(),
                ctx -> 400 * (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()
                        && Filters.spellTrapOnField().test(ctx, c)).count(), ctx -> 0).build()));

        // ------------------------------------------------------------------ dinosaures

        // Black Ptera — If this card is sent from the field to the GY, except by being destroyed by battle: Return it to the hand.
        add(r, SimpleScript.of(90654356L, EffectDefinition.builder("ptera", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD
                        && ctx.triggerEvents().stream().noneMatch(x -> x instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == m.uid()))
                .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build()));

        // Black Stego — If this Attack Position card is targeted for an attack: Change this card to Defense Position.
        add(r, SimpleScript.of(79409334L, EffectDefinition.builder("stego", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid
                        && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                .resolve(ctx -> {
                    if (ctx.source().position() == BattlePosition.FACE_UP_ATTACK) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                }).build()));

        // Ultimate Tyranno — This card can attack all monsters your opponent controls, once each. During your Battle Phase, if you
        // control an "Ultimate Tyranno" that can attack, monsters other than "Ultimate Tyranno" cannot attack.
        add(r, SimpleScript.of(15894048L, rule("all", RestrictionKind.ATTACKS_ALL_MONSTERS, Filters.self()),
                rule("first", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.controller() == ctx.controller() && !Filters.hasName(c, TYRANNO)
                        && ctx.state().phase() == Phase.BATTLE && ctx.state().turnPlayer() == ctx.controller() && ctx.canAttackNow(ctx.source()))));

        // Miracle Jurassic Egg — While face-up on the field, this card cannot be banished. Each time a Dinosaur-Type monster(s) is sent
        // to your Graveyard, place 2 counters on this card. You can Tribute this card; Special Summon 1 Dinosaur-Type monster from
        // your Deck whose Level is less than or equal to the number of counters that were on this card.
        String egg = com.ygocraft.cards.crv.CrvScriptsE.COUNTER;
        add(r, SimpleScript.of(63259351L, rule("safe", RestrictionKind.CANNOT_BE_BANISHED, Filters.self()),
                EffectDefinition.builder("egg", CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    if (events.stream().anyMatch(e -> e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.GRAVEYARD
                            && ctx.state().card(m.uid()) != null && ctx.state().card(m.uid()).owner == ctx.controller()
                            && dinosaur(ctx, ctx.state().card(m.uid()))))
                        ctx.setCardCounter(ctx.source(), egg, ctx.cardCounter(ctx.source(), egg) + 2);
                })).build(),
                EffectDefinition.builder("hatch", IGNITION).specialSummons()
                        .condition(ctx -> !summonable(ctx, me(ctx).deck(), c -> dinosaur(ctx, c) && ctx.levelAtMost(c, ctx.cardCounter(ctx.source(), egg))).isEmpty())
                        .cost(Cost.tributing(Cost.of(ctx -> up(ctx.source()), ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), egg));
                            ctx.tribute(ctx.source());
                        })))
                        .resolve(ctx -> {
                            int counters = ctx.costValue();
                            summonOne(ctx, summonable(ctx, me(ctx).deck(), c -> dinosaur(ctx, c) && ctx.levelAtMost(c, counters)));
                        }).build()));

        // Babycerasaurus — If this card is destroyed by a card effect and sent to the Graveyard: Special Summon 1 Level 4 or lower
        // Dinosaur-Type monster from your Deck.
        add(r, SimpleScript.of(36042004L, EffectDefinition.builder("baby", TRIGGER).specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> summonOne(ctx, summonable(ctx, me(ctx).deck(), c -> dinosaur(ctx, c) && ctx.levelAtMost(c, 4)))).build()));
    }
}
