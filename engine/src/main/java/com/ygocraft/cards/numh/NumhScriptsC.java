package com.ygocraft.cards.numh;

import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/** Number Hunters, lot C. */
final class NumhScriptsC {
    private NumhScriptsC() {}

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean xyz(CardInstance c) { return monsterUp(c) && c.data.isMonster() && c.data.monster().isXyz(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    static void register(CardScriptRegistry r) {
        // Chakra / Resurrection of Chakra
        r.register(SimpleScript.of(65393205L));
        r.register(MrlScripts.ritualSpell(39399168L, 65393205L));

        // Stoic Challenge
        CardFilter armed = (ctx, c) -> xyz(c) && ctx.overlayCount(c) > 0;
        CardFilter equipped = (ctx, c) -> c == ctx.equippedMonster(ctx.source());
        card(r, 37364101L,
                on("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().player(ctx.controller()).spellTraps().stream()
                                .noneMatch(c -> c != ctx.source() && c.isFaceUp() && c.data.id() == ctx.source().data.id()))
                        .target(Targeting.exactly(1, armed))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && armed.test(ctx, t)) {
                                ctx.equip(ctx.source(), t, 0, 0);
                            }
                        }),
                on("equip_only", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null || armed.test(ctx, m);
                }),
                on("might", EffectType.CONTINUOUS).scalingAura(equipped, ctx -> 600 * ctx.state().player(ctx.controller()).monsters()
                        .stream().mapToInt(ctx::overlayCount).sum(), ctx -> 0),
                on("double", EffectType.CONTINUOUS).restriction(RestrictionKind.DOUBLE_DAMAGE_IN_MONSTER_BATTLES, equipped),
                on("mute", EffectType.CONTINUOUS).restriction(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, equipped),
                on("expire", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null && p.timing() == null
                                && ctx.state().turnPlayer() == ctx.opponent() && ctx.source().zone().isOnField() && ctx.source().isFaceUp())
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.sendToGraveyard(ctx.source()); }),
                on("left", EffectType.TRIGGER).threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField() && ctx.equipHolderWhenItLeftTheField(ctx.source()) >= 0)
                        .resolve(ctx -> {
                            CardInstance held = ctx.state().card(ctx.equipHolderWhenItLeftTheField(ctx.source()));
                            if (held != null && held.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(held);
                        }));

        // CXyz Coach Lord Ultimatrainer
        card(r, 88754763L,
                on("untargetable", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED, Filters.self()),
                on("coach", EffectType.IGNITION).oncePerTurn().drawsCards().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> monsterUp(ctx.source()) && !ctx.state().player(ctx.controller()).deck().isEmpty()
                                && ctx.source().overlayUnits().stream().anyMatch(u -> u.data.isMonster() && u.data.monster().isXyz()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
                            if (deck.isEmpty()) return;
                            CardInstance top = deck.getFirst();
                            ctx.draw(ctx.controller(), 1);
                            CardInstance drawn = ctx.state().card(top.uid);
                            if (drawn == null || drawn.zone() != ZoneType.HAND) return;
                            ctx.reveal(drawn);
                            if (drawn.data.isMonster()) ctx.inflictDamage(ctx.opponent(), 800);
                        }));

        // Unformed Void
        card(r, 38180759L, on("absorb", EffectType.QUICK).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && ctx.state().turnPlayer() == ctx.opponent() && ctx.state().phase().isMain()
                        && ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(NumhScriptsC::xyz))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    if (!monsterUp(ctx.source())) return;
                    int sum = ctx.state().player(ctx.opponent()).monsters().stream().filter(NumhScriptsC::xyz)
                            .mapToInt(ctx::effectiveAtk).sum();
                    if (sum > 0) ctx.modifyStats(ctx.source(), sum, sum);
                }));

        // Overlay Capture
        CardFilter theirs = (ctx, c) -> xyz(c) && c.controller() == ctx.opponent() && ctx.overlayCount(c) > 0;
        CardFilter mine = (ctx, c) -> xyz(c) && c.controller() == ctx.controller();
        card(r, 74852810L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.oneEach(theirs, mine))
                .resolve(ctx -> {
                    CardInstance foe = null, own = null;
                    for (CardInstance t : ctx.targets()) {
                        if (!ctx.isStillValidTarget(t) || !xyz(t)) continue;
                        if (t.controller() == ctx.opponent()) foe = t; else own = t;
                    }
                    if (foe == null || ctx.overlayCount(foe) == 0) return;
                    ctx.detachMaterials(foe, ctx.overlayCount(foe));
                    if (own != null && ctx.source().zone().isOnField()) ctx.attachMaterial(ctx.source(), own);
                }));

        // Blue Mountain Butterspy
        card(r, 54582424L,
                on("no_synchro", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SYNCHRO_MATERIAL, Filters.self()),
                on("flutter", EffectType.TRIGGER).optional().canMissTiming().fromHand().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.controller() || ctx.source().zone() != ZoneType.HAND
                                    || s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            return m != null && monsterUp(m) && ctx.race(m) == MonsterRace.WARRIOR;
                        })
                        .condition(NumhScriptsC::canFlutter)
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && canFlutter(ctx))
                                ctx.specialSummonProperly(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));
    }

    private static boolean canFlutter(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummonedProperly(ctx.source());
    }
}
