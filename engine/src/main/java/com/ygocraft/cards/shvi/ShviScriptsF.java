package com.ygocraft.cards.shvi;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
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
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Shining Victories, lot F : The Phantom Knights, Raidraptor, Digital Bug. */
final class ShviScriptsF {
    private ShviScriptsF() {}

    private static final String RAPTOR = "Raidraptor";

    static void register(CardScriptRegistry r) {
        phantomKnights(r);
        raidraptors(r);
        digitalBugs(r);
        others(r);
    }

    // ------------------------------------------------------------------ The Phantom Knights

    private static void phantomKnights(CardScriptRegistry r) {
        MonsterData shade = knight(MonsterFrame.NORMAL, 4, 0, 300), gauntlets = knight(MonsterFrame.EFFECT, 4, 300, 600),
                tomb = knight(MonsterFrame.NORMAL, 3, 0, 0);

        // The Phantom Knights of Shade Brigandine
        add(r, 98827725L,
                on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .condition(ShviScriptsF::room)
                        .resolve(ctx -> { if (room(ctx)) ctx.specialSummonAsNormalMonster(shade, BattlePosition.FACE_UP_DEFENSE); }),
                rule("no_trap_haste", RestrictionKind.ACTIVATES_THE_TURN_SET, (ctx, c) -> c == ctx.source()
                        && ctx.state().player(c.owner).graveyard().stream().noneMatch(x -> x.data.isTrap())));

        // The Phantom Knights of Dark Gauntlets
        CardFilter pkSpellTrap = (ctx, c) -> (c.data.isSpell() || c.data.isTrap()) && Filters.isArchetype(c, "Phantom Knights");
        add(r, 24212820L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> !deck(ctx, c -> pkSpellTrap.test(ctx, c)).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, c -> pkSpellTrap.test(ctx, c));
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("grave_gauntlets", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() < 0
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.attacker() != null
                                && ctx.attacker().controller() != ctx.controller())
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.state().allCards().stream()
                                .noneMatch(c -> c.zone().isOnField() && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD) return;
                            if (ctx.specialSummonAsNormalMonster(gauntlets, BattlePosition.FACE_UP_DEFENSE)) ctx.banishWhenItLeaves(ctx.source());
                        }),
                // « If Summoned this way » : la carte n'est déguisée en monstre que par cet effet
                on("disguised_gauntlet_def", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.source(), ctx -> 0,
                        ctx -> ctx.source().isDisguised() ? 300 * (int) me(ctx).graveyard().stream()
                                .filter(c -> pkSpellTrap.test(ctx, c)).count() : 0));

        // The Phantom Knights of Tomb Shield
        CardFilter theirTrap = (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent() && c.data.isTrap()
                && !ctx.effectsNegated(c);
        add(r, 51606429L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ShviScriptsF::room)
                        .resolve(ctx -> { if (room(ctx)) ctx.specialSummonAsNormalMonster(tomb, BattlePosition.FACE_UP_ATTACK); }),
                on("grave_tomb", QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.controller()
                                && !ctx.sentToGraveyardThisTurn(ctx.source()))
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                                ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, theirTrap))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) negateThisTurn(ctx, t);
                        }));
    }

    private static MonsterData knight(MonsterFrame frame, int level, int atk, int def) {
        return new MonsterData(frame, java.util.Set.of(), Attribute.DARK, MonsterRace.WARRIOR, level, atk, def);
    }

    // ------------------------------------------------------------------ Raidraptor

    private static void raidraptors(CardScriptRegistry r) {
        // Raidraptor - Avenge Vulture
        add(r, 10194329L,
                on("avenge", TRIGGER).optional().allowedInDamageStep().fromHand().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && damaged(ctx, e))
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx))
                        .resolve(ctx -> {
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (x, c) -> c.zone() == ZoneType.EXTRA_DECK && !Filters.isArchetype(c, RAPTOR));
                            if (ctx.source().zone() == ZoneType.HAND && room(ctx))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }));

        // Raidraptor - Pain Lanius
        CardFilter donor = (ctx, c) -> mine(ctx, c) && c.isFaceUp() && Filters.isArchetype(c, RAPTOR) && ctx.level(c) > 0 && pain(ctx, c) > 0;
        add(r, 46589034L,
                on("pain", IGNITION).hardOncePerTurn().fromHand().specialSummons().inflictsDamage(DamageThreat.CONTROLLER)
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .target(Targeting.exactly(1, donor))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), self = ctx.source();
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int before = me(ctx).lifePoints();
                            ctx.inflictDamage(ctx.controller(), pain(ctx, t));
                            if (me(ctx).lifePoints() >= before || self.zone() != ZoneType.HAND || !room(ctx)) return;
                            if (!ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                            CardInstance now = ctx.state().card(self.uid);
                            int level = ctx.level(t);
                            if (up(t) && level > 0) ctx.setCardCounter(now, EffectContext.LEVEL_COUNTER,
                                    ctx.cardCounter(now, EffectContext.LEVEL_COUNTER) + level - ctx.level(now));
                        }));

        // Raidraptor - Booster Strix
        add(r, 73977033L,
                on("booster", TRIGGER).optional().fromHand().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && raptorAttacked(ctx, e))
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.attacker() != null)
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.attacker() != null, ctx -> {
                            ctx.setCostValue(ctx.attacker().uid);
                            ctx.banish(ctx.source());
                        })))
                        .resolve(ctx -> {
                            CardInstance a = ctx.attacker();
                            if (a != null && a.uid == ctx.costValue() && a.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(a);
                        }));

        // Raidraptor - Ultimate Falcon
        add(r, 86221741L,
                rule("falcon_immune", RestrictionKind.UNAFFECTED_BY_ALL_OTHER_CARDS_IF, (ctx, c) -> true),
                on("falcon_lock", IGNITION)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            int foe = ctx.opponent();
                            CardFilter theirs = (x, c) -> c.controller() == foe;
                            ctx.restrictThisTurn(RestrictionKind.LOSES_1000_ATK, theirs);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, theirs);
                            ctx.restrictThisTurn(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, theirs);
                        }),
                on("falcon_end", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source())
                                && ctx.source().overlayUnits().stream().anyMatch(c -> c.data.isMonster() && Filters.isArchetype(c, RAPTOR)))
                        .resolve(ctx -> {
                            List<CardInstance> foes = foes(ctx).stream().filter(CardInstance::isFaceUp).toList();
                            if (foes.isEmpty()) ctx.inflictDamage(ctx.opponent(), 1000);
                            else foes.forEach(c -> ctx.modifyStats(c, -1000, 0));
                        }));

        // Rank-Up-Magic Skip Force
        add(r, 58988903L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && c.isFaceUp() && c.data.isMonster() && c.data.monster().isXyz()
                                && Filters.isArchetype(c, RAPTOR) && !skips(ctx, c).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller()) return;
                            List<CardInstance> found = skips(ctx, t);
                            if (found.isEmpty()) return;
                            CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.rankUpSummon(x, t, ctx.choosePosition(x));
                        }),
                on("grave_skip", IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx)
                                && !ctx.sentToGraveyardThisTurn(ctx.source()) && !skipFodder(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost", ShviScriptsF::skipFodder, 1, (ctx, chosen) -> {
                            chosen.forEach(ctx::banish);
                            ctx.banish(ctx.source());
                        })))
                        .target(Targeting.exactly(1, (ctx, c) -> revivableRaptor(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
    }

    /** « If you take damage » : combat ou effet. */
    private static boolean damaged(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage b && b.player() == ctx.controller() && b.amount() > 0
                || e instanceof DuelEvent.EffectDamage d && d.player() == ctx.controller() && d.amount() > 0;
    }

    private static int pain(EffectContext ctx, CardInstance c) {
        return c.data.monster().isLink() ? 0 : Math.min(ctx.effectiveAtk(c), ctx.effectiveDef(c));
    }

    private static boolean raptorAttacked(EffectContext ctx, DuelEvent e) {
        int target = e instanceof DuelEvent.AttackDeclared a ? a.targetUid() : e instanceof DuelEvent.AttackRedirected x ? x.targetUid() : -1;
        CardInstance t = target < 0 ? null : ctx.state().card(target);
        return t != null && mine(ctx, t) && t.isFaceUp() && Filters.isArchetype(t, RAPTOR)
                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent();
    }

    private static List<CardInstance> skips(EffectContext ctx, CardInstance base) {
        return me(ctx).extraDeck().stream().filter(x -> x.data.isMonster() && x.data.monster().isXyz() && Filters.isArchetype(x, RAPTOR)
                && x.rank() == base.rank() + 2 && ctx.rankUpSummonable(x, base)).toList();
    }

    private static boolean revivableRaptor(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && c.data.monster().isXyz()
                && Filters.isArchetype(c, RAPTOR) && ctx.canBeSpecialSummoned(c);
    }

    /** Raidraptor bannissables comme coût de Skip Force : il doit rester un Xyz à Invoquer. */
    private static List<CardInstance> skipFodder(EffectContext ctx) {
        if (!ctx.canBanishFromGraveyard()) return List.of();
        return me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, RAPTOR)
                && me(ctx).graveyard().stream().anyMatch(x -> x != c && revivableRaptor(ctx, x))).toList();
    }

    // ------------------------------------------------------------------ Digital Bug

    private static void digitalBugs(CardScriptRegistry r) {
        // Digital Bug Cocoondenser
        add(r, 32465539L,
                on("cocoon", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.source().position().isAttack() && room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && levelThreeInsect(ctx, c) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (!up(self) || !self.position().isAttack()) return;
                            ctx.changePosition(self, BattlePosition.FACE_UP_DEFENSE);
                            if (self.position().isAttack() || !room(ctx) || !ctx.isStillValidTarget(t)) return;
                            ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                rule("xyz_gain_cocoon", RestrictionKind.MUTES_OPPONENT_WHILE_BATTLING, (ctx, c) -> c == ctx.source() && isXyz(c)
                        && ctx.attacker() == c && ctx.attackTarget() != null && ctx.attackTarget().zone() == ZoneType.MONSTER_ZONE && ctx.attackTarget().position().isDefense()));

        // Digital Bug Centibit
        add(r, 68950538L,
                on("centibit", TRIGGER).optional().canMissTiming().oncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid
                                && p.from() == BattlePosition.FACE_UP_ATTACK && p.position() == BattlePosition.FACE_UP_DEFENSE
                                && up(ctx.source()))
                        .condition(ctx -> room(ctx) && !deck(ctx, c -> deckBug(ctx, c)).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, c -> deckBug(ctx, c));
                            if (found.isEmpty() || !room(ctx)) return;
                            ctx.specialSummon(ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst(), ctx.controller(),
                                    BattlePosition.FACE_UP_DEFENSE);
                            ctx.shuffleDeck(ctx.controller());
                        }),
                rule("xyz_gain_centibit", RestrictionKind.ATTACKS_ALL_DEFENSE_MONSTERS, (ctx, c) -> c == ctx.source() && isXyz(c)));

        // Digital Bug Websolder
        add(r, 94344242L,
                on("websolder", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && room(ctx) && !handBugs(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c) && c.isFaceUp() && c.position().isAttack()
                                && !c.data.monster().isLink()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || !t.position().isAttack()) return;
                            ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                            List<CardInstance> found = handBugs(ctx);
                            if (t.position().isAttack() || !room(ctx) || found.isEmpty()) return;
                            ctx.specialSummon(ctx.select("ygocraft.select.special_summon_hand", found, 1, 1).getFirst(), ctx.controller(),
                                    BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("xyz_gain_websolder", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ
                                && isXyz(ctx.source()))
                        .resolve(ctx -> foes(ctx).stream().filter(c -> c.isFaceUp() && !c.data.monster().isLink()).forEach(c -> {
                            ctx.setFinalDef(c, 0);
                            ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE);
                        })));

        // Digital Bug Scaradiator
        add(r, 12615446L,
                on("scara_turn", QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(2))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && !c.data.monster().isLink()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            boolean attack = t.position().isAttack();
                            ctx.changePosition(t, attack ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                            if (t.position().isAttack() != attack && t.isFaceUp()) negateThisTurn(ctx, t);
                        }),
                on("scara_absorb", TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source()) && prey(ctx, d.uid()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                    .filter(c -> c.zone() == ZoneType.GRAVEYARD && prey(ctx, c.uid))
                                    .reduce((a, b) -> b).ifPresent(c -> ctx.attachMaterial(c, ctx.source()));
                        }));

        // Digital Bug Corebage
        add(r, 58600555L,
                on("core_shuffle", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && c.position().isDefense()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.position().isDefense()) return;
                            int owner = t.owner;
                            ctx.sendToDeckTop(t);                       // un monstre de l'Extra Deck y retourne
                            ctx.shuffleDeck(owner);
                        }),
                on("core_attach", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && p.from() != null
                                && p.from().isAttack() != p.position().isAttack() && up(ctx.source()))
                        .condition(ctx -> up(ctx.source()) && !graveBugs(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = graveBugs(ctx);
                            if (!up(ctx.source()) || found.isEmpty()) return;
                            ctx.attachMaterial(ctx.select("ygocraft.select.attach_material", found, 1, 1).getFirst(), ctx.source());
                        }));

        // Digital Bug Rhinosebus
        add(r, 85004150L,
                rule("rhino_pierce", RestrictionKind.PIERCING, (ctx, c) -> c == ctx.source()),
                on("rhino_break", QUICK).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && !toughest(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.destroyAll(toughest(ctx))));

        // Bug Matrix
        CardFilter insect = (ctx, c) -> mine(ctx, c) && c.isFaceUp() && ctx.race(c) == MonsterRace.INSECT;
        add(r, 86643777L,
                on("activate", CARD_ACTIVATION),
                on("matrix_aura", CONTINUOUS).aura(new StatAura(insect, 300, 300)),
                on("matrix_attach", IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.source().isFaceUp() && !handInsects(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> insect.test(ctx, c) && isXyz(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            List<CardInstance> found = handInsects(ctx);
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE || !ctx.isStillValidTarget(t) || !up(t) || found.isEmpty()) return;
                            ctx.attachMaterial(ctx.select("ygocraft.select.attach_material", found, 1, 1).getFirst(), t);
                        }));

        // Bug Emergency
        add(r, 10971759L,
                on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> me(ctx).roomForMonster(1))
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && levelThreeInsect(ctx, c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            List<CardInstance> back = new ArrayList<>();
                            for (int i = 0; i < 2; i++) if (ctx.isStillValidTarget(ctx.target(i))) back.add(ctx.target(i));
                            if (back.isEmpty() || !me(ctx).roomForMonster(back.size() - 1)) return;
                            List<BattlePosition> positions = back.stream().map(ctx::choosePosition).toList();
                            if (!ctx.specialSummonTogether(back, ctx.controller(), positions)) return;
                            back.forEach(c -> ctx.negateEffects(ctx.state().card(c.uid)));
                        }),
                on("grave_emergency", QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !threes(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> !ctx.canBanishFromGraveyard() ? List.of() : me(ctx).graveyard().stream().filter(c -> c.data.isMonster()
                                        && c.data.monster().isXyz() && c.data.monster().rank() != 3).toList(),
                                1, (ctx, chosen) -> {
                                    ctx.setCostValue(chosen.getFirst().data.monster().rank());
                                    chosen.forEach(ctx::banish);
                                    ctx.banish(ctx.source());
                                })))
                        .resolve(ctx -> {
                            threes(ctx).forEach(c -> ctx.setLevelThisTurn(c, ctx.costValue()));
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (x, c) -> x.race(c) != MonsterRace.INSECT);
                        }));
    }

    private static boolean levelThreeInsect(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.race(c) == MonsterRace.INSECT && ctx.level(c) == 3;
    }

    private static boolean deckBug(EffectContext ctx, CardInstance c) {
        return levelThreeInsect(ctx, c) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
    }

    private static List<CardInstance> handBugs(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> deckBug(ctx, c)).toList();
    }

    private static List<CardInstance> handInsects(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.INSECT).toList();
    }

    private static List<CardInstance> graveBugs(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.INSECT).toList();
    }

    private static List<CardInstance> threes(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && levelThreeInsect(ctx, c)).toList();
    }

    /** Le monstre adverse détruit au combat par la source, arrivé au Cimetière. */
    private static boolean prey(EffectContext ctx, int uid) {
        return ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == uid && c.zone() == ZoneType.GRAVEYARD
                && ctx.controllerWhenItLeftTheField(c) == ctx.opponent());
    }

    private static List<CardInstance> toughest(EffectContext ctx) {
        List<CardInstance> up = foes(ctx).stream().filter(c -> c.isFaceUp() && !c.data.monster().isLink()).toList();
        int max = up.stream().mapToInt(ctx::effectiveDef).max().orElse(0);
        return up.stream().filter(c -> ctx.effectiveDef(c) == max).toList();
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Spirit of the Fall Wind
        add(r, 26517393L,
                on("search", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .condition(ctx -> !deck(ctx, c -> flip(ctx, c)).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, c -> flip(ctx, c));
                            if (found.isEmpty()) return;
                            ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(c -> {
                                ctx.returnToHand(c);
                                ctx.reveal(c);
                            });
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Bad Aim
        add(r, 46253216L,
                on("activate", CARD_ACTIVATION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().controller() == ctx.opponent())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()
                                && (ctx.respondingTo() == null || c != ctx.respondingTo().source())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }));
    }

    private static boolean flip(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.monster().has(MonsterAbility.FLIP) && ctx.addable(c);
    }

    // ------------------------------------------------------------------ commun

    /** « negate its effects until the end of this turn » (effacé si la carte est retournée face verso). */
    private static void negateThisTurn(EffectContext ctx, CardInstance t) {
        int life = t.incarnation();
        ctx.setCardCounter(t, "eot:shvi_f", 1);
        ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                (x, c) -> c == t && c.incarnation() == life && x.cardCounter(c, "eot:shvi_f") == 1);
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static List<CardInstance> foes(EffectContext ctx) { return ctx.state().player(ctx.opponent()).monsters(); }
    private static List<CardInstance> deck(EffectContext ctx, Predicate<CardInstance> f) { return me(ctx).deck().stream().filter(f).toList(); }
    private static boolean room(EffectContext ctx) { return me(ctx).roomForMonster(0); }
    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean mine(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller(); }
    private static boolean isXyz(CardInstance c) { return c.data.isMonster() && c.data.monster().isXyz(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
