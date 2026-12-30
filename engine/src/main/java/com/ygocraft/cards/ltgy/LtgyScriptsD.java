package com.ygocraft.cards.ltgy;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectContext.Until;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** Lord of the Tachyon Galaxy, lot D. */
final class LtgyScriptsD {
    private LtgyScriptsD() {}

    static void register(CardScriptRegistry r) {
        sharks(r);
        atlanteans(r);
        others(r);
    }

    // ------------------------------------------------------------------ Requins

    private static void sharks(CardScriptRegistry r) {
        // Sharkraken — Invocation Spéciale depuis la main en Sacrifiant 1 monstre EAU.
        add(r, 71923655L, on("procedure", EffectType.CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.size() == 1
                && mats.getFirst().controller() == ctx.controller() && water(ctx, mats.getFirst()) && ctx.canBeTributed(mats.getFirst())));

        twinShark(r, 70101178L, "Eagle Shark");   // Panther Shark
        twinShark(r, 7500772L, "Panther Shark");  // Eagle Shark

        // Shark Fortress — seule elle peut être visée par les attaques ; une deuxième attaque pour un monstre.
        add(r, 50449881L,
                rule("only_me", RestrictionKind.CANNOT_BE_ATTACK_TARGET,
                        (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller() && c.zone() == ZoneType.MONSTER_ZONE),
                on("twice", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, (c2, c) -> c == t && c.incarnation() == life);
                        }));
    }

    private static void twinShark(CardScriptRegistry r, long id, String partner) {
        add(r, id,
                rule("swift", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF,
                        (ctx, c) -> c.zone() == ZoneType.HAND && c == ctx.source()
                                && ctx.state().player(ctx.opponent()).monsters().size() >= 2),
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(m -> m.isFaceUp() && Filters.hasName(m, partner))),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false));
    }

    // ------------------------------------------------------------------ Mermail / Atlante

    private static boolean mermail(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Mermail"); }

    private static void atlanteans(CardScriptRegistry r) {
        // Mermail Abyssocea — cible 1 « Mermail » : Invoque du Deck des « Mermail » de Niveau ≤ 4 (total ≤ son Niveau), puis l'envoie.
        add(r, 28577986L, on("dive", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && !ctx.freeMonsterZoneCodes().isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && mermail(c)
                        && c.data.monster().hasLevel() && !shoals(ctx, ctx.level(c)).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t) || !mermail(t) || !t.data.monster().hasLevel()) return;
                    int room = ctx.freeMonsterZoneCodes().size(), left = ctx.level(t);
                    List<CardInstance> chosen = new ArrayList<>();
                    while (chosen.size() < room) {
                        int budget = left;
                        List<CardInstance> more = shoals(ctx, budget).stream().filter(c -> !chosen.contains(c)).toList();
                        if (more.isEmpty()) break;
                        List<CardInstance> one = ctx.select("ygocraft.select.special_summon", more, chosen.isEmpty() ? 1 : 0, 1);
                        if (one.isEmpty()) break;
                        chosen.add(one.getFirst());
                        left -= ctx.level(one.getFirst());
                    }
                    if (chosen.isEmpty()) return;
                    List<BattlePosition> positions = chosen.stream().map(ctx::choosePosition).toList();
                    boolean any = false;
                    for (int i = 0; i < chosen.size(); i++) any |= ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                    ctx.shuffleDeck(ctx.controller());
                    if (!any || t.zone() != ZoneType.MONSTER_ZONE) return;
                    ctx.then();
                    ctx.sendToGraveyard(t);
                }));

        // Legendary Atlantean Tridon — Sacrifiez-la et 1 Serpent de Mer : Poséidra, puis -300 ATK aux monstres adverses.
        add(r, 28754338L, on("call", EffectType.IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && !poseidras(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c != ctx.source() && ctx.canBeTributed(ctx.source()) && ctx.canBeTributed(c)
                                && ctx.race(c) == MonsterRace.SEA_SERPENT).toList(), 1, (ctx, one) -> {
                    ctx.tribute(ctx.source());
                    ctx.tribute(one.getFirst());
                }))
                .resolve(ctx -> {
                    List<CardInstance> found = poseidras(ctx);
                    if (found.isEmpty() || ctx.freeMonsterZoneCodes().isEmpty()) return;
                    CardInstance p = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    boolean fromDeck = p.zone() == ZoneType.DECK;
                    BattlePosition pos = ctx.choosePosition(p);
                    boolean in = ctx.specialSummon(p, ctx.controller(), pos);
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                    if (!in) return;
                    ctx.then();
                    for (CardInstance m : List.copyOf(ctx.state().player(ctx.opponent()).monsters()))
                        if (m.isFaceUp()) ctx.modifyStats(m, -300, 0);
                }));

        // Abyss-scale of the Mizuchi — +800 ; annule 1 effet de Magie activée sur le Terrain adverse, puis part au Cimetière.
        r.register(new SimpleScript(72932673L, List.of(
                MrdScripts.equipActivation((ctx, c) -> up(c) && mermail(c), 800, 0),
                LobScripts.equipOnlyTo((ctx, c) -> mermail(c)),
                rule("snare", RestrictionKind.NEGATES_RESOLVING_THEN_SENT, (ctx, src) -> {
                    var link = ctx.resolvingLink();
                    if (link == null || link.source().uid != src.uid || link.controller() == ctx.controller() || !src.data.isSpell())
                        return false;
                    ZoneType from = ctx.activationZone(link);
                    return from == ZoneType.SPELL_TRAP_ZONE || from == ZoneType.FIELD_ZONE;
                }).build())));

        // Mermail Abyssbalaen — défaussez 4 autres « Mermail » ; puis, ciblage obligatoire, +500 ATK et destruction.
        add(r, 75180828L,
                on("breach", EffectType.IGNITION).fromHand().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && !ctx.freeMonsterZoneCodes().isEmpty()
                                && ctx.canBeSpecialSummoned(ctx.source()) && otherMermails(ctx).size() >= 4)
                        .cost(Cost.choose("ygocraft.select.discard_mermails", LtgyScriptsD::otherMermails, 4,
                                (ctx, four) -> four.forEach(ctx::discard)))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.HAND || ctx.freeMonsterZoneCodes().isEmpty()) return;
                            BattlePosition pos = ctx.choosePosition(me);
                            if (ctx.specialSummon(me, ctx.controller(), pos)) ctx.setCardCounter(ctx.state().card(me.uid), "balaen", 1);
                        }),
                on("maw", EffectType.TRIGGER).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && ctx.cardCounter(ctx.source(), "balaen") > 0)
                        .target(new Targeting(0, 0, (ctx, c) -> false, null, true, ctx -> {
                            int max = Math.min((int) ctx.state().player(ctx.controller()).graveyard().stream().filter(LtgyScriptsD::mermail).count(),
                                    (int) ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()
                                            && ctx.canBeTargeted(c)).count());
                            return new Targeting(Math.min(1, max), max, (c2, c) -> c.zone().isOnField() && c.controller() == c2.opponent());
                        }))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            ctx.setCardCounter(me, "balaen", 0);
                            if (!up(me)) return;
                            ctx.modifyStats(me, 500, 0);
                            ctx.then();
                            ctx.destroyAll(ctx.targets().stream().filter(c -> c != null && ctx.isStillValidTarget(c)
                                    && c.zone().isOnField() && c.controller() == ctx.opponent()).toList());
                        }),
                on("gorge", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1
                                && ctx.cardCounter(ctx.source(), "edge") != ctx.state().turnNumber() && !baits(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.tribute", LtgyScriptsD::baits, 1, (ctx, one) -> one.forEach(ctx::tribute)))
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.setCardCounter(ctx.source(), "edge", ctx.state().turnNumber());
                        }),
                on("harpoon", EffectType.TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && prey(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance t = prey(ctx);
                            if (t != null) ctx.destroy(t);
                        }));
    }

    private static List<CardInstance> shoals(EffectContext ctx, int budget) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> mermail(c) && c.data.monster().hasLevel() && c.data.monster().levelAtMost(Math.min(4, budget))
                        && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> poseidras(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.hand().stream(), p.deck().stream())
                .filter(c -> Filters.hasName(c, "Poseidra, the Atlantean Dragon") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> otherMermails(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c != ctx.source() && mermail(c) && ctx.canReachGraveyard(c)).toList();   // « to the Graveyard »
    }

    private static List<CardInstance> baits(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c != ctx.source() && c.isFaceUp() && c.position().isAttack() && mermail(c) && ctx.canBeTributed(c)).toList();
    }

    /** Le monstre en Défense que la Baleine nourrie ce tour est en train de combattre. */
    private static CardInstance prey(EffectContext ctx) {
        CardInstance me = ctx.source();
        if (!up(me) || ctx.cardCounter(me, "edge") != ctx.state().turnNumber()) return null;
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        CardInstance foe = a == me ? t : t == me ? a : null;
        return foe != null && foe.zone() == ZoneType.MONSTER_ZONE && !foe.position().isAttack() ? foe : null;
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Ice Beast Zerofyne — annule les cartes adverses face recto et +300 ATK par autre carte face recto, jusqu'à votre Standby.
        add(r, 86848580L, on("frost", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> up(ctx.source()) && !frozen(ctx).isEmpty())
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    List<int[]> marked = frozen(ctx).stream().map(c -> new int[]{c.uid, c.incarnation(), c.turnedDown()}).toList();
                    if (marked.isEmpty()) return;
                    int me = ctx.controller(), cast = ctx.state().turnNumber();
                    ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, c) -> c.isFaceUp()
                            && !(x.state().turnNumber() > cast && x.state().turnPlayer() == me && x.state().phase() != Phase.DRAW)
                            && marked.stream().anyMatch(m -> m[0] == c.uid && m[1] == c.incarnation()
                                    && m[2] == c.turnedDown()), cast + 2);
                    CardInstance self = ctx.source();
                    if (!up(self)) return;
                    ctx.then();
                    int count = (int) ctx.state().allCards().stream()
                            .filter(c -> c != self && c.zone().isOnField() && c.isFaceUp()).count();
                    ctx.modifyStatsUntil(self, 300 * count, 0, Until.NEXT_OWN_STANDBY);
                }));

        // Green Duston — matériels : MaterialRules (texte). Détruit : son contrôleur d'alors renvoie 1 de ses Magies/Pièges.
        add(r, 52182715L,
                rule("cling", RestrictionKind.CANNOT_BE_TRIBUTED, (ctx, c) -> c == ctx.source()),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("sweep", EffectType.TRIGGER).allowedInDamageStep()
                        .when(new TriggerWhen() {
                            @Override public boolean test(EffectContext ctx, DuelEvent e) {
                                return e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                        && ctx.destroyedOnFieldThisTurn(ctx.source());
                            }
                            @Override public int player(EffectContext ctx, DuelEvent e) {
                                return ctx.controllerWhenItLeftTheField(ctx.source());
                            }
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.controller()
                                && Filters.spellTrapOnField().test(ctx, c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Trifortressops — 3 Invocations adverses ce tour : Invocation depuis la main, alors insensible mais -500 DEF par Standby.
        add(r, 12275533L,
                on("assemble", EffectType.QUICK).fromHand().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.successfulSummonsThisTurn(ctx.opponent()) >= 3
                                && !ctx.freeMonsterZoneCodes().isEmpty() && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.HAND || ctx.freeMonsterZoneCodes().isEmpty()) return;
                            BattlePosition pos = ctx.choosePosition(me);
                            if (!ctx.specialSummon(me, ctx.controller(), pos)) return;
                            CardInstance in = ctx.state().card(me.uid);
                            ctx.setCardCounter(in, "fortress", 1);
                            ctx.shieldFromOtherCards(in);
                        }),
                on("rust", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.step() == null
                                && up(ctx.source()) && ctx.cardCounter(ctx.source(), "fortress") > 0)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 0, -500); }));

        // Tatakawa Knight — l'activation de votre Magie/Piège est annulée par un effet adverse : 1500 dommages.
        add(r, 18444902L, on("avenge", EffectType.TRIGGER).optional().allowedInDamageStep()
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.ActivationNegated n) || ctx.source().zone() != ZoneType.HAND
                            || n.by() != ctx.opponent() || n.activator() != ctx.controller()) return false;
                    CardInstance card = ctx.state().card(n.uid());
                    return card != null && (card.data.isSpell() || card.data.isTrap());
                })
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1500)));

        // Dotedotengu — envoyée de votre possession au Cimetière par un effet adverse : 1 carte adverse en main.
        add(r, 82050203L, on("gust", EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid
                        && s.byPlayer() != ctx.source().owner && ctx.source().zone() == ZoneType.GRAVEYARD
                        && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));
    }

    /** Les cartes adverses face recto que Zerofyne annulerait. */
    private static List<CardInstance> frozen(EffectContext ctx) {
        return ctx.state().allCards().stream()
                .filter(c -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()).toList();
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean water(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.hasAttribute(c, Attribute.WATER);
    }
}
