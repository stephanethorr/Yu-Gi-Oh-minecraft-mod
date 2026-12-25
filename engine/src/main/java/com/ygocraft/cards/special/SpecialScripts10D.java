package com.ygocraft.cards.special;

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

    private static final Pattern DESTROY_ALL = Pattern.compile("(?i)destroys? all ([^.;]*)");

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
     * Nombre de cartes du Terrain de {@code who} (-1 : des deux joueurs) que ce maillon détruirait : ses cibles, ou pour une destruction de masse ce que dit son
     * texte (« destroy all … »).
     * shortcut: une destruction non ciblée d'un nombre fixe (« destroy 2 monsters ») n'est pas vue, et « destroy all » ne filtre
     * que monstres / Magies-Pièges / position / face recto ; à déclarer carte par carte si une carte jouée le contredit.
     */
    public static int wouldDestroy(EffectContext ctx, ChainLink link, int who) {
        if (link == null) return 0;
        boolean monsters = ctx.threatensMonsters(link), backrow = ctx.destroysSpellTrapsOf(link);
        if (!monsters && !backrow) return 0;
        if (!link.targetUids().isEmpty())
            return (int) link.targetUids().stream().map(ctx.state()::card)
                    .filter(c -> c != null && c.zone().isOnField() && (who < 0 || c.controller() == who)).count();
        Matcher m = DESTROY_ALL.matcher(link.source().data.text());
        if (!m.find()) return 0;
        String what = m.group(1);
        boolean all = what.contains("card");
        int n = 0;
        for (int p = 0; p < 2; p++) {
            if (who >= 0 && p != who) continue;
            boolean own = link.controller() == p;
            if (what.contains("opponent") && own) continue;
            if ((what.contains("you control") || what.contains("your own")) && !own) continue;
            var side = ctx.state().player(p);
            if (all || what.contains("monster")) n += (int) side.monsters().stream()
                    .filter(c -> !what.contains("Attack Position") || c.position().isAttack())
                    .filter(c -> !what.contains("Defense Position") || c.position().isDefense())
                    .filter(c -> !what.contains("face-up") || c.isFaceUp()).count();
            if (all || what.contains("Spell") || what.contains("Trap"))
                n += (int) side.spellTraps().stream().filter(c -> !side.monsters().contains(c)).count();   // Starlight Road comprise
        }
        return n;
    }
}
