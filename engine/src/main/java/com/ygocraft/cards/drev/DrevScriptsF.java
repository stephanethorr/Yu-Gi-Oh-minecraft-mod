package com.ygocraft.cards.drev;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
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
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Duelist Revolution, lot F (et les produits spéciaux de la tranche). */
final class DrevScriptsF {
    private DrevScriptsF() {}

    private static CardData token(long id, String name, int level, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.DARK, MonsterRace.FAIRY, level, atk, def), "");
    }

    static final CardData ASMO_TOKEN = token(85771020L, "Asmo Token", 5, 1800, 1300);
    static final CardData DEUS_TOKEN = token(85771021L, "Deus Token", 3, 1200, 1200);

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    static void register(CardScriptRegistry r) {
        amazoness(r);
        watt(r);
        darklords(r);
        others(r);
    }

    // ---- aides ----

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean onFieldUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean amazon(CardInstance c) { return Filters.isArchetype(c, "Amazoness"); }

    private static List<CardInstance> myMonsters(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static boolean freeZone(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    /** Dommages de combat infligés à l'adversaire par une attaque directe de la source. */
    private static boolean directHit(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent() && d.sourceUid() == ctx.source().uid && d.victimUid() < 0;
    }

    /** Retient l'adversaire de combat de la source (les monstres sont détruits avant les déclencheurs). */
    private static EffectDefinition.Builder trackFoe() {
        return on("track", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
            if (!(e instanceof DuelEvent.AttackDeclared a)) return;
            int foe = a.attackerUid() == ctx.source().uid ? a.targetUid() : a.targetUid() == ctx.source().uid ? a.attackerUid() : -1;
            ctx.setCardCounter(ctx.source(), "foe", foe + 1);
        }));
    }

    /** « If this card destroys a monster by battle: it gains N ATK » (la victime peut être bannie ou au Deck). */
    private static EffectDefinition.Builder gainsOnKill(int atk) {
        return on("gain", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                        && ctx.cardCounter(ctx.source(), "foe") == d.uid() + 1)
                .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), atk, 0); });
    }

    // ---- Amazonesses ----

    private static void amazoness(CardScriptRegistry r) {
        // Amazoness Sage — At the end of the Damage Step, if this card attacked and is still on the field: Target 1 Spell/Trap
        // your opponent controls; destroy that target.
        card(r, 53162898L,
                on("track", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a)
                        ctx.setCardCounter(ctx.source(), "attacked", a.attackerUid() == ctx.source().uid ? 1 : 0);
                })),
                on("sage", TRIGGER).allowedInDamageStep().destroysTargets()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                                && up(ctx.source()) && ctx.cardCounter(ctx.source(), "attacked") == 1)
                        .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }));

        // Amazoness Trainee — Monsters destroyed by battle with this card are returned to the bottom of the Deck instead of
        // going to the GY. If this card destroys an opponent's monster by battle: It gains 200 ATK.
        card(r, 89567993L, rule("bottom", RestrictionKind.BATTLE_VICTIMS_TO_DECK_BOTTOM, Filters.self()), trackFoe(), gainsOnKill(200));

        // Amazoness Queen — "Amazoness" monsters you control cannot be destroyed by battle.
        card(r, 15951532L, rule("queen", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                (ctx, c) -> up(c) && c.controller() == ctx.controller() && amazon(c)));

        // Amazoness Village — All "Amazoness" monsters gain 200 ATK. Once per turn, when an "Amazoness" monster is destroyed by
        // battle or card effect and sent to the GY: You can Special Summon 1 "Amazoness" monster from your Deck with a Level
        // less than or equal to that "Amazoness" monster in the GY.
        card(r, 712559L,
                on("activate", CARD_ACTIVATION),
                on("aura", CONTINUOUS).aura(new EffectParts.StatAura((ctx, c) -> up(c) && amazon(c), 200, 0)),
                on("village", TRIGGER).oncePerTurn().optional().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> fallen(ctx, e) != null && !villagers(ctx, ctx.level(fallen(ctx, e))).isEmpty() && freeZone(ctx))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.triggerEvents().stream()
                                .map(e -> fallen(ctx, e)).filter(c -> c != null).mapToInt(ctx::level).max().orElse(0))))
                        .resolve(ctx -> {
                            List<CardInstance> options = villagers(ctx, ctx.costValue());
                            if (!onFieldUp(ctx.source()) || options.isEmpty() || !freeZone(ctx)) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Amazoness Fighting Spirit — If an "Amazoness" monster attacks a monster with higher ATK, the attacking monster gains
        // 1000 ATK during damage calculation only.
        ThreadLocal<Boolean> comparing = ThreadLocal.withInitial(() -> false);
        card(r, 36100154L,
                on("activate", CARD_ACTIVATION),
                on("spirit", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.attacker() && amazon(c), ctx -> {
                    CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                    if (comparing.get() || a == null || t == null || ctx.state().damageTiming() != DamageStepTiming.CALCULATION) return 0;
                    comparing.set(true);
                    try { return ctx.effectiveAtk(a) < ctx.effectiveAtk(t) ? 1000 : 0; } finally { comparing.set(false); }
                }, ctx -> 0));

        // Amazoness Willpower — Select 1 "Amazoness" monster in your GY and Special Summon it in Attack Position. It cannot
        // change its battle position and must attack if able. When this card is removed from the field, destroy that monster.
        // When that monster is destroyed, destroy this card.
        CardFilter willed = (ctx, c) -> up(c) && ctx.cardCounter(ctx.source(), "linked") == c.uid + 1;
        card(r, 22082163L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> amazon(c) && ctx.canBeSpecialSummoned(c))))
                        .condition(DrevScriptsF::freeZone)
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && onFieldUp(ctx.source())
                                    && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK))
                                ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }),
                rule("stuck", RestrictionKind.CANNOT_CHANGE_POSITION, willed),
                rule("charge", RestrictionKind.MUST_ATTACK, willed),
                on("left", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField())
                        .resolve(ctx -> {
                            int uid = ctx.previousCardCounter(ctx.source(), "linked") - 1;
                            CardInstance m = uid < 0 ? null : ctx.state().card(uid);
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(m);
                        }),
                on("lost", TRIGGER)
                        .when((ctx, e) -> onFieldUp(ctx.source()) && e instanceof DuelEvent.CardDestroyed d
                                && ctx.cardCounter(ctx.source(), "linked") == d.uid() + 1)
                        .resolve(ctx -> { if (onFieldUp(ctx.source())) ctx.destroy(ctx.source()); }));

        // Queen's Pawn — Activate only when an "Amazoness" monster you control destroys an opponent's monster by battle and sends
        // it to the GY. Special Summon 1 Level 4 or lower "Amazoness" monster from your Deck.
        card(r, 58477767L, on("activate", CARD_ACTIVATION).specialSummons().allowedInDamageStep()
                .condition(ctx -> freeZone(ctx) && !villagers(ctx, 4).isEmpty() && ctx.recentEvents().stream().anyMatch(e -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return false;
                    CardInstance v = ctx.state().card(d.uid());
                    if (v == null || v.owner != ctx.opponent() || v.zone() != ZoneType.GRAVEYARD) return false;
                    return java.util.stream.Stream.concat(myMonsters(ctx).stream(), ctx.state().player(ctx.controller()).graveyard().stream())
                            .anyMatch(m -> amazon(m) && ctx.destroyedByBattleThisTurn(m).contains(v));
                }))
                .resolve(ctx -> {
                    List<CardInstance> options = villagers(ctx, 4);
                    if (options.isEmpty() || !freeZone(ctx)) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Amazoness Scouts — During either player's turn: You can Tribute this card; this turn, face-up "Amazoness" monsters you
        // currently control cannot be targeted by monster effects, and cannot be destroyed by card effects.
        card(r, 71209500L, on("scouts", QUICK).cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    Set<CardInstance> now = new HashSet<>(myMonsters(ctx).stream().filter(c -> c.isFaceUp() && amazon(c)).toList());
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_TARGETED_BY_MONSTERS, (x, c) -> up(c) && now.contains(c));
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (x, c) -> up(c) && now.contains(c));
                }));

        // Amazoness Heirloom — Equip only to an "Amazoness" monster. Once per turn, that monster cannot be destroyed by battle.
        // After damage calculation, if the equipped monster attacks a monster: Destroy the attacked monster.
        CardFilter sister = Filters.faceUpMonster().and((ctx, c) -> amazon(c));
        r.register(new SimpleScript(79965360L, List.of(
                com.ygocraft.cards.mrd.MrdScripts.equipActivation(sister, 0, 0),
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(sister),
                rule("shield", RestrictionKind.EQUIP_SAVES_ONCE, (ctx, c) -> true).build(),
                on("strike", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a)) return;
                    CardInstance me = ctx.equippedMonster(ctx.source());
                    if (me == null || me.uid != a.attackerUid()) return;
                    ctx.afterThisDamageCalculation(c -> {
                        int[] battle = c.lastBattle();
                        CardInstance t = battle == null || battle[1] < 0 ? null : c.state().card(battle[1]);
                        if (t != null && t.zone() == ZoneType.MONSTER_ZONE) c.destroy(t);
                    });
                }).build())));

        // Amazoness Shamanism — Destroy all face-up "Amazoness" monsters you control. Then, you can Special Summon any number of
        // Level 4 or lower "Amazoness" monsters from your GY in face-up Defense Position, up to the number destroyed.
        card(r, 6459419L, on("activate", CARD_ACTIVATION).specialSummons().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> myMonsters(ctx).stream().anyMatch(c -> c.isFaceUp() && amazon(c)))
                .resolve(ctx -> {
                    List<CardInstance> mine = myMonsters(ctx).stream().filter(c -> c.isFaceUp() && amazon(c)).toList();
                    ctx.destroyAll(mine);
                    int gone = (int) mine.stream().filter(c -> c.zone() != ZoneType.MONSTER_ZONE).count();
                    if (gone == 0) return;
                    ctx.then();
                    ctx.andThen(next -> {
                        int free = 0;
                        for (int i = 0; i < 5; i++) if (next.state().player(next.controller()).monsterZoneUsable(i)) free++;
                        List<CardInstance> options = next.state().player(next.controller()).graveyard().stream()
                                .filter(c -> c.data.isMonster() && amazon(c) && next.levelAtMost(c, 4)
                                        && next.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
                        int max = Math.min(Math.min(gone, free), options.size());
                        if (max == 0) return;
                        for (CardInstance c : next.select("ygocraft.select.special_summon", options, 0, max))
                            next.specialSummon(c, next.controller(), BattlePosition.FACE_UP_DEFENSE);
                    });
                }));
    }

    /** « Amazoness » détruite et arrivée au Cimetière, sinon null. */
    private static CardInstance fallen(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d)) return null;
        CardInstance c = ctx.state().card(d.uid());
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && amazon(c) ? c : null;
    }

    private static List<CardInstance> villagers(EffectContext ctx, int level) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && amazon(c) && ctx.levelAtMost(c, level) && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ---- Électro (Watt) ----

    private static boolean thunder(EffectContext ctx, CardInstance c) { return c != null && ctx.race(c) == MonsterRace.THUNDER; }

    private static void watt(CardScriptRegistry r) {
        // Wattbetta — When this card inflicts Battle Damage to your opponent by a direct attack, your opponent discards 1 card.
        card(r, 18407024L, on("shock", TRIGGER).allowedInDamageStep().makesDiscard().when(DrevScriptsF::directHit)
                .resolve(ctx -> {
                    List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                    if (!hand.isEmpty()) ctx.discard(ctx.select(ctx.opponent(), "ygocraft.select.discard", hand, 1, 1).getFirst());
                }));

        // Wattlemur — If this card in its owner's possession is destroyed by your opponent's card (battle or effect): Your
        // opponent cannot conduct their Battle Phase during their next turn.
        card(r, 45801022L, on("lemur", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> {
                    CardInstance me = ctx.source();
                    return e instanceof DuelEvent.CardDestroyed d && d.uid() == me.uid && ctx.controllerWhenItLeftTheField(me) == me.owner
                            && ctx.destroyedBy(me) != me.owner;
                })
                .resolve(ctx -> {
                    int foe = 1 - ctx.source().owner;
                    int turn = ctx.state().turnNumber() + (ctx.state().turnPlayer() == foe ? 2 : 1);
                    ctx.restrictUntilEndOfTurn(RestrictionKind.NO_BATTLE_PHASE,
                            (x, c) -> x.state().turnNumber() == turn && x.state().turnPlayer() == foe, turn);
                }));

        // Wattpheasant — This card can attack your opponent directly. When this card inflicts Battle Damage to your opponent by
        // a direct attack, select 1 face-up monster on the field and remove it from play until the End Phase of this turn.
        card(r, 81896771L, rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                on("blink", TRIGGER).allowedInDamageStep().when(DrevScriptsF::directHit)
                        .resolve(ctx -> {
                            List<CardInstance> faceUp = ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
                            if (faceUp.isEmpty()) return;
                            CardInstance t = ctx.select("ygocraft.select.banish", faceUp, 1, 1).getFirst();
                            BattlePosition pos = t.position();
                            int player = t.controller();
                            ctx.banish(t);
                            if (t.zone() != ZoneType.BANISHED) return;
                            int inc = t.incarnation();
                            ctx.atEndPhase(c -> { if (t.zone() == ZoneType.BANISHED && t.incarnation() == inc) c.returnToField(t, player, pos); });
                        }));

        // Wattchimera — 1 "Watt" Tuner + 1 or more non-Tuner Thunder monsters. This card can attack your opponent directly.
        // When this card inflicts Battle Damage by a direct attack, place 1 random card from your opponent's hand on top of
        // their Deck.
        card(r, 2772236L, rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                on("chimera", TRIGGER).allowedInDamageStep().when(DrevScriptsF::directHit)
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (!hand.isEmpty()) ctx.sendToDeckTop(hand.get(ctx.randomIndex(hand.size())));
                        }));

        // Wattcine — When a Thunder-Type monster you control inflicts Battle Damage to your opponent, gain LP equal to the damage.
        card(r, 1834107L, on("activate", CARD_ACTIVATION),
                on("cine", TRIGGER).allowedInDamageStep().recoversLp(EffectParts.DamageThreat.CONTROLLER)
                        .when((ctx, e) -> onFieldUp(ctx.source()) && thunderDamage(ctx, e) > 0)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(
                                ctx.triggerEvents().stream().mapToInt(e -> thunderDamage(ctx, e)).sum())))
                        .resolve(ctx -> { if (onFieldUp(ctx.source())) ctx.gainLifePoints(ctx.controller(), ctx.costValue()); }));

        // Wattcannon — Once per turn, when a Level 4 or lower Thunder monster(s) is Normal or Special Summoned to the field,
        // inflict 600 damage to your opponent.
        card(r, 95084054L, on("activate", CARD_ACTIVATION),
                on("cannon", TRIGGER).oncePerTurn().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> {
                            if (!onFieldUp(ctx.source()) || !(e instanceof DuelEvent.Summoned s)
                                    || !(s.type().isSpecial() || s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE)) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            return up(m) && ctx.levelAtMost(m, 4) && thunder(ctx, m);
                        })
                        .resolve(ctx -> { if (onFieldUp(ctx.source())) ctx.inflictDamage(ctx.opponent(), 600); }));
    }

    private static int thunderDamage(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.BattleDamage d) || d.player() != ctx.opponent() || d.sourceUid() < 0) return 0;
        CardInstance m = ctx.state().card(d.sourceUid());
        return m != null && m.controller() == ctx.controller() && thunder(ctx, m) ? d.amount() : 0;
    }

    // ---- Anges Déchus ----

    private static boolean fairy(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY; }

    private static void darklords(CardScriptRegistry r) {
        // Darklord Asmodeus — Cannot be Special Summoned from the Deck or GY. Once per turn: You can send 1 Fairy monster from
        // your Deck to the GY. If this card you control is destroyed and sent to your GY: Special Summon 1 "Asmo Token" and
        // 1 "Deus Token". "Asmo Token" cannot be destroyed by card effects. "Deus Token" cannot be destroyed by battle.
        card(r, 85771019L,
                rule("no_deck", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_DECK, Filters.self()),
                rule("no_grave", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_GRAVEYARD, Filters.self()),
                on("mill", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).deck().stream().anyMatch(c -> fairy(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> fairies = ctx.state().player(ctx.controller()).deck().stream().filter(c -> fairy(ctx, c)).toList();
                            if (fairies.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", fairies, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("fall", TRIGGER).allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> {
                            CardInstance me = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && d.uid() == me.uid && me.zone() == ZoneType.GRAVEYARD
                                    && ctx.controllerWhenItLeftTheField(me) == me.owner;
                        })
                        .resolve(ctx -> {
                            var ps = ctx.state().player(ctx.controller());
                            int free = 0;
                            for (int i = 0; i < 5; i++) if (ps.monsterZoneUsable(i)) free++;
                            if (free < 2) return;                          // « et » : les deux ou aucun
                            BattlePosition asmo = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                                    List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1
                                    ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                            BattlePosition deus = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                                    List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1
                                    ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                            ctx.specialSummonToken(ASMO_TOKEN, ctx.controller(), asmo);
                            ctx.specialSummonToken(DEUS_TOKEN, ctx.controller(), deus);
                        }));
        card(r, ASMO_TOKEN.id(), rule("proof", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, Filters.self()));
        card(r, DEUS_TOKEN.id(), rule("proof", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()));

        // Darklord Superbia — When this card is Special Summoned from the GY: You can target 1 Fairy monster in your GY, except
        // "Darklord Superbia"; Special Summon that target.
        card(r, 11260714L, on("superbia", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> summonedSelf(ctx, e) && ctx.arrivedFrom(ctx.source()) == ZoneType.GRAVEYARD && freeZone(ctx))
                .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou()).and((ctx, c) -> fairy(ctx, c)
                        && !Filters.hasName(c, "Darklord Superbia") && ctx.canBeSpecialSummoned(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Darklord Edeh Arae — If Special Summoned from the GY, it gains: piercing battle damage.
        card(r, 47664723L, rule("pierce", RestrictionKind.PIERCING,
                (ctx, c) -> c == ctx.source() && ctx.arrivedFrom(c) == ZoneType.GRAVEYARD));

        // Darklord Desire — Cannot be Special Summoned. You can Tribute Summon this card by Tributing 1 Fairy monster. Once per
        // turn: You can target 1 monster your opponent controls; this card loses exactly 1000 ATK, and if it does, send that
        // target to the GY.
        card(r, 55690251L,
                rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("one", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, m) -> ctx.race(m) == MonsterRace.FAIRY),
                on("desire", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.effectiveAtk(ctx.source()) >= 1000)
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!up(ctx.source()) || ctx.effectiveAtk(ctx.source()) < 1000) return;
                            ctx.modifyStats(ctx.source(), -1000, 0);
                            if (ctx.isStillValidTarget(t)) ctx.sendToGraveyard(t);
                        }));
    }

    // ---- Autres ----

    private static final String TEMPLE = "Temple of the Kings", SERKET = "Mystical Beast of Serket";

    private static void others(CardScriptRegistry r) {
        // Fleur Synchron — If this card is sent to the GY as a Synchro Material: You can Special Summon 1 Level 2 or lower
        // monster from your hand.
        card(r, 19642774L, on("fleur", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source()) && freeZone(ctx) && !smallHand(ctx).isEmpty();
                })
                .resolve(ctx -> {
                    List<CardInstance> options = smallHand(ctx);
                    if (options.isEmpty() || !freeZone(ctx)) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }));

        // Chevalier de Fleur — "Fleur Synchron" + 1+ non-Tuners. Once during each of your turns, when your opponent activates a
        // Spell/Trap Card, you can negate the activation and destroy that card.
        card(r, 45037489L, on("chevalier", QUICK).oncePerTurn().allowedInDamageStep()
                .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() == ctx.controller()
                        && com.ygocraft.cards.mrd.MrdScripts.cardActivationBelow(ctx, true, true)
                        && ctx.respondingTo().source().controller() == ctx.opponent())
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));

        // Temple of the Kings — You can activate 1 Trap Card the turn it was Set. You can send 1 "Mystical Beast of Serket" in your
        // Monster Zone and this card you control to the GY; Special Summon 1 monster from your hand or Deck, or 1 Fusion Monster
        // from your Extra Deck. You can only use each effect of "Temple of the Kings" once per turn.
        card(r, 29762407L, on("activate", CARD_ACTIVATION),
                rule("early", RestrictionKind.ACTIVATES_THE_TURN_SET, (ctx, c) -> c.data.isTrap() && c.controller() == ctx.controller()
                        && !ctx.usedOncePerDuel(templeKey(ctx))),
                on("count", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.ChainLinkAdded l) || l.player() != ctx.controller()) return;
                    CardInstance t = ctx.state().card(l.uid());
                    if (t != null && t.data.isTrap() && t.zone() == ZoneType.SPELL_TRAP_ZONE && t.turnPlaced() == ctx.state().turnNumber())
                        ctx.markUsedOncePerDuel(templeKey(ctx));
                }),
                on("open", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> onFieldUp(ctx.source()) && serket(ctx) != null && !treasures(ctx).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> serket(ctx) != null, ctx -> {
                            ctx.sendToGraveyard(serket(ctx));
                            ctx.sendToGraveyard(ctx.source());
                        }), ctx -> java.util.Arrays.asList(serket(ctx), ctx.source())))
                        .resolve(ctx -> {
                            List<CardInstance> options = treasures(ctx);
                            if (options.isEmpty() || !freeZone(ctx)) return;
                            CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                            BattlePosition pos = ctx.choosePosition(m);
                            if (m.zone() == ZoneType.EXTRA_DECK) ctx.specialSummonFromExtra(m, pos);
                            else {
                                boolean fromDeck = m.zone() == ZoneType.DECK;
                                ctx.specialSummon(m, ctx.controller(), pos);
                                if (fromDeck) ctx.shuffleDeck(ctx.controller());
                            }
                        }));

        // Mystical Beast of Serket — If you do not control "Temple of the Kings", destroy this card. Banish any monster destroyed
        // by battle with this card. If this card destroys a monster by battle: It gains 500 ATK.
        card(r, 89194033L,
                rule("temple", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> ctx.state().player(ctx.controller()).spellTraps().stream()
                        .anyMatch(s -> s.isFaceUp() && Filters.hasName(s, TEMPLE))),
                rule("banish", RestrictionKind.BANISH_BATTLE_VICTIMS, Filters.self()), trackFoe(), gainsOnKill(500));

        // Synchron Explorer — When Normal Summoned: You can target 1 "Synchron" monster in your GY; Special Summon that target,
        // but its effects are negated.
        card(r, 36643046L, on("explore", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> summonedSelf(ctx, e) && e instanceof DuelEvent.Summoned s
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE) && freeZone(ctx))
                .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                        .and((ctx, c) -> Filters.isArchetype(c, "Synchron") && ctx.canBeSpecialSummoned(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) ctx.negateEffects(t);
                }));

        // Malefic Stardust Dragon — Must be Special Summoned (from your hand) by banishing 1 "Stardust Dragon" from your Extra Deck.
        // Only 1 face-up "Malefic" monster. Face-up Field Spells cannot be destroyed by effects. Other monsters you control cannot
        // declare an attack. No face-up Field Spell: destroy this card.
        card(r, 36521459L,
                on("procedure", CONTINUOUS).banishingProcedure(1, (ctx, c) -> Filters.hasName(c, "Stardust Dragon")),
                rule("from_extra", RestrictionKind.PROCEDURE_BANISHES_FROM_EXTRA, Filters.self()),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                rule("unique", RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD, (ctx, c) -> Filters.isArchetype(c, "Malefic")),
                rule("fields", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp()),
                rule("alone", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller()),
                rule("needs_field", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> ctx.state().allCards().stream()
                        .anyMatch(f -> f.zone() == ZoneType.FIELD_ZONE && f.isFaceUp())));

        // Junk Destroyer — "Junk Synchron" + 1+ non-Tuners. When Synchro Summoned: You can target cards on the field, up to the
        // number of non-Tuner monsters used; destroy those targets.
        card(r, 74860293L, on("destroyer", TRIGGER).optional().canMissTiming().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .when((ctx, e) -> summonedSelf(ctx, e) && e instanceof DuelEvent.Summoned s && s.type() == SummonType.SYNCHRO
                        && ctx.synchroMaterialCount(ctx.source()) > 1)
                .target(new Targeting(1, 12, (ctx, c) -> c.zone().isOnField())
                        .withSetRule((ctx, s) -> s.size() <= ctx.synchroMaterialCount(ctx.source()) - 1))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Solemn Warning — When a monster(s) would be Summoned, OR a Spell/Trap Card or monster effect that includes a Special
        // Summon is activated: Pay 2000 LP; negate the Summon or activation, and if you do, destroy it.
        card(r, 84749824L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null) return !ctx.beingSummoned().isEmpty();
                    return link.effect().specialSummons()
                            && (link.effect().type() == CARD_ACTIVATION || link.source().data.isMonster());
                })
                .cost(Cost.payLp(2000))
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .resolve(ctx -> {
                    if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo());
                    else List.copyOf(ctx.beingSummoned()).forEach(ctx::negateSummon);
                }));

        // Light of Destruction — When an opponent's card effect sends a card(s) from their Deck to the GY, send the top 3 cards of
        // their Deck to the GY.
        card(r, 83027236L, on("activate", CARD_ACTIVATION),
                on("light", TRIGGER)
                        .when((ctx, e) -> {
                            if (!onFieldUp(ctx.source()) || !(e instanceof DuelEvent.SentByEffect s) || s.from() != ZoneType.DECK
                                    || s.byPlayer() != ctx.opponent()) return false;
                            CardInstance c = ctx.state().card(s.uid());
                            return c != null && c.owner == ctx.opponent();
                        })
                        .resolve(ctx -> { if (onFieldUp(ctx.source())) ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 3); }));
    }

    private static String templeKey(EffectContext ctx) { return "temple_trap_" + ctx.state().turnNumber(); }

    private static CardInstance serket(EffectContext ctx) {
        return myMonsters(ctx).stream().filter(c -> c.isFaceUp() && Filters.hasName(c, SERKET)).findFirst().orElse(null);
    }

    private static List<CardInstance> treasures(EffectContext ctx) {
        var ps = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(
                java.util.stream.Stream.concat(ps.hand().stream(), ps.deck().stream())
                        .filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c)),
                ps.extraDeck().stream().filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION
                        && !c.data.text().contains("Must "))).toList();
    }

    private static List<CardInstance> smallHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.levelAtMost(c, 2) && ctx.canBeSpecialSummoned(c)).toList();
    }
}
