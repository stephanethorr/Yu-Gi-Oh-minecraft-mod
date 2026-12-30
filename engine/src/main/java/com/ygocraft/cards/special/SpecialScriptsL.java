package com.ygocraft.cards.special;

import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.special.SpecialScriptsJ.cannotNormalSummon;
import static com.ygocraft.cards.special.SpecialScriptsJ.onlyProperly;
import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Janvier à mai 2005 : Structure Decks 1 à 4, WC5, avant-premières FET et TLM, DL7. */
final class SpecialScriptsL {
    private SpecialScriptsL() {}

    static void register(CardScriptRegistry r) {
        // Red-Eyes Darkness Dragon — en Sacrifiant 1 « Red-Eyes Black Dragon » ; +300 ATK par Dragon de votre Cimetière.
        r.register(new SimpleScript(96561011L, List.of(tributing("Red-Eyes Black Dragon"), onlyProperly(),
                EffectDefinition.builder("darkness", CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * (int) me(ctx).graveyard().stream()
                        .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON).count(), ctx -> 0).build())));
        // Vampire Genesis — en bannissant 1 « Vampire Lord » contrôlé ; défaussez 1 Zombie : ressuscite 1 Zombie de Niveau inférieur.
        r.register(new SimpleScript(22056710L, List.of(
                EffectDefinition.builder("procedure", CONTINUOUS).banishingProcedure(1, (ctx, c) -> Filters.hasName(c, "Vampire Lord")).build(),
                rule("from_field", RestrictionKind.PROCEDURE_BANISHES_FROM_FIELD, (ctx, c) -> false), onlyProperly(),
                EffectDefinition.builder("genesis", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream()
                                .filter(h -> zombie(ctx, h) && me(ctx).graveyard().stream().anyMatch(g -> raisable(ctx, g) && ctx.levelAtMost(g, ctx.level(h) - 1))).toList(), 1,
                                (ctx, chosen) -> {
                                    ctx.setCardCounter(ctx.source(), "level", ctx.level(chosen.getFirst()));
                                    ctx.setCardCounter(ctx.source(), "turn", ctx.state().turnNumber());
                                    ctx.discard(chosen.getFirst());
                                }))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && raisable(ctx, c)
                                && (ctx.cardCounter(ctx.source(), "turn") != ctx.state().turnNumber() || ctx.levelAtMost(c, ctx.cardCounter(ctx.source(), "level") - 1))).chosenAfterCost())
                        .resolve(ctx -> {
                            if (ctx.targets().isEmpty() || !ctx.isStillValidTarget(ctx.target(0))) return;
                            ctx.specialSummon(ctx.target(0), ctx.controller(), ctx.choosePosition(ctx.target(0)));
                        }).build())));
        // Silent Swordsman LV7 — Invoqué par « Silent Swordsman LV5 » ; annule les effets des Magies sur le Terrain.
        r.register(new SimpleScript(37267041L, List.of(cannotNormalSummon(), onlyProperly(), rule("silence", RestrictionKind.NEGATE_SPELLS, (ctx, c) -> false))));
        // Kaibaman — Sacrifiez cette carte : Invoque « Blue-Eyes White Dragon » de la main.
        r.register(SimpleScript.of(34627841L, EffectDefinition.builder("kaiba", IGNITION).specialSummons()
                .condition(ctx -> !blueEyes(ctx).isEmpty())
                .cost(EffectParts.Cost.tributeSelf())
                .resolve(ctx -> {
                    List<CardInstance> found = blueEyes(ctx);
                    if (!found.isEmpty()) ctx.specialSummon(found.getFirst(), ctx.controller(), ctx.choosePosition(found.getFirst()));
                }).build()));
        // Mind Control — contrôle jusqu'à l'End Phase ; ni attaque, ni Sacrifice.
        r.register(SimpleScript.of(37520316L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.takeControl(t, EffectContext.Until.END_OF_TURN)) return;
                    ctx.forbidAttackUntilTurn(t, ctx.state().turnNumber());
                    ctx.forbidTributeThisTurn(t);
                }).build()));
        // Cyber Harpie Lady — seulement un nom (« Harpie Lady », voir Filters.hasName).
        r.register(new SimpleScript(80316585L, List.of()));
        // Toon Goblin Attack Force.
        r.register(new SimpleScript(15270885L, SpecialScriptsK.toon(PsvScripts.restAfterAttacking())));
        // Infernal Flame Emperor — Invoqué par Sacrifice : bannit jusqu'à 5 FEU du Cimetière, détruit autant de Magies/Pièges.
        r.register(new SimpleScript(19847532L, List.of(rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                EffectDefinition.builder("inferno", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                        .condition(ctx -> !fires(ctx).isEmpty() && !spellTraps(ctx).isEmpty())
                        .destroysSpellTraps(ctx -> !spellTraps(ctx).isEmpty())
                        .threatensTraps((ctx, p) -> ctx.state().player(p).spellTraps().stream().anyMatch(c -> c.data.isTrap()))
                        .resolve(ctx -> {
                            List<CardInstance> fires = fires(ctx), cards = spellTraps(ctx);
                            int max = Math.min(5, Math.min(fires.size(), cards.size()));
                            if (max == 0) return;
                            List<CardInstance> banished = ctx.select("ygocraft.select.banish_graveyard", fires, 1, max);
                            List<CardInstance> destroyed = ctx.select("ygocraft.select.destroy", cards, banished.size(), banished.size());
                            banished.forEach(ctx::banish);
                            ctx.destroyAll(destroyed);
                        }).build())));
        // Ocean Dragon Lord - Neo-Daedalus — envoyez « Umi » : toutes les autres cartes des mains et du Terrain vont au Cimetière.
        r.register(new SimpleScript(10485110L, List.of(tributing("Levia-Dragon - Daedalus"), onlyProperly(),
                EffectDefinition.builder("deluge", IGNITION).threatensMonsters((ctx, below) -> ctx.state().monstersOnField().size() > 1)
                        .cost(EffectParts.Cost.sending(EffectParts.Cost.of(ctx -> umi(ctx) != null, ctx -> ctx.sendToGraveyard(umi(ctx))), ctx -> java.util.Arrays.asList(umi(ctx))))
                        .resolve(ctx -> ctx.state().allCards().stream().filter(c -> c != ctx.source() && (c.zone().isOnField() || c.zone() == ZoneType.HAND))
                                .toList().forEach(ctx::sendToGraveyard)).build())));
        // Amazoness Chain Master — détruite au combat : payez 1500 LP, prenez 1 monstre de la main adverse.
        r.register(SimpleScript.of(29654737L, EffectDefinition.builder("chain", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .cost(EffectParts.Cost.payLp(1500))
                .resolve(ctx -> {
                    List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                    List<CardInstance> monsters = hand.stream().filter(c -> c.data.isMonster()).toList();
                    List<CardInstance> chosen = monsters.isEmpty() ? List.of() : ctx.selectRevealed("ygocraft.select.add_to_hand", monsters, 1, 1);
                    for (CardInstance c : hand) if (!c.data.isMonster()) ctx.reveal(c);
                    chosen.forEach(c -> ctx.giveToHandOf(c, ctx.controller()));
                }).build()));
    }

    private static EffectDefinition tributing(String name) {
        return EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 1 && Filters.hasName(mats.getFirst(), name)).build();
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean zombie(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.ZOMBIE; }

    private static boolean raisable(EffectContext ctx, CardInstance c) { return zombie(ctx, c) && ctx.canBeSpecialSummoned(c); }

    private static List<CardInstance> blueEyes(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> Filters.hasName(c, "Blue-Eyes White Dragon") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> fires(EffectContext ctx) {
        return ctx.banishableGraveyardMonsters((c2, c) -> c2.hasAttribute(c, Attribute.FIRE));
    }

    private static List<CardInstance> spellTraps(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(ctx.state().player(0).spellTraps());
        out.addAll(ctx.state().player(1).spellTraps());
        return out;
    }

    /** Un « Umi » face recto que vous contrôlez (A Legendary Ocean compris). */
    private static CardInstance umi(EffectContext ctx) {
        return me(ctx).spellTraps().stream().filter(c -> c.isFaceUp() && Filters.hasName(c, "Umi")).findFirst().orElse(null);
    }
}
