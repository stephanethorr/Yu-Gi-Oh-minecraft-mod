package com.ygocraft.cards.special;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static com.ygocraft.cards.special.SpecialScriptsJ.onlyProperly;
import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Novembre 2006 à janvier 2007 : GX02, Dark Revelation 3 (réimpressions), McDonald's 2, Hobby League 4 et 5, Jump, GX03. */
final class SpecialScriptsZ {
    private SpecialScriptsZ() {}

    static void register(CardScriptRegistry r) {
        // --- GX02 ------------------------------------------------------------------------------
        // Phantom Beast Cross-Wing — au Cimetière : « Gazelle » et les « Phantom Beast » gagnent 300 ATK.
        r.register(SimpleScript.of(71181155L,
                rule("from_grave", RestrictionKind.AURA_FROM_GRAVEYARD, (ctx, c) -> false),
                EffectDefinition.builder("wings", CONTINUOUS).scalingAura((ctx, c) -> ctx.source().zone() == ZoneType.GRAVEYARD
                        && up(c) && phantom(c), ctx -> 300, ctx -> 0).build()));
        // Phantom Beast Wild-Horn — dommages perçants.
        r.register(SimpleScript.of(7576264L, rule("pierce", RestrictionKind.PIERCING, Filters.self())));
        // Phantom Beast Thunder-Pegasus — attaque adverse : bannissez-le du Cimetière, votre monstre attaqué survit sans dommages.
        r.register(SimpleScript.of(34961968L, EffectDefinition.builder("grave_guard", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && ctx.source().zone() == ZoneType.GRAVEYARD && guarded(ctx) != null)
                .cost(EffectParts.Cost.banishing(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                        ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    CardInstance mine = guarded(ctx), attacker = ctx.attacker();
                    if (mine == null || attacker == null) return;
                    int life = mine.incarnation();
                    ctx.preventBattleDamage(ctx.controller());
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (c2, c) -> c == mine && c.incarnation() == life
                            && c2.attacker() == attacker);
                }).build()));

