package com.ygocraft.cards.tshd;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.tlm.TlmScriptsB;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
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
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** The Shining Darkness, lot G : Plantes, Watt, Batteryman, Morphtronic, Bêtes, Eau. */
final class TshdScriptsG {
    private TshdScriptsG() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean fieldUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean race(EffectContext ctx, CardInstance c, MonsterRace race) { return c.data.isMonster() && ctx.race(c) == race; }

    private static boolean grave(EffectContext ctx) { return ctx.source().zone() == ZoneType.GRAVEYARD; }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    /** La source est détruite au combat (et arrive au Cimetière). */
    private static boolean diedInBattle(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid && grave(ctx);
    }

    /** Un monstre détruit qui était sur le Terrain et remplit {@code filter}. */
    private static CardInstance destroyed(EffectContext ctx, DuelEvent e, java.util.function.Predicate<CardInstance> filter) {
        if (!(e instanceof DuelEvent.CardDestroyed d)) return null;
        CardInstance c = ctx.state().card(d.uid());
        return c != null && c != ctx.source() && ctx.destroyedOnFieldThisTurn(c) && filter.test(c) ? c : null;
    }

    static void register(CardScriptRegistry r) {
        plants(r);
        watts(r);
        batteries(r);
        others(r);
    }

    private static List<CardInstance> rosePlants(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> race(ctx, c, MonsterRace.PLANT) && c.data.monster().isTuner()
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static List<CardInstance> inmatos(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Inmato") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> fish(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> race(ctx, c, MonsterRace.FISH)).toList();
    }

    private static void plants(CardScriptRegistry r) {
        // Revival Rose — un monstre Plante de Niveau 5+ que vous contrôlez est détruit : Invoquez-la du Cimetière.
        add(r, 12469386L, on("revive", TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> destroyed(ctx, e, c -> race(ctx, c, MonsterRace.PLANT) && ctx.level(c) >= 5
                        && ctx.controllerWhenItLeftTheField(c) == ctx.controller()) != null)
                .condition(ctx -> grave(ctx) && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (grave(ctx) && room(ctx) && ctx.canBeSpecialSummoned(self)) ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                }));

        // Bird of Roses — détruite en Attaque par une attaque adverse : 2 Syntoniseurs Plantes du Deck en Défense.
        add(r, 75252099L, on("bloom", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> diedInBattle(ctx, e) && ctx.battleDestructionPosition(ctx.source()) == BattlePosition.FACE_UP_ATTACK
                        && ctx.state().turnPlayer() != ctx.controller())
                .condition(ctx -> me(ctx).monsters().size() <= 3 && rosePlants(ctx).size() >= 2)
                .resolve(ctx -> {
                    List<CardInstance> list = rosePlants(ctx);
                    if (me(ctx).monsters().size() > 3 || list.size() < 2) return;
                    ctx.select("ygocraft.select.special_summon", list, 2, 2).forEach(c ->
                            ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Spore — du Cimetière, en bannissant une autre Plante : son Niveau s'ajoute. 1 fois par Duel.
        add(r, 11747708L, on("grave_spore", IGNITION).specialSummons()
                .condition(ctx -> grave(ctx) && room(ctx) && !ctx.usedOncePerDuel("spore") && ctx.canBanishFromGraveyard()
                        && ctx.canBeSpecialSummoned(ctx.source()) && !spores(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.banish", TshdScriptsG::spores, 1, (ctx, chosen) -> {
                    ctx.markUsedOncePerDuel("spore");
                    ctx.setCostValue(ctx.level(chosen.getFirst()));
                    ctx.banish(chosen.getFirst());
                }))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (grave(ctx) && room(ctx) && ctx.canBeSpecialSummoned(self) && ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self)))
                        ctx.setCardCounter(self, EffectContext.LEVEL_COUNTER, ctx.costValue());
                }));

