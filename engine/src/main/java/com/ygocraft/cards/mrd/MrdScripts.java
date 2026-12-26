package com.ygocraft.cards.mrd;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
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
 * Scripts de Metal Raiders (MRD). Les 15 Fusions n'ont pas besoin de script (matériels nommés dans les données).
 * Écrit par lots (voir docs/ROADMAP.md, étape 20) ; une carte n'est scriptée que si TOUT son texte est géré.
 *
 * <p>Lot A : attaquants directs, monstres « Attribut +500 / Attribut -400 », Tremendous Fire, Heavy Storm,
 * Block Attack, Soul Release, Magician of Faith, Mask of Darkness, Princess of Tsurugi, Mirror Force.</p>
 */
public final class MrdScripts {
    private MrdScripts() {}

    /** IDs des cartes à effet de MRD déjà scriptées (pour les tests et le suivi des lots). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
        registerBatchB(r);
        registerBatchC(r);
        registerBatchD(r);
        registerBatchE(r);
        registerBatchF(r);
    }

    /** Lot A. */
    private static void registerBatchA(CardScriptRegistry r) {
        // --- « This monster can/may attack your opponent's Life Points directly. » ---------------------------
        for (long id : new long[]{98049915L /* Mystic Lamp */, 12472242L /* Leghul */, 58861941L /* Ooguchi */,
                32809211L /* Jinzo #7 */, 21347810L /* Rainbow Flower */, 5901497L /* Queen's Double */})
            add(r, SimpleScript.of(id, EffectDefinition.builder("direct", EffectType.CONTINUOUS)
                    .restriction(EffectParts.RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build()));

        // --- « All X monsters on the field gain 500 ATK, all Y monsters lose 400 ATK » (face recto) ----------
        add(r, attributeAuras(67629977L, Attribute.LIGHT, Attribute.DARK));    // Hoshiningen
        add(r, attributeAuras(8201910L, Attribute.WATER, Attribute.FIRE));     // Star Boy
        add(r, attributeAuras(7489323L, Attribute.EARTH, Attribute.WIND));     // Milus Radiant
        add(r, attributeAuras(68658728L, Attribute.FIRE, Attribute.WATER));    // Little Chimera
        add(r, attributeAuras(28470714L, Attribute.WIND, Attribute.EARTH));    // Bladefly
        add(r, attributeAuras(80741828L, Attribute.DARK, Attribute.LIGHT));    // Witch's Apprentice

        // --- Magies ---------------------------------------------------------------------------------------------
        // Tremendous Fire : Inflict 1000 damage to your opponent and 500 damage to yourself.
        add(r, spell(46918794L, Condition.ALWAYS, Targeting.NONE, ctx -> {
            ctx.inflictDamage(ctx.opponent(), 1000);
            ctx.inflictDamage(ctx.controller(), 500);
        }).inflictsDamage("activate", com.ygocraft.engine.effect.EffectParts.DamageThreat.BOTH));
        // Heavy Storm : Destroy all Spell and Trap Cards on the field.
        add(r, SimpleScript.of(19613556L, EffectDefinition.builder("activate", CARD_ACTIVATION)   // activable même seule sur le Terrain
                .threatensTraps((ctx, p) -> allSpellTraps(ctx).stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .destroysSpellTraps(ctx -> allSpellTraps(ctx).stream().anyMatch(c -> c != ctx.source()))
                .resolve(ctx -> allSpellTraps(ctx).forEach(ctx::destroy)).build()));
        // Block Attack : Target 1 face-up Attack Position monster your opponent controls ; change it to face-up Defense Position.
        add(r, spell(25880422L, Condition.ALWAYS,
                Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())
                        .and((ctx, c) -> c.position() == BattlePosition.FACE_UP_ATTACK)),
                ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.position() == BattlePosition.FACE_UP_ATTACK)
                        ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                }));
        // Soul Release : Target up to 5 cards in any GY(s) ; banish them. (Spirit Elimination : monstres du Terrain à la place)
        add(r, spell(5758500L, Condition.ALWAYS, Targeting.upTo(5, Filters.cardInGraveyard().and((ctx, c) -> !c.data.isMonster())
                        .or(Filters.monsterInGraveyardOrSubstitute())),
                ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(ctx::banish)));

        // --- FLIP -------------------------------------------------------------------------------------------------
        // Magician of Faith — FLIP: Target 1 Spell in your GY ; add that target to your hand.
        add(r, flip(31560081L, Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou())
                .and((ctx, c) -> c.data.isSpell())), ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
        }));
        // Mask of Darkness — FLIP: Target 1 Trap in your GY ; add that target to your hand.
        add(r, flip(28933734L, Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou())
                .and((ctx, c) -> c.data.isTrap())), ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
        }));
        // Princess of Tsurugi — FLIP: Inflict 500 damage to your opponent for each Spell and Trap on their field.
        add(r, flip(51371017L, Targeting.NONE,
                ctx -> ctx.inflictDamage(ctx.opponent(), 500 * ctx.state().player(ctx.opponent()).spellTraps().size())).inflictsDamage("flip", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));

        // --- Pièges -------------------------------------------------------------------------------------------------
        // Mirror Force : When an opponent's monster declares an attack: Destroy all your opponent's Attack Position monsters.
        add(r, SimpleScript.of(44095762L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(MrdScripts::opponentJustAttacked)
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream()
                        .filter(m -> m.position() != null && m.position().isAttack()).toList()
                        .forEach(ctx::destroy))
                .threatensMonsters(MonsterThreat.ANY_MONSTER).build()));
    }

    /**
     * Lot B : effets déclenchés (« Quand… / Si… ») — dommages de combat infligés, envoi au Cimetière, changement de
     * position.
     */
    public static void registerBatchB(CardScriptRegistry r) {
        // White Magical Hat : When this card inflicts Battle Damage to your opponent: they discard 1 random card.
        add(r, trigger(15150365L, MrdScripts::inflictsBattleDamage, ctx -> ctx.discardRandom(ctx.opponent(), 1)).makesDiscard("trigger"));
        // Masked Sorcerer : When this card inflicts Battle Damage to your opponent: draw 1 card.
        add(r, trigger(10189126L, MrdScripts::inflictsBattleDamage, ctx -> ctx.draw(ctx.controller(), 1)).drawsCards("trigger"));
        // The Bistro Butcher : When this card inflicts Battle Damage to your opponent: your opponent draws 2 cards.
        add(r, trigger(71107816L, MrdScripts::inflictsBattleDamage, ctx -> ctx.draw(ctx.opponent(), 2)).drawsCards("trigger"));
        // Robbin' Goblin (Piège Continu) : Each time a monster you control inflicts Battle Damage to your opponent,
        // your opponent discards 1 random card.
        add(r, new SimpleScript(88279736L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("goblin", EffectType.TRIGGER).makesDiscard()
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && e instanceof DuelEvent.BattleDamage b && b.player() == ctx.opponent() && b.sourceUid() >= 0
                                && ctx.state().card(b.sourceUid()) != null && ctx.state().card(b.sourceUid()).controller() == ctx.controller())
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build())));

        // Sangan : If this card is sent from the field to the GY: Add 1 monster with 1500 or less ATK from your Deck to
        // your hand, but you cannot activate cards, or the effects of cards, with that name for the rest of this turn.
        // (« You can only use this effect of 'Sangan' once per turn » : OPT dur)
        add(r, SimpleScript.of(26202165L, EffectDefinition.builder("trigger", EffectType.TRIGGER).hardOncePerTurn()
                .when(MrdScripts::sentFromFieldToGraveyard).resolve(ctx -> searchMonster(ctx, true)).build()));
        // Witch of the Black Forest : … with 1500 or less DEF …
        add(r, SimpleScript.of(78010363L, EffectDefinition.builder("trigger", EffectType.TRIGGER).hardOncePerTurn()
                .when(MrdScripts::sentFromFieldToGraveyard).resolve(ctx -> searchMonster(ctx, false)).build()));
        // The Unhappy Maiden : When this card is sent to the GY as a result of battle, the Battle Phase ends immediately.
        add(r, trigger(51275027L, (ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle()
                        && ctx.source().zone() == ZoneType.GRAVEYARD,                       // bannie au lieu d'envoyée : rien
                EffectContext::endBattlePhase));
        // The Immortal of Thunder — FLIP: gain 3000 LP. When this card is sent from the field to the GY: lose 5000 LP.
        add(r, new SimpleScript(84926738L, List.of(
                EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 3000)).build(),
                EffectDefinition.builder("leave", EffectType.TRIGGER).when(MrdScripts::sentFromFieldToGraveyard)
                        .resolve(ctx -> ctx.payLifePoints(5000)).build())).recoversLp("flip", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER));          // « perdez » 5000 LP (pas des dommages)

        // Crass Clown : When this card is changed from Defense Position to Attack Position: return 1 monster your
        // opponent controls to the hand.
        add(r, SimpleScript.of(93889755L, EffectDefinition.builder("clown", EffectType.TRIGGER)
                .when((ctx, e) -> positionChanged(ctx, e, false, true))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); })
                .build()));
        // Dream Clown : When this card is changed from Attack Position to face-up Defense Position: destroy 1 monster
        // your opponent controls.
        add(r, SimpleScript.of(13215230L, EffectDefinition.builder("clown", EffectType.TRIGGER)
                .when((ctx, e) -> positionChanged(ctx, e, true, false))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); })
                .threatensMonsters(MonsterThreat.ANY_MONSTER).build()));
        // Tainted Wisdom : If this Attack Position card is changed to face-up Defense Position: Shuffle your Deck.
        add(r, trigger(28725004L, (ctx, e) -> positionChanged(ctx, e, true, false), ctx -> ctx.shuffleDeck(ctx.controller())));
        // Yado Karu : When this card is changed from Attack Position to Defense Position, you can place any number of
        // cards from your hand at the bottom of your Deck in any order.
        add(r, SimpleScript.of(29380133L, EffectDefinition.builder("yado", EffectType.TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> positionChanged(ctx, e, true, false))
                .resolve(ctx -> {
                    var hand = ctx.state().player(ctx.controller()).hand();
                    ctx.select("ygocraft.select.deck_bottom", hand, 0, hand.size()).forEach(ctx::sendToDeckBottom);
                })
                .build()));
    }

    /** Lot C : effets activables des monstres (coûts avec choix, pièces, main) et Contre-Pièges (annulation). */
    public static void registerBatchC(CardScriptRegistry r) {
        // Catapult Turtle : Once per turn: You can Tribute 1 monster; inflict damage equal to half its ATK on the field.
        add(r, SimpleScript.of(95727991L, EffectDefinition.builder("catapult", EffectType.IGNITION).oncePerTurn()
                .cost(tribute(1, (ctx, m) -> ctx.setCostValue(ctx.effectiveAtk(m) / 2)))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())).build()).inflictsDamage("catapult", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
        // Cannon Soldier : You can Tribute 1 monster; inflict 500 damage to your opponent.
        add(r, SimpleScript.of(11384280L, EffectDefinition.builder("cannon", EffectType.IGNITION)
                .cost(tribute(1, (ctx, m) -> {}))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()).inflictsDamage("cannon", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
        // The Little Swordsman of Aile : Tribute 1 other monster you control; +700 ATK until the end of the turn.
        add(r, SimpleScript.of(25109950L, EffectDefinition.builder("aile", EffectType.IGNITION)
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute",
                        ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(m -> m != ctx.source()).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        ctx.modifyStatsUntil(ctx.source(), 700, 0, EffectContext.Until.END_OF_TURN);
                }).build()));
        // Time Wizard : Once per turn: toss a coin and call it. Right: destroy all monsters your opponent controls.
        // Wrong: destroy as many monsters you control as possible, and take damage equal to half their total ATK.
        add(r, SimpleScript.of(71625222L, EffectDefinition.builder("wizard", EffectType.IGNITION).oncePerTurn()
                .resolve(ctx -> {
                    if (ctx.callCoin()) {                              // le joueur annonce Pile ou Face
                        ctx.setCardCounter(ctx.source(), "sage_turn", ctx.state().turnNumber());
                        ctx.state().player(ctx.opponent()).monsters().forEach(ctx::destroy);
                    } else {
                        List<CardInstance> mine = List.copyOf(ctx.state().player(ctx.controller()).monsters());
                        int[] atk = mine.stream().mapToInt(m -> m.isFaceUp() ? ctx.effectiveAtk(m) : 0).toArray();
                        int total = 0;                                  // seulement les monstres réellement détruits
                        for (int i = 0; i < atk.length; i++) if (ctx.destroy(mine.get(i))) total += atk[i];
                        ctx.inflictDamage(ctx.controller(), total / 2);
                    }
                }).threatensMonsters(MonsterThreat.ANY_MONSTER).build(), darkSage()).inflictsDamage("wizard", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER));
        // Barrel Dragon : Once per turn: target 1 monster your opponent controls; toss a coin 3 times, destroy it if 2+ heads.
        add(r, SimpleScript.of(81480460L, EffectDefinition.builder("barrel", EffectType.IGNITION).oncePerTurn()
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    int heads = (int) ctx.tossCoins(3).stream().filter(h -> h).count();   // un seul lancer de 3 pièces
                    if (heads >= 2 && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                }).threatensMonsters(MonsterThreat.TARGETED_MONSTER).build()));
        // Thunder Dragon : You can discard this card; add up to 2 "Thunder Dragon" from your Deck to your hand.
        add(r, SimpleScript.of(31786629L, EffectDefinition.builder("search", EffectType.IGNITION).fromHand()
                .condition(ctx -> !namedInDeck(ctx, 31786629L).isEmpty())
                .cost(EffectParts.Cost.of(ctx -> !ctx.isRuleActive(EffectParts.RestrictionKind.NO_DISCARD_COSTS), ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> {
                    List<CardInstance> found = namedInDeck(ctx, 31786629L);
                    ctx.select("ygocraft.select.search_deck", found, 1, Math.min(2, found.size())).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
        // Kuriboh : During damage calculation, if your opponent's monster attacks (Quick Effect): discard this card;
        // you take no battle damage from that battle.
        add(r, SimpleScript.of(40640057L, EffectDefinition.builder("kuriboh", EffectType.QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> duringDamageCalculation(ctx) && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent())
                .cost(EffectParts.Cost.of(ctx -> !ctx.isRuleActive(EffectParts.RestrictionKind.NO_DISCARD_COSTS), ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> ctx.preventBattleDamage(ctx.controller())).build()));
        // Sanga of the Thunder / Kazejin / Suijin : During damage calculation in your opponent's turn, if this card is
        // being attacked: target the attacking monster; its ATK becomes 0 during damage calculation only.
        // Once while this card is face-up on the field.
        for (long id : new long[]{25955164L, 62340868L, 98434877L})
            add(r, SimpleScript.of(id, EffectDefinition.builder("guardian", EffectType.QUICK).allowedInDamageStep()
                    .condition(ctx -> duringDamageCalculation(ctx) && ctx.attackTarget() == ctx.source()
                            && ctx.state().turnPlayer() == ctx.opponent() && !ctx.usedWhileFaceUp("guardian"))
                    .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                    .cost(EffectParts.Cost.of(Condition.ALWAYS, ctx -> ctx.markUsedWhileFaceUp("guardian")))
                    .resolve(ctx -> {
                        CardInstance a = ctx.target(0);
                        if (ctx.isStillValidTarget(a))
                            ctx.modifyStatsUntil(a, -ctx.effectiveAtk(a), 0, EffectContext.Until.END_OF_DAMAGE_STEP);
                    }).build()));

        // --- Contre-Pièges ---------------------------------------------------------------------------------------
        // Solemn Judgment : When a monster would be Summoned, OR a Spell/Trap Card is activated: Pay half your LP;
        // negate the Summon or activation, and if you do, destroy that card.
        add(r, SimpleScript.of(41420027L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !summonToNegate(ctx).isEmpty() || cardActivationBelow(ctx, true, true))
                .cost(EffectParts.Cost.of(Condition.ALWAYS,
                        ctx -> ctx.payLifePoints(ctx.state().player(ctx.controller()).lifePoints() / 2)))
                .resolve(ctx -> {
                    if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo());
                    else ctx.beingSummoned().forEach(ctx::negateSummon);
                }).threatensMonsters(MonsterThreat.NEGATED_MONSTER).build()));
        // Magic Jammer : When a Spell Card is activated: Discard 1 card; negate the activation, and if you do, destroy it.
        add(r, SimpleScript.of(77414722L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> cardActivationBelow(ctx, true, false))
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));
        // Seven Tools of the Bandit : When a Trap Card is activated: Pay 1000 LP; negate the activation, and if you do, destroy it.
        add(r, SimpleScript.of(3819470L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> cardActivationBelow(ctx, false, true))
                .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 1000, ctx -> ctx.payLifePoints(1000)))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));
        // Horn of Heaven : When a monster(s) would be Summoned: Tribute 1 monster; negate the Summon, and destroy it.
        add(r, SimpleScript.of(98069388L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !summonToNegate(ctx).isEmpty())
                .cost(tribute(1, (ctx, m) -> {}))
                .resolve(ctx -> ctx.beingSummoned().forEach(ctx::negateSummon)).threatensMonsters(MonsterThreat.NEGATED_MONSTER).build()));
    }

    /** Lot D : stats variables, Équipements à effet continu, sorts divers, Jirai Gumo, Dragon Piper, Big Eye. */
    public static void registerBatchD(CardScriptRegistry r) {
        // Swamp Battleguard / Lava Battleguard : gains 500 ATK for each "Lava / Swamp Battleguard" you control.
        add(r, selfScaling(40453765L, ctx -> 500 * controlled(ctx, 20394040L), ctx -> 0));
        add(r, selfScaling(20394040L, ctx -> 500 * controlled(ctx, 40453765L), ctx -> 0));
        // Shadow Ghoul : gains 100 ATK for each monster in your Graveyard.
        add(r, selfScaling(30778711L, ctx -> 100 * (int) ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isMonster()).count(), ctx -> 0));
        // Muka Muka : gains 300 ATK and DEF for each card in your hand.
        add(r, selfScaling(46657337L, ctx -> 300 * ctx.state().player(ctx.controller()).hand().size(),
                ctx -> 300 * ctx.state().player(ctx.controller()).hand().size()));
        // Insect Soldiers of the Sky : If this card attacks a WIND monster, it gains 1000 ATK during the Damage Step only.
        add(r, selfScaling(7019529L, ctx -> ctx.attacker() == ctx.source() && ctx.attackTarget() != null
                && ctx.hasAttribute(ctx.attackTarget(), Attribute.WIND)
                && ctx.state().battleStep() == com.ygocraft.engine.phase.BattleStep.DAMAGE ? 1000 : 0, ctx -> 0));

        // --- Équipements ---------------------------------------------------------------------------------------------
        // Paralyzing Potion : A non Machine-Type monster equipped with this card cannot attack.
        add(r, new SimpleScript(50152549L, List.of(
                equipActivation(Filters.faceUpMonster().and(notMachine()), 0, 0), com.ygocraft.cards.lob.LobScripts.equipOnlyTo(notMachine()),
                EffectDefinition.builder("paralyze", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build())));
        // Stim-Pack : The equipped monster gains 700 ATK. During each of your Standby Phases, it loses 200 ATK.
        add(r, new SimpleScript(83225447L, List.of(
                equipActivation(Filters.faceUpMonster(), 700, 0),
                EffectDefinition.builder("decay", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.equippedMonster(ctx.source()) != null)
                        .resolve(ctx -> ctx.adjustEquipBonus(ctx.source(), -200, 0)).build())));
        // Germ Infection : equip only to a non Machine-Type monster ; its ATK decreases by 300 at each of its Standby Phases.
        add(r, new SimpleScript(24668830L, List.of(
                equipActivation(Filters.faceUpMonster().and(notMachine()), 0, 0), com.ygocraft.cards.lob.LobScripts.equipOnlyTo(notMachine()),
                EffectDefinition.builder("germ", EffectType.TRIGGER)
                        .when((ctx, e) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && standbyOf(ctx, e, m.controller());
                        })
                        .resolve(ctx -> ctx.adjustEquipBonus(ctx.source(), -300, 0)).build())));
        // Sword of Deep-Seated : The equipped monster gains 500 ATK/DEF. If this card is sent to your GY: place it on top of your Deck.
        add(r, new SimpleScript(98495314L, List.of(
                equipActivation(Filters.faceUpMonster(), 500, 500),
                EffectDefinition.builder("return", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().owner == ctx.controller())
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.sendToDeckTop(ctx.source()); }).build())));

        // --- Magies ----------------------------------------------------------------------------------------------------
        // Tribute to the Doomed : Discard 1 card, then target 1 monster on the field; destroy it.
        add(r, SimpleScript.of(79759861L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .target(Targeting.exactly(1, Filters.monsterOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).threatensMonsters(MonsterThreat.TARGETED_MONSTER).build()));
        // The Cheerful Coffin : Discard up to 3 Monster Cards from your hand to the Graveyard.
        add(r, spell(41142615L, ctx -> ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> c.data.isMonster()), Targeting.NONE,
                ctx -> {
                    List<CardInstance> monsters = ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster()).toList();
                    ctx.select("ygocraft.select.discard", monsters, 1, Math.min(3, monsters.size())).forEach(ctx::discard);
                }).makesDiscard("activate"));
        // Share the Pain : Tribute 1 monster; make your opponent Tribute 1 monster.
        add(r, SimpleScript.of(56830749L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                .cost(tribute(1, (ctx, m) -> {}))
                .resolve(ctx -> {
                    List<CardInstance> can = ctx.state().player(ctx.opponent()).monsters().stream().filter(ctx::canBeTributed).toList();
                    if (!can.isEmpty()) ctx.select(ctx.opponent(), "ygocraft.select.tribute_forced", can, 1, 1).forEach(ctx::tribute);
                }).build()));

        // --- Monstres ------------------------------------------------------------------------------------------------
        // Jirai Gumo : When this card declares an attack: toss a coin and call it; if wrong, lose half your LP.
        add(r, trigger(94773007L, (ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid,
                ctx -> { if (!ctx.callCoin()) ctx.payLifePoints(ctx.state().player(ctx.controller()).lifePoints() / 2); }));
        // Dragon Piper — FLIP: Destroy all face-up "Dragon Capture Jar"(s). If you destroy any, change all face-up
        // Dragon-Type monsters on the field to Attack Position.
        add(r, SimpleScript.of(55763552L, EffectDefinition.builder("flip", EffectType.FLIP)
                .threatensTraps((ctx, p) -> allSpellTraps(ctx).stream().anyMatch(c -> c.data.id() == 50045299L && c.isFaceUp() && c.controller() == p))
                .resolve(ctx -> {
                    boolean any = false;
                    for (CardInstance jar : allSpellTraps(ctx))
                        if (jar.data.id() == 50045299L && jar.isFaceUp() && ctx.destroy(jar)) any = true;
                    if (!any) return;
                    for (CardInstance m : ctx.state().monstersOnField())
                        if (m.isFaceUp() && ctx.race(m) == com.ygocraft.engine.card.MonsterRace.DRAGON)
                            ctx.changePosition(m, BattlePosition.FACE_UP_ATTACK);
                }).build()));
        // Big Eye — FLIP: Look at up to 5 cards from the top of your Deck, then place them on top in any order.
        add(r, flip(16768387L, Targeting.NONE, ctx -> {
            List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
            List<CardInstance> top = deck.subList(0, Math.min(5, deck.size()));
            List<CardInstance> order = ctx.select("ygocraft.select.big_eye", top, top.size(), top.size());
            for (int i = order.size() - 1; i >= 0; i--) ctx.sendToDeckTop(order.get(i));    // le 1er choisi finit au-dessus
        }));
    }

    /** Lot E : contrôle, effets en Standby Phase, coût d'attaque, effets différés sur l'attaquant, Shield &amp; Sword. */
    public static void registerBatchE(CardScriptRegistry r) {
        // Blast Juggler : only during your Standby Phase (effet d'Ignition). Tribute this face-up card to select and destroy 2 face-up
        // monsters with 1000 or less ATK.
        add(r, SimpleScript.of(70138455L, EffectDefinition.builder("juggle", EffectType.IGNITION)
                .ignitionDuring(com.ygocraft.engine.phase.Phase.STANDBY)
                .target(Targeting.exactly(2, (ctx, c) -> weakFaceUp(ctx).contains(c)))     // « select » : cible
                .cost(EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp(),
                        ctx -> ctx.tribute(ctx.source()))))
                .resolve(ctx -> ctx.targets().stream()
                        .filter(t -> ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.effectiveAtk(t) <= 1000)
                        .toList().forEach(ctx::destroy)).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));
        // Change of Heart : Target 1 monster your opponent controls; take control of it until the End Phase.
        add(r, spell(4031928L, ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.controlCanChange(),
                Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())),
                ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.takeControl(ctx.target(0), EffectContext.Until.END_OF_TURN); }));
        // Mushroom Man #2 : its controller loses 300 LP during each of their Standby Phases ; at your End Phase you can
        // pay 500 LP to give control of this card to your opponent.
        add(r, new SimpleScript(93900406L, List.of(
                EffectDefinition.builder("spores", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.source().controller()) && ctx.source().zone() == ZoneType.MONSTER_ZONE)
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.payLifePoints(300); }).build(),
                EffectDefinition.builder("pass", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.END
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                                && ctx.source().isFaceUp() && ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0
                                && ctx.controlCanChange())
                        .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > 500, ctx -> ctx.payLifePoints(500)))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.giveControl(ctx.source(), ctx.opponent()); }).build())));
        // Dark Elf : This card requires a cost of 1000 of your own Life Points to attack.
        add(r, new SimpleScript(21417692L, List.of(
                EffectDefinition.builder("attack_cost", EffectType.CONTINUOUS)
                        .attackCost(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 1000, ctx -> ctx.payLifePoints(1000))
                        .build())));
        // Ring of Magnetism : equip only to a monster you control ; it loses 500 ATK/DEF ; your opponent's monsters
        // can only attack the equipped monster, if they attack.
        add(r, new SimpleScript(20436034L, List.of(
                equipActivation(Filters.faceUpMonster().and(Filters.controlledByYou()), -500, -500),
                EffectDefinition.builder("magnet", EffectType.CONTINUOUS)
                        .restriction(EffectParts.RestrictionKind.MUST_BE_ATTACKED, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build())));
        // Electric Lizard : A non Zombie-Type monster attacking this card cannot attack on its following turn.
        add(r, SimpleScript.of(55875323L, EffectDefinition.builder("shock", EffectType.CONTINUOUS)
                .afterBeingAttacked((ctx, atk) -> {
                    if (ctx.race(atk) != MonsterRace.ZOMBIE) ctx.forbidAttackUntilTurn(atk, ctx.state().turnNumber() + 2);
                }).build()));
        // Steel Scorpion : A non Machine-Type monster attacking this card is destroyed at the End Phase of your
        // opponent's 2nd turn after the attack.
        add(r, SimpleScript.of(13599884L, EffectDefinition.builder("venom", EffectType.CONTINUOUS)
                .afterBeingAttacked((ctx, atk) -> {
                    if (ctx.race(atk) != MonsterRace.MACHINE) ctx.destroyAtEndPhaseOfTurn(atk, ctx.state().turnNumber() + 4);
                }).build()));
        // Shield & Sword : Switch the original ATK and DEF of all face-up monsters currently on the field, until the end of this turn.
        add(r, spell(52097679L, ctx -> ctx.state().monstersOnField().stream().anyMatch(CardInstance::isFaceUp), Targeting.NONE,
                ctx -> {
                    for (CardInstance m : ctx.state().monstersOnField()) {
                        if (!m.isFaceUp()) continue;
                        int a = ctx.originalAtk(m), d = ctx.originalDef(m);
                        ctx.setOriginalAtk(m, d, EffectContext.Until.END_OF_TURN);
                        ctx.setOriginalDef(m, a, EffectContext.Until.END_OF_TURN);
                    }
                }));
    }

    static final long SANGA = 25955164L, KAZEJIN = 62340868L, SUIJIN = 98434877L;
    static final long HARPIE_LADY = 76812113L, HARPIE_SISTERS = 12206212L;
    static final long PETIT_MOTH = 58192742L, COCOON = 40240595L, CASTLE = 62121L;

    /** Lot F : Invocations Spéciales sous condition, Castle of Dark Illusions / Pumpking, Fake Trap. */
    public static void registerBatchF(CardScriptRegistry r) {
        // Gate Guardian : Must first be Special Summoned (from your hand) by Tributing 1 "Sanga of the Thunder", "Kazejin", and "Suijin".
        add(r, SimpleScript.of(25833572L, EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                .summonProcedure((ctx, mats) -> mats.size() == 3
                        && mats.stream().map(c -> c.data.id()).collect(java.util.stream.Collectors.toSet()).equals(java.util.Set.of(SANGA, KAZEJIN, SUIJIN)))
                .build()));
        // Harpie Lady Sisters : Cannot be Normal Summoned/Set. Must first be Special Summoned with "Elegant Egotist".
        add(r, SimpleScript.of(HARPIE_SISTERS, EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build()));
        // Elegant Egotist : If "Harpie Lady" is on the field: Special Summon 1 "Harpie Lady" or "Harpie Lady Sisters" from your hand or Deck.
        add(r, summoningSpell(90219263L, ctx -> ctx.state().monstersOnField().stream().anyMatch(m -> m.isFaceUp() && Filters.hasName(m, "Harpie Lady"))
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !harpies(ctx).isEmpty(), Targeting.NONE,
                ctx -> {
                    List<CardInstance> harpies = harpies(ctx);
                    if (harpies.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance h = ctx.select("ygocraft.select.special_summon", harpies, 1, 1).getFirst();
                    BattlePosition pos = ctx.choosePosition(h);
                    boolean fromDeck = h.zone() == ZoneType.DECK;
                    ctx.specialSummonProperly(h, ctx.controller(), pos);           // c'est la procédure de Harpie Lady Sisters
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }));
        // Cocoon of Evolution : target 1 "Petit Moth" you control; equip this card from your hand to that target. While
        // equipped, the original ATK/DEF of that "Petit Moth" become those of "Cocoon of Evolution".
        add(r, SimpleScript.of(COCOON, EffectDefinition.builder("cocoon", EffectType.IGNITION).fromHand()
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou()).and((ctx, c) -> c.data.id() == PETIT_MOTH)))
                .resolve(ctx -> {
                    CardInstance moth = ctx.target(0);
                    if (!ctx.isStillValidTarget(moth) || ctx.source().zone() != ZoneType.HAND) return;
                    var me = ctx.source().data.monster();
                    var pm = moth.data.monster();
                    if (ctx.equipFromHand(ctx.source(), moth, me.atk() - pm.atk(), me.def() - pm.def()))
                        ctx.setCardCounter(ctx.source(), "equipped_turn", ctx.state().turnNumber());
                }).build()));
        // Larvae Moth / Great Moth : Special Summoned by Tributing "Petit Moth" during your 2nd / 4th turn after
        // "Petit Moth" has been equipped with "Cocoon of Evolution".
        add(r, SimpleScript.of(87756343L, EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                .summonProcedure((ctx, mats) -> cocoonReady(ctx, mats, 2)).build()));
        add(r, SimpleScript.of(14141448L, EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                .summonProcedure((ctx, mats) -> cocoonReady(ctx, mats, 4)).build()));

        // Castle of Dark Illusions — FLIP: All Zombie-Type monsters gain 200 ATK/DEF. During each of your next 4 Standby
        // Phases, they gain 200 more. These effects last as long as this card is face-up on the field.
        add(r, new SimpleScript(CASTLE, List.of(
                EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp()) ctx.setCardCounter(ctx.source(), "shown_castle", 1);
                }).build(),
                EffectDefinition.builder("zombies", EffectType.CONTINUOUS)
                        .scalingAura(Filters.faceUpMonster().and(Filters.race(MonsterRace.ZOMBIE)),
                                ctx -> 200 * ctx.cardCounter(ctx.source(), "shown_castle"), ctx -> 200 * ctx.cardCounter(ctx.source(), "shown_castle")).build(),
                EffectDefinition.builder("grow", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && between(ctx.cardCounter(ctx.source(), "shown_castle"), 1, 4))
                        .resolve(ctx -> {
                            int level = ctx.cardCounter(ctx.source(), "shown_castle");
                            if (ctx.source().isFaceUp() && between(level, 1, 4)) ctx.setCardCounter(ctx.source(), "shown_castle", level + 1);
                        }).build())));
        // Pumpking the King of Ghosts : gains 100 ATK/DEF while "Castle of Dark Illusions" is on the field ; during your
        // Standby Phase, if it is on the field: gains 100 ATK/DEF (four times). Sans le Château, ce gain disparaît et repart de zéro.
        add(r, new SimpleScript(29155212L, List.of(
                EffectDefinition.builder("castle", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), MrdScripts::pumpkingBonus, MrdScripts::pumpkingBonus).build(),
                EffectDefinition.builder("grow", EffectType.TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && castleOnField(ctx) && pumpkingGrowth(ctx) < 4)
                        .resolve(ctx -> {
                            int grown = pumpkingGrowth(ctx);
                            if (!castleOnField(ctx) || grown >= 4 || ctx.source().zone() != ZoneType.MONSTER_ZONE) return;
                            ctx.setCardCounter(ctx.source(), "shown_pumpking", grown + 1);
                            ctx.setCardCounter(ctx.source(), "pumpking_castle", castleKey(ctx));
                        }).build())));

        // Fake Trap : when your opponent activates a card or effect that would destroy a Trap you control: destroy this
        // card instead. (Pièges de son contrôleur protégés pendant la résolution du maillon auquel elle répond.)
        add(r, SimpleScript.of(3027001L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                        && ctx.threatensTrapsOf(ctx.respondingTo(), ctx.controller()))
                .resolve(ctx -> {
                    if (ctx.respondingTo() != null) ctx.protectTrapsDuring(ctx.respondingTo());
                    if (ctx.source().zone().isOnField()) ctx.destroy(ctx.source());
                }).build()));
    }

    // =========================================================================== helpers

    private static boolean between(int v, int min, int max) { return v >= min && v <= max; }

    private static List<CardInstance> harpies(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        var p = ctx.state().player(ctx.controller());
        for (CardInstance c : p.hand()) if (Filters.hasName(c, "Harpie Lady") || c.data.id() == HARPIE_SISTERS) out.add(c);
        for (CardInstance c : p.deck()) if (Filters.hasName(c, "Harpie Lady") || c.data.id() == HARPIE_SISTERS) out.add(c);
        out.removeIf(c -> !ctx.canBeSpecialSummoned(c));   // « cannot Special Summon from the Deck » (Phoenix Formation)
        return out;
    }

    private static boolean castleOnField(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().anyMatch(m -> m.isFaceUp() && m.data.id() == CASTLE);
    }

    /** Identifie le Château présent (nouvelle valeur s'il est parti puis revenu) ; 0 sans Château face recto. */
    private static int castleKey(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(m -> m.isFaceUp() && m.data.id() == CASTLE)
                .mapToInt(m -> m.uid * 1000 + m.incarnation()).findFirst().orElse(0);
    }

    private static int pumpkingGrowth(EffectContext ctx) {
        return ctx.cardCounter(ctx.source(), "pumpking_castle") == castleKey(ctx) ? ctx.cardCounter(ctx.source(), "shown_pumpking") : 0;
    }

    private static int pumpkingBonus(EffectContext ctx) {
        return castleOnField(ctx) ? 100 + 100 * pumpkingGrowth(ctx) : 0;
    }

    /** Un seul matériel : « Petit Moth » équipé de « Cocoon of Evolution » depuis au moins {@code turns} de vos tours. */
    public static boolean cocoonReady(EffectContext ctx, List<CardInstance> mats, int turns) {
        if (mats.size() != 1 || mats.getFirst().data.id() != PETIT_MOTH) return false;
        CardInstance moth = mats.getFirst();
        for (CardInstance c : allSpellTraps(ctx)) {
            if (c.data.id() != COCOON || ctx.equippedMonster(c) != moth) continue;
            int since = ctx.cardCounter(c, "equipped_turn");
            if (since > 0 && ctx.state().turnPlayer() == ctx.controller() && ctx.state().turnNumber() >= since + 2 * turns) return true;
        }
        return false;
    }

    /** Monstres face recto avec 1000 ATK ou moins (Blast Juggler). */
    private static List<CardInstance> weakFaceUp(EffectContext ctx) {
        return ctx.state().monstersOnField().stream()
                .filter(m -> m != ctx.source() && m.isFaceUp() && ctx.effectiveAtk(m) <= 1000).toList();
    }

    private static SimpleScript selfScaling(long id, java.util.function.ToIntFunction<EffectContext> atk,
                                            java.util.function.ToIntFunction<EffectContext> def) {
        return SimpleScript.of(id, EffectDefinition.builder("scaling", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), atk, def).build());
    }

    private static int controlled(EffectContext ctx, long cardId) {
        return (int) ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && c.data.id() == cardId).count();
    }

    /** Activation d'une Magie d'Équipement : cible 1 monstre, s'équipe et donne le bonus. */
    public static EffectDefinition equipActivation(EffectParts.CardFilter target, int atk, int def) {
        return EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, target))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, atk, def);
                }).build();
    }

    /** Début de la Standby Phase du joueur {@code player}, cette carte étant face recto sur le Terrain. */
    private static boolean standbyOf(EffectContext ctx, DuelEvent e, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.STANDBY
                && ctx.state().turnPlayer() == player && ctx.source().zone().isOnField() && ctx.source().isFaceUp();
    }

    /** Coût « Sacrifiez N monstre(s) que vous contrôlez » ; {@code each} est appelé avant l'envoi au Cimetière. */
    private static EffectParts.Cost tribute(int n, java.util.function.BiConsumer<EffectContext, CardInstance> each) {
        return EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters(), n,
                (ctx, chosen) -> chosen.forEach(m -> { each.accept(ctx, m); ctx.tribute(m); }));
    }

    private static List<CardInstance> namedInDeck(EffectContext ctx, long cardId) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.id() == cardId).toList();
    }

    private static boolean duringDamageCalculation(EffectContext ctx) {
        return ctx.state().damageTiming() == com.ygocraft.engine.phase.DamageStepTiming.BEFORE_CALCULATION;
    }

    /** Fenêtre de réponse à une Invocation, avant toute chaîne : monstres dont l'Invocation peut être annulée. */
    public static List<CardInstance> summonToNegate(EffectContext ctx) {
        return ctx.respondingTo() == null ? ctx.beingSummoned() : List.of();
    }

    /** Le maillon auquel on répondrait est l'activation d'une Magie ({@code spell}) / d'un Piège ({@code trap}). */
    public static boolean cardActivationBelow(EffectContext ctx, boolean spell, boolean trap) {
        var link = ctx.respondingTo();
        if (link == null || link.effect().type() != EffectType.CARD_ACTIVATION) return false;
        return (spell && link.source().data.isSpell()) || (trap && link.source().data.isTrap());
    }

    private static SimpleScript trigger(long id, EffectParts.TriggerWhen when, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("trigger", EffectType.TRIGGER).when(when).resolve(res).build());
    }

    /** « When this card inflicts Battle Damage to your opponent » */
    private static boolean inflictsBattleDamage(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent();
    }

    /** « If this card is sent from the field to the GY » */
    private static boolean sentFromFieldToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                && m.to() == ZoneType.GRAVEYARD;
    }

    /**
     * Changement de position de cette carte (face recto sur le Terrain) : {@code fromAttack} = elle était en Attaque,
     * {@code toAttack} = elle passe en Attaque (sinon : en Défense face recto).
     */
    private static boolean positionChanged(EffectContext ctx, DuelEvent e, boolean fromAttack, boolean toAttack) {
        if (!(e instanceof DuelEvent.PositionChanged p) || p.uid() != ctx.source().uid || p.from() == null) return false;
        if (p.from().isAttack() != fromAttack || p.position().isAttack() != toAttack) return false;
        return toAttack || p.position() == BattlePosition.FACE_UP_DEFENSE;
    }

    /** Sangan (ATK ≤ 1500) / Witch of the Black Forest (DEF ≤ 1500) : recherche, mélange, verrou du nom. */
    private static void searchMonster(EffectContext ctx, boolean byAtk) {
        List<CardInstance> candidates = ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster())
                .filter(c -> {
                    int v = byAtk ? c.data.monster().atk() : c.data.monster().def();
                    return v >= 0 && v <= 1500;
                }).toList();
        List<CardInstance> chosen = ctx.select("ygocraft.select.search_deck", candidates, 1, 1);
        if (chosen.isEmpty()) return;
        CardInstance card = chosen.getFirst();
        ctx.returnToHand(card);
        ctx.shuffleDeck(ctx.controller());
        ctx.lockCardName(ctx.controller(), card.data.name());
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }

    /** Magie / Piège qui Invoque Spécialement à sa résolution (Royal Oppression peut l'annuler). */
    private static SimpleScript summoningSpell(long id, Condition cond, Targeting targeting, EffectParts.Resolution res) {
        return spell(id, cond, targeting, res).specialSummons("activate");
    }

    private static SimpleScript spell(long id, Condition cond, Targeting targeting, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(cond).target(targeting).resolve(res).build());
    }

    private static SimpleScript flip(long id, Targeting targeting, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("flip", EffectType.FLIP).target(targeting).resolve(res).build());
    }

    /** Monstre « tous les {@code up} gagnent 500 ATK, tous les {@code down} perdent 400 ATK » (tant qu'il est face recto). */
    private static SimpleScript attributeAuras(long id, Attribute up, Attribute down) {
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("aura_up", EffectType.CONTINUOUS)
                        .aura(new StatAura(Filters.faceUpMonster().and(Filters.attribute(up)), 500, 0)).build(),
                EffectDefinition.builder("aura_down", EffectType.CONTINUOUS)
                        .aura(new StatAura(Filters.faceUpMonster().and(Filters.attribute(down)), -400, 0)).build()));
    }

    private static List<CardInstance> allSpellTraps(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(ctx.state().player(0).spellTraps());
        out.addAll(ctx.state().player(1).spellTraps());
        return out;
    }

    /** Un monstre de l'adversaire vient de déclarer une attaque. */
    public static boolean opponentJustAttacked(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents()) {
            if (e instanceof DuelEvent.AttackDeclared a) {
                CardInstance attacker = ctx.state().card(a.attackerUid());
                if (attacker != null && attacker.controller() == ctx.opponent() && attacker.zone() == ZoneType.MONSTER_ZONE) return true;
            }
        }
        return false;
    }

    private static EffectParts.CardFilter notMachine() { return (ctx, c) -> ctx.race(c) != MonsterRace.MACHINE; }
    /**
     * Dark Sage : juste après un Time Wizard réussi, Sacrifiez « Dark Magician » (coût) ; 1 Magie du Deck rejoint la main.
     * Porté par Time Wizard, dont le maillon vient de se résoudre.
     */
    private static EffectDefinition darkSage() {
        return EffectDefinition.builder("sage", EffectType.TRIGGER).optional().oncePerTurn().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.ChainLinkResolved r && r.uid() == ctx.source().uid
                        && ctx.cardCounter(ctx.source(), "sage_turn") == ctx.state().turnNumber())
                .condition(ctx -> sage(ctx) != null)
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(m -> Filters.hasName(m, "Dark Magician")).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    CardInstance sage = sage(ctx);
                    if (sage == null) return;
                    List<CardInstance> spells = ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isSpell()).toList();
                    List<CardInstance> spell = spells.isEmpty() ? List.of() : ctx.select("ygocraft.select.search_deck", spells, 1, 1);
                    ctx.specialSummonProperly(sage, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                    spell.forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build();
    }

    /** « Dark Sage » de la main, sinon du Deck, ou null. */
    private static CardInstance sage(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.hand().stream(), me.deck().stream())
                .filter(c -> c.data.id() == 92377303L).findFirst().orElse(null);
    }

}
