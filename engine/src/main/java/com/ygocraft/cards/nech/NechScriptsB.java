package com.ygocraft.cards.nech;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.FLIP;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** The New Challengers, lot B. */
final class NechScriptsB {
    private NechScriptsB() {}

    private static final String GEARGIA = "Geargia";
    private static final String SAMURAI = "Superheavy Samurai";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.controller() == ctx.controller(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean geargia(CardInstance c) { return Filters.isArchetype(c, GEARGIA); }

    private static boolean samurai(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && mine(ctx, c) && Filters.isArchetype(c, SAMURAI);
    }

    static void register(CardScriptRegistry r) {
        geargia(r);
        superheavy(r);
        others(r);
    }

    // ---------------------------------------------------------------- Geargia

    private static List<CardInstance> mk3Pool(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        List<CardInstance> all = new ArrayList<>(p.hand());
        all.addAll(p.graveyard());
        return all.stream().filter(c -> c.data.isMonster() && geargia(c) && !Filters.hasName(c, "Geargiano Mk-III")
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static List<CardInstance> augerPool(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().level() == 4 && c.data.monster().attribute() == Attribute.EARTH
                && c.data.monster().race() == MonsterRace.MACHINE && !Filters.hasName(c, "Geargiauger")).toList();
    }

    private static int otherGeargias(EffectContext ctx) {
        return (int) ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c != ctx.source() && c.isFaceUp() && geargia(c)).count();
    }

    private static List<CardInstance> spellTraps(EffectContext ctx) {
        List<CardInstance> all = new ArrayList<>();
        for (int p = 0; p < 2; p++) all.addAll(ctx.state().player(p).spellTraps());   // Zone Terrain et Pièges-Monstres compris
        return all;
    }

    /** L'attaque en cours implique un de mes monstres Machine. */
    private static boolean machineBattle(EffectContext ctx) {
        for (CardInstance c : new CardInstance[]{ctx.attacker(), ctx.attackTarget()})
            if (c != null && mine(ctx, c) && monsterUp(c) && ctx.race(c) == MonsterRace.MACHINE) return true;
        return false;
    }

    private static int battleId(EffectContext ctx) { return ctx.state().turnNumber() * 1000 + ctx.attacker().uid; }

    private static void geargia(CardScriptRegistry r) {
        // Geargiano Mk-III — Invoquée par l'effet d'une « Geargia » : 1 « Geargia » (main/Cimetière) en Défense, effets annulés.
        card(r, 45286019L, on("assemble", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || !s.type().isSpecial()) return false;
                    CardInstance by = ctx.specialSummonedByEffectOf(ctx.source());
                    return by != null && geargia(by);
                })
                .condition(ctx -> room(ctx) && !mk3Pool(ctx).isEmpty())
                .cost(Cost.of(ctx -> !ctx.specialSummonedOutsideArchetypeThisTurn(ctx.controller(), GEARGIA),
                        ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                (c2, c) -> !geargia(c))))
                .resolve(ctx -> {
                    List<CardInstance> pool = mk3Pool(ctx);
                    if (pool.isEmpty() || !room(ctx)) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
                    if (ctx.specialSummon(m, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) ctx.negateEffects(m);
                }));

