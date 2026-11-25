package com.ygocraft.cards.mrl;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * Scripts de Spell Ruler / Magic Ruler (MRL). Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 *
 * <p>Lot A : Terrains d'Attribut (Gaia Power…), Ookazi, Upstart Goblin, Mystical Space Typhoon, Giant Trunade,
 * Final Destiny, monstres « recruteurs » (Mystic Tomato, Shining Angel, Giant Rat, Mother Grizzly,
 * Flying Kamakiri #1).</p>
 */
public final class MrlScripts {
    private MrlScripts() {}

    /** IDs des cartes à effet de MRL déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        registerBatchA(r);
    }

    static void registerBatchA(CardScriptRegistry r) {
        // --- Terrains : « All <Attribut> monsters gain 500 ATK and lose 400 DEF. » --------------------------------
        add(r, attributeField(56594520L, Attribute.EARTH));   // Gaia Power
        add(r, attributeField(82999629L, Attribute.WATER));   // Umiiruka
        add(r, attributeField(19384334L, Attribute.FIRE));    // Molten Destruction
        add(r, attributeField(45778932L, Attribute.WIND));    // Rising Air Current
        add(r, attributeField(81777047L, Attribute.LIGHT));   // Luminous Spark
        add(r, attributeField(18161786L, Attribute.DARK));    // Mystic Plasma Zone

        // Ookazi : Inflict 800 damage to your opponent.
        add(r, spell(19523799L, Condition.ALWAYS, Targeting.NONE, ctx -> ctx.inflictDamage(ctx.opponent(), 800)));
        // Upstart Goblin : Draw 1 card, then your opponent gains 1000 LP.
        add(r, spell(70368879L, ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty(), Targeting.NONE, ctx -> {
            ctx.draw(ctx.controller(), 1);
            ctx.gainLifePoints(ctx.opponent(), 1000);
        }));
        // Mystical Space Typhoon : Target 1 Spell/Trap on the field; destroy that target. (Magie Jeu-Rapide)
        add(r, SimpleScript.of(5318639L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.notSelf())))
                .threatensTraps((ctx, p) -> ctx.targets().stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
        // Giant Trunade : Return all Spell and Trap Cards on the field to the hand. (pas elle-même : elle se résout)
        add(r, spell(42703248L, ctx -> allSpellTraps(ctx).stream().anyMatch(c -> c != ctx.source()), Targeting.NONE,
                ctx -> allSpellTraps(ctx).stream().filter(c -> c != ctx.source()).forEach(ctx::returnToHand)));
        // Final Destiny : Discard 5 cards from your hand. Destroy all cards on the field.
        add(r, SimpleScript.of(18591904L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", MrlScripts::otherCardsInHand, 5,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .threatensTraps((ctx, p) -> allSpellTraps(ctx).stream().anyMatch(c -> c.controller() == p && c.data.isTrap()))
                .resolve(ctx -> {
                    List<CardInstance> all = new ArrayList<>(ctx.state().monstersOnField());
                    all.addAll(allSpellTraps(ctx));
                    all.stream().filter(c -> c != ctx.source()).forEach(ctx::destroy);
                }).build()));

        // --- « When this card is destroyed by battle and sent to the GY: You can Special Summon 1 <Attribut> monster
        //       with 1500 or less ATK from your Deck, in face-up Attack Position. » ----------------------------------
        add(r, recruiter(83011277L, Attribute.DARK));    // Mystic Tomato
        add(r, recruiter(95956346L, Attribute.LIGHT));   // Shining Angel
        add(r, recruiter(97017120L, Attribute.EARTH));   // Giant Rat
        add(r, recruiter(57839750L, Attribute.WATER));   // Mother Grizzly
        add(r, recruiter(84834865L, Attribute.WIND));    // Flying Kamakiri #1
    }

    // =============================================================================================== aides

    private static SimpleScript attributeField(long id, Attribute attribute) {
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("aura", EffectType.CONTINUOUS)
                        .aura(new StatAura(Filters.faceUpMonster().and(Filters.attribute(attribute)), 500, -400)).build()));
    }

    /** Recruteur : déclencheur optionnel quand il est détruit au combat et envoyé au Cimetière. */
    static SimpleScript recruiter(long id, Attribute attribute) {
        return SimpleScript.of(id, EffectDefinition.builder("recruit", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle())
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !recruits(ctx, attribute).isEmpty()   // « and sent to the GY »
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> options = recruits(ctx, attribute);
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance chosen = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(chosen, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                    ctx.shuffleDeck(ctx.controller());
                }).build());
    }

    private static List<CardInstance> recruits(EffectContext ctx, Attribute attribute) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().attribute() == attribute)
                .filter(c -> c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1500)
                .filter(ctx::canBeSpecialSummoned).toList();
    }

    private static List<CardInstance> otherCardsInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList();
    }

    private static List<CardInstance> allSpellTraps(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(ctx.state().player(0).spellTraps());
        out.addAll(ctx.state().player(1).spellTraps());
        return out;
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }

    private static SimpleScript spell(long id, Condition cond, Targeting targeting, EffectParts.Resolution res) {
        return SimpleScript.of(id, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(cond).target(targeting).resolve(res).build());
    }
}
