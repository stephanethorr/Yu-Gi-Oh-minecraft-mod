package com.ygocraft.cards.dt06c;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.lod.LodScripts;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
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
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Duel Terminal 6b, lot E : Vylon, Gishki et Gusto. */
final class Dt06cScriptsE {
    private Dt06cScriptsE() {}

    static void register(CardScriptRegistry r) {
        vylon(r);
        gishki(r);
        gusto(r);
    }

    // ------------------------------------------------------------------ Vylon

    private static void vylon(CardScriptRegistry r) {
        CardFilter vylon = Filters.faceUpMonster().and((ctx, c) -> Filters.isArchetype(c, "Vylon"));

        // Vylon Pentachloro — Union ; le monstre équipé détruit au combat : détruit 1 carte adverse.
        r.register(new SimpleScript(47228077L, MfcScripts.union(vylon, 0, 0, false, true,
                on("shatter", TRIGGER).optional().allowedInDamageStep().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when(MfcScripts::holderDestroyedByBattle)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));

        // Vylon Tesseract — Union ; le monstre équipé détruit au combat : ressuscite un « Vylon » de Niveau 4 ou moins.
        r.register(new SimpleScript(84313685L, MfcScripts.union(vylon, 0, 0, false, true,
                on("relink", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when(MfcScripts::holderDestroyedByBattle)
                        .condition(ctx -> room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> mineInGrave(ctx, c) && c.data.isMonster() && Filters.isArchetype(c, "Vylon")
                                && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build())));

        // Vylon Stigma — 1 fois par tour, à tout moment : déplace un Équipement « Vylon » vers un monstre approprié.
        CardFilter gear = (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.controller() == ctx.controller() && c.isFaceUp()
                && c.equippedToUid() != null && Filters.isArchetype(c, "Vylon");
        CardFilter wearer = Filters.faceUpMonster();
        add(r, 10712320L, on("rewire", QUICK).oncePerTurn().allowedInDamageStep()
                .condition(ctx -> up(ctx.source()) && ctx.state().damageTiming() == null)
                .target(Targeting.oneEach(gear, wearer).withSetRule((ctx, s) -> s.size() == 2
                        && (gear.test(ctx, s.get(0)) && fits(ctx, s.get(0), s.get(1))
                        || gear.test(ctx, s.get(1)) && fits(ctx, s.get(1), s.get(0)))))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    CardInstance equip = gear.test(ctx, a) ? a : b, to = equip == a ? b : a;
                    if (ctx.isStillValidTarget(equip) && ctx.isStillValidTarget(to) && to.isFaceUp()) ctx.moveEquip(equip, to);
                }));

        // Vylon Disigma (Xyz) — détache 1 : équipe un monstre à effet adverse en Attaque ; même Attribut = détruit au combat.
        add(r, 39987164L,
                on("absorb", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0)
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && c.isFaceUp() && c.position().isAttack() && ctx.isEffectMonster(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && t.isFaceUp() && t.position().isAttack()
                                    && ctx.equipMonster(t, ctx.source()))
                                ctx.setCardCounter(ctx.state().card(t.uid), "disigma", ctx.source().uid + 1);
                        }),
                on("annul", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && sameAttributeFoe(ctx) != null)
                        .resolve(ctx -> { CardInstance f = sameAttributeFoe(ctx); if (f != null) ctx.destroy(f); }));

        // Vylon Polytope — les Cartes Monstres « Vylon » équipées redeviennent des monstres, en Défense, bannies ensuite.
        CardFilter worn = (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.controller() == ctx.controller() && c.equippedToUid() != null
                && c.data.isMonster() && Filters.isArchetype(c, "Vylon") && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
        add(r, 65659181L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx))
                .target(new Targeting(1, 5, worn).withSetRule((ctx, s) -> s.size() <= freeZones(ctx)))
                .resolve(ctx -> {
                    List<CardInstance> still = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (still.size() > freeZones(ctx)) return;
                    for (CardInstance c : still) if (ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE))
                        ctx.banishWhenItLeaves(ctx.state().card(c.uid));
                }));

        // Vylon Segment — Équipement « Vylon » : pas ciblé par les effets de monstre ou Pièges adverses ; envoyé : cherche une Magie.
        Predicate<CardInstance> vylonSpell = c -> c.data.isSpell() && Filters.isArchetype(c, "Vylon");
        r.register(new SimpleScript(1644289L, List.of(
                MrdScripts.equipActivation(vylon, 0, 0), LobScripts.equipOnlyTo(vylon),
                on("ward_monsters", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT_MONSTERS,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                on("ward_traps", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT_TRAPS,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                on("thread", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(vylonSpell))
                        .resolve(ctx -> search(ctx, vylonSpell)).build())));
    }

    private static boolean fits(EffectContext ctx, CardInstance equip, CardInstance to) {
        return to.zone() == ZoneType.MONSTER_ZONE && equip.equippedToUid() != null && equip.equippedToUid() != to.uid && ctx.canEquipTo(equip, to);
    }

    /** Le monstre que Disigma combat, s'il a le même Attribut qu'un monstre qu'elle s'est équipé par son effet. */
    private static CardInstance sameAttributeFoe(EffectContext ctx) {
        CardInstance me = ctx.source(), a = ctx.attacker(), t = ctx.attackTarget();
        if (!up(me) || a == null || t == null || a != me && t != me) return null;
        CardInstance foe = a == me ? t : a;
        if (foe.zone() != ZoneType.MONSTER_ZONE || !foe.isFaceUp()) return null;
        return ctx.state().allCards().stream().anyMatch(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.equippedToUid() != null
                && c.equippedToUid() == me.uid && ctx.cardCounter(c, "disigma") == me.uid + 1
                && ctx.hasAttribute(foe, ctx.attribute(c))) ? foe : null;
    }

    // ------------------------------------------------------------------ Gishki

    private static void gishki(CardScriptRegistry r) {
        // Gishki Vision — Sacrifice entier d'un Rituel EAU ; se défausse pour chercher un Rituel « Gishki ».
        Predicate<CardInstance> gishkiRitual = c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.RITUAL
                && Filters.isArchetype(c, "Gishki");
        add(r, 47106439L,
                on("whole", CONTINUOUS).restriction(RestrictionKind.RITUAL_WHOLE_TRIBUTE,
                        (ctx, c) -> ctx.hasAttribute(c, Attribute.WATER) && c.data.isMonster()),
                on("seek", IGNITION).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).deck().stream().anyMatch(gishkiRitual))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.discard(ctx.source())))
                        .resolve(ctx -> search(ctx, gishkiRitual)));

        // Gishki Emilia — Esprit ; Invoquée Normalement / retournée : annule les effets des Pièges sur le Terrain.
        r.register(new SimpleScript(73551138L, LodScripts.spirit(on("lull", TRIGGER)
                .when((ctx, e) -> normalOrFlipped(ctx, e))
                .condition(ctx -> otherGishki(ctx))
                .resolve(ctx -> {
                    if (otherGishki(ctx)) ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                            (x, c) -> x.state().phase() != Phase.END && c.data.isTrap() && c.zone().isOnField());   // jusqu'à l'End Phase
                }).build())));

        // Gishki Mollusk — envoyée au Cimetière par un effet : les 3 du dessus, toutes dessus ou toutes dessous.
        add(r, 19959742L, on("sift", TRIGGER)
                .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD
                        && (e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid && !s.from().isOnField()
                        || e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.GRAVEYARD && ctx.sentToGraveyardBy(ctx.source()) != null))
                .condition(ctx -> !me(ctx).deck().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> top = List.copyOf(me(ctx).deck().subList(0, Math.min(3, me(ctx).deck().size())));
                    if (top.isEmpty()) return;
                    int where = ctx.chooseOption(ctx.controller(), "ygocraft.select.top_or_bottom",
                            List.of("ygocraft.option.deck_top", "ygocraft.option.deck_bottom"));
                    List<CardInstance> order = ctx.select(where == 0 ? "ygocraft.select.big_eye" : "ygocraft.select.deck_bottom",
                            top, top.size(), top.size());
                    if (where == 0) ctx.reorderDeckTop(ctx.controller(), order);
                    else new ArrayList<>(order).forEach(ctx::sendToDeckBottom);
                }));

        // Evigishki Gustkraken — Invoqué par Rituel : voit 2 cartes au hasard de la main adverse, en mélange 1.
        add(r, 45222299L, on("ink", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.RITUAL)
                .condition(ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> hand = new ArrayList<>(ctx.state().player(ctx.opponent()).hand());
                    List<CardInstance> seen = new ArrayList<>();
                    while (seen.size() < 2 && !hand.isEmpty()) seen.add(hand.remove(ctx.randomIndex(hand.size())));
                    if (seen.isEmpty()) return;
                    CardInstance c = ctx.selectRevealed("ygocraft.select.shuffle_into_deck", seen, 1, 1).getFirst();
                    ctx.shuffleIntoDeckOf(c, c.owner);
                }));

        // Aquamirror Illusion — un Rituel « Gishki » de la main, qui n'attaque pas et revient à l'End Phase.
        add(r, 64437633L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx) && me(ctx).hand().stream().anyMatch(c -> gishkiRitual.test(c) && ctx.canBeSpecialSummonedProperly(c)))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).hand().stream().filter(c -> gishkiRitual.test(c) && ctx.canBeSpecialSummonedProperly(c)).toList();
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummonIgnoringConditions(pick, ctx.controller(), ctx.choosePosition(pick))) return;
                    CardInstance m = ctx.state().card(pick.uid);
                    ctx.forbidAttackUntilTurn(m, Integer.MAX_VALUE);
                    ctx.returnToHandAtEndOfTurn(m);
                }));
    }

    private static boolean otherGishki(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c != ctx.source() && c.isFaceUp() && Filters.isArchetype(c, "Gishki"));
    }

    private static boolean normalOrFlipped(EffectContext ctx, DuelEvent e) {
        if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
            return s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP;
        return e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                && p.position().isFaceUp();
    }

    // ------------------------------------------------------------------ Gusto

    private static void gusto(CardScriptRegistry r) {
        // Gusto Falco — quitte le Terrain face recto pour le Cimetière (hors combat) : un « Gusto » face verso.
        add(r, 46044841L, on("nest", TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source())
                        && !ctx.wasDestroyedByBattleThisTurn(ctx.source()))
                .condition(ctx -> room(ctx) && ctx.faceDownAllowed() && !gustos(ctx, c -> true, BattlePosition.FACE_DOWN_DEFENSE).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = gustos(ctx, c -> true, BattlePosition.FACE_DOWN_DEFENSE);
                    if (!room(ctx) || !ctx.faceDownAllowed() || found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(pick, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Kamui — FLIP : un Syntoniseur « Gusto » du Deck.
        Predicate<CardInstance> tuner = c -> c.data.monster().isTuner();
        add(r, 72439556L, on("call", FLIP).specialSummons()
                .condition(ctx -> room(ctx) && !gustos(ctx, tuner, BattlePosition.FACE_UP_ATTACK).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = gustos(ctx, tuner, BattlePosition.FACE_UP_ATTACK);
                    if (!room(ctx) || found.isEmpty()) return;
                    CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Daigusto Falcos — Invoqué par Synchro : +600 ATK à tous les « Gusto » présents.
        add(r, 34109611L, on("updraft", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                .resolve(ctx -> ctx.state().allCards().stream()
                        .filter(c -> up(c) && Filters.isArchetype(c, "Gusto")).toList()
                        .forEach(c -> ctx.modifyStats(c, 600, 0))));

        // Whirlwind of Gusto — sans monstre : mélange 2 « Gusto » du Cimetière, puis Invoque 1 « Gusto » DEF ≤ 1000.
        Predicate<CardInstance> weak = c -> c.data.monster().def() <= 1000 && !c.data.isExtraDeck();
        add(r, 91822647L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).monsters().isEmpty())
                .target(Targeting.exactly(2, (ctx, c) -> mineInGrave(ctx, c) && c.data.isMonster() && Filters.isArchetype(c, "Gusto")))
                .resolve(ctx -> {
                    List<CardInstance> still = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (still.size() < 2) return;
                    // choisi avant de mélanger (les cartes mélangées peuvent être Invoquées)
                    List<CardInstance> found = Stream.concat(me(ctx).deck().stream(), still.stream())
                            .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Gusto") && weak.test(c)
                                    && ctx.canBeSpecialSummoned(c)).toList();
                    CardInstance pick = !room(ctx) || found.isEmpty() ? null
                            : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    BattlePosition pos = pick == null ? null : ctx.choosePosition(pick);
                    CardInstance moved = null;
                    for (CardInstance c : still) {
                        CardInstance in = ctx.shuffleIntoDeckOf(c, c.owner);
                        if (c == pick) moved = in;
                    }
                    ctx.then();
                    if (pick != null) ctx.specialSummon(moved != null ? moved : pick, ctx.controller(), pos);
                }));
    }

    private static List<CardInstance> gustos(EffectContext ctx, Predicate<CardInstance> which, BattlePosition pos) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Gusto") && which.test(c)
                && ctx.canBeSpecialSummoned(c, pos)).toList();
    }

    // ------------------------------------------------------------------ aides

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static int freeZones(EffectContext ctx) {
        return (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
    }

    private static boolean mineInGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static void search(EffectContext ctx, Predicate<CardInstance> which) {
        List<CardInstance> found = me(ctx).deck().stream().filter(which).toList();
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }
}
