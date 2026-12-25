package com.ygocraft.cards.special;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Mars à juin 2007 : Duelist Pack Zane Truesdale, promos WC07, Shonen Jump Vol. 5 (4 et 6), Champion Pack 3. */
final class SpecialScriptsAD {
    private SpecialScriptsAD() {}

    static void register(CardScriptRegistry r) {
        // --- DP4 (les Cyberdark de CDIP sont scriptés avec CDIP) -------------------------------
        // Infernal Dragon — End Phase : détruit s'il a attaqué ce tour ; détruit sur le Terrain : Sacrifiez 1 monstre, il revient.
        r.register(SimpleScript.of(47754278L,
                EffectDefinition.builder("track", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), "attacked", ctx.state().turnNumber());
                }).build(),
                EffectDefinition.builder("burnout", TRIGGER).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "attacked") == ctx.state().turnNumber())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }).build(),
                EffectDefinition.builder("rebirth", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                                && m.to() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream().filter(ctx::canBeTributed).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && hasZone(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }).build()));
        // Ruthless Denial — 1 de vos monstres et 1 carte au hasard de la main adverse vont au Cimetière.
        r.register(SimpleScript.of(73148972L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !me(ctx).monsters().isEmpty() && !foeHand(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> mine = me(ctx).monsters();
                    if (mine.isEmpty() || foeHand(ctx).isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.send_to_graveyard", mine, 1, 1).getFirst();
                    ctx.sendToGraveyard(m);
                    List<CardInstance> hand = foeHand(ctx);
                    if (!hand.isEmpty()) ctx.sendToGraveyard(hand.get(ctx.randomIndex(hand.size())));
                }).build()));
        // Return Soul — End Phase : jusqu'à 3 monstres détruits ce tour retournent du Cimetière dans les Decks.
        r.register(SimpleScript.of(10537981L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().phase() == Phase.END && !souls(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = souls(ctx);
                    if (found.isEmpty()) return;
                    List<CardInstance> back = ctx.select("ygocraft.select.shuffle_into_deck", found, 1, Math.min(3, found.size()));
                    back.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                    back.stream().map(c -> c.owner).distinct().forEach(ctx::shuffleDeck);
                }).build()));
        // Damage Polarizer — annule l'activation d'un effet de dommages ; chacun pioche 1.
        r.register(SimpleScript.of(46031686L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(SpecialScriptsAD::damageActivated)
                .resolve(ctx -> {
                    if (ctx.respondingTo() == null) return;
                    ctx.negateActivation(ctx.respondingTo());
                    ctx.draw(ctx.controller(), 1);
                    ctx.draw(ctx.opponent(), 1);
                }).build()));
        // Fusion Guard — annule l'activation d'un effet de dommages ; 1 Fusion au hasard de votre Extra Deck au Cimetière.
        r.register(SimpleScript.of(73026394L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> damageActivated(ctx) && !fusions(ctx).isEmpty())
                .resolve(ctx -> {
                    if (ctx.respondingTo() == null) return;
                    ctx.negateActivation(ctx.respondingTo());
                    List<CardInstance> extra = fusions(ctx);
                    if (!extra.isEmpty()) ctx.sendToGraveyard(extra.get(ctx.randomIndex(extra.size())));
                }).build()));

        // --- WC07 ------------------------------------------------------------------------------
        // Spell Striker — Invocation en bannissant 1 Magie de votre Cimetière ; attaque directe ; vous ne subissez pas ses combats.
        r.register(SimpleScript.of(93187568L,
                EffectDefinition.builder("procedure", CONTINUOUS).banishingProcedure(1,
                        (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isSpell()).alsoNormalSummonable().build(),
                rule("any_card", RestrictionKind.PROCEDURE_BANISHES_ANY_CARD, (ctx, c) -> false),
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                rule("guard", RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, Filters.self())));
        // Exploder Dragon — détruit au combat : détruit son vainqueur ; aucun dommage des combats où il attaque.
        r.register(SimpleScript.of(20586572L,
                rule("safe_self", RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, (ctx, c) -> c == ctx.source() && ctx.attacker() == c),
                rule("safe_foe", RestrictionKind.NO_BATTLE_DAMAGE_FROM, (ctx, c) -> c == ctx.source()),
                EffectDefinition.builder("explode", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && SpecialScriptsK.killer(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = SpecialScriptsK.killer(ctx);
                            if (foe != null && foe.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(foe);
                        }).build()));
        // Destiny HERO - Disk Commander — ressuscité : piochez 2 (une fois par duel) ; pas le tour où il est envoyé au Cimetière.
        r.register(SimpleScript.of(56570271L,
                rule("wait", RestrictionKind.NOT_REVIVED_THE_TURN_SENT, (ctx, c) -> false),
                EffectDefinition.builder("disk", TRIGGER).optional().canMissTiming().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()
                                && ctx.arrivedFrom(ctx.source()) == ZoneType.GRAVEYARD)
                        .condition(ctx -> !ctx.usedOncePerDuel("disk_commander"))
                        .cost(Cost.of(ctx -> !ctx.usedOncePerDuel("disk_commander"), ctx -> ctx.markUsedOncePerDuel("disk_commander")))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));

        // --- Jump ------------------------------------------------------------------------------
        // Elemental HERO Stratos — à l'Invocation : détruire des Magies/Pièges (autant que vos autres HERO) ou chercher un HERO.
        r.register(SimpleScript.of(40044918L,
                EffectDefinition.builder("stratos#destroy", TRIGGER).optional().canMissTiming().destroysSpellTraps(ctx -> true)
                        .threatensTraps((ctx, p) -> backrow(ctx).stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                        .when(SpecialScriptsAD::arrived)
                        .condition(ctx -> otherHeroes(ctx) > 0 && !backrow(ctx).isEmpty())
                        .resolve(ctx -> {
                            int n = Math.min(otherHeroes(ctx), backrow(ctx).size());
                            if (n > 0) ctx.destroyAll(ctx.select("ygocraft.select.destroy", backrow(ctx), 1, n));
                        }).build(),
                EffectDefinition.builder("stratos#search", TRIGGER).optional().canMissTiming()
                        .when(SpecialScriptsAD::arrived)
                        .condition(ctx -> !deckHeroes(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deckHeroes(ctx);
                            if (found.isEmpty()) return;
                            ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));
        // Elemental HERO Ocean — à votre Standby Phase : 1 « HERO » de votre Terrain ou Cimetière revient en main.
        r.register(SimpleScript.of(37195861L, EffectDefinition.builder("tide", TRIGGER).optional().oncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && up(ctx.source())
                        && ctx.state().turnPlayer() == ctx.controller())
                .target(Targeting.exactly(1, (ctx, c) -> hero(c) && (up(c) && c.controller() == ctx.controller()
                        || c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // --- CP03 ------------------------------------------------------------------------------
        // Magicians Unite — 2 Magiciens en Attaque : l'un passe à 3000 ATK, les autres Magiciens n'attaquent plus ce tour.
        r.register(SimpleScript.of(36045450L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> me(ctx).monsters().stream().filter(c -> attackingMage(ctx, c)).count() >= 2)
                .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.controller() && attackingMage(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.setFinalAtkThisTurn(t, 3000);
                    int me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c != t && c.controller() == me
                            && c2.race(c) == MonsterRace.SPELLCASTER);
                }).build()));
    }

    private static List<CardInstance> foeHand(EffectContext ctx) { return ctx.state().player(ctx.opponent()).hand(); }

    private static com.ygocraft.engine.state.PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean hasZone(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean hero(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "HERO"); }

    private static List<CardInstance> souls(EffectContext ctx) {
        List<CardInstance> found = new ArrayList<>();
        for (int p = 0; p < 2; p++) for (CardInstance c : ctx.state().player(p).graveyard())
            if (c.data.isMonster() && ctx.destroyedOnFieldThisTurn(c)) found.add(c);
        return found;
    }

    private static boolean damageActivated(EffectContext ctx) {
        return ctx.respondingTo() != null
                && (ctx.wouldInflictDamage(ctx.respondingTo(), 0) || ctx.wouldInflictDamage(ctx.respondingTo(), 1));
    }

    private static List<CardInstance> fusions(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION).toList();
    }

    private static boolean arrived(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP;
    }

    private static int otherHeroes(EffectContext ctx) {
        return (int) me(ctx).monsters().stream().filter(c -> c != ctx.source() && c.isFaceUp() && hero(c)).count();
    }

    private static List<CardInstance> backrow(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE).toList();
    }

    private static List<CardInstance> deckHeroes(EffectContext ctx) {
        return me(ctx).deck().stream().filter(SpecialScriptsAD::hero).toList();
    }

    private static boolean attackingMage(EffectContext ctx, CardInstance c) {
        return up(c) && c.position().isAttack() && ctx.race(c) == MonsterRace.SPELLCASTER;
    }
}
