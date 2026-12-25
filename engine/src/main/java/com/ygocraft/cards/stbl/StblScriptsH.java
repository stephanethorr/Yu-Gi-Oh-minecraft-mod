package com.ygocraft.cards.stbl;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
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

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Starstrike Blast, lot H. */
final class StblScriptsH {
    private StblScriptsH() {}

    private static final String STONE = "shown_spellstone", ARCANE = "supreme_arcanite";

    static void register(CardScriptRegistry r) {
        // Archfiend Empress — If (exactly) 1 face-up DARK Fiend-Type monster on the field, except this card, would be destroyed,
        // you can remove from play 1 DARK Fiend-Type monster from your Graveyard, instead. When this card is destroyed and sent
        // from the field to the Graveyard, you can select 1 Level 6 or higher DARK Fiend-Type monster in your Graveyard, except
        // "Archfiend Empress", and Special Summon it.
        card(r, 31766317L,
                rule("guard", RestrictionKind.LONE_GRAVE_BANISH_SUBSTITUTE, (ctx, c) -> darkFiend(ctx, c)
                        && (c.zone() == ZoneType.GRAVEYARD || up(c) && c != ctx.source())),
                on("revive", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> destroyedSelf(ctx, e) && ctx.destroyedOnFieldThisTurn(ctx.source()) && freeZone(ctx))
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou()).and((ctx, c) ->
                                darkFiend(ctx, c) && ctx.level(c) >= 6 && !Filters.hasName(c, "Archfiend Empress") && ctx.canBeSpecialSummoned(c))))
                        .resolve(StblScriptsH::summonTarget));

        // Mirror Ladybug — If you control at least 1 face-up monster and have no monsters in your Graveyard, you can Special Summon
        // this card from your hand. When this card is Special Summoned this way, this card's Level becomes equal to the total
        // Levels of all other monsters you control. If the Level of this card is higher than 12, destroy this card.
        card(r, 45358284L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && me(ctx).monsters().stream().anyMatch(CardInstance::isFaceUp)
                        && me(ctx).graveyard().stream().noneMatch(c -> c.data.isMonster())),
                on("mirror", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance self = ctx.source();
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != self.uid || !ctx.summonedByOwnProcedure(self)) return;
                    int total = me(ctx).monsters().stream().filter(c -> c != self).mapToInt(ctx::level).sum();
                    ctx.setCardCounter(self, EffectContext.LEVEL_COUNTER, total - self.data.monster().level());
                    if (total > 12) ctx.destroy(self);
                }));

        // Lancer Archfiend — Once per turn, when your monster declares an attack on your opponent's Defense Position monster: You
        // can activate this effect; during that battle, if that monster attacks a Defense Position monster, inflict piercing
        // battle damage to your opponent.
        card(r, 79418153L, on("lance", TRIGGER).oncePerTurn().optional().canMissTiming()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() < 0) return false;
                    CardInstance att = ctx.state().card(a.attackerUid()), t = ctx.state().card(a.targetUid());
                    return att != null && t != null && att.controller() == ctx.controller() && t.controller() == ctx.opponent()
                            && t.position().isDefense();
                })
                .cost(Cost.of(ctx -> ctx.attacker() != null, ctx -> ctx.setCostValue(ctx.attacker().uid)))
                .resolve(ctx -> {
                    CardInstance a = ctx.attacker();
                    if (a == null || a.uid != ctx.costValue()) return;
                    int uid = a.uid, incarnation = a.incarnation(), attacks = a.attacksThisTurn();
                    ctx.restrictThisTurn(RestrictionKind.PIERCING,
                            (x, c) -> c.uid == uid && c.incarnation() == incarnation && c.attacksThisTurn() == attacks);
                }));

        // Power Breaker — If this card in your possession is destroyed by your opponent's attack or card effect and sent to your
        // Graveyard: Target 1 face-up Spell/Trap Card your opponent controls; destroy that target. If this card attacks, it is
        // changed to Defense Position at the end of the Damage Step.
        card(r, 6903857L,
                rule("rest", RestrictionKind.DEFENSE_AFTER_ATTACKING, Filters.self()),
                on("break", TRIGGER).allowedInDamageStep().destroysTargets()
                        .when((ctx, e) -> destroyedSelf(ctx, e) && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner
                                && ctx.destroyedBy(ctx.source()) != ctx.source().owner)
                        .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByOpponent())
                                .and((ctx, c) -> c.isFaceUp())))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp()) ctx.destroy(ctx.target(0));
                        }));

        // Extra Veiler — When your opponent Special Summons a monster(s), except during the Damage Step: You can Special Summon
        // this card from your hand, and if you do, your opponent takes any effect damage you would have taken from their card
        // effects this turn, instead.
        card(r, 32391566L, on("veil", TRIGGER).fromHand().optional().canMissTiming().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type() != SummonType.NORMAL
                        && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP && ctx.source().zone() == ZoneType.HAND
                        && freeZone(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.HAND && freeZone(ctx) && ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self)))
                        ctx.reflectEffectDamageThisTurn(ctx.controller());
                }));

        // Glow-Up Bulb — If this card is in your GY: You can send the top card of your Deck to the GY, and if you do, Special
        // Summon this card. You can only use this effect of "Glow-Up Bulb" once per Duel.
        card(r, 67441435L, on("grave_bloom", IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.usedOncePerDuel("glow_up_bulb") && freeZone(ctx)
                        && !me(ctx).deck().isEmpty() && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedOncePerDuel("glow_up_bulb")))
                .resolve(ctx -> {
                    CardInstance self = ctx.source(), top = me(ctx).deck().isEmpty() ? null : me(ctx).deck().getFirst();
                    if (top == null) return;
                    BattlePosition pos = freeZone(ctx) && self.zone() == ZoneType.GRAVEYARD ? ctx.choosePosition(self) : null;
                    ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1);
                    CardInstance sent = ctx.state().card(top.uid);
                    if (pos != null && sent != null && sent.zone() == ZoneType.GRAVEYARD && self.zone() == ZoneType.GRAVEYARD)
                        ctx.specialSummon(self, ctx.controller(), pos);
                }));

        // Wightmare — This card's name becomes "Skull Servant" while in the GY (moteur, d'après le texte). You can discard this
        // card, then activate 1 of the following effects. ● Target 1 of your banished "Skull Servant" or "Wightmare"; return it
        // to the GY. ● Target 1 of your banished "The Lady in Wight" or "King of the Skull Servants"; Special Summon it.
        Cost discardSelf = Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND && !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS),
                ctx -> ctx.discard(ctx.source()));
        card(r, 22339232L,
                on("return", IGNITION).fromHand().cost(discardSelf)
                        .target(Targeting.exactly(1, banished((ctx, c) -> Filters.hasName(c, "Skull Servant") || Filters.hasName(c, "Wightmare"))))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToGraveyard(ctx.target(0)); }),
                on("call", IGNITION).fromHand().cost(discardSelf).specialSummons()
                        .condition(StblScriptsH::freeZone)
                        .target(Targeting.exactly(1, banished((ctx, c) -> (Filters.hasName(c, "The Lady in Wight")
                                || Filters.hasName(c, "King of the Skull Servants")) && ctx.canBeSpecialSummoned(c))))
                        .resolve(StblScriptsH::summonTarget));

        // Supreme Arcanite Magician — 1 Spellcaster-Type Synchro Monster + 1 Spellcaster-Type monster. This monster can only be
        // Special Summoned by Fusion Summon (from the Extra Deck). When this card is Fusion Summoned, place 2 Spell Counters on
        // it. This card gains 1000 ATK for each Spell Counter on it. Once per turn, you can remove 1 Spell Counter from your side
        // of the field to activate 1 of the following effects: ● Select 1 card on the field, and destroy it. ● Draw 1 card.
        card(r, 21113684L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()),
                on("charge", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FUSION)
                        .resolve(ctx -> {
                            MfcScripts.placeSpellCounter(ctx, ctx.source());
                            MfcScripts.placeSpellCounter(ctx, ctx.source());
                        }),
                on("power", CONTINUOUS).scalingAura(Filters.self(), ctx -> 1000 * MfcScripts.spellCounters(ctx, ctx.source()), ctx -> 0),
                on("supreme#destroy", IGNITION).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn(ARCANE))
                        .cost(oncePerTurnCounter())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                on("supreme#draw", IGNITION).drawsCards()
                        .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn(ARCANE) && !me(ctx).deck().isEmpty())
                        .cost(oncePerTurnCounter())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Spellstone Sorcerer Karood — Once per turn, when another Monster Card's effect is activated while there is no
        // Spellstone Counter on this card, place 1 Spellstone Counter on this card (max. 1). This card gains 300 DEF for each
        // Spellstone Counter on it. Once per turn, you can remove 1 Spellstone Counter from your side of the field to select 1
        // card in your opponent's Graveyard, and remove that card from play.
        card(r, 20630765L,
                on("gather", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.ChainLinkAdded a) || a.uid() == ctx.source().uid) return;
                    CardInstance c = ctx.state().card(a.uid());
                    if (c == null || !c.data.isMonster() || ctx.cardCounter(ctx.source(), STONE) > 0
                            || ctx.cardCounter(ctx.source(), "stone_turn") == ctx.state().turnNumber()) return;
                    ctx.setCardCounter(ctx.source(), "stone_turn", ctx.state().turnNumber());
                    ctx.setCardCounter(ctx.source(), STONE, 1);
                }),
                on("wall", CONTINUOUS).scalingAura(Filters.self(), ctx -> 0, ctx -> 300 * ctx.cardCounter(ctx.source(), STONE)),
                on("exile", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.canBanishFromGraveyard())
                        .cost(Cost.of(ctx -> stoneHolder(ctx) != null, ctx -> {
                            CardInstance h = stoneHolder(ctx);
                            ctx.setCardCounter(h, STONE, ctx.cardCounter(h, STONE) - 1);
                        }))
                        .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByOpponent())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }));

        // Gravekeeper's Recruiter — If this card you control is sent to your GY: Add 1 "Gravekeeper's" monster with 1500 or less
        // DEF from your Deck to your hand.
        card(r, 93023479L, on("recruit", TRIGGER).allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.monster().def() <= 1500
                            && Filters.isArchetype(c, "Gravekeeper's")).toList();
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }));
    }

    // ---- aides ----

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean freeZone(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean darkFiend(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.hasAttribute(c, Attribute.DARK) && ctx.race(c) == MonsterRace.FIEND;
    }

    private static boolean destroyedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static CardFilter banished(CardFilter f) {
        return (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller() && f.test(ctx, c);
    }

    private static void summonTarget(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t) && freeZone(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
    }

    /** « remove 1 Spell Counter from your side of the field », une fois par tour pour les deux effets réunis. */
    private static Cost oncePerTurnCounter() {
        Cost remove = MfcScripts.removeOwnSpellCounters(1);
        return new Cost() {
            public boolean canPay(EffectContext ctx) { return remove.canPay(ctx); }
            public EffectParts.CostChoice choice(EffectContext ctx) { return remove.choice(ctx); }
            public void pay(EffectContext ctx) {
                ctx.markUsedThisTurn(ARCANE);
                remove.pay(ctx);
            }
            public void pay(EffectContext ctx, List<CardInstance> chosen) {
                ctx.markUsedThisTurn(ARCANE);
                remove.pay(ctx, chosen);
            }
        };
    }

    /** Carte qui porte le Compteur Pierre Magique à retirer : celle-ci d'abord. */
    private static CardInstance stoneHolder(EffectContext ctx) {
        if (ctx.cardCounter(ctx.source(), STONE) > 0) return ctx.source();
        return me(ctx).monsters().stream().filter(c -> c.isFaceUp() && ctx.cardCounter(c, STONE) > 0).findFirst().orElse(null);
    }
}
