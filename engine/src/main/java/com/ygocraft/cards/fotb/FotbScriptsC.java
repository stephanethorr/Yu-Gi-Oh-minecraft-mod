package com.ygocraft.cards.fotb;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.fotb.FotbScripts.*;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** FOTB, lot C : monstres (chercheurs de Terrain, Sky Scourge, DARK et divers) et leurs Magies DARK. */
final class FotbScriptsC {
    private FotbScriptsC() {}

    private static boolean onField(EffectContext ctx, String name) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.isFaceUp() && Filters.hasName(c, name));
    }

    /** « Défaussez cette carte : ajoutez 1 « X » du Deck à la main. » ; {@code bound} : détruite sans « X » sur le Terrain. */
    private static SimpleScript herald(long id, String field, boolean bound) {
        EffectDefinition search = EffectDefinition.builder("herald", IGNITION).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && !deckNamed(ctx, field).isEmpty())
                .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.discard(ctx.source())))
                .resolve(ctx -> search(ctx, deckNamed(ctx, field))).build();
        return bound ? SimpleScript.of(id, search, rule("bond", RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> onField(ctx, field)))
                : SimpleScript.of(id, search);
    }

    private static CardFilter fairyLight() { return (ctx, c) -> ctx.race(c) == MonsterRace.FAIRY && ctx.hasAttribute(c, Attribute.LIGHT); }

    private static CardFilter fiendDark() { return (ctx, c) -> ctx.race(c) == MonsterRace.FIEND && ctx.hasAttribute(c, Attribute.DARK); }

    private static SimpleScript scourge(long id, CardFilter[] materials, EffectDefinition effect) {
        return SimpleScript.of(id, rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                EffectDefinition.builder("procedure", CONTINUOUS).cannotNormalSummon().banishingEachProcedure(materials).build(), effect);
    }

    private static boolean tributeSummoned(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE;
    }

    private static boolean tributed(EffectContext ctx, CardFilter f) {
        return ctx.tributesOf(ctx.source()).stream().anyMatch(c -> f.test(ctx, c));
    }

    private static boolean destroyedByOpponentEffect(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD
                && ctx.destroyedOnFieldByOpponentThisTurn(ctx.source());
    }

    private static List<CardInstance> darks(EffectContext ctx) {
        return ctx.banishableGraveyardMonsters((c2, c) -> c2.hasAttribute(c, Attribute.DARK)).stream()
                .filter(c -> c.owner == ctx.controller()).toList();
    }

    static void register(CardScriptRegistry r) {
        add(r, herald(80908502L, "Skyscraper", true));
        add(r, herald(17393207L, "Necrovalley", false));
        add(r, herald(43797906L, "A Legendary Ocean", false));
        add(r, herald(80186010L, "Jurassic World", false));
        add(r, herald(12171659L, "The Sanctuary in the Sky", true));
        add(r, herald(48675364L, "Pandemonium", true));
        add(r, herald(75064463L, "Harpies' Hunting Ground", false));   // « son nom devient Harpie Lady » : lu dans le texte

        // Sky Scourge Enrise : bannit un monstre face recto, sans attaquer ce tour.
        add(r, scourge(11458071L, new CardFilter[]{fairyLight(), fairyLight(), fairyLight(), fiendDark()},
                EffectDefinition.builder("enrise", IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.state().monstersOnField().stream().anyMatch(CardInstance::isFaceUp))
                        .cost(Cost.of(Condition.ALWAYS, ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber())))
                        .resolve(ctx -> {
                            List<CardInstance> up = ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
                            if (!up.isEmpty()) ctx.banish(ctx.select("ygocraft.select.banish_field", up, 1, 1).getFirst());
                        }).build()));
        // Sky Scourge Norleras : 1000 LP, tout le Terrain et les mains au Cimetière, puis pioche 1.
        add(r, scourge(48453776L, new CardFilter[]{fairyLight(), fiendDark(), fiendDark(), fiendDark()},
                EffectDefinition.builder("norleras", IGNITION).drawsCards().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source())).cost(Cost.payLp(1000))
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.state().allCards().stream()
                                    .filter(c -> c.zone().isOnField() || c.zone() == ZoneType.HAND).toList();
                            all.forEach(ctx::sendToGraveyard);
                            ctx.draw(ctx.controller(), 1);
                        }).build()));
        // Sky Scourge Invicil : selon le Sacrifice, Magies ou Pièges annulés.
        add(r, SimpleScript.of(74841885L, rule("never_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("spells", RestrictionKind.NEGATE_SPELLS, (ctx, c) -> c.zone().isOnField() && ctx.wasTributeSummoned(ctx.source()) && tributed(ctx, fairyLight())),
                rule("traps", RestrictionKind.NEGATE_TRAPS, (ctx, c) -> c.zone().isOnField() && ctx.wasTributeSummoned(ctx.source()) && tributed(ctx, fiendDark()))));

        // Goe Goe the Gallant Ninja : dommages de combat, l'adversaire défausse 2 cartes au hasard s'il en a au moins 5.
        add(r, SimpleScript.of(10236520L, EffectDefinition.builder("goegoe", TRIGGER).makesDiscard().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.sourceUid() == ctx.source().uid && d.player() == ctx.opponent())
                .condition(ctx -> foe(ctx).hand().size() >= 5)
                .resolve(ctx -> { if (foe(ctx).hand().size() >= 5) ctx.discardRandom(ctx.opponent(), 2); }).build()));
        // Mei-Kou : se Sacrifie pour détruire une Magie ou un Piège Continu.
        add(r, SimpleScript.of(47731128L, EffectDefinition.builder("meikou", IGNITION).destroysTargets()
                .condition(ctx -> up(ctx.source())).cost(Cost.tributeSelf())
                .target(Targeting.exactly(1, (ctx, c) -> continuous(ctx, c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())
                .destroysSpellTraps("meikou", ctx -> true));
        // Raiza the Storm Monarch : Invoqué par Sacrifice, une carte du Terrain sur le Deck.
        add(r, SimpleScript.of(73125233L, EffectDefinition.builder("raiza", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when(FotbScriptsC::tributeSummoned)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }).build()));

        // Diabolos, King of the Abyss : DARK seulement, voit le dessus du Deck adverse avant sa pioche.
        add(r, SimpleScript.of(29424328L, rule("never_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                rule("dark", RestrictionKind.TRIBUTES_MUST_MATCH, (ctx, c) -> ctx.hasAttribute(c, Attribute.DARK)),
                rule("untouchable", RestrictionKind.CANNOT_BE_TRIBUTED_BY_EFFECTS, (ctx, c) -> false),
                EffectDefinition.builder("diabolos", TRIGGER)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.DRAW
                                && ctx.state().turnPlayer() == ctx.opponent() && ctx.normalDrawPending() && !foe(ctx).deck().isEmpty())
                        .resolve(ctx -> {
                            if (foe(ctx).deck().isEmpty()) return;
                            CardInstance top = foe(ctx).deck().getFirst();
                            ctx.selectRevealed("ygocraft.select.look_deck_top", List.of(top), 1, 1);
                            if (ctx.chooseOption(ctx.controller(), "ygocraft.select.top_or_bottom",
                                    List.of("ygocraft.option.deck_top", "ygocraft.option.deck_bottom")) == 1) ctx.sendToDeckBottom(top);
                        }).build()));
        // Lich Lord : DARK seulement ; Sacrifié par un effet, revient en main.
        add(r, SimpleScript.of(55818463L, rule("dark", RestrictionKind.TRIBUTES_MUST_MATCH, (ctx, c) -> ctx.hasAttribute(c, Attribute.DARK)),
                EffectDefinition.builder("lich", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.tributedThisTurn(ctx.source(), true))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build()));
        // Prometheus : Invoqué Normalement, bannit des DARK du Cimetière pour +400 chacun.
        add(r, SimpleScript.of(82213171L, EffectDefinition.builder("prometheus", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .condition(ctx -> !darks(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = darks(ctx);
                    if (found.isEmpty() || !up(ctx.source())) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.banish_graveyard", found, 1, found.size());
                    chosen.forEach(ctx::banish);
                    ctx.modifyStatsUntil(ctx.source(), 400 * chosen.size(), 0, EffectContext.Until.END_OF_TURN);
                }).build()));
        // Mist Archfiend : sans Sacrifice, mais détruit (1000 dommages) à la End Phase.
        add(r, SimpleScript.of(28601770L, rule("free", RestrictionKind.MAY_SUMMON_WITHOUT_TRIBUTES, (ctx, c) -> false),
                EffectDefinition.builder("noted", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.NORMAL)
                        ctx.setCardCounter(ctx.source(), "mist", 1);
                }).build(),
                EffectDefinition.builder("mist_end", TRIGGER).inflictsDamage(DamageThreat.BOTH).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "mist") == 1)
                        .resolve(ctx -> {
                            if (up(ctx.source()) && ctx.destroy(ctx.source())) ctx.inflictDamage(ctx.controller(), 1000);
                        }).build()));
        // Plague Wolf : ATK d'origine doublée ce tour, puis détruit à la End Phase.
        add(r, SimpleScript.of(55696885L, EffectDefinition.builder("plague", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.setFinalAtkThisTurn(ctx.source(), 2 * ctx.originalAtk(ctx.source()));
                            ctx.setCardCounter(ctx.source(), "plague", ctx.state().turnNumber());
                        }).build(),
                EffectDefinition.builder("plague_end", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), "plague") == ctx.state().turnNumber())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }).build()));
        // Recurring Nightmare : 2 DARK à 0 DEF du Cimetière à la main.
        add(r, SimpleScript.of(81191584L, act().target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD
                        && c.owner == ctx.controller() && c.data.isMonster() && ctx.hasAttribute(c, Attribute.DARK) && c.data.monster().def() == 0))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).forEach(ctx::returnToHand)).build()));
        // Sword of Dark Rites : +400 à un DARK ; revient en main quand son monstre est Sacrifié.
        CardFilter dark = Filters.faceUpMonster().and((ctx, c) -> ctx.hasAttribute(c, Attribute.DARK));
        add(r, SimpleScript.of(17589298L, MrdScripts.equipActivation(dark, 400, 0), LobScripts.equipOnlyTo(dark),
                EffectDefinition.builder("noted", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE ? ctx.equippedMonster(ctx.source()) : null;
                    if (m != null) ctx.setCardCounter(ctx.source(), "host", m.uid + 1);
                }).build(),
                EffectDefinition.builder("rites", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)) return false;
                            int host = ctx.previousCardCounter(ctx.source(), "host") - 1;
                            return host >= 0 && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.tributedThisTurn(ctx.state().card(host), false);
                        })
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build()));
        // Eradicator Epidemic Virus : Sacrifiez un DARK de 2500+, les Magies ou les Pièges adverses sont détruits pendant 3 tours.
        add(r, SimpleScript.of(54974237L, act()
                .cost(Cost.declaring(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream()
                        .filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.DARK) && ctx.effectiveAtk(c) >= 2500).toList(),
                        1, (ctx, chosen) -> chosen.forEach(ctx::tribute)), "ygocraft.select.card_type",
                        ctx -> List.of("ygocraft.option.card_spell", "ygocraft.option.card_trap")))
                .resolve(ctx -> {
                    int foe = ctx.opponent();
                    boolean spells = ctx.costValue() == 0;
                    List<CardInstance> hand = List.copyOf(foe(ctx).hand());
                    hand.forEach(ctx::reveal);
                    for (CardInstance c : List.copyOf(foe(ctx).spellTraps())) if (kind(c, spells)) ctx.destroy(c);
                    if (foe(ctx).fieldZone() != null && kind(foe(ctx).fieldZone(), spells)) ctx.destroy(foe(ctx).fieldZone());
                    for (CardInstance c : hand) if (kind(c, spells)) ctx.destroyAnywhere(c);
                    int t = ctx.state().turnNumber();
                    ctx.watchDraws(foe, (ctx.state().turnPlayer() == foe ? t + 2 : t + 1) + 4, (c2, drawn) -> {
                        c2.reveal(drawn);
                        if (kind(drawn, spells)) c2.destroyAnywhere(drawn);
                    });
                }).build())
                .destroysSpellTraps("activate", ctx -> true));

        // Phantom Beast Rock-Lizard : 1 Sacrifice avec un « Phantom Beast » / Gazelle ; 500 au combat, 2000 détruit par l'adversaire.
        add(r, SimpleScript.of(70969517L, rule("one", RestrictionKind.MAY_TRIBUTE_ONE_IF, (ctx, c) -> c.controller() == ctx.controller()
                        && (c.data.name().contains("Phantom Beast") || Filters.hasName(c, "Gazelle the King of Mythical Beasts"))),
                EffectDefinition.builder("lizard", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build(),
                EffectDefinition.builder("lizard_down", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when(FotbScriptsC::destroyedByOpponentEffect)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 2000)).build()));
        // Winged Rhynos : quand un Piège est activé, revient en main.
        add(r, SimpleScript.of(18430390L, EffectDefinition.builder("rhynos", QUICK)
                .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null && ctx.respondingTo().effect().type() == CARD_ACTIVATION
                        && ctx.respondingTo().source().data.isTrap())
                .resolve(ctx -> { if (up(ctx.source())) ctx.returnToHand(ctx.source()); }).build()));
    }

    private static boolean kind(CardInstance c, boolean spells) { return spells ? c.data.isSpell() : c.data.isTrap(); }
}
