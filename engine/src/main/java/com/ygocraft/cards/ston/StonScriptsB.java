package com.ygocraft.cards.ston;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.cards.ston.StonScripts.*;
import static com.ygocraft.engine.effect.EffectContext.A_COUNTER;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** STON, lot B : « Dark World », Neo-Spacians, voleurs de contrôle, « Esprits » reptiles, sages. */
final class StonScriptsB {
    private StonScriptsB() {}

    private static boolean byBattleToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static EffectDefinition.Builder discardedByEffect(String key) {
        return EffectDefinition.builder(key, TRIGGER).when((ctx, e) -> e instanceof DuelEvent.SentByEffect s
                && s.uid() == ctx.source().uid && s.from() == ZoneType.HAND && ctx.source().zone() == ZoneType.GRAVEYARD);
    }

    /** « You can discard this card, then target 1 <X>-Type monster your opponent controls; take control until the End Phase. » */
    private static SimpleScript puppeteer(long id, MonsterRace a, MonsterRace b) {
        return SimpleScript.of(id, EffectDefinition.builder("steal", IGNITION).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.controlCanChange() && me(ctx).freeMonsterZone() >= 0)
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())
                        .and((ctx, c) -> ctx.race(c) == a || ctx.race(c) == b)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.takeControl(t, EffectContext.Until.END_OF_TURN);
                }).build());
    }

    /** « When destroyed by battle and sent to the GY, destroy all face-down and non-X monsters. » */
    private static SimpleScript spirit(long id, Attribute keep) {
        return SimpleScript.of(id, EffectDefinition.builder("purge", TRIGGER).threatensMonsters().allowedInDamageStep()
                .when(StonScriptsB::byBattleToGrave)
                .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream()
                        .filter(c -> !c.isFaceUp() || !ctx.hasAttribute(c, keep)).toList())).build());
    }

    /** Sage de Silence / de l'Immobilité : après une victoire au combat, plus de Magies (Pièges) au tour suivant. */
    private static SimpleScript sage(long id, boolean spell) {
        return SimpleScript.of(id, EffectDefinition.builder("seal", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    int next = ctx.state().turnNumber() + 1, foe = ctx.opponent();
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (c2, c) -> c2.state().turnNumber() == next
                            && c.controller() == foe && (spell ? c.data.isSpell() : c.data.isTrap()), next);
                }).build());
    }

    /** L'adversaire en combat contre la source (Damage Step), sinon null. */
    private static CardInstance opposing(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        CardInstance other = a == ctx.source() ? d : d == ctx.source() ? a : null;
        return other != null && other.zone() == ZoneType.MONSTER_ZONE && other.controller() != ctx.controller() ? other : null;
    }

    static void register(CardScriptRegistry r) {
        // ---- Dark World
        add(r, SimpleScript.of(99458769L,                                                          // Reign-Beaux
                discardedByEffect("return").specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid && s.from() == ZoneType.HAND
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.sentToGraveyardByOpponentThisTurn(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance c = ctx.source();
                            if (c.zone() != ZoneType.GRAVEYARD || !ctx.canBeSpecialSummoned(c) || me(ctx).freeMonsterZone() < 0) return;
                            if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) ctx.setCardCounter(c, "reign", 1);
                        }).build(),
                EffectDefinition.builder("wipe", TRIGGER).threatensMonsters().destroysSpellTraps(ctx -> !foe(ctx).spellTraps().isEmpty())
                        .threatensTraps((ctx, p) -> p == ctx.opponent() && foe(ctx).spellTraps().stream().anyMatch(c -> c.data.isTrap()))
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.cardCounter(ctx.source(), "reign") == 1)
                        .resolve(ctx -> {
                            List<CardInstance> monsters = List.copyOf(foe(ctx).monsters()), backrow = List.copyOf(foe(ctx).spellTraps());
                            int pick = monsters.isEmpty() ? 1 : backrow.isEmpty() ? 0 : ctx.chooseOption(ctx.controller(),
                                    "ygocraft.select.reign_wipe", List.of("ygocraft.option.monsters", "ygocraft.option.spells_traps"));
                            ctx.setCardCounter(ctx.source(), "reign", 0);
                            ctx.destroyAll(pick == 0 ? monsters : backrow);
                        }).build()));
        add(r, SimpleScript.of(25847467L, discardedByEffect("shot").destroysTargets().threatensMonsters()     // Kahkki
                .target(Targeting.exactly(1, Filters.monsterOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
        add(r, SimpleScript.of(51232472L, discardedByEffect("shot").destroysTargets().destroysSpellTraps(ctx -> true)  // Gren
                .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // ---- Neo-Spacians
        add(r, SimpleScript.of(54959865L, EffectDefinition.builder("feather", IGNITION).oncePerTurn().recoversLp(DamageThreat.CONTROLLER)
                .condition(ctx -> up(ctx.source()) && !foe(ctx).hand().isEmpty())
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 500 * foe(ctx).hand().size())).build()));
        add(r, SimpleScript.of(80344569L, EffectDefinition.builder("dig", TRIGGER).optional()                  // Grand Mole
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && opposing(ctx) != null)
                .resolve(ctx -> {
                    CardInstance other = opposing(ctx);
                    if (other == null || !up(ctx.source()) && ctx.source().zone() != ZoneType.MONSTER_ZONE) return;
                    ctx.returnToHand(other);
                    ctx.returnToHand(ctx.source());
                }).build()));
        add(r, SimpleScript.of(17732278L, EffectDefinition.builder("glow", TRIGGER).drawsCards()               // Glow Moss
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a
                        && (a.attackerUid() == ctx.source().uid || a.targetUid() == ctx.source().uid))
                .resolve(ctx -> {
                    var deck = foe(ctx).deck();
                    if (deck.isEmpty()) { ctx.draw(ctx.opponent(), 1); return; }
                    CardInstance card = deck.getFirst();
                    boolean direct = card.data.isSpell() && ctx.attacker() == ctx.source() && ctx.attackTarget() != null
                            && ctx.chooseOption(ctx.controller(), "ygocraft.select.glow_direct",
                                    List.of("ygocraft.option.attack_directly", "ygocraft.option.keep_attack")) == 0;
                    ctx.draw(ctx.opponent(), 1);
                    ctx.reveal(card);
                    if (card.data.isMonster()) ctx.endBattlePhase();
                    else if (direct) ctx.makeAttackDirect();
                    else if (card.data.isTrap() && ctx.source().zone() == ZoneType.MONSTER_ZONE)
                        ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                }).build()));

        // ---- contrôle, D.D. Crow
        add(r, puppeteer(24725825L, MonsterRace.MACHINE, MonsterRace.DRAGON));
        add(r, puppeteer(51119924L, MonsterRace.WARRIOR, MonsterRace.SPELLCASTER));
        add(r, puppeteer(87514539L, MonsterRace.FIEND, MonsterRace.ZOMBIE));
        add(r, SimpleScript.of(24508238L, EffectDefinition.builder("crow", EffectType.QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.canBanishFromGraveyard())
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }).build()));

        // ---- reptiles à esprit
        add(r, spirit(86442081L, Attribute.WATER));
        add(r, spirit(13846680L, Attribute.FIRE));
        add(r, spirit(50957346L, Attribute.EARTH));
        add(r, spirit(59235795L, Attribute.WIND));
        add(r, spirit(12624008L, Attribute.LIGHT));
        add(r, spirit(86229493L, Attribute.DARK));

        add(r, SimpleScript.of(58012107L,                                                          // Alien Psychic
                EffectDefinition.builder("shy", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE); }).build(),
                rule("freeze", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> ctx.cardCounter(c, A_COUNTER) > 0)));

        add(r, sage(26669055L, true));      // Sage of Silence
        add(r, sage(62054060L, false));     // Sage of Stillness

        add(r, SimpleScript.of(98336111L, rule("devour", RestrictionKind.ATK_BECOMES_ZERO, (ctx, c) -> {     // Fusion Devourer
            if (ctx.state().damageTiming() == null || !c.data.isMonster() || c.data.monster().frame() != com.ygocraft.engine.card.MonsterFrame.FUSION)
                return false;
            return opposing(ctx) == c;
        })));
    }
}
