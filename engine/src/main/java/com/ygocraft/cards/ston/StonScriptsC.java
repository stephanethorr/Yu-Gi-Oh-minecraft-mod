package com.ygocraft.cards.ston;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.cards.potd.PotdScriptsC.neos;
import static com.ygocraft.cards.ston.StonScripts.*;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** STON, lot C : les Fées du Sanctuaire, les Rituels, les Fusions contact de Neos et leurs cartes. */
final class StonScriptsC {
    private StonScriptsC() {}

    private static boolean fairy(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY; }

    private static List<CardInstance> novaTargets(EffectContext ctx) {
        return summonable(ctx, me(ctx).deck(), c -> (fairy(ctx, c) && ctx.hasAttribute(c, Attribute.LIGHT) && c.data.monster().atk() <= 1500)
                || (sanctuary(ctx) && Filters.hasName(c, "Airknight Parshath")));
    }

    private static List<CardInstance> ritualArtTargets(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.RITUAL
                && !normalsSumming(ctx, c.data.monster().level()).isEmpty()).toList();
    }

    private static List<CardInstance> deckNormals(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isNormalMonster()).toList();
    }

    /** Un choix de Monstres Normaux du Deck dont les Niveaux font exactement {@code total}, vide si impossible. */
    private static List<CardInstance> normalsSumming(EffectContext ctx, int total) {
        List<List<CardInstance>> best = new ArrayList<>(java.util.Collections.nCopies(total + 1, null));
        best.set(0, List.of());
        for (CardInstance c : deckNormals(ctx)) {
            int level = c.data.monster().level();
            for (int s = total; s >= level; s--) if (best.get(s) == null && best.get(s - level) != null) {
                List<CardInstance> set = new ArrayList<>(best.get(s - level));
                set.add(c);
                best.set(s, set);
            }
        }
        return best.get(total) == null ? List.of() : best.get(total);
    }

    /** Neos Spacian Fusion : la carte du même nom, mais son effet propre. */
    private static boolean heroFusionLost(EffectContext ctx) {
        return ctx.recentEvents().stream().anyMatch(e -> lostHeroFusion(ctx, e) != null);
    }

    private static CardInstance lostHeroFusion(EffectContext ctx, DuelEvent e) {
        CardInstance c = e instanceof DuelEvent.CardDestroyed d && d.byBattle() ? ctx.state().card(d.uid()) : null;
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION
                && Filters.isArchetype(c, "Elemental HERO") && ctx.controllerWhenItLeftTheField(c) == ctx.controller() ? c : null;
    }

    static void register(CardScriptRegistry r) {
        // ---------------------------------------------------------------- Fées
        add(r, SimpleScript.of(12510878L,                                                            // Neo-Parshath
                EffectDefinition.builder("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1
                        && Filters.hasName(mats.getFirst(), "Airknight Parshath")).build(),
                rule("pierce", RestrictionKind.PIERCING, Filters.self()),
                EffectDefinition.builder("wisdom", TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build(),
                EffectDefinition.builder("light", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> sanctuary(ctx) ? Math.max(0, me(ctx).lifePoints() - foe(ctx).lifePoints()) : 0,
                        ctx -> sanctuary(ctx) ? Math.max(0, me(ctx).lifePoints() - foe(ctx).lifePoints()) : 0).build()));

        add(r, SimpleScript.of(49905576L, com.ygocraft.cards.eoj.EojScriptsB.afterEachCounterTrapResolves(ctx ->   // Meltiel
                ctx.applyOutsideChain(c2 -> {
                    List<CardInstance> cards = new ArrayList<>(foe(c2).monsters());
                    cards.addAll(foe(c2).spellTraps());
                    CardInstance doomed = sanctuary(c2) && !cards.isEmpty()
                            ? c2.select("ygocraft.select.destroy", cards, 1, 1).getFirst() : null;
                    c2.gainLifePoints(c2.controller(), 1000);
                    if (doomed != null) c2.destroy(doomed);
                }))));

        add(r, SimpleScript.of(85399281L, EffectDefinition.builder("harvest", TRIGGER).optional().allowedInDamageStep()  // Harvest Angel
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isTrap() && c.data.trapType() == TrapType.COUNTER))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        add(r, SimpleScript.of(12398280L,                                                            // Freya
                rule("shy", RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> c == ctx.source() && me(ctx).monsters().stream()
                        .anyMatch(m -> m.isFaceUp() && fairy(ctx, m) && !Filters.hasName(m, "Freya, Spirit of Victory"))),
                EffectDefinition.builder("blessing", CONTINUOUS).aura(new StatAura((ctx, c) -> c.controller() == ctx.controller()
                        && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && fairy(ctx, c), 400, 400)).build()));

        add(r, SimpleScript.of(48783998L, EffectDefinition.builder("nova", TRIGGER).optional().canMissTiming().specialSummons()   // Nova Summoner
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> !novaTargets(ctx).isEmpty() && me(ctx).freeMonsterZone() >= 0)
                .resolve(ctx -> summonOne(ctx, novaTargets(ctx))).build()));

        add(r, SimpleScript.of(84177693L, EffectDefinition.builder("jeral", TRIGGER).recoversLp(DamageThreat.CONTROLLER)   // Radiant Jeral
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                        && !ctx.myMonstersDestroyedByBattleThisTurn().contains(ctx.source()) && sanctuary(ctx))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 1000)).build()));

        add(r, SimpleScript.of(11662742L,                                                            // Gellenduo
                rule("tough", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                rule("double", RestrictionKind.DOUBLE_TRIBUTE, (ctx, c) -> fairy(ctx, c) && ctx.hasAttribute(c, Attribute.LIGHT)),
                EffectDefinition.builder("frail", TRIGGER).threatensMonsters().allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && (e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller() && b.amount() > 0
                                || e instanceof DuelEvent.EffectDamage d && d.player() == ctx.controller() && d.amount() > 0))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }).build()));

        add(r, SimpleScript.of(47060347L, act().recoversLp(DamageThreat.CONTROLLER)                  // Aegis of Gaia
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 3000)).build(),
                EffectDefinition.builder("gone", TRIGGER).inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField() && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.controller(), 3000)).build()));

        // ---------------------------------------------------------------- Rituels
        add(r, new SimpleScript(84385264L, List.of(                                                  // Lycanthrope
                EffectDefinition.builder("howl", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(),
                                200 * (int) me(ctx).graveyard().stream().filter(c -> c.data.isNormalMonster()).count())).build())));
        add(r, SimpleScript.of(10789972L,                                                            // Cu Chulainn
                EffectDefinition.builder("awaken", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.canBanishFromGraveyard())
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> me(ctx).graveyard().stream()
                                .filter(c -> c.data.isNormalMonster()).toList(), 1, (ctx, one) -> {
                            ctx.setCostValue(Math.max(0, one.getFirst().data.monster().atk()));
                            ctx.banish(one.getFirst());
                        }))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.setCardCounter(ctx.source(), "cu_atk", ctx.costValue());
                            ctx.setCardCounter(ctx.source(), "cu_until", ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 2 : 1));
                        }).build(),
                EffectDefinition.builder("power", CONTINUOUS).scalingAura(Filters.self(), ctx -> {
                    int until = ctx.cardCounter(ctx.source(), "cu_until"), turn = ctx.state().turnNumber();
                    return turn < until || turn == until && ctx.state().phase() == Phase.DRAW ? ctx.cardCounter(ctx.source(), "cu_atk") : 0;
                }, ctx -> 0).build()));
        add(r, com.ygocraft.cards.mrl.MrlScripts.ritualSpell(72446038L, 84385264L));                  // Synthesis Spell
        add(r, com.ygocraft.cards.mrl.MrlScripts.ritualSpell(9845733L, 10789972L));                   // Emblem of the Awakening
        add(r, SimpleScript.of(46052429L, act().specialSummons()                                     // Advanced Ritual Art
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !ritualArtTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> rituals = ritualArtTargets(ctx);
                    if (rituals.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance ritual = ctx.select("ygocraft.select.ritual_monster", rituals, 1, 1).getFirst();
                    int level = ritual.data.monster().level();
                    List<CardInstance> pool = deckNormals(ctx), sent = List.of();
                    for (int attempt = 0; attempt < 8 && sent.stream().mapToInt(c -> c.data.monster().level()).sum() != level; attempt++)
                        sent = ctx.select("ygocraft.select.ritual_tributes", pool, 1, pool.size());
                    if (sent.stream().mapToInt(c -> c.data.monster().level()).sum() != level) sent = normalsSumming(ctx, level);
                    BattlePosition position = ctx.choosePosition(ritual);
                    sent.forEach(ctx::sendToGraveyard);
                    ctx.specialSummonProperly(ritual, ctx.controller(), position);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // ---------------------------------------------------------------- Neos
        add(r, neos(11502550L, "Neo-Spacian Air Hummingbird", EffectDefinition.builder("air", CONTINUOUS).scalingAura(Filters.self(),   // Air Neos
                ctx -> Math.max(0, foe(ctx).lifePoints() - me(ctx).lifePoints()), ctx -> 0).build()));
        add(r, neos(48996569L, "Neo-Spacian Grand Mole", EffectDefinition.builder("grand", IGNITION).oncePerTurn()                       // Grand Neos
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));
        add(r, neos(85507811L, "Neo-Spacian Glow Moss", EffectDefinition.builder("glow", IGNITION).oncePerTurn().destroysTargets()       // Glow Neos
                .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                .threatensMonsters().destroysSpellTraps(ctx -> ctx.targets().stream().anyMatch(c -> !c.data.isMonster()))
                .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    boolean monster = t.zone() == ZoneType.MONSTER_ZONE, spell = !monster && t.data.isSpell();
                    if (!ctx.destroy(t) || !up(ctx.source())) return;
                    int uid = ctx.source().uid;
                    if (monster) ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.uid == uid);
                    else if (spell) ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c.uid == uid);
                    else ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                }).build()));

        add(r, new SimpleScript(47274077L, List.of(                                                   // Neos Force
                com.ygocraft.cards.mrd.MrdScripts.equipActivation(Filters.faceUpMonster().and((ctx, c) -> Filters.hasName(c, "Elemental HERO Neos")), 800, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo((ctx, c) -> Filters.hasName(c, "Elemental HERO Neos")),
                EffectDefinition.builder("force", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone().isOnField()
                                && ctx.equippedMonster(ctx.source()) != null
                                && ctx.destroyedByBattleThisTurn(ctx.equippedMonster(ctx.source())).stream().anyMatch(c -> c.uid == d.uid()))
                        .resolve(ctx -> {
                            CardInstance holder = ctx.equippedMonster(ctx.source());
                            if (holder == null) return;
                            ctx.destroyedByBattleThisTurn(holder).stream().reduce((a, b) -> b)
                                    .ifPresent(c -> ctx.inflictDamage(ctx.opponent(), Math.max(0, c.data.monster().atk())));
                        }).build(),
                EffectDefinition.builder("home", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.source().zone().isOnField())
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner); }).build())));

        add(r, SimpleScript.of(47596607L, act().build(), EffectDefinition.builder("city", IGNITION).oncePerTurn().specialSummons()   // Skyscraper 2
                .condition(ctx -> ctx.source().isFaceUp() && me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && Filters.isArchetype(c, "Elemental HERO") && ctx.cardCounter(c, "destroyed_by_battle") == 1 && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));

        add(r, SimpleScript.of(74095602L, act().inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()     // Reflector Ray
                .condition(StonScriptsC::heroFusionLost)
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.recentEvents().stream().map(e -> lostHeroFusion(ctx, e))
                        .filter(c -> c != null).mapToInt(c -> c.data.monster().level()).findFirst().orElse(0))))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 300 * ctx.costValue())).build()));

        add(r, SimpleScript.of(10489311L, act().condition(ctx -> false).build(),                      // Hero Medal
                EffectDefinition.builder("medal", TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source())
                                && !ctx.wasFaceUpWhenItLeftTheField(ctx.source()) && ctx.destroyedBy(ctx.source()) == ctx.opponent())
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD) return;
                            ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner);
                            ctx.then();
                            ctx.draw(ctx.controller(), 1);
                        }).build()));
    }
}
