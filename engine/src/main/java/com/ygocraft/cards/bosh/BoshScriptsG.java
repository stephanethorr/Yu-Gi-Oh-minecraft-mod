package com.ygocraft.cards.bosh;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;
import java.util.ArrayList;
import java.util.List;

/** Breakers of Shadow, lot G : Épée Destructrice, Goyo, Buster Blader et divers. */
final class BoshScriptsG {
    private BoshScriptsG() {}

    private static final String BUSTER = "Buster Blader", SWORD = "Destruction Sword", BLS = "Black Luster Soldier";

    static void register(CardScriptRegistry r) {
        destructionSwords(r);
        busterBlader(r);
        goyo(r);
        others(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f).build();
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition... effects) {
        r.register(new SimpleScript(id, List.of(effects)));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState op(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean monsterUp(EffectContext ctx) { return up(ctx.source()); }

    /** La carte est équipée à un monstre (face recto en Zone Magie & Piège). */
    private static boolean equipped(CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.equippedToUid() != null;
    }

    private static boolean swordMonster(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, SWORD); }

    private static boolean dragon(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON; }

    /** Dragons que l'adversaire contrôle (face recto) ou a au Cimetière. */
    private static int opponentDragons(EffectContext ctx) {
        return (int) (op(ctx).monsters().stream().filter(c -> c.isFaceUp() && dragon(ctx, c)).count()
                + op(ctx).graveyard().stream().filter(c -> dragon(ctx, c)).count());
    }

    private static Cost banishSelfFromGrave() {
        return Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard() && ctx.canBanish(),
                ctx -> ctx.banish(ctx.source()));
    }

