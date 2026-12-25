package com.ygocraft.cards.gaov;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Galactic Overlord, lot H. */
final class GaovScriptsH {
    private GaovScriptsH() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> mine(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static boolean summoned(DuelEvent e, EffectContext ctx, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && java.util.Arrays.asList(types).contains(s.type());
    }

    private static boolean sentFromFieldToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    private static boolean warriorsOnly(EffectContext ctx) {
        return mine(ctx).stream().filter(CardInstance::isFaceUp).allMatch(c -> ctx.race(c) == MonsterRace.WARRIOR);
    }

    static void register(CardScriptRegistry r) {
        // Lightray Gearfried — procédure avec 5+ monstres LUMIÈRE de noms différents au Cimetière ; annule une Magie/un Piège.
        add(r, 4722253L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).graveyard().stream()
                        .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.LIGHT))
                        .map(c -> c.data.name()).distinct().count() >= 5),
                on("proper", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                on("negate", QUICK).oncePerTurn().allowedInDamageStep()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null
                                && ctx.respondingTo().effect().type() == CARD_ACTIVATION
                                && (ctx.respondingTo().source().data.isSpell() || ctx.respondingTo().source().data.isTrap())
                                && warriorsOnly(ctx))
                        .destroysSpellTraps(ctx -> true)
                        .cost(Cost.choose("ygocraft.select.banish", ctx -> ctx.state().player(ctx.controller()).graveyard().stream()
                                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            if (warriorsOnly(ctx) && ctx.negateActivationOnly(ctx.respondingTo())) ctx.destroyAnywhere(ctx.respondingTo().source());
                        }));

        // Trial and Tribulation — 1 activation par tour ; à la End Phase, selon les monstres Sacrifiés ce tour.
        // shortcut: l'application passe par un déclencheur obligatoire du Cimetière (un effet différé ne peut pas faire choisir)
        add(r, 26285788L, on("activate", CARD_ACTIVATION)
                        .condition(ctx -> !ctx.usedOncePerDuel("trial:" + ctx.state().turnNumber()))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedOncePerDuel("trial:" + ctx.state().turnNumber())))
                        .resolve(ctx -> ctx.markUsedOncePerDuel("trial_due:" + ctx.state().turnNumber())),
                on("apply", TRIGGER).drawsCards().destroysSpellTraps(ctx -> true).threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null
                                && p.timing() == null && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.usedOncePerDuel("trial_due:" + ctx.state().turnNumber())
                                && ctx.monstersTributedThisTurn(ctx.controller()) > 0)
                        .resolve(ctx -> {
                            int n = ctx.monstersTributedThisTurn(ctx.controller());
                            if (n == 1) ctx.draw(ctx.controller(), 1);
                            else if (n == 2) {
                                List<CardInstance> grave = ctx.state().player(ctx.controller()).graveyard().stream()
                                        .filter(c -> c.data.isMonster()).toList();
                                int k = Math.min(2, grave.size());
                                if (k > 0) ctx.select("ygocraft.select.add_to_hand", grave, k, k).forEach(ctx::returnToHand);
                            } else {
                                List<CardInstance> up = ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp()).toList();
                                if (!up.isEmpty()) ctx.destroyAll(ctx.select("ygocraft.select.destroy", up, 1, Math.min(3, up.size())));
                            }
                        }));

        // Jumbo Drill — +1 Niveau à vos Machines à l'Invocation Normale ; perçant ; passe en Défense après avoir attaqué.
        add(r, 42851643L,
                on("levels", TRIGGER).optional()
                        .when((ctx, e) -> summoned(e, ctx, SummonType.NORMAL, SummonType.TRIBUTE))
                        .resolve(ctx -> mine(ctx).stream().filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.MACHINE && ctx.level(c) > 0)
                                .forEach(c -> ctx.setCardCounter(c, EffectContext.LEVEL_COUNTER, ctx.cardCounter(c, EffectContext.LEVEL_COUNTER) + 1))),
                on("pierce", CONTINUOUS).restriction(RestrictionKind.PIERCING, Filters.self()),
                on("mark", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), "drill", ctx.state().turnNumber());
                }),
                on("tired", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && monsterUp(ctx.source()) && ctx.cardCounter(ctx.source(), "drill") == ctx.state().turnNumber()
                                && ctx.source().position().isAttack())
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), "drill", 0);
                            if (monsterUp(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Tasuke Knight — du Cimetière, main vide, sur une attaque adverse : revient puis met fin à la Battle Phase (1 fois par Duel).
        add(r, 86039057L, on("rescue", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && ctx.source().zone() == ZoneType.GRAVEYARD
                        && ctx.state().card(a.attackerUid()) != null && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                .condition(ctx -> ctx.state().player(ctx.controller()).hand().isEmpty() && !ctx.usedOncePerDuel("tasuke")
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedOncePerDuel("tasuke")))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD
                            && ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()))) ctx.endBattlePhase();
                }));

        // Bound Wand — Magicien avec Niveau, +Niveau x 100 ; monstre détruit par l'adversaire : il revient.
        r.register(new SimpleScript(53610653L, List.of(
                LobScripts.equipOnlyTo((ctx, c) -> ctx.race(c) == MonsterRace.SPELLCASTER && ctx.level(c) > 0),
                MrdScripts.equipActivation((ctx, c) -> ctx.race(c) == MonsterRace.SPELLCASTER && ctx.level(c) > 0, 0, 0),
                on("power", CONTINUOUS).scalingAura((ctx, c) -> Integer.valueOf(c.uid).equals(ctx.source().equippedToUid()), ctx -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null ? 0 : 100 * ctx.level(m);
                }, ctx -> 0).build(),
                on("memory", CONTINUOUS).onEvent((ctx, e) -> {
                    if (ctx.source().equippedToUid() != null) ctx.setCardCounter(ctx.source(), "wand", ctx.source().equippedToUid() + 1);
                }).build(),
                on("return", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> sentFromFieldToGrave(ctx, e) && wandHolder(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance m = wandHolder(ctx);
                            if (m != null && ctx.canBeSpecialSummoned(m)) ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                        }).build())));

        // Dimension Slice — monstre(s) Invoqué(s) Spécialement chez vous : bannit un monstre adverse (le jour de la Pose si Xyz).
        add(r, 73632127L,
                on("set_turn", CONTINUOUS).restriction(RestrictionKind.ACTIVATES_THE_TURN_SET, (ctx, c) -> c == ctx.source()
                        && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.XYZ
                                && s.player() == ctx.controller())),
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.type().isSpecial()
                                && s.player() == ctx.controller()))
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }));

        // Cameraclops — début de la Damage Step : détruit le monstre face recto attaqué dont la DEF dépasse son ATK.
        add(r, 5244497L, on("gaze", TRIGGER).allowedInDamageStep().threatensMonsters()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && stared(ctx) != null)
                .resolve(ctx -> {
                    CardInstance t = stared(ctx);
                    if (t != null) ctx.destroy(t);
                }));

        // Shining Elf — Invocation adverse : détachez 1 Matériel ; ces monstres perdent 500 ATK.
        add(r, 97170107L, on("dim", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type() != SummonType.FLIP
                        && ctx.state().damageTiming() == null && monsterUp(ctx.source()))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    for (DuelEvent e : ctx.triggerEvents()) {
                        if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.opponent() || s.type() == SummonType.FLIP) continue;
                        CardInstance c = ctx.state().card(s.uid());
                        if (c != null && monsterUp(c)) ctx.modifyStats(c, -500, 0);
                    }
                }));

        // Storm — détruit vos Magies/Pièges puis autant de ceux de l'adversaire.
        add(r, 13210191L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !others(ctx).isEmpty())
                .destroysSpellTraps(ctx -> true)
                .resolve(ctx -> {
                    List<CardInstance> own = others(ctx);
                    ctx.destroyAll(own);
                    int n = (int) own.stream().filter(c -> !c.zone().isOnField()).count();
                    ctx.andThen(next -> {
                        List<CardInstance> theirs = next.state().player(next.opponent()).spellTraps();
                        int k = Math.min(n, theirs.size());
                        if (k == 0) return;
                        next.destroyAll(k == theirs.size() ? theirs : next.select("ygocraft.select.destroy", theirs, k, k));
                    });
                }));

        // Moonlit Papillon — envoyé du Terrain au Cimetière : 1 « Butterspy » de Niveau 4 ou moins du Deck.
        add(r, 16366944L, on("flutter", TRIGGER).optional().specialSummons()
                .when(GaovScriptsH::sentFromFieldToGrave)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !butterspies(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = butterspies(ctx);
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    BattlePosition pos = ctx.choosePosition(c);
                    ctx.specialSummon(c, ctx.controller(), pos);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Nitwit Outwit — défaussez 1 monstre : la cible perd son ATK d'origine.
        add(r, 49204190L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c)))
                .cost(Cost.choose("ygocraft.select.discard", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.isMonster()).toList(), 1, (ctx, chosen) -> {
                    ctx.setCostValue(Math.max(0, ctx.originalAtk(chosen.getFirst())));
                    chosen.forEach(ctx::discard);
                }))
                .resolve(ctx -> {
                    if (ctx.isStillValidTarget(ctx.target(0)) && monsterUp(ctx.target(0))) ctx.modifyStats(ctx.target(0), -ctx.costValue(), 0);
                }));

        // Falling Current — votre monstre prend le Niveau déclaré (1 à 3).
        add(r, 26099457L, on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && ctx.level(c) > 0))
                .cost(Cost.declaring("ygocraft.select.level", ctx -> List.of("ygocraft.option.number_1", "ygocraft.option.number_2",
                        "ygocraft.option.number_3")))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER)
                            + ctx.costValue() + 1 - ctx.level(t));
                }));
    }

    private static CardInstance wandHolder(EffectContext ctx) {
        int uid = ctx.previousCardCounter(ctx.source(), "wand") - 1;
        CardInstance m = uid < 0 ? null : ctx.state().card(uid);
        return m != null && m.zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(m) && ctx.destroyedBy(m) == ctx.opponent() ? m : null;
    }

    private static CardInstance stared(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return monsterUp(ctx.source()) && ctx.attacker() == ctx.source() && t != null && monsterUp(t)
                && ctx.effectiveDef(t) > ctx.effectiveAtk(ctx.source()) ? t : null;
    }

    private static List<CardInstance> others(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).spellTraps().stream().filter(c -> c != ctx.source()).toList();
    }

    private static List<CardInstance> butterspies(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && c.data.name().contains("Butterspy")
                && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)).toList();
    }
}
