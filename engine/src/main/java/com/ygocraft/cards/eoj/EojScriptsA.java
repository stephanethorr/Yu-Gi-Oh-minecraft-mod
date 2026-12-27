package com.ygocraft.cards.eoj;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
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

import static com.ygocraft.cards.eoj.EojScripts.add;
import static com.ygocraft.cards.sod.SodScriptsA.faceUp;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** EOJ, lot A : Magies et Pièges sur des primitives existantes. */
final class EojScriptsA {
    private EojScriptsA() {}

    // ------------------------------------------------------------------ aides de l'extension

    static final String EHERO = "Elemental HERO", DHERO = "Destiny HERO";

    static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    static boolean faceUpOnField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    static EffectDefinition.Builder act() { return EffectDefinition.builder("activate", CARD_ACTIVATION); }

    static EffectDefinition rule(String key, RestrictionKind kind, CardFilter affected) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).restriction(kind, affected).build();
    }

    static boolean phaseOf(EffectContext ctx, DuelEvent e, Phase phase, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == phase && ctx.state().turnPlayer() == player;
    }

    static List<CardInstance> spellTraps(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source() && isSpellTrap(c)).toList();
    }

    static boolean isSpellTrap(CardInstance c) { return c.zone() != ZoneType.MONSTER_ZONE && c.zone().isOnField(); }

    static List<CardInstance> handOrDeck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        List<CardInstance> all = new ArrayList<>(me(ctx).hand());
        all.addAll(me(ctx).deck());
        return all.stream().filter(c -> c.data.isMonster() && f.test(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Invoque Spécialement 1 de ces cartes (position au choix) et mélange le Deck si elle en vient ; renvoie la carte Invoquée ou null. */
    static CardInstance summonOne(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty() || !room(ctx)) return null;
        CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        boolean fromDeck = m.zone() == ZoneType.DECK;
        boolean done = ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
        return done ? m : null;
    }

    static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
        ctx.shuffleDeck(ctx.controller());
    }

    private static List<CardInstance> heroesInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, EHERO)).toList();
    }

    private static int heroCards(EffectContext ctx) {
        return (int) ctx.state().allCards().stream().filter(c -> faceUpOnField(c) && c.controller() == ctx.controller() && Filters.isArchetype(c, EHERO)).count();
    }

    private static boolean normalHero(CardInstance c) { return c.isNormalMonster() && Filters.isArchetype(c, EHERO); }

    private static final List<String> HERO_SPELLS = List.of("H - Heated Heart", "E - Emergency Call", "R - Righteous Justice", "O - Oversoul");

    /** Un exemplaire de chacune des 4 Magies dans votre Cimetière (liste plus courte s'il en manque). */
    private static List<CardInstance> heroSpells(EffectContext ctx) {
        return HERO_SPELLS.stream().map(n -> me(ctx).graveyard().stream().filter(c -> c.data.name().equals(n)).findFirst().orElse(null))
                .filter(java.util.Objects::nonNull).toList();
    }

    /** Coût « your monsters cannot attack this turn » (aucun n'a encore attaqué). */
    static Cost noAttacksThisTurn() {
        return Cost.of(ctx -> me(ctx).monsters().stream().allMatch(c -> c.attacksThisTurn() == 0),
                ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, Filters.controlledByYou()));
    }

    private static List<CardInstance> fairiesInHand(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean destroyedLinked(EffectContext ctx, DuelEvent e) {
        return faceUpOnField(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && ctx.cardCounter(ctx.source(), "linked") == d.uid() + 1;
    }

    /** « When that monster is destroyed, destroy this card. » (monstre retenu par le compteur « linked ») */
    private static EffectDefinition destroyedWithItsMonster() {
        return EffectDefinition.builder("monster_destroyed", TRIGGER).when(EojScriptsA::destroyedLinked)
                .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.destroy(ctx.source()); }).build();
    }

    private static CardInstance linkedMonster(EffectContext ctx) {
        int linked = ctx.cardCounter(ctx.source(), "linked");
        CardInstance m = linked > 0 ? ctx.state().card(linked - 1) : null;
        return m != null && faceUp(m) ? m : null;
    }

    private static CardInstance lostHero(EffectContext ctx) {
        List<CardInstance> left = ctx.recentEvents().stream()
                .filter(e -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE && !m.to().isOnField())
                .map(e -> ctx.state().card(((DuelEvent.CardMoved) e).uid())).filter(java.util.Objects::nonNull).distinct().toList();
        return left.stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, EHERO) && ctx.wasFaceUpWhenItLeftTheField(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller())
                .max(java.util.Comparator.comparingInt(c -> c.data.monster().level())).orElse(null);
    }

    private static List<CardInstance> destinyUpTo(EffectContext ctx, int level) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, DHERO) && c.data.monster().levelAtMost(level)).toList();
    }

    private static List<CardInstance> smallDestiny(EffectContext ctx) {
        return handOrDeck(ctx, c -> Filters.isArchetype(c, DHERO) && ctx.level(c) >= 1 && ctx.levelAtMost(c, 4));
    }

    // ------------------------------------------------------------------ cartes

    static void register(CardScriptRegistry r) {
        // Dimensional Fissure — Any monster sent to the GY is banished instead.
        add(r, SimpleScript.of(81674782L, act().build(), rule("fissure", RestrictionKind.BANISH_INSTEAD, (ctx, c) -> c.data.isMonster())));

        // Banisher of the Radiance — Any card sent to the Graveyard is banished instead.
        add(r, SimpleScript.of(94853057L, rule("banish", RestrictionKind.BANISH_INSTEAD, Filters.notSelf())));

        // Macro Cosmos — When this card resolves: You can Special Summon 1 "Helios - The Primordial Sun" from your hand or Deck.
        // While this card is face-up on the field, any card sent to the Graveyard is banished instead.
        java.util.function.Function<EffectContext, List<CardInstance>> helios = ctx -> handOrDeck(ctx, c -> Filters.hasName(c, "Helios - The Primordial Sun"));
        add(r, SimpleScript.of(30241314L, act().specialSummons().resolve(ctx -> {
            if (!room(ctx) || helios.apply(ctx).isEmpty()) return;
            List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", helios.apply(ctx), 0, 1);
            if (chosen.isEmpty()) return;
            CardInstance m = chosen.getFirst();
            boolean fromDeck = m.zone() == ZoneType.DECK;
            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
            if (fromDeck) ctx.shuffleDeck(ctx.controller());
        }).build(), rule("cosmos", RestrictionKind.BANISH_INSTEAD, Filters.notSelf())));

        // Misfortune — Select 1 face-up monster your opponent controls. Inflict damage to your opponent equal to half that
        // monster's original ATK. Your monsters cannot attack this turn. (interdiction posée à l'activation, comme EDOPro)
        add(r, SimpleScript.of(1036974L, act().inflictsDamage(DamageThreat.OPPONENT).cost(noAttacksThisTurn())
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and((ctx, c) -> ctx.originalAtk(c) > 0)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && faceUp(t)) ctx.inflictDamage(ctx.opponent(), ctx.originalAtk(t) / 2);
                }).build()));

        // H - Heated Heart — Target 1 face-up monster you control; until the end of this turn, it gains 500 ATK, and if it
        // attacks a Defense Position monster, inflict piercing battle damage to your opponent.
        add(r, SimpleScript.of(74825788L, act().target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !faceUp(t)) return;
                    ctx.modifyStatsUntil(t, 500, 0, EffectContext.Until.END_OF_TURN);
                    int life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.PIERCING, (c2, c) -> c == t && c.incarnation() == life);
                }).build()));

        // E - Emergency Call — Add 1 "Elemental HERO" monster from your Deck to your hand.
        add(r, SimpleScript.of(213326L, act().condition(ctx -> !heroesInDeck(ctx).isEmpty())
                .resolve(ctx -> search(ctx, heroesInDeck(ctx))).build()));

        // R - Righteous Justice — Destroy Spell/Trap Cards equal to the number of "Elemental HERO" cards you control.
        // (ne cible pas ; il faut assez de Magies / Pièges, comme EDOPro)
        add(r, SimpleScript.of(37318031L, act().destroysSpellTraps(ctx -> true)
                .threatensTraps((ctx, p) -> spellTraps(ctx).stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .condition(ctx -> heroCards(ctx) > 0 && spellTraps(ctx).size() >= heroCards(ctx))
                .resolve(ctx -> {
                    int n = heroCards(ctx);
                    List<CardInstance> all = spellTraps(ctx);
                    if (n > 0 && all.size() >= n) ctx.destroyAll(ctx.select("ygocraft.select.destroy", all, n, n));
                }).build()));

        // O - Oversoul — Target 1 "Elemental HERO" Normal Monster in your Graveyard; Special Summon that target.
        add(r, SimpleScript.of(63703130L, act().specialSummons().condition(EojScriptsA::room)
                .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou()).and((ctx, c) -> normalHero(c) && ctx.canBeSpecialSummoned(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));

        // Hero Flash!! — Banish "H - Heated Heart", "E - Emergency Call", "R - Righteous Justice" and "O - Oversoul" from your
        // Graveyard; Special Summon 1 "Elemental HERO" Normal Monster from your Deck. All "Elemental HERO" Normal Monsters you
        // currently control can attack your opponent directly this turn.
        java.util.function.Function<EffectContext, List<CardInstance>> flash = ctx -> me(ctx).deck().stream()
                .filter(c -> normalHero(c) && ctx.canBeSpecialSummoned(c)).toList();
        add(r, SimpleScript.of(191749L, act().specialSummons().condition(ctx -> room(ctx) && !flash.apply(ctx).isEmpty())
                .cost(Cost.of(ctx -> ctx.canBanishFromGraveyard() && heroSpells(ctx).size() == HERO_SPELLS.size(), ctx -> heroSpells(ctx).forEach(ctx::banish)))
                .resolve(ctx -> {
                    summonOne(ctx, flash.apply(ctx));
                    java.util.Map<Integer, Integer> now = new java.util.HashMap<>();
                    me(ctx).monsters().stream().filter(c -> c.isFaceUp() && normalHero(c)).forEach(c -> now.put(c.uid, c.incarnation()));
                    ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> now.getOrDefault(c.uid, -1) == c.incarnation());
                }).build()));

        // Celestial Transformation — Special Summon 1 Fairy monster from your hand. That monster's ATK is halved, also it is
        // destroyed during the End Phase.
        add(r, SimpleScript.of(28890974L, act().specialSummons().condition(ctx -> room(ctx) && !fairiesInHand(ctx).isEmpty())
                .resolve(ctx -> {
                    CardInstance m = summonOne(ctx, fairiesInHand(ctx));
                    if (m == null) return;
                    ctx.modifyStats(m, -(ctx.effectiveAtk(m) / 2), 0);
                    ctx.destroyAtEndPhaseOfTurn(m, ctx.state().turnNumber());
                }).build()));

        // Guard Penalty — Select 1 monster on the field. If it is changed to Defense Position this turn, draw 1 card.
        add(r, SimpleScript.of(48653261L, act().drawsCards().target(Targeting.exactly(1, Filters.monsterOnField()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int life = t.incarnation();
                    ctx.watchEvents(ctx.state().turnNumber(), (c2, e) -> {
                        if (!(e instanceof DuelEvent.PositionChanged p) || p.uid() != t.uid || t.incarnation() != life
                                || !p.from().isAttack() || !p.position().isDefense()) return false;
                        c2.draw(c2.controller(), 1);
                        return true;
                    });
                }).build()));

        // Grand Convergence — If you control "Macro Cosmos": Inflict 300 damage to your opponent and destroy all monsters on the field.
        add(r, SimpleScript.of(38430673L, act().inflictsDamage(DamageThreat.OPPONENT).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> me(ctx).spellTraps().stream().anyMatch(c -> c.isFaceUp() && Filters.hasName(c, "Macro Cosmos")))
                .resolve(ctx -> {
                    ctx.inflictDamage(ctx.opponent(), 300);
                    ctx.destroyAll(ctx.state().monstersOnField());
                }).build()));

        // Life Equalizer — Activate only when the difference between both players' Life Points is 8000 or more. Both players'
        // Life Points become 3000.
        add(r, SimpleScript.of(17178486L, act().condition(ctx -> Math.abs(me(ctx).lifePoints() - foe(ctx).lifePoints()) >= 8000)
                .resolve(ctx -> { for (int p = 0; p < 2; p++) ctx.setLifePoints(p, 3000); }).build()));

        // Elemental Recharge — Gain 1000 Life Points for each face-up "Elemental HERO" monster you control.
        java.util.function.ToIntFunction<EffectContext> heroes = ctx -> (int) me(ctx).monsters().stream()
                .filter(c -> c.isFaceUp() && Filters.isArchetype(c, EHERO)).count();
        add(r, SimpleScript.of(36586443L, act().recoversLp(DamageThreat.CONTROLLER).condition(ctx -> heroes.applyAsInt(ctx) > 0)
                .resolve(ctx -> { if (heroes.applyAsInt(ctx) > 0) ctx.gainLifePoints(ctx.controller(), 1000 * heroes.applyAsInt(ctx)); }).build()));

        // Destruction of Destiny — Send 3 cards from the top of your Deck to the Graveyard, and take 1000 damage for each Spell
        // or Trap Card sent to the Graveyard this way.
        add(r, SimpleScript.of(62980542L, act().inflictsDamage(DamageThreat.CONTROLLER).condition(ctx -> me(ctx).deck().size() >= 3)
                .resolve(ctx -> {
                    List<CardInstance> top = List.copyOf(me(ctx).deck().subList(0, Math.min(3, me(ctx).deck().size())));
                    ctx.sendTopOfDeckToGraveyard(ctx.controller(), 3);
                    int n = (int) top.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD && !c.data.isMonster()).count();
                    if (n > 0) ctx.inflictDamage(ctx.controller(), 1000 * n);
                }).build()));

        // Destiny Signal — When a monster you control is destroyed by battle and sent to the GY: Special Summon 1 Level 4 or
        // lower "Destiny HERO" monster from your hand or Deck.
        add(r, SimpleScript.of(35464895L, act().allowedInDamageStep().specialSummons()
                .condition(ctx -> room(ctx) && !smallDestiny(ctx).isEmpty() && ctx.recentEvents().stream().anyMatch(e -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && c.zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                }))
                .resolve(ctx -> summonOne(ctx, smallDestiny(ctx))).build()));

        // D - Time — When a face-up "Elemental HERO" monster you control leaves the field: Add 1 "Destiny HERO" monster from your
        // Deck to your hand whose Level is less than or equal to that "Elemental HERO" monster's original Level.
        add(r, SimpleScript.of(99075257L, act().allowedInDamageStep().condition(ctx -> lostHero(ctx) != null && !destinyUpTo(ctx, lostHero(ctx).data.monster().level()).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(lostHero(ctx).data.monster().level())))
                .resolve(ctx -> search(ctx, destinyUpTo(ctx, ctx.costValue()))).build()));

        // D - Shield — When an Attack Position "Destiny HERO" monster you control is targeted for an attack: Target it; change it to
        // Defense Position and equip it with this card. The equipped monster cannot be destroyed by battle.
        add(r, SimpleScript.of(62868900L, act()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared))
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attackTarget() && c.controller() == ctx.controller()
                        && c.position() == BattlePosition.FACE_UP_ATTACK && Filters.isArchetype(c, DHERO)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !faceUp(t)) return;
                    ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                    ctx.equip(ctx.source(), t, 0, 0);
                }).build(), rule("shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.equippedMonster(ctx.source()))));

        // Icarus Attack — Tribute 1 Winged Beast-Type monster, then target 2 cards on the field; destroy them.
        add(r, SimpleScript.of(53567095L, act().threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysTargets()
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(c -> ctx.race(c) == MonsterRace.WINGED_BEAST).toList(), 1, (ctx, one) -> one.forEach(ctx::tribute)))
                .target(Targeting.exactly(2, (ctx, c) -> c.zone().isOnField() && c != ctx.source()).chosenAfterCost())
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())).build()));

        // Forced Back — Negate the Normal Summon or Flip Summon of a monster and return it to its owner's hand. (Contre-Piège)
        add(r, SimpleScript.of(43340443L, act()
                .condition(ctx -> ctx.beingSummoned().stream().anyMatch(c -> ctx.normalOrFlipSummonedThisTurn(c)))
                .resolve(ctx -> List.copyOf(ctx.beingSummoned()).forEach(ctx::negateSummonToHand)).threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.NEGATED_MONSTER).build()));

        // Miraculous Descent — Target 1 of your banished Fairy monsters; Special Summon it. When this card leaves the field,
        // destroy that monster. When that monster is destroyed, destroy this card.
        add(r, SimpleScript.of(80551130L, act().specialSummons().condition(EojScriptsA::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && faceUpOnField(ctx.source()) && ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)))
                                ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }).build(),
                EffectDefinition.builder("left", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField())
                        .resolve(ctx -> {
                            int linked = ctx.previousCardCounter(ctx.source(), "linked");
                            CardInstance m = linked > 0 ? ctx.state().card(linked - 1) : null;
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(m);
                        }).build(),
                destroyedWithItsMonster()));

        // Shattered Axe — Activate this card by targeting 1 face-up monster on the field. During each of your Standby Phases: It
        // loses 500 ATK. When that target is destroyed, destroy this card. (la perte dépend de la carte : aura, comme EDOPro)
        add(r, SimpleScript.of(12117532L, act().target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            if (!ctx.isStillValidTarget(ctx.target(0)) || !faceUpOnField(ctx.source())) return;
                            ctx.setCardCounter(ctx.source(), "linked", ctx.target(0).uid + 1);
                            ctx.setCardCounter(ctx.source(), "linked_life", ctx.target(0).incarnation() + 1);
                        }).build(),
                EffectDefinition.builder("axe", TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && phaseOf(ctx, e, Phase.STANDBY, ctx.controller()) && linkedMonster(ctx) != null)
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.setCardCounter(ctx.source(), "axe", ctx.cardCounter(ctx.source(), "axe") + 1); })
                        .build(),
                EffectDefinition.builder("dull", EffectType.CONTINUOUS).scalingAura((ctx, c) -> faceUp(c) && ctx.cardCounter(ctx.source(), "linked") == c.uid + 1
                        && ctx.cardCounter(ctx.source(), "linked_life") == c.incarnation() + 1, ctx -> -500 * ctx.cardCounter(ctx.source(), "axe"), ctx -> 0).build(),
                destroyedWithItsMonster()));

        // Elemental Absorber — Remove from play 1 Monster Card in your hand to activate this card. Your opponent's monsters that
        // have the same Attribute as the monster removed by this effect cannot declare an attack.
        add(r, SimpleScript.of(94253609L, act().cost(Cost.choose("ygocraft.select.banish_from_hand", ctx -> me(ctx).hand().stream()
                        .filter(c -> c.data.isMonster()).toList(), 1, (ctx, one) -> {
                            ctx.setCardCounter(ctx.source(), "absorbed", ctx.attribute(one.getFirst()).ordinal() + 1);
                            ctx.banish(one.getFirst());
                        })).build(),
                rule("absorber", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.controller() == ctx.opponent() && c.isFaceUp()
                        && ctx.cardCounter(ctx.source(), "absorbed") > 0
                        && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.values()[ctx.cardCounter(ctx.source(), "absorbed") - 1]))));
    }
}
