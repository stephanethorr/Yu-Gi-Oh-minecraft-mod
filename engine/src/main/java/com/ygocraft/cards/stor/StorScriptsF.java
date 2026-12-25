package com.ygocraft.cards.stor;

import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Storm of Ragnarok, lot F. */
final class StorScriptsF {
    private StorScriptsF() {}

    private static final long MALUS = 42671152L;

    private static boolean equipSpell(CardInstance c) { return c.data.isSpell() && c.data.spellType() == SpellType.EQUIP; }

    private static List<CardInstance> foeCards(EffectContext ctx) {
        var foe = ctx.state().player(ctx.opponent());
        return java.util.stream.Stream.concat(foe.monsters().stream(), foe.spellTraps().stream()).distinct().toList();
    }

    private static int battleDamageTaken(EffectContext ctx) {
        return ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller())
                .mapToInt(e -> ((DuelEvent.BattleDamage) e).amount()).sum();
    }

    static void register(CardScriptRegistry r) {
        // Vylon Matter
        add(r, 41858121L, on("activate", CARD_ACTIVATION).drawsCards().destroysSpellTraps(ctx -> true)
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .target(Targeting.exactly(3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && equipSpell(c)))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (back.size() < 3) return;
                    back.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                    ctx.andThen(next -> {
                        boolean draw = !next.state().player(next.controller()).deck().isEmpty();
                        List<CardInstance> foe = foeCards(next);
                        if (!draw && foe.isEmpty()) return;
                        boolean destroy = !draw || !foe.isEmpty() && next.chooseOption(next.controller(), "ygocraft.select.vylon_matter",
                                List.of("ygocraft.option.draw", "ygocraft.option.destroy")) == 1;
                        if (destroy) next.destroy(next.select("ygocraft.select.destroy", foe, 1, 1).getFirst());
                        else next.draw(next.controller(), 1);
                    });
                }));

        // Vylon Delta (Synchro : matériels lus par MaterialRules)
        CardFilter equip = (ctx, c) -> equipSpell(c);
        add(r, 45215453L, on("fetch", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                        && ctx.state().turnPlayer() == ctx.controller() && defending(ctx.source()))
                .condition(ctx -> !deck(ctx, equip).isEmpty())
                .resolve(ctx -> { if (defending(ctx.source())) search(ctx, equip); }));

        // Hourglass of Courage — ATK/DEF d'origine divisées par 2, puis doublées à la End Phase de votre prochain tour.
        add(r, 43530283L, on("sand", CONTINUOUS).onEvent((ctx, e) -> {
            if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid
                    || s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP) return;
            CardInstance self = ctx.source();
            int atk = self.data.monster().atk(), def = self.data.monster().def(), life = self.incarnation();
            ctx.setCardCounter(self, "hourglass", 1);
            ctx.setOriginalAtk(self, atk / 2, null);
            ctx.setOriginalDef(self, def / 2);
            int next = ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 2 : 1);
            ctx.atEndPhaseOfTurn(next, c2 -> {
                if (!monsterUp(self) || self.incarnation() != life || c2.cardCounter(self, "hourglass") != 1) return;
                c2.setOriginalAtk(self, atk * 2, null);
                c2.setOriginalDef(self, def * 2);
            });
        }));

        // The Golden Apples
        add(r, 42671151L, on("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                .recoversLp(DamageThreat.CONTROLLER)
                .condition(ctx -> me(ctx).monsters().isEmpty() && battleDamageTaken(ctx) > 0)
                .cost(com.ygocraft.engine.effect.EffectParts.Cost.of(ctx -> true, ctx -> ctx.setCostValue(battleDamageTaken(ctx))))
                .resolve(ctx -> {
                    int n = ctx.costValue();
                    if (n <= 0) return;
                    BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1
                            ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                    ctx.gainLifePoints(ctx.controller(), n);
                    ctx.specialSummonToken(CardData.monster(MALUS, "Malus Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
                            com.ygocraft.engine.card.Attribute.DARK, MonsterRace.FIEND, 1, n, n), ""), ctx.controller(), pos);
                }));

        // Zero Force
        add(r, 17521642L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> {
                    if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.MONSTER_ZONE || m.to() != ZoneType.BANISHED) return false;
                    CardInstance c = ctx.state().card(m.uid());
                    return c != null && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                }))
                .resolve(ctx -> ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList()
                        .forEach(c -> ctx.setFinalAtk(c, 0))));

        // Overpowering Eye
        add(r, 60577362L, on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                        && ctx.race(c) == MonsterRace.ZOMBIE && ctx.effectiveAtk(c) <= 2000))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t) || ctx.race(t) != MonsterRace.ZOMBIE || ctx.effectiveAtk(t) > 2000) return;
                    int uid = t.uid, life = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c.uid == uid && c.incarnation() == life);
                }));
    }

    private static boolean defending(CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_DEFENSE;
    }
}
