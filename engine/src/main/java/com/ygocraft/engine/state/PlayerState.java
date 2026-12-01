package com.ygocraft.engine.state;

import java.util.ArrayList;
import java.util.List;

/** Tout ce qui appartient à un joueur pendant un duel. */
public final class PlayerState {
    /** Zones Monstre principales (0-4). */
    public static final int MONSTER_ZONES = 5;
    /** Zones Monstre Extra (partagées) : séquences 5 et 6 vues par ce joueur ; la 5 de l'un est la 6 de l'autre. */
    public static final int EMZ_LEFT = 5, EMZ_RIGHT = 6;
    /** Zones Pendule (Master Rule 5) : Magie-Piège tout à gauche et tout à droite. */
    public static final int PENDULUM_LEFT = 0, PENDULUM_RIGHT = 4;
    public static final int SPELL_TRAP_ZONES = 5;

    public final int index;
    int lifePoints;
    final List<CardInstance> deck = new ArrayList<>();      // index 0 = dessus du deck
    final List<CardInstance> hand = new ArrayList<>();
    final List<CardInstance> extraDeck = new ArrayList<>();
    final List<CardInstance> graveyard = new ArrayList<>();  // dernier = dessus du cimetière
    final List<CardInstance> banished = new ArrayList<>();
    final CardInstance[] monsterZones = new CardInstance[MONSTER_ZONES + 2];   // 0-4 principales, 5-6 Extra
    final CardInstance[] spellTrapZones = new CardInstance[SPELL_TRAP_ZONES];
    CardInstance fieldZone;
    boolean normalSummonUsed;
    boolean pendulumSummonUsed;

    PlayerState(int index, int lifePoints) {
        this.index = index;
        this.lifePoints = lifePoints;
    }

    public int lifePoints() { return lifePoints; }
    public List<CardInstance> deck() { return List.copyOf(deck); }
    public List<CardInstance> hand() { return List.copyOf(hand); }
    public List<CardInstance> extraDeck() { return List.copyOf(extraDeck); }
    public List<CardInstance> graveyard() { return List.copyOf(graveyard); }
    public List<CardInstance> banished() { return List.copyOf(banished); }
    public CardInstance monsterZone(int i) { return monsterZones[i]; }
    public CardInstance spellTrapZone(int i) { return spellTrapZones[i]; }
    public CardInstance fieldZone() { return fieldZone; }
    public boolean normalSummonUsed() { return normalSummonUsed; }
    public void setNormalSummonUsed(boolean used) { normalSummonUsed = used; }
    public boolean pendulumSummonUsed() { return pendulumSummonUsed; }
    public void setPendulumSummonUsed(boolean used) { pendulumSummonUsed = used; }

    public List<CardInstance> monsters() {
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : monsterZones) if (c != null) out.add(c);
        return out;
    }

    public List<CardInstance> spellTraps() {
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : spellTrapZones) if (c != null) out.add(c);
        if (fieldZone != null) out.add(fieldZone);
        return out;
    }

    int blockedMonsterZones;                                 // bit i = zone Monstre principale i inutilisable

    /** Zone Monstre principale rendue inutilisable par un effet (Ground Collapse, Dimensionhole). */
    public boolean monsterZoneBlocked(int i) { return i < MONSTER_ZONES && (blockedMonsterZones >> i & 1) != 0; }

    /** Zone Monstre libre ET utilisable. */
    public boolean monsterZoneUsable(int i) { return monsterZones[i] == null && !monsterZoneBlocked(i); }

    /** Première zone Monstre PRINCIPALE libre (-1 si aucune). */
    public int freeMonsterZone() {
        for (int i = 0; i < MONSTER_ZONES; i++) if (monsterZoneUsable(i)) return i;
        return -1;
    }

    /** Ce joueur occupe-t-il déjà une zone Monstre Extra ? */
    public boolean usesExtraMonsterZone() { return monsterZones[EMZ_LEFT] != null || monsterZones[EMZ_RIGHT] != null; }

    /** Monstres Pendule posés comme Échelles (face recto en zone Pendule). */
    public List<CardInstance> pendulumScales() {
        List<CardInstance> out = new ArrayList<>();
        for (int i : new int[]{PENDULUM_LEFT, PENDULUM_RIGHT}) {
            CardInstance c = spellTrapZones[i];
            if (c != null && c.isFaceUp() && c.data.isMonster() && c.data.monster().isPendulum()) out.add(c);
        }
        return out;
    }

    public int freeSpellTrapZone() { return firstNull(spellTrapZones); }

    private static int firstNull(CardInstance[] zones) {
        for (int i = 0; i < zones.length; i++) if (zones[i] == null) return i;
        return -1;
    }

    List<CardInstance> listFor(ZoneType zone) {
        return switch (zone) {
            case DECK -> deck;
            case HAND -> hand;
            case EXTRA_DECK -> extraDeck;
            case GRAVEYARD -> graveyard;
            case BANISHED -> banished;
            default -> null;
        };
    }
}
