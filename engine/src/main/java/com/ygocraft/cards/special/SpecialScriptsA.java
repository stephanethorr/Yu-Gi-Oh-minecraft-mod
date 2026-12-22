package com.ygocraft.cards.special;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** Starter Deck: Kaiba (SDK) et Starter Deck: Yugi (SDY). */
final class SpecialScriptsA {
    private SpecialScriptsA() {}

    static void register(CardScriptRegistry r) {
        // --- Magies ---------------------------------------------------------------------------
        // Invigoration : équipée à un monstre EARTH, +400 ATK / -200 DEF. Sword of Dark Destruction : DARK, mêmes valeurs.
        r.register(equip(98374133L, Attribute.EARTH));
        r.register(equip(37120512L, Attribute.DARK));
        // De-Spell — Target 1 face-up Spell, or 1 Set Spell/Trap ; destroy it if it is a Spell. (If Set, reveal it.)
        r.register(SimpleScript.of(19159413L, EffectDefinition.builder("activate", CARD_ACTIVATION).destroysTargets()
                .target(Targeting.exactly(1, Filters.setOrFaceUpSpell().and(Filters.notSelf())))
                .destroysSpellTraps(Condition.ALWAYS)
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    if (!t.isFaceUp()) ctx.reveal(t);
                    if (ctx.isSpellCard(t)) ctx.destroy(t);
                }).build()));
        // The Inexperienced Spy — Select and see 1 card in your opponent's hand (montrée à vous seul).
        r.register(SimpleScript.of(81820689L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .resolve(ctx -> look(ctx, ctx.select("ygocraft.select.opponent_hand", ctx.state().player(ctx.opponent()).hand(), 1, 1))).build()));
        // Ancient Telescope — See the top 5 cards of your opponent's Deck, same order.
        r.register(SimpleScript.of(17092736L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                .resolve(ctx -> look(ctx, ctx.state().player(ctx.opponent()).deck().stream().limit(5).toList())).build()));
        // The Flute of Summoning Dragon — Special Summon up to 2 Dragons from your hand, "Lord of D." being on the field.
        r.register(SimpleScript.of(43973174L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> lordOfDOnField(ctx) && !dragonsInHand(ctx).isEmpty() && monsterRoom(ctx) > 0)
                .resolve(ctx -> {
                    if (!lordOfDOnField(ctx)) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", dragonsInHand(ctx), 1, Math.min(2, monsterRoom(ctx)));
                    var positions = chosen.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                }).build()));
        // Dian Keto the Cure Master — +1000 LP.
        r.register(SimpleScript.of(84257639L, EffectDefinition.builder("activate", CARD_ACTIVATION).recoversLp(EffectParts.DamageThreat.CONTROLLER)
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 1000)).build()));
        // Card Destruction — Both players discard their hands, then each draws the same number.
        r.register(SimpleScript.of(72892473L, EffectDefinition.builder("activate", CARD_ACTIVATION).makesDiscard().drawsCards()
                .condition(ctx -> {
                    PlayerState me = ctx.state().player(ctx.controller()), foe = ctx.state().player(ctx.opponent());
                    int mine = (int) me.hand().stream().filter(c -> c != ctx.source()).count();
                    return mine + foe.hand().size() > 0 && me.deck().size() >= mine && (foe.hand().isEmpty() || !foe.deck().isEmpty());
                })
                .resolve(ctx -> {
                    List<CardInstance> mine = List.copyOf(ctx.state().player(ctx.controller()).hand());
                    List<CardInstance> theirs = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                    mine.forEach(ctx::discard);
                    theirs.forEach(ctx::discard);
                    ctx.then();
                    if (!mine.isEmpty()) ctx.draw(ctx.controller(), mine.size());
                    if (!theirs.isEmpty()) ctx.draw(ctx.opponent(), theirs.size());
                }).build()));
        // Soul Exchange — Target 1 monster your opponent controls ; this turn, if you Tribute a monster, you must Tribute it,
        // as if you controlled it. You cannot conduct your Battle Phase the turn you activate this card.
        r.register(SimpleScript.of(68005187L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .cost(EffectParts.Cost.of(ctx -> ctx.state().phase() != Phase.MAIN2, EffectContext::noBattlePhaseThisTurn))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.borrowForTribute(ctx.target(0)); }).build()));
        // Last Will — If a monster on your side of the field was sent to your Graveyard this turn, you can Special Summon 1
        // monster with 1500 or less ATK from your Deck once during this turn.
        r.register(new SimpleScript(85602018L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                        .resolve(ctx -> { if (!ctx.ownMonsterSentToGraveyardThisTurn() || !lastWill(ctx)) ctx.markUsedOncePerDuel(willKey(ctx, "waiting")); }).build(),
                // shortcut: proposé à chaque nouvel envoi au Cimetière du tour, un bouton libre demanderait un effet activable du Cimetière
                EffectDefinition.builder("later", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE && m.to() == ZoneType.GRAVEYARD
                                && ctx.usedOncePerDuel(willKey(ctx, "waiting")) && !ctx.usedOncePerDuel(willKey(ctx, "done")) && ctx.state().card(m.uid()) != null
                                && ctx.state().card(m.uid()).owner == ctx.controller()
                                && ctx.controllerWhenItLeftTheField(ctx.state().card(m.uid())) == ctx.controller()
                                && !weakMonstersInDeck(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> { if (lastWill(ctx)) ctx.markUsedOncePerDuel(willKey(ctx, "done")); }).build())));

        // --- Monstres -------------------------------------------------------------------------
        // Trap Master — FLIP: 1 Trap on the field, destroy it (Set : regardée, détruite seulement si c'est un Piège).
        r.register(SimpleScript.of(46461247L, EffectDefinition.builder("flip", EffectType.FLIP)
                .target(Targeting.exactly(1, Filters.setOrFaceUpTrap())).threatensTraps(LobScripts::targetsTrapOf).destroysTargets()
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.data.isTrap()) ctx.destroy(t);
                }).build()));
        // The Wicked Worm Beast — Returned to the owner's hand during the End Phase of your turn.
        r.register(SimpleScript.of(6285791L, EffectDefinition.builder("return", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.state().turnPlayer() == ctx.controller()
                        && faceUpMonster(ctx.source()))
                .resolve(ctx -> { if (faceUpMonster(ctx.source())) ctx.returnToHand(ctx.source()); }).build()));
        // Lord of D. — Neither player can target Dragon monsters on the field with card effects.
        r.register(SimpleScript.of(17985575L, EffectDefinition.builder("dragons", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CANNOT_BE_TARGETED, (ctx, c) -> faceUpMonster(c) && ctx.race(c) == MonsterRace.DRAGON).build()));
        // Mysterious Puppeteer — Each time a monster is Normal or Flip Summoned: +500 LP.
        r.register(SimpleScript.of(54098121L, EffectDefinition.builder("puppets", EffectType.TRIGGER).recoversLp(EffectParts.DamageThreat.CONTROLLER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() != ctx.source().uid && faceUpMonster(ctx.source())
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 500)).build()));
        // The Stern Mystic — FLIP: Reveal all face-down cards on the field, then return them to their positions.
        r.register(SimpleScript.of(87557188L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && !c.isFaceUp()).toList().forEach(ctx::reveal)).build()));
        // Wall of Illusion — If this card is attacked by a monster, after damage calculation: Return that monster to the hand.
        r.register(new SimpleScript(13945283L, List.of(
                EffectDefinition.builder("attacked", EffectType.CONTINUOUS)
                        .onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                            if (e instanceof DuelEvent.AttackDeclared) ctx.setCardCounter(ctx.source(), "attacker", 0);
                        }))
                        .afterBeingAttacked((ctx, atk) -> ctx.setCardCounter(ctx.source(), "attacker", atk.uid)).build(),
                EffectDefinition.builder("return", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> attacker(ctx) != null && (e instanceof DuelEvent.CardDestroyed d
                                ? d.uid() == ctx.source().uid && d.byBattle()
                                : e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION && faceUpMonster(ctx.source())))
                        .resolve(ctx -> {
                            CardInstance atk = attacker(ctx);
                            if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.setCardCounter(ctx.source(), "attacker", 0);
                            if (atk != null) ctx.returnToHand(atk);
                        }).build())));

        // --- Pièges ---------------------------------------------------------------------------
        // Reinforcements : +500 ATK. Castle Walls : +500 DEF, jusqu'à la fin du tour.
        r.register(boost(17814387L, 500, 0));
        r.register(boost(44209392L, 0, 500));
        // Just Desserts — 500 damage to your opponent for each monster they control.
        r.register(SimpleScript.of(24068492L, EffectDefinition.builder("activate", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500 * ctx.state().player(ctx.opponent()).monsters().size())).build()));
        // Waboku — You take no battle damage from your opponent's monsters this turn, your monsters cannot be destroyed by battle.
        r.register(SimpleScript.of(12607053L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .resolve(ctx -> {
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, Filters.controlledByOpponent());
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.controlledByYou());
                }).build()));
        // Reverse Trap — Until the End Phase, all effects that add or subtract ATK or DEF are reversed.
        r.register(SimpleScript.of(77622396L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.STAT_CHANGES_REVERSED, Filters.monsterOnField())).build()));
        // Ultimate Offering — During your Main Phase or your opponent's Battle Phase: You can pay 500 LP ; immediately after
        // this effect resolves, Normal Summon/Set 1 monster.
        r.register(new SimpleScript(80604091L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("offering", EffectType.QUICK).cost(EffectParts.Cost.payLp(500))
                        .condition(ctx -> (ctx.state().turnPlayer() == ctx.controller() ? ctx.state().phase().isMain() : ctx.state().phase() == Phase.BATTLE)
                                && ctx.normalSummonableNow().size() > ctx.state().chain().links().stream()     // pas plus d'activations que de monstres
                                        .filter(l -> l.effect().key().equals("offering") && l.controller() == ctx.controller()).count())
                        .resolve(ctx -> { if (ctx.source().zone().isOnField() && ctx.source().isFaceUp()) ctx.normalSummonNow(); }).build())));
    }

    private static SimpleScript equip(long id, Attribute a) {
        EffectParts.CardFilter bearer = Filters.faceUpMonster().and((ctx, c) -> ctx.hasAttribute(c, a));
        return new SimpleScript(id, List.of(MrdScripts.equipActivation(bearer, 400, -200), LobScripts.equipOnlyTo(bearer)));
    }

    private static SimpleScript boost(long id, int atk, int def) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                        ctx.modifyStatsUntil(ctx.target(0), atk, def, EffectContext.Until.END_OF_TURN);
                }).build());
    }

    /** Le contrôleur (lui seul) voit ces cartes, qui restent où elles sont. */
    private static void look(EffectContext ctx, List<CardInstance> cards) { ctx.selectRevealed("ygocraft.select.look_at", cards, 0, 1); }

    private static boolean faceUpMonster(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean lordOfDOnField(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp() && Filters.hasName(c, "Lord of D."));
    }

    private static List<CardInstance> dragonsInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Monstres que le contrôleur peut encore placer (2 au plus) : zones libres et limite de Kaiser Colosseum. */
    private static int monsterRoom(EffectContext ctx) {
        PlayerState me = ctx.state().player(ctx.controller());
        int free = 0;
        for (int i = 0; i < PlayerState.MONSTER_ZONES; i++) if (me.monsterZoneUsable(i)) free++;
        return free == 0 || !me.roomForMonster(0) ? 0 : free == 1 || !me.roomForMonster(-1) ? 1 : 2;
    }

    private static List<CardInstance> weakMonstersInDeck(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().atk() <= 1500 && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Last Will : la carte est partie au Cimetière, une marque « ce tour » posée sur elle serait oubliée. */
    private static String willKey(EffectContext ctx, String what) { return "last_will_" + what + ctx.source().uid + ":" + ctx.state().turnNumber(); }

    /** Last Will : Invocation facultative depuis le Deck. @return faux si rien n'a été Invoqué */
    private static boolean lastWill(EffectContext ctx) {
        if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return false;
        List<CardInstance> pick = new ArrayList<>(ctx.select("ygocraft.select.special_summon", weakMonstersInDeck(ctx), 0, 1));
        if (pick.isEmpty()) return false;
        ctx.specialSummon(pick.getFirst(), ctx.controller(), ctx.choosePosition(pick.getFirst()));
        ctx.shuffleDeck(ctx.controller());
        return true;
    }

    /** Wall of Illusion : monstre qui vient d'attaquer cette carte (même détruite par ce combat), s'il est encore sur le Terrain. */
    private static CardInstance attacker(EffectContext ctx) {
        CardInstance me = ctx.source();
        int uid = me.zone() == ZoneType.MONSTER_ZONE ? ctx.cardCounter(me, "attacker") : ctx.previousCardCounter(me, "attacker");
        CardInstance atk = uid > 0 ? ctx.state().card(uid) : null;
        return atk != null && atk.zone() == ZoneType.MONSTER_ZONE ? atk : null;
    }
}
