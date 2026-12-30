package com.ygocraft.cards.stbl;

import com.ygocraft.cards.drev.DrevScriptsE;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectContext.Until;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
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
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Starstrike Blast et Duel Terminal 4, lot E : Scrap, Naturia, Jurrac. */
public final class StblScriptsE {
    private StblScriptsE() {}

    static void register(CardScriptRegistry r) {
        scrap(r);
        naturia(r);
        jurrac(r);
        spells(r);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean scrap(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Scrap"); }

    private static boolean naturia(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Naturia"); }

    private static boolean jurrac(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Jurrac"); }

    private static boolean myUp(EffectContext ctx, CardInstance c) { return monsterUp(c) && c.controller() == ctx.controller(); }

    private static boolean controlsNaturia(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && naturia(c));
    }

    private static boolean opponentNormalSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    /** Monstres adverses du déclencheur (Invoqués Normalement, ou aussi Spécialement si {@code special}). */
    private static boolean justSummoned(EffectContext ctx, CardInstance c, boolean special) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() && ctx.triggerEvents().stream()
                .anyMatch(e -> e instanceof DuelEvent.Summoned s && s.uid() == c.uid && (special || opponentNormalSummoned(ctx, e)));
    }

    private static boolean destroyedToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    /** Un AUTRE monstre « Scrap » que vous contrôliez vient d'être détruit et envoyé au Cimetière. */
    private static boolean myScrapDestroyed(EffectContext ctx, DuelEvent e, String except) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || d.uid() == ctx.source().uid) return false;
        CardInstance c = ctx.state().card(d.uid());
        return c != null && c.zone() == ZoneType.GRAVEYARD && scrap(c) && !Filters.hasName(c, except)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    /** « Destroyed by your opponent's card and sent to the GY: select 1 non-Synchro "Scrap" monster; Special Summon it. » */
    public static EffectDefinition.Builder rise() {
        return on("rise", TRIGGER).specialSummons().allowedInDamageStep()
                .when((ctx, e) -> destroyedToGrave(ctx, e) && ctx.destroyedBy(ctx.source()) != ctx.source().owner
                        && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                .condition(StblScriptsE::room)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && scrap(c)
                        && c.data.monster().frame() != MonsterFrame.SYNCHRO && ctx.canBeSpecialSummoned(c)))
                .resolve(StblScriptsE::summonTarget);
    }

    private static void summonTarget(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (t != null && ctx.isStillValidTarget(t) && room(ctx) && ctx.canBeSpecialSummoned(t))
            ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
    }

    private static void summonSelf(EffectContext ctx) {
        CardInstance self = ctx.source();
        if ((self.zone() == ZoneType.GRAVEYARD || self.zone() == ZoneType.HAND) && room(ctx) && ctx.canBeSpecialSummoned(self))
            ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
    }

    // ------------------------------------------------------------------ Scrap

