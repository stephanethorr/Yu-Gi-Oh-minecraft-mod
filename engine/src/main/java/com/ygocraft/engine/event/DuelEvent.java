package com.ygocraft.engine.event;

import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

/**
 * Ce qui s'est passé. Les événements ne contiennent que des {@code uid} : le mod les
 * convertit en paquets filtrés par observateur (un spectateur ne voit pas quelle carte est piochée).
 */
public sealed interface DuelEvent {
    record TurnStarted(int turn, int player) implements DuelEvent {}
    record PhaseChanged(Phase phase, BattleStep step, DamageStepTiming timing) implements DuelEvent {}
    record CardDrawn(int player, int uid) implements DuelEvent {}
    record CardMoved(int uid, ZoneType from, ZoneType to) implements DuelEvent {}
    record Summoned(int uid, int player, SummonType type) implements DuelEvent {}
    record MonsterSet(int uid, int player) implements DuelEvent {}
    record SpellTrapSet(int uid, int player) implements DuelEvent {}
    /** Changement de position ; {@code from} = position précédente (null si inconnue). */
    record PositionChanged(int uid, BattlePosition position, BattlePosition from) implements DuelEvent {
        public PositionChanged(int uid, BattlePosition position) { this(uid, position, null); }
    }
    record ChainLinkAdded(int number, int uid, String effectKey, int player) implements DuelEvent {}
    record ChainLinkResolved(int number, int uid, boolean fizzled) implements DuelEvent {}
    /** Fin d'une chaîne : nombre de maillons, et si plusieurs cartes de même nom y ont été activées. */
    record ChainResolved(int links, boolean repeatedName) implements DuelEvent {}
    record PriorityPassed(int player) implements DuelEvent {}
    record AttackDeclared(int attackerUid, int targetUid) implements DuelEvent {}
    /** Un effet a changé la cible de l'attaque en cours ({@code targetUid} < 0 : attaque directe) (Ghostrick Lantern). */
    record AttackRedirected(int attackerUid, int targetUid) implements DuelEvent {}
    /** Dommages de combat subis par {@code player}, infligés par le monstre {@code sourceUid} (-1 si inconnu). */
    record BattleDamage(int player, int amount, int sourceUid, int victimUid) implements DuelEvent {
        public BattleDamage(int player, int amount) { this(player, amount, -1, -1); }
        public BattleDamage(int player, int amount, int sourceUid) { this(player, amount, sourceUid, -1); }
    }
    record CardDestroyed(int uid, boolean byBattle) implements DuelEvent {}
    record LifePointsChanged(int player, int oldLp, int newLp) implements DuelEvent {}
    record DuelEnded(int winner, String reason) implements DuelEvent {}
    /** L'attaque n'a pas lieu (le nombre de monstres adverses a changé) : l'attaquant peut redéclarer. */
    record AttackReplay(int attackerUid) implements DuelEvent {}
    /** Attaque annulée ; {@code targetUid} -1 : attaque directe. */
    record AttackNegated(int attackerUid, int targetUid) implements DuelEvent {}
    /** Carte défaussée pour la limite de main (End Phase). */
    record CardDiscarded(int uid, int player) implements DuelEvent {}
    /** Un Matériel Xyz a été détaché (coût ou effet) du monstre {@code xyzUid} (Battlin' Boxer Lead Yoke). */
    record MaterialDetached(int xyzUid) implements DuelEvent {}
    /** Monstre Pendule activé comme Échelle (zone Pendule 0 ou 4). */
    record PendulumScaleActivated(int uid, int player, int zone) implements DuelEvent {}
    /** Pièce lancée par {@code player} : {@code heads} = Face. */
    record CoinTossed(int player, boolean heads) implements DuelEvent {}
    /** Activation du maillon {@code chainLink} annulée (Contre-Piège). */
    record ActivationNegated(int chainLink, int uid, int by, int activator) implements DuelEvent {
        public ActivationNegated(int chainLink, int uid, int by) { this(chainLink, uid, by, -1); }   // activator : joueur qui activait la CARTE, -1 = un effet ou inconnu
    }   // by : joueur dont l'effet annule, -1 sinon
    /** Invocation du monstre {@code uid} annulée. */
    record SummonNegated(int uid) implements DuelEvent {}
    /**
     * Carte montrée aux deux joueurs : ajoutée à la main depuis le Deck ou l'Extra Deck par un effet (recherche),
     * comme dans le vrai jeu. Seul événement qui porte un identifiant de carte : c'est une information publique.
     */
    record CardRevealed(int player, int uid, long cardId) implements DuelEvent {}
    /**
     * Carte envoyée de la main (défausse) ou du Deck au Cimetière par un effet contrôlé par {@code byPlayer}, ou détruite
     * sur le Terrain ({@code from} = sa zone) et envoyée au Cimetière par un tel effet.
     */
    /** Renvoyée du Terrain ou du Cimetière à la main ou au Deck par un effet ({@code controller} : avant le retour). */
    record ReturnedByEffect(int uid, ZoneType from, int controller, boolean faceUp, int byPlayer) implements DuelEvent {}
    record SentByEffect(int uid, ZoneType from, int byPlayer) implements DuelEvent {}
    /** « sent to the GY by a card effect » : détruite, défaussée, envoyée ou utilisée comme Matériel Fusion/Rituel par un effet (jamais un coût). */
    record GraveByCardEffect(int uid, ZoneType from) implements DuelEvent {}
    /** Le contrôle du monstre {@code uid} passe de {@code from} à {@code to}. */
    record ControlChanged(int uid, int from, int to) implements DuelEvent {}
    /** La Carte d'Équipement {@code equipUid} passe du monstre {@code fromUid} au monstre {@code toUid} (Tailor of the Fickle). */
    record EquipMoved(int equipUid, int fromUid, int toUid) implements DuelEvent {}
    /** La carte {@code equipUid} est équipée au monstre {@code monsterUid} (Morale Boost). */
    record Equipped(int equipUid, int monsterUid) implements DuelEvent {}
    /** Dommages d'EFFET (pas de combat, pas un paiement de LP) infligés à {@code player} par la carte {@code sourceUid}. */
    record EffectDamage(int player, int amount, int sourceUid) implements DuelEvent {}
    /** Le tour de {@code player} est sauté (ex. Gamble) : l'adversaire rejoue. */
    record TurnSkipped(int player) implements DuelEvent {}
    /** Dé à 6 faces lancé par un effet de {@code player}. */
    record DiceRolled(int player, int value) implements DuelEvent {}
    /** Déclaration faite à l'activation (Type, nom de carte…), publique : {@code optionKey} comme une option de choix. */
    record Declared(int player, String optionKey) implements DuelEvent {}
    /** Le Niveau du monstre face recto {@code uid} vient d'augmenter (Fortune Lady Earth) ; interne aux déclencheurs, jamais envoyé. */
    record LevelIncreased(int uid) implements DuelEvent {}
    /** Monstre de {@code player} Sacrifié comme coût d'activation de la carte {@code sourceUid} (Mecha Phantom Beast Harrliard) ; Jetons compris. */
    record TributedForCost(int uid, int player, int sourceUid) implements DuelEvent {}
    /** « Tributed by a card effect » (Nekroz) : Sacrifice d'un effet, Rituel compris ; jamais un coût ni une Invocation Sacrifice. */
    record TributedByEffect(int uid) implements DuelEvent {}
    /** Sacrifié, quelle qu'en soit la raison (Invocation, coût, effet, Rituel) : « If this card is Tributed ». */
    record Tributed(int uid) implements DuelEvent {}
}
