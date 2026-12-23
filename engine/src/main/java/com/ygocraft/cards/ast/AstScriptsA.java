package com.ygocraft.cards.ast;

import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.ast.AstScripts.add;
import static com.ygocraft.cards.ast.AstScripts.continuous;
import static com.ygocraft.cards.ast.AstScripts.opponentJustAttacked;
import static com.ygocraft.cards.ast.AstScripts.spell;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * AST, lot A : Magies et Pièges à effet direct (dommages, changements de position, destruction de masse, Tribut +
 * effet, retours depuis le Cimetière). Aucune primitive moteur nouvelle.
 */
public final class AstScriptsA {
    private AstScriptsA() {}

    static void register(CardScriptRegistry r) {
        // Goblin Thief — Inflict 500 points of damage to your opponent's Life Points and increase your Life Points by 500 points.
        add(r, spell(45311864L, Condition.ALWAYS, Targeting.NONE, ctx -> {
            ctx.inflictDamage(ctx.opponent(), 500);
            ctx.gainLifePoints(ctx.controller(), 500);
        }).inflictsDamage("activate", DamageThreat.OPPONENT).recoversLp("activate", DamageThreat.CONTROLLER));

        // Solar Ray — Inflict 600 points of damage to your opponent's Life Points for each face-up LIGHT monster on your side of the field.
        add(r, spell(44472639L, ctx -> true, Targeting.NONE, ctx -> {
            long n = ctx.state().player(ctx.controller()).monsters().stream()
                    .filter(m -> m.isFaceUp() && ctx.hasAttribute(m, com.ygocraft.engine.card.Attribute.LIGHT)).count();
            if (n > 0) ctx.inflictDamage(ctx.opponent(), (int) (600 * n));
        }).inflictsDamage("activate", DamageThreat.OPPONENT));

        // Earthquake — Change all face-up monsters on the field to Defense Position.
        add(r, spell(82828051L, ctx -> faceUpAttackers(ctx).size() > 0, Targeting.NONE,
                ctx -> faceUpAttackers(ctx).forEach(m -> ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE))));

        // Level Limit - Area B — Change all face-up Level 4 or higher monsters to Defense Position. (continu : elles y restent)
        add(r, continuous(3136426L, RestrictionKind.FORCED_DEFENSE,
                (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.level(c) >= 4));

        // Desert Sunlight — All monsters on your side of the field are changed to face-up Defense Position.
        add(r, spell(93747864L, ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(m -> m.position() != BattlePosition.FACE_UP_DEFENSE), Targeting.NONE,
                ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(m -> m.position() != BattlePosition.FACE_UP_DEFENSE)
                        .toList().forEach(m -> ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE))));

