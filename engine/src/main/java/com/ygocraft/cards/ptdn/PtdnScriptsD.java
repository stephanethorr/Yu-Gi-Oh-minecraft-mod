package com.ygocraft.cards.ptdn;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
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
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.ptdn.PtdnScripts.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** PTDN, lot D : Pièges. */
final class PtdnScriptsD {
    private PtdnScriptsD() {}

    static final CardData SEED_TOKEN = token(60406592L, "Sinister Seed Token", Attribute.DARK, MonsterRace.PLANT, 1, 100, 100);

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean gladiator(CardInstance c) { return c.data.isMonster() && c.data.name().contains("Gladiator Beast"); }

    private static boolean crystal(CardInstance c) { return c.data.name().contains("Crystal Beast"); }

    private static boolean attackDeclaredByOpponent(EffectContext ctx) {
        return ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.AttackDeclared) && ctx.attacker() != null
                && ctx.attacker().controller() == ctx.opponent();
    }

    static void register(CardScriptRegistry r) {
        // Rainbow Path
        add(r, SimpleScript.of(7617253L, act()
                .condition(ctx -> attackDeclaredByOpponent(ctx) && !stored(ctx).isEmpty())
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", PtdnScriptsD::stored, 1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                .resolve(ctx -> {
                    if (!ctx.isStillValidTarget(ctx.target(0))) return;
                    List<CardInstance> found = deck(ctx, c -> Filters.hasName(c, "Rainbow Dragon") || Filters.hasName(c, "Rainbow Dark Dragon"));
                    boolean take = !found.isEmpty() && ctx.chooseOption(ctx.controller(), "ygocraft.option.search_rainbow",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0;
                    CardInstance pick = take ? ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst() : null;
                    if (!ctx.negateAttack() || pick == null) return;
                    ctx.returnToHand(pick);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Rainbow Life
        add(r, SimpleScript.of(34002992L, act().speed(com.ygocraft.engine.card.SpellSpeed.TWO)
                .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.DAMAGE_BECOMES_LP, (c2, c) -> false)).build()));

        // Sinister Seeds
        add(r, SimpleScript.of(60406591L, act().allowedInDamageStep().specialSummons()
                .condition(ctx -> seedCount(ctx) > 0 && room(ctx))
                .cost(Cost.of(ctx -> seedCount(ctx) > 0, ctx -> ctx.setCostValue(seedCount(ctx))))
                .resolve(ctx -> {
                    for (int i = 0; i < ctx.costValue() && room(ctx); i++)
                        ctx.specialSummonToken(SEED_TOKEN, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }).build()));

        // Hate Buster
        add(r, SimpleScript.of(93895605L, act().inflictsDamage((ctx, p) -> p == ctx.opponent()).threatensMonsters()
                .condition(ctx -> attackDeclaredByOpponent(ctx) && ctx.attackTarget() != null && ctx.attackTarget().isFaceUp()
                        && race(ctx, ctx.attackTarget(), MonsterRace.FIEND))
                .target(Targeting.exactly(2, (ctx, c) -> c == ctx.attacker() || c == ctx.attackTarget()))
                .resolve(ctx -> {
                    CardInstance a = null, mine = null;
                    for (CardInstance t : ctx.targets()) if (t.controller() == ctx.opponent()) a = t; else mine = t;
                    if (a == null || mine == null || !ctx.isStillValidTarget(a) || !ctx.isStillValidTarget(mine)) return;
                    int atk = Math.max(0, ctx.originalAtk(a));
                    boolean gone = ctx.destroy(a);
                    ctx.destroy(mine);
                    if (gone) ctx.inflictDamage(ctx.opponent(), atk);
                }).build()));

        // Chain Material
        add(r, SimpleScript.of(39980304L, act().speed(com.ygocraft.engine.card.SpellSpeed.TWO)
                .condition(ctx -> !ctx.hasAttackedThisTurn(ctx.controller()))
                .cost(com.ygocraft.engine.effect.EffectParts.Cost.of(ctx -> !ctx.hasAttackedThisTurn(ctx.controller()), ctx -> {
                    int p = ctx.controller();                      // « You cannot attack during the turn this card is activated »
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == p);
                }))
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CHAIN_MATERIAL, (c2, c) -> false)).build()));

        // Alchemy Cycle
        add(r, SimpleScript.of(65384019L, act().speed(com.ygocraft.engine.card.SpellSpeed.TWO).drawsCards()
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(CardInstance::isFaceUp))
                .resolve(ctx -> {
                    for (CardInstance m : me(ctx).monsters()) {
                        if (!m.isFaceUp() || ctx.originalAtk(m) <= 0) continue;
                        ctx.setOriginalAtk(m, 0, EffectContext.Until.END_OF_TURN);
                        ctx.whenDestroyedByBattle(m, c2 -> c2.draw(ctx.controller(), 1));
                    }
                }).build()));

        // Cybernetic Hidden Technology
        add(r, SimpleScript.of(92773018L, act().build(),
                EffectDefinition.builder("technology", EffectType.QUICK).destroysTargets().threatensMonsters()
                        .condition(ctx -> up(ctx.source()) && attackDeclaredByOpponent(ctx))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> me(ctx).monsters().stream().filter(m -> m.isFaceUp()
                                && (Filters.hasName(m, "Cyber Dragon") || m.data.monster().frame() == MonsterFrame.FUSION
                                && m.data.text().contains("\"Cyber Dragon\""))).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker()))
                        .resolve(ctx -> { if (up(ctx.source()) && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Dark Spirit Art - Greed
        add(r, SimpleScript.of(38167722L, act().drawsCards()
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(c -> dark(ctx, c) && ctx.canBeTributed(c)).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .condition(ctx -> me(ctx).deck().size() >= 2)
                .resolve(ctx -> {
                    List<CardInstance> spells = foe(ctx).hand().stream().filter(ctx::isSpellCard).toList();
                    if (!spells.isEmpty() && ctx.chooseOption(ctx.opponent(), "ygocraft.option.greed_reveal",
                            List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0) {
                        ctx.reveal(ctx.select(ctx.opponent(), "ygocraft.select.reveal", spells, 1, 1).getFirst());
                        return;
                    }
                    ctx.draw(ctx.controller(), 2);
                }).build()));

        // Dark Illusion
        add(r, SimpleScript.of(5562461L, act().speed(com.ygocraft.engine.card.SpellSpeed.THREE).threatensMonsters()
                .condition(ctx -> {
                    var l = ctx.respondingTo();
                    return l != null && l.targetUids().stream().map(ctx.state()::card).anyMatch(t -> t != null
                            && t.zone() == ZoneType.MONSTER_ZONE && t.isFaceUp() && dark(ctx, t));
                })
                .resolve(ctx -> {
                    var l = ctx.respondingTo();
                    if (l == null) return;
                    ctx.negateActivation(l);
                    if (l.source().zone().isOnField()) ctx.destroy(l.source());
                }).build()));

        // Escape from the Dark Dimension
        add(r, SimpleScript.of(31550470L,
                act().specialSummons().condition(PtdnScriptsD::room)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                                && dark(ctx, c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(ctx.source()) && ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)))
                                ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }).build(),
                EffectDefinition.builder("left", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField())
                        .threatensMonsters()
                        .resolve(ctx -> {
                            int uid = ctx.previousCardCounter(ctx.source(), "linked") - 1;
                            CardInstance t = uid < 0 ? null : ctx.state().card(uid);
                            if (t != null && t.zone() == ZoneType.MONSTER_ZONE) ctx.destroyAndBanish(t);
                        }).build(),
                EffectDefinition.builder("monster_destroyed", TRIGGER)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && ctx.cardCounter(ctx.source(), "linked") == d.uid() + 1)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }).build()));

        // Drastic Drop Off
        add(r, SimpleScript.of(4440873L, act().speed(com.ygocraft.engine.card.SpellSpeed.THREE).makesDiscard()
                .condition(ctx -> !added(ctx).isEmpty())
                .cost(Cost.of(ctx -> !added(ctx).isEmpty(), ctx -> added(ctx).forEach(c -> ctx.setCardCounter(c, "drop", ctx.source().uid + 1))))
                .resolve(ctx -> {
                    List<CardInstance> found = foe(ctx).hand().stream().filter(c -> ctx.cardCounter(c, "drop") == ctx.source().uid + 1).toList();
                    if (!found.isEmpty()) ctx.discard(ctx.select(ctx.opponent(), "ygocraft.select.discard", found, 1, 1).getFirst());
                }).build()));

        // All-Out Attacks
        add(r, SimpleScript.of(30834988L, act().build(),
                EffectDefinition.builder("charge", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type().isSpecial() && up(ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            for (DuelEvent e : ctx.triggerEvents()) {
                                if (!(e instanceof DuelEvent.Summoned s) || !s.type().isSpecial()) continue;
                                CardInstance m = ctx.state().card(s.uid());
                                if (m == null || m.zone() != ZoneType.MONSTER_ZONE || !m.isFaceUp() && m.position() == null) continue;
                                if (m.position() != BattlePosition.FACE_UP_ATTACK) ctx.changePosition(m, BattlePosition.FACE_UP_ATTACK);
                                int uid = m.uid, life = ctx.state().card(uid).incarnation();
                                ctx.restrictThisTurn(RestrictionKind.MUST_ATTACK, (c2, c) -> c.uid == uid && c.incarnation() == life);
                            }
                        }).build()));

        // Double Tag Team
        add(r, SimpleScript.of(67223587L, act().speed(com.ygocraft.engine.card.SpellSpeed.TWO).specialSummons()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.controller()
                        && s.type().isSpecial() && ctx.state().card(s.uid()) != null && gladiator(ctx.state().card(s.uid()))) && room(ctx) && !tag(ctx).isEmpty())
                .resolve(ctx -> {
                    if (!room(ctx) || tag(ctx).isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", tag(ctx), 1, 1).getFirst();
                    boolean fromDeck = c.zone() == ZoneType.DECK;
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Offering to the Snake Deity
        add(r, SimpleScript.of(93217231L, act().speed(com.ygocraft.engine.card.SpellSpeed.TWO).destroysTargets().threatensMonsters()
                .destroysSpellTraps(ctx -> true)
                .target(Targeting.exactly(3, (ctx, c) -> myReptile(ctx, c) || c.zone().isOnField() && c.controller() == ctx.opponent())
                        .withSetRule((ctx, chosen) -> chosen.stream().filter(c -> c.controller() == ctx.controller()).count() == 1
                                && chosen.stream().filter(c -> c.controller() == ctx.opponent()).count() == 2))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())).build()));

        // Cry Havoc!
        add(r, SimpleScript.of(39712330L, act().build(),
                EffectDefinition.builder("havoc", IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.canBanishFromGraveyard() && !normals(ctx).isEmpty()
                                && me(ctx).graveyard().stream().anyMatch(c -> c.data.isMonster()))
                        .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> grave(ctx, c -> c.data.isMonster()), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> ctx.normalSummonNow(c -> c.data.monster().frame() == MonsterFrame.NORMAL)).build()));

        // Transmigration Break
        add(r, SimpleScript.of(66100045L, act().build(), rule("banish", RestrictionKind.GRAVEYARD_TO_DECK_BANISHED, (ctx, c) -> false)));

        // Fine : défaussez 2 cartes.
        add(r, SimpleScript.of(92595643L, act().makesDiscard().condition(ctx -> me(ctx).hand().stream().filter(c -> c != ctx.source()).count() >= 2)
                .resolve(ctx -> {
                    List<CardInstance> hand = me(ctx).hand().stream().filter(c -> c != ctx.source()).toList();
                    if (hand.size() >= 2) ctx.select("ygocraft.select.discard", hand, 2, 2).forEach(ctx::discard);
                }).build()));

        // Metal Reflect Slime
        MonsterData slime = new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.WATER, MonsterRace.AQUA, 10, 0, 3000);
        add(r, SimpleScript.of(26905245L, trapMonster(slime),
                rule("still", RestrictionKind.CANNOT_ATTACK, Filters.self())));

        // Zoma the Spirit
        MonsterData zoma = new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.DARK, MonsterRace.ZOMBIE, 4, 1800, 500);
        add(r, SimpleScript.of(79852326L, act().specialSummons().condition(PtdnScriptsD::room)
                .resolve(ctx -> {
                    if (!ctx.specialSummonAsTrapMonster(zoma, BattlePosition.FACE_UP_DEFENSE)) return;
                    ctx.whenDestroyedByBattle(ctx.state().card(ctx.source().uid), c2 -> {
                        CardInstance a = c2.attacker(), t = c2.attackTarget();
                        CardInstance killer = a != null && a.uid != ctx.source().uid ? a : t;
                        if (killer != null) c2.inflictDamage(c2.opponent(), Math.max(0, c2.effectiveAtk(killer)));
                    });
                }).build()));

        // Call of the Earthbound
        add(r, SimpleScript.of(65743242L, act()
                .condition(ctx -> attackDeclaredByOpponent(ctx) && !retargets(ctx).isEmpty())
                .resolve(ctx -> {
                    if (retargets(ctx).isEmpty()) return;
                    ctx.retargetAttack(ctx.select("ygocraft.select.attack_target", retargets(ctx), 1, 1).getFirst());
                }).build()));
    }

    private static EffectDefinition trapMonster(MonsterData as) {
        return act().specialSummons().condition(PtdnScriptsD::room)
                .resolve(ctx -> ctx.specialSummonAsTrapMonster(as, BattlePosition.FACE_UP_DEFENSE)).build();
    }

    private static List<CardInstance> stored(EffectContext ctx) {
        return me(ctx).spellTraps().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.data.isMonster() && crystal(c)).toList();
    }

    /** 1 Jeton par tranche de 500 dommages du combat où votre monstre en Attaque a été détruit. */
    private static int seedCount(EffectContext ctx) {
        int damage = ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller())
                .mapToInt(e -> ((DuelEvent.BattleDamage) e).amount()).sum();
        boolean lost = ctx.recentEvents().stream().anyMatch(e -> {
            if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return false;
            CardInstance c = ctx.state().card(d.uid());
            return c != null && c.owner == ctx.controller() && ctx.battleDestructionPosition(c) == BattlePosition.FACE_UP_ATTACK;
        });
        return lost ? damage / 500 : 0;
    }

    private static List<CardInstance> added(EffectContext ctx) {
        return ctx.recentEvents().stream().map(e -> e instanceof DuelEvent.CardDrawn d && d.player() == ctx.opponent() ? ctx.state().card(d.uid())
                        : e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.DECK && m.to() == ZoneType.HAND ? ctx.state().card(m.uid()) : null)
                .filter(c -> c != null && c.zone() == ZoneType.HAND && c.owner == ctx.opponent()).distinct().toList();
    }

    private static List<CardInstance> tag(EffectContext ctx) {
        return java.util.stream.Stream.of(me(ctx).hand(), me(ctx).deck()).flatMap(List::stream)
                .filter(c -> gladiator(c) && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean myReptile(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller() && race(ctx, c, MonsterRace.REPTILE);
    }

    private static List<CardInstance> normals(EffectContext ctx) {
        return ctx.normalSummonableNow().stream().filter(c -> c.data.monster().frame() == MonsterFrame.NORMAL).toList();
    }

    private static List<CardInstance> retargets(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c != ctx.attackTarget() && ctx.canRetargetAttack(c)).toList();
    }
}
