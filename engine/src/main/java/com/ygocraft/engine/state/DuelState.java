package com.ygocraft.engine.state;

import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.chain.Chain;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * État complet (omniscient) d'un duel. Ne doit JAMAIS être envoyé tel quel à un client :
 * utiliser {@link #viewFor(int)}, qui applique les règles d'information cachée.
 *
 * <p>Les méthodes de mutation sont publiques pour le paquet moteur mais ne sont jamais
 * exposées aux scripts de cartes (qui passent par {@code EffectContext}).</p>
 */
public final class DuelState {
    private final PlayerState[] players = new PlayerState[2];
    private final Map<Integer, CardInstance> byUid = new LinkedHashMap<>();
    private final Map<Integer, CardInstance> renamed = new java.util.HashMap<>();   // anciens uid (moteur seulement, jamais envoyés)
    private final Chain chain = new Chain();
    private int nextUid = 1;

    /** Change à chaque nouvelle carte du duel : sert à périmer les caches sur « les cartes en jeu ». */
    public int uidStamp() { return nextUid; }

    private int turnNumber = 0;
    private int turnPlayer = 0;
    private Phase phase = Phase.DRAW;
    private BattleStep battleStep;
    private DamageStepTiming damageTiming;
    private int priorityPlayer = 0;
    private int consecutivePasses = 0;
    private int winner = -1;               // -1 = en cours, 0/1 = vainqueur, 2 = égalité
    private String endReason;

    public DuelState(int startingLp) {
        players[0] = new PlayerState(0, startingLp);
        players[1] = new PlayerState(1, startingLp);
    }

    // ------------------------------------------------------------------ lecture
    public PlayerState player(int i) { return players[i]; }
    public static int opponentOf(int p) { return 1 - p; }
    public CardInstance card(int uid) {
        CardInstance c = byUid.get(uid);
        return c != null ? c : renamed.get(uid);
    }
    public Chain chain() { return chain; }
    public int turnNumber() { return turnNumber; }
    public int turnPlayer() { return turnPlayer; }
    public Phase phase() { return phase; }
    public BattleStep battleStep() { return battleStep; }
    public DamageStepTiming damageTiming() { return damageTiming; }
    public int priorityPlayer() { return priorityPlayer; }
    public int consecutivePasses() { return consecutivePasses; }
    public int winner() { return winner; }
    public String endReason() { return endReason; }
    public boolean isOver() { return winner >= 0; }
    private List<CardInstance> all;   // copie réutilisée tant qu'aucune carte n'apparaît ni ne disparaît (25 % du temps des fuzz)
    public List<CardInstance> allCards() {
        List<CardInstance> a = all;
        if (a == null) all = a = List.copyOf(byUid.values());
        return a;
    }

    public List<CardInstance> monstersOnField() {
        List<CardInstance> out = new ArrayList<>(players[0].monsters());
        out.addAll(players[1].monsters());
        return out;
    }

    // ------------------------------------------------------------------ mutations (moteur)
    public CardInstance createCard(CardData data, int owner, ZoneType zone) {
        return createCard(data, owner, players[owner].activeSeat, zone);
    }

    /** 2v2 : carte d'un Duelliste précis ({@code seat}) du camp {@code owner}. */
    public CardInstance createCard(CardData data, int owner, int seat, ZoneType zone) {
        CardInstance c = new CardInstance(nextUid++, data, owner, zone);
        c.seat = seat;
        byUid.put(c.uid, c);
        all = null;
        PlayerState p = players[owner];
        List<CardInstance> list = p.listFor(zone, seat);
        if (list == null) throw new IllegalArgumentException("createCard only in list zones");
        list.add(c);
        return c;
    }

    /**
     * Déplace une carte. {@code sequence} = index de zone pour MONSTER_ZONE / SPELL_TRAP_ZONE,
     * ignoré ailleurs ({@code -1} = ajout en fin de liste, ex. dessus du cimetière).
     *
     * <p>Information cachée : une carte qui retourne dans le Deck reçoit un NOUVEL uid, sinon un
     * adversaire qui l'a vue pourrait la reconnaître quand elle sera piochée.</p>
     *
     * @return l'instance déplacée (nouvelle instance si destination = Deck)
     */
    public CardInstance moveCard(CardInstance c, ZoneType to, int controller, int sequence) {
        // une carte prêtée (main / Deck de l'autre joueur) y reste quand elle passe du Deck à la main ou l'inverse
        boolean lent = c.controller() != c.owner && isPrivateList(c.zone()) && isPrivateList(to);
        return move(c, to, controller, sequence, lent ? c.controller() : c.owner);
    }

    private static boolean isPrivateList(ZoneType z) { return z == ZoneType.HAND || z == ZoneType.DECK; }

    /** Met la carte dans la main ou le Deck de {@code holder}, même s'il n'en est pas propriétaire (Graverobber, Parasite Paracide). */
    public CardInstance lend(CardInstance c, ZoneType to, int holder) {
        if (!isPrivateList(to)) throw new IllegalArgumentException("lend to " + to);
        return move(c, to, holder, -1, holder);
    }

    /**
     * Mélange des monstres face verso d'un joueur : {@code cards.get(i)} va dans la zone {@code sequences.get(i)}. Chaque
     * carte reçoit un nouvel uid, dans l'ordre des zones : rien ne permet à l'adversaire de suivre une carte.
     */
    public void shuffleFaceDown(List<CardInstance> cards, List<Integer> sequences) {
        Map<Integer, CardInstance> byZone = new java.util.TreeMap<>();
        for (int i = 0; i < cards.size(); i++) byZone.put(sequences.get(i), cards.get(i));
        for (CardInstance c : cards) players[c.controller()].monsterZones[c.sequence()] = null;
        byZone.forEach((seq, c) -> {
            requireFree(players[c.controller()].monsterZones, seq)[seq] = c;
            c.place(ZoneType.MONSTER_ZONE, c.controller(), seq);
            byUid.remove(c.uid);
            all = null;
            renamed.put(c.uid, c);
            c.uid = nextUid++;
            byUid.put(c.uid, c);
            all = null;
            followHolder(c);                                  // Xyz caché par Magical Hats : ses Matériels le suivent
        });
    }

    /** Crée un Jeton dans une zone Monstre libre. */
    /** Carte hors du duel (jamais dans une zone) : sert à interroger les règles avant de créer un Jeton. */
    public CardInstance detached(CardData data, int player) { return new CardInstance(-1, data, player, ZoneType.BANISHED); }

    /** Déplace un monstre vers une autre Zone Monstre principale libre de son contrôleur (ni changement de zone ni d'« incarnation »). */
    public void moveMonsterZone(CardInstance c, int sequence) {
        requireFree(players[c.controller()].monsterZones, sequence);
        detach(c);
        players[c.controller()].monsterZones[sequence] = c;
        c.place(ZoneType.MONSTER_ZONE, c.controller(), sequence);
    }

    public CardInstance createToken(CardData data, int player, int sequence) {
        CardInstance c = new CardInstance(nextUid++, data, player, ZoneType.BANISHED);
        c.markToken();
        requireFree(players[player].monsterZones, sequence)[sequence] = c;
        byUid.put(c.uid, c);
        all = null;
        c.place(ZoneType.MONSTER_ZONE, player, sequence);
        return c;
    }

    private CardInstance move(CardInstance c, ZoneType to, int controller, int sequence, int home) {
        detach(c);
        if (c.isToken() && to != ZoneType.MONSTER_ZONE) {     // un Jeton qui quitte le Terrain cesse d'exister
            byUid.remove(c.uid);
            all = null;
            renamed.put(c.uid, c);
            c.place(ZoneType.BANISHED, c.owner, -1);
            return c;
        }
        // Fusion / Synchro / Xyz / Lien : jamais en main ni dans le Deck, quel que soit le chemin → Extra Deck du propriétaire
        if (isPrivateList(to) && c.data.isExtraDeck()) { to = ZoneType.EXTRA_DECK; home = c.owner; }
        if (to == ZoneType.DECK) {
            byUid.remove(c.uid);
            all = null;
            c.place(ZoneType.DECK, home, -1);                 // l'ancien exemplaire n'est plus sur le Terrain
            int seat = c.seat;
            c = new CardInstance(nextUid++, c.printed(), c.owner, ZoneType.DECK);
            c.seat = seat;
            byUid.put(c.uid, c);
            all = null;
        }
        PlayerState dest = players[to.isOnField() ? controller : home];      // hors terrain → chez le propriétaire (sauf prêt)
        switch (to) {
            case MONSTER_ZONE -> {
                if (sequence >= PlayerState.EMZ_LEFT && !emzFree(controller, sequence))
                    throw new IllegalStateException("extra monster zone " + sequence + " not free");
                requireFree(dest.monsterZones, sequence)[sequence] = c;
            }
            case SPELL_TRAP_ZONE -> requireFree(dest.spellTrapZones, sequence)[sequence] = c;
            case OVERLAY -> {                                                  // unité de matériel : sequence = uid du Xyz
                CardInstance holder = byUid.get(sequence);
                if (holder == null || holder.zone() != ZoneType.MONSTER_ZONE) throw new IllegalStateException("no Xyz monster " + sequence);
                holder.overlay.add(c);
                c.place(to, holder.controller(), sequence);
                return c;
            }
            case FIELD_ZONE -> {
                if (dest.fieldZone != null) throw new IllegalStateException("field zone occupied");
                dest.fieldZone = c;
            }
            default -> {
                // main / Deck : chez le Duelliste propriétaire (2v2), ou chez le joueur actif pour une carte prêtée
                int seat = dest.index == c.owner && c.seat < dest.seatCount() ? c.seat : dest.activeSeat;
                if (to == ZoneType.DECK && sequence == 0) dest.listFor(ZoneType.DECK, seat).addFirst(c);
                else dest.listFor(to, seat).add(c);
            }
        }
        c.place(to, to.isOnField() ? controller : home, to.isOnField() ? sequence : -1);
        return c;
    }


    /**
     * Une zone Monstre Extra est partagée : la séquence 5 du joueur {@code p} est la même case que la 6 de son adversaire.
     * Elle est libre si personne ne l'occupe.
     */
    public boolean emzFree(int p, int seq) {
        int mirror = seq == PlayerState.EMZ_LEFT ? PlayerState.EMZ_RIGHT : PlayerState.EMZ_LEFT;
        return players[p].monsterZones[seq] == null && players[opponentOf(p)].monsterZones[mirror] == null;
    }
    private static CardInstance[] requireFree(CardInstance[] zones, int seq) {
        if (seq < 0 || seq >= zones.length || zones[seq] != null)
            throw new IllegalStateException("zone " + seq + " not free");
        return zones;
    }

    /**
     * Change le contrôle d'un monstre (Change of Heart…) : il passe dans la 1re zone Monstre principale libre du
     * nouveau contrôleur, sans changer de position ni d'« incarnation » (ce n'est pas un changement de zone).
     * @return false si le nouveau contrôleur n'a pas de zone libre (le contrôle ne change pas)
     */
    public boolean switchControl(CardInstance c, int newController) {
        if (c.zone() != ZoneType.MONSTER_ZONE || c.controller() == newController) return false;
        int seq = players[newController].freeMonsterZoneUncapped();   // Kaiser Colosseum ne limite pas le contrôle (EDOPro)
        if (seq < 0) return false;
        detach(c);
        players[newController].monsterZones[seq] = c;
        c.place(ZoneType.MONSTER_ZONE, newController, seq);
        followHolder(c);
        return true;
    }

    /** Échange les zones de deux monstres de contrôleurs différents (contrôles rendus ensemble, Terrains pleins). */
    public void swapControl(CardInstance a, CardInstance b) {
        int ca = a.controller(), sa = a.sequence(), cb = b.controller(), sb = b.sequence();
        players[ca].monsterZones[sa] = b;
        players[cb].monsterZones[sb] = a;
        a.place(ZoneType.MONSTER_ZONE, cb, sb);
        b.place(ZoneType.MONSTER_ZONE, ca, sa);
        followHolder(a);
        followHolder(b);
    }

    /** Les Matériels Xyz suivent leur monstre quand il change de contrôle. */
    private static void followHolder(CardInstance holder) {
        for (CardInstance u : holder.overlay) u.place(ZoneType.OVERLAY, holder.controller(), holder.uid);
    }

    private void detach(CardInstance c) {
        PlayerState p = players[c.controller()];
        switch (c.zone()) {
            case MONSTER_ZONE -> p.monsterZones[c.sequence()] = null;
            case SPELL_TRAP_ZONE -> p.spellTrapZones[c.sequence()] = null;
            case FIELD_ZONE -> p.fieldZone = null;
            case OVERLAY -> byUid.get(c.sequence()).overlay.remove(c);
            default -> {                                                        // = propriétaire, sauf carte prêtée
                PlayerState holder = players[c.controller()];
                boolean removed = false;
                for (int s = 0; s < holder.seatCount() && !removed; s++) removed = holder.listFor(c.zone(), s).remove(c);
            }
        }
    }

    private boolean decksFaceUp;

    /** Convulsion of Nature : la carte du dessus de chaque Deck est visible par tous. */
    public boolean decksFaceUp() { return decksFaceUp; }

    /** Retourne les deux Decks (Convulsion of Nature) : l'ordre est inversé et la carte du dessus devient visible. */
    public void turnDecksOver(boolean faceUp) {
        if (faceUp == decksFaceUp) return;
        decksFaceUp = faceUp;
        for (PlayerState p : players)
            for (PlayerState.Seat s : p.seats) java.util.Collections.reverse(s.deck);
    }

    /**
     * Remet ces cartes du Deck (actif) de ce joueur sur le dessus, dans cet ordre : la première au-dessus (Spellbook
     * Organization). Les autres cartes gardent leur ordre ; rien ne change de zone.
     */
    public void reorderDeckTop(int player, List<CardInstance> topFirst) {
        List<CardInstance> d = players[player].deck;
        if (!d.containsAll(topFirst)) throw new IllegalArgumentException("cards not in deck of player " + player);
        d.removeAll(topFirst);
        d.addAll(0, topFirst);
    }

    /** Mélange le(s) Deck(s) de ce camp (en 2v2, ceux des deux Duellistes : une carte a pu revenir chez le partenaire). */
    public void shuffleDeck(int player, java.util.random.RandomGenerator rng) {
        for (PlayerState.Seat s : players[player].seats) {
            List<CardInstance> d = s.deck;
            for (int i = d.size() - 1; i > 0; i--) {
                int j = rng.nextInt(i + 1);
                CardInstance t = d.get(i);
                d.set(i, d.get(j));
                d.set(j, t);
            }
        }
    }

    /** 2v2 (Tag Duel) : deux Duellistes par camp. À appeler avant de créer la moindre carte. */
    public void enableTagDuel() {
        if (!byUid.isEmpty()) throw new IllegalStateException("tag duel after cards were created");
        for (int p = 0; p < 2; p++) players[p] = new PlayerState(p, players[p].lifePoints, 2);
    }

    /** 2v2 : le Duelliste actif de ce camp change (début du tour de ce camp). */
    public void setActiveSeat(int player, int seat) { players[player].setActiveSeat(seat); }

    public void setLifePoints(int player, int lp) { players[player].lifePoints = Math.max(0, lp); }
    /** Zones Monstre principales inutilisables : bit i = zone i du joueur. */
    public void setBlockedZones(int player, int monsters, int spellTraps) {
        players[player].blockedMonsterZones = monsters;
        players[player].blockedSpellTrapZones = spellTraps;
    }
    public void setPhase(Phase p) { this.phase = p; }
    public void setBattleStep(BattleStep s) { this.battleStep = s; }
    public void setDamageTiming(DamageStepTiming t) { this.damageTiming = t; }
    public void setPriority(int player) { this.priorityPlayer = player; }
    public void setConsecutivePasses(int n) { this.consecutivePasses = n; }

    public void startNewTurn(int player) {
        turnNumber++;
        turnPlayer = player;
        priorityPlayer = player;
        consecutivePasses = 0;
        for (PlayerState p : players) { p.normalSummonUsed = false; p.pendulumSummonUsed = false; }
        for (CardInstance c : byUid.values()) c.resetTurnFlags();
    }

    public void endDuel(int winner, String reason) {
        if (this.winner < 0) {
            this.winner = winner;
            this.endReason = reason;
        }
    }

    // ------------------------------------------------------------------ visibilité

    /**
     * Séquence publiée d'une carte : sur le terrain, sa zone ; au Cimetière et parmi les bannies, sa place dans la pile
     * (0 = la plus ancienne, la plus grande = le dessus = la dernière carte envoyée) — l'ordre du Cimetière est public.
     */
    private int pileIndex(CardInstance c) {
        if (c.zone() == ZoneType.GRAVEYARD) return players[c.owner].graveyard.indexOf(c);
        if (c.zone() == ZoneType.BANISHED) return players[c.owner].banished.indexOf(c);
        return c.sequence();
    }
    /**
     * Vue filtrée : {@code viewer} = 0/1 (duelliste) ou {@link DuelView#SPECTATOR}.
     * La règle d'information cachée est appliquée ICI, jamais dans l'UI.
     */
    public DuelView viewFor(int viewer) {
        List<CardView> cards = new ArrayList<>();
        for (CardInstance c : byUid.values()) {
            if (c.zone() == ZoneType.DECK) {                                              // taille seulement…
                PlayerState holder = players[c.controller()];                              // Deck où elle est (Parasite Paracide : l'adverse)
                List<CardInstance> deck = holder.listFor(ZoneType.DECK, Math.min(c.seat, holder.seatCount() - 1));
                if ((decksFaceUp || c.isFaceUp()) && !deck.isEmpty() && deck.getFirst() == c && c.seat == holder.activeSeat)   // … sauf le dessus des Decks retournés, ou une carte face recto
                    cards.add(new CardView(c.uid, c.data.art(), c.controller(), ZoneType.DECK, 0, null, true, 0, 0));
                continue;
            }
            // 2v2 : main / Extra Deck du partenaire non actif — l'Extra Deck n'est pas montré, la main seulement à son équipe
            boolean partnerCard = players[c.controller()].seatCount() > 1 && c.seat != players[c.controller()].activeSeat
                    && (c.zone() == ZoneType.HAND || c.zone() == ZoneType.EXTRA_DECK);
            if (partnerCard && (c.zone() == ZoneType.EXTRA_DECK || viewer != c.controller())) continue;
            if (partnerCard) {
                cards.add(new CardView(c.uid, c.data.art(), c.controller(), ZoneType.HAND, CardView.PARTNER_HAND, null, false, 0, 0));
                continue;
            }
            // Extra Deck : son propriétaire le voit ; les autres ne voient que les Pendules face recto
            if (c.zone() == ZoneType.EXTRA_DECK && c.owner != viewer && !c.isFaceUp()) continue;
            boolean ownSecret = viewer == c.controller()
                    && (c.zone() == ZoneType.HAND || c.zone().isOnField() || c.zone() == ZoneType.EXTRA_DECK);
            boolean visible = ownSecret || (c.isFaceUp() && c.zone() != ZoneType.HAND);
            boolean monster = c.zone() == ZoneType.MONSTER_ZONE;
            cards.add(new CardView(c.uid, visible ? c.data.art() : CardView.HIDDEN, c.controller(), c.zone(),
                    pileIndex(c), c.position(), c.isFaceUp(),
                    visible && monster ? c.currentAtk() : 0,
                    visible && monster ? c.currentDef() : 0));
        }
        List<String> chainView = chain.links().stream()
                .map(l -> l.number() + ":" + l.source().uid + ":" + l.effect().key()).toList();
        String phaseLabel = phase + (battleStep != null ? "/" + battleStep : "")
                + (damageTiming != null ? "/" + damageTiming : "");
        return new DuelView(viewer, turnNumber, turnPlayer, phaseLabel,
                List.of(players[0].lifePoints, players[1].lifePoints),
                List.of(players[0].hand.size(), players[1].hand.size()),
                List.of(players[0].deck.size(), players[1].deck.size()),
                List.of(players[0].extraDeck.size(), players[1].extraDeck.size()),
                cards, chainView, List.of(),
                players[0].seatCount() > 1 ? List.of(players[0].activeSeat, players[1].activeSeat) : List.of(),
                players[0].seatCount() > 1 ? List.of(players[0].seats[1 - players[0].activeSeat].hand.size(),
                        players[1].seats[1 - players[1].activeSeat].hand.size()) : List.of());
    }
}
