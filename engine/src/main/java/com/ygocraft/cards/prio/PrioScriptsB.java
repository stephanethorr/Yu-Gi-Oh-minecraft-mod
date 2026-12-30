package com.ygocraft.cards.prio;

import com.ygocraft.cards.rds.RdsScriptsE;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.NoMaterials;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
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
import java.util.stream.IntStream;

/** Lot B (Primal Origin et produits) : Sylvan, Ghostrick, Phonon, Uranus, Re-Cover, Night Express… */
final class PrioScriptsB {
    private PrioScriptsB() {}

    static void register(CardScriptRegistry r) {
        sylvan(r);
        ghostrick(r);
        others(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }

    private static List<CardInstance> mine(EffectContext ctx, ZoneType zone) {
        var ps = ctx.state().player(ctx.controller());
        return switch (zone) {
            case DECK -> ps.deck();
            case GRAVEYARD -> ps.graveyard();
            case HAND -> ps.hand();
            default -> ps.monsters();
        };
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }
    private static boolean plant(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT; }
    private static boolean sylvanCard(CardInstance c) { return Filters.isArchetype(c, "Sylvan"); }
    private static boolean ghostrickCard(CardInstance c) { return Filters.isArchetype(c, "Ghostrick"); }
    private static boolean hasDeck(EffectContext ctx) { return !mine(ctx, ZoneType.DECK).isEmpty(); }

    private static List<String> numbers(int from, int to) {
        return IntStream.rangeClosed(from, to).mapToObj(i -> "ygocraft.option.number_" + i).toList();
    }

    // ------------------------------------------------------------------ Sylvan

    /** « excavate the top card of your Deck, and if it is a Plant monster, send it to the GY. Otherwise, place it on the bottom » */
    private static void excavateOne(EffectContext ctx) {
        if (!hasDeck(ctx)) return;
        CardInstance c = ctx.excavate(ctx.controller(), 1).getFirst();
        if (plant(ctx, c)) ctx.sendToGraveyard(c);
        else ctx.sendToDeckBottom(c);
    }

    /** « excavated from the Deck and sent to the GY by a card effect » */
    private static EffectDefinition.Builder bloom() {
        return on("sylvan_reward", EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.DECK
                        && ctx.excavatedAndSent(ctx.source()));
    }

    /** Excave {@code n} cartes (ordre du dessous choisi avant de montrer) : Plantes au Cimetière, puis {@code between}, puis le reste dessous. */
    private static void excavate(EffectContext ctx, int n, java.util.function.IntConsumer between) {
        List<CardInstance> seen = mine(ctx, ZoneType.DECK).stream().limit(n).toList();
        List<CardInstance> sinks = seen.stream().filter(c -> plant(ctx, c)).toList();
        List<CardInstance> rest = seen.stream().filter(c -> !sinks.contains(c)).toList();
        if (rest.size() > 1) rest = ctx.select("ygocraft.select.order_bottom", rest, rest.size(), rest.size());
        ctx.excavate(ctx.controller(), n);
        sinks.forEach(ctx::sendToGraveyard);
        between.accept((int) sinks.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).count());
        rest.forEach(ctx::sendToDeckBottom);
    }

