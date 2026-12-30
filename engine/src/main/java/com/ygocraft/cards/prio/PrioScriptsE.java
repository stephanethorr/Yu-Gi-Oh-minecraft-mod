package com.ygocraft.cards.prio;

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
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Primal Origin, lot E (+ SDLI/YZ05 du lot). */
final class PrioScriptsE {
    private PrioScriptsE() {}

    public static final CardData PHANTOM = token(1426715L, "Phantom Token", 500);
    public static final CardData MANIPULATOR = token(32446631L, "Manipulator Token", 0);

    private static CardData token(long id, String name, int stats) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.DARK, MonsterRace.FIEND, 1, stats, stats), "");
    }

    private static final String RAGNAZERO = "Number 103: Ragnazero", SENTRY = "Number 102: Star Seraph Sentry",
            RHAPSODY = "Number 80: Rhapsody in Berserk", SOULS = "Number 43: Manipulator of Souls", THRONE_C = "Number C";
    private static final Pattern NUMBER = Pattern.compile("Number (C?)(\\d+):.*");

    static void register(CardScriptRegistry r) {
        // Number 103: Ragnazero — Rapide : détruit un monstre adverse en Attaque à l'ATK modifiée, puis piochez.
        add(r, 94380860L, on("zero", QUICK).oncePerTurn().allowedInDamageStep().destroysTargets().threatensMonsters().drawsCards()
                .condition(ctx -> up(ctx.source()) && !ctx.state().player(ctx.controller()).deck().isEmpty())
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.position().isAttack() && altered(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.destroy(t)) ctx.draw(ctx.controller(), 1);
                }));

        // Number C103: Ragnafinity — dommages égaux à l'écart d'ATK puis bannissement ; revient du Cimetière si « Ragnazero » y est.
        add(r, 20785975L,
                on("finity", QUICK).oncePerTurn().threatensMonsters().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && altered(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int diff = Math.abs(ctx.effectiveAtk(t) - ctx.originalAtk(t));
                            if (diff == 0) return;
                            int before = ctx.state().player(ctx.opponent()).lifePoints();
                            ctx.inflictDamage(ctx.opponent(), diff);
                            if (ctx.state().player(ctx.opponent()).lifePoints() < before) ctx.banish(t);
                        }),
                on("grave_revive", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.materialsWhenItLeftTheField(ctx.source()) > 0)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ragnazeroInGrave(ctx) && room(ctx)
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD && ragnazeroInGrave(ctx) && room(ctx))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Number C102: Archfiend Seraph — détachez 2 à la place de la destruction ; plus de Matériel : 1500 dommages ; « Sentry » : annule.
        add(r, 67173574L,
                on("shell", CONTINUOUS).restriction(RestrictionKind.MAY_DETACH_TWO_INSTEAD, Filters.self()),
                on("last", TRIGGER).allowedInDamageStep().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.MaterialDetached d && d.xyzUid() == ctx.source().uid
                                && up(ctx.source()) && ctx.source().overlayUnits().isEmpty())
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1500)),
                on("zero_atk", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && hasMaterial(ctx.source(), SENTRY))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.effectiveAtk(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || ctx.effectiveAtk(t) <= 0 || t.controller() != ctx.opponent()) return;
                            ctx.setFinalAtk(t, 0);
                            if (ctx.effectiveAtk(t) == 0) ctx.negateEffects(t);
                        }));

        // Number 80: Rhapsody in Berserk — s'équipe à un Xyz (+1200) ; bannit une carte du Cimetière adverse, 2 fois par tour.
        add(r, 93568288L,
                equip(1200),
                banishGrave("eat").condition(ctx -> up(ctx.source())),
                banishGrave("eat_again").condition(ctx -> up(ctx.source()) && ctx.hardUsedThisTurn("eat")));

        // Number C80: Requiem in Berserk — s'équipe à un Xyz (+2000) et meurt à sa place ; « 80 » : bannit une carte du Terrain.
        add(r, 20563387L,
                equip(2000),
                on("substitute", CONTINUOUS).restriction(RestrictionKind.DESTROYED_INSTEAD, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                on("requiem", IGNITION)
                        .condition(ctx -> up(ctx.source()) && hasMaterial(ctx.source(), RHAPSODY))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { CardInstance t = ctx.target(0); if (ctx.isStillValidTarget(t)) ctx.banish(t); }));

        // Number 43: Manipulator of Souls — s'équipe un « Number » du Cimetière ; indestructible ; quand vous gagnez des LP.
        add(r, 56051086L,
                on("equip_number", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && Filters.isArchetype(c, "Number")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t)) ctx.equipMonster(t, ctx.source());
                        }),
                on("steady_battle", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.source() && holdsNumber(ctx)),
                on("steady_effect", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> c == ctx.source() && holdsNumber(ctx)),
                on("harvest", TRIGGER).optional().oncePerTurn().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.LifePointsChanged l && l.player() == ctx.controller() && l.newLp() > l.oldLp())
                        .condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> {
                            int gained = ctx.triggerEvents().stream()
                                    .filter(e -> e instanceof DuelEvent.LifePointsChanged l && l.player() == ctx.controller() && l.newLp() > l.oldLp())
                                    .mapToInt(e -> ((DuelEvent.LifePointsChanged) e).newLp() - ((DuelEvent.LifePointsChanged) e).oldLp()).sum();
                            if (!up(ctx.source()) || gained <= 0) return;
                            ctx.modifyStats(ctx.source(), gained, 0);
                            ctx.inflictDamage(ctx.opponent(), gained);
                        }));

        // Number C43: High Manipulator of Chaos — vos Jetons attaquent deux fois ; « 43 » : Jeton à la moitié des LP adverses.
        add(r, 32446630L,
                on("twice", CONTINUOUS).restriction(RestrictionKind.SECOND_ATTACK, (ctx, c) -> c.controller() == ctx.controller() && c.isToken()),
                on("spawn", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && hasMaterial(ctx.source(), SOULS) && room(ctx))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            if (!room(ctx)) return;
                            int half = ctx.state().player(ctx.opponent()).lifePoints() / 2;
                            Set<Integer> before = ctx.state().player(ctx.controller()).monsters().stream().map(c -> c.uid).collect(java.util.stream.Collectors.toSet());
                            if (!ctx.specialSummonToken(MANIPULATOR, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                            ctx.state().player(ctx.controller()).monsters().stream().filter(c -> !before.contains(c.uid)).toList()
                                    .forEach(c -> { ctx.setFinalAtk(c, half); ctx.setFinalDef(c, half); });
                        }));

        // Rank-Up-Magic - The Seventh One — à la pioche normale : gardez-la révélée ; au début de la Main Phase 1.
        add(r, 57734012L,
                on("reveal", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDrawn d && d.uid() == ctx.source().uid && !ctx.drawnByEffect(d)
                                && ctx.state().phase() == Phase.DRAW && ctx.source().zone() == ZoneType.HAND)
                        .condition(ctx -> !ctx.usedOncePerDuel("seventh_one"))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.HAND) return;
                            int uid = me.uid, life = me.incarnation();
                            ctx.reveal(me);
                            ctx.setCardCounter(me, "seventh", ctx.state().turnNumber());
                            ctx.restrictThisTurn(RestrictionKind.HANDS_REVEALED, (c2, c) -> c.uid == uid && c.incarnation() == life
                                    && (c2.state().phase() == Phase.DRAW || c2.state().phase() == Phase.STANDBY || c2.atStartOfMainPhase1()));
                        }),
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> ctx.atStartOfMainPhase1() && ctx.source().zone() == ZoneType.HAND
                                && ctx.cardCounter(ctx.source(), "seventh") == ctx.state().turnNumber()
                                && !ctx.usedOncePerDuel("seventh_one") && !firstSevenths(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (ctx.usedOncePerDuel("seventh_one")) return;
                            ctx.markUsedOncePerDuel("seventh_one");
                            List<CardInstance> firsts = firstSevenths(ctx);
                            if (firsts.isEmpty()) return;
                            CardInstance first = ctx.select("ygocraft.select.special_summon", firsts, 1, 1).getFirst();
                            String upgrade = upgradeName(first);
                            BattlePosition pos = ctx.choosePosition(first);
                            boolean done = first.zone() == ZoneType.EXTRA_DECK ? ctx.specialSummonFromExtra(first, pos)
                                    : ctx.specialSummon(first, ctx.controller(), pos);
                            if (!done) return;
                            List<CardInstance> seconds = extra(ctx).stream()
                                    .filter(x -> x.data.name().startsWith(upgrade) && ctx.rankUpSummonable(x, first)).toList();
                            if (seconds.isEmpty()) return;
                            ctx.then();
                            CardInstance x = ctx.select("ygocraft.select.special_summon", seconds, 1, 1).getFirst();
                            ctx.rankUpSummon(x, first, ctx.choosePosition(x));
                        }));

        // Don Thousand's Throne — fin du tour adverse : 500 LP par dommage de combat ; sacrifiez-le : annule l'attaque, « Number C ».
        add(r, 93238626L,
                on("activate", CARD_ACTIVATION).condition(PrioScriptsE::alone),
                on("unique", CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("tribute", TRIGGER).oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.state().turnPlayer() == ctx.opponent()
                                && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp())
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return;
                            int n = ctx.battleDamageTimesThisTurn(ctx.controller());
                            if (n > 0) ctx.gainLifePoints(ctx.controller(), 500 * n);
                        }),
                on("rank_up_c", QUICK).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                                && ctx.state().battleStep() == BattleStep.BATTLE && !throneUpgrades(ctx).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> {
                            CardInstance base = ctx.attackTarget();
                            if (!ctx.negateAttack() || base == null || !up(base) || base.controller() != ctx.controller()) return;
                            List<CardInstance> found = upgrades(ctx, base);
                            if (found.isEmpty()) return;
                            CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.rankUpSummon(x, base, ctx.choosePosition(x));
                        }));

        // Xyz Universe — 2 Xyz du Terrain au Cimetière ; Xyz (hors « Number ») de Rang somme ou somme-1 avec cette carte dessous.
        add(r, 11109820L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.source().zone() != ZoneType.GRAVEYARD)
                .target(new Targeting(2, 2, (ctx, c) -> up(c) && xyz(c),
                        (ctx, chosen) -> chosen.size() == 2 && !universe(ctx, chosen.get(0), chosen.get(1)).isEmpty()))
                .resolve(ctx -> {
                    ctx.preventAllDamageTo(ctx.opponent(), ctx.state().turnNumber());
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (a == null || b == null || !ctx.isStillValidTarget(a) || !ctx.isStillValidTarget(b)) return;
                    int sum = a.data.monster().rank() + b.data.monster().rank();
                    ctx.sendToGraveyard(a);
                    ctx.sendToGraveyard(b);
                    if (a.zone() != ZoneType.GRAVEYARD || b.zone() != ZoneType.GRAVEYARD) return;
                    List<CardInstance> found = extraOfRank(ctx, sum);
                    if (found.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummonFromExtra(x, ctx.choosePosition(x))) return;
                    if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE) ctx.attachMaterial(ctx.source(), x);
                }));

        // Number 48: Shadow Lich — tour adverse : Jeton ; protégé par ses Jetons ; +500 par Jeton.
        add(r, 1426714L,
                on("phantom", QUICK).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() == ctx.opponent() && room(ctx))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> { if (room(ctx)) ctx.specialSummonToken(PHANTOM, ctx.controller(), BattlePosition.FACE_UP_DEFENSE); }),
                on("hide", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED,
                        (ctx, c) -> c == ctx.source() && phantoms(ctx) > 0),
                on("feed", CONTINUOUS).scalingAura(Filters.self(), ctx -> 500 * phantoms(ctx), ctx -> 0));

        // Number 72: Shogi Rook — détachez 2 : détruit un monstre face recto et une Magie/Piège Posée adverses ; dommages divisés par 2.
        add(r, 75253697L, on("rook", IGNITION).oncePerTurn().destroysTargets().threatensMonsters().destroysSpellTraps(ctx -> true)
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(2))
                .target(Targeting.oneEach((ctx, c) -> up(c) && c.controller() == ctx.opponent(),
                        (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && !c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    List<CardInstance> still = Stream.of(ctx.target(0), ctx.target(1))
                            .filter(t -> t != null && ctx.isStillValidTarget(t)).toList();
                    still.forEach(ctx::destroy);
                    ctx.halveBattleDamageThisTurn(ctx.opponent());
                }));
    }

    // ---- aides ----

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean xyz(CardInstance c) { return c.data.isMonster() && c.data.monster().isXyz(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean altered(EffectContext ctx, CardInstance c) { return ctx.effectiveAtk(c) != ctx.originalAtk(c); }

    private static boolean hasMaterial(CardInstance c, String name) {
        return c.overlayUnits().stream().anyMatch(u -> u.data.name().equals(name));
    }

    private static List<CardInstance> extra(EffectContext ctx) { return ctx.state().player(ctx.controller()).extraDeck(); }

    private static boolean ragnazeroInGrave(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(c -> c.data.name().equals(RAGNAZERO));
    }

    /** « You can target 1 face-up Xyz Monster you control; equip this monster you control to that target. » */
    private static EffectDefinition.Builder equip(int bonus) {
        return on("equip", IGNITION)
                .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && up(c) && c.controller() == ctx.controller() && xyz(c)))
                .resolve(ctx -> {
                    CardInstance me = ctx.source(), t = ctx.target(0);
                    if (!up(me)) return;
                    if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller() || !ctx.equipMonster(me, t)) {
                        ctx.sendToGraveyard(me);
                        return;
                    }
                    ctx.adjustEquipBonus(ctx.state().card(me.uid), bonus, 0);
                });
    }

    private static EffectDefinition.Builder banishGrave(String key) {
        return on(key, IGNITION).hardOncePerTurn()
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                .resolve(ctx -> { CardInstance t = ctx.target(0); if (ctx.isStillValidTarget(t)) ctx.banish(t); });
    }

    private static boolean holdsNumber(EffectContext ctx) {
        return ctx.state().player(0).spellTraps().stream().anyMatch(c -> equippedNumber(ctx, c))
                || ctx.state().player(1).spellTraps().stream().anyMatch(c -> equippedNumber(ctx, c));
    }

    private static boolean equippedNumber(EffectContext ctx, CardInstance c) {
        return c.isFaceUp() && Integer.valueOf(ctx.source().uid).equals(c.equippedToUid()) && Filters.isArchetype(c, "Number");
    }

    private static String upgradeName(CardInstance base) {
        Matcher m = NUMBER.matcher(base.data.name());
        return m.matches() ? "Number C" + m.group(2) + ":" : "?";
    }

    /** « 1 monster that has a number between "Number 101" and "Number 107" in its name, except "Number C" » (Extra ou Cimetière). */
    private static List<CardInstance> firstSevenths(EffectContext ctx) {
        if (!room(ctx)) return List.of();
        return Stream.concat(extra(ctx).stream(), ctx.state().player(ctx.controller()).graveyard().stream())
                .filter(c -> {
                    Matcher m = NUMBER.matcher(c.data.name());
                    if (!m.matches() || !m.group(1).isEmpty()) return false;
                    int n = Integer.parseInt(m.group(2));
                    if (n < 101 || n > 107 || !(c.zone() == ZoneType.EXTRA_DECK ? ctx.canBeSpecialSummonedFromExtra(c) : ctx.canBeSpecialSummoned(c))) return false;
                    String upgrade = "Number C" + n + ":";
                    return extra(ctx).stream().anyMatch(x -> x != c && x.data.name().startsWith(upgrade));
                }).toList();
    }

    private static boolean alone(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).spellTraps().stream()
                .noneMatch(c -> c != ctx.source() && c.isFaceUp() && c.data.id() == ctx.source().data.id());
    }

    private static List<CardInstance> upgrades(EffectContext ctx, CardInstance base) {
        String upgrade = upgradeName(base);
        return extra(ctx).stream().filter(x -> x.data.name().startsWith(upgrade) && ctx.rankUpSummonable(x, base)).toList();
    }

    /** L'attaque en cours vise un de vos « Number » (hors « C ») pour lequel une « Number C » attend. */
    private static List<CardInstance> throneUpgrades(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        if (t == null || !up(t) || t.controller() != ctx.controller()) return List.of();
        Matcher m = NUMBER.matcher(t.data.name());
        return m.matches() && m.group(1).isEmpty() ? upgrades(ctx, t) : List.of();
    }

    private static List<CardInstance> extraOfRank(EffectContext ctx, int sum) {
        return extra(ctx).stream().filter(x -> xyz(x) && !x.data.name().startsWith("Number ")
                && (x.data.monster().rank() == sum || x.data.monster().rank() == sum - 1) && ctx.canBeSpecialSummonedFromExtra(x)).toList();
    }

    private static List<CardInstance> universe(EffectContext ctx, CardInstance a, CardInstance b) {
        return extraOfRank(ctx, a.data.monster().rank() + b.data.monster().rank());
    }

    private static int phantoms(EffectContext ctx) {
        return (int) ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && c.data.name().equals("Phantom Token")).count();
    }
}
