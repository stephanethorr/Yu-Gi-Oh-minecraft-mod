package com.ygocraft.cards.lodt;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.lodt.LodtScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/**
 * LODT, lot A : Arcana Force. Le résultat de la pièce est le compteur « coin » (1 = Face, 2 = Pile) ; Arcana Call change
 * « form » (identifiant du monstre dont l'effet est repris) : chaque Arcana porte donc tous les effets de pièce, chacun
 * gardé par la forme courante.
 */
final class LodtScriptsA {
    private LodtScriptsA() {}

    static final long FOOL = 62892347L, MAGICIAN = 8396952L, EMPRESS = 35781051L, EMPEROR = 61175706L, LOVERS = 97574404L,
            CHARIOT = 34568403L, TEMPERANCE = 60953118L, MOON = 97452817L, WORLD = 23846921L, DARK_RULER = 69831560L;

    static final CardData MOON_TOKEN = CardData.monster(97452818L, "Moon Token", new MonsterData(MonsterFrame.NORMAL,
            Set.of(), Attribute.LIGHT, MonsterRace.FAIRY, 1, 0, 0), "");

    static final String COIN = "coin", FORM = "form", BARRIER_OFF = "barrier_off";

    static boolean arcana(CardInstance c) { return c.data.name().startsWith("Arcana Force"); }

    private static long form(EffectContext ctx, CardInstance c) {
        int f = ctx.cardCounter(c, FORM);
        return f == 0 ? c.data.id() : f;
    }

    private static boolean on(EffectContext ctx, long id, boolean heads) {
        CardInstance s = ctx.source();
        return up(s) && s.zone() == ZoneType.MONSTER_ZONE && form(ctx, s) == id && ctx.cardCounter(s, COIN) == (heads ? 1 : 2);
    }

    /** Light Barrier face recto et active chez ce joueur. */
    private static boolean barrier(EffectContext ctx) {
        CardInstance f = me(ctx).fieldZone();
        return f != null && f.isFaceUp() && f.data.id() == 73206827L && ctx.cardCounter(f, BARRIER_OFF) == 0 && !ctx.effectsNegated(f);
    }

    /** Lancer d'un Arcana Force : choisi avec Light Barrier, sinon une pièce. */
    static boolean heads(EffectContext ctx) {
        return barrier(ctx)
                ? ctx.chooseOption(ctx.controller(), "ygocraft.select.arcana_coin",
                        List.of("ygocraft.option.heads", "ygocraft.option.tails")) == 0
                : ctx.tossCoin();
    }

