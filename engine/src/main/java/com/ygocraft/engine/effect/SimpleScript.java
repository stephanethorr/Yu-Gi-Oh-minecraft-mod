package com.ygocraft.engine.effect;

import java.util.List;

/** Implémentation minimale de {@link CardScript} pour les scripts déclaratifs. */
public record SimpleScript(long cardId, List<EffectDefinition> effects) implements CardScript {
    public SimpleScript { effects = List.copyOf(effects); }

    public static SimpleScript of(long cardId, EffectDefinition... effects) {
        return new SimpleScript(cardId, List.of(effects));
    }

    /** Le même script, l'effet {@code key} étant déclaré comme « effet qui Invoque Spécialement ». */
    public SimpleScript specialSummons(String key) {
        if (effects.stream().noneMatch(e -> e.key().equals(key))) throw new IllegalArgumentException(key);
        return new SimpleScript(cardId, effects.stream().map(e -> e.key().equals(key) ? e.withSpecialSummons() : e).toList());
    }

    /** Le même script, l'effet {@code key} étant déclaré comme « effet qui inflige des dommages » à {@code who}. */
    public SimpleScript inflictsDamage(String key, EffectParts.DamageThreat who) {
        if (effects.stream().noneMatch(e -> e.key().equals(key))) throw new IllegalArgumentException(key);
        return new SimpleScript(cardId, effects.stream().map(e -> e.key().equals(key) ? e.withDamageThreat(who) : e).toList());
    }

    /** Le même script, l'effet {@code key} étant déclaré comme « effet qui fait gagner des LP » à {@code who}. */
    public SimpleScript damageStep(String key) {
        if (effects.stream().noneMatch(e -> e.key().equals(key))) throw new IllegalArgumentException(key);
        return new SimpleScript(cardId, effects.stream().map(e -> e.key().equals(key) ? e.withAllowedInDamageStep() : e).toList());
    }

    public SimpleScript recoversLp(String key, EffectParts.DamageThreat who) {
        if (effects.stream().noneMatch(e -> e.key().equals(key))) throw new IllegalArgumentException(key);
        return new SimpleScript(cardId, effects.stream().map(e -> e.key().equals(key) ? e.withRecoveryThreat(who) : e).toList());
    }

    /** Le même script, l'effet {@code key} étant déclaré comme « effet qui fait défausser » (Gravekeeper's Watcher). */
    public SimpleScript makesDiscard(String key) {
        if (effects.stream().noneMatch(e -> e.key().equals(key))) throw new IllegalArgumentException(key);
        return new SimpleScript(cardId, effects.stream().map(e -> e.key().equals(key) ? e.withMakesDiscard() : e).toList());
    }

    /** Le même script, l'effet {@code key} étant déclaré comme « effet qui détruirait un monstre du Terrain ». */
    public SimpleScript threatensMonsters(String key, EffectParts.MonsterThreat t) {
        if (effects.stream().noneMatch(e -> e.key().equals(key))) throw new IllegalArgumentException(key);
        return new SimpleScript(cardId, effects.stream().map(e -> e.key().equals(key) ? e.withMonsterThreat(t) : e).toList());
    }

    /** Le même script, l'effet {@code key} étant déclaré comme « effet qui détruit ses cibles » (Curse of Royal). */
    public SimpleScript destroysTargets(String key) {
        if (effects.stream().noneMatch(e -> e.key().equals(key))) throw new IllegalArgumentException(key);
        return new SimpleScript(cardId, effects.stream().map(e -> e.key().equals(key) ? e.withDestroysTargets() : e).toList());
    }

    /** Le même script, l'effet {@code key} détruirait une Magie / un Piège du Terrain (Judgment of Anubis peut l'annuler). */
    public SimpleScript destroysSpellTraps(String key, EffectParts.Condition when) {
        if (effects.stream().noneMatch(e -> e.key().equals(key))) throw new IllegalArgumentException(key);
        return new SimpleScript(cardId, effects.stream().map(e -> e.key().equals(key) ? e.withDestroysSpellTraps(when) : e).toList());
    }

    /** Le même script, l'effet {@code key} étant déclaré comme « effet qui fait piocher » (Muko). */
    public SimpleScript drawsCards(String key) {
        if (effects.stream().noneMatch(e -> e.key().equals(key))) throw new IllegalArgumentException(key);
        return new SimpleScript(cardId, effects.stream().map(e -> e.key().equals(key) ? e.withDrawsCards() : e).toList());
    }
}
