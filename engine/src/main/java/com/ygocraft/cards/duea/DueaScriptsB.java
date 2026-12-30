package com.ygocraft.cards.duea;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.summon.MaterialRules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/** Duelist Alliance, lot B : les « Shaddoll » et quelques cartes diverses. */
public final class DueaScriptsB {
    private DueaScriptsB() {}

    private static final String FALCO = "Shaddoll Falco", HEDGEHOG = "Shaddoll Hedgehog", SQUAMATA = "Shaddoll Squamata", CORE = "Shaddoll Core";
    private static final String SPELLSTONE = "shown_counter";
    static final CardData HIPPO_TOKEN = CardData.monster(18027139L, "Hippo Token",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.BEAST, 1, 0, 0), "");

    static void register(CardScriptRegistry r) {
        monsters(r);
        fusions(r);
        cards(r);
    }

    // =========================================================================== monstres FLIP

    private static void monsters(CardScriptRegistry r) {
        // Shaddoll Falco
        add(r, 37445295L,
                flip("falco#flip").specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster() && shaddoll(c)
                                && !c.data.name().equals(FALCO) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE)))
                        .condition(DueaScriptsB::room)
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                        }),
                sent("grave_falco#sent").specialSummons()
                        .condition(ctx -> inGrave(ctx) && room(ctx) && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE))
                        .resolve(ctx -> {
                            if (inGrave(ctx) && room(ctx)) ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                        }));

        // Shaddoll Hedgehog
        add(r, 4939890L,
                flip("hedgehog#flip")
                        .condition(ctx -> any(ctx, me(ctx).deck(), DueaScriptsB::spellTrap))
                        .resolve(ctx -> search(ctx, DueaScriptsB::spellTrap)),
                sent("grave_hedgehog#sent")
                        .condition(ctx -> any(ctx, me(ctx).deck(), c -> otherMonster(c, HEDGEHOG)))
                        .resolve(ctx -> search(ctx, c -> otherMonster(c, HEDGEHOG))));

        // Shaddoll Squamata
        add(r, 30328508L,
                flip("squamata#flip").threatensMonsters()
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                sent("grave_squamata#sent")
                        .condition(ctx -> any(ctx, me(ctx).deck(), c -> shaddoll(c) && !c.data.name().equals(SQUAMATA)))
                        .resolve(ctx -> sendFromDeck(ctx, c -> shaddoll(c) && !c.data.name().equals(SQUAMATA))));

        // Shaddoll Dragon
        add(r, 77723643L,
                flip("dragon#flip").target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                sent("grave_dragon#sent")
                        .target(Targeting.exactly(1, (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Shaddoll Beast
        add(r, 3717252L,
                flip("beast#flip").drawsCards().makesDiscard()
                        .condition(ctx -> me(ctx).deck().size() >= 2)
                        .resolve(ctx -> {
                            ctx.draw(ctx.controller(), 2);
                            ctx.then();
                            List<CardInstance> hand = me(ctx).hand();
                            if (!hand.isEmpty()) ctx.discard(ctx.select("ygocraft.select.discard", hand, 1, 1).getFirst());
                        }),
                sent("grave_beast#sent").drawsCards()
                        .condition(ctx -> !me(ctx).deck().isEmpty())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Shaddoll Hound : les effets FLIP ne s'activent pas, sauf ceux des « Shaddoll ».
        add(r, 52551211L,
                flip("hound#flip").target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && shaddoll(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }),
                sent("grave_hound#sent")
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !(c.data.isMonster() && c.data.monster().isLink())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            if (t.isFaceUp())
                                ctx.changePosition(t, t.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                            else if (shaddoll(t)) ctx.changePosition(t, BattlePosition.FACE_UP_ATTACK);
                            else ctx.flipWithoutEffect(t, BattlePosition.FACE_UP_ATTACK);
                        }));
    }

    // =========================================================================== Fusions

    private static void fusions(CardScriptRegistry r) {
        // El Shaddoll Winda
        add(r, 94977269L,
                on("guard", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT, (ctx, c) -> c == ctx.source()),
                on("lock", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN, (ctx, c) -> true),
                recover("grave_winda#recover"));

        // El Shaddoll Construct
        add(r, 20366274L,
                on("send", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .condition(ctx -> any(ctx, me(ctx).deck(), DueaScriptsB::shaddoll))
                        .resolve(ctx -> sendFromDeck(ctx, DueaScriptsB::shaddoll)),
                on("break", EffectType.TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && foeInBattle(ctx) != null)
                        .resolve(ctx -> { CardInstance foe = foeInBattle(ctx); if (foe != null) ctx.destroy(foe); }),
                recover("grave_construct#recover"));

        // Shaddoll Fusion
        add(r, 44394295L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> !options(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> fusions = options(ctx);
                            if (fusions.isEmpty()) return;
                            CardInstance f = ctx.select("ygocraft.select.fusion_monster", fusions, 1, 1).getFirst();
                            var zones = new java.util.HashSet<>(com.ygocraft.cards.lob.LobScripts.HAND_AND_FIELD);
                            if (deckAllowed(ctx)) zones.add(ZoneType.DECK);
                            summon(ctx, f, pool(ctx), mats -> com.ygocraft.cards.lob.LobScripts.chainOr(ctx, f, mats, zones,
                                    m -> ctx.fusionSummon(f, m)));
                        }));
    }

    /** Main, Terrain et, si l'adversaire contrôle un monstre Invoqué Spécialement depuis l'Extra Deck, le Deck. */
    private static List<CardInstance> pool(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>(me(ctx).hand().stream().filter(c -> c != ctx.source() && c.data.isMonster()).toList());
        pool.addAll(me(ctx).monsters());
        if (deckAllowed(ctx))
            me(ctx).deck().stream().filter(c -> c.data.isMonster()).forEach(pool::add);
        if (ctx.chainMaterial()) com.ygocraft.cards.lob.LobScripts.addChainMaterials(ctx, pool);
        return pool;
    }

    private static boolean deckAllowed(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream()
                .anyMatch(c -> ctx.wasSpecialSummoned(c) && ctx.arrivedFrom(c) == ZoneType.EXTRA_DECK);
    }

    private static List<CardInstance> options(EffectContext ctx) { return options(ctx, pool(ctx)); }

    /** Monstres Fusion « Shaddoll » que la réserve {@code pool} permet d'Invoquer. */
    public static List<CardInstance> options(EffectContext ctx, List<CardInstance> pool) {
        if (ctx.isRuleActive(RestrictionKind.NO_FUSION_SUMMONS)) return List.of();
        return me(ctx).extraDeck().stream()
                .filter(f -> f.data.monster().frame() == MonsterFrame.FUSION && shaddoll(f) && !pairs(ctx, f, pool).isEmpty()).toList();
    }

    /** Prison de l'Ombre : la carte Terrain du joueur, si elle peut prêter un monstre adverse. */
    private static CardInstance prison(EffectContext ctx) {
        CardInstance c = me(ctx).fieldZone();
        return c != null && c.isFaceUp() && c.data.name().equals("Curse of the Shadow Prison") && !ctx.effectsNegated(c)
                && ctx.cardCounter(c, SPELLSTONE) >= 3 ? c : null;
    }

    /** Fusions « Shaddoll » possibles avec {@code forced} parmi les Matériels. */
    public static List<CardInstance> options(EffectContext ctx, List<CardInstance> pool, CardInstance forced) {
        return options(ctx, pool).stream().filter(f -> pairs(ctx, f, pool).stream().anyMatch(p -> p.contains(forced))).toList();
    }

    /** Monstres adverses que la Prison de l'Ombre permet d'utiliser pour cette Fusion (1 au plus). */
    public static List<CardInstance> borrowable(EffectContext ctx, CardInstance fusion) {
        if (!shaddoll(fusion) || prison(ctx) == null) return List.of();
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.isFaceUp() && !ctx.unaffectedByThisEffect(c)).toList();
    }

    /** Paires de Matériels valides (les « Shaddoll » Fusion en demandent 2), au plus 1 monstre adverse. */
    private static List<List<CardInstance>> pairs(EffectContext ctx, CardInstance f, List<CardInstance> own) {
        List<CardInstance> foes = borrowable(ctx, f);
        List<CardInstance> all = new ArrayList<>(own);
        all.addAll(foes);
        boolean fromExtra = ctx.canBeFusionSummoned(f);
        boolean full = me(ctx).freeMonsterZone() < 0;
        List<List<CardInstance>> out = new ArrayList<>();
        for (int i = 0; i < all.size(); i++)
            for (int j = i + 1; j < all.size(); j++) {
                CardInstance a = all.get(i), b = all.get(j);
                if (foes.contains(a) && foes.contains(b)) continue;
                if (!fromExtra && !(full && (ownMonster(ctx, a) || ownMonster(ctx, b)))) continue;
                if (MaterialRules.fusion(f.data, List.of(ctx.materialData(a), ctx.materialData(b)))) out.add(List.of(a, b));
            }
        return out;
    }

    /**
     * Invocation Fusion d'un « Shaddoll » par n'importe quel effet : choix des Matériels un par un parmi {@code own} (réserve
     * de l'effet) et le monstre adverse de la Prison de l'Ombre ; {@code invoke} est l'Invocation propre à l'effet.
     */
    public static boolean summon(EffectContext ctx, CardInstance f, List<CardInstance> own,
                                 java.util.function.Predicate<List<CardInstance>> invoke) {
        return summon(ctx, f, own, null, invoke);
    }

    /** Avec un Matériel imposé ({@code forced}, Nephe Shaddoll Fusion ; {@code null} = libre). */
    public static boolean summon(EffectContext ctx, CardInstance f, List<CardInstance> own, CardInstance forced,
                                 java.util.function.Predicate<List<CardInstance>> invoke) {
        List<List<CardInstance>> pairs = pairs(ctx, f, own).stream().filter(p -> forced == null || p.contains(forced)).toList();
        if (pairs.isEmpty()) return false;
        CardInstance first = ctx.select("ygocraft.select.fusion_materials",
                pairs.stream().flatMap(List::stream).distinct().toList(), 1, 1).getFirst();
        List<CardInstance> partners = pairs.stream().filter(p -> p.contains(first))
                .map(p -> p.get(p.get(0) == first ? 1 : 0)).distinct().toList();
        CardInstance second = ctx.select("ygocraft.select.fusion_materials", partners, 1, 1).getFirst();
        List<CardInstance> mats = List.of(first, second);
        List<CardInstance> foes = borrowable(ctx, f);
        CardInstance curse = mats.stream().anyMatch(foes::contains) ? prison(ctx) : null;
        boolean fromDeck = mats.stream().anyMatch(c -> c.zone() == ZoneType.DECK);
        List<CardInstance> lent = new ArrayList<>(foes);
        lent.addAll(own);
        ctx.lendFusionMaterials(lent);
        BattlePosition pos = ctx.choosePosition(f);
        int counters = curse == null ? 0 : ctx.cardCounter(curse, SPELLSTONE);
        boolean done = invoke.test(mats);
        if (done) {
            ctx.summonedInPosition(f, pos);
            if (curse != null) ctx.setCardCounter(curse, SPELLSTONE, counters - 3);
        }
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
        return done;
    }

    private static boolean ownMonster(EffectContext ctx, CardInstance c) { return mine(ctx, c, ZoneType.MONSTER_ZONE); }

    private static CardInstance foeInBattle(EffectContext ctx) {
        CardInstance me = ctx.source(), a = ctx.attacker(), t = ctx.attackTarget();
        CardInstance foe = a == me ? t : t == me ? a : null;
        return me.zone() == ZoneType.MONSTER_ZONE && foe != null && foe.zone() == ZoneType.MONSTER_ZONE && ctx.wasSpecialSummoned(foe) ? foe : null;
    }

    public static EffectDefinition.Builder recover(String key) {
        return on(key, EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD && inGrave(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && spellTrap(c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); });
    }

    // =========================================================================== autres cartes

    private static void cards(CardScriptRegistry r) {
        // Curse of the Shadow Prison
        add(r, 81788994L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("charge", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.GraveByCardEffect g)) return;
                    CardInstance c = ctx.state().card(g.uid());
                    if (c != null && c.data.isMonster() && !c.data.isTrap() && shaddoll(c))
                        ctx.setCardCounter(ctx.source(), SPELLSTONE, ctx.cardCounter(ctx.source(), SPELLSTONE) + 1);
                }),
                on("shadow", EffectType.CONTINUOUS).scalingAura(
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.opponent(),
                        ctx -> ctx.state().turnPlayer() == ctx.opponent() ? -100 * ctx.cardCounter(ctx.source(), SPELLSTONE) : 0,
                        ctx -> 0));

        // Sinister Shadow Games
        add(r, 77505534L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> any(ctx, me(ctx).deck(), DueaScriptsB::shaddoll))
                        .resolve(ctx -> {
                            if (!sendFromDeck(ctx, DueaScriptsB::shaddoll)) return;
                            List<CardInstance> down = me(ctx).monsters().stream().filter(c -> !c.isFaceUp() && shaddoll(c)).toList();
                            if (down.isEmpty()) return;
                            ctx.then();
                            ctx.select("ygocraft.select.change_position", down, 0, down.size())
                                    .forEach(c -> ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE));
                        }));

        // Shaddoll Core
        MonsterData core = new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.DARK, MonsterRace.SPELLCASTER, 9, 1450, 1950);
        add(r, 4904633L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(DueaScriptsB::room)
                        .resolve(ctx -> ctx.specialSummonAsTrapMonster(core, ctx.choosePosition(ctx.source()))),
                sent("grave_core#sent")
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && spellTrap(c) && !c.data.name().equals(CORE)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Hippo Carnival ; le Jeton porte l'interdiction d'Invoquer depuis l'Extra Deck.
        add(r, 18027139L, on("fence", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                (ctx, c) -> c.zone() == ZoneType.EXTRA_DECK && c.owner == ctx.source().owner));
        add(r, 18027138L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> freeZones(ctx) >= 3)
                        .resolve(ctx -> {
                            int me = ctx.controller();
                            if (freeZones(ctx) < 3) return;
                            for (int i = 0; i < 3; i++) {
                                List<CardInstance> before = List.copyOf(me(ctx).monsters());
                                if (!ctx.specialSummonToken(HIPPO_TOKEN, me, BattlePosition.FACE_UP_ATTACK)) break;
                                me(ctx).monsters().stream().filter(t -> !before.contains(t)).forEach(t -> ctx.forbidTribute(t, true));
                            }
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ATTACK_TARGET,
                                    (c2, c) -> c.controller() == me && !c.data.name().equals(HIPPO_TOKEN.name()));
                        }));

        // Hot Red Dragon Archfiend
        add(r, 39765958L,
                on("blaze", EffectType.IGNITION).oncePerTurn().threatensMonsters()
                        .condition(ctx -> faceUp(ctx.source()) && ctx.state().phase() == Phase.MAIN1 && !others(ctx).isEmpty())
                        .cost(Cost.of(ctx -> true, ctx -> {
                            int p = ctx.controller(), uid = ctx.source().uid, inc = ctx.source().incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK,
                                    (c2, c) -> c.controller() == p && (c.uid != uid || c.incarnation() != inc));
                        }))
                        .resolve(ctx -> ctx.destroyAll(others(ctx))));

        // Swamp Mirrorer : Type et Attribut déclarés à l'activation (costValue = Type + nbTypes × Attribut).
        MonsterRace[] races = MonsterRace.values();
        Attribute[] attributes = Attribute.values();
        add(r, 50277973L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(DueaScriptsB::room)
                        .cost(Cost.declaring(Cost.declaring("ygocraft.select.declare_type", ctx -> keys("ygocraft.race.", races)),
                                "ygocraft.select.declare_attribute", ctx -> keys("ygocraft.attribute.", attributes)))
                        .resolve(ctx -> {
                            int v = ctx.costValue();
                            MonsterData as = new MonsterData(MonsterFrame.NORMAL, Set.of(), attributes[v / races.length],
                                    races[v % races.length], 4, 1800, 1000);
                            ctx.specialSummonAsTrapMonster(as, ctx.choosePosition(ctx.source()));
                        }));

        // Sorcerous Spell Wall
        add(r, 81231742L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("atk", EffectType.CONTINUOUS).scalingAura((ctx, c) -> myMonsterUp(ctx, c),
                        ctx -> ctx.state().turnPlayer() == ctx.controller() ? 300 : 0, ctx -> 0),
                on("def", EffectType.CONTINUOUS).scalingAura((ctx, c) -> myMonsterUp(ctx, c),
                        ctx -> 0, ctx -> ctx.state().turnPlayer() != ctx.controller() ? 300 : 0));
    }

    // =========================================================================== aides

    private static List<String> keys(String prefix, Enum<?>[] values) {
        return Arrays.stream(values).map(x -> prefix + x.name().toLowerCase(Locale.ROOT)).toList();
    }

    private static List<CardInstance> others(EffectContext ctx) {
        return ctx.state().monstersOnField().stream()
                .filter(c -> c != ctx.source() && c.position() == BattlePosition.FACE_UP_ATTACK).toList();
    }

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean myMonsterUp(EffectContext ctx, CardInstance c) { return faceUp(c) && c.controller() == ctx.controller(); }

    private static int freeZones(EffectContext ctx) { return 5 - me(ctx).monsters().size(); }

    private static com.ygocraft.engine.state.PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean inGrave(EffectContext ctx) { return ctx.source().zone() == ZoneType.GRAVEYARD; }

    private static boolean mine(EffectContext ctx, CardInstance c, ZoneType zone) {
        return c.zone() == zone && (zone == ZoneType.MONSTER_ZONE ? c.controller() : c.owner) == ctx.controller();
    }

    private static boolean shaddoll(CardInstance c) { return Filters.isArchetype(c, "Shaddoll"); }

    private static boolean spellTrap(CardInstance c) { return (c.data.isSpell() || c.data.isTrap()) && shaddoll(c); }

    private static boolean otherMonster(CardInstance c, String not) {
        return c.data.isMonster() && !c.data.isTrap() && shaddoll(c) && !c.data.name().equals(not);
    }

    private static boolean any(EffectContext ctx, List<CardInstance> from, Predicate<CardInstance> f) { return from.stream().anyMatch(f); }

    private static void search(EffectContext ctx, Predicate<CardInstance> f) {
        List<CardInstance> found = me(ctx).deck().stream().filter(f).toList();
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    /** Envoie 1 carte du Deck au Cimetière ; vrai si elle y est arrivée. */
    private static boolean sendFromDeck(EffectContext ctx, Predicate<CardInstance> f) {
        List<CardInstance> found = me(ctx).deck().stream().filter(f).toList();
        if (found.isEmpty()) return false;
        CardInstance c = ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst();
        ctx.sendToGraveyard(c);
        ctx.shuffleDeck(ctx.controller());
        return c.zone() == ZoneType.GRAVEYARD;
    }

    /** « FLIP: You can … » ; 1 effet de la carte par tour (partagé avec l'effet « envoyée au Cimetière »). */
    private static EffectDefinition.Builder flip(String key) { return on(key, EffectType.FLIP).optional().hardOncePerTurn(); }

    /** « If this card is sent to the GY by a card effect: You can … ». */
    private static EffectDefinition.Builder sent(String key) {
        return on(key, EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.GraveByCardEffect g && g.uid() == ctx.source().uid && inGrave(ctx));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
