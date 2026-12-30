package com.ygocraft.cards.rgbt;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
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

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Raging Battle, lot C : Morphtronic, Power Tool Dragon. */
final class RgbtScriptsC {
    private RgbtScriptsC() {}

    private static final String MORPH = "Morphtronic";

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean attack(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_ATTACK; }

    private static boolean defense(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_DEFENSE; }

    private static boolean morph(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, MORPH); }

    private static boolean equipSpell(CardInstance c) { return c.data.isSpell() && c.data.spellType() == SpellType.EQUIP; }

    private static List<CardInstance> equipsOn(EffectContext ctx, CardInstance m) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp()
                && ctx.equippedMonster(c) == m).toList();
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        ctx.reveal(c);
        ctx.returnToHand(c);
        ctx.shuffleDeck(ctx.controller());
    }

    static void register(CardScriptRegistry r) {
        monsters(r);
        spellsAndTraps(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Morphtronic Remoten
        add(r, 57108202L,
                on("remote_search", IGNITION).oncePerTurn()
                        .condition(ctx -> attack(ctx.source()))
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> morph(c) && !sameLevelInDeck(ctx, c).isEmpty())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            List<CardInstance> found = sameLevelInDeck(ctx, t);
                            CardInstance pick = found.isEmpty() ? null
                                    : ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.banish(t);
                            if (pick == null || t.zone() != ZoneType.BANISHED) return;
                            ctx.reveal(pick);
                            ctx.returnToHand(pick);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("remote_trade", IGNITION).oncePerTurn()
                        .condition(ctx -> defense(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send",
                                ctx -> me(ctx).hand().stream().filter(c -> morph(c) && !sameLevelInGrave(ctx, c, c).isEmpty()).toList(),
                                1, (ctx, chosen) -> {
                                    ctx.setCostValue(chosen.getFirst().uid);
                                    ctx.sendToGraveyard(chosen.getFirst());
                                })))
                        .resolve(ctx -> {
                            CardInstance sent = ctx.state().card(ctx.costValue());
                            List<CardInstance> found = sent == null ? List.of() : sameLevelInGrave(ctx, sent, sent);
                            if (!found.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                        }));

        // Morphtronic Videon
        add(r, 84592800L,
                on("video", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> attack(ctx.source()) ? 800 * equipsOn(ctx, ctx.source()).size() : 0,
                        ctx -> defense(ctx.source()) ? 800 * equipsOn(ctx, ctx.source()).size() : 0));

        // Morphtronic Scopen
        add(r, 10591919L,
                on("scope", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> attack(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && !scopeTargets(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = scopeTargets(ctx);
                            if (me(ctx).freeMonsterZone() < 0 || found.isEmpty()) return;
                            CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick)))
                                ctx.destroyAtEndPhaseOfTurn(pick, ctx.state().turnNumber());
                        }),
                rule("scope_level", RestrictionKind.LEVEL_PLUS_ONE, (ctx, c) -> c == ctx.source() && defense(c)));

        // Gadget Arms
        add(r, 47985614L,
                on("flip", FLIP)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && (c.data.isSpell() || c.data.isTrap()) && Filters.isArchetype(c, MORPH)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Torapart — les deux règles sont dans le moteur (Matériel et « pas de Piège quand il attaque »), lues sur le texte.
        add(r, 83370323L);

        // Power Tool Dragon
        add(r, 2403771L,
                on("tool_draw", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && me(ctx).deck().stream().filter(RgbtScriptsC::equipSpell).count() >= 3)
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(RgbtScriptsC::equipSpell).toList();
                            if (found.size() < 3) return;
                            List<CardInstance> three = ctx.select("ygocraft.select.reveal_equips", found, 3, 3);
                            CardInstance pick = three.get(ctx.randomIndex(3));
                            three.forEach(ctx::reveal);
                            ctx.returnToHand(pick);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                rule("tool_shield", RestrictionKind.MAY_DESTROY_INSTEAD,
                        (ctx, c) -> equipSpell(c) && c.isFaceUp() && ctx.equippedMonster(c) == ctx.source()));
    }

    private static List<CardInstance> sameLevelInDeck(EffectContext ctx, CardInstance of) {
        int level = ctx.level(of);
        return me(ctx).deck().stream().filter(c -> morph(c) && ctx.level(c) == level).toList();
    }

    private static List<CardInstance> sameLevelInGrave(EffectContext ctx, CardInstance of, CardInstance except) {
        int level = of.data.monster().level();
        return me(ctx).graveyard().stream().filter(c -> c != except && morph(c) && c.data.monster().level() == level).toList();
    }

    private static List<CardInstance> scopeTargets(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> morph(c) && ctx.level(c) == 4 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Junk Box
        add(r, 37745919L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> morph(c) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)))
                                ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnNumber());
                        }));

        // Double Tool C&D
        CardFilter wielder = (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && (Filters.hasName(c, "Power Tool Dragon")
                || morph(c) && ctx.level(c) >= 4 && ctx.race(c) == MonsterRace.MACHINE);
        r.register(new SimpleScript(63730624L, List.of(
                com.ygocraft.cards.mrd.MrdScripts.equipActivation(wielder, 0, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(wielder),
                on("drill_atk", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()),
                        ctx -> myTurn(ctx) ? 1000 : 0, ctx -> 0).build(),
                on("drill_seal", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m == null || !myTurn(ctx) || !(e instanceof DuelEvent.AttackDeclared a) || a.attackerUid() != m.uid) return;
                    CardInstance t = a.targetUid() > 0 ? ctx.state().card(a.targetUid()) : null;
                    if (t != null) ctx.negateEffectsThisBattlePhase(t);
                }).build(),
                rule("saw_lure", RestrictionKind.MUST_BE_ATTACKED, (ctx, c) -> !myTurn(ctx) && c == ctx.equippedMonster(ctx.source())).build(),
                rule("saw_cut", RestrictionKind.DESTROYS_BATTLE_OPPONENTS,
                        (ctx, c) -> !myTurn(ctx) && c == ctx.equippedMonster(ctx.source())).build())));

        // Morphtronic Repair Unit
        add(r, 90239723L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send", ctx -> me(ctx).hand().stream().filter(RgbtScriptsC::morph).toList(),
                                1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> morph(c) && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            if (!ctx.source().zone().isOnField()) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }),
                rule("frozen", RestrictionKind.CANNOT_CHANGE_POSITION, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                on("removed", TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from().isOnField() && !m.to().isOnField())
                        .resolve(ctx -> {
                            int linked = ctx.previousCardCounter(ctx.source(), "linked");
                            CardInstance m = linked > 0 ? ctx.state().card(linked - 1) : null;
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(m);
                        }));

        // Morphtronic Bind
        CardFilter bound = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() && ctx.level(c) >= 4
                && me(ctx).monsters().stream().anyMatch(m -> m.isFaceUp() && morph(m));
        add(r, 85101228L,
                on("activate", CARD_ACTIVATION),
                rule("bind_attack", RestrictionKind.CANNOT_ATTACK, bound),
                rule("bind_position", RestrictionKind.CANNOT_CHANGE_POSITION, bound));
    }

    private static boolean myTurn(EffectContext ctx) { return ctx.state().turnPlayer() == ctx.controller(); }
}
