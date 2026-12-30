package com.ygocraft.cards.rgbt;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static com.ygocraft.engine.effect.EffectType.*;

/** Raging Battle (et DPCT09), lot D : Koa'ki Meiru, Alien Dog, Psychiques, Moja. */
public final class RgbtScriptsD {
    private static final String CORE = "Iron Core of Koa'ki Meiru";

    private RgbtScriptsD() {}

    private static EffectDefinition.Builder on(String key, com.ygocraft.engine.effect.EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean lightOrDark(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && (ctx.hasAttribute(c, Attribute.LIGHT) || ctx.hasAttribute(c, Attribute.DARK));
    }

    private static boolean psychic(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC; }

    private static List<CardInstance> in(List<CardInstance> from, Predicate<CardInstance> f) { return from.stream().filter(f).toList(); }

    private static List<CardInstance> cores(List<CardInstance> from) { return in(from, c -> Filters.hasName(c, CORE)); }

    /**
     * « During each of your End Phases, destroy this card unless you send 1 "Iron Core" from your hand to the GY (or reveal 1 … in
     * your hand) » : {@code reveal} null = pas d'alternative. Le joueur peut toujours laisser la carte se détruire.
     */
    public static EffectDefinition.Builder upkeep(String revealKey, Predicate<CardInstance> reveal) {
        return on("upkeep", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                        && ctx.state().turnPlayer() == ctx.controller() && monsterUp(ctx.source()))
                .resolve(ctx -> {
                    if (!monsterUp(ctx.source())) return;
                    List<CardInstance> send = cores(me(ctx).hand()), show = reveal == null ? List.of() : in(me(ctx).hand(), reveal);
                    List<String> options = new ArrayList<>();
                    if (!send.isEmpty()) options.add("ygocraft.option.koaki_send");
                    if (!show.isEmpty()) options.add(revealKey);
                    options.add("ygocraft.option.koaki_destroy");
                    String chosen = options.size() == 1 ? options.getFirst()
                            : options.get(ctx.chooseOption(ctx.controller(), "ygocraft.select.koaki", options));
                    if (chosen.equals("ygocraft.option.koaki_send")) ctx.sendToGraveyard(send.getFirst());
                    else if (chosen.equals("ygocraft.option.koaki_destroy")) ctx.destroy(ctx.source());
                    else ctx.reveal(ctx.select("ygocraft.select.reveal", show, 1, 1).getFirst());
                });
    }

    public static EffectDefinition.Builder upkeepRace(MonsterRace race) {
        return upkeep("ygocraft.option.koaki_reveal", c -> c.data.isMonster() && c.data.monster().race() == race);
    }

    static void register(CardScriptRegistry r) {
        // Iron Core of Koa'ki Meiru — au Cimetière, Draw Phase : la reprendre à la place de la pioche, et/ou en envoyant 1 monstre
        // « Koa'ki Meiru » de la main.
        add(r, 36623431L,
                on("instead", TRIGGER).optional()
                        .when((ctx, e) -> myDraw(ctx, e) && ctx.normalDrawPending())
                        .cost(Cost.of(ctx -> ctx.normalDrawPending(), EffectContext::skipNormalDraw))
                        .resolve(RgbtScriptsD::recover),
                on("discard", TRIGGER).optional()
                        .when(RgbtScriptsD::myDraw)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                                ctx -> in(me(ctx).hand(), c -> c.data.isMonster() && Filters.isArchetype(c, "Koa'ki Meiru")), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .resolve(RgbtScriptsD::recover));

        // Koa'ki Meiru Guardian
        add(r, 45041488L, upkeepRace(MonsterRace.ROCK),
                on("negate", QUICK).allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null
                                && ctx.respondingTo().source().data.isMonster() && ctx.respondingTo().effect().type() != CARD_ACTIVATION)
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link != null && ctx.negateActivationOnly(link)) ctx.destroyAnywhere(link.source());
                        }));

        // Koa'ki Meiru Valafar — 1 Sacrifice si c'est un « Koa'ki Meiru » ; pas détruit par les Pièges ; perce-défense.
        add(r, 72258771L, upkeep(null, null),
                rule("one_tribute", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> Filters.isArchetype(c, "Koa'ki Meiru")),
                rule("trapproof", RestrictionKind.CANNOT_BE_DESTROYED_BY_TRAPS, Filters.self()),
                rule("pierce", RestrictionKind.PIERCING, Filters.self()));

        // Koa'ki Meiru Powerhand — annule les effets sur le Terrain du monstre LUMIÈRE/TÉNÈBRES combattu, pendant cette Battle Phase.
        add(r, 19642889L,
                upkeep("ygocraft.option.koaki_reveal", c -> c.data.isTrap() && c.data.trapType() == TrapType.NORMAL),
                on("mark", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p) || p.step() != BattleStep.DAMAGE) return;
                    CardInstance a = ctx.attacker(), b = ctx.attackTarget(), self = ctx.source();
                    CardInstance other = a != null && a.uid == self.uid ? b : b != null && b.uid == self.uid ? a : null;
                    if (other != null && lightOrDark(ctx, other)) ctx.setCardCounter(other, "powerhand" + self.uid, ctx.state().turnNumber());
                }),
                rule("negate", RestrictionKind.NEGATE_FIELD_EFFECTS_OF, (ctx, c) -> ctx.state().phase() == Phase.BATTLE
                        && ctx.cardCounter(c, "powerhand" + ctx.source().uid) == ctx.state().turnNumber()));

        // Koa'ki Meiru Drago
        add(r, 12435193L, upkeepRace(MonsterRace.DRAGON),
                rule("lock", RestrictionKind.SPECIAL_SUMMON_BLOCKED, RgbtScriptsD::lightOrDark));

        // Koa'ki Meiru Ice
        add(r, 54520292L,
                upkeep("ygocraft.option.koaki_reveal", c -> c.data.isSpell() && c.data.spellType() == SpellType.CONTINUOUS),
                on("freeze", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", ctx -> List.copyOf(me(ctx).hand()), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && ctx.wasSpecialSummoned(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Koa'ki Meiru Doom — effets des monstres LUMIÈRE/TÉNÈBRES activés pendant la Main Phase annulés.
        add(r, 80925836L, upkeepRace(MonsterRace.FIEND),
                rule("negate", RestrictionKind.NEGATE_ACTIVATIONS_ANYWHERE, (ctx, c) -> (ctx.state().phase() == Phase.MAIN1
                        || ctx.state().phase() == Phase.MAIN2) && lightOrDark(ctx, c)));

        // Iron Core Immediate Disposal
        add(r, 63018036L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !cores(me(ctx).deck()).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = cores(me(ctx).deck());
                    if (found.isEmpty()) return;
                    ctx.sendToGraveyard(found.getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Koa'ki Meiru War Arms — équipe un Guerrier Niv. ≤ 3 du Cimetière ; + moitié de leur ATK ; détruits à sa place au combat.
        add(r, 95090813L, upkeepRace(MonsterRace.WARRIOR),
                on("arm", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.race(c) == MonsterRace.WARRIOR && c.data.monster().hasLevel()
                                && c.data.monster().levelAtMost(3)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterUp(ctx.source()) && ctx.equipMonster(t, ctx.source()))
                                ctx.setCardCounter(t, "war_arms", ctx.source().uid + 1);
                        }),
                on("atk", CONTINUOUS).scalingAura(Filters.self(), ctx -> arms(ctx).stream()
                        .mapToInt(c -> Math.max(0, c.data.monster().atk())).sum() / 2, ctx -> 0),
                on("substitute", CONTINUOUS).battleSubstitute(new EffectParts.BattleSubstitute() {
                    public CardInstance pick(EffectContext ctx) { return arms(ctx).isEmpty() ? null : arms(ctx).getFirst(); }
                    public List<CardInstance> others(EffectContext ctx) { return arms(ctx); }
                }));

        // Reinforced Human Psychic Borg — jusqu'à deux fois par tour.
        add(r, 80102359L, on("boost", IGNITION)
                .condition(ctx -> monsterUp(ctx.source()) && !(ctx.usedThisTurn("borg1") && ctx.usedThisTurn("borg2")))
                .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> ctx.banishableGraveyardMonsters(RgbtScriptsD::psychic), 1,
                        (ctx, chosen) -> {
                            ctx.markUsedThisTurn(ctx.usedThisTurn("borg1") ? "borg2" : "borg1");
                            chosen.forEach(ctx::banish);
                        }))
                .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.modifyStats(ctx.source(), 500, 0); }));

        // Master Gig
        add(r, 16191953L, on("gig", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> monsterUp(ctx.source()) && !foe(ctx).monsters().isEmpty())
                .cost(Cost.payLp(1000))
                .resolve(ctx -> {
                    int n = Math.min(foe(ctx).monsters().size(),
                            (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && psychic(ctx, c)).count());
                    if (n > 0) ctx.destroyAll(ctx.select("ygocraft.select.destroy", foe(ctx).monsters(), n, n));
                }));

        // Alien Dog — quand vous Invoquez Normalement un « Alien » : Invocation Spéciale depuis la main, puis 2 Compteurs A.
        add(r, 15475415L, on("fetch", TRIGGER).optional().fromHand().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.controller() || ctx.source().zone() != ZoneType.HAND
                            || s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && Filters.isArchetype(m, "Alien");
                })
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.HAND || !ctx.canBeSpecialSummoned(self) || me(ctx).freeMonsterZone() < 0) return;
                    if (!ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) return;
                    ctx.andThen(next -> {
                        List<CardInstance> up = in(foe(next).monsters(), CardInstance::isFaceUp);
                        if (up.isEmpty()) return;
                        CardInstance a = next.select("ygocraft.select.a_counter", up, 1, 1).getFirst();
                        CardInstance b = next.select("ygocraft.select.a_counter", up, 1, 1).getFirst();
                        for (CardInstance c : List.of(a, b))
                            next.setCardCounter(c, EffectContext.A_COUNTER, next.cardCounter(c, EffectContext.A_COUNTER) + 1);
                    });
                }));

        // Psychic Path
        add(r, 25401880L, on("activate", CARD_ACTIVATION)
                .cost(Cost.payLp(800))
                .target(Targeting.upTo(2, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp() && psychic(ctx, c)))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));

        // Moja
        add(r, 94878265L, on("recover", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && ctx.race(c) == MonsterRace.BEAST && c.data.monster().level() == 4))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));
    }

    private static boolean myDraw(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.DRAW && ctx.state().turnPlayer() == ctx.controller()
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static void recover(EffectContext ctx) {
        if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source());
    }

    /** Monstres équipés à la source par son propre effet (War Arms). */
    private static List<CardInstance> arms(EffectContext ctx) {
        CardInstance self = ctx.source();
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && ctx.equippedMonster(c) == self
                && ctx.cardCounter(c, "war_arms") == self.uid + 1).toList();
    }
}
