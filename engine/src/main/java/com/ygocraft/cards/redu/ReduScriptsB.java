package com.ygocraft.cards.redu;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Return of the Duelist, lot B (+ Number 16 : Shock Master, JUMP). */
final class ReduScriptsB {
    private ReduScriptsB() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean book(CardInstance c) { return Filters.isArchetype(c, "Spellbook"); }

    private static boolean bookSpell(CardInstance c) { return c.data.isSpell() && book(c); }

    private static List<CardInstance> in(List<CardInstance> cards, Predicate<CardInstance> f) { return cards.stream().filter(f).toList(); }

    private static List<CardInstance> hand(EffectContext ctx, Predicate<CardInstance> f) { return in(ctx.state().player(ctx.controller()).hand(), f); }

    private static List<CardInstance> grave(EffectContext ctx, Predicate<CardInstance> f) { return in(ctx.state().player(ctx.controller()).graveyard(), f); }

    private static List<CardInstance> deck(EffectContext ctx, Predicate<CardInstance> f) { return in(ctx.state().player(ctx.controller()).deck(), f); }

    private static boolean spellcaster(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.race(c) == MonsterRace.SPELLCASTER;
    }

    private static boolean faceUpSpellcaster(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && spellcaster(ctx, c);
    }

    private static boolean freeZone(EffectContext ctx) { return !ctx.freeMonsterZoneCodes().isEmpty(); }

    private static void search(EffectContext ctx, Predicate<CardInstance> f) {
        List<CardInstance> found = deck(ctx, f);
        if (found.isEmpty()) return;
        CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.shuffleDeck(ctx.controller());
    }

    static void register(CardScriptRegistry r) {
        // Spellbook Magician of Prophecy — Normal Summoned or flipped face-up: add 1 "Spellbook" Spell
        r.register(SimpleScript.of(14824019L,
                on("summon", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .resolve(ctx -> search(ctx, ReduScriptsB::bookSpell)).build(),
                on("flip", EffectType.FLIP).resolve(ctx -> search(ctx, ReduScriptsB::bookSpell)).build()));

        // Amores of Prophecy — reveal 1 "Spellbook" Spell: Special Summon a Level 4 or lower Spellcaster from hand
        r.register(SimpleScript.of(40213117L,
                on("summon", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> freeZone(ctx) && !hand(ctx, c -> spellcaster(ctx, c) && ctx.levelAtMost(c, 4)
                                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK)).isEmpty())
                        .cost(Cost.choose("ygocraft.select.reveal_cost", ctx -> hand(ctx, ReduScriptsB::bookSpell), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::reveal)))
                        .resolve(ctx -> {
                            var monsters = hand(ctx, c -> spellcaster(ctx, c) && ctx.levelAtMost(c, 4)
                                    && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK));
                            if (monsters.isEmpty() || !freeZone(ctx)) return;
                            CardInstance c = ctx.select(ctx.controller(), "ygocraft.select.special_summon", monsters, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }).build()).specialSummons("summon"));

