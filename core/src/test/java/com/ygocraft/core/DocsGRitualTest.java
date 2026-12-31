package com.ygocraft.core;

import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Urgent Ritual Art reprend l'effet d'Invocation de n'importe quelle Magie Rituelle : ni ciblage ni coût à l'activation. */
class DocsGRitualTest {
    @Test
    void everyRitualSpellCanBeCopied() {
        List<String> bad = new ArrayList<>();
        for (var c : RealDuel.catalog().all()) {
            if (!c.isSpell() || c.spellType() != SpellType.RITUAL || !RealDuel.scripts().has(c.id())) continue;
            var activation = RealDuel.scripts().effectsOf(c.id()).stream()
                    .filter(e -> e.type() == EffectType.CARD_ACTIVATION && e.specialSummons()).findFirst();
            if (activation.isEmpty()) bad.add(c.name() + " : aucun effet d'Invocation");
            else {
                EffectDefinition e = activation.get();
                if (e.targeting() != null && e.targeting() != EffectParts.Targeting.NONE) bad.add(c.name() + " : cible");
                // Forbidden Arts of the Gishki : « pas de Battle Phase » est un coût d'activation, que la copie ne paie pas (EDOPro)
                if (e.cost() != EffectParts.Cost.NONE && c.id() != 28429121L) bad.add(c.name() + " : coût");
            }
        }
        assertEquals(List.of(), bad);
    }
}
