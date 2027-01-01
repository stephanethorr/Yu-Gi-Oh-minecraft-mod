package com.ygocraft.engine.effect;

import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelState;

import java.util.List;

/**
 * Seule porte d'entrée des scripts de cartes vers le duel. Toutes les mutations passent par
 * ici pour que le moteur émette les bons événements, applique les remplacements et
 * garde l'état cohérent. Un script ne doit jamais modifier {@link DuelState} directement.
 */
public interface EffectContext {
    /** Compteurs de Garde (Card Guard, affichés) et ceux d'entre eux qui remplacent une destruction. */
    String GUARD_COUNTER = "shown_guard", GUARD_SHIELD = "guard_shield";
    /** Compteur A des « Alien » : {@link #setCardCounter} ; le moteur applique lui-même la perte d'ATK / DEF au calcul des dommages. */
    String A_COUNTER = "shown_a_counter";
    String VENOM_COUNTER = "shown_venom";
    /** Compteur = 1 : la carte est bannie quand elle quitte le Terrain (Assault Revival). */
    String BANISH_ON_LEAVE = "banish_on_leave";
    /** Compteurs Glace (montrés aux joueurs). */
    String ICE_COUNTER = "shown_ice";

    DuelState state();
    CardInstance source();
    int controller();
    default int opponent() { return 1 - controller(); }

    /** Cibles choisies à l'activation (partie avant le « ; »). */
    List<CardInstance> targets();
    default CardInstance target(int i) { return targets().get(i); }

    /** Une activation de ce tour (même annulée ensuite). {@code card} : activation d'une carte Magie/Piège (pas l'effet d'une carte). */
    record Activation(int turn, int player, int uid, boolean card, com.ygocraft.engine.card.CardData data, boolean negated) {}

    /** Toutes les activations de ce tour, dans l'ordre, que la source ait été en jeu ou non (Naturia Spiderfang, Rosewhip). */
    List<Activation> activationsThisTurn();

    /** Une cible est-elle toujours valide à la résolution (encore au même endroit, face recto…) ? */
    boolean isStillValidTarget(CardInstance target);

    /** Événements qui viennent de se produire (pour les conditions des déclencheurs). */
    List<DuelEvent> recentEvents();

    /** Effet de stat statique/continu : ATK actuelle en tenant compte des effets continus. */
    int effectiveAtk(CardInstance c);
    /** {ATK, DEF} telles qu'elles seront au calcul des dommages (modifications « pendant le calcul » comprises). */
    int[] statsDuringCalculation(CardInstance c);
    int effectiveDef(CardInstance c);


    // ---- choix pendant la résolution ----

    /**
     * Demande à {@code player} de choisir entre {@code min} et {@code max} cartes parmi {@code candidates}.
     * La résolution est suspendue puis REJOUÉE depuis le début une fois la réponse connue : appeler select()
     * AVANT toute modification du duel (sinon IllegalStateException). Sans candidat : liste vide, sans question.
     * @param promptKey clé de traduction de la question (ex. {@code ygocraft.select.fusion_monster})
     */
    List<CardInstance> select(int player, String promptKey, List<CardInstance> candidates, int min, int max);

    /** Choix fait par le contrôleur de l'effet. */
    default List<CardInstance> select(String promptKey, List<CardInstance> candidates, int min, int max) {
        return select(controller(), promptKey, candidates, min, max);
    }

    /** Choix par le contrôleur parmi des cartes qu'il a le droit de VOIR (« Look at your opponent's hand… ») : montrées face recto. */
    List<CardInstance> selectRevealed(String promptKey, List<CardInstance> candidates, int min, int max);

    /** Même chose pour le joueur {@code player} (ex. Painful Choice : l'adversaire choisit parmi 5 cartes montrées). */
    List<CardInstance> selectRevealed(int player, String promptKey, List<CardInstance> candidates, int min, int max);
    // ---- actions ----
    /** Compteur posé sur un Xyz Invoqué par-dessus un autre ce tour-ci (valeur : le tour ; Constellar Ptolemy M7). */
    String XYZ_ON_TOP = "xyz_on_top";
    /** posé par le moteur sur un monstre Xyz Invoqué par Xyz (lu après son départ avec {@code previousCardCounter}). */
    String XYZ_SUMMONED = "xyz_summoned";
    /** Ce monstre a quitté sa Zone Monstre par un effet de l'adversaire du joueur de cet effet (Evilswarm Coppelia). */
    boolean removedByOpponentEffect(CardInstance c);
    boolean destroy(CardInstance c);
    /**
     * Détruit ces cartes en même temps (« destroy all cards … ») : une Union détruite avec son monstre ne peut pas être
     * détruite à sa place (EDOPro : un substitut ne fait pas partie du groupe détruit).
     */
    void destroyAll(List<CardInstance> cards);
    /** Même destruction simultanée, les cartes détruites étant bannies (« destroy …, and if you do, banish them »). */
    void destroyAndBanishAll(List<CardInstance> cards);
    void sendToGraveyard(CardInstance c);
    /** Détruit une carte de la main ou du Deck (ex. Chain Destruction) ; sur le Terrain, comme {@link #destroy}. */
    boolean destroyAnywhere(CardInstance c);
    /** DÉFAUSSE une carte de la main (≠ « envoyer de la main au Cimetière » : {@link #sendToGraveyard}). */
    void discard(CardInstance c);
    /** SACRIFIE une carte : ni une destruction, ni un effet qui l'affecte (les immunités ne s'appliquent pas). */
    void tribute(CardInstance c);
    /** Cette carte peut-elle être CIBLÉE par cet effet ? (un effet qui ne cible pas n'est jamais arrêté par cette règle) */
    boolean canBeTargeted(CardInstance c);
    void banish(CardInstance c);
    /** Bannit face verso (personne ne voit la carte). */
    void banishFaceDown(CardInstance c);
    /** La carte (là où elle est maintenant) revient dans la main de son propriétaire à la {@code n}-ième Standby Phase de {@code player}. */
    void returnToHandAtStandby(CardInstance c, int player, int n);
    /** Ce déplacement : un de vos monstres renvoyé du Terrain à la main par un effet de l'adversaire ? */
    boolean myMonsterReturnedByOpponent(DuelEvent.CardMoved e);
    /** Votre main reçoit cette carte jusqu'à la fin du tour ; si vous la jouez, vous subissez {@code damage} dommages. */
    void borrowToHand(CardInstance c, int damage);
    /** La carte passe pour de bon dans la main de {@code player} (Exchange) ; son propriétaire ne change pas. */
    void giveToHandOf(CardInstance c, int player);
    /** Met la carte dans le Deck de {@code player} (même s'il n'en est pas propriétaire), puis le mélange. */
    /** @return la carte dans le Deck (une nouvelle instance : uid changé), ou null si elle n'y est pas allée */
    CardInstance shuffleIntoDeckOf(CardInstance c, int player);
    /** Comme {@link #shuffleIntoDeckOf}, mais la carte est face recto dans le Deck (Parasite Paracide ; EDOPro : ReverseInDeck). */
    CardInstance shuffleFaceUpIntoDeckOf(CardInstance c, int player);
    /** Retourne face recto une carte du Deck, sans la déplacer : visible des deux joueurs jusqu'à ce qu'elle quitte le Deck (Grave Lure). */
    void turnFaceUpInDeck(CardInstance c);
    /** La carte source (un monstre) devient une Carte d'Équipement, dans VOTRE zone Magie/Piège, équipée à {@code holder}. */
    boolean equipSelfTo(CardInstance holder);
    /**
     * Magical Hats : les cartes du Deck deviennent des Monstres Normaux 0/0 face verso, {@code monster} est remis face
     * verso, et tous sont mélangés sur le Terrain. Les cartes du Deck sont détruites à la fin de la Battle Phase.
     */
    boolean hideAmong(CardInstance monster, List<CardInstance> fromDeck);
    /** Des monstres peuvent-ils être mis face verso en ce moment (pas de Light of Intervention) ? */
    boolean faceDownAllowed();
    /** {@link #changePosition} le retournerait-il face verso ? (à demander avant de modifier : « then you can … ») */
    boolean canBeTurnedFaceDown(CardInstance c);
    /** Vos monstres détruits au combat ce tour-ci et toujours dans votre Cimetière. */
    List<CardInstance> myMonstersDestroyedByBattleThisTurn();
    /** Le lot d'événements qui déclenche (condition, cibles et résolution d'un TRIGGER) : {@link #recentEvents} n'est à jour qu'ensuite. */
    List<com.ygocraft.engine.event.DuelEvent> triggerEvents();
    /** Monstres que vous contrôliez, détruits au combat ce tour-ci, où qu'ils soient maintenant (à lire seulement : Human-Wave Tactics). */
    List<CardInstance> battleLossesThisTurn();
    /** Monstres que {@code player} contrôlait, détruits au combat ce tour-ci, Jetons compris (Rhinotaurus). */
    int battleLossCount(int player);
    /**
     * Effet qui attend un événement jusqu'à la fin du tour {@code lastTurn}, sans chaîne et sans que la source reste sur le Terrain ;
     * {@code onEvent} renvoie true quand il a servi (Dora of Fate).
     */
    void watchEvents(int lastTurn, java.util.function.BiPredicate<EffectContext, com.ygocraft.engine.event.DuelEvent> onEvent);

    /**
     * Depuis un observateur ({@code onEvent}) : applique {@code r} sans chaîne, juste après l'action en cours. Contrairement à
     * l'observateur, {@code r} peut poser des questions, avant toute modification (Layard the Liberator).
     */
    void applyOutsideChain(EffectParts.Resolution r);
    /** Cette carte a-t-elle été envoyée à votre Cimetière par un effet de l'adversaire ce tour-ci (et y est-elle encore) ? */
    boolean sentToGraveyardByOpponentThisTurn(CardInstance c);
    /** Ce monstre n'est pas interdit d'attaque directe (Doble Passe). */
    boolean mayAttackDirectly(CardInstance c);
    /** La carte (si elle n'a pas bougé) revient dans la main de son propriétaire à la fin de ce tour. */
    void returnToHandAtEndOfTurn(CardInstance c);
    /** La carte (si elle est toujours au Cimetière) est Invoquée Spécialement à la Standby Phase du prochain tour de {@code player}. */
    void specialSummonAtNextStandby(CardInstance c, int player, BattlePosition position);
    /** D'où vient ce monstre quand il est arrivé sur le Terrain (null si inconnu, ou s'il a été remis face verso depuis). */
    com.ygocraft.engine.state.ZoneType arrivedFrom(CardInstance c);
    /** Le contrôleur de cet effet peut-il bannir des cartes des Cimetières (pas de Kycoo adverse) ? */
    boolean canBanishFromGraveyard();
    /** Même chose pour {@code player} (Dimension Jar : chaque joueur bannit). */
    boolean canBanishFromGraveyard(int player);
    /** {@link #canBeSpecialSummoned}, comme si {@code gone} avait déjà quitté le Terrain (De-Fusion). */
    boolean canBeSpecialSummonedWithout(CardInstance c, CardInstance gone);
    /** Ce monstre du Terrain y est-il arrivé par Invocation Spéciale ? */
    boolean wasSpecialSummoned(CardInstance c);
    /** Ce monstre (l'exemplaire présent) a-t-il été Invoqué par Pendule ? */
    boolean wasPendulumSummoned(CardInstance c);

    /** La Fusion a-t-elle été Invoquée avec un monstre Invoqué par Pendule qui était sur le Terrain ? */
    boolean fusedWithPendulumSummoned(CardInstance fusion);

    /** Les Matériels de la Fusion où qu'ils soient (aussi un Pendule parti face recto dans l'Extra Deck). */
    List<CardInstance> fusionMaterialsUsed(CardInstance fusion);
    /** Échelle Pendule actuelle. */
    int pendulumScale(CardInstance c);
    /** « … Pendulum Scale becomes N until the end of this turn » ({@code lostIfNegated} : perdu si ses effets sont annulés). */
    void setPendulumScaleThisTurn(CardInstance c, int scale, boolean lostIfNegated);
    /** « Increase / Reduce this card's Pendulum Scale by N » : permanent tant que la carte reste en Zone Pendule (perdu si annulée). */
    void shiftPendulumScale(CardInstance c, int delta);
    /** Genre d'Invocation de ce monstre (l'exemplaire présent) si elle a eu lieu ce tour-ci, sinon null. */
    com.ygocraft.engine.summon.SummonType summonTypeThisTurn(CardInstance c);
    /** Nombre de règles / effets qui permettent à ce monstre d'attaquer directement (Yosenju Kama 2). */
    int directAttackSources(CardInstance c);
    /** La dernière destruction par effet de la carte {@code uid} venait-elle de {@code by} (Hypnosister) ? */
    boolean destroyedByEffectOf(int uid, CardInstance by);
    int DESTROYER_MONSTER = 0, DESTROYER_SPELL = 1, DESTROYER_TRAP = 2;
    /** Nature de l'effet qui a détruit la carte {@code uid} en dernier (Graydle) ; -1 = aucun effet connu. */
    int destroyerKind(int uid);
    /** « You cannot draw cards by card effects for the rest of this turn » (Igknight Reload). */
    void lockEffectDrawsThisTurn();
    /** Ce joueur ne peut pas piocher par un effet en ce moment (EDOPro : {@code not IsPlayerCanDraw}). */
    boolean effectDrawsLocked(int player);
    /** Ce monstre a-t-il été Invoqué par sa propre procédure depuis la main (Gilasaurus) ? */
    boolean summonedByOwnProcedure(CardInstance c);
    /** Votre carte a-t-elle été détruite dans la zone Monstre par une carte de l'adversaire ce tour-ci (et est-elle au Cimetière) ? */
    boolean destroyedOnFieldByOpponentThisTurn(CardInstance c);
    /** Invoque une carte de votre Extra Deck en ignorant sa procédure (elle n'est pas « correctement Invoquée »). */
    boolean specialSummonFromExtra(CardInstance c, BattlePosition position);
    /** {@link #specialSummonFromExtra} est-il possible (interdictions et conditions d'Invocation de la carte) ? */
    boolean canBeSpecialSummonedFromExtra(CardInstance c);
    /** {@link #canBeSpecialSummoned} pour le joueur {@code player} (« each player Special Summons… »). */
    boolean canBeSpecialSummonedBy(CardInstance c, int player, com.ygocraft.engine.state.BattlePosition pos);
    /** La Battle Phase de ce tour reste-t-elle possible (pas le 1er tour, ni sautée ou interdite) ? */
    boolean canStillEnterBattlePhase();
    /** Ce monstre peut-il déjà attaquer directement par une règle ou un effet ? */
    boolean hasDirectAttack(CardInstance c);
    /** Nombre de cartes qui donnent cette restriction / capacité à {@code c} (Masked HERO Anki : une autre attaque directe ?). */
    int restrictionCount(CardInstance c, EffectParts.RestrictionKind kind);
    /** Cartes de votre Cimetière envoyées là comme Matériels d'une Invocation Fusion. */
    List<CardInstance> fusionMaterialsInGraveyard();
    /** Matériels de l'Invocation Fusion de ce monstre, si TOUS sont dans votre Cimetière (sinon liste vide). */
    List<CardInstance> fusionMaterialsOf(CardInstance fusion);
    /** Prend le contrôle de {@code monster} tant que la carte source est sur le Terrain. */
    boolean takeControlWhileOnField(CardInstance monster);
    /** Contrôle tant que {@code card} (une Carte d'Équipement qui n'est pas la source) reste sur le Terrain (Zekt Conversion). */
    boolean takeControlBoundTo(CardInstance monster, CardInstance card);

    /** Rend tout de suite le monstre pris par {@code card} avec {@link #takeControlWhileOnField} (Mark of the Rose). */
    void releaseControlOf(CardInstance card);
    /** Équipe {@code card} (depuis n'importe quelle zone, sans être une Magie d'Équipement) et fait changer {@code monster} de camp tant qu'elle reste là (The Mask of Remnants). */
    boolean equipSwitchingControl(CardInstance card, CardInstance monster);
    /** Prend le contrôle de {@code monster} tant que la carte source est face recto sur le Terrain (Charmers). */
    boolean takeControlWhileFaceUp(CardInstance monster);
    /** Les Sacrifices sont-ils possibles (pas de Mask of Restrict) ? */
    boolean tributesAllowed();
    /** Ce monstre peut-il être Sacrifié par un coût ou un effet (Mask of Restrict, Archfiend's Roar) ? */
    boolean canBeTributed(CardInstance c);
    /** Envoyée au Cimetière, cette carte y arriverait-elle (et non au Banni : Macro Cosmos, Dimensional Fissure) ? */
    boolean canReachGraveyard(CardInstance c);
    /** Annule l'attaque en cours. @return false s'il n'y en a plus */
    boolean negateAttack();
    /** Nombre de fois que {@code player} a subi des dommages de combat ce tour-ci (Don Thousand's Throne). */
    int battleDamageTimesThisTurn(int player);
    /** « This card can attack again in a row » : perdu si un autre monstre attaque entre-temps. */
    void attackAgainInARow(CardInstance c);
    /** L'attaque en cours de ce monstre s'arrête sans être « annulée » : il « ne peut pas attaquer » (Vain Betrayer). */
    void stopAttackOf(CardInstance attacker);