        // Temperance of Prophecy — after a "Spellbook" Spell Card: Tribute this; Special Summon from Deck
        r.register(SimpleScript.of(87608852L,
                on("summon", EffectType.IGNITION)
                        .condition(ctx -> ctx.activationsThisTurn().stream().anyMatch(a -> a.card() && a.player() == ctx.controller()
                                && ctx.state().card(a.uid()) != null && bookSpell(ctx.state().card(a.uid())))
                                && ctx.cardsSummonedThisTurn().stream().noneMatch(c -> c.controller() == ctx.controller()
                                && ctx.wasSpecialSummoned(c) && ctx.level(c) >= 5)
                                && !deck(ctx, c -> prophecyTarget(ctx, c)).isEmpty())
                        .cost(new Cost() {
                            public boolean canPay(EffectContext ctx) { return Cost.tributeSelf().canPay(ctx); }
                            public boolean tributes() { return true; }
                            public void pay(EffectContext ctx) {
                                Cost.tributeSelf().pay(ctx);
                                int me = ctx.controller();
                                // the restriction bans "another" monster: not the one summoned by this very effect
                                ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED, (c2, c) -> c.controller() == me
                                        && c.data.isMonster() && c2.level(c) >= 5
                                        && (c2.resolvingLink() == null || c2.resolvingLink().source() != c2.source()));
                            }
                        })
                        .resolve(ctx -> {
                            var monsters = deck(ctx, c -> prophecyTarget(ctx, c));
                            if (monsters.isEmpty() || !freeZone(ctx)) return;
                            CardInstance c = ctx.selectRevealed("ygocraft.select.special_summon", monsters, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()).specialSummons("summon"));

        // Strength of Prophecy — shuffle 1 "Spellbook" Spell from GY: Level +1, ATK +500
        r.register(SimpleScript.of(13002461L,
                on("power", EffectType.IGNITION).oncePerTurn()
                        .cost(Cost.choose("ygocraft.select.shuffle_into_deck", ctx -> grave(ctx, ReduScriptsB::bookSpell), 1,
                                (ctx, chosen) -> chosen.forEach(c -> { ctx.shuffleIntoDeckOf(c, ctx.controller()); })))
                        .target(new Targeting(1, 1, (ctx, c) -> faceUpSpellcaster(ctx, c) && ctx.level(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.targets().getFirst();
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.lowerLevelOnField(t, -1);
                            ctx.modifyStats(t, 500, 0);
                        }).build()));

        // Charioteer of Prophecy — discard 1 "Spellbook" Spell: recover a Spellcaster
        r.register(SimpleScript.of(49191560L,
                on("recover", EffectType.IGNITION).oncePerTurn()
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> hand(ctx, ReduScriptsB::bookSpell), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .target(new Targeting(1, 1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && spellcaster(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.targets().getFirst();
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }).build()));

        // High Priestess of Prophecy
        r.register(SimpleScript.of(86585274L,
                on("summon", EffectType.IGNITION).fromHand()
                        .condition(ctx -> freeZone(ctx) && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_ATTACK))
                        .cost(Cost.choose("ygocraft.select.reveal_cost", ctx -> hand(ctx, ReduScriptsB::bookSpell), 3,
                                (ctx, chosen) -> chosen.forEach(ctx::reveal)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND) ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }).build(),
                on("destroy", EffectType.IGNITION).oncePerTurn()
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> {
                            var all = new ArrayList<>(hand(ctx, ReduScriptsB::bookSpell));
                            if (ctx.canBanishFromGraveyard()) all.addAll(grave(ctx, ReduScriptsB::bookSpell));
                            return all;
                        }, 1, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .target(new Targeting(1, 1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.targets().getFirst();
                            if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }).build())
                .specialSummons("summon")
                .destroysTargets("destroy")
                .destroysSpellTraps("destroy", ctx -> ctx.targets().stream().anyMatch(c -> c != null && c.zone() != ZoneType.MONSTER_ZONE))
                .threatensMonsters("destroy", EffectParts.MonsterThreat.TARGETED_MONSTER));

        // Hierophant of Prophecy — detach: destroy up to (# "Spellbook" Spells in GY) opposing Spells/Traps
        r.register(SimpleScript.of(92918648L,
                on("destroy", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> !grave(ctx, ReduScriptsB::bookSpell).isEmpty() && !theirSpellTraps(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            var theirs = theirSpellTraps(ctx);
                            int max = Math.min(theirs.size(), grave(ctx, ReduScriptsB::bookSpell).size());
                            if (max == 0) return;
                            ctx.destroyAll(ctx.select(ctx.controller(), "ygocraft.select.destroy", theirs, 1, max));
                        }).build())
                .destroysSpellTraps("destroy", ctx -> true));

        // Spellbook of Secrets
        r.register(SimpleScript.of(89739383L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                        .condition(ctx -> !deck(ctx, ReduScriptsB::secretTarget).isEmpty())
                        .resolve(ctx -> search(ctx, ReduScriptsB::secretTarget)).build()));

        // Spellbook of Power
        r.register(SimpleScript.of(25123082L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                        .target(new Targeting(1, 1, (ctx, c) -> faceUpSpellcaster(ctx, c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.targets().getFirst();
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.modifyStatsUntil(t, 1000, 0, EffectContext.Until.END_OF_TURN);
                            int uid = t.uid, life = t.incarnation();
                            ctx.watchEvents(ctx.state().turnNumber(), (c2, e) -> {
                                CardInstance m = c2.state().card(uid);
                                if (m != null && m.incarnation() == life && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                                        && c2.destroyedByBattleThisTurn(m).stream().anyMatch(v -> v.uid == d.uid() && v.owner != c2.controller()))
                                    c2.applyOutsideChain(c3 -> {
                                        var found = deck(c3, ReduScriptsB::bookSpell);
                                        if (found.isEmpty()) return;
                                        var picked = c3.selectRevealed("ygocraft.select.add_to_hand", found, 0, 1);
                                        if (picked.isEmpty()) return;
                                        c3.returnToHand(picked.getFirst());
                                        c3.shuffleDeck(c3.controller());
                                    });
                                return false;   // « each time »
                            });
                        }).build()));

        // Spellbook of Life
        r.register(SimpleScript.of(52628687L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                        .condition(ctx -> freeZone(ctx))
                        .cost(Cost.chooseSet("ygocraft.select.spellbook_life", ctx -> {
                                    var all = new ArrayList<>(hand(ctx, c -> bookSpell(c) && c != ctx.source()));
                                    if (ctx.canBanishFromGraveyard()) all.addAll(grave(ctx, c -> spellcaster(ctx, c)));
                                    return all;
                                }, 2,
                                ctx -> !hand(ctx, c -> bookSpell(c) && c != ctx.source()).isEmpty() && ctx.canBanishFromGraveyard()
                                        && grave(ctx, c -> spellcaster(ctx, c)).size() >= 2
                                        && grave(ctx, c -> spellcaster(ctx, c) && revivable(ctx, c)).size() >= 1,
                                (ctx, chosen) -> chosen.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).count() == 1
                                        // a legal target must remain once the other monster is banished
                                        && grave(ctx, c -> spellcaster(ctx, c) && revivable(ctx, c) && !chosen.contains(c)).size() >= 1,
                                (ctx, chosen) -> chosen.forEach(c -> {
                                    if (c.zone() == ZoneType.HAND) ctx.reveal(c);
                                    else {
                                        ctx.setCostValue(c.data.monster().isXyz() ? 0 : c.data.monster().level());
                                        ctx.banish(c);
                                    }
                                })))
                        .target(new Targeting(1, 1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && spellcaster(ctx, c) && revivable(ctx, c), null, true, null))
                        .resolve(ctx -> {
                            CardInstance t = ctx.targets().getFirst();
                            if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.equippedLevelBonus(ctx.source(), ctx.costValue());
                        }).build()).specialSummons("activate"));

        // Spellbook of Wisdom — two quick-play modes
        r.register(SimpleScript.of(88616795L,
                wisdom("wise_spells", RestrictionKind.UNAFFECTED_BY_SPELLS),
                wisdom("wise_traps", RestrictionKind.UNAFFECTED_BY_TRAPS_AURA)));

        // Prophecy Destroyer
        r.register(SimpleScript.of(56174248L,
                on("grave_summon", EffectType.IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && freeZone(ctx)
                                && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_ATTACK))
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> ctx.canBanishFromGraveyard() ? grave(ctx, ReduScriptsB::bookSpell) : List.of(), 3,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }).build()).specialSummons("grave_summon"));

        // Spellbook Library of the Crescent
        r.register(SimpleScript.of(40230018L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                        .condition(ctx -> grave(ctx, ReduScriptsB::bookSpell).isEmpty()
                                && deck(ctx, ReduScriptsB::bookSpell).stream().map(c -> c.data.name()).distinct().count() >= 3
                                && ctx.activationsThisTurn().stream().noneMatch(a -> a.card() && a.player() == ctx.controller()
                                && ctx.state().card(a.uid()) != null && ctx.state().card(a.uid()) != ctx.source()
                                && ctx.state().card(a.uid()).data.isSpell() && !book(ctx.state().card(a.uid()))))
                        .cost(Cost.of(EffectParts.Condition.ALWAYS, ctx -> {
                            int me = ctx.controller();
                            ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED,
                                    (c2, c) -> c.controller() == me && c.data.isSpell() && !book(c));
                        }))
                        .resolve(ctx -> {
                            List<CardInstance> three = new ArrayList<>();
                            for (int i = 0; i < 3; i++) {
                                var rest = deck(ctx, c -> bookSpell(c) && three.stream().noneMatch(x -> x.data.name().equals(c.data.name())));
                                if (rest.isEmpty()) return;
                                three.add(ctx.selectRevealed("ygocraft.select.library_reveal", rest, 1, 1).getFirst());
                            }
                            ctx.returnToHand(three.get(ctx.randomIndex(3)));
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Alchemic Magician
        r.register(SimpleScript.of(65301952L,
                on("atk", EffectType.CONTINUOUS).scalingAura((ctx, c) -> c == ctx.source(),
                        ctx -> 200 * grave(ctx, c -> c.data.isSpell()).size(), ctx -> 0).build(),
                on("set", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.MONSTER_ZONE)
                        .condition(ctx -> !deck(ctx, c -> c.data.isSpell()).isEmpty())
                        .cost(Cost.sending(Cost.chooseSet("ygocraft.select.alchemic_cost", ctx -> {
                                    var all = new ArrayList<>(ctx.source().overlayUnits());
                                    all.addAll(hand(ctx, c -> true));
                                    return all;
                                }, 2,
                                ctx -> !ctx.source().overlayUnits().isEmpty() && !hand(ctx, c -> true).isEmpty(),
                                (ctx, chosen) -> chosen.stream().filter(c -> c.zone() == ZoneType.OVERLAY).count() == 1,
                                (ctx, chosen) -> chosen.forEach(c -> {
                                    if (c.zone() == ZoneType.OVERLAY) ctx.detachMaterial(c);
                                    else ctx.sendToGraveyard(c);
                                }))))
                        .resolve(ctx -> {
                            var spells = deck(ctx, c -> c.data.isSpell());
                            if (spells.isEmpty()) return;
                            ctx.setFromHand(ctx.select(ctx.controller(), "ygocraft.select.set_from_deck", spells, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Number 16: Shock Master
        r.register(SimpleScript.of(54719828L,
                on("declare", EffectType.IGNITION).oncePerTurn()
                        .cost(Cost.declaring(Cost.detach(1), "ygocraft.select.declare_type_card",
                                ctx -> List.of("ygocraft.option.card_monster", "ygocraft.option.card_spell", "ygocraft.option.card_trap")))
                        .resolve(ctx -> {
                            int kind = ctx.costValue();
                            int last = ctx.state().turnNumber() + 1;   // until the end of the opponent's next turn
                            if (kind == 0) ctx.restrictUntilEndOfTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, (c2, c) -> true, last);
                            else ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_ACTIVATED,
                                    (c2, c) -> kind == 1 ? c.data.isSpell() : c.data.isTrap(), last);
                        }).build()));

        // Eco, Mystical Spirit of the Forest
        r.register(SimpleScript.of(4192696L,
                on("revenge", EffectType.TRIGGER).fromHand().optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> burnt(ctx, e) > 0)
                        .condition(ctx -> freeZone(ctx) && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_ATTACK))
                        .cost(Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.setCostValue(
                                ctx.recentEvents().stream().mapToInt(e -> burnt(ctx, e)).sum())))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.HAND
                                    || !ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                            ctx.then();
                            ctx.inflictDamage(ctx.opponent(), ctx.costValue());
                            ctx.preventEffectDamageThisTurn(0);
                            ctx.preventEffectDamageThisTurn(1);
                        }).build())
                .specialSummons("revenge").inflictsDamage("revenge", DamageThreat.OPPONENT));

        // Fairy King Albverdich
        r.register(SimpleScript.of(28290705L,
                on("weaken", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.state().monstersOnField().stream().anyMatch(c -> notEarth(ctx, c)))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.state().monstersOnField().stream().filter(c -> notEarth(ctx, c))
                                .forEach(c -> ctx.modifyStats(c, -500, -500))).build()));

        // Catapult Zone — the replacement itself is applied by the engine (battle destruction)
        r.register(SimpleScript.of(14289852L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("shield", EffectType.CONTINUOUS).restriction(RestrictionKind.SEND_FROM_DECK_INSTEAD_IN_BATTLE,
                        (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.ROCK).build()));

        // Generation Force
        r.register(SimpleScript.of(87890143L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(c -> c.isFaceUp() && c.data.monster().isXyz())
                                && !deck(ctx, c -> Filters.isArchetype(c, "Xyz")).isEmpty())
                        .resolve(ctx -> search(ctx, c -> Filters.isArchetype(c, "Xyz"))).build()));

        // Impenetrable Attack — two modes
        r.register(SimpleScript.of(86778566L,
                on("wall_monster", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().phase() == Phase.BATTLE)
                        .target(new Targeting(1, 1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> {
                            CardInstance t = ctx.targets().getFirst();
                            if (!ctx.isStillValidTarget(t)) return;
                            int uid = t.uid, life = t.incarnation(), turn = ctx.state().turnNumber();
                            EffectParts.CardFilter f = (c2, c) -> c.uid == uid && c.incarnation() == life
                                    && c2.state().phase() == Phase.BATTLE && c2.state().turnNumber() == turn;
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, f);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, f);
                        }).build(),
                on("wall_damage", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().phase() == Phase.BATTLE)
                        .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE,
                                (c2, c) -> c2.state().phase() == Phase.BATTLE)).build()));
    }

    private static boolean prophecyTarget(EffectContext ctx, CardInstance c) {
        return spellcaster(ctx, c) && ctx.level(c) >= 5 && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK)
                && (ctx.attribute(c) == com.ygocraft.engine.card.Attribute.LIGHT || ctx.attribute(c) == com.ygocraft.engine.card.Attribute.DARK);
    }

    private static boolean revivable(EffectContext ctx, CardInstance c) { return ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK); }

    private static boolean secretTarget(CardInstance c) { return book(c) && !c.data.name().equals("Spellbook of Secrets"); }

    private static List<CardInstance> theirSpellTraps(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).spellTraps().stream().filter(c -> c.zone().isOnField()).toList();
    }

    private static boolean notEarth(EffectContext ctx, CardInstance c) {
        return c.isFaceUp() && !ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.EARTH);
    }

    /** Effect damage taken by this card's controller from an opposing card (0 for any other event). */
    private static int burnt(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.EffectDamage d) || d.player() != ctx.controller()) return 0;
        CardInstance src = ctx.state().card(d.sourceUid());
        return src != null && src.controller() != ctx.controller() ? d.amount() : 0;
    }

    private static EffectDefinition wisdom(String key, RestrictionKind kind) {
        return on(key, EffectType.CARD_ACTIVATION)
                .target(new Targeting(1, 1, ReduScriptsB::faceUpSpellcaster))
                .resolve(ctx -> {
                    CardInstance t = ctx.targets().getFirst();
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int uid = t.uid, life = t.incarnation();
                    ctx.restrictThisTurn(kind, (c2, c) -> c.uid == uid && c.incarnation() == life && c.isFaceUp());
                }).build();
    }
}
