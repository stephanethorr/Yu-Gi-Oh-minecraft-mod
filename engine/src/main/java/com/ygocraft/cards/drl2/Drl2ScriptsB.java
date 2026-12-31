package com.ygocraft.cards.drl2;

import com.ygocraft.cards.lon.LonScripts;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** Dragons of Legend 2, lot B (et Toon Cyber Dragon de Clash of Rebellions). */
final class Drl2ScriptsB {
    private Drl2ScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Toon Ancient Gear Golem — Toon : attaque directe ; perce ; pas de Magie/Piège adverse pendant son attaque.
        r.register(new SimpleScript(7171149L, List.of(sickness(), toonDirect(),
                rule("pierce", RestrictionKind.PIERCING, Filters.self()),
                rule("freeze", RestrictionKind.LOCKS_SPELL_TRAPS_WHILE_ATTACKING, Filters.self()))));
        // Toon Cyber Dragon — procédure du Cyber Dragon, puis Toon.
        r.register(new SimpleScript(83629030L, List.of(EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                .handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()).build(),
                sickness(), toonDirect())));

        // Toon Kingdom — à l'activation : bannit 3 cartes du Deck face verso ; « Toon World » (moteur, d'après le texte).
        EffectParts.CardFilter myToons = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                && c.controller() == ctx.controller() && ctx.isToon(c);
        r.register(new SimpleScript(43175858L, List.of(
                EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.canBanish() && ctx.state().player(ctx.controller()).deck().size() >= 3)
                        .resolve(ctx -> ctx.state().player(ctx.controller()).deck().stream().limit(3).toList()
                                .forEach(ctx::banishFaceDown)).build(),
                rule("untargetable", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, myToons),
                rule("instead", RestrictionKind.MAY_BANISH_DECK_TOP_INSTEAD, myToons))));

        // Toon Rollback — 1 de vos Toons peut attaquer une seconde fois pendant chaque Battle Phase ce tour.
        r.register(SimpleScript.of(70560957L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .condition(EffectContext::canStillEnterBattlePhase)
                .target(Targeting.exactly(1, myToons))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !myToons.test(ctx, t)) return;
                    int incarnation = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, (k, c) -> c == t && c.incarnation() == incarnation);
                }).build()));

        // Shadow Toon — dommages égaux à l'ATK d'un monstre adverse face recto ; 1 par tour.
        EffectParts.CardFilter foeWithAtk = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                && c.controller() == ctx.opponent() && ctx.effectiveAtk(c) > 0;
        r.register(SimpleScript.of(6958551L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> Filters.controlsToonWorld(ctx, ctx.controller()))
                .target(Targeting.exactly(1, foeWithAtk))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && foeWithAtk.test(ctx, t)) ctx.inflictDamage(ctx.opponent(), ctx.effectiveAtk(t));
                }).build()));

        // Comic Hand — s'équipe à un monstre adverse : contrôle, Toon, attaque directe ; détruite sans « Toon World ».
        EffectParts.CardFilter holder = (ctx, c) -> Integer.valueOf(c.uid).equals(ctx.source().equippedToUid());
        r.register(new SimpleScript(33453260L, List.of(
                EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> Filters.controlsToonWorld(ctx, ctx.controller()))
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.takeControlWhileOnField(t);
                        }).build(),
                rule("as_toon", RestrictionKind.TREATED_AS_TOON, holder),
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> holder.test(ctx, c)
                        && ctx.state().player(ctx.opponent()).monsters().stream().noneMatch(m -> m.isFaceUp() && ctx.isToon(m))),
                rule("needs_world", RestrictionKind.DESTROYED_UNLESS,
                        (ctx, c) -> Filters.controlsToonWorld(ctx, 0) || Filters.controlsToonWorld(ctx, 1)))));

        // Mimicat — carte du Cimetière adverse : monstre Invoqué Spécialement, Magie/Piège Posée chez vous ; 1 par tour.
        EffectParts.CardFilter loot = (ctx, c) -> {
            if (c.zone() != ZoneType.GRAVEYARD || c.owner != ctx.opponent()) return false;
            if (c.data.isMonster()) return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(c);
            if (c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD) return true;
            long used = ctx.state().player(ctx.controller()).spellTraps().stream().filter(s -> s.zone() == ZoneType.SPELL_TRAP_ZONE).count();
            return used + (ctx.source().zone() == ZoneType.HAND ? 1 : 0) < 5;   // Mimicat prend elle-même une zone
        };
        r.register(SimpleScript.of(88032456L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .specialSummons()
                .condition(ctx -> Filters.controlsToonWorld(ctx, ctx.controller())
                        && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && ctx.isToon(m)))
                .target(Targeting.exactly(1, loot))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    if (t.data.isMonster()) {
                        if (ctx.canBeSpecialSummoned(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                    } else ctx.setFromHandOnto(t, ctx.controller());
                }).build()));

        // Toon Mask — 1 Toon de la main ou du Deck, Niveau au plus égal au Niveau/Rang d'un monstre adverse.
        EffectParts.CardFilter masked = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.opponent()
                && !toonsUpTo(ctx, levelOrRank(ctx, c)).isEmpty();
        r.register(SimpleScript.of(79447365L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> Filters.controlsToonWorld(ctx, ctx.controller()) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, masked))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    List<CardInstance> found = toonsUpTo(ctx, levelOrRank(ctx, t));
                    if (found.isEmpty()) return;
                    CardInstance toon = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    boolean fromDeck = toon.zone() == ZoneType.DECK;
                    ctx.specialSummonIgnoringConditions(toon, ctx.controller(), ctx.choosePosition(toon));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Toon Briefcase — l'adversaire Invoque pendant que vous contrôlez un Toon : ces monstres retournent dans le Deck.
        r.register(SimpleScript.of(5832914L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && ctx.isToon(m))
                        && !justSummoned(ctx).isEmpty())
                .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS,
                        ctx -> justSummoned(ctx).forEach(m -> ctx.setCardCounter(m, "briefcase_" + ctx.source().uid, 1))))
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream()
                        .filter(m -> ctx.cardCounter(m, "briefcase_" + ctx.source().uid) == 1).toList()
                        .forEach(m -> ctx.shuffleIntoDeckOf(m, m.owner))).build()));

        // Roulette Spider — attaque adverse : un dé à 6 faces décide.
        r.register(SimpleScript.of(36708764L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT).threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .condition(LonScripts::opponentDeclaredAttack)
                .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.setCostValue(ctx.attacker().uid)))
                .resolve(ctx -> {
                    int attacker = ctx.costValue();
                    int die = ctx.rollDie();
                    ctx.andThen(next -> roulette(next, die, attacker));   // les questions viennent après le dé
                }).build()));
    }

    /** Les cinq derniers résultats visent l'attaque en cours ; {@code attacker} : le monstre qui l'a déclarée. */
    private static void roulette(EffectContext ctx, int die, int attacker) {
        if (die == 1) { ctx.halveLifePoints(ctx.controller()); return; }
        CardInstance a = ctx.state().card(attacker);
        boolean there = a != null && a.zone() == ZoneType.MONSTER_ZONE && a.controller() == ctx.opponent();
        boolean attacking = there && ctx.attacker() == a;
        switch (die) {
            case 2 -> { if (attacking) ctx.makeAttackDirect(); }
            case 3, 4 -> {
                if (!attacking) return;
                int side = die == 3 ? ctx.controller() : ctx.opponent();
                List<CardInstance> others = ctx.state().player(side).monsters().stream()
                        .filter(m -> m != a && m != ctx.attackTarget() && (die == 4 || ctx.canRetargetAttack(m))).toList();
                if (others.isEmpty()) return;
                CardInstance chosen = ctx.select("ygocraft.select.attack_target", others, 1, 1).getFirst();
                if (die == 3 ? ctx.retargetAttack(chosen) : ctx.retargetAttackToOwn(chosen)) {
                    if (die == 4) ctx.sealAttack();
                    ctx.proceedToDamageCalculation();
                }
            }
            case 5 -> {
                if (attacking && ctx.negateAttack()) ctx.inflictDamage(ctx.opponent(), ctx.effectiveAtk(a));
            }
            case 6 -> { if (there) ctx.destroy(a); }
            default -> throw new IllegalStateException("dé " + die);
        }
    }

    private static int levelOrRank(EffectContext ctx, CardInstance c) {
        return c.data.monster().rank() > 0 ? c.data.monster().rank() : ctx.level(c);
    }

    private static List<CardInstance> toonsUpTo(EffectContext ctx, int level) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.hand().stream(), me.deck().stream())
                .filter(c -> c.data.isMonster() && ctx.isToon(c) && ctx.levelAtMost(c, level)
                        && ctx.canBeSpecialSummonedIgnoringConditions(c)).toList();
    }

    private static List<CardInstance> justSummoned(EffectContext ctx) {
        return ctx.recentEvents().stream()
                .filter(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent())
                .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                .filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()).distinct().toList();
    }

    private static EffectDefinition rule(String key, RestrictionKind kind, EffectParts.CardFilter affected) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).restriction(kind, affected).build();
    }

    private static EffectDefinition sickness() {
        return rule("sickness", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source() && ctx.summonedThisTurn(c));
    }

    private static EffectDefinition toonDirect() {
        return rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source()
                && Filters.controlsToonWorld(ctx, ctx.controller())
                && ctx.state().player(ctx.opponent()).monsters().stream().noneMatch(m -> m.isFaceUp() && ctx.isToon(m)));
    }
}
