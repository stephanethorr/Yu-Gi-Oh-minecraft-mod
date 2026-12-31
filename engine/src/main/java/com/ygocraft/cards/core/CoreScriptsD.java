package com.ygocraft.cards.core;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;

import java.util.ArrayList;
import java.util.List;

/** Clash of Rebellions, lot D : Yeux Rouges et quelques Pièges. */
final class CoreScriptsD {
    private CoreScriptsD() {}

    private static final long CHICK = 36262024L, BLACK_FLARE = 30079770L;
    private static final String B_DRAGON = "Red-Eyes Black Dragon";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean redEyes(CardInstance c) { return Filters.isArchetype(c, "Red-Eyes"); }

    /** « Monstre Normal » au Cimetière : un Gemini y compte comme Normal. */
    private static boolean normal(CardInstance c) { return c.data.isNormalMonster() || c.isGemini() && c.isDormantGemini(); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean endOfBattlePhase(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END;
    }

    /** Invocation Spéciale de la cible du Cimetière, position au choix. */
    private static void summonTarget(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t) && room(ctx) && ctx.canBeSpecialSummoned(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
    }

    static void register(CardScriptRegistry r) {
        returnOfTheRedEyes(r);
        monsters(r);
        redEyesFusion(r);
        others(r);
    }

    private static void returnOfTheRedEyes(CardScriptRegistry r) {
        CardFilter grave = Filters.cardInGraveyard().and(Filters.ownedByYou()).and((ctx, c) -> c.data.isMonster() && ctx.canBeSpecialSummoned(c));
        r.register(new SimpleScript(39387565L, List.of(
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("armor_normal", EffectType.QUICK).specialSummons().hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && room(ctx)
                                && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && redEyes(c) && c.data.id() != CHICK))
                        .target(Targeting.exactly(1, grave.and((ctx, c) -> normal(c))))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) summonTarget(ctx);
                        }).build(),
                on("armor_revive", EffectType.TRIGGER).optional().specialSummons().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance s = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == s.uid && s.zone() == ZoneType.GRAVEYARD
                                    && s.owner == ctx.controller() && ctx.controllerWhenItLeftTheField(s) == s.owner
                                    && ctx.destroyedBy(s) == ctx.opponent() && room(ctx);
                        })
                        .target(Targeting.exactly(1, grave.and((ctx, c) -> redEyes(c) && c.data.id() != CHICK)))
                        .resolve(CoreScriptsD::summonTarget).build())));
    }

    private static void monsters(CardScriptRegistry r) {
        // Red-Eyes Black Flare Dragon (Gemini) — If damage calculation is performed involving this card, at the end of the Battle
        // Phase: You can inflict damage to your opponent equal to this card's original ATK. Once per turn.
        r.register(SimpleScript.of(BLACK_FLARE, on("flare_burn", EffectType.TRIGGER).optional().hardOncePerTurn()
                .inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> endOfBattlePhase(e) && up(ctx.source()) && ctx.battledThisBattlePhase(ctx.source()))
                .resolve(ctx -> { if (up(ctx.source())) ctx.inflictDamage(ctx.opponent(), ctx.originalAtk(ctx.source())); }).build()));

        // Red-Eyes Archfiend of Lightning (Gemini) — Once per turn: You can destroy all face-up monsters your opponent controls
        // with DEF lower than this card's ATK.
        r.register(SimpleScript.of(39357122L, on("lightning", EffectType.IGNITION).oncePerTurn()
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> up(ctx.source()) && !weaker(ctx).isEmpty())
                .resolve(ctx -> { if (up(ctx.source())) ctx.destroyAll(weaker(ctx)); }).build()));

        // The Black Stone of Legend — Tribute: Special Summon 1 Level 7 or lower "Red-Eyes" monster from your Deck (except
        // Chick). In the GY: target 1 Level 7 or lower "Red-Eyes" monster in your GY (except Chick); shuffle it into the Deck,
        // and if you do, add this card to your hand. 1 effect per turn (shared group « stone »).
        CardFilter stoneTarget = Filters.cardInGraveyard().and(Filters.ownedByYou())
                .and((ctx, c) -> c.data.isMonster() && redEyes(c) && c.data.id() != CHICK
                        && (c.data.monster().isXyz() ? false : ctx.levelAtMost(c, 7)));
        r.register(new SimpleScript(66574418L, List.of(
                on("stone#tribute", EffectType.IGNITION).specialSummons().hardOncePerTurn()
                        .condition(ctx -> !stoneDeck(ctx).isEmpty() && (room(ctx) || ctx.source().sequence() < 5))
                        .cost(Cost.tributing(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.tribute(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> found = stoneDeck(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("grave_stone#grave", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, stoneTarget))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), self = ctx.source();
                            if (!ctx.isStillValidTarget(t)) return;
                            CardInstance back = ctx.shuffleIntoDeckOf(t, t.owner);
                            if (back != null && (back.zone() == ZoneType.DECK || back.zone() == ZoneType.EXTRA_DECK)
                                    && self.zone() == ZoneType.GRAVEYARD) ctx.returnToHand(self);
                        }).build())));

        // Black Metal Dragon — Target 1 "Red-Eyes" monster you control; equip this monster from your hand or field to it, +600
        // ATK. If this card is sent from the field to the GY: add 1 "Red-Eyes" card from your Deck to your hand.
        CardFilter holder = Filters.faceUpMonster().and(Filters.controlledByYou()).and((ctx, c) -> redEyes(c) && c != ctx.source());
        r.register(new SimpleScript(93969023L, List.of(
                on("metal_hand", EffectType.IGNITION).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, holder)).resolve(CoreScriptsD::metalEquip).build(),
                on("metal_field", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, holder)).resolve(CoreScriptsD::metalEquip).build(),
                on("metal_search", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && !redEyesDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = redEyesDeck(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }).build())));

        // Archfiend Black Skull Dragon — 1 Level 6 "Archfiend" Normal Monster + 1 "Red-Eyes" Normal Monster. Special Summon once
        // per turn. If this card battles, your opponent's cards and effects cannot be activated until the end of the Damage
        // Step. If damage calculation is performed involving this Fusion Summoned card, at the end of the Battle Phase: target 1
        // "Red-Eyes" Normal Monster in your GY; inflict damage equal to its ATK, then shuffle it into the Deck.
        CardFilter skullTarget = Filters.cardInGraveyard().and(Filters.ownedByYou())
                .and((ctx, c) -> c.data.isMonster() && redEyes(c) && normal(c));
        r.register(new SimpleScript(45349196L, List.of(
                on("once_name", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME, Filters.self()).build(),
                on("mute", EffectType.CONTINUOUS).restriction(RestrictionKind.MUTES_OPPONENT_WHILE_BATTLING, Filters.self()).build(),
                on("skull_burn", EffectType.TRIGGER).optional().oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> endOfBattlePhase(e) && up(ctx.source()) && ctx.wasRitualOrFusionSummoned(ctx.source())
                                && ctx.battledThisBattlePhase(ctx.source()))
                        .target(Targeting.exactly(1, skullTarget))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int atk = t.data.monster().atk();
                            ctx.inflictDamage(ctx.opponent(), atk);
                            if (atk > 0) {
                                ctx.then();
                                ctx.shuffleIntoDeckOf(t, t.owner);
                            }
                        }).build())));

        // Red-Eyes Flare Metal Dragon — Cannot be destroyed by card effects while it has Xyz Material. While it has Material,
        // each time your opponent activates a card or effect, inflict 500 damage immediately after it resolves. Once per turn,
        // either turn: detach 1, target 1 "Red-Eyes" Normal Monster in your GY; Special Summon it.
        r.register(new SimpleScript(44405066L, List.of(
                on("flare_shield", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> c == ctx.source() && ctx.overlayCount(c) > 0).build(),
                on("flare_tax", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded a) {
                        ctx.setCardCounter(ctx.source(), "tax_" + a.number(),
                                a.player() == ctx.opponent() && ctx.overlayCount(ctx.source()) > 0 ? 1 : 0);
                    } else if (e instanceof DuelEvent.ActivationNegated n) {          // activation annulée : rien ne se résout
                        ctx.setCardCounter(ctx.source(), "tax_" + n.chainLink(), 0);
                    } else if (e instanceof DuelEvent.ChainLinkResolved res) {
                        boolean seen = ctx.cardCounter(ctx.source(), "tax_" + res.number()) == 1;
                        if (seen) ctx.setCardCounter(ctx.source(), "tax_" + res.number(), 0);
                        if (seen && ctx.overlayCount(ctx.source()) > 0) ctx.inflictDamage(ctx.opponent(), 500);
                    }
                }).build(),
                on("flare_call", EffectType.QUICK).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> redEyes(c) && c.data.isMonster() && normal(c) && ctx.canBeSpecialSummoned(c))))
                        .resolve(CoreScriptsD::summonTarget).build())));
    }

    private static List<CardInstance> weaker(EffectContext ctx) {
        int atk = ctx.effectiveAtk(ctx.source());
        return ctx.state().player(ctx.opponent()).monsters().stream()
                .filter(c -> c.isFaceUp() && !c.data.monster().isLink() && ctx.effectiveDef(c) < atk).toList();
    }

    private static List<CardInstance> stoneDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && redEyes(c) && c.data.id() != CHICK
                && ctx.levelAtMost(c, 7) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> redEyesDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> redEyes(c) && ctx.addable(c)).toList();
    }

    private static void metalEquip(EffectContext ctx) {
        CardInstance self = ctx.source(), t = ctx.target(0);
        if (self.zone() != ZoneType.HAND && !up(self)) return;
        if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || t.controller() != ctx.controller()
                || !ctx.equipMonsterOnSide(self, t, ctx.controller())) {
            ctx.sendToGraveyard(self);
            return;
        }
        ctx.adjustEquipBonus(self, 600, 0);
    }

    // ------------------------------------------------------------------ Red-Eyes Fusion

    /**
     * Fusion Summon 1 Fusion Monster that lists a "Red-Eyes" monster as material, using monsters from your hand, Deck or field;
     * its name becomes "Red-Eyes B. Dragon". You cannot Normal or Special Summon other monsters the turn you activate this card.
     */
    private static void redEyesFusion(CardScriptRegistry r) {
        r.register(SimpleScript.of(6172122L, on("activate", EffectType.CARD_ACTIVATION).specialSummons().hardOncePerTurn()
                .condition(ctx -> ctx.normalSummonCount(ctx.controller()) == 0 && !ctx.specialSummonedThisTurn(ctx.controller())
                        && !fusions(ctx).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SUMMON, (c2, c) -> true)))
                .resolve(ctx -> {
                    List<CardInstance> options = fusions(ctx);
                    if (options.isEmpty()) return;
                    CardInstance fusion = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
                    List<CardInstance> pool = pool(ctx).stream()
                            .filter(c -> MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c))).toList();
                    int n = MaterialRules.fusionCount(fusion.data);
                    List<CardInstance> mats = List.of();
                    for (int attempt = 0; attempt < 8; attempt++) {
                        mats = ctx.select("ygocraft.select.fusion_materials", pool, n, n);
                        if (validFusion(ctx, fusion, mats)) break;
                    }
                    if (!validFusion(ctx, fusion, mats)) return;
                    BattlePosition pos = ctx.choosePosition(fusion);
                    ctx.lendFusionMaterials(me(ctx).deck().stream().filter(c -> c.data.isMonster()).toList());
                    boolean fromDeck = mats.stream().anyMatch(c -> c.zone() == ZoneType.DECK);
                    if (!ctx.fusionSummon(fusion, mats)) return;
                    ctx.summonedInPosition(fusion, pos);
                    ctx.rename(fusion, B_DRAGON);
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    private static List<CardInstance> pool(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>(me(ctx).hand());
        pool.addAll(me(ctx).monsters());
        pool.addAll(me(ctx).deck());
        pool.removeIf(c -> !c.data.isMonster());
        return pool;
    }

    private static boolean listsRedEyes(CardInstance fusion) {
        return fusion.data.isMonster() && fusion.data.monster().frame() == MonsterFrame.FUSION
                && fusion.data.text().lines().findFirst().orElse("").contains("Red-Eyes")
                && !fusion.data.text().startsWith("Must be");
    }

    private static List<CardInstance> fusions(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(f -> listsRedEyes(f) && ctx.canBeSpecialSummonedFromExtra(f) && anyMaterials(ctx, f)).toList();
    }

    private static boolean anyMaterials(EffectContext ctx, CardInstance fusion) {
        List<CardInstance> pool = pool(ctx).stream().filter(c -> MaterialRules.fusionMaterial(fusion.data, ctx.materialData(c))).toList();
        return search(ctx, fusion, pool, new ArrayList<>(), 0, MaterialRules.fusionCount(fusion.data));
    }

    private static boolean search(EffectContext ctx, CardInstance fusion, List<CardInstance> pool, List<CardInstance> chosen, int from, int n) {
        if (chosen.size() == n) return validFusion(ctx, fusion, chosen);
        for (int i = from; i < pool.size(); i++) {
            chosen.add(pool.get(i));
            boolean ok = search(ctx, fusion, pool, chosen, i + 1, n);
            chosen.removeLast();
            if (ok) return true;
        }
        return false;
    }

    /** Matériels valides dont au moins un est le monstre « Red-Eyes » demandé, et une zone libre (ou libérée). */
    private static boolean validFusion(EffectContext ctx, CardInstance fusion, List<CardInstance> mats) {
        List<Long> named = fusion.data.monster().namedMaterials();
        return MaterialRules.fusion(fusion.data, mats.stream().map(ctx::materialData).toList())
                && mats.stream().anyMatch(c -> redEyes(c) && (named.isEmpty() || named.contains(c.data.id())))
                && (room(ctx) || mats.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE));
    }

    // ------------------------------------------------------------------ Magies et Pièges

    private static void others(CardScriptRegistry r) {
        // Cards of the Red Stone — Send 1 Level 7 "Red-Eyes" monster from your hand to the GY; draw 2 cards, then you can send 1
        // Level 7 "Red-Eyes" monster from your Deck to the GY. 1 per turn.
        r.register(SimpleScript.of(32566831L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> me(ctx).deck().size() >= 2)
                .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send",
                        ctx -> me(ctx).hand().stream().filter(c -> level7(ctx, c)).toList(), 1, (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                .resolve(ctx -> {
                    ctx.draw(ctx.controller(), 2);
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> level7(ctx, c)).toList();
                    if (found.isEmpty() || ctx.isRuleActive(RestrictionKind.NO_DECK_TO_GRAVEYARD)) return;
                    ctx.then();
                    List<CardInstance> chosen = ctx.select("ygocraft.select.send_to_graveyard", found, 0, 1);
                    if (chosen.isEmpty()) return;
                    ctx.sendToGraveyard(chosen.getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Secret Blast — Inflict 300 damage to your opponent for each card they control. If this card you control is destroyed
        // by an opponent's card and sent to your GY: Inflict 1000 damage to your opponent.
        r.register(new SimpleScript(18252559L, List.of(
                on("activate", EffectType.CARD_ACTIVATION).inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> theirCards(ctx) > 0)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), theirCards(ctx) * 300)).build(),
                on("blast_revenge", EffectType.TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> {
                            CardInstance s = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && d.uid() == s.uid && s.zone() == ZoneType.GRAVEYARD
                                    && s.owner == ctx.controller() && ctx.controllerWhenItLeftTheField(s) == s.owner
                                    && ctx.destroyedBy(s) == ctx.opponent();
                        })
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build())));

        // Extra Buck — Each time a card(s) is added to your Extra Deck, place 1 Spell Counter on this card (max. 3). You can send
        // this card with 3 Spell Counters to the GY; draw 2 cards.
        r.register(new SimpleScript(94937430L, List.of(
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("buck_count", EffectType.CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    boolean added = events.stream().anyMatch(e -> e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.EXTRA_DECK
                            && ctx.state().card(m.uid()) != null && ctx.state().card(m.uid()).owner == ctx.controller());
                    if (added) com.ygocraft.cards.mfc.MfcScripts.placeSpellCounter(ctx, ctx.source());
                })).build(),
                on("buck_draw", EffectType.QUICK).drawsCards()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && com.ygocraft.cards.mfc.MfcScripts.spellCounters(ctx, ctx.source()) >= 3 && me(ctx).deck().size() >= 2)
                        .cost(Cost.sending(Cost.of(ctx -> true, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build())));

        // Side Effects? — Your opponent draws 1 to 3 cards, then you gain 2000 LP for each card they drew with this effect.
        r.register(SimpleScript.of(30922149L, on("activate", EffectType.CARD_ACTIVATION).drawsCards().recoversLp(DamageThreat.CONTROLLER)
                .condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                .resolve(ctx -> {
                    int deck = ctx.state().player(ctx.opponent()).deck().size();
                    if (deck == 0) return;
                    int n = deck == 1 ? 1 : 1 + ctx.chooseOption(ctx.opponent(), "ygocraft.select.draw_amount",
                            java.util.stream.IntStream.rangeClosed(1, Math.min(3, deck)).mapToObj(i -> "ygocraft.option.number_" + i).toList());
                    ctx.draw(ctx.opponent(), n);
                    int drawn = deck - ctx.state().player(ctx.opponent()).deck().size();
                    if (drawn <= 0) return;
                    ctx.then();
                    ctx.gainLifePoints(ctx.controller(), drawn * 2000);
                }).build()));
    }

    private static boolean level7(EffectContext ctx, CardInstance c) { return c.data.isMonster() && redEyes(c) && ctx.level(c) == 7; }

    private static int theirCards(EffectContext ctx) {
        PlayerState p = ctx.state().player(ctx.opponent());
        return p.monsters().size() + p.spellTraps().size() + (p.fieldZone() != null ? 1 : 0);
    }
}
