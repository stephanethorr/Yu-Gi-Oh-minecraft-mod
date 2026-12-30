package com.ygocraft.cards.special;

import com.ygocraft.cards.cdip.CdipScripts;
import com.ygocraft.engine.state.DuelState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Produits spéciaux et booster Duel Terminal de janvier à mai 2010, lot D. */
public final class SpecialScripts10D {
    private SpecialScripts10D() {}

    private static final Pattern DESTROY_ALL = Pattern.compile("(?i)destroys? (?:all|as many) ([^.;,]*)");
    private static final Pattern SET = Pattern.compile("\bSet\b"), QUOTED = Pattern.compile("\"([^\"]+)\"");
    /** « all cards … », « all other face-up cards … » : toute nature de carte. */
    private static final Pattern ANY_CARD = Pattern.compile("^(?:other )?(?:face-up |face-down |Set )?cards\b");

    static void register(CardScriptRegistry r) {
        // Starlight Road
        r.register(SimpleScript.of(58120309L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER).destroysSpellTraps(ctx -> true).specialSummons()
                .condition(ctx -> wouldDestroy(ctx, ctx.respondingTo(), ctx.controller()) >= 2)
                .resolve(ctx -> {
                    ChainLink link = ctx.respondingTo();
                    if (link == null) return;
                    // le Dragon et sa position sont demandés avant toute modification du duel
                    List<CardInstance> dragons = ctx.state().player(ctx.controller()).extraDeck().stream()
                            .filter(c -> Filters.hasName(c, "Stardust Dragon")).limit(1).toList();
                    List<CardInstance> picked = dragons.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0
                            ? List.of() : ctx.select("ygocraft.select.special_summon", dragons, 0, 1);
                    BattlePosition pos = picked.isEmpty() ? null : ctx.choosePosition(picked.getFirst());
                    if (!ctx.negateEffect(link) || !ctx.destroyAnywhere(link.source()) || picked.isEmpty()) return;
                    ctx.then();
                    ctx.specialSummonFromExtra(picked.getFirst(), pos);
                }).build()));
    }

    /**
     * Nombre de cartes du Terrain de {@code who} (-1 : des deux joueurs) que ce maillon détruirait : ses cibles, ou pour une
     * destruction de masse ce que dit son texte (« destroy all … », « destroy as many … »).
     * shortcut: une destruction non ciblée d'un nombre fixe (« destroy 2 monsters ») n'est pas vue (elle n'est pas certaine),
     * et les monstres ne sont filtrés que par position et face recto.
     */
    public static int wouldDestroy(EffectContext ctx, ChainLink link, int who) {
        if (link == null) return 0;
        boolean monsters = ctx.threatensMonsters(link), backrow = ctx.destroysSpellTrapsOf(link);
        if (!monsters && !backrow) return 0;
        if (!link.targetUids().isEmpty() && !equipsOfTargets(link))
            return (int) link.targetUids().stream().map(ctx.state()::card)
                    .filter(c -> c != null && c.zone().isOnField() && (who < 0 || c.controller() == who)).count();
        int n = backrow ? spellTrapsDestroyed(ctx, link, who) : 0;
        for (String what : massPhrases(link)) {
            if (!what.contains("monster") && !what.contains("card")) continue;
            if (what.contains("Spell") || what.contains("Trap")) continue;
            for (int p = 0; p < 2; p++) {
                if (who >= 0 && p != who || !ownerMatches(what, link, p)) continue;
                n += (int) ctx.state().player(p).monsters().stream()
                        .filter(c -> !what.contains("Attack Position") || c.position().isAttack())
                        .filter(c -> !what.contains("Defense Position") || c.position().isDefense())
                        .filter(c -> !what.contains("face-up") || c.isFaceUp()).count();
            }
            break;
        }
        return n;
    }

    /** Magies/Pièges du Terrain de {@code who} (-1 : des deux) que ce maillon détruirait à coup sûr. */
    public static int spellTrapsDestroyed(EffectContext ctx, ChainLink link, int who) {
        List<CardInstance> field = new java.util.ArrayList<>();
        for (int p = 0; p < 2; p++) {
            if (who >= 0 && p != who) continue;
            var side = ctx.state().player(p);
            side.spellTraps().stream().filter(c -> !side.monsters().contains(c)).forEach(field::add);
            if (side.fieldZone() != null) field.add(side.fieldZone());
        }
        if (equipsOfTargets(link))                                              // Dark Highlander
            return (int) field.stream().filter(c -> c.equippedToUid() != null && link.targetUids().contains(c.equippedToUid())).count();
        if (!link.targetUids().isEmpty())
            return (int) link.targetUids().stream().map(ctx.state()::card).filter(field::contains).count();
        List<String> phrases = massPhrases(link);
        String text = link.source().data.text();
        // « … all monsters your opponent controls OR all Spell/Trap Cards they control » : choisi à la résolution, certain
        // seulement s'il n'y a pas de monstre à prendre à la place (Reign-Beaux)
        if (text.contains(" OR all Spell") && !ctx.state().player(DuelState.opponentOf(link.controller())).monsters().isEmpty()) return 0;
        return (int) field.stream().filter(c -> c != link.source() || !text.contains("other"))
                .filter(c -> text.contains(" OR all Spell") ? c.controller() != link.controller()
                        : phrases.stream().anyMatch(what -> hits(ctx, link, what, c))).count();
    }

    private static boolean equipsOfTargets(ChainLink link) {
        return link.source().data.text().contains("destroy all Equip Cards equipped to that monster") && !link.targetUids().isEmpty();
    }

    private static List<String> massPhrases(ChainLink link) {
        List<String> out = new java.util.ArrayList<>();
        for (Matcher m = DESTROY_ALL.matcher(link.source().data.text()); m.find(); ) out.add(m.group(1));
        return out;
    }

    private static boolean ownerMatches(String what, ChainLink link, int player) {
        boolean own = link.controller() == player;
        if (what.contains("opponent")) return !own;
        return !(what.contains("you control") || what.contains("your own") || what.contains("your side") || what.contains("in your")) || own;
    }

    /** « destroy all {@code what} » : cette Magie / ce Piège du Terrain en fait-il partie ? */
    private static boolean hits(EffectContext ctx, ChainLink link, String what, CardInstance c) {
        if (!ownerMatches(what, link, c.controller())) return false;
        if (what.contains("face-up") && !c.isFaceUp()) return false;
        if ((what.contains("face-down") || SET.matcher(what).find()) && c.isFaceUp()) return false;
        Matcher named = QUOTED.matcher(what);
        if (named.find()) return c.isFaceUp() && (Filters.hasName(c, named.group(1)) || Filters.isArchetype(c, named.group(1)));
        if (what.contains("this column")) return CdipScripts.column(link.source()) >= 0 && CdipScripts.column(c) == CdipScripts.column(link.source());
        if (what.contains("declared type")) return ctx.costValueOf(link) == 0 ? ctx.isSpellCard(c) : c.data.isTrap();   // Eradicator
        if (what.contains("Field Zone") || what.contains("Field Spell")) return c.zone() == ZoneType.FIELD_ZONE;
        if (ANY_CARD.matcher(what).find()) return true;
        boolean spell = what.contains("Spell"), trap = what.contains("Trap");
        if (!spell && !trap) return false;
        if (spell && !trap && !ctx.isSpellCard(c)) return false;
        if (trap && !spell && !c.data.isTrap()) return false;
        if (what.contains("Continuous")) return c.data.isSpell() && c.data.spellType() == SpellType.CONTINUOUS
                || c.data.isTrap() && c.data.trapType() == TrapType.CONTINUOUS;
        return !what.contains("Equip") || c.data.isSpell() && c.data.spellType() == SpellType.EQUIP;
    }
}
