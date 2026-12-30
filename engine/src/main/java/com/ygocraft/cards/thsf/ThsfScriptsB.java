package com.ygocraft.cards.thsf;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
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
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** The Secret Forces, lot B : les « Ritual Beast » (霊獣). */
final class ThsfScriptsB {
    private ThsfScriptsB() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    static boolean ritualBeast(CardInstance c) { return Filters.isArchetype(c, "Ritual Beast"); }

    private static boolean tamer(CardInstance c) { return Filters.isArchetype(c, "Ritual Beast Tamer"); }

    private static boolean spiritual(CardInstance c) { return Filters.isArchetype(c, "Spiritual Beast"); }

    private static boolean monster(CardInstance c) { return c.data.isMonster(); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static int freeMain(EffectContext ctx) {
        return (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
    }

    /** « You can only Special Summon "X"(s) once per turn ». */
    private static EffectDefinition.Builder oncePerTurnSummon() {
        return rule("once", RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME, (ctx, c) -> false);
    }

    private static boolean normalSummonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    static void register(CardScriptRegistry r) {
        tamers(r);
        spiritualBeasts(r);
        ulti(r);
        backrow(r);
    }

    // ------------------------------------------------------------------ Dompteurs

    private static void tamers(CardScriptRegistry r) {
        // Lara — Invoquée Normalement : ranime 1 « Ritual Beast » du Cimetière.
        CardFilter graveBeast = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && monster(c) && ritualBeast(c)
                && ctx.canBeSpecialSummoned(c);
        add(r, 87118301L, oncePerTurnSummon(), on("call", TRIGGER).optional().specialSummons()
                .when(ThsfScriptsB::normalSummonedSelf)
                .condition(ctx -> freeMain(ctx) > 0)
                .target(Targeting.exactly(1, graveBeast))
                .resolve(ctx -> reviveTarget(ctx, ZoneType.GRAVEYARD)));

        // Wen — Invoqué Normalement : ramène 1 « Ritual Beast » banni.
        CardFilter banishedBeast = (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller() && monster(c)
                && ritualBeast(c) && ctx.canBeSpecialSummoned(c);
        add(r, 40907115L, oncePerTurnSummon(), on("call", TRIGGER).optional().specialSummons()
                .when(ThsfScriptsB::normalSummonedSelf)
                .condition(ctx -> freeMain(ctx) > 0)
                .target(Targeting.exactly(1, banishedBeast))
                .resolve(ctx -> reviveTarget(ctx, ZoneType.BANISHED)));

        // Elder — après son Invocation Normale : 1 Invocation Normale « Ritual Beast » en plus ce tour (1 fois par tour).
        add(r, 14513016L, oncePerTurnSummon(), on("elder", CONTINUOUS).onEvent((ctx, e) -> {
            if (!normalSummonedSelf(ctx, e)) return;
            String key = "elder:" + ctx.state().turnNumber() + ":" + ctx.controller();
            if (ctx.usedOncePerDuel(key)) return;
            ctx.markUsedOncePerDuel(key);
            ctx.allowExtraNormalSummon(ThsfScriptsB::ritualBeast);
        }));
    }

    private static void reviveTarget(EffectContext ctx, ZoneType from) {
        CardInstance t = ctx.target(0);
        if (!ctx.isStillValidTarget(t) || t.zone() != from || freeMain(ctx) <= 0 || !ctx.canBeSpecialSummoned(t)) return;
        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
    }

    // ------------------------------------------------------------------ Bêtes Spirituelles

    private static void spiritualBeasts(CardScriptRegistry r) {
        // Apelio — Effet Rapide : bannit 1 carte « Ritual Beast » du Cimetière, les « Ritual Beast » gagnent 500 ce tour.
        add(r, 86396750L, oncePerTurnSummon(), on("roar", QUICK).oncePerTurn().allowedInDamageStep()
                .condition(ctx -> up(ctx.source()) && ctx.damageNotYetCalculated())
                .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost",
                        ctx -> me(ctx).graveyard().stream().filter(ThsfScriptsB::ritualBeast).toList(), 1,
                        (ctx, l) -> l.forEach(ctx::banish))))
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.STATS_PLUS_500,
                        (c2, c) -> c.controller() == c2.controller() && up(c) && ritualBeast(c))));

        // Pettlephin — bannit 1 carte « Ritual Beast » de la main : renvoie 1 carte adverse ciblée.
        add(r, 13890468L, oncePerTurnSummon(), on("splash", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost",
                        ctx -> me(ctx).hand().stream().filter(ThsfScriptsB::ritualBeast).toList(), 1,
                        (ctx, l) -> l.forEach(ctx::banish))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                }));

        // Cannahawk — bannit 1 carte « Ritual Beast » du Deck ; en main à votre 2e Standby Phase.
        add(r, 49885567L, oncePerTurnSummon(), on("hoard", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.canBanish() && me(ctx).deck().stream().anyMatch(ThsfScriptsB::ritualBeast))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(ThsfScriptsB::ritualBeast).toList();
                    if (found.isEmpty()) return;
                    CardInstance chosen = ctx.select("ygocraft.select.banish", found, 1, 1).getFirst();
                    ctx.banish(chosen);
                    ctx.shuffleDeck(ctx.controller());
                    CardInstance gone = ctx.state().card(chosen.uid);
                    if (gone != null && gone.zone() == ZoneType.BANISHED) ctx.returnToHandAtStandby(gone, ctx.controller(), 2);
                }));
    }

    // ------------------------------------------------------------------ Bêtes Ultimes (Fusions par bannissement)

    private static final CardFilter BANISHED_TAMER = (ctx, c) -> banishedSummonable(ctx, c) && tamer(c);
    private static final CardFilter BANISHED_SPIRITUAL = (ctx, c) -> banishedSummonable(ctx, c) && spiritual(c);

    private static boolean banishedSummonable(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller() && monster(c)
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
    }

    /** Les trois « Ritual Beast Ulti- » : procédure par bannissement, puis retour à l'Extra Deck pour rendre 2 bannis. */
    private static List<EffectDefinition.Builder> ultiBase() {
        return new ArrayList<>(List.of(
                on("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 2
                        && mats.stream().anyMatch(c -> monster(c) && tamer(c)) && mats.stream().anyMatch(c -> monster(c) && spiritual(c))),
                rule("only_extra", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("separate", QUICK).specialSummons()
                        .condition(ctx -> up(ctx.source())
                                && freeMain(ctx) + (ctx.source().sequence() < 5 ? 1 : 0) >= 2)     // Zone Monstre Extra : ne libère rien
                        .cost(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner)))
                        .target(Targeting.oneEach(BANISHED_TAMER, BANISHED_SPIRITUAL))
                        .resolve(ThsfScriptsB::summonBanished)));
    }

    private static void summonBanished(EffectContext ctx) {
        List<CardInstance> back = new ArrayList<>(ctx.targets().stream()
                .filter(t -> ctx.isStillValidTarget(t) && t.zone() == ZoneType.BANISHED
                        && ctx.canBeSpecialSummoned(t, BattlePosition.FACE_UP_DEFENSE)).toList());
        int room = freeMain(ctx);
        if (back.isEmpty() || room <= 0) return;
        if (back.size() > room) {
            CardInstance keep = ctx.select("ygocraft.select.special_summon", back, 1, 1).getFirst();
            back.stream().filter(c -> c != keep).toList().forEach(ctx::sendToGraveyard);   // les autres : au Cimetière (règle)
            back = new ArrayList<>(List.of(keep));
        }
        ctx.specialSummonTogether(back, ctx.controller(), back.stream().map(c -> BattlePosition.FACE_UP_DEFENSE).toList());
    }

    private static void ulti(CardScriptRegistry r) {
        // Ulti-Apelio — quand il attaque, insensible aux autres cartes jusqu'à la fin de la Damage Step.
        List<EffectDefinition.Builder> apelio = ultiBase();
        apelio.add(on("charge", CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid) ctx.unaffectedDuringThisAttack(ctx.source());
        }));
        add(r, 86274272L, apelio.toArray(EffectDefinition.Builder[]::new));

        // Ulti-Pettlephin — indestructible par les effets.
        List<EffectDefinition.Builder> pettlephin = ultiBase();
        pettlephin.add(rule("unbroken", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, Filters.self()));
        add(r, 12678870L, pettlephin.toArray(EffectDefinition.Builder[]::new));

        // Ulti-Cannahawk — 2 bannis « Ritual Beast » au Cimetière, puis 1 carte du Deck en main.
        List<EffectDefinition.Builder> cannahawk = ultiBase();
        cannahawk.add(on("recall", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && me(ctx).deck().stream().anyMatch(ThsfScriptsB::ritualBeast))
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                        && ritualBeast(c)))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream()
                            .filter(t -> ctx.isStillValidTarget(t) && t.zone() == ZoneType.BANISHED).toList();
                    if (back.isEmpty()) return;
                    back.forEach(ctx::sendToGraveyard);
                    if (back.stream().noneMatch(c -> c.zone() == ZoneType.GRAVEYARD)) return;
                    List<CardInstance> found = me(ctx).deck().stream().filter(ThsfScriptsB::ritualBeast).toList();
                    if (found.isEmpty()) return;
                    ctx.then();
                    ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));
        add(r, 48063985L, cannahawk.toArray(EffectDefinition.Builder[]::new));
    }

    // ------------------------------------------------------------------ Magie et Piège

    private static List<CardInstance> bondTargets(EffectContext ctx) {
        return me(ctx).extraDeck().stream()
                .filter(c -> monster(c) && ritualBeast(c) && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    private static List<CardInstance> myBeasts(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ritualBeast(c)).toList();
    }

    private static void backrow(CardScriptRegistry r) {
        // Bond — bannit 2 « Ritual Beast » : Invoque 1 « Ritual Beast » de l'Extra Deck en ignorant ses conditions.
        add(r, 75457624L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !bondTargets(ctx).isEmpty())
                .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost", ThsfScriptsB::myBeasts, 2,
                        (ctx, l) -> l.forEach(ctx::banish))))
                .resolve(ctx -> {
                    List<CardInstance> found = bondTargets(ctx);
                    if (found.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummonIgnoringConditions(m, ctx.controller(), ctx.choosePosition(m));
                }));

        // Steeds — détruit jusqu'à autant de monstres que vous contrôlez de « Ritual Beast ».
        add(r, 11556339L, on("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !myBeasts(ctx).isEmpty())
                .resolve(ctx -> {
                    int n = myBeasts(ctx).size();
                    List<CardInstance> field = new ArrayList<>(me(ctx).monsters());
                    field.addAll(ctx.state().player(ctx.opponent()).monsters());
                    if (n == 0 || field.isEmpty()) return;
                    ctx.destroyAll(ctx.select("ygocraft.select.destroy_cards", field, 1, Math.min(n, field.size())));
                }));
    }
}