        // --- MDP2 ------------------------------------------------------------------------------
        // Elemental HERO Electrum — Fusion seulement ; aussi VENT, EAU, FEU et TERRE ; à sa Fusion, les bannis retournent
        // dans les Decks ; +300 ATK par monstre adverse d'un de ses Attributs.
        r.register(SimpleScript.of(29343734L, onlyProperly(),
                rule("elements", RestrictionKind.ALSO_BASIC_ATTRIBUTES, Filters.self()),
                EffectDefinition.builder("restore", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FUSION)
                        .resolve(ctx -> {
                            for (int p = 0; p < 2; p++) {
                                List<CardInstance> gone = List.copyOf(ctx.state().player(p).banished());
                                if (gone.isEmpty()) continue;
                                gone.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                                ctx.shuffleDeck(p);
                            }
                        }).build(),
                EffectDefinition.builder("charge", CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * (int) ctx.state()
                        .player(ctx.opponent()).monsters().stream().filter(m -> m.isFaceUp() && sharesAttribute(ctx, m)).count(), ctx -> 0).build()));
        // Elemental HERO Mudballman — Fusion seulement.
        r.register(SimpleScript.of(52031567L, onlyProperly()));
        // The Flute of Summoning Kuriboh — 1 « Kuriboh » ou « Winged Kuriboh » du Deck : en main ou Invoqué Spécialement.
        r.register(SimpleScript.of(20065322L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !kuribohs(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = kuribohs(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                    boolean summon = hasZone(ctx) && ctx.canBeSpecialSummoned(c)
                            && ctx.chooseOption(ctx.controller(), "ygocraft.select.flute", List.of("ygocraft.option.add_to_hand",
                                    "ygocraft.option.special_summon")) == 1;
                    if (summon) ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    else ctx.returnToHand(c);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
        // Mist Body — le monstre équipé n'est pas détruit au combat.
        r.register(SimpleScript.of(47529357L, MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0),
                rule("mist", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.equippedMonster(ctx.source()))));
        // White-Horned Dragon — Invoqué Normalement ou Spécialement : bannit jusqu'à 5 Magies du Cimetière adverse, +300 chacune.
        r.register(SimpleScript.of(73891874L, EffectDefinition.builder("devour", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                .target(Targeting.upTo(5, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && c.data.isSpell()
                        && ctx.canBanishFromGraveyard()))
                .resolve(ctx -> {
                    int n = 0;
                    for (CardInstance t : ctx.targets()) {
                        if (!ctx.isStillValidTarget(t)) continue;
                        ctx.banish(t);
                        if (t.zone() == ZoneType.BANISHED) n++;
                    }
                    if (n > 0 && up(ctx.source())) ctx.modifyStats(ctx.source(), 300 * n, 0);
                }).build()));
        // Zone Eater — le monstre qu'il attaque est détruit à la End Phase du 5e tour après l'attaque.
        r.register(SimpleScript.of(86100785L, EffectDefinition.builder("eat", CONTINUOUS).onEvent((ctx, e) -> {
            if (!(e instanceof DuelEvent.AttackDeclared a) || a.attackerUid() != ctx.source().uid || a.targetUid() <= 0) return;
            CardInstance foe = ctx.state().card(a.targetUid());
            if (foe != null) ctx.destroyAtEndPhaseOfTurn(foe, ctx.state().turnNumber() + 5);
        }).build()));

        // --- Hobby League 5 --------------------------------------------------------------------
        // Crystal Beast Ruby Carbuncle — Invoqué Spécialement : les « Crystal Beast » de votre Zone Magie/Piège reviennent ;
        // détruit face recto : posé comme Magie Continue au lieu du Cimetière.
        r.register(SimpleScript.of(32710364L,
                rule("crystal", RestrictionKind.PLACED_AS_SPELL_WHEN_DESTROYED, (ctx, c) -> false),
                EffectDefinition.builder("call", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .condition(ctx -> hasZone(ctx) && !stored(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = stored(ctx);
                            int room = (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
                            if (found.isEmpty() || room == 0) return;
                            if (found.size() > room) found = ctx.select("ygocraft.select.special_summon", found, room, room);
                            var position = ctx.choosePosition(found.getFirst());
                            for (CardInstance c : found) ctx.specialSummon(c, ctx.controller(), position);
                        }).build()));
        // Green Gadget — Invoqué Normalement ou Spécialement : 1 « Red Gadget » du Deck à la main.
        r.register(SimpleScript.of(41172955L, EffectDefinition.builder("gear", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                .condition(ctx -> !deckNamed(ctx, c -> Filters.hasName(c, "Red Gadget")).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = deckNamed(ctx, c -> Filters.hasName(c, "Red Gadget"));
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
        // Crystal Beacon — avec 2 « Crystal Beast » en Zone Magie/Piège : 1 « Crystal Beast » du Deck.
        r.register(SimpleScript.of(95326659L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> stored(ctx).size() >= 2 && hasZone(ctx) && !beaconTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    if (stored(ctx).size() >= 2) SpecialScriptsZ.summonFromDeck(ctx, beaconTargets(ctx));
                }).build()));
        // The Six Samurai - Zanji — détruit le monstre qu'il a attaqué (avec un autre Six Samurai) ; un autre peut mourir à sa place.
        r.register(SimpleScript.of(95519486L,
                rule("shield", RestrictionKind.DESTROYS_INSTEAD_OF_SELF, (ctx, c) -> otherSamurai(ctx, c)),
                EffectDefinition.builder("track", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "zanji", a.attackerUid() == ctx.source().uid ? Math.max(a.targetUid(), 0) : 0);
                })).build(),
                EffectDefinition.builder("slash", TRIGGER).canMissTiming().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && slashed(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = slashed(ctx);
                            ctx.setCardCounter(ctx.source(), "zanji", 0);
                            if (foe != null) ctx.destroy(foe);
                        }).build()));

        // --- Jump ------------------------------------------------------------------------------
        // Victory Dragon — jamais Invoqué Spécialement, 3 Sacrifices Dragon ; « gagne le Match » : un duel du mod se joue seul.
        r.register(SpecialScriptsJ.prize(44910027L, MonsterRace.DRAGON));

        // --- GX03 ------------------------------------------------------------------------------
        // Brain Crusher — End Phase : ressuscite chez vous 1 monstre adverse qu'il a détruit au combat ce tour.
        r.register(SimpleScript.of(81919143L, EffectDefinition.builder("brainwash", TRIGGER).optional().oncePerTurn().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source()))
                .condition(SpecialScriptsZ::hasZone)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()
                        && ctx.destroyedByBattleThisTurn(ctx.source()).contains(c) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && hasZone(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));
        // Hunter Owl — +500 ATK par monstre VENT à vous ; avec un autre VENT, ne peut pas être attaqué.
        r.register(SimpleScript.of(51962254L,
                EffectDefinition.builder("flock", CONTINUOUS).scalingAura(Filters.self(), ctx -> 500 * (int) winds(ctx), ctx -> 0).build(),
                rule("perch", RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> c == ctx.source()
                        && ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(m -> m != c && m.isFaceUp() && ctx.hasAttribute(m, Attribute.WIND)))));
        // Masked Chopper — détruit un monstre adverse au combat : 2000 dommages.
        r.register(SimpleScript.of(87350908L, EffectDefinition.builder("chop", TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 2000)).build()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean hasZone(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean phantom(CardInstance c) {
        return c.data.name().contains("Phantom Beast") || Filters.hasName(c, "Gazelle the King of Mythical Beasts");
    }

    /** Le monstre « Gazelle » ou « Phantom Beast » du contrôleur visé par l'attaque en cours. */
    private static CardInstance guarded(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return t != null && t.controller() == ctx.controller() && up(t) && phantom(t) ? t : null;
    }

    private static boolean sharesAttribute(EffectContext ctx, CardInstance m) {
        for (Attribute a : Attribute.values()) if (ctx.hasAttribute(m, a) && ctx.hasAttribute(ctx.source(), a)) return true;
        return false;
    }

    private static List<CardInstance> deckNamed(EffectContext ctx, Predicate<CardInstance> f) {
        return new ArrayList<>(ctx.state().player(ctx.controller()).deck().stream().filter(f).toList());
    }

    private static List<CardInstance> kuribohs(EffectContext ctx) {
        return deckNamed(ctx, c -> Filters.hasName(c, "Kuriboh") || Filters.hasName(c, "Winged Kuriboh"));
    }

    private static boolean crystal(CardInstance c) { return c.data.isMonster() && c.data.name().contains("Crystal Beast"); }

    /** « Crystal Beast » face recto dans la Zone Magie/Piège du contrôleur. */
    private static List<CardInstance> stored(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).spellTraps().stream()
                .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && crystal(c)).distinct().toList();
    }

    private static List<CardInstance> beaconTargets(EffectContext ctx) {
        return deckNamed(ctx, c -> crystal(c) && ctx.canBeSpecialSummoned(c));
    }

    private static void summonFromDeck(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty() || !hasZone(ctx)) return;
        CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean otherSamurai(EffectContext ctx, CardInstance c) {
        return c != ctx.source() && up(c) && c.controller() == ctx.controller() && c.data.name().contains("Six Samurai")
                && !c.data.name().equals(ctx.source().data.name());
    }

    private static CardInstance slashed(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "zanji");
        CardInstance foe = uid > 0 ? ctx.state().card(uid) : null;
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE && up(ctx.source())
                && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> otherSamurai(ctx, c)) ? foe : null;
    }

    private static long winds(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m.isFaceUp() && ctx.hasAttribute(m, Attribute.WIND)).count();
    }
}
