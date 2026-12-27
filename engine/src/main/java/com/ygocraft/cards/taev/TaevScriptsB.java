package com.ygocraft.cards.taev;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.taev.TaevScripts.*;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** TAEV, lot B : Chrysalis, Neo-Spacians, Fusions de Neos, HÉROS, Cyberdark. */
final class TaevScriptsB {
    private TaevScriptsB() {}

    private static final String NEOS = "Elemental HERO Neos", HERO = "Elemental HERO";

    private static boolean neoSpace(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.isFaceUp() && Filters.hasName(c, "Neo Space"));
    }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean chrysalis(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Chrysalis"); }

    /** Le texte de la carte « Chrysalis » cite {@code m} entre guillemets. */
    private static boolean cites(CardInstance chrysalis, CardInstance m) { return chrysalis.data.text().contains("\"" + m.data.name() + "\""); }

    private static List<CardInstance> summonableFrom(EffectContext ctx, Stream<CardInstance> from, java.util.function.Predicate<CardInstance> f) {
        return from.filter(c -> c.data.isMonster() && f.test(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Choisit et Invoque Spécialement 1 des {@code options} (Deck mélangé s'il en vient). */
    private static CardInstance summon(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty() || !room(ctx)) return null;
        CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        boolean deck = c.zone() == ZoneType.DECK;
        boolean ok = ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
        if (deck) ctx.shuffleDeck(ctx.controller());
        return ok ? c : null;
    }

    private static void chrysalisCard(CardScriptRegistry r, long id, String partner) {
        add(r, id, EffectDefinition.builder("chrysalis", IGNITION).specialSummons()
                .condition(ctx -> neoSpace(ctx) && !partners(ctx, partner).isEmpty())
                .cost(Cost.tributeSelf()).resolve(ctx -> summon(ctx, partners(ctx, partner))).build());
    }

    private static List<CardInstance> partners(EffectContext ctx, String name) {
        return summonableFrom(ctx, Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream()), c -> Filters.hasName(c, name));
    }

    /** « Neo-Spacian » citée par la Chrysalis Sacrifiée ({@code costValue} = son uid). */
    private static List<CardInstance> cited(EffectContext ctx, CardInstance chrysalis, Stream<CardInstance> from) {
        return chrysalis == null ? List.of() : summonableFrom(ctx, from, m -> cites(chrysalis, m));
    }

    private static Stream<CardInstance> graves(EffectContext ctx) { return Stream.concat(me(ctx).graveyard().stream(), foe(ctx).graveyard().stream()); }

    private static List<CardInstance> chrysalisOnField(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && chrysalis(c)).toList();
    }

    private static Cost tributeChrysalis(java.util.function.BiFunction<EffectContext, CardInstance, Stream<CardInstance>> from) {
        return Cost.choose("ygocraft.select.tribute",
                ctx -> chrysalisOnField(ctx).stream().filter(c -> !cited(ctx, c, from.apply(ctx, c)).isEmpty()).toList(), 1,
                (ctx, chosen) -> { ctx.setCostValue(chosen.getFirst().uid); ctx.tribute(chosen.getFirst()); });
    }

    /** Fusion « contact » de Neos (sans Polymerization, matériels mélangés au Deck), un matériel par nom. */
    private static List<EffectDefinition> contact(String... materials) {
        List<String> names = List.of(materials);
        return new ArrayList<>(List.of(
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == names.size()
                        && names.stream().allMatch(n -> mats.stream().anyMatch(c -> Filters.hasName(c, n)))).build(),
                rule("to_deck", RestrictionKind.CONTACT_MATERIALS_TO_DECK, (ctx, c) -> false),
                rule("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self())));
    }

    private static List<CardInstance> fieldCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
    }

    private static List<CardInstance> ownedNeoNames(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Neo-Spacian")).toList();
    }

    private static int cocoonCount(EffectContext ctx) {
        return (int) ownedNeoNames(ctx).stream().map(Filters::nameOf).distinct().count();
    }

    private static List<CardInstance> cocoons(EffectContext ctx) { return summonableFrom(ctx, me(ctx).deck().stream(), TaevScriptsB::chrysalis); }

    private static List<CardInstance> nexTargets(EffectContext ctx, CardInstance sent) {
        return me(ctx).extraDeck().stream().filter(c -> c.data.isMonster() && c.data.monster().level() == 4 && Filters.hasName(c, Filters.nameOf(sent))
                && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    private static List<CardInstance> nexSenders(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && Filters.isArchetype(c, "Neo-Spacian") && !nexTargets(ctx, c).isEmpty()).toList();
    }

    private static List<CardInstance> spacians(java.util.List<CardInstance> from) {
        return from.stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Neo-Spacian")).toList();
    }

    private static final String[] CYBERDARK = {"Cyberdark Horn", "Cyberdark Edge", "Cyberdark Keel"};

    static void register(CardScriptRegistry r) {
        chrysalisCard(r, 43751755L, "Neo-Spacian Dark Panther");
        chrysalisCard(r, 17363041L, "Neo-Spacian Air Hummingbird");
        chrysalisCard(r, 29246354L, "Neo-Spacian Glow Moss");
        chrysalisCard(r, 16241441L, "Neo-Spacian Flare Scarab");
        chrysalisCard(r, 42239546L, "Neo-Spacian Grand Mole");

        // Cocoon Rebirth : Sacrifiez une « Chrysalis » pour la « Neo-Spacian » qu'elle cite, depuis l'un des Cimetières.
        add(r, 43644025L, act().build(), EffectDefinition.builder("rebirth", IGNITION).specialSummons()
                .condition(ctx -> up(ctx.source()))
                .cost(tributeChrysalis((ctx, c) -> graves(ctx)))
                .resolve(ctx -> summon(ctx, cited(ctx, ctx.state().card(ctx.costValue()), graves(ctx)))).build());
        // Cocoon Veil : aucun dommage d'effet ce tour, puis la « Neo-Spacian » citée (main, Deck, Cimetières).
        add(r, 56641453L, act().specialSummons()
                .cost(tributeChrysalis((ctx, c) -> Stream.of(me(ctx).hand(), me(ctx).deck(), me(ctx).graveyard(), foe(ctx).graveyard()).flatMap(List::stream)))
                .resolve(ctx -> {
                    summon(ctx, cited(ctx, ctx.state().card(ctx.costValue()),
                            Stream.of(me(ctx).hand(), me(ctx).deck(), me(ctx).graveyard(), foe(ctx).graveyard()).flatMap(List::stream)));
                    ctx.preventEffectDamageThisTurn(0);                  // après les questions de l'Invocation
                    ctx.preventEffectDamageThisTurn(1);
                }).build());
        // Cocoon Party : une « Chrysalis » du Deck par « Neo-Spacian » de nom différent au Cimetière.
        add(r, 80368942L, act().specialSummons().condition(ctx -> cocoonCount(ctx) > 0 && room(ctx) && !cocoons(ctx).isEmpty())
                .resolve(ctx -> {
                    int n = Math.min(cocoonCount(ctx), (int) java.util.stream.IntStream.range(0, 5).filter(z -> me(ctx).monsterZoneUsable(z) && me(ctx).monsterZone(z) == null).count());
                    List<CardInstance> options = cocoons(ctx);
                    n = Math.min(n, options.size());
                    if (n <= 0) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", options, n, n);
                    List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                    ctx.shuffleDeck(ctx.controller());
                }).build());
        // NEX : envoyez une « Neo-Spacian », Invoquez le Niveau 4 de même nom depuis l'Extra Deck.
        add(r, 81913510L, act().specialSummons().condition(ctx -> !nexSenders(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> senders = nexSenders(ctx);
                    if (senders.isEmpty()) return;
                    CardInstance sent = ctx.select("ygocraft.select.send_to_graveyard", senders, 1, 1).getFirst();
                    List<CardInstance> found = nexTargets(ctx, sent);
                    CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    BattlePosition position = ctx.choosePosition(m);
                    ctx.sendToGraveyard(sent);
                    ctx.specialSummonProperly(m, ctx.controller(), position);
                }).build());
        // Neo-Spacian Marine Dolphin : seulement par NEX ; 1 carte défaussée, la main adverse, un monstre détruit et 500 dommages.
        add(r, 78734254L, rule("nex_only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                EffectDefinition.builder("dolphin", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()) && !foe(ctx).hand().isEmpty()).cost(MfcScripts.discardOne())
                        .resolve(ctx -> {
                            List<CardInstance> hand = List.copyOf(foe(ctx).hand()), monsters = hand.stream().filter(c -> c.data.isMonster()).toList();
                            List<CardInstance> chosen = monsters.isEmpty() ? List.of() : ctx.selectRevealed("ygocraft.select.dolphin", monsters, 1, 1);
                            for (CardInstance c : hand) if (!c.data.isMonster()) ctx.reveal(c);
                            if (chosen.isEmpty()) return;
                            int atk = Math.max(0, ctx.effectiveAtk(chosen.getFirst()));
                            if (me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && ctx.effectiveAtk(m) >= atk)
                                    && ctx.destroyAnywhere(chosen.getFirst())) ctx.inflictDamage(ctx.opponent(), 500);
                        }).build());

        // Elemental HERO Marine Neos : 1 carte au hasard de la main adverse détruite.
        List<EffectDefinition> marine = contact(NEOS, "Neo-Spacian Marine Dolphin");
        marine.add(EffectDefinition.builder("marine", IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()) && !foe(ctx).hand().isEmpty())
                .resolve(ctx -> {
                    var hand = foe(ctx).hand();
                    if (!hand.isEmpty()) ctx.destroyAnywhere(hand.get(ctx.randomIndex(hand.size())));
                }).build());
        add(r, 5128859L, marine.toArray(EffectDefinition[]::new));
        // Elemental HERO Magma Neos : +400 par carte sur le Terrain ; à l'End Phase revient dans l'Extra Deck et renvoie tout en main.
        List<EffectDefinition> magma = contact(NEOS, "Neo-Spacian Flare Scarab", "Neo-Spacian Grand Mole");
        magma.add(EffectDefinition.builder("magma_atk", CONTINUOUS)
                .scalingAura((ctx, c) -> c == ctx.source(), ctx -> 400 * fieldCards(ctx).size(), ctx -> 0).build());
        magma.add(magmaReturn("neos_return", false).build());
        magma.add(magmaReturn("neos_may_return", true).optional().build());
        add(r, 78512663L, magma.toArray(EffectDefinition[]::new));
        // Elemental HERO Darkbright : Invocation-Fusion seulement, perçant, passe en Défense après son attaque, venge sa destruction.
        add(r, 41517968L, rule("fusion_only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                rule("pierce", RestrictionKind.PIERCING, Filters.self()),
                EffectDefinition.builder("rest", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == com.ygocraft.engine.phase.DamageStepTiming.END
                                && up(ctx.source()) && ctx.source().attacksThisTurn() > 0 && ctx.foughtInLastBattle(ctx.source()))
                        .resolve(ctx -> {
                            if (up(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                                ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                EffectDefinition.builder("revenge", TRIGGER).allowedInDamageStep().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());

        // Ojama Knight : condamne jusqu'à 2 Zones Monstre adverses.
        add(r, 40391316L, EffectDefinition.builder("knight", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                .resolve(ctx -> {
                    List<Integer> free = new ArrayList<>(ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.opponent()).toList());
                    List<Integer> chosen = new ArrayList<>();
                    for (int n = Math.min(2, free.size()); n > 0; n--) {      // « jusqu'à 2 » : la 2e peut être refusée
                        List<String> options = new ArrayList<>(free.stream().map(z -> "ygocraft.option.zone.theirs." + (z % 5 + 1)).toList());
                        if (!chosen.isEmpty()) options.add("ygocraft.option.no");
                        int pick = ctx.chooseOption(ctx.controller(), "ygocraft.select.block_zone", options);
                        if (pick >= free.size()) break;
                        chosen.add(free.remove(pick));
                    }
                    ctx.blockMonsterZones(ctx.source(), chosen);
                }).build());

        // Fifth Hope : 5 « Elemental HERO » mélangés, piochez 2 (3 sans autre carte).
        add(r, 55428811L, act().drawsCards().target(Targeting.exactly(5, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && Filters.isArchetype(c, HERO)))
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(
                        me(ctx).hand().stream().allMatch(c -> c == ctx.source())
                                && fieldCards(ctx).stream().allMatch(c -> c == ctx.source() || c.controller() != ctx.controller()) ? 3 : 2)))
                .resolve(ctx -> {
                    for (CardInstance t : ctx.targets()) if (ctx.isStillValidTarget(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                    ctx.draw(ctx.controller(), ctx.costValue());
                }).build());
        // Reverse of Neos : une Fusion « Neos » détruite, Elemental HERO Neos du Deck avec 1000 ATK jusqu'à l'End Phase.
        add(r, 18302224L, act().specialSummons()
                .condition(ctx -> room(ctx) && !neosFromDeck(ctx).isEmpty() && ctx.recentEvents().stream().anyMatch(e -> {
                    CardInstance c = e instanceof DuelEvent.CardDestroyed d ? ctx.state().card(d.uid()) : null;
                    return c != null && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION && c.data.name().contains("Neos")
                            && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.wasFaceUpWhenItLeftTheField(c);
                }))
                .resolve(ctx -> {
                    List<CardInstance> found = neosFromDeck(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance neos = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    boolean ok = ctx.specialSummon(neos, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                    ctx.shuffleDeck(ctx.controller());
                    if (!ok) return;
                    ctx.modifyStats(neos, 1000, 0);
                    ctx.destroyAtEndPhaseOfTurn(neos, ctx.state().turnNumber());
                }).build());
        // Convert Contact : sans monstre, 2 « Neo-Spacian » (main et Deck) au Cimetière, piochez 2.
        add(r, 82639107L, act().drawsCards()
                .condition(ctx -> me(ctx).monsters().isEmpty() && !spacians(me(ctx).hand()).isEmpty() && !spacians(me(ctx).deck()).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> hand = spacians(me(ctx).hand()), deck = spacians(me(ctx).deck());
                    if (!me(ctx).monsters().isEmpty() || hand.isEmpty() || deck.isEmpty()) return;
                    CardInstance a = ctx.select("ygocraft.select.send_to_graveyard", hand, 1, 1).getFirst();
                    CardInstance b = ctx.select("ygocraft.select.send_to_graveyard", deck, 1, 1).getFirst();
                    ctx.sendToGraveyard(a);
                    ctx.sendToGraveyard(b);
                    ctx.shuffleDeck(ctx.controller());
                    ctx.draw(ctx.controller(), 2);
                }).build());
        // Neo Space Pathfinder : se défausse pour chercher « Neo Space ».
        add(r, 19594506L, EffectDefinition.builder("pathfinder", IGNITION).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && !neoSpaces(ctx).isEmpty())
                .cost(Cost.of(ctx -> !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS), ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> {
                    List<CardInstance> found = neoSpaces(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                    boolean deck = c.zone() == ZoneType.DECK;
                    ctx.returnToHand(c);
                    if (deck) ctx.shuffleDeck(ctx.controller());
                }).build());

        // Hero Counterattack : un « Elemental HERO » détruit, l'adversaire révèle une de vos cartes au hasard.
        add(r, 19024706L, act().allowedInDamageStep().specialSummons().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !me(ctx).hand().isEmpty() && ctx.recentEvents().stream().anyMatch(e -> {
                    CardInstance c = e instanceof DuelEvent.CardDestroyed d && d.byBattle() ? ctx.state().card(d.uid()) : null;
                    return c != null && Filters.isArchetype(c, HERO) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                }))
                .resolve(ctx -> {
                    var hand = me(ctx).hand();
                    if (hand.isEmpty()) return;
                    CardInstance c = hand.get(ctx.randomIndex(hand.size()));
                    if (!c.data.isMonster() || !Filters.isArchetype(c, HERO)) { ctx.reveal(c); return; }
                    List<CardInstance> theirs = foe(ctx).monsters();
                    CardInstance victim = theirs.isEmpty() ? null : ctx.select("ygocraft.select.destroy", theirs, 1, 1).getFirst();
                    BattlePosition position = room(ctx) && ctx.canBeSpecialSummoned(c) ? ctx.choosePosition(c) : null;
                    ctx.reveal(c);                                       // après les questions
                    if (victim != null) ctx.destroy(victim);
                    if (position != null) ctx.specialSummon(c, ctx.controller(), position);
                }).build());
        // Mirror Gate : échange l'attaquant et le HÉROS attaqué jusqu'à la End Phase, puis le combat a lieu.
        add(r, 43452193L, act().condition(ctx -> com.ygocraft.cards.mrd.MrdScripts.opponentJustAttacked(ctx) && mirrored(ctx))
                .resolve(ctx -> {
                    CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                    if (a == null || t == null || !mirrored(ctx)) return;
                    ctx.swapForThisBattle(a, t);

                }).build());

        // Cyberdark Impact! : les 3 « Cyber Dark » (main, Terrain, Cimetière) au Deck, Cyberdark Dragon de l'Extra Deck.
        add(r, 80033124L, act().specialSummons().condition(ctx -> !impactFusions(ctx).isEmpty() && impactPieces(ctx) != null)
                .resolve(ctx -> {
                    List<CardInstance> fusions = impactFusions(ctx);
                    if (fusions.isEmpty() || impactPieces(ctx) == null) return;
                    CardInstance fusion = fusions.getFirst();
                    List<CardInstance> pieces = new ArrayList<>();
                    for (String name : CYBERDARK)
                        pieces.add(ctx.select("ygocraft.select.fusion_materials", pieces(ctx, name), 1, 1).getFirst());
                    BattlePosition position = ctx.choosePosition(fusion);
                    for (CardInstance p : pieces) ctx.shuffleIntoDeckOf(p, p.owner);
                    ctx.specialSummonProperly(fusion, ctx.controller(), position);
                }).build());
    }

    private static boolean mirrored(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        return a != null && t != null && t.isFaceUp() && t.controller() == ctx.controller() && Filters.isArchetype(t, HERO);
    }

    private static List<CardInstance> neosFromDeck(EffectContext ctx) { return summonableFrom(ctx, me(ctx).deck().stream(), c -> Filters.hasName(c, NEOS)); }

    private static List<CardInstance> neoSpaces(EffectContext ctx) {
        return Stream.concat(me(ctx).deck().stream(), me(ctx).graveyard().stream()).filter(c -> Filters.hasName(c, "Neo Space") && ctx.addable(c)).toList();
    }

    private static List<CardInstance> pieces(EffectContext ctx, String name) {
        return Stream.concat(Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream()), fieldCards(ctx).stream()
                        .filter(c -> c.controller() == ctx.controller() && c.isFaceUp()))
                .filter(c -> Filters.hasName(c, name)).distinct().toList();
    }

    private static Boolean impactPieces(EffectContext ctx) {
        return Stream.of(CYBERDARK).allMatch(n -> !pieces(ctx, n).isEmpty()) ? Boolean.TRUE : null;
    }

    private static List<CardInstance> impactFusions(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> Filters.hasName(c, "Cyberdark Dragon") && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    private static EffectDefinition.Builder magmaReturn(String key, boolean underNeoSpace) {
        return EffectDefinition.builder(key, TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source()) && neoSpace(ctx) == underNeoSpace)
                .resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    ctx.returnToHand(ctx.source());                 // Fusion : va dans l'Extra Deck
                    if (ctx.source().zone() == ZoneType.EXTRA_DECK) fieldCards(ctx).forEach(ctx::returnToHand);
                });
    }
}
