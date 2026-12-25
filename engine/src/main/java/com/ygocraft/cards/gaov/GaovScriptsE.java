package com.ygocraft.cards.gaov;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Galactic Overlord, lot E (et les cartes PRC1 / J1004 du même lot). */
final class GaovScriptsE {
    private GaovScriptsE() {}

    private static final CardData PHOTON_TOKEN = CardData.monster(17418745L, "Photon Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
            Attribute.LIGHT, MonsterRace.THUNDER, 4, 2000, 0), "");

    static void register(CardScriptRegistry r) {
        // Photon Wyvern — Invoquée Normalement ou par Flip : détruit toutes les cartes Posées adverses.
        r.register(SimpleScript.of(55758589L, on("purge", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .destroysSpellTraps(ctx -> true)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP))
                .condition(ctx -> !setCards(ctx).isEmpty())
                .resolve(ctx -> ctx.destroyAll(setCards(ctx))).build()));

        // Photon Sanctuary — 2 Jetons Photon (n'attaquent pas, pas de Synchro) ; ce tour, seulement des monstres LUMIÈRE.
        r.register(SimpleScript.of(17418744L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> twoZones(ctx) && ctx.cardsSummonedThisTurn().stream()
                        .noneMatch(c -> c.controller() == ctx.controller() && !ctx.hasAttribute(c, Attribute.LIGHT)))
                .cost(Cost.of(ctx -> true, ctx -> {
                    CardFilter dark = (c2, c) -> c.data.isMonster() && c.owner == c2.controller() && !c2.hasAttribute(c, Attribute.LIGHT);
                    ctx.restrictThisTurn(RestrictionKind.NO_NORMAL_SUMMON, dark);
                    ctx.restrictThisTurn(RestrictionKind.NO_FLIP_SUMMON, dark);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, dark);
                }))
                .resolve(ctx -> {
                    if (!twoZones(ctx)) return;
                    for (int i = 0; i < 2; i++) {
                        if (!ctx.specialSummonToken(PHOTON_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                        ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> c.data.id() == PHOTON_TOKEN.id() && ctx.cardCounter(c, "sanctuary") == 0)
                                .forEach(c -> ctx.setCardCounter(c, "sanctuary", 1));
                    }
                    CardFilter tokens = (c2, c) -> c.data.id() == PHOTON_TOKEN.id() && c2.cardCounter(c, "sanctuary") == 1;
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_ATTACK, tokens, Integer.MAX_VALUE);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_SYNCHRO_MATERIAL, tokens, Integer.MAX_VALUE);
                }).build()));

        // Photon Current — Dragon LUMIÈRE attaqué : il gagne l'ATK de l'attaquant jusqu'à la fin de la Damage Step.
        r.register(SimpleScript.of(43813459L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> current(ctx) != null)
                .resolve(ctx -> {
                    CardInstance t = current(ctx);
                    if (t != null) ctx.modifyStatsUntil(t, ctx.effectiveAtk(ctx.attacker()), 0, EffectContext.Until.END_OF_DAMAGE_STEP);
                }).build()));

        // Number 30: Acid Golem — détachez à votre Standby ou 2000 dommages ; aucune Invocation Spéciale ; sans Matériel, pas d'attaque.
        r.register(SimpleScript.of(81330115L,
                on("acid", EffectType.TRIGGER).inflictsDamage((ctx, p) -> p == ctx.controller())
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.overlayCount(ctx.source()) > 0 && ctx.chooseOption(ctx.controller(), "ygocraft.select.acid_golem",
                                    List.of("ygocraft.option.acid_detach", "ygocraft.option.acid_damage")) == 0)
                                ctx.detachMaterials(ctx.source(), 1);
                            else ctx.inflictDamage(ctx.controller(), 2000);
                        }).build(),
                on("lock", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (ctx, c) -> false).build(),
                on("frail", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> c == ctx.source() && ctx.overlayCount(c) == 0).build()));

        // Gagaga Gardna — Invocation sur attaque directe ; visée par une attaque : défaussez 1 carte, elle n'est pas détruite.
        r.register(SimpleScript.of(12423762L,
                on("guard", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() < 0 && ctx.source().zone() == ZoneType.HAND
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent())
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.HAND || !room(ctx)) return;
                            BattlePosition pos = ctx.choosePosition(ctx.source());
                            ctx.specialSummon(ctx.source(), ctx.controller(), pos);
                        }).build(),
                on("brace", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && up(ctx.source()))
                        .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                        .resolve(ctx -> {
                            if (up(ctx.source()) && ctx.attacker() != null) ctx.setCardCounter(ctx.source(), "gardna", stamp(ctx));
                        }).build(),
                on("brace_rule", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.source() && ctx.attacker() != null && ctx.cardCounter(c, "gardna") == stamp(ctx)).build()));

        // Neo Galaxy-Eyes Photon Dragon
        r.register(SimpleScript.of(39272762L,
                on("eclipse", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ
                            && ctx.source().overlayUnits().stream().anyMatch(u -> u.data.name().equals("Galaxy-Eyes Photon Dragon")))
                        ctx.state().allCards().stream().filter(c -> c != ctx.source() && c.zone().isOnField() && c.isFaceUp())
                                .toList().forEach(ctx::negateEffects);
                }).build(),
                on("devour", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            int n = 0;
                            for (CardInstance c : List.copyOf(ctx.state().player(ctx.opponent()).monsters())) {
                                int units = ctx.overlayCount(c);
                                if (units > 0 && ctx.detachMaterials(c, units)) n += units;
                            }
                            if (!up(ctx.source()) || n == 0) return;
                            ctx.modifyStats(ctx.source(), 500 * n, 0);
                            ctx.allowAttacks(ctx.source(), n);
                        }).build()));

        // Number 32: Shark Drake — Invoque chez l'adversaire le monstre qu'elle détruit en attaquant, -1000 ATK, puis réattaque.
        r.register(SimpleScript.of(65676461L,
                on("watch", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "drake", a.attackerUid() == ctx.source().uid ? 1 : 0);
                    else if (e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                            && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()))
                        ctx.setCardCounter(ctx.source(), "victim", d.uid() + 1);
                }).build(),
                on("feed", EffectType.TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "drake") == 1 && ctx.cardCounter(ctx.source(), "victim") == d.uid() + 1
                                && victim(ctx) != null)
                        .condition(ctx -> victim(ctx) != null && ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0)
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            CardInstance v = victim(ctx);
                            if (v == null || !ctx.specialSummon(v, ctx.opponent(), BattlePosition.FACE_UP_ATTACK)) return;
                            ctx.modifyStats(v, -1000, 0);
                            if (up(ctx.source())) ctx.allowAttackAgain(ctx.source());
                        }).build()));

        // Photon Strike Bounzer — annule un effet de monstre activé sur le terrain adverse, 1000 dommages.
        r.register(SimpleScript.of(92661479L, on("bounce", EffectType.QUICK).oncePerTurn().allowedInDamageStep()
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                        && ctx.activatedFromMonsterZone(ctx.respondingTo()))
                .cost(Cost.detach(1))
                .resolve(ctx -> { if (ctx.respondingTo() != null && ctx.negateEffect(ctx.respondingTo())) ctx.inflictDamage(ctx.opponent(), 1000); })
                .build()));

        // Photon Papilloperative — un monstre en Défense passe en Attaque et perd 600 ATK.
        r.register(SimpleScript.of(28150174L, on("flutter", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.position().isAttack()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.position().isAttack()) return;
                    ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                    if (up(t) && t.position().isAttack()) ctx.modifyStats(t, -600, 0);
                }).build()));

        // Number 25: Force Focus — annule les effets d'un monstre à Effet adverse de Niveau 5+ jusqu'à la fin du tour.
        r.register(SimpleScript.of(64554883L, on("focus", EffectType.QUICK).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.isEffectMonster(c)
                        && c.data.monster().hasLevel() && ctx.level(c) >= 5))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int uid = t.uid, incarnation = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c.uid == uid && c.incarnation() == incarnation);
                }).build()));

        // Number 11: Big Eye — prend le contrôle d'un monstre ; ne peut pas attaquer ce tour.
        r.register(SimpleScript.of(80117527L, on("gaze", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.of(ctx -> ctx.overlayCount(ctx.source()) > 0, ctx -> {
                    ctx.detachMaterials(ctx.source(), 1);
                    ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                }))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.controller() == ctx.opponent()) ctx.takeControl(t, null);
                }).build()));

        // Number 7: Lucky Straight — 2 dés : ATK = plus grand × 700 ; total de 7 : 1 des trois effets.
        r.register(SimpleScript.of(82308875L, on("roll", EffectType.IGNITION).specialSummons().drawsCards()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    int a = ctx.rollDie(), b = ctx.rollDie();
                    if (up(ctx.source())) {
                        ctx.setOriginalAtk(ctx.source(), Math.max(a, b) * 700, null);
                        CardInstance self = ctx.source();
                        int incarnation = self.incarnation();
                        ctx.atEndPhaseOfTurn(ctx.state().turnNumber() + 1, later -> {
                            if (self.incarnation() == incarnation) later.setOriginalAtk(self, 700, null);
                        });
                    }
                    if (a + b == 7) ctx.andThen(GaovScriptsE::jackpot);
                }).build()));
    }

    private static void jackpot(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> others = ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source()).toList();
        List<CardInstance> summons = new ArrayList<>(me.hand());
        summons.addAll(me.graveyard());
        summons.addAll(ctx.state().player(ctx.opponent()).graveyard());
        summons.removeIf(c -> !c.data.isMonster() || !ctx.canBeSpecialSummoned(c));
        List<String> options = new ArrayList<>();
        if (!others.isEmpty()) options.add("ygocraft.option.lucky_send");
        if (room(ctx) && !summons.isEmpty()) options.add("ygocraft.option.lucky_summon");
        if (me.deck().size() >= 3) options.add("ygocraft.option.lucky_draw");
        if (options.isEmpty()) return;
        String picked = options.get(ctx.chooseOption(ctx.controller(), "ygocraft.select.lucky_straight", options));
        switch (picked) {
            case "ygocraft.option.lucky_send" -> others.forEach(ctx::sendToGraveyard);
            case "ygocraft.option.lucky_summon" -> {
                CardInstance c = ctx.select("ygocraft.select.special_summon", summons, 1, 1).getFirst();
                BattlePosition pos = ctx.choosePosition(c);
                ctx.specialSummon(c, ctx.controller(), pos);
            }
            default -> {
                ctx.draw(ctx.controller(), 3);
                ctx.andThen(next -> {
                    var hand = next.state().player(next.controller()).hand();
                    next.select("ygocraft.select.discard", List.copyOf(hand), Math.min(2, hand.size()), Math.min(2, hand.size()))
                            .forEach(next::discard);
                });
            }
        }
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean twoZones(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.IntStream.range(0, 5).filter(me::monsterZoneUsable).count() >= 2;
    }

    private static List<CardInstance> setCards(EffectContext ctx) {
        return ctx.state().allCards().stream()
                .filter(c -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()).toList();
    }

    private static CardInstance current(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return ctx.attacker() != null && t != null && up(t) && t.controller() == ctx.controller()
                && ctx.hasAttribute(t, Attribute.LIGHT) && ctx.race(t) == MonsterRace.DRAGON ? t : null;
    }

    /** Identifie l'attaque en cours (tour, n° d'attaque, attaquant). */
    private static int stamp(EffectContext ctx) {
        CardInstance a = ctx.attacker();
        return (ctx.state().turnNumber() * 10 + a.attacksThisTurn()) * 10000 + a.uid;
    }

    private static CardInstance victim(EffectContext ctx) {
        int uid = ctx.cardCounter(ctx.source(), "victim") - 1;
        CardInstance v = uid < 0 ? null : ctx.state().card(uid);
        return v != null && v.zone() == ZoneType.GRAVEYARD && v.owner == ctx.opponent() && ctx.canBeSpecialSummoned(v) ? v : null;
    }
}
