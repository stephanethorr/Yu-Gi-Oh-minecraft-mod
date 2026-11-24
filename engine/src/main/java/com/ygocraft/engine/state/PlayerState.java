package com.ygocraft.engine.state;

import java.util.ArrayList;
import java.util.List;

/** Tout ce qui appartient à un joueur pendant un duel. */
public final class PlayerState {
    public static final int MONSTER_ZONES = 5;
    public static final int SPELL_TRAP_ZONES = 5;

    public final int index;
    int lifePoints;
    final List<CardInstance> deck = new ArrayList<>();      // index 0 = dessus du deck
    final List<CardInstance> hand = new ArrayList<>();
    final List<CardInstance> extraDeck = new ArrayList<>();
    final List<CardInstance> graveyard = new ArrayList<>();  // dernier = dessus du cimetière
    final List<CardInstance> banished = new ArrayList<>();
    final CardInstance[] monsterZones = new CardInstance[MONSTER_ZONES];
    final CardInstance[] spellTrapZones = new CardInstance[SPELL_TRAP_ZONES];
    CardInstance fieldZone;
    boolean normalSummonUsed;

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

    public int freeMonsterZone() { return firstNull(monsterZones); }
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
