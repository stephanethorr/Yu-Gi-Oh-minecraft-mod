package com.ygocraft.cards.orcs;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.NoMaterials;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Order of Chaos, lot E. */
final class OrcsScriptsE {
    private OrcsScriptsE() {}

    static void register(CardScriptRegistry r) {
        // Gagaga Girl — Niveau d'un Gagaga Magician ; un Xyz fait seulement de « Gagaga » avec elle met à 0 l'ATK d'un monstre.
        r.register(SimpleScript.of(3606728L,
                on("copy", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && Filters.hasName(c, "Gagaga Magician")
                                && c.data.monster().hasLevel()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.setCardCounter(ctx.source(), com.ygocraft.engine.DuelEngine.LEVEL_FIXED_KEY, ctx.level(t));
                        }).build(),
                // shortcut: l'effet « gagné » est porté par le Matériel, il ne passe pas par les annulations visant le Xyz en chaîne.
                on("zero", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.XYZ
                                && ctx.source().zone() == ZoneType.OVERLAY && allGagaga(ctx, s.uid()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() != ctx.controller() && ctx.wasSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.setFinalAtk(t, 0);
                        }).build()));

        // Gogogo Giant — Invoqué Normalement : ranime un « Gogogo » en Défense et se met en Défense ; attaque puis Défense.
        r.register(SimpleScript.of(39695323L,
                on("call", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> normalSummoned(ctx, e))
                        .condition(ctx -> room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && c.data.name().contains("Gogogo")
                                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                            if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                on("rest", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                                && inAttack(ctx.source()) && ctx.source().attacksThisTurn() > 0)
                        .resolve(ctx -> defend(ctx)).build()));

        // ZW - Unicorn Spear — s'équipe depuis la main à Utopia Ray, +1900 ATK ; effet du monstre adverse annulé au combat.
        r.register(SimpleScript.of(76080032L,
                on("equip", EffectType.IGNITION).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().player(ctx.controller()).spellTraps().stream()
                                .noneMatch(c -> c.isFaceUp() && c.data.id() == ctx.source().data.id()))
                        .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && c.data.name().equals("Number C39: Utopia Ray")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.HAND && ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.equipFromHand(ctx.source(), t, 1900, 0);
                        }).build(),
                on("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_ON_FIELD, (ctx, c) -> false).build(),
                on("pierce", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() < 0) return;
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m == null) return;
                    int other = a.attackerUid() == m.uid ? a.targetUid() : a.targetUid() == m.uid ? a.attackerUid() : -1;
                    CardInstance o = other < 0 ? null : ctx.state().card(other);
                    if (o != null && o.controller() != m.controller()) ctx.negateEffectsThisBattlePhase(o);
                }).build()));

        // Photon Lizard — Sacrifiez-la : cherchez un « Photon » de Niveau 4 ou moins (une fois par tour).
        r.register(SimpleScript.of(38973775L, on("search", EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> !photons(ctx).isEmpty())
                .cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    var found = ctx.selectRevealed("ygocraft.select.add_to_hand", photons(ctx), 1, 1);
                    if (found.isEmpty()) return;
                    ctx.returnToHand(found.getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Photon Thrasher — Spéciale depuis la main sans monstre ; n'attaque pas avec un autre monstre.
        r.register(SimpleScript.of(65367484L,
                on("alone", EffectType.CONTINUOUS).procedure(new SummonProcedure(new NoMaterials(
                        ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()), false, 0, null, false, false, List.of(),
                        false, false, false)).build(),
                on("proper", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> c == ctx.source()).build(),
                on("lonely", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> c == ctx.source() && ctx.state().player(c.controller()).monsters().size() > 1).build()));

        // Photon Crusher — attaque puis passe en Défense à la fin de la Damage Step.
        r.register(SimpleScript.of(1362589L, on("rest", EffectType.TRIGGER).allowedInDamageStep()
                // seul le joueur du tour attaque : une attaque déjà faite ce tour désigne le combat en cours
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                        && ctx.state().turnPlayer() == ctx.controller() && ctx.source().attacksThisTurn() > 0 && inAttack(ctx.source()))
                .resolve(ctx -> defend(ctx)).build()));

        // Photon Leo — Invoqué Normalement : la main adverse est mélangée dans le Deck puis repiochée.
        r.register(SimpleScript.of(38757297L, on("tide", EffectType.TRIGGER).optional().drawsCards()
                .when((ctx, e) -> normalSummoned(ctx, e))
                .condition(ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                    hand.forEach(c -> ctx.shuffleIntoDeckOf(c, ctx.opponent()));
                    ctx.draw(ctx.opponent(), hand.size());
                }).build()));

        // Photon Circle — dommages de combat de ses propres combats divisés par deux.
        r.register(SimpleScript.of(64145892L, on("halo", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
            boolean mine = e instanceof DuelEvent.AttackDeclared a && (a.attackerUid() == ctx.source().uid || a.targetUid() == ctx.source().uid)
                    || e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && ctx.attackTarget() == ctx.source();
            if (mine) ctx.halveBattleDamage(ctx.controller());
        }).build()));

        // Wind-Up Rat — passe en Défense et ranime un « Wind-Up » (une fois tant qu'elle est face recto).
        r.register(SimpleScript.of(57962537L, on("wind", EffectType.IGNITION).specialSummons()
                .condition(ctx -> inAttack(ctx.source()) && room(ctx) && !ctx.usedWhileFaceUp("once"))
                .cost(Cost.of(ctx -> !ctx.usedWhileFaceUp("once"), ctx -> ctx.markUsedWhileFaceUp("once")))
                .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && windUp(c) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!inAttack(ctx.source())) return;
                    ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                    if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }).build()));

        // Wind-Up Honeybee — détruite au combat : Invoquez un « Wind-Up » de Niveau 4 ou moins depuis le Deck.
        r.register(SimpleScript.of(93451636L, on("hive", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && !bees(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = ctx.select("ygocraft.select.special_summon", bees(ctx), 1, 1);
                    if (found.isEmpty()) return;
                    BattlePosition pos = ctx.choosePosition(found.getFirst());
                    ctx.specialSummon(found.getFirst(), ctx.controller(), pos);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Twin Photon Lizard — Sacrifiez-la : ses deux Matériels reviennent du Cimetière.
        r.register(SimpleScript.of(29455728L, on("split", EffectType.IGNITION).specialSummons()
                .condition(ctx -> up(ctx.source()) && ctx.fusionMaterialsOf(ctx.source()).size() == 2
                        && java.util.stream.IntStream.range(0, 5).filter(ctx.state().player(ctx.controller())::monsterZoneUsable).count() >= 1)
                .cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).graveyard().stream()
                            .filter(c -> ctx.wasFusionMaterialOf(c, ctx.source()) && ctx.canBeSpecialSummoned(c)).toList();
                    var me = ctx.state().player(ctx.controller());
                    if (found.size() != 2
                            || java.util.stream.IntStream.range(0, 5).filter(me::monsterZoneUsable).count() < 2) return;
                    List<BattlePosition> positions = found.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < 2; i++) ctx.specialSummon(found.get(i), ctx.controller(), positions.get(i));
                }).build()));

        // Number C39: Utopia Ray — LP 1000 ou moins : détachez 1, +500 ATK pour elle et -1000 pour un monstre adverse.
        r.register(SimpleScript.of(56840427L, on("ray", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()) && lowLife(ctx) && !foes(ctx).isEmpty())
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    var found = lowLife(ctx) ? foes(ctx) : List.<CardInstance>of();
                    if (found.isEmpty()) return;
                    CardInstance t = ctx.select("ygocraft.select.lose_atk", found, 1, 1).getFirst();
                    if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 500, 0, EffectContext.Until.END_OF_TURN);
                    ctx.modifyStatsUntil(t, -1000, 0, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Number 96: Dark Mist — à la déclaration d'attaque qui l'implique : la moitié de l'ATK adverse passe à la sienne.
        r.register(SimpleScript.of(55727845L, on("mist", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && mistFoe(ctx) != null)
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    CardInstance o = mistFoe(ctx);
                    if (o == null) return;
                    int half = ctx.effectiveAtk(o) / 2;
                    ctx.modifyStats(o, -half, 0);
                    ctx.modifyStats(ctx.source(), half, 0);
                }).build()));

        // Wind-Up Carrier Zenmaity — Invoque un « Wind-Up » ; un « Wind-Up » détruit par effet revient en main.
        r.register(SimpleScript.of(81122844L,
                on("deploy", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx) && !squad(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            var found = squad(ctx);
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            BattlePosition pos = ctx.choosePosition(c);
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.specialSummon(c, ctx.controller(), pos);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("recover", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && recoverable(ctx, ctx.state().card(d.uid())))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> recoverable(ctx, c)
                                && ctx.triggerEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.uid() == c.uid)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }).build()));

        // Gagagabolt — vous contrôlez un « Gagaga » : détruisez 1 carte du Terrain.
        r.register(SimpleScript.of(17494901L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .destroysSpellTraps(ctx -> true)
                .condition(ctx -> gagagas(ctx) > 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Galaxy Storm — détruisez 1 Xyz face recto sans Matériel.
        r.register(SimpleScript.of(80887714L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .allowedInDamageStep()
                .target(Targeting.exactly(1, (ctx, c) -> emptyXyz(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && emptyXyz(ctx, t)) ctx.destroy(t);
                }).build()));

        // Weights & Zenmaisures — l'adversaire choisit 1 de 2 « Wind-Up » : l'autre prend son Niveau ; pioche possible.
        r.register(SimpleScript.of(42548470L, on("activate", EffectType.CARD_ACTIVATION).drawsCards()
                .target(Targeting.exactly(2, (ctx, c) -> mineUp(ctx, c) && windUp(c) && ctx.level(c) > 0)
                        .withSetRule((ctx, s) -> s.size() == 2 && ctx.level(s.get(0)) != ctx.level(s.get(1))))
                .resolve(ctx -> {
                    List<CardInstance> both = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && c.isFaceUp()).toList();
                    if (both.size() < 2) return;
                    CardInstance chosen = ctx.select(ctx.opponent(), "ygocraft.select.level_to_copy", both, 1, 1).getFirst();
                    CardInstance other = both.get(0) == chosen ? both.get(1) : both.get(0);
                    boolean draw = ctx.level(chosen) < ctx.level(other) && !ctx.state().player(ctx.controller()).deck().isEmpty()
                            && ctx.chooseOption(ctx.controller(), "ygocraft.select.draw_one",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0;
                    ctx.setLevelThisTurn(other, ctx.level(chosen));
                    if (draw) ctx.draw(ctx.controller(), 1);
                }).build()));

        // Galaxy Wave — chaque fois que vous Invoquez par Xyz : 500 dommages.
        r.register(SimpleScript.of(77098449L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("wave", EffectType.TRIGGER).inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.XYZ && s.player() == ctx.controller()
                                && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp())
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) ctx.inflictDamage(ctx.opponent(), 500); }).build()));

        // Gagagaguard — 2 « Gagaga » face recto : vos monstres sont indestructibles ce tour.
        r.register(SimpleScript.of(76972801L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> gagagas(ctx) >= 2)
                .resolve(ctx -> {
                    CardFilter mine = (c2, c) -> c.controller() == c2.controller() && c.zone() == ZoneType.MONSTER_ZONE;
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, mine);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, mine);
                }).build()));

        // Zenmailstrom — Sacrifiez un « Wind-Up » 1500+ : Invoquez-en un de la main, puis un du Deck de même ATK.
        r.register(SimpleScript.of(91422370L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !fromHand(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c.isFaceUp() && windUp(c) && ctx.effectiveAtk(c) >= 1500 && ctx.canBeTributed(c)).toList(), 1,
                        (ctx, l) -> ctx.tribute(l.getFirst())))
                .resolve(ctx -> {
                    var found = fromHand(ctx);
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon_hand", found, 1, 1).getFirst();
                    BattlePosition pos = ctx.choosePosition(c);
                    if (!ctx.specialSummon(c, ctx.controller(), pos)) return;
                    int atk = ctx.effectiveAtk(c);
                    ctx.andThen(next -> {
                        List<CardInstance> twins = next.state().player(next.controller()).deck().stream()
                                .filter(d -> d.data.isMonster() && windUp(d) && d.data.monster().atk() == atk && next.canBeSpecialSummoned(d)).toList();
                        if (twins.isEmpty() || !room(next)) return;
                        var t = next.select("ygocraft.select.special_summon", twins, 0, 1);
                        if (t.isEmpty()) return;
                        BattlePosition p = next.choosePosition(t.getFirst());
                        next.specialSummon(t.getFirst(), next.controller(), p);
                        next.shuffleDeck(next.controller());
                    });
                }).build()));

        // Wind-Up Shark — se Invoque quand un « Wind-Up » arrive ; change son Niveau de 1 (une fois par tour).
        r.register(SimpleScript.of(25484449L,
                on("surface", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.controller() && s.type() != SummonType.FLIP
                                && s.type() != SummonType.SET && ctx.source().zone() == ZoneType.HAND && ctx.state().card(s.uid()) != null
                                && windUp(ctx.state().card(s.uid())))
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.HAND || !room(ctx)) return;
                            BattlePosition pos = ctx.choosePosition(ctx.source());
                            ctx.specialSummon(ctx.source(), ctx.controller(), pos);
                        }).build(),
                level("level_up", 1),
                level("level_down", -1)));

        // Photon Trident — +700 ATK et perçant à un « Photon » ; ses dommages de combat permettent de détruire une Magie/un Piège.
        r.register(SimpleScript.of(51589188L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                        .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && c.data.name().contains("Photon")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int uid = t.uid, incarnation = t.incarnation();
                            ctx.modifyStatsUntil(t, 700, 0, EffectContext.Until.END_OF_TURN);
                            ctx.restrictThisTurn(RestrictionKind.PIERCING, (c2, c) -> c.uid == uid && c.incarnation() == incarnation);
                            ctx.setCardCounter(t, "trident" + ctx.source().uid, ctx.state().turnNumber());
                        }).build(),
                on("strike", EffectType.TRIGGER).optional().allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent()
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().card(d.sourceUid()) != null
                                && ctx.cardCounter(ctx.state().card(d.sourceUid()), "trident" + ctx.source().uid) == ctx.state().turnNumber())
                        .target(Targeting.exactly(1, (ctx, c) -> Filters.spellTrapOnField().test(ctx, c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Wind-Up Arsenal Zenmaioh — détachez 1 : détruisez 2 cartes Posées.
        r.register(SimpleScript.of(77334267L, on("arsenal", EffectType.IGNITION).oncePerTurn()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(2, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp()))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && !c.isFaceUp()).toList())).build()));
    }

    private static EffectDefinition level(String key, int delta) {
        return on(key, EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("level") && ctx.level(ctx.source()) + delta >= 1)
                .cost(Cost.of(ctx -> !ctx.usedThisTurn("level"), ctx -> ctx.markUsedThisTurn("level")))
                .resolve(ctx -> { if (up(ctx.source())) ctx.setLevelThisTurn(ctx.source(), ctx.level(ctx.source()) + delta); }).build();
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean inAttack(CardInstance c) { return up(c) && c.position().isAttack(); }

    private static boolean mineUp(EffectContext ctx, CardInstance c) { return up(c) && c.controller() == ctx.controller(); }

    private static boolean myGrave(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster();
    }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean windUp(CardInstance c) { return c.data.name().contains("Wind-Up"); }

    private static void defend(EffectContext ctx) {
        if (inAttack(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
    }

    private static boolean normalSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean allGagaga(EffectContext ctx, int xyzUid) {
        CardInstance x = ctx.state().card(xyzUid);
        return x != null && x.overlayUnits().contains(ctx.source()) && x.overlayUnits().stream().allMatch(u -> u.data.name().contains("Gagaga"));
    }

    private static long gagagas(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && c.data.name().contains("Gagaga")).count();
    }

    private static List<CardInstance> photons(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.name().contains("Photon") && ctx.levelAtMost(c, 4)).toList();
    }

    private static List<CardInstance> bees(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && windUp(c) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> squad(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>(me.hand());
        out.addAll(me.deck());
        out.removeIf(c -> !c.data.isMonster() || !windUp(c) || !ctx.canBeSpecialSummoned(c));
        return out;
    }

    private static List<CardInstance> fromHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && windUp(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean recoverable(EffectContext ctx, CardInstance c) {
        return c != null && up(ctx.source()) && myGrave(ctx, c) && windUp(c) && ctx.destroyedOnFieldThisTurn(c)
                && ctx.wasFaceUpWhenItLeftTheField(c);
    }

    private static boolean lowLife(EffectContext ctx) { return ctx.state().player(ctx.controller()).lifePoints() <= 1000; }

    private static List<CardInstance> foes(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList();
    }

    private static CardInstance mistFoe(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget(), me = ctx.source();
        CardInstance o = a == me ? t : t == me ? a : null;
        return up(me) && o != null && up(o) && o.controller() != me.controller() ? o : null;
    }

    private static boolean emptyXyz(EffectContext ctx, CardInstance c) {
        return up(c) && c.data.monster().isXyz() && ctx.overlayCount(c) == 0;
    }
}
