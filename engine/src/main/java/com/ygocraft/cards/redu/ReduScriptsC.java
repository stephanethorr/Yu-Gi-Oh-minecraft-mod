package com.ygocraft.cards.redu;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.NoMaterials;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Return of the Duelist, lot C : Madolche, Geargia, et cartes diverses (dont Backup Warrior de BP01). */
public final class ReduScriptsC {
    private ReduScriptsC() {}

    private static final String MADOLCHE = "Madolche", GEARGIA = "Geargia";

    static void register(CardScriptRegistry r) {
        // ---- Madolche : tous retournent dans le Deck quand l'adversaire les détruit ----

        r.register(SimpleScript.of(12980373L, flee(),
                on("serve", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> normalSummoned(ctx, e))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !summonable(ctx, me(ctx).hand(), MADOLCHE).isEmpty())
                        .resolve(ctx -> summonOne(ctx, summonable(ctx, me(ctx).hand(), MADOLCHE), null)).build()));

        r.register(SimpleScript.of(49374988L, flee(),
                on("nap", EffectType.IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                        .target(Targeting.oneEach(
                                (ctx, c) -> mine(ctx, c) && madolche(c) && c.position().isAttack(),
                                (ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.position().isAttack()))
                        .resolve(ctx -> {
                            List<CardInstance> both = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && up(c)).toList();
                            if (both.size() < 2) return;
                            for (CardInstance c : both) {
                                if (!c.position().isAttack()) continue;
                                ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE);
                                if (!c.position().isAttack()) ctx.lockPositionUntilTurn(c, ctx.state().turnNumber() + 1);
                            }
                        }).build()));

        r.register(SimpleScript.of(75363626L, flee(),
                on("guard", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED,
                        (ctx, c) -> up(ctx.source()) && mine(ctx, c) && madolche(c) && !Filters.hasName(c, "Madolche Chouxvalier")).build()));

        r.register(SimpleScript.of(11868731L, flee(),
                on("recipe", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> normalSummoned(ctx, e))
                        .condition(ctx -> !deckMonsters(ctx, MADOLCHE).isEmpty())
                        .resolve(ctx -> search(ctx, deckMonsters(ctx, MADOLCHE))).build(),
                on("recipe_flip", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP)
                        .condition(ctx -> !deckMonsters(ctx, MADOLCHE).isEmpty())
                        .resolve(ctx -> search(ctx, deckMonsters(ctx, MADOLCHE))).build()));

        r.register(SimpleScript.of(48252330L, flee(),
                on("butler", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> normalSummoned(ctx, e))
                        .condition(ctx -> anotherMadolche(ctx) && !fieldSpells(ctx).isEmpty())
                        .resolve(ctx -> { if (anotherMadolche(ctx)) search(ctx, fieldSpells(ctx)); }).build()));

