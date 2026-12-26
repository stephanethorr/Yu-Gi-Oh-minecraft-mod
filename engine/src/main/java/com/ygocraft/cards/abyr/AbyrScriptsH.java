package com.ygocraft.cards.abyr;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.rds.RdsScriptsC;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellSpeed;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.NoMaterials;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Abyss Rising, lot H. */
final class AbyrScriptsH {
    private AbyrScriptsH() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) { r.register(new SimpleScript(id, List.of(effects))); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f).build(); }

    private static EffectDefinition own(RestrictionKind kind) { return rule(kind.name().toLowerCase(java.util.Locale.ROOT), kind, Filters.self()); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean freeMonsterZone(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean specialSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial();
    }

    private static boolean sentFromFieldToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD;
    }

    private static boolean duston(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Duston"); }

    private static List<CardInstance> dustons(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream())
                .filter(c -> duston(c) && (ctx.canBeSpecialSummoned(c) || unique(c))).toList();
    }

    private static boolean unique(CardInstance c) { return c.data.text().contains("only control 1 face-up"); }

    private static long zonesOf(EffectContext ctx, int player) {
        return ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == player).count();
    }

    /** « You can only control 1 face-up … » : ce côté peut-il encore en recevoir une (déjà là, ou déjà choisie) ? */
    private static boolean dustonFits(EffectContext ctx, int side, CardInstance c, List<CardInstance> already) {
        if (!unique(c)) return true;
        return java.util.stream.Stream.concat(ctx.state().player(side).monsters().stream().filter(CardInstance::isFaceUp), already.stream())
                .noneMatch(x -> x.data.name().equals(c.data.name()));
    }

    /** Par paires : 1 de votre côté puis 1 du côté adverse ; toutes les questions avant la première Invocation. */
    private static void houseDuston(EffectContext ctx) {
        List<CardInstance> mine = new ArrayList<>(), theirs = new ArrayList<>();
        while (true) {
            List<CardInstance> pool = new ArrayList<>(dustons(ctx));
            pool.removeAll(mine);
            pool.removeAll(theirs);
            if (pool.size() < 2 || zonesOf(ctx, ctx.controller()) <= mine.size() || zonesOf(ctx, ctx.opponent()) <= theirs.size()) break;
            List<CardInstance> first = pool.stream().filter(c -> dustonFits(ctx, ctx.controller(), c, mine)
                    && pool.stream().anyMatch(o -> o != c && dustonFits(ctx, ctx.opponent(), o, theirs))).toList();
            if (first.isEmpty()) break;
            if (!mine.isEmpty() && ctx.chooseOption(ctx.controller(), "ygocraft.select.duston_more",
                    List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) break;
            CardInstance a = ctx.select("ygocraft.select.duston_mine", first, 1, 1).getFirst();
            CardInstance b = ctx.select("ygocraft.select.duston_foe",
                    pool.stream().filter(o -> o != a && dustonFits(ctx, ctx.opponent(), o, theirs)).toList(), 1, 1).getFirst();
            mine.add(a);
            theirs.add(b);
        }
        if (mine.isEmpty()) return;
        List<CardInstance> all = new ArrayList<>(mine);
        all.addAll(theirs);
        List<BattlePosition> positions = all.stream().map(ctx::choosePosition).toList();
        for (int i = 0; i < all.size(); i++)
            ctx.specialSummon(all.get(i), i < mine.size() ? ctx.controller() : ctx.opponent(), positions.get(i));
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean xyzUpTo(CardInstance c, int rank) {
        return c.data.isMonster() && c.data.monster().isXyz() && c.data.monster().rank() <= rank;
    }

    /** Le plus haut Rang d'un de mes Xyz que le combat vient de détruire (0 : aucun). */
    private static int lostRank(EffectContext ctx) {
        int rank = 0;
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.CardDestroyed d && d.byBattle()) {
                CardInstance c = ctx.state().card(d.uid());
                if (c != null && c.data.isMonster() && c.data.monster().isXyz() && ctx.controllerWhenItLeftTheField(c) == ctx.controller())
                    rank = Math.max(rank, c.data.monster().rank());
            }
        return rank;
    }

    private static void xyzXtreme(EffectContext ctx) {
        int rank = ctx.costValue();
        List<CardInstance> mine = me(ctx).extraDeck().stream().filter(c -> xyzUpTo(c, rank)).toList();
        if (mine.isEmpty()) return;
        List<CardInstance> theirs = foe(ctx).extraDeck().stream().filter(c -> xyzUpTo(c, rank)).toList();
        CardInstance a = ctx.select("ygocraft.select.reveal_xyz", mine, 1, 1).getFirst();
        List<CardInstance> answer = theirs.isEmpty() ? List.of() : ctx.select(ctx.opponent(), "ygocraft.select.reveal_xyz", theirs, 0, 1);
        ctx.reveal(a);
        int atk = Math.max(0, a.data.monster().atk());
        if (answer.isEmpty()) {
            ctx.inflictDamage(ctx.opponent(), atk);
            return;
        }
        ctx.reveal(answer.getFirst());
        int other = Math.max(0, answer.getFirst().data.monster().atk());
        if (atk != other) ctx.inflictDamage(atk > other ? ctx.opponent() : ctx.controller(), Math.abs(atk - other));
    }

    private static boolean ninjaOrArt(CardInstance c) {
        return Filters.isArchetype(c, "Ninja") || Filters.isArchetype(c, "Ninjitsu Art");
    }

    private static List<CardInstance> ninjaGrave(EffectContext ctx) {
        return ctx.canBanishFromGraveyard() ? me(ctx).graveyard().stream().filter(AbyrScriptsH::ninjaOrArt).toList() : List.of();
    }

    private static boolean thunderPair(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.race(c) == MonsterRace.THUNDER && ctx.hasAttribute(c, Attribute.LIGHT)
                && ctx.level(c) == 4 && c.data.monster().atk() <= 1600;
    }

    private static List<CardInstance> thunderPairs(EffectContext ctx) {
        List<CardInstance> found = me(ctx).deck().stream().filter(c -> thunderPair(ctx, c)).toList();
        return found.stream().filter(c -> found.stream().anyMatch(o -> o != c && o.data.name().equals(c.data.name()))).toList();
    }

    private static boolean retortable(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.controller() == ctx.opponent() && link.effect().type() == CARD_ACTIVATION
                && (link.source().data.isSpell() || link.source().data.isTrap())
                && me(ctx).graveyard().stream().anyMatch(c -> c.data.name().equals(link.source().data.name()));
    }

    static void register(CardScriptRegistry r) {
        monsters(r);
        spellsAndTraps(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Moulinglacia the Elemental Lord
        add(r, 13959634L,
                on("procedure", CONTINUOUS).procedure(new SummonProcedure(new NoMaterials(ctx -> me(ctx).graveyard().stream()
                        .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER)).count() == 5), false, 0, null, false, false)).build(),
                own(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY),
                own(RestrictionKind.SKIPS_NEXT_BATTLE_PHASE_WHEN_IT_LEAVES),
                on("discard", TRIGGER).hardOncePerTurn().makesDiscard()
                        .when(AbyrScriptsH::specialSummoned)
                        .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 2)).build());

        // House Duston
        add(r, 40343749L,
                // « face-up at the start of the Damage Step » : noté là (l'observateur ne tourne que face recto)
                on("noted", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                            && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source()) && ctx.source().isFaceUp())
                        ctx.setCardCounter(ctx.source(), "duston_up", ctx.state().turnNumber());
                }).build(),
                on("house", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedBy(ctx.source()) == ctx.opponent()
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller()
                                && (d.byBattle() ? ctx.previousCardCounter(ctx.source(), "duston_up") == ctx.state().turnNumber()
                                        : ctx.destroyedOnFieldThisTurn(ctx.source()) && ctx.wasFaceUpWhenItLeftTheField(ctx.source())))
                        .condition(ctx -> dustons(ctx).size() >= 2 && zonesOf(ctx, ctx.controller()) > 0 && zonesOf(ctx, ctx.opponent()) > 0)
                        .resolve(AbyrScriptsH::houseDuston).build());

        // Metallizing Parasite - Soltite
        List<EffectDefinition> soltite = MfcScripts.union(CardFilter.ANY, 0, 0, true, true,
                rule("shield_target", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT_MONSTERS, (ctx, c) -> c == ctx.unionHolder(ctx.source())),
                rule("shield_destroy", RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_MONSTERS, (ctx, c) -> c == ctx.unionHolder(ctx.source())));
        r.register(new SimpleScript(87564935L, soltite));

        // Red Dragon Ninja — à toute Invocation
        add(r, 58165765L, on("strike", TRIGGER).optional().canMissTiming().hardOncePerTurn().allowedInDamageStep()
                .restriction(RestrictionKind.TARGETS_CANNOT_RESPOND, (ctx, c) -> false)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                .cost(Cost.choose("ygocraft.select.banish_cost", AbyrScriptsH::ninjaGrave, 1, (ctx, s) -> s.forEach(ctx::banish)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.isFaceUp()) return;
                    ctx.reveal(t);
                    ctx.andThen(next -> {
                        boolean bottom = next.chooseOption(next.controller(), "ygocraft.select.top_or_bottom",
                                List.of("ygocraft.option.deck_top", "ygocraft.option.deck_bottom")) == 1;
                        if (bottom) next.sendToDeckBottom(t);
                        else next.sendToDeckTop(t);
                    });
                }).build());

        // Thunder Sea Horse
        add(r, 48049769L, on("call", IGNITION).fromHand().hardOncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && !ctx.specialSummonedThisTurn(ctx.controller())
                        && !thunderPairs(ctx).isEmpty())
                .cost(Cost.of(ctx -> !ctx.specialSummonedThisTurn(ctx.controller()), ctx -> {
                    ctx.discard(ctx.source());
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (c2, c) -> false);
                }))
                .resolve(ctx -> {
                    List<CardInstance> found = thunderPairs(ctx);
                    if (found.isEmpty()) return;
                    CardInstance first = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                    CardInstance second = found.stream().filter(c -> c != first && c.data.name().equals(first.data.name())).findFirst().orElseThrow();
                    ctx.reveal(first);
                    ctx.reveal(second);
                    ctx.returnToHand(first);
                    ctx.returnToHand(second);
                    ctx.shuffleDeck(ctx.controller());
                }).build());

        // Solar Wind Jammer
        add(r, 33911264L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().isEmpty()).build(),
                own(RestrictionKind.UNIQUE_ON_FIELD),
                on("halved", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    CardInstance self = ctx.source();
                    if (e instanceof DuelEvent.Summoned s && s.uid() == self.uid && ctx.summonedByOwnProcedure(self)) {
                        ctx.setOriginalAtk(self, self.data.monster().atk() / 2, null);
                        ctx.setOriginalDef(self, self.data.monster().def() / 2, null);
                    }
                })).build(),
                on("grow", TRIGGER).oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && monsterUp(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (monsterUp(self))
                                ctx.setCardCounter(self, EffectContext.LEVEL_COUNTER, ctx.cardCounter(self, EffectContext.LEVEL_COUNTER) + 1);
                        }).build());

        // Puny Penguin — « sent from the field to the GY after being flipped face-up »
        add(r, 76442347L,
                on("flipped", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (RdsScriptsC.flippedFaceUp(ctx, e)) ctx.setCardCounter(ctx.source(), "penguin_flip", 1);
                    else if (e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && !p.position().isFaceUp())
                        ctx.setCardCounter(ctx.source(), "penguin_flip", 0);
                })).build(),
                on("waddle", TRIGGER).allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> sentFromFieldToGraveyard(ctx, e) && ctx.previousCardCounter(ctx.source(), "penguin_flip") == 1)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && Filters.isArchetype(c, "Penguin") && !Filters.hasName(c, "Puny Penguin") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !freeMonsterZone(ctx) || !ctx.canBeSpecialSummoned(t)) return;
                            boolean down = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                                    List.of("ygocraft.option.attack", "ygocraft.option.defense_set")) == 1;
                            ctx.specialSummon(t, ctx.controller(), down ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }).build());

        // Grandram
        add(r, 35866404L, on("procedure", CONTINUOUS).handSpecialSummonInAttack(ctx -> foe(ctx).monsters().stream()
                .anyMatch(c -> c.isFaceUp() && c.data.monster().isXyz())).build());

        // Papa-Corn
        add(r, 73776643L, on("corn", CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.state().allCards().stream()
                .anyMatch(c -> c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp()) ? 1000 : 0, ctx -> 0).build());
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Xyz Xtreme !!
        add(r, 57319935L, on("activate", CARD_ACTIVATION).allowedInDamageStep().inflictsDamage(DamageThreat.BOTH)
                .condition(ctx -> {
                    int rank = lostRank(ctx);
                    return rank > 0 && me(ctx).extraDeck().stream().anyMatch(c -> xyzUpTo(c, rank));
                })
                .cost(Cost.of(ctx -> me(ctx).lifePoints() >= 1000, ctx -> {
                    ctx.setCostValue(lostRank(ctx));
                    ctx.payLifePoints(1000);
                }))
                .resolve(AbyrScriptsH::xyzXtreme).build());

        // Gravity Blaster
        add(r, 35220244L,
                MrdScripts.equipActivation(Filters.faceUpMonster().and(Filters.race(MonsterRace.MACHINE)), 0, 0),
                LobScripts.equipOnlyTo(Filters.race(MonsterRace.MACHINE)),
                on("charge", IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.equippedMonster(ctx.source()) != null)
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m != null) ctx.modifyStats(m, 400, 0);
                        }).build(),
                on("jam", CONTINUOUS).onEvent((ctx, e) -> {
                    boolean start = e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START;   // attaque détournée
                    if (!start && !(e instanceof DuelEvent.AttackDeclared)) return;
                    CardInstance m = ctx.equippedMonster(ctx.source()), atk = ctx.attacker(), def = ctx.attackTarget();
                    if (m == null || atk == null || def == null) return;
                    int other = atk == m ? def.uid : def == m ? atk.uid : -1;
                    CardInstance victim = other < 0 ? null : ctx.state().card(other);
                    if (victim != null && victim.controller() != ctx.controller()) ctx.negateEffectsThisBattlePhase(victim);
                }).build());

        // Retort (Contre-Piège)
        add(r, 22747316L, on("activate", CARD_ACTIVATION).speed(SpellSpeed.THREE).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                .condition(AbyrScriptsH::retortable)
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null) return;
                    List<CardInstance> copies = me(ctx).graveyard().stream()
                            .filter(c -> c.data.name().equals(link.source().data.name())).toList();
                    List<CardInstance> back = copies.isEmpty() ? List.of() : ctx.selectRevealed("ygocraft.select.add_to_hand", copies, 0, 1);
                    ctx.negateActivation(link);
                    back.forEach(ctx::returnToHand);
                }).build());

        // Battle Break
        add(r, 22047978L, on("activate", CARD_ACTIVATION).threatensMonsters()
                .condition(MrdScripts::opponentJustAttacked)
                .cost(Cost.of(ctx -> true, ctx -> { if (ctx.attacker() != null) ctx.setCostValue(ctx.attacker().uid); }))
                .resolve(ctx -> {
                    List<CardInstance> held = foe(ctx).hand().stream().filter(c -> c.data.isMonster()).toList();
                    if (!held.isEmpty() && !ctx.selectRevealed(ctx.opponent(), "ygocraft.select.reveal_to_negate", held, 0, 1).isEmpty()) return;
                    CardInstance a = ctx.state().card(ctx.costValue());
                    if (a == null || a.zone() != ZoneType.MONSTER_ZONE || !ctx.destroy(a)) return;
                    ctx.then();
                    ctx.endBattlePhase();
                }).build());
    }
}