    /** Monstre dont la dernière attaque de cette Battle Phase a été annulée (null sinon ; oublié à l'attaque suivante). */
    CardInstance negatedAttacker();
    /** Cible de cette attaque annulée, si c'était un monstre toujours là (Counterforce) ; null sinon. */
    CardInstance negatedAttackTarget();

    /** Zones Monstre principales libres juste à côté de ce monstre (même contrôleur). */
    List<Integer> adjacentFreeZones(CardInstance monster);

    /** « Move to an adjacent unoccupied Monster Card Zone » : le contrôleur de l'effet choisit le côté s'il y en a deux. */
    boolean moveToAdjacentZone(CardInstance monster);

    /** « Remove all counters from the field » : Compteurs A, de magie et compteurs de carte affichés. */
    void removeAllCounters();

    /** Une chaîne de 2 maillons ou plus a eu lieu pendant la Main Phase 1 de ce tour (Combo Fighter). */
    boolean chainedInMainPhase1();

    /** Cette carte bannie l'a été par un effet de l'adversaire de son propriétaire (Dimensional Inversion). */
    boolean banishedByOpponent(CardInstance c);

    /** Cyber Shadow Gardna : ce Piège-Monstre est Posé à nouveau dans la Zone Magie/Piège. */
    boolean returnTrapMonsterToSet(CardInstance c);
    /** Attaques directes déclarées pendant cette Battle Phase, dans l'ordre (null = l'attaquant a quitté le Terrain). */
    List<CardInstance> directAttackersThisBattlePhase();
    /** Un autre monstre que {@code c} a déclaré une attaque pendant ce tour (même s'il est parti depuis). */
    boolean anotherMonsterAttackedThisTurn(CardInstance c);

    /** « it is unaffected by other Spell/Trap effects » jusqu'à la fin du tour (la carte source continue de l'affecter). */
    void unaffectedByOtherSpellTrapsThisTurn(CardInstance c);

    /** Un AUTRE monstre a-t-il déjà attaqué pendant cette Battle Phase ? */
    boolean anotherMonsterAttackedThisBattlePhase(CardInstance c);
    /** Ce monstre a-t-il été Invoqué ce tour-ci (n'importe quelle Invocation, pas une Pose) ? */
    boolean summonedThisTurn(CardInstance c);
    /** Invoqué Normalement (Sacrifice compris) ou Spécialement ce tour-ci ; une Invocation Flip ne compte pas (Cloudcastle). */
    boolean normalOrSpecialSummonedThisTurn(CardInstance c);
    /** Attribut actuel du monstre (Scroll of Bewitchment compris). */
    com.ygocraft.engine.card.Attribute attribute(CardInstance c);
    /** « Also treated as … » compris (Elemental Mistress Doriado) : à utiliser pour tout test d'Attribut, jamais {@code attribute(c) ==}. */
    boolean hasAttribute(CardInstance c, com.ygocraft.engine.card.Attribute a);
    /** « becomes that Attribute » : cette carte seulement, jusqu'à la fin du tour ou tant qu'elle reste face recto. */
    void changeAttribute(CardInstance c, com.ygocraft.engine.card.Attribute a, boolean thisTurnOnly);
    /** Nombre de Matériels de cet Attribut utilisés pour son Invocation Synchro (Graydle Dragon). */
    int synchroMaterialAttributes(CardInstance synchro, com.ygocraft.engine.card.Attribute a);
    /** Attributs d'origine différents parmi les Matériels de ce Type utilisés pour son Invocation Synchro (Baxia). */
    int synchroMaterialAttributeCount(CardInstance synchro, com.ygocraft.engine.card.MonsterRace race);

    /** Un Matériel non-Syntoniseur de l'Invocation Synchro de ce monstre avait cet Attribut (Genex Ally Triarm). */
    boolean synchroUsedAttribute(CardInstance synchro, com.ygocraft.engine.card.Attribute a);
    /** Cartes bannies par la procédure d'Invocation de ce monstre, encore bannies, avec leur position d'avant (D.D. Sprite). */
    java.util.Map<CardInstance, BattlePosition> banishedCardsForSummon(CardInstance c);
    /** La carte source retient cet Attribut, visible par les deux joueurs (voir BECOMES_DECLARED_ATTRIBUTE). */
    void declareAttribute(com.ygocraft.engine.card.Attribute attribute);
    /** Lance un dé à 6 faces (résultat montré aux deux joueurs). Aucun choix ne doit suivre. */
    int rollDie();
    /** Place une Magie/un Piège de la main ou du Deck, face recto, dans votre zone Magie/Piège (ce n'est pas une activation). */
    boolean placeFaceUp(CardInstance c);
    /** Ce monstre attaque à la place de l'attaquant actuel (mis en Attaque si besoin). */
    boolean replaceAttacker(CardInstance c);
    /** À la fin de ce combat : l'attaquant est détruit si son ATK est inférieure à la DEF du monstre attaqué en Défense. */
    void destroyWeakerAttackerAfterBattle();
    /** Invoque Spécialement un Jeton (seule une interdiction générale d'Invoquer l'empêche). */
    boolean specialSummonToken(com.ygocraft.engine.card.CardData token, int player, BattlePosition position);
    /** Embodiment of Apophis : ce Piège face recto est Invoqué Spécialement comme ce monstre et reste aussi un Piège. */
    boolean specialSummonAsTrapMonster(com.ygocraft.engine.card.MonsterData as, BattlePosition position);
    /** Cette carte, depuis le Cimetière, Invoquée comme ce Monstre Normal, sans rester un Piège (Shadow Veil). */
    boolean specialSummonAsNormalMonster(com.ygocraft.engine.card.MonsterData as, BattlePosition position);
    /** Comme {@link #fusionSummon}, mais les Matériels sont bannis (Fusion Gate). */
    boolean fusionSummonBanishing(CardInstance fusion, List<CardInstance> materials);
    /** Miracle Fusion, Dragon's Mirror : Matériels bannis depuis votre Terrain ou votre Cimetière (pas la main). */
    boolean fusionSummonBanishingFromFieldOrGraveyard(CardInstance fusion, List<CardInstance> materials);
    /**
     * Bait Doll : si ce Piège Posé pourrait s'activer maintenant (condition, coût, cibles ; même Posé ce tour-ci), son
     * contrôleur choisit cibles et coût, il passe face recto et son effet se résout juste après ce maillon, sans chaîne.
     * Faux (rien n'est fait) si le moment n'est pas le bon.
     */
    boolean forceActivation(CardInstance trap);
    /** Spirit Elimination : ce tour-ci, vos monstres du Terrain sont bannis à la place de ceux de votre Cimetière (coûts, procédures). */
    void substituteBanishedMonstersThisTurn();
    /** Spirit Elimination s'applique-t-il à {@code player} ce tour-ci (ses monstres du Terrain remplacent ceux de son Cimetière) ? */
    boolean fieldReplacesGraveyard(int player);
    /** Monstres que vous pouvez bannir « depuis votre Cimetière » (ou leurs substituts, voir Spirit Elimination). */
    List<CardInstance> banishableGraveyardMonsters(com.ygocraft.engine.effect.EffectParts.CardFilter filter);
    /** Type actuel du monstre (effets comme DNA Surgery compris). */
    com.ygocraft.engine.card.MonsterRace race(CardInstance c);
    /** La carte source retient ce Type, visible par les deux joueurs ; avec BECOMES_DECLARED_TYPE, le dernier déclaré l'emporte. */
    void declareType(com.ygocraft.engine.card.MonsterRace race);
    /** Type déclaré par cette carte, ou null. */
    com.ygocraft.engine.card.MonsterRace declaredType(CardInstance c);
    /** Toutes les cartes dont le nom peut être déclaré. */
    List<com.ygocraft.engine.card.CardData> allCardNames();
    /** Ce monstre a-t-il attaqué (ou attaque-t-il) pendant que {@code card} était face recto ? */
    boolean attackedWhileFaceUp(CardInstance monster, CardInstance card);
    /** Zones Monstre principales libres et utilisables : 0-4 = joueur 0, 5-9 = joueur 1. */
    List<Integer> freeMonsterZoneCodes();

    /** Zones Magie/Piège libres et utilisables : code 10 + 5 × joueur + zone, à passer à {@link #blockMonsterZones}. */
    List<Integer> unusedSpellTrapZoneCodes();

    /** Rend ces zones inutilisables tant que {@code card} reste là où elle est (face recto et non annulée sur le Terrain). */
    void blockMonsterZones(CardInstance card, List<Integer> codes);

    /** Rend ces zones inutilisables tant que {@code while_} reste vraie ; une fois fausse, le blocage disparaît pour de bon. */
    void blockMonsterZonesWhile(CardInstance card, List<Integer> codes, java.util.function.Predicate<com.ygocraft.engine.state.DuelState> while_);
    /**
     * Bannit un monstre jusqu'à la prochaine Standby Phase de {@code player} : il revient dans SA zone, inutilisable
     * en attendant, dans la même position (ce n'est pas une Invocation).
     */
    void banishUntilNextStandby(CardInstance c, int player);
    /** « banish … until your opponent's n-th End Phase » (U.A. Penalty Box) : revient dans la n-ième End Phase de l'adversaire. */
    void banishUntilOpponentEndPhase(CardInstance c, int endPhases);
    /** Comme {@link #banishUntilNextStandby}, sans réserver la zone : libre pour un autre monstre, retour dans une zone libre (Vivid Knight). */
    void banishUntilNextStandbyFreeingZone(CardInstance c, int player);
    /** Cette pioche vient d'un effet (pas de la pioche normale de la Draw Phase). */
    boolean drawnByEffect(DuelEvent.CardDrawn e);
    /** Nombre de cartes que {@code player} a piochées par un effet pendant ce tour (Greed). */
    int cardsDrawnByEffectThisTurn(int player);
    /** Carte dont l'effet (maillon en résolution) a envoyé {@code c} du Terrain à ce Cimetière, sinon null (Malice Doll of Demise). */
    com.ygocraft.engine.card.CardData sentToGraveyardBy(CardInstance c);
    /** Carte dont le COÛT d'activation a envoyé {@code c} au Cimetière (Atlantes : « sent to the GY to activate »), ou null. */
    com.ygocraft.engine.card.CardData sentAsCostBy(CardInstance c);
    /** {@code c} a été envoyée à ce Cimetière ce tour comme coût d'activation d'un effet de monstre (High Tide on Fire Island). */
    boolean sentForMonsterEffectThisTurn(CardInstance c);
    /** Comme {@link #sentToGraveyardBy}, pour une carte envoyée depuis la main (Pinecono). */
    com.ygocraft.engine.card.CardData sentFromHandBy(CardInstance c);
    /** Ce monstre a été Invoqué Normalement (Sacrifice compris) ou par Flip ce tour-ci. */
    boolean normalOrFlipSummonedThisTurn(CardInstance c);
    /** Début de la Main Phase 1 : aucune action n'y a encore été faite. */
    boolean atStartOfMainPhase1();
    /** Aucun joueur ne peut activer (jouer) ni Poser de Magie/Piège jusqu'au prochain tour de {@code player}. */
    void lockSpellTrapsUntilNextTurnOf(int player);
    /** L'attaque en cours peut-elle viser {@code newTarget} à la place ? */
    boolean canRetargetAttack(CardInstance newTarget);
    /** L'attaque en cours vise désormais {@code newTarget}. @return false si ce n'est pas une cible correcte */
    boolean retargetAttack(CardInstance newTarget);
    /** « …and perform damage calculation » : plus de fenêtre de Damage Step avant le calcul de cette attaque. */
    void proceedToDamageCalculation();

    /** L'attaquant attaque à la place un monstre de son propre camp (Ancient Lamp) ; la carte visée face verso est retournée. */
    boolean retargetAttackToOwn(CardInstance newTarget);
    /** Plus d'activation pendant le Damage Step de cette attaque, et une cible du même camp est menée jusqu'au combat. */
    void sealAttack();
    /** L'attaque en cours devient une attaque directe (Astral Barrier). @return false hors attaque sur un monstre */
    boolean makeAttackDirect();
    void returnToHand(CardInstance c);

    /** Carte dont l'effet a ajouté {@code c} (toujours en main) depuis le Deck, sinon null (R-Genex Oracle). */
    com.ygocraft.engine.card.CardData addedToHandBy(CardInstance c);

    /** Montre une carte aux deux joueurs (information publique : événement {@code CardRevealed}). */
    void reveal(CardInstance c);

    /**
     * « Excavate the top N cards of your Deck » : les montre aux deux joueurs et les rend, dessus d'abord ; elles restent dans le
     * Deck. Appeler AVANT toute mutation mais APRÈS les {@code select()} (montrer est une modification du duel).
     */
    default List<CardInstance> excavate(int player, int n) {
        List<CardInstance> top = state().player(player).deck().stream().limit(n).toList();
        top.forEach(this::reveal);
        markExcavated(top);
        return top;
    }

    /**
     * « Excavate cards from the top of your Deck until you excavate a card that {@code stop} accepts » : les cartes excavées, la
     * dernière étant celle qui convient. Sans carte qui convienne : tout le Deck est montré et la liste est vide.
     */
    default List<CardInstance> excavateUntil(int player, java.util.function.Predicate<CardInstance> stop) {
        List<CardInstance> deck = state().player(player).deck();
        int hit = 0;
        while (hit < deck.size() && !stop.test(deck.get(hit))) hit++;
        if (hit == deck.size()) { deck.forEach(this::reveal); return List.of(); }
        return excavate(player, hit + 1);
    }
    void draw(int player, int count);
    /** Appelé par {@link #excavate}. */
    void markExcavated(List<CardInstance> cards);
    /** « neither player can Synchro or Xyz Summon » jusqu'à la fin du tour {@code lastTurn}. */
    void blockSynchroAndXyzSummons(int lastTurn);
    /** Monstre Invoqué par Rituel ou Fusion, encore sur le Terrain. */
    boolean wasRitualOrFusionSummoned(CardInstance c);
    /** « excavated from the Deck and sent to the Graveyard by a card effect » (Sylvan) : vrai tant qu'elle reste dans ce Cimetière. */
    boolean excavatedAndSent(CardInstance c);
    void inflictDamage(int player, int amount);
    void gainLifePoints(int player, int amount);
    boolean specialSummon(CardInstance c, int controller, BattlePosition position);

    /**
     * Pose d'avance les questions de l'Invocation Spéciale de {@code c} par {@code controller} (Tyrant Dragon : le Dragon à
     * Sacrifier), pour un effet qui modifie le duel avant d'Invoquer (The Creator). À appeler avant toute modification.
     */
    void prepareSpecialSummon(CardInstance c, int controller);
    void changePosition(CardInstance c, BattlePosition position);

    /** Catégories de cartes dont les effets peuvent être annulés « pendant ce tour ». */
    enum NegatedCategory { CONTINUOUS_SPELLS, CONTINUOUS_TRAPS, FIELD_SPELLS, EQUIP_CARDS }

    /** Annule les effets de toutes les cartes de cette catégorie sur le Terrain pendant ce tour (Mystic Probe, Metal Detector…). */
    void negateThisTurn(NegatedCategory category);

    /** Monstres que {@code killer} a détruits au combat ce tour-ci et qui sont (encore) au Cimetière (Vampire Baby, Sword Hunter). */
    List<CardInstance> destroyedByBattleThisTurn(CardInstance killer);
    /** Le monstre qui a détruit {@code victim} au combat ce tour (même si la victime est partie ailleurs qu'au Cimetière : Pendule), sinon null. */
    CardInstance battleDestroyerOf(CardInstance victim);
    /** Après le calcul des dommages : le monstre adverse que {@code killer} détruit, encore sur le Terrain (sinon null). */
    CardInstance doomedVictimOf(CardInstance killer);
    /** Ce monstre détruit au combat sera mélangé dans le Deck au lieu d'aller au Cimetière (Evigishki Merrowgeist). */
    void shuffleDoomedIntoDeck(CardInstance victim);

    /** Le joueur saute sa prochaine {@code phase} (DRAW : Time Seal ; STANDBY : Solomon's Lawbook). */
    void skipNextPhase(int player, com.ygocraft.engine.phase.Phase phase);
    /** Il n'y a pas de Battle Phase pendant CE tour (Thunder of Ruler) ; une Battle Phase à sauter reste à sauter. */
    void noBattlePhaseThisTurn();

    /** Ce tour, si vous Sacrifiez un monstre, vous devez Sacrifier ce monstre adverse comme si vous le contrôliez (Soul Exchange). */
    void borrowForTribute(CardInstance c);
    /** Monstre adverse à Sacrifier d'abord ce tour (Soul Exchange), sinon null. */
    CardInstance borrowedTribute();
    /** Évalue {@code s} en comptant {@link #borrowedTribute()} parmi vos monstres. */
    <T> T countingBorrowedTribute(java.util.function.Supplier<T> s);

