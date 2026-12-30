package com.ygocraft.cards.abpf;

import com.ygocraft.cards.crv.CrvScriptsE;
import com.ygocraft.engine.card.MonsterFrame;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.*;

/** Absolute Powerforce, lot G : Plantes, Insectes, Bêtes, Eau. */
final class AbpfScriptsG {
    private AbpfScriptsG() {}

    /** Compteurs affichés « Compteurs : N ». */
    private static final String COUNTER = CrvScriptsE.COUNTER;

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Stream.of(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean fieldUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean race(EffectContext ctx, CardInstance c, MonsterRace... any) {
        return c.data.isMonster() && List.of(any).contains(ctx.race(c));
    }

    /** « sent from the field to the Graveyard by a card effect » (par n'importe qui). */
    private static boolean sentFromFieldByEffect(EffectContext ctx, DuelEvent e) {
        CardInstance self = ctx.source();
        if (!(e instanceof DuelEvent.SentByEffect s && s.uid() == self.uid && s.from().isOnField())
                && !(e instanceof DuelEvent.CardMoved m && m.uid() == self.uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD
                && ctx.sentFromFieldByEffect(self) >= 0)) return false;
        return self.zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(self) == ctx.controller();
    }

    static void register(CardScriptRegistry r) {
        monsters(r);
        others(r);
    }

    private static List<CardInstance> dragons(EffectContext ctx, int max) {
        if (me(ctx).freeMonsterZone() < 0) return List.of();
        return me(ctx).deck().stream().filter(c -> race(ctx, c, MonsterRace.DRAGON) && c.data.monster().levelAtMost(max)
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> beasts(EffectContext ctx) {
        if (me(ctx).freeMonsterZone() < 0) return List.of();
        return me(ctx).deck().stream().filter(c -> race(ctx, c, MonsterRace.BEAST) && c.data.monster().levelAtMost(3)
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)).toList();
    }

    private static void monsters(CardScriptRegistry r) {
        // Witch of the Black Rose — Invocation Normale seulement ; seule carte : piochez 1 et montrez-la.
        add(r, 17720747L,
                rule("no_ss", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("rose_draw", TRIGGER).drawsCards().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL
                                && me(ctx).monsters().size() + me(ctx).spellTraps().size() == 1)   // spellTraps() compte la Zone Terrain
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            CardInstance top = me(ctx).deck().isEmpty() ? null : me(ctx).deck().getFirst();
                            ctx.draw(ctx.controller(), 1);
                            if (top == null || top.zone() != ZoneType.HAND) return;
                            ctx.reveal(top);
                            if (top.data.isMonster()) return;
                            ctx.sendToGraveyard(top);
                            if (monsterUp(self)) ctx.destroy(self);
                        }));

        // Rose Fairy — ajoutée du Deck à la main par un effet : Invoquez-la.
        add(r, 44125452L, on("fairy", TRIGGER).optional().fromHand().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDrawn d && d.uid() == ctx.source().uid && ctx.drawnByEffect(d)
                        || e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.DECK && m.to() == ZoneType.HAND)
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                }));

        // Informer Spider — envoyée du Terrain au Cimetière par un effet : prenez 1 monstre adverse en Défense.
        add(r, 4941482L, on("informer", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> sentFromFieldByEffect(ctx, e))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent()).and(Filters.defensePosition())
                        .and(Filters.controlCanChange())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.MONSTER_ZONE && t.position().isDefense()) ctx.giveControl(t, ctx.controller());
                }));

        // Codarus — envoyez 1 « Umi » face recto : jusqu'à 2 cartes adverses au Cimetière.
        add(r, 65496056L, on("tide", IGNITION)
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_graveyard", ctx -> me(ctx).spellTraps().stream()
                        .filter(c -> c.isFaceUp() && Filters.hasName(c, "Umi")).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .target(Targeting.upTo(2, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()).chosenAfterCost())
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::sendToGraveyard)));

        // Super-Nimble Mega Hamster — FLIP : 1 Bête de Niveau 3 ou moins du Deck, en Défense face verso.
        add(r, 5220687L, on("hamster", FLIP).optional().specialSummons()
                .condition(ctx -> !beasts(ctx).isEmpty() && ctx.faceDownAllowed())
                .resolve(ctx -> {
                    List<CardInstance> list = beasts(ctx);
                    if (list.isEmpty() || !ctx.faceDownAllowed()) return;
                    ctx.specialSummon(ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst(), ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Dragonic Guard — 1 compteur par monstre Invoqué Normalement ou Posé ; envoyez-le : 1 Dragon de Niveau ≤ compteurs.
        add(r, 78009994L,
                on("count", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.MonsterSet || e instanceof DuelEvent.Summoned s
                            && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        ctx.setCardCounter(ctx.source(), COUNTER, ctx.cardCounter(ctx.source(), COUNTER) + 1);
                }),
                on("breed", IGNITION).specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && !dragons(ctx, ctx.cardCounter(ctx.source(), COUNTER)).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> monsterUp(ctx.source()), ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), COUNTER));
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> {
                            List<CardInstance> list = dragons(ctx, ctx.costValue());
                            if (list.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", list, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // The Dragon Dwelling in the Deep — compteur à chaque Standby ; quitte le Terrain : +200 par compteur à Poissons et Serpents de Mer.
        add(r, 4404099L,
                on("ocean", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.step() == null && p.timing() == null)
                        ctx.setCardCounter(ctx.source(), COUNTER, ctx.cardCounter(ctx.source(), COUNTER) + 1);
                }),
                on("surge", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField() && ctx.previousCardCounter(ctx.source(), COUNTER) > 0)
                        .resolve(ctx -> {
                            int bonus = 200 * ctx.previousCardCounter(ctx.source(), COUNTER);
                            for (CardInstance c : me(ctx).monsters())
                                if (c.isFaceUp() && race(ctx, c, MonsterRace.FISH, MonsterRace.SEA_SERPENT))
                                    ctx.modifyStatsUntil(c, bonus, 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Gale Dogra — 3000 LP : 1 monstre de votre Extra Deck au Cimetière.
        add(r, 16229315L, on("dogra", IGNITION)
                .condition(ctx -> monsterUp(ctx.source()) && !me(ctx).extraDeck().isEmpty())
                .cost(Cost.payLp(3000))
                .resolve(ctx -> {
                    List<CardInstance> extra = List.copyOf(me(ctx).extraDeck());
                    if (!extra.isEmpty()) ctx.sendToGraveyard(ctx.select("ygocraft.select.send_graveyard", extra, 1, 1).getFirst());
                }));

        // Shield Worm — Invoqué : passe en Défense, puis 1 carte du Deck adverse au Cimetière par Insecte face recto.
        add(r, 15939448L, on("shield", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (!monsterUp(self) || self.position() != BattlePosition.FACE_UP_ATTACK) return;
                    ctx.changePosition(self, BattlePosition.FACE_UP_DEFENSE);
                    if (self.position() != BattlePosition.FACE_UP_DEFENSE) return;
                    int insects = (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && race(ctx, c, MonsterRace.INSECT)).count();
                    if (insects == 0) return;
                    ctx.then();
                    ctx.sendTopOfDeckToGraveyard(ctx.opponent(), insects);
                }));
    }

    private static List<CardInstance> templeTargets(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.level(c) >= 1 && ctx.levelAtMost(c, 4)
                && race(ctx, c, MonsterRace.FISH, MonsterRace.SEA_SERPENT, MonsterRace.AQUA)).toList();
    }

    private static String mark(EffectContext ctx, String kind) { return kind + ":" + ctx.source().uid + ":" + ctx.source().incarnation(); }

    private static List<CardInstance> sunken(EffectContext ctx) {
        String key = mark(ctx, "temple");
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.BANISHED && ctx.cardCounter(c, key) > 0).toList();
    }

    private static void others(CardScriptRegistry r) {
        // Spiders' Lair — désignez 1 Insecte ; les adversaires qui le combattent passent en Défense et ne peuvent plus changer.
        add(r, 26640671L,
                on("activate", CARD_ACTIVATION),
                on("lair", IGNITION).oncePerTurn()
                        .condition(ctx -> fieldUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && race(ctx, c, MonsterRace.INSECT)
                                && ctx.cardCounter(c, mark(ctx, "lair")) == 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (fieldUp(ctx.source()) && ctx.isStillValidTarget(t) && monsterUp(t)) ctx.setCardCounter(t, mark(ctx, "lair"), 1);
                        }),
                on("watch", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() < 0) return;
                    CardInstance x = ctx.state().card(a.attackerUid()), y = ctx.state().card(a.targetUid());
                    if (x == null || y == null) return;
                    CardInstance insect = x.controller() == ctx.controller() ? x : y, foe = insect == x ? y : x;
                    if (foe.controller() != ctx.opponent() || ctx.cardCounter(insect, mark(ctx, "lair")) == 0) return;
                    CardInstance lair = ctx.source();
                    int life = lair.incarnation(), foeLife = foe.incarnation();
                    String web = mark(ctx, "web");
                    ctx.atEndOfBattlePhase(end -> {
                        if (!fieldUp(lair) || lair.incarnation() != life || foe.incarnation() != foeLife || foe.zone() != ZoneType.MONSTER_ZONE
                                || !end.involvedInDamageCalculationThisTurn().contains(foe)) return;
                        if (foe.position() == BattlePosition.FACE_UP_ATTACK) end.changePosition(foe, BattlePosition.FACE_UP_DEFENSE);
                        end.setCardCounter(foe, web, 1);
                    });
                }),
                rule("webbed", RestrictionKind.CANNOT_CHANGE_POSITION, (ctx, c) -> ctx.cardCounter(c, mark(ctx, "web")) > 0));

        // Lair Wire — bannissez 1 Insecte du Cimetière : détruisez 1 monstre adverse.
        add(r, 81128478L, on("activate", CARD_ACTIVATION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> ctx.canBanishFromGraveyard())
                .cost(Cost.choose("ygocraft.select.banish", ctx -> me(ctx).graveyard().stream()
                        .filter(c -> race(ctx, c, MonsterRace.INSECT)).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Forgotten Temple of the Deep — vaut « Umi » ; bannit 1 petit monstre marin jusqu'à votre End Phase.
        add(r, 43889633L,
                on("activate", CARD_ACTIVATION),
                on("sink", QUICK).oncePerTurn()
                        .condition(ctx -> fieldUp(ctx.source()) && !templeTargets(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> templeTargets(ctx).contains(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!fieldUp(ctx.source()) || !ctx.isStillValidTarget(t) || !templeTargets(ctx).contains(t)) return;
                            ctx.banish(t);
                            if (t.zone() == ZoneType.BANISHED) ctx.setCardCounter(t, mark(ctx, "temple"), 1);
                        }),
                on("surface", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.timing() == null
                                && fieldUp(ctx.source()) && ctx.state().turnPlayer() == ctx.controller() && !sunken(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!fieldUp(ctx.source())) return;
                            List<CardInstance> back = sunken(ctx).stream().filter(ctx::canBeSpecialSummoned).limit(Math.max(0, 5 - me(ctx).monsters().size())).toList();
                            List<BattlePosition> positions = back.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < back.size(); i++) ctx.specialSummon(back.get(i), ctx.controller(), positions.get(i));
                        }));
    }
}
