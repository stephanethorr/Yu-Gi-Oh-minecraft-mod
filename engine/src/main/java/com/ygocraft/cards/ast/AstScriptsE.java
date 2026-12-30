package com.ygocraft.cards.ast;

import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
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
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.ast.AstScripts.add;
import static com.ygocraft.cards.ast.AstScripts.phaseOf;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * AST, lot E : Pièges Continus et Armor Break — Backfire, Wall of Revealing Light, Judgment of the Desert, Des Counterblow,
 * Labyrinth of Nightmare, Soul Resurrection (même schéma que Call of the Haunted), Armor Break.
 */
public final class AstScriptsE {
    private AstScriptsE() {}

    static void register(CardScriptRegistry r) {
        // Backfire — If a face-up FIRE monster(s) you control is destroyed and sent to the GY: Inflict 500 damage to your opponent.
        add(r, new SimpleScript(82705573L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("backfire", EffectType.TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && d.uid() != ctx.source().uid
                                && ownFireDestroyed(ctx, d))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build())));

        // Wall of Revealing Light — Activate by paying any multiple of 1000 Life Points. Monsters your opponent controls cannot
        // attack if their ATK is less than or equal to the amount you paid.
        add(r, new SimpleScript(17078030L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .cost(EffectParts.Cost.declaring(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 1000,
                                        ctx -> ctx.payLifePoints(1000 * (ctx.costValue() + 1))),
                                "ygocraft.select.wall_amount", ctx -> amounts(ctx.state().player(ctx.controller()).lifePoints())))
                        .resolve(ctx -> ctx.setCardCounter(ctx.source(), "wall", 1000 * (ctx.costValue() + 1))).build(),
                EffectDefinition.builder("wall", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> c.controller() == ctx.opponent() && c.zone() == ZoneType.MONSTER_ZONE
                                && ctx.effectiveAtk(c) <= ctx.cardCounter(ctx.source(), "wall")).build())));

        // Judgment of the Desert — The Battle Positions of face-up monsters that are flipped face-up after activation of this card
        // cannot be changed, except with a card effect.
        add(r, new SimpleScript(4869446L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("mark", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    int uid = e instanceof DuelEvent.PositionChanged p && p.from() == BattlePosition.FACE_DOWN_DEFENSE && p.position().isFaceUp() ? p.uid()
                            : e instanceof DuelEvent.Summoned s && s.type() == com.ygocraft.engine.summon.SummonType.FLIP ? s.uid() : 0;
                    CardInstance m = uid == 0 || !faceUpOnField(ctx.source()) ? null : ctx.state().card(uid);
                    if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.setCardCounter(m, "desert", ctx.source().uid);
                })).build(),
                EffectDefinition.builder("lock", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_CHANGE_POSITION,
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.cardCounter(c, "desert") == ctx.source().uid).build())));

        // Des Counterblow — Destroy any monster that inflicts Battle Damage to a player's Life Points by attacking directly.
        add(r, new SimpleScript(39131963L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("counterblow", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> faceUpOnField(ctx.source()) && e instanceof DuelEvent.BattleDamage b && b.victimUid() == -1
                                && ctx.state().card(b.sourceUid()) != null && ctx.state().card(b.sourceUid()).zone() == ZoneType.MONSTER_ZONE)
                        .resolve(ctx -> ctx.recentEvents().stream()
                                .filter(e -> e instanceof DuelEvent.BattleDamage b && b.victimUid() == -1).map(e -> ctx.state().card(((DuelEvent.BattleDamage) e).sourceUid()))
                                .filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE).toList().forEach(ctx::destroy)).build())));

        // Labyrinth of Nightmare — Once per turn, during each player's End Phase: Change the battle positions of all face-up
        // monsters the turn player controls.
        add(r, new SimpleScript(66526672L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("labyrinth", EffectType.TRIGGER).oncePerTurn()
                        .when((ctx, e) -> phaseOf(ctx, e, Phase.END, ctx.state().turnPlayer()))
                        .resolve(ctx -> new ArrayList<>(ctx.state().player(ctx.state().turnPlayer()).monsters()).stream().filter(CardInstance::isFaceUp)
                                .forEach(m -> ctx.changePosition(m, m.position() == BattlePosition.FACE_UP_ATTACK
                                        ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK))).build())));

        // Soul Resurrection — Activate this card by targeting 1 Normal Monster in your Graveyard; Special Summon it in Defense
        // Position. When this card leaves the field, destroy that monster. When that monster is destroyed, destroy this card.
        add(r, new SimpleScript(92924317L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou()).and((ctx, c) -> c.isNormalMonster()
                                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE))))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.source().zone().isOnField()
                                    && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                            {
                                ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                                ctx.setCardCounter(t, "soul_link", ctx.source().uid + 1);
                            }
                        }).build(),
                // EDOPro : deux effets continus, sans chaîne.
                EffectDefinition.builder("left", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.alsoJustLeftField((ctx, e) -> {
                    if (e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField()
                            && !ctx.wasNegatedWhenItLeftTheField(ctx.source()))
                        destroyLinked(ctx, ctx.previousCardCounter(ctx.source(), "linked"), ctx.source().uid);
                })).build(),
                EffectDefinition.builder("monster_destroyed", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (faceUpOnField(ctx.source()) && e instanceof DuelEvent.CardDestroyed d
                            && ctx.cardCounter(ctx.source(), "linked") == d.uid() + 1) ctx.destroy(ctx.source());
                }).build())));

        // Armor Break — Negate the activation of an Equip Spell Card and destroy it.
        add(r, SimpleScript.of(79649195L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.effect().type() == EffectType.CARD_ACTIVATION && link.source().data.isSpell()
                            && link.source().data.spellType() == SpellType.EQUIP;
                })
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));
    }

    // ------------------------------------------------------------------ aides

    /** « 1000 », « 2000 », … jusqu'à ce que vos LP soient épuisés (au plus 10 000 : les décors des duels ne vont pas plus loin). */
    private static List<String> amounts(int lp) {
        List<String> l = new ArrayList<>();
        for (int a = 1000; a <= lp && a <= 10_000; a += 1000) l.add("ygocraft.option.lp_" + a);
        return l;
    }

    /** Carte face recto sur le Terrain (zone Magie/Piège ou Monstre). */
    private static boolean faceUpOnField(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean ownFireDestroyed(EffectContext ctx, DuelEvent.CardDestroyed d) {
        CardInstance c = ctx.state().card(d.uid());
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && c.data.monster().attribute() == com.ygocraft.engine.card.Attribute.FIRE
                && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    /** Le monstre lié, seulement s'il n'a pas quitté le Terrain depuis (marqueur), même face verso. */
    private static void destroyLinked(EffectContext ctx, int linked, int by) {
        if (linked <= 0) return;
        CardInstance m = ctx.state().card(linked - 1);
        if (m != null && m.zone() == ZoneType.MONSTER_ZONE && ctx.cardCounter(m, "soul_link") == by + 1) ctx.destroy(m);
    }
}
