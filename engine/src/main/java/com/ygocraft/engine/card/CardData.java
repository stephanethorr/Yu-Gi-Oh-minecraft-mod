package com.ygocraft.engine.card;

import java.util.Objects;

/**
 * Données immuables d'une carte (ce qui est imprimé). Partagées par toutes les instances.
 * {@code id} = passcode officiel à 8 chiffres (clé globale unique, aussi utilisée pour l'illustration).
 */
public record CardData(long id, String name, CardKind kind, MonsterData monster,
                       SpellType spellType, TrapType trapType, String text, long art) {

    /** Carte dans son illustration d'origine. */
    public CardData(long id, String name, CardKind kind, MonsterData monster, SpellType spellType, TrapType trapType, String text) {
        this(id, name, kind, monster, spellType, trapType, text, id);
    }

    /**
     * Même carte, autre illustration (champ {@code alias} des données) : {@code id} reste celui de la carte d'origine
     * (scripts, Matériels, limites de deck), {@code art} est le numéro de cette version (image, collection).
     */
    /** La même carte sous son nom actuel (Matériel renommé sur le Terrain). */
    public CardData withName(String n) { return n.equals(name) ? this : new CardData(id, n, kind, monster, spellType, trapType, text, art); }
    /** Matériel dont le Type est remplacé pour une Invocation Synchro (Genomix Fighter). */
    public CardData withRace(MonsterRace r) {
        return monster == null || monster.race() == r ? this : new CardData(id, name, kind, monster.withRace(r), spellType, trapType, text, art);
    }
    public CardData withArt(long version) { return new CardData(id, name, kind, monster, spellType, trapType, text, version); }

    public CardData {
        Objects.requireNonNull(name);
        Objects.requireNonNull(kind);
        switch (kind) {
            case MONSTER -> Objects.requireNonNull(monster, "monster data");
            case SPELL -> Objects.requireNonNull(spellType, "spell type");
            case TRAP -> Objects.requireNonNull(trapType, "trap type");
        }
        text = text == null ? "" : text;
    }

    public static CardData monster(long id, String name, MonsterData m, String text) {
        return new CardData(id, name, CardKind.MONSTER, m, null, null, text);
    }

    public static CardData spell(long id, String name, SpellType type, String text) {
        return new CardData(id, name, CardKind.SPELL, null, type, null, text);
    }

    public static CardData trap(long id, String name, TrapType type, String text) {
        return new CardData(id, name, CardKind.TRAP, null, null, type, text);
    }

    /** Ce monstre Pendule en zone Pendule : une carte Magie, pas un monstre (ocgcore : TYPE_PENDULUM + TYPE_SPELL). */
    public CardData asPendulumScale() { return new CardData(id, name, CardKind.SPELL, null, SpellType.PENDULUM, null, text, art); }
    /** Un Piège-Monstre (Embodiment of Apophis) est à la fois un monstre et un Piège : voir {@link #asTrapMonster}. */
    public boolean isMonster() { return kind == CardKind.MONSTER || monster != null; }
    /** Ce Piège une fois Invoqué comme monstre (« This card is also still a Trap Card. »). */
    public CardData asTrapMonster(MonsterData as) { return new CardData(id, name, kind, as, spellType, trapType, text, art); }
    public boolean isSpell() { return kind == CardKind.SPELL; }
    public boolean isTrap() { return kind == CardKind.TRAP; }
    public boolean isExtraDeck() { return isMonster() && monster.frame().isExtraDeck(); }
    public boolean isGemini() { return isMonster() && monster.abilities().contains(MonsterAbility.GEMINI); }

    public boolean isNormalMonster() { return isMonster() && (monster.frame() == MonsterFrame.NORMAL || isNormalPendulum()); }

    /** Pendule Normal : sa partie « Effet de Monstre » n'est qu'un texte d'ambiance entre guillemets. */
    private boolean isNormalPendulum() {
        if (monster.frame() != MonsterFrame.PENDULUM || !monster.abilities().stream().allMatch(a -> a == MonsterAbility.PENDULUM)) return false;
        int i = text.indexOf("[ Monster Effect ]");
        return text.substring(i < 0 ? 0 : i + "[ Monster Effect ]".length()).strip().startsWith("''");
    }

    /**
     * La carte demande un script : tout sauf les Monstres Normaux et les monstres d'Extra Deck (Fusion…) dont le texte
     * ne contient que leurs matériels (ligne 1) et les règles d'Invocation déjà gérées par le moteur.
     */
    public boolean needsScript() {
        if (isNormalMonster()) return false;
        if (!isExtraDeck()) return true;
        String[] lines = text.replace("\r", "").split("\n", 2);
        String rest = lines.length < 2 ? "" : lines[1]
                .replace("A Fusion Summon of this card can only be done with the above Fusion Materials.", "")
                .replace("Must be Fusion Summoned.", "")
                .replace("Must first be Fusion Summoned.", "")
                .replaceAll("\\(This card is always treated as [^)]*\\)", "");
        return !rest.isBlank();
    }

    /** Vitesse d'activation « de la carte elle-même » (Magie/Piège). */
    public SpellSpeed activationSpeed() {
        if (isTrap()) return trapType == TrapType.COUNTER ? SpellSpeed.THREE : SpellSpeed.TWO;
        if (isSpell()) return spellType == SpellType.QUICK_PLAY ? SpellSpeed.TWO : SpellSpeed.ONE;
        return SpellSpeed.ONE;
    }
}
