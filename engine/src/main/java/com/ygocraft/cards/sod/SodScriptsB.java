package com.ygocraft.cards.sod;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.sod.SodScripts.add;
import static com.ygocraft.cards.sod.SodScriptsA.faceUp;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** SOD, lot B : recruteurs, FLIP, destructions et dommages simples. */
final class SodScriptsB {
    private SodScriptsB() {}

    /** « When this card is destroyed by battle and sent to the GY: You can Special Summon 1 {@code race} monster with 1500 or less ATK from your Deck. » */
    static SimpleScript raceRecruiter(long id, MonsterRace race) {
        return SimpleScript.of(id, EffectDefinition.builder("recruit", EffectType.TRIGGER).specialSummons().optional()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !recruits(ctx, race).isEmpty()
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> options = recruits(ctx, race);
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance chosen = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(chosen, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    private static List<CardInstance> recruits(EffectContext ctx, MonsterRace race) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().race() == race)
                .filter(c -> c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1500)
                .filter(ctx::canBeSpecialSummoned).toList();
    }

    private static List<CardInstance> handNamed(EffectContext ctx, String name) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.name().equals(name) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean isSpellTrapOnField(CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE;
    }

    static void register(CardScriptRegistry r) {
        // Howling Insect — When this card is destroyed by battle and sent to the Graveyard: You can Special Summon 1 Insect-Type
        // monster with 1500 or less ATK from your Deck.
        add(r, raceRecruiter(93107608L, MonsterRace.INSECT));

        // Masked Dragon — When this card is destroyed by battle and sent to the Graveyard: You can Special Summon 1 Dragon-Type
        // monster with 1500 or less ATK from your Deck.
        add(r, raceRecruiter(39191307L, MonsterRace.DRAGON));

        // Black Dragon's Chick — You can send this face-up card you control to the Graveyard; Special Summon 1 "Red-Eyes B.
        // Dragon" from your hand.
        add(r, SimpleScript.of(36262024L, EffectDefinition.builder("chick", EffectType.IGNITION).specialSummons()
                .condition(ctx -> faceUp(ctx.source()) && !handNamed(ctx, "Red-Eyes Black Dragon").isEmpty())
                .cost(EffectParts.Cost.of(ctx -> faceUp(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source())))
                .resolve(ctx -> {
                    List<CardInstance> options = handNamed(ctx, "Red-Eyes Black Dragon");
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance chosen = options.size() == 1 ? options.getFirst() : ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(chosen, ctx.controller(), ctx.choosePosition(chosen));
                }).build()));

        // Mobius the Frost Monarch — When this card is Tribute Summoned: You can target up to 2 Spell/Trap Cards on the field;
        // destroy those targets.
        add(r, SimpleScript.of(4929256L, EffectDefinition.builder("mobius", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                .target(Targeting.upTo(2, (ctx, c) -> isSpellTrapOnField(c)))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::destroy)).build()));

        // Nobleman-Eater Bug — FLIP: Destroy 2 monsters on the field.
        add(r, SimpleScript.of(65878864L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> {
                    List<CardInstance> all = ctx.state().monstersOnField();
                    if (all.isEmpty()) return;
                    int n = Math.min(2, all.size());
                    ctx.destroyAll(ctx.select("ygocraft.select.destroy", all, n, n));
                }).threatensMonsters().build()));

        // Hade-Hane — FLIP: You can return up to 3 monsters on the field to the owner's hand.
        add(r, SimpleScript.of(28357177L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> {
                    List<CardInstance> all = ctx.state().monstersOnField();
                    if (all.isEmpty()) return;
                    ctx.select("ygocraft.select.return_to_hand", all, 0, Math.min(3, all.size())).forEach(ctx::returnToHand);
                }).threatensMonsters().build()));

        // Rafflesia Seduction — FLIP: Take control of 1 face-up monster on your opponent's side of the field until the end of
        // this turn.
        add(r, SimpleScript.of(31440542L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> {
                    List<CardInstance> foes = ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList();
                    if (foes.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    ctx.takeControl(ctx.select("ygocraft.select.target", foes, 1, 1).getFirst(), EffectContext.Until.END_OF_TURN);
                }).build()));

        // Hammer Shot — Destroy 1 face-up Attack Position monster with the highest ATK. (If it is a tie, you get to choose.)
        add(r, SimpleScript.of(26412047L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !strongestAttackers(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> top = strongestAttackers(ctx);
                    if (!top.isEmpty()) ctx.destroy(top.size() == 1 ? top.getFirst() : ctx.select("ygocraft.select.destroy", top, 1, 1).getFirst());
                }).threatensMonsters().build()));

        // Dark Factory of Mass Production — Target 2 Normal Monsters in your GY; add them to your hand.
        add(r, SimpleScript.of(90928333L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isNormalMonster()))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)).build()));

        // Cemetary Bomb — Inflict 100 damage to your opponent for each card in their Graveyard.
        add(r, SimpleScript.of(51394546L, EffectDefinition.builder("activate", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 100 * ctx.state().player(ctx.opponent()).graveyard().size())).build()));

        // Inferno Fire Blast — Target 1 "Red-Eyes Black Dragon" in your Monster Zone; inflict damage to your opponent equal to its
        // original ATK. "Red-Eyes Black Dragon" cannot attack the turn you activate this card.
        add(r, SimpleScript.of(52684508L, EffectDefinition.builder("activate", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                        && c.isFaceUp() && c.data.name().equals("Red-Eyes Black Dragon")))
                .resolve(ctx -> {
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_ATTACK, (c2, m) -> m.controller() == ctx.controller()
                            && m.data.name().equals("Red-Eyes Black Dragon"), ctx.state().turnNumber());
                    if (ctx.isStillValidTarget(ctx.target(0))) ctx.inflictDamage(ctx.opponent(), ctx.originalAtk(ctx.target(0)));
                }).build()));
    }

    /** Monstres face recto en Attaque ayant la plus haute ATK (égalité : plusieurs). */
    private static List<CardInstance> strongestAttackers(EffectContext ctx) {
        List<CardInstance> atk = ctx.state().monstersOnField().stream().filter(c -> c.position() == BattlePosition.FACE_UP_ATTACK).toList();
        int max = atk.stream().mapToInt(ctx::effectiveAtk).max().orElse(Integer.MIN_VALUE);
        return atk.stream().filter(c -> ctx.effectiveAtk(c) == max).toList();
    }
}