    private static EffectDefinition toss(long id) {
        return EffectDefinition.builder("arcana_toss", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                .condition(ctx -> up(ctx.source()))
                .resolve(ctx -> {
                    if (!up(ctx.source())) return;
                    boolean heads = heads(ctx);
                    ctx.setCardCounter(ctx.source(), COIN, heads ? 1 : 2);
                    if (!heads && id == CHARIOT) ctx.giveControl(ctx.source(), ctx.opponent());
                }).build();
    }

    private static boolean opponentSummonedOrSet(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.MonsterSet s && s.player() == ctx.opponent()
                || e instanceof DuelEvent.Summoned m && m.player() == ctx.opponent()
                && (m.type() == SummonType.NORMAL || m.type() == SummonType.TRIBUTE);
    }

    private static List<CardInstance> handArcana(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && arcana(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static EffectDefinition.Builder observer(String key, long id, boolean heads, EventListener l) {
        return EffectDefinition.builder(key, CONTINUOUS).onEvent(new EventListener() {
            public void on(EffectContext ctx, DuelEvent e) { if (LodtScriptsA.on(ctx, id, heads)) l.on(ctx, e); }
        });
    }

    /** Tous les effets de pièce, chacun gardé par la forme courante. */
    private static List<EffectDefinition> coinEffects() {
        List<EffectDefinition> out = new ArrayList<>();
        // 0 - The Fool : annule et détruit les effets (les siens / ceux de l'adversaire) qui ciblent la carte.
        out.add(rule("fool_h", RestrictionKind.NEGATE_OWN_EFFECTS_TARGETING, (ctx, c) -> c == ctx.source() && on(ctx, FOOL, true)));
        out.add(rule("fool_t", RestrictionKind.NEGATE_OPPONENT_EFFECTS_TARGETING, (ctx, c) -> c == ctx.source() && on(ctx, FOOL, false)));
        // I - The Magician : quand une Magie est activée, ATK d'origine doublée / l'adversaire gagne 500.
        out.add(observer("mag_h", MAGICIAN, true, (ctx, e) -> {
            if (e instanceof DuelEvent.ChainLinkAdded a && ctx.isSpellCardActivation(a))
                ctx.setFinalAtkThisTurn(ctx.source(), ctx.source().data.monster().atk() * 2);
        }).build());
        out.add(observer("mag_t", MAGICIAN, false, (ctx, e) -> {
            if (e instanceof DuelEvent.ChainLinkAdded a && ctx.isSpellCardActivation(a)) ctx.gainLifePoints(ctx.opponent(), 500);
        }).build());
        // III - The Empress
        out.add(EffectDefinition.builder("empress_h", TRIGGER).optional().specialSummons()
                .when(LodtScriptsA::opponentSummonedOrSet)
                .condition(ctx -> on(ctx, EMPRESS, true) && me(ctx).freeMonsterZone() >= 0 && !handArcana(ctx).isEmpty())
                .resolve(ctx -> {
                    if (me(ctx).freeMonsterZone() < 0 || handArcana(ctx).isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", handArcana(ctx), 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }).build());
        out.add(EffectDefinition.builder("empress_t", TRIGGER).makesDiscard()
                .when(LodtScriptsA::opponentSummonedOrSet)
                .condition(ctx -> on(ctx, EMPRESS, false) && !me(ctx).hand().isEmpty())
                .resolve(ctx -> {
                    if (!me(ctx).hand().isEmpty())
                        ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", List.copyOf(me(ctx).hand()), 1, 1).getFirst());
                }).build());
        // IV - The Emperor
        out.add(EffectDefinition.builder("emperor_h", CONTINUOUS).aura(new StatAura(
                (ctx, c) -> on(ctx, EMPEROR, true) && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && c.controller() == ctx.controller() && arcana(c), 500, 0)).build());
        out.add(EffectDefinition.builder("emperor_t", CONTINUOUS).aura(new StatAura(
                (ctx, c) -> on(ctx, EMPEROR, false) && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && c.controller() == ctx.controller() && arcana(c), -500, 0)).build());
        // VI - The Lovers
        out.add(rule("lovers_h", RestrictionKind.DOUBLE_TRIBUTE, (ctx, c) -> on(ctx, LOVERS, true) && arcana(c)));
        out.add(rule("lovers_t", RestrictionKind.CONTROLLER_CANNOT_TRIBUTE_SUMMON, (ctx, c) -> on(ctx, LOVERS, false) && arcana(c)));
        // VII - The Chariot (Pile : le contrôle passe à l'adversaire, fait à la résolution du lancer)
        out.add(EffectDefinition.builder("chariot_h", TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()))
                .condition(ctx -> on(ctx, CHARIOT, true) && me(ctx).freeMonsterZone() >= 0 && !victims(ctx).isEmpty())
                .resolve(ctx -> {
                    if (me(ctx).freeMonsterZone() < 0 || victims(ctx).isEmpty()) return;
                    CardInstance c = victims(ctx).getLast();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }).build());
        // XIV - Temperance : dommages de combat divisés par 2.
        out.add(observer("temp_h", TEMPERANCE, true, (ctx, e) -> {
            if (e instanceof DuelEvent.AttackDeclared) ctx.halveBattleDamage(ctx.controller());
        }).build());
        out.add(observer("temp_t", TEMPERANCE, false, (ctx, e) -> {
            if (e instanceof DuelEvent.AttackDeclared) ctx.halveBattleDamage(ctx.opponent());
        }).build());
        // XVIII - The Moon
        out.add(EffectDefinition.builder("moon_h", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                .condition(ctx -> on(ctx, MOON, true) && me(ctx).freeMonsterZone() >= 0)
                .resolve(ctx -> ctx.specialSummonToken(MOON_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)).build());
        out.add(EffectDefinition.builder("moon_t", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.state().turnPlayer() == ctx.controller())
                .condition(ctx -> on(ctx, MOON, false) && ctx.controlCanChange())
                .resolve(ctx -> {
                    if (me(ctx).monsters().isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.give_control", List.copyOf(me(ctx).monsters()), 1, 1).getFirst();
                    ctx.giveControl(c, ctx.opponent());
                }).build());
        // XXI - The World
        out.add(EffectDefinition.builder("world_h", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.state().turnPlayer() == ctx.controller())
                .condition(ctx -> on(ctx, WORLD, true))
                .cost(Cost.choose("ygocraft.select.send_cost", ctx -> List.copyOf(me(ctx).monsters()), 2,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .resolve(ctx -> ctx.skipNextTurn(ctx.opponent())).build());
        out.add(EffectDefinition.builder("world_t", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.DRAW && ctx.state().turnPlayer() == ctx.opponent())
                .condition(ctx -> on(ctx, WORLD, false) && !foe(ctx).graveyard().isEmpty())
                .resolve(ctx -> { if (!foe(ctx).graveyard().isEmpty()) ctx.returnToHand(foe(ctx).graveyard().getLast()); }).build());
        // EX - The Dark Ruler : 2 attaques (puis Défense figée) ; détruite, tout le Terrain est détruit.
        out.add(rule("ruler_h", RestrictionKind.SECOND_ATTACK, (ctx, c) -> c == ctx.source() && on(ctx, DARK_RULER, true)));
        out.add(observer("ruler_watch", DARK_RULER, true, (ctx, e) -> {
            if (!(e instanceof DuelEvent.AttackDeclared a) || a.attackerUid() != ctx.source().uid) return;
            int turn = ctx.state().turnNumber();
            int last = ctx.cardCounter(ctx.source(), "ruler_attacked");
            ctx.setCardCounter(ctx.source(), "ruler_attacked", turn);
            if (last != turn) return;
            CardInstance self = ctx.source();
            ctx.atEndOfBattlePhase(c -> {
                if (self.zone() != ZoneType.MONSTER_ZONE || !self.isFaceUp()) return;
                c.changePosition(self, BattlePosition.FACE_UP_DEFENSE);
                c.lockPositionUntilTurn(self, turn + 2);
            });
        }).build());
        out.add(EffectDefinition.builder("ruler_t", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                .condition(ctx -> ctx.previousCardCounter(ctx.source(), COIN) == 2
                        && (ctx.previousCardCounter(ctx.source(), FORM) == 0 ? ctx.source().data.id() : ctx.previousCardCounter(ctx.source(), FORM)) == DARK_RULER)
                .resolve(ctx -> ctx.destroyAll(ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList())).build());
        return out;
    }

    /** La victime au combat {@code uid} d'un monstre « Arcana Force » de ce joueur (vide sinon). */
    private static List<CardInstance> gainVictim(EffectContext ctx, int uid) {
        return me(ctx).monsters().stream().filter(LodtScriptsA::arcana)
                .flatMap(m -> ctx.destroyedByBattleThisTurn(m).stream()).filter(v -> v.uid == uid && v.owner == ctx.opponent()).toList();
    }

    private static List<CardInstance> victims(EffectContext ctx) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                .filter(c -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent() && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static SimpleScript script(CardScriptRegistry r, long id, EffectDefinition... own) {
        List<EffectDefinition> all = new ArrayList<>();
        all.add(toss(id));
        all.addAll(List.of(own));
        all.addAll(coinEffects());
        SimpleScript s = new SimpleScript(id, all);
        add(r, s.threatensMonsters("ruler_t", com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER)
                .destroysSpellTraps("ruler_t", ctx -> true));
        return s;
    }

    static void register(CardScriptRegistry r) {
        // Arcana Force 0 - The Fool : indestructible au combat, ne passe pas en Défense hors effet.
        script(r, FOOL, rule("fool_battle", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                rule("fool_position", RestrictionKind.CANNOT_CHANGE_POSITION, (ctx, c) -> c == ctx.source() && c.position() == BattlePosition.FACE_UP_ATTACK));
        for (long id : new long[]{MAGICIAN, EMPRESS, EMPEROR, LOVERS, CHARIOT, MOON, WORLD}) script(r, id);
        // XIV - Temperance : depuis la main, pendant le calcul, aucun dommage de combat.
        script(r, TEMPERANCE, EffectDefinition.builder("temperance_hand", QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.attacker() != null && ctx.damageNotYetCalculated()
                        && ctx.expectedBattleDamage(ctx.controller()) > 0)
                .cost(Cost.of(ctx -> !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS), ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> ctx.preventBattleDamage(ctx.controller())).build());
        // EX - The Dark Ruler : Invocation Spéciale en envoyant 3 monstres.
        CardFilter mine = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller();
        script(r, DARK_RULER, EffectDefinition.builder("procedure", CONTINUOUS).sendingEachProcedure(mine, mine, mine).build(),
                rule("proper", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()));

        // Light Barrier : à votre Standby Phase, Pile annule ses effets jusqu'à la suivante ; choix de la pièce (voir toss) et LP.
        add(r, SimpleScript.of(73206827L, act().build(),
                EffectDefinition.builder("barrier_toss", TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()))
                        .condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.setCardCounter(ctx.source(), BARRIER_OFF, ctx.tossCoin() ? 0 : 1); }).build(),
                EffectDefinition.builder("barrier_gain", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && !gainVictim(ctx, d.uid()).isEmpty())
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), BARRIER_OFF) == 0)
                        .cost(Cost.of(com.ygocraft.engine.effect.EffectParts.Condition.ALWAYS, ctx -> {
                            for (DuelEvent e : ctx.recentEvents())
                                if (e instanceof DuelEvent.CardDestroyed d && d.byBattle() && !gainVictim(ctx, d.uid()).isEmpty()) ctx.setCostValue(d.uid());
                        }))
                        .resolve(ctx -> {
                            CardInstance v = ctx.state().card(ctx.costValue());
                            if (v != null) ctx.gainLifePoints(ctx.controller(), v.data.monster().atk());
                        }).build())
                .recoversLp("barrier_gain", com.ygocraft.engine.effect.EffectParts.DamageThreat.CONTROLLER));

        CardFilter myArcana = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller() && arcana(c);
        // Reversal of Fate : l'effet de pièce devient celui de l'autre face.
        add(r, SimpleScript.of(36690018L, act()
                .target(Targeting.exactly(1, myArcana.and((ctx, c) -> ctx.cardCounter(c, COIN) != 0)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.setCardCounter(t, COIN, 3 - ctx.cardCounter(t, COIN));
                }).build()));
        // Arcana Call : jusqu'à la End Phase, l'effet du monstre ciblé devient celui du monstre banni.
        CardFilter graveArcana = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && arcana(c);
        add(r, SimpleScript.of(99189322L, act()
                .target(Targeting.oneEach(myArcana, graveArcana))
                .resolve(ctx -> {
                    CardInstance field = null, grave = null;
                    for (CardInstance c : ctx.targets()) if (ctx.isStillValidTarget(c))
                        if (c.zone() == ZoneType.MONSTER_ZONE) field = c; else grave = c;
                    if (field == null || grave == null) return;
                    int id = (int) grave.data.id();
                    ctx.banish(grave);
                    ctx.setCardCounter(field, FORM, id);
                    CardInstance f = field;
                    ctx.atEndPhase(c -> { if (f.zone() == ZoneType.MONSTER_ZONE) c.setCardCounter(f, FORM, 0); });
                }).build()));
    }
}
