package com.ygocraft.cards.special;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Locale;

import static com.ygocraft.cards.special.SpecialScriptsJ.onlyProperly;
import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Mai à juillet 2006 : Structure Deck: Invincible Fortress (SD7) et carte de prix du World Championship 2006 (WCPS06). */
final class SpecialScriptsU {
    private SpecialScriptsU() {}

    static void register(CardScriptRegistry r) {
        // Exxod, Master of The Guard — en Sacrifiant 1 monstre « Sphinx » seulement ; 1000 dommages à chaque Invocation Flip TERRE.
        r.register(new SimpleScript(55737443L, List.of(
                EffectDefinition.builder("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 1
                        && mats.getFirst().data.name().toLowerCase(Locale.ROOT).contains("sphinx")).build(),
                onlyProperly(),
                rule("no_revival", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_GRAVEYARD, (ctx, c) -> c == ctx.source()),
                EffectDefinition.builder("quake", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.Summoned s && s.type() == SummonType.FLIP
                                && ctx.hasAttribute(ctx.state().card(s.uid()), Attribute.EARTH))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build())));

        // Great Spirit — se remet face verso ; Invoqué par Flip : échange ATK/DEF d'origine d'un monstre TERRE jusqu'à la fin du tour.
        r.register(new SimpleScript(92736188L, List.of(
                EffectDefinition.builder("set", IGNITION).oncePerTurn()
                        .condition(ctx -> faceUp(ctx.source()) && ctx.faceDownAllowed())
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); }).build(),
                EffectDefinition.builder("swap", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP)
                        .target(Targeting.exactly(1, (ctx, c) -> faceUp(c) && ctx.hasAttribute(c, Attribute.EARTH)))
                        .resolve(ctx -> {
                            CardInstance m = ctx.target(0);
                            if (!ctx.isStillValidTarget(m)) return;
                            int atk = ctx.originalAtk(m), def = ctx.originalDef(m);
                            ctx.setOriginalAtk(m, def, EffectContext.Until.END_OF_TURN);
                            ctx.setOriginalDef(m, atk, EffectContext.Until.END_OF_TURN);
                        }).build())));

        // Canyon — un monstre Rocher en Défense attaqué : les dommages de combat de l'attaquant sont doublés.
        // Avec « Stone Statue of the Aztecs », toujours ×2 et pas ×4 (comme EDOPro).
        r.register(new SimpleScript(28120197L, List.of(
                EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).build(),
                rule("canyon", RestrictionKind.DOUBLE_DAMAGE_WHEN_ATTACKED,
                        (ctx, c) -> faceUp(c) && c.position().isDefense() && ctx.race(c) == MonsterRace.ROCK))));

        // Testament of the Arcane Lords — carte de prix (voir SpecialScriptsJ.prize).
        r.register(SpecialScriptsJ.prize(501000004L, MonsterRace.SPELLCASTER));
    }

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
}
