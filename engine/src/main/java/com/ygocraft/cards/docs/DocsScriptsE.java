package com.ygocraft.cards.docs;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/** Dimension of Chaos, lot E : Majespecter et Graydle. */
final class DocsScriptsE {
    private DocsScriptsE() {}

    private static final String EQUIPPED = "graydle_equip", WAY = "slime_way";

    static void register(CardScriptRegistry r) {
        majespecters(r);
        majespecterSpellTraps(r);
        graydles(r);
        reload(r);
    }

    // ------------------------------------------------------------------ Majespecter (monstres)

    private static void majespecters(CardScriptRegistry r) {
        // Nekomata : la recherche a lieu en End Phase (effet différé, sans chaîne).
        card(r, 5506791L, protect("target", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT),
                protect("destroy", RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT),
                summonedSelf("neko_search").resolve(ctx -> ctx.atEndPhase(hook ->
                        hook.applyOutsideChain(end -> search(end, c -> majespecter(c))))));
        // Bunbuku
        card(r, 31991800L, protect("target", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT),
                protect("destroy", RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT),
                summonedSelf("majespecter_seek").allowedInDamageStep()
                        .condition(ctx -> !deck(ctx, DocsScriptsE::monsterCard).isEmpty())
                        .resolve(ctx -> search(ctx, DocsScriptsE::monsterCard)));
        // Yata
        card(r, 68395509L, protect("target", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT),
                protect("destroy", RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT),
                summonedSelf("majespecter_seek").allowedInDamageStep()
                        .condition(ctx -> !deck(ctx, DocsScriptsE::spellCard).isEmpty())
                        .resolve(ctx -> search(ctx, DocsScriptsE::spellCard)));
        // Kyubi
        card(r, 94784213L, protect("target", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT),
                protect("destroy", RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT),
                summonedSelf("majespecter_seek").allowedInDamageStep()
                        .condition(ctx -> !deck(ctx, DocsScriptsE::trapCard).isEmpty())
                        .resolve(ctx -> search(ctx, DocsScriptsE::trapCard)));

        // Kirin
        card(r, 31178212L, protect("target", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT),
                protect("destroy", RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT),
                on("kirin_return", EffectType.QUICK).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(new Targeting(2, 2, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE
                                && (c.controller() != ctx.controller() || pendulum(c) && c.isFaceUp()))
                                .withSetRule((ctx, s) -> s.size() == 2
                                        && s.stream().filter(c -> c.controller() == ctx.controller()).count() == 1))
                        .resolve(ctx -> ctx.targets().stream().filter(c -> c != null && c.zone() == ZoneType.MONSTER_ZONE
                                && ctx.isStillValidTarget(c)).toList().forEach(ctx::returnToHand)));
    }

    private static boolean monsterCard(CardInstance c) { return majespecter(c) && c.data.isMonster(); }

    private static boolean spellCard(CardInstance c) { return majespecter(c) && c.data.isSpell(); }

    private static boolean trapCard(CardInstance c) { return majespecter(c) && c.data.isTrap(); }

    /** « When this card is Normal or Special Summoned: You can … » (peut manquer le timing), une fois par tour. */
    private static EffectDefinition.Builder summonedSelf(String key) {
        return on(key, EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && s.type() != SummonType.FLIP && up(ctx.source()));
    }

