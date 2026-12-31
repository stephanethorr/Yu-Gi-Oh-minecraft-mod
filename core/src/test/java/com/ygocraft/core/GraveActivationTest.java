package com.ygocraft.core;

import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Le moteur ne propose un effet d'Ignition ou Rapide depuis le Cimetière que si sa clé commence par « grave_ »
 * ({@code DuelEngine}) : sans ce préfixe, le script compile, son test direct passe parfois, et le joueur ne le voit jamais.
 */
class GraveActivationTest {
    /** « bannissez cette carte de votre Cimetière » ou « si elle est dans votre Cimetière : vous pouvez ». */
    private static final Pattern FROM_GRAVE = Pattern.compile(
            "(?i)(banish this card (in|from) your (gy|graveyard)|this card is in your (gy|graveyard)[^.:]*: you can)");

    @Test
    void everyCardThatActsFromTheGraveyardHasAnEffectTheEngineLooksForThere() {
        Set<String> missing = new TreeSet<>();
        int checked = 0;
        for (CardData c : RealDuel.catalog().all()) {
            var effects = RealDuel.scripts().effectsOf(c.id());
            if (effects.isEmpty() || !FROM_GRAVE.matcher(c.text()).find()) continue;
            if (c.text().contains("Ritual Summon")) continue;   // Djinn : banni comme Sacrifice Rituel, pas activé
            if (c.text().contains("from your Graveyard instead")) continue;   // Void Seer : remplacement (règle moteur), rien à activer
            checked++;
            boolean reachable = effects.stream().map(EffectDefinition::type).anyMatch(t -> t == EffectType.TRIGGER)
                    || effects.stream().anyMatch(e -> (e.type() == EffectType.IGNITION || e.type() == EffectType.QUICK)
                            && e.key().startsWith("grave_"))
                    // Void Seer : remplacement « à la place », demandé par le moteur au moment de la destruction
                    || effects.stream().anyMatch(e -> e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.BANISH_SELF_INSTEAD_OF_EFFECT)
                    // Phantom Knights' Spear : « you can banish this card from your GY instead » contre l'adversaire, idem
                    || effects.stream().anyMatch(e -> e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.BANISH_FROM_GRAVE_TO_GUARD_VS_OPPONENT);
            if (!reachable) missing.add(c.name() + " : " + effects.stream().map(EffectDefinition::key).toList());
        }
        assertTrue(checked > 20, "le motif ne trouve plus les cartes : " + checked);
        assertTrue(missing.isEmpty(), () -> missing.size() + " cartes\n" + String.join("\n", missing));
    }
}
