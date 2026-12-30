package com.ygocraft.cards.prio;

import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;

import java.util.ArrayList;
import java.util.List;

/** Primal Origin, lot A. */
final class PrioScriptsA {
    private PrioScriptsA() {}

    static void register(CardScriptRegistry r) {
        artifacts(r);
        artifactCards(r);
        others(r);
    }

    private static boolean artifact(CardInstance c) { return Filters.isArchetype(c, "Artifact"); }
    private static boolean artifactMonster(CardInstance c) { return c.data.isMonster() && artifact(c); }
    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }
    private static boolean upMonster(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }
    private static boolean backRoom(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0; }
    private static boolean opponentTurn(EffectContext ctx) { return ctx.state().turnPlayer() == ctx.opponent(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    /** « If this card in its owner's possession is destroyed by an opponent's card ». */
    private static boolean destroyedByOpponentCard(EffectContext ctx, DuelEvent e) {
        CardInstance s = ctx.source();
        return e instanceof DuelEvent.CardDestroyed d && d.uid() == s.uid && ctx.destroyedBy(s) == ctx.opponent()
                && ctx.controllerWhenItLeftTheField(s) == s.owner;
    }

    // ------------------------------------------------------------------ les Artifacts (monstres)

    /** Pose depuis la main comme Magie ; détruite Posée et envoyée au Cimetière pendant le tour adverse : revient. */
    private static void artifact(CardScriptRegistry r, long id, EffectDefinition... more) {
        List<EffectDefinition> defs = new ArrayList<>();
        defs.add(rule("as_spell", RestrictionKind.MAY_BE_SET_AS_SPELL, (ctx, c) -> c == ctx.source()).build());
        defs.add(on("return", EffectType.TRIGGER).allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && opponentTurn(ctx)
                        && ctx.zoneWhenItLeftTheField(ctx.source()) == ZoneType.SPELL_TRAP_ZONE
                        && !ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                .resolve(ctx -> {
                    CardInstance s = ctx.source();
                    if (s.zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(s))
                        ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                }).build());
        defs.addAll(List.of(more));
        r.register(new SimpleScript(id, defs));
    }

    /** « If this card is Special Summoned during your opponent's turn » */
    private static EffectDefinition.Builder summonedOnTheirTurn(String key) {
        return on(key, EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()
                        && opponentTurn(ctx));
    }

    private static List<CardInstance> theirFaceUp(EffectContext ctx) {
        var foe = ctx.state().player(ctx.opponent());
        List<CardInstance> out = new ArrayList<>(foe.monsters().stream().filter(CardInstance::isFaceUp).toList());
        foe.spellTraps().stream().filter(CardInstance::isFaceUp).forEach(out::add);
        if (foe.fieldZone() != null && foe.fieldZone().isFaceUp()) out.add(foe.fieldZone());
        return out;
    }

    private static List<CardInstance> mySetCards(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>(me.monsters().stream().filter(c -> !c.isFaceUp()).toList());
        me.spellTraps().stream().filter(c -> !c.isFaceUp()).forEach(out::add);
        if (me.fieldZone() != null && !me.fieldZone().isFaceUp()) out.add(me.fieldZone());
        return out;
    }

    private static void artifacts(CardScriptRegistry r) {
        // Artifact Scythe
        artifact(r, 20292186L, summonedOnTheirTurn("lock").resolve(ctx -> {
            int foe = ctx.opponent();
            ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                    (x, c) -> c.zone() == ZoneType.EXTRA_DECK && c.controller() == foe);
        }).build());

        // Artifact Moralltach (ne cible pas)
        artifact(r, 85103922L, summonedOnTheirTurn("strike").optional().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .destroysSpellTraps(ctx -> true)
                .condition(ctx -> !theirFaceUp(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = theirFaceUp(ctx);
                    if (!found.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy_card", found, 1, 1).getFirst());
                }).build());

        // Artifact Beagalltach — obligatoire ; 1 fois par tour
        artifact(r, 12697630L, summonedOnTheirTurn("purge").hardOncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                .resolve(ctx -> {
                    var found = mySetCards(ctx);
                    if (!found.isEmpty()) ctx.destroyAll(ctx.select("ygocraft.select.destroy_cards", found, 1, Math.min(2, found.size())));
                }).build());

        // Artifact Failnaught
        artifact(r, 48086335L, summonedOnTheirTurn("reset").optional()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && artifactMonster(c)))
                .condition(PrioScriptsA::backRoom)
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && backRoom(ctx)) ctx.setFromHand(t);
                }).build());

        // Artifact Aegis
        artifact(r, 85080444L, summonedOnTheirTurn("aegis").resolve(ctx -> {
            int me = ctx.controller();
            CardFilter mine = (x, c) -> upMonster(c) && c.controller() == me && artifact(c);
            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, mine);
            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT, mine);
        }).build());

        // Artifact Achilleshield
        artifact(r, 11475049L, summonedOnTheirTurn("shield").resolve(ctx -> {
            int me = ctx.controller();
            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ATTACK_TARGET,
                    (x, c) -> upMonster(c) && c.controller() == me && artifact(c));
        }).build());

        // Artifact Labrys — depuis la main (pas pendant la Damage Step ; « When », peut rater le timing)
        artifact(r, 47863787L, on("arrive", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || ctx.source().zone() != ZoneType.HAND) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && c != ctx.source() && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && artifact(c);
                })
                .condition(ctx -> room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance s = ctx.source();
                    if (s.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(s))
                        ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                }).build());

        // Artifact Caduceus — 1 seul face recto ; pioche quand d'autres « Artifact » arrivent pendant le tour adverse
        artifact(r, 84268896L,
                rule("only_one", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false).build(),
                on("draw", EffectType.TRIGGER).allowedInDamageStep().drawsCards()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || !s.type().isSpecial() || !opponentTurn(ctx)
                                    || !upMonster(ctx.source()) || s.uid() == ctx.source().uid) return false;
                            CardInstance c = ctx.state().card(s.uid());
                            return c != null && upMonster(c) && artifact(c);
                        })
                        .resolve(ctx -> { if (upMonster(ctx.source())) ctx.draw(ctx.controller(), 1); }).build());

        // Artifact Durendal (Xyz) : 1 fois par tour, l'un des deux effets
        r.register(SimpleScript.of(69840739L,
                on("turn#replace", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> upMonster(ctx.source()) && replaceable(ctx))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null) return;
                            ctx.replaceEffectDestroyingSpellTraps(link, c2 -> {
                                List<CardInstance> found = backRow(c2, c2.opponent());
                                if (!found.isEmpty()) c2.destroy(c2.select("ygocraft.select.destroy_card", found, 1, 1).getFirst());
                            });
                        }).build(),
                on("turn#renew", EffectType.QUICK).oncePerTurn().drawsCards()
                        .condition(ctx -> upMonster(ctx.source()) && (!ctx.state().player(0).hand().isEmpty()
                                || !ctx.state().player(1).hand().isEmpty()))
                        .cost(Cost.detach(1))
                        .resolve(PrioScriptsA::renewHands).build()));
    }

    private static List<CardInstance> backRow(EffectContext ctx, int player) {
        var p = ctx.state().player(player);
        List<CardInstance> out = new ArrayList<>(p.spellTraps());
        if (p.fieldZone() != null) out.add(p.fieldZone());
        return out;
    }

    /** Un effet de monstre activé sur le Terrain, ou une Magie/Piège Normale activée ; son adversaire a une M/P. */
    private static boolean replaceable(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null) return false;
        var data = link.source().data;
        boolean monster = data.isMonster() && link.effect().type() != EffectType.CARD_ACTIVATION && ctx.activatedFromMonsterZone(link);
        boolean normal = link.effect().type() == EffectType.CARD_ACTIVATION
                && (data.isSpell() && data.spellType() == com.ygocraft.engine.card.SpellType.NORMAL
                || data.isTrap() && data.trapType() == com.ygocraft.engine.card.TrapType.NORMAL);
        return (monster || normal) && !backRow(ctx, 1 - link.controller()).isEmpty();
    }

    /** Chaque joueur mélange toute sa main dans le Deck puis pioche autant (le joueur du tour d'abord). */
    private static void renewHands(EffectContext ctx) {
        int first = ctx.state().turnPlayer();
        int[] back = new int[2];
        for (int p : new int[]{first, 1 - first}) {
            for (CardInstance c : List.copyOf(ctx.state().player(p).hand())) {
                ctx.sendToDeckTop(c);
                if (c.zone() == ZoneType.DECK) back[p]++;
            }
            if (back[p] > 0) ctx.shuffleDeck(p);
        }
        ctx.then();
        for (int p : new int[]{first, 1 - first}) if (back[p] > 0) ctx.draw(p, back[p]);
    }

    // ------------------------------------------------------------------ Magies et Piège « Artifact »

    private static List<CardInstance> deckArtifacts(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(PrioScriptsA::artifactMonster).toList();
    }

    /** Ignition : une M/P sur le Terrain ; sans place en Zone M/P, il faut détruire une des siennes. */
    private static boolean ignitionTarget(EffectContext ctx, CardInstance c) {
        if (c == ctx.source() || !(c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)) return false;
        int used = ctx.state().player(ctx.controller()).spellTraps().size();
        boolean room = used + (ctx.source().zone() == ZoneType.HAND ? 1 : 0) < com.ygocraft.engine.state.PlayerState.SPELL_TRAP_ZONES;
        return room || c.controller() == ctx.controller() && c.zone() == ZoneType.SPELL_TRAP_ZONE;
    }

    private static List<CardInstance> unleashTargets(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> upMonster(c) && artifact(c)).toList();
    }

    private static boolean xyzExists(EffectContext ctx, List<CardInstance> two) {
        return ctx.state().player(ctx.controller()).extraDeck().stream().anyMatch(x -> x.data.isMonster()
                && x.data.monster().isXyz() && MaterialRules.xyz(x.data, two.stream().map(c -> c.data).toList()));
    }

    private static void artifactCards(CardScriptRegistry r) {
        // Artifact Ignition
        r.register(SimpleScript.of(29223325L,
                on("activate", EffectType.CARD_ACTIVATION).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> !deckArtifacts(ctx).isEmpty())
                        .target(Targeting.exactly(1, PrioScriptsA::ignitionTarget))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.destroy(t)) return;
                            var found = deckArtifacts(ctx);
                            if (found.isEmpty() || !backRoom(ctx)) return;
                            ctx.setFromHand(ctx.select("ygocraft.select.set_st_from_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("revenge", EffectType.TRIGGER).allowedInDamageStep()
                        .when(PrioScriptsA::destroyedByOpponentCard)
                        .resolve(ctx -> ctx.skipNextPhase(ctx.opponent(), Phase.BATTLE)).build()));

        // Artifacts Unleashed
        r.register(SimpleScript.of(56611470L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> {
                            var mine = unleashTargets(ctx);
                            for (int i = 0; i < mine.size(); i++)
                                for (int j = i + 1; j < mine.size(); j++)
                                    if (xyzExists(ctx, List.of(mine.get(i), mine.get(j)))) return true;
                            return false;
                        })
                        .target(new Targeting(2, 2, (ctx, c) -> unleashTargets(ctx).contains(c))
                                .withSetRule((ctx, s) -> s.size() == 2 && xyzExists(ctx, s)))
                        .resolve(ctx -> {
                            int me = ctx.controller();
                            List<CardInstance> two = ctx.targets();
                            if (two.size() == 2 && two.stream().allMatch(c -> ctx.isStillValidTarget(c) && upMonster(c))) {
                                int a = two.get(0).uid, b = two.get(1).uid;
                                ctx.andThen(next -> {
                                    List<CardInstance> mats = java.util.stream.Stream.of(a, b).map(u -> next.state().card(u)).toList();
                                    if (mats.stream().anyMatch(c -> c == null || !upMonster(c))) return;
                                    var xyz = next.state().player(next.controller()).extraDeck().stream()
                                            .filter(x -> x.data.isMonster() && x.data.monster().isXyz() && next.xyzSummonable(x, mats)).toList();
                                    if (xyz.isEmpty()) return;
                                    CardInstance x = next.select("ygocraft.select.special_summon", xyz, 1, 1).getFirst();
                                    next.xyzSummon(x, mats, next.choosePosition(x));
                                });
                            }
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (x, c) -> c.controller() == me && !artifact(c));
                        }).build(),
                on("revenge", EffectType.TRIGGER).optional().allowedInDamageStep().drawsCards()
                        .when(PrioScriptsA::destroyedByOpponentCard)
                        .cost(Cost.choose("ygocraft.select.reveal", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.level(c) == 5).toList(), 1,
                                (ctx, l) -> l.forEach(ctx::reveal)))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        // Artifact Sanctum
        r.register(SimpleScript.of(12444060L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons().hardOncePerTurn()
                        .condition(ctx -> room(ctx) && (opponentTurn(ctx) || !ctx.battlePhaseThisTurn())
                                && deckArtifacts(ctx).stream().anyMatch(ctx::canBeSpecialSummoned))
                        .cost(Cost.of(ctx -> true, ctx -> { if (!opponentTurn(ctx)) ctx.noBattlePhaseThisTurn(); }))
                        .resolve(ctx -> {
                            var found = deckArtifacts(ctx).stream().filter(ctx::canBeSpecialSummoned).toList();
                            if (found.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("revenge", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when(PrioScriptsA::destroyedByOpponentCard)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); })
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true).build()));
    }

    // ------------------------------------------------------------------ les autres

    private static final String JACKPOT = "jackpot7";

    private static boolean puppet(CardInstance c) { return Filters.isArchetype(c, "Gimmick Puppet"); }

    private static List<CardInstance> puppetsInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && puppet(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> hidden(EffectContext ctx, int p) {
        return ctx.state().player(p).extraDeck().stream().filter(c -> !c.isFaceUp()).toList();
    }

    private static void others(CardScriptRegistry r) {
        // The Monarchs Erupt
        r.register(SimpleScript.of(48716527L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().player(ctx.controller()).extraDeck().isEmpty() && tributeSummoned(ctx))
                        .build(),
                rule("erupt", RestrictionKind.NEGATE_MONSTER_EFFECTS,
                        (ctx, c) -> upMonster(c) && !ctx.wasTributeSummoned(c)).build(),
                rule("stay", RestrictionKind.SENT_TO_GRAVEYARD_UNLESS,
                        (ctx, c) -> !(ctx.state().turnPlayer() == ctx.controller() && ctx.state().phase() == Phase.END)
                                || tributeSummoned(ctx)).build()));

        // Jackpot 7
        r.register(SimpleScript.of(81171949L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (s.zone() == ZoneType.SPELL_TRAP_ZONE) ctx.shuffleIntoDeckOf(s, s.owner);
                        }).build(),
                on("banish", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> {
                            CardInstance s = ctx.source();
                            return e instanceof DuelEvent.CardMoved m && m.uid() == s.uid && m.to() == ZoneType.GRAVEYARD
                                    && s.zone() == ZoneType.GRAVEYARD && ctx.sentToGraveyardByOpponentThisTurn(s)
                                    && (!m.from().isOnField() || ctx.controllerWhenItLeftTheField(s) == s.owner);
                        })
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (s.zone() != ZoneType.GRAVEYARD) return;
                            ctx.banish(s);
                            if (s.zone() != ZoneType.BANISHED) return;
                            ctx.setCardCounter(s, JACKPOT, 1);
                            long n = ctx.state().player(s.owner).banished().stream().filter(c -> ctx.cardCounter(c, JACKPOT) == 1).count();
                            if (n >= 3) ctx.decideDuel(s.owner, "jackpot7");
                        }).build()));

        // Gimmick Puppet Des Troy
        r.register(SimpleScript.of(76543119L,
                on("destroy", EffectType.IGNITION).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> upMonster(ctx.source()) && !ctx.usedWhileFaceUp("destroy"))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedWhileFaceUp("destroy")))
                        .target(Targeting.exactly(1, (ctx, c) -> upMonster(c) && puppet(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build(),
                on("strings", EffectType.TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> room(ctx) && !puppetsInHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = puppetsInHand(ctx);
                            long free = ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
                            int max = (int) Math.min(Math.min(2, free), found.size());
                            if (max < 1) return;
                            var chosen = ctx.select("ygocraft.select.special_summon", found, 1, max);
                            var positions = chosen.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                        }).build()));

        // Tri-and-Guess
        r.register(SimpleScript.of(73988674L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !hidden(ctx, 0).isEmpty() && !hidden(ctx, 1).isEmpty())
                .resolve(ctx -> {
                    MonsterFrame frame = switch (ctx.chooseOption(ctx.controller(), "ygocraft.select.extra_type",
                            List.of("ygocraft.option.fusion", "ygocraft.option.synchro", "ygocraft.option.xyz"))) {
                        case 0 -> MonsterFrame.FUSION;
                        case 1 -> MonsterFrame.SYNCHRO;
                        default -> MonsterFrame.XYZ;
                    };
                    int[] n = new int[2];
                    for (int p = 0; p < 2; p++)
                        for (CardInstance c : List.copyOf(ctx.state().player(p).extraDeck())) {
                            ctx.reveal(c);
                            if (c.data.isMonster() && c.data.monster().frame() == frame) n[p]++;
                        }
                    if (n[0] != n[1]) ctx.gainLifePoints(n[0] > n[1] ? 0 : 1, 3000);
                }).build()));

        // Condemned Maiden : la règle « 1 fois par Duel » est tenue par le moteur
        r.register(SimpleScript.of(68018709L, rule("quick", RestrictionKind.QUICK_PLAY_FROM_HAND,
                (ctx, c) -> c.zone() == ZoneType.HAND && c.controller() == ctx.controller() && upMonster(ctx.source())
                        && !ctx.usedOncePerDuel(RestrictionKind.QUICK_PLAY_FROM_HAND.toString())).build()));
    }

    private static boolean tributeSummoned(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> upMonster(c) && ctx.wasTributeSummoned(c));
    }
}