    private static List<CardInstance> fieldCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source()).toList();
    }

    /** Plantes que le coût d'Orea peut envoyer : main ou face recto, Niveau 1 ou plus, pas plus grand que le Deck. */
    private static List<CardInstance> orbPlants(EffectContext ctx) {
        int deck = mine(ctx, ZoneType.DECK).size();
        var out = new ArrayList<>(mine(ctx, ZoneType.HAND).stream().filter(c -> plant(ctx, c)).toList());
        mine(ctx, ZoneType.MONSTER_ZONE).stream().filter(c -> c.isFaceUp() && !c.isToken() && plant(ctx, c)).forEach(out::add);
        return out.stream().filter(c -> ctx.level(c) >= 1 && ctx.level(c) <= deck).toList();
    }

    private static void sylvan(CardScriptRegistry r) {
        // Sylvan Lotuswain
        add(r, 73136204L,
                on("lotus", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && opponentCards(ctx) > 0 && mine(ctx, ZoneType.DECK).size() >= opponentCards(ctx))
                        .resolve(ctx -> {
                            int n = opponentCards(ctx);
                            if (n > 0 && mine(ctx, ZoneType.DECK).size() >= n) excavate(ctx, n, sent -> { });
                        }),
                bloom().target(Targeting.upTo(5, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c != ctx.source() && sylvanCard(c) && !c.data.name().equals(ctx.source().data.name())))
                        .resolve(ctx -> {
                            List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            if (back.size() > 1) back = ctx.select("ygocraft.select.order_bottom", back, back.size(), back.size());
                            back.forEach(ctx::sendToDeckBottom);
                        }));

        // Sylvan Sagequoia
        add(r, 10530913L,
                on("sageq_hand", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.GRAVEYARD
                                && sylvanCard(ctx.state().card(m.uid())) && ctx.state().card(m.uid()).data.isMonster())
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                on("sageq_dig", EffectType.IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()) && hasDeck(ctx))
                        .resolve(PrioScriptsB::excavateOne),
                bloom().target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && sylvanCard(c) && (c.data.isSpell() || c.data.isTrap())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Orea, the Sylvan High Arbiter
        add(r, 95239444L,
                on("orea_look", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !orbPlants(ctx).isEmpty())
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", PrioScriptsB::orbPlants, 1, (ctx, chosen) -> {
                            ctx.setCardCounter(ctx.source(), "orea_level", ctx.level(chosen.getFirst()));
                            ctx.sendToGraveyard(chosen.getFirst());
                        })))
                        .resolve(ctx -> {
                            int n = ctx.cardCounter(ctx.source(), "orea_level");
                            if (n < 1 || mine(ctx, ZoneType.DECK).size() < n) return;
                            List<CardInstance> top = List.copyOf(mine(ctx, ZoneType.DECK).subList(0, n));
                            ctx.reorderDeckTop(ctx.controller(), ctx.select("ygocraft.select.order_top", top, n, n));
                        }),
                on("orea_return", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && hasDeck(ctx) && !fieldCards(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            int limit = Math.min(3, mine(ctx, ZoneType.DECK).size());
                            if (limit == 0) return;
                            int n = limit == 1 ? 1 : 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.excavate_count", numbers(1, limit));
                            excavate(ctx, n, sent -> {
                                List<CardInstance> field = fieldCards(ctx);
                                if (sent == 0 || field.isEmpty()) return;
                                ctx.select("ygocraft.select.return_to_hand", field, 1, Math.min(sent, field.size())).forEach(ctx::returnToHand);
                            });
                        }));

        // Sylvan Charity
        add(r, 82016179L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                        .condition(ctx -> mine(ctx, ZoneType.DECK).size() >= 3)
                        .resolve(ctx -> {
                            ctx.draw(ctx.controller(), 3);
                            List<CardInstance> hand = List.copyOf(mine(ctx, ZoneType.HAND));
                            if (hand.isEmpty()) return;
                            List<CardInstance> sylvans = hand.stream().filter(PrioScriptsB::sylvanCard).toList();
                            List<CardInstance> back;
                            if (!sylvans.isEmpty() && hand.size() > 1) {
                                CardInstance first = ctx.select("ygocraft.select.reveal_sylvan", sylvans, 1, 1).getFirst();
                                CardInstance second = ctx.select("ygocraft.select.reveal", hand.stream().filter(c -> c != first).toList(), 1, 1).getFirst();
                                back = List.of(first, second);
                            } else back = hand;
                            if (back.size() > 1) back = ctx.select("ygocraft.select.order_top", back, back.size(), back.size());
                            back.forEach(ctx::reveal);
                            for (int i = back.size() - 1; i >= 0; i--) ctx.sendToDeckTop(back.get(i));
                        }));

        // Sylvan Waterslide
        add(r, 49838105L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("slide", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> faceUpCard(ctx) && opponentDirectAttack(ctx, e))
                        .condition(ctx -> faceUpCard(ctx) && hasDeck(ctx))
                        .resolve(ctx -> { if (faceUpCard(ctx)) excavateOne(ctx); }),
                on("slide_draw", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUpCard(ctx) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.DRAW
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.normalDrawPending())
                        .condition(ctx -> faceUpCard(ctx) && hasDeck(ctx) && ctx.normalDrawPending())
                        .cost(Cost.of(EffectContext::normalDrawPending, EffectContext::skipNormalDraw))
                        .resolve(ctx -> {
                            if (!faceUpCard(ctx) || !hasDeck(ctx)) return;
                            CardInstance c = ctx.excavate(ctx.controller(), 1).getFirst();
                            if (plant(ctx, c)) ctx.sendToGraveyard(c);
                            else ctx.returnToHand(c);
                        }));

        // Sylvan Princessprout
        add(r, 20579538L,
                on("sprout_tribute", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && hasDeck(ctx))
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            if (!hasDeck(ctx)) return;
                            CardInstance c = ctx.excavate(ctx.controller(), 1).getFirst();
                            ctx.sendToGraveyard(c);
                            if (c.zone() != ZoneType.GRAVEYARD) return;
                            List<CardInstance> sprouts = mine(ctx, ZoneType.GRAVEYARD).stream()
                                    .filter(x -> x.data.isMonster() && x.data.name().toLowerCase(java.util.Locale.ROOT).contains("sprout")).toList();
                            if (sprouts.isEmpty() || ctx.chooseOption(ctx.controller(), "ygocraft.select.sprout_top",
                                    List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) return;
                            ctx.sendToDeckTop(ctx.select("ygocraft.select.top_of_deck", sprouts, 1, 1).getFirst());
                        }),
                bloom().hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.declaring("ygocraft.select.level", ctx -> numbers(1, 8)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.GRAVEYARD || !room(ctx) || !ctx.canBeSpecialSummoned(self)) return;
                            if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) setLevel(ctx, self, ctx.costValue() + 1);
                        }));
    }

    private static int opponentCards(EffectContext ctx) {
        return (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).count();
    }

    private static void setLevel(EffectContext ctx, CardInstance c, int level) {
        ctx.setCardCounter(c, EffectContext.LEVEL_COUNTER, ctx.cardCounter(c, EffectContext.LEVEL_COUNTER) + level - ctx.level(c));
    }

    private static boolean faceUpCard(EffectContext ctx) { return ctx.source().zone().isOnField() && ctx.source().isFaceUp(); }

    private static boolean opponentDirectAttack(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.AttackDeclared a && a.targetUid() == Action.DeclareAttack.DIRECT
                && ctx.state().card(a.attackerUid()).controller() == ctx.opponent();
    }

    // ------------------------------------------------------------------ Ghostrick

    private static EffectDefinition.Builder needsGhostrick() {
        return rule("needs", RestrictionKind.NORMAL_SUMMON_REQUIRES, (ctx, c) -> mine(ctx, ZoneType.MONSTER_ZONE).stream()
                .anyMatch(m -> m.isFaceUp() && ghostrickCard(m)));
    }

    private static EffectDefinition.Builder hide() {
        return on("hide", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.faceDownAllowed())
                .resolve(ctx -> { if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); });
    }

    private static boolean flippedUp(EffectContext ctx, DuelEvent e) {
        if (e instanceof DuelEvent.Summoned s) return s.uid() == ctx.source().uid && s.type() == SummonType.FLIP;
        return e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                && p.position().isFaceUp();
    }

    private static boolean ghostrickOnField(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> up(c) && ghostrickCard(c));
    }

    /** Ghostrick Doll, à l'End Phase : tout retourner face verso, puis éventuellement Invoquer un « Ghostrick » du Deck. */
    private static void dollEndPhase(EffectContext ctx) {
        List<CardInstance> turned = ctx.state().allCards().stream().filter(ctx::canBeTurnedFaceDown).toList();
        int n = turned.size();
        if (n == 0) return;
        List<CardInstance> found = !room(ctx) ? List.of() : mine(ctx, ZoneType.DECK).stream().filter(c -> c.data.isMonster()
                && ghostrickCard(c) && ctx.levelAtMost(c, n) && ctx.canBeSpecialSummoned(c)).toList();
        CardInstance pick = found.isEmpty() || ctx.chooseOption(ctx.controller(), "ygocraft.select.ghostrick_summon",   // avant de modifier
                List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0 ? null
                : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
        turned.forEach(c -> ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE));
        if (pick == null) return;
        ctx.specialSummon(pick, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
        ctx.shuffleDeck(ctx.controller());
    }

    private static int ghostrickAtk(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> up(c) && ghostrickCard(c)).mapToInt(ctx::effectiveAtk).sum();
    }

    private static void ghostrick(CardScriptRegistry r) {
        // Ghostrick Doll
        add(r, 46925518L, needsGhostrick(), hide(),
                on("doll", EffectType.TRIGGER).allowedInDamageStep()
                        .when(PrioScriptsB::flippedUp)
                        .resolve(ctx -> ctx.atEndPhase(hook -> hook.applyOutsideChain(PrioScriptsB::dollEndPhase))));

        // Ghostrick Warwolf
        add(r, 72913666L, needsGhostrick(), hide(),
                on("wolf_burn", EffectType.TRIGGER).hardOncePerTurn().allowedInDamageStep()
                        .inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .when(PrioScriptsB::flippedUp)
                        .resolve(ctx -> {
                            int set = (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && !c.isFaceUp()).count();
                            if (set > 0) ctx.inflictDamage(ctx.opponent(), 100 * set);
                        }));

        // Ghostrick Socuteboss
        add(r, 32224143L,
                rule("boss", RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> c == ctx.source() && mine(ctx, ZoneType.MONSTER_ZONE).stream()
                        .anyMatch(m -> m != c && m.isFaceUp() && ghostrickCard(m))),
                on("boss_smash", EffectType.IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && ctx.effectiveAtk(c) <= ghostrickAtk(ctx)))
                        .threatensMonsters().destroysTargets()
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int seq = t.sequence(), side = t.controller(), me = ctx.controller();
                            ctx.destroy(t);
                            int code = seq < 5 ? 5 * side + seq : 20 + (side == 0 ? seq - 5 : 6 - seq);   // zones Extra : partagées
                            if (t.zone() != ZoneType.MONSTER_ZONE)
                                ctx.blockMonsterZonesWhile(ctx.source(), List.of(code),
                                        s -> s.player(me).monsters().stream().anyMatch(m -> m.isFaceUp() && ghostrickCard(m)));
                        }));

        // Ghostrick Parade
        add(r, 29400787L,
                on("activate", EffectType.CARD_ACTIVATION),
                rule("shy", RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp()),
                rule("harmless", RestrictionKind.OPPONENT_TAKES_NO_DAMAGE, (ctx, c) -> false),
                on("march", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> faceUpCard(ctx) && opponentDirectAttack(ctx, e))
                        .condition(ctx -> faceUpCard(ctx) && mine(ctx, ZoneType.DECK).stream().anyMatch(PrioScriptsB::ghostrickCard))
                        .resolve(ctx -> {
                            var found = mine(ctx, ZoneType.DECK).stream().filter(PrioScriptsB::ghostrickCard).toList();
                            if (!faceUpCard(ctx) || found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Ghostrick Night
        add(r, 85827713L,
                on("activate", EffectType.CARD_ACTIVATION),
                rule("noflip", RestrictionKind.NO_FLIP_SUMMON, (ctx, c) -> c.controller() == ctx.opponent() && ghostrickOnField(ctx)),
                on("night_dark", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance me = ctx.source();
                            return e instanceof DuelEvent.CardDestroyed d && d.uid() == me.uid && me.zone() == ZoneType.GRAVEYARD
                                    && me.owner == ctx.controller() && ctx.destroyedBy(me) == ctx.opponent()
                                    && ctx.controllerWhenItLeftTheField(me) != ctx.opponent();
                        })
                        .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() != c2.controller())));
    }

    // ------------------------------------------------------------------ Autres

    private static boolean sanctuary(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp()
                && Filters.hasName(c, "The Sanctuary in the Sky"));      // annulée, elle reste « sur le Terrain »
    }

    private static boolean agent(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "The Agent"); }

    private static boolean gearTarget(CardInstance c) {
        return c.data.isMonster() && c.data.monster().race() == MonsterRace.MACHINE && c.data.monster().attribute() == Attribute.EARTH
                && (c.data.monster().atk() == 500 || c.data.monster().def() == 500) && !c.data.name().equals("Ancient Gear Box");
    }

    private static boolean evo(CardInstance c, String family) { return c.data.isMonster() && Filters.isArchetype(c, family); }

    private static List<CardInstance> evolzars(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().isXyz() && Filters.isArchetype(c, "Evolzar")
                        && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static void others(CardScriptRegistry r) {
        // Phonon Pulse Dragon
        add(r, 67556500L,
                rule("once", RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME, (ctx, c) -> false),
                on("pulse", EffectType.TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                        .cost(Cost.declaringEncoded("ygocraft.select.level",
                                ctx -> IntStream.rangeClosed(1, 3).filter(i -> i != ctx.level(ctx.source())).mapToObj(i -> "ygocraft.option.number_" + i).toList(),
                                (ctx, index) -> IntStream.rangeClosed(1, 3).filter(i -> i != ctx.level(ctx.source())).skip(index).findFirst().orElse(1)))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (up(me)) setLevel(ctx, me, ctx.costValue());
                            int uid = me.uid, life = me.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NO_SPECIAL_SUMMON_EXCEPT_SYNCHRO_USING,
                                    (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }));

        // The Agent of Entropy - Uranus
        add(r, 97750534L,
                on("procedure", EffectType.CONTINUOUS).procedure(new SummonProcedure(new NoMaterials(PrioScriptsB::sanctuary), true, 0, null, false, false)),
                on("entropy", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && mine(ctx, ZoneType.DECK).stream().anyMatch(PrioScriptsB::agent))
                        .resolve(ctx -> {
                            var found = mine(ctx, ZoneType.DECK).stream().filter(PrioScriptsB::agent).toList();
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
                            ctx.sendToGraveyard(c);
                            ctx.shuffleDeck(ctx.controller());
                            if (c.zone() == ZoneType.GRAVEYARD && up(ctx.source())) setLevel(ctx, ctx.source(), c.data.monster().level());
                        }));

        // Ancient Gear Box
        add(r, 60953949L,
                on("box", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.HAND
                                && (m.from() == ZoneType.DECK || m.from() == ZoneType.GRAVEYARD))
                        .condition(ctx -> mine(ctx, ZoneType.DECK).stream().anyMatch(PrioScriptsB::gearTarget))
                        .resolve(ctx -> {
                            var found = mine(ctx, ZoneType.DECK).stream().filter(PrioScriptsB::gearTarget).toList();
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Re-Cover
        add(r, 58695102L,
                on("grave_cover", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                                && ctx.state().player(ctx.opponent()).extraDeck().size() - ctx.state().player(ctx.controller()).extraDeck().size() >= 5)
                        .cost(Cost.payLp(2000))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.GRAVEYARD && room(ctx)
                                    && ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.banishWhenItLeaves(self);
                        }));

        // Rose Archer
        add(r, 51852507L,
                on("arrow", EffectType.QUICK).fromHand().allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.respondingTo() != null
                                && ctx.respondingTo().effect().type() == EffectType.CARD_ACTIVATION
                                && ctx.respondingTo().source().data.isTrap() && ctx.respondingTo().controller() == ctx.opponent()
                                && mine(ctx, ZoneType.MONSTER_ZONE).stream().anyMatch(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.PLANT))
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())));

        // Evo-Singularity
        add(r, 74100225L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> !evolzars(ctx).isEmpty())
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                        && (evo(c, "Evoltile") || evo(c, "Evolsaur")))
                                .withSetRule((ctx, s) -> s.size() == 2 && s.stream().anyMatch(c -> evo(c, "Evoltile"))
                                        && s.stream().anyMatch(c -> evo(c, "Evolsaur"))))
                        .resolve(ctx -> {
                            var found = evolzars(ctx);
                            if (found.isEmpty()) return;
                            CardInstance xyz = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (!ctx.specialSummonFromExtra(xyz, ctx.choosePosition(xyz))) return;
                            ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(c -> ctx.attachMaterial(c, xyz));
                        }));

        // Night Express Knight
        r.register(SimpleScript.of(51126152L,
                rule("no_deck", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_DECK, (ctx, c) -> false).build(),
                rule("free", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> c == ctx.source()).build(),
                RdsScriptsE.originalStatsSetBySummon("weakened",
                        ctx -> ctx.cardCounter(ctx.source(), DuelEngine.NO_TRIBUTE_KEY) > 0, ctx -> 0, null)));
        // Phantom King Hydride
        r.register(SimpleScript.of(6901008L, rule("either", RestrictionKind.MAY_BE_NON_TUNER, (ctx, c) -> false).build()));
    }
}