    private static void scrap(CardScriptRegistry r) {
        // Scrap Soldier (restriction de Matériel : MaterialRules)
        add(r, 65503206L, DrevScriptsE.brittle(), DrevScriptsE.recover("Scrap Soldier"));

        // Scrap Searcher
        add(r, 92901944L,
                on("search", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && myScrapDestroyed(ctx, e, "Scrap Searcher")
                                // « pendant que cette carte est au Cimetière » : pas détruite en même temps
                                && ctx.triggerEvents().stream().noneMatch(x -> x instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid))
                        .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(StblScriptsE::summonSelf),
                on("sweep", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .resolve(ctx -> ctx.destroyAll(me(ctx).monsters().stream().filter(c -> c.isFaceUp() && !scrap(c)).toList())));

        // Scrap Twin Dragon
        add(r, 50278554L,
                on("twin", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> ctx.targets().stream().anyMatch(c -> c.zone() != ZoneType.MONSTER_ZONE))
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(new Targeting(3, 3, (ctx, c) -> c.zone().isOnField())
                                .withSetRule((ctx, set) -> set.stream().filter(c -> c.controller() == ctx.controller()).count() == 1))
                        .resolve(ctx -> {
                            List<CardInstance> live = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            List<CardInstance> mine = live.stream().filter(c -> c.controller() == ctx.controller()).toList();
                            List<CardInstance> theirs = live.stream().filter(c -> c.controller() != ctx.controller()).toList();
                            DrevScriptsE.scrapDestroy(ctx, mine);
                            theirs.stream().filter(c -> c.zone().isOnField()).forEach(ctx::returnToHand);
                        }),
                rise());

        // Scrap Lube
        add(r, 22539270L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> room(ctx) && ctx.state().phase() != Phase.MAIN2)
                        .cost(Cost.of(ctx -> ctx.state().phase() != Phase.MAIN2, EffectContext::noBattlePhaseThisTurn))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && scrap(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !room(ctx) || !ctx.source().zone().isOnField()) return;
                            if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            ctx.negateEffects(t);
                            ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }),
                on("left", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField() && ctx.previousCardCounter(ctx.source(), "linked") > 0)
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.previousCardCounter(ctx.source(), "linked") - 1);
                            if (m != null && monsterUp(m)) DrevScriptsE.scrapDestroy(ctx, List.of(m));
                        }),
                on("gone", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && e instanceof DuelEvent.CardMoved m
                                && ctx.cardCounter(ctx.source(), "linked") == m.uid() + 1 && m.from() == ZoneType.MONSTER_ZONE && !m.to().isOnField())
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.destroy(ctx.source()); }));

        // Scrap Crash
        add(r, 5577649L, on("activate", CARD_ACTIVATION).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> myScrapDestroyed(ctx, e, "")))
                .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream()
                        .filter(c -> c != ctx.source() && c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE && c.isFaceUp()).toList())));

        // Scrap Mind Reader (restriction de Matériel : MaterialRules)
        add(r, 67038874L, on("grave_read", IGNITION).oncePerTurn().specialSummons().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().phase() == Phase.MAIN2)
                .target(Targeting.exactly(1, (ctx, c) -> myUp(ctx, c) && scrap(c) && !Filters.hasName(c, "Scrap Mind Reader")
                        && ctx.canBeSpecialSummonedWithout(ctx.source(), c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), self = ctx.source();
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t) || self.zone() != ZoneType.GRAVEYARD) return;
                    BattlePosition pos = ctx.choosePosition(self);
                    DrevScriptsE.scrapDestroy(ctx, List.of(t));
                    if (!t.zone().isOnField() && room(ctx) && ctx.specialSummon(self, ctx.controller(), pos)) ctx.banishWhenItLeaves(self);
                }));
    }

    // ------------------------------------------------------------------ Naturia

    private static List<CardInstance> naturiaDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> naturia(c) && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> cherries(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Naturia Cherries")
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList();
    }

    /** Activation d'un effet de Monstre à Effet (n'importe quel joueur). */
    private static boolean monsterEffect(EffectContext ctx, ChainLink l) {
        return l != null && l.effect().type() != CARD_ACTIVATION && l.source().data.isMonster() && ctx.isEffectMonster(l.source());
    }

    private static boolean spellTrapActivation(ChainLink l) {
        return l != null && l.effect().type() == CARD_ACTIVATION && (l.source().data.isSpell() || l.source().data.isTrap());
    }

    /** « You can send this face-up card you control to the GY » (coût). */
    private static Cost sendSelf() {
        return Cost.sending(Cost.of(ctx -> monsterUp(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source())));
    }

    private static void naturia(CardScriptRegistry r) {
        // Naturia Cherries
        add(r, 60668166L, on("seeds", TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> {
                    CardInstance s = ctx.source();
                    return e instanceof DuelEvent.CardMoved m && m.uid() == s.uid && m.from().isOnField() && s.zone() == ZoneType.GRAVEYARD
                            && m.to() == ZoneType.GRAVEYARD && s.owner == ctx.controller()
                            && (ctx.sentToGraveyardByOpponentThisTurn(s) || ctx.destroyedBy(s) != s.owner);
                })
                .condition(ctx -> room(ctx) && !cherries(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = cherries(ctx);
                    int free = 5 - me(ctx).monsters().size();
                    if (found.isEmpty() || free <= 0) return;
                    List<CardInstance> picks = ctx.select("ygocraft.select.special_summon", found, 1, Math.min(2, Math.min(free, found.size())));
                    picks.forEach(c -> ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Naturia Pumpkin
        add(r, 96653775L, on("grow", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .condition(ctx -> !foe(ctx).monsters().isEmpty() && room(ctx)
                        && me(ctx).hand().stream().anyMatch(c -> naturia(c) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    List<CardInstance> hand = me(ctx).hand().stream().filter(c -> naturia(c) && ctx.canBeSpecialSummoned(c)).toList();
                    if (hand.isEmpty() || !room(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", hand, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }));

        // Naturia Stag Beetle
        add(r, 23051413L, on("call", QUICK).oncePerTurn().specialSummons().allowedInDamageStep()
                .condition(ctx -> monsterUp(ctx.source()) && ctx.attacker() == ctx.source() && room(ctx)
                        && ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && naturia(c)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(StblScriptsE::summonTarget));

        // Naturia Butterfly
        add(r, 42110434L, on("wings", QUICK).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && MrdScripts.opponentJustAttacked(ctx) && !me(ctx).deck().isEmpty())
                .resolve(ctx -> {
                    if (me(ctx).deck().isEmpty()) return;
                    ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1);
                    ctx.negateAttack();
                }));

        // Naturia Ladybug
        add(r, 19605133L,
                on("rise", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && e instanceof DuelEvent.Summoned s
                                && s.player() == ctx.controller() && s.type() == SummonType.SYNCHRO
                                && ctx.state().card(s.uid()) != null && naturia(ctx.state().card(s.uid())))
                        .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(StblScriptsE::summonSelf),
                on("cheer", IGNITION)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.tributeSelf())
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && myUp(ctx, c) && naturia(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.modifyStatsUntil(t, 1000, 0, Until.END_OF_TURN);
                        }));

        // Naturia Strawberry
        add(r, 55099248L, on("ripen", TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> monsterUp(ctx.source()) && e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent())
                .target(Targeting.exactly(1, (ctx, c) -> justSummoned(ctx, c, true) && c.isFaceUp()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && monsterUp(ctx.source()))
                        ctx.modifyStatsUntil(ctx.source(), 100 * ctx.level(t), 0, Until.END_OF_TURN);
                }));

        // Naturia Landoise
        add(r, 43932460L, on("shell", QUICK).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> monsterUp(ctx.source()) && monsterEffect(ctx, ctx.respondingTo()))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> me(ctx).hand().stream().filter(ctx::isSpellCard).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.negateActivation(ctx.respondingTo()); }));

        // Naturia Stinkbug
        add(r, 25866285L, on("stink", QUICK)
                .condition(ctx -> monsterUp(ctx.source()) && MrdScripts.opponentJustAttacked(ctx) && ctx.attackTarget() != null
                        && myUp(ctx, ctx.attackTarget()) && naturia(ctx.attackTarget()))
                .cost(sendSelf())
                .resolve(ctx -> { ctx.negateAttack(); ctx.endBattlePhase(); }));

        // Naturia Mantis
        add(r, 51254980L, on("slice", TRIGGER).optional().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> monsterUp(ctx.source()) && opponentNormalSummoned(ctx, e))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).hand().stream().filter(StblScriptsE::naturia).toList(),
                        1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> ctx.destroyAll(ctx.triggerEvents().stream().filter(e -> opponentNormalSummoned(ctx, e))
                        .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                        .filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE).toList())));

        // Naturia Ragweed
        add(r, 87649699L, on("sneeze", TRIGGER).optional().canMissTiming().drawsCards()
                .when((ctx, e) -> monsterUp(ctx.source()) && e instanceof DuelEvent.CardDrawn d && d.player() == ctx.opponent()
                        && ctx.state().phase() != Phase.DRAW)
                .condition(ctx -> me(ctx).deck().size() >= 2)
                .cost(sendSelf())
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // Naturia White Oak
        add(r, 24644634L, on("acorns", QUICK).specialSummons().allowedInDamageStep()
                .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                        && ctx.respondingTo().targetUids().contains(ctx.source().uid)
                        && me(ctx).monsters().size() <= 4 && naturiaDeck(ctx).size() >= 2)
                .cost(sendSelf())
                .resolve(ctx -> {
                    List<CardInstance> found = naturiaDeck(ctx);
                    if (found.size() < 2 || me(ctx).monsters().size() > 3) return;
                    List<CardInstance> picks = ctx.select("ygocraft.select.special_summon", found, 2, 2);
                    List<BattlePosition> positions = picks.stream().map(ctx::choosePosition).toList();
                    int endTurn = ctx.state().turnPlayer() == ctx.controller() ? ctx.state().turnNumber() : ctx.state().turnNumber() + 1;
                    for (int i = 0; i < 2; i++) {
                        CardInstance c = picks.get(i);
                        if (!ctx.specialSummon(c, ctx.controller(), positions.get(i))) continue;
                        ctx.forbidAttackUntilTurn(c, Integer.MAX_VALUE);
                        ctx.destroyAtEndPhaseOfTurn(c, endTurn);
                    }
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Naturia Exterio
        add(r, 99916754L, on("seal", QUICK).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                .condition(ctx -> monsterUp(ctx.source()) && spellTrapActivation(ctx.respondingTo()))
                .cost(Cost.milling(1, Cost.choose("ygocraft.select.banish",
                        ctx -> ctx.canBanishFromGraveyard() && !me(ctx).deck().isEmpty() ? me(ctx).graveyard() : List.of(), 1,
                        (ctx, chosen) -> {
                            chosen.forEach(ctx::banish);
                            ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1);
                        })))
                .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.negateActivation(ctx.respondingTo()); }));
    }

    // ------------------------------------------------------------------ Jurrac

    private static boolean reviveJurrac(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && jurrac(c) && c.data.monster().levelAtMost(4)
                && !Filters.hasName(c, "Jurrac Aeolo") && ctx.canBeSpecialSummoned(c);
    }

    private static void jurrac(CardScriptRegistry r) {
        // Jurrac Dino
        add(r, 17948378L, on("feast", TRIGGER).optional().oncePerTurn().drawsCards()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null && p.timing() == null
                        && monsterUp(ctx.source())
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.owner == ctx.opponent()))
                .condition(ctx -> me(ctx).deck().size() >= 2)
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream().filter(StblScriptsE::jurrac).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // Jurrac Gallim
        add(r, 43332022L, on("revenge", TRIGGER).allowedInDamageStep().makesDiscard().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> destroyedToGrave(ctx, e) && ((DuelEvent.CardDestroyed) e).byBattle())
                .resolve(ctx -> {
                    List<CardInstance> killer = ctx.state().monstersOnField().stream()
                            .filter(m -> ctx.destroyedByBattleThisTurn(m).contains(ctx.source())).toList();
                    List<CardInstance> hand = foe(ctx).hand();
                    if (!hand.isEmpty()) {
                        List<CardInstance> paid = ctx.select(ctx.opponent(), "ygocraft.select.discard_to_negate", List.copyOf(hand), 0, 1);
                        if (!paid.isEmpty()) { ctx.discard(paid.getFirst()); return; }
                    }
                    ctx.destroyAll(killer);
                }));

        // Jurrac Aeolo
        add(r, 80727721L, on("wind", IGNITION).specialSummons()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.tributeSelf())
                .target(Targeting.exactly(1, StblScriptsE::reviveJurrac))
                .resolve(StblScriptsE::summonTarget));

        // Jurrac Herra
        add(r, 16111820L, on("herra", TRIGGER).optional().fromHand().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || d.uid() == ctx.source().uid) return false;
                    if (ctx.source().zone() != ZoneType.HAND && ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && c.zone() == ZoneType.GRAVEYARD && jurrac(c) && !Filters.hasName(c, "Jurrac Herra")
                            && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                            && ctx.battleDestructionPosition(c) != null && !ctx.battleDestructionPosition(c).isAttack();
                })
                .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(StblScriptsE::summonSelf));

        // Jurrac Meteor
        add(r, 17548456L, on("impact", TRIGGER).allowedInDamageStep().specialSummons()
                .threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                .resolve(ctx -> {
                    ctx.destroyAll(ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList());
                    ctx.andThen(next -> {
                        List<CardInstance> tuners = me(next).graveyard().stream()
                                .filter(c -> c.data.isMonster() && c.data.monster().isTuner() && next.canBeSpecialSummoned(c)).toList();
                        if (tuners.isEmpty() || !room(next)) return;
                        List<CardInstance> pick = next.select("ygocraft.select.special_summon", tuners, 0, 1);
                        if (!pick.isEmpty()) next.specialSummon(pick.getFirst(), next.controller(), next.choosePosition(pick.getFirst()));
                    });
                }));
    }

    // ------------------------------------------------------------------ Magies, Pièges, divers

    private static void spells(CardScriptRegistry r) {
        // Barkion's Bark
        add(r, 11813722L, on("activate", CARD_ACTIVATION)
                .condition(StblScriptsE::controlsNaturia)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED,
                        (x, c) -> c.data.isTrap() && c.controller() != x.controller())));

        // Leodrake's Mane
        add(r, 57201737L, on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> myUp(ctx, c) && naturia(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    int life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, c) -> c == t && c.incarnation() == life);
                    ctx.setFinalAtkThisTurn(t, 3000);
                }));

        // Exterio's Fang
        add(r, 68456353L, on("activate", CARD_ACTIVATION).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                .condition(ctx -> controlsNaturia(ctx) && me(ctx).hand().stream().anyMatch(c -> c != ctx.source())
                        && spellTrapActivation(ctx.respondingTo()) && ctx.respondingTo().controller() == ctx.opponent())
                .resolve(ctx -> {
                    List<CardInstance> hand = me(ctx).hand();
                    CardInstance sent = hand.isEmpty() ? null : ctx.select("ygocraft.select.send_to_graveyard", List.copyOf(hand), 1, 1).getFirst();
                    ctx.negateActivation(ctx.respondingTo());
                    if (sent != null) ctx.sendToGraveyard(sent);
                }));

        // Cursed Bill
        r.register(new SimpleScript(46967601L, List.of(
                MrdScripts.equipActivation(Filters.faceUpMonster(), 0, 0),
                on("host", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.source().zone().isOnField() ? ctx.equippedMonster(ctx.source()) : null;
                    if (m != null) ctx.setCardCounter(ctx.source(), "host", m.uid + 1);
                }).build(),
                on("bill", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.BOTH)
                        .when((ctx, e) -> {
                            CardInstance s = ctx.source();
                            if (!(e instanceof DuelEvent.CardMoved m) || m.uid() != s.uid || !m.from().isOnField()
                                    || s.zone() != ZoneType.GRAVEYARD) return false;
                            // le monstre équipé a été détruit dans le même temps (l'Équipement part ensuite par la règle)
                            CardInstance host = ctx.state().card(ctx.previousCardCounter(s, "host") - 1);
                            return host != null && ctx.triggerEvents().stream()
                                    .anyMatch(x -> x instanceof DuelEvent.CardDestroyed d && d.uid() == host.uid);
                        })
                        .resolve(ctx -> {
                            CardInstance host = ctx.state().card(ctx.previousCardCounter(ctx.source(), "host") - 1);
                            if (host != null) ctx.inflictDamage(ctx.controllerWhenItLeftTheField(host), Math.max(0, host.data.monster().def()));
                        }).build())));

        // Swift Scarecrow
        add(r, 18964575L, on("scare", QUICK).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && MrdScripts.opponentJustAttacked(ctx) && ctx.attackTarget() == null)
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND && !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS),
                        ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> { ctx.negateAttack(); ctx.endBattlePhase(); }));

        // Heat Wave
        add(r, 45141013L, on("activate", CARD_ACTIVATION)
                .condition(EffectContext::atStartOfMainPhase1)
                .resolve(ctx -> {
                    CardFilter effect = (x, c) -> c.data.isMonster() && x.isEffectMonster(c);
                    int last = ctx.state().turnNumber() + 1;
                    ctx.restrictUntilEndOfTurn(RestrictionKind.NO_NORMAL_SUMMON, effect, last);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED, effect, last);
                }));

        // White Elephant's Gift
        add(r, 18756904L, on("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> me(ctx).deck().size() >= 2)
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> me(ctx).monsters().stream().filter(c -> c.isFaceUp() && !ctx.isEffectMonster(c)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));
    }
}
