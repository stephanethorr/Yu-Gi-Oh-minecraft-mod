package com.ygocraft.cards.orcs;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.tlm.TlmScriptsB;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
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

import static com.ygocraft.engine.effect.EffectType.*;

/** Order of Chaos (et Premium Collection 1), lot B. */
final class OrcsScriptsB {
    private OrcsScriptsB() {}

    private static final String LINK = "ninjitsu_link", SHIELD = "ninjitsu_rust", TARDY = "tardy";

    static void register(CardScriptRegistry r) {
        // Flame Armor Ninja / Air Armor Ninja — When this card is Summoned: ±1 Level to 1 "Ninja" monster you control.
        add(r, 33034646L, on("up", TRIGGER).optional()
                .when((ctx, e) -> summoned(ctx, e))
                .target(Targeting.exactly(1, ownNinja()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t))
                        ctx.setCardCounter(t, EffectContext.LEVEL_COUNTER, ctx.cardCounter(t, EffectContext.LEVEL_COUNTER) + 1);
                }));
        add(r, 69023354L, on("down", TRIGGER).optional()
                .when((ctx, e) -> summoned(ctx, e))
                .target(Targeting.exactly(1, ownNinja()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.lowerLevelOnField(t, 1);
                }));

        // Aqua Armor Ninja — bannie du Cimetière : annule une attaque directe.
        add(r, 96427353L, on("veil", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == Action.DeclareAttack.DIRECT
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.opponent())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard()
                        && me(ctx).graveyard().stream().anyMatch(c -> c != ctx.source() && ninja(c)))
                .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD, ctx -> ctx.banish(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.negateAttack(); }));

        // Earth Armor Ninja
        add(r, 22812068L, on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().isEmpty()
                && !ctx.state().player(ctx.opponent()).monsters().isEmpty()));

        // Ninja Grandmaster Hanzo
        add(r, 95027497L,
                on("hanzo_art", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().usesNormalSummon())
                        .condition(ctx -> inDeck(ctx, c -> Filters.isArchetype(c, "Ninjitsu Art")))
                        .resolve(ctx -> search(ctx, c -> Filters.isArchetype(c, "Ninjitsu Art"))),
                on("hanzo_ninja", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && !s.type().usesNormalSummon())
                        .condition(ctx -> inDeck(ctx, OrcsScriptsB::otherThanHanzo))
                        .resolve(ctx -> search(ctx, OrcsScriptsB::otherThanHanzo)));

        // Masked Ninja Ebisu
        add(r, 22512406L, on("ebisu", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && me(ctx).monsters().stream()
                        .anyMatch(c -> up(c) && ninja(c) && !Filters.hasName(c, "Masked Ninja Ebisu"))
                        && !opposingSpellTraps(ctx).isEmpty())
                .resolve(ctx -> {
                    int ninjas = (int) me(ctx).monsters().stream().filter(c -> up(c) && ninja(c)).count();
                    List<CardInstance> there = opposingSpellTraps(ctx);
                    int n = Math.min(ninjas, there.size());
                    List<CardInstance> back = n == 0 ? List.of() : ctx.select("ygocraft.select.return_to_hand", there, n, n);
                    back.forEach(ctx::returnToHand);
                    for (CardInstance g : me(ctx).monsters()) {
                        if (!up(g) || !Filters.hasName(g, "Goe Goe the Gallant Ninja")) continue;
                        int incarnation = g.incarnation();
                        ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c == g && c.incarnation() == incarnation);
                    }
                }));

        // Upstart Golden Ninja
        add(r, 58911105L, on("recruit", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && inDeck(ctx, c -> recruit(ctx, c)))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_grave", ctx -> me(ctx).hand().stream().filter(c -> c.data.isTrap()).toList(), 1,
                        (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> recruit(ctx, c)).toList();
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance t = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    int pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.defense", "ygocraft.option.defense_set"));
                    ctx.specialSummon(t, ctx.controller(), pos == 1 ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_DEFENSE);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Chow Len the Prophet
        add(r, 95905259L, on("foresee", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.declaring("ygocraft.select.declare_card_kind", ctx -> List.of("ygocraft.option.card_spell", "ygocraft.option.card_trap")))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE && !c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.isFaceUp()) return;
                    ctx.selectRevealed("ygocraft.select.look_at", List.of(t), 1, 1);
                    if (ctx.costValue() == 0 ? !t.data.isSpell() : !t.data.isTrap()) return;
                    int incarnation = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (c2, c) -> c == t && c.incarnation() == incarnation);
                }));

        // Blade Armor Ninja
        add(r, 82944432L, on("twice", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, ownNinja()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int incarnation = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, (c2, c) -> c == t && c.incarnation() == incarnation);
                }));

        // Number 12: Crimson Shadow Armor Ninja
        add(r, 19333131L, on("shroud", QUICK).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    int me = ctx.controller();
                    CardFilter mine = (c2, c) -> c.controller() == me && up(c) && ninja(c);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, mine);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, mine);
                }));

        // Armor Ninjitsu Art of Alchemy
        add(r, 16272453L, on("activate", CARD_ACTIVATION).drawsCards()
                .destroysSpellTraps(ctx -> !otherArts(ctx).isEmpty())
                .condition(ctx -> !otherArts(ctx).isEmpty() && me(ctx).deck().size() >= 2)
                .resolve(ctx -> {
                    List<CardInstance> arts = otherArts(ctx);
                    if (arts.isEmpty()) return;
                    int before = (int) arts.stream().filter(c -> c.zone().isOnField()).count();
                    ctx.destroyAll(arts);
                    if (arts.stream().filter(c -> c.zone().isOnField()).count() == before) return;
                    ctx.then();
                    ctx.draw(ctx.controller(), 2);
                }));

        // Armor Ninjitsu Art of Freezing
        add(r, 65150219L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> MrdScripts.opponentJustAttacked(ctx) && controlsNinja(ctx))
                        .resolve(ctx -> { if (ctx.negateAttack()) ctx.endBattlePhase(); }),
                on("freeze", CONTINUOUS).restriction(RestrictionKind.CANNOT_CHANGE_POSITION,
                        (ctx, c) -> c.controller() == ctx.opponent() && controlsNinja(ctx)));

        // Armor Ninjitsu Art of Rust Mist
        add(r, 2148918L,
                on("activate", CARD_ACTIVATION),
                on("mark", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.type().isSpecial() && s.player() == ctx.opponent() && controlsNinja(ctx)) {
                        CardInstance c = ctx.state().card(s.uid());
                        if (c != null) ctx.setCardCounter(c, SHIELD, ctx.source().uid + 1);
                    }
                }),
                on("rust", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type().isSpecial() && s.player() == ctx.opponent()
                                && ctx.source().isFaceUp() && controlsNinja(ctx))
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField() || !ctx.source().isFaceUp()) return;
                            for (CardInstance c : ctx.state().player(ctx.opponent()).monsters()) {
                                if (ctx.cardCounter(c, SHIELD) != ctx.source().uid + 1) continue;
                                ctx.setCardCounter(c, SHIELD, 0);
                                if (c.isFaceUp()) ctx.modifyStats(c, -(ctx.effectiveAtk(c) / 2), 0);
                            }
                        }));

        // Ninjitsu Art of Super-Transformation
        add(r, 90200789L,
                on("activate", CARD_ACTIVATION).specialSummons().threatensMonsters()
                        .target(Targeting.oneEach(ownNinja(), Filters.faceUpMonster().and(Filters.controlledByOpponent()))
                                .withSetRule((ctx, s) -> s.size() == 2 && s.stream().filter(c -> c.controller() == ctx.controller()).count() == 1
                                        && s.stream().anyMatch(c -> c.controller() == ctx.controller() && ninja(c))
                                        && inDeck(ctx, d -> beast(ctx, d, level(s.get(0)) + level(s.get(1))))))
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField()) return;
                            List<CardInstance> sent = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && c.zone() == ZoneType.MONSTER_ZONE).toList();
                            if (sent.isEmpty()) return;
                            int total = sent.stream().mapToInt(OrcsScriptsB::level).sum();
                            List<CardInstance> found = me(ctx).deck().stream().filter(d -> beast(ctx, d, total)).toList();
                            CardInstance pick = found.isEmpty() ? null : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            BattlePosition pos = pick == null ? null : ctx.choosePosition(pick);
                            sent.forEach(ctx::sendToGraveyard);
                            if (pick == null || me(ctx).freeMonsterZone() < 0) return;
                            ctx.then();
                            if (ctx.specialSummon(pick, ctx.controller(), pos)) ctx.setCardCounter(pick, LINK, ctx.source().uid + 1);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("unmake", TRIGGER)
                        .when((ctx, e) -> leftField(ctx, e))
                        .resolve(ctx -> linked(ctx).forEach(ctx::banish)));

        // Ninjitsu Art of Duplication
        add(r, 50766506L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> !me(ctx).deck().isEmpty())
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                                        .filter(c -> up(c) && ninja(c) && inDeck(ctx, d -> ninjaUpTo(ctx, d, ctx.level(c)))).toList(), 1,
                                (ctx, l) -> {
                                    ctx.setCostValue(ctx.level(l.getFirst()));
                                    ctx.tribute(l.getFirst());
                                }))
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField()) return;
                            int left = ctx.costValue(), zones = ctx.freeMonsterZoneCodes().size();
                            List<CardInstance> chosen = new ArrayList<>();
                            List<BattlePosition> positions = new ArrayList<>();
                            while (chosen.size() < zones) {
                                int max = left;
                                List<CardInstance> found = me(ctx).deck().stream().filter(d -> !chosen.contains(d) && ninjaUpTo(ctx, d, max)).toList();
                                if (found.isEmpty()) break;
                                List<CardInstance> one = ctx.select("ygocraft.select.special_summon", found, chosen.isEmpty() ? 1 : 0, 1);
                                if (one.isEmpty()) break;
                                CardInstance c = one.getFirst();
                                chosen.add(c);
                                left -= level(c);
                                positions.add(ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                                        List.of("ygocraft.option.attack", "ygocraft.option.defense_set")) == 1
                                        ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                            }
                            for (int i = 0; i < chosen.size(); i++)
                                if (ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i)))
                                    ctx.setCardCounter(chosen.get(i), LINK, ctx.source().uid + 1);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("vanish", TRIGGER).threatensMonsters()
                        .when((ctx, e) -> leftField(ctx, e))
                        .resolve(ctx -> ctx.destroyAll(linked(ctx))));

        // White Dragon Ninja
        add(r, 99212922L,
                on("art_only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> Filters.isArchetype(by, "Ninjitsu Art")),
                on("ward", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> c.controller() == ctx.controller() && c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE));

        // Gravity Warrior
        add(r, 44035031L,
                on("weigh", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                        .resolve(ctx -> {
                            int n = (int) ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).count();
                            if (up(ctx.source()) && n > 0) ctx.modifyStats(ctx.source(), 300 * n, 0);
                        }),
                on("pull", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.BATTLE && ctx.state().turnPlayer() == ctx.opponent())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && c.position().isDefense()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.position().isDefense()) return;
                            ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                            int incarnation = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.MUST_ATTACK, (c2, c) -> c == t && c.incarnation() == incarnation);
                        }));

        // Reverse Buster
        r.register(SimpleScript.of(90640901L,
                on("only", CONTINUOUS).restriction(RestrictionKind.ONLY_ATTACKS_FACE_DOWN, (ctx, c) -> c == ctx.source()).build(),
                TlmScriptsB.gearLock(),
                on("bust", TRIGGER).optional().allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> {
                            CardInstance t = ctx.attackTarget();
                            return e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                                    && ctx.attacker() == ctx.source() && t != null && !t.isFaceUp();
                        })
                        .resolve(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            if (t != null && !t.isFaceUp() && ctx.attacker() == ctx.source()) ctx.destroy(t);
                        }).build()));

        // Double Defender
        add(r, 44883600L,
                on("activate", CARD_ACTIVATION),
                on("guard", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && ctx.state().turnPlayer() == ctx.opponent()
                                && ctx.source().isFaceUp() && twoDefenders(ctx))
                        .condition(OrcsScriptsB::twoDefenders)
                        .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                        .resolve(ctx -> {
                            if (ctx.source().zone().isOnField() && ctx.isStillValidTarget(ctx.target(0))) ctx.negateAttack();
                        }));

        // Counterforce
        add(r, 30488793L, on("activate", CARD_ACTIVATION)
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackNegated n && n.targetUid() >= 0)
                        && ctx.negatedAttackTarget() != null && ctx.negatedAttackTarget().position() == BattlePosition.FACE_UP_ATTACK)
                .resolve(ctx -> {
                    CardInstance a = ctx.negatedAttacker(), b = ctx.negatedAttackTarget();
                    if (a != null && b != null) ctx.inflictDamage(ctx.opponent(), Math.abs(ctx.effectiveAtk(a) - ctx.effectiveAtk(b)));
                }));

        // Star Light, Star Bright
        add(r, 43661068L, on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> c.controller() == ctx.controller() && up(c) && ctx.level(c) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int level = ctx.level(t), atk = ctx.effectiveAtk(t), def = ctx.effectiveDef(t);
                    for (CardInstance c : me(ctx).monsters())
                        if (up(c) && ctx.level(c) > 0 && (ctx.effectiveAtk(c) == atk || ctx.effectiveDef(c) == def))
                            ctx.setLevelThisTurn(c, level);
                }));

        // Danipon
        add(r, 48588176L, on("swarm", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> inDeck(ctx, OrcsScriptsB::smallInsect))
                .resolve(ctx -> search(ctx, OrcsScriptsB::smallInsect)));

        // Armored Bee
        add(r, 86915847L, on("sting", IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.modifyStatsUntil(t, -(ctx.effectiveAtk(t) / 2), 0, EffectContext.Until.END_OF_TURN);
                }));

        // White Night Queen
        add(r, 20193924L,
                on("only", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> true),
                on("pierce_set", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.destroy(t);
                        }));

        // Creeping Darkness
        add(r, 78811937L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> inDeck(ctx, c -> darkFour(ctx, c)))
                .cost(Cost.choose("ygocraft.select.banish_graveyard",
                        ctx -> ctx.banishableGraveyardMonsters((x, c) -> x.hasAttribute(c, Attribute.DARK)), 2,
                        (ctx, l) -> l.forEach(ctx::banish)))
                .resolve(ctx -> search(ctx, c -> darkFour(ctx, c))));
    }

    // ------------------------------------------------------------------ aides

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean ninja(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Ninja"); }

    private static CardFilter ownNinja() { return (ctx, c) -> c.controller() == ctx.controller() && up(c) && ninja(c); }

    private static boolean controlsNinja(EffectContext ctx) { return me(ctx).monsters().stream().anyMatch(c -> up(c) && ninja(c)); }

    private static boolean summoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    private static boolean inDeck(EffectContext ctx, Predicate<CardInstance> f) { return me(ctx).deck().stream().anyMatch(f); }

    private static void search(EffectContext ctx, Predicate<CardInstance> f) {
        List<CardInstance> found = me(ctx).deck().stream().filter(f).toList();
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean otherThanHanzo(CardInstance c) { return ninja(c) && !Filters.hasName(c, "Ninja Grandmaster Hanzo"); }

    private static boolean recruit(EffectContext ctx, CardInstance c) {
        return ninja(c) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
    }

    private static boolean smallInsect(CardInstance c) {
        return c.data.isMonster() && c.data.monster().race() == MonsterRace.INSECT && c.data.monster().def() <= 1000;
    }

    private static boolean darkFour(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.hasAttribute(c, Attribute.DARK) && c.data.monster().hasLevel() && c.data.monster().level() == 4;
    }

    private static List<CardInstance> opposingSpellTraps(EffectContext ctx) { return ctx.state().player(ctx.opponent()).spellTraps(); }

    /** Les AUTRES cartes « Ninjitsu Art » face recto que ce joueur contrôle. */
    private static List<CardInstance> otherArts(EffectContext ctx) {
        return me(ctx).spellTraps().stream().filter(c -> c != ctx.source() && c.isFaceUp() && Filters.isArchetype(c, "Ninjitsu Art")).toList();
    }

    /** Niveau d'origine (0 pour un Xyz). */
    private static int level(CardInstance c) { return c.data.monster().hasLevel() ? c.data.monster().level() : 0; }

    private static boolean beast(EffectContext ctx, CardInstance c, int max) {
        if (!c.data.isMonster() || !(level(c) >= 1 && level(c) <= max)) return false;
        MonsterRace race = c.data.monster().race();
        return (race == MonsterRace.DRAGON || race == MonsterRace.DINOSAUR || race == MonsterRace.SEA_SERPENT) && ctx.canBeSpecialSummoned(c);
    }

    private static boolean ninjaUpTo(EffectContext ctx, CardInstance c, int max) {
        return ninja(c) && level(c) >= 1 && level(c) <= max && ctx.canBeSpecialSummoned(c);
    }

    private static boolean leftField(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField();
    }

    private static List<CardInstance> linked(EffectContext ctx) {
        return java.util.stream.IntStream.range(0, 2).boxed().flatMap(p -> ctx.state().player(p).monsters().stream())
                .filter(c -> ctx.cardCounter(c, LINK) == ctx.source().uid + 1).toList();
    }

    private static boolean twoDefenders(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && c.position().isDefense()).count() >= 2;
    }
}
