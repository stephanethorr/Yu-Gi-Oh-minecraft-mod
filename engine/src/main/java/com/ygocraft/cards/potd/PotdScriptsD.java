package com.ygocraft.cards.potd;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.potd.PotdScripts.add;
import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.cards.potd.PotdScriptsB.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** POTD, lot C : Chimeratech Overdragon, Future Fusion et autres cartes à mécanique propre. */
final class PotdScriptsD {
    private PotdScriptsD() {}

    /** Monstre que cette carte combat pendant la Damage Step en cours, sinon null. */
    private static CardInstance opposing(EffectContext ctx) {
        if (ctx.state().damageTiming() == null || ctx.attacker() == null) return null;
        return ctx.attacker() == ctx.source() ? ctx.attackTarget() : ctx.attackTarget() == ctx.source() ? ctx.attacker() : null;
    }

    /** Matériels listés par {@code fusion}, un exemplaire du Deck par nom ; null s'il en manque un. */
    private static List<CardInstance> namedInDeck(EffectContext ctx, CardInstance fusion) {
        List<CardInstance> out = new ArrayList<>();
        for (long id : fusion.data.monster().namedMaterials()) {
            CardInstance m = me(ctx).deck().stream().filter(c -> c.data.id() == id && !out.contains(c)).findFirst().orElse(null);
            if (m == null) return null;
            out.add(m);
        }
        return out.isEmpty() ? null : out;
    }

