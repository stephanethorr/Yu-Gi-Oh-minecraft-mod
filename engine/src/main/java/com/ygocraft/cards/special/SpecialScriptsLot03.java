package com.ygocraft.cards.special;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Août à novembre 2007 : SJCS prix B, CT04, Shonen Jump Vol. 5 (9, 11), Champion Pack 4, TAEV SE, GX04, PT03, SDRL. */
final class SpecialScriptsLot03 {
    private SpecialScriptsLot03() {}

    /** Avatar : un monstre dont l'ATK dépend de celle d'Avatar ne doit pas la recalculer en boucle. */
    private static final ThreadLocal<Boolean> MEASURING = ThreadLocal.withInitial(() -> false);

    static void register(CardScriptRegistry r) {
        // Gold Sarcophagus — bannit 1 carte du Deck face recto ; dans la main à votre 2e Standby Phase.
        r.register(SimpleScript.of(75500286L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !me(ctx).deck().isEmpty())
                .resolve(ctx -> {
                    if (me(ctx).deck().isEmpty()) return;
                    CardInstance chosen = ctx.select("ygocraft.select.banish", me(ctx).deck(), 1, 1).getFirst();
                    ctx.banish(chosen);
                    ctx.shuffleDeck(ctx.controller());
                    CardInstance gone = ctx.state().card(chosen.uid);
                    if (gone != null && gone.zone() == ZoneType.BANISHED) ctx.returnToHandAtStandby(gone, ctx.controller(), 2);
                }).build()));
        // Destiny HERO - Plasma — 3 Sacrifices depuis la main ; annule les monstres adverses ; en équipe 1 (ATK + moitié).
        r.register(SimpleScript.of(83965310L,
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 3).build(),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                rule("negate", RestrictionKind.NEGATES_OPPONENT_MONSTERS, (ctx, c) -> false),
                com.ygocraft.cards.mrl.MrlScripts.absorb(),
                EffectDefinition.builder("feed", CONTINUOUS).scalingAura(Filters.self(), ctx -> half(ctx), ctx -> 0).build()));
        // The Wicked Eraser — 3 Sacrifices, jamais Spécial ; ATK/DEF = cartes adverses x 1000 ; détruit : tout le Terrain.
        r.register(SimpleScript.of(57793869L,
                rule("three", RestrictionKind.NEEDS_THREE_TRIBUTES, (ctx, c) -> false),
                rule("never_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                EffectDefinition.builder("size", CONTINUOUS).originalStats(SpecialScriptsLot03::opponentCards, SpecialScriptsLot03::opponentCards).build(),
                EffectDefinition.builder("erase", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> everythingOnField(ctx).forEach(ctx::destroy)).build(),
                EffectDefinition.builder("suicide", IGNITION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> faceUp(ctx.source()))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.destroy(ctx.source()); }).build()));
        // The Wicked Avatar — 3 Sacrifices, jamais Spécial ; Magies/Pièges adverses bloqués 2 de ses tours ; ATK = max + 100.
        r.register(SimpleScript.of(21208154L,
                rule("three", RestrictionKind.NEEDS_THREE_TRIBUTES, (ctx, c) -> false),
                rule("never_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("fixed", RestrictionKind.STATS_FIXED, (ctx, c) -> false),
                EffectDefinition.builder("size", CONTINUOUS).originalStats(SpecialScriptsLot03::avatarStat, SpecialScriptsLot03::avatarStat).build(),
                EffectDefinition.builder("silence", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                            && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))) return;
                    int me = ctx.controller(), until = ctx.state().turnNumber() + (ctx.state().turnPlayer() == me ? 3 : 4);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED,
                            (c2, c) -> (c.data.isSpell() || c.data.isTrap()) && c.controller() != me, until);
                }).build()));
        // Gernia — détruit face recto par un effet adverse : revient à votre prochaine Standby Phase.
        r.register(SimpleScript.of(77936940L,
                EffectDefinition.builder("marked", CONTINUOUS).onEvent(EffectParts.EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    CardInstance me = ctx.source();
                    if (e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == me.uid && me.zone() == ZoneType.GRAVEYARD
                            && ctx.wasFaceUpWhenItLeftTheField(me) && ctx.controllerWhenItLeftTheField(me) == me.owner
                            && ctx.sentToGraveyardByOpponentThisTurn(me))
                        ctx.setCardCounter(me, "gernia", ctx.state().turnNumber() + (ctx.state().turnPlayer() == me.owner ? 2 : 1));
                })).build(),
                EffectDefinition.builder("revive", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.source().owner
                                && ctx.cardCounter(ctx.source(), "gernia") == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && hasZone(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, self.owner, ctx.choosePosition(self));
                        }).build()));
        // Masked Beast Des Gardius — 2 Sacrifices dont Grand Tiki Elder ou Melchid ; envoyé du Terrain : équipe le Masque.
        r.register(SimpleScript.of(48948935L,
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 2 && mats.stream()
                        .anyMatch(m -> Filters.hasName(m, "Grand Tiki Elder") || Filters.hasName(m, "Melchid the Four-Face Beast"))).build(),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                EffectDefinition.builder("mask", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.MONSTER_ZONE && m.to() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            List<CardInstance> masks = me(ctx).deck().stream().filter(c -> Filters.hasName(c, "The Mask of Remnants")).toList();
                            List<CardInstance> monsters = ctx.state().monstersOnField();
                            if (masks.isEmpty() || monsters.isEmpty() || me(ctx).freeSpellTrapZone() < 0) return;
                            CardInstance t = ctx.select("ygocraft.select.equip_target", monsters, 1, 1).getFirst();
                            ctx.equipSwitchingControl(masks.getFirst(), t);
                        }).build()));
        // The Mask of Remnants — activé normalement, il retourne dans le Deck.
        r.register(SimpleScript.of(22610082L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .resolve(ctx -> {
                    ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner);
                    ctx.shuffleDeck(ctx.source().owner);
                }).build()));
        // Mad Reloader — détruit au combat : envoyez 2 cartes de la main au Cimetière, piochez 2.
        r.register(SimpleScript.of(31034919L, EffectDefinition.builder("reload", TRIGGER).allowedInDamageStep().drawsCards()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    if (me(ctx).hand().size() < 2) return;
                    List<CardInstance> sent = ctx.select("ygocraft.select.send_to_graveyard", me(ctx).hand(), 2, 2);
                    sent.forEach(ctx::sendToGraveyard);
                    ctx.then();
                    ctx.draw(ctx.controller(), 2);
                }).build()));
        // Dark Bribe — Contre-Piège : l'adversaire pioche 1, sa Magie/son Piège est annulé et détruit.
        r.register(SimpleScript.of(77538567L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> com.ygocraft.cards.mrd.MrdScripts.cardActivationBelow(ctx, true, true)
                        && ctx.respondingTo().controller() == ctx.opponent())
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null) return;
                    ctx.draw(ctx.opponent(), 1);
                    ctx.negateActivation(link);
                }).build()));
        // Chaos Burst — attaque adverse : Sacrifiez 1 monstre ; détruit l'attaquant et inflige 1000.
        r.register(SimpleScript.of(4923662L, EffectDefinition.builder("activate", CARD_ACTIVATION).destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .condition(com.ygocraft.cards.lon.LonScripts::opponentDeclaredAttack)
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream().filter(ctx::canBeTributed).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.destroy(t);
                    if (t.zone() != ZoneType.MONSTER_ZONE || ctx.state().card(t.uid) != t) ctx.inflictDamage(ctx.opponent(), 1000);
                }).build()));
        // Felgrand Dragon — Spécial seulement depuis le Cimetière s'il y vient du Terrain ; gagne Niveau x 200.
        r.register(SimpleScript.of(3954901L,
                EffectDefinition.builder("track", CONTINUOUS).onEvent(EffectParts.EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    if (e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD)
                        ctx.setCardCounter(ctx.source(), "from_field", 1);
                })).build(),
                rule("revival", RestrictionKind.SPECIAL_SUMMON_REQUIRES,
                        (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && ctx.cardCounter(c, "from_field") == 1),
                EffectDefinition.builder("feast", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .target(Targeting.exactly(1, (ctx, c) -> ownMonsterInGraveyard(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (faceUp(ctx.source()) && ctx.isStillValidTarget(t)) ctx.modifyStats(ctx.source(), ctx.level(t) * 200, 0);
                        }).build()));
        // Darkblaze Dragon — Invoqué du Cimetière : ATK/DEF doublées ; détruit au combat : dommages = ATK d'origine.
        r.register(SimpleScript.of(39343610L,
                EffectDefinition.builder("blaze", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()
                                && ctx.arrivedFrom(ctx.source()) == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (faceUp(self)) ctx.modifyStats(self, self.data.monster().atk(), self.data.monster().def());
                        }).build(),
                com.ygocraft.cards.fusion.FusionScripts.skydive()));
        // Herald of Creation — 1 fois par tour : défaussez 1 carte ; 1 monstre Niveau 7+ du Cimetière en main.
        r.register(SimpleScript.of(66337215L, EffectDefinition.builder("recall", IGNITION).oncePerTurn()
                .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                .target(Targeting.exactly(1, (ctx, c) -> ownMonsterInGraveyard(ctx, c) && ctx.level(c) >= 7))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));
        // Decoy Dragon — visé par une attaque : Invoque 1 Dragon Niveau 7+ du Cimetière, qui subit l'attaque à sa place.
        r.register(SimpleScript.of(2732323L, EffectDefinition.builder("decoy", TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid)
                .target(Targeting.exactly(1, (ctx, c) -> ownMonsterInGraveyard(ctx, c) && ctx.level(c) >= 7
                        && ctx.race(c) == MonsterRace.DRAGON && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !hasZone(ctx) || !ctx.canBeSpecialSummoned(t)) return;
                    BattlePosition pos = ctx.choosePosition(t);
                    ctx.specialSummon(t, ctx.controller(), pos);
                    CardInstance in = ctx.state().card(t.uid);
                    if (in != null && in.zone() == ZoneType.MONSTER_ZONE && ctx.attacker() != null) ctx.retargetAttack(in);
                }).build()));
        // Trade-In — défaussez 1 monstre Niveau 8 ; piochez 2.
        r.register(SimpleScript.of(38120068L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> me(ctx).deck().size() >= 2)
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream()
                        .filter(c -> c != ctx.source() && c.data.isMonster() && ctx.level(c) == 8).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));
        // Foolish Burial — 1 monstre du Deck au Cimetière.
        r.register(SimpleScript.of(81439174L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> me(ctx).deck().stream().anyMatch(c -> c.data.isMonster()))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> c.data.isMonster()).toList();
                    if (found.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
        // Malevolent Catastrophe — attaque adverse : détruit toutes les Magies et Pièges.
        r.register(SimpleScript.of(1224927L, EffectDefinition.builder("activate", CARD_ACTIVATION).destroysSpellTraps(ctx -> true)
                .condition(com.ygocraft.cards.lon.LonScripts::opponentDeclaredAttack)
                .resolve(ctx -> everythingOnField(ctx).stream().filter(c -> c.zone() != ZoneType.MONSTER_ZONE && c != ctx.source())
                        .toList().forEach(ctx::destroy)).build()));
    }

    private static EffectDefinition rule(String key, RestrictionKind kind, EffectParts.CardFilter affected) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, affected).build();
    }

    private static com.ygocraft.engine.state.PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean hasZone(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean ownMonsterInGraveyard(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && c.data.monster().hasLevel();
    }

    /** Toutes les cartes du Terrain (un Piège-Monstre n'est compté qu'une fois). */
    private static List<CardInstance> everythingOnField(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
    }

    private static int opponentCards(EffectContext ctx) {
        return 1000 * (int) everythingOnField(ctx).stream().filter(c -> c.controller() != ctx.source().controller()).count();
    }

    private static int avatarStat(EffectContext ctx) {
        if (MEASURING.get()) return 0;
        MEASURING.set(true);
        try {
            return 100 + ctx.state().monstersOnField().stream()
                    .filter(m -> m.isFaceUp() && !m.data.name().equals("The Wicked Avatar")).mapToInt(ctx::effectiveAtk).max().orElse(0);
        } finally {
            MEASURING.set(false);
        }
    }

    private static int half(EffectContext ctx) {
        for (CardInstance c : me(ctx).spellTraps())
            if (c.data.isMonster() && c.equippedToUid() != null && c.equippedToUid() == ctx.source().uid)
                return Math.max(0, c.data.monster().atk()) / 2;
        return 0;
    }
}