    /** « You can conduct 2 Normal Summons/Sets this turn » (Double Summon) : non cumulable. */
    void allowSecondNormalSummon();
    /** Vos Gemini face recto que vous pourriez Invoquer Normalement une 2e fois par un effet. */
    List<CardInstance> geminiSummonableNow();
    /** 2e Invocation Normale d'un Gemini par un effet (hors de la limite d'une par tour). */
    void summonGemini(CardInstance c);
    /** Le Gemini devient un Monstre à Effet sans être Invoqué (Blazewing Butterfly). */
    void unlockGemini(CardInstance c);

    /** Monstres de votre main que vous pourriez Invoquer Normalement ou Poser maintenant, sans compter la limite d'un par tour. */
    /** « You can conduct up to N Normal Summons/Sets this turn » (Chain Summoning) : N au total pour ce tour. */
    void allowNormalSummonsThisTurn(int total);

    /** Chain Material actif pour le contrôleur : Matériels aussi du Deck et du Cimetière (bannis), Fusion détruite en End Phase. */
    boolean chainMaterial();

    /** Cybernetic Fusion Support actif : la prochaine Fusion Machine peut bannir main / Terrain / Cimetière. */
    boolean machineFusionSupport();

    void consumeMachineFusionSupport();

    /** Toutes les cartes encore suivies qui ont servi de Matériels à ce Synchro, où qu'elles soient. */
    List<CardInstance> synchroMaterialCards(CardInstance synchro);

    /** Invocation Fusion avec des Matériels de l'un ou l'autre Terrain (Super Polymerization). */
    boolean fusionSummonFromEitherField(CardInstance fusion, List<CardInstance> materials);

    List<CardInstance> normalSummonableNow();
    /** « Immediately after this effect resolves, Normal Summon/Set 1 monster » : choix (monstre, face, Sacrifices) puis Invocation ; à appeler avant toute mutation. */
    default boolean normalSummonNow() { return normalSummonNow(c -> true); }
    /** Comme {@link #normalSummonNow()}, parmi les monstres de la main acceptés par {@code which} (Gemini Summoner). */
    default boolean normalSummonNow(java.util.function.Predicate<CardInstance> which) { return normalSummonNow(which, true); }
    /** {@code maySet} faux : « You can Normal Summon » sans « /Set » (Pahunder). */
    boolean normalSummonNow(java.util.function.Predicate<CardInstance> which, boolean maySet);
    /** Monstres de votre main qui demandent {@code tributes} Sacrifices et que vous pourriez Invoquer / Poser maintenant sans Sacrifice. */
    List<CardInstance> normalSummonableWithoutTributes(int tributes);
    /** Choix parmi {@link #normalSummonableWithoutTributes} puis Invocation / Pose Normale du tour ; à appeler avant toute mutation (Mausoleum of the Emperor). */
    boolean normalSummonWithoutTributes(int tributes);

    /** Jusqu'à la End Phase, {@code c} prend le nom et les effets d'origine de {@code of} (Neo-Spacian Dark Panther). */
    void copyUntilEndPhase(CardInstance c, CardInstance of);
    /** Même chose jusqu'à la End Phase du tour {@code lastTurn} ; les effets « keep_… » de la carte restent (CXyz Barian Hope). */
    void copyUntil(CardInstance c, CardInstance of, int lastTurn);

    /** {ATK, DEF} du combattant {@code uid} au dernier calcul des dommages (même s'il a quitté le Terrain), sinon null. */
    int[] battleStats(int uid);

    /** « until the End Phase it also gains that card's effects » : s'ajoutent aux siens (nom et stats inchangés). */
    void gainEffectsThisTurn(CardInstance c, long cardId);

    /** « its effects are negated during that Battle Phase » (Double Tool C&D). */
    void negateEffectsThisBattlePhase(CardInstance c);

    /** Date l'activation d'une carte qui fixe la limite de main (Infinite Cards / Finite Cards : la dernière l'emporte). */
    default void stampHandRule() {}

    /**
     * « Special Summon 1 monster from your Extra Deck » hors de sa méthode (Cattle Call) : l'Invocation correcte préalable
     * n'est pas exigée (elle ne vaut que pour le Cimetière et le bannissement), les « Must be … Summoned » restent.
     */
    default boolean canBeSpecialSummonedFromExtraDeck(CardInstance c) { return false; }

    default boolean specialSummonFromExtraDeck(CardInstance c, int controller, com.ygocraft.engine.state.BattlePosition position) { return false; }

    /** « its effects are negated » : tant que ce monstre reste sur le Terrain. */
    void negateEffects(CardInstance c);

    /** Le joueur saute son prochain tour (Gamble) : l'adversaire joue deux tours de suite. */
    void skipNextTurn(int player);

    /** Pose face verso une Magie/un Piège de la main (ex. Dust Tornado) ou du Deck (Ancient Gear Drill). @return false si aucune zone libre */
    boolean setFromHand(CardInstance c);
    /** La même Pose sur le Terrain de {@code player} (Battlin' Boxer Cheat Commissioner : la Magie de l'adversaire). */
    boolean setFromHandOnto(CardInstance c, int player);
    /** « Place … in your Pendulum Zone » (depuis le Deck, l'Extra Deck ou le Cimetière). @return false si aucune zone Pendule libre */
    boolean placeInPendulumZone(CardInstance c);
    /** Monstre Toon : capacité Toon, ou traité comme tel (Comic Hand). */
    boolean isToon(CardInstance c);

    /** Change la position SANS activer l'effet FLIP d'un monstre retourné (« Flip Effects are not activated »). */
    void flipWithoutEffect(CardInstance c, BattlePosition position);
    void modifyStats(CardInstance c, int atk, int def);
    /** « This card gains (or loses) N ATK » par son propre effet : perdu pour de bon si ses effets sont annulés (RESET_DISABLE d'EDOPro). */
    void modifyOwnAtk(int atk);
    void equip(CardInstance equipCard, CardInstance monster, int atkBonus, int defBonus);

    // ---- invocations « procédurales » (règles générales : summon.MaterialRules ; restrictions de la carte : le script) ----

    /**
     * Invocation Fusion de {@code fusion} (dans l'Extra Deck du contrôleur) avec {@code materials} (main ou terrain
     * du contrôleur), qui sont envoyés au Cimetière. Rien n'est modifié si c'est illégal.
     * @return true si le monstre a été Invoqué
     */
    boolean fusionSummon(CardInstance fusion, List<CardInstance> materials);
    /** {@code c} est-il insensible à l'effet de la carte source (un tel monstre ne peut pas être emprunté comme Matériel) ? */
    boolean unaffectedByThisEffect(CardInstance c);
    /** Matériels permis en plus de la main et du Terrain pour les Invocations Fusion de cet effet (Deck, monstre adverse). */
    /** {@link #fusionSummon} sans demander de Matériels en plus aux Fusions « 1+ » : le script les a déjà tous choisis. */
    boolean fusionSummonExact(CardInstance fusion, List<CardInstance> materials);
    /** {@link #fusionSummonBanishing} avec exactement ces Matériels (Chain Material choisi). */
    boolean fusionSummonBanishingExact(CardInstance fusion, List<CardInstance> materials);
    void lendFusionMaterials(java.util.Collection<CardInstance> lent);
    /** {@link #canBeSpecialSummonedFromExtra} pour une Invocation Fusion (« Must first be Fusion Summoned » permis). */
    boolean canBeFusionSummoned(CardInstance c);
    /** « You can only control 1 … » : vous en contrôlez déjà un exemplaire face recto. */
    boolean controlsUniqueCopy(CardInstance c);
    /** Invocation Fusion avec des Matériels {@code sent} déjà envoyés au Cimetière par un effet (Future Fusion). */
    /** « Special Summoned with "Dark Fusion" » : matériels (Terrain, main, ou Cimetière si bannis) envoyés vers {@code materialsTo}. */
    boolean darkFusionSummon(CardInstance fusion, List<CardInstance> materials, com.ygocraft.engine.state.ZoneType materialsTo);

    boolean fusionSummonWithSent(CardInstance fusion, List<CardInstance> sent);
    /** Nombre de Matériels de l'Invocation Fusion de ce monstre, 0 s'il n'a pas été Invoqué par Fusion (Chimeratech Overdragon). */
    int fusionMaterialCount(CardInstance fusion);

    /**
     * Invocation Rituelle de {@code ritual} (dans la main du contrôleur) en sacrifiant {@code tributes} (main ou terrain),
     * dont le total des Niveaux doit être au moins (ou exactement, si {@code exactLevels}) son Niveau.
     */
    /** {@code tribute} peut-il payer seul tout le Rituel de {@code ritual} (Ritual Raven) ? */
    /** Le Monstre Rituel accepte-t-il d'être Invoqué par la carte source (« only … with "Ritual of Destruction" ») ? */
    boolean ritualAllowed(CardInstance ritual);
    boolean ritualAlone(CardInstance tribute, CardInstance ritual);
    boolean ritualSummon(CardInstance ritual, List<CardInstance> tributes, boolean exactLevels);
    /** Invocation Rituelle depuis la main sans Sacrifice : le prix est payé par la carte (Gishki Photomirror). */
    boolean ritualSummonWithoutTributes(CardInstance ritual);
    /**
     * Rituel(s) depuis la main ou le Cimetière, Invoqués ensemble ; {@code materials} : main/Terrain Sacrifiés, Cimetière bannis,
     * Extra Deck envoyés au Cimetière. Les Niveaux sont vérifiés par le script (Nekroz).
     */
    boolean ritualSummonAll(List<CardInstance> rituals, List<CardInstance> materials);
    /** Rituel dont les Sacrifices sont des monstres face recto de l'un ou l'autre Terrain, Niveaux exacts (Forbidden Arts of the Gishki). */
    boolean ritualSummonFromEitherField(CardInstance ritual, List<CardInstance> tributes);

    /** Nombre d'unités de matériel attachées à un monstre Xyz. */
    int overlayCount(CardInstance xyz);

    /** Détache {@code count} unités de matériel (vers le Cimetière), typiquement comme coût. @return false si impossible. */
    boolean detachMaterials(CardInstance xyz, int count);
    /** Attache {@code card} à ce monstre Xyz comme Matériel (Xyz Reborn). */
    boolean attachMaterial(CardInstance card, CardInstance xyz);
    /** Détache ce Matériel précis (carte en {@code OVERLAY}) : il va au Cimetière de son propriétaire. */
    void detachMaterial(CardInstance unit);
    /** Déplace un Matériel Xyz sous un autre monstre Xyz (Overlay Eater). */
    boolean moveMaterial(CardInstance xyz, CardInstance unit);

    /**
     * Cette carte reste sur le Terrain après sa résolution (Magie Normale « reste pendant N tours », ex. Swords of
     * Revealing Light) et est envoyée au Cimetière à la fin du {@code opponentTurns}-ième tour adverse.
     */
    void keepOnFieldForOpponentTurns(CardInstance card, int opponentTurns);

    /** La carte reste sur le Terrain jusqu'à ce que son propre script la retire (Different Dimension Capsule) ;
     *  {@code shownCount} = compteur affiché au joueur (ex. Standby Phases restantes). */
    void keepOnFieldWithCount(CardInstance card, int shownCount);

    /** « This card's name becomes "X" until the End Phase » (Elemental HERO Prisma) : perdu s'il quitte la zone Monstre ou est retourné face verso. */
    void renameThisTurn(CardInstance c, String name);

    /** Ce maillon est un effet déclenché par une Invocation Normale (ou Sacrifice) : By Order of the Emperor. */
    boolean activatedOnNormalSummon(com.ygocraft.engine.chain.ChainLink link);

    // ---- actions ajoutées pour Metal Raiders (lot B) ----

    /** Le joueur défausse {@code count} carte(s) au hasard de sa main. */
    void discardRandom(int player, int count);

    /** Mélange le deck du joueur. */
    void shuffleDeck(int player);
    /** Échange le Cimetière et le Deck de ce joueur puis mélange (Exchange of the Spirit) ; rien n'est « envoyé ». */
    void swapDeckAndGraveyard(int player);

    /** Place une carte en dessous du deck de son propriétaire. */
    void sendToDeckBottom(CardInstance c);

    /** Met fin à la Battle Phase en cours (le joueur du tour passe en Main Phase 2). */
    void endBattlePhase();

    /** « Vous ne pouvez plus activer de cartes ni d'effets de ce nom pour le reste du tour. » */
    void lockCardName(int player, String cardName);
    /** Comme {@link #lockCardName}, « for the rest of this Duel ». */
    void lockCardNameForDuel(int player, String cardName);
    /** « Neither player can activate cards with that name, or their effects, for the rest of this Duel, except that target ». */
    void lockCardNameForDuelExcept(String cardName, CardInstance except);
    /** Noms proposés (« card:id ») par le maillon s'il a été activé en déclarant exactement 1 nom de carte ; vide sinon. */
    List<String> declaredCardNameOptions(com.ygocraft.engine.chain.ChainLink link);
    /** Remplace le nom déclaré par ce maillon (index dans {@link #declaredCardNameOptions}). */
    void redeclareCardName(com.ygocraft.engine.chain.ChainLink link, int option);
    /** Ce joueur a-t-il Invoqué Spécialement depuis son Deck ou son Extra Deck ce tour ? */
    boolean specialSummonedFromDeckThisTurn(int player);
    /** Une interdiction d'Invocation Spéciale posée sur ce joueur vise-t-elle cette carte (sans juger ses conditions propres) ? */
    boolean summonRestricted(CardInstance c);

    // ---- actions ajoutées pour Metal Raiders (lot C) ----

    /** Payer des LP (coût : ce ne sont pas des dommages). */
    void payLifePoints(int amount);
    /** « Halve » les LP du joueur (ni dommages ni coût). */
    void halveLifePoints(int player);
    /** Fait payer {@code amount} LP à ce joueur (Battle-Scarred : l'adversaire paie aussi). */
    void payLifePointsOf(int player, int amount);

    /** La carte de cet effet est dispensée de ses coûts en LP / défausse pour s'activer ({@code ACTIVATION_COSTS_WAIVED}). */
    boolean activationCostsWaived();

    /** Une carte prise au hasard dans {@code cards} (« your opponent randomly picks 1 ») ; null si la liste est vide. */
    CardInstance randomOf(List<CardInstance> cards);

    /** Lancer une pièce : true = Face. (Second Coin Toss peut faire relancer.) */
    boolean tossCoin();

    /** Lancer {@code n} pièces en une fois (Barrel Dragon) : Second Coin Toss fait alors relancer toutes les pièces. */
    List<Boolean> tossCoins(int n);

    /**
     * Tirage aléatoire dans [0, bound) qui ne modifie pas le duel et reste identique quand la résolution est rejouée
     * (ex. Delinquent Duo : la carte défaussée au hasard est tirée AVANT le choix de l'adversaire).
     */
    int randomIndex(int bound);

    /** Monstre qui attaque actuellement (Battle Phase), sinon null. */
    CardInstance attacker();

    /** Monstre attaqué actuellement (null pour une attaque directe ou hors combat). */
    CardInstance attackTarget();
    /** Faux pour une carte du Deck sous Thunder King Rai-Oh / Mistake : les « Deck ou Cimetière » ne la proposent pas. */
    boolean addable(CardInstance c);

    /** Maillon auquel cet effet répond (celui juste en dessous dans la chaîne), ou null. */
    com.ygocraft.engine.chain.ChainLink respondingTo();

    /** Maillon en train de se résoudre (null hors résolution). */
    com.ygocraft.engine.chain.ChainLink resolvingLink();

    /** Annule l'activation de ce maillon et détruit la carte (Contre-Pièges). */
    void negateActivation(com.ygocraft.engine.chain.ChainLink link);

    /** Annule l'activation sans détruire la carte (Goblin Out of the Frying Pan, Malfunction). @return false si elle ne peut pas être annulée */
    boolean negateActivationOnly(com.ygocraft.engine.chain.ChainLink link);

    /** Joueur dont un effet de monstre a banni cette carte (encore bannie), sinon -1 (Mirror of the Ice Barrier). */
    int banishedByMonsterEffectOf(CardInstance c);
    /** Id de la carte dont l'effet (pas le coût) a banni {@code c}, qui l'est encore ; -1 sinon (Dimension Wanderer). */
    long banishedByEffectOf(CardInstance c);
    /** Jusqu'à la fin de la Damage Step de l'attaque en cours, {@code attacker} ignore les autres cartes (Dododo Bot). */
    void unaffectedDuringThisAttack(CardInstance attacker);
    /** Jusqu'à la fin de cette Damage Step, les effets activés depuis le Cimetière adverse sont annulés (Dododo Warrior). */
    void negateOpponentGraveEffectsThisAttack();
    /** Une Battle Phase a-t-elle déjà eu lieu ce tour ? */
    boolean battlePhaseThisTurn();
    /** Cartes que {@code player} a Invoquées Spécialement ce tour, même reparties depuis (Battlin' Boxer Switchitter). */
    List<com.ygocraft.engine.card.CardData> specialSummonsThisTurn(int player);

