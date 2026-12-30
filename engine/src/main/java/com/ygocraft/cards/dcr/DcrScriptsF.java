package com.ygocraft.cards.dcr;

import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/**
 * DCR, lot F (24g-4b-2) : restrictions continues (Goblin of Greed, Sasuke Samurai #2), Spirit (Tsukuyomi), combat
 * (Reflect Bounder, D.D. Warrior Lady), Cyber Raider et les monstres à « effet au choix après des dégâts de combat »
 * (Dark Scorpion x3, Mefist, Vampire Lord).
 * Primitives : {@code NO_DISCARD_COSTS}, {@code CANNOT_BE_ACTIVATED} étendu aux effets des Magies/Pièges, et groupe
 * d'effets exclusifs par clé {@code groupe#nom} (un seul des déclencheurs du groupe est activé : « Activate 1 of these effects »).
 */
public final class DcrScriptsF {
    private DcrScriptsF() {}

    static final long DON_ZALOOG = 76922029L;
    private static final String VAMPIRE_TURN = "vampire_turn";   // Vampire Lord : tour de sa résurrection

    static void register(CardScriptRegistry r) {
        // Goblin of Greed — As long as this card remains face-up on your side of the field, neither player can activate an
        // effect by discarding from his/her hand.
        add(r, SimpleScript.of(425934L, EffectDefinition.builder("greed", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.NO_DISCARD_COSTS, Filters.self()).build()));

        // Sasuke Samurai #2 — Once per turn, during your Main Phase, you can pay 800 Life Points. If you do this, until the
        // End Phase, Spell and Trap Cards cannot be activated.
        add(r, SimpleScript.of(11760174L, EffectDefinition.builder("sasuke", EffectType.IGNITION).oncePerTurn()
                .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 800, ctx -> ctx.payLifePoints(800)))
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, (c2, c) -> c.data.isSpell() || c.data.isTrap()))
                .build()));

        // Tsukuyomi — Cannot be Special Summoned. If this card is Normal Summoned or flipped face-up: Target 1 face-up
        // monster on the field; change that target to face-down Defense Position. Once per turn, during the End Phase, if
        // this card was Normal Summoned or flipped face-up this turn: Return it to the hand.
        add(r, new SimpleScript(34853266L, com.ygocraft.cards.lod.LodScripts.spirit(
                EffectDefinition.builder("tsukuyomi", EffectType.TRIGGER).when(DcrScriptsF::normalSummonedOrFlipped)
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                        }).threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER).build())));

        // Reflect Bounder — Before damage calculation, if this card is being attacked by an opponent's monster, and was in
        // face-up Attack Position at the start of the Damage Step: Inflict damage to your opponent equal to the attacking
        // monster's ATK. If you do, after damage calculation: Destroy this card.
        add(r, new SimpleScript(2851070L, List.of(
                EffectDefinition.builder("reflect", EffectType.TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION
                                && ctx.attackTarget() == ctx.source() && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                                && ctx.source().position() == BattlePosition.FACE_UP_ATTACK && ctx.attacker().zone() == ZoneType.MONSTER_ZONE)
                        .resolve(ctx -> {
                            CardInstance a = ctx.attacker();
                            if (a == null || a.zone() != ZoneType.MONSTER_ZONE || ctx.source().zone() != ZoneType.MONSTER_ZONE) return;
                            ctx.inflictDamage(ctx.opponent(), Math.max(0, ctx.effectiveAtk(a)));
                            ctx.setCardCounter(ctx.source(), "bounder", ctx.state().turnNumber());
                        }).build(),
                EffectDefinition.builder("bounder_end", EffectType.TRIGGER).threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && ctx.cardCounter(ctx.source(), "bounder") == ctx.state().turnNumber()
                                && ctx.source().zone() == ZoneType.MONSTER_ZONE)
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), "bounder", 0);
                            if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.destroy(ctx.source());
                        }).build())));

        // D.D. Warrior Lady — After damage calculation, when this card battles an opponent's monster: You can banish that
        // monster, also banish this card. (Le moteur détruit les monstres avant de relever les déclencheurs : le monstre
        // adverse est retenu à la déclaration d'attaque, et banni même s'il est déjà au Cimetière ; Lady aussi.)
        add(r, banishAfterBattle(7572887L, true));

        // Cyber Raider — If this card is Summoned: Activate 1 of these effects. ● Target 1 Equip Card on the field; destroy
        // that target. ● Target 1 Equip Card on the field; equip that target to this card. (« Equip Card » : Magie
        // d'Équipement face recto équipée à un monstre, ou Union équipée.)
        add(r, new SimpleScript(39978267L, List.of(
                EffectDefinition.builder("raider#destroy", EffectType.TRIGGER).destroysTargets()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                        .target(Targeting.exactly(1, (ctx, c) -> equipOnField(ctx, c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build(),
                EffectDefinition.builder("raider#equip", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                        .target(Targeting.exactly(1, (ctx, c) -> equipOnField(ctx, c) && ctx.equippedMonster(c) != ctx.source()
                                && ctx.canEquipTo(c, ctx.source())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp()
                                    && !ctx.moveEquip(t, ctx.source())) ctx.destroy(t);
                        }).build())));

        // ---- « When this card inflicts Battle Damage to your opponent, you can activate 1 of these effects »

        // Dark Scorpion - Chick the Yellow — ● Target 1 card on the field; return that target to the hand. ● Look at the top
        // card of their Deck, then return it to the top or bottom of the Deck.
        add(r, new SimpleScript(61587183L, List.of(
                scorpion("chick#bounce").target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build(),
                scorpion("chick#peek").condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> deck = ctx.state().player(ctx.opponent()).deck();
                            if (deck.isEmpty()) return;
                            CardInstance top = deck.getFirst();
                            ctx.selectRevealed("ygocraft.select.scorpion_peek", List.of(top), 1, 1);
                            if (ctx.chooseOption(ctx.controller(), "ygocraft.select.scorpion_peek_where",
                                    List.of("ygocraft.option.deck_top", "ygocraft.option.deck_bottom")) == 1) ctx.sendToDeckBottom(top);
                        }).build())));

        // Dark Scorpion - Gorg the Strong — ● Target 1 monster your opponent controls; return that target to the top of the
        // Deck. ● Send the top card of their Deck to the Graveyard.
        add(r, new SimpleScript(48768179L, List.of(
                scorpion("gorg#top").target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }).build(),
                scorpion("gorg#mill").condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 1)).build())));

        // Dark Scorpion - Meanae the Thorn — ● Add 1 "Dark Scorpion" card from your Deck to your hand. ● Target 1 "Dark
        // Scorpion" card in your Graveyard; add that target to your hand.
        add(r, new SimpleScript(74153887L, List.of(
                scorpion("meanae#deck").condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(DcrScriptsF::isDarkScorpion))
                        .resolve(ctx -> {
                            List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(DcrScriptsF::isDarkScorpion).toList();
                            if (found.isEmpty()) return;
                            ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                scorpion("meanae#grave").target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> isDarkScorpion(c))))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build())));

        // Mefist the Infernal General — If this card attacks a Defense Position monster, inflict piercing battle damage. If
        // this card inflicts battle damage to your opponent: Make your opponent discard 1 random card.
        add(r, new SimpleScript(46820049L, List.of(
                EffectDefinition.builder("pierce", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING, Filters.self()).build(),
                EffectDefinition.builder("discard", EffectType.TRIGGER).makesDiscard()
                        .when(DcrScriptsF::dealtBattleDamage)
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build())));

        // Vampire Lord — If this card inflicts battle damage to your opponent: Declare 1 type of card (Monster, Spell, or
        // Trap); your opponent sends 1 card of that type from their Deck to the GY. Once per turn, during your next Standby
        // Phase after this card in your possession was destroyed and sent to your GY by an opponent's card effect: Special
        // Summon this card from the GY.
        add(r, new SimpleScript(53839837L, List.of(
                EffectDefinition.builder("vampire", EffectType.TRIGGER)
                        .when(DcrScriptsF::dealtBattleDamage)
                        .cost(EffectParts.Cost.declaring(EffectParts.Cost.of(ctx -> true, ctx -> { }), "ygocraft.select.vampire_declare",
                                ctx -> List.of("ygocraft.option.card_monster", "ygocraft.option.card_spell", "ygocraft.option.card_trap")))
                        .resolve(ctx -> {
                            int type = ctx.costValue();
                            List<CardInstance> deck = ctx.state().player(ctx.opponent()).deck().stream()
                                    .filter(c -> type == 0 ? c.data.isMonster() : type == 1 ? c.data.isSpell() : c.data.isTrap()).toList();
                            if (deck.isEmpty()) return;
                            ctx.select(ctx.opponent(), "ygocraft.select.vampire_send", deck, 1, 1).forEach(ctx::sendToGraveyard);
                        }).build(),
                // destruction notée sans chaîne (n° du prochain tour du propriétaire), puis déclencheur à sa Standby Phase
                // (EDOPro : maillon SPECIAL_SUMMON, que Royal Oppression peut annuler)
                EffectDefinition.builder("marked", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    CardInstance me = ctx.source();
                    if (e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == me.uid
                            && me.zone() == ZoneType.GRAVEYARD && ctx.sentToGraveyardByOpponentThisTurn(me))
                        ctx.setCardCounter(me, VAMPIRE_TURN, ctx.state().turnNumber() + (ctx.state().turnPlayer() == me.owner ? 2 : 1));
                })).build(),
                EffectDefinition.builder("revive", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.source().owner
                                && ctx.cardCounter(ctx.source(), VAMPIRE_TURN) == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD)
                                ctx.specialSummon(ctx.source(), ctx.source().owner, BattlePosition.FACE_UP_ATTACK);
                        }).build())));
    }

    // ------------------------------------------------------------------ aides

    /** Dark Scorpion : « When this card inflicts Battle Damage to your opponent, you can activate 1 of these effects ». */
    private static EffectDefinition.Builder scorpion(String key) {
        return EffectDefinition.builder(key, EffectType.TRIGGER).optional().canMissTiming().when(DcrScriptsF::dealtBattleDamage);
    }

    private static boolean dealtBattleDamage(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent();
    }

    private static boolean isDarkScorpion(CardInstance c) {
        return c.data.id() == DON_ZALOOG || Filters.isArchetype(c, "Dark Scorpion");
    }

    private static boolean equipOnField(EffectContext ctx, CardInstance c) {
        // une Union équipée est une carte d'Équipement (EDOPro : elle devient TYPE_EQUIP) : ciblable aussi
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && (c.data.isSpell() && c.data.spellType() == SpellType.EQUIP || c.data.isMonster())
                && ctx.equippedMonster(c) != null;
    }

    /** Le monstre adverse retenu à la déclaration d'attaque, s'il a bien subi le calcul des dommages (Terrain ou Cimetière). */
    /** « After damage calculation, when this card battles a monster: banish that monster, also banish this card » (Lady : au choix). */
    public static SimpleScript banishAfterBattle(long id, boolean optional) {
        EffectDefinition.Builder banish = EffectDefinition.builder("banish", EffectType.TRIGGER);
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("track", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    int foe = a.attackerUid() == ctx.source().uid ? a.targetUid() : a.targetUid() == ctx.source().uid ? a.attackerUid() : 0;
                    ctx.setCardCounter(ctx.source(), "lady_foe", foe > 0 ? foe : 0);
                })).build(),
                (optional ? banish.optional() : banish).canMissTiming().allowedInDamageStep()
                        .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && ladyFoe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = ladyFoe(ctx);
                            ctx.setCardCounter(ctx.source(), "lady_foe", 0);
                            if (foe != null) ctx.banish(foe);
                            if (ctx.source().zone() == ZoneType.MONSTER_ZONE || ctx.source().zone() == ZoneType.GRAVEYARD) ctx.banish(ctx.source());
                        }).build()));
    }

    private static CardInstance ladyFoe(EffectContext ctx) {
        // déjà au Cimetière (détruite au combat) : le compteur est celui de sa vie précédente
        int uid = ctx.cardCounter(ctx.source(), "lady_foe");
        if (uid == 0 && ctx.source().zone() == ZoneType.GRAVEYARD) uid = ctx.previousCardCounter(ctx.source(), "lady_foe");
        CardInstance foe = uid == 0 ? null : ctx.state().card(uid);
        if (foe == null) return null;
        boolean here = foe.zone() == ZoneType.MONSTER_ZONE || foe.zone() == ZoneType.GRAVEYARD;
        boolean me = ctx.source().zone() == ZoneType.MONSTER_ZONE || ctx.source().zone() == ZoneType.GRAVEYARD;
        return here && me ? foe : null;
    }

    private static boolean normalSummonedOrFlipped(EffectContext ctx, DuelEvent e) {
        if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
            return s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP;
        return e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                && p.position().isFaceUp();
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        DcrScripts.SCRIPTED.add(s.cardId());
    }
}
