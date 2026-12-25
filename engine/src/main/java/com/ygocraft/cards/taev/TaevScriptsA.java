package com.ygocraft.cards.taev;

import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.taev.TaevScripts.*;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/**
 * TAEV, lot A : les monstres Gemini et leur Invocateur. Tant qu'un Gemini n'a pas été Invoqué Normalement une 2e fois,
 * le moteur ignore ses effets (il est traité comme un Monstre Normal).
 */
final class TaevScriptsA {
    private TaevScriptsA() {}

    private static EffectDefinition.Builder ignition(String key) {
        return EffectDefinition.builder(key, IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()));
    }

    static void register(CardScriptRegistry r) {
        // Gemini Summoner : à l'End Phase adverse, 500 LP pour Invoquer un Gemini ; 1re destruction au combat du tour évitée.
        add(r, 19041767L, rule("shield", RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self()),
                EffectDefinition.builder("gemini_call", TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> phaseOf(ctx, e, Phase.END, ctx.opponent()) && up(ctx.source()))
                        .condition(ctx -> !geminiCalls(ctx).isEmpty())
                        .cost(Cost.payLp(500))
                        .resolve(ctx -> {
                            List<CardInstance> can = geminiCalls(ctx);
                            if (can.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.normal_summon", can, 1, 1).getFirst();
                            if (c.zone() == ZoneType.MONSTER_ZONE) ctx.summonGemini(c);
                            else ctx.normalSummonNow(h -> h == c);
                        }).build());

        // Elemental HERO Neos Alius : devient « Elemental HERO Neos » (Filters.nameOf).
        add(r, 69884162L, EffectDefinition.builder("alius", EffectType.CONTINUOUS).build());
        // Chthonian Emperor Dragon : attaque deux fois.
        add(r, 95888876L, rule("twice", RestrictionKind.SECOND_ATTACK, Filters.self()));
        // Aquarian Alessa : détruit au combat, l'adversaire défausse 1 carte au hasard.
        add(r, com.ygocraft.engine.effect.SimpleScript.of(22377815L, EffectDefinition.builder("alessa", TRIGGER).allowedInDamageStep()
                .when(TaevScripts::killedOne).makesDiscard()
                .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build()));
        // Lucky Pied Piper : détruit au combat, piochez 1.
        add(r, 68762510L, EffectDefinition.builder("piper", TRIGGER).allowedInDamageStep().drawsCards()
                .when(TaevScripts::killedOne).resolve(ctx -> ctx.draw(ctx.controller(), 1)).build());
        // Grasschopper : attaque chaque monstre adverse une fois.
        add(r, 95166228L, rule("all", RestrictionKind.ATTACKS_ALL_MONSTERS, Filters.self()));
        // Goggle Golem : ATK d'origine 2100. Dawnbreak Gardna : DEF d'origine 2300.
        add(r, 21155323L, EffectDefinition.builder("golem", EffectType.CONTINUOUS).originalStats(ctx -> 2100, null).build());
        add(r, 57549932L, EffectDefinition.builder("gardna", EffectType.CONTINUOUS).originalStats(null, ctx -> 2300).build());
        // Phantom Dragonray Bronto : ATK 2300, passe en Défense après avoir attaqué.
        List<EffectDefinition> bronto = new ArrayList<>(List.of(
                EffectDefinition.builder("bronto", EffectType.CONTINUOUS).originalStats(ctx -> 2300, null).build()));
        bronto.addAll(List.of(PsvScripts.restAfterAttacking()));
        add(r, 43191636L, bronto.toArray(EffectDefinition[]::new));
        // King Pyron : 1000 dommages.
        add(r, 20438745L, ignition("pyron").inflictsDamage(DamageThreat.OPPONENT)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build());
        // Shadow Delver : un TÉNÈBRES de Niveau 4 ou moins attaque directement ce tour.
        add(r, 57827484L, ignition("delver")
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou()).and(Filters.attribute(Attribute.DARK))
                        .and((ctx, c) -> ctx.levelAtMost(c, 4))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    int life = t.incarnation();
                    if (ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c == t && c.incarnation() == life);
                }).build());
        // Doom Shaman (Démons) et Il Blud (Zombies) : Invocation depuis la main ou l'un des Cimetières ; ils partent avec lui.
        add(r, 94944637L, caller("shaman", MonsterRace.FIEND));
        add(r, 70595331L, caller("blud", MonsterRace.ZOMBIE));
        // Blazewing Butterfly : se Sacrifie pour ramener un autre Gemini, qui retrouve aussitôt son effet.
        add(r, 16984449L, EffectDefinition.builder("butterfly", IGNITION).specialSummons()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.tributeSelf())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.isGemini()
                        && !Filters.hasName(c, "Blazewing Butterfly") && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) ctx.unlockGemini(t);
                }).build());
    }

    /** Gemini que Gemini Summoner peut Invoquer Normalement : en main, ou face recto pas encore « réveillé ». */
    private static List<CardInstance> geminiCalls(EffectContext ctx) {
        return Stream.concat(ctx.normalSummonableNow().stream().filter(CardInstance::isGemini), ctx.geminiSummonableNow().stream()).toList();
    }

    private static List<CardInstance> callable(EffectContext ctx, MonsterRace race) {
        return Stream.of(me(ctx).hand(), me(ctx).graveyard(), foe(ctx).graveyard()).flatMap(List::stream)
                .filter(c -> c.data.isMonster() && ctx.race(c) == race && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static EffectDefinition caller(String key, MonsterRace race) {
        return ignition(key).specialSummons().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && !callable(ctx, race).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = callable(ctx, race);
                    if (options.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    CardInstance self = ctx.source();
                    int life = self.incarnation();
                    if (!ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                    int summoned = c.incarnation();
                    ctx.watchEvents(Integer.MAX_VALUE, (c2, e) -> {
                        if (c.incarnation() != summoned || c.zone() != ZoneType.MONSTER_ZONE) return true;
                        if (self.incarnation() == life && self.zone() == ZoneType.MONSTER_ZONE) return false;
                        c2.destroy(c);
                        return true;
                    });
                }).build();
    }
}