    /** Cette carte a été activée depuis la main (et non depuis le Terrain où elle était Posée). */
    boolean activatedFromHand(com.ygocraft.engine.chain.ChainLink link);

    /** Cette carte ou cet effet a été activé dans le Cimetière (Skull Meister), même si la carte l'a quitté depuis. */
    boolean activatedFromGraveyard(com.ygocraft.engine.chain.ChainLink link);

    /** Ce maillon a-t-il été activé par un monstre depuis la Zone Monstre (même s'il l'a quittée en payant son coût) ? */
    boolean activatedFromMonsterZone(com.ygocraft.engine.chain.ChainLink link);
    /** Maillon d'un monstre qui, à l'activation, était sur le Terrain après avoir été Invoqué Spécialement. */
    boolean activatedBySpecialSummonedMonster(com.ygocraft.engine.chain.ChainLink link);

    /** Ce maillon a été activé en détachant un ou plusieurs de ses propres Matériels Xyz (Heraldry Record). */
    boolean detachedToActivate(com.ygocraft.engine.chain.ChainLink link);
    /** Le contrôleur a payé des LP comme coût de cette activation. */
    boolean paidLifePoints(com.ygocraft.engine.chain.ChainLink link);

    /** Zone de la carte quand cet effet a été activé (avant le coût). */
    com.ygocraft.engine.state.ZoneType activationZone(com.ygocraft.engine.chain.ChainLink link);

    /** La carte qui a activé ce maillon, ou null si elle a changé de zone depuis. */
    CardInstance sourceStillThere(com.ygocraft.engine.chain.ChainLink link);


    /** Remet face verso à sa place une Magie / un Piège face recto dont l'activation est annulée : réactivable ce tour (Malfunction). */
    void setFaceDownAgain(CardInstance c);

    /** « Set this card face-down instead of sending it to the GY » : reposée ce tour, donc inactivable avant le suivant. */
    void setAgain(CardInstance c);

    /**
     * L'attaque en cours est remplacée par un combat entre ces deux monstres (Damage Step normale, sans déclaration ni
     * rejeu), puis la Battle Phase se termine (Super Junior Confrontation). @return false si ce combat est impossible
     */
    /** Échange le contrôle de l'attaquant et de sa cible jusqu'à la End Phase ; le combat a lieu quand même (Mirror Gate). */
    boolean swapForThisBattle(CardInstance attacker, CardInstance target);
    boolean battleInsteadThenEndBattlePhase(CardInstance attacker, CardInstance target);

    /**
     * Annule l'EFFET de ce maillon (pas son activation) : il ne se résout pas, la carte n'est pas détruite et va au
     * Cimetière comme d'habitude (Jar Robber). @return false si ce maillon ne peut pas être annulé
     */
    boolean negateEffect(com.ygocraft.engine.chain.ChainLink link);

    /**
     * Remet ces cartes (du dessus du Deck de {@code player}) sur le dessus, dans cet ordre : la première au-dessus
     * (Spellbook Organization). Rien n'est révélé.
     */
    void reorderDeckTop(int player, List<CardInstance> topFirst);

    /** Annule l'Invocation de ce monstre (il est détruit ; il n'a pas été Invoqué). */
    void negateSummon(CardInstance monster);

    /** Annule l'Invocation et renvoie le monstre dans la main de son propriétaire, sans le détruire (Forced Back). */
    void negateSummonToHand(CardInstance monster);

    /** Monstres dont l'Invocation est en cours de réponse (fenêtre de réponse à une Invocation), sinon vide. */
    List<CardInstance> beingSummoned();
    /** {@code c} est-il en cours de réponse à son Invocation NORMALE (Sacrifice compris) ? (Eagle Eye : « Normal Summoned successfully ») */
    boolean beingNormalSummoned(CardInstance c);

    /** Jusqu'à quand dure une modification temporaire. */
    /** Matériels de l'Invocation Synchro de {@code synchro}, encore au Cimetière (De-Synchro, « envoyée pour une Invocation Synchro »). */
    List<CardInstance> synchroMaterialsInGraveyard(CardInstance synchro);

    /** Nombre de matériels de l'Invocation Synchro de ce monstre, 0 s'il n'a pas été (ou n'est plus) Invoqué par Synchronisation. */
    int synchroMaterialCount(CardInstance c);

    /** Ensembles de matériels qui permettent d'Invoquer par Synchronisation {@code synchro} (Extra Deck) maintenant. */
    List<List<CardInstance>> synchroMaterialSets(CardInstance synchro);

    /** Ces cartes (où qu'elles soient, pas encore forcément sur le Terrain) formeraient-elles les Matériels de cette Synchro ? (Speedroid Ohajikid) */
    boolean synchroPossibleWith(CardInstance synchro, List<CardInstance> materials);

    /** Invocation Synchro pendant une résolution (Urgent Tuning) ; {@code materials} : un des {@link #synchroMaterialSets}. */
    /** Invocation Xyz de {@code xyz} (Extra Deck) possible avec exactement ces monstres. */
    boolean xyzSummonable(CardInstance xyz, List<CardInstance> materials);
    /** « Immediately after this card resolves, Xyz Summon … using those monsters » (Advanced Heraldry Art). */
    boolean xyzSummon(CardInstance xyz, List<CardInstance> materials, BattlePosition position);
    /** Invocation Xyz depuis l'Extra Deck avec une carte du Cimetière comme Matériel (Number 53: Heart-eartH). */
    /** « Special Summon it by using that monster as material. (This is treated as an Xyz Summon.) » : monstre face recto, Xyz ou non. */
    boolean xyzSummonOnMonster(CardInstance xyz, CardInstance base, BattlePosition position);
    boolean xyzSummonOver(CardInstance xyz, CardInstance material, BattlePosition position);
    /** « Special Summon from your Extra Deck … by using it as the Xyz Material » (Rank-Up-Magic) possible sur {@code base}. */
    boolean rankUpSummonable(CardInstance xyz, CardInstance base);
    /** Invocation Xyz de {@code xyz} par-dessus {@code base} : la base et ses Matériels deviennent ses Matériels. */
    boolean rankUpSummon(CardInstance xyz, CardInstance base, BattlePosition position);
    /** « You can Normal Summon 1 monster this turn for 1 less Tribute » (Amarylease). */
    void reduceNextNormalSummonTributes();
    /** « 1 [filtre] monster you Normal Summon this turn can be Summoned without Tributing » : consommé par la 1re Invocation qui s'en sert. */
    void oneSummonWithoutTributeThisTurn(EffectParts.CardFilter affected);
    /** Nombre de Matériels Xyz que la carte avait quand elle a quitté le Terrain. */
    int materialsWhenItLeftTheField(CardInstance c);
    /** Nombre de Matériels nommés {@code cardId} dont ce Xyz a gagné les effets « xyz_gain ». */
    int gainedCopies(CardInstance c, long cardId);
    /** La carte a été Invoquée Normalement / Spécialement ou Posée pendant ce tour (Number 92: Heart-eartH Dragon). */
    boolean summonedOrSetThisTurn(CardInstance c);
    boolean synchroSummon(CardInstance synchro, List<CardInstance> materials, BattlePosition position);
    /** « This Special Summon is treated as a Synchro Summon » : depuis l'Extra Deck, sans Matériels (Superheavy Samurai Battleball). */
    boolean specialSummonTreatedAsSynchro(CardInstance synchro, BattlePosition position);

    /** {@link #controller()} a détruit ce tour un monstre en Position de Défense de son adversaire (Lineage of Destruction). */
    boolean destroyedDefenseMonsterThisTurn();

    /** Vrai si tous les matériels de son Invocation Synchro sont au Cimetière. */
    boolean allSynchroMaterialsInGraveyard(CardInstance synchro);

    /** Combat entre ces deux monstres hors déclaration d'attaque, dommages compris (Equip Shot). */
    void forcedBattle(CardInstance attacker, CardInstance target);

    /**
     * Calcul des dommages entre ces deux monstres pendant la résolution, sans déclaration d'attaque (EDOPro : CalculateDamage,
     * Last Counter). @return false si l'attaquant n'est pas en Position d'Attaque ou si les deux sont du même camp
     */
    boolean calculateBattle(CardInstance attacker, CardInstance target);

    enum Until { END_OF_DAMAGE_CALCULATION, END_OF_DAMAGE_STEP, END_OF_BATTLE_PHASE, END_OF_TURN, END_OF_NEXT_TURN,
        /** « until the end of the next Damage Step that monster attacks or is attacked » (Gauntlet Warrior) */
        END_OF_NEXT_BATTLE,
        /** « until your next Standby Phase » (Blustering Winds) : la Standby Phase suivante du joueur de l'effet. */
        NEXT_OWN_STANDBY }

    /** Modification d'ATK/DEF annulée automatiquement à l'échéance (si la carte est toujours la même). */
    void modifyStatsUntil(CardInstance c, int atk, int def, Until until);

    /** ATK d'origine d'un monstre : l'ATK imprimée, sauf si un effet l'a remplacée (Adhesion Trap Hole, Cat's Ear Tribe…). */
    int originalAtk(CardInstance c);

    /** Ce monstre peut déjà attaquer plus d'une fois (EDOPro : EFFECT_EXTRA_ATTACK) ; « attaquer chaque monstre » ne compte pas. */
    boolean hasExtraAttack(CardInstance c);

    /**
     * L'ATK d'origine du monstre face recto devient {@code value} (EDOPro : {@code EFFECT_SET_BASE_ATTACK}) tant qu'il reste
     * face recto sur le Terrain, ou jusqu'à {@code until} ; le dernier remplacement l'emporte, les modifications d'ATK
     * s'ajoutent ensuite.
     */
    void setOriginalAtk(CardInstance c, int value, Until until);

    /** DEF d'origine d'un monstre : la DEF imprimée, sauf si un effet l'a remplacée (Fusilier Dragon). */
    int originalDef(CardInstance c);

    /** La DEF d'origine du monstre face recto devient {@code value} tant qu'il reste face recto sur le Terrain (EDOPro : SET_BASE_DEFENSE). */
    default void setOriginalDef(CardInstance c, int value) { setOriginalDef(c, value, null); }
    void setOriginalDef(CardInstance c, int value, Until until);

    /**
     * L'ATK du monstre face recto DEVIENT {@code value} jusqu'à la fin du tour (EDOPro : SET_ATTACK_FINAL) : les modifications
     * et auras déjà en place sont effacées pour ce tour, celles appliquées ensuite s'ajoutent.
     */
    void setFinalAtkThisTurn(CardInstance c, int value);
    /**
     * « Its ATK becomes N until the end of the Damage Step » (Lionhearted Locomotive) : comme {@link #setFinalAtkThisTurn}
     * (auras antérieures ignorées, postérieures ajoutées), et les modifications antérieures du monstre sont perdues.
     */
    void setFinalAtkUntilDamageStepEnds(CardInstance c, int value);
    /** « Its ATK becomes N, until the end of turn {@code lastTurn} » (Ghostrick Ghoul). */
    void setFinalAtkUntilTurn(CardInstance c, int value, int lastTurn);
    /** « Reduce its Rank by n » : tant qu'il reste face recto sur le Terrain. */
    void reduceRank(CardInstance c, int n);

    /** Le Rang du monstre Xyz face recto devient {@code n} jusqu'à la fin du tour (Xiangsheng Magician). */
    void setRankThisTurn(CardInstance c, int n);

    /** Ce tour, ce Xyz peut servir de Matériel Xyz avec son Rang comme Niveau, même sans la carte source (Xiangke Magician). */
    void useRankAsXyzLevelThisTurn(CardInstance c);
    /** {@code player} a-t-il Invoqué Spécialement ce tour un monstre d'un autre Type que {@code race} (Kidmodo Dragon) ? */
    /** A activé ce tour un effet de monstre qui n'est pas de cet Attribut (activation annulée exclue). */
    boolean activatedMonsterEffectOfOtherAttributeThisTurn(int player, com.ygocraft.engine.card.Attribute attribute);

    /**
     * Invocation Spéciale SIMULTANÉE (« Special Summon 2 monsters ») : tous ou aucun, une seule occasion d'Invocation, les
     * déclencheurs les voient ensemble. Les Positions sont choisies avant. @return false si un seul ne peut pas l'être
     */
    boolean specialSummonTogether(List<CardInstance> cards, int controller, List<com.ygocraft.engine.state.BattlePosition> positions);

    boolean specialSummonedOtherRaceThisTurn(int player, com.ygocraft.engine.card.MonsterRace race);
    /** {@code player} a-t-il Invoqué Spécialement ce tour un monstre hors de l'archétype (même parti depuis) ? */
    boolean specialSummonedOutsideArchetypeThisTurn(int player, String archetype);
    /** Compteur : les monstres détruits au combat par ce monstre sont mélangés au Deck (Dracocension). */
    String VICTIMS_TO_DECK_COUNTER = "victims_to_deck";
    /** Clé de compteur : ce monstre a été Invoqué / Posé Normalement (Sinister Yorishiro). */
    String NORMAL_SUMMONED_COUNTER = "normal_summoned";
    /** Clé de compteur : ce monstre a été retourné face verso depuis son arrivée (Giganticastle perd son bonus). */
    String WAS_FACE_DOWN_COUNTER = "was_face_down";
    /** Même chose pour la DEF (« DEF becomes 0 » : Micro Ray, Catnipped Kitty). */
    void setFinalDefThisTurn(CardInstance c, int value);
    /** « Its DEF becomes … » sans limite de durée (D2 Shield). */
    void setFinalDef(CardInstance c, int value);
    /** Le contrôleur de cet effet peut-il bannir (Jet Iron, Chaos Hunter adverse) ? */
    boolean canBanish();
    /** Ce monstre a-t-il détruit un monstre au combat ce tour-ci (Laevateinn) ? */
    boolean destroyedMonsterByBattleThisTurn(CardInstance c);

    /** « Its ATK becomes N » sans durée : tant que le monstre reste face recto sur le Terrain ; les bonus suivants s'ajoutent. */
    void setFinalAtk(CardInstance c, int value);
    /** « This card's ATK becomes N during that damage calculation only ». */
    void setFinalAtkForDamageCalculation(CardInstance c, int value);
    /** « This card's DEF becomes N until the end of the Damage Step ». */
    void setFinalDefUntilDamageStepEnds(CardInstance c, int value);
    /** « Until the end of the Damage Step, this card is unaffected by other cards' effects, also it cannot be destroyed by battle » (Dystopia). */
    void shieldForThisBattle(CardInstance c);
    /** « Increase this card's Pendulum Scale by N until the end of this turn ». */
    void shiftPendulumScaleThisTurn(CardInstance c, int delta);
    /** Effet annulé : la source perd l'ATK et la DEF fixées à {@code value} par son propre effet (EDOPro : RESETS_STANDARD_DISABLE). */
    void dropOwnFinalStats(int value);
    /** « … until your next Standby Phase » : ATK fixée, levée à la prochaine Standby Phase de {@link #controller()} (Photon Chargeman). */
    void setFinalAtkUntilMyNextStandby(CardInstance c, int value);
    /** Noms (anglais) des Cartes Magie d'Équipement que portait le monstre quand il a quitté le Terrain (Noble Knight Peredur). */
    List<CardData> equipSpellsWhenItLeftTheField(CardInstance c);
    /** Le monstre, sur le Terrain, a été Invoqué Spécialement depuis l'Extra Deck. */
    boolean wasSummonedFromExtra(CardInstance c);
    /** Ce tour : les cartes des zones Pendule ne sont pas détruites par les effets adverses et les effets adverses qui les ciblent sont annulés. */
    void negateTargetingAndProtectPendulumZonesThisTurn();
    /** Le monstre (encore en Zone Monstre) a été Invoqué Spécialement depuis le Main Deck. */
    boolean wasSummonedFromDeck(CardInstance c);
    /** Données des Matériels (Rituel, Fusion, Synchro, Xyz, contact) de l'Invocation de ce monstre ; vide sinon. */
    List<com.ygocraft.engine.card.CardData> summonMaterialData(CardInstance c);
    /**
     * Stand-Off : tant que les deux monstres sont face recto en Position d'Attaque, ils ne sont pas détruits au combat, ne sont
     * affectés par aucun autre effet, ne peuvent ni attaquer ni changer de Position.
     */
    void standOff(CardInstance a, CardInstance b);

    /** Le joueur ne subit pas de dommages de combat pour le combat en cours (ex. Kuriboh). */
    void preventBattleDamage(int player);

    /** Les dommages de combat que {@code player} subirait dans le combat en cours vont à son adversaire (Dimension Wall). */
    void reflectBattleDamageThisBattle(int player);

    /** Valeur retenue par le coût (ex. ATK du monstre sacrifié), lue à la résolution. */
    void setCostValue(int value);
    int costValue();

    /** « Une seule fois tant que cette carte est face recto » : déjà utilisé ? / le marquer. */
    boolean usedWhileFaceUp(String key);
    void markUsedWhileFaceUp(String key);

    // ---- actions ajoutées pour Metal Raiders (lot D) ----

    /** Change le bonus d'un Équipement en place (le changement disparaît avec l'Équipement), ex. Stim-Pack -200 ATK. */
    void adjustEquipBonus(CardInstance equipCard, int atk, int def);