        // Geargiattacker — se retourne ; FLIP : détruit des Magies/Pièges, au plus le nombre d'autres « Geargia ».
        card(r, 72370114L,
                on("fold", IGNITION).oncePerTurn().condition(ctx -> monsterUp(ctx.source()))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); }),
                on("unfold", FLIP).optional().destroysSpellTraps(ctx -> true)
                        .condition(ctx -> otherGeargias(ctx) > 0 && !spellTraps(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = spellTraps(ctx);
                            int max = Math.min(otherGeargias(ctx), pool.size());
                            if (max > 0) ctx.destroyAll(ctx.select("ygocraft.select.destroy", pool, 1, max));
                        }));

        // Geargiauger — Invocation Normale : cherche 1 Machine TERRE de Niveau 4 ; puis ni attaque ni Spéciale hors Machine.
        card(r, 47687766L, on("search", TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().usesNormalSummon())
                .condition(ctx -> !augerPool(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = augerPool(ctx);
                    if (!found.isEmpty()) {
                        ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                        ctx.shuffleDeck(ctx.controller());
                    }
                    int me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.controller() == me);
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                            (c2, c) -> c2.race(c) != MonsterRace.MACHINE);
                }));

        // Geargiagear Gigant XG — pendant la Battle Step : annule et fait taire l'adversaire ; quitte le Terrain : récupère.
        card(r, 19891310L,
                on("negate_lock", QUICK)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.state().phase() == Phase.BATTLE
                                && ctx.state().battleStep() == BattleStep.BATTLE && ctx.attacker() != null && machineBattle(ctx)
                                && ctx.cardCounter(ctx.source(), "battle") != battleId(ctx))   // EDOPro : une fois par combat
                        .cost(Cost.detachAnd(1, ctx -> true, ctx -> ctx.setCardCounter(ctx.source(), "battle", battleId(ctx))))
                        .resolve(ctx -> {
                            int foe = ctx.opponent();
                            List<CardInstance> theirs = new ArrayList<>(ctx.state().player(foe).monsters());
                            spellTraps(ctx).stream().filter(c -> c.controller() == foe).forEach(theirs::add);
                            theirs.stream().filter(CardInstance::isFaceUp).forEach(ctx::negateEffectsUntilDamageStepEnds);
                            ctx.muteUntilDamageStepEnds(foe);
                        }),
                on("parting", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField() && m.to() != ZoneType.OVERLAY && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD
                                && c.owner == ctx.controller() && geargia(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));
    }

    // ---------------------------------------------------------------- Superheavy Samurai

    private static List<CardInstance> standing(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> samurai(ctx, c) && c.position() == BattlePosition.FACE_UP_ATTACK).toList();
    }

    private static boolean worn(EffectContext ctx, CardInstance c) {
        return ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && Integer.valueOf(c.uid).equals(ctx.source().equippedToUid());
    }

    /** « You can target 1 "Superheavy Samurai" monster you control; equip this monster from your hand or your side of the field. » */
    private static EffectDefinition.Builder equip(String key, ZoneType from) {
        return on(key, IGNITION)
                .condition(ctx -> ctx.source().zone() == from && ctx.source().isFaceUp() == (from == ZoneType.MONSTER_ZONE)
                        && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && samurai(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), self = ctx.source();
                    if (self.zone() != from) return;
                    if (ctx.isStillValidTarget(t) && samurai(ctx, t) && ctx.equipMonster(self, t)) {
                        ctx.setCardCounter(self, "by_effect", 1);
                        return;
                    }
                    ctx.sendToGraveyard(self);                       // EDOPro : impossible à équiper → Cimetière
                });
    }

    private static void soul(CardScriptRegistry r, long id, int def, EffectDefinition.Builder... more) {
        List<EffectDefinition.Builder> all = new ArrayList<>(List.of(equip("equip_hand", ZoneType.HAND).fromHand(),
                equip("equip_field", ZoneType.MONSTER_ZONE),
                on("def", CONTINUOUS).scalingAura(NechScriptsB::worn, ctx -> 0, ctx -> def)));
        all.addAll(List.of(more));
        card(r, id, all.toArray(new EffectDefinition.Builder[0]));
    }

    private static List<CardInstance> breakers(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> Filters.hasName(c, "Superheavy Samurai Soulbreaker Armor")).toList();
    }

    private static void superheavy(CardScriptRegistry r) {
        // Kabuto — l'adversaire Invoque Spécialement : vos « Superheavy » en Attaque passent en Défense, +500 DEF.
        card(r, 41307269L, on("brace", TRIGGER).optional()
                .when((ctx, e) -> monsterUp(ctx.source()) && e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                        && s.type().isSpecial())
                .condition(ctx -> monsterUp(ctx.source()) && !standing(ctx).isEmpty())
                .resolve(ctx -> {
                    for (CardInstance c : standing(ctx)) {
                        ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE);
                        if (c.position() == BattlePosition.FACE_UP_DEFENSE) ctx.modifyStatsUntil(c, 0, 500, EffectContext.Until.END_OF_TURN);
                    }
                }));

        // Scales — depuis la main si l'adversaire a 2+ monstres et vous aucun ; Invoquée : ranime un « Superheavy » (Niv. ≤ 4).
        CardFilter revivable = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && Filters.isArchetype(c, SAMURAI) && ctx.levelAtMost(c, 4) && !Filters.hasName(c, "Superheavy Samurai Scales")
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
        card(r, 78391364L,
                on("procedure", CONTINUOUS).procedure(new EffectParts.SummonProcedure(new EffectParts.NoMaterials(
                        ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()
                                && ctx.state().player(ctx.opponent()).monsters().size() >= 2), true)),
                on("weigh", TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        .condition(NechScriptsB::room)
                        .target(Targeting.exactly(1, revivable))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Soulshield Wall — +1200 DEF ; porteur ciblé par une attaque : envoyez-la, annulez l'attaque, sa DEF devient 0.
        soul(r, 31181711L, 1200, on("wall_block", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> {
                    int t = e instanceof DuelEvent.AttackDeclared a ? a.targetUid()
                            : e instanceof DuelEvent.AttackRedirected b ? b.targetUid() : -1;
                    return t >= 0 && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp()
                            && Integer.valueOf(t).equals(ctx.source().equippedToUid()) && ctx.cardCounter(ctx.source(), "by_effect") == 1;
                })
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().equippedToUid() != null,
                        ctx -> {
                            ctx.setCostValue(ctx.source().equippedToUid());
                            ctx.sendToGraveyard(ctx.source());
                        })))
                .resolve(ctx -> {
                    CardInstance wearer = ctx.state().card(ctx.costValue());
                    if (ctx.negateAttack() && wearer != null && monsterUp(wearer)) ctx.setFinalDef(wearer, 0);
                }));

        // Soulbreaker Armor — −1000 DEF, indestructible au combat ; Cimetière : bannissez toutes les copies, dommages = écart de DEF.
        soul(r, 77679716L, -1000,
                on("guard", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, NechScriptsB::worn),
                on("grave_break", IGNITION).inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                                ctx -> breakers(ctx).forEach(ctx::banish))))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && Filters.isArchetype(c, SAMURAI)
                                && ctx.effectiveDef(c) < ctx.originalDef(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                            int gap = Math.abs(ctx.originalDef(t) - ctx.effectiveDef(t));
                            if (gap > 0) ctx.inflictDamage(ctx.opponent(), gap);
                        }));

        // Soulbang Cannon — +1000 DEF ; Cimetière, Battle Phase : annule un effet adverse, balaie le Terrain, 1000 à chacun.
        soul(r, 3064425L, 1000, on("grave_cannon", QUICK).allowedInDamageStep().inflictsDamage(DamageThreat.BOTH)
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().phase() == Phase.BATTLE
                        && ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent()
                        && ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> samurai(ctx, c) && c.position() == BattlePosition.FACE_UP_DEFENSE))
                .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                        ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null || !ctx.negateActivationOnly(link)) return;
                    if (!ctx.destroyAnywhere(link.source())) return;
                    ctx.then();
                    List<CardInstance> all = List.copyOf(ctx.state().monstersOnField());
                    if (all.isEmpty()) return;
                    var lives = all.stream().map(CardInstance::incarnation).toList();
                    ctx.destroyAll(all);
                    for (int i = 0; i < all.size(); i++)
                        if (all.get(i).incarnation() != lives.get(i) || all.get(i).zone() != ZoneType.MONSTER_ZONE) {
                            ctx.inflictDamage(ctx.controller(), 1000);
                            ctx.inflictDamage(ctx.opponent(), 1000);
                            return;
                        }
                }));
    }

    // ---------------------------------------------------------------- Autres

    private static List<CardInstance> extra(EffectContext ctx, int player) {
        return List.copyOf(ctx.state().player(player).extraDeck());
    }

    private static List<CardInstance> field(EffectContext ctx) {
        List<CardInstance> all = new ArrayList<>(ctx.state().monstersOnField());
        all.addAll(spellTraps(ctx));
        return all;
    }

    /** Sacrifice de Strike of the Monarchs : il doit rester une cible face recto (ni lui, ni ses Équipements, ni la Magie). */
    private static boolean monarchCost(EffectContext ctx, CardInstance m) {
        if (!monsterUp(m) || ctx.level(m) < 5 || ctx.cardCounter(m, EffectContext.NORMAL_SUMMONED_COUNTER) != 1) return false;
        return field(ctx).stream().anyMatch(c -> c != m && c != ctx.source() && c.isFaceUp()
                && !Integer.valueOf(m.uid).equals(c.equippedToUid()));
    }

    private static List<String> attributes() {
        return Arrays.stream(Attribute.values()).map(a -> "ygocraft.attribute." + a.name().toLowerCase(Locale.ROOT)).toList();
    }

    private static boolean nobleArms(EffectContext ctx, CardInstance c) {
        return c.data.isSpell() && c.data.spellType() == SpellType.EQUIP && Filters.isArchetype(c, "Noble Arms")
                && ctx.state().player(ctx.controller()).spellTraps().stream()
                .noneMatch(s -> s.isFaceUp() && s.data.name().equals(c.data.name()) && c.data.text().startsWith("You can only control 1"));
    }

    private static boolean nobleKnight(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "Noble Knight") && ctx.canBeSpecialSummoned(c);
    }

    /** « 1 appropriate monster » : les « Noble Arms » s'équipent à un Guerrier, sauf Excaliburn (à un « Noble Knight »). */
    private static boolean fits(EffectContext ctx, CardInstance arms, CardInstance knight) {
        return ctx.race(knight) == MonsterRace.WARRIOR || arms.data.text().contains("Equip only to a \"Noble Knight\"");
    }

    private static List<CardInstance> graveyard(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static List<CardInstance> clay(EffectContext ctx, String name) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && Filters.hasName(c, name)
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static List<CardInstance> steam(EffectContext ctx) {
        if (!monsterUp(ctx.source())) return List.of();
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(s -> ctx.synchroMaterialSets(s).stream().anyMatch(m -> m.contains(ctx.source()))).toList();
    }

    private static void others(CardScriptRegistry r) {
        // Zaborg the Mega Monarch
        card(r, 87602890L,
                on("one_tribute", CONTINUOUS).restriction(RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> ctx.wasTributeSummoned(c)),
                on("one_tribute_set", CONTINUOUS).restriction(RestrictionKind.MAY_SET_WITH_ONE_TRIBUTE_TOO, (ctx, c) -> false),
                on("bolt", TRIGGER).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            boolean light = monsterUp(t) ? ctx.hasAttribute(t, Attribute.LIGHT)
                                    : t.data.monster().attribute() == Attribute.LIGHT;
                            var md = t.data.monster();
                            int n = md.rank() > 0 ? md.rank() : md.level();   // Niveau ou Rang d'origine
                            if (!ctx.destroy(t) || !light || n <= 0) return;
                            ctx.then();
                            boolean iChoose = ctx.tributesOf(ctx.source()).stream()
                                    .anyMatch(c -> ctx.tributedAttribute(c) == Attribute.LIGHT);
                            List<CardInstance> own = extra(ctx, ctx.controller()), theirs = extra(ctx, ctx.opponent());
                            List<CardInstance> sent = new ArrayList<>();
                            if (!own.isEmpty()) sent.addAll(own.size() <= n ? own
                                    : ctx.select("ygocraft.select.send_to_grave", own, n, n));
                            if (!theirs.isEmpty()) {
                                int k = Math.min(n, theirs.size());
                                sent.addAll(iChoose ? ctx.selectRevealed("ygocraft.select.send_to_grave", theirs, k, k)
                                        : theirs.size() <= n ? theirs
                                        : ctx.select(ctx.opponent(), "ygocraft.select.send_to_grave", theirs, k, k));
                            }
                            sent.forEach(ctx::sendToGraveyard);
                        }));

        // Jormungardr the Nordic Serpent
        EffectParts.Condition aesir = ctx -> ctx.state().monstersOnField().stream()
                .anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, "Aesir"));
        card(r, 64203620L,
                on("procedure", CONTINUOUS).procedure(new EffectParts.SummonProcedure(new EffectParts.NoMaterials(aesir),
                        false, 0, null, false, true)),
                on("lands", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_IN_DEFENSE, Filters.self()),
                on("properly", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                on("needs_aesir", CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> aesir.test(ctx)),
                on("venom", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid
                                && p.from() == BattlePosition.FACE_UP_DEFENSE && p.position() == BattlePosition.FACE_UP_ATTACK
                                && monsterUp(ctx.source()) && !ctx.usedWhileFaceUp("venom"))
                        .cost(Cost.of(ctx -> !ctx.usedWhileFaceUp("venom"), ctx -> ctx.markUsedWhileFaceUp("venom")))
                        .resolve(ctx -> ctx.inflictDamage(ctx.controller(), 3000)));

        // Strike of the Monarchs
        card(r, 5795980L,
                on("activate", CARD_ACTIVATION).drawsCards()
                        .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> monarchCost(ctx, c)).toList(), 1, (ctx, one) -> one.forEach(ctx::tribute)))
                        .target(new Targeting(1, 1, (ctx, c) -> c != ctx.source() && up(c), null, true, null))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || ctx.effectsNegated(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c.uid == uid && c.incarnation() == life);
                            ctx.then();
                            ctx.draw(ctx.controller(), 1);
                        }),
                on("grave_decree", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.state().monstersOnField().stream().anyMatch(CardInstance::isFaceUp))
                        .cost(Cost.declaring(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD
                                        && ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))),
                                "ygocraft.select.declare_attribute", ctx -> attributes()))
                        .resolve(ctx -> {
                            Attribute a = Attribute.values()[ctx.costValue()];
                            ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList()
                                    .forEach(c -> ctx.changeAttribute(c, a, true));
                        }));

        // Last Chapter of the Noble Knights
        card(r, 66970385L, on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty()
                        && ctx.state().player(ctx.controller()).monsters().isEmpty()
                        && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0
                        && graveyard(ctx).stream().anyMatch(a -> nobleArms(ctx, a) && graveyard(ctx).stream()
                        .anyMatch(k -> nobleKnight(ctx, k) && fits(ctx, a, k))))
                .target(new Targeting(2, 2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && (nobleArms(ctx, c) || nobleKnight(ctx, c)),
                        (ctx, chosen) -> {
                            var a = chosen.stream().filter(c -> c.data.isSpell()).findFirst().orElse(null);
                            var k = chosen.stream().filter(c -> c.data.isMonster()).findFirst().orElse(null);
                            return a != null && k != null && fits(ctx, a, k);
                        }))
                .resolve(ctx -> {
                    CardInstance k = null, a = null;
                    for (int i = 0; i < 2; i++) {
                        CardInstance t = ctx.target(i);
                        if (!ctx.isStillValidTarget(t)) continue;
                        if (t.data.isMonster()) k = t; else a = t;
                    }
                    if (k == null || !room(ctx) || !ctx.specialSummon(k, ctx.controller(), ctx.choosePosition(k))) return;
                    if (a != null && k.isFaceUp() && nobleArms(ctx, a)) ctx.equipWithoutActivating(a, k);
                }));

        // Mimiclay
        CardFilter moldable = (ctx, c) -> monsterUp(c) && mine(ctx, c) && c.position() == BattlePosition.FACE_UP_DEFENSE
                && ctx.levelAtMost(c, 2) && !clay(ctx, Filters.nameOf(c)).isEmpty();
        card(r, 5972394L, on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty() && room(ctx))
                .target(Targeting.exactly(1, moldable))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!room(ctx) || !ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    List<CardInstance> found = clay(ctx, Filters.nameOf(t));
                    if (found.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (ctx.specialSummon(m, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) ctx.banishWhenItLeaves(m);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Oasis of Dragon Souls
        card(r, 39122311L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE))))
                        .condition(NechScriptsB::room)
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.source().zone().isOnField()
                                    && ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) {
                                ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                                ctx.declareType(MonsterRace.WYRM);
                            }
                        }),
                on("wyrm", CONTINUOUS).restriction(RestrictionKind.BECOMES_DECLARED_TYPE,
                        (ctx, c) -> ctx.cardCounter(ctx.source(), "linked") == c.uid + 1),
                on("left", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField() && !ctx.wasNegatedWhenItLeftTheField(ctx.source()))
                        .resolve(ctx -> {
                            int linked = ctx.previousCardCounter(ctx.source(), "linked") - 1;
                            CardInstance m = linked < 0 ? null : ctx.state().card(linked);
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(m);
                        }),
                on("monster_gone", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE
                                && m.to() != ZoneType.MONSTER_ZONE && ctx.cardCounter(ctx.source(), "linked") == m.uid() + 1)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }));

        // Lindbloom — au calcul des dommages : l'ATK des deux combattants devient leur DEF (obligatoire).
        card(r, 52339733L, on("bloom", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.BEFORE_CALCULATION
                        && monsterUp(ctx.source()) && ctx.attacker() != null && ctx.attackTarget() != null
                        && (mine(ctx, ctx.attacker()) != mine(ctx, ctx.attackTarget())))
                .resolve(ctx -> {
                    for (CardInstance c : new CardInstance[]{ctx.attacker(), ctx.attackTarget()})
                        if (c != null && monsterUp(c)) ctx.setFinalAtkUntilDamageStepEnds(c, ctx.effectiveDef(c));
                }));

        // Steam Synchron — Main Phase adverse : Invocation Synchro avec cette carte.
        card(r, 83295594L, on("steam", QUICK).specialSummons()
                .condition(ctx -> ctx.state().turnPlayer() == ctx.opponent()
                        && (ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2) && !steam(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = steam(ctx);
                    if (found.isEmpty()) return;
                    CardInstance synchro = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    List<List<CardInstance>> sets = ctx.synchroMaterialSets(synchro).stream()
                            .filter(s -> s.contains(ctx.source())).toList();
                    List<CardInstance> chosen = new ArrayList<>(List.of(ctx.source()));
                    while (sets.stream().noneMatch(s -> s.size() == chosen.size())) {
                        var next = sets.stream().flatMap(List::stream).distinct().filter(c -> !chosen.contains(c)).toList();
                        CardInstance pick = ctx.select("ygocraft.select.synchro_material", next, 1, 1).getFirst();
                        chosen.add(pick);
                        sets = sets.stream().filter(s -> s.contains(pick)).toList();
                    }
                    ctx.synchroSummon(synchro, chosen, ctx.choosePosition(synchro));
                }));

        // Stardust Flash
        card(r, 27196937L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(NechScriptsB::room)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && Filters.isArchetype(c, "Stardust") && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));
    }
}
