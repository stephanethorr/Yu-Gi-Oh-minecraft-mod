package com.ygocraft.cards.een;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.ygocraft.cards.een.EenScripts.add;
import static com.ygocraft.cards.een.EenScriptsA.battleVictim;
import static com.ygocraft.cards.een.EenScriptsA.destroyedByBattleToGraveyard;
import static com.ygocraft.cards.een.EenScriptsA.faceUp;
import static com.ygocraft.cards.een.EenScriptsA.hasZone;
import static com.ygocraft.cards.een.EenScriptsA.me;
import static com.ygocraft.cards.een.EenScriptsA.named;
import static com.ygocraft.cards.een.EenScriptsA.summonOne;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** EEN, lot B : Monde Ténébreux, Water Dragon, Boss Rush et les Magies / Pièges à nouvelles primitives légères. */
final class EenScriptsB {
    private EenScriptsB() {}

    private static final CardFilter MY_GRAVE_MONSTER = Filters.monsterInGraveyard().and(Filters.ownedByYou());

    // shortcut: « discarded … by a card effect » = envoyée de la main par un effet (SentByEffect, convention des autres
    // extensions) ; à préciser si une carte ENVOIE un jour la main au Cimetière par effet sans défausser.
    private static EffectDefinition.Builder discarded(String key) {
        return EffectDefinition.builder(key, EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid && s.from() == ZoneType.HAND
                        && ctx.source().zone() == ZoneType.GRAVEYARD);
    }

    private static boolean byOpponent(EffectContext ctx) { return ctx.sentToGraveyardByOpponentThisTurn(ctx.source()); }