    /** Monstre équipé par cette carte d'Équipement, ou null. */
    CardInstance equippedMonster(CardInstance equipCard);
    /** « {@code monster} equipped with "{@code name}" ». */
    default boolean isEquippedWith(CardInstance monster, String name) {
        return state().allCards().stream().anyMatch(c -> c.zone() == com.ygocraft.engine.state.ZoneType.SPELL_TRAP_ZONE && c.isFaceUp()
                && Filters.hasName(c, name) && equippedMonster(c) == monster);
    }
    /** Cartes qui modifient ATK/DEF en Damage Step : seulement avant que les dommages soient calculés. */
    default boolean damageNotYetCalculated() {
        var t = state().damageTiming();
        return t == null || t.ordinal() < com.ygocraft.engine.phase.DamageStepTiming.AFTER_CALCULATION.ordinal();
    }

    /** Met ce monstre face recto dans la Zone Magie &amp; Piège de son propriétaire, comme Magie Continue (Crystal Blessing). */
    boolean placeAsSpell(CardInstance c);
    /** « Activez 1 Magie de Terrain depuis votre Deck » : cette carte peut-elle l'être (interdictions, coût, « 1 par tour ») ? */
    boolean canActivateFieldSpell(CardInstance c);
    /** Active cette Magie de Terrain depuis le Deck (Last Resort) ; faux si ce n'est pas permis. */
    boolean activateFieldSpell(CardInstance c);
    /** Les dommages de combat subis par {@code player} sont divisés par deux pour ce combat (Rainbow Ruins). */
    void halveBattleDamage(int player);

    /** Forbidden Scripture : jusqu'à la fin de cette Damage Step, les autres effets du Terrain sont annulés et le calcul utilise l'ATK/DEF d'origine. */
    void negateFieldAndUseOriginalStatsThisBattle();
    /** Cette carte a été Sacrifiée ce tour ; {@code byEffect} : seulement par un effet ou son coût (Lich Lord). */
    boolean tributedThisTurn(CardInstance c, boolean byEffect);
    /** La carte vient de quitter sa zone parce qu'elle a été Sacrifiée (et n'a pas rebougé depuis). */
    boolean leftByTribute(CardInstance c);

    /** Place une carte sur le dessus du deck de son propriétaire. */
    void sendToDeckTop(CardInstance c);

    // ---- actions ajoutées pour Metal Raiders (lot E) ----

    /**
     * Prend le contrôle d'un monstre pour {@link #controller()} : {@code until} = {@link Until#END_OF_TURN} pour « jusqu'à
     * la End Phase » (il revient à la fin du tour), {@code null} = définitivement. false si aucune zone libre.
     */
    boolean takeControl(CardInstance c, Until until);

    /** « Switch control of both those targets » : échange direct (marche Terrains pleins). */
    boolean swapControl(CardInstance a, CardInstance b);

    /** Ce joueur a déclaré au moins une attaque ce tour (Poison Chain). */
    boolean hasAttackedThisTurn(int player);

    /** Bonus gagné par {@code c} tant que la source de l'effet reste face recto sur le Terrain (Iron Chain Coil). */
    void boostWhileSourceFaceUp(CardInstance c, int atk, int def);

    /** Compteur de {@code c} mis à 1 jusqu'à la fin de la Damage Step : une aura le lit pour un bonus recalculé en continu. */
    void markUntilDamageStepEnds(CardInstance c, String key);

    /** Donne définitivement le contrôle d'un monstre à {@code player}. false si aucune zone libre. */
    boolean giveControl(CardInstance c, int player);

    /** « Give control … to your opponent until the End Phase » (Shien's Spy) : le contrôle revient à la fin du tour. */
    boolean giveControlUntilEndOfTurn(CardInstance c, int player);

    /** Le contrôle des monstres peut changer (false tant que Remove Brainwashing s'applique). */
    boolean controlCanChange();

    /** Ce monstre ne peut pas attaquer jusqu'à la fin du tour {@code turnNumber} inclus (s'il reste la même carte). */
    void forbidAttackUntilTurn(CardInstance c, int turnNumber);

    /** Ce monstre du joueur du tour pourrait encore déclarer une attaque (position, nombre d'attaques, cibles) (Ultimate Tyranno). */
    boolean canAttackNow(CardInstance c);

    /**
     * Combination Attack : ce monstre peut attaquer encore ce tour-ci, autant de fois qu'il a déjà attaqué (référence
     * EDOPro ; ne se cumule pas avec « attaquer deux fois »).
     */
    void allowAttackAgain(CardInstance c);
    /** « gains N additional attack(s) during each Battle Phase this turn » (Chimeratech Rampage Dragon). */
    void addAttacksThisTurn(CardInstance c, int n);
    /** « add it to your Extra Deck face-up » : un Monstre Pendule, d'où qu'il vienne. */
    void addToExtraDeckFaceUp(CardInstance c);

    /** « can attack the same monster again » : une attaque de plus ce tour, sur cette cible seulement. */
    void attackAgainOnly(CardInstance attacker, CardInstance target);

    /** Ce monstre peut attaquer {@code times} fois en tout pendant ce tour (Feather Shot). */
    void allowAttacks(CardInstance c, int times);

    /** La prochaine attaque déclarée ce tour-ci est annulée (Hero Barrier). */
    void negateNextAttackThisTurn();

    /** L'effet de {@code link} devient {@code effect}, sans cible, résolu avec le contrôleur de ce maillon (Dark Deal). */
    void replaceEffect(com.ygocraft.engine.chain.ChainLink link, EffectParts.Resolution effect);

    /** {@link #replaceEffect} par un effet qui détruit des Magies/Pièges (Artifact Durendal). */
    void replaceEffectDestroyingSpellTraps(com.ygocraft.engine.chain.ChainLink link, EffectParts.Resolution effect);

    /** {@code material}, dans votre Cimetière, a servi à l'Invocation Fusion de {@code fusion}, qui vient de quitter le Terrain (Branch!). */
    boolean wasFusionMaterialOf(CardInstance material, CardInstance fusion);

    /** Ce joueur a déjà Invoqué un monstre ce tour-ci, de n'importe quelle façon (pas une Pose). */
    boolean hasSummonedThisTurn(int player);

    /** Nombre de monstres que ce joueur a Invoqués ce tour (réussies : ni Pose ni Invocation annulée). */
    int successfulSummonsThisTurn(int player);

    /** Comme {@link #successfulSummonsThisTurn}, mais des monstres Invoqués en même temps comptent pour UNE Invocation (Summon Breaker). */
    int summonOccasionsThisTurn(int player);

    /** « It is unaffected by other cards' effects » : tant qu'elle reste cette carte sur le Terrain (Trifortressops). */
    void shieldFromOtherCards(CardInstance c);
    /** La destruction retardée de l'effet qui a posé cette immunité l'ignore (Dinomist Rush, EDOPro IGNORE_IMMUNE). */
    boolean destroyIgnoringShield(CardInstance c);

    /**
     * « A, then B » quand B demande un choix qui dépend de A (Helping Robo for Combat : piocher, puis remettre une carte de
     * la main) : {@code next} est résolu juste après cette résolution, comme sa suite (ses choix sont posés à ce moment).
     */
    void andThen(EffectParts.Resolution next);

    /**
     * « A, then B » dans un même effet : frontière d'étape. Ce qui se passe après n'est plus simultané avec ce qui précède, donc
     * un « When … : you can » déclenché par A manque son moment si B fait quelque chose (« and » : ne pas l'appeler).
     */
    void then();

    /** Neko Mane King : dès la fin de la chaîne, le tour passe à l'End Phase. */
    void endPhaseNow();
    /** « End the Main Phase » (Grand Horn of Heaven) : dès la chaîne finie, Battle Phase (depuis la Main Phase 1) ou End Phase. */
    void endMainPhaseNow();

    /** Ce maillon ajouté est-il l'activation d'une carte Magie (pas l'effet d'une Magie déjà face recto) ? */
    boolean isSpellCardActivation(com.ygocraft.engine.event.DuelEvent.ChainLinkAdded added);

    /** Ce maillon est l'activation d'une carte Piège (Chain Burst). */
    boolean isTrapCardActivation(com.ygocraft.engine.event.DuelEvent.ChainLinkAdded added);

    /** La position de ce monstre ne peut plus être changée par son contrôleur ce tour-ci (les effets le peuvent). */
    void lockPositionThisTurn(CardInstance c);

    /** Même chose jusqu'à la fin du tour {@code turnNumber} inclus (ex. Goblin Attack Force : jusqu'à votre prochain tour). */
    void lockPositionUntilTurn(CardInstance c, int turnNumber);

    /** Weather Report : {@code player} effectue deux Battle Phases ce tour-ci (son prochain tour si ce n'est pas le sien). */
    void grantSecondBattlePhase(int player);

    /** Tailor of the Fickle : la Carte d'Équipement passe à {@code monster} si c'est une cible correcte. @return true si fait */
    boolean moveEquip(CardInstance equipCard, CardInstance monster);
    /** « Cannot be equipped by other ways » : aucun effet ne déplace ni ne pose cette Carte d'Équipement. */
    boolean equipLocked(CardInstance equipCard);

    /** Cible correcte pour cette Carte d'Équipement (filtre de son activation ; pour un monstre Union, celui de son effet d'Union) ? */
    boolean canEquipTo(CardInstance equipCard, CardInstance monster);

    /** Fairy's Hand Mirror : le maillon {@code link} (1 seule cible) cible désormais {@code newTarget} s'il est une cible correcte. */
    boolean retarget(com.ygocraft.engine.chain.ChainLink link, CardInstance newTarget);

    /** Le maillon {@code link} accepterait-il {@code candidate} comme cible ? */
    boolean isAppropriateTarget(com.ygocraft.engine.chain.ChainLink link, CardInstance candidate);

    // ---- monstres Union (MFC, 24f-4) ----

    /**
     * Monstre Union : {@code union} (monstre face recto du Terrain) devient une Carte d'Équipement dans la zone
     * Magie/Piège de son contrôleur, équipée à {@code holder} (un AUTRE de ses monstres face recto) « par son effet » :
     * ses effets d'Union s'appliquent (bonus, destruction à la place du monstre…). false (rien ne change) si
     * {@link #canUnionEquipTo} est faux ou s'il n'y a pas de zone libre.
     */
    boolean unionEquip(CardInstance union, CardInstance holder);

    /** {@code holder} peut-il recevoir cette Union maintenant (face recto, même contrôleur, règle « 1 Union par monstre ») ? */
    boolean canUnionEquipTo(CardInstance union, CardInstance holder);

    /** {@code holder} serait une cible correcte de l'effet d'équipement de cette Union, où qu'elle soit (Roll Out!). */
    boolean unionAccepts(CardInstance union, CardInstance holder);

    /** Carte équipée par son effet d'Union (ou par Formation Union) et toujours équipée ? */
    boolean isUnionEquipped(CardInstance c);

    /** Monstre équipé par cette Union, si elle est équipée par son effet d'Union (sinon null). */
    /** « Carte Magie » : une Magie, ou une Union équipée (EDOPro : elle prend le Type Magie Équipement). */
    default boolean isSpellCard(CardInstance c) {
        return c.data.isSpell() || isUnionEquipped(c) || c.zone() == com.ygocraft.engine.state.ZoneType.SPELL_TRAP_ZONE && c.data.isMonster();
    }
    default CardInstance unionHolder(CardInstance union) { return isUnionEquipped(union) ? equippedMonster(union) : null; }

    /** Une Union équipée (par son effet) est déséquipée et Invoquée Spécialement. false si impossible. */
    boolean unionUnequip(CardInstance union, BattlePosition position);

    /** Comme {@link #unionUnequip}, pour une carte équipée qui n'est pas une Union (Armory Arm). */
    boolean unequipAndSummon(CardInstance equipped, BattlePosition position);

    /**
     * « Once per turn, you can either: … OR: … » : utilisation partagée par plusieurs effets de la carte source, pour ce
     * tour (même si elle change de zone sur le Terrain ; oublié quand elle quitte le Terrain).
     */
    /** Clé de {@link #usedThisTurn} posée quand un Matériel a été détaché à la place de la destruction. */
    String DETACHED_INSTEAD_UNIT = "detached_instead";
    String DETACH_INSTEAD_USED = "detach_instead";

    boolean usedThisTurn(String key);
    /** L'effet « une fois par tour » (dur) de clé {@code group} de cette carte (par nom, pour ce joueur) a servi (« up to twice per turn »). */
    boolean hardUsedThisTurn(String group);
    void markUsedThisTurn(String key);

    /** Relinquished : {@code monster} devient une Carte d'Équipement (zone Magie/Piège de {@code holder}) équipée à {@code holder}. */
    default boolean equipMonster(CardInstance monster, CardInstance holder) { return equipMonsterOnSide(monster, holder, holder.controller()); }
    /** Même chose, la Carte d'Équipement restant dans la zone Magie/Piège de {@code side} (Worm Millidith sur un monstre adverse). */
    boolean equipMonsterOnSide(CardInstance monster, CardInstance holder, int side);

    /**
     * Double Spell : cette Magie d'un Cimetière pourrait-elle être utilisée maintenant par le contrôleur comme s'il
     * l'activait (condition, coût, cibles ; une zone libre pour une Magie Continue / d'Équipement, en plus de celle de la
     * carte source si elle est encore en main) ?
     */
    boolean canUseAsOwnSpell(CardInstance spell);

    /**
     * Double Spell : choisit l'effet, les cibles et le coût de cette Magie et la place de votre côté du Terrain ; juste après
     * ce maillon, son coût est payé et son effet se résout comme si vous l'aviez activée, sans nouvelle chaîne (elle va
     * ensuite au Cimetière de son propriétaire, sauf si elle reste sur le Terrain). À appeler avant toute autre modification.
     * @return false si elle ne peut plus être utilisée
     */
    boolean useAsOwnSpell(CardInstance spell);

    /**
     * Serial Spell : juste après ce maillon, l'effet de {@code link} (mêmes cibles, sans coût) se résout encore une fois comme
     * l'effet de cette carte, sans nouvelle chaîne. @return false hors résolution
     */
    boolean copyResolution(com.ygocraft.engine.chain.ChainLink link);

    /** Ce joueur a-t-il activé ce tour l'Effet Pendule d'un monstre « {@code archetype} » (Pendulum Call) ? */
    boolean activatedPendulumEffectThisTurn(String archetype);

    /** Ce monstre a-t-il été Invoqué par Pendule DEPUIS LA MAIN, seul (Timebreaker Magician) ? */
    boolean wasPendulumSummonedAloneFromHand(CardInstance c);
    /** Traptrix Rafflesia : un Piège « Hole » copiable, son « coût » (un marquage des victimes) compris. */
    boolean canCopyHoleTrap(CardInstance trap);
    /** Effectue le marquage de ce Piège copié (à l'activation). */
    void payCopiedMarking(CardInstance trap);

    /** Fake Feather : ce Piège peut-il être activé maintenant sans coût, depuis ce contexte ? */
    boolean canCopyTrap(CardInstance trap);
    /** Cibles que demande l'activation de ce Piège. */
    EffectParts.Targeting trapTargeting(CardInstance trap);
    /** L'activation du Piège {@code trap}, copiée, infligerait-elle des dommages à {@code player} (Fake Feather) ? */
    boolean trapThreatensDamage(CardInstance trap, int player);

    /** La suite de cette résolution est celle de ce Piège (avec les cibles de ce maillon). */
    boolean copyTrap(CardInstance trap);

    /** Détruit ce monstre à la End Phase du tour {@code turnNumber} (s'il est toujours la même carte sur le Terrain). */
    void destroyAtEndPhaseOfTurn(CardInstance c, int turnNumber);

    // ---- actions ajoutées pour Metal Raiders (lot F) ----

    /** Compteur de brouillard des « Cloudian » ({@link #setCardCounter}). */
    String FOG_COUNTER = "shown_fog";
    /** Compteur : ce monstre peut attaquer deux fois par Battle Phase tant qu'il reste face recto (Infernal Gainer). */
    String SECOND_ATTACK_COUNTER = "shown_second_attack";

    /** Les dommages du maillon pour {@code player} sont annulés et il gagne autant de LP (Energy-Absorbing Monolith). */
    void absorbDamage(com.ygocraft.engine.chain.ChainLink link, int player);

    /** Détruit au combat pendant ce tour (quel que soit son contrôleur) ? (Over Limit) */
    boolean wasDestroyedByBattleThisTurn(CardInstance c);

    /** « Cannot be Tributed for a Tribute Summon, except for a "{@code archetype}" monster » (Jetons Cloudian). */
    void restrictTributeToArchetype(CardInstance c, String archetype);

    /** Cartes (monstres) Invoquées ce tour, d'après leur dernière Invocation (Lucky Cloud). */
    List<CardInstance> cardsSummonedThisTurn();

    /** Compteur attaché à une carte (remis à 0 quand elle change de zone / redevient face verso). */
    int cardCounter(CardInstance c, String key);

