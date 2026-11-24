package com.ygocraft.engine.effect;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Registre global des scripts (thread-safe). Alimenté au démarrage par le mod via
 * l'entrypoint Fabric {@code ygocraft:card_scripts} ; les tests peuvent en créer un local.
 * Les scripts sont instanciés paresseusement (10 000 cartes ≠ 10 000 objets en RAM au boot).
 */
public final class CardScriptRegistry {
    private final Map<Long, Supplier<? extends CardScript>> factories = new ConcurrentHashMap<>();
    private final Map<Long, CardScript> instances = new ConcurrentHashMap<>();

    public void register(long cardId, Supplier<? extends CardScript> factory) {
        if (factories.putIfAbsent(cardId, factory) != null)
            throw new IllegalStateException("Script already registered for card " + cardId);
    }

    public void register(CardScript script) { register(script.cardId(), () -> script); }

    /** @return le script, ou {@code null} (Monstre Normal / carte pas encore scriptée). */
    public CardScript get(long cardId) {
        Supplier<? extends CardScript> f = factories.get(cardId);
        return f == null ? null : instances.computeIfAbsent(cardId, id -> f.get());
    }

    public List<EffectDefinition> effectsOf(long cardId) {
        CardScript s = get(cardId);
        return s == null ? List.of() : s.effects();
    }

    public boolean has(long cardId) { return factories.containsKey(cardId); }
    public int size() { return factories.size(); }
}
