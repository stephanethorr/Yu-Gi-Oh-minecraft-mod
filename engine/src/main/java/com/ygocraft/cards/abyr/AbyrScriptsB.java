package com.ygocraft.cards.abyr;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.cards.redu.ReduScriptsC;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Abyss Rising, lot B : Prophétie / « Spellbook », Madolche et cartes diverses (+ Chachaka Archer, ZTIN). */
final class AbyrScriptsB {
    private AbyrScriptsB() {}

    static void register(CardScriptRegistry r) {
        prophecy(r);
        spellbooks(r);
        madolche(r);
        others(r);
    }

    // ------------------------------------------------------------------ Prophétie

    private static void prophecy(CardScriptRegistry r) {
        // Stoic of Prophecy (obligatoire)
        r.register(SimpleScript.of(54359696L, on("search", EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && sentToGrave(ctx, e))
                .resolve(ctx -> search(ctx, deck(ctx, c -> c.data.isMonster() && Filters.isArchetype(c, "Prophecy")
                        && ctx.level(c) == 3))).build()));

        // Hermit of Prophecy
        r.register(SimpleScript.of(90743290L, afterEachSpellbook(ctx -> {
            CardInstance self = ctx.source();
            if (!up(self)) return;
            ctx.setCardCounter(self, EffectContext.LEVEL_COUNTER, ctx.cardCounter(self, EffectContext.LEVEL_COUNTER) + 2);
            ctx.modifyStats(self, 300, 0);
        })));

        // Justice of Prophecy
        r.register(SimpleScript.of(26732909L, on("justice", EffectType.TRIGGER).optional().hardOncePerTurn()
                .when((ctx, e) -> endPhase(e) && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                .condition(ctx -> ctx.canBanish() && !justiceMonsters(ctx).isEmpty() && !deck(ctx, AbyrScriptsB::bookSpell).isEmpty()
                        && ctx.activationsThisTurn().stream().anyMatch(a -> a.card() && !a.negated()
                                && a.player() == ctx.controller() && a.data().isSpell() && a.data().name().contains("Spellbook")))
                .cost(Cost.banishing(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    var monsters = justiceMonsters(ctx);
                    var spells = deck(ctx, AbyrScriptsB::bookSpell);
                    if (monsters.isEmpty() || spells.isEmpty()) return;
                    CardInstance m = ctx.selectRevealed("ygocraft.select.add_to_hand", monsters, 1, 1).getFirst();
                    CardInstance s = ctx.selectRevealed("ygocraft.select.add_to_hand", spells, 1, 1).getFirst();
                    ctx.returnToHand(m);
                    ctx.returnToHand(s);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Emperor of Prophecy
        r.register(SimpleScript.of(53136004L, on("take", EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.source().attacksThisTurn() == 0 && ctx.controlCanChange()
                        && ctx.canBanish() && ctx.canBanishFromGraveyard())
                .cost(Cost.chooseSet("ygocraft.select.banish_cost", ctx -> {
                            var all = new ArrayList<>(emperorFodder(ctx));
                            all.addAll(grave(ctx, AbyrScriptsB::book));
                            return all;
                        }, 2,
                        ctx -> !emperorFodder(ctx).isEmpty() && !grave(ctx, AbyrScriptsB::book).isEmpty(),
                        (ctx, chosen) -> chosen.stream().filter(c -> c.zone() == ZoneType.GRAVEYARD).count() == 1,
                        (ctx, chosen) -> {
                            chosen.forEach(ctx::banish);
                            ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
                        }))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.takeControl(t, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Fool of Prophecy
        r.register(SimpleScript.of(63175639L,
                on("send", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !deck(ctx, AbyrScriptsB::bookSpell).isEmpty())
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCardCounter(ctx.source(), "eot:fool", ctx.state().turnNumber())))
                        .resolve(ctx -> {
                            var spells = deck(ctx, AbyrScriptsB::bookSpell);
                            if (spells.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", spells, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("evolve", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> endPhase(e) && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "eot:fool") == ctx.state().turnNumber())
                        .condition(ctx -> bookNames(ctx) >= 5 && ctx.state().player(ctx.controller()).roomForMonster(1)
                                && !darkCasters(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> { if (bookNames(ctx) >= 5) summonOne(ctx, darkCasters(ctx)); }).build()));

        // Reaper of Prophecy
        r.register(SimpleScript.of(9560338L, on("reap", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                .condition(ctx -> bookNames(ctx) >= 3)
                .resolve(ctx -> {
                    long names = bookNames(ctx);
                    if (names < 3) return;
                    // tous les choix avant la première modification
                    var spells = names >= 4 ? deck(ctx, AbyrScriptsB::bookSpell) : List.<CardInstance>of();
                    var spell = spells.isEmpty() ? null : ctx.selectRevealed("ygocraft.select.add_to_hand", spells, 1, 1).getFirst();
                    var casters = names >= 5 && ctx.state().player(ctx.controller()).roomForMonster(0) ? darkCasters(ctx) : List.<CardInstance>of();
                    var caster = casters.isEmpty() ? null : ctx.select("ygocraft.select.special_summon", casters, 1, 1).getFirst();
                    if (up(ctx.source())) ctx.modifyStats(ctx.source(), 600, 0);
                    if (spell != null) ctx.returnToHand(spell);
                    if (caster != null) ctx.specialSummon(caster, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                    if (spell != null || caster != null) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Empress of Prophecy
        r.register(SimpleScript.of(770365L,
                on("materials", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * ctx.state().player(ctx.controller())
                        .monsters().stream().mapToInt(ctx::overlayCount).sum(), ctx -> 0).build(),
                on("excavate", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).deck().size() >= 5)
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            ctx.shuffleDeck(ctx.controller());
                            ctx.andThen(c2 -> {
                                var top = c2.excavate(c2.controller(), 5);
                                if (top.size() < 5) return;
                                int books = (int) top.stream().filter(AbyrScriptsB::book).count();
                                c2.andThen(c3 -> {
                                    var monsters = c3.state().monstersOnField();
                                    if (books > 0 && !monsters.isEmpty())
                                        c3.destroyAll(c3.select("ygocraft.select.destroy", monsters, 1, Math.min(books, monsters.size())));
                                    c3.andThen(c4 -> {
                                        var deck = c4.state().player(c4.controller()).deck();
                                        var still = deck.stream().limit(5).filter(top::contains).toList();
                                        if (still.size() > 1)
                                            c4.reorderDeckTop(c4.controller(), c4.select("ygocraft.select.big_eye", still, still.size(), still.size()));
                                    });
                                });
                            });
                        }).build()));
    }

    // ------------------------------------------------------------------ « Spellbook »

    private static void spellbooks(CardScriptRegistry r) {
        // Spellbook of Eternity
        r.register(SimpleScript.of(61592395L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                        && bookSpell(c) && !Filters.hasName(c, "Spellbook of Eternity")))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Spellbook of Fate : 1, 2 ou 3 Magies bannies = 3 effets, 1 seule activation par tour (clés groupe#nom)
        r.register(SimpleScript.of(97997309L,
                fate("fate#bounce", 1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c != ctx.source()
                        && c.zone() != ZoneType.MONSTER_ZONE, ctx -> {
                    var set = fatePool(ctx, (x, c) -> !c.isFaceUp() && c.zone() != ZoneType.MONSTER_ZONE);
                    if (!set.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.return_to_hand", set, 1, 1).getFirst());
                }),
                fate("fate#flip", 2, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && canSwitch(ctx, c), ctx -> {
                    var monsters = ctx.state().monstersOnField().stream().filter(c -> canSwitch(ctx, c)).toList();
                    if (monsters.isEmpty()) return;
                    CardInstance t = ctx.select("ygocraft.select.change_position", monsters, 1, 1).getFirst();
                    BattlePosition to;
                    if (t.position() == BattlePosition.FACE_UP_ATTACK) to = BattlePosition.FACE_DOWN_DEFENSE;
                    else if (t.isToken() || t.isTrapMonster() || t.data.monster().isLink()) to = BattlePosition.FACE_UP_ATTACK;
                    else to = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.face_up_attack", "ygocraft.option.face_down_defense")) == 0
                            ? BattlePosition.FACE_UP_ATTACK : BattlePosition.FACE_DOWN_DEFENSE;
                    ctx.changePosition(t, to);
                }),
                fate("fate#banish", 3, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent(), ctx -> {
                    var theirs = fatePool(ctx, (x, c) -> c.controller() == x.opponent());
                    if (!theirs.isEmpty()) ctx.banish(ctx.select("ygocraft.select.banish", theirs, 1, 1).getFirst());
                })));

        // Spellbook Library of the Heliosphere
        r.register(SimpleScript.of(20822520L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> grave(ctx, AbyrScriptsB::bookSpell).size() >= 5 && ctx.state().player(ctx.controller()).deck().size() >= 2
                        && ctx.activationsThisTurn().stream().noneMatch(a -> a.card() && a.player() == ctx.controller()
                                && a.uid() != ctx.source().uid && a.data().isSpell() && !a.data().name().contains("Spellbook")))
                .cost(Cost.of(ctx -> true, ctx -> {
                    int me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED,
                            (c2, c) -> c.controller() == me && c.data.isSpell() && !book(c));
                }))
                .resolve(ctx -> {
                    ctx.excavate(ctx.controller(), 2).stream().filter(AbyrScriptsB::bookSpell).toList().forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Spellbook Star Hall
        r.register(SimpleScript.of(56321639L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                afterEachSpellbook(ctx -> { if (ctx.source().zone().isOnField()) MfcScripts.placeSpellCounter(ctx, ctx.source()); }),
                on("power", EffectType.CONTINUOUS).scalingAura(
                        (ctx, c) -> ctx.source().isFaceUp() && up(c) && c.controller() == ctx.controller() && spellcaster(ctx, c),
                        ctx -> 100 * MfcScripts.spellCounters(ctx, ctx.source()), ctx -> 0).build(),
                on("legacy", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !hallTargets(ctx, ctx.previousCardCounter(ctx.source(), MfcScripts.SPELL_COUNTER)).isEmpty())
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.previousCardCounter(ctx.source(), MfcScripts.SPELL_COUNTER))))
                        .resolve(ctx -> search(ctx, hallTargets(ctx, ctx.costValue()))).build()));

        // The Grand Spellbook Tower
        r.register(SimpleScript.of(33981008L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("study", EffectType.TRIGGER).optional().oncePerTurn().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().isFaceUp() && ctx.source().zone().isOnField())
                        .condition(ctx -> !towerSpells(ctx).isEmpty() && !ctx.state().player(ctx.controller()).deck().isEmpty()
                                && (ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> up(c) && spellcaster(ctx, c))
                                || !grave(ctx, c -> spellcaster(ctx, c)).isEmpty()))
                        .resolve(ctx -> {
                            var spells = towerSpells(ctx);
                            if (spells.isEmpty()) return;
                            ctx.sendToDeckBottom(ctx.select("ygocraft.select.to_deck_bottom", spells, 1, 1).getFirst());
                            ctx.then();
                            ctx.draw(ctx.controller(), 1);
                        }).build(),
                on("fall", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> destroyedByOpponent(ctx, e))
                        .condition(ctx -> ctx.state().player(ctx.controller()).roomForMonster(0) && !towerCasters(ctx).isEmpty())
                        .resolve(ctx -> summonOne(ctx, towerCasters(ctx))).build()));
    }

    private static EffectDefinition fate(String key, int cost, com.ygocraft.engine.effect.EffectParts.CardFilter exists,
                                         Consumer<EffectContext> effect) {
        return on(key, EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> up(c) && spellcaster(ctx, c))
                        && ctx.canBanishFromGraveyard() && !fatePool(ctx, exists).isEmpty())
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> grave(ctx, AbyrScriptsB::bookSpell), cost,
                        (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(effect::accept).build();
    }

    private static List<CardInstance> fatePool(EffectContext ctx, com.ygocraft.engine.effect.EffectParts.CardFilter f) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source() && f.test(ctx, c)).toList();
    }

    private static boolean canSwitch(EffectContext ctx, CardInstance c) {
        return c.position() != BattlePosition.FACE_UP_ATTACK || !c.isToken() && !c.isTrapMonster() && !c.data.monster().isLink();
    }

    // ------------------------------------------------------------------ Madolche

    private static void madolche(CardScriptRegistry r) {
        // Madolche Cruffssant
        r.register(SimpleScript.of(89521713L, ReduScriptsC.flee(),
                on("recall", EffectType.IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c != ctx.source()
                                && c.controller() == ctx.controller() && isMadolche(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            ctx.returnToHand(t);
                            CardInstance self = ctx.source();
                            if (t.zone() != ZoneType.HAND || !up(self)) return;
                            ctx.setCardCounter(self, EffectContext.LEVEL_COUNTER, ctx.cardCounter(self, EffectContext.LEVEL_COUNTER) + 1);
                            ctx.modifyStats(self, 300, 0);
                        }).build()));

        // Madolche Marmalmaide
        r.register(SimpleScript.of(26016357L, ReduScriptsC.flee(),
                on("flip", EffectType.FLIP).optional()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && !c.data.isMonster() && isMadolche(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Madolche Messengelato
        r.register(SimpleScript.of(52404456L, ReduScriptsC.flee(),
                on("deliver", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .condition(ctx -> beastMadolche(ctx) && !deck(ctx, c -> !c.data.isMonster() && isMadolche(c)).isEmpty())
                        .resolve(ctx -> { if (beastMadolche(ctx)) search(ctx, deck(ctx, c -> !c.data.isMonster() && isMadolche(c))); }).build()));

        // Madolche Queen Tiaramisu
        r.register(SimpleScript.of(37164373L, on("shuffle", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && !theirCards(ctx).isEmpty())
                .cost(Cost.detach(1))
                .target(Targeting.upTo(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && isMadolche(c)))
                .resolve(ctx -> {
                    var back = ctx.targets().stream().filter(c -> c != null && ctx.isStillValidTarget(c)).toList();
                    var toHand = back.stream().map(c -> ReduScriptsC.wantsHand(ctx, c)).toList();
                    int[] returned = {0};
                    for (int i = 0; i < back.size(); i++) {
                        CardInstance c = back.get(i);
                        ReduScriptsC.toDeck(ctx, c, toHand.get(i));
                        if (c.zone() != ZoneType.GRAVEYARD) returned[0]++;
                    }
                    ctx.andThen(next -> {
                        var theirs = theirCards(next);
                        if (returned[0] == 0 || theirs.isEmpty()) return;
                        next.select("ygocraft.select.shuffle_into_deck", theirs, 1, Math.min(returned[0], theirs.size()))
                                .forEach(c -> next.shuffleIntoDeckOf(c, c.owner));
                    });
                }).build()));

        // Madolche Ticket (obligatoire)
        r.register(SimpleScript.of(60470713L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("ticket", EffectType.TRIGGER).hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.ReturnedByEffect x) || x.controller() != ctx.controller() || !x.faceUp()
                                    || !ctx.source().zone().isOnField() || !ctx.source().isFaceUp()) return false;
                            CardInstance c = ctx.state().card(x.uid());
                            return c != null && c.owner == ctx.controller() && isMadolche(c)
                                    && (c.zone() == ZoneType.HAND || c.zone() == ZoneType.DECK);
                        })
                        .resolve(ctx -> {
                            var monsters = deck(ctx, c -> c.data.isMonster() && isMadolche(c));
                            if (monsters.isEmpty() || !ctx.source().zone().isOnField()) return;
                            CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", monsters, 1, 1).getFirst();
                            boolean summon = ctx.state().player(ctx.controller()).roomForMonster(0)
                                    && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> up(m) && isMadolche(m)
                                            && ctx.race(m) == MonsterRace.FAIRY)
                                    && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK)
                                    && ctx.chooseOption(ctx.controller(), "ygocraft.select.madolche_ticket",
                                            List.of("ygocraft.option.to_hand", "ygocraft.option.summon")) == 1;
                            if (summon) ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                            else ctx.returnToHand(c);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Madolchepalooza
        r.register(SimpleScript.of(23681456L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).roomForMonster(0) && !palooza(ctx).isEmpty())
                .resolve(ctx -> {
                    var hand = palooza(ctx);
                    int free = Math.min(hand.size(), ctx.freeMonsterZoneCodes().size());
                    if (free == 0) return;
                    var chosen = ctx.select("ygocraft.select.special_summon", hand, 1, free);
                    var positions = chosen.stream().map(ctx::choosePosition).toList();
                    var summoned = new ArrayList<int[]>();
                    for (int i = 0; i < chosen.size(); i++) {
                        CardInstance c = chosen.get(i);
                        if (!ctx.specialSummon(c, ctx.controller(), positions.get(i))) continue;
                        ctx.setCardCounter(c, "eot:palooza", 1);
                        summoned.add(new int[]{c.uid, c.incarnation()});
                    }
                    ctx.atNextEndPhase(end -> summoned.forEach(s -> {
                        CardInstance c = end.state().card(s[0]);
                        if (c != null && c.incarnation() == s[1] && c.zone() == ZoneType.MONSTER_ZONE && end.cardCounter(c, "eot:palooza") == 1)
                            end.shuffleIntoDeckOf(c, c.owner);
                    }));
                }).build()));
    }

    // ------------------------------------------------------------------ divers

    private static void others(CardScriptRegistry r) {
        // Nimble Angler
        r.register(SimpleScript.of(88686573L, on("school", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                        && (m.from() == ZoneType.HAND || m.from() == ZoneType.DECK) && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> ctx.state().player(ctx.controller()).roomForMonster(0) && !nimbles(ctx).isEmpty())
                .resolve(ctx -> {
                    var pool = nimbles(ctx);
                    int max = Math.min(2, Math.min(pool.size(), ctx.freeMonsterZoneCodes().size()));
                    if (max == 0) return;
                    var chosen = ctx.select("ygocraft.select.special_summon", pool, 1, max);
                    var positions = chosen.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Tannhauser Gate
        r.register(SimpleScript.of(9831539L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(2, (ctx, c) -> gateMonster(ctx, c))
                        .withSetRule((ctx, s) -> s.size() == 2 && ctx.race(s.get(0)) == ctx.race(s.get(1))))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (a == null || b == null || !ctx.isStillValidTarget(a) || !ctx.isStillValidTarget(b) || !up(a) || !up(b)) return;
                    int sum = ctx.level(a) + ctx.level(b);
                    for (CardInstance c : List.of(a, b)) {
                        ctx.setCardCounter(c, EffectContext.LEVEL_COUNTER, 0);
                        ctx.setCardCounter(c, DuelEngine.LEVEL_FIXED_KEY, sum);
                    }
                }).build()));

        // Mind Pollutant : le Niveau du monstre défaussé est la valeur du coût
        r.register(SimpleScript.of(69257165L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.controlCanChange() && !pollutantCosts(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.discard_cost", AbyrScriptsB::pollutantCosts, 1, (ctx, chosen) -> {
                    ctx.setCostValue(ctx.level(chosen.getFirst()));
                    ctx.discard(chosen.getFirst());
                }))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && (ctx.costValue() > 0
                                ? ctx.level(c) == ctx.costValue()                              // avant le coût : un Niveau défaussable
                                : pollutantCosts(ctx).stream().anyMatch(h -> ctx.level(h) == ctx.level(c))))
                        .chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (t != null && ctx.isStillValidTarget(t) && up(t) && ctx.level(t) == ctx.costValue())
                        ctx.takeControl(t, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Unification (obligatoire, à chaque Standby Phase)
        r.register(SimpleScript.of(95352218L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("unify", EffectType.TRIGGER).oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.source().isFaceUp() && ctx.source().zone().isOnField() && mixedLevels(ctx))
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField() || !mixedLevels(ctx)) return;
                            var group = levelled(ctx);
                            int level = ctx.level(ctx.select(ctx.state().turnPlayer(), "ygocraft.select.declare_level_of", group, 1, 1).getFirst());
                            group.stream().filter(c -> ctx.level(c) != level).toList().forEach(ctx::sendToGraveyard);
                        }).build()));

        // Chachaka Archer (ZTIN)
        r.register(SimpleScript.of(83021423L, on("shot", EffectType.IGNITION).oncePerTurn().destroysTargets()
                .destroysSpellTraps(ctx -> true)
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, Filters.spellTrapOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean book(CardInstance c) { return Filters.isArchetype(c, "Spellbook"); }

    private static boolean bookSpell(CardInstance c) { return c.data.isSpell() && book(c); }

    private static boolean isMadolche(CardInstance c) { return Filters.isArchetype(c, "Madolche"); }

    private static boolean spellcaster(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.race(c) == MonsterRace.SPELLCASTER;
    }

    private static List<CardInstance> grave(EffectContext ctx, Predicate<CardInstance> f) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(f).toList();
    }

    private static List<CardInstance> deck(EffectContext ctx, Predicate<CardInstance> f) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(f).toList();
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static void summonOne(EffectContext ctx, List<CardInstance> pool) {
        if (pool.isEmpty() || ctx.freeMonsterZoneCodes().isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
        boolean fromDeck = c.zone() == ZoneType.DECK;
        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    private static boolean endPhase(DuelEvent e) { return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END; }

    private static boolean sentToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD;
    }

    private static boolean destroyedByOpponent(EffectContext ctx, DuelEvent e) {
        CardInstance self = ctx.source();
        return e instanceof DuelEvent.CardDestroyed d && d.uid() == self.uid && self.zone() == ZoneType.GRAVEYARD
                && ctx.destroyedBy(self) != self.owner && ctx.controllerWhenItLeftTheField(self) == self.owner;
    }

    /** « Each time a "Spellbook" Spell Card is activated » : après sa résolution, si la carte était déjà là à l'activation. */
    private static EffectDefinition afterEachSpellbook(Consumer<EffectContext> action) {
        return on("spellbook", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.ChainLinkAdded a) {
                CardInstance c = ctx.state().card(a.uid());
                ctx.setCardCounter(ctx.source(), "book_link_" + a.number(),
                        c != null && a.uid() != ctx.source().uid && book(c) && ctx.isSpellCardActivation(a) ? 1 : 0);
            } else if (e instanceof DuelEvent.ChainLinkResolved res && ctx.cardCounter(ctx.source(), "book_link_" + res.number()) == 1) {
                ctx.setCardCounter(ctx.source(), "book_link_" + res.number(), 0);
                if (!res.fizzled()) action.accept(ctx);
            }
        }).build();
    }

    private static List<CardInstance> justiceMonsters(EffectContext ctx) {
        return deck(ctx, c -> spellcaster(ctx, c) && ctx.level(c) >= 5
                && (ctx.hasAttribute(c, Attribute.LIGHT) || ctx.hasAttribute(c, Attribute.DARK)));
    }

    private static List<CardInstance> emperorFodder(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> up(c) && c != ctx.source() && spellcaster(ctx, c)).toList();
    }

    private static long bookNames(EffectContext ctx) {
        return grave(ctx, AbyrScriptsB::bookSpell).stream().map(c -> c.data.name()).distinct().count();
    }

    private static List<CardInstance> darkCasters(EffectContext ctx) {
        return deck(ctx, c -> spellcaster(ctx, c) && ctx.hasAttribute(c, Attribute.DARK) && ctx.level(c) >= 5
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK));
    }

    private static List<CardInstance> hallTargets(EffectContext ctx, int counters) {
        return counters <= 0 ? List.of() : deck(ctx, c -> spellcaster(ctx, c) && ctx.levelAtMost(c, counters));
    }

    private static List<CardInstance> towerSpells(EffectContext ctx) {
        return grave(ctx, c -> bookSpell(c) && !Filters.hasName(c, "The Grand Spellbook Tower"));
    }

    private static List<CardInstance> towerCasters(EffectContext ctx) {
        int books = grave(ctx, AbyrScriptsB::bookSpell).size();
        if (books == 0) return List.of();
        var pool = new ArrayList<>(ctx.state().player(ctx.controller()).hand());
        pool.addAll(ctx.state().player(ctx.controller()).deck());
        return pool.stream().filter(c -> spellcaster(ctx, c) && ctx.levelAtMost(c, books) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean beastMadolche(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .anyMatch(c -> up(c) && c != ctx.source() && isMadolche(c) && ctx.race(c) == MonsterRace.BEAST);
    }

    private static List<CardInstance> theirCards(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList();
    }

    private static List<CardInstance> palooza(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && isMadolche(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> nimbles(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && Filters.isArchetype(c, "Nimble") && ctx.levelAtMost(c, 3)
                && !Filters.hasName(c, "Nimble Angler") && ctx.canBeSpecialSummoned(c));
    }

    private static boolean gateMonster(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && ctx.level(c) > 0 && ctx.effectiveAtk(c) <= 1000;
    }

    private static List<CardInstance> pollutantCosts(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.level(c) > 0 && ctx.state().monstersOnField().stream()
                        .anyMatch(m -> up(m) && m.controller() == ctx.opponent() && ctx.level(m) == ctx.level(c)))
                .toList();
    }

    private static List<CardInstance> levelled(EffectContext ctx) {
        return ctx.state().player(ctx.state().turnPlayer()).monsters().stream().filter(c -> up(c) && ctx.level(c) > 0).toList();
    }

    private static boolean mixedLevels(EffectContext ctx) {
        return levelled(ctx).stream().mapToInt(ctx::level).distinct().count() > 1;
    }
}
