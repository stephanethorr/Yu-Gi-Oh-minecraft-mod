package com.ygocraft.cards.tshd;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.rgbt.RgbtScriptsD;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.*;

/** The Shining Darkness, lot B : Koa'ki Meiru, Worm Call. */
final class TshdScriptsB {
    private static final String CORE = "Iron Core of Koa'ki Meiru";
    private static final String KOAKI = "Koa'ki Meiru";
    private static final CardData KOAKI_TOKEN = CardData.monster(176393L, "Koa'ki Meiru Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.ROCK, 4, 1800, 1800),
            "Special Summoned by a card effect.");

    private TshdScriptsB() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean koakiMonster(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, KOAKI); }

    private static List<CardInstance> mine(EffectContext ctx, ZoneType zone, java.util.function.Predicate<CardInstance> f) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == zone && c.controller() == ctx.controller() && f.test(c)).toList();
    }

    private static List<CardInstance> myKoakiUp(EffectContext ctx) {
        return mine(ctx, ZoneType.MONSTER_ZONE, c -> c.isFaceUp() && koakiMonster(c));
    }

    private static List<CardInstance> coresToAdd(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.owner == ctx.controller()
                && (c.zone() == ZoneType.DECK || c.zone() == ZoneType.GRAVEYARD) && Filters.hasName(c, CORE) && ctx.addable(c)).toList();
    }

    private static List<CardInstance> wormsInHand(EffectContext ctx) {
        return mine(ctx, ZoneType.HAND, c -> c.data.isMonster() && Filters.isArchetype(c, "Worm") && ctx.race(c) == MonsterRace.REPTILE
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE));
    }

    static void register(CardScriptRegistry r) {
        // Koa'ki Meiru Sandman — entretien Rocher ; l'adversaire active un Piège : Sacrifiez-le, annule et détruit.
        add(r, 49680980L, RgbtScriptsD.upkeepRace(MonsterRace.ROCK),
                on("negate", QUICK).allowedInDamageStep()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                                && ctx.respondingTo().source().data.isTrap() && ctx.respondingTo().effect().type() == CARD_ACTIVATION)
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo());
                        }));

        // Worm Call — une fois par tour, adversaire avec monstre et vous aucun : Invoque 1 « Worm » Reptile face verso en Défense.
        add(r, 28506708L,
                on("activate", CARD_ACTIVATION),
                on("call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()
                                && !ctx.state().player(ctx.opponent()).monsters().isEmpty() && !wormsInHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> worms = wormsInHand(ctx);
                            if (worms.isEmpty() || !ctx.state().player(ctx.controller()).monsters().isEmpty()
                                    || ctx.state().player(ctx.opponent()).monsters().isEmpty()) return;
                            ctx.specialSummon(ctx.select("ygocraft.select.special_summon", worms, 1, 1).getFirst(),
                                    ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                        }));

        // Koa'ki Meiru Initialize! — Sacrifiez 1 monstre « Koa'ki » : ajoute 1 Iron Core du Deck ou du Cimetière.
        add(r, 91985515L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !coresToAdd(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> mine(ctx, ZoneType.MONSTER_ZONE,
                        c -> koakiMonster(c) && ctx.canBeTributed(c)), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .resolve(ctx -> {
                    List<CardInstance> cores = coresToAdd(ctx);
                    if (cores.isEmpty()) return;
                    CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", cores, 1, 1).getFirst();
                    boolean fromDeck = c.zone() == ZoneType.DECK;
                    ctx.returnToHand(c);
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }));

        // Koa'ki Meiru Shield — attaque adverse, 2 Iron Core au Cimetière : détruit les monstres adverses en Attaque face recto.
        add(r, 12216615L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> MrdScripts.opponentJustAttacked(ctx)
                        && mine(ctx, ZoneType.GRAVEYARD, c -> Filters.hasName(c, CORE)).size() >= 2)
                .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream().filter(m -> m.controller() == ctx.opponent()
                        && m.position() == BattlePosition.FACE_UP_ATTACK).toList())));

        // Koa'ki Meiru Prototype — peut être détruit à la place des « Koa'ki » à la End Phase ; un « Koa'ki » détruit à la End
        // Phase : Invoque 1 Jeton.
        add(r, 176392L,
                on("instead", CONTINUOUS).restriction(RestrictionKind.OPTIONAL_DESTROYED_INSTEAD,
                        (ctx, c) -> ctx.state().phase() == Phase.END && monsterUp(c) && koakiMonster(c)),
                on("token", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || ctx.state().phase() != Phase.END || d.uid() == ctx.source().uid
                                    || !monsterUp(ctx.source())) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && koakiMonster(c) && ctx.destroyedOnFieldThisTurn(c) && ctx.wasFaceUpWhenItLeftTheField(c);
                        })
                        .resolve(ctx -> ctx.specialSummonToken(KOAKI_TOKEN, ctx.controller(), ctx.choosePosition(
                                ctx.state().card(ctx.source().uid)))));

        // Core Overclock — vos « Koa'ki » +500 ATK ; une fois par tour, défaussez 1 Iron Core : +1000 jusqu'à la End Phase.
        add(r, 36560997L,
                on("activate", CARD_ACTIVATION),
                on("boost", CONTINUOUS).aura(new EffectParts.StatAura((ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                        && koakiMonster(c), 500, 0)),
                on("overclock", IGNITION).oncePerTurn()
                        .condition(ctx -> !myKoakiUp(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> mine(ctx, ZoneType.HAND, c -> Filters.hasName(c, CORE)), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .resolve(ctx -> myKoakiUp(ctx).forEach(c -> ctx.modifyStatsUntil(c, 1000, 0, EffectContext.Until.END_OF_TURN))));

        // Koa'ki Meiru Bergzak — entretien Guerrier ; détruit un monstre adverse au combat : attaque encore une fois.
        add(r, 80367387L, RgbtScriptsD.upkeepRace(MonsterRace.WARRIOR),
                on("again", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && monsterUp(ctx.source())
                                && !ctx.usedThisTurn("again")
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent()))
                        .resolve(ctx -> {
                            if (!monsterUp(ctx.source()) || ctx.usedThisTurn("again")) return;
                            ctx.markUsedThisTurn("again");
                            ctx.allowAttackAgain(ctx.source());
                        }));
    }
}
