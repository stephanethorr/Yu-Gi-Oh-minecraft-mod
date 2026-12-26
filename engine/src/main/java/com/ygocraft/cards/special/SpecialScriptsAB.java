package com.ygocraft.cards.special;

import com.ygocraft.cards.crv.CrvScriptsE;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** DP03 (Jaden Yuki 2), DP05 (Aster Phoenix) — février 2007. */
final class SpecialScriptsAB {
    private SpecialScriptsAB() {}

    private static final String EHERO = "Elemental HERO", DHERO = "Destiny HERO", MALICIOUS = "Destiny HERO - Malicious";

    static void register(CardScriptRegistry r) {
        heroes(r);
        destiny(r);
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static EffectDefinition.Builder act() { return EffectDefinition.builder("activate", CARD_ACTIVATION); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean dhero(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, DHERO); }

    private static void heroes(CardScriptRegistry r) {
        // Card Trooper — une fois par tour, envoyez 1 à 3 cartes du dessus du Deck au Cimetière : +500 ATK chacune ce tour.
        // Détruit et envoyé à votre Cimetière : piochez 1 carte.
        r.register(new SimpleScript(85087012L, List.of(
                EffectDefinition.builder("mill", IGNITION).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && !me(ctx).deck().isEmpty())
                        .resolve(ctx -> {
                            int max = Math.min(3, me(ctx).deck().size());
                            if (max == 0) return;
                            int n = 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.mill_count",
                                    List.of("ygocraft.option.mill_1", "ygocraft.option.mill_2", "ygocraft.option.mill_3").subList(0, max));
                            int before = me(ctx).graveyard().size();
                            ctx.sendTopOfDeckToGraveyard(ctx.controller(), n);
                            int sent = me(ctx).graveyard().size() - before;
                            if (sent > 0 && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                                ctx.modifyStatsUntil(ctx.source(), 500 * sent, 0, EffectContext.Until.END_OF_TURN);
                        }).build(),
                EffectDefinition.builder("draw", TRIGGER).drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.destroyedOnFieldThisTurn(ctx.source())
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build())));

        // Light Laser — Guerrier LUMIÈRE seulement ; à la fin de la Damage Step, bannit le monstre qu'il a combattu.
        CardFilter lightWarrior = (ctx, c) -> ctx.race(c) == MonsterRace.WARRIOR && ctx.hasAttribute(c, Attribute.LIGHT);
        r.register(new SimpleScript(11471117L, List.of(
                MrdScripts.equipActivation(Filters.faceUpMonster().and(lightWarrior), 0, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(lightWarrior),
                EffectDefinition.builder("laser_track", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m == null || !(e instanceof DuelEvent.AttackDeclared a)) return;
                    int foe = a.attackerUid() == m.uid ? a.targetUid() : a.targetUid() == m.uid ? a.attackerUid() : 0;
                    ctx.setCardCounter(ctx.source(), "laser", Math.max(foe, 0));
                }).build(),
                EffectDefinition.builder("laser", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && lasered(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = lasered(ctx);
                            ctx.setCardCounter(ctx.source(), "laser", 0);
                            if (foe != null) ctx.banish(foe);
                        }).build())));