    /** Autres monstres du Deck qui peuvent être le Matériel générique (« + 1 Warrior-Type monster », « 1+ Machine monsters »). */
    private static List<CardInstance> genericInDeck(EffectContext ctx, CardInstance fusion, List<CardInstance> named) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && !named.contains(c)
                && MaterialRules.fusionMaterial(fusion.data, c.data) && !MaterialRules.substitute(c.data)).toList();
    }

    private static List<CardInstance> futureFusions(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(f -> {
            if (f.data.monster().frame() != MonsterFrame.FUSION || f.data.text().contains("do not use \"Polymerization\"")) return false;
            List<CardInstance> named = namedInDeck(ctx, f);
            return named != null && (MaterialRules.fusionCount(f.data) == named.size() || !genericInDeck(ctx, f, named).isEmpty());
        }).toList();
    }

    private static EffectDefinition mausoleum(String key, int tributes, int lp) {
        return EffectDefinition.builder(key, IGNITION).eitherPlayer().condition(ctx -> !ctx.normalSummonableWithoutTributes(tributes).isEmpty())
                .cost(Cost.payLp(lp)).resolve(ctx -> ctx.normalSummonWithoutTributes(tributes)).build();
    }

    static void register(CardScriptRegistry r) {
        // Neo-Spacian Dark Panther — Once per turn: You can target 1 face-up monster your opponent controls; until the End Phase, this card's
        // name becomes that monster's original name, also replace this effect with that monster's original effects (if any).
        add(r, SimpleScript.of(43237273L, EffectDefinition.builder("panther", IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and((ctx, c) -> !c.isDisguised())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (up(ctx.source()) && ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.copyUntilEndPhase(ctx.source(), t);
                }).build()));

        // Rallis the Star Bird — This card gains ATK equal to the Level of the monster that it battles x 200 during the Damage Step only. If
        // this card attacks, it is removed from play at the end of the Damage Step and returned to your side of the field in face-up Attack
        // Position at the beginning of your next turn's Battle Phase.
        add(r, SimpleScript.of(41382147L, EffectDefinition.builder("rallis", CONTINUOUS).scalingAura(Filters.self(), ctx -> {
                    CardInstance m = opposing(ctx);
                    return m != null && m.isFaceUp() && m.data.monster().hasLevel() ? 200 * ctx.level(m) : 0;
                }, ctx -> 0).build(),
                EffectDefinition.builder("away", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> endOfItsDamageStep(ctx, e) && ctx.source().controller() == ctx.state().turnPlayer())
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!up(self)) return;
                            ctx.banish(self);
                            if (self.zone() != ZoneType.BANISHED) return;
                            int away = self.incarnation(), turn = ctx.state().turnNumber();
                            ctx.watchEvents(turn + 2, (c2, e) -> {
                                if (!(e instanceof DuelEvent.PhaseChanged p) || p.phase() != Phase.BATTLE || p.step() != BattleStep.START
                                        || c2.state().turnNumber() == turn || c2.state().turnPlayer() != c2.controller()) return false;
                                if (self.incarnation() == away) c2.returnToField(self, c2.controller(), BattlePosition.FACE_UP_ATTACK);
                                return true;
                            });
                        }).build()));

        // Chimeratech Overdragon — "Cyber Dragon" + 1+ Machine monsters. Must be Fusion Summoned. If this card is Fusion Summoned: Send all other
        // cards you control to the GY. The original ATK/DEF of this card each become equal to the number of Fusion Materials used for its
        // Fusion Summon x 800. Each turn, this card can attack your opponent's monsters a number of times equal to the number of Fusion
        // Materials used for its Fusion Summon.
        r.register(new SimpleScript(64599569L, List.of(onlyProperly(),
                EffectDefinition.builder("alone", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FUSION)
                        .resolve(ctx -> ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.controller() && c != ctx.source())
                                .toList().forEach(ctx::sendToGraveyard)).build(),
                EffectDefinition.builder("size", CONTINUOUS).originalStats(ctx -> 800 * ctx.fusionMaterialCount(ctx.source()),
                        ctx -> 800 * ctx.fusionMaterialCount(ctx.source())).build(),
                rule("heads", RestrictionKind.ATTACKS_MONSTERS_PER_FUSION_MATERIAL, Filters.self()))));

        // Future Fusion — During your 1st Standby Phase after this card's activation: Show 1 Fusion Monster in your Extra Deck and send the
        // Fusion Materials listed on it from your Main Deck to the GY. During your 2nd Standby Phase after this card's activation: Fusion
        // Summon 1 Fusion Monster from your Extra Deck with the same name as the monster you showed, and target it with this card. When this
        // card leaves the field, destroy that target. When that target is destroyed, destroy this card.
        add(r, SimpleScript.of(77565204L, act().build(),
                EffectDefinition.builder("show", TRIGGER)
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && up(ctx.source()) && ctx.cardCounter(ctx.source(), "standby") == 0)
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            List<CardInstance> options = futureFusions(ctx);
                            if (options.isEmpty()) { ctx.setCardCounter(ctx.source(), "standby", 1); return; }
                            CardInstance f = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
                            List<CardInstance> mats = new ArrayList<>(namedInDeck(ctx, f));
                            if (MaterialRules.fusionCount(f.data) > mats.size()) {
                                List<CardInstance> pool = genericInDeck(ctx, f, mats);
                                mats.addAll(ctx.select("ygocraft.select.future_materials", pool, 1, MaterialRules.openEnded(f.data) ? pool.size() : 1));
                            }
                            ctx.setCardCounter(ctx.source(), "standby", 1);
                            ctx.setCardCounter(ctx.source(), "shown", (int) f.data.id());
                            ctx.setCardCounter(ctx.source(), "sent", mats.size());
                            for (int i = 0; i < mats.size(); i++) ctx.setCardCounter(ctx.source(), "sent" + i, mats.get(i).uid);
                            ctx.reveal(f);
                            mats.forEach(ctx::sendToGraveyard);
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                EffectDefinition.builder("future", TRIGGER).specialSummons()
                        .when((ctx, e) -> standbyOf(ctx, e, ctx.controller()) && up(ctx.source()) && ctx.cardCounter(ctx.source(), "standby") == 1)
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!up(self)) return;
                            CardInstance f = me(ctx).extraDeck().stream().filter(c -> c.data.id() == ctx.cardCounter(self, "shown")).findFirst().orElse(null);
                            BattlePosition position = f == null ? null : ctx.choosePosition(f);
                            ctx.setCardCounter(self, "standby", 2);
                            if (f == null) return;
                            List<CardInstance> sent = new ArrayList<>();
                            for (int i = 0; i < ctx.cardCounter(self, "sent"); i++) sent.add(ctx.state().card(ctx.cardCounter(self, "sent" + i)));
                            if (!ctx.fusionSummonWithSent(f, sent)) return;
                            ctx.summonedInPosition(f, position);
                            link(ctx, f);
                        }).build(),
                leftDestroysLinked(), linkedDestroysThis()));

        // Common Soul — Select 1 face-up monster on the field. Special Summon 1 "Neo-Spacian" monster from your hand to the same side of the
        // field as the selected monster. The selected monster gains ATK equal to the ATK of the monster that was Special Summoned by this
        // effect. When this card is removed from the field, return the Special Summoned monster to its owner's hand.
        add(r, SimpleScript.of(14772491L, act().specialSummons()
                        .condition(ctx -> !summonable(ctx, me(ctx).hand(), c -> Filters.isArchetype(c, "Neo-Spacian")).isEmpty())
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> ctx.state().player(c.controller()).freeMonsterZone() >= 0)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            List<CardInstance> options = summonable(ctx, me(ctx).hand(), c -> Filters.isArchetype(c, "Neo-Spacian"));
                            if (!up(ctx.source()) || !ctx.isStillValidTarget(t) || !t.isFaceUp() || options.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                            BattlePosition position = ctx.choosePosition(m);
                            if (!ctx.specialSummon(m, t.controller(), position)) return;
                            link(ctx, m);
                            ctx.modifyStats(t, ctx.effectiveAtk(m), 0);
                        }).build(),
                EffectDefinition.builder("soul_left", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField()
                                && ctx.previousCardCounter(ctx.source(), "linked") > 0)
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.previousCardCounter(ctx.source(), "linked") - 1);
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE && ctx.cardCounter(m, "linked_by") == ctx.source().uid + 1) ctx.returnToHand(m);
                        }).build()));

        // Mausoleum of the Emperor — During any Main Phase: The turn player can pay 1000 LP x the number of monsters normally needed for the
        // Tribute Summon of a monster (max. 2000); that player Normal Summons/Sets that monster without Tributing. (This is their one Normal
        // Summon/Set for that turn. This is not a Tribute Summon.)
        add(r, SimpleScript.of(80921533L, act().build(), mausoleum("mausoleum_one", 1, 1000), mausoleum("mausoleum_two", 2, 2000)));

        // Royal Writ of Taxation — Activate only during your opponent's Standby Phase. Select 1 random card from your opponent's hand and look
        // at it. Unless the selected card or a card with the same name is Normal Summoned or activated by the end of your next turn, inflict
        // 1000 damage to your opponent. If the selected card or a card with the same name is Normal Summoned or activated by the end of your
        // next turn, you take 1000 damage.
        add(r, SimpleScript.of(86742443L, act()
                .condition(ctx -> ctx.state().phase() == Phase.STANDBY && ctx.state().turnPlayer() == ctx.opponent() && !foe(ctx).hand().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> hand = foe(ctx).hand();
                    if (hand.isEmpty()) return;
                    CardInstance c = hand.get(ctx.randomIndex(hand.size()));
                    ctx.selectRevealed("ygocraft.select.writ", List.of(c), 1, 1);                      // regardée par vous seul
                    String name = c.data.name();
                    int last = ctx.state().turnNumber() + 1;
                    boolean[] used = {false};
                    ctx.watchEvents(last, (c2, e) -> {
                        int uid = e instanceof DuelEvent.Summoned s && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE) ? s.uid()
                                : e instanceof DuelEvent.ChainLinkAdded a && !c2.state().card(a.uid()).data.isMonster()
                                        && a.effectKey().equals("activate") ? a.uid() : -1;
                        if (uid < 0 || !c2.state().card(uid).data.name().equals(name)) return false;
                        used[0] = true;
                        c2.inflictDamage(c2.controller(), 1000);
                        return true;
                    });
                    ctx.atEndOfTurn(last, c2 -> { if (!used[0]) c2.inflictDamage(c2.opponent(), 1000); });
                }).build()));
    }
}
