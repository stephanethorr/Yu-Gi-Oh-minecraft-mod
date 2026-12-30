package com.ygocraft.cards.stbl;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Starstrike Blast, lot G. */
public final class StblScriptsG {
    private StblScriptsG() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean synchronTuner(CardInstance c) {
        return c.data.isMonster() && c.data.monster().isTuner() && Filters.isArchetype(c, "Synchron");
    }

    private static boolean synchro(CardInstance c) {
        return c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO;
    }

    /** « Envoyée au Cimetière comme Matériel Synchro » : le monstre Synchro Invoqué, ou null. */
    private static CardInstance usedFor(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return null;
        CardInstance m = ctx.state().card(s.uid());
        return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source()) ? m : null;
    }

    /** « Synchro Summon using this card you control » pendant la Main Phase adverse (Formula Synchron, T.G. Wonder Magician). */
    public static EffectDefinition.Builder quickSynchro(String key) {
        return on(key, QUICK).specialSummons()
                .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() == ctx.opponent()
                        && (ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2) && !quickSynchros(ctx).isEmpty()
                        && ctx.state().chain().links().stream().noneMatch(l -> l.source() == ctx.source() && l.effect().key().equals(key)))
                .resolve(ctx -> {
                    List<CardInstance> options = quickSynchros(ctx);
                    if (!up(ctx.source()) || options.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    List<List<CardInstance>> sets = new ArrayList<>(ctx.synchroMaterialSets(m).stream()
                            .filter(s -> s.contains(ctx.source())).toList());
                    List<CardInstance> chosen = new ArrayList<>(List.of(ctx.source()));
                    while (sets.stream().noneMatch(s -> s.size() == chosen.size())) {
                        var next = sets.stream().flatMap(List::stream).distinct().filter(c -> !chosen.contains(c)).toList();
                        CardInstance pick = ctx.select("ygocraft.select.synchro_material", next, 1, 1).getFirst();
                        chosen.add(pick);
                        sets.removeIf(s -> !s.contains(pick));
                    }
                    ctx.synchroSummon(m, chosen, ctx.choosePosition(m));
                });
    }

    static void register(CardScriptRegistry r) {
        // Necro Linker
        card(r, 44236692L, on("linker", IGNITION).specialSummons()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.tributeSelf())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && synchronTuner(c)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    ctx.setCardCounter(ctx.state().card(t.uid), EffectContext.NO_SYNCHRO_COUNTER, ctx.state().turnNumber());
                }));

        // Synchro Soldier — Main Phase 1 : banish your Synchro, 600 damage; it returns at your next Standby Phase.
        CardFilter ownSynchro = (ctx, c) -> up(c) && c.controller() == ctx.controller() && synchro(c);
        card(r, 79796561L, on("soldier", IGNITION).oncePerTurn().ignitionDuring(Phase.MAIN1)
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, ownSynchro))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    ctx.banishUntilNextStandby(t, ctx.controller());
                    if (ctx.state().card(t.uid) != null && ctx.state().card(t.uid).zone() == ZoneType.BANISHED) ctx.inflictDamage(ctx.opponent(), 600);
                }));

        // Formula Synchron — draw on Synchro Summon; Quick: Synchro Summon with this card during the opponent's Main Phase.
        card(r, 50091196L,
                on("draw", TRIGGER).optional().canMissTiming().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)),
                quickSynchro("formula"));

        // Tuning
        card(r, 96363153L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !tuners(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> list = tuners(ctx);
                    if (list.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.search_deck", list, 1, 1).getFirst();
                    ctx.reveal(c);
                    ctx.returnToHand(c);
                    ctx.shuffleDeck(ctx.controller());
                    ctx.then();
                    ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1);
                }));

        // Droll & Lock Bird
        card(r, 94145021L, on("droll", QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().phase() != Phase.DRAW && addedToOpponent(ctx))
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(EffectContext::lockDeckToHandThisTurn));

        // Attack Gainer
        card(r, 31175914L, on("gainer", TRIGGER)
                .when((ctx, e) -> usedFor(ctx, e) != null)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.modifyStatsUntil(t, -1000, 0, EffectContext.Until.END_OF_TURN);
                }));

        // Psi-Blocker — une carte « inutilisable » ne s'active, ne s'Invoque, n'attaque ni n'applique d'effet.
        card(r, 29417188L, on("blocker", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.declaring("ygocraft.select.declare_name",
                        ctx -> ctx.allCardNames().stream().map(c -> "card:" + c.id()).toList()))
                .resolve(ctx -> {
                    String name = ctx.allCardNames().get(ctx.costValue()).name();
                    CardFilter named = (c2, c) -> Filters.hasName(c, name);
                    int last = ctx.state().turnNumber() + 1;
                    for (RestrictionKind k : List.of(RestrictionKind.PROHIBITED, RestrictionKind.CANNOT_BE_ACTIVATED,
                            RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, RestrictionKind.CANNOT_ATTACK,
                            RestrictionKind.NEGATE_EFFECTS_THIS_TURN))       // effets continus déjà sur le Terrain compris
                        ctx.restrictUntilEndOfTurn(k, named, last);
                }));

        // Junk Gardna — change a monster's battle position, once per turn (either turn) and when sent from the field to the GY.
        card(r, 37993923L,
                on("gardna", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                        .resolve(ctx -> turn(ctx)),
                on("gardna_gone", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.MONSTER_ZONE && m.to() == ZoneType.GRAVEYARD)
                        .optional()
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> turn(ctx)));
    }

    private static void turn(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (!ctx.isStillValidTarget(t)) return;
        ctx.changePosition(t, t.position() == BattlePosition.FACE_UP_ATTACK ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
    }

    private static List<CardInstance> quickSynchros(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> ctx.synchroMaterialSets(c).stream().anyMatch(s -> s.contains(ctx.source()))).toList();
    }

    private static List<CardInstance> tuners(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(StblScriptsG::synchronTuner).toList();
    }

    private static boolean addedToOpponent(EffectContext ctx) {
        return ctx.recentEvents().stream().anyMatch(e -> {
            if (e instanceof DuelEvent.CardDrawn d) return d.player() == ctx.opponent();
            if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.DECK || m.to() != ZoneType.HAND) return false;
            CardInstance c = ctx.state().card(m.uid());
            return c != null && c.controller() == ctx.opponent();
        });
    }
}
