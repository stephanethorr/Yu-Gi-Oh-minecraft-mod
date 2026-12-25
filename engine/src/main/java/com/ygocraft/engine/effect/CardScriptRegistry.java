package com.ygocraft.engine.effect;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    private final Map<Long, Set<EffectParts.RestrictionKind>> rules = new ConcurrentHashMap<>();

    public void register(long cardId, Supplier<? extends CardScript> factory) {
        if (factories.putIfAbsent(cardId, factory) != null)
            throw new IllegalStateException("Script already registered for card " + cardId);
        rules.remove(cardId);
    }

    public void register(CardScript script) { register(script.cardId(), () -> script); }

    /** @return le script, ou {@code null} (Monstre Normal / carte pas encore scriptée). */
    public CardScript get(long cardId) {
        CardScript s = instances.get(cardId);                       // sans le verrou de computeIfAbsent
        if (s != null) return s;
        Supplier<? extends CardScript> f = factories.get(cardId);
        return f == null ? null : instances.computeIfAbsent(cardId, id -> f.get());
    }

    public List<EffectDefinition> effectsOf(long cardId) {
        CardScript s = get(cardId);
        return s == null ? List.of() : s.effects();
    }

    /** La carte a-t-elle une règle continue de ce genre ? Réponse gardée : le moteur la demande des millions de fois par duel. */
    public boolean declares(long cardId, EffectParts.RestrictionKind kind) { return declared(cardId).contains(kind); }

    /** Les genres de règles continues de cette carte (ne pas modifier). */
    public Set<EffectParts.RestrictionKind> declared(long cardId) {
        Set<EffectParts.RestrictionKind> k = rules.get(cardId);
        if (k == null) {
            k = EnumSet.noneOf(EffectParts.RestrictionKind.class);
            for (EffectDefinition e : effectsOf(cardId)) if (e.restriction() != null) k.add(e.restriction().kind());
            rules.put(cardId, k);
        }
        return k;
    }

    public boolean has(long cardId) { return factories.containsKey(cardId); }
    public int size() { return factories.size(); }
}