        r.register(SimpleScript.of(74641045L, flee(),
                on("sweet", EffectType.CONTINUOUS).scalingAura(Filters.self(), ReduScriptsC::puddingBonus, ReduScriptsC::puddingBonus).build(),
                // détruite au combat, elle active après avoir quitté le Terrain : annulée si elle l'était sur le Terrain
                on("flambe", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> calculated(e) && foughtMonster(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.MONSTER_ZONE && ctx.wasNegatedWhenItLeftTheField(ctx.source())) return;
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0));
                        }).build()));

        // Madolche Chateau : +500 à tous les « Madolche » ; le choix « main au lieu du Deck » est dans toDeck().
        r.register(SimpleScript.of(14001430L,
                on("activate", EffectType.CARD_ACTIVATION).resolve(ctx ->
                        me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && madolche(c)).toList()
                                .forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))).build(),
                on("decor", EffectType.CONTINUOUS).scalingAura(
                        (ctx, c) -> ctx.source().isFaceUp() && up(c) && madolche(c), ctx -> 500, ctx -> 500).build()));

        r.register(SimpleScript.of(12940613L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && madolche(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            List<CardInstance> others = me(ctx).graveyard().stream().filter(c -> c != t && c.data.isMonster()).toList();
                            List<CardInstance> extra = others.isEmpty() ? List.of()
                                    : ctx.select("ygocraft.select.shuffle_into_deck", others, 0, 1);
                            if (ctx.shuffleIntoDeckOf(t, t.owner) == null) return;
                            me(ctx).monsters().stream().filter(c -> c.isFaceUp() && madolche(c)).toList()
                                    .forEach(c -> ctx.modifyStats(c, 800, 800));
                            if (extra.isEmpty()) return;
                            ctx.then();
                            ctx.shuffleIntoDeckOf(extra.getFirst(), extra.getFirst().owner);
                        }).build()));

        r.register(SimpleScript.of(48439321L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("dance", EffectType.TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> calculated(e) && ctx.source().zone().isOnField() && ctx.source().isFaceUp() && myMadolcheFought(ctx))
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.inflictDamage(ctx.opponent(), 300); }).build()));

        r.register(SimpleScript.of(75833426L,
                on("activate", EffectType.CARD_ACTIVATION).destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> me(ctx).graveyard().stream().noneMatch(c -> c.data.isMonster()) && cardActivation(ctx))
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null) return;
                            boolean pudding = me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.hasName(c, "Madolche Puddingcess"));
                            List<CardInstance> victims = !pudding ? List.of() : ctx.state().allCards().stream()
                                    .filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent() && c != link.source()).toList();
                            List<CardInstance> chosen = victims.isEmpty() ? List.of() : ctx.select("ygocraft.select.destroy_card", victims, 0, 1);
                            if (!ctx.negateActivationOnly(link)) return;
                            ctx.returnToHand(link.source());
                            if (chosen.isEmpty()) return;
                            ctx.then();
                            ctx.destroy(chosen.getFirst());
                        }).build()));

        // ---- Geargia ----

        r.register(SimpleScript.of(1045143L,
                on("assemble", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> normalSummoned(ctx, e)
                                || e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !handOrGraveGeargia(ctx).isEmpty())
                        .resolve(ctx -> summonOne(ctx, handOrGraveGeargia(ctx), BattlePosition.FACE_UP_DEFENSE)).build()));

        r.register(SimpleScript.of(47030842L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && geargia(c))).build(),
                on("defense", EffectType.CONTINUOUS).restriction(RestrictionKind.PROCEDURE_IN_DEFENSE, (ctx, c) -> false).build(),
                on("salvage", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> leftField(ctx, e) && ((DuelEvent.CardMoved) e).to() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && geargia(c) && !Filters.hasName(c, "Geargiaccelerator")))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        r.register(SimpleScript.of(73428497L,
                on("gears", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> 200 * (int) me(ctx).monsters().stream()
                        .filter(c -> c.isFaceUp() && geargia(c)).count(), ctx -> 0).build(),
                on("forge", EffectType.IGNITION).specialSummons().cost(Cost.tributeSelf())
                        .condition(ctx -> up(ctx.source()) && me(ctx).roomForMonster(1)
                                && !arsenalPool(ctx).isEmpty())
                        .resolve(ctx -> {
                            summonOne(ctx, arsenalPool(ctx), BattlePosition.FACE_UP_DEFENSE);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        r.register(SimpleScript.of(923596L,
                on("fold", EffectType.IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); }).build(),
                on("unfold", EffectType.FLIP).optional()
                        .condition(ctx -> !armorPool(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, armorPool(ctx))).build()));

        r.register(SimpleScript.of(28912357L,
                on("crank", EffectType.IGNITION).oncePerTurn().cost(Cost.detach(1))
                        .condition(ctx -> up(ctx.source()) && !gigantPool(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, gigantPool(ctx))).build(),
                on("parting", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> leftField(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && geargia(c) && ctx.levelAtMost(c, 3) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));

        // ---- Divers ----

        // Revival Golem — envoyée du Deck au Cimetière : Invocation Spéciale ou retour en main (une fois par tour).
        r.register(SimpleScript.of(87347365L, on("revive", EffectType.TRIGGER).hardOncePerTurn().specialSummons()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD
                        && (e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid && s.from() == ZoneType.DECK
                        || e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.DECK))
                .cost(Cost.declaring("ygocraft.select.revival_golem", ctx -> {
                    List<String> options = new ArrayList<>(List.of("ygocraft.option.to_hand"));
                    if (me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source())) options.add("ygocraft.option.summon");
                    return options;
                }))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.GRAVEYARD) return;
                    if (ctx.costValue() == 0) ctx.returnToHand(self);
                    else if (me(ctx).freeMonsterZone() >= 0) ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                }).build()));

        // Backup Warrior — Invocation depuis la main si vos seuls monstres sont 2 monstres en Défense ; pas de Synchro ce tour.
        r.register(SimpleScript.of(95637655L,
                on("procedure", EffectType.CONTINUOUS).procedure(new SummonProcedure(new NoMaterials(ctx ->
                        !ctx.synchroSummonedThisTurn(ctx.controller()) && me(ctx).monsters().size() == 2
                                && me(ctx).monsters().stream().noneMatch(c -> c.position().isAttack())),
                        false, 0, null, false, false, List.of(), false, false, false)).build(),
                on("reserve", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        ctx.forbidSynchroSummonThisTurn(ctx.controller());
                }).build()));

        // Three Thousand Needles — en Défense, attaquée par plus faible que sa DEF : détruit l'attaquant.
        r.register(SimpleScript.of(7852878L, on("needles", EffectType.TRIGGER).canMissTiming().allowedInDamageStep()
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> calculated(e) && needlesVictim(ctx) != null)
                .resolve(ctx -> { CardInstance a = needlesVictim(ctx); if (a != null) ctx.destroy(a); }).build()));

        // Void Trap Hole — annule puis détruit 1 monstre de 2000+ ATK que l'adversaire vient d'Invoquer Spécialement.
        r.register(SimpleScript.of(1005587L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !voidVictims(ctx).isEmpty())
                .cost(Cost.of(c -> true, ctx -> voidVictims(ctx).forEach(m -> ctx.setCardCounter(m, "void_" + ctx.source().uid, 1))))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().allCards().stream().filter(m -> up(m)
                            && ctx.cardCounter(m, "void_" + ctx.source().uid) == 1 && ctx.effectiveAtk(m) >= 2000).toList();
                    if (found.isEmpty()) return;
                    CardInstance t = found.size() == 1 ? found.getFirst()
                            : ctx.select("ygocraft.select.destroy", found, 1, 1).getFirst();
                    ctx.negateEffects(t);
                    ctx.destroy(t);
                }).build()));

        // Compulsory Escape Device — chaque joueur choisit 1 de ses monstres et le mélange dans le Deck.
        r.register(SimpleScript.of(48216773L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !me(ctx).monsters().isEmpty() && !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> chosen = new ArrayList<>();
                    int first = ctx.state().turnPlayer();
                    for (int p : new int[]{first, 1 - first}) {
                        List<CardInstance> own = ctx.state().player(p).monsters();
                        if (!own.isEmpty()) chosen.addAll(ctx.select(p, "ygocraft.select.shuffle_into_deck", own, 1, 1));
                    }
                    chosen.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                }).build()));
    }

    // ---- aides ----

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static com.ygocraft.engine.state.PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return up(c) && c.controller() == ctx.controller(); }

    private static boolean madolche(CardInstance c) { return Filters.isArchetype(c, MADOLCHE); }

    private static boolean geargia(CardInstance c) { return Filters.isArchetype(c, GEARGIA); }

    private static boolean calculated(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION;
    }

    private static boolean normalSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean leftField(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && !m.to().isOnField();
    }

    /** « Détruite par une carte adverse et envoyée à votre Cimetière : mélangez-la dans le Deck » (obligatoire). */
    public static EffectDefinition flee() {
        return on("flee", EffectType.TRIGGER)
                .when((ctx, e) -> {
                    CardInstance self = ctx.source();
                    return e instanceof DuelEvent.CardDestroyed d && d.uid() == self.uid && self.zone() == ZoneType.GRAVEYARD
                            && ctx.destroyedBy(self) != self.owner && ctx.controllerWhenItLeftTheField(self) == self.owner;
                })
                .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) toDeck(ctx, ctx.source()); }).build();
    }

    /** Retour au Deck par l'effet d'un monstre « Madolche » : avec le Château, la main est permise. */
    private static void toDeck(EffectContext ctx, CardInstance c) {
        toDeck(ctx, c, wantsHand(ctx, c));
    }

    /** Madolche Chateau : poser la question AVANT toute modification de la résolution. */
    public static boolean wantsHand(EffectContext ctx, CardInstance c) {
        boolean chateau = ctx.state().allCards().stream().anyMatch(f -> f.zone() == ZoneType.FIELD_ZONE && f.isFaceUp()
                && f.controller() == c.owner && Filters.hasName(f, "Madolche Chateau") && !ctx.effectsNegated(f));
        return chateau && c.data.isMonster() && ctx.chooseOption(c.owner, "ygocraft.select.madolche_return",
                List.of("ygocraft.option.to_deck", "ygocraft.option.to_hand")) == 1;
    }

    public static void toDeck(EffectContext ctx, CardInstance c, boolean hand) {
        if (hand) ctx.returnToHand(c);
        else ctx.shuffleIntoDeckOf(c, c.owner);
    }

    private static List<CardInstance> summonable(EffectContext ctx, List<CardInstance> from, String archetype) {
        return from.stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, archetype) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> handOrGraveGeargia(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>(me(ctx).hand());
        pool.addAll(me(ctx).graveyard());
        return summonable(ctx, pool, GEARGIA);
    }

    private static List<CardInstance> arsenalPool(EffectContext ctx) {
        return summonable(ctx, me(ctx).deck(), GEARGIA).stream().filter(c -> !Filters.hasName(c, "Geargiarsenal")).toList();
    }

    /** Invoque 1 monstre choisi ; {@code position} null = au choix. */
    private static void summonOne(EffectContext ctx, List<CardInstance> pool, BattlePosition position) {
        if (pool.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
        ctx.specialSummon(c, ctx.controller(), position != null ? position : ctx.choosePosition(c));
    }

    private static List<CardInstance> deckMonsters(EffectContext ctx, String archetype) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, archetype)).toList();
    }

    private static List<CardInstance> fieldSpells(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD).toList();
    }

    private static List<CardInstance> armorPool(EffectContext ctx) {
        return deckMonsters(ctx, GEARGIA).stream().filter(c -> !Filters.hasName(c, "Geargiarmor")).toList();
    }

    private static List<CardInstance> gigantPool(EffectContext ctx) {
        CardFilter machine = (x, c) -> c.data.isMonster() && x.race(c) == com.ygocraft.engine.card.MonsterRace.MACHINE && x.levelAtMost(c, 4);
        List<CardInstance> pool = new ArrayList<>(me(ctx).deck());
        pool.addAll(me(ctx).graveyard());
        return pool.stream().filter(c -> machine.test(ctx, c) && ctx.addable(c)).toList();
    }

    /** Ajoute à la main 1 carte du Deck (ou du Cimetière) et mélange si elle venait du Deck. */
    private static void search(EffectContext ctx, List<CardInstance> pool) {
        if (pool.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.add_to_hand", pool, 1, 1).getFirst();
        boolean deck = c.zone() == ZoneType.DECK;
        ctx.returnToHand(c);
        if (deck) ctx.shuffleDeck(ctx.controller());
    }

    private static boolean anotherMadolche(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c != ctx.source() && up(c) && madolche(c));
    }

    private static int puddingBonus(EffectContext ctx) {
        return me(ctx).graveyard().stream().noneMatch(c -> c.data.isMonster()) ? 800 : 0;
    }

    /** La source a combattu un monstre adverse au dernier calcul des dommages. */
    private static boolean foughtMonster(EffectContext ctx) {
        int[] b = ctx.lastBattle();
        return b != null && b[1] >= 0 && ctx.foughtInLastBattle(ctx.source());
    }

    private static boolean myMadolcheFought(EffectContext ctx) {
        int[] b = ctx.lastBattle();
        if (b == null) return false;
        for (int uid : new int[]{b[0], b[1]}) {
            CardInstance c = uid < 0 ? null : ctx.state().card(uid);
            if (c != null && c.data.isMonster() && madolche(c)
                    && (c.zone() == ZoneType.MONSTER_ZONE ? c.controller() : ctx.controllerWhenItLeftTheField(c)) == ctx.controller())
                return true;
        }
        return false;
    }

    private static CardInstance needlesVictim(EffectContext ctx) {
        int[] b = ctx.lastBattle();
        CardInstance self = ctx.source();
        if (b == null || b[1] != self.uid || !up(self) || self.position().isAttack()) return null;
        CardInstance a = ctx.state().card(b[0]);
        return a != null && up(a) && ctx.effectiveAtk(a) < ctx.effectiveDef(self) ? a : null;
    }

    private static boolean cardActivation(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.effect().type() == EffectType.CARD_ACTIVATION
                && (link.source().data.isSpell() || link.source().data.isTrap());
    }

    private static List<CardInstance> voidVictims(EffectContext ctx) {
        return ctx.recentEvents().stream()
                .filter(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type().isSpecial())
                .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                .filter(c -> c != null && up(c) && ctx.effectiveAtk(c) >= 2000).toList();
    }
}
