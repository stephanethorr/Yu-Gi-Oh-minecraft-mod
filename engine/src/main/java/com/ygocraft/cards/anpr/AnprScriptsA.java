package com.ygocraft.cards.anpr;

import com.ygocraft.cards.rgbt.RgbtScriptsF;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Ancient Prophecy, lot A : Immortels liés à la terre, Magies de Terrain, Psychiques. */
final class AnprScriptsA {
    private AnprScriptsA() {}

    private static final String COUNTER = "shown_counter";

    static void register(CardScriptRegistry r) {
        immortals(r);
        fields(r);
        others(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, EffectType.CONTINUOUS).restriction(kind, f); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static void immortal(CardScriptRegistry r, long id, EffectDefinition.Builder... more) {
        List<EffectDefinition> all = new ArrayList<>(RgbtScriptsF.immortal());
        for (EffectDefinition.Builder b : more) all.add(b.build());
        r.register(new SimpleScript(id, all));
    }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static void immortals(CardScriptRegistry r) {
        // Earthbound Immortal Cusillu — … If this card would be destroyed by battle, you can Tribute 1 other monster instead, and
        // if you do, halve your opponent's LP.
        immortal(r, 33537328L, rule("sacrifice", RestrictionKind.TRIBUTE_INSTEAD_IN_BATTLE, (ctx, c) -> true));

        // Earthbound Immortal Chacu Challhua — … Once per turn: You can inflict damage to your opponent equal to half this card's
        // DEF on the field. This card cannot attack during the turn you activate this effect. While this card is in Defense
        // Position, your opponent cannot conduct their Battle Phase.
        immortal(r, 69931927L,
                on("burn", EffectType.IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp() && ctx.source().attacksThisTurn() == 0)
                        .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber())))
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.inflictDamage(ctx.opponent(), ctx.effectiveDef(ctx.source()) / 2);
                        }),
                rule("still", RestrictionKind.NO_BATTLE_PHASE, (ctx, c) -> ctx.source().position().isDefense()
                        && ctx.state().turnPlayer() != ctx.controller()));

        // Revival of the Immortals — Target 1 "Earthbound Immortal" monster in your Graveyard; Special Summon it, but it cannot
        // declare an attack this turn, also your opponent takes no battle damage from attacks involving it.
        CardFilter mine = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller() && c.data.isMonster()
                && Filters.isArchetype(c, "Earthbound Immortal") && ctx.canBeSpecialSummoned(c);
        add(r, 39967326L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, mine))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    ctx.forbidAttackUntilTurn(t, ctx.state().turnNumber());
                    int incarnation = t.incarnation();
                    // « this turn » ne vaut que pour l'attaque : un Immortel ne peut de toute façon pas être attaqué
                    ctx.restrictUntilEndOfTurn(RestrictionKind.OPPONENT_TAKES_NO_DAMAGE_FROM,
                            (c2, c) -> c == t && c.incarnation() == incarnation, Integer.MAX_VALUE);
                }));
    }

    private static void fields(CardScriptRegistry r) {
        // Ancient Forest — When you activate this card, change any Defense Position monster(s) to face-up Attack Position. Flip
        // Effects are not activated at this time. If a monster attacks, destroy it at the end of that turn's Battle Phase.
        add(r, 87624166L,
                on("activate", EffectType.CARD_ACTIVATION).resolve(ctx -> {
                    for (CardInstance m : List.copyOf(ctx.state().monstersOnField()))
                        if (m.position().isDefense()) ctx.flipWithoutEffect(m, BattlePosition.FACE_UP_ATTACK);
                }),
                on("roots", EffectType.CONTINUOUS).threatensMonsters(MonsterThreat.ANY_MONSTER).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    CardInstance attacker = ctx.state().card(a.attackerUid()), self = ctx.source();
                    if (attacker == null) return;
                    int incarnation = attacker.incarnation(), forest = self.incarnation();
                    ctx.atEndOfBattlePhase(c2 -> {
                        if (up(self) && self.incarnation() == forest && !c2.effectsNegated(self)
                                && attacker.zone() == ZoneType.MONSTER_ZONE && attacker.incarnation() == incarnation) c2.destroy(attacker);
                    });
                }));

        // Future Visions — Each time a monster is Normal Summoned: Target that monster; banish it. During the next Standby Phase of
        // the player who controlled that monster: Return it to the field in face-up Attack Position.
        add(r, 87902575L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("foresee", EffectType.TRIGGER)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.Summoned s
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && ctx.recentEvents().stream()
                                .anyMatch(e -> e instanceof DuelEvent.Summoned s && s.uid() == c.uid
                                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t)) ctx.banishUntilStandbyInAttack(t, t.controller());
                        }));

        // Brain Research Lab — Once per turn, you can Normal Summon 1 Psychic-Type monster in addition to your Normal Summon or
        // Set. If successful, place 1 Psychic Counter on this card. You can also place 1 Psychic Counter on this card instead of
        // paying Life Points to activate any Psychic-Type monster's effect that you control. When this card is removed from the
        // field, the controller of this card takes 1000 damage for each Psychic Counter on it.
        CardFilter psychic = (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC;
        add(r, 85668449L,
                on("activate", EffectType.CARD_ACTIVATION),
                rule("summon", RestrictionKind.EXTRA_NORMAL_SUMMON, psychic),
                rule("mind", RestrictionKind.COUNTER_INSTEAD_OF_LP, psychic),
                on("burst", EffectType.TRIGGER).inflictsDamage(DamageThreat.CONTROLLER)
                        .when(TriggerWhen.by((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                        && m.from() == ZoneType.FIELD_ZONE && !m.to().isOnField()
                                        && ctx.previousCardCounter(ctx.source(), COUNTER) > 0,
                                (ctx, e) -> ctx.controllerWhenItLeftTheField(ctx.source())))
                        .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.setCostValue(ctx.previousCardCounter(ctx.source(), COUNTER))))
                        .resolve(ctx -> ctx.inflictDamage(ctx.controller(), 1000 * ctx.costValue())));

        // Pseudo Space — Once per turn: You can banish 1 Field Spell Card from your Graveyard; until the End Phase, this card's name
        // becomes that card's original name, and replace this effect with that card's original effects.
        add(r, 77584012L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("mimic", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.source().isFaceUp())
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.state().player(ctx.controller()).graveyard().stream()
                                        .filter(c -> c.data.isSpell() && c.data.spellType() == SpellType.FIELD && ctx.canBanishFromGraveyard()).toList(), 1,
                                (ctx, cards) -> {
                                    ctx.setCostValue(cards.getFirst().uid);
                                    ctx.banish(cards.getFirst());
                                }))
                        .resolve(ctx -> {
                            CardInstance of = ctx.state().card(ctx.costValue());
                            if (up(ctx.source()) && of != null) ctx.copyUntilEndPhase(ctx.source(), of);
                        }));
    }

    private static void others(CardScriptRegistry r) {
        // Divine Dragon Aquabizarre — Once per turn, you can Tribute 1 other face-up WATER monster and select 1 Continuous or Field
        // Spell Card in your Graveyard to return it to the top of your Deck.
        add(r, 67964209L, on("recover", EffectType.IGNITION).oncePerTurn()
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(m -> m != ctx.source() && m.isFaceUp() && ctx.hasAttribute(m, Attribute.WATER)).toList(), 1,
                        (ctx, cards) -> cards.forEach(ctx::tribute)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller() && c.data.isSpell()
                        && (c.data.spellType() == SpellType.CONTINUOUS || c.data.spellType() == SpellType.FIELD)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }));

        // Minefieldriller — When this face-up card you control leaves the field and is still in your possession: You can target 1
        // Field Spell Card in your Graveyard; add that target to your hand.
        add(r, 24419823L, on("drill", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                        && !m.to().isOnField() && m.to() != ZoneType.DECK && ctx.wasFaceUpWhenItLeftTheField(ctx.source())
                        && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                        && c.data.isSpell() && c.data.spellType() == SpellType.FIELD))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Genetic Woman — Once per turn, you can pay 1000 Life Points and select 1 of your removed from play Psychic-Type monsters.
        // Add it to your hand.
        add(r, 98147766L, on("recall", EffectType.IGNITION).oncePerTurn().cost(Cost.payLp(1000))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                        && c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Aegis of the Ocean Dragon Lord — Until the End Phase, face-up Level 3 or lower WATER monsters you control cannot be
        // destroyed by battle or by card effects.
        add(r, 7935043L, on("activate", EffectType.CARD_ACTIVATION).resolve(ctx -> {
            CardFilter small = (c2, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == c2.controller()
                    && c2.hasAttribute(c, Attribute.WATER) && c2.levelAtMost(c, 3);
            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, small);
            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, small);
        }));

        // Rekindling — Special Summon from your GY as many FIRE monsters as possible with 200 DEF, but banish them during the End
        // Phase of this turn.
        CardFilter ember = (ctx, c) -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE) && c.data.monster().def() == 200
                && ctx.canBeSpecialSummoned(c);
        add(r, 74845897L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                        && ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(c -> ember.test(ctx, c)))
                .resolve(ctx -> {
                    var me = ctx.state().player(ctx.controller());
                    List<CardInstance> found = me.graveyard().stream().filter(c -> ember.test(ctx, c)).toList();
                    int free = 0;
                    for (int z = 0; z < 5; z++) if (me.monsterZoneUsable(z)) free++;
                    int n = Math.min(found.size(), free);
                    if (n == 0) return;
                    List<CardInstance> chosen = found.size() == n ? found : ctx.select("ygocraft.select.special_summon", found, n, n);
                    List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < chosen.size(); i++) {
                        CardInstance c = chosen.get(i);
                        if (!ctx.specialSummon(c, ctx.controller(), positions.get(i))) continue;
                        int incarnation = c.incarnation();
                        ctx.atEndPhase(c2 -> { if (c.zone() == ZoneType.MONSTER_ZONE && c.incarnation() == incarnation) c2.banish(c); });
                    }
                }));

        // Psychic Soul — Tribute 1 Psychic-Type monster you control. Gain Life Points equal to the Level of the Tributed monster x 300.
        add(r, 33323657L, on("activate", EffectType.CARD_ACTIVATION).recoversLp(DamageThreat.CONTROLLER)
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(m -> ctx.race(m) == MonsterRace.PSYCHIC).toList(), 1,
                        (ctx, cards) -> {
                            ctx.setCostValue(cards.getFirst().isFaceUp() ? ctx.level(cards.getFirst()) : cards.getFirst().data.monster().level());
                            cards.forEach(ctx::tribute);
                        }))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 300 * ctx.costValue())));

        // Ancient Leaf — If you have 9000 or more Life Points, you can pay 2000 Life Points to draw 2 cards.
        add(r, 11830996L, on("activate", EffectType.CARD_ACTIVATION).drawsCards()
                .condition(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 9000)
                .cost(Cost.payLp(2000))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));
    }
}