        // Burial from a Different Dimension — jusqu'à 3 monstres bannis retournent au Cimetière.
        r.register(SimpleScript.of(48976825L, act()
                .target(new Targeting(1, 3, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.data.isMonster()))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::sendToGraveyard))
                .build()));

        // Edge Hammer — sacrifiez Bladedge : détruit 1 monstre adverse et inflige son ATK d'origine.
        r.register(SimpleScript.of(84361420L, act().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .cost(tribute("Elemental HERO Bladedge"))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int atk = ctx.originalAtk(t);
                    if (!ctx.destroy(t)) return;
                    ctx.then();
                    ctx.inflictDamage(ctx.opponent(), atk);
                }).build()));

        // Kid Guard — à une attaque adverse, sacrifiez Hero Kid : annule l'attaque puis cherche un Elemental HERO.
        r.register(SimpleScript.of(10759529L, act()
                .condition(ctx -> MrdScripts.opponentJustAttacked(ctx) && !heroesInDeck(ctx).isEmpty())
                .cost(tribute("Hero Kid"))
                .resolve(ctx -> {
                    List<CardInstance> found = heroesInDeck(ctx);
                    CardInstance pick = found.isEmpty() ? null : ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                    if (!ctx.negateAttack() || pick == null) return;
                    ctx.then();
                    ctx.returnToHand(pick);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    private static Cost tribute(String name) {
        return Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                .filter(c -> c.isFaceUp() && Filters.hasName(c, name) && ctx.canBeTributed(c)).toList(), 1,
                (ctx, one) -> one.forEach(ctx::tribute));
    }

    private static List<CardInstance> heroesInDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, EHERO)).toList();
    }

    /** Le monstre qu'affronte le porteur du Light Laser, s'il est encore là. */
    private static CardInstance lasered(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "laser");
        CardInstance foe = uid > 0 ? ctx.state().card(uid) : null;
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE
                && ctx.source().isFaceUp() && ctx.equippedMonster(ctx.source()) != null ? foe : null;
    }

    private static void destiny(CardScriptRegistry r) {
        // Destiny HERO - Malicious — bannissez-le du Cimetière : Invoquez un autre Malicious du Deck.
        r.register(SimpleScript.of(9411399L, EffectDefinition.builder("grave_malice", IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && !malicious(ctx).isEmpty())
                .cost(Cost.banishing(Cost.of(EffectContext::canBanishFromGraveyard, ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> summonFromDeck(ctx, malicious(ctx))).build()));

        // Destiny Draw — défaussez 1 Destiny HERO : piochez 2 cartes.
        r.register(SimpleScript.of(45809008L, act().drawsCards().condition(ctx -> me(ctx).deck().size() >= 2)
                .cost(Cost.choose("ygocraft.select.discard", ctx -> me(ctx).hand().stream().filter(SpecialScriptsAB::dhero).toList(),
                        1, (ctx, one) -> one.forEach(ctx::discard)))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));

        // Over Destiny — Invoque du Deck un Destiny HERO de Niveau au plus la moitié de la cible ; détruit en End Phase.
        r.register(SimpleScript.of(72204747L, act().specialSummons().condition(SpecialScriptsAB::room)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                        && dhero(c) && !halfOf(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    CardInstance m = summonFromDeck(ctx, halfOf(ctx, t));
                    if (m != null) ctx.destroyAtEndPhaseOfTurn(m, ctx.state().turnNumber());
                }).build()));

        // D - Counter — un Destiny HERO attaqué : détruit l'attaquant.
        r.register(SimpleScript.of(8698851L, act().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    return t != null && t.controller() == ctx.controller() && t.isFaceUp() && dhero(t)
                            && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared);
                })
                .resolve(ctx -> {
                    CardInstance a = ctx.attacker();
                    if (a != null && a.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(a);
                }).build()));

        // Eternal Dread — 2 Compteurs Horloge sur chaque Clock Tower Prison.
        r.register(SimpleScript.of(35787450L, act().condition(ctx -> !prisons(ctx).isEmpty())
                .resolve(ctx -> prisons(ctx).forEach(c ->
                        ctx.setCardCounter(c, CrvScriptsE.COUNTER, ctx.cardCounter(c, CrvScriptsE.COUNTER) + 2)))
                .build()));
    }

    private static List<CardInstance> malicious(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, MALICIOUS) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> halfOf(EffectContext ctx, CardInstance target) {
        return me(ctx).deck().stream().filter(c -> dhero(c) && ctx.level(c) * 2 <= target.data.monster().level()
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static CardInstance summonFromDeck(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty() || !room(ctx)) return null;
        CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        boolean done = ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
        ctx.shuffleDeck(ctx.controller());
        return done ? m : null;
    }

    private static List<CardInstance> prisons(EffectContext ctx) {
        return ctx.state().allCards().stream()
                .filter(c -> c.zone().isOnField() && c.isFaceUp() && Filters.hasName(c, "Clock Tower Prison")).toList();
    }
}
