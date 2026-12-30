package com.ygocraft.cards.tshd;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** The Shining Darkness, lot F. */
final class TshdScriptsF {
    private TshdScriptsF() {}

    static void register(CardScriptRegistry r) {
        // Card Breaker — seulement en envoyant 1 carte de sa Zone Magie/Piège, en Attaque face recto.
        SummonProcedure send = SummonProcedure.sendingEach((ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.controller() == ctx.controller());
        r.register(SimpleScript.of(51047350L,
                EffectDefinition.builder("breach", CONTINUOUS).procedure(new SummonProcedure(send.materials(), false, send.banishCount(),
                        send.banishFilter(), false, false, send.banishEach(), false, true, true)).build(),
                EffectDefinition.builder("only", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()).build()));
        // Second Booster — se Sacrifie : 1 de vos monstres en Attaque face recto gagne 1500 ATK jusqu'à la End Phase.
        r.register(SimpleScript.of(88032368L, EffectDefinition.builder("boost", IGNITION)
                .cost(Cost.tributeSelf())
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && c.controller() == ctx.controller() && c.position() == BattlePosition.FACE_UP_ATTACK))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStatsUntil(t, 1500, 0, EffectContext.Until.END_OF_TURN);
                }).build()));
        // Archfiend Interceptor — face recto en Attaque : 500 dommages à chaque déclaration d'attaque adverse.
        r.register(SimpleScript.of(14430063L, EffectDefinition.builder("intercept", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && ctx.source().zone() == ZoneType.MONSTER_ZONE
                        && ctx.source().position() == BattlePosition.FACE_UP_ATTACK
                        && ctx.state().card(a.attackerUid()) != null && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));
        // Biofalcon — une de vos Machines détruite au combat : ajoute une Machine d'ATK 1000 ou moins.
        r.register(SimpleScript.of(74130411L, EffectDefinition.builder("scout", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() != ctx.source().uid
                        && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp() && ownMachine(ctx, d.uid()))
                .condition(ctx -> !lightParts(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> in = lightParts(ctx);
                    if (in.isEmpty()) return;
                    ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", in, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
        // Delta Tri — détruit un monstre adverse au combat : équipe une Union du Cimetière, OU renvoie 1 Machine LUMIÈRE et pioche.
        r.register(SimpleScript.of(12079734L,
                EffectDefinition.builder("delta#equip", TRIGGER).allowedInDamageStep()
                        .when(TshdScriptsF::selfKilled)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.canUnionEquipTo(c, ctx.source()) && ctx.unionAccepts(c, ctx.source())))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.unionEquip(ctx.target(0), ctx.source());
                        }).build(),
                EffectDefinition.builder("delta#recycle", TRIGGER).allowedInDamageStep().drawsCards()
                        .when(TshdScriptsF::selfKilled)
                        .target(Targeting.exactly(1, Filters.controlledByYou().and(Filters.faceUpMonster())
                                .and((ctx, c) -> ctx.race(c) == MonsterRace.MACHINE && ctx.hasAttribute(c, Attribute.LIGHT))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.sendToDeckBottom(t);
                            ctx.shuffleDeck(t.owner);
                            ctx.then();
                            ctx.draw(ctx.controller(), 1);
                        }).build()));
        // Trigon — Union Machine ; le monstre équipé qui détruit au combat fait revenir une Machine LUMIÈRE de Niveau 4 ou moins.
        r.register(new SimpleScript(48568432L, MfcScripts.union(Filters.faceUpMonster().and(Filters.race(MonsterRace.MACHINE)), 0, 0,
                false, true, EffectDefinition.builder("reload", TRIGGER).specialSummons()
                        .when((ctx, e) -> {
                            CardInstance h = ctx.unionHolder(ctx.source());
                            return h != null && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                    && ctx.destroyedByBattleThisTurn(h).stream().anyMatch(v -> v.uid == d.uid() && v.owner == ctx.opponent());
                        })
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !revivable(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> in = revivable(ctx);
                            if (in.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", in, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                        }).build())));
        // Dragon Laser — envoie le « Trigon » équipé à un « Delta Tri » : détruit tous les monstres adverses.
        CardFilter loaded = (ctx, c) -> Filters.hasName(c, "Trigon") && c.controller() == ctx.controller()
                && ctx.unionHolder(c) != null && ctx.unionHolder(c).isFaceUp() && Filters.hasName(ctx.unionHolder(c), "Delta Tri");
        r.register(SimpleScript.of(29228350L, EffectDefinition.builder("laser", CARD_ACTIVATION)
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> ctx.state().allCards().stream().filter(c -> loaded.test(ctx, c)).toList(), 1,
                        (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst()))))
                .resolve(ctx -> ctx.destroyAll(List.copyOf(ctx.state().player(ctx.opponent()).monsters()))).build()));
    }

    private static boolean ownMachine(EffectContext ctx, int uid) {
        return ctx.battleLossesThisTurn().stream().anyMatch(c -> c.uid == uid && c.data.isMonster()
                && c.data.monster().race() == MonsterRace.MACHINE && ctx.state().card(uid) != null
                && ctx.state().card(uid).zone() == ZoneType.GRAVEYARD);
    }

    private static List<CardInstance> lightParts(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().race() == MonsterRace.MACHINE && c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1000).toList();
    }

    private static boolean selfKilled(EffectContext ctx, DuelEvent e) {
        return ctx.source().zone() == ZoneType.MONSTER_ZONE && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(v -> v.uid == d.uid() && v.owner == ctx.opponent());
    }

    private static List<CardInstance> revivable(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster() && ctx.levelAtMost(c, 4)
                && ctx.race(c) == MonsterRace.MACHINE && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.canBeSpecialSummoned(c)).toList();
    }
}