    /** Compteur que cette carte avait AVANT son dernier changement de zone (ex. Spear Cretin : « après avoir été retournée »). */
    int previousCardCounter(CardInstance c, String key);

    /** Niveau actuel d'un monstre (A Legendary Ocean le réduit en main et sur le Terrain) ; 0 sans Niveau. */
    int level(CardInstance c);
    /** « Niveau actuel {@code n} ou moins » ; faux pour une carte sans Niveau (Xyz, Lien, Magie/Piège). */
    default boolean levelAtMost(CardInstance c, int n) { int l = level(c); return l >= 1 && l <= n; }

    /** Magic Reflector : la prochaine fois que cette carte devrait être détruite par un effet, un compteur est retiré à la place. */
    void addDestructionShield(CardInstance c);

    /** Double Snare : cette carte face recto a un effet qui annule les effets des Pièges (Jinzo…). */
    boolean negatesTraps(CardInstance c);

    /** Les effets de cette carte sont-ils annulés en ce moment (Skill Drain, Imperial Order…) ? (Fusilier Dragon : RESET_DISABLE) */
    boolean effectsNegated(CardInstance c);

    /** « During this phase, its effects are negated, also it is unaffected by the effects of cards other than this card » (Tenken). */
    void negateAndShieldThisPhase(CardInstance c);

    /** « this turn, its effects are negated, but it is unaffected by other card effects » (Divine Dragon Knight Felgrand). */
    void negateAndShieldThisTurn(CardInstance c);

    /** « its effects are negated, also it is unaffected by the effects of cards other than this card », tant qu'il reste face recto (The Monarchs Awaken). */
    void negateAndShield(CardInstance c);

    /** « once during this turn, it cannot be destroyed by battle or card effects » : se cumulent (Stardust Spark Dragon). */
    void addTurnShield(CardInstance c);

    /** After the Struggle : monstres encore sur le Terrain qui ont été l'attaquant ou la cible d'un calcul des dommages ce tour-ci. */
    List<CardInstance> involvedInDamageCalculationThisTurn();
    /** Ce monstre a été l'attaquant ou la cible d'un calcul des dommages pendant la Battle Phase en cours. */
    boolean battledThisBattlePhase(CardInstance c);

    /** Super Rejuvenation : monstres de ce Type défaussés ou Sacrifiés par ce joueur ce tour-ci (Type au moment du Sacrifice). */
    int tributedOrDiscardedThisTurn(int player, com.ygocraft.engine.card.MonsterRace race);

    /** Trial and Tribulation : monstres (Jetons exclus) Sacrifiés par ce joueur ce tour-ci. */
    int monstersTributedThisTurn(int player);

    /** Effet différé, appliqué une fois au début de la Battle Phase de CE tour (rien s'il n'y en a pas). */
    void atStartOfBattlePhase(EffectParts.Resolution r);

    /** Effet différé, appliqué une fois à la fin de la Battle Phase de CE tour (ou au début de la Main Phase 2 / End Phase s'il n'y en a pas). */
    void atEndOfBattlePhase(EffectParts.Resolution r);
    /** « … during the next Standby Phase » (de n'importe quel joueur), sans chaîne. */
    void atNextStandbyPhase(EffectParts.Resolution r);
    /** Exécuté au début de CHAQUE Damage Step du reste de ce tour, sans chaîne : la résolution vérifie le combat en cours. */
    void atDamageStepStartsThisTurn(EffectParts.Resolution r);

    /** Effet différé, appliqué une fois au début de l'End Phase de CE tour (prévu pendant l'End Phase : à sa fin). */
    void atEndPhase(EffectParts.Resolution r);

    /** Comme {@link #atEndPhase}, mais à l'End Phase du tour {@code turnNumber}. */
    void atEndPhaseOfTurn(int turnNumber, EffectParts.Resolution r);

    /**
     * Restriction flottante jusqu'à la fin de CE tour, même si la carte source quitte le Terrain (A Feint Plan : « this
     * turn »). Le filtre est évalué avec cette carte source et ce contrôleur.
     */
    /** Ce tour, les dommages d'effet que {@code player} subirait des cartes adverses sont subis par leur contrôleur (Extra Veiler). */
    void reflectEffectDamageThisTurn(int player);
    /** Ce tour, {@code player} ne subit aucun dommage d'effet (Cocoon Veil, pour les deux joueurs). */
    void preventEffectDamageThisTurn(int player);
    void restrictThisTurn(EffectParts.RestrictionKind kind, EffectParts.CardFilter affected);

    /** « The Level of that monster becomes N until the end of this turn » (Level Conversion Lab) : en main et une fois Invoqué. */
    void setLevelThisTurn(CardInstance c, int level);

    /** Effet différé au début de la prochaine End Phase (celle de CE tour, ou du tour suivant si on y est déjà : Last Turn). */
    void atNextEndPhase(EffectParts.Resolution r);

    /**
     * Last Turn : {@code attacker} attaque {@code target} tout de suite, même hors Battle Phase ; pas de dommages de
     * combat, les règles de destruction au combat s'appliquent (un monstre face verso est retourné).
     */
    void battleWithoutDamage(CardInstance attacker, CardInstance target);

    /** Fin du duel décidée par un effet : {@code winner} = 0 ou 1, 2 = match nul. */
    void decideDuel(int winner, String reason);

    /** Une carte face recto (non annulée) applique cette règle (ex. SPIRITS_STAY). */
    boolean isRuleActive(EffectParts.RestrictionKind kind);

    /** Invoqué Normalement / par Retournement, ou retourné face recto, pendant CE tour (monstres Spirit). */
    boolean normalSummonedOrFlippedThisTurn(CardInstance c);

    /** {@code tributed} a été Sacrifié pour l'Invocation Sacrifice de {@code summoned} (Skull Knight #2). */
    boolean tributedForSummonOf(CardInstance tributed, CardInstance summoned);

    /** Niveau qu'avait sur le Terrain un monstre Sacrifié pour une Invocation par Sacrifice (Gravekeeper's Oracle). */
    int tributedLevel(CardInstance tributed);

    /** Tour où ce monstre (toujours la même vie) a été Sacrifié pour une Invocation par Sacrifice, sinon -1 (Majiosheldon). */
    int tributedForSummonTurn(CardInstance tributed);

    /** Ce joueur a-t-il Invoqué Spécialement un monstre depuis son Extra Deck ce tour-ci ? */
    boolean specialSummonedFromExtraDeckThisTurn(int player);
    /** {@link #specialSummonedFromExtraDeckThisTurn} sans les monstres qui vérifient {@code except} (« except "Frightfur" »). */
    boolean specialSummonedFromExtraThisTurn(int player, java.util.function.Predicate<CardInstance> except);
    /** {@code c} a quitté le Terrain depuis une Zone Pendule (Deskbot 005). */
    boolean leftFromPendulumZone(CardInstance c);
    /** Position de {@code c} au moment où elle a quitté le Terrain (null si inconnue). */
    BattlePosition positionWhenItLeft(CardInstance c);
    /** Niveau de {@code c} au moment où elle a quitté le Terrain (0 si inconnu). */
    int levelWhenItLeft(CardInstance c);
    /** « Fusion Summon … using monsters from your Deck as Fusion Material » (Brilliant Fusion) : envoyés au Cimetière. */
    boolean fusionSummonFromDeck(CardInstance fusion, List<CardInstance> materials);
    /** Une interdiction d'Invocation Spéciale vise {@code c} (à ne pas proposer par une Fusion ; les zones ne comptent pas). */
    boolean specialSummonBlocked(CardInstance c);

    /** Attribut qu'avait le monstre au moment du Sacrifice (DNA Transplant, Skelesaurus…). */
    com.ygocraft.engine.card.Attribute tributedAttribute(CardInstance tributed);
    /** Monstres Sacrifiés pour l'Invocation par Sacrifice de {@code summoned} (Maju Garzett), dans l'ordre des uid. */
    List<CardInstance> tributesOf(CardInstance summoned);

    /**
     * Ce monstre, sur le Terrain, y a été Invoqué par Sacrifice (Blast Held by a Tribute) : pas Posé par Sacrifice puis
     * Invoqué par Flip, et toujours la même « incarnation » (il n'a ni quitté le Terrain ni été remis face verso).
     */
    boolean wasTributeSummoned(CardInstance c);

    /** Sur le Terrain sans y avoir été Invoqué Spécialement : « Normal Summoned/Set » (Flip comprise). */
    boolean wasNormalSummonedOrSet(CardInstance c);
    /** « Send to the Graveyard » par le jeu (REASON_RULE) : aucune insensibilité ne l'empêche. */
    void sendToGraveyardByRule(CardInstance c);

    /** Monstres de {@code player} envoyés du Terrain au Cimetière ce tour-ci (et qui y sont encore) : A Deal with Dark Ruler. */
    List<CardInstance> monstersSentToGraveyardThisTurn(int player);
    /** Un monstre de votre Terrain est allé dans votre Cimetière ce tour, même s'il n'y est plus (Last Will). */
    boolean ownMonsterSentToGraveyardThisTurn();

    /** Cette carte du Cimetière y a été envoyée ce tour-ci, d'où qu'elle vienne (Manticore of Darkness). */
    boolean sentToGraveyardThisTurn(CardInstance c);

    /** Joueur dont la carte a détruit {@code c} (effet ou combat) ; détruite par une règle : son contrôleur (Balloon Lizard). */
    int destroyedBy(CardInstance c);

    /** Joueur dont l'effet a retourné face verso ce monstre (encore face verso), ou -1 (D.D. Trap Hole). */
    int turnedFaceDownBy(CardInstance c);

    /** Freed the Matchless General : la pioche normale de ce tour n'a pas lieu (« instead of conducting your normal draw »). */
    void skipNormalDraw();

    /** La pioche normale de ce tour est encore à venir (Draw Phase, avant la pioche). */
    boolean normalDrawPending();

    /** La carte était face recto quand elle a quitté le Terrain pour la dernière fois (Serpentine Princess). */
    boolean wasFaceUpWhenItLeftTheField(CardInstance c);

    /** Monstres que ce joueur a Sacrifiés ce tour pour une Invocation / Pose par Sacrifice (Advance Zone). */
    int tributeSummonMaterialsThisTurn();

    /** Parmi eux, ceux que {@code filter} accepte (Qliphort Monolith). */
    int tributedForSummonThisTurn(java.util.function.Predicate<com.ygocraft.engine.card.CardData> filter);

    /** Natures des Matériels non-Syntoniseurs d'un monstre Invoqué par Synchro : bits {@link #MATERIAL_NORMAL}, _EFFECT, _PENDULUM (0 sinon). */
    int synchroNonTunerKinds(CardInstance synchro);
    int MATERIAL_NORMAL = 1, MATERIAL_EFFECT = 2, MATERIAL_PENDULUM = 4;

    /** « This face-up card is unaffected by other card effects this turn » (Metaphys Horus) : la source garde les siens. */
    void unaffectedByOtherCardsThisTurn(CardInstance c);

    /** L'Invocation compte comme « correctement » faite (Miracle Contact : CompleteProcedure d'EDOPro). */
    void markProperlySummoned(CardInstance c);

    /** Syntoniseur, y compris « traité comme Syntoniseur ». */
    boolean isTuner(CardInstance c);
    /** Syntoniseur (d'origine ou « traité comme ») au moment où il a quitté le Terrain. */
    boolean wasTunerWhenItLeftTheField(CardInstance c);
    /** Ses effets étaient annulés (Skill Drain) au moment où il a quitté le Terrain : ceux activés après restent annulés. */
    boolean wasNegatedWhenItLeftTheField(CardInstance c);

    /** Ne peut pas être détruit au combat (Desperate Tag). */
    boolean indestructibleByBattle(CardInstance c);

    /** Monstres face recto de cet effet-ci (contrôleur) détruits sur le Terrain ce tour, Jetons et bannis compris (Brisote). */
    List<CardInstance> faceUpDestroyedThisTurn();
    /** Vos monstres détruits ET envoyés au Cimetière ce tour (partis ensuite ou non). */
    List<CardInstance> destroyedAndSentThisTurn();
    /** La carte de cet uid, même partie au Deck (nouvel uid) : telle qu'elle a quitté le Terrain ; null si inconnue. */
    CardInstance departed(int uid);
    /** Un monstre que je contrôlais a été détruit sur le Terrain ce tour, face verso et Jetons compris, où qu'il soit allé (Illusion Balloons). */
    boolean lostMonsterByDestructionThisTurn();

    /** Contrôleur de cette carte quand elle a quitté le Terrain si elle était alors équipée à un monstre, sinon -1 (Morale Boost). */
    int equipControllerWhenItLeftTheField(CardInstance c);

    /** Cette carte a quitté le Terrain encore équipée à son monstre (pas envoyée par la règle après le départ du monstre) (Elma). */
    boolean leftTheFieldEquipped(CardInstance c);
    /** Uid du monstre qu'équipait cette carte quand elle a quitté le Terrain, -1 si elle n'équipait rien. */
    int equipHolderWhenItLeftTheField(CardInstance c);

    /** Nombre de Cartes Équipement attachées à ce monstre quand il a quitté le Terrain (Vylon Vanguard). */
    int equipsWhenItLeftTheField(CardInstance c);
    /** Un monstre (face recto, traité comme Équipement) était équipé à {@code c} quand il a quitté le Terrain (Vampire Vamp). */
    boolean hadMonsterEquipWhenItLeftTheField(CardInstance c);

    /** Contrôleur de cette carte quand elle a quitté le Terrain pour la dernière fois (EDOPro {@code GetPreviousControler}). */
    int controllerWhenItLeftTheField(CardInstance c);

    /** ATK que ce monstre avait sur le Terrain, face recto, quand il l'a quitté (0 sinon). */
    int atkWhenItLeftTheField(CardInstance c);

    /**
     * Effet différé, appliqué une fois à la fin du tour {@code turnNumber} (après son End Phase), même si la carte source a
     * quitté le Terrain (Final Countdown). C'est un compte de tours : Pyro Clock of Destiny peut l'avancer.
     */
    void atEndOfTurn(int turnNumber, EffectParts.Resolution r);

    /**
     * Remet sur le Terrain de {@code player}, dans cette position, un monstre banni (ce n'est pas une Invocation) ; sans zone
     * libre, il est envoyé au Cimetière (Different Dimension Gate).
     */
    boolean returnToField(CardInstance c, int player, BattlePosition position);
    /** « to the same Monster Card Zone » : revient dans la zone {@code zone} si elle est vide, sinon reste banni. */
    boolean returnToZone(CardInstance c, int player, int zone, BattlePosition position);

    /** Détruite sur le Terrain (combat ou effet) et envoyée au Cimetière pendant CE tour, toujours au Cimetière (Twin-Headed Behemoth). */
    boolean destroyedOnFieldThisTurn(CardInstance c);

    /** Tour où cette carte (au Cimetière) a été détruite sur le Terrain, sinon -1. */
    int destroyedOnFieldTurn(CardInstance c);

    /** « Once per Duel » pour {@link #controller()} : {@code key} déjà utilisée ? */
    boolean usedOncePerDuel(String key);

    void markUsedOncePerDuel(String key);

    /**
     * Effet différé : au début de la prochaine Draw Phase de {@code drawPlayer}, avant sa pioche, l'effet {@code effectKey}
     * de cette carte se déclenche (chaîne), contrôlé par {@link #controller()} (Maharaghi, Hino-Kagu-Tsuchi).
     */
    void atNextDrawPhase(int drawPlayer, String effectKey);

    /**
     * Effet différé qui fait un maillon de chaîne et cible : pendant l'End Phase du tour {@code turnNumber}, la première des
     * {@code effectKeys} (effets de cette carte, où qu'elle soit) dont les cibles existent se déclenche, obligatoire.
     */
    void atEndPhaseTrigger(int turnNumber, String... effectKeys);

    /**
     * Effet différé SANS chaîne : au début de la prochaine Draw Phase de {@code drawPlayer}, avant sa pioche, {@code r} est
     * appliqué, où que soit cette carte (Hino-Kagu-Tsuchi ; EDOPro : effet enregistré sur le joueur). Pas de choix possible.
     */
    void beforeNextDraw(int drawPlayer, EffectParts.Resolution r);

    /**
     * SANS chaîne : {@code onDraw} est appelé pour chaque carte que {@code player} pioche jusqu'à la fin du tour
     * {@code lastTurn}, où que soit cette carte (Deck Devastation Virus ; EDOPro : effet enregistré sur le joueur). Pas de choix.
     */
    void watchDraws(int player, int lastTurn, java.util.function.BiConsumer<EffectContext, CardInstance> onDraw);

    /**
     * SANS chaîne : jusqu'à la fin de ce tour, chaque fois que des cartes sont ajoutées du Deck ou du Cimetière à la main de
     * {@code player} (hors pioche), {@code then} est appelé, une fois par résolution (Shared Ride).
     */
    void watchAdditions(int player, EffectParts.Resolution then);

    /** Monstre de l'adversaire sélectionné pour l'Invocation par procédure de cette carte (Gradius' Option), ou null. */
    CardInstance procedureMaterial(CardInstance c);