    private static EffectDefinition.Builder protect(String key, RestrictionKind kind) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, (ctx, c) -> c == ctx.source() && up(c));
    }

    // ------------------------------------------------------------------ Majespecter (Magies / Pièges)

    private static void majespecterSpellTraps(CardScriptRegistry r) {
        // Majesty's Pegasus
        CardFilter boosted = (ctx, c) -> up(c) && majespecter(c);
        card(r, 76473843L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("aura", EffectType.CONTINUOUS).scalingAura(boosted, ctx -> 300, ctx -> 300),
                on("pegasus_call", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.source().isFaceUp()
                                && !summonable(ctx).isEmpty()
                                && (ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 || !tributes(ctx).isEmpty()))
                        .cost(tributeWind())
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE || !ctx.source().isFaceUp()
                                    || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            List<CardInstance> found = summonable(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));
        // Majespecter Storm / Cyclone / Tornado : « Tribute 1 WIND Spellcaster, then target 1 monster your opponent controls ».
        Targeting foe = Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() != ctx.controller());
        card(r, 13972452L, on("activate", EffectType.CARD_ACTIVATION).cost(tributeWind()).target(foe)
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .resolve(ctx -> onTarget(ctx, t -> ctx.shuffleIntoDeckOf(t, t.owner))));
        card(r, 49366157L, on("activate", EffectType.CARD_ACTIVATION).cost(tributeWind()).target(foe)
                .destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .resolve(ctx -> onTarget(ctx, ctx::destroy)));
        card(r, 36183881L, on("activate", EffectType.CARD_ACTIVATION).cost(tributeWind()).target(foe)
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .resolve(ctx -> onTarget(ctx, ctx::banish)));
        // Majespecter Tempest : Contre-Piège, Invocation Spéciale ou activation d'un effet de monstre.
        card(r, 2572890L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> !specialsToNegate(ctx).isEmpty() || monsterEffectBelow(ctx))
                .cost(tributeWind())
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null) {
                        specialsToNegate(ctx).forEach(ctx::negateSummon);
                        return;
                    }
                    CardInstance by = link.source();
                    ZoneType from = by.zone();
                    if (ctx.negateActivationOnly(link) && (from.isOnField() || from == ZoneType.HAND) && by.zone() == from)
                        ctx.destroyAnywhere(by);
                }));
    }

    private static List<CardInstance> specialsToNegate(EffectContext ctx) {
        return MrdScripts.summonToNegate(ctx).stream().filter(c -> {
            SummonType t = ctx.summonTypeThisTurn(c);
            return t != null && t.isSpecial();
        }).toList();
    }

    /** Le maillon auquel on répond est l'effet d'un monstre (pas une carte activée en Magie, ni un effet Pendule). */
    private static boolean monsterEffectBelow(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || link.effect().type() == EffectType.CARD_ACTIVATION) return false;
        CardInstance s = link.source();
        return s.zone() == ZoneType.MONSTER_ZONE
                || s.data.isMonster() && s.zone() != ZoneType.SPELL_TRAP_ZONE && s.zone() != ZoneType.FIELD_ZONE;
    }

    private static List<CardInstance> tributes(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> ctx.race(c) == MonsterRace.SPELLCASTER
                && ctx.hasAttribute(c, Attribute.WIND) && ctx.canBeTributed(c)).toList();
    }

    private static Cost tributeWind() {
        return Cost.choose("ygocraft.select.tribute", DocsScriptsE::tributes, 1, (ctx, chosen) -> chosen.forEach(ctx::tribute));
    }

    private static List<CardInstance> summonable(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && majespecter(c) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c));
    }

    // ------------------------------------------------------------------ Graydle

    private static void graydles(CardScriptRegistry r) {
        // Slime : depuis la main ou le Cimetière (une seule fois par tour pour les deux).
        card(r, 20056760L,
                slime("grave_slime#hand", ZoneType.HAND).fromHand(),
                slime("grave_slime#grave", ZoneType.GRAVEYARD),
                on("slime_rise", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.cardCounter(ctx.source(), WAY) == 1)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && graydle(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), WAY, 0);
                            onTarget(ctx, t -> {
                                if (ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                                    ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                            });
                        }));

        // Alligator (Magie), Cobra (Piège), Eagle (monstre) : s'équipent à un monstre adverse et en prennent le contrôle.
        parasite(r, 66451379L, EffectContext.DESTROYER_SPELL);
        parasite(r, 93445074L, EffectContext.DESTROYER_TRAP);
        parasite(r, 29834183L, EffectContext.DESTROYER_MONSTER);

        // Graydle Dragon
        card(r, 52145422L,
                on("graydle_blast", EffectType.TRIGGER).optional().hardOncePerTurn().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                        .condition(ctx -> waterMaterials(ctx) > 0)
                        .target(new Targeting(1, 5 * 2 + 1, (ctx, c) -> c.zone().isOnField() && c.controller() != ctx.controller())
                                .withSetRule((ctx, s) -> !s.isEmpty() && s.size() <= waterMaterials(ctx)))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(c -> c != null && c.zone().isOnField()
                                && ctx.isStillValidTarget(c)).toList())),
                on("graydle_revive", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD
                                && c.owner == ctx.controller() && c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER)
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> onTarget(ctx, t -> {
                            if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0
                                    || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            CardInstance back = ctx.state().card(t.uid);
                            if (back != null) ctx.negateEffects(back);
                        })));

        // Graydle Impact : « 1 effet par tour » partagé (même groupe de clés).
        card(r, 2759860L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("impact#destroy", EffectType.IGNITION).hardOncePerTurn().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> spellUp(ctx.source()))
                        .target(new Targeting(2, 2, (ctx, c) -> c.zone().isOnField() && c != ctx.source()
                                && (c.controller() != ctx.controller() || c.isFaceUp() && graydle(c)))
                                .withSetRule((ctx, s) -> s.size() == 2
                                        && s.stream().filter(c -> c.controller() == ctx.controller()).count() == 1))
                        .resolve(ctx -> {
                            if (!spellUp(ctx.source())) return;
                            ctx.destroyAll(ctx.targets().stream().filter(c -> c != null && c.zone().isOnField()
                                    && ctx.isStillValidTarget(c)).toList());
                        }),
                on("impact#search", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller() && spellUp(ctx.source()))
                        .condition(ctx -> !deck(ctx, c -> graydle(c)).isEmpty())
                        .resolve(ctx -> { if (spellUp(ctx.source())) search(ctx, c -> graydle(c)); }));

        parasiteTrap(r);
        split(r);
    }

    private static EffectDefinition.Builder slime(String key, ZoneType zone) {
        return on(key, EffectType.IGNITION).hardOncePerTurn().specialSummons().destroysTargets()
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> ctx.source().zone() == zone && ctx.canBeSpecialSummoned(ctx.source())
                        && slimeFuel(ctx).size() >= 2
                        && (ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                        || slimeFuel(ctx).stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE)))
                .target(new Targeting(2, 2, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.controller()
                        && c.isFaceUp() && graydle(c))
                        .withSetRule((ctx, s) -> s.size() == 2 && (ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                                || s.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE))))
                .resolve(ctx -> {
                    List<CardInstance> t = ctx.targets().stream().filter(c -> c != null && c.zone().isOnField()
                            && ctx.isStillValidTarget(c)).toList();
                    long before = t.size();
                    ctx.destroyAll(t);
                    if (before == 0 || t.stream().allMatch(c -> c.zone().isOnField())) return;
                    CardInstance self = ctx.source();
                    if (self.zone() != zone || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.setCardCounter(self, WAY, 1);
                });
    }

    private static List<CardInstance> slimeFuel(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.controller()
                && c.isFaceUp() && graydle(c)).toList();
    }

    private static void parasite(CardScriptRegistry r, long id, int destroyer) {
        CardFilter foe = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() != ctx.controller() && c.isFaceUp();
        card(r, id,
                on("cling", EffectType.TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.zoneWhenItLeftTheField(ctx.source()) == ZoneType.MONSTER_ZONE
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner
                                && (d.byBattle() || ctx.destroyerKind(d.uid()) == destroyer))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, foe))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (self.zone() != ZoneType.GRAVEYARD || !ctx.isStillValidTarget(t) || !foe.test(ctx, t)
                                    || !ctx.equipMonsterOnSide(self, t, ctx.controller())) return;
                            ctx.setCardCounter(self, EQUIPPED, 1);
                            ctx.takeControlBoundTo(t, self);
                        }),
                on("grip", EffectType.CONTINUOUS).onEvent(EventListener.alsoJustLeftField(EventListener.evenIfNegated((ctx, e) -> {
                    CardInstance self = ctx.source();
                    if (!(e instanceof DuelEvent.CardMoved m) || m.uid() != self.uid || !m.from().isOnField() || m.to().isOnField()
                            || ctx.previousCardCounter(self, EQUIPPED) != 1 || ctx.wasNegatedWhenItLeftTheField(self)) return;
                    CardInstance held = ctx.state().card(ctx.equipHolderWhenItLeftTheField(self));
                    if (held != null && held.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(held);
                }))));
    }

    // Graydle Parasite
    private static void parasiteTrap(CardScriptRegistry r) {
        CardFilter stolen = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner != ctx.controller() && c.data.isMonster()
                && ctx.canBeSpecialSummonedBy(c, 1 - ctx.controller(), BattlePosition.FACE_UP_ATTACK);
        card(r, 49966595L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("parasite_guard", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> directAttack(ctx, e, ctx.opponent()) && spellUp(ctx.source()))
                        .condition(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()
                                && !deck(ctx, c -> graydle(c) && c.data.isMonster() && ctx.canBeSpecialSummoned(c)).isEmpty())
                        .resolve(ctx -> {
                            if (!spellUp(ctx.source()) || !ctx.state().player(ctx.controller()).monsters().isEmpty()) return;
                            List<CardInstance> found = deck(ctx, c -> graydle(c) && c.data.isMonster() && ctx.canBeSpecialSummoned(c));
                            if (found.isEmpty()) return;
                            ctx.specialSummon(ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst(),
                                    ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("parasite_gift", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> directAttack(ctx, e, ctx.controller()) && spellUp(ctx.source())
                                && graydle(ctx.state().card(((DuelEvent.AttackDeclared) e).attackerUid())))
                        .condition(ctx -> ctx.state().player(ctx.opponent()).monsters().isEmpty()
                                && ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, stolen))
                        .resolve(ctx -> {
                            if (!spellUp(ctx.source()) || !ctx.state().player(ctx.opponent()).monsters().isEmpty()) return;
                            onTarget(ctx, t -> ctx.specialSummon(t, ctx.opponent(), ctx.choosePosition(t)));
                        }));
    }

    private static boolean directAttack(EffectContext ctx, DuelEvent e, int attackingPlayer) {
        if (!(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() >= 0) return false;
        CardInstance c = ctx.state().card(a.attackerUid());
        return c != null && c.controller() == attackingPlayer;
    }

    // Graydle Split
    private static void split(CardScriptRegistry r) {
        card(r, 75361204L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> ctx.state().battleStep() != BattleStep.DAMAGE
                                || ctx.state().damageTiming().ordinal() < DamageStepTiming.CALCULATION.ordinal())
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.isStillValidTarget(t) && t.isFaceUp()
                                    && t.controller() == ctx.controller()) ctx.equip(ctx.source(), t, 500, 0);
                        }),
                on("graydle_split", EffectType.QUICK).hardOncePerTurn().specialSummons().destroysTargets()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> ctx.state().turnPlayer() == ctx.controller()
                                && (ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2)
                                && ctx.equippedMonster(ctx.source()) != null
                                && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !pair(ctx).isEmpty())
                        .cost(Cost.of(ctx -> ctx.equippedMonster(ctx.source()) != null, ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            ctx.setCostValue(m.uid * 1000 + m.incarnation() % 1000);
                            ctx.sendToGraveyard(ctx.source());
                        }))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.costValue() / 1000);
                            if (m == null || m.zone() != ZoneType.MONSTER_ZONE || m.incarnation() % 1000 != ctx.costValue() % 1000
                                    || !m.isFaceUp() || !ctx.destroy(m)) return;
                            if (ctx.state().player(ctx.controller()).monsters().size() > 3) return;    // 2 zones libres
                            List<CardInstance> first = pair(ctx);
                            if (first.isEmpty()) return;
                            CardInstance a = ctx.select("ygocraft.select.special_summon", first, 1, 1).getFirst();
                            CardInstance b = ctx.select("ygocraft.select.special_summon", pool(ctx).stream()
                                    .filter(c -> !c.data.name().equals(a.data.name())).toList(), 1, 1).getFirst();
                            List<CardInstance> both = List.of(a, b);
                            List<BattlePosition> pos = both.stream().map(ctx::choosePosition).toList();
                            if (ctx.specialSummonTogether(both, ctx.controller(), pos)) for (CardInstance c : both)
                                ctx.destroyAtEndPhaseOfTurn(ctx.state().card(c.uid), ctx.state().turnNumber());
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static List<CardInstance> pool(EffectContext ctx) {
        return deck(ctx, c -> graydle(c) && c.data.isMonster() && ctx.canBeSpecialSummoned(c));
    }

    /** Les « Graydle » du Deck qui ont un partenaire d'un autre nom. */
    private static List<CardInstance> pair(EffectContext ctx) {
        List<CardInstance> pool = pool(ctx);
        return pool.stream().filter(a -> pool.stream().anyMatch(b -> !a.data.name().equals(b.data.name()))).toList();
    }

    // ------------------------------------------------------------------ Igknight Reload

    private static void reload(CardScriptRegistry r) {
        CardFilter inHand = (ctx, c) -> c.zone() == ZoneType.HAND && c.owner == ctx.controller() && pendulum(c);
        card(r, 76751255L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> !ctx.effectDrawsLocked(ctx.controller())
                        && ctx.state().player(ctx.controller()).hand().stream().anyMatch(c -> inHand.test(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> mine = ctx.state().player(ctx.controller()).hand().stream()
                            .filter(c -> inHand.test(ctx, c)).toList();
                    if (!mine.isEmpty()) {
                        List<CardInstance> chosen = ctx.select("ygocraft.select.return_to_deck", mine, 1, mine.size());
                        chosen.forEach(ctx::reveal);
                        for (CardInstance c : chosen) ctx.shuffleIntoDeckOf(c, c.owner);
                        ctx.shuffleDeck(ctx.controller());
                        ctx.draw(ctx.controller(), chosen.size() + 1);
                    }
                    ctx.lockEffectDrawsThisTurn();
                }));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean spellUp(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp(); }

    private static boolean pendulum(CardInstance c) { return c.data.isMonster() && c.data.monster().isPendulum(); }

    private static boolean majespecter(CardInstance c) { return Filters.isArchetype(c, "Majespecter"); }

    private static boolean graydle(CardInstance c) { return Filters.isArchetype(c, "Graydle"); }

    private static int waterMaterials(EffectContext ctx) { return ctx.synchroMaterialAttributes(ctx.source(), Attribute.WATER); }

    private static List<CardInstance> deck(EffectContext ctx, Predicate<CardInstance> p) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(p).toList();
    }

    private static void search(EffectContext ctx, Predicate<CardInstance> p) {
        List<CardInstance> found = deck(ctx, p).stream().filter(ctx::addable).toList();
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.reveal(c);
        ctx.shuffleDeck(ctx.controller());
    }

    private static void onTarget(EffectContext ctx, java.util.function.Consumer<CardInstance> then) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t)) then.accept(t);
    }
}
