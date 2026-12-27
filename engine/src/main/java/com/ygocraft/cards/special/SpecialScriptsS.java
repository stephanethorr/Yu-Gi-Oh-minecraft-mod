package com.ygocraft.cards.special;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.card.SpellSpeed;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Février à avril 2006 : Sneak Peek SOI, Duelist Pack SE, WC 2006, Starter Deck 2006, Duelist League 10, Tournament Pack 8. */
final class SpecialScriptsS {
    private SpecialScriptsS() {}

    static final CardData BLOCK_TOKEN = CardData.monster(48115278L, "Block Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.ROCK, 4, 1000, 1500), "");
    private static final long GARMA_SWORD = 90844184L, HELIOS = 54493213L;
    /** « … return … to the hand » dans le texte : un effet qui ferait revenir une carte du Terrain dans la main. */
    private static final Pattern BOUNCE = Pattern.compile("(?i)returns?\\b[^.]*\\bto (the|its owner's|their owners?'?|their) hands?");

    static void register(CardScriptRegistry r) {
        // Ancient Lamp — La Jinn depuis la main ; retourné par l'attaque : l'attaquant frappe un monstre de son camp.
        r.register(new SimpleScript(54912977L, List.of(
                EffectDefinition.builder("jinn", IGNITION).specialSummons()
                        .condition(ctx -> faceUp(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && !jinn(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!faceUp(ctx.source()) || jinn(ctx).isEmpty()) return;
                            CardInstance m = jinn(ctx).getFirst();
                            ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                        }).build(),
                EffectDefinition.builder("lamp", EffectType.QUICK).speed(SpellSpeed.TWO)
                        .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION
                                && ctx.attackTarget() == ctx.source() && ctx.attackTargetWasFaceDown()
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && c != ctx.attacker()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.retargetAttackToOwn(ctx.target(0)); })
                        .allowedInDamageStep().build())));

