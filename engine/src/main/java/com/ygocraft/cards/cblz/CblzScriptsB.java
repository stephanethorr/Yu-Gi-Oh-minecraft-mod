package com.ygocraft.cards.cblz;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** Cosmo Blazer, lot B. */
final class CblzScriptsB {
    private CblzScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Spellbook of the Master : la Magie du Cimetière, choisie avec la carte révélée, est ciblée ; son effet la remplace
        r.register(SimpleScript.of(56981417L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> up(c) && ctx.race(c) == com.ygocraft.engine.card.MonsterRace.SPELLCASTER))
                .cost(Cost.chooseSet("ygocraft.select.spellbook_master", ctx -> {
                            var all = new ArrayList<>(revealable(ctx));
                            all.addAll(copiable(ctx));
                            return all;
                        }, 2,
                        ctx -> !revealable(ctx).isEmpty() && !copiable(ctx).isEmpty(),
                        (ctx, chosen) -> chosen.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).count() == 1,
                        (ctx, chosen) -> chosen.forEach(c -> {
                            if (c.zone() == ZoneType.HAND) ctx.reveal(c);
                            else ctx.setCostValue(c.uid);
                        })))
                .target(Targeting.copying(ctx -> ctx.trapTargeting(ctx.state().card(ctx.costValue()))).alsoTargetingCostCard())
                .resolve(ctx -> {
                    CardInstance copied = ctx.state().card(ctx.costValue());
                    if (copied != null && copied.zone() == ZoneType.GRAVEYARD) ctx.copyTrap(copied);
                }).build()));

        // Brushfire Knight : 1 seul des deux effets par tour (clés groupe#nom)
        r.register(SimpleScript.of(36569343L,
                brush("brush#other", (ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && d.uid() != ctx.source().uid
                        && fireInMyGrave(ctx, ctx.state().card(d.uid())), true),
                brush("brush#self", (ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD, false)));

        // Xyz Double Back
        r.register(SimpleScript.of(57836546L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty() && ctx.freeMonsterZoneCodes().size() >= 2)
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && ctx.canBeSpecialSummoned(c))
                        .withSetRule((ctx, s) -> s.size() == 2 && (doubleBack(ctx, s.get(0), s.get(1)) || doubleBack(ctx, s.get(1), s.get(0)))))
                .resolve(ctx -> {
                    var both = ctx.targets().stream().filter(c -> c != null && ctx.isStillValidTarget(c)).toList();
                    if (both.size() < 2 || ctx.freeMonsterZoneCodes().size() < 2) return;
                    var positions = both.stream().map(ctx::choosePosition).toList();
                    var summoned = new ArrayList<int[]>();
                    for (int i = 0; i < 2; i++) {
                        CardInstance c = both.get(i);
                        if (!ctx.specialSummon(c, ctx.controller(), positions.get(i))) continue;
                        ctx.setCardCounter(c, "eot:double_back", 1);
                        summoned.add(new int[]{c.uid, c.incarnation()});
                    }
                    ctx.atNextEndPhase(end -> end.destroyAll(summoned.stream().map(s -> {
                        CardInstance c = end.state().card(s[0]);
                        return c != null && c.incarnation() == s[1] && c.zone() == ZoneType.MONSTER_ZONE
                                && end.cardCounter(c, "eot:double_back") == 1 ? c : null;
                    }).filter(java.util.Objects::nonNull).toList()));
                }).build()));

        // Slacker Magician
        r.register(SimpleScript.of(58058134L,
                on("lazy", EffectType.CONTINUOUS).restriction(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self()).build(),
                on("swat", EffectType.QUICK).allowedInDamageStep()
                        .threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null
                                && ctx.respondingTo().targetUids().contains(ctx.source().uid))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null || !ctx.negateActivationOnly(link)) return;
                            CardInstance c = link.source();
                            if (ctx.state().card(c.uid) == c && c.zone() != ZoneType.GRAVEYARD) ctx.destroyAnywhere(c);
                        }).build()));

        // Quick Booster
        r.register(SimpleScript.of(45869829L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && quick(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.shuffleIntoDeckOf(ctx.target(0), ctx.target(0).owner); }).build(),
                on("boost", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source())
                                && ctx.destroyedBy(ctx.source()) != ctx.source().owner
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                        .condition(ctx -> !quicks(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = quicks(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Crimson Blader
        r.register(SimpleScript.of(80321197L, on("blade", EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent() && c.zone() == ZoneType.GRAVEYARD))
                .resolve(ctx -> {
                    int turn = ctx.state().turnNumber();
                    ctx.forbidSummonsOfLevel(ctx.opponent(), 5, turn + (ctx.state().turnPlayer() == ctx.opponent() ? 2 : 1));
                }).build()));

        // Spikeshield with Chain
        r.register(SimpleScript.of(6691855L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                        .target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp()) ctx.equip(ctx.source(), ctx.target(0), 500, 0);
                        }).build(),
                on("spikes", EffectType.CONTINUOUS).scalingAura(
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source()) && (c == ctx.attacker() || c == ctx.attackTarget())
                                && c.position().isDefense() && ctx.state().damageTiming() == DamageStepTiming.CALCULATION,
                        ctx -> 0, ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m == null ? 0 : ctx.effectiveAtk(m);
                        }).build()));
    }

    private static EffectDefinition brush(String key, com.ygocraft.engine.effect.EffectParts.TriggerWhen when, boolean stays) {
        return on(key, EffectType.TRIGGER).hardOncePerTurn().allowedInDamageStep().when(when)
                .resolve(ctx -> {
                    if (stays && !up(ctx.source())) return;
                    var fire = ctx.state().player(ctx.controller()).deck().stream()
                            .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE)).toList();
                    if (fire.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", fire, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build();
    }

    private static boolean fireInMyGrave(EffectContext ctx, CardInstance c) {
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && ctx.hasAttribute(c, Attribute.FIRE);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> revealable(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c != ctx.source() && Filters.isArchetype(c, "Spellbook")).toList();
    }

    /** Magies Normales « Spellbook » du Cimetière dont l'effet peut se résoudre (cibles / cartes du Deck présentes). */
    private static List<CardInstance> copiable(EffectContext ctx) {
        var deck = ctx.state().player(ctx.controller()).deck();
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isSpell() && c.data.spellType() == SpellType.NORMAL && Filters.isArchetype(c, "Spellbook")
                        && !Filters.hasName(c, "Spellbook of the Master") && ctx.canBeTargeted(c) && ctx.canCopyTrap(c)
                        // « CheckActivateEffect » d'EDOPro : ce que l'effet copié irait chercher doit exister
                        && (!Filters.hasName(c, "Spellbook of Secrets") || deck.stream().anyMatch(d ->
                                Filters.isArchetype(d, "Spellbook") && !Filters.hasName(d, "Spellbook of Secrets")))
                        && (!Filters.hasName(c, "Spellbook Library of the Crescent") || deck.stream()
                                .filter(d -> d.data.isSpell() && Filters.isArchetype(d, "Spellbook")).map(d -> d.data.name()).distinct().count() >= 3)
                        && (!Filters.hasName(c, "Spellbook Library of the Heliosphere") || deck.size() >= 2))
                .toList();
    }

    private static boolean doubleBack(EffectContext ctx, CardInstance xyz, CardInstance other) {
        return xyz.data.monster().isXyz() && ctx.destroyedOnFieldThisTurn(xyz) && ctx.faceUpDestroyedThisTurn().contains(xyz)
                && other.data.monster().atk() <= xyz.data.monster().atk();
    }

    private static boolean quick(CardInstance c) {
        return c.data.isSpell() && c.data.spellType() == SpellType.QUICK_PLAY && !Filters.hasName(c, "Quick Booster");
    }

    private static List<CardInstance> quicks(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(CblzScriptsB::quick).toList();
    }
}
