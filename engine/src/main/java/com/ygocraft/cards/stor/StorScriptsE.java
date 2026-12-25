package com.ygocraft.cards.stor;

import com.ygocraft.cards.drev.DrevScriptsE;
import com.ygocraft.cards.stbl.StblScriptsE;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Storm of Ragnarok, lot E. */
final class StorScriptsE {
    private StorScriptsE() {}

    private static final CardData COMPASS_TOKEN = CardData.monster(27450401L, "Compass Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.EARTH, MonsterRace.MACHINE, 1, 0, 0), "");

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean scrap(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Scrap"); }

    private static List<CardInstance> scrapDeck(EffectContext ctx) { return me(ctx).deck().stream().filter(StorScriptsE::scrap).toList(); }

    private static boolean setSpellTrap(CardInstance c) {
        return (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE) && !c.isFaceUp();
    }

    static void register(CardScriptRegistry r) {
        // Scrap Worm
        add(r, 32761286L,
                on("direct", CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                on("rust", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance s = ctx.source();
                    if (!(e instanceof DuelEvent.AttackDeclared a) || a.attackerUid() != s.uid) return;
                    int life = s.incarnation();
                    ctx.atEndOfBattlePhase(x -> {
                        if (s.zone() == ZoneType.MONSTER_ZONE && s.incarnation() == life) DrevScriptsE.scrapDestroy(x, List.of(s));
                    });
                }),
                DrevScriptsE.recover("Scrap Worm"));

        // Scrap Shark
        add(r, 69155991L,
                on("bite", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.ChainLinkAdded a) || !monsterUp(ctx.source())) return;
                    CardInstance by = ctx.state().card(a.uid());
                    if (ctx.isSpellCardActivation(a) || ctx.isTrapCardActivation(a) || by != null && by.data.isMonster() && ctx.isEffectMonster(by))
                        DrevScriptsE.scrapDestroy(ctx, List.of(ctx.source()));
                }),
                on("feed", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance s = ctx.source();
                            if (!(e instanceof DuelEvent.CardDestroyed d) || d.byBattle() || d.uid() != s.uid || s.zone() != ZoneType.GRAVEYARD) return false;
                            CardData by = ctx.sentToGraveyardBy(s);
                            return ctx.previousCardCounter(s, "scrapped") == 1 || by != null && by.name().contains("Scrap");
                        })
                        .condition(ctx -> !scrapDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = scrapDeck(ctx);
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Atomic Scrap Dragon
        add(r, 92361635L,
                on("atomic", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> ctx.targets().stream().anyMatch(c -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE))
                        .condition(ctx -> monsterUp(ctx.source()))
                        .target(new Targeting(2, 4, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.controller()
                                || c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent())
                                .withSetRule((ctx, set) -> set.stream().filter(c -> c.zone().isOnField()).count() == 1))
                        .resolve(ctx -> {
                            List<CardInstance> live = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            List<CardInstance> back = live.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).toList();
                            DrevScriptsE.scrapDestroy(ctx, live.stream().filter(c -> c.zone().isOnField()).toList());
                            back.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                            if (!back.isEmpty()) ctx.shuffleDeck(ctx.opponent());
                        }),
                StblScriptsE.rise());

        // Scrap Breaker
        add(r, 51555725L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()),
                on("break", TRIGGER).allowedInDamageStep().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.summonedByOwnProcedure(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && scrap(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (t != null && ctx.isStillValidTarget(t) && monsterUp(t)) DrevScriptsE.scrapDestroy(ctx, List.of(t));
                        }));

        // Cosmic Compass
        add(r, 27450400L, on("needle", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                .resolve(ctx -> {
                    int max = Math.min(ctx.state().player(ctx.opponent()).monsters().size(), 5 - me(ctx).monsters().size());
                    if (max <= 0) return;
                    int n = max == 1 ? 1 : 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.count",
                            IntStream.rangeClosed(1, max).mapToObj(i -> "ygocraft.option.count_" + i).toList());
                    for (int i = 0; i < n; i++) ctx.specialSummonToken(COMPASS_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }));

        // Xing Zhen Hu Replica
        add(r, 40736921L,
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && setSpellTrap(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !setSpellTrap(t) || !ctx.source().zone().isOnField()) return;
                            ctx.setCardCounter(ctx.source(), "bound", t.uid + 1);
                            ctx.setCardCounter(ctx.source(), "bound_inc", t.incarnation());
                        }),
                on("lock", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ACTIVATED, (ctx, c) -> ctx.source().isFaceUp()
                        && ctx.cardCounter(ctx.source(), "bound") == c.uid + 1 && ctx.cardCounter(ctx.source(), "bound_inc") == c.incarnation()),
                on("silence", CONTINUOUS).restriction(RestrictionKind.NO_RESPONSE_TO_ITS_ACTIVATION, (ctx, c) -> false));
    }
}
