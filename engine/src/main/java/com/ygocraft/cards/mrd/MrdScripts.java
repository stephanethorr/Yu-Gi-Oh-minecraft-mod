package com.ygocraft.cards.mrd;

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
        }));
        // Heavy Storm : Destroy all Spell and Trap Cards on the field.
        add(r, spell(19613556L, ctx -> allSpellTraps(ctx).size() > 1, Targeting.NONE,
                ctx -> allSpellTraps(ctx).forEach(ctx::destroy)));
        // Block Attack : Target 1 face-up Attack Position monster your opponent controls ; change it to face-up Defense Position.
        add(r, spell(25880422L, Condition.ALWAYS,
                Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())
                        .and((ctx, c) -> c.position() == BattlePosition.FACE_UP_ATTACK)),
                ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.position() == BattlePosition.FACE_UP_ATTACK)
                        ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                }));
        // Soul Release : Target up to 5 cards in any GY(s) ; banish them.
        add(r, spell(5758500L, Condition.ALWAYS, Targeting.upTo(5, Filters.cardInGraveyard()),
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
                ctx -> ctx.inflictDamage(ctx.opponent(), 500 * ctx.state().player(ctx.opponent()).spellTraps().size())));

        // --- Pièges -------------------------------------------------------------------------------------------------
        // Mirror Force : When an opponent's monster declares an attack: Destroy all your opponent's Attack Position monsters.
        add(r, SimpleScript.of(44095762L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(MrdScripts::opponentJustAttacked)
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream()
                        .filter(m -> m.position() != null && m.position().isAttack()).toList()
                        .forEach(ctx::destroy))
                .build()));
    }

    /**
     * Lot B : effets déclenchés (« Quand… / Si… ») — dommages de combat infligés, envoi au Cimetière, changement de
     * position.
     */
    public static void registerBatchB(CardScriptRegistry r) {
        // White Magical Hat : When this card inflicts Battle Damage to your opponent: they discard 1 random card.
        add(r, trigger(15150365L, MrdScripts::inflictsBattleDamage, ctx -> ctx.discardRandom(ctx.opponent(), 1)));
        // Masked Sorcerer : When this card inflicts Battle Damage to your opponent: draw 1 card.
        add(r, trigger(10189126L, MrdScripts::inflictsBattleDamage, ctx -> ctx.draw(ctx.controller(), 1)));
        // The Bistro Butcher : When this card inflicts Battle Damage to your opponent: your opponent draws 2 cards.
        add(r, trigger(71107816L, MrdScripts::inflictsBattleDamage, ctx -> ctx.draw(ctx.opponent(), 2)));
        // Robbin' Goblin (Piège Continu) : Each time a monster you control inflicts Battle Damage to your opponent,
        // your opponent discards 1 random card.
        add(r, new SimpleScript(88279736L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("goblin", EffectType.TRIGGER)
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && e instanceof DuelEvent.BattleDamage b && b.player() == ctx.opponent() && b.sourceUid() >= 0
                                && ctx.state().card(b.sourceUid()) != null && ctx.state().card(b.sourceUid()).controller() == ctx.controller())
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build())));

        // Sangan : If this card is sent from the field to the GY: Add 1 monster with 1500 or less ATK from your Deck to
        // your hand, but you cannot activate cards, or the effects of cards, with that name for the rest of this turn.
        add(r, trigger(26202165L, MrdScripts::sentFromFieldToGraveyard, ctx -> searchMonster(ctx, true)));
        // Witch of the Black Forest : … with 1500 or less DEF …
        add(r, trigger(78010363L, MrdScripts::sentFromFieldToGraveyard, ctx -> searchMonster(ctx, false)));
        // The Unhappy Maiden : When this card is sent to the GY as a result of battle, the Battle Phase ends immediately.
        add(r, trigger(51275027L, (ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle(),
                EffectContext::endBattlePhase));
        // The Immortal of Thunder — FLIP: gain 3000 LP. When this card is sent from the field to the GY: lose 5000 LP.
        add(r, new SimpleScript(84926738L, List.of(
                EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 3000)).build(),
                EffectDefinition.builder("leave", EffectType.TRIGGER).when(MrdScripts::sentFromFieldToGraveyard)
                        .resolve(ctx -> ctx.inflictDamage(ctx.controller(), 5000)).build())));

        // Crass Clown : When this card is changed from Defense Position to Attack Position: return 1 monster your
        // opponent controls to the hand.
        add(r, SimpleScript.of(93889755L, EffectDefinition.builder("clown", EffectType.TRIGGER)
                .when((ctx, e) -> positionChanged(ctx, e, false, true))
                .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                .resolve(ctx -> ctx.select("ygocraft.select.return_to_hand", ctx.state().player(ctx.opponent()).monsters(), 1, 1)
                        .forEach(ctx::returnToHand))
                .build()));
        // Dream Clown : When this card is changed from Attack Position to face-up Defense Position: destroy 1 monster
        // your opponent controls.
        add(r, SimpleScript.of(13215230L, EffectDefinition.builder("clown", EffectType.TRIGGER)
                .when((ctx, e) -> positionChanged(ctx, e, true, false))
                .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                .resolve(ctx -> ctx.select("ygocraft.select.destroy", ctx.state().player(ctx.opponent()).monsters(), 1, 1)
                        .forEach(ctx::destroy))
                .build()));
        // Tainted Wisdom : If this Attack Position card is changed to face-up Defense Position: Shuffle your Deck.
        add(r, trigger(28725004L, (ctx, e) -> positionChanged(ctx, e, true, false), ctx -> ctx.shuffleDeck(ctx.controller())));
        // Yado Karu : When this card is changed from Attack Position to Defense Position, you can place any number of
        // cards from your hand at the bottom of your Deck in any order.
        add(r, SimpleScript.of(29380133L, EffectDefinition.builder("yado", EffectType.TRIGGER).optional()
                .when((ctx, e) -> positionChanged(ctx, e, true, false))
                .resolve(ctx -> {
                    var hand = ctx.state().player(ctx.controller()).hand();
                    ctx.select("ygocraft.select.deck_bottom", hand, 0, hand.size()).forEach(ctx::sendToDeckBottom);
                })
                .build()));
    }

    // =========================================================================== helpers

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
    private static boolean opponentJustAttacked(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents()) {
            if (e instanceof DuelEvent.AttackDeclared a) {
                CardInstance attacker = ctx.state().card(a.attackerUid());
                if (attacker != null && attacker.controller() == ctx.opponent() && attacker.zone() == ZoneType.MONSTER_ZONE) return true;
            }
        }
        return false;
    }
}
