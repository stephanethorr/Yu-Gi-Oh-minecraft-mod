package com.ygocraft.cards.bosh;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Breakers of Shadow, lot B (avec les cartes SR01, SDMP et YGLD du même lot). */
final class BoshScriptsB {
    private BoshScriptsB() {}

    private static final String MONARCH = "Monarch", ATLANTEAN = "Atlantean", LINK = "follow";
    static final CardData VASSAL_TOKEN = CardData.monster(22404676L, "Vassal Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT, MonsterRace.THUNDER, 1, 800, 1000), "");
    /** The Prime Monarch Invoqué depuis le Cimetière. */
    private static final MonsterData PRIME = new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT, MonsterRace.FAIRY, 5, 1000, 2400);

    static void register(CardScriptRegistry r) {
        monarchs(r);
        vassals(r);
        monarchCards(r);
        others(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... defs) { r.register(new SimpleScript(id, List.of(defs))); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean freeZone(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean upMonster(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean monarchSpellTrap(CardInstance c) { return !c.data.isMonster() && Filters.isArchetype(c, MONARCH); }

    private static boolean printed800(CardInstance c) {
        return c.data.isMonster() && c.data.monster().atk() == 800 && c.data.monster().def() == 1000;
    }

    private static boolean printedBig(CardInstance c) {
        return c.data.isMonster() && c.data.monster().atk() >= 2400 && c.data.monster().def() == 1000;
    }

    private static List<CardInstance> in(List<CardInstance> zone, java.util.function.Predicate<CardInstance> p) {
        return zone.stream().filter(p).toList();
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP;
    }

    private static boolean tributeSummonedSelf(EffectContext ctx, DuelEvent e) {
        return summonedSelf(ctx, e) && ctx.wasTributeSummoned(ctx.source());
    }

    /** « If this card is Tributed for a Tribute Summon ». */
    private static boolean tributedForSummon(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Tributed t && t.uid() == ctx.source().uid
                && ctx.tributedForSummonTurn(ctx.source()) == ctx.state().turnNumber();
    }

    private static void lockExtra(EffectContext ctx) {
        ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (x, c) -> c.zone() == ZoneType.EXTRA_DECK);
    }

    private static void specialSummonSelf(EffectContext ctx) {
        CardInstance self = ctx.source();
        if (self.zone() == ZoneType.HAND && freeZone(ctx) && ctx.canBeSpecialSummoned(self))
            ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).forEach(ctx::returnToHand);
        ctx.shuffleDeck(ctx.controller());
    }

    // ------------------------------------------------------------------ Monarques Ehther et Erebus

    private static List<CardInstance> monarchSources(EffectContext ctx) {
        List<CardInstance> all = new ArrayList<>(in(me(ctx).hand(), c -> monarchSpellTrap(c) && ctx.canReachGraveyard(c)));
        all.addAll(in(me(ctx).deck(), c -> monarchSpellTrap(c) && ctx.canReachGraveyard(c)));
        return all;
    }

    private static boolean twoNames(EffectContext ctx) {
        return monarchSources(ctx).stream().map(c -> c.data.name()).distinct().count() >= 2;
    }

    /** Envoie 2 Magies/Pièges « Monarch » de noms différents ; vrai si les 2 sont arrivées au Cimetière. */
    private static boolean sendTwo(EffectContext ctx) {
        if (!twoNames(ctx)) return false;
        List<CardInstance> pool = monarchSources(ctx);
        CardInstance first = ctx.select("ygocraft.select.send", pool, 1, 1).getFirst();
        CardInstance second = ctx.select("ygocraft.select.send",
                in(pool, c -> !c.data.name().equals(first.data.name())), 1, 1).getFirst();
        boolean fromDeck = first.zone() == ZoneType.DECK || second.zone() == ZoneType.DECK;
        ctx.sendToGraveyard(first);
        ctx.sendToGraveyard(second);
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
        return ctx.state().card(first.uid).zone() == ZoneType.GRAVEYARD && ctx.state().card(second.uid).zone() == ZoneType.GRAVEYARD;
    }

    private static EffectDefinition[] oneTributeRules() {
        return new EffectDefinition[] {
                rule("tributed_one", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> ctx.wasTributeSummoned(c)),
                rule("tributed_one_set", RestrictionKind.MAY_SET_WITH_ONE_TRIBUTE_TOO, (ctx, c) -> false)};
    }

    private static List<CardInstance> ehtherDeck(EffectContext ctx) {
        return in(me(ctx).deck(), c -> printedBig(c) && ctx.canBeSpecialSummoned(c));
    }

    private static List<String> opponentZones(EffectContext ctx) {
        List<String> keys = new ArrayList<>();
        if (!foe(ctx).hand().isEmpty()) keys.add("ygocraft.option.opponent_hand");
        if (!foe(ctx).monsters().isEmpty() || !foe(ctx).spellTraps().isEmpty() || foe(ctx).fieldZone() != null)
            keys.add("ygocraft.option.opponent_field");
        if (!foe(ctx).graveyard().isEmpty()) keys.add("ygocraft.option.opponent_grave");
        return keys;
    }

    private static void erebusShuffle(EffectContext ctx) {
        List<String> keys = opponentZones(ctx);
        if (keys.isEmpty()) return;
        String key = keys.size() == 1 ? keys.getFirst() : keys.get(ctx.chooseOption(ctx.controller(), "ygocraft.select.erebus", keys));
        CardInstance pick;
        if (key.endsWith("_hand")) pick = foe(ctx).hand().get(ctx.randomIndex(foe(ctx).hand().size()));
        else {
            List<CardInstance> pool = new ArrayList<>();
            if (key.endsWith("_grave")) pool.addAll(foe(ctx).graveyard());
            else {
                pool.addAll(foe(ctx).monsters());
                pool.addAll(foe(ctx).spellTraps());
                if (foe(ctx).fieldZone() != null) pool.add(foe(ctx).fieldZone());
            }
            pick = ctx.select("ygocraft.select.shuffle_into_deck", pool, 1, 1).getFirst();
        }
        ctx.shuffleIntoDeckOf(pick, pick.owner);
    }

    private static void monarchs(CardScriptRegistry r) {
        // Ehther the Heavenly Monarch
        EffectDefinition[] one = oneTributeRules();
        add(r, 96570609L, one[0], one[1],
                on("ehther_descend", EffectType.TRIGGER).optional().specialSummons()
                        .when(BoshScriptsB::tributeSummonedSelf)
                        .condition(ctx -> freeZone(ctx) && twoNames(ctx) && !ehtherDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!sendTwo(ctx) || !freeZone(ctx)) return;
                            List<CardInstance> found = ehtherDeck(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) ctx.returnToHandAtEndOfTurn(c);
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("ehther_call", EffectType.QUICK).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().turnPlayer() == ctx.opponent()
                                && ctx.state().phase().isMain() && ctx.tributeSummonableNow().contains(ctx.source())
                                && ctx.state().chain().links().stream().noneMatch(l -> l.source() == ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> in(me(ctx).graveyard(), BoshScriptsB::monarchSpellTrap), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.HAND) ctx.tributeSummonNow(c -> c == self);
                        }).build());

        // Erebus the Underworld Monarch
        one = oneTributeRules();
        add(r, 23064604L, one[0], one[1],
                on("erebus_descend", EffectType.TRIGGER).optional()
                        .when(BoshScriptsB::tributeSummonedSelf)
                        .condition(ctx -> twoNames(ctx) && !opponentZones(ctx).isEmpty())
                        .resolve(ctx -> { if (sendTwo(ctx)) erebusShuffle(ctx); }).build(),
                on("grave_erebus", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().phase().isMain())
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> in(me(ctx).hand(), BoshScriptsB::monarchSpellTrap), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && printedBig(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());

        // Eidos the Underworld Squire
        add(r, 59463312L,
                on("eidos_gain", EffectType.TRIGGER).allowedInDamageStep()
                        .when(BoshScriptsB::summonedSelf)
                        .resolve(ctx -> ctx.grantExtraTributeSummon()).build(),
                on("grave_eidos", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && freeZone(ctx) && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c != ctx.source() && printed800(c) && !Filters.hasName(c, "Eidos the Underworld Squire")
                                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && freeZone(ctx)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                            lockExtra(ctx);
                        }).build());

        // Edea the Heavenly Squire
        add(r, 95457011L,
                on("edea_call", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when(BoshScriptsB::summonedSelf)
                        .condition(ctx -> freeZone(ctx) && !edeaDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = edeaDeck(ctx);
                            if (!freeZone(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                            ctx.shuffleDeck(ctx.controller());
                            lockExtra(ctx);
                        }).build(),
                on("edea_recall", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp()
                                && c.owner == ctx.controller() && monarchSpellTrap(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());
    }

    private static List<CardInstance> edeaDeck(EffectContext ctx) {
        return in(me(ctx).deck(), c -> printed800(c) && !Filters.hasName(c, "Edea the Heavenly Squire")
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE));
    }

    // ------------------------------------------------------------------ Vassaux

    private static List<CardInstance> bigGrave(EffectContext ctx) {   // Spirit Elimination : lu par l'aide
        return ctx.banishableGraveyardMonsters((x, c) -> !c.data.monster().isXyz() && !c.data.monster().isLink() && c.data.monster().level() >= 5);
    }

    private static List<CardInstance> setCards(EffectContext ctx) {
        List<CardInstance> all = new ArrayList<>(in(foe(ctx).monsters(), c -> !c.isFaceUp()));
        all.addAll(in(foe(ctx).spellTraps(), c -> !c.isFaceUp()));
        if (foe(ctx).fieldZone() != null && !foe(ctx).fieldZone().isFaceUp()) all.add(foe(ctx).fieldZone());
        return all;
    }

    private static boolean handSummonable(EffectContext ctx) {
        return ctx.source().zone() == ZoneType.HAND && freeZone(ctx) && ctx.canBeSpecialSummoned(ctx.source());
    }

    private static EffectDefinition.Builder tributeTrigger(String key) {
        return on(key, EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().when(BoshScriptsB::tributedForSummon);
    }

    private static List<CardInstance> garumDeck(EffectContext ctx) {
        return in(me(ctx).deck(), c -> printed800(c) && !Filters.hasName(c, "Garum the Storm Vassal"));
    }

    private static void vassals(CardScriptRegistry r) {
        // Lucius the Shadow Vassal
        add(r, 58786132L,
                on("lucius_rise", EffectType.IGNITION).fromHand().hardOncePerTurn().specialSummons()
                        .condition(BoshScriptsB::handSummonable)
                        .cost(Cost.choose("ygocraft.select.banish_cost", BoshScriptsB::bigGrave, 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> { specialSummonSelf(ctx); lockExtra(ctx); }).build(),
                tributeTrigger("lucius_look")
                        .condition(ctx -> !setCards(ctx).isEmpty())
                        .restriction(RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_THIS_EFFECT, (ctx, c) -> false)
                        .resolve(ctx -> {
                            List<CardInstance> set = setCards(ctx);
                            if (!set.isEmpty()) ctx.selectRevealed(ctx.controller(), "ygocraft.select.look_at", set, 0, 1);
                        }).build());

        // Mithra the Thunder Vassal
        add(r, 22404675L,
                on("mithra_rise", EffectType.IGNITION).fromHand().hardOncePerTurn().specialSummons()
                        .condition(ctx -> handSummonable(ctx) && foe(ctx).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            lockExtra(ctx);
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.HAND || !freeZone(ctx) || !ctx.canBeSpecialSummoned(self)
                                    || !ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                            if (foe(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummonToken(VASSAL_TOKEN, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                tributeTrigger("mithra_gain")
                        .condition(ctx -> ctx.state().turnPlayer() == ctx.controller())
                        .resolve(ctx -> ctx.grantExtraTributeSummon()).build());

        // Landrobe the Rock Vassal
        add(r, 95993388L,
                on("landrobe_rise", EffectType.IGNITION).fromHand().hardOncePerTurn().specialSummons().threatensMonsters()
                        .condition(BoshScriptsB::handSummonable)
                        .target(Targeting.exactly(1, (ctx, c) -> upMonster(c) && c.controller() == ctx.opponent() && ctx.canBeTurnedFaceDown(c)))
                        .resolve(ctx -> {
                            lockExtra(ctx);
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (self.zone() != ZoneType.HAND || !freeZone(ctx) || !ctx.canBeSpecialSummoned(self)
                                    || !ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                            if (ctx.isStillValidTarget(t) && upMonster(t)) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                        }).build(),
                tributeTrigger("landrobe_recover")
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && printed800(c) && !Filters.hasName(c, "Landrobe the Rock Vassal")))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());

        // Berlineth the Firestorm Vassal
        add(r, 59808784L,
                on("berlineth_rise", EffectType.IGNITION).fromHand().hardOncePerTurn().specialSummons()
                        .condition(BoshScriptsB::handSummonable)
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> in(me(ctx).hand(), c -> c != ctx.source()), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .resolve(ctx -> { specialSummonSelf(ctx); lockExtra(ctx); }).build(),
                tributeTrigger("berlineth_banish")
                        .condition(ctx -> !foe(ctx).hand().isEmpty() && ctx.canBanish())
                        .resolve(ctx -> {
                            List<CardInstance> hand = foe(ctx).hand();
                            if (hand.isEmpty()) return;
                            CardInstance c = ctx.selectRevealed(ctx.controller(), "ygocraft.select.banish_hand", hand, 1, 1).getFirst();
                            ctx.banish(c);
                            if (c.zone() != ZoneType.BANISHED) return;
                            int incarnation = c.incarnation();
                            ctx.atEndPhase(end -> { if (c.zone() == ZoneType.BANISHED && c.incarnation() == incarnation) end.returnToHand(c); });
                        }).build());

        // Garum the Storm Vassal
        add(r, 22382087L,
                on("garum_rise", EffectType.IGNITION).fromHand().hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.canBeSpecialSummonedWithout(ctx.source(), null))
                        .cost(Cost.choose("ygocraft.select.return_cost", ctx -> in(me(ctx).monsters(), ctx::wasTributeSummoned), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::returnToHand)))
                        .resolve(ctx -> { lockExtra(ctx); specialSummonSelf(ctx); }).build(),
                tributeTrigger("garum_search")
                        .condition(ctx -> !garumDeck(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, garumDeck(ctx))).build());
    }

    // ------------------------------------------------------------------ Magies et Piège « Monarch »

    private static List<CardInstance> monarchDeck(EffectContext ctx) { return in(me(ctx).deck(), BoshScriptsB::monarchSpellTrap); }

    private static boolean domainLocks(EffectContext ctx) {
        return me(ctx).extraDeck().isEmpty() && me(ctx).monsters().stream().anyMatch(ctx::wasTributeSummoned)
                && foe(ctx).monsters().stream().noneMatch(ctx::wasTributeSummoned);
    }

    private static int domainBoost(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        return ctx.state().damageTiming() == DamageStepTiming.CALCULATION && a != null && t != null
                && a.controller() == ctx.controller() && t.controller() == ctx.opponent() && ctx.wasTributeSummoned(a) ? 800 : 0;
    }

    private static List<CardInstance> domainHand(EffectContext ctx) {
        return in(me(ctx).hand(), c -> c.data.isMonster() && c.data.monster().atk() == 2800 && c.data.monster().def() == 1000);
    }

    private static void monarchCards(CardScriptRegistry r) {
        // Pantheism of the Monarchs
        add(r, 22842126L,
                on("activate", EffectType.CARD_ACTIVATION).drawsCards()
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send",
                                ctx -> in(me(ctx).hand(), c -> c != ctx.source() && monarchSpellTrap(c) && ctx.canReachGraveyard(c)), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build(),
                on("grave_pantheism", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && monarchDeck(ctx).size() >= 3 && ctx.canBanishFromGraveyard())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> found = monarchDeck(ctx);
                            if (found.size() < 3) return;
                            List<CardInstance> shown = ctx.selectRevealed("ygocraft.select.reveal_cost", found, 3, 3);
                            shown.forEach(ctx::reveal);
                            ctx.selectRevealed(ctx.opponent(), "ygocraft.select.opponent_picks", shown, 1, 1).forEach(ctx::returnToHand);
                            ctx.shuffleDeck(ctx.controller());
                        }).build());

        // Domain of the True Monarchs
        add(r, 84171830L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                rule("domain_lock", RestrictionKind.OPPONENT_SPECIAL_SUMMON_BLOCKED,
                        (ctx, c) -> c.zone() == ZoneType.EXTRA_DECK && domainLocks(ctx)
                        // EDOPro : une Fusion qui prend un monstre Invoqué par Sacrifice comme Matériel n'est pas bloquée
                        && ctx.leavingMaterials().stream().noneMatch(ctx::wasTributeSummoned)),
                on("domain_boost", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c == ctx.attacker(), BoshScriptsB::domainBoost, ctx -> 0).build(),
                on("domain_level", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && !domainHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = domainHand(ctx);
                            if (!ctx.source().zone().isOnField() || hand.isEmpty()) return;
                            CardInstance c = ctx.selectRevealed("ygocraft.select.reveal_cost", hand, 1, 1).getFirst();
                            ctx.reveal(c);
                            ctx.changeLevelThisTurn(c, -2);
                        }).build());

        // The Prime Monarch
        add(r, 54241725L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("prime_recycle", EffectType.QUICK).oncePerTurn().drawsCards()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp())
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && monarchSpellTrap(c)))
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField() || !ctx.source().isFaceUp()) return;
                            boolean any = false;
                            for (int i = 0; i < 2; i++) {
                                CardInstance t = ctx.target(i);
                                if (!ctx.isStillValidTarget(t)) continue;
                                ctx.shuffleIntoDeckOf(t, t.owner);
                                any = true;
                            }
                            if (!any) return;
                            ctx.then();
                            ctx.draw(ctx.controller(), 1);
                        }).build(),
                on("grave_prime", EffectType.QUICK).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && freeZone(ctx))
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> in(me(ctx).graveyard(), c -> c != ctx.source() && monarchSpellTrap(c)), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && freeZone(ctx))
                                ctx.specialSummonAsNormalMonster(PRIME, BattlePosition.FACE_UP_DEFENSE);
                        }).build());
    }

    // ------------------------------------------------------------------ Autres

    private static List<CardInstance> neptaCost(EffectContext ctx) {
        return in(me(ctx).deck(), c -> c.data.isMonster() && neptaOk(c) && ctx.canReachGraveyard(c)
                && me(ctx).deck().stream().anyMatch(o -> o != c && neptaOk(o)));
    }

    private static boolean neptaOk(CardInstance c) {
        return Filters.isArchetype(c, ATLANTEAN) && !Filters.hasName(c, "Neptabyss, the Atlantean Prince");
    }

    private static boolean paidForWater(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardMoved m) || m.uid() != ctx.source().uid || m.to() != ZoneType.GRAVEYARD) return false;
        var by = ctx.sentAsCostBy(ctx.source());
        return by != null && by.isMonster() && by.monster().attribute() == Attribute.WATER;
    }

    private static CardInstance followed(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), LINK);
        CardInstance c = uid == 0 ? null : ctx.state().card(uid - 1);
        return c != null && upMonster(c) && c.incarnation() + 1 == ctx.cardCounter(ctx.source(), LINK + "_inc") ? c : null;
    }

    private static boolean shielded(EffectContext ctx, CardInstance c) {
        return ctx.source().zone().isOnField() && ctx.source().isFaceUp() && followed(ctx) == c;
    }

    /** Le monstre adverse de Niveau 5 ou plus que le Synchro ciblé combat, sinon null. */
    private static CardInstance bigFoe(EffectContext ctx) {
        CardInstance mine = followed(ctx), a = ctx.attacker(), t = ctx.attackTarget();
        if (mine == null) return null;
        CardInstance other = a == mine ? t : t == mine ? a : null;
        return other != null && upMonster(other) && other.controller() == ctx.opponent() && !other.data.monster().isXyz()
                && !other.data.monster().isLink() && !ctx.levelAtMost(other, 4) ? other : null;
    }

    private static List<CardInstance> earthWaterFireWind(EffectContext ctx, Attribute a) {
        return in(me(ctx).deck(), c -> c.data.isMonster() && c.data.monster().attribute() == a);
    }

    private static final List<Attribute> FOUR = List.of(Attribute.EARTH, Attribute.WATER, Attribute.FIRE, Attribute.WIND);

    private static boolean inPendulumZone(CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.isPendulumCard();
    }

    private static boolean magicianBeside(EffectContext ctx) {
        return me(ctx).pendulumScales().stream().anyMatch(c -> c != ctx.source() && Filters.isArchetype(c, "Magician"));
    }

    private static List<CardInstance> renewalSummons(EffectContext ctx) {
        return ctx.recentEvents().stream()
                .filter(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type() != SummonType.FLIP)
                .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                .filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE).toList();
    }

    private static boolean caster(EffectContext ctx, CardInstance c) {
        return upMonster(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.SPELLCASTER;
    }

    private static boolean speedroid(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "Speedroid") && !c.data.monster().isXyz() && c.data.monster().level() > 0;
    }

    private static boolean synchroOfOtherLevel(EffectContext ctx, CardInstance c, int level) {
        return upMonster(c) && c.controller() == ctx.controller() && c.data.monster().frame() == MonsterFrame.SYNCHRO
                && !(ctx.levelAtMost(c, level) && !ctx.levelAtMost(c, level - 1));
    }

    private static boolean providenceTarget(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null) return false;
        var card = link.source().data;
        // activation d'une carte Magie/Piège, ou effet d'un monstre (ni effet de Magie/Piège déjà sur le Terrain, ni effet Pendule)
        return link.effect().type() == EffectType.CARD_ACTIVATION || card.isMonster() && !inPendulumZone(link.source());
    }

    private static boolean sameKind(CardInstance c, com.ygocraft.engine.chain.ChainLink link) {
        CardData card = link.source().data;
        if (card.isMonster() && link.effect().type() == EffectType.CARD_ACTIVATION) return c.data.isSpell();   // échelle Pendule = Magie
        return card.isMonster() ? c.data.isMonster() : card.isSpell() ? c.data.isSpell() : c.data.isTrap();
    }

    private static void others(CardScriptRegistry r) {
        // Neptabyss, the Atlantean Prince
        add(r, 21565445L,
                on("nepta_call", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> upMonster(ctx.source()) && !neptaCost(ctx).isEmpty())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost", BoshScriptsB::neptaCost, 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> search(ctx, in(me(ctx).deck(), BoshScriptsB::neptaOk))).build(),
                on("nepta_tide", EffectType.TRIGGER).hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when(BoshScriptsB::paidForWater)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && neptaOk(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && freeZone(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build());

        // Dragonpulse Magician (Effet Pendule seulement : Monstre Normal)
        add(r, 15146890L,
                on("pend_dragonpulse", EffectType.IGNITION).oncePerTurn().destroysTargets().threatensMonsters()
                        .condition(ctx -> inPendulumZone(ctx.source()) && magicianBeside(ctx))
                        .cost(Cost.choose("ygocraft.select.discard_cost",
                                ctx -> in(me(ctx).hand(), c -> c.data.isMonster() && c.isPendulumCard()), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .target(Targeting.exactly(1, (ctx, c) -> upMonster(c)))
                        .resolve(ctx -> {
                            if (inPendulumZone(ctx.source()) && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }).build());

        // Follow Wing
        add(r, 42776855L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> upMonster(c) && c.controller() == ctx.controller()
                                && c.data.monster().frame() == MonsterFrame.SYNCHRO))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.source().zone().isOnField() || !ctx.isStillValidTarget(t) || !upMonster(t)) return;
                            ctx.setCardCounter(ctx.source(), LINK, t.uid + 1);
                            ctx.setCardCounter(ctx.source(), LINK + "_inc", t.incarnation() + 1);
                        }).build(),
                rule("follow_battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, BoshScriptsB::shielded),
                rule("follow_effects", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> shielded(ctx, c)
                        && ctx.resolvingLink() != null && ctx.resolvingLink().controller() == ctx.opponent()),
                on("follow_strike", EffectType.TRIGGER).optional().allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && bigFoe(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance mine = followed(ctx), other = bigFoe(ctx);
                            if (!ctx.source().zone().isOnField() || mine == null || other == null) return;
                            int atk = Math.max(0, other.data.monster().atk());
                            if (ctx.destroy(other)) ctx.modifyStatsUntil(mine, atk, 0, EffectContext.Until.END_OF_TURN);
                        }).build(),
                on("follow_turned", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PositionChanged p && p.uid() + 1 == ctx.cardCounter(ctx.source(), LINK)
                            && !ctx.state().card(p.uid()).isFaceUp()) ctx.setCardCounter(ctx.source(), LINK, 0);   // lien perdu (EDOPro : RESET_TURN_SET)
                }).build(),
                on("follow_broken", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE && m.to() != ZoneType.MONSTER_ZONE
                                && m.uid() + 1 == ctx.cardCounter(ctx.source(), LINK))
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.destroy(ctx.source()); }).build());

        // Dark Doriado
        add(r, 62312469L,
                on("pend_doriado", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> inPendulumZone(ctx.source()) && upMonster(c) && c.controller() == ctx.controller()
                                        && FOUR.stream().anyMatch(a -> ctx.hasAttribute(c, a)),
                                BoshScriptsB::doriadoBoost, BoshScriptsB::doriadoBoost).build(),
                on("doriado_stack", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when(BoshScriptsB::summonedSelf)
                        .condition(ctx -> FOUR.stream().noneMatch(a -> earthWaterFireWind(ctx, a).isEmpty()))
                        .resolve(ctx -> {
                            if (FOUR.stream().anyMatch(a -> earthWaterFireWind(ctx, a).isEmpty())) return;
                            List<CardInstance> picked = new ArrayList<>();
                            for (Attribute a : FOUR)
                                picked.add(ctx.selectRevealed("ygocraft.select.stack_attribute", earthWaterFireWind(ctx, a), 1, 1).getFirst());
                            picked.forEach(ctx::reveal);
                            ctx.shuffleDeck(ctx.controller());
                            ctx.reorderDeckTop(ctx.controller(), ctx.select("ygocraft.select.order_top", picked, 4, 4));
                        }).build());

        // Dark Renewal
        add(r, 9287078L, on("activate", EffectType.CARD_ACTIVATION).specialSummons().threatensMonsters()
                .condition(ctx -> !renewalSummons(ctx).isEmpty())
                .target(Targeting.exactly(2, (ctx, c) -> renewalSummons(ctx).contains(c) || caster(ctx, c))
                        .withSetRule((ctx, t) -> t.size() == 2 && (renewalSummons(ctx).contains(t.get(0)) && caster(ctx, t.get(1))
                                || renewalSummons(ctx).contains(t.get(1)) && caster(ctx, t.get(0)))))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (!ctx.isStillValidTarget(a) || !ctx.isStillValidTarget(b)) return;
                    ctx.sendToGraveyard(a);
                    ctx.sendToGraveyard(b);
                    if (ctx.state().card(a.uid) == null || ctx.state().card(b.uid) == null
                            || ctx.state().card(a.uid).zone() != ZoneType.GRAVEYARD || ctx.state().card(b.uid).zone() != ZoneType.GRAVEYARD
                            || !freeZone(ctx)) return;
                    List<CardInstance> found = new ArrayList<>(me(ctx).deck());
                    found.addAll(me(ctx).graveyard());
                    found.removeIf(c -> !(c.data.isMonster() && ctx.race(c) == MonsterRace.SPELLCASTER
                            && ctx.hasAttribute(c, Attribute.DARK) && ctx.canBeSpecialSummoned(c)));
                    if (found.isEmpty()) return;
                    ctx.then();
                    ctx.selectRevealed("ygocraft.select.special_summon_optional", found, 0, 1).forEach(c -> {
                        boolean fromDeck = c.zone() == ZoneType.DECK;
                        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        if (fromDeck) ctx.shuffleDeck(ctx.controller());
                    });
                }).build());

        // Ultimate Providence
        add(r, 38891741L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                .condition(BoshScriptsB::providenceTarget)
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.respondingTo() == null ? List.of()
                                : in(me(ctx).hand(), c -> c != ctx.source() && sameKind(c, ctx.respondingTo())), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    ctx.negateActivation(link);
                    // un effet activé depuis la main : la carte est aussi détruite (le moteur ne détruit que sur le Terrain)
                    if (link.source().zone() == ZoneType.HAND) ctx.sendToGraveyard(link.source());
                }).build());

        // Hi-Speed Re-Level
        add(r, 15555120L, on("activate", EffectType.CARD_ACTIVATION)
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> in(ctx.banishableGraveyardMonsters((x, m) -> true), c -> speedroid(ctx, c)
                                && me(ctx).monsters().stream().anyMatch(m -> synchroOfOtherLevel(ctx, m, c.data.monster().level()))), 1,
                        (ctx, chosen) -> chosen.forEach(c -> {
                            ctx.setCostValue(c.data.monster().level());
                            ctx.banish(c);
                        })))
                .target(Targeting.exactly(1, (ctx, c) -> synchroOfOtherLevel(ctx, c, ctx.costValue())).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !upMonster(t) || !synchroOfOtherLevel(ctx, t, ctx.costValue())) return;
                    ctx.setLevelThisTurn(t, ctx.costValue());
                    ctx.modifyStatsUntil(t, 500 * ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                }).build());
    }

    private static int doriadoBoost(EffectContext ctx) {
        return 200 * (int) me(ctx).monsters().stream().filter(CardInstance::isFaceUp).map(ctx::attribute).distinct().count();
    }
}