        // Blockman — Sacrifié : un Jeton Bloc par tour passé face recto chez vous.
        r.register(new SimpleScript(48115277L, List.of(
                EffectDefinition.builder("count", CONTINUOUS).onEvent((ctx, e) -> {
                    int turn = ctx.state().turnNumber();
                    if (!faceUp(ctx.source()) || ctx.state().turnPlayer() != ctx.controller()
                            || ctx.cardCounter(ctx.source(), "block_turn") == turn) return;
                    ctx.setCardCounter(ctx.source(), "block_turn", turn);
                    ctx.setCardCounter(ctx.source(), "blocks", ctx.cardCounter(ctx.source(), "blocks") + 1);
                }).build(),
                EffectDefinition.builder("build", IGNITION).specialSummons()
                        .condition(ctx -> faceUp(ctx.source()) && blocks(ctx) >= 1 && blocks(ctx) <= freeZones(ctx) + 1)
                        .cost(Cost.of(ctx -> ctx.canBeTributed(ctx.source()), ctx -> {
                            ctx.setCostValue(blocks(ctx));
                            ctx.tribute(ctx.source());
                        }))
                        .resolve(ctx -> {
                            for (int i = 0; i < ctx.costValue(); i++) {
                                List<CardInstance> before = me(ctx).monsters();
                                if (!ctx.specialSummonToken(BLOCK_TOKEN, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) break;
                                me(ctx).monsters().stream().filter(t -> !before.contains(t))
                                        .forEach(t -> ctx.forbidAttackUntilTurn(t, Integer.MAX_VALUE));
                            }
                        }).build())));

        // Treasure Map — en réponse à un effet qui la ferait revenir en main : piochez 2, défaussez 1.
        r.register(SimpleScript.of(54762426L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards().makesDiscard()
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && link != null && me(ctx).deck().size() >= 2
                            && BOUNCE.matcher(link.source().data.text()).find()
                            && (link.targetUids().isEmpty() || link.targetUids().contains(ctx.source().uid));
                })
                .resolve(ctx -> {
                    ctx.draw(ctx.controller(), 2);
                    if (me(ctx).hand().isEmpty()) return;
                    ctx.then();
                    ctx.discardRandom(ctx.controller(), 1);
                }).build()));

        // Hero Spirit — un « Elemental HERO » perdu au combat ce tour : aucun dommage de combat d'un monstre adverse.
        r.register(SimpleScript.of(81167171L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().phase() == Phase.BATTLE && ctx.myMonstersDestroyedByBattleThisTurn().stream()
                        .anyMatch(c -> Filters.isArchetype(c, "Elemental HERO")) && !theirs(ctx).isEmpty())
                .resolve(ctx -> {
                    if (theirs(ctx).isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.no_damage_monster", theirs(ctx), 1, 1).getFirst();
                    ctx.restrictThisTurn(EffectParts.RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, (c2, c) -> c == m);
                }).build()));

        // Golden Homunculus — +300 ATK/DEF par carte bannie à vous.
        r.register(SimpleScript.of(27408609L, EffectDefinition.builder("gold", CONTINUOUS).scalingAura(Filters.self(),
                ctx -> 300 * me(ctx).banished().size(), ctx -> 300 * me(ctx).banished().size()).build()));

        // Helios — ATK/DEF = monstres bannis x100.
        r.register(SimpleScript.of(HELIOS, EffectDefinition.builder("sun", CONTINUOUS)
                .originalStats(ctx -> 100 * banishedMonsters(ctx), ctx -> 100 * banishedMonsters(ctx)).build()));

        // Helios Duo Megistus — en Sacrifiant Helios (ou Invoqué normalement) ; x200 ; revient en End Phase avec +300.
        r.register(new SimpleScript(80887952L, List.of(
                EffectDefinition.builder("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1
                        && Filters.hasName(mats.getFirst(), "Helios - The Primordial Sun")).build(),
                EffectDefinition.builder("suns", CONTINUOUS)
                        .originalStats(ctx -> 200 * banishedMonsters(ctx), ctx -> 200 * banishedMonsters(ctx)).build(),
                EffectDefinition.builder("rise", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.atEndPhase(end -> {
                            CardInstance self = end.source();
                            if (self.zone() == ZoneType.GRAVEYARD && end.specialSummon(self, end.controller(), BattlePosition.FACE_UP_ATTACK))
                                end.modifyStats(self, 300, 300);
                        })).build())));

        // Skelengel — FLIP : piochez 1 carte.
        r.register(SimpleScript.of(60694662L, EffectDefinition.builder("flip", EffectType.FLIP).drawsCards()
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        // Breath of Light — détruisez tous les monstres Rocher face recto.
        r.register(SimpleScript.of(20101223L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !rocks(ctx).isEmpty())
                .resolve(ctx -> ctx.destroyAll(rocks(ctx))).build()));

        // Garma Sword (Rituel) et sa Magie.
        r.register(SimpleScript.of(GARMA_SWORD));
        r.register(com.ygocraft.cards.mrl.MrlScripts.ritualSpell(78577570L, GARMA_SWORD));

        // Magical Arm Shield — prenez un autre monstre adverse jusqu'à la fin de la Battle Phase : il est attaqué à la place.
        r.register(SimpleScript.of(96008713L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> com.ygocraft.cards.mrd.MrdScripts.opponentJustAttacked(ctx) && !me(ctx).monsters().isEmpty()
                        && me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && c.controller() == ctx.opponent() && c != ctx.attacker()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int from = t.controller(), inc = t.incarnation();
                    if (!ctx.takeControl(t, EffectContext.Until.END_OF_BATTLE_PHASE)) return;
                    ctx.atEndOfBattlePhase(later -> {
                        if (t.zone() == ZoneType.MONSTER_ZONE && t.incarnation() == inc) later.giveControl(t, from);
                    });
                    ctx.retargetAttack(t);
                }).build()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean faceUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static List<CardInstance> jinn(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> Filters.hasName(c, "La Jinn the Mystical Genie of the Lamp")
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static int blocks(EffectContext ctx) { return ctx.cardCounter(ctx.source(), "blocks"); }

    private static int freeZones(EffectContext ctx) {
        return (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
    }

    private static List<CardInstance> theirs(EffectContext ctx) { return ctx.state().player(ctx.opponent()).monsters(); }

    private static int banishedMonsters(EffectContext ctx) {
        return (int) Stream.of(0, 1).flatMap(p -> ctx.state().player(p).banished().stream())
                .filter(c -> c.data.isMonster() && c.isFaceUp()).count();
    }

    private static List<CardInstance> rocks(EffectContext ctx) {
        return Stream.of(0, 1).flatMap(p -> ctx.state().player(p).monsters().stream())
                .filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.ROCK).toList();
    }
}
