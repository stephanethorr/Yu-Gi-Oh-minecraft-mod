package com.ygocraft.cards.ltgy;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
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
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.*;

/** Lord of the Tachyon Galaxy, lot A (+ cartes LTGY Special, NUMH, YS13). */
final class LtgyScriptsA {
    private LtgyScriptsA() {}

    static final CardData PHANTOM_TOKEN = CardData.monster(31533705L, "Mecha Phantom Beast Token", new MonsterData(
            MonsterFrame.NORMAL, Set.of(), Attribute.WIND, MonsterRace.MACHINE, 3, 0, 0), "");

    private static final String BEAST = "Mecha Phantom Beast";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    static void register(CardScriptRegistry r) {
        phantomBeasts(r);
        others(r);
        chef(r);
    }

    // ---- aides ----

    private static List<CardInstance> mine(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static int freeZones(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return p.roomForMonster(0) ? (int) java.util.stream.IntStream.range(0, 5).filter(p::monsterZoneUsable).count() : 0;
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean beast(CardInstance c) { return Filters.isArchetype(c, BEAST); }

    private static boolean controlsToken(EffectContext ctx) { return mine(ctx).stream().anyMatch(CardInstance::isToken); }

    private static List<CardInstance> tokens(EffectContext ctx) {
        return mine(ctx).stream().filter(c -> c.isToken() && ctx.canBeTributed(c)).toList();
    }

    private static List<CardInstance> beastTokens(EffectContext ctx) {
        return tokens(ctx).stream().filter(c -> Filters.hasName(c, PHANTOM_TOKEN.name())).toList();
    }

    private static List<CardInstance> deckBeasts(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && beast(c)).toList();
    }

    private static void token(EffectContext ctx) { ctx.specialSummonToken(PHANTOM_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE); }

    /** « Special Summon 2 » : rien si les deux ne peuvent pas venir. */
    private static void twoTokens(EffectContext ctx) {
        if (freeZones(ctx) < 2) return;
        token(ctx);
        token(ctx);
    }

    /** « You can Tribute 1 Token ». */
    private static Cost tributeToken() {
        return Cost.choose("ygocraft.select.tribute_cost", LtgyScriptsA::tokens, 1, (ctx, chosen) -> chosen.forEach(ctx::tribute));
    }

    /** Niveau + jetons (si {@code level}) et protection tant qu'on contrôle un Jeton, communs aux « Mecha Phantom Beast ». */
    private static void addBeast(CardScriptRegistry r, long id, boolean level, EffectDefinition.Builder... effects) {
        var all = new java.util.ArrayList<EffectDefinition.Builder>();
        if (level) all.add(on("level", CONTINUOUS).restriction(RestrictionKind.LEVEL_PLUS_LEVELS_OF,
                (ctx, c) -> c.isToken() && c.controller() == ctx.controller() && Filters.hasName(c, PHANTOM_TOKEN.name())));
        all.add(on("armor_battle", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                (ctx, c) -> c == ctx.source() && controlsToken(ctx)));
        all.add(on("armor_effect", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                (ctx, c) -> c == ctx.source() && controlsToken(ctx)));
        all.addAll(List.of(effects));
        add(r, id, all.toArray(EffectDefinition.Builder[]::new));
    }

    private static int battleKey(EffectContext ctx) { return ctx.state().turnNumber() * 100000 + ctx.attacker().uid; }

    /** L'adversaire de ce monstre dans le combat en cours, sinon null. */
    private static CardInstance battleOpponent(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        CardInstance other = a == ctx.source() ? t : t == ctx.source() ? a : null;
        return other != null && other.controller() == ctx.opponent() ? other : null;
    }

    private static void phantomBeasts(CardScriptRegistry r) {
        // Turtletracer — le premier Jeton « Mecha Phantom Beast » détruit au combat chaque tour survit.
        addBeast(r, 76902476L, true, on("guard", CONTINUOUS).restriction(RestrictionKind.ONE_BATTLE_SHIELD_PER_TURN,
                (ctx, c) -> c.isToken() && c.controller() == ctx.controller() && Filters.hasName(c, PHANTOM_TOKEN.name())));

        // Megaraptor
        addBeast(r, 31533704L, true,
                on("spawn", TRIGGER).hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.controller() && s.type().isSpecial()
                                && up(ctx.source()) && ctx.state().card(s.uid()) != null && ctx.state().card(s.uid()).isToken())
                        .resolve(LtgyScriptsA::token),
                on("recruit", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !deckBeasts(ctx).isEmpty())
                        .cost(tributeToken())
                        .resolve(ctx -> {
                            var found = deckBeasts(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Tetherwolf
        addBeast(r, 67922702L, true,
                on("spawn", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .resolve(LtgyScriptsA::token),
                on("howl", QUICK).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.state().battleStep() == BattleStep.DAMAGE
                                && ctx.damageNotYetCalculated() && battleOpponent(ctx) != null
                                && ctx.cardCounter(ctx.source(), "howl") != battleKey(ctx))
                        .cost(Cost.choose("ygocraft.select.tribute_cost", LtgyScriptsA::tokens, 1, (ctx, chosen) -> {
                            ctx.setCardCounter(ctx.source(), "howl", battleKey(ctx));
                            chosen.forEach(ctx::tribute);
                        }))
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 800, 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Blackfalcon
        addBeast(r, 4417407L, true,
                on("spawn", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        .resolve(LtgyScriptsA::token),
                on("lower", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(tributeToken())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && c.position() != BattlePosition.FACE_UP_DEFENSE && !(c.data.monster() != null && c.data.monster().isLink())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Stealthray
        addBeast(r, 30811116L, true,
                on("spawn", TRIGGER).specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid
                                && b.player() == ctx.opponent() && up(ctx.source()))
                        .resolve(LtgyScriptsA::token),
                on("strike", IGNITION).oncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()))
                        .cost(tributeToken())
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Hamstrat
        addBeast(r, 66200210L, true,
                on("spawn", TRIGGER).specialSummons().allowedInDamageStep()
                        .when(com.ygocraft.cards.rds.RdsScriptsC::flippedFaceUp)
                        .resolve(LtgyScriptsA::twoTokens),
                on("recall", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()))
                        .cost(tributeToken())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && beast(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && freeZones(ctx) > 0) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Dracossack — pas de Niveau (Xyz) ; « cannot attack during the turn you activate this effect ».
        addBeast(r, 22110647L, false,
                on("hatch", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && freeZones(ctx) >= 2)
                        .cost(Cost.detach(1))
                        .resolve(LtgyScriptsA::twoTokens),
                on("bomb", IGNITION).oncePerTurn().destroysTargets().threatensMonsters().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()) && ctx.source().attacksThisTurn() == 0)
                        .cost(Cost.choose("ygocraft.select.tribute_cost",
                                ctx -> mine(ctx).stream().filter(c -> c.isFaceUp() && beast(c) && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, chosen) -> {
                                    chosen.forEach(ctx::tribute);
                                    ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                                }))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()).chosenAfterCost())
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Scramble!! Scramble!!
        add(r, 83054225L, on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.state().player(ctx.opponent()).monsters().size() > mine(ctx).stream().filter(c -> !c.isToken()).count()
                        && !deckBeasts(ctx).isEmpty())
                .cost(Cost.chooseUpTo("ygocraft.select.tribute_cost", LtgyScriptsA::beastTokens,
                        (java.util.function.ToIntFunction<EffectContext>) ctx -> deckBeasts(ctx).size(), (ctx, chosen) -> {
                            chosen.forEach(ctx::tribute);
                            ctx.setCostValue(chosen.size());
                        }))
                .resolve(ctx -> {
                    var found = deckBeasts(ctx).stream().filter(ctx::canBeSpecialSummoned).toList();
                    int n = ctx.costValue();
                    if (found.size() < n || freeZones(ctx) < n) return;
                    var picked = ctx.select("ygocraft.select.special_summon", found, n, n);
                    var positions = picked.stream().map(ctx::choosePosition).toList();       // toutes les questions avant d'Invoquer
                    var summoned = new java.util.ArrayList<int[]>();
                    for (int i = 0; i < picked.size(); i++) {
                        CardInstance c = picked.get(i);
                        if (ctx.specialSummon(c, ctx.controller(), positions.get(i))) summoned.add(new int[]{c.uid, c.incarnation()});
                    }
                    ctx.shuffleDeck(ctx.controller());
                    ctx.atNextEndPhase(end -> summoned.forEach(s -> {
                        CardInstance c = end.state().card(s[0]);
                        if (c != null && c.zone() == ZoneType.MONSTER_ZONE && c.incarnation() == s[1]) end.shuffleIntoDeckOf(c, c.owner);
                    }));
                }));

        // Aerial Recharge
        add(r, 70875955L,
                on("activate", CARD_ACTIVATION),
                on("refuel", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && freeZones(ctx) > 0)
                        .resolve(LtgyScriptsA::token),
                on("upkeep", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp())
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return;
                            var fuel = mine(ctx).stream()
                                    .filter(c -> (c.isToken() || c.isFaceUp() && beast(c)) && ctx.canBeTributed(c)).toList();
                            var picked = fuel.isEmpty() ? List.<CardInstance>of()
                                    : ctx.select("ygocraft.select.aerial_recharge", fuel, 0, 1);
                            if (picked.isEmpty()) ctx.sendToGraveyard(ctx.source());
                            else ctx.tribute(picked.getFirst());
                        }));

        // Do a Barrel Roll
        add(r, 6260554L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .destroysSpellTraps(ctx -> true).allowedInDamageStep()
                .condition(ctx -> ctx.respondingTo() != null)
                .cost(Cost.of(ctx -> !beastTokens(ctx).isEmpty(), ctx -> List.copyOf(beastTokens(ctx)).forEach(ctx::tribute)))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));
    }

    private static void others(CardScriptRegistry r) {
        // Battlecruiser Dianthus
        add(r, 40424929L, on("broadside", IGNITION).hardOncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> up(ctx.source()) && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .cost(Cost.detach(1))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 200 * ctx.state().player(ctx.opponent()).hand().size())));

        // Five Brothers Explosion
        add(r, 70946699L,
                on("activate", CARD_ACTIVATION).recoversLp(DamageThreat.CONTROLLER)
                        .resolve(ctx -> {
                            long n = ctx.state().player(ctx.controller()).spellTraps().stream()
                                    .filter(c -> c.isFaceUp() && continuousCard(c)).count();
                            if (n > 0) ctx.gainLifePoints(ctx.controller(), 500 * (int) n);
                        }),
                on("blast", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid
                                && s.from() == ZoneType.SPELL_TRAP_ZONE && s.byPlayer() == ctx.opponent()
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> {
                            long n = ctx.state().player(ctx.controller()).graveyard().stream().filter(LtgyScriptsA::continuousCard).count();
                            if (n > 0) ctx.inflictDamage(ctx.opponent(), 500 * (int) n);
                        }));

        // Totem Bird
        add(r, 71068247L,
                on("peck", QUICK).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()) && com.ygocraft.cards.mrd.MrdScripts.cardActivationBelow(ctx, true, true))
                        .cost(Cost.detach(2))
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())),
                on("hollow", CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.overlayCount(ctx.source()) == 0 ? -300 : 0, ctx -> 0));

        // Photon Alexandra Queen
        add(r, 75797046L, on("sweep", IGNITION).inflictsDamage(DamageThreat.BOTH).threatensMonsters()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    var all = new java.util.ArrayList<CardInstance>();
                    for (int p = 0; p < 2; p++) all.addAll(ctx.state().player(p).monsters());
                    for (CardInstance c : all) ctx.returnToHand(c);
                    int[] back = new int[2];
                    for (CardInstance c : all) if (c.zone() == ZoneType.HAND) back[c.owner]++;
                    if (back[0] + back[1] == 0) return;
                    ctx.then();
                    for (int p = 0; p < 2; p++) if (back[p] > 0) ctx.inflictDamage(p, 300 * back[p]);
                }));

        // Duck Fighter — depuis la main ou le Cimetière, une seule fois par tour en tout.
        add(r, 54813225L, duck("grave_drop#hand", ZoneType.HAND).fromHand(), duck("grave_drop", ZoneType.GRAVEYARD));

        // Memory Loss
        add(r, 71098407L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null || link.effect().type() == EffectType.CARD_ACTIVATION || !link.source().data.isMonster()) return false;
                    CardInstance m = link.source();
                    return up(m) && m.controller() == ctx.opponent() && m.position() == BattlePosition.FACE_UP_ATTACK
                            && ctx.activationZone(link) == ZoneType.MONSTER_ZONE;
                })
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (ctx.negateEffect(link) && up(link.source())) ctx.changePosition(link.source(), BattlePosition.FACE_UP_DEFENSE);
                }));

        // Caligo Claw Crow — 1 fois par tour par ce moyen.
        add(r, 67692580L, on("procedure", CONTINUOUS)
                .handSpecialSummon(ctx -> !ctx.usedOncePerDuel(crowTurn(ctx))
                        && mine(ctx).stream().anyMatch(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.DARK)))
                .onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.markUsedOncePerDuel(crowTurn(ctx));
                }));

        // Ganbara Lancer
        add(r, 65758454L, on("rally", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .condition(ctx -> freeZones(ctx) > 0 && !lancers(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = lancers(ctx);
                    if (found.isEmpty() || freeZones(ctx) == 0) return;
                    ctx.specialSummon(ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst(), ctx.controller(),
                            BattlePosition.FACE_UP_DEFENSE);
                }));

        // Magical Undertaker
        add(r, 30608985L, on("flip", FLIP).optional().specialSummons()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().race() == MonsterRace.SPELLCASTER && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && freeZones(ctx) > 0) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Starfish
        add(r, 44717069L, on("swell", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .resolve(ctx -> mine(ctx).stream().filter(c -> c.isFaceUp() && Filters.hasName(c, "Starfish")).toList()
                        .forEach(c -> ctx.setCardCounter(c, EffectContext.LEVEL_COUNTER,
                                ctx.cardCounter(c, EffectContext.LEVEL_COUNTER) + 1))));
    }

    private static boolean continuousCard(CardInstance c) {
        return c.data.isSpell() && c.data.spellType() == SpellType.CONTINUOUS
                || c.data.isTrap() && c.data.trapType() == TrapType.CONTINUOUS;
    }

    private static String crowTurn(EffectContext ctx) { return "caligo_claw_crow:" + ctx.state().turnNumber(); }

    private static List<CardInstance> lancers(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.hand().stream(), p.graveyard().stream())
                .filter(c -> c != ctx.source() && Filters.hasName(c, "Ganbara Lancer") && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** « You can Tribute Tokens whose total Levels equal 3 or more » : aucun Jeton superflu. */
    private static EffectDefinition.Builder duck(String key, ZoneType from) {
        Cost pick = Cost.chooseUpTo("ygocraft.select.tribute_cost", LtgyScriptsA::tokens, 5, (ctx, chosen) -> chosen.forEach(ctx::tribute));
        Cost cost = new Cost() {
            public boolean canPay(EffectContext ctx) { return tokens(ctx).stream().mapToInt(ctx::level).sum() >= 3; }
            public void pay(EffectContext ctx) { pick.pay(ctx); }
            public boolean tributes() { return true; }
            public com.ygocraft.engine.effect.EffectParts.CostChoice choice(EffectContext ctx) { return pick.choice(ctx); }
            public boolean chosenAllowed(EffectContext ctx, List<CardInstance> chosen) {
                int total = chosen.stream().mapToInt(ctx::level).sum();
                return total >= 3 && chosen.stream().allMatch(c -> total - ctx.level(c) < 3);
            }
            public void pay(EffectContext ctx, List<CardInstance> chosen) { pick.pay(ctx, chosen); }
        };
        return on(key, IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == from && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(cost)
                .resolve(ctx -> {
                    if (ctx.source().zone() == from && freeZones(ctx) > 0)
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                });
    }

    /** Cartes gardées par le chef. */
    private static void chef(CardScriptRegistry r) {
        // Insect Armor with Laser Cannon : Insecte, +700 ATK.
        r.register(com.ygocraft.cards.lob.LobScripts.equip(3492538L, MonsterRace.INSECT, 700, 0));
        // Summon Breaker : à la 3e Invocation réussie du joueur du tour en Main Phase 1, on passe à l'End Phase.
        r.register(SimpleScript.of(18114794L,
                EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).resolve(ctx -> {}).build(),
                EffectDefinition.builder("break", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && ctx.state().phase() == Phase.MAIN1
                                && s.player() == ctx.state().turnPlayer() && ctx.summonOccasionsThisTurn(s.player()) == 3
                                && ctx.source().zone().isOnField() && ctx.source().isFaceUp())
                        .resolve(ctx -> ctx.endPhaseNow()).build()));
        // Geargiagear : 2 « Geargiano » du Deck, Niveau +1 ; 1 activation par tour.
        r.register(SimpleScript.of(6148016L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .hardOncePerTurn().specialSummons()
                .condition(ctx -> two(ctx) && geargianos(ctx).size() >= 2)
                .resolve(ctx -> {
                    if (!two(ctx) || geargianos(ctx).size() < 2) return;
                    var picked = ctx.select("ygocraft.select.special_summon", geargianos(ctx), 2, 2);
                    var positions = picked.stream().map(ctx::choosePosition).toList();       // toutes les questions avant d'Invoquer
                    for (int i = 0; i < picked.size(); i++) {
                        ctx.specialSummon(picked.get(i), ctx.controller(), positions.get(i));
                        ctx.lowerLevelOnField(picked.get(i), -1);
                    }
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    private static boolean two(EffectContext ctx) {
        return ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() >= 2;
    }

    private static List<CardInstance> geargianos(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.name().contains("Geargiano")).toList();
    }
}
