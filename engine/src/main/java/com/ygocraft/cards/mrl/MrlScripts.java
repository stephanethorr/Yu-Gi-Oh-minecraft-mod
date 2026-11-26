package com.ygocraft.cards.mrl;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts de Spell Ruler / Magic Ruler (MRL). Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 *
 * <p>Lot A : Terrains d'Attribut (Gaia Power…), Ookazi, Upstart Goblin, Mystical Space Typhoon, Giant Trunade,
 * Final Destiny, monstres « recruteurs » (Mystic Tomato, Shining Angel, Giant Rat, Mother Grizzly,
 * Flying Kamakiri #1).</p>
 */
public final class MrlScripts {
    private MrlScripts() {}

    /** IDs des cartes à effet de MRL déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
        registerBatchB(r);
    }

    /**
     * Lot B : Magies d'Équipement (Black Pendant, Horn of the Unicorn, Malevolent Nuzzler, Horn of Light, Axe of
     * Despair), UFO Turtle, Rush Recklessly, The Reliable Guardian, Snake Fang, Confiscation, Delinquent Duo,
     * The Forceful Sentry, Darkness Approaches, Eternal Rest, Chorus of Sanctuary, Messenger of Peace, Senju of the
     * Thousand Hands, Sonic Bird, Flash Assailant, Maha Vailo, Boar Soldier.
     */
    static void registerBatchB(CardScriptRegistry r) {
        // Black Pendant : +500 ATK. When this card is sent from the field to the GY: Inflict 500 damage to your opponent.
        add(r, new SimpleScript(65169794L, List.of(equipActivation(Filters.faceUpMonster(), 500, 0),
                EffectDefinition.builder("burn", EffectType.TRIGGER).when(MrlScripts::sentFromFieldToGraveyard)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build())));
        // Horn of the Unicorn : +700 ATK/DEF. When this card is sent from the field to the GY: Return it to the top of the Deck.
        add(r, new SimpleScript(64047146L, List.of(equipActivation(Filters.faceUpMonster(), 700, 700),
                EffectDefinition.builder("return", EffectType.TRIGGER).when(MrlScripts::sentFromFieldToGraveyard)
                        .resolve(MrlScripts::backOnTop).build())));
        // Malevolent Nuzzler : +700 ATK. When sent from the field to the GY: You can pay 500 LP; place this card on top of your Deck.
        add(r, new SimpleScript(99597615L, List.of(equipActivation(Filters.faceUpMonster(), 700, 0),
                EffectDefinition.builder("return", EffectType.TRIGGER).optional().when(MrlScripts::sentFromFieldToGraveyard)
                        .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > 500, ctx -> ctx.payLifePoints(500)))
                        .resolve(MrlScripts::backOnTop).build())));
        // Horn of Light : +800 DEF. When sent from the field to the GY, if you pay 500 LP, this card returns to the top of your Deck.
        add(r, new SimpleScript(38552107L, List.of(equipActivation(Filters.faceUpMonster(), 0, 800),
                EffectDefinition.builder("return", EffectType.TRIGGER).optional().when(MrlScripts::sentFromFieldToGraveyard)
                        .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > 500, ctx -> ctx.payLifePoints(500)))
                        .resolve(MrlScripts::backOnTop).build())));
        // Axe of Despair : +1000 ATK. When sent from the field to the GY: You can Tribute 1 monster; place this card on top of your Deck.
        add(r, new SimpleScript(40619825L, List.of(equipActivation(Filters.faceUpMonster(), 1000, 0),
                EffectDefinition.builder("return", EffectType.TRIGGER).optional().when(MrlScripts::sentFromFieldToGraveyard)
                        .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                        .resolve(MrlScripts::backOnTop).build())));
        // UFO Turtle : recruteur FIRE.
        add(r, recruiter(60806437L, Attribute.FIRE));
        // Rush Recklessly : Target 1 face-up monster on the field; it gains 700 ATK until the end of this turn.
        add(r, spell(70046172L, Condition.ALWAYS, Targeting.exactly(1, Filters.faceUpMonster()), ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                ctx.modifyStatsUntil(ctx.target(0), 700, 0, EffectContext.Until.END_OF_TURN);
        }));
        // The Reliable Guardian : Increase 1 face-up monster's DEF by 700 points until the end of this turn.
        add(r, spell(16430187L, Condition.ALWAYS, Targeting.exactly(1, Filters.faceUpMonster()), ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                ctx.modifyStatsUntil(ctx.target(0), 0, 700, EffectContext.Until.END_OF_TURN);
        }));
        // Snake Fang (Piège) : Decrease 1 selected monster's DEF by 500 points during the turn this card is activated.
        add(r, spell(596051L, Condition.ALWAYS, Targeting.exactly(1, Filters.faceUpMonster()), ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                ctx.modifyStatsUntil(ctx.target(0), 0, -500, EffectContext.Until.END_OF_TURN);
        }));
        // Confiscation : Pay 1000 LP. Look at your opponent's hand, select 1 card in it and discard that card.
        add(r, SimpleScript.of(17375316L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !opponentHand(ctx).isEmpty())
                .cost(payLp(1000))
                .resolve(ctx -> {
                    List<CardInstance> hand = opponentHand(ctx);
                    if (hand.isEmpty()) return;
                    ctx.selectRevealed("ygocraft.select.discard_opponent", hand, 1, 1).forEach(ctx::sendToGraveyard);
                }).build()));
        // Delinquent Duo : Pay 1000 LP; your opponent discards 1 random card, and if they have any other cards, discard 1 more of their choice.
        add(r, SimpleScript.of(44763025L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !opponentHand(ctx).isEmpty())
                .cost(payLp(1000))
                .resolve(ctx -> {
                    // tirage au hasard d'abord (sans modifier le duel), puis le choix de l'adversaire parmi les autres cartes
                    List<CardInstance> hand = opponentHand(ctx);
                    if (hand.isEmpty()) return;
                    CardInstance random = hand.get(ctx.randomIndex(hand.size()));
                    List<CardInstance> rest = hand.stream().filter(c -> c != random).toList();
                    List<CardInstance> chosen = rest.isEmpty() ? List.of()
                            : ctx.select(ctx.opponent(), "ygocraft.select.discard", rest, 1, 1);
                    ctx.sendToGraveyard(random);
                    chosen.forEach(ctx::sendToGraveyard);
                }).build()));
        // The Forceful Sentry : Look at your opponent's hand. Select 1 card among them and return it to the Deck. Shuffle.
        add(r, spell(42829885L, ctx -> !opponentHand(ctx).isEmpty(), Targeting.NONE, ctx -> {
            List<CardInstance> hand = opponentHand(ctx);
            if (hand.isEmpty()) return;
            ctx.selectRevealed("ygocraft.select.deck_return", hand, 1, 1).forEach(ctx::sendToDeckTop);
            ctx.shuffleDeck(ctx.opponent());
        }));
        // Darkness Approaches : Discard 2 cards. Select 1 face-up monster and change it to face-down Defense Position.
        add(r, SimpleScript.of(80168720L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", MrlScripts::otherCardsInHand, 2,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                        ctx.changePosition(ctx.target(0), BattlePosition.FACE_DOWN_DEFENSE);
                }).build()));
        // Eternal Rest : Destroy all monsters equipped with Equip Cards.
        add(r, spell(95051344L, ctx -> !equippedMonsters(ctx).isEmpty(), Targeting.NONE,
                ctx -> equippedMonsters(ctx).forEach(ctx::destroy)));
        // Chorus of Sanctuary : Increase the DEF of all Defense Position monsters by 500 points.
        add(r, new SimpleScript(81380218L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("aura", EffectType.CONTINUOUS)
                        .aura(new StatAura(Filters.monsterOnField().and(Filters.defensePosition()), 0, 500)).build())));
        // Messenger of Peace : Monsters with 1500 or more ATK cannot declare an attack. Once per turn, during your Standby
        // Phase, pay 100 LP or destroy this card.
        add(r, new SimpleScript(44656491L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("peace", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK,
                                (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && ctx.effectiveAtk(c) >= 1500).build(),
                EffectDefinition.builder("upkeep", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone().isOnField() && ctx.source().isFaceUp())
                        .resolve(ctx -> {
                            boolean canPay = ctx.state().player(ctx.controller()).lifePoints() > 100;
                            int choice = canPay ? ctx.chooseOption(ctx.controller(), "ygocraft.select.upkeep",
                                    List.of("ygocraft.option.pay_100", "ygocraft.option.destroy_card")) : 1;
                            if (choice == 0) ctx.payLifePoints(100);
                            else ctx.destroy(ctx.source());
                        }).build())));
        // Senju of the Thousand Hands / Sonic Bird : When this card is Normal or Flip Summoned: You can add 1 Ritual
        // Monster / Ritual Spell from your Deck to your hand.
        add(r, searcherOnSummon(23401839L, c -> c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.RITUAL));
        add(r, searcherOnSummon(57617178L, c -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.RITUAL));
        // Flash Assailant : Decrease the ATK and DEF of this card by 400 points for each card in your hand.
        add(r, SimpleScript.of(96890582L, EffectDefinition.builder("hand", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> -400 * ctx.state().player(ctx.controller()).hand().size(),
                        ctx -> -400 * ctx.state().player(ctx.controller()).hand().size()).build()));
        // Maha Vailo : This card gains 500 ATK for each Equip Card equipped to this card.
        add(r, SimpleScript.of(93013676L, EffectDefinition.builder("equips", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> 500 * equipCount(ctx, ctx.source()), ctx -> 0).build()));
        // Boar Soldier : If this card is Normal Summoned, destroy this card. If your opponent controls 1 or more monsters,
        // decrease the ATK of this card by 1000 points.
        add(r, new SimpleScript(21340051L, List.of(
                EffectDefinition.builder("self_destruct", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.destroy(ctx.source()); }).build(),
                EffectDefinition.builder("weak", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> ctx.state().player(ctx.opponent()).monsters().isEmpty() ? 0 : -1000, ctx -> 0).build())));
    }

    static void registerBatchA(CardScriptRegistry r) {
        // --- Terrains : « All <Attribut> monsters gain 500 ATK and lose 400 DEF. » --------------------------------
        add(r, attributeField(56594520L, Attribute.EARTH));   // Gaia Power
        add(r, attributeField(82999629L, Attribute.WATER));   // Umiiruka
        add(r, attributeField(19384334L, Attribute.FIRE));    // Molten Destruction
        add(r, attributeField(45778932L, Attribute.WIND));    // Rising Air Current
        add(r, attributeField(81777047L, Attribute.LIGHT));   // Luminous Spark
        add(r, attributeField(18161786L, Attribute.DARK));    // Mystic Plasma Zone

        // Ookazi : Inflict 800 damage to your opponent.
        add(r, spell(19523799L, Condition.ALWAYS, Targeting.NONE, ctx -> ctx.inflictDamage(ctx.opponent(), 800)));
        // Upstart Goblin : Draw 1 card, then your opponent gains 1000 LP.
        add(r, spell(70368879L, ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty(), Targeting.NONE, ctx -> {
            ctx.draw(ctx.controller(), 1);
            ctx.gainLifePoints(ctx.opponent(), 1000);
        }));
        // Mystical Space Typhoon : Target 1 Spell/Trap on the field; destroy that target. (Magie Jeu-Rapide)
        add(r, SimpleScript.of(5318639L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.notSelf())))
                .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
        // Giant Trunade : Return all Spell and Trap Cards on the field to the hand. (pas elle-même : elle se résout)
        add(r, spell(42703248L, ctx -> allSpellTraps(ctx).stream().anyMatch(c -> c != ctx.source()), Targeting.NONE,
                ctx -> allSpellTraps(ctx).stream().filter(c -> c != ctx.source()).forEach(ctx::returnToHand)));
        // Final Destiny : Discard 5 cards from your hand. Destroy all cards on the field.
        add(r, SimpleScript.of(18591904L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", MrlScripts::otherCardsInHand, 5,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .threatensTraps((ctx, p) -> allSpellTraps(ctx).stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> {
                    List<CardInstance> all = new ArrayList<>(ctx.state().monstersOnField());
                    all.addAll(allSpellTraps(ctx));
                    all.stream().filter(c -> c != ctx.source()).forEach(ctx::destroy);
                }).build()));

        // --- « When this card is destroyed by battle and sent to the GY: You can Special Summon 1 <Attribut> monster
        //       with 1500 or less ATK from your Deck, in face-up Attack Position. » ----------------------------------
        add(r, recruiter(83011277L, Attribute.DARK));    // Mystic Tomato
        add(r, recruiter(95956346L, Attribute.LIGHT));   // Shining Angel
        add(r, recruiter(97017120L, Attribute.EARTH));   // Giant Rat
        add(r, recruiter(57839750L, Attribute.WATER));   // Mother Grizzly
        add(r, recruiter(84834865L, Attribute.WIND));    // Flying Kamakiri #1
    }

    // =============================================================================================== aides

    private static SimpleScript attributeField(long id, Attribute attribute) {
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("aura", EffectType.CONTINUOUS)
                        .aura(new StatAura(Filters.faceUpMonster().and(Filters.attribute(attribute)), 500, -400)).build()));
    }

    /** Recruteur : déclencheur optionnel quand il est détruit au combat et envoyé au Cimetière. */
    static SimpleScript recruiter(long id, Attribute attribute) {
        return SimpleScript.of(id, EffectDefinition.builder("recruit", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !recruits(ctx, attribute).isEmpty()   // « and sent to the GY »
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> options = recruits(ctx, attribute);
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance chosen = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(chosen, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    private static List<CardInstance> recruits(EffectContext ctx, Attribute attribute) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().attribute() == attribute)
                .filter(c -> c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1500)
                .filter(ctx::canBeSpecialSummoned).toList();
    }

    /** Activation d'une Magie d'Équipement : cible 1 monstre, s'équipe et donne le bonus. */
    private static EffectDefinition equipActivation(EffectParts.CardFilter target, int atk, int def) {
        return EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, target))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, atk, def);
                }).build();
    }

    /** « When this card is sent from the field to the GY » */
    private static boolean sentFromFieldToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    /** Remet cette carte (encore au Cimetière) sur le dessus du Deck. */
    private static void backOnTop(EffectContext ctx) {
        if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.sendToDeckTop(ctx.source());
    }

    private static EffectParts.Cost payLp(int amount) {
        return EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > amount, ctx -> ctx.payLifePoints(amount));
    }

    private static List<CardInstance> opponentHand(EffectContext ctx) { return ctx.state().player(ctx.opponent()).hand(); }

    /** Magies d'Équipement face recto sur le Terrain équipées à {@code monster}. */
    private static int equipCount(EffectContext ctx, CardInstance monster) {
        int n = 0;
        for (CardInstance c : allSpellTraps(ctx))
            if (c.isFaceUp() && ctx.equippedMonster(c) == monster) n++;
        return n;
    }

    private static List<CardInstance> equippedMonsters(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(m -> equipCount(ctx, m) > 0).toList();
    }

    /** « When this card is Normal or Flip Summoned: You can add 1 <carte> from your Deck to your hand. » */
    private static SimpleScript searcherOnSummon(long id, java.util.function.Predicate<CardInstance> wanted) {
        return SimpleScript.of(id, EffectDefinition.builder("search", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE
                        || s.type() == com.ygocraft.engine.summon.SummonType.FLIP))
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(wanted))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(wanted).toList();
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    private static List<CardInstance> otherCardsInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList();
    }

    private static List<CardInstance> allSpellTraps(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(ctx.state().player(0).spellTraps());
        out.addAll(ctx.state().player(1).spellTraps());
        return out;
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }

    private static SimpleScript spell(long id, Condition cond, Targeting targeting, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(cond).target(targeting).resolve(res).build());
    }
}
