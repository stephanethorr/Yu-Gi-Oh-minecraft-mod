package com.ygocraft.cards.lon;

import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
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

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts de Labyrinth of Nightmare (LON). Mêmes règles que PSV : une carte n'est scriptée que si TOUT son texte est
 * géré, avec le vocabulaire de {@code docs/CARD_FIDELITY.md}. Liste de travail : {@code docs/worklists/lon.md}.
 *
 * <p>Lot A : The Masked Beast et son Rituel, masques d'Équipement, Équipements à bonus variable, gains de LP, effets
 * FLIP, Torrential Tribute, Magic Cylinder, verrous simples (The Dark Door, Royal Command, The Emperor's Holiday…).</p>
 * <p>Lot B : monstres récupérés après un combat, Revival Jam, Jam Defender, Card of Safe Return, Zombyra, Maryokutai,
 * Riryoku Field, Deal of Phantom, Fairy Box, Dragonic Attack, Cyclon Laser, Spiritualism.</p>
 * <p>Lot C : Invocations en bannissant des cartes du Cimetière (les esprits, Dark Necrofear), Gilasaurus, Bazoo, Kycoo,
 * Jowgen, The Last Warrior, Summoner of Illusions, Supply, De-Fusion.</p>
 * <p>Lot D : Chosen One, Mask of Dispel, Tornado Wall, Scroll of Bewitchment, Dreamsprite, Collected Power, Dark Spirit of
 * the Silent, Skull Lair, Destruction Punch, Blind Destruction, Ekibyo Drakmord, Destiny Board et ses 4 messages.</p>
 * <p>Lot E : Jam Breeding Machine (Jetons), Fusion Gate, Bait Doll, Spirit Elimination (LON complète).</p>
 */
public final class LonScripts {
    private LonScripts() {}

    /** IDs des cartes à effet de LON déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
        registerBatchB(r);
        registerBatchC(r);
        registerBatchD(r);
        registerBatchE(r);
    }

    static void registerBatchA(CardScriptRegistry r) {
        // Curse of the Masked Beast → The Masked Beast (Niveaux ≥ 8). « Must be Ritual Summoned » : règle du moteur.
        add(r, MrlScripts.ritualSpell(94377247L, 49064413L));
        add(r, new SimpleScript(49064413L, List.of()));
        // Nuvia the Wicked — If this monster is Normal Summoned, destroy this card. Loses 200 ATK for each monster on your
        // opponent's side of the field.
        add(r, new SimpleScript(12953226L, List.of(
                EffectDefinition.builder("self_destruct", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.destroy(ctx.source()); }).threatensMonsters(MonsterThreat.ANY_MONSTER).build(),
                EffectDefinition.builder("weak", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> -200 * ctx.state().player(ctx.opponent()).monsters().size(), ctx -> 0).build())));
        // Mask of Weakness — Target 1 attacking monster; that target loses 700 ATK until the end of this turn.
        add(r, SimpleScript.of(57882509L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> {
                    if (ctx.isStillValidTarget(ctx.target(0)))
                        ctx.modifyStatsUntil(ctx.target(0), -700, 0, EffectContext.Until.END_OF_TURN);
                }).build()));
        // Mask of the Accursed — The equipped monster cannot attack. Once per turn, during your Standby Phase: inflict 500
        // damage to the controller of the equipped monster.
        add(r, new SimpleScript(56948373L, List.of(equip(Filters.faceUpMonster(), 0, 0),
                EffectDefinition.builder("bound", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                EffectDefinition.builder("curse", EffectType.TRIGGER).when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance m = faceUpOnField(ctx.source()) ? ctx.equippedMonster(ctx.source()) : null;
                            if (m != null) ctx.inflictDamage(m.controller(), 500);
                        }).build())));
        // Mask of Brutality — +1000 ATK, -1000 DEF. During each of your Standby Phases, pay 1000 LP or destroy this card.
        add(r, new SimpleScript(82432018L, List.of(equip(Filters.faceUpMonster(), 1000, -1000), upkeep(1000))));
        // Lightning Blade — Warrior only, +800 ATK. All WATER monsters lose 500 ATK.
        add(r, new SimpleScript(55226821L, List.of(equip(Filters.faceUpMonster().and(Filters.race(MonsterRace.WARRIOR)), 800, 0),
                EffectDefinition.builder("storm", EffectType.CONTINUOUS)
                        .aura(new EffectParts.StatAura(Filters.faceUpMonster().and(Filters.attribute(Attribute.WATER)), -500, 0)).build())));
        // United We Stand — The equipped monster gains 800 ATK/DEF for each face-up monster you control.
        add(r, scalingEquip(56747793L, ctx -> 800 * (int) ctx.state().player(ctx.controller()).monsters().stream()
                .filter(CardInstance::isFaceUp).count()));
        // Mage Power — The equipped monster gains 500 ATK and DEF for each Spell/Trap Card you control (celle-ci comprise).
        add(r, scalingEquip(83746708L, ctx -> 500 * ctx.state().player(ctx.controller()).spellTraps().size()));
        // Torrential Tribute — When a monster(s) is Summoned: Destroy all monsters on the field.
        add(r, spell(53582587L, ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned), Targeting.NONE,
                ctx -> ctx.state().monstersOnField().forEach(ctx::destroy)).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));
        // Magic Cylinder — When an opponent's monster declares an attack: Target the attacking monster; negate the attack,
        // and if you do, inflict damage to your opponent equal to its ATK.
        add(r, SimpleScript.of(62279055L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(LonScripts::opponentDeclaredAttack)
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0);
                    if (ctx.isStillValidTarget(a) && ctx.negateAttack()) ctx.inflictDamage(ctx.opponent(), ctx.effectiveAtk(a));
                }).build()).inflictsDamage("activate", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
        // Mask of Restrict — Neither player can Tribute cards. (Invocations, Rituels, coûts et effets)
        add(r, continuous(29549364L, RestrictionKind.NO_TRIBUTES, (ctx, c) -> false));
        // Infinite Cards — There is no limit to the number of cards in players' hands.
        add(r, continuous(94163677L, RestrictionKind.NO_HAND_LIMIT, (ctx, c) -> false));
        // The Dark Door — Only 1 monster can attack during each Battle Phase.
        add(r, continuous(30606547L, RestrictionKind.CANNOT_ATTACK, EffectContext::anotherMonsterAttackedThisBattlePhase));
        // Vengeful Bog Spirit — Monsters cannot attack the turn they are Summoned.
        add(r, continuous(95220856L, RestrictionKind.CANNOT_ATTACK, EffectContext::summonedThisTurn));
        // Royal Command — Flip monsters' effects cannot be activated, also their effects are negated.
        add(r, continuous(33950246L, RestrictionKind.NEGATE_FLIP_MONSTERS, (ctx, c) -> false));
        // The Emperor's Holiday — Negate all Equip Card effects on the field.
        add(r, continuous(68400115L, RestrictionKind.NEGATE_EQUIPS, (ctx, c) -> false));
        // The Unfriendly Amazon — Tribute 1 of your other monsters during each of your Standby Phases, or destroy this card.
        add(r, SimpleScript.of(65475294L, EffectDefinition.builder("upkeep", EffectType.TRIGGER)
                .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                .resolve(ctx -> {
                    if (!faceUpOnField(ctx.source())) return;
                    List<CardInstance> others = myMonsters(ctx).stream().filter(m -> m != ctx.source() && ctx.canBeTributed(m)).toList();
                    List<CardInstance> t = others.isEmpty() || !ctx.tributesAllowed() ? List.of()
                            : ctx.select("ygocraft.select.upkeep_tribute", others, 0, 1);
                    if (t.isEmpty()) ctx.destroy(ctx.source()); else ctx.tribute(t.getFirst());
                }).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));
        // Amazoness Archer — You can Tribute 2 monsters; inflict 1200 damage to your opponent.
        add(r, SimpleScript.of(91869203L, EffectDefinition.builder("arrows", EffectType.IGNITION).cost(tribute(2))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1200)).build()).inflictsDamage("arrows", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
        // Hysteric Fairy — Tribute 2 monsters on your side of the field to increase your Life Points by 1000 points.
        add(r, SimpleScript.of(21297224L, EffectDefinition.builder("prayer", EffectType.IGNITION).cost(tribute(2))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 1000)).build()).recoversLp("prayer", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER));
        // Fire Princess — Each time you gain Life Points, inflict 500 damage to your opponent.
        add(r, SimpleScript.of(64752646L, EffectDefinition.builder("flames", EffectType.TRIGGER)
                .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.LifePointsChanged l
                        && l.player() == ctx.controller() && l.newLp() > l.oldLp())
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()).inflictsDamage("flames", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
        // Lady Assailant of Flames — FLIP: Banish the top 3 cards of your Deck; inflict 800 damage to your opponent.
        add(r, SimpleScript.of(90147755L, EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
            List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
            if (deck.size() < 3) return;
            deck.subList(0, 3).forEach(ctx::banish);
            ctx.inflictDamage(ctx.opponent(), 800);
        }).build()).inflictsDamage("flip", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
        // Fire Sorcerer — FLIP: Randomly select 2 cards from your hand and remove them from play to inflict 800 damage.
        add(r, SimpleScript.of(27132350L, EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
            List<CardInstance> hand = new ArrayList<>(ctx.state().player(ctx.controller()).hand());
            if (hand.size() < 2) return;
            CardInstance first = hand.remove(ctx.randomIndex(hand.size())), second = hand.remove(ctx.randomIndex(hand.size()));
            ctx.banish(first);
            ctx.banish(second);
            ctx.inflictDamage(ctx.opponent(), 800);
        }).build()).inflictsDamage("flip", com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT));
        // Spirit of the Breeze (Attaque) / Dancing Fairy (Défense) : +1000 LP, Cure Mermaid : +800 LP — vos Standby Phases,
        // tant que la carte est face recto (dans la bonne position).
        add(r, standbyLife(53530069L, 1000, c -> c.position().isAttack()));
        add(r, standbyLife(90925163L, 1000, c -> c.position().isDefense()));
        add(r, standbyLife(85802526L, 800, c -> true));
        // Darklord Marie — Once per turn, during your Standby Phase: You gain 200 LP. This card must be in the Graveyard
        // to activate and to resolve this effect.
        add(r, SimpleScript.of(57579381L, EffectDefinition.builder("mourning", EffectType.TRIGGER)
                .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && isStandby(ctx, e, ctx.controller()))
                .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.gainLifePoints(ctx.controller(), 200); }).build()).recoversLp("mourning", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER));
        // Jar of Greed — Draw 1 card.
        add(r, spell(83968380L, Condition.ALWAYS, Targeting.NONE, ctx -> ctx.draw(ctx.controller(), 1)).drawsCards("activate"));
        // Offerings to the Doomed — Target 1 face-up monster on the field; destroy that target, also skip your next Draw
        // Phase. (« also » : la Draw Phase est sautée même si la cible n'est plus là)
        add(r, spell(19230407L, Condition.ALWAYS, Targeting.exactly(1, Filters.faceUpMonster()), ctx -> {
            if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
            ctx.skipNextPhase(ctx.controller(), Phase.DRAW);
        }).threatensMonsters("activate", MonsterThreat.TARGETED_MONSTER));
        // Tornado Bird — FLIP: Return 2 Spell or Trap Cards on the field to their owners' hands. (ne cible pas)
        add(r, SimpleScript.of(71283180L, EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
            List<CardInstance> cards = new ArrayList<>();
            for (int p = 0; p < 2; p++) cards.addAll(ctx.state().player(p).spellTraps());
            if (cards.size() >= 2) ctx.select("ygocraft.select.return_hand", cards, 2, 2).forEach(ctx::returnToHand);
        }).build()));
        // Graverobber's Retribution — During each of your Standby Phases, inflict 100 damage to your opponent for each of
        // their monsters that have been removed from play.
        add(r, new SimpleScript(33737664L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("retribution", EffectType.TRIGGER).when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            if (faceUpOnField(ctx.source())) ctx.inflictDamage(ctx.opponent(), 100 * banishedMonsters(ctx, ctx.opponent()).size());
                        }).build())));
        // Miracle Dig — If 5 or more of your monsters are currently removed from play, return 3 of them to the Graveyard.
        add(r, spell(6343408L, ctx -> banishedMonsters(ctx, ctx.controller()).size() >= 5, Targeting.NONE, ctx -> {
            List<CardInstance> banished = banishedMonsters(ctx, ctx.controller());
            if (banished.size() >= 5) ctx.select("ygocraft.select.return_graveyard", banished, 3, 3).forEach(ctx::sendToGraveyard);
        }));
    }

    static final long REVIVAL_JAM = 31709826L, GRADIUS = 10992251L;

    static void registerBatchB(CardScriptRegistry r) {
        // Return of the Doomed — Discard 1 Monster Card; return 1 of your monsters destroyed by battle this turn to your
        // hand at the end of this turn.
        add(r, SimpleScript.of(19827717L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !ctx.myMonstersDestroyedByBattleThisTurn().isEmpty())
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.isMonster()).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> {
                    List<CardInstance> fallen = ctx.myMonstersDestroyedByBattleThisTurn();
                    if (!fallen.isEmpty()) ctx.returnToHandAtEndOfTurn(ctx.select("ygocraft.select.return_hand", fallen, 1, 1).getFirst());
                }).build()));
        // Lady Panther (dessus du Deck), Crimson Sentry (dessous), The Forgiving Maiden (main) — Tribute this face-up card
        // to return 1 of your monsters destroyed as a result of battle during this turn.
        add(r, tributeSelf(38480590L, EffectContext::myMonstersDestroyedByBattleThisTurn, EffectContext::sendToDeckTop));
        add(r, tributeSelf(28358902L, EffectContext::myMonstersDestroyedByBattleThisTurn, EffectContext::sendToDeckBottom));
        add(r, tributeSelf(84080938L, EffectContext::myMonstersDestroyedByBattleThisTurn, EffectContext::returnToHand));
        // Fairy Guardian — Tribute this face-up card to return 1 Spell Card sent to your Graveyard by your opponent's card
        // effect during this turn to the bottom of your Deck.
        // (référence EDOPro : effet d'Ignition qui CIBLE la Magie de votre Cimetière, choisie à l'activation)
        add(r, SimpleScript.of(22419772L, EffectDefinition.builder("recall", EffectType.IGNITION)
                .cost(EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp(),
                        ctx -> ctx.tribute(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isSpell()
                        && ctx.sentToGraveyardByOpponentThisTurn(c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckBottom(ctx.target(0)); }).build()));
        // Fairy Box — When your opponent's monster declares an attack: toss a coin and call it. If you call it right, its
        // ATK becomes 0 until the end of the Battle Phase. Each of your Standby Phases: pay 500 LP or destroy this card.
        add(r, new SimpleScript(21598948L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("box", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.AttackDeclared
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent())
                        .resolve(ctx -> {
                            CardInstance a = ctx.attacker();
                            if (ctx.callCoin() && a != null && a.zone() == ZoneType.MONSTER_ZONE)
                                ctx.modifyStatsUntil(a, -ctx.effectiveAtk(a), 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                        }).build(), upkeep(500))));
        // Revival Jam — When this card is destroyed by battle and sent to the GY: You can pay 1000 LP; Special Summon it in
        // face-up Defense Position during your next turn's Standby Phase.
        add(r, SimpleScript.of(REVIVAL_JAM, EffectDefinition.builder("revive", EffectType.TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .cost(payLp(1000))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD)
                        ctx.specialSummonAtNextStandby(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }).build()));
        // Jam Defender — When an opponent's monster declares an attack on a monster you control: You can target 1 "Revival
        // Jam" you control; switch the attack target to that target.
        add(r, new SimpleScript(21558682L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("defend", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.AttackDeclared
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent() && ctx.attackTarget() != null)
                        .target(Targeting.exactly(1, (ctx, c) -> c.data.id() == REVIVAL_JAM && c.zone() == ZoneType.MONSTER_ZONE
                                && c.isFaceUp() && c.controller() == ctx.controller() && ctx.canRetargetAttack(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.retargetAttack(ctx.target(0)); }).build())));
        // Card of Safe Return — When a monster is Special Summoned from your Graveyard, you can draw 1 card.
        add(r, new SimpleScript(57953380L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("draw", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.Summoned s && s.type().isSpecial()
                                && ctx.state().card(s.uid()).owner == ctx.controller()
                                && ctx.arrivedFrom(ctx.state().card(s.uid())) == ZoneType.GRAVEYARD)
                        .drawsCards().resolve(ctx -> ctx.draw(ctx.controller(), 1)).build())));
        // Zombyra the Dark — Cannot attack your opponent directly. If this card destroys a monster by battle: it loses 200 ATK.
        add(r, new SimpleScript(88472456L, List.of(
                EffectDefinition.builder("indirect", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_ATTACK_DIRECTLY, Filters.self()).build(),
                EffectDefinition.builder("tired", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && ctx.destroyedByBattleThisTurn(ctx.source()).contains(ctx.state().card(d.uid())))
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) ctx.modifyStats(ctx.source(), -200, 0); }).build())));
        // Maryokutai — During your opponent's turn, when your opponent activates a Spell Card (Quick Effect): You can
        // Tribute this card; negate the activation, and if you do, destroy it.
        add(r, SimpleScript.of(71466592L, EffectDefinition.builder("absorb", EffectType.QUICK).allowedInDamageStep()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && spellActivation(ctx)
                        && ctx.respondingTo().controller() == ctx.opponent())
                .cost(EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE,
                        ctx -> ctx.tribute(ctx.source()))))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));
        // Riryoku Field — When a Spell Card that targets exactly 1 monster on the field (and no other cards) is activated:
        // Negate the activation, and if you do, destroy it. (Contre-Piège)
        add(r, spell(70344351L, ctx -> {
            if (!spellActivation(ctx) || ctx.respondingTo().targetUids().size() != 1) return false;
            CardInstance t = ctx.state().card(ctx.respondingTo().targetUids().getFirst());
            return t != null && t.zone() == ZoneType.MONSTER_ZONE;
        }, Targeting.NONE, ctx -> ctx.negateActivation(ctx.respondingTo())));
        // Deal of Phantom — Select 1 face-up monster; +100 ATK for each monster in your GY this turn (compté à l'activation).
        add(r, SimpleScript.of(69122763L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .cost(EffectParts.Cost.of(Condition.ALWAYS, ctx -> ctx.setCostValue((int) ctx.state().player(ctx.controller()).graveyard()
                        .stream().filter(c -> c.data.isMonster()).count())))
                .resolve(ctx -> {
                    if (ctx.isStillValidTarget(ctx.target(0)))
                        ctx.modifyStatsUntil(ctx.target(0), 100 * ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                }).build()));
        // Dragonic Attack — Warrior only. The equipped monster is treated as Dragon-Type and gains 500 ATK and DEF.
        add(r, new SimpleScript(32437102L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.race(MonsterRace.WARRIOR))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 500, 500);
                            if (ctx.equippedMonster(ctx.source()) == t) ctx.declareType(MonsterRace.DRAGON);
                        }).build(),
                EffectDefinition.builder("dragon", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.BECOMES_DECLARED_TYPE, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build())));
        // Cyclon Laser — Equip only to "Gradius". +300 ATK, and it inflicts piercing battle damage.
        add(r, new SimpleScript(5494820L, List.of(equip(Filters.faceUpMonster().and((ctx, c) -> c.data.id() == GRADIUS), 300, 0),
                EffectDefinition.builder("piercing", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.PIERCING, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build())));
        // Spiritualism — Return 1 Spell/Trap your opponent controls to the hand (ne cible pas). Cannot be negated.
        add(r, new SimpleScript(15866454L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> cards = ctx.state().player(ctx.opponent()).spellTraps();
                            if (!cards.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.return_hand", cards, 1, 1).getFirst());
                        }).build(),
                EffectDefinition.builder("certain", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_NEGATED, (ctx, c) -> false).build())));
    }

    static void registerBatchC(CardScriptRegistry r) {
        // Soul of Purity and Light — procédure : 2 LIGHT. Monsters your opponent controls lose 300 ATK during THEIR Battle Phase.
        add(r, new SimpleScript(77527210L, List.of(banishing(2, inGraveyard(Attribute.LIGHT)),
                EffectDefinition.builder("purity", EffectType.CONTINUOUS).aura(new EffectParts.StatAura(Filters.faceUpMonster()
                        .and(Filters.controlledByOpponent()).and((ctx, c) -> battlePhaseOf(ctx, ctx.opponent())), -300, 0)).build())));
        // Spirit of Flames — procédure : 1 FIRE. +300 ATK during your Battle Phase only.
        add(r, new SimpleScript(13522325L, List.of(banishing(1, inGraveyard(Attribute.FIRE)),
                EffectDefinition.builder("flames", EffectType.CONTINUOUS).aura(new EffectParts.StatAura(Filters.self()
                        .and((ctx, c) -> battlePhaseOf(ctx, ctx.controller())), 300, 0)).build())));
        // The Rock Spirit — procédure : 1 EARTH. +300 ATK during your opponent's Battle Phase.
        add(r, new SimpleScript(76305638L, List.of(banishing(1, inGraveyard(Attribute.EARTH)),
                EffectDefinition.builder("rock", EffectType.CONTINUOUS).aura(new EffectParts.StatAura(Filters.self()
                        .and((ctx, c) -> battlePhaseOf(ctx, ctx.opponent())), 300, 0)).build())));
        // Aqua Spirit — procédure : 1 WATER. During each of your opponent's Standby Phases, you can change the battle
        // position of 1 of their face-up monsters; it must remain in this position for the rest of the turn. (ne cible pas)
        add(r, new SimpleScript(40916023L, List.of(banishing(1, inGraveyard(Attribute.WATER)),
                EffectDefinition.builder("tide", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.opponent())).condition(ctx -> !turnable(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> options = turnable(ctx);
                            if (options.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.change_position", options, 1, 1).getFirst();
                            turn(ctx, m);
                            ctx.lockPositionThisTurn(m);
                        }).build())));
        // Garuda the Wind Spirit — procédure : 1 WIND. During your opponent's End Phase, you can select 1 face-up monster
        // your opponent controls, and change its battle position.
        add(r, new SimpleScript(12800777L, List.of(banishing(1, inGraveyard(Attribute.WIND)),
                EffectDefinition.builder("gust", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.opponent())
                        .target(Targeting.exactly(1, (ctx, c) -> turnable(ctx).contains(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) turn(ctx, ctx.target(0)); }).build())));
        // Dark Necrofear — procédure : 3 Fiend. During the End Phase, if this card is in your GY because it was destroyed in
        // your Monster Zone by an opponent's card this turn: target 1 face-up monster your opponent controls; equip this
        // card to it and take control of it while equipped.
        add(r, new SimpleScript(31829185L, List.of(
                banishing(3, (ctx, c) -> c.data.isMonster() && c.data.monster().race() == MonsterRace.FIEND),
                EffectDefinition.builder("possession", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldByOpponentThisTurn(ctx.source()))
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t) && ctx.equipSelfTo(t))
                                ctx.takeControlWhileOnField(t);
                        }).build())));
        // Gilasaurus — You can Special Summon this card (from your hand). If Summoned this way: your opponent can Special
        // Summon 1 monster from their GY.
        add(r, new SimpleScript(45894482L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()).build(),
                EffectDefinition.builder("gift", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        .resolve(ctx -> {
                            int opp = ctx.opponent();
                            List<CardInstance> options = ctx.state().player(opp).graveyard().stream()
                                    .filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c)).toList();
                            if (options.isEmpty() || ctx.state().player(opp).freeMonsterZone() < 0) return;
                            List<CardInstance> chosen = ctx.select(opp, "ygocraft.select.special_summon_graveyard", options, 0, 1);
                            if (chosen.isEmpty()) return;
                            boolean defense = ctx.chooseOption(opp, "ygocraft.select.position",
                                    List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1;
                            ctx.specialSummon(chosen.getFirst(), opp, defense ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }).build())));
        // Bazoo the Soul-Eater — Once per turn: You can banish up to 3 monsters from your Graveyard; this card gains 300
        // ATK for each, until the end of your opponent's turn.
        add(r, SimpleScript.of(40133511L, EffectDefinition.builder("souls", EffectType.IGNITION).oncePerTurn()
                .cost(EffectParts.Cost.chooseUpTo("ygocraft.select.banish_graveyard",
                        ctx -> ctx.banishableGraveyardMonsters(EffectParts.CardFilter.ANY), 3, (ctx, chosen) -> { ctx.setCostValue(chosen.size()); chosen.forEach(ctx::banish); }))
                .resolve(ctx -> {
                    if (faceUpOnField(ctx.source()))
                        ctx.modifyStatsUntil(ctx.source(), 300 * ctx.costValue(), 0, EffectContext.Until.END_OF_NEXT_TURN);
                }).build()));
        // Kycoo the Ghost Destroyer — When this card inflicts battle damage to your opponent: You can target up to 2
        // monsters in their Graveyard; banish those targets. Your opponent cannot banish cards from either Graveyard.
        add(r, new SimpleScript(88240808L, List.of(
                EffectDefinition.builder("exorcism", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.sourceUid() == ctx.source().uid && d.player() == ctx.opponent())
                        .condition(EffectContext::canBanishFromGraveyard)
                        .target(Targeting.upTo(2, Filters.monsterInGraveyard().and(Filters.ownedByOpponent())))
                        .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(ctx::banish)).build(),
                EffectDefinition.builder("seal", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.OPPONENT_CANNOT_BANISH_FROM_GRAVEYARD, (ctx, c) -> false).build())));
        // Jowgen the Spiritualist — You can discard 1 random card; destroy all Special Summoned monsters on the field.
        // Neither player can Special Summon monsters.
        add(r, new SimpleScript(41855169L, List.of(
                EffectDefinition.builder("purge", EffectType.IGNITION)
                        .cost(EffectParts.Cost.of(ctx -> !ctx.state().player(ctx.controller()).hand().isEmpty(),
                                ctx -> ctx.discardRandom(ctx.controller(), 1)))
                        .resolve(ctx -> ctx.state().monstersOnField().stream().filter(ctx::wasSpecialSummoned).toList().forEach(ctx::destroy)).threatensMonsters(MonsterThreat.ANY_MONSTER).build(),
                EffectDefinition.builder("seal", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.NO_SPECIAL_SUMMONS, (ctx, c) -> false).build())));
        // The Last Warrior from Another Planet — If this card is Special Summoned: Destroy all other monsters you control.
        // Neither player can Summon monsters. (la Pose reste possible)
        add(r, new SimpleScript(86099788L, List.of(
                EffectDefinition.builder("alone", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .resolve(ctx -> myMonsters(ctx).stream().filter(m -> m != ctx.source()).forEach(ctx::destroy)).threatensMonsters(MonsterThreat.ANY_MONSTER).build(),
                EffectDefinition.builder("last", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.NO_SUMMONS, (ctx, c) -> false).build())));
        // Summoner of Illusions — FLIP: Tribute 1 other monster, and if you do, Special Summon 1 Fusion Monster from your
        // Extra Deck, but destroy it during the End Phase of this turn.
        add(r, SimpleScript.of(14644902L, EffectDefinition.builder("flip", EffectType.FLIP).specialSummons().resolve(ctx -> {
            List<CardInstance> others = myMonsters(ctx).stream().filter(m -> m != ctx.source() && ctx.canBeTributed(m)).toList();
            List<CardInstance> extra = ctx.state().player(ctx.controller()).extraDeck().stream()
                    .filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION).toList();
            if (others.isEmpty() || extra.isEmpty() || !ctx.tributesAllowed()) return;
            CardInstance tribute = ctx.select("ygocraft.select.tribute", others, 1, 1).getFirst();
            CardInstance fusion = ctx.select("ygocraft.select.fusion_extra", extra, 1, 1).getFirst();
            BattlePosition position = ctx.choosePosition(fusion);
            ctx.tribute(tribute);
            if (ctx.specialSummonFromExtra(fusion, position)) ctx.destroyAtEndPhaseOfTurn(fusion, ctx.state().turnNumber());
        }).build()));
        // Supply — FLIP: Return 2 Fusion-Material monsters that were sent to the GY as a result of a Fusion Summon to your hand.
        add(r, SimpleScript.of(44072894L, EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
            List<CardInstance> materials = ctx.fusionMaterialsInGraveyard();
            if (materials.size() >= 2) ctx.select("ygocraft.select.return_hand", materials, 2, 2).forEach(ctx::returnToHand);
        }).build()));
        // De-Fusion — Target 1 Fusion Monster on the field; return it to the Extra Deck, then, if all the Fusion Materials
        // used for its Fusion Summon are in your GY, you can Special Summon all of them.
        add(r, SimpleScript.of(95286165L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> c.data.monster().frame() == MonsterFrame.FUSION)))
                .resolve(ctx -> {
                    CardInstance fusion = ctx.target(0);
                    if (!ctx.isStillValidTarget(fusion)) return;
                    List<CardInstance> materials = ctx.fusionMaterialsOf(fusion);
                    long room = ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count()
                            + (fusion.controller() == ctx.controller() && fusion.sequence() < 5 ? 1 : 0);
                    boolean revive = !materials.isEmpty() && materials.size() <= room && materials.stream().allMatch(m -> ctx.canBeSpecialSummonedWithout(m, fusion))
                            && ctx.chooseOption(ctx.controller(), "ygocraft.select.defusion", List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0;
                    List<BattlePosition> positions = new ArrayList<>();
                    if (revive) for (CardInstance m : materials) positions.add(ctx.choosePosition(m));
                    ctx.returnToHand(fusion);                              // un Monstre Fusion retourne dans l'Extra Deck
                    ctx.then();
                    if (!revive || fusion.zone() != ZoneType.EXTRA_DECK) return;
                    for (int i = 0; i < materials.size(); i++) ctx.specialSummon(materials.get(i), ctx.controller(), positions.get(i));
                }).build()));
    }

    static final long UMI = 22702055L, DESTINY_BOARD = 94212438L;
    /** Spirit Message « I », « N », « A », « L », dans l'ordre où Destiny Board les place. */
    static final List<Long> MESSAGES = List.of(31893528L, 67287533L, 94772232L, 30170981L);

    static void registerBatchD(CardScriptRegistry r) {
        // Chosen One — Select 1 Monster and 2 non-Monster Cards from your hand. Your opponent randomly selects 1. If it is a
        // Monster, it is Special Summoned and the other 2 are sent to the GY. If not, send all the cards to the GY.
        add(r, summoningSpell(21888494L, ctx -> !chosenMonsters(ctx).isEmpty() && chosenOthers(ctx).size() >= 2
                && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0, Targeting.NONE, ctx -> {
            List<CardInstance> monsters = chosenMonsters(ctx), others = chosenOthers(ctx);
            if (monsters.isEmpty() || others.size() < 2) return;
            CardInstance monster = ctx.select("ygocraft.select.chosen_monster", monsters, 1, 1).getFirst();
            List<CardInstance> rest = ctx.select("ygocraft.select.chosen_others", others, 2, 2);
            BattlePosition position = ctx.choosePosition(monster);            // choisie avant le tirage (aucun choix après)
            if (ctx.randomIndex(3) == 0) ctx.specialSummon(monster, ctx.controller(), position);
            else ctx.sendToGraveyard(monster);
            rest.forEach(ctx::sendToGraveyard);
        }));
        // Mask of Dispel — Select 1 face-up Spell on the field. Its controller takes 500 damage during each of your Standby
        // Phases. When the selected card is removed from the field, destroy this card.
        add(r, new SimpleScript(20765952L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && ctx.isSpellCard(c) && c != ctx.source()))
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            boolean valid = ctx.isStillValidTarget(ctx.target(0)) && faceUpOnField(ctx.target(0));
                            ctx.setCardCounter(ctx.source(), "link", valid ? ctx.target(0).uid : -1);
                            if (valid) ctx.setCardCounter(ctx.source(), "link_inc", ctx.target(0).incarnation());
                        }).build(),
                EffectDefinition.builder("bond", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS,
                        (ctx, c) -> ctx.cardCounter(c, "link") == 0 || dispelled(ctx) != null).build(),
                EffectDefinition.builder("burn", EffectType.TRIGGER).when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && dispelled(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance s = faceUpOnField(ctx.source()) ? dispelled(ctx) : null;
                            if (s != null) ctx.inflictDamage(s.controller(), 500);
                        }).build())));
        // Tornado Wall — Activate only while "Umi" is on the field. While it is face-up, you take no Battle Damage from
        // attacking monsters. Destroy this card when "Umi" leaves the field.
        add(r, new SimpleScript(18605135L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep().condition(LonScripts::umiOnField).build(),
                EffectDefinition.builder("wall", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_BATTLE_DAMAGE_FROM,
                        (ctx, c) -> c.controller() == ctx.opponent() && umiOnField(ctx)).build(),
                EffectDefinition.builder("bond", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> umiOnField(ctx)).build())));
        // Scroll of Bewitchment — Select 1 Attribute. Change the Attribute of the equipped monster to the one you select.
        add(r, new SimpleScript(10352095L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            List<Attribute> options = java.util.Arrays.stream(Attribute.values()).filter(a -> a != Attribute.DIVINE).toList();
                            int chosen = ctx.chooseOption(ctx.controller(), "ygocraft.select.declare_attribute", options.stream()
                                    .map(a -> "ygocraft.attribute." + a.name().toLowerCase(java.util.Locale.ROOT)).toList());
                            ctx.equip(ctx.source(), t, 0, 0);
                            if (ctx.equippedMonster(ctx.source()) == t) ctx.declareAttribute(options.get(chosen));
                        }).build(),
                EffectDefinition.builder("attribute", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.BECOMES_DECLARED_ATTRIBUTE, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build())));
        // Dreamsprite — When attacked by your opponent's monster, select another 1 of your monsters and designate it as the
        // attack's target, then calculate damage.
        add(r, SimpleScript.of(8687195L, EffectDefinition.builder("redirect", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && faceUpOnField(ctx.source()) && ctx.attackTarget() == ctx.source()
                        && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent())
                .condition(ctx -> myMonsters(ctx).stream().anyMatch(ctx::canRetargetAttack))
                .resolve(ctx -> {
                    List<CardInstance> options = myMonsters(ctx).stream().filter(ctx::canRetargetAttack).toList();
                    if (!options.isEmpty()) ctx.retargetAttack(ctx.select("ygocraft.select.redirect_attack", options, 1, 1).getFirst());
                }).build()));
        // Collected Power — Target 1 face-up monster; equip it with all Equip Cards on the field. Destroy those that are now
        // equipped to an incorrect target.
        add(r, spell(7565547L, ctx -> !equipCards(ctx).isEmpty(), Targeting.exactly(1, Filters.faceUpMonster()), ctx -> {
            CardInstance t = ctx.target(0);
            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
            for (CardInstance equip : equipCards(ctx))
                if (ctx.equippedMonster(equip) != t && !ctx.moveEquip(equip, t)) ctx.destroy(equip);
        }));
        // Dark Spirit of the Silent — When an opponent's monster declares an attack: negate that attack, and select another
        // face-up monster your opponent controls. That monster attacks instead (changed to Attack Position if needed).
        add(r, SimpleScript.of(93599951L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(LonScripts::opponentDeclaredAttack)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and((ctx, c) -> c != ctx.attacker())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.replaceAttacker(ctx.target(0)); }).build()));
        // Skull Lair — Remove from play any number of monsters in your GY to destroy 1 face-up monster on the field whose
        // Level is equal to the number of removed cards. (Piège Continu, réutilisable)
        add(r, new SimpleScript(6733059L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("feast", EffectType.QUICK)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> c.data.monster().hasLevel()
                                && ctx.level(c) >= 1 && ctx.level(c) <= myDeadMonsters(ctx).size())))
                        .cost(skullLairCost())
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp()) ctx.destroy(ctx.target(0)); })
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).build())));
        // Destruction Punch — If the ATK of an attacking opponent's monster is lower than the DEF of the attacked Defense
        // Position monster you control, destroy the attacker at the end of the Damage Step.
        add(r, SimpleScript.of(5616412L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent() && ctx.attackTarget() != null
                        && ctx.attackTarget().zone() == ZoneType.MONSTER_ZONE && ctx.attackTarget().position().isDefense() && ctx.effectiveAtk(ctx.attacker()) < ctx.effectiveDef(ctx.attackTarget()))
                .resolve(EffectContext::destroyWeakerAttackerAfterBattle).threatensMonsters(MonsterThreat.ANY_MONSTER).build()));
        // Blind Destruction — Once per turn, during your Standby Phase: roll a die. 1-5: destroy all monsters with that
        // Level; 6: destroy all Level 6 or higher monsters. (monstres face recto : un Niveau face verso n'est pas connu)
        add(r, new SimpleScript(32015116L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("roll", EffectType.TRIGGER).when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            int die = ctx.rollDie();
                            ctx.state().monstersOnField().stream().filter(m -> m.isFaceUp() && m.data.monster().hasLevel()
                                    && (die == 6 ? ctx.level(m) >= 6 : ctx.level(m) == die)).toList().forEach(ctx::destroy);
                        }).threatensMonsters(MonsterThreat.ANY_MONSTER).build())));
        // Ekibyo Drakmord — The equipped monster cannot attack. Destroy it at the end of its controller's 2nd turn after
        // this card is activated. At that time, this card is returned to the owner's hand.
        // Les tours comptés sont ceux du contrôleur ACTUEL du monstre équipé, en comptant le tour de l'activation s'il est
        // le sien (référence EDOPro : compteur +1 à chaque End Phase de ce joueur, sans chaîne ; destruction quand il
        // atteint 2 : un changement de contrôle ou un tour sauté est donc suivi). La carte ne revient dans la main que si
        // le monstre a bien été détruit.
        add(r, new SimpleScript(69954399L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(ctx.source(), "ekibyo_ends", 0);
                            ctx.setCardCounter(ctx.source(), "shown_ekibyo_left", 2);
                        }).build(),
                EffectDefinition.builder("bound", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                EffectDefinition.builder("count", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!ekibyoEndPhase(ctx, e)) return;
                    int ends = ctx.cardCounter(ctx.source(), "ekibyo_ends") + 1;
                    ctx.setCardCounter(ctx.source(), "ekibyo_ends", ends);
                    ctx.setCardCounter(ctx.source(), "shown_ekibyo_left", Math.max(0, 2 - ends));
                }).build(),
                EffectDefinition.builder("plague", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && ekibyoEndPhase(ctx, e)
                                && ctx.cardCounter(ctx.source(), "ekibyo_ends") == 2)
                        .resolve(ctx -> {
                            CardInstance m = faceUpOnField(ctx.source()) ? ctx.equippedMonster(ctx.source()) : null;
                            if (m == null) return;
                            if (ctx.destroy(m)) ctx.returnToHand(ctx.source());   // avant que l'Équipement ne soit détruit faute de monstre
                        }).threatensMonsters(MonsterThreat.ANY_MONSTER).build())));
        // Destiny Board — When this card and all 4 "Spirit Message" cards are on your field, you win the Duel. During your
        // opponent's End Phase: place the next message (I, N, A, L) from your hand or Deck face-up. When any of these cards
        // leaves the field, send all the others to the GY.
        add(r, new SimpleScript(DESTINY_BOARD, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("message", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.opponent() && !nextMessages(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> options = nextMessages(ctx);
                            if (!faceUpOnField(ctx.source()) || options.isEmpty()) return;
                            CardInstance message = ctx.select("ygocraft.select.spirit_message", options, 1, 1).getFirst();
                            boolean fromDeck = message.zone() == ZoneType.DECK;
                            if (!ctx.placeFaceUp(message)) return;
                            ctx.setCardCounter(ctx.source(), "shown_messages", ctx.cardCounter(ctx.source(), "shown_messages") + 1);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build(),
                EffectDefinition.builder("final", EffectType.CONTINUOUS)
                        .winCondition(ctx -> faceUpOnField(ctx.source()) && messagesOnField(ctx) == MESSAGES.size()).build(),
                EffectDefinition.builder("bond", EffectType.CONTINUOUS).restriction(RestrictionKind.SENT_TO_GRAVEYARD_UNLESS,
                        (ctx, c) -> messagesOnField(ctx) >= ctx.cardCounter(c, "shown_messages")).build())));
        // Spirit Message "I" / "N" / "A" / "L" — can only be placed on the field by the effect of "Destiny Board".
        for (long id : MESSAGES)
            add(r, new SimpleScript(id, List.of(
                    EffectDefinition.builder("placed", EffectType.CONTINUOUS)
                            .restriction(RestrictionKind.PLACED_ONLY_BY_EFFECT, (ctx, c) -> false).build(),
                    EffectDefinition.builder("bond", EffectType.CONTINUOUS).restriction(RestrictionKind.SENT_TO_GRAVEYARD_UNLESS,
                            (ctx, c) -> ctx.state().player(c.controller()).spellTraps().stream()
                                    .anyMatch(b -> b.data.id() == DESTINY_BOARD && b.isFaceUp())).build())));
    }

    /** Jeton Slime (Aqua / EAU / Niveau 1 / 500 / 500). */
    public static final CardData SLIME_TOKEN = CardData.monster(21770261L, "Slime Token", new MonsterData(MonsterFrame.NORMAL,
            java.util.Set.of(), Attribute.WATER, MonsterRace.AQUA, 1, 500, 500), "");

    static void registerBatchE(CardScriptRegistry r) {
        // Jam Breeding Machine — During each of your Standby Phases: Special Summon 1 "Slime Token" in Attack Position. You
        // cannot Summon any monsters, except "Slime Tokens" (but you can Set).
        add(r, new SimpleScript(21770260L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("breed", EffectType.TRIGGER).specialSummons().when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .resolve(ctx -> {
                            if (faceUpOnField(ctx.source())) ctx.specialSummonToken(SLIME_TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }).build(),
                EffectDefinition.builder("only", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CONTROLLER_CANNOT_SUMMON, (ctx, c) -> false).build())));
        // Fusion Gate — While this card is on the field: the turn player can Fusion Summon 1 Fusion Monster, by banishing
        // Fusion Materials listed on it from their hand or field. (effet de Magie, utilisable par les deux joueurs)
        add(r, new SimpleScript(33550694L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("gate", EffectType.IGNITION).specialSummons().eitherPlayer()
                        .condition(com.ygocraft.cards.lob.LobScripts::canFuse)
                        .resolve(ctx -> { if (faceUpOnField(ctx.source())) com.ygocraft.cards.lob.LobScripts.fuse(ctx, true); }).build())));
        // Bait Doll — Target 1 Set card in the Spell & Trap Zone; reveal it, force its activation if it is a Trap, then
        // negate its effect if the activation timing is incorrect, and destroy it. (Otherwise return it face-down.) When
        // this card resolves, shuffle it into the Deck. (Le Piège forcé se résout pendant sa résolution, sans chaîne : EDOPro.)
        add(r, spell(7165085L, Condition.ALWAYS, Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && !c.isFaceUp()
                && c != ctx.source()), ctx -> {
            CardInstance t = ctx.target(0);
            if (ctx.isStillValidTarget(t) && !t.isFaceUp()) {
                boolean forced = t.data.isTrap() && ctx.forceActivation(t);     // choix du contrôleur du Piège d'abord
                ctx.reveal(t);
                if (t.data.isTrap() && !forced) ctx.destroy(t);
            }
            ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner);
        }).destroysTargets("activate"));
        // Spirit Elimination — When monsters in the GY are removed from play, remove monsters on your side of the field
        // from play as substitutes, until the end of this turn.
        add(r, spell(69832741L, Condition.ALWAYS, Targeting.NONE, EffectContext::substituteBanishedMonstersThisTurn));
    }

    // ---------------------------------------------------------------- aides

    /** Ekibyo Drakmord : début de l'End Phase du contrôleur actuel du monstre équipé. */
    private static boolean ekibyoEndPhase(EffectContext ctx, DuelEvent e) {
        CardInstance m = ctx.equippedMonster(ctx.source());
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && m != null && m.controller() == ctx.state().turnPlayer();
    }

    private static List<CardInstance> chosenMonsters(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> chosenOthers(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> !c.data.isMonster() && c != ctx.source()).toList();
    }

    /** Magie choisie par ce Mask of Dispel, si c'est toujours le même exemplaire sur le Terrain. */
    private static CardInstance dispelled(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "link");
        CardInstance s = uid > 0 ? ctx.state().card(uid) : null;
        return s != null && s.zone().isOnField() && s.incarnation() == ctx.cardCounter(ctx.source(), "link_inc") ? s : null;
    }

    /** « Umi » sur le Terrain (A Legendary Ocean, ou le Terrain traité comme « Umi » par Maiden of the Aqua). */
    private static boolean umiOnField(EffectContext ctx) { return ctx.umiOnField(); }

    /** Cartes d'Équipement attachées à un monstre (des deux côtés du Terrain). */
    private static List<CardInstance> equipCards(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (int p = 0; p < 2; p++)
            ctx.state().player(p).spellTraps().stream().filter(c -> c.isFaceUp() && ctx.equippedMonster(c) != null).forEach(out::add);
        return out;
    }

    private static List<CardInstance> myDeadMonsters(EffectContext ctx) {
        return ctx.banishableGraveyardMonsters(EffectParts.CardFilter.ANY);
    }

    /** Skull Lair : bannir autant de monstres de son Cimetière que le Niveau de la cible. */
    private static EffectParts.Cost skullLairCost() {
        return new EffectParts.Cost() {
            public boolean canPay(EffectContext ctx) { return !myDeadMonsters(ctx).isEmpty(); }
            public void pay(EffectContext ctx) { throw new IllegalStateException("choice cost paid without a choice"); }
            public EffectParts.CostChoice choice(EffectContext ctx) {
                int level = ctx.level(ctx.target(0));
                return new EffectParts.CostChoice("ygocraft.select.banish_graveyard", myDeadMonsters(ctx), level, level);
            }
            public void pay(EffectContext ctx, List<CardInstance> chosen) { chosen.forEach(ctx::banish); }
        };
    }

    /** Messages en place, dans l'ordre (I, puis N, puis A, puis L). */
    private static int messagesOnField(EffectContext ctx) {
        List<CardInstance> field = ctx.state().player(ctx.source().controller()).spellTraps();
        int n = 0;
        while (n < MESSAGES.size() && holds(field, MESSAGES.get(n))) n++;
        return n;
    }

    private static boolean holds(List<CardInstance> field, long id) {
        return field.stream().anyMatch(c -> c.isFaceUp() && c.data.id() == id);
    }

    /** Exemplaires (main puis Deck) du prochain message que Destiny Board peut placer. */
    private static List<CardInstance> nextMessages(EffectContext ctx) {
        int n = messagesOnField(ctx);
        if (n >= MESSAGES.size() || ctx.state().player(ctx.controller()).freeSpellTrapZone() < 0) return List.of();
        List<CardInstance> all = new ArrayList<>(ctx.state().player(ctx.controller()).hand());
        all.addAll(ctx.state().player(ctx.controller()).deck());
        return all.stream().filter(c -> c.data.id() == MESSAGES.get(n)).toList();
    }

    private static EffectDefinition banishing(int count, EffectParts.CardFilter filter) {
        return EffectDefinition.builder("procedure", EffectType.CONTINUOUS).banishingProcedure(count, filter).build();
    }

    private static EffectParts.CardFilter inGraveyard(Attribute attribute) {
        return (ctx, c) -> c.data.isMonster() && c.data.monster().attribute() == attribute;
    }

    private static boolean battlePhaseOf(EffectContext ctx, int player) {
        return ctx.state().phase() == Phase.BATTLE && ctx.state().turnPlayer() == player;
    }

    /** Monstres face recto de l'adversaire qui peuvent changer de position (pas les monstres Lien). */
    private static List<CardInstance> turnable(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(m -> m.isFaceUp() && !m.data.monster().isLink()).toList();
    }

    private static void turn(EffectContext ctx, CardInstance m) {
        ctx.changePosition(m, m.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
    }

    private static EffectParts.Cost payLp(int amount) {
        return EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() > amount, ctx -> ctx.payLifePoints(amount));
    }

    /** On répond directement à l'ACTIVATION d'une carte Magie (pas à un effet d'une Magie déjà face recto). */
    private static boolean spellActivation(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.source().data.isSpell() && link.effect().type() == CARD_ACTIVATION;
    }

    /** « Tribute this face-up card to return 1 … » : la carte rendue est choisie à la résolution. */
    private static SimpleScript tributeSelf(long id, java.util.function.Function<EffectContext, List<CardInstance>> options,
                                            java.util.function.BiConsumer<EffectContext, CardInstance> giveBack) {
        return SimpleScript.of(id, EffectDefinition.builder("recall", EffectType.IGNITION)
                .condition(ctx -> !options.apply(ctx).isEmpty())
                .cost(EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp(),
                        ctx -> ctx.tribute(ctx.source()))))
                .resolve(ctx -> {
                    List<CardInstance> cards = options.apply(ctx);
                    if (!cards.isEmpty()) giveBack.accept(ctx, ctx.select("ygocraft.select.recall", cards, 1, 1).getFirst());
                }).build());
    }

    private static boolean faceUpOnField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean isStandby(EffectContext ctx, DuelEvent e, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == player;
    }

    /** Début de la Standby Phase de {@code player}, cette carte face recto sur le Terrain. */
    private static boolean standbyOf(EffectContext ctx, DuelEvent e, int player) {
        return faceUpOnField(ctx.source()) && isStandby(ctx, e, player);
    }

    /** « When an opponent's monster declares an attack » : seulement juste après la déclaration. */
    public static boolean opponentDeclaredAttack(EffectContext ctx) {
        return ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared);
    }

    private static List<CardInstance> myMonsters(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    /** Monstres bannis face recto (une carte bannie face verso n'a pas de nature connue). */
    private static List<CardInstance> banishedMonsters(EffectContext ctx, int player) {
        return ctx.state().player(player).banished().stream().filter(c -> c.isFaceUp() && c.data.isMonster()).toList();
    }

    private static EffectParts.Cost tribute(int count) {
        return EffectParts.Cost.choose("ygocraft.select.tribute", LonScripts::myMonsters, count,
                (ctx, chosen) -> chosen.forEach(ctx::tribute));
    }

    /** « During each of your Standby Phases, pay N LP or destroy this card. » */
    private static EffectDefinition upkeep(int lp) {
        return EffectDefinition.builder("upkeep", EffectType.TRIGGER).when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                .resolve(ctx -> {
                    if (!faceUpOnField(ctx.source())) return;
                    boolean canPay = ctx.state().player(ctx.controller()).lifePoints() > lp;
                    int choice = canPay ? ctx.chooseOption(ctx.controller(), "ygocraft.select.upkeep",
                            List.of("ygocraft.option.pay_" + lp, "ygocraft.option.destroy_card")) : 1;
                    if (choice == 0) ctx.payLifePoints(lp); else ctx.destroy(ctx.source());
                }).build();
    }

    private static SimpleScript standbyLife(long id, int lp, java.util.function.Predicate<CardInstance> position) {
        return SimpleScript.of(id, EffectDefinition.builder("life", EffectType.TRIGGER).recoversLp(com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER)
                .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && ctx.source().zone() == ZoneType.MONSTER_ZONE && position.test(ctx.source()))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() == ZoneType.MONSTER_ZONE && me.isFaceUp() && position.test(me)) ctx.gainLifePoints(ctx.controller(), lp);
                }).build());
    }

    /** Magie ou Piège Continu avec une seule restriction permanente. */
    private static SimpleScript continuous(long id, RestrictionKind kind, EffectParts.CardFilter affected) {
        return new SimpleScript(id, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("rule", EffectType.CONTINUOUS).restriction(kind, affected).build()));
    }

    /** Équipement dont le bonus ATK = DEF change avec le Terrain. */
    private static SimpleScript scalingEquip(long id, java.util.function.ToIntFunction<EffectContext> bonus) {
        return new SimpleScript(id, List.of(equip(Filters.faceUpMonster(), 0, 0),
                EffectDefinition.builder("bonus", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), bonus, bonus).build()));
    }

    private static EffectDefinition equip(EffectParts.CardFilter target, int atk, int def) {
        return EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, target))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, atk, def);
                }).build();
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
}
