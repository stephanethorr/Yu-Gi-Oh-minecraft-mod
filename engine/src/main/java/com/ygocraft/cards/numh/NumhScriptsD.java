package com.ygocraft.cards.numh;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/** Number Hunters et decks de démarrage de la même époque, lot D. */
final class NumhScriptsD {
    private NumhScriptsD() {}

    static void register(CardScriptRegistry r) {
        // CXyz Skypalace Babylon — moitié de l'ATK d'origine ; avec Gangaridai en Matériel : seconde attaque d'affilée.
        add(r, 49202331L,
                on("crush", EffectType.TRIGGER).allowedInDamageStep().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> victim(ctx, e, true) != null)
                        .resolve(ctx -> {
                            CardInstance v = victimOf(ctx);
                            if (v != null) ctx.inflictDamage(ctx.opponent(), Math.max(0, ctx.originalAtk(v)) / 2);
                        }),
                on("again", EffectType.TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> has(ctx, "Skypalace Gangaridai") && victim(ctx, e, false) != null)
                        .cost(Cost.detach(1))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.allowAttackAgain(ctx.source()); }));

        // CXyz Comics Hero Legend Arthur — 1 fois par tour indestructible au combat ; avec King Arthur : bannit et inflige.
        add(r, 13030280L,
                rule("guard", RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, (ctx, c) -> c == ctx.source()),
                on("judge", EffectType.TRIGGER).optional().allowedInDamageStep().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> has(ctx, "Comics Hero King Arthur") && victim(ctx, e, true) != null && ctx.canBanishFromGraveyard())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            CardInstance v = victimOf(ctx);
                            if (v == null) return;
                            int uid = v.uid, atk = Math.max(0, ctx.originalAtk(v));
                            ctx.banish(v);
                            CardInstance now = ctx.state().card(uid);
                            if (now == null || now.zone() != ZoneType.BANISHED || atk == 0) return;
                            ctx.then();
                            ctx.inflictDamage(ctx.opponent(), atk);
                        }));

        // Skypalace Gangaridai — détruit 1 carte adverse et 1000 dommages ; n'attaque pas ce tour.
        add(r, 3814632L,
                on("note", EffectType.CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), "charged", ctx.state().turnNumber());
                })),
                on("bombard", EffectType.IGNITION).hardOncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true).inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detachAnd(1, ctx -> ctx.cardCounter(ctx.source(), "charged") != ctx.state().turnNumber(), ctx -> {
                            CardInstance me = ctx.source();
                            int life = me.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c == me && c.incarnation() == life);
                        }))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.zone().isOnField() || t.controller() != ctx.opponent() || !ctx.destroy(t)) return;
                            ctx.inflictDamage(ctx.opponent(), 1000);
                        }));

        // Comics Hero King Arthur — au combat, détache un Matériel à la place ; alors +500 ATK et 500 dommages.
        add(r, 77631175L,
                rule("shield", RestrictionKind.MAY_DETACH_INSTEAD_IN_BATTLE, (ctx, c) -> c == ctx.source()),
                on("rise", EffectType.TRIGGER).allowedInDamageStep().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.OVERLAY && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), EffectContext.DETACHED_INSTEAD_UNIT) == m.uid() + 1)
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), EffectContext.DETACHED_INSTEAD_UNIT, 0);
                            if (!up(ctx.source())) return;
                            ctx.modifyStats(ctx.source(), 500, 0);
                            ctx.then();
                            ctx.inflictDamage(ctx.opponent(), 500);
                        }));

        // Crane Crane — Invoquée Normalement : 1 monstre de Niveau 3 du Cimetière, effets annulés.
        add(r, 28637168L, on("lift", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .condition(ctx -> !ctx.freeMonsterZoneCodes().isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().hasLevel() && c.data.monster().level() == 3 && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || ctx.freeMonsterZoneCodes().isEmpty()) return;
                    int uid = t.uid;
                    BattlePosition pos = ctx.choosePosition(t);
                    if (!ctx.specialSummon(t, ctx.controller(), pos)) return;
                    CardInstance back = ctx.state().card(uid);
                    if (back != null) ctx.negateEffects(back);
                }));

        // Swords of Burning Light — sans monstre chez vous, l'adversaire n'attaque pas ; sinon (ou 5 cartes en main adverse) détruite.
        add(r, 93087299L,
                on("activate", EffectType.CARD_ACTIVATION),
                rule("hold", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.controller() == ctx.opponent()
                        && ctx.state().player(ctx.controller()).monsters().isEmpty()),
                rule("fade", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> ctx.state().player(ctx.controller()).monsters().isEmpty()
                        && ctx.state().player(ctx.opponent()).hand().size() < 5));

        // Butterspy Protection — 1 monstre en Attaque passe en Défense ; vos dommages sont divisés par 2 ce tour.
        add(r, 63630268L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.position().isAttack()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t) && t.position().isAttack())
                        ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                    ctx.halveDamageThisTurn(ctx.controller());
                }));
    }

    // ------------------------------------------------------------------ aides

    /** Le monstre que la source vient de détruire au combat ({@code toGrave} : envoyé au Cimetière), sinon null. */
    private static CardInstance victim(EffectContext ctx, DuelEvent e, boolean toGrave) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || !up(ctx.source())) return null;
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                .filter(c -> c.uid == d.uid() && (!toGrave || c.zone() == ZoneType.GRAVEYARD)).findFirst().orElse(null);
    }

    private static CardInstance victimOf(EffectContext ctx) {
        return ctx.triggerEvents().stream().map(e -> victim(ctx, e, true)).filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    private static boolean has(EffectContext ctx, String material) {
        return ctx.source().overlayUnits().stream().anyMatch(m -> Filters.hasName(m, material));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }
}
