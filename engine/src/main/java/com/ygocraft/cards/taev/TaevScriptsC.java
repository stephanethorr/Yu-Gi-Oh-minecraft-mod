package com.ygocraft.cards.taev;

import com.ygocraft.cards.mrd.MrdScripts;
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
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.card.MonsterRace;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.taev.TaevScripts.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** TAEV, lot C : les serpents « Venom » et les Reptiles. */
final class TaevScriptsC {
    private TaevScriptsC() {}

    /** Compteurs Venin (affichés sur la carte). */
    static final String VENOM = "shown_venom", HYPER = "shown_hyper_venom";
    private static final String NOMINON = "Vennominon the King of Poisonous Snakes", NOMINAGA = "Vennominaga the Deity of Poisonous Snakes";

    private static boolean reptile(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.REPTILE; }

    private static boolean venomName(CardInstance c) { return c.data.isMonster() && Filters.nameOf(c).startsWith("Venom "); }

    static void addVenom(EffectContext ctx, CardInstance c, int n) {
        if (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()) ctx.setCardCounter(c, VENOM, ctx.cardCounter(c, VENOM) + n);
    }

    private static int reptilesInGrave(EffectContext ctx) {
        return (int) me(ctx).graveyard().stream().filter(c -> reptile(ctx, c)).count();
    }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return me(ctx).deck().stream().filter(f).toList();
    }

    private static EffectDefinition snakeAtk() {
        return EffectDefinition.builder("poison_atk", CONTINUOUS)
                .scalingAura((ctx, c) -> c == ctx.source(), ctx -> 500 * reptilesInGrave(ctx), ctx -> 0).build();
    }

    /** Détruit au combat : bannir 1 autre Reptile du Cimetière pour revenir. */
    private static EffectDefinition rebirth() {
        return EffectDefinition.builder("rebirth", TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> room(ctx) && !others(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.banish_cost", TaevScriptsC::others, 1, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                        ctx.specialSummonProperly(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }).build();
    }

    private static List<CardInstance> others(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c != ctx.source() && reptile(ctx, c)).toList();
    }

    private static EffectDefinition.Builder venomous(int n) {
        return EffectDefinition.builder("venom", IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) addVenom(ctx, ctx.target(0), n); });
    }

    private static EffectDefinition strikeOnce(int n) {
        return venomous(n).cost(Cost.of(ctx -> ctx.source().attacksThisTurn() == 0,
                ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber()))).build();
    }

    private static List<CardInstance> whistle(EffectContext ctx) {
        return deck(ctx, c -> reptile(ctx, c) && ctx.level(c) <= 4 && ctx.canBeSpecialSummoned(c));
    }

    /** Un des événements récents : un monstre que vous contrôliez, face recto, accepté, détruit. */
    private static boolean lost(EffectContext ctx, java.util.function.BiPredicate<CardInstance, DuelEvent.CardDestroyed> f) {
        return ctx.recentEvents().stream().anyMatch(e -> {
            CardInstance c = e instanceof DuelEvent.CardDestroyed d ? ctx.state().card(d.uid()) : null;
            return c != null && ctx.controllerWhenItLeftTheField(c) == ctx.controller() && ctx.wasFaceUpWhenItLeftTheField(c)
                    && f.test(c, (DuelEvent.CardDestroyed) e);
        });
    }

    private static List<CardInstance> nagas(EffectContext ctx) {
        return Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream())
                .filter(c -> Filters.hasName(c, NOMINAGA) && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    private static List<CardInstance> damageSnakes(EffectContext ctx, int damage) {
        return deck(ctx, c -> reptile(ctx, c) && c.data.monster().atk() <= damage && ctx.canBeSpecialSummoned(c));
    }

    private static int battleDamageTaken(EffectContext ctx) {
        for (DuelEvent e : ctx.triggerEvents())
            if (e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller()) return b.amount();
        return 0;
    }

    private static boolean reptileBattle(EffectContext ctx, DuelEvent.BattleDamage b) {
        for (int uid : new int[]{b.sourceUid(), b.victimUid()}) {
            CardInstance c = uid < 0 ? null : ctx.state().card(uid);
            if (c != null && reptile(ctx, c)) return true;
        }
        return false;
    }

    static void register(CardScriptRegistry r) {
        // Vennominaga : Invoquée seulement par Rise of the Snake Deity (puis par elle-même) ; intouchable ; 3 Compteurs = victoire.
        add(r, 8062132L, rule("summon", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                EffectDefinition.builder("procedure", CONTINUOUS).cannotNormalSummon().build(), snakeAtk(),
                rule("no_target", RestrictionKind.CANNOT_BE_TARGETED, Filters.self()),
                rule("no_spell", RestrictionKind.UNAFFECTED_BY_SPELLS, Filters.self()),
                rule("no_trap", RestrictionKind.UNAFFECTED_BY_TRAPS, Filters.self()),
                rule("no_monster", RestrictionKind.UNAFFECTED_BY_OPPONENT_MONSTER_EFFECTS, Filters.self()), rebirth(),
                EffectDefinition.builder("hyper", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent()
                                && up(ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            int n = ctx.cardCounter(ctx.source(), HYPER) + 1;
                            ctx.setCardCounter(ctx.source(), HYPER, n);
                            if (n >= 3) ctx.decideDuel(ctx.controller(), "ygocraft.win.vennominaga");
                        }).build());
        // Vennominon : pas par un effet de monstre ; ignore Venom Swamp.
        add(r, 72677437L, rule("summon", RestrictionKind.NOT_SPECIAL_SUMMONED_BY_MONSTER_EFFECTS, Filters.self()), snakeAtk(), rebirth());
        // Venom Snake / Boa (1 et 2 Compteurs, sans attaquer) et Serpent (1 Compteur).
        add(r, 73899015L, strikeOnce(1));
        add(r, 9284723L, strikeOnce(2));
        add(r, 36278828L, venomous(1).build());

        // Venom Swamp : un Compteur à chaque End Phase, -500 ATK par Compteur, ATK 0 = destruction.
        add(r, 54306223L, act().build(),
                EffectDefinition.builder("spread", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source()))
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.state().monstersOnField().stream()
                                    .filter(m -> m.isFaceUp() && !venomName(m) && !Filters.hasName(m, NOMINON))
                                    .toList().forEach(m -> addVenom(ctx, m, 1));
                        }).build(),
                EffectDefinition.builder("sap", CONTINUOUS).scalingAura((ctx, c) -> ctx.cardCounter(c, VENOM) > 0 && !Filters.hasName(c, NOMINON)
                                && !venomName(c), ctx -> 0, ctx -> 0)
                        .onEvent((ctx, e) -> ctx.applyOutsideChain(c2 -> c2.state().monstersOnField().stream()
                                .filter(m -> m.isFaceUp() && c2.cardCounter(m, VENOM) > 0 && !venomName(m) && !Filters.hasName(m, NOMINON)
                                        && c2.effectiveAtk(m) <= 0).toList().forEach(c2::destroy))).build());
        // Snake Rain : défausse 1, 4 Reptiles du Deck au Cimetière.
        add(r, 17189677L, act().condition(ctx -> deck(ctx, c -> reptile(ctx, c)).size() >= 4)
                .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                .resolve(ctx -> {
                    List<CardInstance> found = deck(ctx, c -> reptile(ctx, c));
                    if (found.size() < 4) return;
                    ctx.select("ygocraft.select.send_to_graveyard", found, 4, 4).forEach(ctx::sendToGraveyard);
                    ctx.shuffleDeck(ctx.controller());
                }).build());
        // Venom Shot : avec un serpent, 1 Reptile du Deck au Cimetière et 2 Compteurs sur un monstre adverse.
        add(r, 60728397L, act()
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp()
                        && (venomName(m) || Filters.hasName(m, NOMINAGA) || Filters.hasName(m, NOMINON))) && !deck(ctx, c -> reptile(ctx, c)).isEmpty())
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    List<CardInstance> found = deck(ctx, c -> reptile(ctx, c));
                    if (found.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                    if (ctx.isStillValidTarget(ctx.target(0))) addVenom(ctx, ctx.target(0), 2);
                }).build());
        // Venom Burn : retire tous les Compteurs d'un monstre, 700 dommages chacun.
        add(r, 4466015L, act().inflictsDamage(DamageThreat.OPPONENT)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> ctx.cardCounter(c, VENOM) > 0)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    int n = ctx.cardCounter(t, VENOM);
                    if (!ctx.isStillValidTarget(t) || n == 0) return;
                    ctx.setCardCounter(t, VENOM, 0);
                    ctx.inflictDamage(ctx.opponent(), 700 * n);
                }).build());
        // Ambush Fangs : un « Venom » attaqué : attaque annulée, Battle Phase finie, 1 Compteur sur l'attaquant.
        add(r, 77972406L, act().condition(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    return MrdScripts.opponentJustAttacked(ctx) && t != null && t.isFaceUp() && t.controller() == ctx.controller() && venomName(t);
                }).resolve(ctx -> {
                    CardInstance a = ctx.attacker();
                    if (!ctx.negateAttack()) return;
                    ctx.endBattlePhase();
                    if (a != null) addVenom(ctx, a, 1);
                }).build());
        // Snake Deity's Command : montrez un « Venom » de votre main, annulez la Magie adverse et détruisez-la.
        add(r, 80678380L, act().destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().effect().type() == EffectType.CARD_ACTIVATION
                        && ctx.respondingTo().source().data.isSpell() && ctx.respondingTo().controller() == ctx.opponent()
                        && me(ctx).hand().stream().anyMatch(TaevScriptsC::venomName))
                .cost(Cost.choose("ygocraft.select.reveal_cost", ctx -> me(ctx).hand().stream().filter(TaevScriptsC::venomName).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::reveal)))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build());
        // Rise of the Snake Deity : Vennominon détruit (pas au combat) appelle Vennominaga.
        add(r, 16067089L, act().specialSummons()
                .condition(ctx -> room(ctx) && !nagas(ctx).isEmpty() && lost(ctx, (c, d) -> !d.byBattle() && Filters.hasName(c, NOMINON)))
                .resolve(ctx -> {
                    List<CardInstance> found = nagas(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance n = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    boolean fromDeck = n.zone() == ZoneType.DECK;
                    ctx.specialSummonProperly(n, ctx.controller(), ctx.choosePosition(n));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build());
        // Snake Whistle : un Reptile détruit, un Reptile de Niveau 4 ou moins du Deck.
        add(r, 81791932L, act().specialSummons()
                .condition(ctx -> room(ctx) && !whistle(ctx).isEmpty() && lost(ctx, (c, d) -> reptile(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> found = whistle(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }).build());
        // Damage = Reptile : dommages d'un combat avec un Reptile : un Reptile du Deck d'ATK au plus égale.
        add(r, 44584775L, act().build(),
                EffectDefinition.builder("answer", TRIGGER).optional().oncePerTurn().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller() && up(ctx.source())
                                && reptileBattle(ctx, b))
                        .condition(ctx -> room(ctx) && !damageSnakes(ctx, battleDamageTaken(ctx)).isEmpty())
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(battleDamageTaken(ctx))))
                        .resolve(ctx -> {
                            List<CardInstance> found = damageSnakes(ctx, ctx.costValue());
                            if (!up(ctx.source()) || found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }).build());
        // Razor Lizard : avec un autre Reptile, détruit le monstre face verso attaqué sans le retourner.
        add(r, 18372968L, EffectDefinition.builder("razor", TRIGGER).threatensMonsters()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && ctx.attacker() == ctx.source()
                        && ctx.attackTarget() != null && ctx.attackTarget().position() == BattlePosition.FACE_DOWN_DEFENSE
                        && me(ctx).monsters().stream().anyMatch(m -> m != ctx.source() && m.isFaceUp() && reptile(ctx, m)))
                .resolve(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    if (t != null && t.zone() == ZoneType.MONSTER_ZONE && t.position() == BattlePosition.FACE_DOWN_DEFENSE) ctx.destroy(t);
                }).build());
    }
}