    /** Cette carte revient du Cimetière (position au choix). */
    private static boolean revive(EffectContext ctx) {
        CardInstance c = ctx.source();
        return c.zone() == ZoneType.GRAVEYARD && hasZone(ctx) && ctx.canBeSpecialSummoned(c)
                && ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    private static int freeZones(EffectContext ctx) {
        return (int) IntStream.range(0, 5).filter(me(ctx)::monsterZoneUsable).count();
    }

    private static List<CardInstance> justDestroyed(EffectContext ctx) {
        return ctx.recentEvents().stream().filter(DuelEvent.CardDestroyed.class::isInstance)
                .map(e -> ctx.state().card(((DuelEvent.CardDestroyed) e).uid()))
                .filter(c -> c != null && c.zone() == ZoneType.GRAVEYARD).toList();
    }

    private static List<CardInstance> faceUpMonsters(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
    }

    private static boolean boss(CardInstance c) { return c.data.isMonster() && (Filters.isArchetype(c, "B.E.S.") || Filters.hasName(c, "Big Core")); }

    private static List<CardInstance> bossesInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> boss(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> waterDragons(EffectContext ctx) {
        return Stream.of(me(ctx).hand(), me(ctx).deck(), me(ctx).graveyard()).flatMap(List::stream)
                .filter(c -> Filters.hasName(c, "Water Dragon")).toList();
    }

    /** 2 "Hydrogeddon" et 1 "Oxygeddon". */
    private static boolean waterMolecule(EffectContext ctx, List<CardInstance> three) {
        return three.size() == 3 && named(three, "Hydrogeddon").size() == 2 && named(three, "Oxygeddon").size() == 1;
    }

    private static boolean geddon(CardInstance c) { return Filters.hasName(c, "Hydrogeddon") || Filters.hasName(c, "Oxygeddon"); }

    private static List<CardInstance> tributableGeddons(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> geddon(c) && ctx.canBeTributed(c)).toList();
    }

    /** Le seul monstre qui vient d'être Invoqué, si c'est une Invocation Fusion de l'adversaire ; sinon null. */
    private static CardInstance opponentFusion(EffectContext ctx) {
        List<DuelEvent.Summoned> s = ctx.recentEvents().stream().filter(DuelEvent.Summoned.class::isInstance).map(DuelEvent.Summoned.class::cast).toList();
        if (s.size() != 1 || s.getFirst().type() != SummonType.FUSION) return null;
        CardInstance c = ctx.state().card(s.getFirst().uid());
        return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() ? c : null;
    }

    private static CardInstance destroyedFusion(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d)) return null;
        CardInstance f = ctx.state().card(d.uid());
        return f != null && f.zone() == ZoneType.GRAVEYARD && f.data.isMonster() && f.data.monster().frame() == MonsterFrame.FUSION ? f : null;
    }

    /** Noté avant son départ du Terrain ou, si tout le combat s'est réglé d'un coup, après. */
    private static int soldierWound(EffectContext ctx) {
        return Math.max(ctx.cardCounter(ctx.source(), "soldier_wound"), ctx.previousCardCounter(ctx.source(), "soldier_wound"));
    }

    static void register(CardScriptRegistry r) {
        // Rapid-Fire Magician — Inflict 400 damage to your opponent each time you activate a Normal Spell Card. (Après la
        // résolution, sans chaîne ; pas si l'activation est annulée.)
        add(r, SimpleScript.of(6337436L, EffectDefinition.builder("rapid_fire", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.ChainLinkAdded a) {
                CardInstance c = ctx.state().card(a.uid());
                ctx.setCardCounter(ctx.source(), "spell_link_" + a.number(), ctx.isSpellCardActivation(a) && a.player() == ctx.controller()
                        && c != null && c.data.spellType() == SpellType.NORMAL ? 1 : 0);
            } else if (e instanceof DuelEvent.ChainLinkResolved res && ctx.cardCounter(ctx.source(), "spell_link_" + res.number()) == 1) {
                ctx.setCardCounter(ctx.source(), "spell_link_" + res.number(), 0);
                if (!res.fizzled()) ctx.inflictDamage(ctx.opponent(), 400);
            }
        }).build()));

        // Chthonian Soldier — When this card is destroyed by an opponent's attacking monster and sent to the Graveyard, the Battle
        // Damage you took from this battle is also inflicted to your opponent.
        // (Les dommages précèdent la destruction : retenus sur la carte, relus après son départ du Terrain.)
        add(r, new SimpleScript(50916353L, List.of(
                EffectDefinition.builder("soldier_wound", EffectType.CONTINUOUS).onEvent(EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    if (e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller() && b.victimUid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), "soldier_wound", b.amount());
                })).build(),
                EffectDefinition.builder("soldier", EffectType.TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> destroyedByBattleToGraveyard(ctx, e) && ctx.state().turnPlayer() == ctx.opponent()   // « attacking »
                                && soldierWound(ctx) > 0)
                        .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.setCostValue(soldierWound(ctx))))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())).build())));

        // Beiige, Vanguard of Dark World — If this card is discarded to the Graveyard by a card effect: Special Summon it.
        add(r, SimpleScript.of(33731070L, discarded("vanguard").specialSummons().resolve(EenScriptsB::revive).build()));

        // Broww, Huntsman of Dark World — If this card is discarded to the Graveyard by a card effect: Draw 1 card, plus another
        // card if it was discarded from your hand by an opponent's card effect.
        add(r, SimpleScript.of(79126789L, discarded("huntsman").drawsCards()
                .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.setCostValue(byOpponent(ctx) ? 2 : 1)))
                .resolve(ctx -> ctx.draw(ctx.controller(), ctx.costValue())).build()));

        // Brron, Mad King of Dark World — When this card inflicts battle damage to your opponent: You can discard 1 card.
        add(r, SimpleScript.of(6214884L, EffectDefinition.builder("mad_king", EffectType.TRIGGER).optional().canMissTiming().makesDiscard()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                .condition(ctx -> !me(ctx).hand().isEmpty())
                .resolve(ctx -> {
                    if (!me(ctx).hand().isEmpty()) ctx.select("ygocraft.select.discard_one", me(ctx).hand(), 1, 1).forEach(ctx::discard);
                }).build()));

        // Sillva, Warlord of Dark World — … Special Summon it from the Graveyard, then, if it was discarded from your hand by an
        // opponent's card effect, your opponent returns exactly 2 cards from their hand to the bottom of their Deck, in any order.
        add(r, SimpleScript.of(32619583L, discarded("warlord").specialSummons()
                .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.setCostValue(byOpponent(ctx) ? 2 : 0)))
                .resolve(ctx -> {
                    if (!revive(ctx) || ctx.costValue() < 2) return;
                    ctx.then();
                    ctx.andThen(c2 -> {
                        List<CardInstance> hand = c2.state().player(c2.opponent()).hand();
                        if (hand.size() >= 2) c2.select(c2.opponent(), "ygocraft.select.deck_bottom", hand, 2, 2).forEach(c2::sendToDeckBottom);
                    });
                }).build()));

        // Goldd, Wu-Lord of Dark World — … If it was discarded from your hand by an opponent's card effect, you can target up to 2
        // cards your opponent controls; Special Summon this card from the Graveyard, then destroy those targets (if any).
        add(r, SimpleScript.of(78004197L, discarded("wu_lord").specialSummons().destroysTargets()
                .threatensMonsters((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.data.isMonster()))
                .threatensTraps((ctx, p) -> p == ctx.opponent() && ctx.targets().stream().anyMatch(c -> c.data.isTrap()))
                .destroysSpellTraps(ctx -> ctx.targets().stream().anyMatch(c -> !c.data.isMonster()))
                .target(new Targeting(0, 2, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent() && byOpponent(ctx)))
                .resolve(ctx -> {
                    List<CardInstance> doomed = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (!revive(ctx) || doomed.isEmpty()) return;
                    ctx.then();
                    ctx.destroyAll(doomed);
                }).build()));

        // Gateway to Dark World — Target 1 "Dark World" monster in your Graveyard; Special Summon that target. You cannot Summon
        // other monsters the turn you activate this card (but you can Set).
        add(r, SimpleScript.of(93431518L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> hasZone(ctx) && !ctx.hasSummonedThisTurn(ctx.controller()))
                .target(Targeting.exactly(1, MY_GRAVE_MONSTER.and((ctx, c) -> Filters.isArchetype(c, "Dark World") && ctx.canBeSpecialSummoned(c))))
                .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SUMMON, (c2, c) -> false)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) summonOne(ctx, ctx.targets()); }).build()));

        // Water Dragon — Must be Special Summoned with "Bonding - H2O". The ATK of FIRE monsters and Pyro monsters on the field
        // becomes 0. When this card is destroyed and sent to the GY: You can target 2 "Hydrogeddon" and 1 "Oxygeddon" in your GY;
        // Special Summon them.
        add(r, new SimpleScript(85066822L, List.of(
                EffectDefinition.builder("nomi", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("quench", EffectType.CONTINUOUS).restriction(RestrictionKind.ATK_BECOMES_ZERO,
                        (ctx, c) -> faceUp(c) && (ctx.hasAttribute(c, Attribute.FIRE) || ctx.race(c) == MonsterRace.PYRO)).build(),
                EffectDefinition.builder("electrolysis", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> freeZones(ctx) >= 3)
                        .target(Targeting.exactly(3, MY_GRAVE_MONSTER.and((ctx, c) -> geddon(c) && ctx.canBeSpecialSummoned(c)))
                                .withSetRule(EenScriptsB::waterMolecule))
                        .resolve(ctx -> {
                            List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            if (back.isEmpty() || freeZones(ctx) < back.size()) return;
                            List<BattlePosition> pos = back.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < back.size(); i++) ctx.specialSummon(back.get(i), ctx.controller(), pos.get(i));
                        }).build())));

        // Bonding - H2O — Tribute 2 "Hydrogeddon" and 1 "Oxygeddon"; Special Summon 1 "Water Dragon" from your hand, Deck, or GY.
        add(r, SimpleScript.of(45898858L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !waterDragons(ctx).isEmpty())
                .cost(Cost.chooseSet("ygocraft.select.tribute", EenScriptsB::tributableGeddons, 3,
                        ctx -> named(tributableGeddons(ctx), "Hydrogeddon").size() >= 2 && !named(tributableGeddons(ctx), "Oxygeddon").isEmpty(),
                        EenScriptsB::waterMolecule, (ctx, three) -> three.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    List<CardInstance> dragons = waterDragons(ctx).stream().filter(ctx::canBeSpecialSummonedProperly).toList();
                    if (dragons.isEmpty() || !hasZone(ctx)) return;
                    CardInstance d = ctx.select("ygocraft.select.special_summon", dragons, 1, 1).getFirst();
                    boolean fromDeck = d.zone() == ZoneType.DECK;
                    ctx.specialSummonProperly(d, ctx.controller(), ctx.choosePosition(d));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Level Modulation — Your opponent draws 2 cards. Special Summon 1 "LV" monster from your Graveyard, ignoring the Summoning
        // conditions. It cannot attack, nor activate or apply its effect this turn. (Cible, comme EDOPro.)
        add(r, SimpleScript.of(61850482L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards().specialSummons()
                .condition(ctx -> hasZone(ctx) && ctx.state().player(ctx.opponent()).deck().size() >= 2)
                .target(Targeting.exactly(1, MY_GRAVE_MONSTER.and((ctx, c) -> Filters.isArchetype(c, " LV") && ctx.canBeSpecialSummonedProperly(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    boolean summon = ctx.isStillValidTarget(t) && hasZone(ctx);
                    BattlePosition pos = summon ? ctx.choosePosition(t) : null;
                    ctx.draw(ctx.opponent(), 2);
                    if (!summon || !ctx.specialSummonProperly(t, ctx.controller(), pos)) return;
                    int inc = t.incarnation();
                    CardFilter it = (c2, c) -> c == t && c.incarnation() == inc;
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, it);
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, it);
                    ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, it);
                }).build()));

        // Armed Changer — Send 1 Equip Spell Card from your hand to the Graveyard to activate this card. If the equipped monster
        // destroys a monster by battle, the controller of this card can add 1 monster with ATK equal to or less than the equipped
        // monster from their Graveyard to their hand.
        add(r, new SimpleScript(90374791L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.equip_to_send", ctx -> me(ctx).hand().stream()
                                .filter(c -> c != ctx.source() && c.data.spellType() == SpellType.EQUIP).toList(), 1, (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                EffectDefinition.builder("changer", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> ctx.equippedMonster(ctx.source()) != null && battleVictim(ctx, ctx.equippedMonster(ctx.source()), e) != null)
                        .target(Targeting.exactly(1, MY_GRAVE_MONSTER.and((ctx, c) -> ctx.equippedMonster(ctx.source()) != null
                                && c.data.monster().atk() <= ctx.effectiveAtk(ctx.equippedMonster(ctx.source())))))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build())));

        // Branch! — When a Fusion Monster(s) on the field is destroyed by battle or card effect and sent to the Graveyard: You can
        // target 1 of the Fusion Materials in your Graveyard that was used for its Fusion Summon; Special Summon it.
        add(r, new SimpleScript(30548775L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("branch", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> faceUpSpellTrap(ctx.source()) && destroyedFusion(ctx, e) != null)
                        .condition(EenScriptsA::hasZone)
                        .target(Targeting.exactly(1, MY_GRAVE_MONSTER.and((ctx, c) -> ctx.canBeSpecialSummoned(c)
                                && ctx.recentEvents().stream().map(e -> destroyedFusion(ctx, e)).anyMatch(f -> f != null && ctx.wasFusionMaterialOf(c, f)))))
                        .resolve(ctx -> {
                            if (faceUpSpellTrap(ctx.source()) && ctx.isStillValidTarget(ctx.target(0))) summonOne(ctx, ctx.targets());
                        }).build())));

        // Boss Rush — You cannot Normal Summon or Set. During the End Phase of the turn that a "B.E.S." monster or a "Big Core" is
        // destroyed and sent to the Graveyard, you can Special Summon 1 "B.E.S." monster or 1 "Big Core" from your Deck. (Monstre
        // que vous contrôliez, et activation impossible après une Invocation / Pose Normale, comme EDOPro.)
        add(r, new SimpleScript(66947414L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).condition(ctx -> !me(ctx).normalSummonUsed()).build(),
                EffectDefinition.builder("no_summon", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_OR_SET, (ctx, c) -> false).build(),
                EffectDefinition.builder("boss_rush", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> faceUpSpellTrap(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().allCards().stream().anyMatch(c -> c.zone() == ZoneType.GRAVEYARD && boss(c)
                                        && ctx.destroyedOnFieldThisTurn(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller()))
                        .condition(ctx -> hasZone(ctx) && !bossesInDeck(ctx).isEmpty())
                        .resolve(ctx -> { if (faceUpSpellTrap(ctx.source())) summonOne(ctx, bossesInDeck(ctx)); }).build())));

        // Hero Barrier — Negate 1 attack from an opponent's monster. You must control a face-up "Elemental HERO" monster to resolve
        // this effect. (Tour adverse, avant la Main Phase 2 ; sans attaque en cours, la prochaine du tour est annulée.)
        add(r, SimpleScript.of(44676200L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.state().phase().compareTo(Phase.MAIN2) < 0 && controlsHero(ctx))
                .resolve(ctx -> {
                    if (!controlsHero(ctx)) return;
                    if (ctx.attacker() != null) ctx.negateAttack();
                    else ctx.negateNextAttackThisTurn();
                }).build()));

        // Chthonian Blast — When a face-up monster you control is destroyed and sent to the Graveyard: Destroy the 1 face-up monster
        // on the field that has the lowest ATK (your choice, if tied), and if you do, inflict damage to both players equal to half
        // of that monster's ATK.
        add(r, SimpleScript.of(18271561L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .threatensMonsters((ctx, p) -> !faceUpMonsters(ctx).isEmpty()).inflictsDamage(DamageThreat.BOTH)
                .condition(ctx -> !faceUpMonsters(ctx).isEmpty() && justDestroyed(ctx).stream().anyMatch(c -> c.data.isMonster()
                        && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller()))
                .resolve(ctx -> {
                    List<CardInstance> all = faceUpMonsters(ctx);
                    if (all.isEmpty()) return;
                    int lowest = all.stream().mapToInt(ctx::effectiveAtk).min().orElseThrow();
                    List<CardInstance> tied = all.stream().filter(c -> ctx.effectiveAtk(c) == lowest).toList();
                    CardInstance t = tied.size() == 1 ? tied.getFirst() : ctx.select("ygocraft.select.destroy", tied, 1, 1).getFirst();
                    if (ctx.destroy(t)) for (int p = 0; p < 2; p++) ctx.inflictDamage(p, lowest / 2);
                }).build()));

        // Roll Out! — Target 1 Union monster in your Graveyard; equip that target to a monster you control that would be an
        // appropriate target for that Union monster's effect.
        add(r, SimpleScript.of(91597389L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> me(ctx).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, MY_GRAVE_MONSTER.and((ctx, c) -> c.data.monster().has(MonsterAbility.UNION) && !holders(ctx, c).isEmpty())))
                .resolve(ctx -> {
                    CardInstance u = ctx.target(0);
                    if (!ctx.isStillValidTarget(u) || holders(ctx, u).isEmpty()) return;
                    ctx.unionEquip(u, ctx.select("ygocraft.select.union_holder", holders(ctx, u), 1, 1).getFirst());
                }).build()));

        // Chthonian Polymer — Activate only when your opponent Fusion Summons a Fusion Monster. Tribute 1 monster to take control of
        // that Fusion Monster.
        add(r, SimpleScript.of(72287557L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.controlCanChange() && opponentFusion(ctx) != null)
                .target(Targeting.exactly(1, (ctx, c) -> c == opponentFusion(ctx)))
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters(), 1, (ctx, one) -> one.forEach(ctx::tribute)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.giveControl(ctx.target(0), ctx.controller()); }).build()));
    }

    private static boolean faceUpSpellTrap(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean controlsHero(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, "Elemental HERO"));
    }

    private static List<CardInstance> holders(EffectContext ctx, CardInstance union) {
        return me(ctx).monsters().stream().filter(c -> ctx.unionAccepts(union, c)).toList();
    }
}
