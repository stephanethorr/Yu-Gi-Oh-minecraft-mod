package com.ygocraft.cards.genf;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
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
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import java.util.List;

/** Generation Force, lot F. */
final class GenfScriptsF {
    private GenfScriptsF() {}

    static void register(CardScriptRegistry r) {
        // Xyz Veil — vos Xyz avec Matériel (des deux côtés) ne peuvent pas être ciblés.
        r.register(SimpleScript.of(96457619L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("veil", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED,
                        (ctx, c) -> up(c) && isXyz(c) && ctx.overlayCount(c) > 0).build()));

        // Gagaga Magician — déclare un Niveau de 1 à 8 ; 1 seul par joueur ; pas de Synchro (MaterialRules).
        r.register(SimpleScript.of(26082117L,
                on("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false).build(),
                on("level", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.declaring("ygocraft.select.declare_level",
                                ctx -> java.util.stream.IntStream.rangeClosed(1, 8).mapToObj(i -> "number:" + i).toList()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.setLevelThisTurn(ctx.source(), ctx.costValue() + 1); }).build()));

        // Gogogo Golem
        r.register(SimpleScript.of(62476815L, on("rock", EffectType.CONTINUOUS).restriction(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE,
                (ctx, c) -> c == ctx.source() && !c.position().isAttack()).build()));

        // Number 17: Leviathan Dragon
        r.register(SimpleScript.of(69610924L,
                on("surge", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 500, 0); }).build(),
                on("moored", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK_DIRECTLY,
                        (ctx, c) -> c == ctx.source() && ctx.overlayCount(c) == 0).build()));

