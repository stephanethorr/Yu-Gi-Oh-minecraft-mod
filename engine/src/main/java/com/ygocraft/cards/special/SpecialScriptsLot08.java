package com.ygocraft.cards.special;

import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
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

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** SJCS 2008, DPCT, SDDE et les promos JUMP d'avril-mai 2008 (GLD1 n'est que des réimpressions). */
final class SpecialScriptsLot08 {
    private SpecialScriptsLot08() {}

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static EffectDefinition rule(String key, RestrictionKind kind) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, Filters.self()).build();
    }

    static void register(CardScriptRegistry r) {
        monsters(r);
        others(r);
    }

    private static void monsters(CardScriptRegistry r) {
        // Doomcaliber Knight — non Invocable Spécialement ; quand un effet de monstre est activé (obligatoire) : Sacrifiez
        // cette carte ; annulez l'activation et détruisez le monstre.
        r.register(new SimpleScript(78700060L, List.of(rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED),
                EffectDefinition.builder("negate", TRIGGER).allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.ChainLinkAdded a && faceUp(ctx.source()) && a.uid() != ctx.source().uid
                                && ctx.respondingTo() != null && ctx.respondingTo().number() == a.number()
                                && ctx.respondingTo().source().data.isMonster())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build())));

        // Card Ejector — une fois par tour : bannissez 1 carte du Cimetière adverse (cible).
        r.register(SimpleScript.of(26701483L, EffectDefinition.builder("eject", IGNITION).oncePerTurn()
                .condition(ctx -> faceUp(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }).build()));

        // Elemental HERO Prisma — une fois par tour : révélez 1 Fusion de l'Extra Deck, envoyez 1 de ses Matériels nommés du
        // Deck au Cimetière ; le nom de cette carte devient le sien jusqu'à la End Phase.
        r.register(SimpleScript.of(89312388L, EffectDefinition.builder("prisma", IGNITION).oncePerTurn()
                .condition(ctx -> faceUp(ctx.source()) && !revealable(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> fusions = revealable(ctx);
                    if (fusions.isEmpty()) return;
                    CardInstance fusion = ctx.select("ygocraft.select.reveal_fusion", fusions, 1, 1).getFirst();
                    CardInstance sent = ctx.select("ygocraft.select.send_to_graveyard", materialsInDeck(ctx, fusion), 1, 1).getFirst();
                    String name = sent.data.name();
                    ctx.reveal(fusion);
                    ctx.sendToGraveyard(sent);
                    ctx.shuffleDeck(ctx.controller());
                    if (faceUp(ctx.source())) ctx.renameThisTurn(ctx.source(), name);
                }).build()));

        // Caius the Shadow Monarch — Invoqué par Sacrifice : bannissez 1 carte du Terrain ; monstre TÉNÈBRES : 1000 dommages.
        r.register(SimpleScript.of(9748752L, EffectDefinition.builder("caius", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).threatensTraps((ctx, p) -> true)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    boolean dark = t.zone() == ZoneType.MONSTER_ZONE && ctx.hasAttribute(t, Attribute.DARK);
                    ctx.banish(t);
                    if (t.zone() == ZoneType.BANISHED && dark) ctx.inflictDamage(ctx.opponent(), 1000);
                }).build()));

        // Dimensional Alchemist — une fois par tour : bannissez le dessus du Deck, +500 ATK jusqu'à la fin du tour. Détruit et
        // envoyé de votre Terrain à votre Cimetière : ajoutez 1 de vos monstres bannis à la main.
        r.register(new SimpleScript(36733451L, List.of(
                EffectDefinition.builder("banish_top", IGNITION).oncePerTurn()
                        .condition(ctx -> faceUp(ctx.source()) && !me(ctx).deck().isEmpty())
                        .resolve(ctx -> {
                            if (me(ctx).deck().isEmpty()) return;
                            CardInstance top = me(ctx).deck().getFirst();
                            ctx.banish(top);
                            if (top.zone() == ZoneType.BANISHED && faceUp(ctx.source()))
                                ctx.modifyStatsUntil(ctx.source(), 500, 0, EffectContext.Until.END_OF_TURN);
                        }).build(),
                EffectDefinition.builder("recover", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.destroyedOnFieldThisTurn(ctx.source())
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller()
                                && c.isFaceUp() && c.data.isMonster()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build())));

        // Samsara Kaiser — Sacrifié pour votre Invocation Sacrifice : retourne dans votre main.
        r.register(SimpleScript.of(72237166L, EffectDefinition.builder("return", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE && s.player() == ctx.source().owner
                        && ctx.state().card(s.uid()) != null && ctx.tributedForSummonOf(ctx.source(), ctx.state().card(s.uid())))
                .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build()));

        // Exodius — Invoqué seulement depuis la main en mélangeant tous les monstres de votre Cimetière dans le Deck. Attaque
        // déclarée : envoyez 1 monstre (main ou Deck) au Cimetière. +1000 ATK par Monstre Normal du Cimetière. Quitte le
        // Terrain : banni. 5 cartes « Forbidden One » différentes envoyées par cet effet : victoire.
        r.register(new SimpleScript(13893596L, List.of(
                EffectDefinition.builder("summon", CONTINUOUS).summonProcedure(new EffectParts.NoMaterials(ctx -> me(ctx).graveyard().stream().anyMatch(c -> c.data.isMonster()))).build(),
                rule("shuffle", RestrictionKind.PROCEDURE_SHUFFLES_GRAVEYARD_MONSTERS),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY),
                rule("banished", RestrictionKind.BANISHED_WHEN_IT_LEAVES),
                EffectDefinition.builder("boost", CONTINUOUS).scalingAura(Filters.self(), ctx -> 1000 * (int) me(ctx).graveyard().stream()
                        .filter(c -> c.data.isNormalMonster()).count(), ctx -> 0).build(),
                EffectDefinition.builder("send", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        .resolve(ctx -> {
                            List<CardInstance> from = new ArrayList<>(me(ctx).hand());
                            from.addAll(me(ctx).deck());
                            from.removeIf(c -> !c.data.isMonster());
                            if (from.isEmpty()) return;
                            CardInstance m = ctx.select("ygocraft.select.send_to_graveyard", from, 1, 1).getFirst();
                            boolean fromDeck = m.zone() == ZoneType.DECK;
                            ctx.sendToGraveyard(m);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                            if (m.zone() == ZoneType.GRAVEYARD) ctx.setCardCounter(m, "exodius" + ctx.source().uid, 1);
                            long pieces = me(ctx).graveyard().stream()
                                    .filter(c -> c.data.name().contains("Forbidden One") && ctx.cardCounter(c, "exodius" + ctx.source().uid) == 1)
                                    .map(c -> c.data.name()).distinct().count();
                            if (pieces >= 5) ctx.decideDuel(ctx.controller(), "exodius");
                        }).build())));

        // Cyber Dinosaur — l'adversaire Invoque Spécialement depuis sa main : Invoquez cette carte depuis la vôtre.
        r.register(SimpleScript.of(39439590L, EffectDefinition.builder("pounce", TRIGGER).fromHand().optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type().isSpecial()
                        && ctx.state().card(s.uid()) != null && ctx.arrivedFrom(ctx.state().card(s.uid())) == ZoneType.HAND)
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.HAND)
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }).build()));
    }

    private static List<CardInstance> materialsInDeck(EffectContext ctx, CardInstance fusion) {
        List<Long> ids = fusion.data.monster().namedMaterials();
        List<String> names = ctx.allCardNames().stream().filter(d -> ids.contains(d.id())).map(d -> d.name()).toList();
        return me(ctx).deck().stream().filter(c -> ids.contains(c.data.id()) || names.contains(c.data.name())).toList();
    }

    private static List<CardInstance> revealable(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(f -> f.data.isMonster() && !materialsInDeck(ctx, f).isEmpty()).toList();
    }

    private static void others(CardScriptRegistry r) {
        // D.D.R. — défaussez 1 carte : Invoquez 1 de vos monstres bannis en Attaque et équipez-le. Quitte le Terrain : détruisez-le.
        r.register(new SimpleScript(9622164L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                        .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                                && c.data.isMonster() && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_ATTACK)) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }).build(),
                EffectDefinition.builder("left", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from().isOnField() && !m.to().isOnField())
                        .resolve(ctx -> {
                            int linked = ctx.previousCardCounter(ctx.source(), "linked");
                            CardInstance m = linked > 0 ? ctx.state().card(linked - 1) : null;
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) ctx.destroy(m);
                        }).build())));

        // By Order of the Emperor — quand un effet de monstre déclenché par une Invocation Normale s'active : annulez
        // l'activation, puis son joueur pioche 1 carte. (La carte peut être retournée à ce moment-là.)
        r.register(SimpleScript.of(35011819L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("decree", CARD_ACTIVATION).drawsCards()
                        .condition(SpecialScriptsLot08::onNormalSummonEffect).resolve(SpecialScriptsLot08::decree).build(),
                EffectDefinition.builder("negate", QUICK).drawsCards()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && onNormalSummonEffect(ctx))
                        .resolve(SpecialScriptsLot08::decree).build()));
    }

    private static boolean onNormalSummonEffect(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.source().data.isMonster() && ctx.activatedOnNormalSummon(link)
                && !ctx.effectDrawsLocked(link.controller());                          // il devra piocher
    }

    private static void decree(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null) return;
        if (!ctx.negateActivationOnly(link)) return;                  // « negate the activation » : rien n'est détruit
        ctx.then();
        ctx.draw(link.controller(), 1);
    }
}
