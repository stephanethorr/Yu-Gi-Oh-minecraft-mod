package com.ygocraft.cards.tdgs;

import com.ygocraft.cards.lod.LodScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.tdgs.TdgsScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Flip, Spirit, Lightsworn et petits monstres de TDGS. */
final class TdgsScriptsB {
    private TdgsScriptsB() {}

    private static final String MILLED = "milled_turn", USED = "used_turn", NORMAL_OR_FLIP = "normal_or_flip_turn";

    /** Cherche 1 carte du Deck parmi {@code found} : ajoutée à la main, Deck mélangé. */
    static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    static void register(CardScriptRegistry r) {
        // Jenis — End Phase : si une carte a été envoyée du Deck au Cimetière par un effet « Lightsworn » ce tour, 500 dommages et +500 LP.
        add(r, 83725008L,
                on("note", CONTINUOUS).onEvent(new EffectParts.EventListener() {
                    public void on(EffectContext ctx, DuelEvent e) {}
                    public void onAll(EffectContext ctx, List<DuelEvent> events) {
                        boolean milled = events.stream().anyMatch(e -> e instanceof DuelEvent.SentByEffect m && m.from() == ZoneType.DECK
                                && ctx.state().card(m.uid()) != null && ctx.state().card(m.uid()).owner == ctx.controller());
                        boolean bySworn = events.stream().anyMatch(e -> e instanceof DuelEvent.ChainLinkResolved l
                                && ctx.state().card(l.uid()) != null && Filters.isArchetype(ctx.state().card(l.uid()), "Lightsworn"));
                        if (milled && bySworn) ctx.setCardCounter(ctx.source(), MILLED, ctx.state().turnNumber());
                    }
                }),
                on("heal", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> (phase(ctx, e, Phase.END) || e instanceof DuelEvent.ChainResolved && ctx.state().phase() == Phase.END)
                                && monsterUp(ctx.source()) && ctx.cardCounter(ctx.source(), MILLED) == ctx.state().turnNumber()
                                && ctx.cardCounter(ctx.source(), USED) != ctx.state().turnNumber())
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), USED, ctx.state().turnNumber());
                            ctx.inflictDamage(ctx.opponent(), 500);
                            ctx.gainLifePoints(ctx.controller(), 500);
                        }));

        // Dharc the Dark Charmer — FLIP : prend le contrôle d'un monstre TÉNÈBRES adverse tant qu'elle reste face recto.
        add(r, 19327348L,
                on("charm", FLIP).target(Targeting.exactly(1, (ctx, c) -> oppMonster(ctx, c) && c.isFaceUp() && ctx.hasAttribute(c, Attribute.DARK)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterUp(ctx.source())) ctx.takeControlWhileFaceUp(t);
                        }));

        // Mecha Bunny — retournée : 500 dommages au contrôleur d'une carte du Terrain ; détruite au combat : une autre depuis le Deck.
        add(r, 10110717L,
                on("zap", FLIP).inflictsDamage(DamageThreat.BOTH)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.inflictDamage(ctx.target(0).controller(), 500); }),
                on("clone", TRIGGER).optional().specialSummons().when(TdgsScripts::diedInBattle)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && me(ctx).deck().stream().anyMatch(c -> c.data.name().equals("Mecha Bunny")))
                        .resolve(ctx -> {
                            var found = me(ctx).deck().stream().filter(c -> c.data.name().equals("Mecha Bunny")
                                    && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList();
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            ctx.specialSummon(found.getFirst(), ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Oyster Meister — envoyée du Terrain au Cimetière sans destruction au combat : 1 Jeton Huître.
        add(r, 83239739L,
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), USED, ctx.state().turnNumber());
                }),
                on("oyster", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                                && m.to() == ZoneType.GRAVEYARD && ctx.previousCardCounter(ctx.source(), USED) != ctx.state().turnNumber())
                        .resolve(ctx -> ctx.specialSummonToken(TdgsScriptsA.OYSTER_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)));

        // Twin-Barrel Dragon — à l'Invocation : 2 pièces ; 2 Face = détruit la carte adverse ciblée.
        add(r, 70050374L,
                on("shot", TRIGGER).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                        .when(TdgsScripts::summonedSelf)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            var coins = ctx.tossCoins(2);
                            if (coins.get(0) && coins.get(1) && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }));

        // Izanagi — Invocation en bannissant 1 Spirit de la main ; vos Spirit n'ont pas à retourner dans la main.
        add(r, 6544078L,
                on("banish", CONTINUOUS).banishingProcedure(1, (ctx, c) -> spirit(c)).alsoNormalSummonable(),
                rule("hand", RestrictionKind.PROCEDURE_BANISHES_FROM_HAND, (ctx, c) -> c == ctx.source()),
                rule("stay", RestrictionKind.SPIRITS_STAY, (ctx, c) -> c.controller() == ctx.controller()));

        // Kunoichi — changement de contrôle : le nouveau contrôleur défausse 1 carte au hasard.
        add(r, 56514812L,
                on("steal", TRIGGER).makesDiscard()
                        .when((ctx, e) -> e instanceof DuelEvent.ControlChanged c && c.uid() == ctx.source().uid && monsterUp(ctx.source()))
                        .resolve(ctx -> ctx.discardRandom(ctx.source().controller(), 1)));

        // Beast of the Pharaoh — Matériel d'un Synchro : ramène un Zombie Niveau 4 ou moins.
        add(r, 83903521L,
                on("revive", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> usedForSynchro(ctx, e) != null)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c != ctx.source()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.ZOMBIE && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.specialSummon(ctx.target(0), ctx.controller(), ctx.choosePosition(ctx.target(0))); }));

        // Dark Hunter — ATK selon les monstres TÉNÈBRES du Cimetière ; 5 ou plus : détruit les monstres face verso adverses.
        add(r, 19357125L,
                on("atk", CONTINUOUS).scalingAura(Filters.self(), ctx -> darks(ctx) <= 1 ? -400 : darks(ctx) <= 4 ? 400 : 0, ctx -> 0),
                on("hunt", IGNITION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()) && darks(ctx) >= 5 && foe(ctx).monsters().stream().anyMatch(c -> !c.isFaceUp()))
                        .cost(Cost.sending(Cost.of(ctx -> monsterUp(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> ctx.destroyAll(foe(ctx).monsters().stream().filter(c -> !c.isFaceUp()).toList())));

        // Kinka-byo — Spirit : ramène un monstre Niveau 1, banni quand il quitte le Terrain.
        add(r, 45452224L, LodScripts.spirit(
                on("call", TRIGGER).optional().specialSummons().when(TdgsScripts::normalOrFlipped)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && c.data.monster().hasLevel() && c.data.monster().level() == 1 && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)))
                                TdgsScriptsA.banishWhenLeaving(ctx, ctx.target(0), ctx.choosePosition(ctx.target(0)));
                        }).build()));

        // Yamato-no-Kami — Invocation en bannissant 1 Spirit du Cimetière ; repart à la End Phase ; détruit une Magie/un Piège.
        add(r, 82841979L,
                on("banish", CONTINUOUS).cannotNormalSummon().banishingProcedure(1, (ctx, c) -> spirit(c)),
                on("return", TRIGGER)
                        .when((ctx, e) -> phase(ctx, e, Phase.END) && monsterUp(ctx.source()) && ctx.summonedThisTurn(ctx.source())
                                && !ctx.isRuleActive(RestrictionKind.SPIRITS_STAY))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.returnToHand(ctx.source()); }),
                on("crush", TRIGGER).optional().destroysTargets().destroysSpellTraps(ctx -> true).allowedInDamageStep()
                        .when((ctx, e) -> killed(ctx, e, ctx.source()) != null)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        add(r, 18235577L, level("shrink", -1));   // Silent Strider
        add(r, 45620686L, level("grow", 1));      // Noisy Gnat
    }

    private static int darks(EffectContext ctx) {
        return (int) me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.DARK)).count();
    }

    /** Silent Strider / Noisy Gnat : envoyée de la main, le Niveau d'un monstre change jusqu'à la End Phase. */
    private static EffectDefinition.Builder level(String key, int delta) {
        return on(key, IGNITION).fromHand()
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && ctx.level(c) > 0 && ctx.level(c) + delta > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.setLevelThisTurn(t, ctx.level(t) + delta);
                });
    }
}
