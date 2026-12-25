package com.ygocraft.cards.dt05;

import com.ygocraft.cards.crv.CrvScriptsC;
import com.ygocraft.cards.fusion.FusionScripts;
import com.ygocraft.cards.psv.PsvScripts;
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
import com.ygocraft.engine.effect.EffectParts.CostChoice;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Duel Terminal 5a, lot D : Chevaliers-Gemmes et Laval (+ Eternal Drought, GLD4). */
final class Dt05ScriptsD {
    private Dt05ScriptsD() {}

    static final CardData LAVAL_TOKEN = CardData.monster(47658965L, "Laval Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.FIRE, MonsterRace.PYRO, 1, 0, 0), "");


    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter filter) { return on(key, CONTINUOUS).restriction(kind, filter).build(); }

    private static EffectDefinition properOnly() { return rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean laval(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Laval"); }

    private static boolean gemKnight(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Gem-Knight"); }

    private static List<CardInstance> myMonsters(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static List<CardInstance> upLavals(EffectContext ctx) { return myMonsters(ctx).stream().filter(c -> c.isFaceUp() && laval(c)).toList(); }

    private static long lavalsInGrave(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(Dt05ScriptsD::laval).count();
    }

    /** « N or more "Laval" monsters with different names in your Graveyard ». */
    private static boolean lavalNames(EffectContext ctx, int n) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(Dt05ScriptsD::laval).map(c -> c.data.name()).distinct().count() >= n;
    }

    private static List<CardInstance> banishableLavals(EffectContext ctx) { return ctx.banishableGraveyardMonsters((c2, c) -> laval(c)); }

    private static Cost banishLaval() {
        return Cost.choose("ygocraft.select.banish_cost", Dt05ScriptsD::banishableLavals, 1, (ctx, chosen) -> chosen.forEach(ctx::banish));
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && List.of(types).contains(s.type());
    }

    private static boolean sentFromField(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(f).toList();
    }

    /** Destruction au combat par cette carte : renvoie le monstre adverse détruit par cet événement. */
    private static CardInstance victim(EffectContext ctx, int uid) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> c.uid == uid).map(c -> ctx.state().card(c.uid))
                .filter(c -> c != null && c.owner == ctx.opponent()).findFirst().orElse(null);
    }

    static void register(CardScriptRegistry r) {
        // Gem-Knight Alexandrite — You can Tribute this card; Special Summon 1 "Gem-Knight" Normal Monster from your Deck.
        CardFilter normalGem = (ctx, c) -> gemKnight(c) && c.data.isNormalMonster() && ctx.canBeSpecialSummoned(c);
        r.register(SimpleScript.of(90019393L, on("call", IGNITION).specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && !deck(ctx, c -> normalGem.test(ctx, c)).isEmpty())
                .cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    var found = deck(ctx, c -> normalGem.test(ctx, c));
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Gem-Armadillo — When this card is Normal Summoned: You can add 1 "Gem-Knight" monster from your Deck to your hand.
        r.register(SimpleScript.of(27004302L, on("search", TRIGGER).optional()
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.NORMAL, SummonType.TRIBUTE))
                .condition(ctx -> !deck(ctx, Dt05ScriptsD::gemKnight).isEmpty())
                .resolve(ctx -> {
                    var found = deck(ctx, Dt05ScriptsD::gemKnight);
                    if (found.isEmpty()) return;
                    ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Gem-Merchant — During the Damage Step, when a face-up EARTH Normal Monster you control attacks or is attacked: You can
        // send this card from your hand to the Graveyard; that monster gains 1000 ATK and DEF until the End Phase.
        r.register(SimpleScript.of(53408006L, on("gift", QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().battleStep() == BattleStep.DAMAGE && merchantTarget(ctx) != null)
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> {
                    ctx.setCostValue(merchantTarget(ctx).uid);
                    ctx.sendToGraveyard(ctx.source());
                }))
                .resolve(ctx -> {
                    CardInstance m = ctx.state().card(ctx.costValue());
                    if (m != null && monsterUp(m)) ctx.modifyStatsUntil(m, 1000, 1000, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Laval Miller — When this card is destroyed by battle and sent to the Graveyard: You can send 2 "Laval" monsters from
        // your Deck to the Graveyard.
        r.register(SimpleScript.of(89893715L, on("mill", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> deck(ctx, Dt05ScriptsD::laval).size() >= 2)
                .resolve(ctx -> {
                    var found = deck(ctx, Dt05ScriptsD::laval);
                    if (found.size() < 2) return;
                    ctx.select("ygocraft.select.send_to_graveyard", found, 2, 2).forEach(ctx::sendToGraveyard);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Soaring Eagle Above the Searing Land
        r.register(SimpleScript.of(26381750L, on("soar", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source());
                })
                .condition(ctx -> lavalNames(ctx, 3))
                .resolve(ctx -> {
                    CardInstance me = ctx.state().card(ctx.source().uid);
                    if (me == null || me.zone() != ZoneType.GRAVEYARD || !lavalNames(ctx, 3) || !ctx.canBeSpecialSummoned(me)
                            || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    if (ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me))) ctx.banishWhenItLeaves(ctx.state().card(me.uid));
                }).build()));

        // Laval Warrior — When this card destroys an opponent's monster by battle: inflict damage equal to its original ATK
        // (4 "Laval" names in your Graveyard to activate and to resolve).
        r.register(SimpleScript.of(52786469L, on("burn", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && monsterUp(ctx.source()) && victim(ctx, d.uid()) != null)
                .condition(ctx -> lavalNames(ctx, 4))
                .resolve(ctx -> {
                    var dead = ctx.destroyedByBattleThisTurn(ctx.source());
                    if (!lavalNames(ctx, 4) || dead.isEmpty()) return;
                    CardInstance c = ctx.state().card(dead.getLast().uid);
                    if (c != null && c.data.isMonster()) ctx.inflictDamage(ctx.opponent(), ctx.originalAtk(c));
                }).build()));

        // Prominence, Molten Swordsman
        r.register(SimpleScript.of(89770167L, on("heat", QUICK).oncePerTurn().allowedInDamageStep()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(banishLaval())
                .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 300, 0, EffectContext.Until.END_OF_TURN); }).build()));

        // Laval Forest Sprite
        r.register(SimpleScript.of(15169262L, on("blaze", TRIGGER).allowedInDamageStep()
                .when(Dt05ScriptsD::sentFromField)
                .resolve(ctx -> {
                    int bonus = 200 * (int) lavalsInGrave(ctx);
                    upLavals(ctx).forEach(c -> ctx.modifyStatsUntil(c, bonus, 0, EffectContext.Until.END_OF_TURN));
                }).build()));

        // Kayenn, the Master Magma Blacksmith
        r.register(SimpleScript.of(51554871L, on("grave_forge", IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !upLavals(ctx).isEmpty())
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())))
                .resolve(ctx -> upLavals(ctx).forEach(c -> ctx.modifyStats(c, 400, 0))).build()));

        // Laval Burner
        r.register(SimpleScript.of(88958576L, on("procedure", CONTINUOUS)
                .handSpecialSummon((ctx, mats) -> mats.isEmpty() && lavalNames(ctx, 3)).build()));

        // Laval Judgment Lord
        Cost lord = banishLaval();
        r.register(SimpleScript.of(14047624L, on("judge", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.banish_cost", Dt05ScriptsD::banishableLavals, 1, (ctx, chosen) -> {
                    lord.pay(ctx, chosen);
                    ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                }))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build()));

        // Gem-Knight Ruby
        r.register(new SimpleScript(76614340L, List.of(properOnly(),
                rule("pierce", RestrictionKind.PIERCING, Filters.self()),
                on("absorb", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> myMonsters(ctx).stream()
                                .filter(c -> c != ctx.source() && c.isFaceUp() && Filters.isArchetype(c, "Gem-")).toList(), 1, (ctx, chosen) -> {
                            ctx.setCostValue(ctx.effectiveAtk(chosen.getFirst()));
                            ctx.tribute(chosen.getFirst());
                        }))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                        }).build())));

        // Gem-Knight Aquamarine
        r.register(new SimpleScript(13108445L, List.of(properOnly(), PsvScripts.restAfterAttacking(),
                on("tide", TRIGGER).allowedInDamageStep().when(Dt05ScriptsD::sentFromField)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build())));

        // Gem-Knight Topaz
        r.register(new SimpleScript(49597193L, List.of(properOnly(),
                rule("twice", RestrictionKind.SECOND_ATTACK, Filters.self()), FusionScripts.skydive())));

        // Lavalval Dragon
        r.register(SimpleScript.of(75991898L, on("recycle", IGNITION)
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.shuffle_into_deck", ctx -> ctx.state().player(ctx.controller()).graveyard().stream()
                        .filter(c -> laval(c) && !c.data.isExtraDeck()).toList(), 2,
                        (ctx, chosen) -> chosen.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Laval the Greater
        r.register(new SimpleScript(12986807L, List.of(
                on("toll", TRIGGER).when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                        .resolve(ctx -> {
                            var hand = ctx.state().player(ctx.controller()).hand();
                            if (!hand.isEmpty())
                                ctx.select("ygocraft.select.send_to_graveyard", List.copyOf(hand), 1, 1).forEach(ctx::sendToGraveyard);
                        }).build(),
                rule("instead", RestrictionKind.GRAVE_BANISH_SUBSTITUTE_VS_EFFECT,
                        (ctx, c) -> c == ctx.source() || c.zone() == ZoneType.GRAVEYARD && laval(c)))));

        // Gem-Knight Fusion
        CardFilter gemFusion = (ctx, c) -> Filters.isArchetype(c, "Gem-Knight");
        r.register(SimpleScript.of(1264319L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> CrvScriptsC.canFuse(ctx, gemFusion, false))
                        .resolve(ctx -> CrvScriptsC.fuse(ctx, gemFusion, false)).build(),
                on("grave_return", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.banishableGraveyardMonsters((c2, c) -> gemKnight(c)), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            CardInstance me = ctx.state().card(ctx.source().uid);
                            if (me != null && me.zone() == ZoneType.GRAVEYARD) ctx.returnToHand(me);
                        }).build()));

        // Searing Fire Wall
        r.register(SimpleScript.of(47658964L, on("activate", CARD_ACTIVATION).specialSummons()
                .cost(new Cost() {
                    public boolean canPay(EffectContext ctx) { return choice(ctx).max() > 0; }
                    public void pay(EffectContext ctx) { throw new IllegalStateException("choice cost paid without a choice"); }
                    public CostChoice choice(EffectContext ctx) {
                        var lavals = banishableLavals(ctx);
                        return new CostChoice("ygocraft.select.banish_cost", lavals, 1, Math.min(lavals.size(), ctx.freeMonsterZoneCodes().stream()
                                .filter(z -> z / 5 == ctx.controller()).toList().size()));
                    }
                    @Override public void pay(EffectContext ctx, List<CardInstance> chosen) {
                        chosen.forEach(ctx::banish);
                        ctx.setCostValue(chosen.size());
                    }
                })
                .resolve(ctx -> {
                    for (int i = 0; i < ctx.costValue(); i++)
                        if (!ctx.specialSummonToken(LAVAL_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                }).build()));

        // Gem-Enhancement
        CardFilter gemInGrave = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && gemKnight(c) && ctx.canBeSpecialSummoned(c);
        r.register(SimpleScript.of(41777L, on("activate", CARD_ACTIVATION).specialSummons()
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> myMonsters(ctx).stream().filter(Dt05ScriptsD::gemKnight).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .target(Targeting.exactly(1, gemInGrave).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));

        // Molten Whirlwind Wall
        r.register(SimpleScript.of(37436476L, on("activate", CARD_ACTIVATION).build(),
                on("wall", CONTINUOUS).scalingAura((ctx, c) -> c.controller() == ctx.controller() && monsterUp(c) && laval(c),
                        ctx -> 100 * (int) lavalsInGrave(ctx), ctx -> 0).build()));

        // Eternal Drought (GLD4) — Destroy all face-up Fish-Type monsters on the field.
        r.register(SimpleScript.of(56606928L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !fish(ctx).isEmpty())
                .resolve(ctx -> ctx.destroyAll(fish(ctx))).build()));
    }

    private static List<CardInstance> fish(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.FISH).toList();
    }

    private static CardInstance merchantTarget(EffectContext ctx) {
        for (CardInstance c : new CardInstance[]{ctx.attacker(), ctx.attackTarget()})
            if (c != null && c.controller() == ctx.controller() && monsterUp(c) && c.isNormalMonster() && ctx.hasAttribute(c, Attribute.EARTH)) return c;
        return null;
    }
}
