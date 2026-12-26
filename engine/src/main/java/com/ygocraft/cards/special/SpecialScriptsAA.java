package com.ygocraft.cards.special;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.tlm.TlmScriptsB;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** SD10 Machine Re-Volt, SJCS 2007 A et CP02 Champion Pack: Game Two (janvier-février 2007). */
final class SpecialScriptsAA {
    private SpecialScriptsAA() {}

    private static final int GREEN = 1, RED = 2, YELLOW = 4;

    static void register(CardScriptRegistry r) {
        // --- SD10 ------------------------------------------------------------------------------
        // Ancient Gear Gadjiltron Dragon — pas de Magie/Piège pendant son attaque ; effets selon les Gadgets Sacrifiés.
        r.register(SimpleScript.of(50933533L, TlmScriptsB.gearLock(), gadgetTracker(),
                rule("pierce", RestrictionKind.PIERCING, (ctx, c) -> c == ctx.source() && has(ctx, GREEN)),
                burnOnDamage(RED, 400, false), burnOnKill(600)));
        // Ancient Gear Gadjiltron Chimera — Vert +300 ATK ; Rouge 500 (attaque directe) ; Jaune 700 (destruction).
        r.register(SimpleScript.of(86321248L, gadgetTracker(),
                EffectDefinition.builder("power", CONTINUOUS).scalingAura(Filters.self(), ctx -> has(ctx, GREEN) ? 300 : 0, ctx -> 0).build(),
                burnOnDamage(RED, 500, true), burnOnKill(700)));
        // Ancient Gear Engineer — un Piège qui le cible est annulé et détruit ; après son attaque : détruit 1 Magie/Piège adverse.
        r.register(SimpleScript.of(1953925L, TlmScriptsB.gearLock(),
                rule("traps", RestrictionKind.NEGATE_TARGETING_TRAPS, Filters.self()),
                EffectDefinition.builder("track", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "attacked", a.attackerUid() == ctx.source().uid ? 1 : 0);
                }).build(),
                EffectDefinition.builder("drill", TRIGGER).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> endOfDamageStep(e) && faceUp(ctx.source()) && ctx.cardCounter(ctx.source(), "attacked") == 1)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE
                                && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), "attacked", 0);
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }).build()));
        // Boot-Up Soldier - Dread Dynamo — +2000 ATK avec un « Gadget ».
        r.register(SimpleScript.of(13316346L, EffectDefinition.builder("boot", CONTINUOUS).scalingAura(Filters.self(),
                ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(m -> m.isFaceUp() && m.data.name().contains("Gadget")) ? 2000 : 0, ctx -> 0).build()));
        // Red Gadget → Yellow Gadget → Green Gadget.
        r.register(SimpleScript.of(86445415L, search("Yellow Gadget")));
        r.register(SimpleScript.of(13839120L, search("Green Gadget")));
        // Ancient Gear Workshop — 1 monstre « Ancient Gear » du Cimetière à la main.
        r.register(SimpleScript.of(59811955L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && gear(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                }).build()));
        // Ancient Gear Tank — +600 ; détruite et envoyée au Cimetière : 600 dommages.
        r.register(SimpleScript.of(37457534L, MrdScripts.equipActivation(Filters.faceUpMonster().and((ctx, c) -> gear(c)), 600, 0),
                gearOnly(),
                EffectDefinition.builder("blast", TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 600)).build()));
        // Ancient Gear Explosive — détruit 1 « Ancient Gear » à vous : la moitié de son ATK d'origine à l'adversaire.
        r.register(SimpleScript.of(4446672L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .target(Targeting.exactly(1, (ctx, c) -> faceUp(c) && c.controller() == ctx.controller() && gear(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int half = ctx.originalAtk(t) / 2;
                    if (ctx.destroy(t)) ctx.inflictDamage(ctx.opponent(), half);
                }).build()));
        // Ancient Gear Fist — à la fin de la Damage Step, détruit le monstre que le porteur a combattu.
        r.register(SimpleScript.of(40830387L, MrdScripts.equipActivation(Filters.faceUpMonster().and((ctx, c) -> gear(c)), 0, 0),
                gearOnly(),
                EffectDefinition.builder("track", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    int foe = m == null ? 0 : a.attackerUid() == m.uid ? a.targetUid() : a.targetUid() == m.uid ? a.attackerUid() : 0;
                    ctx.setCardCounter(ctx.source(), "foe", Math.max(foe, 0));
                }).build(),
                EffectDefinition.builder("punch", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> endOfDamageStep(e) && punched(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = punched(ctx);
                            ctx.setCardCounter(ctx.source(), "foe", 0);
                            if (foe != null) ctx.destroy(foe);
                        }).build()));
        // Stronghold the Moving Fortress — Piège-Monstre (Machine/TERRE/4/0/2000) ; +3000 ATK avec les trois Gadgets.
        MonsterData fortress = new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.EARTH, MonsterRace.MACHINE, 4, 0, 2000);
        r.register(SimpleScript.of(13955608L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> ctx.specialSummonAsTrapMonster(fortress, com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE))
                        .build(),
                EffectDefinition.builder("gears", CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE
                        && List.of("Green Gadget", "Red Gadget", "Yellow Gadget").stream().allMatch(n -> ctx.state()
                                .player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && Filters.hasName(m, n)))
                        ? 3000 : 0, ctx -> 0).build()));

        // --- SJCS 2007 A -----------------------------------------------------------------------
        // Crush Card Virus — Sacrifice TÉNÈBRES ≤ 1000 ATK ; l'adversaire ne subit pas de dommages jusqu'à la fin du tour
        // suivant, perd ses monstres ≥ 1500 ATK (main, Terrain) et peut en détruire jusqu'à 3 dans son Deck.
        r.register(SimpleScript.of(57728570L, EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.DARK) && ctx.effectiveAtk(c) <= 1000).toList(),
                        1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    int foe = ctx.opponent();
                    ctx.preventAllDamageTo(foe, ctx.state().turnNumber() + 1);
                    List<CardInstance> hand = List.copyOf(ctx.state().player(foe).hand());
                    hand.forEach(ctx::reveal);
                    strong(ctx, ctx.state().player(foe).monsters()).forEach(ctx::destroy);
                    strong(ctx, hand).forEach(ctx::destroyAnywhere);
                    ctx.andThen(next -> {          // le choix de l'adversaire vient après les destructions
                        List<CardInstance> deck = strong(next, next.state().player(foe).deck());
                        if (deck.isEmpty()) return;
                        next.select(foe, "ygocraft.select.destroy", deck, 0, Math.min(3, deck.size())).forEach(next::destroyAnywhere);
                        next.shuffleDeck(foe);
                    });
                }).build()));

        // --- CP02 ------------------------------------------------------------------------------
        // Magical Stone Excavation — défaussez 2 cartes : 1 Magie du Cimetière à la main.
        r.register(SimpleScript.of(98494543L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c != ctx.source()).toList(), 2, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isSpell()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                }).build()));
    }

    private static boolean gear(CardInstance c) { return c.data.isMonster() && c.data.name().contains("Ancient Gear"); }

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean endOfDamageStep(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END;
    }

    private static EffectDefinition gearOnly() {
        return EffectDefinition.builder("equip_only", CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
            CardInstance m = ctx.equippedMonster(ctx.source());
            return m == null || gear(m);
        }).build();
    }

    /** Retient, à l'Invocation par Sacrifice, quels Gadgets ont été Sacrifiés (bits GREEN, RED, YELLOW). */
    private static EffectDefinition gadgetTracker() {
        return EffectDefinition.builder("gadgets", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
            if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || s.type() != SummonType.TRIBUTE) return;
            int bits = 0;
            for (CardInstance t : ctx.tributesOf(ctx.source()))
                bits |= Filters.hasName(t, "Green Gadget") ? GREEN : Filters.hasName(t, "Red Gadget") ? RED
                        : Filters.hasName(t, "Yellow Gadget") ? YELLOW : 0;
            ctx.setCardCounter(ctx.source(), "gadgets", bits);
        })).build();
    }

    private static boolean has(EffectContext ctx, int bit) {
        return ctx.source().zone() == ZoneType.MONSTER_ZONE && (ctx.cardCounter(ctx.source(), "gadgets") & bit) != 0;
    }

    private static EffectDefinition burnOnDamage(int bit, int amount, boolean directOnly) {
        return EffectDefinition.builder("red", TRIGGER).allowedInDamageStep().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent()
                        && (!directOnly || b.victimUid() < 0) && has(ctx, bit))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), amount)).build();
    }

    private static EffectDefinition burnOnKill(int amount) {
        return EffectDefinition.builder("yellow", TRIGGER).allowedInDamageStep().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && has(ctx, YELLOW)
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), amount)).build();
    }

    private static EffectDefinition search(String name) {
        return EffectDefinition.builder("gear", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(c -> Filters.hasName(c, name)))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream()
                            .filter(c -> Filters.hasName(c, name)).toList();
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build();
    }

    private static CardInstance punched(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "foe");
        CardInstance foe = uid > 0 ? ctx.state().card(uid) : null;
        CardInstance m = ctx.equippedMonster(ctx.source());
        return foe != null && faceUp(foe) && m != null && m.zone() == ZoneType.MONSTER_ZONE ? foe : null;
    }

    private static List<CardInstance> strong(EffectContext ctx, List<CardInstance> from) {
        return from.stream().filter(c -> c != null && c.data.isMonster() && ctx.effectiveAtk(c) >= 1500).toList();
    }
}
