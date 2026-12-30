package com.ygocraft.cards.tdgs;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.tdgs.TdgsScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Fin de TDGS : Fées, Spirit, Guerriers, Psychiques, compteurs Glace. */
final class TdgsScriptsE {
    private TdgsScriptsE() {}

    private static final String SPELL_COUNTERS = "shown_counter", ICE = EffectContext.ICE_COUNTER, USED = "used_turn", PINNED = "pinned", HELD = "held";

    static final CardData TRICKY_TOKEN = CardData.monster(14778251L, "Tricky Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.WIND, MonsterRace.SPELLCASTER, 5, 2000, 1200), "");
    static final CardData ENGINE_TOKEN = CardData.monster(82556059L, "Engine Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.EARTH, MonsterRace.MACHINE, 1, 200, 200), "");

    static void register(CardScriptRegistry r) {
        // Counselor Lily — Matériel d'un Synchro : 500 LP, +1000 ATK jusqu'à la End Phase.
        add(r, 5519829L,
                on("cheer", TRIGGER).optional()
                        .when((ctx, e) -> usedForSynchro(ctx, e) != null)
                        .cost(Cost.payLp(500))
                        .resolve(ctx -> ctx.state().monstersOnField().stream()
                                .filter(m -> synchro(m) && m.isFaceUp() && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source())).findFirst()
                                .ifPresent(m -> ctx.modifyStatsUntil(m, 1000, 0, EffectContext.Until.END_OF_TURN))));

        // Herald of Orange Light — envoyée avec 1 autre Fée : annule l'effet d'un monstre adverse.
        add(r, 17266660L,
                on("herald", QUICK).fromHand().allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                                && ctx.respondingTo().source().data.isMonster())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send", ctx -> me(ctx).hand().stream()
                                .filter(c -> c != ctx.source() && c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY).toList(), 1, (ctx, one) -> {
                                    ctx.sendToGraveyard(ctx.source());
                                    one.forEach(ctx::sendToGraveyard);
                                })))
                        .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }));

        // Izanami — Spirit : défaussez 1 carte pour récupérer un Spirit.
        add(r, 43543777L, com.ygocraft.cards.lod.LodScripts.spirit(
                on("recall", TRIGGER).optional().when(TdgsScripts::normalOrFlipped)
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, one) -> one.forEach(ctx::discard)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && spirit(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Maiden of Macabre — 1 Compteur Magie par destruction au combat, +200 ATK chacun.
        add(r, 84055227L,
                on("count", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> monsterUp(ctx.source()) && killed(ctx, e, ctx.source()) != null)
                        .resolve(ctx -> ctx.setCardCounter(ctx.source(), SPELL_COUNTERS, ctx.cardCounter(ctx.source(), SPELL_COUNTERS) + 1)),
                on("atk", CONTINUOUS).scalingAura(Filters.self(), ctx -> 200 * ctx.cardCounter(ctx.source(), SPELL_COUNTERS), ctx -> 0));

        // Hand of the Six Samurai — Sacrifiez 1 « Six Samurai » : détruisez 1 monstre.
        add(r, 78792195L,
                on("strike", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()) && !mine(ctx, c -> c != ctx.source() && is(c, "Six Samurai")).isEmpty())
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> mine(ctx, c -> is(c, "Six Samurai") && ctx.canBeTributed(c)), 1,
                                (ctx, one) -> one.forEach(ctx::tribute)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Cyber Shark — sans Sacrifice si vous contrôlez un monstre EAU.
        add(r, 32393580L, rule("swift", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                (ctx, c) -> c.zone() == ZoneType.HAND && c == ctx.source() && !mine(ctx, m -> ctx.hasAttribute(m, Attribute.WATER)).isEmpty()));

        // Grapple Blocker — un monstre adverse ne peut plus attaquer ni être Sacrifié ; 500 LP par End Phase.
        add(r, 32907538L,
                on("grab", TRIGGER).optional().when(TdgsScripts::normalSummonedSelf)
                        .target(Targeting.exactly(1, TdgsScripts::oppMonster))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && monsterUp(ctx.source()))
                                ctx.setCardCounter(ctx.source(), PINNED, ctx.target(0).uid + 1);
                        }),
                rule("no_attack", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> pinned(ctx, c)),
                rule("no_tribute", RestrictionKind.CANNOT_BE_TRIBUTED, (ctx, c) -> pinned(ctx, c)),
                on("upkeep", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> myPhase(ctx, e, Phase.END) && monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source())) return;
                            boolean pay = me(ctx).lifePoints() >= 500 && ctx.chooseOption(ctx.controller(), "ygocraft.select.upkeep",
                                    List.of("ygocraft.option.pay", "ygocraft.option.destroy")) == 0;
                            if (pay) ctx.payLifePoints(500);
                            else ctx.destroy(ctx.source());
                        }));

        // Telekinetic Charging Cell — le Psychique équipé ne paie pas de LP ; détruit : 1000 LP pour la reprendre.
        add(r, 68392533L, List.of(
                com.ygocraft.cards.mrd.MrdScripts.equipActivation((ctx, c) -> c.isFaceUp() && ctx.race(c) == MonsterRace.PSYCHIC, 0, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo((ctx, c) -> ctx.race(c) == MonsterRace.PSYCHIC),
                rule("free", RestrictionKind.NO_LP_COSTS, (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m != null) ctx.setCardCounter(ctx.source(), HELD, m.uid + 1);
                }).build(),
                on("back", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.previousCardCounter(ctx.source(), HELD) == d.uid() + 1)
                        .cost(Cost.payLp(1000))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build()));

        // Charge of the Light Brigade — 3 cartes au Cimetière, puis un « Lightsworn » Niveau 4 ou moins.
        add(r, 94886282L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> me(ctx).deck().size() >= 3 && me(ctx).deck().stream().anyMatch(c -> is(c, "Lightsworn") && c.data.monster().levelAtMost(4)))
                        .cost(Cost.milling(3, Cost.of(ctx -> me(ctx).deck().size() >= 3, ctx -> ctx.sendTopOfDeckToGraveyard(ctx.controller(), 3))))
                        .resolve(ctx -> TdgsScriptsB.search(ctx, me(ctx).deck().stream()
                                .filter(c -> is(c, "Lightsworn") && c.data.monster().levelAtMost(4)).toList())));

        // The Tricky — Invocation en défaussant 1 carte.
        add(r, 14778250L,
                on("trick", CONTINUOUS).discardingProcedure((ctx, c) -> c.zone() == ZoneType.HAND && c != ctx.source()),
                rule("discards", RestrictionKind.PROCEDURE_DISCARDS, (ctx, c) -> c == ctx.source()));

        // Tricky Spell 4 — envoyez The Tricky : des Jetons, un par monstre adverse.
        add(r, 75622824L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> !foe(ctx).monsters().isEmpty() && !mine(ctx, c -> c.data.name().equals("The Tricky")).isEmpty())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> mine(ctx, c -> c.data.name().equals("The Tricky")), 1,
                                (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> {
                            ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.data.name().equals("Tricky Token"), Integer.MAX_VALUE);
                            int n = foe(ctx).monsters().size();
                            for (int i = 0; i < n && me(ctx).freeMonsterZone() >= 0; i++)
                                ctx.specialSummonToken(TRICKY_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Splendid Venus — les non-Fées perdent 500 ; vos Magies/Pièges ne peuvent pas être annulés.
        add(r, 5645210L,
                on("aura", CONTINUOUS).scalingAura((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && ctx.race(c) != MonsterRace.FAIRY,
                        ctx -> -500, ctx -> -500),
                on("immune", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.ChainLinkAdded a && a.player() == ctx.controller()) {
                        int me = ctx.controller();
                        ctx.restrictThisTurn(RestrictionKind.EFFECTS_CANNOT_BE_NEGATED, (c2, c) -> c.controller() == me && !c.data.isMonster());
                    }
                }));

        // Fiendish Engine Omega — End Phase : un Jeton ; +1000 ATK une fois par tour, puis détruite à la End Phase.
        add(r, 82556058L,
                on("token", TRIGGER).specialSummons().when((ctx, e) -> myPhase(ctx, e, Phase.END) && monsterUp(ctx.source()))
                        .resolve(ctx -> ctx.specialSummonToken(ENGINE_TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK)),
                on("overdrive", IGNITION).oncePerTurn().condition(ctx -> monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source())) return;
                            ctx.modifyStatsUntil(ctx.source(), 1000, 0, EffectContext.Until.END_OF_TURN);
                            ctx.setCardCounter(ctx.source(), USED, ctx.state().turnNumber());
                        }),
                on("burnout", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> phase(ctx, e, Phase.END) && monsterUp(ctx.source())
                                && ctx.cardCounter(ctx.source(), USED) == ctx.state().turnNumber())
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.destroy(ctx.source()); }));

        // Cold Enchanter — défaussez 1 carte : un Compteur Glace ; +300 ATK par Compteur Glace.
        add(r, 24661486L,
                on("chill", IGNITION)
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, one) -> one.forEach(ctx::discard)))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) addIce(ctx, ctx.target(0)); }),
                on("atk", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 300 * fieldMonsters(ctx).stream().mapToInt(c -> ctx.cardCounter(c, ICE)).sum(), ctx -> 0));

        // Ice Master — Invocation en Sacrifiant 2 EAU ; pose des Compteurs Glace ; les détruit tous.
        add(r, 32750510L,
                on("proc", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 2
                        && mats.stream().allMatch(m -> ctx.hasAttribute(m, Attribute.WATER))),
                on("freeze", IGNITION).oncePerTurn()
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) addIce(ctx, ctx.target(0)); }),
                on("shatter", IGNITION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> fieldMonsters(ctx).stream().anyMatch(c -> c != ctx.source() && ctx.cardCounter(c, ICE) > 0))
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> ctx.destroyAll(fieldMonsters(ctx).stream().filter(c -> ctx.cardCounter(c, ICE) > 0).toList())));

        // Toy Magician — peut être Posé comme une Magie ; détruite posée : revient à la End Phase ; Invoquée par Flip : détruit des M/P.
        add(r, 58132856L,
                rule("as_spell", RestrictionKind.MAY_BE_SET_AS_SPELL, (ctx, c) -> c == ctx.source()),
                on("note", CONTINUOUS).onEvent(com.ygocraft.engine.effect.EffectParts.EventListener.alsoJustSentToGraveyard(new com.ygocraft.engine.effect.EffectParts.EventListener() {
                    public void on(EffectContext ctx, DuelEvent e) {}
                    public void onAll(EffectContext ctx, List<DuelEvent> events) {
                        int uid = ctx.source().uid;
                        if (events.stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.uid() == uid)
                                && events.stream().anyMatch(e -> e instanceof DuelEvent.CardMoved m && m.uid() == uid && m.from() == ZoneType.SPELL_TRAP_ZONE)
                                && ctx.sentToGraveyardByOpponentThisTurn(ctx.source()))
                            ctx.setCardCounter(ctx.source(), USED, ctx.state().turnNumber());
                    }
                })),
                on("return", TRIGGER).specialSummons()
                        .when((ctx, e) -> phase(ctx, e, Phase.END) && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.cardCounter(ctx.source(), USED) == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                on("flip", TRIGGER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() == com.ygocraft.engine.summon.SummonType.FLIP)
                        .resolve(ctx -> {
                            var spells = ctx.state().allCards().stream()
                                    .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE).toList();
                            int n = Math.min(spells.size(), (int) fieldMonsters(ctx).stream()
                                    .filter(c -> c.isFaceUp() && c.data.name().equals("Toy Magician")).count());
                            if (n > 0) ctx.destroyAll(ctx.select("ygocraft.select.destroy", spells, n, n));
                        }));
    }

    private static boolean pinned(EffectContext ctx, CardInstance c) {
        return monsterUp(ctx.source()) && ctx.cardCounter(ctx.source(), PINNED) == c.uid + 1;
    }

    private static void addIce(EffectContext ctx, CardInstance t) {
        if (t.isFaceUp()) ctx.setCardCounter(t, ICE, ctx.cardCounter(t, ICE) + 1);
    }
}