        // Number 34: Terror-Byte
        r.register(SimpleScript.of(32003338L, on("hack", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.controlCanChange())
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.position().isAttack() && ctx.levelAtMost(c, 4)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (valid(ctx, t)) ctx.takeControl(t, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Utopian Aura
        r.register(SimpleScript.of(59070329L, on("activate", EffectType.CARD_ACTIVATION)
                .cost(Cost.choose("ygocraft.select.detach", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .flatMap(c -> c.overlayUnits().stream()).toList(), 1, (ctx, l) -> ctx.detachMaterial(l.getFirst())))
                .resolve(ctx -> {
                    var xyz = ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && isXyz(c))
                            .map(c -> c.uid + ":" + c.incarnation()).toList();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (c2, c) -> xyz.contains(c.uid + ":" + c.incarnation()));
                }).build()));

        // Blizzard Princess — 1 Sacrifice si c'est un Magicien ; après son Invocation Normale, l'adversaire n'active plus de Magie/Piège ce tour.
        r.register(SimpleScript.of(28348537L,
                on("one_tribute", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_TRIBUTE_ONE_IF,
                        (ctx, c) -> ctx.race(c) == MonsterRace.SPELLCASTER).build(),
                on("freeze", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                            && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE)) {
                        int opp = ctx.opponent();
                        ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED,
                                (c2, c) -> c.controller() == opp && (c.data.isSpell() || c.data.isTrap()));
                    }
                }).build()));

        // Spawn Alligator
        r.register(SimpleScript.of(39984786L, on("return", EffectType.TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source())
                        && ctx.summonedThisTurn(ctx.source()) && ctx.wasTributeSummoned(ctx.source())
                        && ctx.tributesOf(ctx.source()).stream().anyMatch(c -> ctx.race(c) == MonsterRace.REPTILE))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && ctx.tributesOf(ctx.source()).contains(c)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));

        // Saambell the Summoner
        r.register(SimpleScript.of(45282603L, on("call", EffectType.IGNITION).specialSummons()
                .condition(ctx -> up(ctx.source()) && !ctx.usedWhileFaceUp("call")
                        && ctx.state().player(ctx.controller()).roomForMonster(-1) && !sameLevel(ctx).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedWhileFaceUp("call")))
                .resolve(ctx -> {
                    if (!up(ctx.source()) || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    var found = sameLevel(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }).build()));

        // Flyfang
        r.register(SimpleScript.of(11954712L,
                on("pierce", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING, (ctx, c) -> c == ctx.source()).build(),
                on("track", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent() && b.amount() > 0)
                        ctx.setCardCounter(ctx.source(), "bitten", ctx.state().turnNumber());
                }).build(),
                on("dive", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                                && up(ctx.source()) && ctx.cardCounter(ctx.source(), "bitten") == ctx.state().turnNumber())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.banishUntilNextStandby(ctx.source(), ctx.controller()); }).build()));

        // Infected Mail
        r.register(SimpleScript.of(6430659L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("mail", EffectType.IGNITION).oncePerTurn()
                        .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && ctx.levelAtMost(c, 4)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!valid(ctx, t)) return;
                            int inc = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (c2, c) -> c == t && c.incarnation() == inc);
                            ctx.atEndOfBattlePhase(later -> { if (up(t) && t.incarnation() == inc) later.sendToGraveyard(t); });
                        }).build()));

        // Time Escaper
        r.register(SimpleScript.of(73625877L, on("escape", EffectType.QUICK).fromHand()
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.discard(ctx.source())))
                .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && ctx.race(c) == MonsterRace.PSYCHIC))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (valid(ctx, t)) ctx.banishUntilNextStandby(t, ctx.controller());
                }).build()));

        // Tyrant's Tummyache
        r.register(SimpleScript.of(48357738L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters(), 1,
                                (ctx, l) -> l.forEach(ctx::tribute)))
                        .build(),
                on("no_big", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                        (ctx, c) -> c.data.isMonster() && ctx.level(c) >= 6).build(),
                on("full", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS,
                        (ctx, c) -> ctx.state().player(ctx.controller()).hand().size() < 3).build()));

        // Ghost Ship
        r.register(SimpleScript.of(33347467L, on("banish", EffectType.CONTINUOUS)
                .banishingProcedure(1, (ctx, c) -> c.data.isMonster() && c.data.monster().attribute() == Attribute.LIGHT).build()));

        // Wonder Wand
        r.register(SimpleScript.of(67775894L,
                MrdScripts.equipActivation((ctx, c) -> ctx.race(c) == MonsterRace.SPELLCASTER, 500, 0),
                LobScripts.equipOnlyTo((ctx, c) -> ctx.race(c) == MonsterRace.SPELLCASTER),
                on("draw", EffectType.IGNITION).drawsCards()
                        .condition(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 2)
                        .cost(Cost.sending(Cost.of(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && m.controller() == ctx.controller();
                        }, ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            ctx.sendToGraveyard(ctx.source());
                            ctx.sendToGraveyard(m);
                        }), ctx -> java.util.Arrays.asList(ctx.source(), ctx.equippedMonster(ctx.source()))))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build()));

        // Cracking
        r.register(SimpleScript.of(32835363L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("crack", EffectType.TRIGGER).oncePerTurn().inflictsDamage((ctx, p) -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.from() == ZoneType.MONSTER_ZONE && monster(ctx, s.uid()))
                        .resolve(ctx -> ctx.triggerEvents().stream()
                                .filter(e -> e instanceof DuelEvent.SentByEffect s && s.from() == ZoneType.MONSTER_ZONE && monster(ctx, s.uid()))
                                .map(e -> ctx.state().card(((DuelEvent.SentByEffect) e).uid()).owner).distinct().toList()
                                .forEach(p -> ctx.inflictDamage(p, 800))).build()));

        // Poki Draco
        r.register(SimpleScript.of(8175346L, on("search", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL)
                .condition(ctx -> !pokis(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = pokis(ctx);
                    if (found.isEmpty()) return;
                    ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Painful Return — l'adversaire choisit un monstre de votre Cimetière, rendu à la End Phase.
        r.register(SimpleScript.of(57902193L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !graveMonsters(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = graveMonsters(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select(ctx.opponent(), "ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    int inc = c.incarnation();
                    ctx.atEndPhase(later -> { if (c.zone() == ZoneType.GRAVEYARD && c.incarnation() == inc) later.returnToHand(c); });
                }).build()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mineUp(EffectContext ctx, CardInstance c) { return up(c) && c.controller() == ctx.controller(); }

    private static boolean valid(EffectContext ctx, CardInstance t) { return ctx.isStillValidTarget(t) && up(t); }

    private static boolean isXyz(CardInstance c) { return c.data.isMonster() && c.data.monster().isXyz(); }

    private static boolean monster(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.data.isMonster() && !c.isToken();
    }

    private static List<CardInstance> sameLevel(EffectContext ctx) {
        int level = ctx.level(ctx.source());
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.level(c) == level && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> pokis(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> Filters.hasName(c, "Poki Draco")).toList();
    }

    private static List<CardInstance> graveMonsters(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster()).toList();
    }
}
