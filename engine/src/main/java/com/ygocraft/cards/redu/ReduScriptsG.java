package com.ygocraft.cards.redu;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectContext.Until;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Return of the Duelist, lot G (et cartes BP01/SDRE/SDWA/DT du même lot). */
final class ReduScriptsG {
    private ReduScriptsG() {}

    static void register(CardScriptRegistry r) {
        xyz(r);
        atlanteans(r);
        others(r);
    }

    private static void xyz(CardScriptRegistry r) {
        // Shadow of the Six Samurai - Shien
        add(r, 1828513L, on("banner", QUICK).oncePerTurn().allowedInDamageStep()
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && c.isFaceUp() && Filters.isArchetype(c, "Six Samurai")
                        && ctx.effectiveAtk(c) < 2000))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.setOriginalAtk(t, 2000, Until.END_OF_TURN);
                }));

        // Number 91: Thunder Spark Dragon — 1 des 2 effets, une fois par tour.
        add(r, 84417082L,
                on("nova#monsters", IGNITION).threatensMonsters()
                        .condition(ctx -> !ctx.usedThisTurn("nova") && !others(ctx).isEmpty())
                        .cost(used(3, "nova"))
                        .resolve(ctx -> ctx.destroyAll(others(ctx))),
                on("nova#cards", IGNITION).threatensMonsters().destroysSpellTraps(ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty())
                        .condition(ctx -> !ctx.usedThisTurn("nova") && !theirs(ctx).isEmpty())
                        .cost(used(5, "nova"))
                        .resolve(ctx -> ctx.destroyAll(theirs(ctx))));

        // Digvorzhak, King of Heavy Industry
        add(r, 29515122L, on("drill", IGNITION).oncePerTurn().threatensMonsters()
                .destroysSpellTraps(ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty())
                .condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    List<CardInstance> deck = ctx.state().player(ctx.opponent()).deck();
                    List<Integer> top = deck.stream().limit(3).map(c -> c.uid).toList();
                    ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 3);
                    int monsters = (int) top.stream().map(u -> ctx.state().card(u))
                            .filter(c -> c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()).count();
                    List<CardInstance> targets = theirs(ctx);
                    if (monsters == 0 || targets.isEmpty()) return;
                    ctx.then();
                    ctx.andThen(next -> next.destroyAll(next.select("ygocraft.select.destroy", targets, 1, Math.min(monsters, targets.size()))));
                }));

        // Daigusto Emeral
        add(r, 581014L,
                on("gust#draw", IGNITION).drawsCards()
                        // un seul Matériel peut être détaché, donc un seul peut compter parmi les 3
                        .condition(ctx -> !ctx.usedThisTurn("gust")
                                && ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster()).count()
                                + (ctx.source().overlayUnits().stream().anyMatch(c -> c.data.isMonster() && c.owner == ctx.controller()) ? 1 : 0) >= 3)
                        .cost(used(1, "gust"))
                        .target(Targeting.exactly(3, (ctx, c) -> graveOrDetachable(ctx, c) && c.data.isMonster()).chosenAfterCost())
                        .resolve(ctx -> {
                            if (ctx.targets().size() < 3 || !ctx.targets().stream().allMatch(ctx::isStillValidTarget)) return;
                            for (CardInstance c : List.copyOf(ctx.targets())) ctx.shuffleIntoDeckOf(c, c.owner);
                            ctx.shuffleDeck(ctx.controller());
                            ctx.then();
                            ctx.draw(ctx.controller(), 1);
                        }),
                on("gust#revive", IGNITION).specialSummons()
                        .condition(ctx -> !ctx.usedThisTurn("gust"))
                        .cost(used(1, "gust"))
                        .target(Targeting.exactly(1, (ctx, c) -> graveOrDetachable(ctx, c) && c.data.isMonster()
                                && (c.isNormalMonster() || !c.data.needsScript()) && ctx.canBeSpecialSummoned(c)).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && free(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Daigusto Phoenix
        add(r, 2766877L, on("wings", IGNITION).oncePerTurn()
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && c.isFaceUp() && ctx.hasAttribute(c, Attribute.WIND)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, (c2, c) -> c == t && c.incarnation() == life);
                }));
    }

    private static void atlanteans(CardScriptRegistry r) {
        // Poseidra, the Atlantean Dragon
        add(r, 47826112L,
                on("hand_rise", IGNITION).fromHand().specialSummons().condition(ctx -> free(ctx) && ctx.canBeSpecialSummoned(ctx.source())).cost(tributeThreeWater())
                        .resolve(ReduScriptsG::rise),
                on("grave_rise", IGNITION).specialSummons().condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && free(ctx)
                        && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(tributeThreeWater()).resolve(ReduScriptsG::rise),
                on("tide", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SPECIAL
                                && ctx.cardCounter(ctx.source(), "tide") == 1)
                        .resolve(ctx -> {
                            List<CardInstance> cards = new ArrayList<>();
                            for (int p = 0; p < 2; p++) cards.addAll(ctx.state().player(p).spellTraps());
                            int back = 0;
                            for (CardInstance c : cards) {
                                ctx.returnToHand(c);
                                CardInstance now = ctx.state().card(c.uid);
                                if (now != null && now.zone() == ZoneType.HAND) back++;
                            }
                            if (back < 3) return;
                            ctx.then();
                            for (CardInstance m : List.copyOf(ctx.state().player(ctx.opponent()).monsters()))
                                if (m.isFaceUp()) ctx.modifyStats(m, -300 * back, 0);
                        }));

        // Atlantean Dragoons
        add(r, 74311226L,
                on("lance", CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> mine(ctx, c) && c.isFaceUp()
                        && ctx.levelAtMost(c, 3) && ctx.race(c) == MonsterRace.SEA_SERPENT),
                on("call", TRIGGER)
                        .when(ReduScriptsG::paidForWater)
                        .condition(ctx -> !inDeck(ctx, ReduScriptsG::serpentButDragoons).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = inDeck(ctx, ReduScriptsG::serpentButDragoons);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Atlantean Marksman
        add(r, 706925L,
                on("scout", TRIGGER).specialSummons().optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.sourceUid() == ctx.source().uid && d.player() == ctx.opponent())
                        .condition(ctx -> free(ctx) && !inDeck(ctx, ReduScriptsG::scoutable).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = inDeck(ctx, ReduScriptsG::scoutable);
                            if (found.isEmpty() || !free(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }),
                snipe((ctx, c) -> c.controller() == ctx.opponent() && c.zone().isOnField() && !c.isFaceUp()));

        // Atlantean Heavy Infantry
        add(r, 37104630L,
                on("march", CONTINUOUS).restriction(RestrictionKind.EXTRA_NORMAL_SUMMON,
                        (ctx, c) -> ctx.levelAtMost(c, 4) && ctx.race(c) == MonsterRace.SEA_SERPENT),
                snipe((ctx, c) -> c.controller() == ctx.opponent() && c.zone().isOnField() && c.isFaceUp()));

        // Call of the Atlanteans
        add(r, 73199638L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !ctx.specialSummonedThisTurn(ctx.controller()) && freeZones(ctx) >= 3)
                .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (c2, c) -> false)))
                .target(Targeting.exactly(3, (ctx, c) -> inMyGrave(ctx, c) && c.data.isMonster() && ctx.levelAtMost(c, 3)
                        && ctx.race(c) == MonsterRace.SEA_SERPENT && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    for (CardInstance c : List.copyOf(ctx.targets()))
                        if (ctx.isStillValidTarget(c) && free(ctx)) ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }));

        // Atlantean Attack Squad
        add(r, 8078366L, on("pack", CONTINUOUS).scalingAura(Filters.self(), ctx -> packed(ctx) ? 800 : 0, ctx -> 0));
    }

    private static void others(CardScriptRegistry r) {
        // Blue Dragon Ninja
        add(r, 14568951L, on("bind", QUICK).oncePerTurn()
                .cost(Cost.chooseSet("ygocraft.select.discard_cost",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> ninja(c) || art(c)).toList(), 2,
                        ctx -> ctx.state().player(ctx.controller()).hand().stream().anyMatch(ReduScriptsG::ninja)
                                && ctx.state().player(ctx.controller()).hand().stream().anyMatch(ReduScriptsG::art),
                        (ctx, s) -> s.size() == 2 && s.stream().anyMatch(ReduScriptsG::ninja) && s.stream().anyMatch(ReduScriptsG::art),
                        (ctx, s) -> s.forEach(ctx::discard)))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c == t && c.incarnation() == life);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c == t && c.incarnation() == life);
                }));

        // Ninjitsu Art of Shadow Sealing
        add(r, 13629812L,
                on("activate", CARD_ACTIVATION).threatensMonsters()
                        .cost(Cost.choose("ygocraft.select.tribute",
                                ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(ReduScriptsG::ninja).toList(), 1,
                                (ctx, s) -> s.forEach(ctx::tribute)))
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), t = ctx.target(0);
                            if (!me.zone().isOnField() || !ctx.isStillValidTarget(t)) return;
                            int zone = t.sequence(), side = t.controller(), position = t.position().ordinal();
                            ctx.banish(t);
                            if (t.zone() != ZoneType.BANISHED) return;
                            ctx.setCardCounter(me, "sealed", t.uid + 1);
                            ctx.setCardCounter(me, "sealed_life", t.incarnation());
                            ctx.setCardCounter(me, "sealed_zone", zone);
                            ctx.setCardCounter(me, "sealed_side", side);
                            ctx.setCardCounter(me, "sealed_position", position);
                            ctx.blockMonsterZones(t, List.of(5 * side + zone));      // libérée dès que la carte quitte le bannissement
                        }),
                on("release", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField() && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            int uid = ctx.previousCardCounter(me, "sealed") - 1;
                            CardInstance t = uid < 0 ? null : ctx.state().card(uid);
                            if (t == null || t.zone() != ZoneType.BANISHED || t.incarnation() != ctx.previousCardCounter(me, "sealed_life")) return;
                            ctx.returnToZone(t, ctx.previousCardCounter(me, "sealed_side"), ctx.previousCardCounter(me, "sealed_zone"),
                                    BattlePosition.values()[ctx.previousCardCounter(me, "sealed_position")]);
                        }));

        // Pahunder, Mahunder
        add(r, 84530620L, hunder("Pahunder"));
        add(r, 21524779L, hunder("Mahunder"));

        // Sishunder
        add(r, 57019473L, on("charge", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL)
                .target(Targeting.exactly(1, (ctx, c) -> inMyGrave(ctx, c) && thunder(ctx, c) && ctx.effectiveAtk(c) <= 1600
                        && !Filters.hasName(c, "Sishunder")))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.banish(t);
                    if (t.zone() != ZoneType.BANISHED) return;
                    int life = t.incarnation();
                    ctx.atEndPhase(end -> { if (t.zone() == ZoneType.BANISHED && t.incarnation() == life) end.returnToHand(t); });
                }));

        // Goblin Marauding Squad
        add(r, 34251483L,
                on("raid_cards", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ACTIVATED,
                        (ctx, c) -> c.controller() == ctx.opponent() && raiding(ctx)),
                on("raid_effects", CONTINUOUS).restriction(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                        (ctx, c) -> c.controller() == ctx.opponent() && raiding(ctx)),
                com.ygocraft.cards.psv.PsvScripts.restAfterAttacking());

        // Where Arf Thou?
        r.register(SimpleScript.of(51405049L, on("activate", CARD_ACTIVATION)
                .inflictsDamage(DamageThreat.CONTROLLER)
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && level1(ctx, c))
                        && !inDeck(ctx, ReduScriptsG::level1).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = inDeck(ctx, ReduScriptsG::level1);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    String name = c.data.name();
                    int you = ctx.controller(), before = ctx.normalSummonsNamed(you, name);
                    ctx.returnToHand(c);
                    ctx.shuffleDeck(you);
                    ctx.atEndPhase(end -> { if (end.normalSummonsNamed(you, name) == before) end.inflictDamage(you, 2000); });
                }).build()));

        // Little Trooper
        add(r, 73702909L, on("reinforce", TRIGGER).specialSummons().optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() != ZoneType.MONSTER_ZONE && free(ctx) && !inDeck(ctx, ReduScriptsG::recruit).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = inDeck(ctx, ReduScriptsG::recruit);
                    if (found.isEmpty() || !free(ctx)) return;
                    ctx.specialSummon(ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst(), ctx.controller(),
                            BattlePosition.FACE_DOWN_DEFENSE);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Soul Drain
        add(r, 73599290L,
                on("activate", CARD_ACTIVATION).cost(Cost.payLp(1000)),
                on("drain", CONTINUOUS).restriction(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                        (ctx, c) -> c.zone() == ZoneType.GRAVEYARD || c.zone() == ZoneType.BANISHED));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, Object... effects) {
        r.register(SimpleScript.of(id, java.util.Arrays.stream(effects)
                .map(e -> e instanceof EffectDefinition.Builder b ? b.build() : (EffectDefinition) e).toArray(EffectDefinition[]::new)));
    }

    /** « Detach N » qui consomme aussi la « une fois par tour » partagée entre les deux effets. */
    private static Cost used(int n, String key) {
        return Cost.choose("ygocraft.select.detach", ctx -> ctx.source().overlayUnits(), n,
                (ctx, s) -> { ctx.markUsedThisTurn(key); s.forEach(ctx::detachMaterial); });
    }

    private static boolean mine(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller();
    }

    private static boolean inMyGrave(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller();
    }

    /** « Detach, then target » : le Matériel détaché par le coût est ciblable (le moteur écarte ceux restés dessous). */
    private static boolean graveOrDetachable(EffectContext ctx, CardInstance c) {
        return inMyGrave(ctx, c) || c.zone() == ZoneType.OVERLAY && c.owner == ctx.controller() && ctx.source().overlayUnits().contains(c);
    }

    private static int freeZones(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        int n = 0;
        for (int i = 0; i < com.ygocraft.engine.state.PlayerState.MONSTER_ZONES; i++) if (p.monsterZoneUsable(i)) n++;
        return n;
    }

    private static boolean free(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static List<CardInstance> inDeck(EffectContext ctx, com.ygocraft.engine.effect.EffectParts.CardFilter f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> f.test(ctx, c)).toList();
    }

    private static List<CardInstance> others(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (int p = 0; p < 2; p++)
            ctx.state().player(p).monsters().stream().filter(c -> c.isFaceUp() && c != ctx.source()).forEach(out::add);
        return out;
    }

    private static List<CardInstance> theirs(EffectContext ctx) {
        var p = ctx.state().player(ctx.opponent());
        return java.util.stream.Stream.concat(p.monsters().stream(), p.spellTraps().stream()).distinct().toList();
    }

    private static Cost tributeThreeWater() {
        return Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.WATER) && ctx.levelAtMost(c, 3)).toList(), 3,
                (ctx, s) -> s.forEach(ctx::tribute));
    }

    private static void rise(EffectContext ctx) {
        CardInstance me = ctx.source();
        if ((me.zone() == ZoneType.HAND || me.zone() == ZoneType.GRAVEYARD) && free(ctx)
                && ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me))) ctx.setCardCounter(me, "tide", 1);
    }

    private static boolean paidForWater(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardMoved m) || m.uid() != ctx.source().uid || m.to() != ZoneType.GRAVEYARD) return false;
        var by = ctx.sentAsCostBy(ctx.source());
        return by != null && by.isMonster() && by.monster().attribute() == Attribute.WATER;
    }

    /** « sent to the GY to activate a WATER monster's effect: Target 1 … ; destroy that target ». */
    private static EffectDefinition.Builder snipe(com.ygocraft.engine.effect.EffectParts.CardFilter f) {
        return on("snipe", TRIGGER).threatensMonsters().destroysSpellTraps(ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty())
                .when(ReduScriptsG::paidForWater)
                .target(Targeting.exactly(1, f))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); });
    }

    private static boolean serpentButDragoons(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.monster().race() == MonsterRace.SEA_SERPENT && !Filters.hasName(c, "Atlantean Dragoons");
    }

    private static boolean scoutable(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.monster().race() == MonsterRace.SEA_SERPENT && ctx.levelAtMost(c, 4)
                && Filters.isArchetype(c, "Atlantean") && !Filters.hasName(c, "Atlantean Marksman") && ctx.canBeSpecialSummoned(c);
    }

    private static boolean packed(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c != ctx.source() && c.isFaceUp()
                && (ctx.race(c) == MonsterRace.FISH || ctx.race(c) == MonsterRace.SEA_SERPENT || ctx.race(c) == MonsterRace.AQUA));
    }

    private static boolean ninja(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Ninja"); }

    private static boolean art(CardInstance c) { return Filters.isArchetype(c, "Ninjitsu Art"); }

    private static boolean thunder(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.levelAtMost(c, 4) && !ctx.levelAtMost(c, 3) && ctx.hasAttribute(c, Attribute.LIGHT)
                && ctx.race(c) == MonsterRace.THUNDER;
    }

    private static EffectDefinition.Builder hunder(String own) {
        com.ygocraft.engine.effect.EffectParts.CardFilter f = (ctx, c) -> thunder(ctx, c) && !Filters.hasName(c, own);
        return on("chain", IGNITION).oncePerTurn()
                .condition(ctx -> ctx.normalSummonableNow().stream().anyMatch(c -> f.test(ctx, c)))
                .resolve(ctx -> { if (ctx.source().isFaceUp()) ctx.normalSummonNow(c -> f.test(ctx, c), false); });
    }

    private static boolean raiding(EffectContext ctx) {
        return ctx.attacker() != null && ctx.attacker().uid == ctx.source().uid;
    }

    private static boolean level1(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.levelAtMost(c, 1); }

    private static boolean recruit(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.monster().race() == MonsterRace.WARRIOR && ctx.levelAtMost(c, 2) && ctx.canBeSpecialSummoned(c);
    }
}