    /** « Destroy that monster, and if you do, banish it » (Bottomless Trap Hole) : détruite puis bannie au lieu du Cimetière. */
    boolean destroyAndBanish(CardInstance c);

    /** « Destroy that monster, and … place it on top of the Deck instead of sending it to the GY » (Mystic Swordsman LV6). */
    boolean destroyToDeckTop(CardInstance c);

    /** Envoie les {@code count} cartes du dessus du Deck de {@code player} au Cimetière (effet), dans l'ordre. */
    void sendTopOfDeckToGraveyard(int player, int count);
    /**
     * Peut-on payer « envoyez les {@code count} cartes du dessus de votre Deck au Cimetière » (EDOPro
     * {@code IsPlayerCanDiscardDeckAsCost}) ? Non sous une interdiction, ni dès qu'une redirection vers le bannissement couvre le
     * Deck, quelle que soit la carte du dessus ; seule exception : 1 carte, dessus du Deck face recto, qui seule compte.
     */
    boolean canSendDeckToGraveyard(int count);

    /** La carte vient de quitter le Terrain parce que sa propre règle {@code DESTROYED_UNLESS} l'a détruite (Earthbound Immortals). */
    boolean leftByOwnRule(CardInstance c);

    /** Cette carte du Cimetière a été détruite ce tour par SA PROPRE règle (les « Cloudian » en Défense). */
    boolean destroyedByOwnRuleThisTurn(CardInstance c);

    /** Pas d'Invocation Normale (ni Pose / Flip selon les drapeaux) pour ce joueur du tour {@code firstTurn} au tour {@code lastTurn}. */
    void banNormalSummons(int player, int firstTurn, int lastTurn, boolean alsoSet, boolean alsoFlip);


    /**
     * Dommages de combat que {@code player} subirait si le calcul des dommages de l'attaque en cours avait lieu maintenant
     * (Nutrient Z) ; 0 hors d'une attaque.
     */
    int expectedBattleDamage(int player);

    /** Life Absorbing Machine : total des LP payés par {@code player} pendant son dernier tour terminé. */
    int lifePointsPaidDuringLastTurn(int player);

    /**
     * Monstres que {@code player} bannirait « de son Cimetière » par un effet de cette carte : ceux de son Cimetière, ou
     * ses monstres du Terrain si Spirit Elimination s'applique à lui ce tour-ci ; aucun sous Kycoo.
     */
    List<CardInstance> banishableGraveyardMonstersOf(int player, EffectParts.CardFilter filter);
    void setCardCounter(CardInstance c, String key, int value);

    /**
     * Guardian Elma, Cyber Raider : équipe cette Magie d'Équipement (main, Cimetière…) à {@code monster} sans l'activer.
     * Elle va face recto dans une zone libre et applique ses effets. @return false si ce n'est pas une cible correcte
     */
    boolean equipWithoutActivating(CardInstance equipCard, CardInstance monster);

    /** Équipe une carte depuis la main (ex. Cocoon of Evolution) : elle va dans une zone Magie/Piège libre, face recto. */
    boolean equipFromHand(CardInstance equipCard, CardInstance monster, int atkBonus, int defBonus);

    /**
     * Fake Trap : pendant la résolution du maillon {@code link}, les Pièges de {@link #controller()} ne peuvent pas être
     * détruits.
     */
    void protectTrapsDuring(com.ygocraft.engine.chain.ChainLink link);

    /** Fake Trap : l'effet de ce maillon détruirait-il un Piège contrôlé par {@code player} ? */
    boolean threatensTrapsOf(com.ygocraft.engine.chain.ChainLink link, int player);

    /** Ce maillon détruirait-il une Magie / un Piège du Terrain (déclaré {@code destroysSpellTraps}) ? Judgment of Anubis. */
    boolean destroysSpellTrapsOf(com.ygocraft.engine.chain.ChainLink link);

    /**
     * Ce monstre ne peut plus être Sacrifié tant qu'il reste sur le Terrain : pour une Invocation Sacrifice seulement
     * ({@code onlyForTributeSummon}, Ojama Trio) ou pour aucun Sacrifice (Archfiend's Roar).
     */
    void forbidTribute(CardInstance c, boolean onlyForTributeSummon);

    /** Ce monstre ne peut pas être Sacrifié ce tour-ci (Mind Control). */
    void forbidTributeThisTurn(CardInstance c);
    /** « Cannot be Tributed for a Tribute Summon during this turn ». */
    void forbidTributeSummonThisTurn(CardInstance c);

    /**
     * Chaque fois que ce monstre est détruit (y compris un Jeton, qui disparaît aussitôt), {@code r} est appliqué sans
     * chaîne avec cette source et ce contrôleur ; {@code r} reçoit le monstre détruit comme unique cible (Ojama Trio).
     */
    void whenDestroyed(CardInstance c, EffectParts.Resolution r);

    /** Dice Re-Roll : une fois pendant le reste du tour, ce joueur peut faire relancer un dé lancé par l'un ou l'autre joueur. */
    void allowDiceRerollThisTurn();
    /** Ce maillon détruirait-il un monstre du Terrain (catégorie déclarée par {@code threatensMonsters}) ? (My Body as a Shield) */
    boolean threatensMonsters(com.ygocraft.engine.chain.ChainLink link);

    /** Ce maillon (activé) est-il un effet qui infligerait des dommages à {@code player} ? (catégorie déclarée par son script) */
    boolean wouldInflictDamage(com.ygocraft.engine.chain.ChainLink link, int player);

    /** Barrel Behind the Door : les dommages que ce maillon infligerait à {@code player} sont infligés à son adversaire. */
    void redirectDamage(com.ygocraft.engine.chain.ChainLink link, int player);

    /** Les dommages de ce maillon font gagner autant de LP à la place (Damage Eater). */
    void damageBecomesLp(com.ygocraft.engine.chain.ChainLink link);

    /** Le maillon agit-il (dommages, gain de LP, pioche) sur un seul joueur ? (Mystical Refpanel) */
    boolean affectsOnePlayer(com.ygocraft.engine.chain.ChainLink link);

    /** Dommages, gains de LP et pioches de ce maillon vont à l'autre joueur. */
    void swapPlayers(com.ygocraft.engine.chain.ChainLink link);

    /** Trap of Board Eraser : {@code player} ne subit pas les dommages d'effet de ce maillon. */
    void negateDamage(com.ygocraft.engine.chain.ChainLink link, int player);

    /** Muko : les cartes que ce maillon fera piocher sont montrées aux deux joueurs et défaussées. */
    void discardDrawsOf(com.ygocraft.engine.chain.ChainLink link);

    /** Non Aggression Area : pendant son prochain tour, ce joueur ne peut ni Invoquer Normalement, ni Poser, ni Invoquer Spécialement. */
    void forbidSummonsDuringNextTurnOf(int player);

    /** Nombre d'Invocations Normales (Sacrifices compris, pas les Poses) faites par ce joueur depuis le début du duel. */
    int normalSummonCount(int player);
    /** Ce tour-là, {@code player} ne peut ni Invoquer Normalement ni Spécialement de monstre de ce Niveau ou plus (Crimson Blader). */
    void forbidSummonsOfLevel(int player, int minLevel, int turnNumber);
    /** Invocations Normales (ou par Sacrifice) par {@code player} ce tour d'un monstre nommé {@code name}. */
    int normalSummonsNamed(int player, String name);
    /** {@code player} a-t-il Invoqué Normalement (ou par Sacrifice) ce tour un monstre hors de l'archétype ? */
    boolean normalSummonedOutsideArchetypeThisTurn(int player, String archetype);
    /** « Vous pouvez Invoquer par Pendule en utilisant leur Échelle ce tour, depuis l'Extra Deck seulement » (Harmonic Oscillation). */
    void borrowPendulumScales(CardInstance left, CardInstance right);

    /** Ce monstre était-il d'Attribut EAU en quittant le Terrain ? */
    boolean wasWaterWhenItLeftTheField(CardInstance c);

    /** Le Type qu'avait ce monstre quand il a quitté le Terrain (changements de Type compris). */
    com.ygocraft.engine.card.MonsterRace raceWhenItLeftTheField(CardInstance c);

    /** Le monstre face recto devient de ce Type tant qu'il reste sur le Terrain (Alien Brain). */
    void changeRaceWhileFaceUp(CardInstance c, com.ygocraft.engine.card.MonsterRace race);

    /** D. Tribe : ce monstre face recto a ce Type jusqu'à la fin du tour (perdu s'il quitte le Terrain ou est retourné face verso). */
    void changeRaceUntilEndOfTurn(CardInstance c, com.ygocraft.engine.card.MonsterRace race);

    /** Cobra Jar : quand ce monstre sera détruit au combat, {@code r} est appliqué (sans chaîne, avec cette source). */
    void whenDestroyedByBattle(CardInstance c, EffectParts.Resolution r);

    /** Le monstre attaqué était face verso en Défense au début du combat (8-Claws Scorpion, Giant Axe Mummy). */
    boolean attackTargetWasFaceDown();

    /** Lance un dé pour ce joueur (Dice Jar : chaque joueur lance le sien). */
    int rollDieFor(int player);

    /** Données de ce monstre comme Matériel Fusion : celles de la carte dont il porte le nom sur le Terrain (Proto-Cyber Dragon). */
    default com.ygocraft.engine.card.CardData materialData(CardInstance c) {
        String name = Filters.nameOf(c);
        return name.equals(c.data.name()) ? c.data
                : allCardNames().stream().filter(d -> d.name().equalsIgnoreCase(name)).findFirst().orElse(c.data);
    }

    /** Cette carte a attaqué ou été attaquée lors du dernier calcul des dommages (même détruite depuis) ; à lire à la fin du Damage Step. */
    boolean foughtInLastBattle(CardInstance c);

    /** Pyro Clock of Destiny : les cartes dont un compte de tours est en cours (une entrée par compte). */
    List<CardInstance> turnCountHolders();

    /** Avance d'un tour le compte n° {@code index} de {@link #turnCountHolders()} (appliqué tout de suite s'il arrive au bout). */
    void advanceTurnCount(int index);

    // ---- interactions exactes (étape 22d-3) ----

    /**
     * Position d'Invocation Spéciale choisie par {@link #controller()} (boutons Attaque / Défense face recto ; le bot
     * choisit l'Attaque). Un monstre Lien est toujours en Attaque.
     */
    default com.ygocraft.engine.state.BattlePosition choosePosition(CardInstance c) { return choosePosition(controller(), c); }
    /** … choisie par {@code player} (Dimension Fusion : chacun pour ses monstres). */
    default com.ygocraft.engine.state.BattlePosition choosePosition(int player, CardInstance c) {
        if (c.data.isMonster() && c.data.monster().isLink()) return com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK;
        return chooseOption(player, "ygocraft.select.position", List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1
                ? com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE : com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK;
    }

    /** Choix d'une option (boutons) par {@code player} : renvoie l'indice choisi (le bot choisit la 1re). */
    int chooseOption(int player, String promptKey, List<String> optionKeys);

    /**
     * « Toss a coin and call it » : le contrôleur annonce Pile ou Face, puis la pièce est lancée.
     * @return true si l'annonce était juste
     */
    default boolean callCoin() {
        int call = chooseOption(controller(), "ygocraft.select.coin_call", List.of("ygocraft.option.heads", "ygocraft.option.tails"));
        boolean heads = tossCoin();
        return heads == (call == 0);
    }

    /**
     * Peut-il être Invoqué Spécialement par un effet (Monster Reborn…) ? Non pour un monstre de l'Extra Deck, Rituel ou
     * « Cannot be Normal Summoned » qui n'a jamais été Invoqué correctement.
     */
    default boolean canBeSpecialSummoned(CardInstance c) { return canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK); }

    /** Même question dans une position donnée (Rivalry of Warlords : un autre Type reste permis face verso, EDOPro). */
    boolean canBeSpecialSummoned(CardInstance c, BattlePosition pos);

    /** Monstre à Effet ? (Monstre Normal : non ; Fusion/Rituel : seulement s'ils ont un effet, comme Relinquished). */
    boolean isEffectMonster(CardInstance c);

    /** Invocation Spéciale qui EST la procédure correcte du monstre (ex. Harpie Lady Sisters avec Elegant Egotist). */
    boolean specialSummonProperly(CardInstance c, int controller, com.ygocraft.engine.state.BattlePosition position);

    /** Position choisie pour un monstre qui vient d'être Invoqué par cet effet (Fusion, Rituel) : fait partie de l'Invocation. */
    void summonedInPosition(CardInstance c, com.ygocraft.engine.state.BattlePosition position);

    /** Fusion avec les monstres que vous contrôlez seulement (Flash Fusion). */
    boolean fusionSummonFromField(CardInstance fusion, List<CardInstance> materials);
    /** Matériels de la main / du Terrain envoyés au Cimetière, ceux du Cimetière bannis (Dark Contract with the Swamp King). */
    boolean fusionSummonSendingOrBanishing(CardInstance fusion, List<CardInstance> materials);

    /** Zone quittée en dernier en sortant du Terrain (Artifacts : Posée en Zone M/P), sinon null. */
    com.ygocraft.engine.state.ZoneType zoneWhenItLeftTheField(CardInstance c);

    /** Restriction flottante jusqu'à la fin du tour {@code lastTurn} (Timidity : jusqu'à la prochaine End Phase adverse). */
    void restrictUntilEndOfTurn(EffectParts.RestrictionKind kind, EffectParts.CardFilter affected, int lastTurn);

    /** Le contrôleur peut activer 1 Piège de sa main ce tour-ci (Makyura the Destructor). */
    /** « {@code player} takes no damage until the end of turn {@code lastTurn} » (Crush Card Virus : l'adversaire). */
    void preventAllDamageTo(int player, int lastTurn);
    /** « {@code player} takes no further battle damage this turn » (Number 42 : Galaxy Tomahawk) ; les effets passent encore. */
    void preventBattleDamageThisTurn(int player);

    void allowTrapFromHandThisTurn();

    /** Limite de main de {@code player} pour le reste du Duel (Hieroglyph Lithograph : 7). */
    void setHandLimit(int player, int limit);

    /** Les deux joueurs échangent leurs LP (Reversal Quiz) : ni dommage ni gain. */
    void exchangeLifePoints();

    /** Les Life Points de ce joueur deviennent {@code value} (ni dommages, ni gain : Life Equalizer). */
    void setLifePoints(int player, int value);

    /** Necrovalley est face recto sur le Terrain (Cimetières intouchables par les effets). */
    boolean graveyardLocked();

    /** Monstre qui peut être Invoqué Normalement / Posé (Reasoning) : ni Extra Deck, ni Rituel, ni « Cannot be Normal Summoned ». */
    boolean canBeNormalSummonedOrSet(CardInstance c);

    /** Pourrait être Invoqué Spécialement par sa propre procédure (Fushioh Richie par Great Dezard), sans rien faire. */
    boolean canBeSpecialSummonedProperly(CardInstance c);
    /** « It is unaffected by the effects of your cards, except for its own effects and this card's » : tant qu'il reste face recto. */
    void unaffectedByYourOtherCards(CardInstance c);

    /** « it is unaffected by your opponent's card effects » jusqu'à la fin du tour : ignore les cartes de {@code player} (Urashima). */
    void unaffectedByPlayerThisTurn(CardInstance c, int player);

    /** Le joueur mélange le monstre dans son Deck par les règles : aucune immunité ne s'applique (Ferret Flames). */
    void shuffleIntoDeckByRule(CardInstance c);
    /** Ce tour, {@code player} a-t-il Invoqué Spécialement autrement que par Pendule ? (Pot of Riches) */
    boolean nonPendulumSpecialSummonedThisTurn(int player);
    /** Pourrait-il être Invoqué par {@link #specialSummonIgnoringConditions} ? */
    boolean canBeSpecialSummonedIgnoringConditions(CardInstance c);
    /** Invocation Spéciale « en ignorant les conditions » (Aquamirror Illusion) : la carte n'est PAS considérée bien Invoquée ensuite. */
    boolean specialSummonIgnoringConditions(CardInstance c, int controller, BattlePosition position);

    /**
     * Ce monstre est au Cimetière parce qu'il y a été envoyé par une destruction au combat (et n'en a pas bougé) :
     * sa position pendant ce combat, sinon null (Helpoemer, Winged Sage Falcos).
     */
    BattlePosition battleDestructionPosition(CardInstance c);

    /** Nombre de monstres Sacrifiés pour l'Invocation (ou la Pose) Normale de ce monstre, 0 sinon (Moisture Creature). */
    int tributesForSummon(CardInstance c);
    /** Monstres de la main qu'un effet peut faire Invoquer / Poser PAR SACRIFICE maintenant (Escalation of the Monarchs). */
    List<CardInstance> tributeSummonableNow();
    /** « Immediately after this effect resolves, Tribute Summon 1 monster » (Invocation ou Pose). */
    boolean tributeSummonNow();