        // Cherry Inmato — détruite au combat : jusqu'à 2 « Inmato » du Deck, pas de Matériel Synchro ce tour.
        add(r, 525110L, on("cherry", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> diedInBattle(ctx, e))
                .condition(ctx -> room(ctx) && !inmatos(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> list = inmatos(ctx);
                    int free = 5 - me(ctx).monsters().size();
                    if (list.isEmpty() || free <= 0) return;
                    List<CardInstance> picked = ctx.select("ygocraft.select.special_summon", list, 1, Math.min(2, Math.min(free, list.size())));
                    List<BattlePosition> positions = picked.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < picked.size(); i++)
                        if (ctx.specialSummon(picked.get(i), ctx.controller(), positions.get(i)))
                            ctx.setCardCounter(picked.get(i), EffectContext.NO_SYNCHRO_COUNTER, ctx.state().turnNumber());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Snyffus — Sacrifiez une Plante : détruisez 1 carte face recto adverse ; revient du Cimetière quand une Plante est détruite.
        add(r, 35448319L,
                on("sniff", IGNITION).oncePerTurn().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> race(ctx, c, MonsterRace.PLANT) && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .target(Targeting.exactly(1, (ctx, c) -> fieldUp(c) && c.controller() == ctx.opponent()).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                        }),
                on("sprout", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> destroyed(ctx, e, c -> race(ctx, c, MonsterRace.PLANT)) != null)
                        .condition(ctx -> grave(ctx) && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!grave(ctx) || !room(ctx) || !ctx.canBeSpecialSummoned(self)
                                    || !ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                            int uid = self.uid, life = self.incarnation();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.BANISHED_WHEN_IT_LEAVES,
                                    (c2, x) -> x.uid == uid && x.incarnation() == life, Integer.MAX_VALUE);
                        }));

        // Blossom Bombardment — votre Plante détruit un monstre adverse au combat : ses dégâts en ATK.
        add(r, 13438207L, on("activate", CARD_ACTIVATION).allowedInDamageStep().inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> bombardment(ctx) != null)
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(bombardment(ctx).uid)))
                .resolve(ctx -> {
                    CardInstance v = ctx.state().card(ctx.costValue());
                    if (v != null && v.zone() == ZoneType.GRAVEYARD) ctx.inflictDamage(ctx.opponent(), Math.max(0, v.data.monster().atk()));
                }));
    }

    private static List<CardInstance> spores(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c != ctx.source() && race(ctx, c, MonsterRace.PLANT)).toList();
    }

    /** Monstre adverse qu'une de vos Plantes vient de détruire au combat. */
    private static CardInstance bombardment(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents()) {
            if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) continue;
            CardInstance v = ctx.state().card(d.uid());
            if (v == null || v.owner != ctx.opponent() || v.zone() != ZoneType.GRAVEYARD) continue;
            if (Stream.concat(me(ctx).monsters().stream(), me(ctx).graveyard().stream())
                    .anyMatch(p -> race(ctx, p, MonsterRace.PLANT) && ctx.destroyedByBattleThisTurn(p).contains(v))) return v;
        }
        return null;
    }

    /** « Cannot activate cards or effects » pour les cartes adverses du contrôleur de l'effet, ce tour. */
    private static void silence(EffectContext ctx) {
        CardFilter theirs = (x, c) -> c.controller() != x.controller();
        ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, theirs);
        ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, theirs);
    }

    private static void watts(CardScriptRegistry r) {
        // Wattgiraffe — attaque directe ; dommages directs : l'adversaire ne peut plus rien activer ce tour.
        add(r, 402568L,
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                on("shock", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid
                                && b.player() == ctx.opponent() && b.victimUid() < 0 && b.amount() > 0)
                        .resolve(TshdScriptsG::silence));

        // Wattfox — détruit par l'adversaire : ni Invocation Spéciale ni activation pour lui ce tour.
        add(r, 46897277L, on("revenge", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.destroyedBy(ctx.source()) == ctx.opponent())
                .resolve(ctx -> {
                    ctx.restrictThisTurn(RestrictionKind.OPPONENT_CANNOT_SPECIAL_SUMMON, (x, c) -> false);
                    silence(ctx);
                }));

        // Wattwoodpecker — 2 attaques par Battle Phase ; qui le combat ne change plus de position.
        add(r, 12296376L,
                rule("twice", RestrictionKind.SECOND_ATTACK, Filters.self()),
                on("peck", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p) || p.timing() != DamageStepTiming.BEFORE_CALCULATION) return;
                    CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                    CardInstance other = a == ctx.source() ? t : t == ctx.source() ? a : null;
                    if (other != null) ctx.lockPositionUntilTurn(other, Integer.MAX_VALUE);
                }));

        // Wattcube — Tonnerre : +100 par Tonnerre au Cimetière ; envoyez-le : +1000 à 1 Tonnerre.
        CardFilter thunder = (ctx, c) -> monsterUp(c) && race(ctx, c, MonsterRace.THUNDER);
        r.register(new SimpleScript(65612454L, List.of(
                MrdScripts.equipActivation(thunder, 0, 0), LobScripts.equipOnlyTo(thunder),
                on("charge", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()),
                        ctx -> 100 * (int) me(ctx).graveyard().stream().filter(c -> race(ctx, c, MonsterRace.THUNDER)).count(), ctx -> 0).build(),
                on("discharge", IGNITION)
                        .condition(ctx -> fieldUp(ctx.source()) && me(ctx).monsters().stream().anyMatch(c -> thunder.test(ctx, c)))
                        .cost(Cost.of(ctx -> fieldUp(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source())))
                        .resolve(ctx -> {
                            List<CardInstance> list = me(ctx).monsters().stream().filter(c -> thunder.test(ctx, c)).toList();
                            if (!list.isEmpty()) ctx.modifyStats(ctx.select("ygocraft.select.boost_thunder", list, 1, 1).getFirst(), 1000, 0);
                        }).build())));

        // Electromagnetic Shield — petits Tonnerre en Défense indestructibles au combat ; détruit avec un monstre en Attaque.
        add(r, 91107093L,
                on("activate", CARD_ACTIVATION),
                rule("field", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                        && c.position().isDefense() && ctx.level(c) >= 1 && ctx.levelAtMost(c, 3) && race(ctx, c, MonsterRace.THUNDER)),
                rule("drop", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> me(ctx).monsters().stream()
                        .noneMatch(m -> m.position() == BattlePosition.FACE_UP_ATTACK)));
    }

    private static List<CardInstance> aaas(EffectContext ctx) {
        return Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                .filter(c -> c != ctx.source() && Filters.hasName(c, "Batteryman AAA") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean battery(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Batteryman"); }

    private static void batteries(CardScriptRegistry r) {
        // Batteryman AAA — Invoqué Normalement ou retourné : 1 autre AAA de la main ou du Cimetière.
        add(r, 47346845L, on("pair", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE)
                        || e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null
                        && !p.from().isFaceUp() && p.position().isFaceUp())
                .condition(ctx -> room(ctx) && !aaas(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> list = aaas(ctx);
                    if (!room(ctx) || list.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }));

        // Batteryman Fuel Cell — 2 « Batteryman » face recto : depuis la main ; Sacrifiez-en un : 1 carte adverse en main.
        add(r, 74730899L,
                on("plug", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && me(ctx).monsters().stream().filter(c -> c.isFaceUp() && battery(c)).count() >= 2),
                on("eject", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c != ctx.source() && battery(c) && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()).chosenAfterCost())
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));
    }

    private static boolean equipCard(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && ctx.equippedMonster(c) != null;
    }

    private static List<CardInstance> attached(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> equipCard(ctx, c) && ctx.equippedMonster(c) == ctx.source()).toList();
    }

    private static boolean vacuumed(EffectContext ctx) {
        return attached(ctx).stream().anyMatch(c -> ctx.cardCounter(c, "vacuum") == ctx.source().uid + 1);
    }

    private static boolean breakable(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD ? c.owner == ctx.controller() && c.data.isSpell() && c.data.spellType() == SpellType.EQUIP
                : equipCard(ctx, c) && c.controller() == ctx.controller();
    }

    private static List<CardInstance> morphs(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Morphtronic") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void others(CardScriptRegistry r) {
        // Morphtronic Vacuumen — Attaque : envoyez un Équipement : 500 ; Défense : aspirez 1 monstre adverse en Équipement.
        add(r, 48868994L,
                on("spit", IGNITION).oncePerTurn().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                        .cost(Cost.choose("ygocraft.select.send_graveyard", TshdScriptsG::attached, 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)),
                on("suck", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_DEFENSE
                                && me(ctx).freeSpellTrapZone() >= 0 && !vacuumed(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()
                                && c.position() == BattlePosition.FACE_UP_ATTACK && !c.isToken()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!monsterUp(ctx.source()) || !ctx.isStillValidTarget(t) || !monsterUp(t) || vacuumed(ctx)) return;
                            if (ctx.equipMonster(t, ctx.source())) ctx.setCardCounter(t, "vacuum", ctx.source().uid + 1);
                        }));

        // Lyna the Light Charmer
        r.register(SimpleScript.of(73318863L, TlmScriptsB.charmer(Attribute.LIGHT)));

        // Magidog — Matériel d'un Synchro Magicien : 1 Magie de Terrain du Cimetière en main.
        add(r, 47929865L, on("recall", TRIGGER).optional()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || !grave(ctx)) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source()) && ctx.race(m) == MonsterRace.SPELLCASTER;
                })
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isSpell() && c.data.spellType() == SpellType.FIELD))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Morphtronics, Scramble! — attaque directe, aucun monstre : annulez-la, 1 « Morphtronic » de la main.
        add(r, 49833312L, on("activate", CARD_ACTIVATION).specialSummons().allowedInDamageStep()
                .condition(ctx -> ctx.attackTarget() == null && ctx.attacker() != null && MrdScripts.opponentJustAttacked(ctx)
                        && me(ctx).monsters().isEmpty() && !morphs(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> list = morphs(ctx);
                    CardInstance pick = list.isEmpty() || !room(ctx) ? null
                            : ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                    BattlePosition position = pick == null ? null : ctx.choosePosition(pick);
                    ctx.negateAttack();
                    if (pick != null) ctx.specialSummon(pick, ctx.controller(), position);
                }));

        // Power Break — avec « Power Tool Dragon » : jusqu'à 3 Équipements dans le Deck, 500 chacun.
        add(r, 86821010L, on("activate", CARD_ACTIVATION).inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.hasName(c, "Power Tool Dragon")))
                .target(Targeting.upTo(3, TshdScriptsG::breakable))
                .resolve(ctx -> {
                    int returned = 0;
                    for (CardInstance c : new ArrayList<>(ctx.targets())) {
                        if (!ctx.isStillValidTarget(c) || !breakable(ctx, c)) continue;
                        ZoneType was = c.zone();
                        ctx.shuffleIntoDeckOf(c, c.owner);
                        if (c.zone() != was) returned++;
                    }
                    if (returned > 0) ctx.inflictDamage(ctx.opponent(), 500 * returned);
                }));

        // Nimble Sunfish — détruit au combat : 1 Poisson du Deck au Cimetière, puis 1 autre Sunfish du Deck.
        add(r, 2843014L, on("sunfish", TRIGGER).specialSummons().allowedInDamageStep()
                .when((ctx, e) -> diedInBattle(ctx, e))
                .resolve(ctx -> {
                    List<CardInstance> list = fish(ctx);
                    if (list.isEmpty()) return;
                    CardInstance sent = ctx.select("ygocraft.select.send_graveyard", list, 1, 1).getFirst();
                    List<CardInstance> others = me(ctx).deck().stream().filter(c -> c != sent && Filters.hasName(c, "Nimble Sunfish")
                            && ctx.canBeSpecialSummoned(c)).toList();
                    List<CardInstance> next = others.isEmpty() || !room(ctx) ? List.of() : ctx.select("ygocraft.select.special_summon", others, 0, 1);
                    BattlePosition position = next.isEmpty() ? null : ctx.choosePosition(next.getFirst());
                    ctx.sendToGraveyard(sent);
                    if (!next.isEmpty()) {
                        ctx.then();
                        ctx.specialSummon(next.getFirst(), ctx.controller(), position);
                    }
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Akz, the Pumer — Invoqué en bannissant 2 Bêtes-Guerriers ; défaussez-en une : ATK doublée ou attaque directe.
        add(r, 38837163L,
                on("procedure", CONTINUOUS).banishingProcedure(2, (ctx, c) -> race(ctx, c, MonsterRace.BEAST_WARRIOR)),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                pumer("double", ctx -> ctx.setFinalAtkThisTurn(ctx.source(), 2 * ctx.effectiveAtk(ctx.source()))),
                pumer("direct", ctx -> {
                    int life = ctx.source().incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (x, c) -> c == x.source() && c.incarnation() == life);
                }));
    }

    private static EffectDefinition.Builder pumer(String key, com.ygocraft.engine.effect.EffectParts.Resolution effect) {
        return on(key, IGNITION)
                .condition(ctx -> monsterUp(ctx.source()) && !ctx.usedThisTurn("akz"))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream().filter(c -> race(ctx, c, MonsterRace.BEAST_WARRIOR)).toList(),
                        1, (ctx, chosen) -> {
                            ctx.markUsedThisTurn("akz");
                            chosen.forEach(ctx::discard);
                        }))
                .resolve(ctx -> { if (monsterUp(ctx.source())) effect.resolve(ctx); });
    }
}
