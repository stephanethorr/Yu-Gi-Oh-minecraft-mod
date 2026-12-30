package com.ygocraft.cards.sece;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.*;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Secrets of Eternity, lot H. */
final class SeceScriptsH {
    private SeceScriptsH() {}

    static void register(CardScriptRegistry r) {
        // Gem-Knight Lady Lapis Lazuli — envoie 1 « Gem-Knight » du Deck/Extra Deck, puis 500 par monstre Invoqué Spécialement.
        add(r, 47611119L,
                on("once", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME, Filters.self()),
                on("azure", IGNITION).oncePerTurn().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()) && !gems(ctx).isEmpty() && specials(ctx) > 0)
                        .resolve(ctx -> {
                            List<CardInstance> found = gems(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            int uid = c.uid;
                            ctx.sendToGraveyard(c);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                            CardInstance sent = ctx.state().card(uid);
                            int n = specials(ctx);
                            if (sent != null && sent.zone() == ZoneType.GRAVEYARD && n > 0) ctx.inflictDamage(ctx.opponent(), 500 * n);
                        }));

        // Dragon Dowser — détruit : 1 Pendule TERRE du Deck en Défense, détruit à la End Phase.
        add(r, 76066541L, on("dowse", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || d.uid() != ctx.source().uid || ctx.source().zone() != ZoneType.GRAVEYARD)
                        return false;
                    return d.byBattle() || ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller()
                            && ctx.removedByOpponentEffect(ctx.source());
                })
                .condition(ctx -> room(ctx) && !dowsed(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = dowsed(ctx);
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) {
                        int life = c.incarnation();
                        ctx.atEndPhase(end -> { if (c.zone() == ZoneType.MONSTER_ZONE && c.incarnation() == life) end.destroy(c); });
                    }
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Dragunity Divine Lance — équipement « Dragunity » : ATK = Niveau x 100, insensible aux Pièges ; équipe 1 Syntoniseur du Deck.
        add(r, 60004971L,
                on("activate", CARD_ACTIVATION).target(Targeting.exactly(1, (ctx, c) -> up(c) && dragunity(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone().isOnField() && ctx.isStillValidTarget(t) && up(t) && dragunity(t))
                                ctx.equip(ctx.source(), t, 0, 0);
                        }),
                on("only", CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null || dragunity(m);
                }),
                on("might", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), ctx -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null ? 0 : 100 * ctx.level(m);
                }, ctx -> 0),
                on("ward", CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_TRAPS_AURA, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                on("lance_arm", IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.equippedMonster(ctx.source()) != null && me(ctx).freeSpellTrapZone() >= 0 && !tuners(ctx).isEmpty())
                        .resolve(ctx -> {
                            CardInstance holder = ctx.equippedMonster(ctx.source());
                            List<CardInstance> found = tuners(ctx);
                            if (holder == null || !up(holder) || found.isEmpty() || me(ctx).freeSpellTrapZone() < 0) return;
                            CardInstance t = ctx.select("ygocraft.select.equip_tuner_from_deck", found, 1, 1).getFirst();
                            ctx.equipMonster(t, holder);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Legendary Maju Garzett — Sacrifiez tous vos monstres ; ATK = somme de leurs ATK d'origine ; perçant.
        add(r, 12338068L,
                on("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> {
                    List<CardInstance> mine = ctx.state().player(ctx.controller()).monsters();
                    return !mine.isEmpty() && mats.size() == mine.size() && mats.containsAll(mine)
                            && mine.stream().allMatch(ctx::canBeTributed);
                }),
                on("only", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("piercing", CONTINUOUS).restriction(RestrictionKind.PIERCING, Filters.self()),
                on("devoured", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> ctx.cardCounter(ctx.source(), EffectContext.PROCEDURE_ATK_COUNTER), ctx -> 0));

        // Soul Transition — aucun monstre Invoqué Spécialement : Sacrifiez 1 Niveau 4 Invoqué/Posé Normalement, piochez 2.
        add(r, 88197162L, on("activate", CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> me(ctx).monsters().stream().noneMatch(ctx::wasSpecialSummoned) && me(ctx).deck().size() >= 2
                        && ctx.specialSummonsThisTurn(ctx.controller()).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(c -> c.isFaceUp() && ctx.level(c) == 4 && ctx.wasNormalSummonedOrSet(c) && ctx.canBeTributed(c)).toList(), 1,
                        (ctx, chosen) -> {
                            chosen.forEach(ctx::tribute);
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (c2, c) -> false);
                        }))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // Wall of Disruption — les monstres adverses en Attaque perdent 800 ATK par monstre qu'il contrôle.
        add(r, 58169731L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                        && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared) && !attackers(ctx).isEmpty())
                .resolve(ctx -> {
                    int loss = 800 * ctx.state().player(ctx.opponent()).monsters().size();
                    for (CardInstance c : attackers(ctx)) ctx.modifyStats(c, -loss, 0);
                }));
    }

    private static List<CardInstance> attackers(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream()
                .filter(c -> c.position() == BattlePosition.FACE_UP_ATTACK).toList();
    }

    private static List<CardInstance> gems(EffectContext ctx) {
        List<CardInstance> deck = ctx.canSendDeckToGraveyard(1) ? me(ctx).deck() : List.of();   // Constellar Diamond : Extra Deck seul
        return java.util.stream.Stream.concat(deck.stream(), me(ctx).extraDeck().stream())
                .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Gem-Knight")).toList();
    }

    private static int specials(EffectContext ctx) {
        return (int) ctx.state().monstersOnField().stream().filter(ctx::wasSpecialSummoned).count();
    }

    private static List<CardInstance> dowsed(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.isPendulumCard() && ctx.hasAttribute(c, Attribute.EARTH)
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static boolean dragunity(CardInstance c) { return Filters.isArchetype(c, "Dragunity"); }

    private static List<CardInstance> tuners(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && dragunity(c) && c.data.monster().isTuner()
                && ctx.race(c) == MonsterRace.DRAGON).toList();
    }

    private static com.ygocraft.engine.state.PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }
}