    /**
     * Pendant la vérification d'une Invocation Fusion : les Matériels qui vont quitter le Terrain (vide sinon). Un verrou qui
     * dépend de monstres présents le consulte (Domain of the True Monarchs face à Super Polymerization).
     */
    java.util.Collection<CardInstance> leavingMaterials();

    /** Comme {@link #tributeSummonNow()}, parmi les monstres de la main acceptés par {@code which} (« Tribute Summon this card »). */
    boolean tributeSummonNow(java.util.function.Predicate<CardInstance> which);

    /** Nombre de cartes bannies pour l'Invocation par procédure de ce monstre (même incarnation), 0 sinon (Megarock Dragon). */
    int banishedForSummon(CardInstance c);

    /**
     * Wandering Mummy : les monstres face verso en Défense des zones Monstre principales de {@code player} sont mélangés
     * entre leurs zones et reçoivent de nouveaux identifiants (l'adversaire ne peut plus les suivre).
     */
    void shuffleFaceDownMonsters(int player);

    /**
     * « Umi » est sur le Terrain : une carte face recto dont le nom est (toujours traité comme) « Umi », ou bien le
     * Terrain traité comme « Umi » (Maiden of the Aqua) tant qu'aucune Magie de Terrain n'est face recto.
     */
    /** Carte dont l'effet a Invoqué Spécialement ce monstre (encore sur le Terrain), sinon null. */
    CardInstance specialSummonedByEffectOf(CardInstance c);
    /** « It is treated as if it was Special Summoned by the effect of [by] » (Evo-Force). */
    void countAsSummonedByEffectOf(CardInstance monster, CardInstance by);

    default boolean umiOnField() {
        boolean activeField = false;
        for (int p = 0; p < 2; p++) {
            CardInstance f = state().player(p).fieldZone();
            if (f == null || !f.isFaceUp()) continue;
            if (Filters.isUmi(f)) return true;
            activeField = true;
        }
        for (int p = 0; p < 2; p++)                                     // Forgotten Temple of the Deep
            if (state().player(p).spellTraps().stream().anyMatch(c -> c.isFaceUp() && Filters.nameOf(c).equals("Umi"))) return true;
        return !activeField && isRuleActive(EffectParts.RestrictionKind.FIELD_TREATED_AS_UMI);
    }

    /** Steam the Cloak : si {@code c} sert de Matériel Synchro, tous les autres doivent être de l'archétype (tant qu'elle reste). */
    void requireOtherSynchroMaterials(CardInstance c, String archetype);

    /** « That monster cannot be destroyed by this battle » : jusqu'à la fin du combat en cours (Hedge Guard). */
    void surviveThisBattle(CardInstance c);

    /** Compteur : modification permanente du Niveau tant que le monstre reste face recto sur le Terrain (Greed Quasar, Level Retuner). */
    /** Compteur Kaiju (Kyoutou Waterfront ; dépensé par les Kaiju). */
    String KAIJU_COUNTER = "shown_kaiju";
    String LEVEL_COUNTER = "level_mod";
    /** « Son Niveau devient {@code level} » : efface les modifications de Niveau antérieures (Diceversity). */
    void setLevelErasingPrior(CardInstance c, int level);
    /** Numéro du tour où la carte « cannot be used as Synchro Material this turn » (Cherry Inmato). */
    String NO_SYNCHRO_COUNTER = "no_synchro";
    /** Compteur : traité comme Syntoniseur tant que le monstre reste face recto sur le Terrain (Natural Tune). */
    String TUNER_COUNTER = "tuner_mod";
    /** Suivi du numéro de tour : {@code MonsterRace.ordinal()+1} ; tous les Matériels de ce Synchro sont de ce Type (Genomix Fighter). */
    String SYNCHRO_RACE_COUNTER = "syn_race:";
    /** + numéro du tour : Niveau utilisé pour une Invocation Synchro ce tour (Mirror Resonator) ; marqueur « synchro_level ». */
    String SYNCHRO_LEVEL_COUNTER = "syn_level:";
    /** Compteur : ne peut pas être détruit par des effets de carte tant qu'il reste face recto (Hardened Armed Dragon). */
    String EFFECT_PROOF_COUNTER = "effect_proof";

    /** Joueur dont l'effet a envoyé (sans détruire ni être un coût) cette carte du Terrain à ce Cimetière ce tour, sinon -1. */
    int sentFromFieldByEffect(CardInstance c);

    /** « it is removed from play when removed from the field » : bannie au lieu de quitter le Terrain ailleurs. */
    void banishWhenItLeaves(CardInstance monster);
    /** « also banish it when this card leaves the field » (Elder Entity Norden) : sans chaîne, {@code monster} est banni avec la source. */
    void banishWhenSourceLeaves(CardInstance monster);

    /** « place this card on the bottom of the Deck when it leaves the field » : sous le Deck au lieu d'aller ailleurs. */
    void deckBottomWhenItLeaves(CardInstance monster);

    /** « Remove it from play when it is destroyed » : détruit (effet ou combat), il est banni au lieu d'aller au Cimetière. */
    void banishWhenDestroyed(CardInstance monster);

    /** Ce monstre ne peut pas servir de Matériel Synchro tant qu'il reste sur le Terrain. */
    void forbidSynchroMaterial(CardInstance monster);
    /** « Cannot be used as Xyz Material, except for the Xyz Summon of a [Attribut] monster », tant qu'il reste là (Xyz Remora). */
    void restrictXyzMaterialTo(CardInstance monster, com.ygocraft.engine.card.Attribute xyzAttribute);
    /** Ce monstre n'est Matériel que pour un Xyz de l'un de ces Types (Bujincarnation). */
    void restrictXyzMaterialToRaces(CardInstance monster, java.util.Set<com.ygocraft.engine.card.MonsterRace> races);
    /** Tour où cette carte, encore bannie, l'a été ; -1 sinon (Angel of Zera). */
    int turnBanished(CardInstance c);
    /** Ce joueur a-t-il déjà Invoqué Spécialement ce tour autrement que par Invocation Xyz (Message in a Bottle) ? */
    boolean nonXyzSpecialSummonedThisTurn(int player);
    /** Ne sert de Matériel Synchro que pour un Synchro de cet archétype, tant qu'il reste là (Vylon Element). */
    void restrictSynchroMaterialTo(CardInstance monster, String archetype);
    /** Ce tour, si {@code attacker} attaque, son adversaire ne peut cibler aucun monstre jusqu'à la fin du Damage Step (Force Resonator). */
    void lockMonsterTargetingWhileAttacking(CardInstance attacker);
    /** Ce tour, {@code monster} (adverse) peut servir de Matériel Synchro au contrôleur comme s'il le contrôlait (Synchro Material). */
    void lendSynchroMaterial(CardInstance monster);
    /** Pour le reste de ce tour, aucune carte ne va du Main Deck à la main d'un joueur, pioche comprise (Droll &amp; Lock Bird). */
    void lockDeckToHandThisTurn();
    /** Une fois par tour, {@code c} n'est pas détruit au combat, puis perd {@code penalty} ATK / DEF en fin de Damage Step. */
    void guardFromBattle(CardInstance c, int penalty);

    /** « You cannot Synchro Summon the turn you activate this card. » */
    void forbidSynchroSummonThisTurn(int player);

    /** Ce joueur a-t-il déjà Invoqué par Synchro ce tour ? */
    boolean synchroSummonedThisTurn(int player);
    // ---- lot H (CRMS / RGBT) ----

    /** « reduce the Level of 1 monster … until the End Phase » : {@code delta} s'ajoute au Niveau de base, minimum 1 (Star Blast). */
    void changeLevelThisTurn(CardInstance c, int delta);

    /** « its Level is reduced by N » tant que ce monstre reste sur le Terrain (Descending Lost Star). */
    void lowerLevelOnField(CardInstance c, int levels);

    /** « The equipped monster's Level is increased by N » : tant que {@code equipCard} l'équipe (Spellbook of Life). */
    void equippedLevelBonus(CardInstance equipCard, int levels);

    /** « Your opponent takes twice the effect damage you would have taken, instead » (Crimson Fire). */
    void redirectDoubleDamage(com.ygocraft.engine.chain.ChainLink link, int player);

    /** « Monsters cannot be destroyed by this battle » (attaque en cours seulement : Fake Explosion). */
    void protectBattlersThisBattle();

    /** « After damage calculation » de l'attaque en cours : {@code r} est appliqué sans chaîne (peut poser des questions). */
    void afterThisDamageCalculation(EffectParts.Resolution r);

    /** Ce maillon est un effet déclenché par une Invocation Spéciale (Swallow Flip). */
    boolean activatedOnSpecialSummon(com.ygocraft.engine.chain.ChainLink link);

    /** Bannit ce monstre ; il revient face recto en Attaque à la prochaine Standby Phase de {@code player} (Future Visions). */
    void banishUntilStandbyInAttack(CardInstance c, int player);
    /** Bannit ce monstre ; il revient (Zone libre) à la Standby Phase du {@code turns}-ième tour suivant (Time Magic Hammer). */
    void banishUntilStandbyAfter(CardInstance c, int turns);
    /**
     * Jusqu'à la fin du tour {@code lastTurn} : {@code c} prend le nom d'origine de {@code model} et ses effets ; ceux
     * d'origine de {@code c} à clé « replaceable_… » sont remplacés (Legendary Knight Hermos).
     */
    void replaceWithEffectsOf(CardInstance c, CardInstance model, int lastTurn);
    /** Jusqu'à la fin du tour, {@code c} peut activer 1 (et un seul) des effets activés de la carte {@code cardId} (Majestic Star). */
    /** Comme {@link #gainEffectsThisTurn}, tant que le monstre reste sur le Terrain (The Tyrant Neptune, Djinn). */
    void gainEffectsWhileOnField(CardInstance c, long cardId);
    /** Le monstre face recto porte ce nom jusqu'à la fin du tour {@code lastTurn} (Super Soldier Soul). */
    void renameUntilTurn(CardInstance c, String name, int lastTurn);
    /** Jusqu'à la fin du tour, {@code player} ne peut plus Invoquer Spécialement, sauf par Pendule (Pendulum Area). */
    void forbidSpecialSummonsThisTurnExceptPendulum(int player);
    /** Le monstre face recto porte ce nom tant qu'il reste sur le Terrain (The Tyrant Neptune). */
    void rename(CardInstance c, String name);
    void borrowActivatedEffects(CardInstance c, long cardId);
    /** {@code c} a quitté une Zone Monstre pendant la résolution d'un effet de carte (et n'a pas bougé depuis). */
    boolean leftFieldByEffect(CardInstance c);
    /** Annule l'Invocation de {@code monster} et le bannit au lieu de le détruire (Bending Destiny). */
    void negateSummonAndBanish(CardInstance monster);
    /** « Reduce the next battle damage you would take this turn to 0 » (Blackwing - Mistral). */
    void reduceNextBattleDamageToZero(int player);
    // ---- lot G (ANPR / SOVR) ----

    /** « You can Normal Summon 1 X this turn … in addition to your Normal Summon/Set » (Swap Frog) : Invocation seulement, pas de Pose. */
    void allowExtraNormalSummon(java.util.function.Predicate<CardInstance> which);
    /** Ce tour, 1 Invocation par Sacrifice en plus d'un monstre de Niveau 7 ou plus, face recto en Attaque (Hip Hippo). */
    void allowExtraTributeSummon();
    /** Ce tour, vous pouvez une fois Sacrifier 1 monstre adverse pour une Invocation par Sacrifice (The Monarchs Stormforth). */
    void allowOpponentTributeThisTurn();
    /** {@code c}, au Cimetière, y a été envoyée depuis le Deck par un effet de monstre (Felis). */
    boolean sentFromDeckByMonsterEffect(CardInstance c);
    /** {@code c} avait l'Attribut VENT quand elle a quitté le Terrain (Sacrifice de Raiza). */
    boolean wasWindWhenItLeftTheField(CardInstance c);
    /** {@code player} a Invoqué Spécialement ce tour un monstre sans cet Attribut (Mozarta). */
    boolean specialSummonedOtherAttributeThisTurn(int player, com.ygocraft.engine.card.Attribute attribute);
    /** « You can Tribute Summon 1 monster in addition to your Normal Summon/Set this turn » (Card Advance) : Pose comprise. */
    void grantExtraTributeSummon();
    /** Somme des ATK d'origine des monstres sacrifiés par la procédure d'Invocation depuis la main (Legendary Maju Garzett). */
    String PROCEDURE_ATK_COUNTER = "procedure_atk";

    /** Compteur posé par une procédure qui bannit : bits des Attributs communs à toutes les cartes bannies (ordinal). */
    String MATERIAL_ATTRIBUTES_COUNTER = "material_attributes";
    /** Valeur retenue par le coût ou la déclaration de ce maillon (Eradicator Epidemic Virus : type déclaré). */
    int costValueOf(com.ygocraft.engine.chain.ChainLink link);
    boolean extraTributeSummonGained();
    /** Comme {@link #sentToGraveyardByOpponentThisTurn}, et la carte n'était pas sous le contrôle adverse (Dogu). */
    boolean sentByOpponentFromMyPossessionThisTurn(CardInstance c);

    /** Détruite par un effet de carte et envoyée au Cimetière ce tour (Emergency Assistance). */
    boolean destroyedByEffectThisTurn(CardInstance c);

    /** {@link #controller()} a détruit ce tour (combat ou effet) un Monstre Synchro face recto de son adversaire (Greed Grado). */
    boolean destroyedOpponentSynchroThisTurn();

    /** Monstres de votre Cimetière utilisables comme Sacrifice d'un Rituel, en les bannissant (Djinn Releaser of Rituals). */
    List<CardInstance> graveRitualTributes();

    /** « negate the effects of that monster (including in the Graveyard) » : la carte, sur le Terrain ou au Cimetière, tant qu'elle n'en bouge pas. */
    void negateEffectsAnywhere(CardInstance c);

    /** « The first battle or effect damage {@code player} takes this turn becomes doubled » (The Legendary Fisherman III). */
    void doubleNextDamageThisTurn(int player);

    /** « Halve all effect damage you take this turn ». */
    void halveEffectDamageThisTurn(int player);

    /** « Halve all damage you take this turn » : combat et effets. */
    void halveDamageThisTurn(int player);

    /** « any battle damage you take this turn is halved ». */
    void halveBattleDamageThisTurn(int player);

    /** « make a second attack on the same monster in a row » : comme {@link #attackAgainOnly}, perdue si autre chose attaque avant. */
    void chainAttack(CardInstance attacker, CardInstance target);

    /** Ce joueur n'active plus rien jusqu'au retour à l'état libre (Evo-Karma, après une Invocation). */
    void muteUntilOpenState(int player);

    /** « your opponent cannot activate cards or effects » jusqu'à la fin de la Damage Step (Geargiagear Gigant XG). */
    void muteUntilDamageStepEnds(int player);

    /** « negate the effects of [cette carte face recto] » jusqu'à la fin de la Damage Step. */
    void negateEffectsUntilDamageStepEnds(CardInstance c);

    /** Nombre de fois que {@code player} a subi des dommages d'effet ce tour-ci. */
    int effectDamageCountThisTurn(int player);

    /** « Cannot be Tributed except for a Tribute Summon » (Jetons Âme) : tant que ce monstre reste sur le Terrain. */
    void forbidTributeExceptSummon(CardInstance c);

    /** « Its effects cannot be activated » : ce monstre, tant qu'il reste en Zone Monstre (Cyber Network). */
    void forbidActivation(CardInstance c);

    /** Monstres de votre Cimetière utilisables comme 1 des monstres d'une Invocation Rituelle (Djinn). */
    List<CardInstance> ritualGraveyardMaterials();

    /** Comme {@link #ritualGraveyardMaterials()}, sans les cartes réservées à d'autres Rituels (clé « ritual_for »). */
    List<CardInstance> ritualGraveyardMaterials(CardInstance ritual);

    /** Fusion avec des Matériels de votre main ou de l'un ou l'autre Terrain (monstres adverses face recto). */
    boolean fusionSummonHandOrEitherField(CardInstance fusion, List<CardInstance> materials);

    /** Nombre de monstres utilisés pour l'Invocation Rituelle de {@code ritual} (0 sinon). */
    int ritualTributeCount(CardInstance ritual);

    /** Ce joueur a-t-il déjà réussi une Invocation Spéciale ce tour ? (« you cannot Special Summon the turn you activate this card ») */
    boolean specialSummonedThisTurn(int player);
    /** Une Invocation Spéciale de ce joueur ce tour, autre que celle(s) de {@code except} (World of Prophecy). */
    boolean otherSpecialSummonedThisTurn(int player, CardInstance except);
    /** Ce joueur a-t-il Invoqué Spécialement ce tour d'ailleurs que de l'Extra Deck (Masked Chameleon) ? */
    boolean specialSummonedOutsideExtraThisTurn(int player);

    /** Les effets activés depuis un Cimetière sont annulés jusqu'à la fin du tour (Silent Graveyard). */
    void negateGraveyardActivationsThisTurn();

    /** Dernier calcul des dommages : {uid de l'attaquant, uid du monstre attaqué ou -1, joueur attaquant} (null : aucun). */
    int[] lastBattle();
}
