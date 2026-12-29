package com.ygocraft.engine.state;

import java.util.ArrayList;
import java.util.List;

/**
 * Un CAMP du duel : son Terrain, son Cimetière, ses cartes bannies et ses LP. En 1v1, un seul Duelliste (siège 0) ; en
 * 2v2 (Tag Duel, docs/TAG_DUEL.md), deux sièges qui ont chacun leur main, leur Deck et leur Extra Deck : {@link #hand()},
 * {@link #deck()} et {@link #extraDeck()} sont ceux du siège ACTIF, si bien que les scripts n'ont rien à savoir du 2v2.
 */
public final class PlayerState {
    /** Zones Monstre principales (0-4). */
    public static final int MONSTER_ZONES = 5;
    /** Zones Monstre Extra (partagées) : séquences 5 et 6 vues par ce joueur ; la 5 de l'un est la 6 de l'autre. */
    public static final int EMZ_LEFT = 5, EMZ_RIGHT = 6;
    /** Zones Pendule (Master Rule 3) : deux zones à part, après les 5 zones Magie-Piège (indices 5 et 6). */
    public static final int PENDULUM_LEFT = 5, PENDULUM_RIGHT = 6;
    public static final int SPELL_TRAP_ZONES = 5;

    public final int index;
    int lifePoints;
    /** Main, Deck et Extra Deck d'un Duelliste. */
    static final class Seat {
        final List<CardInstance> deck = new ArrayList<>();      // index 0 = dessus du deck
        final List<CardInstance> hand = new ArrayList<>();
        final List<CardInstance> extraDeck = new ArrayList<>();
    }

    final Seat[] seats;
    int activeSeat;
    List<CardInstance> deck, hand, extraDeck;               // = ceux du siège actif
    final List<CardInstance> graveyard = new ArrayList<>();  // dernier = dessus du cimetière
    final List<CardInstance> banished = new ArrayList<>();
    final CardInstance[] monsterZones = new CardInstance[MONSTER_ZONES + 2];   // 0-4 principales, 5-6 Extra
    final CardInstance[] spellTrapZones = new CardInstance[SPELL_TRAP_ZONES + 2];
    CardInstance fieldZone;
    boolean normalSummonUsed;
    boolean pendulumSummonUsed;

    PlayerState(int index, int lifePoints) { this(index, lifePoints, 1); }

    PlayerState(int index, int lifePoints, int seatCount) {
        this.index = index;
        this.lifePoints = lifePoints;
        this.seats = new Seat[seatCount];
        for (int i = 0; i < seatCount; i++) seats[i] = new Seat();
        setActiveSeat(0);
    }

    void setActiveSeat(int seat) {
        activeSeat = seat;
        deck = seats[seat].deck;
        hand = seats[seat].hand;
        extraDeck = seats[seat].extraDeck;
    }

    /** Nombre de Duellistes de ce camp (1 en 1v1, 2 en 2v2). */
    public int seatCount() { return seats.length; }
    /** Siège du Duelliste actif de ce camp. */
    public int activeSeat() { return activeSeat; }
    public List<CardInstance> handOf(int seat) { return List.copyOf(seats[seat].hand); }
    public List<CardInstance> deckOf(int seat) { return List.copyOf(seats[seat].deck); }
    public List<CardInstance> extraDeckOf(int seat) { return List.copyOf(seats[seat].extraDeck); }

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
        if (borrowedMonster != null) out.add(borrowedMonster);
        return out;
    }

    private CardInstance borrowedMonster;
    /** Compte {@code c} (monstre adverse) parmi vos monstres, le temps d'évaluer un coût de Sacrifice (Soul Exchange) ; null = fin. */
    public void setBorrowedMonster(CardInstance c) { borrowedMonster = c; }

    public List<CardInstance> spellTraps() {
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : spellTrapZones) if (c != null) out.add(c);
        if (fieldZone != null) out.add(fieldZone);
        for (CardInstance c : monsterZones) if (c != null && c.isTrapMonster()) out.add(c);   // toujours un Piège
        return out;
    }

    int blockedMonsterZones;                                 // bit i = zone Monstre i inutilisable (0-4 principales, 5-6 Extra)
    int blockedSpellTrapZones;                               // bit i = zone Magie/Piège i inutilisable

    /** Zone Monstre principale rendue inutilisable par un effet (Ground Collapse, Dimensionhole). */
    public boolean monsterZoneBlocked(int i) { return (blockedMonsterZones >> i & 1) != 0; }

    /** Zone Monstre libre ET utilisable. */
    public boolean spellTrapZoneBlocked(int i) { return (blockedSpellTrapZones >> i & 1) != 0; }

    /** Zone Magie/Piège libre ET utilisable. */
    public boolean spellTrapZoneUsable(int i) { return spellTrapZones[i] == null && !spellTrapZoneBlocked(i); }

    public boolean monsterZoneUsable(int i) { return monsterZones[i] == null && !monsterZoneBlocked(i); }

    /** Nombre maximal de monstres que ce joueur peut contrôler en en plaçant un (Kaiser Colosseum) ; posé par le moteur. */
    private java.util.function.IntSupplier monsterCap = () -> Integer.MAX_VALUE;

    public void setMonsterCap(java.util.function.IntSupplier cap) { monsterCap = cap; }

    /** Ce joueur peut-il placer un monstre de plus sur son Terrain, {@code leaving} de ses monstres l'ayant quitté avant ? */
    public boolean roomForMonster(int leaving) {
        return monsters().size() - leaving < monsterCap.getAsInt() && cardsOnField() - leaving < fieldCap.getAsInt();
    }

    /** Nombre maximal de cartes (monstres + Magies/Pièges) que ce joueur peut avoir sur le Terrain (Spatial Collapse) ; posé par le moteur. */
    private java.util.function.IntSupplier fieldCap = () -> Integer.MAX_VALUE;

    public void setFieldCap(java.util.function.IntSupplier cap) { fieldCap = cap; }

    public int cardsOnField() { return monsters().size() + (int) spellTraps().stream().filter(c -> !c.isTrapMonster()).count(); }

    /** Première zone Monstre PRINCIPALE libre (-1 si aucune, ou si ce joueur ne peut plus placer de monstre). */
    public int freeMonsterZone() { return roomForMonster(0) ? freeMonsterZoneUncapped() : -1; }

    /** Comme {@link #freeMonsterZone()}, sans la limite de Kaiser Colosseum (contrôle pris, monstre placé par son contrôleur). */
    public int freeMonsterZoneUncapped() {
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

    public int freeSpellTrapZone() { 
        if (cardsOnField() >= fieldCap.getAsInt()) return -1;
        for (int i = 0; i < SPELL_TRAP_ZONES; i++) if (spellTrapZoneUsable(i)) return i;
        return -1;
    }

    private static int firstNull(CardInstance[] zones) {
        for (int i = 0; i < zones.length; i++) if (zones[i] == null) return i;
        return -1;
    }

    /** Liste privée (main, Deck, Extra Deck) de ce siège ; zones publiques : celles du camp. */
    List<CardInstance> listFor(ZoneType zone, int seat) {
        return switch (zone) {
            case DECK -> seats[seat].deck;
            case HAND -> seats[seat].hand;
            case EXTRA_DECK -> seats[seat].extraDeck;
            default -> listFor(zone);
        };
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
