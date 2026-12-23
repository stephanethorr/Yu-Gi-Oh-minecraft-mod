package com.ygocraft.cards.special;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.cards.rds.RdsScriptsC;
import com.ygocraft.cards.rds.RdsScriptsE;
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
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Lot 10 : CP06, LODT Special Edition, Retro Pack, Premium Pack 2 (2008). */
final class SpecialScriptsLot10 {
    private SpecialScriptsLot10() {}

    private static final String EHERO = "Elemental HERO", KNOSPE = "Elemental HERO Knospe",
            ROSE = "Elemental HERO Poison Rose", TERRA = "Elemental HERO Terra Firma", VALHALLA = "Valhalla, Hall of the Fallen";
    /** Numéro de la carte Jeton « Clone Token ». */
    private static final long CLONE_TOKEN = 86871615L;

    static void register(CardScriptRegistry r) {
        classics(r);
        heroes(r);
        fairies(r);
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static EffectDefinition.Builder act() { return EffectDefinition.builder("activate", CARD_ACTIVATION); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter affected) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, affected);
    }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean onFieldFaceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean ehero(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, EHERO); }

    private static List<CardInstance> myEheroes(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ehero(c)).toList();
    }

    private static boolean myEndPhase(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.state().turnPlayer() == ctx.controller()
                && onFieldFaceUp(ctx.source());
    }

    private static boolean dealtBattleDamage(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent() && b.amount() > 0;
    }

    private static void summonOne(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty() || !room(ctx)) return;
        CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
    }

    private static List<CardInstance> named(EffectContext ctx, List<CardInstance> from, String name) {
        return from.stream().filter(c -> Filters.hasName(c, name)).toList();
    }

    private static void search(EffectContext ctx, List<CardInstance> found, boolean deck) {
        if (found.isEmpty()) return;
        CardInstance pick = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        boolean fromDeck = pick.zone() == ZoneType.DECK;
        ctx.returnToHand(pick);
        if (deck && fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    // ------------------------------------------------------------------ CP06, LODT Special Edition, Retro Pack

    private static void classics(CardScriptRegistry r) {
        // Rigorous Reaver — FLIP : chaque joueur défausse 1 carte. Détruit au combat : son vainqueur perd 500 ATK/DEF.
        r.register(new SimpleScript(39180960L, List.of(
                EffectDefinition.builder("flip", TRIGGER).makesDiscard().when(RdsScriptsC::flippedFaceUp)
                        .resolve(ctx -> {
                            List<CardInstance> chosen = new ArrayList<>();
                            for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                                List<CardInstance> hand = List.copyOf(ctx.state().player(p).hand());
                                if (!hand.isEmpty()) chosen.addAll(ctx.select(p, "ygocraft.select.discard_cost", hand, 1, 1));
                            }
                            chosen.forEach(ctx::discard);
                        }).build(),
                EffectDefinition.builder("curse", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                        .resolve(ctx -> Stream.of(0, 1).flatMap(p -> ctx.state().player(p).monsters().stream())
                                .filter(m -> ctx.destroyedByBattleThisTurn(m).stream().anyMatch(c -> c.uid == ctx.source().uid))
                                .toList().forEach(m -> ctx.modifyStats(m, -500, -500))).build())));

        // Call of Darkness — les monstres ramenés par Monster Reborn vont au Cimetière ; Monster Reborn ne s'active plus.
        r.register(new SimpleScript(78637313L, List.of(
                act().build(),
                rule("ban", RestrictionKind.CANNOT_BE_ACTIVATED, (ctx, c) -> Filters.hasName(c, "Monster Reborn")).build(),
                EffectDefinition.builder("reclaim", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!ctx.source().isFaceUp() || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return;
                    Stream.of(0, 1).flatMap(p -> ctx.state().player(p).monsters().stream())
                            .filter(m -> ctx.cardCounter(m, LobScripts.RESTORED_BY_REBORN) == 1)
                            .toList().forEach(ctx::sendToGraveyard);
                }).build())));

        // Kuraz the Light Monarch — Invoqué Normalement/Spécialement : détruit jusqu'à 2 cartes, leurs contrôleurs piochent.
        // Ne peut pas attaquer ce tour-là.
        r.register(new SimpleScript(57666212L, List.of(
                EffectDefinition.builder("arrival", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        ctx.setCardCounter(ctx.source(), "kuraz", ctx.state().turnNumber());
                }).build(),
                rule("still", RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, "kuraz") == ctx.state().turnNumber()).build(),
                EffectDefinition.builder("judge", TRIGGER).optional().destroysTargets().drawsCards()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> !ctx.targets().isEmpty())
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        .target(new Targeting(1, 2, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> {
                            List<CardInstance> targets = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            // la pioche (« can ») est demandée avant toute destruction
                            boolean[] wants = new boolean[2];
                            for (int p : new int[]{ctx.controller(), ctx.opponent()})
                                if (targets.stream().anyMatch(t -> t.controller() == p))
                                    wants[p] = ctx.chooseOption(p, "ygocraft.select.draw_one",
                                            List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0;
                            int[] destroyed = new int[2];
                            for (CardInstance t : targets) {
                                int p = t.controller();
                                if (ctx.destroy(t)) destroyed[p]++;
                            }
                            if (destroyed[0] + destroyed[1] == 0) return;
                            ctx.then();
                            for (int p = 0; p < 2; p++) if (wants[p] && destroyed[p] > 0) ctx.draw(p, destroyed[p]);
                        }).build())));

        // Soul Rope — votre monstre détruit par un effet : payez 1000 LP, Invoquez 1 monstre de Niveau 4 du Deck.
        r.register(SimpleScript.of(37383714L, act().specialSummons()
                .condition(ctx -> room(ctx) && !levelFour(ctx, me(ctx).deck()).isEmpty() && ctx.recentEvents().stream()
                        .anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && lostMonster(ctx, d.uid())))
                .cost(Cost.payLp(1000))
                .resolve(ctx -> {
                    summonOne(ctx, levelFour(ctx, me(ctx).deck()));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Blast Sphere — attaquée face verso : s'équipe à l'attaquant ; à la Standby Phase adverse, le détruit et brûle.
        r.register(new SimpleScript(26302522L, List.of(
                EffectDefinition.builder("cling", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid
                                && p.from() == BattlePosition.FACE_DOWN_DEFENSE && ctx.attackTarget() == ctx.source()
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                                && ctx.state().battleStep() == BattleStep.DAMAGE)
                        .resolve(ctx -> ctx.equipSelfTo(ctx.attacker())).build(),
                EffectDefinition.builder("boom", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.opponent() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE
                                && ctx.equippedMonster(ctx.source()) != null)
                        .resolve(ctx -> {
                            CardInstance m = ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE ? ctx.equippedMonster(ctx.source()) : null;
                            if (m == null) return;
                            int atk = ctx.effectiveAtk(m);
                            if (!ctx.destroy(m)) return;
                            ctx.then();
                            ctx.inflictDamage(ctx.opponent(), Math.max(0, atk));
                        }).build())));

        // Copycat — Invoqué : son ATK/DEF devient l'ATK/DEF d'origine d'un monstre adverse.
        r.register(SimpleScript.of(26376390L, EffectDefinition.builder("mimic", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || !onFieldFaceUp(ctx.source())) return;
                    int atk = Math.max(0, ctx.originalAtk(t)), def = Math.max(0, ctx.originalDef(t));
                    ctx.setOriginalAtk(ctx.source(), atk, null);
                    ctx.setOriginalDef(ctx.source(), def);
                }).build()));

        // Relieve Monster — à une attaque : reprenez 1 de vos monstres, Invoquez 1 monstre de Niveau 4 de votre main.
        r.register(SimpleScript.of(37507488L, act().specialSummons()
                .condition(MrdScripts::opponentJustAttacked)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                        && !relieved(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    List<CardInstance> options = relieved(ctx, t);
                    CardInstance pick = options.isEmpty() ? null : ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    BattlePosition pos = pick == null ? null : ctx.choosePosition(pick);
                    ctx.returnToHand(t);
                    if (pick == null) return;
                    ctx.then();
                    CardInstance now = ctx.state().card(pick.uid);
                    if (now != null && now.zone() == ZoneType.HAND) ctx.specialSummon(now, ctx.controller(), pos);
                }).build()));

        // Cloning — l'adversaire Invoque Normalement ou par Flip : créez un Jeton identique, qui disparaît avec lui.
        r.register(SimpleScript.of(86871614L, act().specialSummons()
                .condition(ctx -> room(ctx) && cloned(ctx) != null)
                .target(Targeting.exactly(1, (ctx, c) -> c == cloned(ctx)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || !room(ctx)) return;
                    CardData data = CardData.monster(CLONE_TOKEN, "Clone Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
                            ctx.attribute(t), ctx.race(t), t.data.monster().level(), Math.max(0, ctx.originalAtk(t)),
                            Math.max(0, ctx.originalDef(t))), "");
                    BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1
                            ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                    int uid = t.uid, life = t.incarnation();
                    if (!ctx.specialSummonToken(data, ctx.controller(), pos)) return;
                    CardInstance token = me(ctx).monsters().stream().filter(m -> m.isToken() && m.data.id() == CLONE_TOKEN)
                            .max(java.util.Comparator.comparingInt(m -> m.uid)).orElseThrow();
                    ctx.watchEvents(Integer.MAX_VALUE, (c2, e) -> {
                        if (token.zone() != ZoneType.MONSTER_ZONE) return true;
                        if (e instanceof DuelEvent.CardDestroyed d && d.uid() == uid) {
                            CardInstance gone = c2.state().card(uid);
                            if (gone != null && gone.zone() == ZoneType.GRAVEYARD) { c2.destroy(token); return true; }
                        }
                        CardInstance still = c2.state().card(uid);
                        return still == null || still.zone() == ZoneType.MONSTER_ZONE && still.incarnation() != life;
                    });
                }).build()));
    }

    private static List<CardInstance> levelFour(EffectContext ctx, List<CardInstance> from) {
        return from.stream().filter(c -> c.data.isMonster() && ctx.level(c) == 4 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean lostMonster(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && ctx.destroyedOnFieldThisTurn(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    /** Monstres de Niveau 4 invocables après le retour de {@code target} en main (lui compris). */
    private static List<CardInstance> relieved(EffectContext ctx, CardInstance target) {
        List<CardInstance> out = new ArrayList<>(me(ctx).hand().stream().filter(c -> c.data.isMonster() && c.data.monster().level() == 4
                && ctx.canBeSpecialSummonedWithout(c, target)).toList());
        if (!target.isToken() && target.owner == ctx.controller() && target.data.monster().level() == 4
                && !target.data.monster().frame().isExtraDeck() && ctx.canBeSpecialSummonedWithout(target, target)) out.add(target);
        return out;
    }

    private static CardInstance cloned(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents()) {
            if (!(e instanceof DuelEvent.Summoned s) || s.type() == SummonType.SPECIAL || s.player() != ctx.opponent()) continue;
            CardInstance c = ctx.state().card(s.uid());
            if (c != null && onFieldFaceUp(c) && c.data.monster().hasLevel()) return c;
        }
        return null;
    }

    // ------------------------------------------------------------------ Premium Pack 2 : Elemental HERO

    private static void heroes(CardScriptRegistry r) {
        r.register(SimpleScript.of(33951077L));                              // Super War-Lion : Monstre Rituel
        r.register(MrlScripts.ritualSpell(54539105L, 33951077L));           // War-Lion Ritual

        // Elemental HERO Woodsman — à votre Standby Phase : 1 « Polymerization » du Deck ou du Cimetière en main.
        r.register(SimpleScript.of(75434695L, EffectDefinition.builder("gather", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                        && ctx.state().turnPlayer() == ctx.controller() && onFieldFaceUp(ctx.source()))
                .condition(ctx -> !polymerizations(ctx).isEmpty())
                .resolve(ctx -> search(ctx, polymerizations(ctx), true)).build()));

        // Elemental HERO Knospe — +100 ATK / -100 DEF par dommage ; avec un autre Elemental HERO, intouchable et directe.
        CardFilter guarded = (ctx, c) -> c == ctx.source() && myEheroes(ctx).stream().anyMatch(m -> m != ctx.source());
        r.register(new SimpleScript(62107981L, List.of(
                EffectDefinition.builder("grow", CONTINUOUS).onEvent((ctx, e) -> {
                    if (dealtBattleDamage(ctx, e) && onFieldFaceUp(ctx.source())) ctx.modifyStats(ctx.source(), 100, -100);
                }).build(),
                rule("hidden", RestrictionKind.CANNOT_BE_ATTACKED, guarded).build(),
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, guarded).build())));

        // Elemental HERO Poison Rose — Invoquée par Rose Bud ; +200 ATK / -200 DEF ; seule cible possible des attaques.
        r.register(new SimpleScript(51085303L, List.of(
                EffectDefinition.builder("procedure", CONTINUOUS).cannotNormalSummon().build(),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("grow", CONTINUOUS).onEvent((ctx, e) -> {
                    if (dealtBattleDamage(ctx, e) && onFieldFaceUp(ctx.source())) ctx.modifyStats(ctx.source(), 200, -200);
                }).build(),
                rule("lure", RestrictionKind.MUST_BE_ATTACKED, Filters.self()).build())));

        // Elemental HERO Heat — +200 ATK par Elemental HERO que vous contrôlez.
        r.register(SimpleScript.of(98266377L, EffectDefinition.builder("scaling", CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> 200 * myEheroes(ctx).size(), ctx -> 0).build()));

        // Elemental HERO Lady Heat — End Phase : 200 dommages par Elemental HERO face recto.
        r.register(SimpleScript.of(95362816L, EffectDefinition.builder("burn", TRIGGER)
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT).when(SpecialScriptsLot10::myEndPhase)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 200 * myEheroes(ctx).size())).build()));

        // Elemental HERO Terra Firma — sacrifiez 1 autre Elemental HERO : gagne son ATK jusqu'à la End Phase.
        r.register(new SimpleScript(74711057L, List.of(
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("absorb", IGNITION)
                        .condition(ctx -> onFieldFaceUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> myEheroes(ctx).stream().filter(c -> c != ctx.source()).toList(), 1,
                                (ctx, one) -> {
                                    ctx.setCostValue(Math.max(0, ctx.effectiveAtk(one.getFirst())));
                                    one.forEach(ctx::tribute);
                                }))
                        .resolve(ctx -> {
                            if (onFieldFaceUp(ctx.source()))
                                ctx.modifyStatsUntil(ctx.source(), ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                        }).build())));

        // Elemental HERO Inferno — +1000 ATK contre un monstre EAU, pendant la Damage Step seulement.
        r.register(new SimpleScript(68745629L, List.of(
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("scaling", CONTINUOUS).scalingAura(Filters.self(), ctx -> {
                    CardInstance foe = ctx.attacker() == ctx.source() ? ctx.attackTarget()
                            : ctx.attackTarget() == ctx.source() ? ctx.attacker() : null;
                    return ctx.state().battleStep() == BattleStep.DAMAGE && foe != null && foe.isFaceUp()
                            && ctx.hasAttribute(foe, Attribute.WATER) ? 1000 : 0;
                }, ctx -> 0).build())));

        // Rose Bud — sacrifiez Knospe : Invoquez Poison Rose de la main ou du Deck.
        r.register(SimpleScript.of(25090294L, act().specialSummons()
                .condition(ctx -> !roses(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> named(ctx, me(ctx).monsters(), KNOSPE).stream()
                        .filter(CardInstance::isFaceUp).toList(), 1, (ctx, one) -> one.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    List<CardInstance> options = roses(ctx);
                    if (options.isEmpty() || !room(ctx)) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    boolean fromDeck = m.zone() == ZoneType.DECK;
                    ctx.specialSummonProperly(m, ctx.controller(), ctx.choosePosition(m));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // HERO's Bond — un « HERO » sur le Terrain : Invoquez 2 Elemental HERO de Niveau 4 ou moins de votre main.
        r.register(SimpleScript.of(76442616L, act().specialSummons()
                .condition(ctx -> me(ctx).monsters().size() <= 3 && smallHeroes(ctx).size() >= 2
                        && Stream.of(0, 1).flatMap(p -> ctx.state().player(p).monsters().stream())
                        .anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, "HERO")))
                .resolve(ctx -> {
                    List<CardInstance> options = smallHeroes(ctx);
                    if (options.size() < 2 || me(ctx).monsters().size() > 3) return;
                    List<CardInstance> two = ctx.select("ygocraft.select.special_summon", options, 2, 2);
                    List<BattlePosition> positions = two.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < 2; i++) ctx.specialSummon(two.get(i), ctx.controller(), positions.get(i));
                }).build()));

        // Terra Firma Gravity — les monstres adverses de Niveau 4 ou moins doivent attaquer Terra Firma.
        r.register(SimpleScript.of(26509612L, act()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent() && ctx.state().phase() == Phase.BATTLE
                        && !named(ctx, me(ctx).monsters().stream().filter(CardInstance::isFaceUp).toList(), TERRA).isEmpty())
                .resolve(ctx -> {
                    int opp = ctx.opponent(), self = ctx.controller();
                    CardFilter small = (c2, c) -> c.controller() == opp && onFieldFaceUp(c) && c2.level(c) <= 4;
                    ctx.restrictThisTurn(RestrictionKind.LURE, (c2, c) -> c.controller() == self && onFieldFaceUp(c)
                            && Filters.hasName(c, TERRA));
                    ctx.restrictThisTurn(RestrictionKind.LURED, small);
                    ctx.restrictThisTurn(RestrictionKind.MUST_ATTACK, small);
                }).build()));

        // Elemental HERO Voltic — dommages de combat : Invoquez 1 de vos Elemental HERO bannis.
        r.register(SimpleScript.of(9327502L, EffectDefinition.builder("recall", TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> dealtBattleDamage(ctx, e) && room(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                        && ehero(c) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));
    }

    private static List<CardInstance> polymerizations(EffectContext ctx) {
        return named(ctx, Stream.concat(me(ctx).deck().stream(), me(ctx).graveyard().stream()).toList(), "Polymerization");
    }

    private static List<CardInstance> roses(EffectContext ctx) {
        return named(ctx, Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream()).toList(), ROSE);
    }

    private static List<CardInstance> smallHeroes(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> ehero(c) && ctx.level(c) <= 4 && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ Premium Pack 2 : Fées et autres

    private static void fairies(CardScriptRegistry r) {
        // Carrierroid — une Magie/un Piège à vous va être ciblé et détruit : défaussez 1 carte, annulez et détruisez.
        r.register(SimpleScript.of(46848859L, EffectDefinition.builder("block", QUICK).destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp() && ctx.respondingTo() != null
                        && ctx.respondingTo().controller() == ctx.opponent() && ctx.destroysSpellTrapsOf(ctx.respondingTo())
                        && ctx.respondingTo().targetUids().stream().map(ctx.state()::card)
                        .anyMatch(c -> c != null && c.controller() == ctx.controller() && c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, one) -> one.forEach(ctx::discard)))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    ctx.negateActivation(link);
                    if (link.source().zone().isOnField()) ctx.destroy(link.source());
                }).build()));

        // Mezuki — bannissez-le du Cimetière : Invoquez 1 Zombie de votre Cimetière.
        r.register(SimpleScript.of(92826944L, EffectDefinition.builder("grave_raise", IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                .cost(Cost.of(EffectContext::canBanishFromGraveyard, ctx -> ctx.banish(ctx.source())))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                        && c != ctx.source() && c.data.isMonster() && ctx.race(c) == MonsterRace.ZOMBIE && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));

        // Evil Dragon Ananta — bannit TOUS vos Reptiles (Terrain et Cimetière) ; 600 par Reptile ; End Phase : détruit 1 carte.
        r.register(new SimpleScript(8400623L, List.of(
                EffectDefinition.builder("procedure", CONTINUOUS).banishingAtLeastProcedure(1,
                        (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.REPTILE).build(),
                rule("all", RestrictionKind.PROCEDURE_BANISHES_ALL_FIELD_AND_GRAVEYARD, Filters.self()).build(),
                RdsScriptsE.originalStatsSetBySummon("stats", ctx -> ctx.banishedForSummon(ctx.source()) > 0,
                        ctx -> 600 * ctx.banishedForSummon(ctx.source()), ctx -> 600 * ctx.banishedForSummon(ctx.source())),
                EffectDefinition.builder("devour", TRIGGER).when(SpecialScriptsLot10::myEndPhase)
                        .threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .resolve(ctx -> {
                            List<CardInstance> field = ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
                            if (!field.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", field, 1, 1).getFirst());
                        }).build())));

        // Athena — une autre Fée Invoquée : 600 dommages. Une fois par tour : une Fée au Cimetière, une autre en revient.
        r.register(new SimpleScript(48964966L, List.of(
                EffectDefinition.builder("praise", TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.uid() == ctx.source().uid || !onFieldFaceUp(ctx.source())) return false;
                            CardInstance c = ctx.state().card(s.uid());
                            return c != null && onFieldFaceUp(c) && ctx.race(c) == MonsterRace.FAIRY;
                        })
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 600)).build(),
                EffectDefinition.builder("exchange", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> onFieldFaceUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.FAIRY && !Filters.hasName(c, "Athena")).toList(),
                                1, (ctx, one) -> one.forEach(ctx::sendToGraveyard)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY && !Filters.hasName(c, "Athena")
                                && ctx.canBeSpecialSummoned(c)).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build())));

        // Hecatrice — défaussez-la : « Valhalla, Hall of the Fallen » du Deck en main.
        r.register(SimpleScript.of(74968065L, EffectDefinition.builder("call", IGNITION).fromHand()
                .condition(ctx -> !named(ctx, me(ctx).deck(), VALHALLA).isEmpty())
                .cost(Cost.of(ctx -> !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS), ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> search(ctx, named(ctx, me(ctx).deck(), VALHALLA), true)).build()));

        // Valhalla — une fois par tour, sans monstre : Invoquez 1 Fée de votre main.
        r.register(new SimpleScript(1353770L, List.of(
                act().build(),
                EffectDefinition.builder("hall", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && me(ctx).monsters().isEmpty() && !angels(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && me(ctx).monsters().isEmpty()) summonOne(ctx, angels(ctx));
                        }).build())));
    }

    private static List<CardInstance> angels(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY && ctx.canBeSpecialSummoned(c)).toList();
    }

}
