package com.ygocraft.cards.nech;

import com.ygocraft.cards.duea.DueaScriptsB;
import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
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
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** The New Challengers, lot C : « Peluchimal » / « Frourreur », Marionnettes de l'Ombre et cartes diverses. */
final class NechScriptsC {
    private NechScriptsC() {}

    private static final String SABRES = "Edge Imp Sabres", POLY = "Polymerization", VENDOR = "Toy Vendor";

    static void register(CardScriptRegistry r) {
        fluffals(r);
        frightfurs(r);
        shaddolls(r);
        others(r);
    }

    // =========================================================================== Peluchimaux

    private static void fluffals(CardScriptRegistry r) {
        // Edge Imp Sabres — If this card is in your GY: You can place 1 card from your hand on the top of the Deck; Special
        // Summon this card in Defense Position. You can only use this effect of "Edge Imp Sabres" once per turn.
        add(r, 30068120L, on("grave_sabres", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0
                        && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                .cost(Cost.choose("ygocraft.select.top_of_deck", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.sendToDeckTop(l.getFirst())))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }));

        // Fluffal Leo — When this card declares an attack: It gains 500 ATK until the end of the Battle Phase.
        add(r, 66457138L, on("roar", EffectType.TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                .resolve(ctx -> {
                    if (faceUpMonster(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 500, 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                }));

        // Fluffal Bear — You can send this card from your hand to the GY; Set 1 "Toy Vendor" directly from your Deck.
        // You can Tribute this card, then target 1 "Polymerization" in your GY; add it to your hand. You can only use 1
        // "Fluffal Bear" effect per turn, and only once that turn.
        add(r, 3841833L,
                on("bear#hand", EffectType.IGNITION).hardOncePerTurn().fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeSpellTrapZone() >= 0
                                && me(ctx).deck().stream().anyMatch(c -> Filters.hasName(c, VENDOR)))
                        .cost(Cost.sending(Cost.of(ctx -> true, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(c -> Filters.hasName(c, VENDOR)).toList();
                            if (found.isEmpty() || me(ctx).freeSpellTrapZone() < 0) return;
                            ctx.setFromHand(ctx.select("ygocraft.select.set_st_from_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("bear#poly", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> faceUpMonster(ctx.source()))
                        .cost(Cost.of(ctx -> ctx.canBeTributed(ctx.source()), ctx -> ctx.tribute(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && Filters.hasName(c, POLY)))
                        .resolve(NechScriptsC::returnTarget));

        // Fluffal Dog — When this card is Normal or Special Summoned from the hand: You can add 1 "Edge Imp Sabres" or 1
        // "Fluffal" monster from your Deck to your hand, except "Fluffal Dog". Once per turn.
        add(r, 39246582L, fromHandSummon("dog#search").hardOncePerTurn()
                .condition(ctx -> searchable(ctx, c -> fluffalOrSabres(c, "Fluffal Dog")))
                .resolve(ctx -> search(ctx, c -> fluffalOrSabres(c, "Fluffal Dog"))));

        // Fluffal Owl — When this card is Normal or Special Summoned from the hand: You can add 1 "Polymerization" from your
        // Deck to your hand. You can pay 500 LP; Fusion Summon 1 "Frightfur" Fusion Monster using monsters from your hand
        // or field. You can only use 1 "Fluffal Owl" effect per turn, and only once that turn.
        add(r, 65331686L,
                fromHandSummon("owl#search").hardOncePerTurn()
                        .condition(ctx -> searchable(ctx, c -> Filters.hasName(c, POLY)))
                        .resolve(ctx -> search(ctx, c -> Filters.hasName(c, POLY))),
                on("owl#fuse", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> faceUpMonster(ctx.source()) && LobScripts.canFuse(ctx, NechScriptsC::frightfur, false))
                        .cost(Cost.of(ctx -> me(ctx).lifePoints() >= 500, ctx -> ctx.payLifePoints(500)))
                        .resolve(ctx -> LobScripts.fuse(ctx, false, NechScriptsC::frightfur, false)));

        // Fluffal Cat — If this card is sent to the GY as a Fusion Material for a Fusion Summon: You can target 1
        // "Polymerization" in your GY; add it to your hand. Once per turn.
        add(r, 2729285L, asMaterial("grave_cat")
                .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && Filters.hasName(c, POLY)))
                .resolve(NechScriptsC::returnTarget));

        // Fluffal Rabbit — same, target 1 "Edge Imp Sabres" or 1 "Fluffal" monster in your GY, except "Fluffal Rabbit".
        add(r, 38124994L, asMaterial("grave_rabbit")
                .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c != ctx.source()
                        && fluffalOrSabres(c, "Fluffal Rabbit")))
                .resolve(NechScriptsC::returnTarget));

        // Toy Vendor — Once per turn: You can discard 1 card; draw 1 card and show it, then if it is a "Fluffal" monster,
        // you can Special Summon 1 monster from your hand. Otherwise, discard the card you drew. If this card is sent to the
        // GY: You can add 1 "Edge Imp Sabres" or 1 "Fluffal" monster from your Deck to your hand.
        add(r, 70245411L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("vend", EffectType.IGNITION).oncePerTurn().drawsCards().specialSummons().makesDiscard()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && !me(ctx).deck().isEmpty())
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                        .resolve(NechScriptsC::vend),
                on("grave_vendor#search", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> searchable(ctx, c -> fluffalOrSabres(c, "")))
                        .resolve(ctx -> search(ctx, c -> fluffalOrSabres(c, ""))));
    }

    private static void vend(EffectContext ctx) {
        CardInstance vendor = ctx.source();
        if (vendor.zone() != ZoneType.SPELL_TRAP_ZONE || !vendor.isFaceUp() || me(ctx).deck().isEmpty()) return;
        CardInstance top = me(ctx).deck().getFirst();
        ctx.draw(ctx.controller(), 1);
        if (top.zone() != ZoneType.HAND) return;
        ctx.reveal(top);
        if (!(top.data.isMonster() && named(top, "Fluffal"))) {
            ctx.discard(top);
            return;
        }
        List<CardInstance> found = me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.canBeSpecialSummoned(c)).toList();
        if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
        List<CardInstance> pick = ctx.select("ygocraft.select.summon_from_hand", found, 0, 1);
        if (pick.isEmpty()) return;
        ctx.specialSummon(pick.getFirst(), ctx.controller(), ctx.choosePosition(pick.getFirst()));
    }

    // =========================================================================== Frourreurs

    private static void frightfurs(CardScriptRegistry r) {
        // Frightfur Bear — "Edge Imp Sabres" + "Fluffal Bear". When this card destroys an opponent's monster by battle and
        // sends it to the GY: You can equip that monster to this card as an Equip Spell with this effect.
        // ● The equipped monster gains 1000 ATK.
        add(r, 85545073L, on("devour", EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && faceUpMonster(ctx.source())
                        && victim(ctx) != null && victim(ctx).uid == d.uid())
                .condition(ctx -> faceUpMonster(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0 && victim(ctx) != null
                        && victim(ctx).zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    CardInstance v = victim(ctx);
                    if (v != null && v.zone() == ZoneType.GRAVEYARD && faceUpMonster(ctx.source()) && ctx.equipMonster(v, ctx.source()))
                        ctx.adjustEquipBonus(v, 1000, 0);
                }));

        // Frightfur Wolf — "Edge Imp Sabres" + 1 or more "Fluffal" monsters. Must be Fusion Summoned with the above materials.
        // Can attack a number of times each Battle Phase, up to the number of Fusion Materials used for its Fusion Summon.
        add(r, 11039171L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                rule("heads", RestrictionKind.ATTACKS_PER_FUSION_MATERIAL, Filters.self()));

        // First of the Dragons — 2 Normal Monsters. Must be Fusion Summoned. You can only control 1. Cannot be destroyed by
        // battle, except by battle with a Normal Monster, and is unaffected by other monsters' effects.
        add(r, 10817524L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                rule("scales", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source() && !facesNormal(ctx)),
                rule("elder", RestrictionKind.UNAFFECTED_BY_OTHER_MONSTER_EFFECTS, Filters.self()));
    }

    private static boolean facesNormal(EffectContext ctx) {
        CardInstance self = ctx.source(), a = ctx.attacker(), t = ctx.attackTarget();
        CardInstance foe = a == self ? t : t == self ? a : null;
        return foe != null && foe.isNormalMonster();
    }

    private static CardInstance victim(EffectContext ctx) {
        List<CardInstance> v = ctx.destroyedByBattleThisTurn(ctx.source());
        return v.isEmpty() ? null : v.getLast();   // un monstre combattu est toujours adverse
    }

    // =========================================================================== Marionnettes de l'Ombre

    private static void shaddolls(CardScriptRegistry r) {
        // El Shaddoll Grysta — When your opponent would Special Summon a monster(s) while you have a "Shaddoll" card in your
        // hand (Quick Effect): negate the Summon, destroy, then send 1 "Shaddoll" card from your hand to the GY. Once per turn.
        // If this card is sent to the GY: target 1 "Shaddoll" Spell/Trap in your GY; add it to your hand.
        add(r, 48424886L,
                on("grysta", EffectType.QUICK).hardOncePerTurn().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> faceUpMonster(ctx.source()) && hasShaddollInHand(ctx) && !opposingSpecialSummons(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> summoned = opposingSpecialSummons(ctx);
                            if (summoned.isEmpty()) return;
                            summoned.forEach(ctx::negateSummon);
                            sendShaddoll(ctx);
                        }),
                DueaScriptsB.recover("grave_grysta#recover"));

        // El Shaddoll Shekhinaga — When a Special Summoned monster activates its effect while you have a "Shaddoll" card in
        // your hand (Quick Effect): negate the activation, destroy, then send 1 "Shaddoll" card from your hand. Once per turn.
        add(r, 74822425L,
                on("shekhinaga", EffectType.QUICK).hardOncePerTurn().allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> faceUpMonster(ctx.source()) && hasShaddollInHand(ctx) && specialMonsterActivating(ctx))
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null || !ctx.negateActivationOnly(link)) return;
                            CardInstance m = link.source();
                            if (ctx.sourceStillThere(link) != null && m.zone() == ZoneType.MONSTER_ZONE && ctx.destroy(m)) sendShaddoll(ctx);
                        }),
                DueaScriptsB.recover("grave_shekhinaga#recover"));

        // El Shaddoll Fusion — Fusion Summon 1 "Shaddoll" Fusion Monster using monsters from your hand or field.
        // You can only activate 1 "El Shaddoll Fusion" per turn.
        add(r, 6417578L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !DueaScriptsB.options(ctx, handAndField(ctx)).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> fusions = DueaScriptsB.options(ctx, handAndField(ctx));
                    if (fusions.isEmpty()) return;
                    CardInstance f = ctx.select("ygocraft.select.fusion_monster", fusions, 1, 1).getFirst();
                    boolean chain = ctx.chainMaterial();
                    if (DueaScriptsB.summon(ctx, f, handAndField(ctx),
                            mats -> chain ? ctx.fusionSummonBanishing(f, mats) : ctx.fusionSummon(f, mats)) && chain)
                        LobScripts.chainMaterialPrice(ctx, f);
                }));
    }

    private static List<CardInstance> handAndField(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>(me(ctx).hand().stream().filter(c -> c != ctx.source() && c.data.isMonster()).toList());
        pool.addAll(me(ctx).monsters());
        if (ctx.chainMaterial()) LobScripts.addChainMaterials(ctx, pool);
        return pool;
    }

    private static boolean hasShaddollInHand(EffectContext ctx) { return me(ctx).hand().stream().anyMatch(c -> named(c, "Shaddoll")); }

    private static List<CardInstance> opposingSpecialSummons(EffectContext ctx) {
        List<Integer> flipped = ctx.recentEvents().stream()
                .filter(e -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.FLIP)
                .map(e -> ((DuelEvent.Summoned) e).uid()).toList();
        return ctx.beingSummoned().stream().filter(c -> c.controller() == ctx.opponent() && !flipped.contains(c.uid)
                && !ctx.beingNormalSummoned(c)).toList();
    }

    private static boolean specialMonsterActivating(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.source() != ctx.source() && ctx.activatedBySpecialSummonedMonster(link);
    }

    private static void sendShaddoll(EffectContext ctx) {
        List<CardInstance> found = me(ctx).hand().stream().filter(c -> named(c, "Shaddoll")).toList();
        if (!found.isEmpty()) ctx.sendToGraveyard(ctx.select("ygocraft.select.hand_card_to_send", found, 1, 1).getFirst());
    }

    // =========================================================================== autres cartes

    private static void others(CardScriptRegistry r) {
        // Fusion Reserve — Reveal 1 Fusion Monster in your Extra Deck, add 1 of the Fusion Materials whose name is
        // specifically listed on that card from your Deck to your hand, then you can add 1 "Polymerization" from your GY.
        add(r, 66127916L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !reservable(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> fusions = reservable(ctx);
                    if (fusions.isEmpty()) return;
                    CardInstance f = ctx.select("ygocraft.select.fusion_monster", fusions, 1, 1).getFirst();
                    ctx.reveal(f);
                    if (!search(ctx, c -> f.data.monster().namedMaterials().contains(c.data.id()))) return;   // « then »
                    List<CardInstance> polys = me(ctx).graveyard().stream().filter(c -> Filters.hasName(c, POLY) && ctx.addable(c)).toList();
                    if (polys.isEmpty()) return;
                    ctx.select("ygocraft.select.add_polymerization", polys, 0, 1).forEach(ctx::returnToHand);
                }));

        // Fusion Substitute — Always treated as "Polymerization". Fusion Summon using monsters you control. You can banish
        // this card from your GY, then target 1 Fusion Monster in your GY; return it to the Extra Deck, then draw 1 card.
        add(r, 74335036L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> LobScripts.canFuse(ctx, f -> true, true))
                        .resolve(ctx -> LobScripts.fuse(ctx, false, f -> true, true)),
                on("grave_substitute", EffectType.IGNITION).drawsCards()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !me(ctx).deck().isEmpty())
                        .cost(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster()
                                && c.data.monster().frame() == MonsterFrame.FUSION))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            ctx.sendToDeckTop(t);                       // un Monstre Fusion retourne à l'Extra Deck
                            if (me(ctx).extraDeck().stream().anyMatch(c -> c.uid == t.uid)) ctx.draw(ctx.controller(), 1);
                        }));

        // The Phantom Knights of Shadow Veil — Target 1 face-up monster you control; it gains 300 ATK/DEF. When an
        // opponent's monster declares a direct attack while this card is in your GY: Special Summon it in Defense Position
        // as a Normal Monster (Warrior/DARK/Level 4/ATK 0/DEF 300), not a Trap; banish it when it leaves the field.
        MonsterData knight = new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.DARK, MonsterRace.WARRIOR, 4, 0, 300);
        add(r, 77462146L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> ctx.state().damageTiming() == null || ctx.damageNotYetCalculated())
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStats(t, 300, 300);
                        }),
                on("grave_veil", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() < 0
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.attacker() != null
                                && ctx.attacker().controller() != ctx.controller())
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD) return;
                            if (ctx.specialSummonAsNormalMonster(knight, BattlePosition.FACE_UP_DEFENSE)) ctx.banishWhenItLeaves(ctx.source());
                        }));

        // Gogogo Goram — If this card is Summoned: Change the battle position of this card. If this card on the field is
        // destroyed and sent to the GY: Send 1 "Gogogo" monster from your Deck to the GY.
        add(r, 59911557L,
                on("turn", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (faceUpMonster(self))
                                ctx.changePosition(self, self.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }),
                on("grave_goram#fall", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(c -> c.data.isMonster() && named(c, "Gogogo")).toList();
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.deck_to_graveyard", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Different Dimension Encounter — If both players have at least 1 banished monster that can be Special Summoned:
        // Each player Special Summons 1 of their banished monsters in face-down Defense Position.
        add(r, 39900763L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !banished(ctx, ctx.controller()).isEmpty() && !banished(ctx, ctx.opponent()).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> chosen = new ArrayList<>();
                    for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                        List<CardInstance> found = banished(ctx, p);
                        if (!found.isEmpty()) chosen.add(ctx.select(p, "ygocraft.select.special_summon", found, 1, 1).getFirst());
                    }
                    for (CardInstance c : chosen)
                        if (ctx.state().player(c.owner).freeMonsterZone() >= 0)
                            ctx.specialSummon(c, c.owner, BattlePosition.FACE_DOWN_DEFENSE);
                }));

        // Oracle of the Herald — Ritual Summon "Herald of Ultimateness"; Tribute total Levels 12 or more. Your opponent
        // cannot activate cards or effects in response to this card's activation.
        EffectDefinition ritual = MrlScripts.ritualSpell(79306385L, m -> m.name().equals("Herald of Ultimateness"), false, 12).effects().getFirst();
        r.register(SimpleScript.of(79306385L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ritual.condition()).resolve(ritual.resolution())
                .restriction(RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_THIS_EFFECT, (ctx, c) -> false).build()));
    }

    private static List<CardInstance> banished(EffectContext ctx, int p) {
        PlayerState ps = ctx.state().player(p);
        if (ps.freeMonsterZone() < 0) return List.of();
        return ps.banished().stream().filter(c -> c.data.isMonster() && c.isFaceUp()
                && ctx.canBeSpecialSummonedBy(c, p, BattlePosition.FACE_DOWN_DEFENSE)).toList();
    }

    private static List<CardInstance> reservable(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(f -> f.data.monster().frame() == MonsterFrame.FUSION
                && me(ctx).deck().stream().anyMatch(c -> f.data.monster().namedMaterials().contains(c.data.id()) && ctx.addable(c))).toList();
    }

    // =========================================================================== aides

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean faceUpMonster(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mine(EffectContext ctx, CardInstance c, ZoneType zone) { return c.zone() == zone && c.controller() == ctx.controller(); }

    private static boolean named(CardInstance c, String part) { return Filters.nameOf(c).contains(part); }

    private static boolean frightfur(CardInstance c) { return c.data.name().contains("Frightfur"); }

    private static boolean fluffalOrSabres(CardInstance c, String except) {
        return Filters.hasName(c, SABRES) || c.data.isMonster() && named(c, "Fluffal") && !Filters.hasName(c, except);
    }

    private static boolean searchable(EffectContext ctx, Predicate<CardInstance> p) {
        return me(ctx).deck().stream().anyMatch(c -> p.test(c) && ctx.addable(c));
    }

    private static boolean search(EffectContext ctx, Predicate<CardInstance> p) {
        List<CardInstance> found = me(ctx).deck().stream().filter(c -> p.test(c) && ctx.addable(c)).toList();
        if (found.isEmpty()) return false;
        CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.shuffleDeck(ctx.controller());
        return me(ctx).hand().stream().anyMatch(h -> h.uid == c.uid);
    }

    private static void returnTarget(EffectContext ctx) {
        if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
    }

    /** « When this card is Normal or Special Summoned from the hand: You can … ». */
    private static EffectDefinition.Builder fromHandSummon(String key) {
        return on(key, EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP
                        && ctx.arrivedFrom(ctx.source()) == ZoneType.HAND);
    }

    /** « If this card is sent to the GY as a Fusion Material for a Fusion Summon: You can … » (1 par tour). */
    private static EffectDefinition.Builder asMaterial(String key) {
        return on(key, EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                        && ctx.fusionMaterialsInGraveyard().contains(ctx.source()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, com.ygocraft.engine.effect.EffectParts.CardFilter affected) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, affected);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }
}
