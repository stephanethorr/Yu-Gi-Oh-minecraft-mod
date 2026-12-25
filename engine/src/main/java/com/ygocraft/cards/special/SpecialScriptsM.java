package com.ygocraft.cards.special;

import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.function.Predicate;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Juin à août 2005 : Tournament Pack 6, DL8, Dark Beginning 2, Tyler, prix du championnat du monde 2005. */
final class SpecialScriptsM {
    private SpecialScriptsM() {}

    static void register(CardScriptRegistry r) {
        // Toon Cannon Soldier — Sacrifiez 1 monstre : 500 dommages.
        r.register(new SimpleScript(79875176L, SpecialScriptsK.toon(EffectDefinition.builder("cannon", IGNITION).inflictsDamage(DamageThreat.OPPONENT)
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build())));
        // Toon Table of Contents / Fusion Sage — cherche 1 carte « Toon » / « Polymerization » dans le Deck.
        r.register(search(89997728L, c -> Filters.isArchetype(c, "Toon")));
        r.register(search(26902560L, c -> Filters.hasName(c, "Polymerization")));
        // Restructer Revolution — 200 dommages par carte de la main adverse.
        r.register(SimpleScript.of(99518961L, EffectDefinition.builder("activate", CARD_ACTIVATION).inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 200 * ctx.state().player(ctx.opponent()).hand().size())).build()));
        // Acid Rain — détruit toutes les Machines face recto.
        r.register(SimpleScript.of(21323861L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !machines(ctx).isEmpty())
                .resolve(ctx -> ctx.destroyAll(machines(ctx))).build()));
        // Toon Masked Sorcerer — dommages de combat : piochez 1 carte.
        r.register(new SimpleScript(16392422L, SpecialScriptsK.toon(EffectDefinition.builder("study", TRIGGER).drawsCards()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build())));
        // Toon Defense — une attaque contre votre Toon de Niveau 4 ou moins devient directe.
        r.register(new SimpleScript(43509019L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("defense", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.AttackDeclared && ctx.attacker() != null
                                && ctx.attacker().controller() == ctx.opponent() && smallToon(ctx, ctx.attackTarget()))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.makeAttackDirect(); }).build())));
        // Tyler the Great Warrior — monstre détruit au combat : dommages égaux à son ATK.
        r.register(new SimpleScript(68811206L, List.of(SpecialScriptsJ.rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                EffectDefinition.builder("triumph", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> faceUp(ctx.source()) && victimAtk(ctx, e) >= 0)
                        .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.setCostValue(ctx.recentEvents().stream().mapToInt(e -> victimAtk(ctx, e)).max().orElse(0))))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())).build())));
        r.register(SpecialScriptsJ.prize(501000002L, MonsterRace.FIEND));      // King of Destruction - Xexex
        r.register(SpecialScriptsJ.prize(501000003L, MonsterRace.FAIRY));      // Queen of Fate - Eternia
    }

    private static SimpleScript search(long id, Predicate<CardInstance> wanted) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(wanted))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(wanted).toList();
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    private static List<CardInstance> machines(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(m -> m.isFaceUp() && ctx.race(m) == MonsterRace.MACHINE).toList();
    }

    private static boolean smallToon(EffectContext ctx, CardInstance c) {
        return c != null && SpecialScriptsK.faceUpMonster(c) && c.controller() == ctx.controller() && c.data.monster().has(MonsterAbility.TOON) && ctx.levelAtMost(c, 4);
    }

    private static boolean faceUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    /** ATK du monstre que cette carte vient de détruire au combat et d'envoyer au Cimetière, sinon -1. */
    private static int victimAtk(EffectContext ctx, DuelEvent e) {
        CardInstance v = e instanceof DuelEvent.CardDestroyed d && d.byBattle() ? ctx.state().card(d.uid()) : null;
        return v != null && v.data.isMonster() && v.zone() == ZoneType.GRAVEYARD && ctx.destroyedByBattleThisTurn(ctx.source()).contains(v) ? Math.max(0, v.data.monster().atk()) : -1;   // Piège-Monstre : pas d'ATK au Cimetière
    }
}
