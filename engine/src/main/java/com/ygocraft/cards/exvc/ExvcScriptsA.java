package com.ygocraft.cards.exvc;

import com.ygocraft.cards.stbl.StblScriptsG;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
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
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Extreme Victory, lot A : les « T.G. » et les cartes voisines. */
final class ExvcScriptsA {
    private ExvcScriptsA() {}

    private static final String TG = "T.G.";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean tg(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, TG); }

    private static boolean synchroMonster(CardInstance c) {
        return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO;
    }

    private static CardFilter tgInGrave() {
        return (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && tg(c);
    }

    /** « Once per turn, during the End Phase, if … destroyed on the field … : add 1 other "T.G." monster from your Deck ». */
    private static EffectDefinition.Builder endSearch(String own) {
        return on("tg_search", TRIGGER).optional().oncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                        && ctx.destroyedOnFieldThisTurn(ctx.source()) && !searchable(ctx, own).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = searchable(ctx, own);
                    if (ctx.source().zone() != ZoneType.GRAVEYARD || found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                    ctx.reveal(c);
                    ctx.returnToHand(c);
                    ctx.shuffleDeck(ctx.controller());
                });
    }

    private static List<CardInstance> searchable(EffectContext ctx, String own) {
        return me(ctx).deck().stream().filter(c -> tg(c) && !Filters.hasName(c, own)).toList();
    }

    private static EffectDefinition.Builder drawWhenDestroyed() {
        return on("destroyed_draw", TRIGGER).drawsCards().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.destroyedOnFieldThisTurn(ctx.source()))
                .resolve(ctx -> ctx.draw(ctx.controller(), 1));
    }

    static void register(CardScriptRegistry r) {
        monsters(r);
        synchros(r);
        spellsAndTraps(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // T.G. Cyber Magician — "T.G." monsters in your hand can be used as non-Tuner Materials; End Phase search.
        card(r, 64910482L,
                rule("hand_materials", RestrictionKind.SYNCHRO_NON_TUNERS_FROM_HAND, (ctx, c) -> Filters.isArchetype(c, TG)),
                endSearch("T.G. Cyber Magician"));

        // T.G. Striker
        card(r, 1315120L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()),
                endSearch("T.G. Striker"));

        // T.G. Jet Falcon — sent to the GY as a Synchro Material: 500 damage.
        card(r, 37300735L, on("burn", TRIGGER).inflictsDamage((ctx, p) -> p == ctx.opponent())
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source());
                })
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)));

        // T.G. Catapult Dragon
        card(r, 64898834L, on("catapult", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && !smallTuners(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = smallTuners(ctx);
                    if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }));

        // T.G. Warwolf
        card(r, 293542L,
                on("howl", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type().isSpecial() && s.uid() != ctx.source().uid
                                && ctx.source().zone() == ZoneType.HAND && ctx.state().card(s.uid()) != null
                                && ctx.state().card(s.uid()).data.monster().hasLevel() && ctx.levelAtMost(ctx.state().card(s.uid()), 4))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && ctx.canBeSpecialSummoned(ctx.source()))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                endSearch("T.G. Warwolf"));

        // T.G. Rush Rhino
        card(r, 36687247L,
                on("rush", CONTINUOUS).scalingAura(Filters.self(), ctx -> ctx.state().battleStep() == BattleStep.DAMAGE
                        && ctx.attacker() == ctx.source() ? 400 : 0, ctx -> 0),
                endSearch("T.G. Rush Rhino"));

        // Dodger Dragon — its Normal Summon cannot be negated; no Counter Traps for the opponent for the rest of that turn.
        card(r, 47013502L,
                rule("unstoppable", RestrictionKind.NORMAL_SUMMON_CANNOT_BE_NEGATED, Filters.self()),
                on("no_counters", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                            && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (c2, c) -> c.data.isTrap()
                                && c.data.trapType() == TrapType.COUNTER && c.controller() != c2.controller());
                }));

        // Lancer Lindwurm
        card(r, 46272804L, rule("pierce", RestrictionKind.PIERCING, Filters.self()));

        // Jar Turtle — chaque « Jar of Greed » activée (et non annulée) : piochez 1.
        card(r, 96287685L, on("jar", CONTINUOUS).drawsCards().onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.ChainLinkAdded a) {
                CardInstance c = ctx.state().card(a.uid());
                ctx.setCardCounter(ctx.source(), "jar_" + a.number(), c != null && Filters.hasName(c, "Jar of Greed") ? 1 : 0);
            } else if (e instanceof DuelEvent.ChainLinkResolved res && ctx.cardCounter(ctx.source(), "jar_" + res.number()) == 1) {
                ctx.setCardCounter(ctx.source(), "jar_" + res.number(), 0);
                if (!res.fizzled()) ctx.draw(ctx.controller(), 1);
            }
        }));
    }

    private static List<CardInstance> smallTuners(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> tg(c) && c.data.monster().has(MonsterAbility.TUNER) && ctx.levelAtMost(c, 3)
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void synchros(CardScriptRegistry r) {
        // T.G. Hyper Librarian — pas pour sa propre Invocation (règle officielle).
        card(r, 90953320L, on("library", TRIGGER).drawsCards()
                .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.Summoned s && s.type() == SummonType.SYNCHRO
                        && s.uid() != ctx.source().uid)
                .resolve(ctx -> { if (up(ctx.source())) ctx.draw(ctx.controller(), 1); }));

        // Life Stream Dragon
        card(r, 25165047L,
                on("life", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                        .resolve(ctx -> ctx.setLifePoints(ctx.controller(), 4000)),
                rule("no_burn", RestrictionKind.CONTROLLER_TAKES_NO_EFFECT_DAMAGE, (ctx, c) -> true),
                rule("equip_shield", RestrictionKind.EQUIP_GRAVE_BANISH_SUBSTITUTE, Filters.self()));

        // T.G. Recipro Dragonfly — les Matériels de sa cible reviennent tous.
        card(r, 62560742L, on("recipro", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c != ctx.source() && c.controller() == ctx.controller()
                        && synchroMonster(c) && tg(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    // question et positions AVANT d'envoyer la cible (les Matériels sont déjà au Cimetière)
                    List<CardInstance> back = ctx.allSynchroMaterialsInGraveyard(t) ? ctx.synchroMaterialsInGraveyard(t) : List.of();
                    int free = 1 + (int) java.util.stream.IntStream.range(0, 5).filter(i -> me(ctx).monsterZone(i) == null).count();
                    boolean revive = !back.isEmpty() && back.size() <= free && back.stream().allMatch(ctx::canBeSpecialSummoned)
                            && ctx.chooseOption(ctx.controller(), "ygocraft.select.summon_materials",
                                    List.of("ygocraft.option.yes", "ygocraft.option.no")) == 0;
                    List<BattlePosition> positions = revive ? back.stream().map(ctx::choosePosition).toList() : List.of();
                    ctx.sendToGraveyard(t);
                    if (!revive || t.zone() != ZoneType.GRAVEYARD) return;
                    ctx.then();
                    for (int i = 0; i < back.size(); i++) ctx.specialSummon(back.get(i), ctx.controller(), positions.get(i));
                }));

        // T.G. Wonder Magician
        card(r, 98558751L,
                on("wonder", TRIGGER).destroysTargets().destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && (c.zone() != ZoneType.MONSTER_ZONE)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                drawWhenDestroyed(),
                StblScriptsG.quickSynchro("wonder_synchro"));

        // T.G. Power Gladiator
        card(r, 24943456L, rule("pierce", RestrictionKind.PIERCING, Filters.self()), drawWhenDestroyed());

        // T.G. Blade Blaster
        card(r, 51447164L,
                on("blade_negate", QUICK).allowedInDamageStep()
                        .condition(ctx -> {
                            ChainLink l = ctx.respondingTo();
                            return up(ctx.source()) && l != null && l.controller() == ctx.opponent() && l.effect().type() == CARD_ACTIVATION
                                    && l.targetUids().contains(ctx.source().uid);
                        })
                        .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send", ctx -> me(ctx).hand(), 1,
                                (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.negateEffect(ctx.respondingTo()); }),
                on("blade_dodge", QUICK).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() == ctx.opponent() && ctx.canBanish()
                                && me(ctx).graveyard().stream().anyMatch(ExvcScriptsA::tg))
                        .cost(Cost.choose("ygocraft.select.banish_from_grave", ctx -> me(ctx).graveyard().stream().filter(ExvcScriptsA::tg).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.banish(ctx.source());
                            if (ctx.source().zone() == ZoneType.BANISHED)
                                ctx.specialSummonAtNextStandby(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                        }));

        // T.G. Halberd Cannon
        card(r, 97836203L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("halberd", QUICK).oncePerTurn().threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.state().chain().isEmpty() && !ctx.beingSummoned().isEmpty())
                        .resolve(ctx -> { if (up(ctx.source())) List.copyOf(ctx.beingSummoned()).forEach(ctx::negateSummon); }),
                on("halberd_call", TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, tgInGrave().and((ctx, c) -> ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.canBeSpecialSummoned(t))
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // TGX1-HL
        card(r, 11264180L, on("activate", CARD_ACTIVATION).destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.state().allCards().stream().anyMatch(c -> otherSpellTrap(ctx, c)))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && tg(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int atk = ctx.effectiveAtk(t), def = ctx.effectiveDef(t);
                    if (atk == 0 && def == 0) return;
                    List<CardInstance> others = ctx.state().allCards().stream().filter(c -> otherSpellTrap(ctx, c)).toList();
                    CardInstance victim = others.isEmpty() ? null : ctx.select("ygocraft.select.destroy", others, 1, 1).getFirst();
                    ctx.setFinalAtk(t, (atk + 1) / 2);
                    ctx.setFinalDef(t, (def + 1) / 2);
                    ctx.then();
                    if (victim != null) ctx.destroy(victim);
                }));

        // TGX300
        card(r, 58258899L, on("activate", CARD_ACTIVATION),
                on("boost", CONTINUOUS).scalingAura((ctx, c) -> up(c) && c.controller() == ctx.controller(),
                        ctx -> 300 * (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && tg(c)).count(), ctx -> 0));

        // TGX3-DX2
        card(r, 3868277L, on("activate", CARD_ACTIVATION).drawsCards()
                .target(Targeting.exactly(3, tgInGrave()))
                .resolve(ctx -> {
                    if (!ctx.targets().stream().allMatch(ctx::isStillValidTarget)) return;
                    List<CardInstance> three = new java.util.ArrayList<>(ctx.targets());
                    three.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                    ctx.then();
                    ctx.draw(ctx.controller(), 2);
                }));

        // TG-SX1
        card(r, 40253382L, on("activate", CARD_ACTIVATION).specialSummons().allowedInDamageStep()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && tgKilled(ctx))
                .target(Targeting.exactly(1, tgInGrave().and((ctx, c) -> synchroMonster(c) && ctx.canBeSpecialSummoned(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.canBeSpecialSummoned(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // TG1-EM1
        card(r, 76641981L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.controlCanChange())
                .target(Targeting.oneEach((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent(),
                        (ctx, c) -> up(c) && c.controller() == ctx.controller() && tg(c)))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (ctx.isStillValidTarget(a) && ctx.isStillValidTarget(b)) ctx.swapControl(a, b);
                }));

        // Cards from the Sky
        card(r, 54977057L, on("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> ctx.state().phase() == Phase.MAIN1 && !ctx.specialSummonedThisTurn(ctx.controller())
                        && ctx.canBanish() && !skyFairies(ctx).isEmpty() && me(ctx).deck().size() >= 2)
                .cost(Cost.of(ctx -> true, ctx -> {
                    ctx.noBattlePhaseThisTurn();
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (c2, c) -> false);
                }))
                .resolve(ctx -> {
                    List<CardInstance> found = skyFairies(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.banish_from_hand", found, 1, 1).getFirst();
                    ctx.banish(c);
                    if (c.zone() != ZoneType.BANISHED) return;
                    ctx.then();
                    ctx.draw(ctx.controller(), 2);
                }));

        // Tyrant's Tantrum
        card(r, 38318146L,
                on("activate", CARD_ACTIVATION).cost(Cost.choose("ygocraft.select.tribute",
                        ctx -> me(ctx).monsters(), 2, (ctx, two) -> two.forEach(ctx::tribute))),
                rule("tantrum", RestrictionKind.OPPONENT_SPELLS_SEND_DECK_SPELL, (ctx, c) -> false));
    }

    private static boolean otherSpellTrap(EffectContext ctx, CardInstance c) {
        return c != ctx.source() && c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE;
    }

    private static List<CardInstance> skyFairies(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY
                && ctx.hasAttribute(c, Attribute.LIGHT)).toList();
    }

    /** Un de mes « T.G. » vient de détruire au combat un monstre adverse, qui est au Cimetière. */
    private static boolean tgKilled(EffectContext ctx) {
        return ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                && me(ctx).monsters().stream().anyMatch(m -> tg(m) && ctx.destroyedByBattleThisTurn(m).stream()
                .anyMatch(v -> v.uid == d.uid() && v.owner == ctx.opponent() && v.zone() == ZoneType.GRAVEYARD)));
    }
}