    /** « discard 1 "Destruction Sword" card ». */
    private static Cost discardSword() {
        return Cost.sending(Cost.choose("ygocraft.select.discard_cost",
                ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source() && Filters.isArchetype(c, SWORD)).toList(), 1,
                (ctx, chosen) -> chosen.forEach(ctx::discard)));
    }

    private static boolean controlsBuster(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.hasName(c, BUSTER));
    }

    private static void addSelf(EffectContext ctx) {
        if (ctx.source().zone() == ZoneType.GRAVEYARD && ctx.addable(ctx.source())) ctx.returnToHand(ctx.source());
    }

    private static void specialSummonSelfFromGrave(EffectContext ctx) {
        CardInstance self = ctx.source();
        if (self.zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(self)) {
            ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
        }
    }

    // ------------------------------------------------------------------ « Destruction Sword »

    /** « You can target 1 "Buster Blader" you control; equip this monster from your hand or your side of the field. » */
    private static EffectDefinition equipSelf(boolean fromHand) {
        var b = on(fromHand ? "equip_hand" : "equip_field", IGNITION);
        if (fromHand) b.fromHand();
        return b.condition(ctx -> (fromHand ? ctx.source().zone() == ZoneType.HAND : monsterUp(ctx))
                        && me(ctx).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c != ctx.source()
                        && Filters.hasName(c, BUSTER)))
                .resolve(ctx -> {
                    CardInstance self = ctx.source(), t = ctx.target(0);
                    if (self.zone() != (fromHand ? ZoneType.HAND : ZoneType.MONSTER_ZONE) || !fromHand && !self.isFaceUp()) return;
                    if (ctx.isStillValidTarget(t) && up(t) && t.controller() == ctx.controller() && me(ctx).freeSpellTrapZone() >= 0) {
                        ctx.equipMonster(self, t);
                    } else {
                        ctx.sendToGraveyard(self);
                    }
                }).build();
    }

    private static void destructionSwords(CardScriptRegistry r) {
        // Destruction Sword Flash
        card(r, 15155568L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> ctx.canBanish() && !op(ctx).monsters().isEmpty()
                                && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && listsBuster(c)))
                        .resolve(ctx -> {
                            for (CardInstance c : op(ctx).monsters()) ctx.banish(c);
                        }).build(),
                on("grave_flash", QUICK).threatensMonsters()
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return ctx.source().zone() == ZoneType.GRAVEYARD && link != null && link.targetUids().stream()
                                    .map(u -> ctx.state().card(u)).anyMatch(c -> c != null && up(c)
                                            && c.controller() == ctx.controller() && Filters.isArchetype(c, BUSTER));
                        })
                        .cost(banishSelfFromGrave())
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null || !ctx.negateEffect(link)) return;
                            CardInstance s = link.source();
                            if (s.zone().isOnField()) ctx.destroy(s);
                        }).build());

        // Buster Whelp of the Destruction Swordsman
        card(r, 49823708L,
                on("search", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.SET
                                && s.type() != SummonType.FLIP && !s.type().isSpecial())
                        .condition(ctx -> !whelpSearch(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = whelpSearch(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("whelp#field", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx) && !whelpBusters(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> found = whelpBusters(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build(),
                on("grave_whelp#grave", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && controlsBuster(ctx)
                                && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(discardSword())
                        .resolve(BoshScriptsG::specialSummonSelfFromGrave).build());

        // Dragon Buster Destruction Sword
        card(r, 76218313L, equipSelf(true), equipSelf(false),
                rule("lock", RestrictionKind.OPPONENT_SPECIAL_SUMMON_BLOCKED,
                        (ctx, c) -> equipped(ctx.source()) && c.zone() == ZoneType.EXTRA_DECK),
                on("unequip", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> equipped(ctx.source()) && me(ctx).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (equipped(ctx.source())) ctx.unequipAndSummon(ctx.source(), ctx.choosePosition(ctx.source()));
                        }).build());

        // Wizard Buster Destruction Sword
        card(r, 2602411L, equipSelf(true), equipSelf(false),
                rule("mute", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                        (ctx, c) -> equipped(ctx.source()) && c.zone() == ZoneType.GRAVEYARD && c.owner != ctx.controller()),
                on("recover", IGNITION)
                        .condition(ctx -> equipped(ctx.source()))
                        .cost(Cost.sending(Cost.of(ctx -> equipped(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && swordMonster(c) && !Filters.hasName(c, "Wizard Buster Destruction Sword") && ctx.addable(c)))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
                        }).build());

        // Robot Buster Destruction Sword
        CardFilter faceUpOpponentCard = (ctx, c) -> equipped(ctx.source()) && c.controller() != ctx.controller()
                && c.zone().isOnField() && c.isFaceUp();
        card(r, 38601126L, equipSelf(true), equipSelf(false),
                rule("mute_activation", RestrictionKind.CANNOT_BE_ACTIVATED, faceUpOpponentCard),
                rule("mute_effects", RestrictionKind.NO_SPELL_TRAP_ACTIVATIONS, faceUpOpponentCard),
                on("power", IGNITION)
                        .condition(ctx -> equipped(ctx.source()))
                        .cost(Cost.sending(Cost.of(ctx -> equipped(ctx.source()), ctx -> {
                            CardInstance holder = ctx.equippedMonster(ctx.source());
                            if (holder != null) ctx.setCardCounter(holder, "robot_sword", 1);
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> {
                            for (CardInstance c : ctx.state().monstersOnField()) {
                                if (ctx.cardCounter(c, "robot_sword") != 1) continue;
                                ctx.setCardCounter(c, "robot_sword", 0);
                                if (c.isFaceUp()) ctx.modifyStatsUntil(c, 1000, 0, EffectContext.Until.END_OF_TURN);
                            }
                        }).build());

        // Destruction Swordsman Fusion
        card(r, 41940225L,
                on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> !fusable(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> options = fusable(ctx);
                            if (options.isEmpty()) return;
                            CardInstance f = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
                            List<CardInstance> pool = materialPool(ctx);
                            List<List<CardInstance>> sets = materialSets(ctx, f, pool);
                            if (sets.isEmpty()) return;
                            List<CardInstance> usable = pool.stream().filter(c -> sets.stream().anyMatch(s -> s.contains(c))).toList();
                            int n = MaterialRules.fusionCount(f.data);
                            List<CardInstance> picked = ctx.select("ygocraft.select.fusion_materials", usable, n, n);
                            List<CardInstance> mats = sets.stream().anyMatch(s -> s.containsAll(picked)) ? picked : sets.getFirst();
                            BattlePosition pos = ctx.choosePosition(f);
                            if (ctx.fusionSummonHandOrEitherField(f, mats)) ctx.summonedInPosition(f, pos);
                        }).build(),
                on("grave_recover", IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.addable(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost", ctx -> me(ctx).hand(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .resolve(BoshScriptsG::addSelf).build());

        // Karma of the Destruction Swordsman
        CardFilter karmaTarget = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && c.data.isMonster()
                && ctx.canBanish();
        card(r, 78348934L,
                on("activate", CARD_ACTIVATION).hardOncePerTurn().allowedInDamageStep()
                        .condition(ctx -> !karmaHeroes(ctx).isEmpty())
                        .target(Targeting.upTo(3, karmaTarget).withSetRule((ctx, s) -> s.stream().map(ctx::race).distinct().count() <= 1))
                        .resolve(ctx -> {
                            int banished = 0;
                            for (CardInstance t : ctx.targets()) {
                                if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.GRAVEYARD) continue;
                                ctx.banish(t);
                                if (t.zone() == ZoneType.BANISHED) banished++;
                            }
                            List<CardInstance> heroes = karmaHeroes(ctx);
                            if (banished == 0 || heroes.isEmpty()) return;
                            CardInstance h = ctx.select("ygocraft.select.boost", heroes, 1, 1).getFirst();
                            ctx.modifyStatsUntil(h, 500 * banished, 500 * banished, EffectContext.Until.END_OF_TURN);
                        }).build(),
                on("grave_recover", IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.addable(ctx.source()))
                        .cost(discardSword())
                        .resolve(BoshScriptsG::addSelf).build());
    }

    private static List<CardInstance> whelpSearch(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, SWORD)
                && !Filters.hasName(c, "Buster Whelp of the Destruction Swordsman") && ctx.addable(c)).toList();
    }

    private static List<CardInstance> whelpBusters(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(me(ctx).hand());
        out.addAll(me(ctx).graveyard());
        out.removeIf(c -> !Filters.hasName(c, BUSTER) || !ctx.canBeSpecialSummonedWithout(c, ctx.source()));
        return out;
    }

    private static List<CardInstance> karmaHeroes(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp()
                && (Filters.isArchetype(c, BUSTER) || Filters.isArchetype(c, SWORD))).toList();
    }

    /** « Fusion Monster that lists "Buster Blader" as Material ». */
    private static boolean listsBuster(CardInstance c) {
        if (!c.data.isMonster() || c.data.monster().frame() != MonsterFrame.FUSION) return false;
        String t = c.data.text();
        int end = t.indexOf('\n');
        return (end < 0 ? t : t.substring(0, end)).contains("\"" + BUSTER + "\"");
    }

    private static List<CardInstance> materialPool(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>();
        for (CardInstance c : me(ctx).hand()) if (c.data.isMonster() && c != ctx.source()) pool.add(c);
        for (CardInstance c : me(ctx).monsters()) if (c.data.isMonster()) pool.add(c);
        for (CardInstance c : op(ctx).monsters()) if (c.data.isMonster() && c.position().isFaceUp()) pool.add(c);
        return pool;
    }

    /** Ensembles de Matériels valables (les Fusions « Buster Blader » en demandent 2 ou 3). */
    private static List<List<CardInstance>> materialSets(EffectContext ctx, CardInstance fusion, List<CardInstance> pool) {
        List<List<CardInstance>> out = new ArrayList<>();
        combine(ctx, fusion, pool, MaterialRules.fusionCount(fusion.data), 0, new ArrayList<>(), out);
        return out;
    }

    private static void combine(EffectContext ctx, CardInstance fusion, List<CardInstance> pool, int n, int from,
            List<CardInstance> picked, List<List<CardInstance>> out) {
        if (picked.size() == n) {
            boolean room = me(ctx).freeMonsterZone() >= 0
                    || picked.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller());
            if (room && MaterialRules.fusion(fusion.data, picked.stream().map(ctx::materialData).toList())) out.add(List.copyOf(picked));
            return;
        }
        for (int i = from; i < pool.size(); i++) {
            picked.add(pool.get(i));
            combine(ctx, fusion, pool, n, i + 1, picked, out);
            picked.removeLast();
        }
    }

    private static List<CardInstance> fusable(EffectContext ctx) {
        List<CardInstance> pool = materialPool(ctx);
        return me(ctx).extraDeck().stream().filter(f -> listsBuster(f) && ctx.canBeFusionSummoned(f)
                && !materialSets(ctx, f, pool).isEmpty()).toList();
    }

    // ------------------------------------------------------------------ Buster Blader

    private static void busterBlader(CardScriptRegistry r) {
        // Buster Blader, the Destruction Swordmaster
        card(r, 3428069L,
                on("take", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && monsterUp(ctx)
                                && justDestroyedOpponentMonster(ctx, ctx.state().card(d.uid())))
                        .condition(ctx -> monsterUp(ctx) && me(ctx).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD
                                && justDestroyedOpponentMonster(ctx, c)
                                && ctx.triggerEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.uid() == c.uid)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (monsterUp(ctx) && ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD
                                    && me(ctx).freeSpellTrapZone() >= 0) ctx.equipMonster(t, ctx.source());
                        }).build(),
                on("purge", IGNITION).oncePerTurn().threatensMonsters()
                        .condition(ctx -> monsterUp(ctx) && !purgeCards(ctx).isEmpty())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost", BoshScriptsG::purgeCards, 1, (ctx, chosen) -> {
                            CardInstance c = chosen.getFirst();
                            ctx.setCardCounter(ctx.source(), "purge_race", c.data.monster().race().ordinal() + 1);
                            ctx.sendToGraveyard(c);
                        })))
                        .resolve(ctx -> {
                            int race = ctx.cardCounter(ctx.source(), "purge_race") - 1;
                            if (race < 0) return;
                            ctx.destroyAll(op(ctx).monsters().stream()
                                    .filter(c -> c.isFaceUp() && ctx.race(c).ordinal() == race).toList());
                        }).build());

        // Buster Blader, the Dragon Destroyer Swordsman
        CardFilter itself = Filters.self();
        CardFilter opposingDragons = (ctx, c) -> monsterUp(ctx) && c.controller() != ctx.controller() && dragon(ctx, c);
        card(r, 86240887L,
                rule("fusion_only", RestrictionKind.FUSION_OR_PROCEDURE_ONLY, (ctx, c) -> false),
                rule("no_direct", RestrictionKind.CANNOT_ATTACK_DIRECTLY, itself),
                rule("pierce", RestrictionKind.PIERCING, itself),
                rule("defense", RestrictionKind.FORCED_DEFENSE, (ctx, c) -> opposingDragons.test(ctx, c) && c.zone() == ZoneType.MONSTER_ZONE),
                rule("mute", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, opposingDragons),
                on("dragon_power", CONTINUOUS)
                        .scalingAura(itself, ctx -> 1000 * opponentDragons(ctx), ctx -> 1000 * opponentDragons(ctx)).build());

        // Buster Dragon
        card(r, 11790356L,
                rule("dragons", RestrictionKind.TREATED_AS_DRAGON,
                        (ctx, c) -> monsterUp(ctx) && up(c) && c.controller() != ctx.controller()),
                on("revive", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx) && me(ctx).freeMonsterZone() >= 0
                                && me(ctx).monsters().stream().noneMatch(c -> c.isFaceUp() && Filters.isArchetype(c, BUSTER)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && Filters.hasName(c, BUSTER) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build(),
                on("arm", QUICK).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx) && ctx.state().turnPlayer() == ctx.opponent()
                                && me(ctx).freeSpellTrapZone() >= 0 && !graveSwords(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                                && Filters.isArchetype(c, BUSTER)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            List<CardInstance> swords = graveSwords(ctx);
                            if (!ctx.isStillValidTarget(t) || !up(t) || me(ctx).freeSpellTrapZone() < 0 || swords.isEmpty()) return;
                            ctx.equipMonster(ctx.select("ygocraft.select.equip_from_graveyard", swords, 1, 1).getFirst(), t);
                        }).build());

        // Toon Buster Blader
        card(r, 61190918L,
                rule("sick", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source()
                        && (ctx.summonedThisTurn(c) || ctx.normalOrFlipSummonedThisTurn(c))),
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source()
                        && Filters.controlsToonWorld(ctx, c.controller()) && ctx.state().player(1 - c.controller()).monsters().stream()
                                .noneMatch(m -> m.isFaceUp() && ctx.isToon(m))),
                on("dragons", CONTINUOUS).scalingAura(Filters.self(), ctx -> 500 * opponentDragons(ctx), ctx -> 0).build());
    }

    private static boolean justDestroyedOpponentMonster(EffectContext ctx, CardInstance c) {
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()
                && ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE && ctx.controllerWhenItLeftTheField(c) == ctx.opponent();
    }

    private static List<CardInstance> graveSwords(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(BoshScriptsG::swordMonster).toList();
    }

    /** « 1 Monster Card you control that is equipped to this card », avec un monstre adverse du même Type à détruire. */
    private static List<CardInstance> purgeCards(EffectContext ctx) {
        return me(ctx).spellTraps().stream().filter(c -> c.data.isMonster() && Integer.valueOf(ctx.source().uid).equals(c.equippedToUid())
                && op(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && ctx.race(m) == c.data.monster().race())).toList();
    }

    // ------------------------------------------------------------------ Goyo

    private static boolean earthWarriorSynchro(EffectContext ctx, CardInstance c) {
        return up(c) && c.data.monster().frame() == MonsterFrame.SYNCHRO && ctx.race(c) == MonsterRace.WARRIOR
                && ctx.hasAttribute(c, Attribute.EARTH);
    }

    private static int otherGoyos(EffectContext ctx, boolean countSelf) {
        return (int) me(ctx).monsters().stream().filter(c -> (countSelf || c != ctx.source()) && earthWarriorSynchro(ctx, c)).count();
    }

    /** Monstre adverse détruit au combat (et envoyé au Cimetière) par {@code killer}. */
    private static CardInstance victimOf(EffectContext ctx, CardInstance killer) {
        List<CardInstance> all = ctx.destroyedByBattleThisTurn(killer);
        CardInstance v = all.isEmpty() ? null : all.getLast();
        return v != null && v.zone() == ZoneType.GRAVEYARD && v.data.isMonster()
                && ctx.controllerWhenItLeftTheField(v) == ctx.opponent() ? v : null;
    }

    /** Victimes de Goyo Emperor : de lui, ou d'un de vos monstres qui appartient à l'adversaire. */
    private static CardInstance emperorVictim(EffectContext ctx, int uid) {
        CardInstance v = ctx.state().card(uid);
        if (v == null) return null;
        if (victimOf(ctx, ctx.source()) == v) return v;
        return ctx.state().allCards().stream().anyMatch(k -> k.owner == ctx.opponent() && k != v
                && (k.zone() == ZoneType.MONSTER_ZONE ? k.controller() == ctx.controller()
                        : ctx.controllerWhenItLeftTheField(k) == ctx.controller())
                && victimOf(ctx, k) == v) ? v : null;
    }

    private static List<CardInstance> opponentSpecials(EffectContext ctx) {
        return ctx.triggerEvents().stream()
                .filter(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type().isSpecial())
                .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                .filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()).distinct().toList();
    }

    private static List<CardInstance> emperorTributes(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> earthWarriorSynchro(ctx, c) && ctx.canBeTributed(c)).toList();
    }

    private static void goyo(CardScriptRegistry r) {
        // Goyo Emperor
        card(r, 59255742L,
                on("arrest", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && monsterUp(ctx)
                                && emperorVictim(ctx, d.uid()) != null)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(c)
                                && emperorVictim(ctx, c.uid) == c
                                && ctx.triggerEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.uid() == c.uid)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build(),
                on("seize", TRIGGER).optional()
                        .when((ctx, e) -> monsterUp(ctx) && e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                                && s.type().isSpecial())
                        .condition(ctx -> monsterUp(ctx) && !emperorTributes(ctx).isEmpty() && !opponentSpecials(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.tribute", BoshScriptsG::emperorTributes, 1, (ctx, chosen) -> {
                            for (CardInstance c : opponentSpecials(ctx)) ctx.setCardCounter(c, "emperor_seize", 1);
                            chosen.forEach(ctx::tribute);
                        }))
                        .resolve(ctx -> {
                            List<CardInstance> marked = op(ctx).monsters().stream()
                                    .filter(c -> ctx.cardCounter(c, "emperor_seize") == 1).toList();
                            marked.forEach(c -> ctx.setCardCounter(c, "emperor_seize", 0));
                            long room = me(ctx).monsters().size();
                            if (marked.isEmpty() || room + marked.size() > 5) return;
                            for (CardInstance c : marked) ctx.takeControl(c, null);
                        }).build(),
                on("release", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField() && m.to() != ZoneType.DECK && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.owner != ctx.controller()))
                        .resolve(ctx -> {
                            for (CardInstance c : me(ctx).monsters()) if (c.owner != ctx.controller()) ctx.giveControl(c, c.owner);
                        }).build());

        // Goyo Defender
        card(r, 58901502L,
                on("call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx) && !me(ctx).monsters().isEmpty()
                                && me(ctx).monsters().stream().allMatch(c -> earthWarriorSynchro(ctx, c))
                                && !defenders(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = defenders(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummonFromExtra(c, ctx.choosePosition(c));
                        }).build(),
                on("brace", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid)
                        .condition(ctx -> monsterUp(ctx) && otherGoyos(ctx, false) > 0)
                        .resolve(ctx -> {
                            if (monsterUp(ctx)) ctx.markUntilDamageStepEnds(ctx.source(), "brace");
                        }).build(),
                on("brace_aura", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> ctx.cardCounter(ctx.source(), "brace") == 1 ? 1000 * otherGoyos(ctx, false) : 0, ctx -> 0).build());

        // Goyo King
        card(r, 84305651L,
                on("charge", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid
                                && a.targetUid() != com.ygocraft.engine.action.Action.DeclareAttack.DIRECT)
                        .resolve(ctx -> {
                            if (monsterUp(ctx)) ctx.modifyStatsUntil(ctx.source(), 400 * otherGoyos(ctx, true), 0,
                                    EffectContext.Until.END_OF_DAMAGE_STEP);
                        }).build(),
                on("claim", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && victimOf(ctx, ctx.source()) != null && victimOf(ctx, ctx.source()).uid == d.uid())
                        .condition(ctx -> !claimOptions(ctx).isEmpty())
                        .cost(Cost.declaringEncoded("ygocraft.select.chain_effect", BoshScriptsG::claimOptions,
                                (ctx, i) -> claimOptions(ctx).get(i).endsWith("revive") ? 1 : 2))
                        .resolve(ctx -> {
                            if (ctx.costValue() == 1) {
                                CardInstance v = victimOf(ctx, ctx.source());
                                if (v != null && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(v)) {
                                    ctx.specialSummon(v, ctx.controller(), ctx.choosePosition(v));
                                }
                                return;
                            }
                            List<CardInstance> foes = op(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList();
                            if (foes.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            ctx.takeControl(ctx.select("ygocraft.select.take_control", foes, 1, 1).getFirst(), null);
                        }).build());
    }

    private static List<CardInstance> defenders(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> Filters.hasName(c, "Goyo Defender") && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static List<String> claimOptions(EffectContext ctx) {
        List<String> out = new ArrayList<>();
        CardInstance v = victimOf(ctx, ctx.source());
        if (me(ctx).freeMonsterZone() < 0) return out;
        if (v != null && ctx.canBeSpecialSummoned(v)) out.add("ygocraft.option.goyo_revive");
        if (op(ctx).monsters().stream().anyMatch(CardInstance::isFaceUp)) out.add("ygocraft.option.goyo_control");
        return out;
    }

    // ------------------------------------------------------------------ Divers

    private static boolean deskbot(CardInstance c) { return Filters.isArchetype(c, "Deskbot"); }

    private static boolean pendulumZone(CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.sequence() >= PlayerState.PENDULUM_LEFT;
    }

    private static boolean lightOrDark(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && (ctx.hasAttribute(c, Attribute.LIGHT) || ctx.hasAttribute(c, Attribute.DARK));
    }

    private static List<CardInstance> gaiaCalls(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(me(ctx).hand());
        out.addAll(me(ctx).graveyard());
        out.removeIf(c -> !c.data.isMonster() || !Filters.isArchetype(c, BLS) || !ctx.canBeSpecialSummoned(c));
        return out;
    }

    private static List<CardInstance> rebornTuners(EffectContext ctx) {
        List<CardInstance> all = me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c)).toList();
        return all.stream().filter(t -> t.data.monster().isTuner()
                && all.stream().anyMatch(s -> s != t && s.data.monster().frame() == MonsterFrame.SYNCHRO)).toList();
    }

    private static int twoZones(EffectContext ctx) { return 5 - me(ctx).monsters().size(); }

    private static void others(CardScriptRegistry r) {
        // Black Luster Soldier - Sacred Soldier
        card(r, 92510265L,
                on("purify", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.SET
                                && s.type() != SummonType.FLIP)
                        .target(Targeting.oneEach(
                                (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp() && lightOrDark(ctx, c),
                                (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent() && ctx.canBanish()))
                        .resolve(ctx -> {
                            CardInstance back = null, foe = null;
                            for (CardInstance t : ctx.targets()) {
                                if (!ctx.isStillValidTarget(t)) continue;
                                if (t.zone() == ZoneType.BANISHED) back = t;
                                else if (t.controller() == ctx.opponent()) foe = t;
                            }
                            if (back == null) return;
                            ctx.sendToGraveyard(back);
                            if (back.zone() == ZoneType.GRAVEYARD && foe != null && foe.zone().isOnField()) ctx.banish(foe);
                        }).build(),
                on("salvage", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                                        && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR && ctx.levelAtMost(c, 7) && ctx.addable(c)))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
                        }).build());

        // Arisen Gaia the Fierce Knight
        card(r, 29904964L,
                rule("free", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                        (ctx, c) -> ctx.state().player(1 - c.controller()).monsters().size() > ctx.state().player(c.controller()).monsters().size()),
                on("call", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Tributed t && t.uid() == ctx.source().uid)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !gaiaCalls(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = gaiaCalls(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build(),
                rule("ritual_rule", RestrictionKind.RITUAL_FROM_GRAVEYARD, Filters.self()),
                rule("ritual_for", RestrictionKind.RITUAL_FROM_GRAVEYARD, (ctx, c) -> Filters.isArchetype(c, BLS)),
                on("ritual_used", CONTINUOUS).resolve(ctx -> { }).build());

        // Deskbot 008
        card(r, 24573625L,
                rule("pend_lock_unnegatable", RestrictionKind.CONTROLLER_CANNOT_PENDULUM_SUMMON_MATCHING,
                        (ctx, c) -> pendulumZone(ctx.source()) && !deskbot(c)),
                on("deskbot_boost", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 500 * (int) me(ctx).graveyard().stream().filter(BoshScriptsG::deskbot).count(), ctx -> 0).build(),
                rule("guard", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT,
                        (ctx, c) -> monsterUp(ctx) && c != ctx.source() && c.zone().isOnField() && c.isFaceUp() && deskbot(c)),
                rule("twice", RestrictionKind.TWO_ATTACKS_ON_MONSTERS, (ctx, c) -> monsterUp(ctx) && c == ctx.source()));

        // Quaking Mirror Force
        card(r, 40838625L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                        && ctx.state().turnPlayer() == ctx.opponent() && !turnable(ctx).isEmpty())
                .resolve(ctx -> {
                    for (CardInstance c : turnable(ctx)) {
                        ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE);
                        if (c.zone() != ZoneType.MONSTER_ZONE || c.isFaceUp()) continue;
                        int uid = c.uid, life = c.incarnation();
                        ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_CHANGE_POSITION,
                                (x, m) -> m.uid == uid && m.incarnation() == life, Integer.MAX_VALUE);
                    }
                }).build());

        // Reject Reborn
        card(r, 78161960L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                        && ctx.attackTarget() == null && ctx.state().turnPlayer() == ctx.opponent())
                .resolve(ctx -> {
                    ctx.endBattlePhase();
                    if (twoZones(ctx) < 2 || rebornTuners(ctx).isEmpty()) return;
                    if (ctx.chooseOption(ctx.controller(), "ygocraft.select.question",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) return;
                    CardInstance tuner = ctx.select("ygocraft.select.special_summon", rebornTuners(ctx), 1, 1).getFirst();
                    List<CardInstance> synchros = me(ctx).graveyard().stream().filter(c -> c != tuner && c.data.isMonster()
                            && c.data.monster().frame() == MonsterFrame.SYNCHRO && ctx.canBeSpecialSummoned(c)).toList();
                    CardInstance synchro = ctx.select("ygocraft.select.special_summon", synchros, 1, 1).getFirst();
                    List<CardInstance> both = List.of(tuner, synchro);
                    List<BattlePosition> positions = both.stream().map(ctx::choosePosition).toList();
                    if (ctx.specialSummonTogether(both, ctx.controller(), positions)) both.forEach(ctx::negateEffects);
                }).build());
    }

    private static List<CardInstance> turnable(EffectContext ctx) {
        return op(ctx).monsters().stream().filter(c -> c.isFaceUp() && c.position().isAttack() && !c.isToken() && !c.isTrapMonster()
                && !c.data.monster().isLink()).toList();
    }
}
