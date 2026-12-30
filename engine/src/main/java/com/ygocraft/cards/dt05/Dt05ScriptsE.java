package com.ygocraft.cards.dt05;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Duel Terminal 5a, lot E : les Vylon. */
final class Dt05ScriptsE {
    private Dt05ScriptsE() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    /** Cartes Équipement (Magies, Unions…) attachées à ce monstre. */
    private static List<CardInstance> equips(EffectContext ctx, CardInstance m) {
        return Stream.concat(ctx.state().player(0).spellTraps().stream(), ctx.state().player(1).spellTraps().stream())
                .filter(c -> c.isFaceUp() && Integer.valueOf(m.uid).equals(c.equippedToUid())).toList();
    }

    private static boolean equipSpell(CardInstance c) { return c.data.isSpell() && c.data.spellType() == SpellType.EQUIP; }

    private static boolean vylonSpell(CardInstance c) { return c.data.isSpell() && Filters.isArchetype(c, "Vylon"); }

    private static List<CardInstance> inDeck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(f).toList();
    }

    private static void search(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        List<CardInstance> found = inDeck(ctx, f);
        if (found.isEmpty()) return;
        CardInstance pick = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        ctx.reveal(pick);
        ctx.returnToHand(pick);
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean upMonster(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean declaresAttack(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid;
    }

    static void register(CardScriptRegistry r) {
        // Vylon Cube — sent to the GY for the Synchro Summon of a LIGHT monster: add 1 Equip Spell from your Deck.
        add(r, 41431329L, on("cube", TRIGGER).optional()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && ctx.hasAttribute(m, Attribute.LIGHT) && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source());
                })
                .condition(ctx -> !inDeck(ctx, Dt05ScriptsE::equipSpell).isEmpty())
                .resolve(ctx -> search(ctx, Dt05ScriptsE::equipSpell)));

        // Vylon Vanguard — destroyed by a card effect and sent to the GY: draw 1 for each Equip Card it had.
        add(r, 87836938L, on("vanguard", TRIGGER).optional().allowedInDamageStep().drawsCards()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.equipsWhenItLeftTheField(ctx.source()) > 0)
                .resolve(ctx -> ctx.draw(ctx.controller(), ctx.equipsWhenItLeftTheField(ctx.source()))));

        // Vylon Charger — LIGHT monsters you control gain 300 ATK for each Equip Card on this card.
        add(r, 13220032L, on("charge", CONTINUOUS).scalingAura(
                (ctx, c) -> upMonster(c) && c.controller() == ctx.controller() && ctx.hasAttribute(c, Attribute.LIGHT),
                ctx -> 300 * equips(ctx, ctx.source()).size(), ctx -> 0));

        // Vylon Soldier — declares an attack: change the positions of up to (Equip Cards) opponent's monsters.
        add(r, 40619741L, on("soldier", TRIGGER).optional()
                .when(Dt05ScriptsE::declaresAttack)
                .condition(ctx -> !equips(ctx, ctx.source()).isEmpty())
                .target(new Targeting(1, 5, Filters.monsterOnField().and(Filters.controlledByOpponent()),
                        (ctx, s) -> s.size() <= equips(ctx, ctx.source()).size()))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(t ->
                        ctx.changePosition(t, t.position() == com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK
                                ? com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE
                                : com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK))));

        // Vylon Sigma — declares an attack while alone: equip 1 Equip Spell from your Deck.
        CardFilter alone = (ctx, c) -> ctx.state().player(ctx.controller()).monsters().stream().allMatch(m -> m == c);
        add(r, 48370501L, on("sigma", TRIGGER).optional()
                .when(Dt05ScriptsE::declaresAttack)
                .condition(ctx -> alone.test(ctx, ctx.source()) && !sigmaEquips(ctx).isEmpty())
                .resolve(ctx -> {
                    if (!upMonster(ctx.source()) || !alone.test(ctx, ctx.source())) return;
                    List<CardInstance> found = sigmaEquips(ctx);
                    if (found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.equip_from_deck", found, 1, 1).getFirst();
                    ctx.shuffleDeck(ctx.controller());
                    ctx.equipWithoutActivating(pick, ctx.source());
                }));

        // Vylon Epsilon — its Equip Cards cannot be targeted. Once per turn: send 1 to the GY, destroy 1 opponent's monster.
        add(r, 75779210L,
                on("ward", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED,
                        (ctx, c) -> Integer.valueOf(ctx.source().uid).equals(c.equippedToUid())),
                on("epsilon", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .cost(EffectParts.Cost.sending(EffectParts.Cost.choose("ygocraft.select.send_equip", ctx -> equips(ctx, ctx.source()), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }));

        // Vylon Material — equip only to a "Vylon" monster: +600 ATK. Sent from the field to the GY face-up: add 1 "Vylon" Spell.
        CardFilter vylon = Filters.faceUpMonster().and((ctx, c) -> Filters.isArchetype(c, "Vylon"));
        r.register(new SimpleScript(74657662L, List.of(
                com.ygocraft.cards.mrd.MrdScripts.equipActivation(vylon, 600, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(vylon),
                on("material", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> !inDeck(ctx, Dt05ScriptsE::vylonSpell).isEmpty())
                        .resolve(ctx -> search(ctx, Dt05ScriptsE::vylonSpell)).build())));
    }

    private static List<CardInstance> sigmaEquips(EffectContext ctx) {
        return inDeck(ctx, c -> equipSpell(c) && ctx.canEquipTo(c, ctx.source()));
    }
}
