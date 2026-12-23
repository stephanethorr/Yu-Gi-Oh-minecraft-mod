package com.ygocraft.cards.rds;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.rds.RdsScripts.add;
import static com.ygocraft.cards.sod.SodScriptsA.faceUp;
import static com.ygocraft.cards.sod.SodScriptsC.attributeOnField;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** RDS, lot G : Invocations et divers (The Creator, Union, copie de Magie, Harpies, Fuh-Rin-Ka-Zan…). */
final class RdsScriptsG {
    private RdsScriptsG() {}

    private static boolean onFieldFaceUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static List<CardInstance> named(EffectContext ctx, List<CardInstance> from, String name) {
        return from.stream().filter(c -> Filters.hasName(c, name)).toList();
    }

    private static List<CardInstance> spellTrapsOf(EffectContext ctx, int player) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == player
                && (c.data.isSpell() || c.data.isTrap())).toList();
    }

    /** Équipement qui retient son monstre (uid + 1, relu par previousCardCounter une fois au Cimetière ; modèle : Flint). */
    private static EffectDefinition trackHolder(String key) {
        return EffectDefinition.builder(key + "_track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.Equipped q && q.equipUid() == ctx.source().uid) ctx.setCardCounter(ctx.source(), key, q.monsterUid() + 1);
            if (e instanceof DuelEvent.EquipMoved m && m.equipUid() == ctx.source().uid) ctx.setCardCounter(ctx.source(), key, m.toUid() + 1);
        }).build();
    }

    /** Necklace of Command : envoyée au Cimetière parce que son monstre (à vous) a été détruit au combat. */
    private static boolean necklaceLost(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || d.uid() != ctx.source().uid || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
        int holder = ctx.previousCardCounter(ctx.source(), "necklace") - 1;
        CardInstance m = holder < 0 ? null : ctx.state().card(holder);
        return m != null && m.owner == ctx.controller() && ctx.recentEvents().stream()
                .anyMatch(ev -> ev instanceof DuelEvent.CardDestroyed md && md.uid() == holder && md.byBattle());
    }

    private static boolean fourAttributes(EffectContext ctx) {
        return List.of(Attribute.WIND, Attribute.WATER, Attribute.FIRE, Attribute.EARTH).stream().allMatch(a -> attributeOnField(ctx, a, null));
    }

    private static void discardRandom(EffectContext ctx, int n) {
        List<CardInstance> hand = new ArrayList<>(ctx.state().player(ctx.opponent()).hand());
        for (int i = 0; i < n && !hand.isEmpty(); i++) ctx.discard(hand.remove(ctx.randomIndex(hand.size())));
    }

    static void register(CardScriptRegistry r) {
        // The Creator — Cannot be Special Summoned from the Graveyard. Once per turn: You can target 1 monster in your Graveyard;
        // send 1 card from your hand to the Graveyard, and if you do, Special Summon that target.
        add(r, new SimpleScript(61505339L, List.of(
                EffectDefinition.builder("no_grave", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_GRAVEYARD, Filters.self()).build(),
                EffectDefinition.builder("create", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> faceUp(ctx.source()) && !ctx.state().player(ctx.controller()).hand().isEmpty()
                                && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            List<CardInstance> hand = ctx.state().player(ctx.controller()).hand();
                            if (!ctx.isStillValidTarget(t) || hand.isEmpty()) return;
                            CardInstance sent = ctx.select("ygocraft.select.send_to_graveyard", hand, 1, 1).getFirst();
                            BattlePosition pos = ctx.choosePosition(t);
                            ctx.prepareSpecialSummon(t, ctx.controller());     // Tyrant Dragon : le Dragon à Sacrifier, avant l'envoi
                            ctx.sendToGraveyard(sent);
                            if (ctx.state().card(sent.uid).zone() == ZoneType.GRAVEYARD && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), pos);
                        }).build())));

        // The Creator Incarnate — You can Tribute this card; Special Summon 1 "The Creator" from your hand.
        add(r, SimpleScript.of(97093037L, EffectDefinition.builder("create", EffectType.IGNITION).specialSummons()
                .cost(EffectParts.Cost.tributeSelf())
                .condition(ctx -> named(ctx, ctx.state().player(ctx.controller()).hand(), "The Creator").stream().anyMatch(ctx::canBeSpecialSummoned))
                .resolve(ctx -> {
                    List<CardInstance> c = named(ctx, ctx.state().player(ctx.controller()).hand(), "The Creator").stream()
                            .filter(ctx::canBeSpecialSummoned).toList();
                    if (c.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance chosen = c.size() == 1 ? c.getFirst() : ctx.select("ygocraft.select.special_summon", c, 1, 1).getFirst();
                    ctx.specialSummon(chosen, ctx.controller(), ctx.choosePosition(chosen));
                }).build()));

        // Heavy Mech Support Platform — Once per turn, you can either: Target 1 Machine monster you control; equip this card to
        // that target, OR: Unequip this card and Special Summon it. A monster equipped with this card gains 500 ATK/DEF, also if
        // the equipped monster would be destroyed by battle or card effect, destroy this card instead.
        add(r, new SimpleScript(23265594L, MfcScripts.union((ctx, c) -> faceUp(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.MACHINE,
                500, 500, false, false)));

        // Machine Duplication — Target 1 Machine monster you control with 500 or less ATK; Special Summon up to 2 monsters from your
        // Deck with the same name as that face-up monster.
        add(r, SimpleScript.of(63995093L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> faceUp(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.MACHINE
                        && ctx.effectiveAtk(c) <= 500 && !copiesInDeck(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !faceUp(t)) return;
                    var ps = ctx.state().player(ctx.controller());
                    int room = (int) java.util.stream.IntStream.range(0, 5).filter(ps::monsterZoneUsable).count();
                    List<CardInstance> options = copiesInDeck(ctx, t);
                    if (options.isEmpty() || room <= 0) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", options, 1, Math.min(2, Math.min(room, options.size())));
                    List<BattlePosition> pos = chosen.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), pos.get(i));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Mokey Mokey Smackdown — While a face-up "Mokey Mokey" is on your side of the field, if a Fairy-Type monster on your side
        // of the field is destroyed, the ATK of each "Mokey Mokey" on your side of the field becomes 3000 until the end of this
        // turn. (EDOPro : effet continu sans chaîne, SET_ATTACK de terrain sur chaque Mokey Mokey face recto tant que la carte
        // reste face recto ce tour-ci ; Fée face recto de VOTRE côté au moment de sa destruction. shortcut: l'aura remplace
        // l'ATK imprimée (300) et garde tous les modificateurs, EDOPro efface ceux posés avant ; à revoir si une carte le demande)
        add(r, new SimpleScript(1965724L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("smackdown", EffectType.CONTINUOUS)
                        .onEvent((ctx, e) -> {
                            if (e instanceof DuelEvent.CardDestroyed d && !mokeys(ctx).isEmpty()
                                    && ctx.state().card(d.uid()) != null && ctx.state().card(d.uid()).data.isMonster()
                                    && ctx.controllerWhenItLeftTheField(ctx.state().card(d.uid())) == ctx.controller()
                                    && ctx.wasFaceUpWhenItLeftTheField(ctx.state().card(d.uid()))
                                    && ctx.state().card(d.uid()).data.monster().race() == MonsterRace.FAIRY)
                                ctx.markUsedThisTurn("smackdown");
                        })
                        .scalingAura((ctx, c) -> c.controller() == ctx.controller() && c.isFaceUp() && Filters.hasName(c, "Mokey Mokey"),
                                ctx -> ctx.usedThisTurn("smackdown") ? 3000 - 300 : 0, ctx -> 0).build())));

        // Triangle Ecstasy Spark — Until the end of this turn, the ATK of all "Harpie Lady Sisters" currently on the field becomes
        // 2700, your opponent cannot activate any Trap Cards, also negate all your opponent's Trap effects on the field.
        add(r, SimpleScript.of(12181376L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !sisters(ctx).isEmpty())
                .resolve(ctx -> {
                    sisters(ctx).forEach(m -> ctx.setFinalAtkThisTurn(m, 2700));          // EDOPro : SET_ATTACK_FINAL
                    EffectParts.CardFilter foeTraps = (c2, c) -> c.data.isTrap() && c.controller() == c2.opponent();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, foeTraps);
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, foeTraps);
                }).build()));

        // Serial Spell — Activate only when you activate one of your Normal Spell Cards. Discard all the cards in your hand to the
        // Graveyard. The effect of this card becomes the same as the Normal Spell Card.
        add(r, SimpleScript.of(49398568L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ownNormalSpellBelow(ctx) != null)
                .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> c != ctx.source()),
                        ctx -> List.copyOf(ctx.state().player(ctx.controller()).hand()).stream().filter(c -> c != ctx.source()).forEach(ctx::discard)))
                .target(Targeting.copying(ctx -> ownNormalSpellBelow(ctx) == null ? Targeting.NONE : ownNormalSpellBelow(ctx).effect().targeting()))
                .resolve(ctx -> ctx.copyResolution(ownNormalSpellBelow(ctx))).build()));

        // Harpies' Hunting Ground — All Winged Beast monsters gain 200 ATK/DEF. If any "Harpie Lady" or "Harpie Lady Sisters" is
        // Normal or Special Summoned: The player who conducted the Summon targets 1 Spell/Trap on the field; that player destroys
        // that target. (EDOPro : déclencheur obligatoire activé par le joueur qui a Invoqué, qui cible.)
        add(r, new SimpleScript(75782277L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("winged", EffectType.CONTINUOUS)
                        .aura(new EffectParts.StatAura((ctx, c) -> faceUp(c) && ctx.race(c) == MonsterRace.WINGED_BEAST, 200, 200)).build(),
                EffectDefinition.builder("hunt", EffectType.TRIGGER).destroysSpellTraps(ctx -> true)
                        .when(EffectParts.TriggerWhen.by((ctx, e) -> onFieldFaceUp(ctx.source()) && e instanceof DuelEvent.Summoned s
                                && harpieSummon(ctx, s), (ctx, e) -> ((DuelEvent.Summoned) e).player()))
                        .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));

        // Necklace of Command — When a monster you control that's equipped with this card is destroyed by battle, and this card is
        // sent to the Graveyard, you can either: ● Draw 1 card. OR ● Discard 1 random card from your opponent's hand.
        add(r, new SimpleScript(48576971L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                trackHolder("necklace"),
                EffectDefinition.builder("necklace#draw", EffectType.TRIGGER).optional().drawsCards()
                        .when(RdsScriptsG::necklaceLost)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build(),
                EffectDefinition.builder("necklace#discard", EffectType.TRIGGER).optional().makesDiscard()
                        .when((ctx, e) -> necklaceLost(ctx, e) && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> discardRandom(ctx, 1)).build())));

        // Fuh-Rin-Ka-Zan — When there are face-up WIND, WATER, FIRE and EARTH monster(s) on the field: Apply 1 of these effects.
        // ● Destroy all monsters your opponent controls. ● Destroy all Spell and Trap Cards your opponent controls. ● Discard 2
        // random cards from your opponent's hand. ● Draw 2 cards.
        add(r, new SimpleScript(1781310L, List.of(
                EffectDefinition.builder("fuh#monsters", CARD_ACTIVATION).threatensMonsters()
                        .condition(ctx -> fourAttributes(ctx) && !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                        .resolve(ctx -> ctx.destroyAll(List.copyOf(ctx.state().player(ctx.opponent()).monsters()))).build(),
                EffectDefinition.builder("fuh#spells", CARD_ACTIVATION).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> fourAttributes(ctx) && !spellTrapsOf(ctx, ctx.opponent()).isEmpty())
                        .resolve(ctx -> ctx.destroyAll(spellTrapsOf(ctx, ctx.opponent()))).build(),
                EffectDefinition.builder("fuh#discard", CARD_ACTIVATION).makesDiscard()
                        .condition(ctx -> fourAttributes(ctx) && ctx.state().player(ctx.opponent()).hand().size() >= 2)
                        .resolve(ctx -> discardRandom(ctx, 2)).build(),
                EffectDefinition.builder("fuh#draw", CARD_ACTIVATION).drawsCards()
                        .condition(ctx -> fourAttributes(ctx) && ctx.state().player(ctx.controller()).deck().size() >= 2)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build())));
    }

    private static List<CardInstance> copiesInDeck(EffectContext ctx, CardInstance m) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.name().equals(m.data.name()) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> mokeys(EffectContext ctx) {
        return named(ctx, ctx.state().player(ctx.controller()).monsters(), "Mokey Mokey").stream().filter(CardInstance::isFaceUp).toList();
    }

    private static List<CardInstance> sisters(EffectContext ctx) {
        return named(ctx, ctx.state().monstersOnField(), "Harpie Lady Sisters").stream().filter(CardInstance::isFaceUp).toList();
    }

    private static boolean harpieSummon(EffectContext ctx, DuelEvent.Summoned s) {
        CardInstance c = ctx.state().card(s.uid());
        return c != null && s.type() != SummonType.FLIP && (Filters.hasName(c, "Harpie Lady") || Filters.hasName(c, "Harpie Lady Sisters"));
    }

    /** Votre activation de Magie Normale juste en dessous dans la chaîne (Serial Spell), sinon null. */
    private static ChainLink ownNormalSpellBelow(EffectContext ctx) {
        ChainLink l = ctx.respondingTo();
        return l != null && l.controller() == ctx.controller() && l.effect().type() == CARD_ACTIVATION && l.source() != ctx.source()
                && l.source().data.isSpell() && l.source().data.spellType() == SpellType.NORMAL ? l : null;
    }
}