        // Curse of Anubis — Change all Effect Monsters on the field to Defense Position. Until the end of this turn, the
        // original DEF of those monsters becomes 0, also their battle positions cannot be changed.
        add(r, spell(66742250L, ctx -> effectMonsters(ctx).size() > 0, Targeting.NONE, ctx -> {
            List<CardInstance> all = effectMonsters(ctx);
            for (CardInstance m : all) {
                if (m.position() == BattlePosition.FACE_UP_ATTACK) ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE);
                else if (m.position() == BattlePosition.FACE_DOWN_DEFENSE) ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE);
            }
            for (CardInstance m : all) {
                if (m.zone() != ZoneType.MONSTER_ZONE) continue;
                ctx.modifyStatsUntil(m, 0, -ctx.effectiveDef(m), EffectContext.Until.END_OF_TURN);
                ctx.lockPositionThisTurn(m);
            }
        }));

        // Special Hurricane — Discard 1 card from your hand. Destroy all Special Summoned monsters on the field.
        add(r, SimpleScript.of(42598242L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.discard", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c != ctx.source()).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .condition(ctx -> specialSummoned(ctx).size() > 0)
                .resolve(ctx -> specialSummoned(ctx).forEach(ctx::destroy))
                .threatensMonsters(MonsterThreat.ANY_MONSTER).build()));

        // Dark Magic Attack — If you control "Dark Magician": Destroy all Spells and Traps your opponent controls.
        add(r, spell(2314238L, ctx -> controlsFaceUp(ctx, "Dark Magician") && !ctx.state().player(ctx.opponent()).spellTraps().isEmpty(),
                Targeting.NONE, ctx -> ctx.state().player(ctx.opponent()).spellTraps().forEach(ctx::destroy))
                .destroysSpellTraps("activate", ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty()));

        // Burst Stream of Destruction — If you control "Blue-Eyes White Dragon": Destroy all monsters your opponent controls.
        // "Blue-Eyes White Dragon" you control cannot attack the turn you activate this card.
        add(r, spell(17655904L, ctx -> controlsFaceUp(ctx, "Blue-Eyes White Dragon") && !ctx.state().player(ctx.opponent()).monsters().isEmpty(),
                Targeting.NONE, ctx -> {
                    ctx.state().player(ctx.opponent()).monsters().forEach(ctx::destroy);
                    ctx.state().player(ctx.controller()).monsters().stream().filter(m -> m.data.name().equals("Blue-Eyes White Dragon"))
                            .forEach(m -> ctx.forbidAttackUntilTurn(m, ctx.state().turnNumber()));
                }).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));

        // Micro Ray — Target 1 face-up monster on the field; that target's DEF becomes 0 until the end of this turn.
        add(r, SimpleScript.of(18190572L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, Filters.faceUpMonster())).resolve(ctx -> {
            CardInstance t = ctx.target(0);
            if (ctx.isStillValidTarget(t)) ctx.setFinalDefThisTurn(t, 0);
        }).build()));

        // Draining Shield — When an opponent's monster declares an attack: Target the attacking monster; negate that attack,
        // and if you do, gain LP equal to that target's ATK.
        add(r, SimpleScript.of(43250041L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(AstScripts::opponentJustAttacked)
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0);
                    if (ctx.isStillValidTarget(a) && ctx.negateAttack()) ctx.gainLifePoints(ctx.controller(), ctx.effectiveAtk(a));
                }).build()).recoversLp("activate", DamageThreat.CONTROLLER));

        // Mystik Wok — Tribute 1 monster. Select either its ATK or DEF and gain that many Life Points.
        add(r, SimpleScript.of(80161395L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.declaring(EffectParts.Cost.choose("ygocraft.select.tribute",
                        ctx -> ctx.state().player(ctx.controller()).monsters(), 1, (ctx, chosen) -> {
                            ctx.setCardCounter(ctx.source(), "wok_atk", ctx.effectiveAtk(chosen.getFirst()));
                            ctx.setCardCounter(ctx.source(), "wok_def", ctx.effectiveDef(chosen.getFirst()));
                            ctx.tribute(chosen.getFirst());
                        }), "ygocraft.select.atk_or_def", ctx -> List.of("ygocraft.option.atk", "ygocraft.option.def")))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), ctx.cardCounter(ctx.source(), ctx.costValue() == 0 ? "wok_atk" : "wok_def")))
                .build()).recoversLp("activate", DamageThreat.CONTROLLER));

        // Order to Charge — Target 1 non-Token Normal Monster you control; Tribute that Normal Monster, and if you do,
        // destroy 1 monster your opponent controls.
        add(r, spell(78986941L, ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty(),
                Targeting.exactly(1, normalOfYours(99)), ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || ctx.state().player(ctx.opponent()).monsters().isEmpty()) return;
                    CardInstance victim = ctx.select("ygocraft.select.destroy", ctx.state().player(ctx.opponent()).monsters(), 1, 1).getFirst();
                    ctx.tribute(t);
                    if (t.zone() == ZoneType.GRAVEYARD) ctx.destroy(victim);
                }).threatensMonsters("activate", MonsterThreat.ANY_MONSTER));

        // Order to Smash — Target 1 Level 2 or lower non-Token Normal Monster you control; Tribute that Normal Monster,
        // and if you do, destroy up to 2 Spells/Traps your opponent controls.
        add(r, spell(39019325L, ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty(),
                Targeting.exactly(1, normalOfYours(2)), ctx -> {
                    CardInstance t = ctx.target(0);
                    List<CardInstance> st = ctx.state().player(ctx.opponent()).spellTraps();
                    if (!ctx.isStillValidTarget(t) || st.isEmpty()) return;
                    List<CardInstance> victims = ctx.select("ygocraft.select.destroy", st, 1, Math.min(2, st.size()));
                    ctx.tribute(t);
                    if (t.zone() == ZoneType.GRAVEYARD) victims.forEach(ctx::destroy);
                }).destroysSpellTraps("activate", ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty()));

        // Soul Reversal — Return 1 Flip Effect Monster from your Graveyard to the top of your Deck.
        add(r, spell(78864369L, Condition.ALWAYS, Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                && c.data.isMonster() && c.data.monster().abilities().contains(MonsterAbility.FLIP)), ctx -> {
            CardInstance t = ctx.target(0);
            if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD) ctx.sendToDeckTop(t);
        }));

        // Beckoning Light — Discard your entire hand, then for each card you discarded to the GY by this effect, add 1 LIGHT
        // monster from your GY to your hand.
        add(r, spell(16255442L, ctx -> !ctx.state().player(ctx.controller()).hand().isEmpty() && lightInGraveyard(ctx).size() > 0,
                Targeting.NONE, ctx -> {
                    List<CardInstance> hand = ctx.state().player(ctx.controller()).hand();
                    hand.forEach(ctx::discard);
                    long n = hand.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).count();
                    if (n == 0) return;
                    ctx.andThen(c2 -> {                      // le Cimetière inclut les LIGHT qui viennent d'être défaussés
                        List<CardInstance> light = lightInGraveyard(c2);
                        int k = (int) Math.min(n, light.size());
                        if (k > 0) c2.select("ygocraft.select.add_to_hand", light, k, k).forEach(c2::returnToHand);
                    });
                }).makesDiscard("activate"));
    }

    // ------------------------------------------------------------------ aides

    private static List<CardInstance> faceUpAttackers(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(m -> m.position() == BattlePosition.FACE_UP_ATTACK).toList();
    }

    private static List<CardInstance> effectMonsters(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(ctx::isEffectMonster).toList();
    }

    private static List<CardInstance> specialSummoned(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(m -> m.isFaceUp() && ctx.wasSpecialSummoned(m)).toList();
    }

    private static boolean controlsFaceUp(EffectContext ctx, String name) {
        return ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && m.data.name().equals(name));
    }

    private static EffectParts.CardFilter normalOfYours(int maxLevel) {
        return (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && c.isFaceUp() && !c.isToken()
                && c.data.isNormalMonster() && ctx.level(c) <= maxLevel;
    }

    private static List<CardInstance> lightInGraveyard(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().attribute() == com.ygocraft.engine.card.Attribute.LIGHT).toList();
    }
}
